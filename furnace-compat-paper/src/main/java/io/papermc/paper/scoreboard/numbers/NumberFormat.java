package io.papermc.paper.scoreboard.numbers;

import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.StyleBuilderApplicable;

/** Paper 점수 숫자 모양(Paper API 와 같은 몸통). 숨기기·모양 입히기·고정 글. */
public interface NumberFormat {

    static NumberFormat blank() { return BlankFormatImpl.INSTANCE; }

    static StyledFormat noStyle() { return StyledFormatImpl.NO_STYLE; }

    static StyledFormat styled(Style style) { return new StyledFormatImpl(style); }

    static StyledFormat styled(StyleBuilderApplicable... styleBuilderApplicables) { return styled(Style.style(styleBuilderApplicables)); }

    static FixedFormat fixed(ComponentLike component) { return new FixedFormatImpl(component.asComponent()); }
}
