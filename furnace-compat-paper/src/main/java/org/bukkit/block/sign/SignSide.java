package org.bukkit.block.sign;

import org.bukkit.DyeColor;

/** Paper 1.21.1 SignSide: 표지판 한 면의 글·빛나는 글·색. Adventure 판(lines()·line(int)) 포함. */
public interface SignSide extends org.bukkit.material.Colorable {

    /** 네 줄(§ 서식 레거시 글). */
    String[] getLines();

    /** Paper: 네 줄(Adventure Component). */
    java.util.List<net.kyori.adventure.text.Component> lines();

    /** Paper: 한 줄(Adventure Component). */
    net.kyori.adventure.text.Component line(int index) throws IndexOutOfBoundsException;

    /** Paper: 한 줄 바꾸기(null 이면 빈 줄). */
    void line(int index, net.kyori.adventure.text.Component line) throws IndexOutOfBoundsException;

    String getLine(int index) throws IndexOutOfBoundsException;

    void setLine(int index, String line) throws IndexOutOfBoundsException;

    boolean isGlowingText();

    void setGlowingText(boolean glowing);

    @Override
    DyeColor getColor();

    @Override
    void setColor(DyeColor color);
}
