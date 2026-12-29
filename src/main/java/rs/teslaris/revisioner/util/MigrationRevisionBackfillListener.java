package rs.teslaris.revisioner.util;

import jakarta.annotation.Nullable;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import rs.teslaris.core.applicationevent.MigrationRunFinishedEvent;
import rs.teslaris.core.util.migration.MigrationFollowUpGate;
import rs.teslaris.revisioner.model.MigrationFixatorStepEvent;
import rs.teslaris.revisioner.service.interfaces.RevisionService;

/**
 * Records a revision of a new major line for every entity a migration run updated, which also
 * carries its reassessment.
 * <p>
 * Entities a run created are not backfilled here: a later pass can still add to them (a person's
 * educations come with the documents), so their baseline revision is left to a backfill run after
 * all passes.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MigrationRevisionBackfillListener {

    private final RevisionService revisionService;

    private final ModifiedEntityFinder modifiedEntityFinder;

    private final AssessmentChainTracker assessmentChainTracker;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final MigrationFollowUpGate followUpGate;


    @Async
    @EventListener
    public void handle(MigrationRunFinishedEvent event) {
        String chainId = null;

        try {
            if (!event.hasUpdateWindow()) {
                log.info("Migration run {} has no update window, backfill skipped.",
                    event.runId());
                return;
            }

            var backfillStart = Instant.now();
            var updated = modifiedEntityFinder.findUpdatedBetween(event.updateWindowStart(),
                event.updateWindowEnd());

            if (updated.isEmpty()) {
                log.info("Migration run {} updated no entity, backfill finished.",
                    event.runId());
                return;
            }

            chainId = openFixatorChain(event, backfillStart);
            recordUpdated(event, updated, chainId);
        } finally {
            if (Objects.isNull(chainId)) {
                followUpGate.release(event.runId(), "backfill finished");
            }
        }
    }

    private void recordUpdated(MigrationRunFinishedEvent event,
                               Map<String, List<Integer>> updated, @Nullable String chainId) {
        Tally tally;
        try {
            tally = applyToEnumerated(event, updated, chainId);
        } finally {
            assessmentChainTracker.complete(chainId);
        }

        log.info("Backfill of migration run {} of source '{}' finished: {} revision(s) " +
                "recorded, {} unchanged, {} failed.", event.runId(), event.source(),
            tally.recorded(), tally.skipped(), tally.failed());
    }

    @Nullable
    private String openFixatorChain(MigrationRunFinishedEvent event, Instant backfillStart) {
        if (!event.fixAfterMigration()) {
            return null;
        }

        if (Objects.isNull(event.triggeredByUserId())) {
            log.warn("Migration run {} asked for fixators but has no user to run them as, " +
                "skipping them.", event.runId());
            return null;
        }

        return assessmentChainTracker.open(assessed -> {
            if (assessed == 0) {
                log.info("Migration run {} reassessed nothing, skipping fixators.",
                    event.runId());
                followUpGate.release(event.runId(), "fixators skipped, nothing reassessed");
                return;
            }

            log.info("All {} reassessment(s) of migration run {} finished, starting fixators.",
                assessed, event.runId());
            applicationEventPublisher.publishEvent(new MigrationFixatorStepEvent(
                event.runId(), backfillStart, event.triggeredByUserId(),
                event.migratedEntityTypes(), null));
        });
    }

    private Tally applyToEnumerated(MigrationRunFinishedEvent event,
                                    Map<String, List<Integer>> entityIdsByType,
                                    @Nullable String chainId) {
        var recorded = 0;
        var skipped = 0;
        var failed = 0;

        for (var entry : entityIdsByType.entrySet()) {
            var entityType = entry.getKey();

            for (var entityId : entry.getValue()) {
                if (Objects.isNull(entityId)) {
                    continue;
                }

                try {
                    // Entity types without a revision restorer, and entities whose state is
                    // already recorded, are reported as not recorded rather than as a failure.
                    if (revisionService.recordRevisionFromCurrentState(entityType, entityId,
                        null, chainId)) {
                        recorded++;
                    } else {
                        skipped++;
                    }
                } catch (Exception e) {
                    // One unreadable entity must not cost the rest of the run its history.
                    failed++;
                    log.warn("Unable to record a revision of entity '{}' (ID={}) updated by " +
                            "migration run {}. Reason: {}", entityType, entityId,
                        event.runId(), e.getMessage());
                }
            }
        }

        return new Tally(recorded, skipped, failed);
    }

    private record Tally(int recorded, int skipped, int failed) {
    }
}
