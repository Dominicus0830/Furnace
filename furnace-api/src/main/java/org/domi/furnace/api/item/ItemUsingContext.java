// 오래 쓰기(활처럼 누르고 있기) 처리기({@link ItemBehavior#useTick}·{@link ItemBehavior#releaseUsing} …)가 받는 문맥. 그 region 스레드 안에서만 쓴다.
package org.domi.furnace.api.item;

import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.World;

public final class ItemUsingContext {
    private final Player player;
    private final World world;
    private final ItemStack stack;
    private final boolean mainHand;
    private final int usedTicks;
    private final int remainingTicks;
    private ItemStack replacement;
    private boolean stopped;

    public ItemUsingContext(Player player, World world, ItemStack stack, boolean mainHand, int usedTicks, int remainingTicks) {
        this.player = Objects.requireNonNull(player, "player");
        this.world = Objects.requireNonNull(world, "world");
        this.stack = Objects.requireNonNull(stack, "stack");
        this.mainHand = mainHand;
        this.usedTicks = usedTicks;
        this.remainingTicks = remainingTicks;
    }

    public Player player() { return player; }

    public World world() { return world; }

    /** 쓰고 있는 스택(부를 때의 값). */
    public ItemStack stack() { return stack; }

    public boolean mainHand() { return mainHand; }

    /** 누르고 있은 틱. 첫 {@link ItemBehavior#useTick} 이 0 이다. */
    public int usedTicks() { return usedTicks; }

    /** 다 쓸 때까지 남은 틱({@link ItemUseContext#startUsing} 에 준 값 - usedTicks). */
    public int remainingTicks() { return remainingTicks; }

    /** 활과 같은 당긴 세기 0~1(바닐라 BowItem.getPowerForTime: t = 누른 틱/20, (t² + 2t)/3, 최대 1). */
    public float bowPower() {
        float t = usedTicks / 20.0F;
        return Math.min(1.0F, (t * t + t * 2.0F) / 3.0F);
    }

    /** 처리기가 끝나면 쓰는 손을 이 스택으로 바꾼다(빈 스택이면 비운다). {@link ItemBehavior#cancelUsing} 에서는 아무 일도 하지 않는다. */
    public void setStack(ItemStack stack) { this.replacement = Objects.requireNonNull(stack, "stack"); }

    /** setStack 으로 정한 스택, 없으면 null. */
    public ItemStack replacement() { return replacement; }

    /** {@link ItemBehavior#useTick} 에서: 이 틱으로 쓰기를 끝낸다(다른 처리기는 더 불리지 않는다). 다른 처리기에서는 아무 일도 하지 않는다. */
    public void stop() { this.stopped = true; }

    public boolean stopped() { return stopped; }
}
