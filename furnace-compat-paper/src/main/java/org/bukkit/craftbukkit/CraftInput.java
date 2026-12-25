// player_input 패킷의 키 비트(1 앞, 2 뒤, 4 왼, 8 오른, 16 점프, 32 웅크림, 64 달리기)를 감싼 Input.
package org.bukkit.craftbukkit;

import org.bukkit.Input;

public class CraftInput implements Input {

    private final int keys;

    public CraftInput(int keys) { this.keys = keys; }

    @Override
    public boolean isForward() { return (keys & 1) != 0; }

    @Override
    public boolean isBackward() { return (keys & 2) != 0; }

    @Override
    public boolean isLeft() { return (keys & 4) != 0; }

    @Override
    public boolean isRight() { return (keys & 8) != 0; }

    @Override
    public boolean isJump() { return (keys & 16) != 0; }

    @Override
    public boolean isSneak() { return (keys & 32) != 0; }

    @Override
    public boolean isSprint() { return (keys & 64) != 0; }

    @Override
    public boolean equals(Object o) { return o instanceof CraftInput other && other.keys == keys; }

    @Override
    public int hashCode() { return keys; }

    @Override
    public String toString() {
        return "CraftInput{forward=" + isForward() + ", backward=" + isBackward() + ", left=" + isLeft() + ", right=" + isRight()
                + ", jump=" + isJump() + ", sneak=" + isSneak() + ", sprint=" + isSprint() + "}";
    }
}
