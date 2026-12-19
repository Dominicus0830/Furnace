// 표지판 글 바꾸기 이벤트(Paper SignChangeEvent): 새 글을 만든 뒤 적용 전에 불리고, 취소하면 글 그대로, 바뀐 줄만 반영된다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.block.entity.SignBlockEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.junit.jupiter.api.Test;

class SignChangeEventTest {

    private static final Pos POS = new Pos(1, -60, 1);

    @Test
    void cancelKeepsTextAndChangedLinesAreApplied() {
        Player p = new Player(1, UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        int[] calls = {0};
        UnaryOperator<List<Text>>[] handler = new UnaryOperator[] {(UnaryOperator<List<Text>>) l -> l};
        var level = new BlockPlacementTest.TestLevel() {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public List<Text> signChange(Player who, String dimension, Pos pos, boolean front, List<Text> lines) {
                        calls[0]++;
                        assertSame(p, who);
                        assertEquals("a", lines.get(0).getString());
                        return handler[0].apply(lines);
                    }
                };
            }
        };
        var be = new SignBlockEntity(POS, 0);
        be.setAllowedPlayerEditor(p.uuid());
        be.updateSignText(p.uuid(), p, false, true, List.of("a", "b", "", ""), level);
        assertEquals(1, calls[0]);
        assertEquals("b", be.frontText().message(1, false).getString());

        handler[0] = l -> null;   // 취소: 글 그대로
        be.setAllowedPlayerEditor(p.uuid());
        be.updateSignText(p.uuid(), p, false, true, List.of("a", "changed", "", ""), level);
        assertEquals("b", be.frontText().message(1, false).getString());

        handler[0] = l -> { var m = new java.util.ArrayList<>(l); m.set(2, Text.text("third")); return m; };
        be.setAllowedPlayerEditor(p.uuid());
        be.updateSignText(p.uuid(), p, false, true, List.of("a", "x", "", ""), level);
        assertEquals("x", be.frontText().message(1, false).getString());
        assertEquals("third", be.frontText().message(2, false).getString());
    }
}
