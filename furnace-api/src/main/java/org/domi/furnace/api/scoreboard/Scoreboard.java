// 점수판 하나(바닐라 ServerScoreboard): 주 점수판(저장됨) 또는 플러그인이 만든 점수판(저장되지 않음, 보여 준 사람에게만 보임).
package org.domi.furnace.api.scoreboard;

import java.util.List;
import org.domi.furnace.api.text.Text;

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

    // ------------------------------------------------------------------ 목표·점수

    /** 그 이름의 목표, 없으면 null. */
    Objective objective(String name);

    /** 새 목표(기준 예: "dummy", "deathCount"). 같은 이름이 있거나 모르는 기준이면 IllegalArgumentException. */
    Objective createObjective(String name, String criteria, Text displayName);

    void removeObjective(Objective objective);

    List<Objective> objectives();

    /** 그 자리에 목표를 건다(null 이면 비운다). */
    default void display(DisplaySlot slot, Objective objective) { display(slot.key(), objective); }

    /** 바닐라 자리 이름(list·sidebar·below_name·sidebar.team.red …)으로. 모르는 이름이면 IllegalArgumentException. */
    void display(String slot, Objective objective);

    /** 그 자리에 걸린 목표, 없으면 null. */
    Objective displayed(DisplaySlot slot);
}
