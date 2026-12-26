// 아이템 태그 안의 글자(display.Name·display.Lore). § 가 든 JSON 은 Paper 가 불러올 때 고쳐 저장한다(ItemStack.processText).
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.api.text.TriState;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

public final class ItemStackText {
    private ItemStackText() { }

    private static final char SECTION = '§';
    private static final TextDecoration[] DECORATIONS = TextDecoration.values();
    /** 갈래 1 = § 코드, 2 = 주소, 3 = 줄바꿈. */
    private static final Pattern PARTS = Pattern.compile("(§[0-9a-fk-orx])"
        + "|((?:(?:https?)://)?[-\\w_.]{2,}\\.[a-z]{2,4}.*?(?=[.?!,;:]?(?:[§ \\n]|$)))|(\\n)", Pattern.CASE_INSENSITIVE);

    /** tag 의 display 를 고친다(고칠 수 있는 태그여야 한다). § 가 없으면 손대지 않는다. */
    public static void convertLegacyText(NbtCompound tag) {
        if (!(tag.tags().get("display") instanceof NbtCompound display)) return;
        if (display.tags().get("Name") instanceof String json && json.indexOf(SECTION) >= 0) {
            String fixed = convert(json);
            if (fixed == null) display.remove("Name");
            else display.putString("Name", fixed);
        }
        NbtList lore = display.getList("Lore", NbtIo.TAG_STRING);
        boolean any = false;
        for (int i = 0; i < lore.size() && !any; i++) any = lore.getString(i).indexOf(SECTION) >= 0;
        if (!any) return;
        NbtList out = new NbtList(NbtIo.TAG_STRING);
        for (int i = 0; i < lore.size(); i++) {
            String json = lore.getString(i);
            if (json.indexOf(SECTION) >= 0) {
                json = convert(json);
                if (json == null) json = Text.empty().toJson();
            }
            out.add(json);
        }
        display.putList("Lore", out);
    }

    /** 고친 JSON. 읽을 수 없으면 null. */
    private static String convert(String json) {
        try {
            Text t = JsonTextSerializer.json().deserialize(json);
            if (t.content() instanceof Content.Literal l && l.text().indexOf(SECTION) >= 0 && t.children().isEmpty()) t = fromLegacy(l.text());
            return t.toJson();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** CraftChatMessage.fromString(message)[0]: § 글자의 첫 줄. */
    static Text fromLegacy(String message) {
        List<Text> parts = new ArrayList<>();
        Style style = Style.empty();
        StringBuilder hex = null;
        boolean needsAdd = false, hasReset = false;
        int at = 0;
        Matcher m = PARTS.matcher(message);
        while (m.find()) {
            int start = m.start();
            if (start > at) {
                needsAdd = false;
                parts.add(part(message, at, start, style));
                at = start;
            }
            if (m.group(3) != null) {
                if (needsAdd) parts.add(part(message, at, start, style));
                return Text.empty().children(parts);
            }
            if (m.group(2) != null) {
                String url = m.group(2);
                if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://" + url;
                parts.add(part(message, at, m.end(), style.clickEvent(ClickEvent.openUrl(url))));
                at = m.end();
                continue;
            }
            char c = Character.toLowerCase(message.charAt(start + 1));
            needsAdd = true;
            at = m.end();
            if (c == 'x') {
                hex = new StringBuilder("#");
            } else if (hex != null) {
                hex.append(c);
                if (hex.length() == 7) {
                    style = plain(null).color(TextColor.parse(hex.toString()));
                    hex = null;
                }
            } else if (c >= 'k' && c <= 'o') {
                style = style.decoration(decoration(c), true);
            } else {
                Style before = style;
                // 첫 색·초기화 코드는 모든 꾸밈을 끄고, 다음부터는 기울임과 켜져 있던 것만 끈다
                style = hasReset ? plain(before) : plain(null);
                hasReset = true;
                style = style.color(c == 'r' ? RESET_COLOR : NamedTextColor.byLegacyCode(c));
            }
        }
        if (at < message.length() || needsAdd) parts.add(part(message, at, message.length(), style));
        return Text.empty().children(parts);
    }

    /** Style.withColor(ChatFormatting.RESET): RESET 은 색이 없어 색 지정이 지워진다. */
    private static final TextColor RESET_COLOR = null;

    /** before 가 null 이면 모든 꾸밈이 꺼진 스타일, 아니면 기울임과 before 에서 켜져 있던 꾸밈만 꺼진 스타일. */
    private static Style plain(Style before) {
        Style s = Style.empty();
        for (TextDecoration d : DECORATIONS) {
            if (before == null || d == TextDecoration.ITALIC || before.decoration(d) == TriState.TRUE) s = s.decoration(d, false);
        }
        return s;
    }

    private static TextDecoration decoration(char c) {
        return switch (c) {
            case 'k' -> TextDecoration.OBFUSCATED;
            case 'l' -> TextDecoration.BOLD;
            case 'm' -> TextDecoration.STRIKETHROUGH;
            case 'n' -> TextDecoration.UNDERLINED;
            default -> TextDecoration.ITALIC;
        };
    }

    private static Text part(String s, int from, int to, Style style) { return Text.text(s.substring(from, to)).style(style); }
}
