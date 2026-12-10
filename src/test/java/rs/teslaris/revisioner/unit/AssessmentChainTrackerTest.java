package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import rs.teslaris.revisioner.util.AssessmentChainTracker;

public class AssessmentChainTrackerTest {

    private final AssessmentChainTracker tracker = new AssessmentChainTracker(Duration.ofDays(1));

    private final List<Integer> completions = new ArrayList<>();


    @AfterEach
    public void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    public void shouldCompleteOnceTheOwnerAndEveryTrackedAssessmentAreDone() {
        // given
        var chainId = tracker.open(completions::add);
        tracker.track(chainId);
        tracker.track(chainId);

        // when
        tracker.complete(chainId);
        tracker.complete(chainId);

        // then
        assertEquals(List.of(), completions);

        // when
        tracker.complete(chainId);

        // then
        assertEquals(List.of(2), completions);
    }

    @Test
    public void shouldNotCompleteBeforeTheOwnerReleasesItsToken() {
        // given
        var chainId = tracker.open(completions::add);
        tracker.track(chainId);

        // when
        tracker.complete(chainId);

        // then
        assertEquals(List.of(), completions);
    }

    @Test
    public void shouldCompleteOnlyOnce() {
        // given
        var chainId = tracker.open(completions::add);

        // when
        tracker.complete(chainId);
        tracker.complete(chainId);

        // then
        assertEquals(List.of(0), completions);
    }

    @Test
    public void shouldIgnoreAMissingChain() {
        // when
        tracker.track(null);
        tracker.complete(null);
        tracker.complete("unknown");

        // then
        assertEquals(List.of(), completions);
    }

    @Test
    public void shouldGiveBackTheTrackOfARolledBackTransaction() {
        // given
        var chainId = tracker.open(completions::add);
        TransactionSynchronizationManager.initSynchronization();
        tracker.track(chainId);
        var synchronizations = TransactionSynchronizationManager.getSynchronizations();
        TransactionSynchronizationManager.clearSynchronization();

        // when
        synchronizations.forEach(synchronization -> synchronization.afterCompletion(
            TransactionSynchronization.STATUS_ROLLED_BACK));
        tracker.complete(chainId);

        // then
        assertEquals(List.of(0), completions);
    }

    @Test
    public void shouldCompleteOnceUnderConcurrentCompletions() throws InterruptedException {
        // given
        var assessments = 500;
        var chainId = tracker.open(completions::add);

        for (int i = 0; i < assessments; i++) {
            tracker.track(chainId);
        }

        var executor = Executors.newFixedThreadPool(8);

        // when
        for (int i = 0; i < assessments; i++) {
            executor.submit(() -> tracker.complete(chainId));
        }
        tracker.complete(chainId);

        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        // then
        assertEquals(List.of(assessments), completions);
    }
}
