// 서버 내부 값 ↔ 플러그인 API 값 변환. 숫자 id 는 이 경계 안에서만 쓰고 API 로는 이름만 내보낸다.
package org.domi.furnace.server.plugin;

import java.util.Map;
import java.util.TreeMap;
import org.domi.furnace.api.event.LazyList;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemTag;
import org.domi.furnace.server.menu.AbstractContainerMenu;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ItemRegistry;

public final class ApiConvert {

    private ApiConvert() {}

    // ------------------------------------------------------------------ 아이템

    public static org.domi.furnace.api.item.ItemStack item(ItemStack s, ItemRegistry items) {
        if (s == null || s.isEmpty()) return org.domi.furnace.api.item.ItemStack.EMPTY;
        return new org.domi.furnace.api.item.ItemStack(items == null ? "minecraft:air" : items.nameOf(s.itemId()), s.count(), apiTag(s));
    }

    /** 월드 없이 — 깔린 레지스트리 문맥(ItemContext)의 이름으로. */
    public static org.domi.furnace.api.item.ItemStack item(ItemStack s) {
        if (s == null || s.isEmpty()) return org.domi.furnace.api.item.ItemStack.EMPTY;
        return new org.domi.furnace.api.item.ItemStack(org.domi.furnace.server.item.ItemTools.itemName(s), s.count(), apiTag(s));
    }

    /** API 태그: 내구도 있는 아이템의 Damage 0 은 뺀다(플러그인이 새로 만든 같은 아이템과 같아지게 — 되돌릴 때 다시 붙는다). */
    private static org.domi.furnace.api.item.ItemTag apiTag(ItemStack s) {
        ItemTag t = s.tag();
        if (t.contains("Damage") && t.damage() == 0 && org.domi.furnace.server.item.ItemProps.of(s.itemId()).depletable()) t = t.withoutDamage();
        return t.present() ? org.domi.furnace.api.item.ItemTag.ofServer(t) : org.domi.furnace.api.item.ItemTag.NONE;
    }

    /** API 태그 → 서버 태그. 푼 값은 API 태그에 붙여 두고 다시 쓴다. */
    static ItemTag tag(org.domi.furnace.api.item.ItemTag a) {
        if (!a.present()) return ItemTag.NONE;
        if (a.compiled() instanceof ItemTag t) return t;
        ItemTag t = ItemTag.of(ApiNbt.toServer(a.nbt()));
        a.compiled(t);
        return t;
    }

    /** 알 수 없는 아이템이면 IllegalArgumentException. */
    public static ItemStack item(org.domi.furnace.api.item.ItemStack a, ItemRegistry items) {
        if (a.isEmpty()) return ItemStack.EMPTY;
        int id = items.idOf(a.type());
        if (id < 0) throw new IllegalArgumentException("unknown item: " + a.type());
        return withTag(id, a);
    }

    /** 월드 없이 — 깔린 레지스트리 문맥(ItemContext)의 번호로. 알 수 없는 아이템이면 IllegalArgumentException. */
    public static ItemStack item(org.domi.furnace.api.item.ItemStack a) {
        if (a.isEmpty()) return ItemStack.EMPTY;
        Integer id = org.domi.furnace.server.item.ItemContext.installed() ? org.domi.furnace.server.item.ItemContext.id("minecraft:item", a.type()) : null;
        if (id == null) throw new IllegalArgumentException("unknown item: " + a.type());
        return withTag(id, a);
    }

    private static ItemStack withTag(int id, org.domi.furnace.api.item.ItemStack a) {
        ItemStack s = new ItemStack(id, a.amount());
        return a.tag().present() ? s.withTag(tag(a.tag()).nbt()) : s;
    }

    // ------------------------------------------------------------------ 블록

    /**
     * 상태 번호 → 불변 API BlockData. 같은 번호는 같은 객체를 돌려준다(레지스트리가 상태 번호별로 한 번만 만든다 — 속성 문자열 쪼개기·TreeMap 을 호출마다
     * 하지 않는다). BlockData 는 불변 record 라 공유해도 관측 결과가 같다. 레지스트리 밖 번호는 캐시하지 않고 그때그때 만든다.
     */
    public static BlockData block(int stateId, BlockRegistry blocks) {
        BlockData hit = blocks.cachedApiBlock(stateId);
        if (hit != null) return hit;
        BlockData made = buildBlock(stateId, blocks);
        if (stateId >= 0 && stateId < blocks.totalStateCount()) {
            made = shareStrings(made);
            blocks.cacheApiBlock(stateId, made);
        }
        return made;
    }

