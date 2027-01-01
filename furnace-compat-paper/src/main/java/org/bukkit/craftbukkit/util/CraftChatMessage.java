package org.bukkit.craftbukkit.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.api.text.serializer.LegacyTextSerializer;

/**
 * 레거시 문자열·JSON 과 NMS {@link Component} 사이의 변환(CraftBukkit {@code util.CraftChatMessage} 의 이름·서명을 따른다).
 * ProtocolLib 의 {@code WrappedChatComponent} 가 이 클래스를 이름으로 찾는다. 글 규칙은 Furnace {@code Text} 계층이 가진다.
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

    /** 레거시 문자열(§ 서식)을 줄마다 한 글로. 줄바꿈은 새 글로 나누되 색·서식은 이어진다. 글 속 주소는 클릭 링크가 된다. null 은 빈 글 하나짜리 배열. */
    public static Component[] fromString(String message) { return fromString(message, false); }

    public static Component[] fromString(String message, boolean keepNewlines) { return fromString(message, keepNewlines, false); }

    /** {@code plain} 이 true 면 글 속 주소를 링크로 만들지 않는다(CraftBukkit 과 같다). */
    public static Component[] fromString(String message, boolean keepNewlines, boolean plain) {
        List<Text> lines = lines(message, keepNewlines, plain);
        Component[] out = new Component[lines.size()];
        for (int i = 0; i < out.length; i++) out[i] = Component.fromFurnace(lines.get(i));
        return out;
    }

    /** 플레이어에게 보내는 문자열 메시지(sendMessage)의 줄 — {@link #fromString(String)} 과 같은 Furnace 글. */
    public static List<Text> textLines(String message) { return lines(message, false, false); }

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

    /** CraftBukkit 과 같다: null·빈 문자열은 null, 아니면 첫 줄(줄바꿈 유지 안 함). */
    public static Component fromStringOrNull(String message) { return fromStringOrNull(message, false); }

    public static Component fromStringOrNull(String message, boolean keepNewlines) {
        if (message == null || message.isEmpty()) return null;
        Component[] parts = fromString(message, keepNewlines);
        return parts.length == 0 ? null : parts[0];
    }

    /** null·빈 문자열은 빈 글, 아니면 첫 줄. */
    public static Component fromStringOrEmpty(String message) { return fromStringOrEmpty(message, false); }

    public static Component fromStringOrEmpty(String message, boolean keepNewlines) {
        Component c = fromStringOrNull(message, keepNewlines);
        return c == null ? Component.empty() : c;
    }

    /** JSON 글(바닐라 직렬화) 을 NMS 글로. null·빈 JSON 은 null. 틀린 JSON 은 예외. */
    public static Component fromJSON(String json) {
        return Component.Serializer.fromJson(json, null);
    }

    public static Component fromJSONOrNull(String json) {
        if (json == null) return null;
        try {
            return fromJSON(json);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static Component fromJSONOrString(String message) { return fromJSONOrString(message, false); }

    public static Component fromJSONOrString(String message, boolean keepNewlines) { return fromJSONOrString(message, false, keepNewlines); }

    public static Component fromJSONOrString(String message, boolean nullable, boolean keepNewlines) {
        return fromJSONOrString(message, nullable, keepNewlines, Integer.MAX_VALUE, false);
    }

    /**
     * JSON 글을 먼저 시도하고 안 되면 레거시 문자열로(CraftBukkit 과 같은 순서). {@code nullable} 이고 빈 문자열이면 null,
     * {@code maxLength} 로 문자열을 자르며, {@code checkJsonContentLength} 이면 JSON 글의 내용 길이도 보고 넘으면 서식을 뗀 글로 바꾼다.
     */
    public static Component fromJSONOrString(String message, boolean nullable, boolean keepNewlines, int maxLength, boolean checkJsonContentLength) {
        if (message == null) message = "";
        if (nullable && message.isEmpty()) return null;
        Component component = fromJSONOrNull(message);
        if (component != null) {
            if (checkJsonContentLength) {
                String content = fromComponent(component);
                String trimmed = trimMessage(content, maxLength);
                if (content != trimmed) {   // 같은 객체면 안 잘린 것
                    return fromString(trimmed, keepNewlines)[0];
                }
            }
            return component;
        }
        message = trimMessage(message, maxLength);
        return fromString(message, keepNewlines)[0];
    }

    public static String trimMessage(String message, int maxLength) {
        if (message != null && message.length() > maxLength) {
            return message.substring(0, maxLength);
        }
        return message;
    }

    public static java.util.Optional<Component> fromStringOrOptional(String message) {
        return java.util.Optional.ofNullable(fromStringOrNull(message));
    }

    public static java.util.Optional<Component> fromStringOrOptional(String message, boolean keepNewlines) {
        return java.util.Optional.ofNullable(fromStringOrNull(message, keepNewlines));
    }

    public static String toJSONOrNull(Component component) {
        if (component == null) return null;
        return toJSON(component);
    }

    public static net.minecraft.ChatFormatting getColor(org.bukkit.ChatColor color) {
        return net.minecraft.ChatFormatting.getByCode(color.getChar());
    }

    public static org.bukkit.ChatColor getColor(net.minecraft.ChatFormatting format) {
        return org.bukkit.ChatColor.getByChar(format.getChar());
    }

    /** NMS 글을 JSON 으로. */
    public static String toJSON(Component component) {
        return Component.Serializer.toJson(component, null);
    }

    /** NMS 글을 레거시 문자열(§ 서식)로. */
    public static String fromComponent(Component component) {
        if (component == null) return "";
        return LegacyTextSerializer.section().serialize(Component.furnace(component));
    }

    public static String fromJSONOrStringToJSON(String message) { return toJSON(fromJSONOrString(message)); }

    public static String fromStringToJSON(String message) { return toJSON(fromStringOrEmpty(message)); }
}
