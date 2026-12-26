package net.minecraft.network.chat;

import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.api.text.TriState;

/**
 * 글자 모양(Mojang 이름 shim, H7b, 불변). 값은 Furnace {@link org.domi.furnace.api.text.Style} 이고 바닐라 이름의 읽기·withXxx·applyFormat·
 * applyTo(부모 위에 얹기) 규칙을 입힌다. 클릭·마우스 올림 이벤트는 {@link ClickEvent}·{@link HoverEvent} 로 Furnace 이벤트에 오간다(NMS shim 5번 묶음).
 */
class Style {

    public static final Style EMPTY = new Style(org.domi.furnace.api.text.Style.empty());
    public static final ResourceLocation DEFAULT_FONT = ResourceLocation.withDefaultNamespace("default");

    private final org.domi.furnace.api.text.Style s;

    /** 1.21.4 그림자 색. Furnace 글자 모양에는 이 칸이 없어 shim 이 들고 다니며, Furnace 값으로 나갔다 돌아오면 없어진다. */
    final Integer shadowColor;

    /** 바닐라 칸들: 직렬화 코덱(Paper 몸통 {@code Style$Serializer})이 "정하지 않음"(null)을 여기서 읽는다. 값은 {@link #s} 와 늘 같다(불변). */
    final TextColor color;
    final Boolean bold;
    final Boolean italic;
    final Boolean underlined;
    final Boolean strikethrough;
    final Boolean obfuscated;
    final ResourceLocation font;

    private Style(org.domi.furnace.api.text.Style s) {
        this(s, (Integer) null);
    }

    private Style(org.domi.furnace.api.text.Style s, Integer shadowColor) {
        this.s = s;
        this.shadowColor = shadowColor;
        this.color = TextColor.fromFurnace(s.color());
        this.bold = flag(TextDecoration.BOLD);
        this.italic = flag(TextDecoration.ITALIC);
        this.underlined = flag(TextDecoration.UNDERLINED);
        this.strikethrough = flag(TextDecoration.STRIKETHROUGH);
        this.obfuscated = flag(TextDecoration.OBFUSCATED);
        this.font = s.font() == null ? null : ResourceLocation.parse(s.font());
    }

    /** 바닐라의 비공개 생성자(코덱이 읽은 칸들). null 은 정하지 않음. */
    private Style(TextColor color, Integer shadowColor, Boolean bold, Boolean italic, Boolean underlined, Boolean strikethrough, Boolean obfuscated, ClickEvent clickEvent,
                  HoverEvent hoverEvent, String insertion, ResourceLocation font) {
        this(org.domi.furnace.api.text.Style.empty().color(color == null ? null : color.furnace())
                .decoration(TextDecoration.BOLD, state(bold)).decoration(TextDecoration.ITALIC, state(italic))
                .decoration(TextDecoration.UNDERLINED, state(underlined)).decoration(TextDecoration.STRIKETHROUGH, state(strikethrough))
                .decoration(TextDecoration.OBFUSCATED, state(obfuscated))
                .clickEvent(clickEvent == null ? null : clickEvent.furnace()).hoverEvent(hoverEvent == null ? null : hoverEvent.furnace())
                .insertion(insertion).font(font == null ? null : font.toString()), shadowColor);
    }

    private static TriState state(Boolean v) { return v == null ? TriState.NOT_SET : v ? TriState.TRUE : TriState.FALSE; }

    /** 호환 모듈 전용. 빈 스타일은 EMPTY(바닐라처럼 isEmpty 가 정체성으로 맞는다). */
    public static Style fromFurnace(org.domi.furnace.api.text.Style s) { return of(s, null); }

    private static Style of(org.domi.furnace.api.text.Style s, Integer shadowColor) {
        return s.isEmpty() && shadowColor == null ? EMPTY : new Style(s, shadowColor);
    }

    /** 호환 모듈 전용. */
    public org.domi.furnace.api.text.Style furnace() { return s; }

    private Style with(org.domi.furnace.api.text.Style n) { return n.equals(s) ? this : of(n, shadowColor); }

    private Boolean flag(TextDecoration d) {
        TriState t = s.decoration(d);
        return t == TriState.NOT_SET ? null : t == TriState.TRUE;
    }

    private Style flag(TextDecoration d, Boolean v) { return with(s.decoration(d, state(v))); }

    public TextColor getColor() { return color; }

