// 침대를 쓰려다 못 잘 때(Paper PlayerBedFailEnterEvent) 침대가 있는 region 스레드에서 불린다. PlayerBedEnterEvent 다음, 침대를 우클릭한 길에서만 부른다
// (이미 자는 중이거나 죽은 경우·플러그인이 DENY 한 경우도 OTHER_PROBLEM 으로 부른다).
// 취소하면 메시지도 폭발도 없다. willExplode(기본: 이 차원에서 침대가 안 통하면 true)이면 침대가 폭발하고, 아니면 message(기본: 문제의 메시지, 없을 수 있다)를 액션바로 보인다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerBedFailEnterEvent extends PlayerEvent implements Cancellable {

    /** Paper FailReason(바닐라 BedSleepingProblem 과 같은 순서). */
    public enum FailReason { NOT_POSSIBLE_HERE, NOT_POSSIBLE_NOW, TOO_FAR_AWAY, OBSTRUCTED, OTHER_PROBLEM, NOT_SAFE }

    private final FailReason reason;
    private final String world;
    private final BlockPos bed;
    private boolean willExplode;
    private Text message;
    private boolean cancelled;

    public PlayerBedFailEnterEvent(Player player, FailReason reason, String world, BlockPos bed, boolean willExplode, Text message) {
        super(player);
        this.reason = reason;
        this.world = world;
        this.bed = bed;
        this.willExplode = willExplode;
        this.message = message;
    }

    public FailReason reason() { return reason; }

    public String world() { return world; }

    /** 우클릭한 침대의 머리 칸. */
    public BlockPos bed() { return bed; }

    public boolean willExplode() { return willExplode; }

    public void willExplode(boolean willExplode) { this.willExplode = willExplode; }

    /** 보일 메시지, 없으면 null. */
    public Text message() { return message; }

    public void message(Text message) { this.message = message; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
