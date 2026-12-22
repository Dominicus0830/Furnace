package com.velocitypowered.natives.util;

import java.util.function.Supplier;

/** 고른 구현 하나를 주는 손잡이(Paper 는 플랫폼에 맞는 네이티브를 고른다 — 여기는 자바 구현 하나). */
public final class NativeCodeLoader<T> implements Supplier<T> {

    private final String name;
    private final T selected;

    NativeCodeLoader(String name, T selected) {
        this.name = name;
        this.selected = selected;
    }

    @Override
    public T get() { return selected; }

    public String getLoadedVariant() { return name; }
}
