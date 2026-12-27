// furnace.yml 값 고르기(종류별 > 월드별 > 전체, 묶음 스위치, 출처 순서)와 끄지 않고 바꾸기.
package org.domi.furnace.server.config.game;

import static org.domi.furnace.server.config.game.GameKeys.ITEM_DESPAWN;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.domi.furnace.server.item.ItemContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameSettingsTest {

    private static final String KEY = "items.despawn-ticks";

    private static int id(String item) { return ItemContext.id("minecraft:item", item); }

    private static GameValues values(String text, String world) { return GameSettings.ofText(text, new Properties()).holder(world).get(); }

    @Test
    void theNarrowestValueWins() {
        String t = """
                items:
                  despawn-ticks: 100
                  by-item:
                    stone: {despawn-ticks: 1}
                    "*_shulker_box": {despawn-ticks: 2}
                    red_shulker_box: {despawn-ticks: 3}
                    minecraft:dirt: {despawn-ticks: 10s}
                worlds:
                  "world*":
                    items: {despawn-ticks: 200}
                  world_nether:
                    items:
                      despawn-ticks: 300
                      by-item:
                        "*box": {despawn-ticks: 4}
                """;
        GameValues other = values(t, "lobby"), world = values(t, "world"), nether = values(t, "world_nether");
        assertEquals(100, other.i(ITEM_DESPAWN));
        assertEquals(200, world.i(ITEM_DESPAWN));
        assertEquals(300, nether.i(ITEM_DESPAWN));
        for (GameValues v : List.of(other, world, nether)) {
            assertEquals(1, v.i(ITEM_DESPAWN, id("stone")));   // 종류별은 월드별보다 좁다
            assertEquals(200, v.i(ITEM_DESPAWN, id("dirt")));
        }
        assertEquals(2, world.i(ITEM_DESPAWN, id("blue_shulker_box")));
        assertEquals(3, world.i(ITEM_DESPAWN, id("red_shulker_box")));
        assertEquals(4, nether.i(ITEM_DESPAWN, id("red_shulker_box")));   // 월드 안에 적은 종류별이 먼저
        assertEquals(300, nether.i(ITEM_DESPAWN, id("cobblestone")));
    }

    @Test
    void aSwitchedOffSectionIsAsIfNothingWasWritten() {
        String t = """
                items:
                  enabled: false
                  despawn-ticks: 100
                worlds:
                  world:
                    items: {enabled: true}
                  end:
                    items: {despawn-ticks: 5}
                """;
        assertEquals(6000, values(t, "lobby").i(ITEM_DESPAWN));
        assertEquals(6000, values(t, "end").i(ITEM_DESPAWN));
        assertEquals(100, values(t, "world").i(ITEM_DESPAWN));
    }

    @Test
    void explainSaysWhereTheValueComesFrom() {
        GameSettings s = GameSettings.ofText("items:\n  enabled: true\n  by-item:\n    stone:\n      despawn-ticks: 7\n", new Properties());
        GameSettings.Explained e = s.explain(KEY, "world", "stone");
        assertEquals(7, e.value());
        assertEquals("items.by-item.stone.despawn-ticks", e.slot());
        assertTrue(e.where().contains("5"), e.where());
        assertNull(s.explain(KEY, "world", "dirt").where());
        assertThrows(IllegalArgumentException.class, () -> s.explain(KEY, null, "no_such_item"));
    }

    @Test
    void wrongValuesStopTheStartWithEveryReason(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("furnace.yml");
        Files.writeString(f, "items:\n  enabled: maybe\n  despawn-ticks: -5\n");
        String m = assertThrows(IllegalArgumentException.class, () -> GameSettings.load(f, new Properties(), x -> {}, x -> {})).getMessage();
        assertTrue(m.contains("items.enabled") && m.contains("items.despawn-ticks") && m.contains("-1"), m);
        Files.writeString(f, "items:\n  despawn-tick: 5\n  by-item:\n    ston:\n      despawn-ticks: 5\nitemz:\n");
        List<String> warn = new ArrayList<>();
        GameSettings.load(f, new Properties(), x -> {}, warn::add);
        assertEquals(3, warn.size(), warn.toString());
        assertTrue(warn.toString().contains("'despawn-ticks'") && warn.toString().contains("'items'"), warn.toString());
    }

    @Test
    void reloadKeepsTheOldValueWhereTheNewOneIsWrong(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("furnace.yml");
        Files.writeString(f, "items:\n  despawn-ticks: 100\n  by-item:\n    stone:\n      despawn-ticks: 1\n");
        GameSettings s = GameSettings.load(f, new Properties(), x -> {}, x -> {});
        GameSettings.Holder h = s.holder("world");
        List<GameSettings.Change> seen = new ArrayList<>();
        s.onChange(seen::add);
        Files.writeString(f, "items:\n  despawn-ticks: oops\n  by-item:\n    stone:\n      despawn-ticks: 2\n");
        GameSettings.Reload r = s.reload();
        assertTrue(r.ok());
        assertEquals(1, r.problems().size());
        assertEquals(100, h.get().i(ITEM_DESPAWN));
        assertEquals(2, h.get().i(ITEM_DESPAWN, id("stone")));
        assertEquals(1, seen.size());
        Files.writeString(f, "items: [\n");
        assertFalse(s.reload().ok());
        assertEquals(2, h.get().i(ITEM_DESPAWN, id("stone")));
    }

    @Test
    void setAndResetWriteTheFileAndApplyAtOnce(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("furnace.yml");
        GameSettings s = GameSettings.load(f, new Properties(), x -> {}, x -> {});
        String fresh = Files.readString(f);
        GameSettings.Holder h = s.holder("world");
        s.set(KEY, null, null, "5m");
        assertEquals(6000, h.get().i(ITEM_DESPAWN));
        s.set(KEY, "world", null, "50");
        s.set(KEY, "world", "stone", "-1");
        s.set(KEY, "world", "minecraft:stone", "60");
        assertEquals(50, h.get().i(ITEM_DESPAWN));
        assertEquals(60, h.get().i(ITEM_DESPAWN, id("stone")));
        assertEquals(1, Files.readString(f).lines().filter(l -> l.strip().equals("stone:")).count());
        assertThrows(IllegalArgumentException.class, () -> s.set(KEY, null, null, "-2"));
        assertThrows(IllegalArgumentException.class, () -> s.set("items.nope", null, null, "1"));
        s.set("items.enabled", "world", null, "false");
        assertEquals(6000, h.get().i(ITEM_DESPAWN, id("stone")));
        s.reset("items.enabled", "world", null);
        s.reset(KEY, "world", "stone");
        assertEquals(50, h.get().i(ITEM_DESPAWN, id("stone")));
        s.reset(KEY, "world", null);
        s.reset(KEY, null, null);
        assertEquals(6000, h.get().i(ITEM_DESPAWN));
        assertEquals(fresh.replace("default", ""), Files.readString(f).replace("default", "").lines()
                .filter(l -> !l.startsWith("  world:") && !l.startsWith("    items:") && !l.startsWith("      by-item:")).reduce("", (a, b) -> a + b + "\n"));
    }

    @Test
    void pluginValuesWinInTheirPlaceAndLeaveWithThePlugin() {
        GameSettings s = GameSettings.ofText("items:\n  despawn-ticks: 100\n", new Properties());
        GameSettings.Holder h = s.holder("world");
        Object a = new Object(), b = new Object();
        s.pluginSet(a, "A", KEY, null, null, 10);
        s.pluginSet(b, "B", KEY, null, null, 20);
        assertEquals(20, h.get().i(ITEM_DESPAWN));
        assertTrue(s.explain(KEY, "world", null).where().contains("B"));
        s.pluginRemove(b);
        assertEquals(10, h.get().i(ITEM_DESPAWN));
        assertThrows(IllegalArgumentException.class, () -> s.pluginSet(a, "A", KEY, null, null, "x"));
        assertEquals(10, h.get().i(ITEM_DESPAWN));
        s.pluginRemove(a);
        assertEquals(100, h.get().i(ITEM_DESPAWN));
    }

    /** 켜기 전에 여러 값을 한 번에 적기(Paper 설정 가져오기): 이미 적힌 자리는 지키고, 틀린 값은 까닭과 함께 빼고, 결과 파일은 그대로 읽힌다. */
    @Test
    void importWritesManyValuesBeforeBoot(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var file = dir.resolve("furnace.yml");
        var a = new GameSettings.Edit("items.despawn-ticks", null, null, 3000);
        var b = new GameSettings.Edit("items.despawn-ticks", "world_nether", "cobblestone", 300);
        var bad = new GameSettings.Edit("items.despawn-ticks", null, null, "soon");
        var unknown = new GameSettings.Edit("items.nothing", null, null, 1);
        var r = GameSettings.importInto(file, java.util.List.of(a, b, bad, unknown));
        assertEquals(java.util.List.of(a, b), r.written());
        assertEquals(java.util.Set.of(bad, unknown), r.refused().keySet());
        var again = GameSettings.importInto(file, java.util.List.of(new GameSettings.Edit("items.despawn-ticks", null, null, 9), new GameSettings.Edit("hoppers.transfer-ticks", null, null, 20)));
        assertEquals(1, again.kept().size());
        assertEquals(1, again.written().size());
        var s = GameSettings.load(file, new java.util.Properties(), x -> {}, w -> fail(w));
        int cobble = org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:cobblestone");
        assertEquals(3000, s.holder("world").get().i(GameKeys.ITEM_DESPAWN, cobble));
        assertEquals(300, s.holder("world_nether").get().i(GameKeys.ITEM_DESPAWN, cobble));
        assertEquals(20, s.holder("world").get().i(GameKeys.HOPPER_TRANSFER));
    }

    /** furnace.properties 가 기본값을 그대로 적어 둔 키는 바꾼 것으로 세지 않는다. */
    @Test
    void valuesEqualToTheDefaultAreNotChanges() {
        var p = new Properties();
        p.setProperty("merge-radius.item", GameKey.show(GameKeys.byPath("merge-radius.item").def));
        p.setProperty("merge-radius.exp", "9");
        var s = GameSettings.ofText("mob-despawn: {by-mob: {zombie: {hard-distance: 128, soft-distance: 5}}}\n", p);
        assertFalse(s.changed(GameKeys.byPath("merge-radius.item")));
        assertTrue(s.changed(GameKeys.byPath("merge-radius.exp")));
        assertFalse(s.changed(GameKeys.DESPAWN_HARD));
        assertTrue(s.changed(GameKeys.DESPAWN_SOFT));
        assertFalse(s.changed(GameKeys.VIEW_DISTANCE));
    }
}
