package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;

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

    private static final String[] ROTATIONS = {"NONE", "CLOCKWISE_90", "CLOCKWISE_180", "COUNTERCLOCKWISE_90"};

    private static final Map<String, Row> ROWS = Map.ofEntries(
            Map.entry("BeehiveBlockEntity#savedFlowerPos", new Row(n -> n.get("FlowerPos") instanceof NbtCompound p
                    ? new int[] {p.getInt("X"), p.getInt("Y"), p.getInt("Z")} : null, (n, v) -> {
                if (v == null) n.remove("FlowerPos");
                else n.put("FlowerPos", new NbtCompound().putInt("X", ((int[]) v)[0]).putInt("Y", ((int[]) v)[1]).putInt("Z", ((int[]) v)[2]));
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
            Map.entry("BrewingStandBlockEntity#tickedGameTime", unsaved(-1L)),
            Map.entry("OpenersBlockEntity#openCount", unsaved(0)),
            Map.entry("OpenersBlockEntity#apiOpened", unsaved(false)),
            Map.entry("OpenersBlockEntity#lidOpen", unsaved(false)),
            Map.entry("Data#currentVibration", in("listener", compound("event", false))),
            Map.entry("Data#travelTimeInTicks", in("listener", tag("event_delay", 0))),
            Map.entry("Data#reloadVibrationParticle", unsaved(false)),
            Map.entry("VibrationSelector#currentVibrationData", in("listener", compound("selector", true))),
            Map.entry("JukeboxBlockEntity#ticksSinceLastEvent", unsaved(0)),
            Map.entry("JukeboxBlockEntity#tickCount", tag("TickCount", 0L)),
            Map.entry("JukeboxBlockEntity#recordStartedTick", tag("RecordStartTick", 0L)),
            Map.entry("JukeboxBlockEntity#isPlaying", tag("IsPlaying", false)),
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
