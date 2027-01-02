package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.domi.furnace.api.text.Text;
import org.junit.jupiter.api.Test;

/** Adventure 글을 바로 옮긴 결과가 JSON 을 거친 결과와 같은지(차분 시험). */
class AdventureTextsTest {

    private static final String[] WORDS = {"", " ", "칼", "a\"b\\c\n", "{\"text\":\"x\"}", "[1]", "\"q\"", "true", "12", "§c옛 글", "😀"};

    @Test
    void randomTreesMatchTheJsonRoute() {
        Random r = new Random(7);
        for (int i = 0; i < 20_000; i++) same(random(r, 3));
    }

    @Test
    void cornersMatchTheJsonRoute() {
        for (String w : WORDS) {
            same(Component.text(w));
            same(Component.text(w, NamedTextColor.RED));
            same(Component.text("x").hoverEvent(Component.text(w)));
            same(Component.text("x").hoverEvent(Component.text(w, NamedTextColor.RED)));
            same(Component.translatable("k", Component.text(w)));
        }
        same(Component.empty().append(Component.empty()));
        same(Component.text("x", TextColor.color(0xFF5555)));   // 이름 있는 색과 값이 같은 색
        same(Component.text("x").decoration(TextDecoration.BOLD, false));
        same(Component.translatable("k", "예비", List.of()));
        same(Component.translatable("k", TranslationArgument.numeric(3), TranslationArgument.bool(true), TranslationArgument.numeric(1.5)));
        same(Component.translatable("k", Component.text("a").append(Component.text("b"))));
        for (ClickEvent.Action a : ClickEvent.Action.values()) if (a != ClickEvent.Action.SHOW_DIALOG && a != ClickEvent.Action.CUSTOM) same(Component.text("x").clickEvent(ClickEvent.clickEvent(a, "1")));
    }

    @Test
    void sameComponentIsConvertedOnce() {
        Component c = Component.text("방송", NamedTextColor.GOLD);
        assertSame(AdventureTexts.text(c), AdventureTexts.text(c));
        assertNotEquals(AdventureTexts.text(c), AdventureTexts.text(Component.text("방송", NamedTextColor.RED)));
    }

    private static void same(Component c) {
        Text direct = AdventureTexts.text(c), json = AdventureTexts.viaJson(c);
        assertEquals(json, direct, () -> c.toString());
        assertEquals(json.toJson(), direct.toJson(), () -> c.toString());
        assertArrayEquals(json.networkNbt(), direct.networkNbt(), () -> c.toString());
    }

    private static Component random(Random r, int depth) {
        String w = WORDS[r.nextInt(WORDS.length)];
        Component c = switch (r.nextInt(12)) {
            case 0, 1 -> {
                List<Component> args = new ArrayList<>();
                for (int i = r.nextInt(3); i > 0 && depth > 0; i--) args.add(random(r, depth - 1));
                yield r.nextBoolean() ? Component.translatable("key." + r.nextInt(3), args) : Component.translatable("key", "예비" + w, args);
            }
            case 2 -> Component.keybind("key.jump");
            case 3 -> Component.score("이름", "목표");
            case 4 -> Component.selector("@a");
            default -> Component.text(w);
        };
        if (r.nextInt(2) == 0) c = c.style(style(r, depth));
        if (depth > 0 && r.nextInt(2) == 0) for (int i = r.nextInt(4); i > 0; i--) c = c.append(random(r, depth - 1));
        return c;
    }

    private static Style style(Random r, int depth) {
        Style.Builder s = Style.style();
        if (r.nextBoolean()) s.color(r.nextBoolean() ? NamedTextColor.AQUA : TextColor.color(r.nextInt(1 << 24)));
        for (TextDecoration d : TextDecoration.values()) if (r.nextInt(4) == 0) s.decoration(d, r.nextBoolean());
        if (r.nextInt(5) == 0) s.insertion("끼움" + r.nextInt(3));
        if (r.nextInt(5) == 0) s.font(Key.key("uniform"));
        if (r.nextInt(4) == 0) s.clickEvent(ClickEvent.runCommand("/" + WORDS[r.nextInt(WORDS.length)]));
        if (r.nextInt(3) == 0 && depth > 0) {
            s.hoverEvent(switch (r.nextInt(4)) {
                case 0 -> HoverEvent.showItem(Key.key("stone"), 1 + r.nextInt(3));
                case 1 -> HoverEvent.showEntity(Key.key("pig"), new UUID(1, r.nextInt()), r.nextBoolean() ? null : random(r, depth - 1));
                default -> HoverEvent.showText(random(r, depth - 1));
            });
        }
        return s.build();
    }
}
