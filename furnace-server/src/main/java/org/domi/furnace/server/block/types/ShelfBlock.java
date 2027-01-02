// 바닐라 ShelfBlock + SideChainPartBlock: 선반. 레드스톤으로 켜면 옆 선반(최대 3개)과 이어지고, 칸을 누르면 손(꺼짐)이나 핫바(켜짐)와 맞바꾼다.
package org.domi.furnace.server.block.types;

import java.util.LinkedList;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Orientation;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.entity.ShelfBlockEntity;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort({"net.minecraft.world.level.block.ShelfBlock", "net.minecraft.world.level.block.SideChainPartBlock"})
public class ShelfBlock extends BaseEntityBlock {

    private static final Prop POWERED = B.prop("powered"), FACING = B.prop("facing"), PART = B.prop("side_chain"),
            WATERLOGGED = B.prop("waterlogged");
    private static final String UNCONNECTED = "unconnected", RIGHT = "right", CENTER = "center", LEFT = "left";
    private static final int MAX_CHAIN = 3;

    public ShelfBlock(int block) { super(block); }

    private static int facing(int state) { return Dir.byName(FACING.valueName(state)); }

    private static String part(int state) { return PART.valueName(state); }

    private static boolean connectable(int state) { return B.isTag(state, "minecraft:wooden_shelves") && POWERED.is(state); }

    @Override
    public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(Pos pos, int state) { return new ShelfBlockEntity(pos, state); }

    // ------------------------------------------------------------------ 옆 사슬(SideChainPartBlock)

    private static String connectedRight(String p) { return p.equals(UNCONNECTED) || p.equals(LEFT) ? LEFT : CENTER; }

    private static String connectedLeft(String p) { return p.equals(UNCONNECTED) || p.equals(RIGHT) ? RIGHT : CENTER; }

    private static String disconnectedRight(String p) { return p.equals(UNCONNECTED) || p.equals(LEFT) ? UNCONNECTED : RIGHT; }

    private static String disconnectedLeft(String p) { return p.equals(UNCONNECTED) || p.equals(RIGHT) ? UNCONNECTED : LEFT; }

    private static Pos step(Pos pos, int dir, int n) {
        for (int i = 0; i < n; i++) pos = pos.relative(dir);
        return pos;
    }

    /** 그 칸이 이쪽을 보는 이어질 수 있는 선반이면 사슬 자리, 아니면 null. */
    private static String neighborPart(BlockLevel level, Pos pos, int facing) {
        int s = level.getBlockState(pos);
        return connectable(s) && facing(s) == facing ? part(s) : null;
    }

    private static void setPart(BlockLevel level, Pos pos, String to) {
        int s = level.getBlockState(pos);
        if (!part(s).equals(to)) level.setBlock(pos, PART.with(s, to), 3);
    }

    /** getAllBlocksConnectedTo: 왼쪽 끝부터 오른쪽 끝까지. */
    static List<Pos> connected(BlockLevel level, Pos pos) {
        int state = level.getBlockState(pos);
        if (!connectable(state)) return List.of();
        LinkedList<Pos> list = new LinkedList<>();
        list.add(pos);
        int facing = facing(state);
        walk(level, pos, facing, Dir.clockWise(facing), LEFT, list, true);
        walk(level, pos, facing, Dir.counterClockWise(facing), RIGHT, list, false);
        return list;
    }

    private static void walk(BlockLevel level, Pos pos, int facing, int dir, String towards, LinkedList<Pos> out, boolean first) {
        for (int i = 1; i < MAX_CHAIN; i++) {
            Pos p = step(pos, dir, i);
            String part = neighborPart(level, p, facing);
            if (part != null && (part.equals(CENTER) || part.equals(towards))) {
                if (first) out.addFirst(p);
                else out.addLast(p);
            }
            if (part == null || !part.equals(CENTER)) break;
        }
    }

    private static void disconnectNeighbors(BlockLevel level, Pos pos, int state) {
        int facing = facing(state);
        Pos left = pos.relative(Dir.clockWise(facing)), right = pos.relative(Dir.counterClockWise(facing));
        String l = neighborPart(level, left, facing);
        if (l != null) setPart(level, left, disconnectedRight(l));
        String r = neighborPart(level, right, facing);
        if (r != null) setPart(level, right, disconnectedLeft(r));
    }

    private static void connectOnPoweringUp(BlockLevel level, Pos pos, int state, int oldState) {
        if (!connectable(state)) return;
        // isBeingUpdatedByNeighbor
        if (!part(state).equals(UNCONNECTED) || connectable(oldState) && !part(oldState).equals(UNCONNECTED)) return;
        int facing = facing(state);
        Pos left = pos.relative(Dir.clockWise(facing)), right = pos.relative(Dir.counterClockWise(facing));
        String part = UNCONNECTED;
        String l = neighborPart(level, left, facing);
        int i = l != null ? connected(level, left).size() : 0;
        String r = neighborPart(level, right, facing);
        int j = r != null ? connected(level, right).size() : 0;
        int k = 1;
        if (i > 0 && k + i <= MAX_CHAIN) {
            part = connectedLeft(part);
            setPart(level, left, connectedRight(l));
            k += i;
        }
        if (j > 0 && k + j <= MAX_CHAIN) {
            part = connectedRight(part);
            setPart(level, right, connectedLeft(r));
        }
        setPart(level, pos, part);
    }

