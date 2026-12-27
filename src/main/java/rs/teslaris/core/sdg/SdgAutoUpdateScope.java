package rs.teslaris.core.sdg;

import java.util.function.Supplier;
import rs.teslaris.core.util.migration.MigrationContext;

public final class SdgAutoUpdateScope {

    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);


    private SdgAutoUpdateScope() {
    }

    public static boolean isActive() {
        return DEPTH.get() > 0 || MigrationContext.isActive();
    }

    public static void run(Runnable work) {
        call(() -> {
            work.run();
            return null;
        });
    }

    public static <T> T call(Supplier<T> work) {
        enter();

        try {
            return work.get();
        } finally {
            leave();
        }
    }

    public static <T> T callChecked(CheckedWork<T> work) throws Throwable {
        enter();

        try {
            return work.run();
        } finally {
            leave();
        }
    }

    private static void enter() {
        DEPTH.set(DEPTH.get() + 1);
    }

    private static void leave() {
        var depth = DEPTH.get() - 1;
        if (depth > 0) {
            DEPTH.set(depth);
        } else {
            DEPTH.remove();
        }
    }

    @FunctionalInterface
    public interface CheckedWork<T> {

        T run() throws Throwable;
    }
}
