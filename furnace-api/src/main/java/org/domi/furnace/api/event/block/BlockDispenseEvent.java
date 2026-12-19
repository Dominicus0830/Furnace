// 발사기가 아이템을 앞으로 던질 때, 아이템 개체를 만든 뒤 놓기 전에 그 칸 region 스레드에서 불린다(Bukkit BlockDispenseEvent, 기본 던지기 동작).
// 취소하면 던지지 않고 아이템도 그대로다. 아이템 종류를 바꾸면 바뀐 아이템의 발사 동작이 대신 돈다. 속도는 던져지는 개체의 처음 속도다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BlockDispenseEvent extends BlockEvent implements Cancellable {

    private ItemStack item;
    private double vx, vy, vz;
    private boolean cancelled;

    public BlockDispenseEvent(String world, BlockPos pos, ItemStack item, double vx, double vy, double vz) {
        super(world, pos);
        this.item = item;
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
    }

    public ItemStack item() { return item; }

    public void setItem(ItemStack item) { this.item = java.util.Objects.requireNonNull(item, "item"); }

    public double velocityX() { return vx; }

    public double velocityY() { return vy; }

    public double velocityZ() { return vz; }

    public void setVelocity(double x, double y, double z) {
        this.vx = x;
        this.vy = y;
        this.vz = z;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
