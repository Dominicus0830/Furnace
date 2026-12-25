// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 FluidTagKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;

public final class FluidTagKeys {

    public static final TagKey<org.bukkit.Fluid> LAVA = create(Key.key("lava"));
    public static final TagKey<org.bukkit.Fluid> WATER = create(Key.key("water"));

    public static TagKey<org.bukkit.Fluid> create(final Key key) {
        return TagKey.create(RegistryKey.FLUID, key);
    }

    private FluidTagKeys() {
    }
}
