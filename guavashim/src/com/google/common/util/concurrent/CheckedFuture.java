package com.google.common.util.concurrent;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Guava's CheckedFuture (removed in Guava 28), kept for Minecraft 1.8.9 and mods built against Guava 17.
 * Same shape as the original interface.
 */
public interface CheckedFuture<V, X extends Exception> extends ListenableFuture<V> {
    V checkedGet() throws X;

    V checkedGet(long timeout, TimeUnit unit) throws TimeoutException, X;
}
