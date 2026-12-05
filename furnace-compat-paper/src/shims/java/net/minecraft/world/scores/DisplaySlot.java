package net.minecraft.world.scores;

import net.minecraft.ChatFormatting;

/** 점수판 표시 칸(Mojang 이름 shim, 12-05 점수판 다리). 상수·번호·이름은 바닐라 1.21.1 그대로(번호 = 서수). */
enum DisplaySlot {
    private final int id;
    private final String name;

    DisplaySlot(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int id() { return id; }

    public String getSerializedName() { return name; }

    /** 바닐라 teamColorToSlot: 색 16개는 TEAM_* 칸, 그 밖에는 null. */
    public static DisplaySlot teamColorToSlot(ChatFormatting formatting) {
        int c = formatting.getId();
        return c >= 0 && c < 16 && formatting.isColor() ? values()[3 + c] : null;
    }
}
