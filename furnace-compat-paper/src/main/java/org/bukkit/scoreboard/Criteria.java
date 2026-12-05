package org.bukkit.scoreboard;

import org.bukkit.Bukkit;

/**
 * 점수판 기준(Paper 와 같은 상수 — 서버에서 이름으로 찾는다). 통계 기준 만들기({@code statistic(Statistic…)})는 Bukkit {@code Statistic} 이 아직 없어
 * 두지 않았다 — 같은 이름({@code minecraft.custom:minecraft.jump} 등)을 {@link #create(String)} 로 넘기면 같은 기준이다.
 */
public interface Criteria {
    Criteria DUMMY = Bukkit.getScoreboardCriteria("dummy");
    Criteria TRIGGER = Bukkit.getScoreboardCriteria("trigger");
    Criteria DEATH_COUNT = Bukkit.getScoreboardCriteria("deathCount");
    Criteria PLAYER_KILL_COUNT = Bukkit.getScoreboardCriteria("playerKillCount");
    Criteria TOTAL_KILL_COUNT = Bukkit.getScoreboardCriteria("totalKillCount");
    Criteria HEALTH = Bukkit.getScoreboardCriteria("health");
    Criteria FOOD = Bukkit.getScoreboardCriteria("food");
    Criteria AIR = Bukkit.getScoreboardCriteria("air");
    Criteria ARMOR = Bukkit.getScoreboardCriteria("armor");
    Criteria XP = Bukkit.getScoreboardCriteria("xp");
    Criteria LEVEL = Bukkit.getScoreboardCriteria("level");
    Criteria TEAM_KILL_BLACK = Bukkit.getScoreboardCriteria("teamkill.black");
    Criteria TEAM_KILL_DARK_BLUE = Bukkit.getScoreboardCriteria("teamkill.dark_blue");
    Criteria TEAM_KILL_DARK_GREEN = Bukkit.getScoreboardCriteria("teamkill.dark_green");
    Criteria TEAM_KILL_DARK_AQUA = Bukkit.getScoreboardCriteria("teamkill.dark_aqua");
    Criteria TEAM_KILL_DARK_RED = Bukkit.getScoreboardCriteria("teamkill.dark_red");
    Criteria TEAM_KILL_DARK_PURPLE = Bukkit.getScoreboardCriteria("teamkill.dark_purple");
    Criteria TEAM_KILL_GOLD = Bukkit.getScoreboardCriteria("teamkill.gold");
    Criteria TEAM_KILL_GRAY = Bukkit.getScoreboardCriteria("teamkill.gray");
    Criteria TEAM_KILL_DARK_GRAY = Bukkit.getScoreboardCriteria("teamkill.dark_gray");
    Criteria TEAM_KILL_BLUE = Bukkit.getScoreboardCriteria("teamkill.blue");
    Criteria TEAM_KILL_GREEN = Bukkit.getScoreboardCriteria("teamkill.green");
    Criteria TEAM_KILL_AQUA = Bukkit.getScoreboardCriteria("teamkill.aqua");
    Criteria TEAM_KILL_RED = Bukkit.getScoreboardCriteria("teamkill.red");
    Criteria TEAM_KILL_LIGHT_PURPLE = Bukkit.getScoreboardCriteria("teamkill.light_purple");
    Criteria TEAM_KILL_YELLOW = Bukkit.getScoreboardCriteria("teamkill.yellow");
    Criteria TEAM_KILL_WHITE = Bukkit.getScoreboardCriteria("teamkill.white");
    Criteria KILLED_BY_TEAM_BLACK = Bukkit.getScoreboardCriteria("killedByTeam.black");
    Criteria KILLED_BY_TEAM_DARK_BLUE = Bukkit.getScoreboardCriteria("killedByTeam.dark_blue");
    Criteria KILLED_BY_TEAM_DARK_GREEN = Bukkit.getScoreboardCriteria("killedByTeam.dark_green");
    Criteria KILLED_BY_TEAM_DARK_AQUA = Bukkit.getScoreboardCriteria("killedByTeam.dark_aqua");
    Criteria KILLED_BY_TEAM_DARK_RED = Bukkit.getScoreboardCriteria("killedByTeam.dark_red");
    Criteria KILLED_BY_TEAM_DARK_PURPLE = Bukkit.getScoreboardCriteria("killedByTeam.dark_purple");
    Criteria KILLED_BY_TEAM_GOLD = Bukkit.getScoreboardCriteria("killedByTeam.gold");
    Criteria KILLED_BY_TEAM_GRAY = Bukkit.getScoreboardCriteria("killedByTeam.gray");
    Criteria KILLED_BY_TEAM_DARK_GRAY = Bukkit.getScoreboardCriteria("killedByTeam.dark_gray");
    Criteria KILLED_BY_TEAM_BLUE = Bukkit.getScoreboardCriteria("killedByTeam.blue");
    Criteria KILLED_BY_TEAM_GREEN = Bukkit.getScoreboardCriteria("killedByTeam.green");
    Criteria KILLED_BY_TEAM_AQUA = Bukkit.getScoreboardCriteria("killedByTeam.aqua");
    Criteria KILLED_BY_TEAM_RED = Bukkit.getScoreboardCriteria("killedByTeam.red");
    Criteria KILLED_BY_TEAM_LIGHT_PURPLE = Bukkit.getScoreboardCriteria("killedByTeam.light_purple");
    Criteria KILLED_BY_TEAM_YELLOW = Bukkit.getScoreboardCriteria("killedByTeam.yellow");
    Criteria KILLED_BY_TEAM_WHITE = Bukkit.getScoreboardCriteria("killedByTeam.white");

    /** 바닐라 기준 이름(통계는 {@code minecraft.종류:minecraft.값}). */
    String getName();

    boolean isReadOnly();

    RenderType getDefaultRenderType();

    /** Paper {@code create}: 모르는 이름이면 dummy 처럼 동작하는 그 이름의 기준. */
    static Criteria create(String name) { return Bukkit.getScoreboardCriteria(name); }
}
