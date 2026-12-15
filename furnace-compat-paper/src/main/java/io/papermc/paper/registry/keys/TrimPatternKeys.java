// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.1 TrimPatternKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class TrimPatternKeys {

    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> BOLT = create(Key.key("bolt"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> COAST = create(Key.key("coast"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> DUNE = create(Key.key("dune"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> EYE = create(Key.key("eye"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> FLOW = create(Key.key("flow"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> HOST = create(Key.key("host"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> RAISER = create(Key.key("raiser"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> RIB = create(Key.key("rib"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> SENTRY = create(Key.key("sentry"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> SHAPER = create(Key.key("shaper"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> SILENCE = create(Key.key("silence"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> SNOUT = create(Key.key("snout"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> SPIRE = create(Key.key("spire"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> TIDE = create(Key.key("tide"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> VEX = create(Key.key("vex"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> WARD = create(Key.key("ward"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> WAYFINDER = create(Key.key("wayfinder"));
    public static final TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> WILD = create(Key.key("wild"));

    public static TypedKey<org.bukkit.inventory.meta.trim.TrimPattern> create(final Key key) {
        return TypedKey.create(RegistryKey.TRIM_PATTERN, key);
    }

    private TrimPatternKeys() {
    }
}
