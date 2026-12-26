// 1.20.1 전리품 JSON 읽기 규칙(Gson 직렬화기)과 set_name·set_lore 의 "entity" 풀이.
package org.domi.furnace.server.loot;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class Loot1201ParseTest {

    @BeforeAll
    static void load() throws Exception { ItemFunctionsTest.load(); }

    private static com.google.gson.JsonElement json(String s) { return JsonParser.parseString(s); }

    private static void rejectedTable(String s) {
        assertThrows(LootParseException.class, () -> LootTable.parse(json(s).getAsJsonObject(), ItemFunctionsTest.regs), s);
    }

    private static void rejectedCondition(String s) {
        assertThrows(LootParseException.class, () -> LootCondition.parse(json(s), ItemFunctionsTest.regs), s);
    }

    @Test
    void listsMustBeArrays() {
        rejectedTable("{\"pools\":{\"rolls\":1,\"entries\":[]}}");
        rejectedTable("{\"pools\":[{\"rolls\":1,\"entries\":{\"type\":\"empty\"}}]}");
    }

    @Test
    void conditionArraysOnlyAtFileLevel() {
        String array = "[{\"condition\":\"killed_by_player\"}]";
        assertNotNull(LootCondition.parseFile(json(array), ItemFunctionsTest.regs));
        rejectedCondition("{\"condition\":\"inverted\",\"term\":" + array + "}");
        rejectedCondition("{\"condition\":\"any_of\"}");
        rejectedCondition("{\"condition\":\"all_of\"}");
        rejectedCondition("{\"condition\":\"entity_properties\",\"entity\":\"attacker\"}");   // 1.20.1 대상 이름은 killer
    }

    @Test
    void entryListsAreRequired() {
        rejectedTable("{\"pools\":[{\"rolls\":1}]}");
        rejectedTable("{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"alternatives\"}]}]}");
    }

    @Test
    void unknownBlockPropertyIsRejected() {
        assertNotNull(LootCondition.parse(json("{\"condition\":\"block_state_property\",\"block\":\"wheat\",\"properties\":{\"age\":\"7\"}}"), ItemFunctionsTest.regs));
        rejectedCondition("{\"condition\":\"block_state_property\",\"block\":\"wheat\",\"properties\":{\"half\":\"top\"}}");
    }

    @Test
    void numberProviderTextIsRejected() {
        assertThrows(LootParseException.class, () -> NumberProvider.parse(json("\"3\"")));
    }

    @Test
    void setNameAndLoreResolveWithContextEntity() {
        Object handle = new Object();
        LootWorld world = new LootWorld() {
            public NoiseRandom random() { return new LegacyRandom(1L); }
            public NoiseRandom randomSequence(ResourceId id) { return new LegacyRandom(1L); }
            public Text resolveText(Object entity, Text text) { return entity == handle ? Text.text("풀림") : text; }
        };
        LootEntity entity = new LootEntity() {
            public String type() { return "minecraft:zombie"; }
            public Object source() { return handle; }
        };
        LootParams params = new LootParams().with(LootParams.THIS_ENTITY, entity);
        LootContext ctx = new LootContext(ItemFunctionsTest.data, world, params, new LegacyRandom(1L));
        LootStack s = LootFunction.parse(json("[{\"function\":\"set_name\",\"name\":{\"selector\":\"@s\"},\"entity\":\"this\"}]").getAsJsonArray().get(0),
                ItemFunctionsTest.regs).apply(new LootStack("minecraft:stick", 1), ctx);
        LootFunction.parse(json("{\"function\":\"set_lore\",\"lore\":[{\"selector\":\"@s\"}],\"entity\":\"this\"}"), ItemFunctionsTest.regs).apply(s, ctx);
        String resolved = Text.text("풀림").toJson();
        var display = s.tag().getCompound("display");
        assertEquals(resolved, display.getString("Name"));
        assertEquals(resolved, display.getList("Lore", org.domi.furnace.server.net.io.nbt.NbtIo.TAG_STRING).getString(0));
    }
}
