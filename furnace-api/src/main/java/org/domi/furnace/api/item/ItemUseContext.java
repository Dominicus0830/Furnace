// 오른쪽 클릭 처리기({@link ItemBehavior#use}·{@link ItemBehavior#useOn}·{@link ItemBehavior#useOnEntity})가 받는 문맥. 그 region 스레드 안에서만 쓴다.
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
    private int usingTicks;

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

    /**
     * 처리기가 끝나면 이 손으로 오래 쓰기(활 당기기·먹기처럼 누르고 있기)를 시작한다. 누르는 동안 매 틱 {@link ItemBehavior#useTick}, 손을 떼면
     * {@link ItemBehavior#releaseUsing}, ticks 를 다 채우면 {@link ItemBehavior#finishUsing} 이 불린다. 결과가 PASS 여도 CONSUME 으로 본다.
     * 활처럼 놓을 때까지 두려면 72000(바닐라 활)을 준다. 이미 무언가를 쓰는 중이면 시작하지 않는다.
     * 당기는 자세는 클라이언트가 아이템 종류로 정한다(활·방패·삼지창·망원경 …, 음식 컴포넌트가 있으면 먹기, 그 밖에는 자세 없이 느려지기만).
     */
    public void startUsing(int ticks) {
        if (ticks < 1) throw new IllegalArgumentException("ticks must be at least 1: " + ticks);
        this.usingTicks = ticks;
    }

    /** startUsing 으로 정한 틱, 안 불렀으면 0. */
    public int usingTicks() { return usingTicks; }
}
