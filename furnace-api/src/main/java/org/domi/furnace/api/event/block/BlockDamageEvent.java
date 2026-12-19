// 플레이어가 블록을 부수기 시작할 때(생존 모드), 부수는 속도를 정한 뒤 그 칸 region 스레드에서 불린다(Bukkit BlockDamageEvent).
// 취소하면 부수기가 시작되지 않는다. instaBreak 는 한 번에 부술 수 있는가이고, 처리기가 켜면 바로 부순다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BlockDamageEvent extends BlockEvent implements Cancellable {

    private final Player player;
    private final String face;
    private final ItemStack item;
    private boolean instaBreak;
    private boolean cancelled;

    public BlockDamageEvent(String world, BlockPos pos, Player player, String face, ItemStack item, boolean instaBreak) {
        super(world, pos);
        this.player = player;
        this.face = face;
        this.item = item;
        this.instaBreak = instaBreak;
    }

    public Player player() { return player; }

    /** 누른 면(down, up, north …). */
    public String face() { return face; }

    public ItemStack item() { return item; }

    public boolean instaBreak() { return instaBreak; }

    public void setInstaBreak(boolean instaBreak) { this.instaBreak = instaBreak; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
