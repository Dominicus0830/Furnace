package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** 필드 리다이렉트 {@code RedStoneWireBlock} 의 두 필드. crossState 는 Paper 생성자가 만드는 값 — 기본 상태에서 네 방향이 모두 {@code side}. */
public final class NmsRedstoneCross {

    private NmsRedstoneCross() {}

    public static BlockState crossState(RedStoneWireBlock self) {
        BlockState state = self.defaultBlockState();
        for (String direction : new String[] {"north", "east", "south", "west"}) state = side(state, state.getBlock().getStateDefinition().getProperty(direction));
        return state;
    }

    /** {@code RedStoneWireBlock.shouldSignal}: 세기를 재는 동안 가루가 신호를 내지 않게 하는 표시. 서버가 스레드마다 하나씩 들므로 서버가 재는 이웃 신호에도 먹는다. */
    public static boolean shouldSignal(RedStoneWireBlock self) { return NmsBlockStates.bridge().wireShouldSignal(); }

    public static void shouldSignal(RedStoneWireBlock self, boolean value) { NmsBlockStates.bridge().wireShouldSignal(value); }

    private static <T extends Comparable<T>> BlockState side(BlockState state, Property<T> property) {
        return (BlockState) state.setValue(property, property.getValue("side").orElseThrow());
    }
}
