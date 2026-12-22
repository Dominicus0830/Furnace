// 금고(Vault·불길한 Vault) 블록의 상태가 바뀐 직후 블록의 region 스레드에서 불린다. 알림용이라 취소할 수 없다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.world.BlockPos;

public final class VaultStateChangeEvent extends BlockEvent {

    /** 바닐라 vault_state. */
    public enum State { INACTIVE, ACTIVE, UNLOCKING, EJECTING }

    private final State oldState, newState;

    public VaultStateChangeEvent(String world, BlockPos pos, State oldState, State newState) {
        super(world, pos);
        this.oldState = oldState;
        this.newState = newState;
    }

    public State oldState() { return oldState; }

    public State newState() { return newState; }
}
