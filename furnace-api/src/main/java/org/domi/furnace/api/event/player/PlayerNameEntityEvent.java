// PlayerNameEntityEvent — 플레이어가 이름표로 엔티티의 이름을 짓기 직전. 이름과 대상을 바꾸거나 취소할 수 있다. 대상의 region 스레드에서 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.text.Text;

public final class PlayerNameEntityEvent extends PlayerEvent implements Cancellable {

    private Entity entity;
    private Text name;
    private boolean persistent;
    private boolean cancelled;

    public PlayerNameEntityEvent(Player player, Entity entity, Text name, boolean persistent) {
        super(player);
        this.entity = entity;
        this.name = name;
        this.persistent = persistent;
    }

    /** 이름을 받을 생물. */
    public Entity entity() { return entity; }

    public void entity(Entity entity) { this.entity = entity; }

    /** 새 이름. null 이면 이름을 지운다. */
    public Text name() { return name; }

    public void name(Text name) { this.name = name; }

    /** 몹이 저절로 사라지지 않게 하는가. */
    public boolean persistent() { return persistent; }

    public void persistent(boolean persistent) { this.persistent = persistent; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
