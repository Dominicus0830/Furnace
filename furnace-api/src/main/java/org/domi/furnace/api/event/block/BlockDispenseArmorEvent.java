// 발사기가 앞 칸 생물에게 갑옷(장착 아이템)을 입히기 직전, 입을 생물을 고른 뒤 그 칸 region 스레드에서 불린다(Bukkit BlockDispenseArmorEvent).
// 취소하면 입히지 않고 아이템을 앞으로 던진다. 아이템을 바꾸면 스택은 줄지 않고, 바뀐 아이템에 발사 동작이 있으면 그 동작이 대신 돈다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BlockDispenseArmorEvent extends BlockEvent implements Cancellable {

    private ItemStack item;
    private final Entity target;
    private boolean cancelled;

    public BlockDispenseArmorEvent(String world, BlockPos pos, ItemStack item, Entity target) {
        super(world, pos);
        this.item = item;
        this.target = target;
    }

    public ItemStack item() { return item; }

    public void setItem(ItemStack item) { this.item = java.util.Objects.requireNonNull(item, "item"); }

    /** 입을 생물(플레이어 포함). */
    public Entity target() { return target; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
