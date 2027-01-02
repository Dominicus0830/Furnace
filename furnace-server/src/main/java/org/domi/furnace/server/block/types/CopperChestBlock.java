// 바닐라 CopperChestBlock: 구리 상자(밀랍 칠한 것). 어느 구리 상자와도 이어 붙고, 이어진 둘은 덜 녹슨 쪽으로 맞춘다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.CopperChestBlock")
public class CopperChestBlock extends ChestBlock {

    private static final String[] AGES = {"", "exposed_", "weathered_", "oxidized_"};

    public CopperChestBlock(int block) { super(block); }

    @Override
    public boolean chestCanConnectTo(int state) { return B.isTag(state, "minecraft:copper_chests"); }

    /** 산화 단계(getState): 밀랍 칠한 것도 같은 단계 이름을 갖는다. */
    public int weatherState() {
        for (int age = 3; age > 0; age--) {
            if (block == B.id(AGES[age] + "copper_chest") || block == B.id("waxed_" + AGES[age] + "copper_chest")) return age;
        }
        return 0;
    }

    public boolean isWaxed() { return true; }

    @Override
    public String openSound() { return sound("open"); }

    @Override
    public String closeSound() { return sound("close"); }

    private String sound(String event) {
        int age = weatherState();
        return "minecraft:block.copper_chest" + (age == 3 ? "_oxidized" : age == 2 ? "_weathered" : "") + "." + event;
    }

    @Override
    public boolean shouldChangedStateKeepBlockEntity(int oldState) { return B.isTag(oldState, "minecraft:copper_chests"); }

    @Override
    public int getStateForPlacement(PlaceContext ctx) {
        return leastOxidized(super.getStateForPlacement(ctx), ctx.level(), ctx.clickedPos());
    }

    /** getLeastOxidizedChestOfConnectedBlocks: 이어질 짝과 밀랍·산화 단계를 맞춘다. */
    private static int leastOxidized(int state, BlockLevel level, Pos pos) {
        if (!(BlockBehaviors.of(state) instanceof CopperChestBlock self) || self.isSingle(state)) return state;
        int other = level.getBlockState(self.connectedPos(state, pos));
        if (!(BlockBehaviors.of(other) instanceof CopperChestBlock partner)) return state;
        int a = state, b = other;
        if (self.isWaxed() != partner.isWaxed()) {
            a = unwax(self, state);
            b = unwax(partner, other);
        }
        int chosen = self.weatherState() <= partner.weatherState() ? a : b;
        return B.withPropertiesOf(B.block(chosen), a);
    }

    private static int unwax(CopperChestBlock chest, int state) {
        if (!chest.isWaxed()) return state;
        return B.withPropertiesOf(B.id(AGES[chest.weatherState()] + "copper_chest"), state);
    }

    /** getFromCopperBlock: 구리 블록(밀랍 포함) 자리에 놓을 구리 상자 상태 — 단계가 같은 밀랍 안 칠한 것. */
    public static int fromCopperBlock(int copperBlock, int facing, BlockLevel level, Pos pos) {
        int age = 0;
        for (int i = 0; i < 4; i++) {
            String n = i == 0 ? "copper_block" : AGES[i] + "copper";
            if (copperBlock == B.id(n) || copperBlock == B.id("waxed_" + n)) age = i;
        }
        CopperChestBlock chest = (CopperChestBlock) BlockBehaviors.ofBlock(B.id(AGES[age] + "copper_chest"));
        String type = chest.chestType(level, pos, facing);
        int state = TYPE.with(FACING.with(chest.defaultState(), Dir.NAME[facing]), type);
        return leastOxidized(state, level, pos);
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        int out = super.updateShape(state, dir, neighborState, level, pos, neighborPos);
        if (chestCanConnectTo(neighborState) && B.block(out) == block && !isSingle(out) && getConnectedDirection(out) == dir) {
            return B.withPropertiesOf(B.block(neighborState), out);
        }
        return out;
    }
}
