package org.domi.furnace.compat.nms;

import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** 필드 리다이렉트 {@code RedStoneWireBlock.crossState}: Paper 생성자가 만드는 값 — 기본 상태에서 네 방향이 모두 {@code side}. */
public final class NmsRedstoneCross {

    private NmsRedstoneCross() {}

    public static BlockState crossState(RedStoneWireBlock self) {
        BlockState state = self.defaultBlockState();
        for (String direction : new String[] {"north", "east", "south", "west"}) state = side(state, state.getBlock().getStateDefinition().getProperty(direction));
        return state;
    }

    private static <T extends Comparable<T>> BlockState side(BlockState state, Property<T> property) {
        return (BlockState) state.setValue(property, property.getValue("side").orElseThrow());
    }
}
