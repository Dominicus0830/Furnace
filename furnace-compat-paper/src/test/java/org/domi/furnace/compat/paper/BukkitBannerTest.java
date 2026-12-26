package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.Banner;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** T-141 E9: 현수막 상태(Paper CraftBanner)·무늬 종류(PatternType)·무늬(Pattern 직렬화). 값은 Paper 1.20.1. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitBannerTest {

    FurnaceTestServer server;
    BlockPos pos;
    final String dim = "minecraft:overworld";

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
        pos = new BlockPos(11, -20, 11);
    }

    @AfterAll
    void stop() { server.close(); }

    @BeforeEach
    void load() { server.loadChunk(pos.chunkX(), pos.chunkZ()); }

    private static NbtCompound layer(String pattern, int color) {
        NbtCompound c = new NbtCompound();
        c.putString("Pattern", pattern);
        c.putInt("Color", color);
        return c;
    }

    /** 바닐라 1.20.1 BannerPatterns.bootstrap 의 짧은 이름 41개. */
    private static final String VANILLA_IDS = "b bl br tl tr bs ts ls rs cs ms drs dls ss cr sc bt tt bts tts ld rd lud rud mc mr vh hh vhr hhb bo cbo gra gru bri "
            + "glb cre sku flo moj pig";

    @Test
    void patternTypeIdentifiersAreTheVanillaOnes() {
        assertEquals(new java.util.TreeSet<>(List.of(VANILLA_IDS.split(" "))),
                new java.util.TreeSet<>(java.util.Arrays.stream(PatternType.values()).map(PatternType::getIdentifier).toList()));
        assertEquals(41, PatternType.values().length);
        for (PatternType t : PatternType.values()) assertSame(t, PatternType.getByIdentifier(t.getIdentifier()));
        assertEquals(0, PatternType.BASE.ordinal());
        assertEquals("rd", PatternType.DIAGONAL_RIGHT.getIdentifier());
        assertSame(PatternType.DIAGONAL_RIGHT_MIRROR, PatternType.getByIdentifier("rud"));
        assertNull(PatternType.getByIdentifier("nope"));
    }

    @Test
    void patternSerializesLikePaper() {
        Pattern p = new Pattern(DyeColor.LIGHT_GRAY, PatternType.STRIPE_BOTTOM);
        Map<String, Object> m = p.serialize();
        assertEquals(Map.of("color", "LIGHT_GRAY", "pattern", "bs"), m);
        assertEquals(p, new Pattern(m));
        assertEquals(p.hashCode(), new Pattern(m).hashCode());
        assertEquals(p, new Pattern(Map.of("color", "SILVER", "pattern", "bs")), "옛 색 이름도 읽는다");
        assertEquals(p, ConfigurationSerialization.deserializeObject(Map.of("==", "Pattern", "color", "LIGHT_GRAY", "pattern", "bs")));
        assertNotEquals(p, new Pattern(DyeColor.LIGHT_GRAY, PatternType.STRIPE_TOP));
        assertNull(new Pattern(Map.of("color", "RED", "pattern", "nope")).getPattern());
    }

    @Test
    void readsAndWritesPatterns() {
        server.onRegion(pos, () -> {
            var w = server.api().world(dim);
            w.block(pos).set(new BlockData("minecraft:red_banner", Map.of("rotation", "0")));
            NbtCompound be = w.blockEntityNbtNow(pos).orElseThrow();
            be.putList("Patterns", NbtList.of(layer("bs", 0), layer("cre", 8)));
            w.setBlockEntityNbtNow(pos, be);

            Banner b = (Banner) Compat.block(dim, pos).getState();
            assertEquals(DyeColor.RED, b.getBaseColor());
            assertEquals(List.of(new Pattern(DyeColor.WHITE, PatternType.STRIPE_BOTTOM), new Pattern(DyeColor.LIGHT_GRAY, PatternType.CREEPER)), b.getPatterns());
            assertEquals(2, b.numberOfPatterns());
            b.getPatterns().clear();
            assertEquals(2, b.numberOfPatterns(), "getPatterns 는 사본");

            b.addPattern(new Pattern(DyeColor.BLUE, PatternType.MOJANG));
            assertEquals(new Pattern(DyeColor.WHITE, PatternType.STRIPE_BOTTOM), b.removePattern(0));
            b.setPattern(0, new Pattern(DyeColor.BLACK, PatternType.BORDER));
            assertEquals(new Pattern(DyeColor.BLACK, PatternType.BORDER), b.getPattern(0));
            assertTrue(b.update());

            NbtList saved = w.blockEntityNbtNow(pos).orElseThrow().getList("Patterns");
            assertEquals(2, saved.size());
            assertEquals(List.of(layer("bo", 15), layer("moj", 11)), saved.values());

            Banner again = (Banner) Compat.block(dim, pos).getState();
            assertEquals(List.of(new Pattern(DyeColor.BLACK, PatternType.BORDER), new Pattern(DyeColor.BLUE, PatternType.MOJANG)), again.getPatterns());

            again.setPatterns(List.of());
            assertTrue(again.update());
            assertTrue(w.blockEntityNbtNow(pos).orElseThrow().get("Patterns") instanceof NbtList l && l.size() == 0, "Paper: 빈 목록을 적는다");
            return null;
        });
    }

    @Test
    void baseColorComesFromBlockAndIsNotSaved() {
        server.onRegion(pos, () -> {
            var w = server.api().world(dim);
            w.block(pos).set(new BlockData("minecraft:light_gray_wall_banner", Map.of("facing", "north")));
            Banner b = (Banner) Compat.block(dim, pos).getState();
            assertEquals(DyeColor.LIGHT_GRAY, b.getBaseColor());
            assertEquals("color", assertThrows(IllegalArgumentException.class, () -> b.setBaseColor(null)).getMessage());
            b.setBaseColor(DyeColor.GREEN);
            assertEquals(DyeColor.GREEN, b.getBaseColor());
            assertTrue(b.update());
            assertEquals("minecraft:light_gray_wall_banner", w.block(pos).data().type(), "블록 종류는 그대로");
            assertEquals(DyeColor.LIGHT_GRAY, ((Banner) Compat.block(dim, pos).getState()).getBaseColor(), "Paper 도 바탕 색은 저장되지 않는다");
            return null;
        });
    }

    @Test
    void unknownPatternIsKeptAsNullAndFailsOnUpdate() {
        server.onRegion(pos, () -> {
            var w = server.api().world(dim);
            w.block(pos).set(new BlockData("minecraft:white_banner", Map.of("rotation", "4")));
            NbtCompound be = w.blockEntityNbtNow(pos).orElseThrow();
            be.putList("Patterns", NbtList.of(layer("custom", 14), layer("glb", 14)));
            w.setBlockEntityNbtNow(pos, be);

            Banner b = (Banner) Compat.block(dim, pos).getState();
            assertEquals(List.of(new Pattern(DyeColor.RED, null), new Pattern(DyeColor.RED, PatternType.GLOBE)), b.getPatterns());
            assertThrows(NullPointerException.class, b::update);
            assertEquals(2, w.blockEntityNbtNow(pos).orElseThrow().getList("Patterns").size(), "실패하면 블록은 그대로");
            b.removePattern(0);
            assertTrue(b.update());
            assertEquals(List.of(layer("glb", 14)), w.blockEntityNbtNow(pos).orElseThrow().getList("Patterns").values());
            return null;
        });
    }

    @Test
    void unplacedBannerState() {
        Banner b = (Banner) Material.CYAN_BANNER.createBlockData().createBlockState();
        assertEquals(DyeColor.CYAN, b.getBaseColor());
        assertEquals(0, b.numberOfPatterns());
        NbtCompound empty = ((org.bukkit.craftbukkit.block.CraftBlockEntityState) b).furnaceSnapshotCopy();
        assertTrue(empty.get("Patterns") instanceof NbtList l && l.size() == 0, "Paper applyTo 는 빈 목록을 적는다");
        b.addPattern(new Pattern(DyeColor.WHITE, PatternType.SKULL));
        NbtCompound n = ((org.bukkit.craftbukkit.block.CraftBlockEntityState) b).furnaceSnapshotCopy();
        assertEquals(List.of(layer("sku", 0)), n.getList("Patterns").values());
    }
}
