package org.bukkit.scoreboard;

import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;

/** Bukkit 점수 하나(Paper 와 같은 공개 서명). */
public interface Score {

    @Deprecated
    OfflinePlayer getPlayer();

    String getEntry();

    Objective getObjective();

    int getScore();

    void setScore(int score);

    boolean isScoreSet();

    Scoreboard getScoreboard();

    void resetScore();

    boolean isTriggerable();

    void setTriggerable(boolean triggerable);

    Component customName();

    void customName(Component customName);

    /** 이 점수만의 숫자 모양(점수가 없거나 정하지 않았으면 null). */
    io.papermc.paper.scoreboard.numbers.NumberFormat numberFormat();

    /** null 이면 목표의 모양을 따른다. */
    void numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat format);
}
