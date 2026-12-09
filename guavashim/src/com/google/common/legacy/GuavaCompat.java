package com.google.common.legacy;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.google.common.base.Function;
import com.google.common.collect.Iterators;
import com.google.common.collect.UnmodifiableIterator;
import com.google.common.util.concurrent.AsyncFunction;
import com.google.common.util.concurrent.CheckedFuture;
import com.google.common.util.concurrent.ForwardingListenableFuture;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.MoreExecutors;

/**
 * Guava 17 methods that modern Guava removed. The Java agent redirects old call sites here
 * (Minecraft 1.8.9, Forge and mods), so the game can run on current Guava.
 */
public final class GuavaCompat {
    private GuavaCompat() {}

    private static Executor direct() {
        return MoreExecutors.directExecutor();
    }

    // Futures: the executor argument became mandatory in Guava 26.

    public static <V> void addCallback(ListenableFuture<V> future, FutureCallback<? super V> callback) {
        Futures.addCallback(future, callback, direct());
    }

    public static <I, O> ListenableFuture<O> transform(ListenableFuture<I> input, Function<? super I, ? extends O> f) {
        return Futures.transform(input, f, direct());
    }

    public static <I, O> ListenableFuture<O> transform(ListenableFuture<I> input, AsyncFunction<? super I, ? extends O> f) {
        return Futures.transformAsync(input, f, direct());
    }

    // CheckedFuture: removed in Guava 28.

    public static <V, X extends Exception> CheckedFuture<V, X> immediateFailedCheckedFuture(X exception) {
        return new FailedCheckedFuture<V, X>(exception);
    }

    public static <V, X extends Exception> CheckedFuture<V, X> immediateCheckedFuture(V value) {
        return new DoneCheckedFuture<V, X>(Futures.immediateFuture(value));
    }

    // Misc removals.

    public static <T> UnmodifiableIterator<T> emptyIterator() {
        return Iterators.<T>forArray();
    }

    public static ListeningExecutorService sameThreadExecutor() {
        return MoreExecutors.newDirectExecutorService();
    }

    private static class DoneCheckedFuture<V, X extends Exception> extends ForwardingListenableFuture.SimpleForwardingListenableFuture<V>
            implements CheckedFuture<V, X> {
        DoneCheckedFuture(ListenableFuture<V> delegate) {
            super(delegate);
        }

        @Override
        public V checkedGet() throws X {
            try {
                return get();
            } catch (InterruptedException | ExecutionException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public V checkedGet(long timeout, TimeUnit unit) throws TimeoutException, X {
            try {
                return get(timeout, unit);
            } catch (InterruptedException | ExecutionException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static final class FailedCheckedFuture<V, X extends Exception> extends DoneCheckedFuture<V, X> {
        private final X exception;

        FailedCheckedFuture(X exception) {
            super(Futures.<V>immediateFailedFuture(exception));
            this.exception = exception;
        }

        @Override
        public V checkedGet() throws X {
            throw exception;
        }

        @Override
        public V checkedGet(long timeout, TimeUnit unit) throws X {
            throw exception;
        }
    }
}
