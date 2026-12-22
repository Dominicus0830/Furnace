package com.velocitypowered.natives;

import java.io.Closeable;

/** 다 쓰면 닫아야 하는 것(예외 없이 닫힌다). */
public interface Disposable extends Closeable {
    @Override
    void close();
}
