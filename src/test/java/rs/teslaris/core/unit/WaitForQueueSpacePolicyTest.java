package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.util.scheduling.WaitForQueueSpacePolicy;

public class WaitForQueueSpacePolicyTest {

    private final CountDownLatch release = new CountDownLatch(1);

    private ThreadPoolExecutor pool;


    @BeforeEach
    public void setUp() {
        pool = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(1), new WaitForQueueSpacePolicy());
    }

    @AfterEach
    public void tearDown() {
        release.countDown();
        pool.shutdownNow();
    }

    private void fillPoolAndQueue() {
        pool.execute(this::awaitRelease);
        pool.execute(() -> {
        });
    }

    private void awaitRelease() {
        try {
            release.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    public void shouldMakeTheSubmitterWaitWhileThePoolAndQueueAreFull() throws Exception {
        // given
        fillPoolAndQueue();

        // when
        var submission = CompletableFuture.runAsync(() -> pool.execute(() -> {
        }));

        // then
        assertThrows(TimeoutException.class, () -> submission.get(200, TimeUnit.MILLISECONDS));
        assertFalse(submission.isDone());
    }

    @Test
    public void shouldAcceptTheWaitingTaskOnceAQueueSlotFreesUp() throws Exception {
        // given
        fillPoolAndQueue();
        var ran = new CountDownLatch(1);
        var submission = CompletableFuture.runAsync(() -> pool.execute(ran::countDown));

        // when
        release.countDown();

        // then
        submission.get(5, TimeUnit.SECONDS);
        assertTrue(ran.await(5, TimeUnit.SECONDS));
    }

    @Test
    public void shouldNeverRunTheWaitingTaskOnTheSubmittingThread() throws Exception {
        // given
        fillPoolAndQueue();
        var submitter = new AtomicReference<Thread>();
        var runner = new AtomicReference<Thread>();
        var ran = new CountDownLatch(1);
        var submission = CompletableFuture.runAsync(() -> {
            submitter.set(Thread.currentThread());
            pool.execute(() -> {
                runner.set(Thread.currentThread());
                ran.countDown();
            });
        });

        // when
        release.countDown();

        // then
        submission.get(5, TimeUnit.SECONDS);
        assertTrue(ran.await(5, TimeUnit.SECONDS));
        assertNotEquals(submitter.get(), runner.get());
    }

    @Test
    public void shouldRunEveryTaskWithoutLosingAny() throws Exception {
        // given
        var completed = new CopyOnWriteArrayList<Integer>();
        var tasks = 50;
        var allDone = new CountDownLatch(tasks);

        // when
        for (int i = 0; i < tasks; i++) {
            var number = i;
            pool.execute(() -> {
                completed.add(number);
                allDone.countDown();
            });
        }

        // then
        assertTrue(allDone.await(10, TimeUnit.SECONDS));
        assertEquals(tasks, completed.size());
        assertEquals(tasks, new HashSet<>(completed).size());
    }

    @Test
    public void shouldRejectOnceThePoolIsShutDown() {
        // given
        pool.shutdown();

        // when, then
        assertThrows(RejectedExecutionException.class, () -> pool.execute(() -> {
        }));
    }

    @Test
    public void shouldRejectAndKeepTheInterruptWhenTheWaitingSubmitterIsInterrupted()
        throws Exception {
        // given
        fillPoolAndQueue();
        var failure = new AtomicReference<Throwable>();
        var interruptKept = new AtomicReference<Boolean>();

        var submitter = new Thread(() -> {
            try {
                pool.execute(() -> {
                });
            } catch (Throwable e) {
                failure.set(e);
                interruptKept.set(Thread.currentThread().isInterrupted());
            }
        });

        // when
        submitter.start();
        Thread.sleep(200);
        submitter.interrupt();
        submitter.join(5000);

        // then
        assertInstanceOf(RejectedExecutionException.class, failure.get());
        assertInstanceOf(InterruptedException.class, failure.get().getCause());
        assertTrue(interruptKept.get());
    }

    @Test
    public void shouldNotBlockWhileThereIsRoom() throws ExecutionException, InterruptedException,
        TimeoutException {
        // when
        var submission = CompletableFuture.runAsync(() -> pool.execute(() -> {
        }));

        // then
        submission.get(1, TimeUnit.SECONDS);
        assertTrue(submission.isDone());
    }
}
