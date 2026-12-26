// 1.20.1 에는 서버 링크가 없어 불리지 않는다.
// 서버 링크 목록을 접속자에게 보내기 직전(Paper/Bukkit PlayerLinksSendEvent). 전역 스레드에서 불린다.
// links 는 이 접속자에게만 보낼 목록의 사본이다 — 바꾸면 이 접속자의 목록만 바뀐다(서버 전체 목록은 그대로). 비면 링크 패킷을 보내지 않는다.
// 이때 player 는 로그인 때 만든 플레이어(오버월드·월드 스폰·기본 설정·저장 데이터 없음) — Paper 와 같다. 월드에 들어갈 때 같은 객체가 쓰인다.
package org.domi.furnace.api.event.player;

import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.net.ServerLinks;

public final class PlayerLinksSendEvent extends PlayerEvent {

    private List<ServerLinks.Link> links;

    public PlayerLinksSendEvent(Player player, List<ServerLinks.Link> links) {
        super(player);
        this.links = List.copyOf(links);
    }

    public List<ServerLinks.Link> links() { return links; }

    public void links(List<ServerLinks.Link> links) { this.links = List.copyOf(links); }
}
