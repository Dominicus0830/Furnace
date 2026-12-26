package org.bukkit.scoreboard;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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







    void customName(Component customName);




}
