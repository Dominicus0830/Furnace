// 바닐라 MapItem(filled_map)·EmptyMapItem 의 서버 쪽 동작: 지도 만들기, 인벤토리 틱(들고 있는 표식·색 갱신·갱신 패킷),
// 제작 뒤처리(잠금·확대 때 새 번호), 목표 표식. ItemStack 이 불변이라 바꾸는 메서드는 새 스택을 돌려준다.
package org.domi.furnace.server.map;

import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.protocol.play.MapItemData;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.world.item.MapItem", "net.minecraft.world.item.EmptyMapItem"})
public final class MapItems {
    private MapItems() { }

    public static final String FILLED_MAP = "minecraft:filled_map", MAP_ID = "map", DECORATIONS = "Decorations",
            SCALE_DIRECTION = "map_scale_direction", LOCK = "map_to_lock";

    private static volatile int filledMapItemId = -1;

    /** 지도 아이템인가 — 번호 비교(매 틱 인벤토리 41칸을 훑으므로 이름 조회를 피한다). */
    public static boolean isFilledMap(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        int id = filledMapItemId;
        if (id < 0) filledMapItemId = id = ItemContext.id("minecraft:item", FILLED_MAP);
        return s.itemId() == id;
    }

    /** 스택의 지도 번호(태그 map, 없으면 null). */
    public static Integer mapId(ItemStack s) {
        return s.tag().get(MAP_ID) instanceof Number n ? n.intValue() : null;
    }

    public static ItemStack withMapId(ItemStack s, int id) { return s.edit(t -> t.putInt(MAP_ID, id)); }

    /**
     * MapItem.create(level, x, z, scale, trackingPosition, unlimitedTracking): 새 지도 데이터를 만들어 번호를 받고(idcounts 한 칸),
     * 그 번호가 붙은 filled_map 한 장을 돌려준다.
     */
    public static ItemStack create(String dimension, int x, int z, byte scale, boolean tracking, boolean unlimited) {
        MapData data = MapData.createFresh(x, z, scale, tracking, unlimited, dimension);
        int id = MapStore.nextId();
        MapStore.put(id, data);
        Integer item = ItemContext.id("minecraft:item", FILLED_MAP);
        return withMapId(new ItemStack(item, 1), id);
    }

    /**
     * MapItemSavedData.addTargetDecoration(stack, pos, id, type): 스택의 Decorations 에 목표 표식(위치 x,z 는 정수 블록 좌표, 회전 180)을 더하고,
     * 종류에 지도 색이 있으면 display.MapColor 도 붙인다.
     */
    public static ItemStack addTargetDecoration(ItemStack stack, int x, int z, String id, MapDecorationType type) {
        return stack.edit(t -> {
            NbtCompound e = new NbtCompound();
            e.putByte("type", (byte) type.id());
            e.putString("id", id);
            e.putDouble("x", x);
            e.putDouble("z", z);
            e.putDouble("rot", 180.0);
            ItemTools.list(t, DECORATIONS, NbtIo.TAG_COMPOUND).add(e);
            if (type.mapColor() != -1) ItemTools.element(t, "display").putInt("MapColor", type.mapColor());
        });
    }

    /** 스택의 Decorations → 표식 목록(없으면 빈 맵). 같은 id 는 먼저 것. */
    public static Map<String, MapData.Marker> markers(ItemStack stack) {
        NbtList l = stack.tag().getList(DECORATIONS, NbtIo.TAG_COMPOUND);
        if (l.size() == 0) return Map.of();
        Map<String, MapData.Marker> out = new LinkedHashMap<>();
        for (int i = 0; i < l.size(); i++) {
            NbtCompound e = l.getCompound(i);
            out.putIfAbsent(e.getString("id"), new MapData.Marker(MapDecorationType.byId(e.getByte("type")), e.getDouble("x"), e.getDouble("z"), e.getDouble("rot")));
        }
        return out;
    }

    /**
     * MapItem.onCraftedBy: map_scale_direction 이 있으면 배율을 바꾼 지도를, 아니면 map_to_lock 이 켜졌으면 잠근 복사본을 새 번호로 두고 그 표시를 뗀다.
     * 지도 데이터가 없으면 표시만 뗀다. 표시가 없으면 그대로.
     */
    public static ItemStack postProcess(ItemStack stack) {
        if (!isFilledMap(stack)) return stack;
        boolean scale = stack.tag().contains(SCALE_DIRECTION, 99);
        if (!scale && !stack.tag().getBoolean(LOCK)) return stack;
        MapData data = MapStore.of(stack);
        Integer id = data == null ? null : MapStore.nextId();
        if (data != null) MapStore.put(id, scale ? data.scaled(stack.tag().getInt(SCALE_DIRECTION)) : data.lockedCopy());
        return stack.edit(t -> {
            if (id != null) t.putInt(MAP_ID, id);
            t.remove(scale ? SCALE_DIRECTION : LOCK);
        });
    }

