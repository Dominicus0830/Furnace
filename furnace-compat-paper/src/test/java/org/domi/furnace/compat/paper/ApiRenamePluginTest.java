package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.compat.paper.fixtures.WiringProbe;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 옛 Bukkit 이름으로 컴파일된 플러그인이 1.20.1 Paper 처럼 켜진다. 컴파일할 때만 옛 모양의 가짜 형을 쓰고 jar 에는 넣지 않는다. */
class ApiRenamePluginTest {

    private static final String YML = """
            name: OldNames
            version: '1'
            main: on.OldNames
            api-version: '1.13'
            """;

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { WiringProbe.reset(); }

    private static final String OLD_VALUES = """
            package on;
            import org.bukkit.Particle;
            import org.bukkit.block.Biome;
            import org.bukkit.enchantments.Enchantment;
            import org.bukkit.entity.EntityType;
            import org.bukkit.potion.PotionEffectType;
            import org.bukkit.potion.PotionType;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.WiringProbe;
            public final class OldNames extends JavaPlugin {
                @Override public void onEnable() {
                    try {
                        WiringProbe.LOG.add("particle=" + Particle.REDSTONE.name() + "," + Particle.valueOf("VILLAGER_HAPPY").name());
                        WiringProbe.LOG.add("biome=" + Biome.NETHER.name() + "," + Biome.valueOf("MOUNTAINS").name());
                        WiringProbe.LOG.add("entity=" + EntityType.DROPPED_ITEM.name() + "," + EntityType.valueOf("PIG_ZOMBIE").name());
                        WiringProbe.LOG.add("potion=" + PotionType.INSTANT_HEAL.name() + "," + PotionType.valueOf("REGEN").name());
                        WiringProbe.LOG.add("ench=" + Enchantment.DAMAGE_ALL.getKey() + "," + Enchantment.DURABILITY.getKey());
                        WiringProbe.LOG.add("effect=" + PotionEffectType.INCREASE_DAMAGE.getKey());
                        WiringProbe.LOG.add("byName=" + PotionEffectType.getByName("slow").getKey() + "," + Enchantment.getByName("DAMAGE_ALL").getKey());
                        WiringProbe.LOG.add("attr=" + org.bukkit.attribute.Attribute.HORSE_JUMP_STRENGTH.name() + "," + org.bukkit.attribute.Attribute.valueOf("HORSE_JUMP_STRENGTH").name());
                        WiringProbe.LOG.add("lower=" + Particle.valueOf("redstone").name());
                        switch (Particle.valueOf("SPELL_MOB")) {
                            case SPELL_MOB -> WiringProbe.LOG.add("switch=ok");
                            default -> WiringProbe.LOG.add("switch=other");
                        }
                    } catch (Throwable t) { WiringProbe.failure = t; }
                }
            }
            """;

    /** 컴파일할 때만 쓰는 옛 이름 형들(jar 에는 넣지 않는다). */
    private static final Map<String, String> OLD_TYPES = Map.of(
            "org.bukkit.Particle", """
                    package org.bukkit;
                    public enum Particle implements Keyed { REDSTONE, VILLAGER_HAPPY, SPELL_MOB; public NamespacedKey getKey() { return null; } }
                    """,
            "org.bukkit.block.Biome", "package org.bukkit.block; public enum Biome { NETHER, MOUNTAINS }",
            "org.bukkit.entity.EntityType", "package org.bukkit.entity; public enum EntityType { DROPPED_ITEM, PIG_ZOMBIE }",
            "org.bukkit.potion.PotionType", "package org.bukkit.potion; public enum PotionType { INSTANT_HEAL, REGEN }",
            "org.bukkit.attribute.Attribute", "package org.bukkit.attribute; public enum Attribute { HORSE_JUMP_STRENGTH }",
            "org.bukkit.enchantments.Enchantment", """
                    package org.bukkit.enchantments;
                    public abstract class Enchantment implements org.bukkit.Keyed {
                        public static final Enchantment DAMAGE_ALL = null, DURABILITY = null;
                        public static Enchantment getByName(String n) { return null; }
                    }
                    """,
            "org.bukkit.potion.PotionEffectType", """
                    package org.bukkit.potion;
                    public abstract class PotionEffectType implements org.bukkit.Keyed {
                        public static final PotionEffectType INCREASE_DAMAGE = null;
                        public static PotionEffectType getByName(String n) { return null; }
                    }
                    """);

    @Test
    void oldValueTypeNamesResolveLikePaper() throws Exception {
        java.util.Map<String, String> sources = new java.util.HashMap<>(OLD_TYPES);
        sources.put("on.OldNames", OLD_VALUES);
        Path jar = JarCompiler.jar(tmp.resolve("values.jar"), YML, sources, OLD_TYPES.keySet());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            assertNull(WiringProbe.failure, () -> "onEnable 이 던졌다: " + WiringProbe.failure);
            var log = WiringProbe.LOG;
            assertTrue(log.contains("particle=REDSTONE,VILLAGER_HAPPY"), log.toString());
            assertTrue(log.contains("biome=NETHER_WASTES,WINDSWEPT_HILLS"), log.toString());
            assertTrue(log.contains("entity=DROPPED_ITEM,ZOMBIFIED_PIGLIN"), log.toString());
            assertTrue(log.contains("potion=INSTANT_HEAL,REGEN"), log.toString());
            assertTrue(log.contains("ench=minecraft:sharpness,minecraft:unbreaking"), log.toString());
            assertTrue(log.contains("effect=minecraft:strength"), log.toString());
            assertTrue(log.contains("byName=minecraft:slowness,minecraft:sharpness"), log.toString());
            assertTrue(log.contains("attr=HORSE_JUMP_STRENGTH,HORSE_JUMP_STRENGTH"), log.toString());
            assertTrue(log.contains("lower=REDSTONE"), log.toString());
            assertTrue(log.contains("switch=ok"), log.toString());
        }
    }
}