    public Integer getShadowColor() { return shadowColor; }

    public boolean isBold() { return bold == Boolean.TRUE; }

    public boolean isItalic() { return italic == Boolean.TRUE; }

    public boolean isStrikethrough() { return strikethrough == Boolean.TRUE; }

    public boolean isUnderlined() { return underlined == Boolean.TRUE; }

    public boolean isObfuscated() { return obfuscated == Boolean.TRUE; }

    public boolean isEmpty() { return this == EMPTY; }

    public String getInsertion() { return s.insertion(); }

    public ResourceLocation getFont() { return font != null ? font : DEFAULT_FONT; }

    public Style withColor(TextColor c) { return with(s.color(c == null ? null : c.furnace())); }

    public Style withColor(ChatFormatting f) { return withColor(f != null ? TextColor.fromLegacyFormat(f) : null); }

    public Style withColor(int rgb) { return withColor(TextColor.fromRgb(rgb)); }

    public Style withShadowColor(int argb) {
        return shadowColor != null && shadowColor == argb ? this : of(s, argb);
    }

    public Style withBold(Boolean v) { return flag(TextDecoration.BOLD, v); }

    public Style withItalic(Boolean v) { return flag(TextDecoration.ITALIC, v); }

    public Style withUnderlined(Boolean v) { return flag(TextDecoration.UNDERLINED, v); }

    public Style withStrikethrough(Boolean v) { return flag(TextDecoration.STRIKETHROUGH, v); }

    public Style withObfuscated(Boolean v) { return flag(TextDecoration.OBFUSCATED, v); }

    public ClickEvent getClickEvent() { return ClickEvent.fromFurnace(s.clickEvent()); }

    public HoverEvent getHoverEvent() { return HoverEvent.fromFurnace(s.hoverEvent()); }

    public Style withClickEvent(ClickEvent e) { return with(s.clickEvent(e == null ? null : e.furnace())); }

    public Style withHoverEvent(HoverEvent e) { return with(s.hoverEvent(e == null ? null : e.furnace())); }

    public Style withInsertion(String v) { return with(s.insertion(v)); }

    public Style withFont(ResourceLocation f) { return with(s.font(f == null ? null : f.toString())); }

    /** 바닐라 applyFormat: 서식 코드 하나를 얹는다(색은 색을, RESET 은 EMPTY). */
    public Style applyFormat(ChatFormatting f) {
        return switch (f) {
            case OBFUSCATED -> withObfuscated(true);
            case BOLD -> withBold(true);
            case STRIKETHROUGH -> withStrikethrough(true);
            case UNDERLINE -> withUnderlined(true);
            case ITALIC -> withItalic(true);
            case RESET -> EMPTY;
            default -> withColor(f);
        };
    }

    /** 바닐라 applyLegacyFormat: 색 코드는 서식을 모두 지우고 색만 남긴다. */
    public Style applyLegacyFormat(ChatFormatting f) {
        return switch (f) {
            case OBFUSCATED, BOLD, STRIKETHROUGH, UNDERLINE, ITALIC -> applyFormat(f);
            case RESET -> EMPTY;
            default -> of(org.domi.furnace.api.text.Style.empty().color(TextColor.fromLegacyFormat(f).furnace())
                    .decoration(TextDecoration.BOLD, false).decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.STRIKETHROUGH, false).decoration(TextDecoration.UNDERLINED, false)
                    .decoration(TextDecoration.OBFUSCATED, false)
                    .clickEvent(s.clickEvent()).hoverEvent(s.hoverEvent()).insertion(s.insertion()).font(s.font()), shadowColor);
        };
    }

    public Style applyFormats(ChatFormatting... fs) {
        Style out = this;
        for (ChatFormatting f : fs) out = out.applyFormat(f);
        return out;
    }

    /** 이 스타일에서 정하지 않은 값은 parent 값으로(바닐라 applyTo). */
    public Style applyTo(Style parent) {
        if (this == EMPTY) return parent;
        if (parent == EMPTY) return this;
        return of(s.applyTo(parent.s), shadowColor != null ? shadowColor : parent.shadowColor);
    }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof Style st && s.equals(st.s) && Objects.equals(shadowColor, st.shadowColor); }

    @Override
    public int hashCode() { return Objects.hash(s, shadowColor); }

    @Override
    public String toString() { return s.toString(); }
}
