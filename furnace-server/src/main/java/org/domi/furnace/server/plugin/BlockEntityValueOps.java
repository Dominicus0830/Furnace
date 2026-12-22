package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.block.entity.BannerBlockEntity;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.CampfireBlockEntity;
import org.domi.furnace.server.block.entity.ConduitBlockEntity;
import org.domi.furnace.server.block.entity.ContainerBlockEntity;
import org.domi.furnace.server.block.entity.DecoratedPotBlockEntity;
import org.domi.furnace.server.block.entity.FurnaceBlockEntity;
import org.domi.furnace.server.block.entity.SkullBlockEntity;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.item.ComponentType;
import org.domi.furnace.server.item.DataComponents;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.Snbt;

/**
 * 블록 엔티티 안쪽 상태(2026-12-22, 호환 NMS 필드 보기): 같은 이름 필드 하나로 못 옮기는 값 — 쓴 레시피 표, 칸 목록, 배너 무늬, 머리 주인, 단지 장식, 모닥불 배열, 도관 틀 칸.
 * {@link NamedBlockEntityFields} 가 먼저 묻는다. 모두 바닐라 필드 대입처럼 값만 바꾼다(저장 표시·패킷·전리품 풀기 없음). 스레드 규칙은 부르는 쪽이 지킨다.
 */
final class BlockEntityValueOps {

    private BlockEntityValueOps() {}

    /** 이 클래스가 맡지 않는 열쇠. */
    static final Object PASS = new Object();

    static Object read(BlockEntity be, String key) {
        return switch (key) {
            case "ContainerBlockEntity#items" -> {
                List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>();
                for (ItemStack s : as(be, ContainerBlockEntity.class, key).items) out.add(ApiConvert.item(s));
                yield out;
            }
            case "AbstractFurnaceBlockEntity#recipesUsed" -> {
                Map<String, Integer> out = new LinkedHashMap<>();
                for (var e : recipes(be, key).entrySet()) out.put(e.getKey().toString(), e.getValue());
                yield out;
            }
            case "BannerBlockEntity#patterns" -> saved(DataComponents.BANNER_PATTERNS, as(be, BannerBlockEntity.class, key).patterns());
            case "SkullBlockEntity#profile" -> saved(DataComponents.PROFILE_TYPE, as(be, SkullBlockEntity.class, key).profile());
            case "DecoratedPotBlockEntity#sherds" -> List.of(as(be, DecoratedPotBlockEntity.class, key).sherds);
            // 배열 셋과 그것을 읽은 스레드: 부른 쪽이 주인 스레드 자신이면 배열을 그대로 쓰고 아니면 사본을 만든다
            case "CampfireBlockEntity#arrays" -> {
                var c = as(be, CampfireBlockEntity.class, key);
                yield new Object[] {Thread.currentThread(), c.cookingProgress, c.cookingTime, c.stopCooking};
            }
            case "ConduitBlockEntity#effectBlocks" -> {
                List<int[]> out = new ArrayList<>();
                for (Pos p : effectBlocks(be, key)) out.add(new int[] {p.x(), p.y(), p.z()});
                yield out;
            }
            default -> PASS;
        };
    }

