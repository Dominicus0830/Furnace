// 귓속말 명령(/msg·/tell·/w)이 보내지기 직전에 불린다. 취소하면 보낸 쪽과 받는 쪽 모두에게 아무것도 가지 않는다.
package org.domi.furnace.api.event.server;

import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.text.Text;

public final class PrivateMessageEvent extends Event implements Cancellable {

    private final String senderName;
    private final Player sender;
    private final List<Player> targets;
    private final Text message;

    public PrivateMessageEvent(String senderName, Player sender, List<Player> targets, Text message) {
        this.senderName = senderName;
        this.sender = sender;
        this.targets = targets;
        this.message = message;
    }

    public String senderName() { return senderName; }

    /** 보낸 플레이어. 콘솔·명령 블록이면 null. */
    public Player sender() { return sender; }

    public List<Player> targets() { return targets; }

    public Text message() { return message; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
