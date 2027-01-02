package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.compat.paper.ItemNbtCodec;

/**
 * 월드 밖(플러그인이 손으로 만든) 블록 엔티티의 {@code => server} 값 필드(2026-12-22). 저장되는 값은 자기 저장 꼴의 같은 칸에서 읽고 쓰고, 저장되지 않는 값은 그 객체에 딸린
 * 값으로 둔다(처음은 Paper 필드의 처음 값). 덕분에 Paper loadAdditional·saveAdditional 몸통이 월드 밖 객체에서도 돈다. 표에 없는 칸은 아직 잇지 않은 것이라 거절한다.
 */
public final class NmsDetachedFields {

    private NmsDetachedFields() {}

    /** saved 가 없으면 저장되지 않는 값(first 가 처음 값). */
    private record Row(Function<NbtCompound, Object> saved, BiConsumer<NbtCompound, Object> save, Object first) {}

    /** 저장되는 원시형·문자열 한 칸(없으면 first, 형식은 first 를 따른다). */
    private static Row tag(String tag, Object first) {
        return new Row(n -> {
            if (!n.contains(tag)) return first;
            return switch (first) {
                case Integer i -> n.getInt(tag);
                case Long l -> n.getLong(tag);
                case Float f -> n.getFloat(tag);
                case Double d -> n.getDouble(tag);
                case Boolean b -> n.getBoolean(tag);
                default -> n.getString(tag);
            };
        }, (n, v) -> {
            switch (v) {
                case null -> n.remove(tag);
                case Boolean b -> n.putBoolean(tag, b);
                default -> n.put(tag, v);
            }
        }, first);
    }

    private static Row unsaved(Object first) { return new Row(null, null, first); }

    /** 없을 수 있는 정수(없으면 null). */
    private static Row optionalInt(String tag) { return new Row(n -> n.contains(tag) ? (Object) n.getInt(tag) : null, tag(tag, 0).save, null); }

    /** 정수 셋(축마다 한 칸). */
    private static Row xyz(String prefix) {
        String[] k = {prefix + "X", prefix + "Y", prefix + "Z"};
        return new Row(n -> new int[] {n.getInt(k[0]), n.getInt(k[1]), n.getInt(k[2])}, (n, v) -> {
            for (int i = 0; i < 3; i++) n.putInt(k[i], ((int[]) v)[i]);
        }, null);
    }

    /** 저장 꼴 안 묶음 하나(parent) 안의 칸. */
    private static Row in(String parent, Row r) {
        return new Row(n -> r.saved.apply(n.get(parent) instanceof NbtCompound c ? c : new NbtCompound()), (n, v) -> {
            NbtCompound c = n.get(parent) instanceof NbtCompound o ? o : new NbtCompound();
            r.save.accept(c, v);
            n.put(parent, c);
        }, r.first);
    }

    /** 묶음 하나(없으면 null, orEmpty 면 빈 묶음). */
    private static Row compound(String tag, boolean orEmpty) {
        return new Row(n -> n.get(tag) instanceof NbtCompound c ? c : orEmpty ? new NbtCompound() : null, (n, v) -> {
            if (v == null) n.remove(tag);
            else n.put(tag, v);
        }, null);
    }

    /** UUID 목록(정수 넷씩). */
    private static Row uuids(String tag) {
        return new Row(n -> {
            List<UUID> out = new ArrayList<>();
            if (n.get(tag) instanceof NbtList l) for (Object e : l.values()) {
                int[] a = (int[]) e;
                out.add(new UUID((long) a[0] << 32 | a[1] & 0xFFFFFFFFL, (long) a[2] << 32 | a[3] & 0xFFFFFFFFL));
            }
            return out;
        }, (n, v) -> {
            NbtList l = new NbtList();
            for (Object o : (Collection<?>) v) {
                UUID u = (UUID) o;
                long m = u.getMostSignificantBits(), s = u.getLeastSignificantBits();
                l.add(new int[] {(int) (m >> 32), (int) m, (int) (s >> 32), (int) s});
            }
            n.put(tag, l);
        }, null);
    }

    /** 아이템 하나(비었으면 칸 없음). */
    private static Row item(String tag) { return new Row(n -> ItemNbtCodec.readOne(n, tag), (n, v) -> ItemNbtCodec.writeOne(n, tag, (ItemStack) v), null); }

