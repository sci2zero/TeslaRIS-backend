package rs.teslaris.sdg.guard;

import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Component;

@Component
public class SdgClassificationGuard {

    private final ReentrantLock lock = new ReentrantLock();

    private final Condition nightlyFinished = lock.newCondition();

    private SdgClassificationState state = SdgClassificationState.IDLE;


    public boolean tryStartNightly() {
        lock.lock();
        try {
            if (state != SdgClassificationState.IDLE) {
                return false;
            }

            state = SdgClassificationState.NIGHTLY;
            return true;
        } finally {
            lock.unlock();
        }
    }

    public boolean shouldNightlyStop() {
        lock.lock();
        try {
            return state == SdgClassificationState.FULL_BACKFILL_WAITING;
        } finally {
            lock.unlock();
        }
    }

    public void finishNightly() {
        lock.lock();
        try {
            if (state == SdgClassificationState.NIGHTLY) {
                state = SdgClassificationState.IDLE;
            } else if (state == SdgClassificationState.FULL_BACKFILL_WAITING) {
                state = SdgClassificationState.FULL_BACKFILL;
                nightlyFinished.signalAll();
            }
        } finally {
            lock.unlock();
        }
    }

    public boolean startFullBackfill() {
        lock.lock();
        try {
            switch (state) {
                case IDLE -> {
                    state = SdgClassificationState.FULL_BACKFILL;
                    return true;
                }
                case NIGHTLY -> {
                    state = SdgClassificationState.FULL_BACKFILL_WAITING;
                    return awaitNightly();
                }
                default -> {
                    return false;
                }
            }
        } finally {
            lock.unlock();
        }
    }

    public void finishFullBackfill() {
        lock.lock();
        try {
            if (state == SdgClassificationState.FULL_BACKFILL) {
                state = SdgClassificationState.IDLE;
            }
        } finally {
            lock.unlock();
        }
    }

    public boolean isBackfillActive() {
        return currentState() != SdgClassificationState.IDLE;
    }

    public SdgClassificationState currentState() {
        lock.lock();
        try {
            return state;
        } finally {
            lock.unlock();
        }
    }

    private boolean awaitNightly() {
        try {
            while (state == SdgClassificationState.FULL_BACKFILL_WAITING) {
                nightlyFinished.await();
            }

            return state == SdgClassificationState.FULL_BACKFILL;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (state == SdgClassificationState.FULL_BACKFILL_WAITING) {
                state = SdgClassificationState.NIGHTLY;
            } else if (state == SdgClassificationState.FULL_BACKFILL) {
                state = SdgClassificationState.IDLE;
            }

            return false;
        }
    }
}
