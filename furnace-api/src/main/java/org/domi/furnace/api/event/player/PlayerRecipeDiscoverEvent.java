// 플레이어가 모르던 조합법을 배우기 직전에 조합법마다 플레이어를 가진 region 스레드에서 불린다. 취소하면 그 조합법은 배우지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerRecipeDiscoverEvent extends PlayerEvent implements Cancellable {

    private final String recipe;
    private boolean cancelled;

    public PlayerRecipeDiscoverEvent(Player player, String recipe) {
        super(player);
        this.recipe = recipe;
    }

    /** 조합법 키(minecraft:stick). */
    public String recipe() { return recipe; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
