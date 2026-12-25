package net.minecraft.util.context;

import net.minecraft.resources.ResourceLocation;

/** 전리품 매개변수 키(바닐라 {@code ContextKey} — 이름만 가진다. 비교는 객체 동일성이다). */
class ContextKey {

    private final ResourceLocation name;

    public ContextKey(ResourceLocation name) { this.name = name; }

    public static <T> ContextKey<T> vanilla(String name) { return new ContextKey<>(ResourceLocation.withDefaultNamespace(name)); }

    public ResourceLocation name() { return name; }

    @Override
    public String toString() { return "<parameter " + name + ">"; }
}
