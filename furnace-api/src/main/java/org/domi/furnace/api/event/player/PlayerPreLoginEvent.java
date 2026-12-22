// AsyncPlayerPreLoginEvent 다음에 전역 스레드에서 한 번 더 묻는다. 처음 값은 앞 이벤트의 결과이고, 구독자가 있으면 이 이벤트의 결과가 접속을 정한다.
// 구독자가 있는 동안 모든 접속이 전역 스레드를 거친다. 새 코드는 AsyncPlayerPreLoginEvent 를 쓴다(Bukkit 의 옛 PlayerPreLoginEvent 자리).
package org.domi.furnace.api.event.player;

import java.net.InetAddress;
import java.util.UUID;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.text.Text;

public final class PlayerPreLoginEvent extends Event {

    private final String name;
    private final UUID uniqueId;
    private final InetAddress address;
    private AsyncPlayerPreLoginEvent.Result result;
    private Text kickMessage;

    public PlayerPreLoginEvent(String name, UUID uniqueId, InetAddress address, AsyncPlayerPreLoginEvent.Result result, Text kickMessage) {
        this.name = name;
        this.uniqueId = uniqueId;
        this.address = address;
        this.result = result;
        this.kickMessage = kickMessage;
    }

    public String name() { return name; }

    public UUID uniqueId() { return uniqueId; }

    public InetAddress address() { return address; }

    public AsyncPlayerPreLoginEvent.Result result() { return result; }

    public Text kickMessage() { return kickMessage; }

    public void allow() {
        result = AsyncPlayerPreLoginEvent.Result.ALLOWED;
        kickMessage = Text.empty();
    }

    public void disallow(AsyncPlayerPreLoginEvent.Result result, Text message) {
        this.result = result;
        this.kickMessage = message;
    }
}
