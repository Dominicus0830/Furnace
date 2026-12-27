package org.bukkit.craftbukkit.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.bukkit.ChatColor;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.api.text.TriState;

/**
 * 레거시 문자열(§)·JSON 과 NMS {@link Component} 사이의 변환(CraftBukkit {@code util.CraftChatMessage} 의 이름·서명을 따른다).
 * ProtocolLib 의 {@code WrappedChatComponent} 가 이 클래스를 이름으로 찾는다.
 * <p>아이템 이름·설명은 이 변환이 만든 JSON 문자열이 그대로 태그에 저장되고, 두 아이템이 겹치는지도 그 문자열로 본다. 그래서 글의 짜임
 * (빈 글 아래에 조각을 붙임, 색을 만나면 서식 다섯을 거짓으로 적음)까지 Paper 1.20.1 과 같아야 한다.
 */
public final class CraftChatMessage {

    private static final String LINK = "((?:(?:https?):\\/\\/)?(?:[-\\w_\\.]{2,}\\.[a-z]{2,4}.*?(?=[\\.\\?!,;:]?(?:[§ %s]|$))))";
    private static final String CODE = "(§[0-9a-fk-orx])";
    /** 조각 하나: 서식 코드 | 주소 | 줄바꿈. */
    private static final Pattern PIECE = Pattern.compile(CODE + "|" + LINK.formatted("\\n") + "|(\\n)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PIECE_KEEP_NEWLINES = Pattern.compile(CODE + "|" + LINK.formatted(""), Pattern.CASE_INSENSITIVE);

    private static final Style ITALIC_OFF = Style.empty().decoration(TextDecoration.ITALIC, false);
    private static final Style ALL_OFF = Style.empty().decoration(TextDecoration.BOLD, false).decoration(TextDecoration.ITALIC, false)
            .decoration(TextDecoration.UNDERLINED, false).decoration(TextDecoration.STRIKETHROUGH, false).decoration(TextDecoration.OBFUSCATED, false);
    private static final TextDecoration[] DECORATIONS = TextDecoration.values();

    private CraftChatMessage() {}

    // ------------------------------------------------------------------ § 글 → 글

    /** 레거시 문자열(§ 서식)을 줄마다 한 글로. 줄바꿈은 새 글로 나누되 색·서식은 이어지고 빈 줄은 빠진다. 글 속 주소는 클릭 링크가 된다. null 은 빈 글 하나짜리 배열. */
    public static Component[] fromString(String message) { return fromString(message, false); }

    public static Component[] fromString(String message, boolean keepNewlines) { return fromString(message, keepNewlines, false); }

    /** {@code plain} 이 true 면 글 속 주소를 링크로 만들지 않는다. */
    public static Component[] fromString(String message, boolean keepNewlines, boolean plain) {
        List<Text> lines = lines(message, keepNewlines, plain);
        Component[] out = new Component[lines.size()];
        for (int i = 0; i < out.length; i++) out[i] = Component.fromFurnace(lines.get(i));
        return out;
    }

    /** 플레이어에게 보내는 문자열 메시지(sendMessage)를 Paper 가 보내는 줄과 같은 모양의 Furnace 글로. */
    public static List<Text> textLines(String message) { return lines(message, false, false).stream().map(CraftChatMessage::named).toList(); }

    /** Paper 가 보내는 줄에서는 16색과 값이 같은 16진 색이 이름으로 나간다(§x§0§0§a§a§a§a → dark_aqua, 실서버 확인). */
    private static Text named(Text text) {
        TextColor color = text.color();
        Style style = color == null || color.isNamed() ? text.style() : text.style().color(TextColor.color(color.value()));
        // 색 비교는 값만 봐서 style(…) 은 이름만 바뀐 것을 버린다 — 새로 만든다
        return Text.of(text.content(), style, text.children().stream().map(CraftChatMessage::named).toList());
    }

    private static List<Text> lines(String message, boolean keepNewlines, boolean plain) {
        if (message == null || message.isEmpty()) return List.of(Text.empty());
        if (message.indexOf('§') < 0 && message.indexOf('.') < 0 && (keepNewlines || message.indexOf('\n') < 0)) {
            return List.of(Text.empty().append(Text.text(message)));   // 서식도 주소도 없다
        }
        return new StringMessage(message, plain).read(keepNewlines ? PIECE_KEEP_NEWLINES : PIECE);
    }

    private static final class StringMessage {
        private final String message;
        private final boolean plain;
        private final List<Text> lines = new ArrayList<>();
        private List<Text> line = new ArrayList<>();
        private Style style = Style.empty();
        private int at;

        StringMessage(String message, boolean plain) {
            this.message = message;
            this.plain = plain;
        }

        List<Text> read(Pattern pattern) {
            Matcher m = pattern.matcher(message);
            boolean needsAdd = false, hadColor = false, firstLine = true;
            StringBuilder hex = null;
            while (m.find()) {
                if (m.start() > at) {
                    needsAdd = false;
                    add(m.start());
                }
                if (m.group(1) != null) {
                    char c = Character.toLowerCase(m.group(1).charAt(1));
                    TextDecoration decoration = decoration(c);
                    if (c == 'x') {
                        hex = new StringBuilder("#");
                    } else if (hex != null) {
                        hex.append(c);
                        if (hex.length() == 7) {
                            style = ALL_OFF.color(hexColor(hex));
                            hex = null;
                        }
                    } else if (decoration != null) {
                        style = style.decoration(decoration, true);
                    } else {   // 색 또는 §r(색 없음)
                        Style previous = style;
                        style = (hadColor ? ITALIC_OFF : ALL_OFF).color(c == 'r' ? null : NamedTextColor.byLegacyCode(c));
                        hadColor = true;
                        for (TextDecoration d : DECORATIONS) if (previous.hasDecoration(d)) style = style.decoration(d, false);
                    }
                    needsAdd = true;
                } else if (m.group(2) != null) {
                    if (plain) {
                        add(m.end());
                    } else {
                        String url = m.group(2);
                        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://" + url;
                        style = style.clickEvent(ClickEvent.openUrl(url));
                        add(m.end());
                        style = style.clickEvent(null);
                    }
                } else {   // 줄바꿈: 첫 줄은 비어도 남고, 그 뒤의 빈 줄은 빠진다
                    if (needsAdd) add(m.start());
                    if (firstLine || !line.isEmpty()) endLine();
                    firstLine = false;
                }
                at = m.end();
            }
            if (at < message.length() || needsAdd) add(message.length());
            if (firstLine || !line.isEmpty()) endLine();
            return lines;
        }

        private void add(int end) {
            line.add(Text.text(message.substring(at, end), style));
            at = end;
        }

        private void endLine() {
            lines.add(Text.of(new Content.Literal(""), Style.empty(), line));
            line = new ArrayList<>();
        }
    }

    private static TextDecoration decoration(char code) {
        return switch (code) {
            case 'k' -> TextDecoration.OBFUSCATED;
            case 'l' -> TextDecoration.BOLD;
            case 'm' -> TextDecoration.STRIKETHROUGH;
            case 'n' -> TextDecoration.UNDERLINED;
            case 'o' -> TextDecoration.ITALIC;
            default -> null;
        };
    }

    /** "#rrggbb"(16진이 아닌 코드가 섞였으면 색 없음). 16색과 값이 같아도 이름을 붙이지 않는다. */
    private static TextColor hexColor(CharSequence hex) {
        try {
            return TextColor.rgb(Integer.parseInt(hex, 1, 7, 16));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** null·빈 문자열은 null, 아니면 첫 줄. */
    public static Component fromStringOrNull(String message) { return fromStringOrNull(message, false); }

    public static Component fromStringOrNull(String message, boolean keepNewlines) {
        return message == null || message.isEmpty() ? null : fromString(message, keepNewlines)[0];
    }

    /** null·빈 문자열은 빈 글, 아니면 첫 줄. */
    public static Component fromStringOrEmpty(String message) { return fromStringOrEmpty(message, false); }

    public static Component fromStringOrEmpty(String message, boolean keepNewlines) { return fromString(message, keepNewlines)[0]; }

    public static Optional<Component> fromStringOrOptional(String message) { return Optional.ofNullable(fromStringOrNull(message)); }

    public static Optional<Component> fromStringOrOptional(String message, boolean keepNewlines) { return Optional.ofNullable(fromStringOrNull(message, keepNewlines)); }

    // ------------------------------------------------------------------ JSON

    /** NMS 글을 JSON 으로. */
    public static String toJSON(Component component) { return Component.Serializer.toJson(component); }

    public static String toJSONOrNull(Component component) { return component == null ? null : toJSON(component); }

    /** JSON 글(바닐라 직렬화)을 NMS 글로. null·빈 JSON 은 null. 틀린 JSON 은 예외. */
    public static Component fromJSON(String jsonMessage) { return Component.Serializer.fromJson(jsonMessage); }

    public static Component fromJSONOrNull(String jsonMessage) {
        if (jsonMessage == null) return null;
        try {
            return fromJSON(jsonMessage);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static Component fromJSONOrString(String message) { return fromJSONOrString(message, false); }

    public static Component fromJSONOrString(String message, boolean keepNewlines) {
        if (message == null) message = "";
        Component component = fromJSONOrNull(message);
        return component != null ? component : fromString(message, keepNewlines)[0];
    }

    public static String fromJSONOrStringToJSON(String message) { return fromJSONOrStringToJSON(message, false); }

    public static String fromJSONOrStringToJSON(String message, boolean keepNewlines) {
        return fromJSONOrStringToJSON(message, false, keepNewlines, Integer.MAX_VALUE, false);
    }

    public static String fromJSONOrStringOrNullToJSON(String message) { return fromJSONOrStringOrNullToJSON(message, false); }

    public static String fromJSONOrStringOrNullToJSON(String message, boolean keepNewlines) {
        return fromJSONOrStringToJSON(message, true, keepNewlines, Integer.MAX_VALUE, false);
    }

    /**
     * JSON 글이면 <b>받은 문자열 그대로</b>(다시 쓰지 않는다), 아니면 레거시 문자열을 JSON 으로. {@code nullable} 이고 빈 문자열이면 null,
     * {@code maxLength} 로 문자열을 자르며, {@code checkJsonContentLength} 면 JSON 글의 내용 길이도 보고 넘으면 자른 § 글의 JSON 으로 바꾼다.
     */
    public static String fromJSONOrStringToJSON(String message, boolean nullable, boolean keepNewlines, int maxLength, boolean checkJsonContentLength) {
        if (message == null) message = "";
        if (nullable && message.isEmpty()) return null;
        Component component = fromJSONOrNull(message);
        if (component == null) return fromStringToJSON(trimMessage(message, maxLength), keepNewlines);
        if (checkJsonContentLength) {
            String content = fromComponent(component);
            if (content.length() > maxLength) return fromStringToJSON(trimMessage(content, maxLength), keepNewlines);
        }
        return message;
    }

    public static String trimMessage(String message, int maxLength) {
        return message != null && message.length() > maxLength ? message.substring(0, maxLength) : message;
    }

    public static String fromStringToJSON(String message) { return fromStringToJSON(message, false); }

    public static String fromStringToJSON(String message, boolean keepNewlines) { return lines(message, keepNewlines, false).get(0).toJson(); }

    public static String fromStringOrNullToJSON(String message) { return message == null || message.isEmpty() ? null : fromStringToJSON(message); }

    // ------------------------------------------------------------------ 글 → § 글

    /** JSON 글을 레거시 문자열로. 읽을 수 없는 JSON 은 빈 글이다. */
    public static String fromJSONComponent(String jsonMessage) { return fromComponent(fromJSONOrNull(jsonMessage)); }

    /** NMS 글을 레거시 문자열(§ 서식)로. CraftBukkit 처럼 조각마다 <b>자기</b> 스타일만 본다(부모의 색은 물려받지 않고, 색이 없는 조각 앞에는 §r 이 온다). */
    public static String fromComponent(Component component) {
        if (component == null) return "";
        StringBuilder out = new StringBuilder();
        writeLegacy(Component.furnace(component), out, false);
        return out.toString();
    }

    private static boolean writeLegacy(Text text, StringBuilder out, boolean hadFormat) {
        Style style = text.style();
        TextColor color = style.color();
        boolean blank = text.content() instanceof Content.Literal l && l.text().isEmpty();
        if (color != null) {
            if (color.isNamed()) {
                out.append(ChatColor.valueOf(color.name().toUpperCase(Locale.ROOT)));
            } else {
                out.append("§x");
                String hex = color.serialize();
                for (int i = 1; i < hex.length(); i++) out.append('§').append(hex.charAt(i));
            }
            hadFormat = true;
        } else if (!blank && hadFormat) {
            out.append("§r");
            hadFormat = false;
        }
        for (int i = 0; i < LEGACY_ORDER.length; i++) {
            if (style.decoration(LEGACY_ORDER[i]) != TriState.TRUE) continue;
            out.append('§').append(LEGACY_CODES.charAt(i));
            hadFormat = true;
        }
        if (text.content() instanceof Content.Literal l) out.append(l.text());
        else out.append(Text.of(text.content(), Style.empty(), List.of()).plainText());
        for (Text child : text.children()) hadFormat = writeLegacy(child, out, hadFormat);
        return hadFormat;
    }

    private static final TextDecoration[] LEGACY_ORDER = {TextDecoration.BOLD, TextDecoration.ITALIC, TextDecoration.UNDERLINED, TextDecoration.STRIKETHROUGH,
            TextDecoration.OBFUSCATED};
    private static final String LEGACY_CODES = "lonmk";

    // ------------------------------------------------------------------ 색 이름

    public static ChatFormatting getColor(ChatColor color) { return ChatFormatting.getByCode(color.getChar()); }

    public static ChatColor getColor(ChatFormatting format) { return ChatColor.getByChar(format.getChar()); }
}
