package api.m2.movements.helpers;

import java.util.concurrent.atomic.AtomicBoolean;

public final class SingleExecution {

    private final AtomicBoolean running = new AtomicBoolean(false);

    public boolean runIfIdle(Runnable task) {
        if (!running.compareAndSet(false, true)) {
            return false;
        }
        try {
            task.run();
            return true;
        } finally {
            running.set(false);
        }
    }
}
