// 플레이어에게 명령 트리를 보내기 직전에 두 번 불린다(Paper AsyncPlayerSendCommandsEvent): 먼저 비동기(hasFiredAsync()==false), 이어서 전역 스레드에서 동기(true).
// root() 는 그 플레이어 몫으로 걸러 만든 복사본이다. 노드를 빼거나 더하거나 고치면 고친 트리가 클라이언트로 간다(서버 명령 트리는 그대로).
// 이어서 PlayerCommandSendEvent 가 불리고, 거기서 뺀 최상위 이름이 트리에서 빠진다. 처리기가 하나도 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.player;

import java.util.Objects;
import org.domi.furnace.api.command.ClientCommandNode;
import org.domi.furnace.api.entity.Player;

public final class AsyncPlayerSendCommandsEvent extends PlayerEvent {

    private final ClientCommandNode root;
    private final boolean hasFiredAsync;

    /** @param async 비동기 단계(서버의 명령 트리 만들기 스레드)에서 불리면 true */
    public AsyncPlayerSendCommandsEvent(Player player, boolean async, ClientCommandNode root, boolean hasFiredAsync) {
        super(player, async);
        this.root = Objects.requireNonNull(root, "root");
        this.hasFiredAsync = hasFiredAsync;
    }

    public ClientCommandNode root() { return root; }

    /** 비동기 단계를 이미 거쳤는가(두 번째 호출이면 true). */
    public boolean hasFiredAsync() { return hasFiredAsync; }
}
