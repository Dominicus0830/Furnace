// 블록 파괴 전리품의 block_entity 매개변수: 블록 엔티티의 저장 꼴을 바닐라 표(copy_nbt·copy_name)가 아이템으로 옮기고,
// 그 아이템의 BlockEntityTag 를 다시 읽으면 블록 엔티티가 복원되는지.
package org.domi.furnace.server.loot;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BannerBlockEntity;
import org.domi.furnace.server.block.entity.BeehiveBlockEntity;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.ShulkerBoxBlockEntity;
import org.domi.furnace.server.block.entity.SkullBlockEntity;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.item.TagItems;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.ChestBlockEntity;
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

    @Test
    void shulkerContentsAndNameSurviveBreakAndPlace() {
        var box = new ShulkerBoxBlockEntity(POS, -1);
        box.items[0] = new ItemStack(id("minecraft:diamond"), 5);
        box.items[13] = ItemTools.withDamage(new ItemStack(id("minecraft:iron_sword"), 1), 7);
        box.customName = "\"Loot\"";
        box.lock = "key";
        List<ItemStack> out = drops("minecraft:blocks/shulker_box", "minecraft:shulker_box", box, LootStack.empty());
        assertEquals(1, out.size());
        ItemStack item = out.get(0);
        assertEquals(id("minecraft:shulker_box"), item.itemId());
        assertEquals("\"Loot\"", ItemTools.customName(item));
        assertEquals("\"key\"", TagItems.at(item, "BlockEntityTag.Lock"));
        assertEquals("{Items:[{Count:5b,Slot:0b,id:\"minecraft:diamond\"},{Count:1b,Slot:13b,id:\"minecraft:iron_sword\",tag:{Damage:7}}],Lock:\"key\",id:\"minecraft:shulker_box\"}",
                TagItems.sorted(item.tag().get("BlockEntityTag")));

        var placed = new ShulkerBoxBlockEntity(POS, -1);
        place(placed, item);
        assertEquals(box.items[0], placed.items[0]);
        assertEquals(box.items[13], placed.items[13]);
        assertTrue(placed.items[1].isEmpty());
        assertEquals("\"Loot\"", placed.customName);
        assertEquals("key", placed.lock);
    }

    @Test
    void decoratedPotDropsItemWithDecorationsOrFourSherdsWhenCracked() {
        var pot = new org.domi.furnace.server.block.entity.DecoratedPotBlockEntity(POS, -1);
        pot.load(TagItems.nbt("{sherds:[\"minecraft:angler_pottery_sherd\",\"minecraft:brick\",\"minecraft:arms_up_pottery_sherd\",\"minecraft:brick\"]}"));
        // 안 금 간 단지: sherds 를 복사한 단지 하나(바닐라 copy_nbt)
        List<ItemStack> whole = drops("minecraft:blocks/decorated_pot", "minecraft:decorated_pot", Map.of("cracked", "false"), pot, LootStack.empty());
        assertEquals(1, whole.size());
        assertEquals(id("minecraft:decorated_pot"), whole.get(0).itemId());
        assertEquals("[\"minecraft:angler_pottery_sherd\",\"minecraft:brick\",\"minecraft:arms_up_pottery_sherd\",\"minecraft:brick\"]",
                TagItems.at(whole.get(0), "BlockEntityTag.sherds"));
        // 금 간 단지: 동적 항목 minecraft:sherds — 조각 네 개(벽돌 포함, 뒤·왼·오른·앞 순서)
        List<ItemStack> cracked = drops("minecraft:blocks/decorated_pot", "minecraft:decorated_pot", Map.of("cracked", "true"), pot, LootStack.empty());
        assertEquals(List.of(id("minecraft:angler_pottery_sherd"), id("minecraft:brick"), id("minecraft:arms_up_pottery_sherd"), id("minecraft:brick")),
                cracked.stream().map(ItemStack::itemId).toList());
    }

    @Test
    void namedChestKeepsOnlyName() {
        var chest = ChestBlockEntity.empty(0, 64, 0);
        chest.items[0] = new ItemStack(id("minecraft:stone"), 3);
        chest.customName = "\"Box\"";
        List<ItemStack> out = drops("minecraft:blocks/chest", "minecraft:chest", chest, LootStack.empty());
        assertEquals(1, out.size());
        assertEquals("{display:{Name:'\"Box\"'}}", TagItems.sorted(out.get(0).tag().nbt()));
    }

    @Test
    void bannerPatternsRoundTrip() {
        ItemStack banner = TagItems.with(new ItemStack(id("minecraft:white_banner"), 1), "{BlockEntityTag:{Patterns:[{Pattern:\"ts\",Color:14}],id:\"minecraft:banner\"}}");
        var be = new BannerBlockEntity(POS, -1);
        place(be, banner);
        List<ItemStack> out = drops("minecraft:blocks/white_banner", "minecraft:white_banner", be, LootStack.empty());
        assertEquals(1, out.size());
        assertEquals(banner.tag(), out.get(0).tag());
    }

    @Test
    void playerHeadOwnerIsCopied() {
        var be = new SkullBlockEntity(POS, -1);
        be.load(TagItems.nbt("{SkullOwner:{Name:\"Notch\",Id:[I;1,2,3,4]}}"));
        List<ItemStack> out = drops("minecraft:blocks/player_head", "minecraft:player_head", be, LootStack.empty());
        assertEquals("{Id:[I;1,2,3,4],Name:\"Notch\"}", TagItems.sorted(out.get(0).tag().get("SkullOwner")));
    }

    @Test
    void beehiveSilkTouchKeepsBees() {
        var hive = new BeehiveBlockEntity(POS, -1);
        NbtCompound bee = new NbtCompound();
        bee.putString("id", "minecraft:bee");
        hive.storeBee(new BeehiveBlockEntity.Occupant(bee, 10, 600));
        LootStack silk = new LootStack("minecraft:diamond_pickaxe", 1);
        Enchantments.enchant(silk, "minecraft:silk_touch", 1);
        ItemStack item = drops("minecraft:blocks/beehive", "minecraft:beehive", hive, silk).get(0);
        assertEquals("[{EntityData:{id:\"minecraft:bee\"},MinOccupationTicks:600,TicksInHive:10}]",
                TagItems.sorted(((NbtCompound) item.tag().get("BlockEntityTag")).tags().get("Bees")));
        var placed = new BeehiveBlockEntity(POS, -1);
        place(placed, item);
        assertEquals(1, placed.getOccupantCount());
        assertEquals(10, placed.getBees().get(0).ticksInHive());
        assertFalse(drops("minecraft:blocks/beehive", "minecraft:beehive", hive, LootStack.empty()).get(0).tag().present(), "실크 터치 없으면 벌 없음");
    }
}
