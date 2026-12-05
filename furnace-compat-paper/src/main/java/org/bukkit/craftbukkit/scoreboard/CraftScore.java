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

    @Override
    public boolean isTriggerable() {
        if (objective.getTrackedCriteria() != Criteria.TRIGGER) return false;
        ScoreboardInternals.ScoreInfo s = board().scoreInfo(entry, objective.handle());
        return s != null && !s.locked();
    }

    @Override
    public void setTriggerable(boolean triggerable) {
        Preconditions.checkArgument(objective.getTrackedCriteria() == Criteria.TRIGGER, "the criteria isn't 'trigger'");
        ScoreboardInternals.Board board = board();
        if (triggerable) access(board).unlock();
        else access(board).lock();
    }

    @Override
    public Component customName() {
        ScoreboardInternals.Board board = board();
        if (board.scoreInfo(entry, objective.handle()) == null) return null;
        return CraftScoreboard.adventure(access(board).display());
    }

    @Override
    public io.papermc.paper.scoreboard.numbers.NumberFormat numberFormat() {
        ScoreboardInternals.ScoreInfo s = board().scoreInfo(entry, objective.handle());
        if (s == null || s.numberFormat() == null) return null;
        return CraftScoreboard.toPaper(s.numberFormat());
    }

    @Override
    public void numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat format) {
        access(board()).numberFormatOverride(format == null ? null : CraftScoreboard.toServer(format));
    }

    @Override
    public void customName(Component customName) {
        access(board()).display(CraftScoreboard.text(customName));
    }
}
