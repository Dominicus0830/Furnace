package net.kyori.adventure.text.format;

/** Adventure 4.17 대역(컴파일 전용): 팀 색이 쓰는 멤버만 — 진짜 toString 은 이름(예: {@code dark_red}). */
public final class NamedTextColor implements TextColor {
    private NamedTextColor() {}

    @Override
    public int value() { throw new UnsupportedOperationException("stub"); }

    @Override
    public String toString() { throw new UnsupportedOperationException("stub"); }
}
