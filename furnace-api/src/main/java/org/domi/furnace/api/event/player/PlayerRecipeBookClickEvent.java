// 플레이어가 조합법 책에서 조합법을 눌러 재료를 채우기 직전에 플레이어를 가진 region 스레드에서 불린다. 조합법과 모두 채우기를 바꿀 수 있고, 취소하면 채우지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerRecipeBookClickEvent extends PlayerEvent implements Cancellable {

    private String recipe;
    private boolean makeAll;
    private boolean cancelled;

    public PlayerRecipeBookClickEvent(Player player, String recipe, boolean makeAll) {
        super(player);
        this.recipe = recipe;
        this.makeAll = makeAll;
    }

    /** 누른 조합법 키. */
    public String recipe() { return recipe; }

    public void recipe(String recipe) { this.recipe = recipe; }

    /** 만들 수 있는 만큼 모두 채울지(쉬프트 누름). */
    public boolean makeAll() { return makeAll; }

    public void makeAll(boolean makeAll) { this.makeAll = makeAll; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
