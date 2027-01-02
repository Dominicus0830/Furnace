package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper UnsafeValues#serializeItemAsJson·deserializeItemFromJson(바닐라 ItemStack.CODEC + JsonOps, CustomData 는 SNBT 문자열). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnsafeItemJsonApiTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    private static JsonObject json(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    @Test
    void plainItemHasIdCountAndDataVersion() {
        JsonObject out = Bukkit.getUnsafe().serializeItemAsJson(new ItemStack(Material.STONE, 7));
        assertEquals(json("{\"id\":\"minecraft:stone\",\"count\":7,\"DataVersion\":" + Bukkit.getUnsafe().getDataVersion() + "}"), out);
        assertEquals(java.util.List.of("id", "count", "DataVersion"), java.util.List.copyOf(out.keySet()));
    }

    @Test
    void componentsRoundTripWithJsonBooleansAndSnbtCustomData() {
        int v = Bukkit.getUnsafe().getDataVersion();
        JsonObject in = json("{\"id\":\"minecraft:diamond_sword\",\"count\":1,\"components\":{"
                + "\"minecraft:damage\":5,"
                + "\"minecraft:unbreakable\":{},"
                + "\"minecraft:enchantments\":{\"minecraft:sharpness\":3},"
                + "\"minecraft:tooltip_display\":{\"hide_tooltip\":false,\"hidden_components\":[\"minecraft:unbreakable\"]},"
                + "\"minecraft:custom_data\":\"{a:1b,b:\\\"x y\\\"}\"},\"DataVersion\":" + v + "}");
        ItemStack item = Bukkit.getUnsafe().deserializeItemFromJson(in);
        assertEquals(Material.DIAMOND_SWORD, item.getType());
        assertEquals(5, ((Damageable) item.getItemMeta()).getDamage());
        assertTrue(item.getItemMeta().isUnbreakable());
        JsonObject out = Bukkit.getUnsafe().serializeItemAsJson(item);
        assertEquals(in, out);
        // JsonOps 는 불리언을 1b 가 아닌 false 로, CustomData 는 compound 가 아닌 SNBT 문자열로 쓴다
        JsonObject comps = out.getAsJsonObject("components");
        assertTrue(comps.getAsJsonObject("minecraft:tooltip_display").get("hide_tooltip").getAsJsonPrimitive().isBoolean());
        assertTrue(comps.get("minecraft:custom_data").getAsJsonPrimitive().isString());
    }

    @Test
    void customDataAlsoReadsAsJsonObject() {
        int v = Bukkit.getUnsafe().getDataVersion();
        ItemStack item = Bukkit.getUnsafe().deserializeItemFromJson(json(
                "{\"id\":\"minecraft:stick\",\"components\":{\"minecraft:custom_data\":{\"k\":2}},\"DataVersion\":" + v + "}"));
        assertEquals(1, item.getAmount());
        assertEquals("{k:2b}", Bukkit.getUnsafe().serializeItemAsJson(item).getAsJsonObject("components").get("minecraft:custom_data").getAsString());
    }

    @Test
    void rejectsEmptyAndUnreadableItems() {
        int v = Bukkit.getUnsafe().getDataVersion();
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getUnsafe().serializeItemAsJson(new ItemStack(Material.AIR)));
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getUnsafe().deserializeItemFromJson(
                json("{\"id\":\"minecraft:nope\",\"count\":1,\"DataVersion\":" + v + "}")));
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getUnsafe().deserializeItemFromJson(
                json("{\"id\":\"minecraft:air\",\"count\":1,\"DataVersion\":" + v + "}")));
    }
}
