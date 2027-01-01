package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.domi.furnace.api.text.NamedTextColor;
import org.junit.jupiter.api.Test;

/** sendMessage(String) 의 글 모양이 Paper(CraftChatMessage)와 같은지 — 실제 플러그인 비교(Multiverse 등)에서 끝 색 조각이 빠져 있었다. */
class MessageLinesTest {

    @Test
    void trailingColorCodeStaysAsAnEmptyPiece() {
        var parts = Compat.messageLines("§aWorlds:§9").get(0).children();
        assertEquals(2, parts.size());
        assertEquals("", parts.get(1).literal());
        assertEquals(NamedTextColor.BLUE, parts.get(1).color());
    }

    @Test
    void urlRightAfterColorCodeKeepsAnEmptyPiece() {
        var parts = Compat.messageLines("§6Website: §fhttps://example.org").get(0).children();
        assertEquals("", parts.get(parts.size() - 1).literal());
        assertEquals(NamedTextColor.WHITE, parts.get(parts.size() - 1).color());
    }

    @Test
    void hexEqualToNamedColorStaysHex() {
        var parts = Compat.messageLines("§x§0§0§a§a§a§aa§x§1§2§3§4§5§6b").get(0).children();
        assertNull(parts.get(0).color().name(), "Paper 1.21.1 은 16진 색을 이름으로 바꾸지 않는다");
        assertEquals(0x00AAAA, parts.get(0).color().value());
    }

    @Test
    void colorCarriesOverNewlinesAndEmptyLinesAreDropped() {
        var lines = Compat.messageLines("§cone\n\ntwo");
        assertEquals(2, lines.size());
        assertEquals(NamedTextColor.RED, lines.get(1).children().get(0).color());
    }
}
