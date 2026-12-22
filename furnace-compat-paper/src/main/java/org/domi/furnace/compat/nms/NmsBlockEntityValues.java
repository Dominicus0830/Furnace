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

    public static int beaconLastCheckY(BlockEntity be) { return (Integer) read(be, "BeaconBlockEntity#lastCheckY"); }

    public static void beaconLastCheckY(BlockEntity be, int v) { write(be, "BeaconBlockEntity#lastCheckY", v); }

    public static int bellTicks(BlockEntity be) { return (Integer) read(be, "BellBlockEntity#ticks"); }

    public static void bellTicks(BlockEntity be, int v) { write(be, "BellBlockEntity#ticks", v); }

    public static boolean bellShaking(BlockEntity be) { return (Boolean) read(be, "BellBlockEntity#shaking"); }

    public static void bellShaking(BlockEntity be, boolean v) { write(be, "BellBlockEntity#shaking", v); }

    public static boolean bellResonating(BlockEntity be) { return (Boolean) read(be, "BellBlockEntity#resonating"); }

    public static void bellResonating(BlockEntity be, boolean v) { write(be, "BellBlockEntity#resonating", v); }

    public static int bellResonationTicks(BlockEntity be) { return (Integer) read(be, "BellBlockEntity#resonationTicks"); }

    public static void bellResonationTicks(BlockEntity be, int v) { write(be, "BellBlockEntity#resonationTicks", v); }

    public static int brewingBrewTime(BlockEntity be) { return (Integer) read(be, "BrewingStandBlockEntity#brewTime"); }

    public static void brewingBrewTime(BlockEntity be, int v) { write(be, "BrewingStandBlockEntity#brewTime", v); }

    public static int brewingFuel(BlockEntity be) { return (Integer) read(be, "BrewingStandBlockEntity#fuel"); }

    public static void brewingFuel(BlockEntity be, int v) { write(be, "BrewingStandBlockEntity#fuel", v); }

    public static int brewingRecipeBrewTime(BlockEntity be) { return (Integer) read(be, "BrewingStandBlockEntity#recipeBrewTime"); }

    public static void brewingRecipeBrewTime(BlockEntity be, int v) { write(be, "BrewingStandBlockEntity#recipeBrewTime", v); }

    public static int lecternPage(BlockEntity be) { return (Integer) read(be, "LecternBlockEntity#page"); }

    public static void lecternPage(BlockEntity be, int v) { write(be, "LecternBlockEntity#page", v); }

    public static int lecternPageCount(BlockEntity be) { return (Integer) read(be, "LecternBlockEntity#pageCount"); }

    public static void lecternPageCount(BlockEntity be, int v) { write(be, "LecternBlockEntity#pageCount", v); }

    public static float pistonProgress(BlockEntity be) { return (Float) read(be, "PistonMovingBlockEntity#progress"); }

    public static void pistonProgress(BlockEntity be, float v) { write(be, "PistonMovingBlockEntity#progress", v); }

    public static float pistonProgressO(BlockEntity be) { return (Float) read(be, "PistonMovingBlockEntity#progressO"); }

    public static void pistonProgressO(BlockEntity be, float v) { write(be, "PistonMovingBlockEntity#progressO", v); }

    public static boolean pistonExtending(BlockEntity be) { return (Boolean) read(be, "PistonMovingBlockEntity#extending"); }

    public static void pistonExtending(BlockEntity be, boolean v) { write(be, "PistonMovingBlockEntity#extending", v); }

    public static boolean pistonIsSourcePiston(BlockEntity be) { return (Boolean) read(be, "PistonMovingBlockEntity#isSourcePiston"); }

    public static void pistonIsSourcePiston(BlockEntity be, boolean v) { write(be, "PistonMovingBlockEntity#isSourcePiston", v); }

    public static long pistonLastTicked(BlockEntity be) { return (Long) read(be, "PistonMovingBlockEntity#lastTicked"); }

    public static void pistonLastTicked(BlockEntity be, long v) { write(be, "PistonMovingBlockEntity#lastTicked", v); }

    public static int pistonDeathTicks(BlockEntity be) { return (Integer) read(be, "PistonMovingBlockEntity#deathTicks"); }

    public static void pistonDeathTicks(BlockEntity be, int v) { write(be, "PistonMovingBlockEntity#deathTicks", v); }

    /** 서버가 번호(3D 데이터 값, -1 은 없음)로 드는 방향 칸. */
    private static net.minecraft.core.Direction direction(BlockEntity be, String key) {
        int d = (Integer) read(be, key);
        return d < 0 ? null : net.minecraft.core.Direction.from3DDataValue(d);
    }

    public static net.minecraft.core.Direction bellClickDirection(BlockEntity be) { return direction(be, "BellBlockEntity#clickDirection"); }

    public static void bellClickDirection(BlockEntity be, net.minecraft.core.Direction v) { write(be, "BellBlockEntity#clickDirection", v == null ? -1 : v.get3DDataValue()); }

    public static net.minecraft.core.Direction brushableHitDirection(BlockEntity be) { return direction(be, "BrushableBlockEntity#hitDirection"); }

    public static void brushableHitDirection(BlockEntity be, net.minecraft.core.Direction v) { write(be, "BrushableBlockEntity#hitDirection", v == null ? -1 : v.get3DDataValue()); }

    public static net.minecraft.core.Direction pistonDirection(BlockEntity be) { return direction(be, "PistonMovingBlockEntity#direction"); }

    public static void pistonDirection(BlockEntity be, net.minecraft.core.Direction v) { write(be, "PistonMovingBlockEntity#direction", v.get3DDataValue()); }

    /** 서버가 상태 번호로 드는 움직이는 블록. */
    public static net.minecraft.world.level.block.state.BlockState pistonMovedState(BlockEntity be) {
        return net.minecraft.world.level.block.Block.stateById((Integer) read(be, "PistonMovingBlockEntity#movedState"));
    }

    public static void pistonMovedState(BlockEntity be, net.minecraft.world.level.block.state.BlockState v) { write(be, "PistonMovingBlockEntity#movedState", v.furnaceStateId()); }

    public static Integer sculkRangeOverride(BlockEntity be) { return (Integer) read(be, "SculkSensorBlockEntity#rangeOverride"); }

    public static void sculkRangeOverride(BlockEntity be, Integer v) { write(be, "SculkSensorBlockEntity#rangeOverride", v); }

    private static final java.util.Map<BlockEntity, net.minecraft.world.inventory.ContainerData> CRAFTER_DATA =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** 바닐라 CrafterBlockEntity.containerData: 0..8 칸 잠금, 9 신호 받음(개수 10). 값은 서버 조합기의 것이고 블록 엔티티마다 같은 객체다. */
    public static net.minecraft.world.inventory.ContainerData crafterData(BlockEntity self) {
        return CRAFTER_DATA.computeIfAbsent(self, be -> {
            java.lang.ref.WeakReference<BlockEntity> ref = new java.lang.ref.WeakReference<>(be);   // 값이 열쇠를 붙잡지 않게
            return new net.minecraft.world.inventory.ContainerData() {
                @Override public int get(int i) { return ((int[]) read(ref.get(), "CrafterBlockEntity#containerData"))[i]; }
                @Override public void set(int i, int v) { write(ref.get(), "CrafterBlockEntity#containerData", new int[] {i, v}); }
                @Override public int getCount() { return 10; }
            };
        });
    }
}
