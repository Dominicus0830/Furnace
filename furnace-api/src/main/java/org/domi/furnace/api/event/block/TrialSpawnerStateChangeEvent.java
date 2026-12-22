// 시련 생성기 블록의 상태가 바뀐 직후 블록의 region 스레드에서 불린다. 알림용이라 취소할 수 없다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.world.BlockPos;

public final class TrialSpawnerStateChangeEvent extends BlockEvent {

    /** 바닐라 trial_spawner_state. */
    public enum State { INACTIVE, WAITING_FOR_PLAYERS, ACTIVE, WAITING_FOR_REWARD_EJECTION, EJECTING_REWARD, COOLDOWN }

    private final State oldState, newState;
    private final boolean ominous;

    public TrialSpawnerStateChangeEvent(String world, BlockPos pos, State oldState, State newState, boolean ominous) {
        super(world, pos);
        this.oldState = oldState;
        this.newState = newState;
        this.ominous = ominous;
    }

    public State oldState() { return oldState; }

    public State newState() { return newState; }

    /** 불길한 생성기인가. */
    public boolean ominous() { return ominous; }
}
