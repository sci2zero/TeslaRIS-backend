package rs.teslaris.sdg.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.guard.SdgClassificationState;

public class SdgClassificationGuardTest {

    @Test
    public void shouldAllowOnlyOneNightlyRun() {
        var guard = new SdgClassificationGuard();

        assertTrue(guard.tryStartNightly());
        assertFalse(guard.tryStartNightly());
        assertTrue(guard.isBackfillActive());

        guard.finishNightly();

        assertEquals(SdgClassificationState.IDLE, guard.currentState());
        assertFalse(guard.isBackfillActive());
    }

    @Test
    public void shouldNotStartNightlyDuringFullBackfill() {
        var guard = new SdgClassificationGuard();

        assertTrue(guard.startFullBackfill());
        assertFalse(guard.tryStartNightly());

        guard.finishFullBackfill();

        assertTrue(guard.tryStartNightly());
    }

    @Test
    public void shouldRefuseSecondFullBackfill() {
        var guard = new SdgClassificationGuard();

        assertTrue(guard.startFullBackfill());
        assertFalse(guard.startFullBackfill());
    }

    @Test
    public void shouldStopNightlyAndWaitForItBeforeFullBackfill() throws Exception {
        var guard = new SdgClassificationGuard();
        assertTrue(guard.tryStartNightly());

        var backfill = CompletableFuture.supplyAsync(guard::startFullBackfill);

        var deadline = System.currentTimeMillis() + 5000;
        while (!guard.shouldNightlyStop() && System.currentTimeMillis() < deadline) {
            Thread.onSpinWait();
        }

        assertTrue(guard.shouldNightlyStop());
        assertFalse(backfill.isDone());

        guard.finishNightly();

        assertTrue(backfill.get(5, TimeUnit.SECONDS));
        assertEquals(SdgClassificationState.FULL_BACKFILL, guard.currentState());
    }
}