    /** 오래 남는 캐시 값의 종류·속성 이름·값 문자열을 JVM 에서 하나로 합친다(상태마다 substring 으로 새로 만든 문자열이 상태당 수백 바이트였다). 값은 같다. */
    private static BlockData shareStrings(BlockData d) {
        String type = d.type().intern();
        if (d.properties().isEmpty()) return new BlockData(type, Map.of());
        Map<String, String> props = new TreeMap<>();
        for (var e : d.properties().entrySet()) props.put(e.getKey().intern(), e.getValue().intern());
        return new BlockData(type, props);
    }

    /** 캐시를 거치지 않고 만든다(시험이 캐시 결과와 전수 비교하는 기준). */
    static BlockData buildBlock(int stateId, BlockRegistry blocks) {
        String key = blocks.canonicalKeyOf(stateId);
        if (key == null) return BlockData.of(blocks.nameOf(stateId));
        int semi = key.indexOf(';');
        if (semi < 0) return BlockData.of(key);
        Map<String, String> props = new TreeMap<>();
        for (String kv : key.substring(semi + 1).split(",")) {
            int eq = kv.indexOf('=');
            props.put(kv.substring(0, eq), kv.substring(eq + 1));
        }
        return new BlockData(key.substring(0, semi), props);
    }

    /**
     * 이름·속성이 레지스트리에 없으면 IllegalArgumentException(근사 상태로 대체하지 않는다).
     * 적지 않은 속성은 기본 상태의 값을 쓴다(바닐라 setblock 과 같다).
     */
    public static int stateId(BlockData data, BlockRegistry blocks) {
        int def = blocks.defaultStateId(data.type());   // 모르는 블록이면 IllegalArgumentException
        if (data.properties().isEmpty()) return def;
        LastState last = lastState;
        if (last != null && last.data == data && last.blocks == blocks) return last.id;
        Map<String, String> merged = new TreeMap<>(block(def, blocks).properties());
        for (var e : data.properties().entrySet()) {
            if (!merged.containsKey(e.getKey())) throw new IllegalArgumentException("no such property: " + data);
            merged.put(e.getKey(), e.getValue());
        }
        int id = blocks.exactStateId(org.domi.furnace.server.world.BlockStateKey.of(data.type(), merged));
        if (id < 0) throw new IllegalArgumentException("unknown block state: " + data);
        lastState = new LastState(data, blocks, id);
        return id;
    }

    /** 마지막에 푼 (불변 값 객체 → 번호). 같은 BlockData 로 수만 칸을 채우는 플러그인이 칸마다 속성 표를 새로 만들지 않게. 불변 묶음이라 경합해도 옳다. */
    private record LastState(BlockData data, BlockRegistry blocks, int id) {}
    private static LastState lastState;

    // ------------------------------------------------------------------ 창

    /**
     * 창의 칸 내용. 칸의 서버 아이템(불변) 참조는 지금 잡고, API 아이템으로 바꾸는 일은 플러그인이 그 칸을 처음 읽을 때 한다(T-033).
     * 처리기가 칸을 보지 않으면 변환하지 않는다. 읽은 값은 예전 즉시 변환과 같다.
     */
    public static InventorySnapshot snapshot(AbstractContainerMenu menu, ItemRegistry items) {
        ItemStack[] refs = new ItemStack[menu.slots.size()];
        for (int i = 0; i < refs.length; i++) refs[i] = menu.slots.get(i).getItem();
        return snapshot(menuType(menu), refs, items);
    }

    /** 이벤트 시점의 서버 아이템 참조 배열(복사함)로 만든 게으른 스냅샷. */
    public static InventorySnapshot snapshot(String type, ItemStack[] refs, ItemRegistry items) {
        return new InventorySnapshot(type, LazyList.of(refs, s -> item(s, items)));
    }

    /** 메뉴 종류 키 — 클래스 이름에서 만든다(InventoryMenu 는 minecraft:player). 바닐라 menu type 이름과 같지 않을 수 있다(가정). */
    static String menuType(AbstractContainerMenu menu) {
        String n = menu.getClass().getSimpleName();
        if (menu instanceof org.domi.furnace.server.menu.PlayerViewMenu) return "minecraft:chest";
        if (n.equals("InventoryMenu")) return "minecraft:player";
        if (menu instanceof org.domi.furnace.server.menu.FurnaceMenu) return menu.menuType();   // furnace · blast_furnace · smoker 는 한 클래스
        if (menu instanceof org.domi.furnace.server.menu.ShapedMenu) return menu.menuType();   // 플러그인 보관함이 빌린 창 모양
        if (n.endsWith("Menu")) n = n.substring(0, n.length() - 4);
        StringBuilder sb = new StringBuilder("minecraft:");
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (Character.isUpperCase(c) && i > 0) sb.append('_');
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }
}
