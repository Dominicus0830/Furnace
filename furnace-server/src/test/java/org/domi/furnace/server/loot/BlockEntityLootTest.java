// 블록 파괴 전리품의 block_entity 매개변수: 블록 엔티티의 저장 꼴을 바닐라 표(copy_nbt·copy_name)가 아이템으로 옮기고,
// 그 아이템의 BlockEntityTag 를 다시 읽으면 블록 엔티티가 복원되는지.
package org.domi.furnace.server.loot;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BlockEntities;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.ShulkerBoxBlockEntity;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.item.TagItems;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockEntityLootTest {

    static LootData data;
    static NetworkComponents net;
    static final Pos POS = new Pos(0, 64, 0);

    @BeforeAll
    static void load() throws Exception {
        data = VanillaChestLootTest.vanillaLoot();
        net = new NetworkComponents(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static int id(String name) { return ItemContext.id("minecraft:item", name); }

    /** 표를 block_entity = be.saveWithFullMetadata() 로 평가해 서버 아이템으로. */
    static List<ItemStack> drops(String table, String block, BlockEntity be, LootStack tool) { return drops(table, block, Map.of(), be, tool); }

    static List<ItemStack> drops(String table, String block, Map<String, String> props, BlockEntity be, LootStack tool) {
        return TestBlockLoot.drops(data, net, table, block, props, be.saveWithFullMetadata(), tool);
    }

    /** 아이템을 놓았을 때(BlockItem.updateCustomBlockEntityTag + setPlacedBy). */
    static void place(BlockEntity be, ItemStack item) {
        if (item.tag().get("BlockEntityTag") instanceof NbtCompound c) be.load(c);
        be.placedFrom(item);
    }

    private static final Map<String, String> BLOCK_ENTITY_IDS = Map.of("white_banner", "banner", "player_head", "skull");

    /** 바닐라 1.20.1 서버에서 블록을 놓고 캔 결과(loot/1.20.1/blockdrops.txt)와 같은 아이템이 나오는지. */
    @Test
    void dropsMatchVanillaServer() throws Exception {
        List<String> failures = new ArrayList<>();
        int cases = 0;
        for (String line : lines("blockdrops.txt")) {
            String[] p = line.split("\t", -1);
            Matcher m = Pattern.compile("([a-z_]+)(?:\\[([^\\]]*)\\])?(\\{.*\\})?").matcher(p[1]);
            assertTrue(m.matches(), p[1]);
            String block = m.group(1);
            Map<String, String> props = new LinkedHashMap<>();
            if (m.group(2) != null) for (String kv : m.group(2).split(",")) props.put(kv.split("=")[0], kv.split("=")[1]);
            if (block.equals("decorated_pot")) props.put("cracked", "false");
            NbtCompound tag = m.group(3) == null ? new NbtCompound() : TagParser.parseTag(m.group(3));
            tag.putString("id", "minecraft:" + BLOCK_ENTITY_IDS.getOrDefault(block, block));
            BlockEntity be = block.equals("chest") ? org.domi.furnace.server.world.ChestBlockEntity.empty(0, 64, 0) : BlockEntities.loadStatic(POS, -1, tag);
            if (block.equals("chest")) be.loadWithBukkitValues(tag);
            LootStack tool = LootStack.empty();
            if (!p[2].isEmpty()) {
                tool = new LootStack("minecraft:diamond_pickaxe", 1);
                Enchantments.enchant(tool, "minecraft:silk_touch", 1);
            }
            List<ItemStack> out = drops("minecraft:blocks/" + block, "minecraft:" + block, props, be, tool);
            String actual = out.stream().map(i -> LootAnswers.describe(NetworkComponents.toLootStack(i))).toList().toString();
            String expected = LootAnswers.parse(p[3]).stream().map(LootAnswers.Item::text).toList().toString();
            cases++;
            if (!expected.equals(actual)) failures.add(p[0] + "\n  바닐라 " + expected + "\n  Furnace " + actual);
        }
        assertEquals(8, cases);
        assertTrue(failures.isEmpty(), failures.size() + "건 불일치:\n" + String.join("\n", failures));
    }

    static List<String> lines(String name) throws Exception {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                BlockEntityLootTest.class.getResourceAsStream("/loot/" + GameVersion.RESOURCE_TAG + "/" + name), StandardCharsets.UTF_8))) {
            return r.lines().filter(l -> !l.startsWith("#") && !l.isBlank()).toList();
        }
    }

    @Test
    void shulkerContentsAndNameSurviveBreakAndPlace() {
        var box = new ShulkerBoxBlockEntity(POS, -1);
        box.items[0] = new ItemStack(id("minecraft:diamond"), 5);
        box.items[13] = ItemTools.withDamage(new ItemStack(id("minecraft:iron_sword"), 1), 7);
        box.customName = "{\"text\":\"Loot\"}";
        box.lock = "key";
        ItemStack item = drops("minecraft:blocks/shulker_box", "minecraft:shulker_box", box, LootStack.empty()).get(0);

        var placed = new ShulkerBoxBlockEntity(POS, -1);
        place(placed, item);
        assertEquals(box.items[0], placed.items[0]);
        assertEquals(box.items[13], placed.items[13]);
        assertTrue(placed.items[1].isEmpty());
        assertEquals(box.customName, placed.customName);
        assertEquals("key", placed.lock);
    }

    /** 금 간 단지: 동적 항목 minecraft:sherds — 조각 네 개(벽돌 포함, 뒤·왼·오른·앞 순서). */
    @Test
    void crackedPotDropsFourSherds() {
        var pot = new org.domi.furnace.server.block.entity.DecoratedPotBlockEntity(POS, -1);
        pot.load(TagItems.nbt("{sherds:[\"minecraft:angler_pottery_sherd\",\"minecraft:brick\",\"minecraft:arms_up_pottery_sherd\",\"minecraft:brick\"]}"));
        LootStack pick = new LootStack("minecraft:diamond_pickaxe", 1);
        List<ItemStack> cracked = drops("minecraft:blocks/decorated_pot", "minecraft:decorated_pot", Map.of("cracked", "true"), pot, pick);
        assertEquals(List.of(id("minecraft:angler_pottery_sherd"), id("minecraft:brick"), id("minecraft:arms_up_pottery_sherd"), id("minecraft:brick")),
                cracked.stream().map(ItemStack::itemId).toList());
    }
}
