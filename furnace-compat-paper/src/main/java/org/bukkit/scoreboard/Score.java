package org.bukkit.scoreboard;

import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;

/** Bukkit 점수 하나(Paper 와 같은 공개 서명, 숫자 형식 메서드는 {@link Objective} 와 같은 이유로 없음). */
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
}
