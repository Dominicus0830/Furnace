// 오른쪽 클릭 처리기({@link ItemBehavior#use}·{@link ItemBehavior#useOn})가 받는 문맥. 그 region 스레드 안에서만 쓴다.
package org.domi.furnace.api.item;

import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

public final class ItemUseContext {
    private final Player player;
    private final World world;
    private final ItemStack stack;
    private final boolean mainHand;
    private final BlockPos block;
    private final BlockFace face;
    private ItemStack replacement;

    public ItemUseContext(Player player, World world, ItemStack stack, boolean mainHand, BlockPos block, BlockFace face) {
        this.player = Objects.requireNonNull(player, "player");
        this.world = Objects.requireNonNull(world, "world");
        this.stack = Objects.requireNonNull(stack, "stack");
        this.mainHand = mainHand;
        this.block = block;
        this.face = face;
    }

    public Player player() { return player; }

    public World world() { return world; }

    /** 쓰는 손의 스택(부를 때의 값). */
    public ItemStack stack() { return stack; }

    public boolean mainHand() { return mainHand; }

    /** 클릭한 칸(useOn), 허공이면 null. */
    public BlockPos block() { return block; }

    /** 클릭한 면(useOn), 허공이면 null. */
    public BlockFace face() { return face; }

    /** 처리기가 끝나면 쓰는 손을 이 스택으로 바꾼다(빈 스택이면 비운다). 안 부르면 그대로. */
    public void setStack(ItemStack stack) { this.replacement = Objects.requireNonNull(stack, "stack"); }

    /** setStack 으로 정한 스택, 없으면 null. */
    public ItemStack replacement() { return replacement; }
}
