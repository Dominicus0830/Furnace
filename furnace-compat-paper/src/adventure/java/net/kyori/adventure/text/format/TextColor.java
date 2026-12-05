package net.kyori.adventure.text.format;

/** Adventure 4.17 대역(컴파일 전용, jar 에 넣지 않는다): 팀 색이 쓰는 멤버만. */
public interface TextColor {
    int value();

    static TextColor color(int value) { throw new UnsupportedOperationException("stub"); }
}
