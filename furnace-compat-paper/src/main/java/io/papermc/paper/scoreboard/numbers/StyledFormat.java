package io.papermc.paper.scoreboard.numbers;

import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.StyleBuilderApplicable;

/** 숫자에 모양(색 등)을 입힌다(Paper API). */
public interface StyledFormat extends NumberFormat, StyleBuilderApplicable {
    Style style();
}
