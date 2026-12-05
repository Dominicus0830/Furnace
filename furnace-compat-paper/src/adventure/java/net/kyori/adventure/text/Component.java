package net.kyori.adventure.text;

/** Adventure 4.17 대역(컴파일 전용, jar 에 넣지 않는다): 호환 계층이 쓰는 멤버만. 서술자는 진짜와 같아야 한다. */
public interface Component extends ComponentLike {
    static TextComponent empty() { throw new UnsupportedOperationException("stub"); }

    net.kyori.adventure.text.format.Style style();

    Component style(net.kyori.adventure.text.format.Style style);
}
