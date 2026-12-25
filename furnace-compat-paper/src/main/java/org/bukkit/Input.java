package org.bukkit;

/** 플레이어가 누르고 있는 키. */
public interface Input {

    boolean isForward();

    boolean isBackward();

    boolean isLeft();

    boolean isRight();

    boolean isJump();

    boolean isSneak();

    boolean isSprint();
}
