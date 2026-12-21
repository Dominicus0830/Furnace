// 플레이어가 급류 삼지창을 놓아 돌진하는 순간, 밀기 전에 불린다(Paper PlayerRiptideEvent). 취소할 수 없다.
// velocity 는 서버가 플레이어에게 더할 돌진 속도(방향 × 급류 세기)다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerRiptideEvent extends PlayerEvent {

    private final ItemStack item;
    private final double velocityX, velocityY, velocityZ;

    public PlayerRiptideEvent(Player player, ItemStack item, double velocityX, double velocityY, double velocityZ) {
        super(player);
        this.item = item;
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.velocityZ = velocityZ;
    }

    /** 쓴 삼지창. */
    public ItemStack item() { return item; }

    public double velocityX() { return velocityX; }
    public double velocityY() { return velocityY; }
    public double velocityZ() { return velocityZ; }
}
