// 점수판 하나(바닐라 ServerScoreboard): 주 점수판(저장됨) 또는 플러그인이 만든 점수판(저장되지 않음, 보여 준 사람에게만 보임).
package org.domi.furnace.api.scoreboard;

import java.util.List;

/** 아무 스레드. */
public interface Scoreboard {

    /** 그 이름의 팀, 없으면 null. */
    Team team(String name);

    /** 새 팀. 같은 이름이 있으면 IllegalArgumentException. */
    Team createTeam(String name);

    default Team teamOrCreate(String name) {
        Team t = team(name);
        return t != null ? t : createTeam(name);
    }

    void removeTeam(Team team);

    List<Team> teams();

    /** 그 항목이 든 팀, 없으면 null. */
    Team teamOf(String entry);
}
