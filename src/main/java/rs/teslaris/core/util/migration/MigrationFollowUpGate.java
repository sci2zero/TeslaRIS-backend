package rs.teslaris.core.util.migration;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class MigrationFollowUpGate {

    private final Semaphore permit = new Semaphore(1, true);

    private final AtomicReference<Holder> holder = new AtomicReference<>();

    private final Duration maxWait;

    private final Duration maxHold;


    public MigrationFollowUpGate(@Value("${migration.gate.max-wait:6h}") Duration maxWait,
                                 @Value("${migration.gate.max-hold:1d}") Duration maxHold) {
        this.maxWait = maxWait;
        this.maxHold = maxHold;
    }

    public boolean acquire(String runId, String label) {
        if (permit.tryAcquire()) {
            hold(runId, label);
            log.info("Migration run {} ({}) acquired the follow-up gate.", runId, label);
            return true;
        }

        var waitingSince = Instant.now();
        log.info("Migration run {} ({}) waits for {}, {} other run(s) waiting.", runId, label,
            describe(holder.get()), permit.getQueueLength());

        try {
            if (!permit.tryAcquire(maxWait.toMillis(), TimeUnit.MILLISECONDS)) {
                log.warn("Migration run {} ({}) gave up waiting for {} after {}.", runId, label,
                    describe(holder.get()), maxWait);
                return false;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Migration run {} ({}) was interrupted while waiting for the follow-up " +
                "gate.", runId, label);
            return false;
        }

        hold(runId, label);
        log.info("Migration run {} ({}) acquired the follow-up gate after waiting {}.", runId,
            label, Duration.between(waitingSince, Instant.now()));
        return true;
    }

    public void release(String runId, String reason) {
        var current = holder.get();

        if (Objects.isNull(current) || !current.runId().equals(runId) ||
            !holder.compareAndSet(current, null)) {
            return;
        }

        permit.release();
        log.info("Migration run {} ({}) released the follow-up gate after {}: {}.", runId,
            current.label(), Duration.between(current.acquiredAt(), Instant.now()), reason);
    }

    @Scheduled(fixedRate = 1000 * 60 * 60)
    public void releaseStaleHolder() {
        var current = holder.get();

        if (Objects.nonNull(current) &&
            current.acquiredAt().isBefore(Instant.now().minus(maxHold)) &&
            holder.compareAndSet(current, null)) {
            permit.release();
            log.warn("Migration run {} ({}) held the follow-up gate for longer than {}, " +
                "releasing it.", current.runId(), current.label(), maxHold);
        }
    }

    private void hold(String runId, String label) {
        holder.set(new Holder(runId, label, Instant.now()));
    }

    private String describe(Holder current) {
        return Objects.isNull(current) ? "another run"
            : "run " + current.runId() + " (" + current.label() + "), holding since " +
            current.acquiredAt();
    }

    private record Holder(String runId, String label, Instant acquiredAt) {
    }
}
