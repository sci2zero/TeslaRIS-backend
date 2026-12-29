package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.util.migration.MigrationFollowUpGate;

public class MigrationFollowUpGateTest {

    @Test
    public void shouldGiveUpWaitingWhileAnotherRunHoldsTheGate() {
        // given
        var gate = new MigrationFollowUpGate(Duration.ofMillis(50), Duration.ofDays(1));
        gate.acquire("run-1", "hydrator/PERSON");

        // when
        var acquired = gate.acquire("run-2", "hydrator/DOCUMENT");

        // then
        assertFalse(acquired);
    }

    @Test
    public void shouldLetTheNextRunInOnceTheHolderReleases() throws Exception {
        // given
        var gate = new MigrationFollowUpGate(Duration.ofSeconds(5), Duration.ofDays(1));
        gate.acquire("run-1", "hydrator/PERSON");
        var waiting = CompletableFuture.supplyAsync(
            () -> gate.acquire("run-2", "hydrator/DOCUMENT"));

        // when
        gate.release("run-1", "backfill finished");

        // then
        assertTrue(waiting.get(5, TimeUnit.SECONDS));
    }

    @Test
    public void shouldIgnoreAReleaseOfARunThatDoesNotHoldTheGate() {
        // given
        var gate = new MigrationFollowUpGate(Duration.ofMillis(50), Duration.ofDays(1));
        gate.acquire("run-1", "hydrator/PERSON");

        // when
        gate.release("run-2", "backfill finished");

        // then
        assertFalse(gate.acquire("run-3", "hydrator/DOCUMENT"));
    }

    @Test
    public void shouldReleaseOnlyOnceForRepeatedReleases() {
        // given
        var gate = new MigrationFollowUpGate(Duration.ofMillis(50), Duration.ofDays(1));
        gate.acquire("run-1", "hydrator/PERSON");

        // when
        gate.release("run-1", "backfill finished");
        gate.release("run-1", "backfill finished");

        // then
        assertTrue(gate.acquire("run-2", "hydrator/DOCUMENT"));
        assertFalse(gate.acquire("run-3", "hydrator/PROJECT"));
    }

    @Test
    public void shouldForceReleaseAHolderThatKeptTheGateTooLong() throws InterruptedException {
        // given
        var gate = new MigrationFollowUpGate(Duration.ofMillis(50), Duration.ofMillis(10));
        gate.acquire("run-1", "hydrator/PERSON");
        Thread.sleep(30);

        // when
        gate.releaseStaleHolder();

        // then
        assertTrue(gate.acquire("run-2", "hydrator/DOCUMENT"));
    }

    @Test
    public void shouldKeepAHolderThatIsWithinTheLimit() {
        // given
        var gate = new MigrationFollowUpGate(Duration.ofMillis(50), Duration.ofDays(1));
        gate.acquire("run-1", "hydrator/PERSON");

        // when
        gate.releaseStaleHolder();

        // then
        assertFalse(gate.acquire("run-2", "hydrator/DOCUMENT"));
    }
}
