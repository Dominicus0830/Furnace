package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 필드 리다이렉트 대상(block-core2.spec 의 {@code =>} 줄): 블록·블록 상태 shim 의 Paper 인스턴스 필드를 서버의 고정 블록 속성 표 값으로 보여 준다.
 * 값은 모두 고정 표라 어느 스레드에서 읽어도 된다(pure).
 */
public final class NmsBlockFields {

    private NmsBlockFields() {}

    private static final net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<Object>> LOOT_TABLE =
            net.minecraft.resources.ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace("loot_table"));

    private static int stateId(BlockBehaviour self) { return ((Block) self).defaultBlockState().furnaceStateId(); }

    /** 바닐라 Block.defaultBlockState 필드: 블록 표가 정한 기본 상태(손 Block.defaultBlockState() 와 같은 객체). */
    public static net.minecraft.world.level.block.state.BlockState defaultState(Block self) { return self.defaultBlockState(); }

    public static boolean hasCollision(BlockBehaviour self) { return NmsBlockStates.bridge().blockHasCollision(stateId(self)); }

    public static float speedFactor(BlockBehaviour self) { return NmsBlockStates.bridge().blockSpeedFactor(stateId(self)); }

    public static float jumpFactor(BlockBehaviour self) { return NmsBlockStates.bridge().blockJumpFactor(stateId(self)); }

    public static boolean dynamicShape(BlockBehaviour self) { return NmsBlockStates.bridge().blockDynamicShape(stateId(self)); }

    public static boolean isRandomlyTicking(BlockBehaviour self) { return NmsBlockStates.bridge().blockRandomTicksProperty(stateId(self)); }

    public static boolean ignitedByLava(BlockBehaviour.BlockStateBase self) { return NmsBlockStates.bridge().blockIgnitedByLava(self.furnaceStateId()); }

    /**
     * 바닐라 BlockStateBase.liquid = 블록 속성 Properties.liquid(). 1.21.1 바닐라·Paper Blocks 에서 liquid() 를 부르는 블록은 물·용암·거품 기둥
     * 셋뿐(Paper Blocks 바이트코드로 확인)이고 속성은 데이터로 바뀌지 않는다.
     */
    public static boolean stateLiquid(BlockBehaviour.BlockStateBase self) {
        Block b = self.getBlock();
        return b == net.minecraft.world.level.block.Blocks.WATER || b == net.minecraft.world.level.block.Blocks.LAVA
                || b == net.minecraft.world.level.block.Blocks.BUBBLE_COLUMN;
    }

    /** 바닐라 BlockBehaviour.drops: 드롭 표 열쇠(서버가 바닐라에서 뽑은 위치 — noLootTable 은 minecraft:empty = BuiltInLootTables.EMPTY). */
    public static net.minecraft.resources.ResourceKey<?> drops(BlockBehaviour self) {
        String id = NmsBlockStates.bridge().blockLootTable(stateId(self));
        if (id == null) throw new IllegalStateException("no loot table for " + self);
        // Registries.LOOT_TABLE 은 껍데기 멤버라 손 코드가 이름으로 못 부른다 — 열쇠는 내부 표로 같은 객체가 된다
        return net.minecraft.resources.ResourceKey.create(LOOT_TABLE, net.minecraft.resources.ResourceLocation.parse(id));
    }

    /** 바닐라 FlowerPotBlock.potted: 화분에 든 블록(빈 화분은 공기) — 블록 정의 인자 potted. */
    public static Block potted(net.minecraft.world.level.block.FlowerPotBlock self) { return NmsBlocks.get(param(self, "potted")); }

    /** 바닐라 LiquidBlock.fluid: 물·용암 원천 유체 — 블록 정의 인자 fluid. */
    public static net.minecraft.world.level.material.FlowingFluid fluid(net.minecraft.world.level.block.LiquidBlock self) {
        return switch (param(self, "fluid")) {
            case "minecraft:water" -> net.minecraft.world.level.material.Fluids.WATER;
            case "minecraft:lava" -> net.minecraft.world.level.material.Fluids.LAVA;
            default -> throw new IllegalStateException("unknown liquid block fluid: " + self);
        };
    }

    /**
     * 바닐라 GrowingPlantBlock.growthDirection: 하위 클래스 생성자가 넘기는 상수(Paper 바이트코드로 확인) — 늘어진 덩굴·동굴 덩굴은 아래,
     * 다시마·뒤틀린 덩굴은 위.
     */
    public static net.minecraft.core.Direction growthDirection(net.minecraft.world.level.block.GrowingPlantBlock self) {
        String id = ((Block) self).furnaceKey().toString();
        return switch (id) {
            case "minecraft:weeping_vines", "minecraft:weeping_vines_plant", "minecraft:cave_vines", "minecraft:cave_vines_plant" -> net.minecraft.core.Direction.DOWN;
            case "minecraft:kelp", "minecraft:kelp_plant", "minecraft:twisting_vines", "minecraft:twisting_vines_plant" -> net.minecraft.core.Direction.UP;
            default -> throw new IllegalStateException("unknown growing plant: " + id);
        };
    }

    /**
     * 바닐라 GrowingPlantBlock.shape: 하위 클래스 생성자가 넘기는 고정 모양 — getShape 가 상태와 상관없이 이 값을 돌려주므로 기본 상태의 바깥 모양
     * (서버가 바닐라에서 뽑은 상자)과 같다.
     */
    public static net.minecraft.world.phys.shapes.VoxelShape growingShape(net.minecraft.world.level.block.GrowingPlantBlock self) {
        return ((Block) self).defaultBlockState().getShape(null, net.minecraft.core.BlockPos.ZERO);
    }

    private static String param(Block self, String name) {
        String v = NmsBlockStates.bridge().blockParam(stateId(self), name);
        if (v == null) throw new IllegalStateException("block " + self + " has no definition parameter " + name);
        return v;
    }

    /** 바닐라 BlockStateBase.isRandomlyTicking 캐시: 블록 동작의 isRandomlyTicking(state) 값(서버 블록 동작 표). */
    public static boolean stateRandomlyTicking(BlockBehaviour.BlockStateBase self) { return self.isRandomlyTicking(); }
}
