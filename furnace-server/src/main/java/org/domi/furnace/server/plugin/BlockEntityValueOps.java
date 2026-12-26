package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BannerBlockEntity;
import org.domi.furnace.server.block.entity.BeaconBlockEntity;
import org.domi.furnace.server.block.entity.BellBlockEntity;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.BrewingStandBlockEntity;
import org.domi.furnace.server.block.entity.CampfireBlockEntity;
import org.domi.furnace.server.block.entity.ConduitBlockEntity;
import org.domi.furnace.server.block.entity.ContainerBlockEntity;
import org.domi.furnace.server.block.entity.CreakingHeartBlockEntity;
import org.domi.furnace.server.block.entity.DecoratedPotBlockEntity;
import org.domi.furnace.server.block.entity.FurnaceBlockEntity;
import org.domi.furnace.server.block.entity.JukeboxBlockEntity;
import org.domi.furnace.server.block.entity.SkullBlockEntity;
import org.domi.furnace.server.block.entity.TrialSpawnerBlockEntity;
import org.domi.furnace.server.block.entity.VaultBlockEntity;
import org.domi.furnace.server.block.entity.VaultConfig;
import org.domi.furnace.server.block.entity.VaultSharedData;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.item.ComponentType;
import org.domi.furnace.server.item.DataComponents;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.JukeboxSongs;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.gameevent.VibrationSystem.VibrationInfo;

/**
 * 블록 엔티티 안쪽 상태(2026-12-22, 호환 NMS 필드 보기): 같은 이름 필드 하나로 못 옮기는 값 — 쓴 레시피 표, 칸 목록, 배너 무늬, 머리 주인, 단지 장식, 모닥불 배열, 도관 틀 칸.
 * {@link NamedBlockEntityFields} 가 먼저 묻는다. 모두 바닐라 필드 대입처럼 값만 바꾼다(저장 표시·패킷·전리품 풀기 없음). 스레드 규칙은 부르는 쪽이 지킨다.
 */
final class BlockEntityValueOps {

    private BlockEntityValueOps() {}

    /** 이 클래스가 맡지 않는 열쇠. */
    static final Object PASS = new Object();

