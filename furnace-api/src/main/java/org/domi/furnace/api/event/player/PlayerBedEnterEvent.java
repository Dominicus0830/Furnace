// 침대를 쓰려 할 때 침대가 있는 region 스레드에서 불린다. Paper 처럼 바닐라 검사 결과(result)가 나온 뒤에 불리므로 잘 수 있는 경우(OK)뿐 아니라
// 못 자는 이유(NOT_POSSIBLE_HERE·NOT_POSSIBLE_NOW·TOO_FAR_AWAY·OBSTRUCTED·NOT_SAFE)일 때도 불린다. 이미 자고 있거나 죽은 경우(OTHER_PROBLEM)는 불리지 않는다.
// useBed 로 결과를 뒤집는다: ALLOW 는 검사 결과와 상관없이 잠들고, DENY 는 못 자게 하며(메시지 없음), DEFAULT 는 result 대로다.
// 취소 = DENY, 또는 DEFAULT 인데 result 가 OK 가 아닌 경우다(Paper 와 같다). 리스폰 지점은 이 이벤트 앞에서 이미 정해진 뒤이며 바닐라 순서와 같다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockSnapshot;

public final class PlayerBedEnterEvent extends PlayerEvent implements Cancellable {

    /** 바닐라 검사 결과(Player.BedSleepingProblem 에서 OTHER_PROBLEM 을 뺀 것). */
    public enum Result { OK, NOT_POSSIBLE_HERE, NOT_POSSIBLE_NOW, TOO_FAR_AWAY, OBSTRUCTED, NOT_SAFE }

    /** 플러그인이 정하는 결과(Bukkit Event.Result). */
    public enum UseBed { DEFAULT, ALLOW, DENY }

    private final BlockSnapshot bed;
    private final Result result;
    private UseBed useBed = UseBed.DEFAULT;

    public PlayerBedEnterEvent(Player player, BlockSnapshot bed) { this(player, bed, Result.OK); }

    public PlayerBedEnterEvent(Player player, BlockSnapshot bed, Result result) {
        super(player);
        this.bed = bed;
        this.result = result;
    }

    /** 침대 머리 칸. */
    public BlockSnapshot bed() { return bed; }

    /** 바닐라 검사 결과. */
    public Result result() { return result; }

    public UseBed useBed() { return useBed; }

    public void setUseBed(UseBed useBed) { this.useBed = java.util.Objects.requireNonNull(useBed, "useBed"); }

    @Override
    public boolean isCancelled() { return useBed == UseBed.DENY || useBed == UseBed.DEFAULT && result != Result.OK; }

    @Override
    public void setCancelled(boolean cancelled) { useBed = cancelled ? UseBed.DENY : useBed == UseBed.DENY ? UseBed.DEFAULT : useBed; }
}
