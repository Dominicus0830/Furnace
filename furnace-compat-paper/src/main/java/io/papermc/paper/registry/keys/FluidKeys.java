// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 FluidKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class FluidKeys {

    public static final TypedKey<org.bukkit.Fluid> EMPTY = create(Key.key("empty"));
    public static final TypedKey<org.bukkit.Fluid> FLOWING_LAVA = create(Key.key("flowing_lava"));
    public static final TypedKey<org.bukkit.Fluid> FLOWING_WATER = create(Key.key("flowing_water"));
    public static final TypedKey<org.bukkit.Fluid> LAVA = create(Key.key("lava"));
    public static final TypedKey<org.bukkit.Fluid> WATER = create(Key.key("water"));

    private static TypedKey<org.bukkit.Fluid> create(final Key key) {
        return TypedKey.create(RegistryKey.FLUID, key);
    }

    private FluidKeys() {
    }
}
