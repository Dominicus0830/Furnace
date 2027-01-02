// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.4 PaintingVariantKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class PaintingVariantKeys {

    public static final TypedKey<org.bukkit.Art> ALBAN = create(Key.key("alban"));
    public static final TypedKey<org.bukkit.Art> AZTEC = create(Key.key("aztec"));
    public static final TypedKey<org.bukkit.Art> AZTEC2 = create(Key.key("aztec2"));
    public static final TypedKey<org.bukkit.Art> BACKYARD = create(Key.key("backyard"));
    public static final TypedKey<org.bukkit.Art> BAROQUE = create(Key.key("baroque"));
    public static final TypedKey<org.bukkit.Art> BOMB = create(Key.key("bomb"));
    public static final TypedKey<org.bukkit.Art> BOUQUET = create(Key.key("bouquet"));
    public static final TypedKey<org.bukkit.Art> BURNING_SKULL = create(Key.key("burning_skull"));
    public static final TypedKey<org.bukkit.Art> BUST = create(Key.key("bust"));
    public static final TypedKey<org.bukkit.Art> CAVEBIRD = create(Key.key("cavebird"));
    public static final TypedKey<org.bukkit.Art> CHANGING = create(Key.key("changing"));
    public static final TypedKey<org.bukkit.Art> COTAN = create(Key.key("cotan"));
    public static final TypedKey<org.bukkit.Art> COURBET = create(Key.key("courbet"));
    public static final TypedKey<org.bukkit.Art> CREEBET = create(Key.key("creebet"));
    public static final TypedKey<org.bukkit.Art> DENNIS = create(Key.key("dennis"));
    public static final TypedKey<org.bukkit.Art> DONKEY_KONG = create(Key.key("donkey_kong"));
    public static final TypedKey<org.bukkit.Art> EARTH = create(Key.key("earth"));
    public static final TypedKey<org.bukkit.Art> ENDBOSS = create(Key.key("endboss"));
    public static final TypedKey<org.bukkit.Art> FERN = create(Key.key("fern"));
    public static final TypedKey<org.bukkit.Art> FIGHTERS = create(Key.key("fighters"));
    public static final TypedKey<org.bukkit.Art> FINDING = create(Key.key("finding"));
    public static final TypedKey<org.bukkit.Art> FIRE = create(Key.key("fire"));
    public static final TypedKey<org.bukkit.Art> GRAHAM = create(Key.key("graham"));
    public static final TypedKey<org.bukkit.Art> HUMBLE = create(Key.key("humble"));
    public static final TypedKey<org.bukkit.Art> KEBAB = create(Key.key("kebab"));
    public static final TypedKey<org.bukkit.Art> LOWMIST = create(Key.key("lowmist"));
    public static final TypedKey<org.bukkit.Art> MATCH = create(Key.key("match"));
    public static final TypedKey<org.bukkit.Art> MEDITATIVE = create(Key.key("meditative"));
    public static final TypedKey<org.bukkit.Art> ORB = create(Key.key("orb"));
    public static final TypedKey<org.bukkit.Art> OWLEMONS = create(Key.key("owlemons"));
    public static final TypedKey<org.bukkit.Art> PASSAGE = create(Key.key("passage"));
    public static final TypedKey<org.bukkit.Art> PIGSCENE = create(Key.key("pigscene"));
    public static final TypedKey<org.bukkit.Art> PLANT = create(Key.key("plant"));
    public static final TypedKey<org.bukkit.Art> POINTER = create(Key.key("pointer"));
    public static final TypedKey<org.bukkit.Art> POND = create(Key.key("pond"));
    public static final TypedKey<org.bukkit.Art> POOL = create(Key.key("pool"));
    public static final TypedKey<org.bukkit.Art> PRAIRIE_RIDE = create(Key.key("prairie_ride"));
    public static final TypedKey<org.bukkit.Art> SEA = create(Key.key("sea"));
    public static final TypedKey<org.bukkit.Art> SKELETON = create(Key.key("skeleton"));
    public static final TypedKey<org.bukkit.Art> SKULL_AND_ROSES = create(Key.key("skull_and_roses"));
    public static final TypedKey<org.bukkit.Art> STAGE = create(Key.key("stage"));
    public static final TypedKey<org.bukkit.Art> SUNFLOWERS = create(Key.key("sunflowers"));
    public static final TypedKey<org.bukkit.Art> SUNSET = create(Key.key("sunset"));
    public static final TypedKey<org.bukkit.Art> TIDES = create(Key.key("tides"));
    public static final TypedKey<org.bukkit.Art> UNPACKED = create(Key.key("unpacked"));
    public static final TypedKey<org.bukkit.Art> VOID = create(Key.key("void"));
    public static final TypedKey<org.bukkit.Art> WANDERER = create(Key.key("wanderer"));
    public static final TypedKey<org.bukkit.Art> WASTELAND = create(Key.key("wasteland"));
    public static final TypedKey<org.bukkit.Art> WATER = create(Key.key("water"));
    public static final TypedKey<org.bukkit.Art> WIND = create(Key.key("wind"));
    public static final TypedKey<org.bukkit.Art> WITHER = create(Key.key("wither"));

    public static TypedKey<org.bukkit.Art> create(final Key key) {
        return TypedKey.create(RegistryKey.PAINTING_VARIANT, key);
    }

    private PaintingVariantKeys() {
    }
}
