// 목표를 보여 주는 자리(바닐라 DisplaySlot 앞 셋). 팀 색별 옆 칸은 Scoreboard#display(String, …) 이름으로.
package org.domi.furnace.api.scoreboard;

public enum DisplaySlot {
    LIST("list"), SIDEBAR("sidebar"), BELOW_NAME("below_name");

    private final String key;

    DisplaySlot(String key) { this.key = key; }

    /** 바닐라 이름(/scoreboard objectives setdisplay 의 그것). */
    public String key() { return key; }
}
