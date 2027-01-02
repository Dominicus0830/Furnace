#!/usr/bin/env python3
"""H4 묶음 C: Bukkit 값 형(Sound·Particle·block.Biome·Art·attribute.Attribute·Fluid·potion.PotionType)을 Furnace 1.21.4 데이터에서 만든다.

  python3 tools/compat/gen-bukkit-values.py

1.21.4 Paper 처럼 Sound·Biome·Art·Attribute·Fluid 는 OldEnum 을 잇는 인터페이스이고 상수 객체는 org.bukkit.craftbukkit 의 Craft 클래스다(같이 만든다).
Particle·PotionType 은 enum 이다. 상수 이름은 레지스트리 키를 대문자로 하고 '.' 을 '_' 로 한 것(entity.player.levelup → ENTITY_PLAYER_LEVELUP).
선언 순서(ordinal)는 Paper 1.21.4 과 같다(bukkit-value-order-1.21.8.txt, Particle·PotionType 은 아래 순서표). 키·값은 데이터에서 온다.
데이터가 바뀌면 다시 돌려 커밋한다. 호환 시험(BukkitValueTypesTest)이 어긋남을 잡는다.
"""
import os
import re

here = os.path.dirname(os.path.abspath(__file__))
repo = os.path.join(here, "..", "..")
res = os.path.join(repo, "furnace-server", "src", "main", "resources")
src = os.path.join(repo, "furnace-compat-paper", "src", "main", "java")
HEADER = "// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.\n"


def builtin(registry):
    out = []
    with open(os.path.join(res, "registries", "builtin-1.21.8.txt"), encoding="utf-8") as f:
        for line in f:
            p = line.split()
            if len(p) == 2 and p[0] == registry and p[1].startswith("minecraft:"):
                out.append(p[1][len("minecraft:"):])
    return out


def lines(rel):
    with open(os.path.join(res, rel), encoding="utf-8") as f:
        return [l.strip() for l in f if l.strip() and not l.startswith("#")]


