package org.bukkit.craftbukkit.scoreboard;

import com.google.common.base.Preconditions;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.domi.furnace.api.internal.ScoreboardInternals;

/** Paper CraftScore 와 같은 동작(읽기 전용 기준 쓰기는 바닐라처럼 IllegalStateException). */
final class CraftScore implements Score {

    private final String entry;
    private final CraftObjective objective;

    CraftScore(CraftObjective objective, String entry) {
        this.objective = objective;
        this.entry = entry;
    }

    @Override
    public OfflinePlayer getPlayer() { return Bukkit.getOfflinePlayer(entry); }

    @Override
    public String getEntry() { return entry; }

    @Override
    public Objective getObjective() { return objective; }

    private ScoreboardInternals.Board board() { return objective.checkState().board; }

    private ScoreboardInternals.ScoreAccess access(ScoreboardInternals.Board board) {
        return board.score(entry, null, objective.handle(), false);
    }

    @Override
    public int getScore() {
        ScoreboardInternals.ScoreInfo s = board().scoreInfo(entry, objective.handle());
        return s != null ? s.value() : 0;
    }

    @Override
    public void setScore(int score) { access(board()).set(score); }

    @Override
    public boolean isScoreSet() { return board().scoreInfo(entry, objective.handle()) != null; }

    @Override
    public CraftScoreboard getScoreboard() { return objective.getScoreboard(); }

    @Override
    public void resetScore() { board().resetScore(entry, objective.handle()); }

}
