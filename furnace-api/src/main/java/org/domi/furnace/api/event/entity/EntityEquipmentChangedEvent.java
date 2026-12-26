// 살아 있는 엔티티(플레이어 포함)의 장비 칸이 바뀐 걸 소유 스레드가 알아챌 때 한 번 불린다(Paper EntityEquipmentChangedEvent). 취소할 수 없다.
package org.domi.furnace.api.event.entity;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.item.ItemStack;

public final class EntityEquipmentChangedEvent extends EntityEvent {

    /** 바뀐 칸 하나. slot 은 바닐라 장비 칸 이름(mainhand, offhand, feet, legs, chest, head, body). */
    public record Change(String slot, ItemStack oldItem, ItemStack newItem) {}

    private final List<Change> changes;

    public EntityEquipmentChangedEvent(Entity entity, List<Change> changes) {
        super(entity);
        this.changes = List.copyOf(changes);
    }

    public List<Change> changes() { return changes; }
}
