// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 TrimMaterialKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class TrimMaterialKeys {

    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> AMETHYST = create(Key.key("amethyst"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> COPPER = create(Key.key("copper"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> DIAMOND = create(Key.key("diamond"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> EMERALD = create(Key.key("emerald"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> GOLD = create(Key.key("gold"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> IRON = create(Key.key("iron"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> LAPIS = create(Key.key("lapis"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> NETHERITE = create(Key.key("netherite"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> QUARTZ = create(Key.key("quartz"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> REDSTONE = create(Key.key("redstone"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> RESIN = create(Key.key("resin"));

    public static TypedKey<org.bukkit.inventory.meta.trim.TrimMaterial> create(final Key key) {
        return TypedKey.create(RegistryKey.TRIM_MATERIAL, key);
    }

    private TrimMaterialKeys() {
    }
}
