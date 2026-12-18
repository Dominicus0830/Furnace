// 퇴비통에 퇴비 아이템이 들어갈 때(호퍼 등 엔티티가 아닌 쪽) 블록의 region 스레드에서 불린다(Paper CompostItemEvent). 취소할 수 없다.
// willRaiseLevel 은 이번에 단계가 오르는가(처음 값은 확률 판정 결과). 바꾸면 그대로 따른다. 아이템은 어느 쪽이든 하나 줄어든다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public class CompostItemEvent extends BlockEvent {

    private final ItemStack item;
    private boolean willRaiseLevel;

    public CompostItemEvent(String world, BlockPos pos, ItemStack item, boolean willRaiseLevel) {
        super(world, pos);
        this.item = item;
        this.willRaiseLevel = willRaiseLevel;
    }

    public ItemStack item() { return item; }

    public boolean willRaiseLevel() { return willRaiseLevel; }

    public void setWillRaiseLevel(boolean willRaiseLevel) { this.willRaiseLevel = willRaiseLevel; }
}
