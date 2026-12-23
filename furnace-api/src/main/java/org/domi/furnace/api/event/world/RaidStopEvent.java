// 습격이 사라지기 직전에 습격을 가진 region 스레드에서 불린다. 취소할 수 없다. 게임 규칙 disableRaids 로 멈출 때는 불리지 않는다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.world.RaidInfo;

public final class RaidStopEvent extends WorldEvent {

    private final RaidInfo raid;
    private final Reason reason;

    public RaidStopEvent(RaidInfo raid, Reason reason) {
        super(raid.dimension());
        this.raid = raid;
        this.reason = reason;
    }

    /** 이벤트 때의 습격 모습. */
    public RaidInfo raid() { return raid; }

    /** 사라지는 까닭. */
    public Reason reason() { return reason; }

    /** 사라지는 까닭: 평화로움 난이도, 너무 오래 걸림, 끝난 뒤 정리, 나올 자리가 없음, 마을이 아니게 됨. */
    public enum Reason { PEACE, TIMEOUT, FINISHED, UNSPAWNABLE, NOT_IN_VILLAGE }
}
