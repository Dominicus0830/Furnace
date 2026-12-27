package org.domi.furnace.server.advancement;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.loot.NetworkComponents;
import org.junit.jupiter.api.Test;

/** Paper UnsafeValues#loadAdvancement 의 서버 쪽: 과제 하나를 더한 새 매니저(옛 트리 모양·배치는 그대로, 새 과제는 부모 밑 끝). */
class AdvancementAddTest {

    private static final String CHILD = """
            {"parent":"minecraft:story/root","criteria":{"never":{"trigger":"minecraft:impossible"}},
             "display":{"icon":{"item":"minecraft:stick"},"title":"Extra","description":"Added by a plugin"}}""";

    @Test
    void addedAdvancementJoinsTheTreeAndOldManagerIsUntouched() throws Exception {
        NetworkComponents[] items = new NetworkComponents[1];
        AdvancementManager m = VanillaAdvancementsTest.vanilla(null, items);
        ResourceId id = ResourceId.parse("test:story/extra");
        float netherX = m.get(ResourceId.parse("minecraft:nether/root")).display().x();
        byte[] netherBytes = m.encoded(ResourceId.parse("minecraft:nether/root"));

        AdvancementManager added = m.withAdded(m.parse(id, JsonParser.parseString(CHILD)), JsonParser.parseString(CHILD), items[0]);

        assertNull(m.get(id));
        assertEquals(m.treeSize() + 1, added.treeSize());
        AdvancementNode node = added.node(id);
        assertEquals(ResourceId.parse("minecraft:story/root"), node.parent().advancement().id());
        var siblings = node.parent().children();
        assertSame(node, siblings.get(siblings.size() - 1));
        assertNotNull(added.encoded(id));
        // 다른 트리는 배치·바이트가 그대로
        assertEquals(netherX, added.get(ResourceId.parse("minecraft:nether/root")).display().x());
        assertArrayEquals(netherBytes, added.encoded(ResourceId.parse("minecraft:nether/root")));
        assertTrue(added.node(id).advancement().display().x() > 0);
    }

    @Test
    void missingParentStaysOutOfTheTreeAndBadJsonIsRejected() throws Exception {
        NetworkComponents[] items = new NetworkComponents[1];
        AdvancementManager m = VanillaAdvancementsTest.vanilla(null, items);
        ResourceId id = ResourceId.parse("test:orphan");
        String orphan = "{\"parent\":\"test:nope\",\"criteria\":{\"never\":{\"trigger\":\"minecraft:impossible\"}}}";
        AdvancementManager added = m.withAdded(m.parse(id, JsonParser.parseString(orphan)), JsonParser.parseString(orphan), items[0]);
        assertNotNull(added.get(id));
        assertNull(added.node(id));
        assertEquals(m.treeSize(), added.treeSize());
        RuntimeException e = assertThrows(RuntimeException.class, () -> m.parse(id, JsonParser.parseString("{}")));
        assertEquals("Missing criteria, expected to find a JsonObject", e.getMessage());
    }
}
