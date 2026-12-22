// TameableDeathMessageEvent — 길들인 동물이 죽어 주인에게 사망 메시지를 보내기 직전. 문구를 바꾸거나 취소할 수 있다. 그 동물의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.text.Text;

public final class TameableDeathMessageEvent extends EntityEvent implements Cancellable {

    private Text deathMessage;
    private boolean cancelled;

    public TameableDeathMessageEvent(Entity entity, Text deathMessage) {
        super(entity);
        this.deathMessage = deathMessage;
    }

    /** 보낼 문구. */
    public Text deathMessage() { return deathMessage; }

    public void deathMessage(Text deathMessage) { this.deathMessage = deathMessage; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
