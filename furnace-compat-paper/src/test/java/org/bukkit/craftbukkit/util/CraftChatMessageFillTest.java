package org.bukkit.craftbukkit.util;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;

/** CraftChatMessage 에 채운 변환·자르기·색 대응(Paper 1.21.1 몸통과 같은 규칙). */
class CraftChatMessageFillTest {

    @Test
    void nullStringGivesOneEmptyComponent() {
        Component[] parts = CraftChatMessage.fromString(null);
        assertEquals(1, parts.length);
        assertEquals("", parts[0].getString());
        assertTrue(CraftChatMessage.fromStringOrOptional(null).isEmpty());
        assertTrue(CraftChatMessage.fromStringOrOptional("").isEmpty());
        assertEquals("hi", CraftChatMessage.fromStringOrOptional("hi").orElseThrow().getString());
    }

    @Test
    void trimMessageCutsOnlyWhenTooLong() {
        String s = "abcdef";
        assertSame(s, CraftChatMessage.trimMessage(s, 6));
        assertEquals("abc", CraftChatMessage.trimMessage(s, 3));
        assertNull(CraftChatMessage.trimMessage(null, 3));
    }

    private static String read(String json) { return CraftChatMessage.fromJSON(json).getString(); }

    @Test
    void jsonOrStringHonoursNullableAndMaxLength() {
        // 1.20.1 은 길이·빈 글 처리가 JSON 문자열을 내는 형태에만 있다
        assertNull(CraftChatMessage.fromJSONOrStringOrNullToJSON(""));
        assertEquals("", read(CraftChatMessage.fromJSONOrStringToJSON("")));
        // 따옴표 없는 한 낱말도 관대 JSON 으로 읽혀 글이 되므로, 길이 검사를 켜야 잘린다(Paper 와 같다)
        assertEquals("abcdef", read(CraftChatMessage.fromJSONOrStringToJSON("abcdef", false, false, 3, false)));
        assertEquals("abc", read(CraftChatMessage.fromJSONOrStringToJSON("abcdef", false, false, 3, true)));
        assertEquals("abc", read(CraftChatMessage.fromJSONOrStringToJSON("abc def", false, false, 3, false)), "JSON 이 아니면 문자열 경로에서 자른다");
        assertEquals("abc", read(CraftChatMessage.fromJSONOrStringToJSON("{\"text\":\"abcdef\"}", false, false, 3, true)), "JSON 글도 내용 길이를 넘으면 자른 글(서식 제거)");
        Component whole = CraftChatMessage.fromJSON(CraftChatMessage.fromJSONOrStringToJSON("{\"text\":\"abc\"}", false, false, 10, true));
        assertEquals("abc", whole.getString());
        assertNull(CraftChatMessage.toJSONOrNull(null));
        assertNotNull(CraftChatMessage.toJSONOrNull(whole));
    }

    @Test
    void colorMapsBothWays() {
        assertEquals(ChatFormatting.RED, CraftChatMessage.getColor(ChatColor.RED));
        assertEquals(ChatColor.BOLD, CraftChatMessage.getColor(ChatFormatting.BOLD));
    }
}
