package org.bukkit.craftbukkit.scoreboard;

import com.google.common.base.Preconditions;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.compat.CompatInternals;

/**
 * Paper CraftScoreboardManager 와 같은 동작. 플레이어별 점수판·통계 기준 갱신·점수판 패킷 대상은 서버가 Paper 와 같게 맡는다
 * (서버 PlayerScoreboards): 플레이어 점수판은 화면 전용이고 팀 밀기·같은 팀 공격·명령은 늘 주 점수판, 퇴장하면 주 점수판으로 돌아간다.
 */
public final class CraftScoreboardManager implements ScoreboardManager {

    private static final CraftScoreboardManager INSTANCE = new CraftScoreboardManager();

    /** 플러그인이 만든 관리자의 주 점수판(서버 관리자면 null — 서버가 맡는다). 아래 둘도 플러그인 것만 쓴다. */
    private final CraftScoreboard ownMain;
    private final java.util.Map<java.util.UUID, CraftScoreboard> ownBoards = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Set<CraftScoreboard> ownAll = java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>()));

    private CraftScoreboardManager() { this.ownMain = null; }

    /** Paper 생성자: 서버 관리자와 따로 사는 관리자(플레이어별 점수판을 제 표에만 적고, 바꿀 때 화면을 한 번 바꿔 보낸다). */
    public CraftScoreboardManager(net.minecraft.server.MinecraftServer minecraftserver, net.minecraft.world.scores.Scoreboard scoreboardServer) {
        this.ownMain = CraftScoreboard.of(org.domi.furnace.compat.nms.NmsLinkedScoreboard.handleOf(scoreboardServer));
        ownAll.add(ownMain);
    }

    public static CraftScoreboardManager get() { return INSTANCE; }

    private static ScoreboardInternals bridge() { return CompatInternals.get().scoreboards(); }

    @Override
    public CraftScoreboard getMainScoreboard() { return ownMain != null ? ownMain : CraftScoreboard.of(bridge().main()); }

    @Override
    public CraftScoreboard getNewScoreboard() {
        org.spigotmc.AsyncCatcher.catchOp("scoreboard creation");
        CraftScoreboard board = CraftScoreboard.of(bridge().newBoard());
        if (ownMain != null) ownAll.add(board);
        return board;
    }

    /** Paper: 점수판을 통계·처치 점수가 오르는 목록에 올린다. Furnace 의 점수판은 만들 때 이미 올라 있다. */
    public void registerScoreboardForVanilla(CraftScoreboard scoreboard) {
        Preconditions.checkArgument(scoreboard != null, "scoreboard cannot be null");
        if (ownMain != null) ownAll.add(scoreboard);
    }

    /** 플레이어가 보는 점수판(따로 단 것이 없으면 주 점수판). */
    public CraftScoreboard getPlayerBoard(org.bukkit.craftbukkit.entity.CraftPlayer player) {
        if (ownMain != null) return ownBoards.getOrDefault(player.getUniqueId(), ownMain);
        return CraftScoreboard.of(bridge().playerBoard(player.getUniqueId()));
    }

    /** Paper removePlayer(퇴장 때 부른다): 플레이어별 점수판만 잊는다 — 화면에는 아무것도 보내지 않는다. */
    public void removePlayer(org.bukkit.craftbukkit.entity.CraftPlayer player) {
        if (ownMain != null) ownBoards.remove(player.getUniqueId());
        else bridge().forgetPlayerBoard(player.getUniqueId());
    }

    /** Paper forAllObjectives: 주 점수판과 플러그인 점수판 전부에서 그 기준의 목표마다 주인의 점수 칸을 건넨다(통계·처치 점수가 이것으로 오른다). */
    public void forAllObjectives(net.minecraft.world.scores.criteria.ObjectiveCriteria criteria, net.minecraft.world.scores.ScoreHolder holder,
            java.util.function.Consumer<net.minecraft.world.scores.ScoreAccess> consumer) {
        if (ownMain != null) {
            for (CraftScoreboard b : ownAll.toArray(CraftScoreboard[]::new)) org.domi.furnace.compat.nms.NmsLinkedScoreboard.of(b.board).forEachScore(criteria, holder, consumer);
            return;
        }
        for (ScoreboardInternals.Board b : bridge().all()) org.domi.furnace.compat.nms.NmsLinkedScoreboard.of(b).forEachScore(criteria, holder, consumer);
    }

    /** Paper setPlayerBoard: 예전 점수판 표시(목록·사이드바·이름 아래)·팀을 지우고 새 점수판 전부를 보낸다. */
    public void setPlayerBoard(org.bukkit.craftbukkit.entity.CraftPlayer player, Scoreboard scoreboard) {
        Preconditions.checkArgument(scoreboard instanceof CraftScoreboard, "Cannot set player scoreboard to an unregistered Scoreboard");
        if (ownMain != null) {
            CraftScoreboard old = getPlayerBoard(player), now = (CraftScoreboard) scoreboard;
            if (old.board == now.board) return;
            if (now == ownMain) ownBoards.remove(player.getUniqueId());
            else ownBoards.put(player.getUniqueId(), now);
            org.domi.furnace.compat.nms.NmsLinkedScoreboard.swapView(player.getHandle(), old.getHandle(), now.getHandle());
            return;
        }
        bridge().setPlayerBoard(player.getUniqueId(), ((CraftScoreboard) scoreboard).board);
    }
}
