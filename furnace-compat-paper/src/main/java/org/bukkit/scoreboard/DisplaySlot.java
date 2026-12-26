package org.bukkit.scoreboard;

import net.kyori.adventure.text.format.NamedTextColor;

/**
 * 점수판 표시 칸(Paper 와 같은 상수·순서·id). Paper 의 {@code NAMES}(Adventure Index)는 Adventure 가 늘 있지 않아 두지 않는다 — 클래스 초기화에서
 * Adventure 를 부르면 Adventure 없는 서버에서 이 열거형 자체가 실패한다.
 */
public enum DisplaySlot {
    // Paper start
    BELOW_NAME("belowName"),
    PLAYER_LIST("list"),
    SIDEBAR("sidebar"),
    SIDEBAR_TEAM_BLACK("sidebar.team.black"),
    SIDEBAR_TEAM_DARK_BLUE("sidebar.team.dark_blue"),
    SIDEBAR_TEAM_DARK_GREEN("sidebar.team.dark_green"),
    SIDEBAR_TEAM_DARK_AQUA("sidebar.team.dark_aqua"),
    SIDEBAR_TEAM_DARK_RED("sidebar.team.dark_red"),
    SIDEBAR_TEAM_DARK_PURPLE("sidebar.team.dark_purple"),
    SIDEBAR_TEAM_GOLD("sidebar.team.gold"),
    SIDEBAR_TEAM_GRAY("sidebar.team.gray"),
    SIDEBAR_TEAM_DARK_GRAY("sidebar.team.dark_gray"),
    SIDEBAR_TEAM_BLUE("sidebar.team.blue"),
    SIDEBAR_TEAM_GREEN("sidebar.team.green"),
    SIDEBAR_TEAM_AQUA("sidebar.team.aqua"),
    SIDEBAR_TEAM_RED("sidebar.team.red"),
    SIDEBAR_TEAM_LIGHT_PURPLE("sidebar.team.light_purple"),
    SIDEBAR_TEAM_YELLOW("sidebar.team.yellow"),
    SIDEBAR_TEAM_WHITE("sidebar.team.white");

    private final String id;

    DisplaySlot(String id) { this.id = id; }

    /** 바닐라 표시 칸 이름(예: {@code sidebar.team.red}). */
    public String getId() { return id; }

    @Override
    public String toString() { return id; }
}
