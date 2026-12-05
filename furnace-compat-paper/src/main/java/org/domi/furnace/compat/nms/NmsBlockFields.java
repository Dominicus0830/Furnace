package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 필드 리다이렉트 대상(block-core2.spec 의 {@code =>} 줄): 블록·블록 상태 shim 의 Paper 인스턴스 필드를 서버의 고정 블록 속성 표 값으로 보여 준다.
 * 값은 모두 고정 표라 어느 스레드에서 읽어도 된다(pure).
 */
public final class NmsBlockFields {

    private NmsBlockFields() {}

    private static int stateId(BlockBehaviour self) { return ((Block) self).defaultBlockState().furnaceStateId(); }

    public static boolean hasCollision(BlockBehaviour self) { return NmsBlockStates.bridge().blockHasCollision(stateId(self)); }

    public static float speedFactor(BlockBehaviour self) { return NmsBlockStates.bridge().blockSpeedFactor(stateId(self)); }

    public static float jumpFactor(BlockBehaviour self) { return NmsBlockStates.bridge().blockJumpFactor(stateId(self)); }

    public static boolean dynamicShape(BlockBehaviour self) { return NmsBlockStates.bridge().blockDynamicShape(stateId(self)); }

    public static boolean isRandomlyTicking(BlockBehaviour self) { return NmsBlockStates.bridge().blockRandomTicksProperty(stateId(self)); }

    public static boolean ignitedByLava(BlockBehaviour.BlockStateBase self) { return NmsBlockStates.bridge().blockIgnitedByLava(self.furnaceStateId()); }

    /** 바닐라 BlockStateBase.isRandomlyTicking 캐시: 블록 동작의 isRandomlyTicking(state) 값(서버 블록 동작 표). */
    public static boolean stateRandomlyTicking(BlockBehaviour.BlockStateBase self) { return self.isRandomlyTicking(); }
}
