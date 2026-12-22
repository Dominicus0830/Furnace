// 점수판 팀(바닐라 PlayerTeam). 항목은 플레이어 이름 또는 엔티티 UUID 문자열(바닐라 getScoreboardName).
package org.domi.furnace.api.scoreboard;

import java.util.List;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;

/** 바꾸면 그 점수판을 보는 접속자에게 바로 알린다. 아무 스레드. */
public interface Team {

    String name();

    Text displayName();

    void displayName(Text name);

    Text prefix();

    void prefix(Text prefix);

    Text suffix();

    void suffix(Text suffix);

    /** 이름 색(이름표·탭 목록·발광 테두리). null 이면 색 없음(reset). 기본 16색만 된다. */
    TextColor color();

    void color(TextColor color);

    boolean friendlyFire();

    void friendlyFire(boolean allow);

    boolean seeFriendlyInvisibles();

    void seeFriendlyInvisibles(boolean see);

    TeamOption nameTagVisibility();

    void nameTagVisibility(TeamOption option);

    TeamOption deathMessageVisibility();

    void deathMessageVisibility(TeamOption option);

    /** 밀기 규칙(ALWAYS·NEVER·OTHER_TEAMS = pushOtherTeams·OWN_TEAM = pushOwnTeam). */
    TeamOption collisionRule();

    void collisionRule(TeamOption option);

    /** 지금 항목(사본). */
    List<String> entries();

    /** 항목을 넣는다(다른 팀에 있었으면 옮긴다). 이미 이 팀이면 false. */
    boolean addEntry(String entry);

    /** 이 팀에 있었으면 빼고 true. */
    boolean removeEntry(String entry);

    default boolean hasEntry(String entry) { return entries().contains(entry); }
}