    @SuppressWarnings("unchecked")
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
            // 재생 중인 노래의 레지스트리 이름(없으면 null, 음반이 직접 정의한 노래면 빈 글자)
            case "JukeboxBlockEntity#song" -> {
                var song = (JukeboxSongs.Song) NamedBlockEntityFields.raw(as(be, JukeboxBlockEntity.class, key), "song");
                if (song == null) yield null;
                String name = JukeboxSongs.nameOf(song);
                yield name == null ? "" : name;
            }
            case "VaultBlockEntity#config" -> ApiNbt.toApi(as(be, VaultBlockEntity.class, key).config().save());
            case "VaultServerData#rewardedPlayers" -> new ArrayList<>(as(be, VaultBlockEntity.class, key).serverData().rewardedPlayers());
            case "VaultServerData#itemsToEject" -> {
                List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>();
                for (ItemStack s : as(be, VaultBlockEntity.class, key).serverData().itemsToEject()) out.add(ApiConvert.item(s));
                yield out;
            }
            case "VaultSharedData#connectedPlayers" -> new ArrayList<>(as(be, VaultBlockEntity.class, key).sharedData().connectedPlayers());
            case "VaultSharedData#displayItem" -> ApiConvert.item(as(be, VaultBlockEntity.class, key).sharedData().displayItem());
            // 진동: 저장 꼴(없으면 null). 선택기는 후보와 틱을 함께 담은 저장 꼴
            case "Data#currentVibration" -> {
                var v = vibration(be, key).getCurrentVibration();
                yield v == null ? null : ApiNbt.toApi(v.save());
            }
            case "VibrationSelector#currentVibrationData" -> ApiNbt.toApi(vibration(be, key).getSelectionStrategy().save());
            case "ConduitBlockEntity#destroyTarget" -> {
                LivingEntity t = as(be, ConduitBlockEntity.class, key).destroyTarget();
                yield t == null ? null : t.uuid();
            }
            case "CreakingHeartBlockEntity#creakingInfo" -> as(be, CreakingHeartBlockEntity.class, key).creakingId();
            case "CreakingHeartBlockEntity#emitterTarget" -> {
                var v = (org.domi.furnace.server.entity.Vec3) NamedBlockEntityFields.raw(as(be, CreakingHeartBlockEntity.class, key), "emitterTarget");
                yield v == null ? null : new double[] {v.x(), v.y(), v.z()};
            }
            case "BellBlockEntity#nearbyEntities" -> {
                List<LivingEntity> l = (List<LivingEntity>) NamedBlockEntityFields.raw(as(be, BellBlockEntity.class, key), "nearbyEntities");
                if (l == null) yield null;
                List<java.util.UUID> out = new ArrayList<>();
                for (LivingEntity e : l) out.add(e.uuid());
                yield out;
            }
            // 재료 이름(아직 없으면 null)
            case "BrewingStandBlockEntity#ingredient" -> {
                int id = (Integer) NamedBlockEntityFields.raw(as(be, BrewingStandBlockEntity.class, key), "ingredientItem");
                yield id < 0 ? null : ItemContext.name("minecraft:item", id);
            }
            case "BrewingStandBlockEntity#lastPotionCount" -> {
                boolean[] a = (boolean[]) NamedBlockEntityFields.raw(as(be, BrewingStandBlockEntity.class, key), "lastPotionCount");
                yield a == null ? null : a.clone();
            }
            default -> PASS;
        };
    }

    private static org.domi.furnace.server.world.gameevent.VibrationSystem.Data vibration(BlockEntity be, String key) {
        if (!(be instanceof org.domi.furnace.server.world.gameevent.VibrationSystem s)) throw new IllegalArgumentException(be.getClass().getSimpleName() + " has no " + key);
        return s.getVibrationData();
    }

    private static NbtCompound compound(String key, Object value) {
        if (!(value instanceof org.domi.furnace.api.nbt.NbtCompound c)) throw new IllegalArgumentException(key + " takes the saved compound: " + value);
        return ApiNbt.toServer(c);
    }

    @SuppressWarnings("unchecked")
    private static java.util.Collection<java.util.UUID> uuids(String key, Object value) {
        if (!(value instanceof java.util.Collection<?> c) || c.stream().anyMatch(x -> !(x instanceof java.util.UUID)))
            throw new IllegalArgumentException(key + " takes a collection of UUID: " + value);
        return (java.util.Collection<java.util.UUID>) c;
    }

    private static List<ItemStack> itemList(String key, Object value) {
        if (!(value instanceof List<?> l)) throw new IllegalArgumentException(key + " takes a list of items: " + value);
        List<ItemStack> out = new ArrayList<>(l.size());
        for (Object o : l) out.add(item(key, o));
        return out;
    }

    /** API 엔티티 → 서버 생물(주인 스레드만). */
    private static LivingEntity living(String key, Object value) {
        if (value == null) return null;
        if (!(value instanceof org.domi.furnace.api.entity.Entity e)) throw new IllegalArgumentException(key + " takes a living entity: " + value);
        Object in = ChunkInternalsImpl.serverEntity(e);
        if (!(in instanceof LivingEntity l)) throw new IllegalArgumentException(key + " takes a living entity: " + value);
        return l;
    }

    /** 맡은 열쇠면 쓰고 참. */
    @SuppressWarnings("unchecked")
    static boolean write(BlockEntity be, String key, Object value) {
        switch (key) {
            // 값이 아니라 "서버 틱 한 번"(NMS 틱·틱커)
            case "BeaconBlockEntity#tick" -> as(be, BeaconBlockEntity.class, key).tickByPlugin();
            case "TrialSpawnerBlockEntity#tick" -> as(be, TrialSpawnerBlockEntity.class, key).tickByPlugin();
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
            case "JukeboxBlockEntity#song" -> {
                JukeboxSongs.Song song = value == null ? null : JukeboxSongs.byName((String) value);
                if (value != null && song == null) throw new IllegalArgumentException("unknown jukebox song " + value);
                NamedBlockEntityFields.setRaw(as(be, JukeboxBlockEntity.class, key), "song", song);
            }
            case "VaultBlockEntity#config" -> {
                VaultConfig c = VaultConfig.load(compound(key, value));
                if (c == null) throw new IllegalArgumentException("the activation range of a vault cannot exceed its deactivation range: " + value);
                as(be, VaultBlockEntity.class, key).setConfig(c);
            }
            case "VaultServerData#rewardedPlayers" -> as(be, VaultBlockEntity.class, key).serverData().replaceRewardedPlayers(uuids(key, value));
            case "VaultServerData#itemsToEject" -> as(be, VaultBlockEntity.class, key).serverData().replaceItemsToEject(itemList(key, value));
            case "VaultSharedData#connectedPlayers" -> as(be, VaultBlockEntity.class, key).sharedData().replaceConnectedPlayers(uuids(key, value));
            case "VaultSharedData#displayItem" -> {   // 아이템 또는 {기대, 다음, boolean[1]}
                VaultSharedData d = as(be, VaultBlockEntity.class, key).sharedData();
                if (!(value instanceof Object[] a)) d.putDisplayItem(item(key, value));
                else if (swaps(d.displayItem(), a[0], (boolean[]) a[2])) d.putDisplayItem(item(key, a[1]));
            }
            case "Data#currentVibration" -> {
                VibrationInfo v = value == null ? null : VibrationInfo.load(compound(key, value));
                if (value != null && v == null) throw new IllegalArgumentException("not a vibration: " + value);
                vibration(be, key).setCurrentVibration(v);
            }
            case "VibrationSelector#currentVibrationData" -> vibration(be, key).getSelectionStrategy().replace(compound(key, value));
            case "ConduitBlockEntity#destroyTarget" -> NamedBlockEntityFields.setRaw(as(be, ConduitBlockEntity.class, key), "destroyTarget", living(key, value));
            case "CreakingHeartBlockEntity#creakingInfo" -> {   // 엔티티 손잡이·UUID·null
                var heart = as(be, CreakingHeartBlockEntity.class, key);
                if (value instanceof java.util.UUID id) heart.creakingInfo(null, id);
                else heart.creakingInfo((org.domi.furnace.server.entity.Creaking) living(key, value), null);
            }
            case "CreakingHeartBlockEntity#emitterTarget" -> NamedBlockEntityFields.setRaw(as(be, CreakingHeartBlockEntity.class, key), "emitterTarget",
                    value instanceof double[] v ? new org.domi.furnace.server.entity.Vec3(v[0], v[1], v[2]) : null);
            case "BellBlockEntity#nearbyEntities" -> {
                List<LivingEntity> out = value == null ? null : new ArrayList<>();
                if (value != null) for (Object e : (List<?>) value) out.add(living(key, java.util.Objects.requireNonNull(e, key)));
                NamedBlockEntityFields.setRaw(as(be, BellBlockEntity.class, key), "nearbyEntities", out);
            }
            case "BrewingStandBlockEntity#ingredient" -> {
                Integer id = value == null ? Integer.valueOf(-1) : ItemContext.id("minecraft:item", (String) value);
                if (id == null) throw new IllegalArgumentException("unknown item " + value);
                NamedBlockEntityFields.setRaw(as(be, BrewingStandBlockEntity.class, key), "ingredientItem", (int) id);
            }
            case "BrewingStandBlockEntity#lastPotionCount" -> NamedBlockEntityFields.setRaw(as(be, BrewingStandBlockEntity.class, key), "lastPotionCount",
                    value == null ? null : ((boolean[]) value).clone());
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
