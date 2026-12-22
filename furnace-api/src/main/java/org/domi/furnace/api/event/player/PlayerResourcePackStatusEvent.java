// 플레이 중인 플레이어가 리소스 팩 요청에 응답했다(Bukkit PlayerResourcePackStatusEvent). 서버 팩·플러그인 팩·어떤 방법으로 보낸 팩이든,
// 중간 상태(ACCEPTED·DOWNLOADED)까지 응답마다 하나씩 온다. 필수 팩 거절로 내보내는 경우에도 내보낸 뒤 온다.
// 그 플레이어가 선 region 의 틱 스레드에서 불린다. 구성 단계 응답은 오지 않는다(그때는 플레이어가 없다 — PlayerConnection.lastResourcePackStatus 로 볼 수 있다).
package org.domi.furnace.api.event.player;

import java.util.UUID;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.net.ResourcePackStatus;

public final class PlayerResourcePackStatusEvent extends PlayerEvent {

    private final UUID id;
    private final ResourcePackStatus status;

    public PlayerResourcePackStatusEvent(Player player, UUID id, ResourcePackStatus status) {
        super(player);
        this.id = id;
        this.status = status;
    }

    /** 응답한 팩 번호. */
    public UUID id() { return id; }

    public ResourcePackStatus status() { return status; }
}
