package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.saveddata.maps.MapBanner;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.map.MapData;
import org.domi.furnace.server.map.MapStore;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 지도 표식 쓰기 다리(2026-12-20): MapItemSavedData 의 표식·깃발·액자·들고 있는 사람 쓰기가 서버 지도({@link MapData})에 바로 닿는가.
 * 기대값은 바닐라 1.21.1 MapItemSavedData 의 규칙(직접 맵 쓰기는 개수를 안 바꿈, 깃발 표식 열쇠 banner-x,y,z, 세는 표식, locked 사본)이다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsMapMarkersTest {

    FurnaceTestServer server;
    ServerLevel level;
    net.minecraft.server.level.ServerPlayer player;
    String playerName;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Mapper");
        server.tick(3);
        var bukkit = (CraftPlayer) Compat.player(tp.player());
        level = ((CraftWorld) bukkit.getWorld()).getHandle();
        player = bukkit.getHandle();
        playerName = bukkit.getName();
    }

    @AfterAll
    void stop() { server.close(); }

    /** 서버에 (0, 0) 중심·배율 0 오버월드 지도를 두고 그 보기를 돌려준다. */
    private MapItemSavedData freshMap(int id) {
        MapStore.put(id, MapData.createFresh(0, 0, (byte) 0, true, false, MapData.OVERWORLD));
        return level.getMapData(new MapId(id));
    }

    private static MapDecoration deco(net.minecraft.core.Holder<net.minecraft.world.level.saveddata.maps.MapDecorationType> type, int x, int y) {
        return new MapDecoration(type, (byte) x, (byte) y, (byte) 3, Optional.empty());
    }

    @Test
    void decorationsFieldIsALiveViewOfTheServerMap() {
        var data = freshMap(9101);
        var stored = MapStore.get(9101);
        assertTrue(data.decorations.isEmpty());
        data.decorations.put("x", deco(MapDecorationTypes.RED_X, 4, 5));
        var s = stored.decorations().get("x");
        assertNotNull(s, "공개 맵에 쓰면 서버 지도에 들어간다");
        assertEquals("minecraft:red_x", s.type().name());
        assertEquals(4, s.x());
        assertEquals(5, s.y());
        assertEquals(3, s.rot());
        assertEquals(0, stored.trackedDecorationCount(), "바닐라 직접 맵 쓰기는 세는 수를 바꾸지 않는다");
        assertEquals(deco(MapDecorationTypes.RED_X, 4, 5), data.decorations.get("x"));
        assertFalse(data.isExplorationMap());
        data.decorations.put("m", deco(MapDecorationTypes.WOODLAND_MANSION, 0, 0));
        assertTrue(data.isExplorationMap(), "탐험 지도 표식이 있으면 참");
        int n = 0;
        for (MapDecoration ignored : data.getDecorations()) n++;
        assertEquals(2, n);
        var it = data.decorations.entrySet().iterator();
        it.next();
        it.remove();
        assertNull(stored.decorations().get("x"), "반복자 remove 도 서버에 닿는다");
        data.decorations.clear();
        assertTrue(stored.decorations().isEmpty());
        stored.setDirty(false);
        data.setDecorationsDirty();
        assertFalse(stored.isDirty(), "1.21.8 바닐라 setDecorationsDirty 는 다시 보내기 표시만 하고 저장 표시는 하지 않는다");
    }

    @Test
    void bannersToggleCheckAndLockedCopy() {
        var data = freshMap(9102);
        var stored = MapStore.get(9102);
        var spawn = level.getWorld().getSpawnLocation();
        int x = 5, y = spawn.getBlockY() + 3, z = 6;
        server.execute("setblock " + x + " " + y + " " + z + " minecraft:white_banner");
        var pos = new BlockPos(x, y, z);
        var api = new org.domi.furnace.api.world.BlockPos(x, y, z);
        assertTrue(server.onRegion(api, () -> data.toggleBanner(level, pos)), "지도 안 깃발이면 표식을 넣는다");
        var banners = data.getBanners();
        assertEquals(1, banners.size());
        MapBanner b = banners.iterator().next();
        assertEquals(pos, b.pos());
        assertEquals(DyeColor.WHITE, b.color());
        assertTrue(b.name().isEmpty());
        var d = stored.decorations().get("banner-5," + y + ",6");
        assertNotNull(d, "바닐라 MapBanner.getId 열쇠");
        assertEquals("minecraft:banner_white", d.type().name());
        assertEquals(1, stored.trackedDecorationCount(), "깃발 표식은 센다");
        assertTrue(data.isTrackedCountOverLimit(1));
        assertFalse(data.isTrackedCountOverLimit(2));

        // locked(): 깃발·표식·세는 수가 사본으로, 둘 때 서버로 옮겨진다
        var copy = data.locked();
        assertTrue(copy.locked);
        assertEquals(1, copy.getBanners().size());
        assertTrue(copy.isTrackedCountOverLimit(1));
        assertThrows(IllegalStateException.class, () -> copy.removedFromFrame(pos, 1), "서버에 두기 전에는 레벨 쓰기를 할 곳이 없다");
        level.setMapData(new MapId(9103), copy);
        var copied = MapStore.get(9103);
        assertTrue(copied.locked());
        assertEquals(1, copied.trackedDecorationCount());
        assertNotNull(copied.decorations().get("banner-5," + y + ",6"));
        assertEquals(1, ((java.util.Collection<?>) iterableToList(copied.banners())).size());

        // 깃발을 치우면 checkBanners 가 그 열의 표식을 지운다
        server.execute("setblock " + x + " " + y + " " + z + " minecraft:air");
        server.onRegion(api, () -> {
            data.checkBanners(level, x, z);
            return null;
        });
        assertTrue(data.getBanners().isEmpty());
        assertNull(stored.decorations().get("banner-5," + y + ",6"));
        assertEquals(0, stored.trackedDecorationCount());
    }

    private static java.util.List<Object> iterableToList(Iterable<?> it) {
        var out = new java.util.ArrayList<Object>();
        it.forEach(out::add);
        return out;
    }

    @Test
    void frameRemovalAndCarriedByReachTheServer() {
        var data = freshMap(9104);
        var stored = MapStore.get(9104);
        data.decorations.put("frame-77", deco(MapDecorationTypes.FRAME, 1, 1));
        data.removedFromFrame(new BlockPos(1, 2, 3), 77);
        assertNull(stored.decorations().get("frame-77"), "removedFromFrame 은 액자 표식을 지운다");

        // 이 지도를 들고 있지 않은 플레이어로 tickCarriedBy → 바닐라는 그 이름의 표식을 지운다
        data.decorations.put(playerName, deco(MapDecorationTypes.PLAYER, 0, 0));
        var at = player.blockPosition();
        server.onRegion(new org.domi.furnace.api.world.BlockPos(at.getX(), at.getY(), at.getZ()), () -> {
            data.tickCarriedBy(player, net.minecraft.world.item.ItemStack.EMPTY);
            return null;
        });
        assertNull(stored.decorations().get(playerName));
    }
}
