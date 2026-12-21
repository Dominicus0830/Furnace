package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 값 필드 줄, 2026-12-21): 셜커 상자 progress·progressOld·openCount, 신호기 effectRange, 명령 블록 auto·conditionMet,
 * 깔때기 tickedGameTime, 수중 신호기 tickCount·isActive·isHunting·nextAmbientSoundActivation, 스컬크 비명 블록 warningLevel, 솔질 블록 brushCount 등.
 * 월드의 보기는 서버 블록 엔티티의 같은 이름 필드를 그 칸의 주인 스레드에서 읽고 쓴다({@link NmsBlockEntityFields}). 서버가 필드를 갱신하는 메서드 모양이 Paper 와 달라
 * 짝 증명(FieldProof)은 안 되므로 서버 값을 그대로 따라간다. 저장되지 않는 값이라 월드 밖(떨어진) 블록 엔티티는 담을 곳이 없어 던진다.
 */
public final class NmsBlockEntityValues {

    private NmsBlockEntityValues() {}

    private static Object read(BlockEntity be, String key) {
        if (be.furnaceViewChunk() == null) throw new UnsupportedNmsCall(key, "a block entity outside a world keeps only its saved form");
        return NmsBlockEntityFields.named(be, key);
    }

    private static void write(BlockEntity be, String key, Object v) {
        if (be.furnaceViewChunk() == null) throw new UnsupportedNmsCall(key, "a block entity outside a world keeps only its saved form");
        NmsBlockEntityFields.setNamed(be, key, v);
    }

    public static float shulkerProgress(BlockEntity be) { return (Float) read(be, "ShulkerBoxBlockEntity#progress"); }

    public static void shulkerProgress(BlockEntity be, float v) { write(be, "ShulkerBoxBlockEntity#progress", v); }

    public static float shulkerProgressOld(BlockEntity be) { return (Float) read(be, "ShulkerBoxBlockEntity#progressOld"); }

    public static void shulkerProgressOld(BlockEntity be, float v) { write(be, "ShulkerBoxBlockEntity#progressOld", v); }

    /** Paper {@code ShulkerBoxBlockEntity.animationStatus}: 서버 뚜껑 상태(같은 이름의 상수). */
    public static net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity.AnimationStatus shulkerAnimationStatus(BlockEntity be) {
        return net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity.AnimationStatus.valueOf((String) read(be, "ShulkerBoxBlockEntity#animationStatus"));
    }

    public static void shulkerAnimationStatus(BlockEntity be, net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity.AnimationStatus v) { write(be, "ShulkerBoxBlockEntity#animationStatus", v.name()); }

    public static int shulkerOpenCount(BlockEntity be) { return (Integer) read(be, "ShulkerBoxBlockEntity#openCount"); }

    public static void shulkerOpenCount(BlockEntity be, int v) { write(be, "ShulkerBoxBlockEntity#openCount", v); }

    public static double beaconEffectRange(BlockEntity be) { return (Double) read(be, "BeaconBlockEntity#effectRange"); }

    public static void beaconEffectRange(BlockEntity be, double v) { write(be, "BeaconBlockEntity#effectRange", v); }

    public static boolean commandBlockAuto(BlockEntity be) { return (Boolean) read(be, "CommandBlockEntity#auto"); }

    public static void commandBlockAuto(BlockEntity be, boolean v) { write(be, "CommandBlockEntity#auto", v); }

    public static boolean commandBlockConditionMet(BlockEntity be) { return (Boolean) read(be, "CommandBlockEntity#conditionMet"); }

    public static void commandBlockConditionMet(BlockEntity be, boolean v) { write(be, "CommandBlockEntity#conditionMet", v); }

    public static long hopperTickedGameTime(BlockEntity be) { return (Long) read(be, "HopperBlockEntity#tickedGameTime"); }

    public static void hopperTickedGameTime(BlockEntity be, long v) { write(be, "HopperBlockEntity#tickedGameTime", v); }

    public static int conduitTickCount(BlockEntity be) { return (Integer) read(be, "ConduitBlockEntity#tickCount"); }

    public static void conduitTickCount(BlockEntity be, int v) { write(be, "ConduitBlockEntity#tickCount", v); }

    public static boolean conduitIsActive(BlockEntity be) { return (Boolean) read(be, "ConduitBlockEntity#isActive"); }

    public static void conduitIsActive(BlockEntity be, boolean v) { write(be, "ConduitBlockEntity#isActive", v); }

    public static boolean conduitIsHunting(BlockEntity be) { return (Boolean) read(be, "ConduitBlockEntity#isHunting"); }

    public static void conduitIsHunting(BlockEntity be, boolean v) { write(be, "ConduitBlockEntity#isHunting", v); }

    public static long conduitNextAmbientSoundActivation(BlockEntity be) { return (Long) read(be, "ConduitBlockEntity#nextAmbientSoundActivation"); }

    public static void conduitNextAmbientSoundActivation(BlockEntity be, long v) { write(be, "ConduitBlockEntity#nextAmbientSoundActivation", v); }

    public static int shriekerWarningLevel(BlockEntity be) { return (Integer) read(be, "SculkShriekerBlockEntity#warningLevel"); }

    public static void shriekerWarningLevel(BlockEntity be, int v) { write(be, "SculkShriekerBlockEntity#warningLevel", v); }

    public static int brushableBrushCount(BlockEntity be) { return (Integer) read(be, "BrushableBlockEntity#brushCount"); }

    public static void brushableBrushCount(BlockEntity be, int v) { write(be, "BrushableBlockEntity#brushCount", v); }

    public static long brushableBrushCountResetsAtTick(BlockEntity be) { return (Long) read(be, "BrushableBlockEntity#brushCountResetsAtTick"); }

    public static void brushableBrushCountResetsAtTick(BlockEntity be, long v) { write(be, "BrushableBlockEntity#brushCountResetsAtTick", v); }

    public static long brushableCoolDownEndsAtTick(BlockEntity be) { return (Long) read(be, "BrushableBlockEntity#coolDownEndsAtTick"); }

    public static void brushableCoolDownEndsAtTick(BlockEntity be, long v) { write(be, "BrushableBlockEntity#coolDownEndsAtTick", v); }

    public static long brushableLootTableSeed(BlockEntity be) { return (Long) read(be, "BrushableBlockEntity#lootTableSeed"); }

    public static void brushableLootTableSeed(BlockEntity be, long v) { write(be, "BrushableBlockEntity#lootTableSeed", v); }
}
