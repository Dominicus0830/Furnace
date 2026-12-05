package org.bukkit.scoreboard;

/** Bukkit 점수판 관리자(Paper 와 같은 공개 서명). */
public interface ScoreboardManager {
    /** 서버 주 점수판(바닐라 명령·저장과 같은 점수판). */
    Scoreboard getMainScoreboard();

    /** 저장하지 않는 새 점수판(주 스레드 전용). */
    Scoreboard getNewScoreboard();
}
