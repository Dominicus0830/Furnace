// 플레이어가 화로류(화로·용광로·훈연기) 결과 칸에서 꺼낼 때, 쌓인 레시피마다 경험치 구슬을 내기 직전에 그 플레이어의 창을 처리하는 스레드에서 불린다.
// 꺼내기 자체는 막을 수 없고(이미 꺼냈다) 낼 경험치만 바꿀 수 있다. 호퍼로 빼거나 블록이 부서질 때는 부르지 않는다.
package org.domi.furnace.api.event.inventory;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.block.BlockEvent;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class FurnaceExtractEvent extends BlockEvent {

    private final Player player;
    private final ItemStack item;
    private final int amount;
    private int experience;

    public FurnaceExtractEvent(Player player, String world, BlockPos pos, ItemStack item, int amount, int experience) {
        super(world, pos);
        this.player = player;
        this.item = item;
        this.amount = amount;
        this.experience = experience;
    }

    public Player player() { return player; }

    /** 꺼낸 아이템(Shift 클릭으로 전부 옮긴 경우 바닐라처럼 빈 스택일 수 있다). */
    public ItemStack item() { return item; }

    /** 꺼낸 개수. */
    public int amount() { return amount; }

    public int experience() { return experience; }

    public void setExperience(int experience) { this.experience = experience; }
}
