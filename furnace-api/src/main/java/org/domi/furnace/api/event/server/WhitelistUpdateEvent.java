// 화이트리스트에 계정을 넣거나 빼기 직전에 불린다(Paper WhitelistStateUpdateEvent). 취소하면 목록이 그대로다.
package org.domi.furnace.api.event.server;

import java.util.UUID;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;

public final class WhitelistUpdateEvent extends Event implements Cancellable {

    private final UUID uuid;
    private final String name;
    private final boolean added;
    private boolean cancelled;

    public WhitelistUpdateEvent(UUID uuid, String name, boolean added) {
        this.uuid = uuid;
        this.name = name;
        this.added = added;
    }

    public UUID uuid() { return uuid; }

    public String name() { return name; }

    /** 넣는 중이면 참, 빼는 중이면 거짓. */
    public boolean isAdded() { return added; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
