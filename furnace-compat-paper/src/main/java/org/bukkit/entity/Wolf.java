package org.bukkit.entity;

import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 Wolf — 화남·목걸이·젖음·꼬리 각도·관심·변종. */
public interface Wolf extends Tameable, Sittable, io.papermc.paper.entity.CollarColorable {

    boolean isAngry();

    void setAngry(boolean angry);

    @Override
    org.bukkit.DyeColor getCollarColor();

    @Override
    void setCollarColor(org.bukkit.DyeColor color);

    boolean isWet();

    float getTailAngle();

    boolean isInterested();

    void setInterested(boolean interested);






}
