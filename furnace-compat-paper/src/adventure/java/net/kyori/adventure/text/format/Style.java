package net.kyori.adventure.text.format;

/** Adventure 4.17 대역(컴파일 전용). */
public interface Style {
    static Style empty() { throw new UnsupportedOperationException("stub"); }

    static Style style(StyleBuilderApplicable... applicables) { throw new UnsupportedOperationException("stub"); }

    interface Builder {
        Builder merge(Style that);
    }
}
