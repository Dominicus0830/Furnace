package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.state.BlockBehaviour;
import org.domi.furnace.api.internal.BlockStateInternals;

/**
 * 필드 리다이렉트 대상(block-core2.spec 의 {@code =>} 줄, 2026-12-20): 블록 상태 shim 의 Paper 인스턴스 필드 중 Paper 가 상태를 만들 때(생성자)나 서버 시작 때
 * ({@code initCache}) 정해 두는 값을 서버 블록 표로 다시 계산한다. 모두 고정 표에서 나오므로 어느 스레드에서 읽어도 된다(pure).
 * <ul>
 *   <li>생성자 값(isSuffocating·isViewBlocking·emissiveRendering·instrument·spawnTerrainParticles): 바닐라처럼 블록 속성 묶음({@link NmsBlockBehaviourProperties})의 같은 이름 필드.</li>
 *   <li>initCache 값(shapeExceedsCube·isConditionallyFullOpaque·opacityIfCached·emptyCollisionShape): Paper 식 그대로, 캐시(BlockStateBase.Cache)가 있는 상태(동적 모양이 아닌 블록)는
 *       서버가 바닐라에서 뽑은 빈 세계 캐시 값(충돌 모양·빛 가림)으로, 없는 상태는 Paper 의 기본값으로.</li>
 * </ul>
 */
public final class NmsBlockStateFields {

    private NmsBlockStateFields() {}

    private static Object prop(BlockBehaviour.BlockStateBase self, String name) {
        return NmsBlockBehaviourProperties.field(NmsBlockBehaviourProperties.of(self.getBlock()), name);
    }

    /** Paper: 블록 속성 isSuffocating 술어(생성자가 옮겨 담는 같은 객체). */
    public static BlockBehaviour.StatePredicate isSuffocating(BlockBehaviour.BlockStateBase self) { return (BlockBehaviour.StatePredicate) prop(self, "isSuffocating"); }

    /** Paper: 블록 속성 isViewBlocking 술어. */
    public static BlockBehaviour.StatePredicate isViewBlocking(BlockBehaviour.BlockStateBase self) { return (BlockBehaviour.StatePredicate) prop(self, "isViewBlocking"); }

    /** Paper: 블록 속성 emissiveRendering 술어. */
    public static BlockBehaviour.StatePredicate emissiveRendering(BlockBehaviour.BlockStateBase self) { return (BlockBehaviour.StatePredicate) prop(self, "emissiveRendering"); }

    /** Paper: 블록 속성 instrument(소리 블록 악기). */
    public static net.minecraft.world.level.block.state.properties.NoteBlockInstrument instrument(BlockBehaviour.BlockStateBase self) {
        return (net.minecraft.world.level.block.state.properties.NoteBlockInstrument) prop(self, "instrument");
    }

    /** Paper: 블록 속성 spawnTerrainParticles. */
    public static boolean spawnTerrainParticles(BlockBehaviour.BlockStateBase self) { return (Boolean) prop(self, "spawnTerrainParticles"); }

    /** 캐시(BlockStateBase.Cache)가 있는 상태인가 — Paper initCache: 블록이 hasDynamicShape 이 아니면 만든다. */
    private static boolean cached(BlockBehaviour.BlockStateBase self) {
        return (NmsBlockStates.table().flags()[self.furnaceStateId()] & BlockStateInternals.DYNAMIC_SHAPE) == 0;
    }

    /**
     * Paper initCache: {@code cache == null || cache.largeCollisionShape}. largeCollisionShape 는 캐시 충돌 모양이 어느 축으로든 [0,1] 밖으로 나가는가
     * (빈 모양은 min=+무한·max=−무한이라 거짓).
     */
    public static boolean shapeExceedsCube(BlockBehaviour.BlockStateBase self) {
        if (!cached(self)) return true;
        double[] b = self.getCollisionShape(null, null).furnaceBoxes();
        for (int i = 0; i < b.length; i += 6) for (int k = 0; k < 3; k++) if (b[i + k] < 0.0 || b[i + 3 + k] > 1.0) return true;
        return false;
    }

    /** Paper(starlight) initCache: {@code canOcclude & useShapeForLightOcclusion}(생성자 값 둘의 논리곱 그대로). */
    public static boolean isConditionallyFullOpaque(BlockBehaviour.BlockStateBase self) { return self.canOcclude() & self.useShapeForLightOcclusion(); }

    // 1.21.2 부터 상태에 한 번 정해 두는 빛·가림 값: 같은 이름의 메서드와 같은 값이다
    public static int lightBlock(BlockBehaviour.BlockStateBase self) { return self.getLightBlock(); }

    public static boolean solidRender(BlockBehaviour.BlockStateBase self) { return self.isSolidRender(); }

    public static boolean propagatesSkylightDown(BlockBehaviour.BlockStateBase self) { return self.propagatesSkylightDown(); }

    public static net.minecraft.world.phys.shapes.VoxelShape occlusionShape(BlockBehaviour.BlockStateBase self) { return self.getOcclusionShape(); }

    public static net.minecraft.world.phys.shapes.VoxelShape[] occlusionShapesByFace(BlockBehaviour.BlockStateBase self) { return self.furnaceOcclusionFaces(); }

    /** Paper(moonrise) initCache: 캐시 있는 공기만 참. */
    public static boolean emptyConstantCollisionShape(BlockBehaviour.BlockStateBase self) { return self.moonrise$emptyContextCollisionShape(); }

    /** Paper(moonrise) initCache: 캐시가 있으면 캐시 충돌 모양이 비었는가, 없으면 거짓. */
    public static boolean emptyCollisionShape(BlockBehaviour.BlockStateBase self) {
        return cached(self) && self.getCollisionShape(null, null).isEmpty();
    }
}
