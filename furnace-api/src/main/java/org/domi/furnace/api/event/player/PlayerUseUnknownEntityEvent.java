// 플레이어가 서버에 없는 엔티티 번호를 누르거나 때렸을 때 플레이어를 가진 region 스레드에서 불린다. 플러그인이 패킷으로만 보여 준 가짜 엔티티의 클릭을 받을 때 쓴다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.math.Vector3d;

public final class PlayerUseUnknownEntityEvent extends PlayerEvent {

    private final int entityId;
    private final boolean attack;
    private final Hand hand;
    private final Vector3d clickedPosition;

    public PlayerUseUnknownEntityEvent(Player player, int entityId, boolean attack, Hand hand, Vector3d clickedPosition) {
        super(player);
        this.entityId = entityId;
        this.attack = attack;
        this.hand = hand;
        this.clickedPosition = clickedPosition;
    }

    /** 클라이언트가 보낸 엔티티 번호. */
    public int entityId() { return entityId; }

    /** 때린 것이면 참, 누른 것이면 거짓. */
    public boolean attack() { return attack; }

    /** 쓴 손. 때렸으면 주 손. */
    public Hand hand() { return hand; }

    /** 엔티티 발밑에서 잰 누른 자리. 자리 없이 온 클릭이면 null. */
    public Vector3d clickedPosition() { return clickedPosition; }
}