    /** 아이템 목록(칸 번호 없음). */
    private static Row items(String tag) {
        return new Row(n -> {
            List<ItemStack> out = new ArrayList<>();
            if (n.get(tag) instanceof NbtList l) for (Object e : l.values()) out.add(ItemNbtCodec.readOne(new NbtCompound().put("v", e), "v"));
            return out;
        }, (n, v) -> {
            NbtList l = new NbtList();
            for (Object s : (List<?>) v) {
                NbtCompound c = new NbtCompound();
                ItemNbtCodec.writeOne(c, "v", (ItemStack) s);
                l.add(c.get("v"));
            }
            n.put(tag, l);
        }, null);
    }

    private static final String[] ROTATIONS = {"NONE", "CLOCKWISE_90", "CLOCKWISE_180", "COUNTERCLOCKWISE_90"};

    private static final Map<String, Row> ROWS = Map.ofEntries(
            Map.entry("JigsawBlockEntity#placementPriority", tag("placement_priority", 0)),
            Map.entry("JigsawBlockEntity#selectionPriority", tag("selection_priority", 0)),
            Map.entry("BeehiveBlockEntity#savedFlowerPos", new Row(n -> n.get("flower_pos") instanceof int[] p && p.length == 3 ? p.clone() : null, (n, v) -> {
                if (v == null) n.remove("flower_pos");
                else n.putIntArray("flower_pos", ((int[]) v).clone());
            }, null)),
            Map.entry("BrushableBlockEntity#lootTableSeed", tag("LootTableSeed", 0L)),
            Map.entry("BrushableBlockEntity#hitDirection", tag("hit_direction", -1)),
            Map.entry("BrushableBlockEntity#brushCount", unsaved(0)),
            Map.entry("BrushableBlockEntity#brushCountResetsAtTick", unsaved(0L)),
            Map.entry("BrushableBlockEntity#coolDownEndsAtTick", unsaved(0L)),
            Map.entry("AbstractFurnaceBlockEntity#cookSpeedMultiplier", tag("Paper.CookSpeedMultiplier", 1.0)),
            Map.entry("FurnaceBlockEntity#cookSpeedMultiplier", tag("Paper.CookSpeedMultiplier", 1.0)),
            Map.entry("AbstractFurnaceBlockEntity#litDuration", unsaved(0)),
            Map.entry("ComparatorBlockEntity#output", tag("OutputSignal", 0)),
            Map.entry("CommandBlockEntity#powered", tag("powered", false)),
            Map.entry("CommandBlockEntity#auto", tag("auto", false)),
            Map.entry("CommandBlockEntity#conditionMet", tag("conditionMet", false)),
            Map.entry("HopperBlockEntity#tickedGameTime", unsaved(0L)),
            Map.entry("ShulkerBoxBlockEntity#progress", unsaved(0f)),
            Map.entry("ShulkerBoxBlockEntity#progressOld", unsaved(0f)),
            Map.entry("ShulkerBoxBlockEntity#openCount", unsaved(0)),
            Map.entry("ShulkerBoxBlockEntity#animationStatus", unsaved("CLOSED")),
            Map.entry("BeaconBlockEntity#effectRange", tag("Paper.Range", -1.0)),
            Map.entry("BeaconBlockEntity#lastCheckY", unsaved(0)),
            Map.entry("BellBlockEntity#ticks", unsaved(0)),
            Map.entry("BellBlockEntity#shaking", unsaved(false)),
            Map.entry("BellBlockEntity#clickDirection", unsaved(-1)),
            Map.entry("BellBlockEntity#resonating", unsaved(false)),
            Map.entry("BellBlockEntity#resonationTicks", unsaved(0)),
            Map.entry("BellBlockEntity#lastRingTimestamp", unsaved(0L)),
            Map.entry("BrewingStandBlockEntity#brewTime", tag("BrewTime", 0)),
            Map.entry("BrewingStandBlockEntity#fuel", tag("Fuel", 0)),
            Map.entry("BrewingStandBlockEntity#recipeBrewTime", unsaved(400)),
            Map.entry("OpenersBlockEntity#openCount", unsaved(0)),
            Map.entry("OpenersBlockEntity#apiOpened", unsaved(false)),
            Map.entry("OpenersBlockEntity#lidOpen", unsaved(false)),
            Map.entry("JukeboxBlockEntity#song", unsaved(null)),
            Map.entry("JukeboxBlockEntity#ticksSinceSongStarted", tag("ticks_since_song_started", 0L)),
            Map.entry("VaultBlockEntity#config", compound("config", true)),
            Map.entry("VaultServerData#rewardedPlayers", in("server_data", uuids("rewarded_players"))),
            Map.entry("VaultServerData#stateUpdatingResumesAt", in("server_data", tag("state_updating_resumes_at", 0L))),
            Map.entry("VaultServerData#itemsToEject", in("server_data", items("items_to_eject"))),
            Map.entry("VaultServerData#totalEjectionsNeeded", unsaved(0)),   // 바닐라도 읽은 값을 되살리지 않는다
            Map.entry("VaultServerData#lastInsertFailTimestamp", unsaved(0L)),
            Map.entry("VaultServerData#isDirty", unsaved(false)),
            Map.entry("VaultSharedData#displayItem", in("shared_data", item("display_item"))),
            Map.entry("VaultSharedData#connectedPlayers", in("shared_data", uuids("connected_players"))),
            Map.entry("VaultSharedData#connectedParticlesRange", in("shared_data", tag("connected_particles_range", 4.5))),
            Map.entry("VaultSharedData#isDirty", unsaved(false)),
            Map.entry("Data#currentVibration", in("listener", compound("event", false))),
            Map.entry("Data#travelTimeInTicks", in("listener", tag("event_delay", 0))),
            Map.entry("Data#reloadVibrationParticle", unsaved(false)),
            Map.entry("VibrationSelector#currentVibrationData", in("listener", compound("selector", true))),
            Map.entry("ConduitBlockEntity#tickCount", unsaved(0)),
            Map.entry("ConduitBlockEntity#isActive", unsaved(false)),
            Map.entry("ConduitBlockEntity#isHunting", unsaved(false)),
            Map.entry("ConduitBlockEntity#nextAmbientSoundActivation", unsaved(0L)),
            Map.entry("LecternBlockEntity#page", tag("Page", 0)),
            Map.entry("LecternBlockEntity#pageCount", unsaved(0)),
            Map.entry("SculkSensorBlockEntity#lastVibrationFrequency", tag("last_vibration_frequency", 0)),
            Map.entry("SculkSensorBlockEntity#rangeOverride", optionalInt("Paper.ListenerRange")),
            Map.entry("SculkShriekerBlockEntity#warningLevel", tag("warning_level", 0)),
            Map.entry("SignBlockEntity#playerWhoMayEdit", unsaved(null)),
            Map.entry("StructureBlockEntity#name", tag("name", "")),
            Map.entry("StructureBlockEntity#author", tag("author", "")),
            Map.entry("StructureBlockEntity#metaData", tag("metadata", "")),
            Map.entry("StructureBlockEntity#mode", tag("mode", "DATA")),
            Map.entry("StructureBlockEntity#powered", tag("powered", false)),
            Map.entry("StructureBlockEntity#structurePos", xyz("pos")),
            Map.entry("StructureBlockEntity#structureSize", xyz("size")),
            Map.entry("StructureBlockEntity#rotation", new Row(n -> List.of(ROTATIONS).indexOf(n.getString("rotation")),
                    (n, v) -> n.putString("rotation", ROTATIONS[(Integer) v]), null)));

    private static Row row(BlockEntity be, String key) {
        Row r = ROWS.get(key);
        if (r == null) throw new UnsupportedNmsCall(key, "this field of a block entity outside a world is not linked yet");
        return r;
    }

    public static Object read(BlockEntity be, String key) {
        if (key.equals("BeehiveBlockEntity#stored")) return NmsBeehive.detachedStored(be);
        Row r = row(be, key);
        return r.saved == null ? be.furnaceOwn(key, () -> r.first) : r.saved.apply(be.furnaceDetachedSave());
    }

    public static void write(BlockEntity be, String key, Object v) {
        if (key.equals("BeehiveBlockEntity#stored")) {
            NmsBeehive.detachedStore(be, (List<?>) v);
            return;
        }
        if (key.startsWith("BeeData#")) {
            NmsBeehive.detachedBee(be, key, v);
            return;
        }
        Row r = row(be, key);
        if (r.saved == null) {
            be.furnaceSetOwn(key, v);
            return;
        }
        NbtCompound n = be.furnaceDetachedSave();
        r.save.accept(n, v);
        be.furnaceDetachedLoad(n);
    }
}
