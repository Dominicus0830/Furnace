// 여는 사람 수를 세는 블록 엔티티의 바탕(바닐라 ContainerOpenersCounter 를 가진 상자·통·엔더 상자·셜커 상자): 열린 수가 0↔1 일 때 소리·열림 상태,
// 바뀔 때마다 block_event, 열린 동안 5틱마다 실제로 연 플레이어를 다시 센다. startOpen/stopOpen/recheckOpen 은 그 블록의 region 스레드에서.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.entity.ContainerOpenersCounter")
public abstract class OpenersBlockEntity extends BlockEntity {

    /** 지금 이 용기를 열어 둔 사람 수(ContainerOpenersCounter). 틱 스레드에서만 바꾼다. */
    public volatile int openCount;

    protected OpenersBlockEntity(String type, Pos pos, int blockState) { super(type, pos, blockState); }

    /** 플러그인(Lidded#open)이 열어 둔 상태(Paper ContainerOpenersCounter.opened). 열린 수 다시 셀 때 한 명으로 친다. */
    public volatile boolean apiOpened;

    /** 뚜껑이 열린 쪽인가(바닐라 ChestLidController.shouldBeOpen — 상자·엔더 상자의 block_event 1 이 적는다). 서버 동작에는 쓰지 않는다. */
    protected volatile boolean lidOpen;

    /** 열린 창을 가진 플레이어가 있는 동안 5틱마다 다시 센다. */
    private static final int RECHECK_TICK_DELAY = 5;
    /** 누가 열었는지 모를 때 치는 블록 상호작용 거리(기본값). */
    private static final double INTERACTION_RANGE = 4.5;

    /** 연 사람들의 블록 상호작용 거리 가운데 가장 큰 값(ContainerOpenersCounter.maxInteractionRange) — 다시 셀 범위의 바탕. */
    private double maxInteractionRange;

    /** 이 종류가 여는 사람 수를 세는가(상자·통). 셜커 상자는 자기 방식으로 센다. */
    protected boolean usesOpenersCounter() { return false; }

    /** 열린 동안 5틱마다 실제 수를 다시 세는가(상자·통 — 셜커 상자는 아니다). */
    protected boolean rechecksOpeners() { return true; }

    /** 열린 수가 0 → 1 이 될 때(소리·열림 상태). */
    protected void onOpen(BlockLevel level, Pos pos, int state) {}

    /** 열린 수가 1 → 0 이 될 때. */
    protected void onClose(BlockLevel level, Pos pos, int state) {}

    /** 열린 수가 바뀔 때마다(old, now). */
    protected void openerCountChanged(BlockLevel level, Pos pos, int state, int old, int now) {}

    /** 플레이어가 이 용기를 열었다 — 그 블록의 region 스레드에서. (바닐라 startOpen → ContainerOpenersCounter.incrementOpeners) */
    public final void startOpen(BlockLevel level) { startOpen(level, null); }

    /** who: 연 플레이어(게임 이벤트의 출처 — 스컬크 감지기·워든이 누가 열었는지 안다). */
    public final void startOpen(BlockLevel level, Object who) {
        if (!usesOpenersCounter()) return;
        int state = level.getBlockState(pos);
        int old = openCount++;
        if (old == 0) {
            onOpen(level, pos, state);
            level.gameEventFrom("minecraft:container_open", pos, who, -1);
            if (rechecksOpeners()) scheduleRecheck(level, pos, state);
        }
        openerCountChanged(level, pos, state, old, openCount);
        maxInteractionRange = Math.max(who instanceof org.domi.furnace.server.entity.Player p ? p.blockInteractionRange()
                : who instanceof org.domi.furnace.server.entity.ContainerUser u ? u.getContainerInteractionRange() : INTERACTION_RANGE, maxInteractionRange);
    }

    /** 플레이어가 이 용기를 닫았다. (decrementOpeners) */
    public final void stopOpen(BlockLevel level) { stopOpen(level, null); }

    public final void stopOpen(BlockLevel level, Object who) {
        if (!usesOpenersCounter()) return;
        int state = level.getBlockState(pos);
        int old = openCount--;
        if (openCount == 0) {
            onClose(level, pos, state);
            level.gameEventFrom("minecraft:container_close", pos, who, -1);
            maxInteractionRange = 0.0;
        }
        openerCountChanged(level, pos, state, old, openCount);
    }

    /** 블록 tick 이 부른다: 이 용기를 실제로 열어 둔 플레이어 수로 바로잡는다(접속이 끊긴 사람 등). (recheckOpeners) */
    public final void recheckOpen(BlockLevel level) {
        if (!usesOpenersCounter() || !rechecksOpeners()) return;
        int state = level.getBlockState(pos);
        double radius = maxInteractionRange + 4.0;
        maxInteractionRange = 0.0;
        int count = level.countContainerOpeners(pos, radius, this, r -> maxInteractionRange = Math.max(r, maxInteractionRange)) + (apiOpened ? 1 : 0);
        int old = openCount;
        if (old != count) {
            boolean now = count != 0, was = old != 0;
            if (now && !was) {
                onOpen(level, pos, state);
                level.gameEvent("minecraft:container_open", pos, null, -1);
            } else if (!now) {
                onClose(level, pos, state);
                level.gameEvent("minecraft:container_close", pos, null, -1);
            }
            openCount = count;
        }
        openerCountChanged(level, pos, state, old, count);
        if (count > 0) scheduleRecheck(level, pos, state);
    }

    /** Paper CraftLidded#open: 소리·열림 상태를 내고 열린 쪽으로 표시한다(이미 열려 있으면 아무것도 안 함). 그 블록의 region 스레드에서. */
    public void apiOpen(BlockLevel level) {
        if (!apiOpened) {
            int state = level.getBlockState(pos);
            int count = openCount;
            onOpen(level, pos, state);
            openerCountChanged(level, pos, state, count, 1);
        }
        apiOpened = true;
    }

    /** Paper CraftLidded#close. */
    public void apiClose(BlockLevel level) {
        if (apiOpened) {
            int state = level.getBlockState(pos);
            int count = openCount;
            onClose(level, pos, state);
            openerCountChanged(level, pos, state, count, 0);
        }
        apiOpened = false;
    }

    private static void scheduleRecheck(BlockLevel level, Pos pos, int state) {
        level.scheduleTick(pos, org.domi.furnace.server.block.B.block(state), RECHECK_TICK_DELAY);
    }
    /** getEntitiesWithContainerOpen 이 비지 않았는가(구리 골렘이 줄을 설지 본다). */
    public boolean hasEntitiesWithContainerOpen(BlockLevel level) {
        return level.countContainerOpeners(pos, maxInteractionRange + 4.0, this, r -> {}) > 0;
    }
}