    // ------------------------------------------------------------------ 블록

    @Override
    public int getStateForPlacement(PlaceContext ctx) {
        int s = FACING.with(defaultState(), Dir.NAME[Dir.opposite(ctx.horizontalDirection())]);
        s = POWERED.with(s, ctx.level().hasNeighborSignal(ctx.clickedPos()));
        return WATERLOGGED.with(s, B.waterAt(ctx));
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        B.tickWaterlogged(state, level, pos);
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public void neighborChanged(int state, BlockLevel level, Pos pos, int sourceBlock, Orientation orientation, boolean moved) {
        boolean on = level.hasNeighborSignal(pos);
        if (POWERED.is(state) == on) return;
        int to = POWERED.with(state, on);
        if (!on) to = PART.with(to, UNCONNECTED);
        level.setBlock(pos, to, 3);
        level.playSound(null, pos, on ? "minecraft:block.shelf.activate" : "minecraft:block.shelf.deactivate", "blocks", 1.0F, 1.0F);
        level.gameEvent(on ? "minecraft:block_activate" : "minecraft:block_deactivate", pos, null, to);
    }

    @Override
    public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {
        if (POWERED.is(state)) connectOnPoweringUp(level, pos, state, oldState);
        else disconnectNeighbors(level, pos, state);
    }

    @Override
    public void onRemove(int state, BlockLevel level, Pos pos, int newState, boolean moved) {
        if (B.is(newState, block)) return;
        if (level.getBlockEntity(pos) instanceof ShelfBlockEntity be) {
            for (ItemStack s : be.items) if (!s.isEmpty()) level.dropItemStack(pos.x(), pos.y(), pos.z(), s);
            java.util.Arrays.fill(be.items, ItemStack.EMPTY);
        }
        super.onRemove(state, level, pos, newState, moved);
        level.updateNeighbourForOutputSignal(pos, block);
        disconnectNeighbors(level, pos, state);
    }

    @Override
    public InteractionResult useItemOn(ItemStack stack, int state, BlockLevel level, Pos pos, BlockActor player, int hand, Hit hit) {
        if (!(level.getBlockEntity(pos) instanceof ShelfBlockEntity be) || hand == BlockActor.OFF_HAND) return InteractionResult.PASS;
        int slot = SelectableSlot.hitSlot(hit, facing(state), 1, 3);
        if (slot < 0) return InteractionResult.PASS;
        if (!POWERED.is(state)) {
            // swapSingleItem
            ItemStack old = be.swapItemNoUpdate(slot, stack);
            ItemStack back = player.instabuild() && old.isEmpty() ? stack : old;
            player.setInventoryItem(player.selectedSlot(), back);
            be.setChanged(level, "minecraft:item_interact_finish");
            if (!old.isEmpty()) {
                play(level, pos, stack.isEmpty() ? "minecraft:block.shelf.take_item" : "minecraft:block.shelf.single_swap");
            } else {
                if (stack.isEmpty()) return InteractionResult.PASS;
                play(level, pos, "minecraft:block.shelf.place_item");
            }
            return InteractionResult.SUCCESS;
        }
        if (!swapHotbar(level, pos, player)) return InteractionResult.CONSUME;
        play(level, pos, "minecraft:block.shelf.multi_swap");
        return InteractionResult.SUCCESS;
    }

    private static boolean swapHotbar(BlockLevel level, Pos pos, BlockActor player) {
        List<Pos> list = connected(level, pos);
        if (list.isEmpty()) return false;
        boolean any = false;
        for (int i = 0; i < list.size(); i++) {
            if (!(level.getBlockEntity(list.get(i)) instanceof ShelfBlockEntity be)) continue;
            for (int j = 0; j < be.size(); j++) {
                int k = 9 - (list.size() - i) * be.size() + j;
                if (k < 0) continue;
                ItemStack mine = player.inventoryItem(k);
                ItemStack theirs = be.swapItemNoUpdate(j, mine);
                if (!mine.isEmpty() || !theirs.isEmpty()) {
                    player.setInventoryItem(k, theirs);
                    any = true;
                }
            }
            be.setChanged(level, "minecraft:entity_interact");
        }
        return any;
    }

    private static void play(BlockLevel level, Pos pos, String sound) { level.playSound(null, pos, sound, "blocks", 1.0F, 1.0F); }

    @Override
    public boolean hasAnalogOutputSignal(int state) { return true; }

    @Override
    public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos, int side) {
        if (side != Dir.opposite(facing(state)) || !(level.getBlockEntity(pos) instanceof ShelfBlockEntity be)) return 0;
        int out = 0;
        for (int i = 0; i < be.size(); i++) if (!be.items[i].isEmpty()) out |= 1 << i;
        return out;
    }
}
