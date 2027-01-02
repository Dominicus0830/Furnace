package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.HoverEvent;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.api.text.TriState;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;

/**
 * Adventure 글 → Furnace 글. 결과는 JSON 으로 적었다가 다시 읽은 것({@link #viaJson})과 같아야 한다(차분 시험 AdventureTextsTest).
 * 흔한 것(글자·번역 키, 색·꾸밈·클릭·글 호버)만 바로 옮기고, 나머지 마디(점수·선택자·NBT·아이템 호버, 플러그인이 만든 Component 구현)는 그 마디째 JSON 을 거친다.
 */
final class AdventureTexts {

    private AdventureTexts() {}

    private static final Class<?> LITERAL = Component.text("x").getClass();
    private static final Class<?> TRANSLATABLE = Component.translatable("x").getClass();
    private static final TextDecoration[] DECORATIONS = TextDecoration.values();
    private static final net.kyori.adventure.text.format.TextDecoration[] THEIRS = new net.kyori.adventure.text.format.TextDecoration[DECORATIONS.length];

    static {
        for (int i = 0; i < DECORATIONS.length; i++) THEIRS[i] = net.kyori.adventure.text.format.TextDecoration.NAMES.valueOrThrow(DECORATIONS[i].key());
    }

    /** 마지막으로 옮긴 글 — 같은 글 하나를 접속자마다 보내는 방송에서 한 번만 옮기고 한 번만 인코딩한다. Component 는 바뀌지 않는 값이다. */
    private record Last(Component from, Text to) {}

    private static volatile Last last;

    static Text text(Component c) {
        Last l = last;
        if (l != null && l.from == c) return l.to;
        Text t = convert(c);
        if (c.getClass() == LITERAL || c.getClass() == TRANSLATABLE) last = new Last(c, t);
        return t;
    }

    static Text viaJson(Component c) { return JsonTextSerializer.json().deserialize(GsonComponentSerializer.gson().serialize(c)); }

    private static Text convert(Component c) {
        Content content;
        if (c.getClass() == LITERAL) {
            String s = ((TextComponent) c).content();
            if (!c.hasStyling() && c.children().isEmpty()) return Text.text(s);
            content = new Content.Literal(s);
        } else if (c.getClass() == TRANSLATABLE) {
            TranslatableComponent t = (TranslatableComponent) c;
            List<Object> args = new ArrayList<>(t.arguments().size());
            for (var a : t.arguments()) {
                if (!(a.value() instanceof Component x)) return viaJson(c);   // 수·참거짓 인자는 JSON 을 거친 꼴로
                String plain = plain(x);
                args.add(plain != null ? plain : convert(x));
            }
            content = new Content.Translatable(t.key(), t.fallback(), args);
        } else return viaJson(c);
        List<Component> kids = c.children();
        if (kids.isEmpty()) return Text.of(content, style(c), List.of());
        List<Text> out = new ArrayList<>(kids.size());
        for (Component k : kids) out.add(convert(k));
        return Text.of(content, style(c), out);
    }

    /** JSON 에서 따옴표 글자 하나로 접히는 글이면 그 글자(바닐라 tryCollapseToString), 아니면 null. */
    private static String plain(Component c) {
        return c.getClass() == LITERAL && !c.hasStyling() && c.children().isEmpty() ? ((TextComponent) c).content() : null;
    }

    private static Style style(Component c) {
        if (!c.hasStyling()) return Style.empty();
        var s = c.style();
        HoverEvent hover = null;
        if (s.hoverEvent() != null) {
            // 아이템·엔티티 호버와, 글자가 JSON 처럼 생긴 글 호버(읽는 쪽이 옛 형식으로 다시 읽는다)는 JSON 을 거친 꼴로
            if (!(s.hoverEvent().value() instanceof Component h) || s.hoverEvent().action() != net.kyori.adventure.text.event.HoverEvent.Action.SHOW_TEXT
                    || plain(h) != null && jsonLike(plain(h))) {
                return viaJson(Component.text("", s)).style();
            }
            hover = HoverEvent.showText(convert(h));
        }
        Style out = Style.style(s.color() == null ? null : TextColor.color(s.color().value()));
        for (int i = 0; i < DECORATIONS.length; i++) {
            var state = s.decoration(THEIRS[i]);
            if (state != net.kyori.adventure.text.format.TextDecoration.State.NOT_SET) {
                out = out.decoration(DECORATIONS[i], TriState.of(state == net.kyori.adventure.text.format.TextDecoration.State.TRUE));
            }
        }
        if (s.insertion() != null) out = out.insertion(s.insertion());
        if (s.font() != null) out = out.font(s.font().asString());
        if (s.clickEvent() != null) {
            var theirs = s.clickEvent().action();
            if (theirs == net.kyori.adventure.text.event.ClickEvent.Action.SHOW_DIALOG || theirs == net.kyori.adventure.text.event.ClickEvent.Action.CUSTOM) {
                return viaJson(Component.text("", s)).style();   // 글자 값이 아닌 누름은 JSON 을 거친 꼴로
            }
            var action = ClickEvent.Action.byKey(s.clickEvent().action().toString());
            if (action != null && action != ClickEvent.Action.OPEN_FILE) out = out.clickEvent(new ClickEvent(action, s.clickEvent().value()));
        }
        return hover == null ? out : out.hoverEvent(hover);
    }

    private static boolean jsonLike(String s) {
        String t = s.trim();
        return t.startsWith("{") || t.startsWith("[") || t.startsWith("\"");
    }
}
