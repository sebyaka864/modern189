package dev.modern189.boot;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;

/**
 * Java's shared background threads (CompletableFuture, parallel streams). Since Java 9 they get the system class loader, in
 * which a mod's own classes are not found by name; here they take the one of the thread that needed them, as in Java 8.
 */
public final class PoolThreads implements ForkJoinPool.ForkJoinWorkerThreadFactory {
    @Override
    public ForkJoinWorkerThread newThread(ForkJoinPool pool) {
        return new ForkJoinWorkerThread(pool) {
        };
    }
}