    /** 맡은 열쇠면 쓰고 참. */
    @SuppressWarnings("unchecked")
    static boolean write(BlockEntity be, String key, Object value) {
        switch (key) {
            case "ContainerBlockEntity#items" -> writeItems(as(be, ContainerBlockEntity.class, key).items, key, value);
            case "AbstractFurnaceBlockEntity#recipesUsed" -> {   // {이름: 횟수, 뺄 것은 null} — 적힌 것만 바꾼다
                if (!(value instanceof Map<?, ?> patch)) throw new IllegalArgumentException(key + " takes a map of recipe counts: " + value);
                Map<ResourceId, Integer> conv = new LinkedHashMap<>();
                for (var e : ((Map<String, Integer>) patch).entrySet()) conv.put(ResourceId.parse(e.getKey()), e.getValue());
                Map<ResourceId, Integer> to = recipes(be, key);
                for (var e : conv.entrySet()) {
                    if (e.getValue() == null) to.remove(e.getKey());
                    else to.put(e.getKey(), e.getValue());
                }
            }
            case "BannerBlockEntity#patterns" -> {
                Object v = loaded(DataComponents.BANNER_PATTERNS, key, value);
                NamedBlockEntityFields.setRaw(as(be, BannerBlockEntity.class, key), "patterns", v == null ? List.of() : v);
            }
            case "SkullBlockEntity#profile" -> NamedBlockEntityFields.setRaw(as(be, SkullBlockEntity.class, key), "profile", loaded(DataComponents.PROFILE_TYPE, key, value));
            case "DecoratedPotBlockEntity#sherds" -> {
                if (!(value instanceof List<?> l && l.size() == 4)) throw new IllegalArgumentException(key + " takes four item names: " + value);
                as(be, DecoratedPotBlockEntity.class, key).setSherds(l);
            }
            case "ConduitBlockEntity#effectBlocks" -> {
                if (!(value instanceof List<?> l)) throw new IllegalArgumentException(key + " takes a list of positions: " + value);
                List<Pos> conv = new ArrayList<>(l.size());
                for (int[] a : (List<int[]>) l) conv.add(new Pos(a[0], a[1], a[2]));
                List<Pos> to = effectBlocks(be, key);
                to.clear();
                to.addAll(conv);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** 칸 쓰기: 목록이면 모든 칸, {칸, 다음} 이면 그 칸, {칸, 기대, 다음, boolean[1]} 이면 그 칸이 아직 기대한 값일 때만(됐는지 배열에 적는다). */
    private static void writeItems(ItemStack[] items, String key, Object value) {
        if (value instanceof List<?> l) {
            if (l.size() != items.length) throw new IllegalArgumentException(key + " has " + items.length + " slots, not " + l.size());
            ItemStack[] conv = new ItemStack[items.length];
            for (int i = 0; i < conv.length; i++) conv[i] = item(key, l.get(i));
            System.arraycopy(conv, 0, items, 0, conv.length);
            return;
        }
        if (!(value instanceof Object[] a && a[0] instanceof Integer slot)) throw new IllegalArgumentException(key + " takes a list or a slot write: " + value);
        if (slot < 0 || slot >= items.length) throw new IllegalArgumentException(key + " has no slot " + slot);
        if (a.length == 2) items[slot] = item(key, a[1]);
        else if (swaps(items[slot], a[1], (boolean[]) a[3])) items[slot] = item(key, a[2]);
    }

    /** 지금 값이 기대한 값과 같은가(결과를 done 에 적는다). */
    static boolean swaps(ItemStack now, Object expect, boolean[] done) { return done[0] = ApiConvert.item(now).equals(expect); }

    static ItemStack item(String key, Object v) {
        if (!(v instanceof org.domi.furnace.api.item.ItemStack s)) throw new IllegalArgumentException(key + " takes an item stack: " + v);
        return ApiConvert.item(s);
    }

    /** 정규 값 → 저장 꼴 SNBT(없으면 null). */
    private static String saved(ComponentType type, Object v) { return v == null ? null : Snbt.write(type.persistent().toNbt(v)); }

    private static Object loaded(ComponentType type, String key, Object snbt) {
        if (snbt == null) return null;
        if (!(snbt instanceof String s)) throw new IllegalArgumentException(key + " takes the saved form text: " + snbt);
        try {
            return type.persistent().normalize(Snbt.parse(s));
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(key + " cannot take " + s + ": " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<ResourceId, Integer> recipes(BlockEntity be, String key) {
        return (Map<ResourceId, Integer>) NamedBlockEntityFields.raw(as(be, FurnaceBlockEntity.class, key), "recipesUsed");
    }

    @SuppressWarnings("unchecked")
    private static List<Pos> effectBlocks(BlockEntity be, String key) {
        return (List<Pos>) NamedBlockEntityFields.raw(as(be, ConduitBlockEntity.class, key), "effectBlocks");
    }

    private static <T extends BlockEntity> T as(BlockEntity be, Class<T> type, String key) {
        if (type.isInstance(be)) return type.cast(be);
        throw new IllegalArgumentException(be.getClass().getSimpleName() + " has no " + key);
    }
}
