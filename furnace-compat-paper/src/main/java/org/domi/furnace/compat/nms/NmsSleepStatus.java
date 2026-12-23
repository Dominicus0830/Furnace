package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.domi.furnace.compat.CompatInternals;

/**
 * 서버 레벨의 잠 상태(바닐라 {@code ServerLevel.sleepStatus}, 2026-12-18): 그 차원 서버 잠 상태(서버 밤 건너뛰기·"N/M 명 자는 중" 알림이 보는 것)를
 * 그대로 읽고 쓴다. 껍데기 {@code SleepStatus} 의 Paper 생성자로 빈 것을 만든 뒤 공개 멤버를 전부 덮는다(비공개 필드는 쓰지 않는다).
 * 서버 잠 상태는 동기화돼 있어 아무 스레드에서 부른다. 계산식(sleepersNeeded)은 바닐라 그대로 서버가 한다.
 */
public final class NmsSleepStatus extends SleepStatus {

    private final ServerLevel level;

    public NmsSleepStatus(ServerLevel level) {
        super();
        this.level = level;
    }

    private org.domi.furnace.api.world.World world() { return level.getWorld().furnaceHandle(); }

    private static List<UUID> ids(List<ServerPlayer> players) {
        List<UUID> out = new ArrayList<>(players.size());
        for (ServerPlayer p : players) out.add(p.getUUID());
        return out;
    }

    /** 바닐라: sleepingPlayers ≥ sleepersNeeded(percentage). */
    @Override public boolean areEnoughSleeping(int percentage) {
        int[] c = CompatInternals.get().sleepCounts(world());
        return c[1] >= needed(c[0], percentage);
    }

    @Override public boolean areEnoughDeepSleeping(int percentage, List<ServerPlayer> players) {
        return CompatInternals.get().sleepEnoughDeep(world(), percentage, ids(players));
    }

    @Override public int sleepersNeeded(int percentage) { return needed(CompatInternals.get().sleepCounts(world())[0], percentage); }

    /** 바닐라 sleepersNeeded: max(1, Mth.ceil(activePlayers * percentage / 100.0F)). */
    private static int needed(int active, int percentage) {
        float f = active * percentage / 100.0F;
        int i = (int) f;
        return Math.max(1, f > i ? i + 1 : i);
    }

    @Override public void removeAllSleepers() { CompatInternals.get().sleepRemoveAll(world()); }

    @Override public int amountSleeping() { return CompatInternals.get().sleepCounts(world())[1]; }

    @Override public boolean update(List<ServerPlayer> players) { return CompatInternals.get().sleepUpdate(world(), ids(players)); }
}
