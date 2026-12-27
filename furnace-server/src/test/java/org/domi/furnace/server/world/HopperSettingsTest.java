// furnace.yml hoppers: 빠르기·한 번에 옮기는 수. 어떤 수로 옮겨도 아이템이 늘거나 줄지 않고, 바닐라가 한 개만 두는 칸에는 한 개만 들어간다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.ContainerBlockEntity;
import org.domi.furnace.server.block.entity.HopperBlockEntity;
import org.domi.furnace.server.config.game.GameTest;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HopperSettingsTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void vanillaTags() { ItemContext.installTags(ItemContext.gameplayTags()); }

    private static final Pos TOP = new Pos(0, -50, 0), MID = new Pos(0, -51, 0), BOTTOM = new Pos(0, -52, 0);

    private static ItemStack stack(String name, int n) { return new ItemStack(ItemContext.id("minecraft:item", name), n); }

    private static PoiManagerTest.Lvl level(String yaml) {
        var l = new PoiManagerTest.Lvl();
        l.game = GameTest.values(yaml);
        return l;
    }

    private static ContainerBlockEntity place(PoiManagerTest.Lvl l, Pos p, String block) {
        l.setBlock(p, block.equals("hopper") ? B.prop("facing").with(B.defaultState("hopper"), "down") : B.defaultState(block), 3);
        if (block.equals("chest") && l.getBlockEntity(p) == null) l.chunk(p.x() >> 4, p.z() >> 4).putChest(ChestBlockEntity.empty(p.x(), p.y(), p.z()));
        return (ContainerBlockEntity) l.getBlockEntity(p);
    }

    /** 겹상자의 나머지 반쪽을 붙인다. */
    private static ContainerBlockEntity otherHalf(PoiManagerTest.Lvl l, Pos p) {
        int chest = B.prop("facing").with(B.defaultState("chest"), "north");
        Pos q = new Pos(p.x() + 1, p.y(), p.z());
        place(l, q, "chest");
        l.setBlock(p, B.prop("type").with(chest, "left"), 2);
        l.setBlock(q, B.prop("type").with(chest, "right"), 2);
        return (ContainerBlockEntity) l.getBlockEntity(q);
    }

    private static void count(Map<Integer, Integer> sum, ContainerBlockEntity c) {
        for (ItemStack s : c.items) {
            if (s == null || s.isEmpty()) continue;
            assertTrue(s.count() <= ItemStackCodecs.maxStackSize(s), "한 칸 한도를 넘었다: " + s);
            sum.merge(s.itemId(), s.count(), Integer::sum);
        }
    }

    @Test
    void amountAndSpeedFollowTheSettings() {
        var l = level("hoppers: {transfer-ticks: 3, transfer-amount: 5}\n");
        var h = (HopperBlockEntity) place(l, MID, "hopper");
        var barrel = place(l, BOTTOM, "barrel");
        h.items[0] = stack("stone", 12);
        int[] at = new int[8];
        for (int t = 0; t < at.length; t++) {
            h.tick(l);
            at[t] = barrel.items[0].count();
        }
        assertArrayEquals(new int[] {5, 5, 5, 10, 10, 10, 12, 12}, at);
    }

    @Test
    void anIdleHopperLooksAgainAfterCheckTicks() {
        var l = level("hoppers: {check-ticks: 5}\n");
        var h = (HopperBlockEntity) place(l, MID, "hopper");
        var barrel = place(l, BOTTOM, "barrel");
        h.tick(l);
        h.items[0] = stack("stone", 1);
        for (int t = 0; t < 4; t++) h.tick(l);
        assertTrue(barrel.items[0].isEmpty());
        h.tick(l);
        assertEquals(1, barrel.items[0].count());
    }

    @Test
    void slotsThatHoldOneItemInVanillaStillHoldOne() {
        var l = level("hoppers: {transfer-amount: 64, transfer-ticks: 1}\n");
        var h = (HopperBlockEntity) place(l, MID, "hopper");
        h.items[0] = stack("glass_bottle", 10);
        l.setBlock(MID, B.prop("facing").with(B.defaultState("hopper"), "north"), 3);
        h = (HopperBlockEntity) l.getBlockEntity(MID);
        h.items[0] = stack("glass_bottle", 10);
        Pos north = new Pos(0, -51, -1);
        var stand = place(l, north, "brewing_stand");
        for (int t = 0; t < 20; t++) h.tick(l);
        for (int i = 0; i < 3; i++) assertEquals(1, stand.items[i].count());
        assertEquals(7, h.items[0].count());

        l.setBlock(north, B.defaultState("air"), 3);
        var furnace = place(l, north, "furnace");
        h.items[0] = stack("bucket", 9);
        for (int t = 0; t < 20; t++) h.tick(l);
        assertEquals(1, furnace.items[1].count());
        assertEquals(8, h.items[0].count());
    }

    /** 위 용기 → 깔때기 → 아래 용기를 여러 용기·수·빠르기로 돌리며 틱마다 종류별 합이 그대로인지 본다. */
    @Test
    void nothingIsDuplicatedOrLost() {
        Random rnd = new Random(7);
        String[] boxes = {"chest", "barrel", "hopper", "furnace", "brewing_stand", "shulker_box", "dispenser", "dropper"};
        String[] items = {"stone", "coal", "bucket", "glass_bottle", "ender_pearl", "diamond_sword", "nether_wart", "blaze_powder", "raw_iron", "shulker_box"};
        int doubles = 0;
        for (int round = 0; round < 400; round++) {
            var l = level("hoppers: {transfer-amount: " + (1 + rnd.nextInt(64)) + ", transfer-ticks: " + (1 + rnd.nextInt(10)) + ", check-ticks: " + (1 + rnd.nextInt(3)) + "}\n");
            String up = boxes[rnd.nextInt(boxes.length)], down = boxes[rnd.nextInt(boxes.length)];
            ContainerBlockEntity a = place(l, TOP, up), m = place(l, MID, "hopper"), b = place(l, BOTTOM, down);
            java.util.List<ContainerBlockEntity> all = new java.util.ArrayList<>(java.util.List.of(a, m, b));
            if (up.equals("chest") && rnd.nextBoolean()) all.add(otherHalf(l, TOP));
            if (down.equals("chest") && rnd.nextBoolean()) all.add(otherHalf(l, BOTTOM));
            doubles += all.size() - 3;
            for (ContainerBlockEntity c : all) {
                if (c == b && down.equals("brewing_stand") || c == a && up.equals("brewing_stand")) continue;
                for (int i = 0; i < c.items.length; i++) {
                    if (rnd.nextInt(3) == 0) continue;
                    ItemStack s = stack(items[rnd.nextInt(items.length)], 1);
                    c.items[i] = s.withCount(1 + rnd.nextInt(ItemStackCodecs.maxStackSize(s)));
                }
            }
            Map<Integer, Integer> before = new TreeMap<>();
            for (var c : all) count(before, c);
            for (int t = 0; t < 60; t++) {
                for (var c : all) if (c instanceof HopperBlockEntity h) h.tick(l);
                Map<Integer, Integer> now = new TreeMap<>();
                for (var c : all) count(now, c);
                assertEquals(before, now, up + " -> hopper -> " + down + ", round " + round + ", tick " + t);
            }
        }
        assertTrue(doubles > 10, "겹상자도 보았다");
    }
}