    // ------------------------------------------------------------------ 액자 속 지도

    /**
     * ServerEntity.sendChanges 의 액자 지도 부분(10틱마다): 액자가 지도를 담고 있으면, 그 액자를 보는 플레이어마다 액자 표식을 갱신하고(tickCarriedBy, framed)
     * 갱신 패킷을 보낸다. 액자 표식은 위치와 액자 방향(2D 값 * 90)·엔티티 번호.
     */
    public static void tickFrame(org.domi.furnace.server.entity.ItemFrame frame, Iterable<Player> viewers, long dayTime) {
        ItemStack stack = frame.getItem();
        if (!isFilledMap(stack) || frame.pos() == null) return;
        Integer id = mapId(stack);
        MapData data = id == null ? null : MapStore.get(id);
        if (data == null) return;
        var pos = frame.pos();
        MapData.Frame info = new MapData.Frame(pos.x(), pos.y(), pos.z(), org.domi.furnace.server.block.Dir.to2D(frame.direction()) * 90, frame.id());
        Map<String, MapData.Marker> markers = markers(stack);
        boolean scan = true;
        for (Player p : viewers) {
            scan = data.tickCarriedBy(p, stack, info, dayTime, markers, scan,
                    frame.level().game().i(org.domi.furnace.server.config.game.GameKeys.MAP_FRAME_CURSOR_LIMIT));
            MapItemData packet = data.getUpdatePacket(id, p);
            if (packet != null) p.send(packet);
        }
    }

    // ------------------------------------------------------------------ 인벤토리 틱

    /**
     * Inventory.tick(지도 부분) + ServerPlayer.doTick 의 갱신 패킷 보내기. 칸 순서는 바닐라 Inventory: 핫바·주(0..35), 갑옷(36..39), 왼손(40).
     * 지도를 든 칸마다 표식 갱신(tickCarriedBy), 잠기지 않았고 선택한 칸(또는 왼손)이면 색 갱신, 그다음 칸마다 갱신 패킷.
     * terrain 은 지도를 실제로 칠할 때만 만든다. compasses 는 같은 훑기에서 만난 나침반(칸, 스택) — 칸을 두 번 훑지 않으려고 여기서 부른다(없으면 null).
     */
    public static void tick(Player p, Supplier<MapRenderer.Terrain> terrain, String dimension, long dayTime, java.util.function.ObjIntConsumer<ItemStack> compasses) {
        PlayerInventory inv = p.inventory();
        ItemStack[] stacks = null;   // 지도가 있을 때만 만든다(대부분의 틱은 지도가 없다)
        for (int i = 0; i < 41; i++) {
            ItemStack s = inv.get(PlayerInventory.windowSlot(i));
            if (isFilledMap(s)) {
                if (stacks == null) stacks = new ItemStack[41];
                stacks[i] = s;
            } else if (compasses != null && org.domi.furnace.server.item.LodestoneCompasses.isCompass(s)) {
                compasses.accept(s, PlayerInventory.windowSlot(i));
            }
        }
        if (stacks == null) return;
        int selected = inv.selected();
        ItemStack offhand = inv.get(45);
        MapRenderer.Terrain t = null;
        for (int i = 0; i < 41; i++) {
            ItemStack s = stacks[i];
            if (s == null) continue;
            Integer id = mapId(s);
            MapData data = id == null ? null : MapStore.get(id);
            if (data == null) continue;
            data.tickCarriedBy(p, s, null, dayTime, markers(s));
            int compartmentIndex = i < 36 ? i : i < 40 ? i - 36 : 0;
            if (!data.locked() && (selected == compartmentIndex || offhand == s)) {
                if (t == null) t = terrain.get();
                MapRenderer.update(t, dimension, p.x(), p.z(), data, data.holding(p));
            }
        }
        for (int i = 0; i < 41; i++) {
            ItemStack s = stacks[i];
            if (s == null) continue;
            Integer id = mapId(s);
            MapData data = id == null ? null : MapStore.get(id);
            if (data == null) continue;
            MapItemData packet = data.getUpdatePacket(id, p);
            if (packet != null) p.send(packet);
        }
    }
}
