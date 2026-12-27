package com.destroystokyo.paper.util;

import org.jetbrains.annotations.NotNull;

import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class SneakyThrow {

    public static void sneaky(@NotNull Throwable exception) {
        SneakyThrow.<RuntimeException>throwSneaky(exception);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> void throwSneaky(final Throwable exception) throws T {
        throw (T) exception;
    }

}
