// 플레이어가 아이템으로 발사체를 던질 때(Paper PlayerLaunchProjectileEvent): 눈덩이·달걀·엔더 진주·경험치 병·물약·바람 충격구·폭죽(블록 위)에서
// 발사체를 만들고 쏜 직후(월드에 넣기 전) 소유 region 스레드에서 불린다. projectile 은 아직 월드에 없는 엔티티의 핸들(스폰 이벤트와 같다).
// 취소하면 던지지 않는다. consumeItem 을 끄면 던져도 아이템이 줄지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerLaunchProjectileEvent extends PlayerEvent implements Cancellable {

    private final ItemStack item;
    private final Entity projectile;
    private boolean consumeItem = true;
    private boolean cancelled;

    public PlayerLaunchProjectileEvent(Player player, ItemStack item, Entity projectile) {
        super(player);
        this.item = item;
        this.projectile = projectile;
    }

    public ItemStack item() { return item; }

    public Entity projectile() { return projectile; }

    public boolean consumeItem() { return consumeItem; }

    public void consumeItem(boolean consumeItem) { this.consumeItem = consumeItem; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