def write(rel, text):
    p = os.path.join(src, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def const(key):
    return key.upper().replace(".", "_")


# ------------------------------------------------------------------ 1.21.4 부터 인터페이스인 값 형(Sound·Biome·Art·Attribute·Fluid)
# Paper 처럼 org.bukkit 형은 OldEnum 을 잇는 인터페이스이고, 상수 객체는 org.bukkit.craftbukkit 의 Craft 클래스다. 상수 순서(=ordinal)는
# Paper 1.21.4 선언 순서(bukkit-value-order-1.21.8.txt), 키는 서버 레지스트리다.
ORDER = {}
for l_ in open(os.path.join(here, "bukkit-value-order-1.21.8.txt"), encoding="utf-8"):
    if l_.strip() and not l_.startswith("#"):
        t_, n_ = l_.split()
        ORDER.setdefault(t_, []).append(n_)


def ordered(type_name, keys, extra=()):
    """Paper 순서의 (상수 이름, 키). 레지스트리 키와 Paper 상수가 정확히 같아야 한다."""
    by_name = {const(k): k for k in keys}
    by_name.update({const(k): k for k in extra})
    assert set(by_name) == set(ORDER[type_name]), (type_name, set(by_name) ^ set(ORDER[type_name]))
    return [(n, by_name[n]) for n in ORDER[type_name]]


def craft_value(craft, iface, nms, getter, extra=""):
    """Paper 의 Craft 값 클래스: 상수마다 객체 하나가 키·순서를 갖고, 바닐라 값은 처음 물을 때 찾는다."""
    pkg, name = craft.rsplit(".", 1)
    simple = iface.rsplit(".", 1)[1]
    text = """// @I@ 의 상수 객체(Paper 처럼 @I@ 가 인터페이스라 Craft 클래스가 값이다).
package @PKG@;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.NamespacedKey;
import @IFACE@;

public class @C@ extends io.papermc.paper.util.OldEnumHolderable<@I@, @NMS@> implements @I@ {

    private static final Map<String, @I@> BY_NAME = new LinkedHashMap<>();
    private static final Map<NamespacedKey, @I@> BY_KEY = new LinkedHashMap<>();

    private final NamespacedKey key;
    private final String name;
    private final int ordinal;
    private @NMS@ handle;

    private @C@(NamespacedKey key, @NMS@ handle) {
        this.key = key;
        this.handle = handle;
        this.name = key.getKey().toUpperCase(Locale.ROOT).replace('.', '_');
        this.ordinal = BY_NAME.size();
    }

    /** 인터페이스 상수를 만드는 자리(선언 순서대로 한 번씩). */
    public static @I@ create(String path) {
        @C@ value = new @C@(NamespacedKey.minecraft(path), null);
        BY_NAME.put(value.name, value);
        BY_KEY.put(value.key, value);
        return value;
    }

    /** 상수는 인터페이스가 초기화될 때 만들어진다. */
    private static void ensureLoaded() {
        try {
            Class.forName("@IFACE@", true, @C@.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    public static @I@ valueOf(String name) {
        ensureLoaded();
        java.util.Objects.requireNonNull(name, "Name is null");
        @I@ value = BY_NAME.get(name);
        if (value == null) throw new IllegalArgumentException("No @I@ found with the name " + name);
        return value;
    }

    public static @I@[] values() {
        ensureLoaded();
        return BY_NAME.values().toArray(new @I@[0]);
    }

    /** 키로 찾기(없으면 null). */
    public static @I@ byKey(NamespacedKey key) {
        ensureLoaded();
        return key == null ? null : BY_KEY.get(key);
    }
@EXTRA@
    @Override
    public @NMS@ getHandle() {
        if (handle == null) {
@GET@
        }
        return handle;
    }

    @Override
    public net.minecraft.core.Holder<@NMS@> getHolder() { return net.minecraft.core.Holder.direct(getHandle()); }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public String name() { return name; }

    @Override
    public int ordinal() { return ordinal; }

    @Override
    public String toString() { return name; }
}
"""
    for k, v in (("@EXTRA@", extra), ("@GET@", getter), ("@IFACE@", iface), ("@NMS@", nms), ("@PKG@", pkg), ("@C@", name), ("@I@", simple)):
        text = text.replace(k, v)
    write(craft.replace(".", "/") + ".java", HEADER + text)


def looked_up(registry):
    return ("            handle = net.minecraft.core.registries.BuiltInRegistries.%s\n"
            "                    .getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(key.getNamespace(), key.getKey())).orElseThrow();" % registry)


def not_linked(craft):
    return ('            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("%s#getHandle", "not linked to the server registry value yet");' % craft)


def old_enum(rel, type_name, craft, keys, doc, extends, imports="", members="", extra=()):
    """rel 인터페이스와 그 Craft 클래스(craft = 'org.bukkit.craftbukkit.CraftSound')를 쓴다."""
    pkg = rel[:-5].rsplit("/", 1)[0].replace("/", ".")
    pairs = ordered(type_name, keys, extra)
    body = "".join('    %s %s = %s.create("%s");\n' % (type_name, n, craft, k) for n, k in pairs)
    write(rel, HEADER + """// %s
package %s;

%spublic interface %s extends org.bukkit.util.OldEnum<%s>, %s {

%s
    /** 이름(상수 이름)으로 찾는다. 없으면 IllegalArgumentException, null 은 NullPointerException(열거형과 같다). */
    static %s valueOf(String name) { return %s.valueOf(name); }

    /** 선언 순서의 새 배열. */
    static %s[] values() { return %s.values(); }
%s}
""" % (doc % len(pairs), pkg, imports, type_name, type_name, extends, body, type_name, craft, type_name, craft, members))


old_enum("org/bukkit/Sound.java", "Sound", "org.bukkit.craftbukkit.CraftSound", builtin("minecraft:sound_event"),
         "sound_event 레지스트리 1.21.4 의 %d 종.", "org.bukkit.Keyed, net.kyori.adventure.sound.Sound.Type",
         members="""
    /** adventure 소리 키. */
    @Override
    default net.kyori.adventure.key.Key key() { return getKey(); }

    /** 호환 모듈 전용 — 키로 찾기(없으면 null). */
    static Sound byKey(org.bukkit.NamespacedKey key) {
        if (key == null) return null;
        values();   // 상수를 먼저 만든다
        return org.bukkit.craftbukkit.CraftSound.byKey(key);
    }
""")

old_enum("org/bukkit/Fluid.java", "Fluid", "org.bukkit.craftbukkit.CraftFluid", builtin("minecraft:fluid"),
         "fluid 레지스트리 1.21.4 의 %d 종.", "org.bukkit.Keyed")

# ------------------------------------------------------------------ Particle
particles = [l[len("minecraft:"):] for l in lines("registries/particle_types-1.21.8.txt")]
DATA = {
    "block": "org.bukkit.block.data.BlockData.class", "block_marker": "org.bukkit.block.data.BlockData.class",
    "falling_dust": "org.bukkit.block.data.BlockData.class", "dust_pillar": "org.bukkit.block.data.BlockData.class",
    "block_crumble": "org.bukkit.block.data.BlockData.class", "trail": "Trail.class",
    "dust": "DustOptions.class", "dust_color_transition": "DustTransition.class", "entity_effect": "Color.class", "tinted_leaves": "Color.class",
    "item": "org.bukkit.inventory.ItemStack.class", "vibration": "Vibration.class", "sculk_charge": "Float.class",
    "shriek": "Integer.class",
}
for k in DATA:
    assert k in particles, k
# 1.21.1 Bukkit Particle 의 상수 순서(옛 Bukkit 순서에 새 입자를 이은 것 — 레지스트리 순서와 다르다). ordinal·values() 가 같아야 한다.
PARTICLE_ORDER = """poof explosion explosion_emitter firework bubble splash fishing underwater crit enchanted_hit smoke large_smoke effect
instant_effect entity_effect witch dripping_water dripping_lava angry_villager happy_villager mycelium note portal
enchant flame lava cloud dust item_snowball item_slime heart item block rain elder_guardian dragon_breath end_rod
damage_indicator sweep_attack falling_dust totem_of_undying spit squid_ink bubble_pop current_down bubble_column_up
nautilus dolphin sneeze campfire_cosy_smoke campfire_signal_smoke composter flash falling_lava landing_lava
falling_water dripping_honey falling_honey landing_honey falling_nectar soul_fire_flame ash crimson_spore warped_spore
soul dripping_obsidian_tear falling_obsidian_tear landing_obsidian_tear reverse_portal white_ash dust_color_transition
vibration falling_spore_blossom spore_blossom_air small_flame snowflake dripping_dripstone_lava falling_dripstone_lava
dripping_dripstone_water falling_dripstone_water glow_squid_ink glow wax_on wax_off electric_spark scrape sonic_boom
sculk_soul sculk_charge sculk_charge_pop shriek cherry_leaves pale_oak_leaves tinted_leaves egg_crack dust_plume white_smoke gust small_gust
gust_emitter_large gust_emitter_small trial_spawner_detection trial_spawner_detection_ominous vault_connection
infested item_cobweb dust_pillar block_crumble firefly trail ominous_spawning raid_omen trial_omen block_marker""".split()
assert sorted(PARTICLE_ORDER) == sorted(particles), set(PARTICLE_ORDER) ^ set(particles)
particles = PARTICLE_ORDER
body = ",\n".join('    %s("%s", %s)' % (const(k), k, DATA.get(k, "Void.class")) for k in particles)
write("org/bukkit/Particle.java", HEADER + """// particle_type 레지스트리 1.21.4 의 %d 종(순서는 1.21.4 Bukkit 과 같다 — 레지스트리 순서가 아니다). 상수 이름은 키를 대문자로 한 것(1.20.5 이후 Bukkit 과 같다).
// 옛 이름(REDSTONE·EXPLOSION_NORMAL …)은 Paper 처럼 클래스를 올릴 때 바꿔 준다(compat.nms.ApiRenames).
package org.bukkit;

import java.util.HashMap;
import java.util.Map;

public enum Particle implements Keyed {
%s;

    private static final Map<NamespacedKey, Particle> BY_KEY = new HashMap<>();

    static {
        for (Particle p : values()) BY_KEY.put(p.key, p);
    }

    private final NamespacedKey key;
    private final Class<?> dataType;

    Particle(String key, Class<?> dataType) {
        this.key = NamespacedKey.minecraft(key);
        this.dataType = dataType;
    }

    /** Paper: 이 입자로 새 {@link com.destroystokyo.paper.ParticleBuilder}. */
    public com.destroystokyo.paper.ParticleBuilder builder() { return new com.destroystokyo.paper.ParticleBuilder(this); }

    /** spawnParticle 의 data 로 받는 형(옵션이 없으면 Void). */
    public Class<?> getDataType() { return dataType; }

    @Override
    public NamespacedKey getKey() { return key; }

    /** 호환 모듈 전용 — 키로 찾기(없으면 null). */
    public static Particle byKey(NamespacedKey key) { return key == null ? null : BY_KEY.get(key); }

    /** dust 입자의 색과 크기. */
    public static class DustOptions {
        private final Color color;
        private final float size;

        public DustOptions(Color color, float size) {
            if (color == null) throw new IllegalArgumentException("color");
            this.color = color;
            this.size = size;
        }

        public Color getColor() { return color; }

        public float getSize() { return size; }
    }

    /** dust_color_transition 입자의 시작색·끝색과 크기. */
    public static class DustTransition extends DustOptions {
        private final Color toColor;

        public DustTransition(Color fromColor, Color toColor, float size) {
            super(fromColor, size);
            if (toColor == null) throw new IllegalArgumentException("toColor");
            this.toColor = toColor;
        }

        public Color getToColor() { return toColor; }
    }

    /** trail 입자가 향하는 곳·색·걸리는 틱 수. */
    public static class Trail {
        private final Location target;
        private final Color color;
        private final int duration;

        public Trail(Location target, Color color, int duration) {
            if (target == null) throw new IllegalArgumentException("target");
            if (color == null) throw new IllegalArgumentException("color");
            this.target = target;
            this.color = color;
            this.duration = duration;
        }

        public Location getTarget() { return target; }

        public Color getColor() { return color; }

        public int getDuration() { return duration; }
    }
}
""" % (len(particles), body))

biomes = [l.split()[1].split(":")[1] for l in lines("registries/1.21.8.txt") if l.startswith("minecraft:worldgen/biome ")]
old_enum("org/bukkit/block/Biome.java", "Biome", "org.bukkit.craftbukkit.block.CraftBiome", biomes,
         "worldgen/biome 1.21.4 의 %d 종(CUSTOM 포함).", "org.bukkit.Keyed, net.kyori.adventure.translation.Translatable",
         extra=("custom",), members="""
    /** 번역 키(biome.minecraft.plains). */
    @Override
    default String translationKey() { return "biome.minecraft." + getKey().getKey(); }

    /** 호환 모듈 전용 — 바닐라 키로 찾기(없으면 null, CUSTOM 은 키로 찾지 않는다). */
    static Biome byKey(org.bukkit.NamespacedKey key) {
        if (key == null) return null;
        values();   // 상수를 먼저 만든다
        return org.bukkit.craftbukkit.block.CraftBiome.byKey(key);
    }
""")

sizes = {}
for l_ in lines("entities/painting_variants-1.21.8.txt"):
    n_, w_, h_ = l_.split()[:3]
    sizes[n_] = (int(w_), int(h_))
art_members = """
    /** 가로 블록 수. */
    int getBlockWidth();

    /** 세로 블록 수. */
    int getBlockHeight();

    /** @deprecated 옛 번호(Paper 처럼 선언 순서). */
    @Deprecated
    int getId();

    default net.kyori.adventure.key.Key key() { return getKey(); }

    /** 그림 파일 이름(painting_variant 의 asset_id). */
    net.kyori.adventure.key.Key assetId();

    /** 제목(painting_variant 의 title). 없으면 null. */
    net.kyori.adventure.text.Component title();

    /** 작가(painting_variant 의 author). 없으면 null. */
    net.kyori.adventure.text.Component author();

    /** @deprecated 옛 번호로 찾기(없으면 null). */
    @Deprecated
    static Art getById(int id) {
        Art[] all = values();
        return id >= 0 && id < all.length ? all[id] : null;
    }

    /** 이름으로 찾기(대소문자·밑줄 무시, 없으면 null). */
    static Art getByName(String name) {
        if (name == null) throw new IllegalArgumentException("Name cannot be null");
        values();   // 상수를 먼저 만든다
        return org.bukkit.craftbukkit.CraftArt.byName(name);
    }
"""
assert sorted(const(n) for n in sizes) == sorted(ORDER["Art"])
old_enum("org/bukkit/Art.java", "Art", "org.bukkit.craftbukkit.CraftArt", list(sizes),
         "painting_variant 1.21.4 의 %d 종. 크기는 데이터 값.", "org.bukkit.Keyed", members=art_members)
old_enum("org/bukkit/attribute/Attribute.java", "Attribute", "org.bukkit.craftbukkit.attribute.CraftAttribute", builtin("minecraft:attribute"),
         "attribute 레지스트리 1.21.4 의 %d 종.", "org.bukkit.Keyed, org.bukkit.Translatable, net.kyori.adventure.translation.Translatable",
         members="""
    /** 번역 키(attribute.name.max_health). */
    @Override
    @Deprecated
    default String getTranslationKey() { return "attribute.name." + getKey().getKey(); }

    @Override
    default String translationKey() { return getTranslationKey(); }

    /** 호환 모듈 전용 — 키로 찾기(없으면 null). */
    static Attribute byKey(org.bukkit.NamespacedKey key) {
        if (key == null) return null;
        values();   // 상수를 먼저 만든다
        return org.bukkit.craftbukkit.attribute.CraftAttribute.byKey(key);
    }
""")

art_text = """
    @Override
    public net.kyori.adventure.key.Key assetId() { return key(); }

    @Override
    public net.kyori.adventure.text.Component title() {
        return net.kyori.adventure.text.Component.translatable("painting.minecraft." + key.getKey() + ".title", net.kyori.adventure.text.format.NamedTextColor.YELLOW);
    }

    /** 작가 칸이 없는 그림(데이터 값)은 null. */
    @Override
    public net.kyori.adventure.text.Component author() {
        return switch (key.getKey()) {
            case "earth", "fire", "water", "wind", "wither" -> null;
            default -> net.kyori.adventure.text.Component.translatable("painting.minecraft." + key.getKey() + ".author", net.kyori.adventure.text.format.NamedTextColor.GRAY);
        };
    }
"""

art_size = """
    /** 가로·세로 블록 수(painting_variant 1.21.4 데이터 값). */
    private int[] size() {
        return switch (key.getKey()) {
%s            default -> throw new IllegalStateException("unknown painting " + key);
        };
    }
""" % "".join('            case "%s" -> new int[] {%d, %d};\n' % (n, w, h) for n, (w, h) in sorted(sizes.items()))

craft_value("org.bukkit.craftbukkit.CraftSound", "org.bukkit.Sound", "net.minecraft.sounds.SoundEvent",
            looked_up("SOUND_EVENT"), '\n    /** ProtocolLib 소리 변환이 찾는 정적 메서드 넷(Paper). 레지스트리에 없으면 NoSuchElementException, null 은 IllegalArgumentException. */\n    public static Sound minecraftToBukkit(net.minecraft.sounds.SoundEvent minecraft) {\n        if (minecraft == null) throw new IllegalArgumentException();\n        net.minecraft.resources.ResourceLocation loc = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getResourceKey(minecraft).orElseThrow().location();\n        Sound bukkit = byKey(new NamespacedKey(loc.getNamespace(), loc.getPath()));\n        if (bukkit == null) throw new IllegalArgumentException();\n        return bukkit;\n    }\n\n    public static net.minecraft.sounds.SoundEvent bukkitToMinecraft(Sound bukkit) {\n        if (bukkit == null) throw new IllegalArgumentException();\n        NamespacedKey k = bukkit.getKey();\n        return net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT\n                .getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(k.getNamespace(), k.getKey())).orElseThrow();\n    }\n\n    public static net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> bukkitToMinecraftHolder(Sound bukkit) {\n        if (bukkit == null) throw new IllegalArgumentException();\n        if (net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(bukkitToMinecraft(bukkit))\n                instanceof net.minecraft.core.Holder.Reference<net.minecraft.sounds.SoundEvent> holder) return holder;\n        throw new IllegalArgumentException("No Reference holder found for " + bukkit\n                + ", this can happen if a plugin creates its own sound effect with out properly registering it.");\n    }\n\n    public static Sound minecraftHolderToBukkit(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> minecraft) {\n        if (minecraft == null) throw new IllegalArgumentException();\n        return minecraftToBukkit(minecraft.value());\n    }\n')
craft_value("org.bukkit.craftbukkit.CraftFluid", "org.bukkit.Fluid", "net.minecraft.world.level.material.Fluid", looked_up("FLUID"))
craft_value("org.bukkit.craftbukkit.block.CraftBiome", "org.bukkit.block.Biome", "net.minecraft.world.level.biome.Biome",
            not_linked("CraftBiome"))
craft_value("org.bukkit.craftbukkit.CraftArt", "org.bukkit.Art", "net.minecraft.world.entity.decoration.PaintingVariant",
            not_linked("CraftArt"), '\n    /** 가로 블록 수. */\n    @Override\n    public int getBlockWidth() { return size()[0]; }\n\n    /** 세로 블록 수. */\n    @Override\n    public int getBlockHeight() { return size()[1]; }\n\n    @Override\n    @Deprecated\n    public int getId() { return ordinal; }\n\n    /** 이름으로 찾기(대소문자·밑줄 무시, 없으면 null). */\n    public static Art byName(String name) {\n        String n = name.toLowerCase(Locale.ROOT).replace("_", "");\n        for (Art a : values()) if (a.getKey().getKey().replace("_", "").equals(n)) return a;\n        return null;\n    }\n' + art_text + art_size)
craft_value("org.bukkit.craftbukkit.attribute.CraftAttribute", "org.bukkit.attribute.Attribute",
            "net.minecraft.world.entity.ai.attributes.Attribute", looked_up("ATTRIBUTE"))

# ------------------------------------------------------------------ PotionType
potions = builtin("minecraft:potion")
table = {}
with open(os.path.join(repo, "furnace-server", "src", "main", "java", "org", "domi", "furnace", "server", "effect", "Potions.java"), encoding="utf-8") as f:
    for m in re.finditer(r'p\("([a-z_]+)"((?:, e\("[a-z_]+", \d+, \d+\))*)\);', f.read()):
        table[m.group(1)] = re.findall(r'e\("([a-z_]+)", (\d+), (\d+)\)', m.group(2))
assert list(table) == potions, (list(table), potions)


def effects_of(k):
    return ", ".join('new PotionEffect(PotionEffectType.%s, %s, %s, false, true, true)' % (e.upper(), d, a) for e, d, a in table[k])


# 1.21.1 Bukkit PotionType 의 상수 순서(TURTLE_MASTER 3종이 LUCK 뒤 — 레지스트리 순서와 다르다).
POTION_ORDER = """water mundane thick awkward night_vision long_night_vision invisibility long_invisibility leaping long_leaping
strong_leaping fire_resistance long_fire_resistance swiftness long_swiftness strong_swiftness slowness long_slowness
strong_slowness water_breathing long_water_breathing healing strong_healing harming strong_harming poison long_poison
strong_poison regeneration long_regeneration strong_regeneration strength long_strength strong_strength weakness
long_weakness luck turtle_master long_turtle_master strong_turtle_master slow_falling long_slow_falling wind_charged
weaving oozing infested""".split()
assert sorted(POTION_ORDER) == sorted(potions), set(POTION_ORDER) ^ set(potions)
body = ",\n".join('    %s("%s", %s, %s, List.of(%s))' % (
    const(k), k,
    "true" if ("strong_" + k) in potions else "false",
    "true" if ("long_" + k) in potions else "false",
    effects_of(k)) for k in POTION_ORDER)
write("org/bukkit/potion/PotionType.java", HEADER + """// potion 레지스트리 1.21.1 의 %d 종(순서는 1.21.1 Bukkit 과 같다). 효과·지속·단계는 서버 effect.Potions(바닐라 표)에서 가져왔다.
// 1.20.5 이후 Bukkit 처럼 강화·연장 판(STRONG_·LONG_)은 따로 있는 상수다. 옛 이름(JUMP·SPEED·REGEN …)은 ApiRenames 가 바꿔 준다.
package org.bukkit.potion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;

public enum PotionType implements Keyed {
%s;

    private static final Map<NamespacedKey, PotionType> BY_KEY = new HashMap<>();

    static {
        for (PotionType t : values()) BY_KEY.put(t.key, t);
    }

    private final NamespacedKey key;
    private final boolean upgradeable;
    private final boolean extendable;
    private final List<PotionEffect> effects;

    PotionType(String key, boolean upgradeable, boolean extendable, List<PotionEffect> effects) {
        this.key = NamespacedKey.minecraft(key);
        this.upgradeable = upgradeable;
        this.extendable = extendable;
        this.effects = effects;
    }

    /** @deprecated 첫 효과의 종류(효과가 없으면 null). */
    @Deprecated
    public PotionEffectType getEffectType() { return effects.isEmpty() ? null : effects.get(0).getType(); }

    /** 이 물약이 거는 효과(바꿀 수 없는 목록). */
    public List<PotionEffect> getPotionEffects() { return effects; }

    /** @deprecated 첫 효과가 즉시 효과인가. */
    @Deprecated
    public boolean isInstant() { return !effects.isEmpty() && effects.get(0).getType().isInstant(); }

    /** 강화 판(STRONG_ 이름)이 있는가. */
    public boolean isUpgradeable() { return upgradeable; }

    /** 연장 판(LONG_ 이름)이 있는가. */
    public boolean isExtendable() { return extendable; }

    /** 강화 판이 있으면 2, 아니면 1. */
    public int getMaxLevel() { return upgradeable ? 2 : 1; }

    /** Paper 내부 값(PotionType 안 중첩 인터페이스, UnsafeValues#getInternalPotionData 가 돌려준다). */
    public interface InternalPotionData {
        PotionEffectType getEffectType();

        List<PotionEffect> getPotionEffects();

        boolean isInstant();

        boolean isUpgradeable();

        boolean isExtendable();

        int getMaxLevel();
    }

    @Override
    public NamespacedKey getKey() { return key; }

    /** @deprecated 그 효과를 첫 효과로 거는 첫 물약 종류(null 이면 WATER, 없으면 null). */
    @Deprecated
    public static PotionType getByEffect(PotionEffectType effectType) {
        if (effectType == null) return WATER;
        for (PotionType t : values()) if (effectType.equals(t.getEffectType())) return t;
        return null;
    }

    /** 호환 모듈 전용 — 키로 찾기(없으면 null). */
    public static PotionType byKey(NamespacedKey key) { return key == null ? null : BY_KEY.get(key); }
}
""" % (len(potions), body))

print("values ok", len(particles), len(potions))
