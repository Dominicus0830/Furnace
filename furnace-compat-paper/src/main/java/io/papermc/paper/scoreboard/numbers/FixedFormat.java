package io.papermc.paper.scoreboard.numbers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;

/** 숫자 대신 고정 글을 보인다(Paper API). */
public interface FixedFormat extends NumberFormat, ComponentLike {
    Component component();
}
