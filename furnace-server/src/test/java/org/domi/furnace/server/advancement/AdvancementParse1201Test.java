// 발전 과제 JSON 의 자료형 오류를 바닐라 1.20.1 처럼 거절하고, 제목 색이 있으면 마우스 설명에 그 색을 쓰는지.
package org.domi.furnace.server.advancement;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.loot.LootRegistries;
import org.junit.jupiter.api.Test;

class AdvancementParse1201Test {

    @Test
    void typesAreNotConverted() throws Exception {
        LootRegistries[] regs = new LootRegistries[1];
        var m = VanillaAdvancementsTest.vanilla(regs);
        String ok = "{\"criteria\":{\"a\":{\"trigger\":\"minecraft:impossible\"}}";
        var id = ResourceId.parse("test:a");
        assertNotNull(m.parse(id, JsonParser.parseString(ok + "}")));
        for (String bad : new String[] {",\"sends_telemetry_event\":\"true\"}", ",\"requirements\":[[1]]}",
                ",\"rewards\":{\"experience\":\"5\"}}", ",\"rewards\":{\"loot\":\"minecraft:x\"}}"}) {
            assertThrows(IllegalArgumentException.class, () -> m.parse(id, JsonParser.parseString(ok + bad)), bad);
        }
    }

    @Test
    void hoverKeepsTitleColor() throws Exception {
        var m = VanillaAdvancementsTest.vanilla(null);
        var a = m.parse(ResourceId.parse("test:b"), JsonParser.parseString("{\"display\":{\"icon\":{\"item\":\"minecraft:stone\"},"
                + "\"title\":{\"text\":\"t\",\"color\":\"red\"},\"description\":\"d\"},\"criteria\":{\"a\":{\"trigger\":\"minecraft:impossible\"}}}"));
        var name = PlayerAdvancements.name(a);
        assertEquals(NamedTextColor.GREEN, name.color());
        String json = name.toJson();
        assertTrue(json.contains("\"color\":\"red\""), json);
        assertFalse(json.contains("\"color\":\"green\",\"extra\""), json);
    }
}
