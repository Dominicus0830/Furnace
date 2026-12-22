package net.minecraft.server;

/** 서버 레지스트리 묶음의 층(Mojang 이름 shim). 바닐라와 같은 순서·이름이다. */
public enum RegistryLayer {
    STATIC,
    WORLDGEN,
    DIMENSIONS,
    RELOADABLE
}
