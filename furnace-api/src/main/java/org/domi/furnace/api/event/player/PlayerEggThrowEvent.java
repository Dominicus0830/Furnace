// 플레이어가 던진 달걀이 부딪혀 깨지는 순간 달걀의 region 스레드에서 불린다(Paper PlayerEggThrowEvent). 부화할지, 몇 마리인지, 무엇이 태어날지 바꿀 수 있다.
// 이어서 던진 이와 상관없이 ThrownEggHatchEvent 가 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;

public final class PlayerEggThrowEvent extends PlayerEvent {

    private final Entity egg;
    private boolean hatching;
    private int hatches;
    private String hatchType;

    public PlayerEggThrowEvent(Player player, Entity egg, boolean hatching, int hatches, String hatchType) {
        super(player);
        this.egg = egg;
        this.hatching = hatching;
        this.hatches = hatches;
        this.hatchType = hatchType;
    }

    /** 깨진 달걀. */
    public Entity egg() { return egg; }

    /** 부화하는가. */
    public boolean hatching() { return hatching; }

    public void hatching(boolean hatching) { this.hatching = hatching; }

    /** 부화하면 태어날 수(부화하지 않으면 쓰지 않는다). */
    public int hatches() { return hatches; }

    public void hatches(int hatches) { this.hatches = hatches; }

    /** 태어날 엔티티 종류(예: minecraft:chicken). */
    public String hatchType() { return hatchType; }

    public void hatchType(String hatchType) { this.hatchType = hatchType; }
}
