// 달걀이 부딪혀 깨지는 순간(누가 던졌든, 발사기든) 달걀의 region 스레드에서 불린다(Paper ThrownEggHatchEvent). 플레이어가 던졌으면 PlayerEggThrowEvent 가 먼저다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;

public final class ThrownEggHatchEvent extends EntityEvent {

    private boolean hatching;
    private int hatches;
    private String hatchType;

    public ThrownEggHatchEvent(Entity entity, boolean hatching, int hatches, String hatchType) {
        super(entity);
        this.hatching = hatching;
        this.hatches = hatches;
        this.hatchType = hatchType;
    }

    /** 부화하는가. */
    public boolean hatching() { return hatching; }

    public void hatching(boolean hatching) { this.hatching = hatching; }

    /** 부화하면 태어날 수. */
    public int hatches() { return hatches; }

    public void hatches(int hatches) { this.hatches = hatches; }

    /** 태어날 엔티티 종류(예: minecraft:chicken). */
    public String hatchType() { return hatchType; }

    public void hatchType(String hatchType) { this.hatchType = hatchType; }
}
