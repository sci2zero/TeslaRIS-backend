package rs.teslaris.migrator.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.migration.MigrationFollowUpGate;
import rs.teslaris.migrator.model.MigrationRun;
import rs.teslaris.migrator.model.MigrationRunStatus;
import rs.teslaris.migrator.pipeline.MigrationPipelineRunner;
import rs.teslaris.migrator.pipeline.ResolvedPipeline;
import rs.teslaris.migrator.pipeline.RunScopedCache;
import rs.teslaris.migrator.repository.MigrationRunRepository;

/**
 * Runs migrations off the request thread, one at a time per (source, entity type).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MigrationRunExecutor {

    private final MigrationPipelineRunner pipelineRunner;

    private final MigrationRunRepository runRepository;

    private final List<RunScopedCache> runScopedCaches;

    private final MigrationRunAnnouncer runAnnouncer;

    private final MigrationFollowUpGate followUpGate;

    private final Map<String, ReentrantLock> runLocks = new ConcurrentHashMap<>();


    /**
     * Runs on the calling thread: an internal call does not pass through the async proxy.
     */
    public <S> void executeSynchronous(ResolvedPipeline<S> resolved, MigrationRun run) {
        execute(resolved, run);
    }

    @Async("migrationExecutor")
    public <S> void execute(ResolvedPipeline<S> resolved, MigrationRun run) {
        var label = run.getSource() + "/" + run.getEntityType();

        if (!followUpGate.acquire(run.getId(), label)) {
            run.setStatus(MigrationRunStatus.FAILED);
            run.setFinishedAt(Instant.now());
            runRepository.save(run);
            return;
        }

        var lock = runLocks.computeIfAbsent(
            run.getSource() + "#" + run.getEntityType(), key -> new ReentrantLock());

        if (!lock.tryLock()) {
            log.warn("Migration of {}/{} already in progress, abandoning run {}.",
                run.getSource(), run.getEntityType(), run.getId());

            run.setStatus(MigrationRunStatus.FAILED);
            run.setFinishedAt(Instant.now());
            runRepository.save(run);
            followUpGate.release(run.getId(), "run abandoned");
            return;
        }

        try {
            runScopedCaches.forEach(RunScopedCache::clearCache);
            MigrationContext.runDuring(() -> pipelineRunner.run(resolved, run));
        } catch (Exception e) {
            log.error("Migration run {} failed unexpectedly.", run.getId(), e);

            run.setStatus(MigrationRunStatus.FAILED);
            run.setFinishedAt(Instant.now());
            runRepository.save(run);
        } finally {
            lock.unlock();
        }

        // Announced outside the migration context on purpose, so whatever the consumers do to make
        // up for the skipped bookkeeping is not suppressed in turn. A failed run is announced too:
        // it still created entities, and those need the same follow-up as a successful one.
        log.info("Migration run {} ({}) finished with status {}, starting its follow-up.",
            run.getId(), label, run.getStatus());

        runAnnouncer.announce(run);
    }

    public boolean isRunning(String source, String entityType) {
        var lock = runLocks.get(source + "#" + entityType);
        return Objects.nonNull(lock) && lock.isLocked();
    }
}
