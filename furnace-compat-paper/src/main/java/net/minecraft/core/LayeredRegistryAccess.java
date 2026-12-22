package net.minecraft.core;

import java.util.List;

/**
 * 층으로 쌓은 레지스트리 묶음(Mojang 이름 shim). {@code MinecraftServer#registries()} 가 돌려준다.
 * Furnace 는 레지스트리를 한 덩어리({@link RegistryAccess#SERVER})로 가지므로 어느 층을 달라고 해도 그 덩어리를 준다 —
 * 층마다 따로 거르는 일(로딩 중 아직 없는 층)은 하지 않는다.
 */
public class LayeredRegistryAccess<T> {

    public LayeredRegistryAccess(List<T> keys) {}

    /** 모든 층을 합친 묶음. */
    public RegistryAccess.Frozen compositeAccess() { return RegistryAccess.SERVER; }

    public RegistryAccess.Frozen getLayer(T layer) { return RegistryAccess.SERVER; }

    public RegistryAccess.Frozen getAccessForLoading(T layer) { return RegistryAccess.SERVER; }

    public RegistryAccess.Frozen getAccessFrom(T layer) { return RegistryAccess.SERVER; }
}
