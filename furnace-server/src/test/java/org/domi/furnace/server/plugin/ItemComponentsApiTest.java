// 아이템의 타입 있는 값·영속 데이터: 1.20.1 태그 자리, 종류에 매인 값, 저장 왕복, 서버 스택 변환.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.domi.furnace.api.item.AttributeModifiers;
import org.domi.furnace.api.item.DyedColor;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemEnchantments;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemSupport;
import org.domi.furnace.api.item.Marker;
import org.domi.furnace.api.item.Rarity;
import org.domi.furnace.api.item.Unbreakable;
import org.domi.furnace.api.persistence.PersistentDataType;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.ItemRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ItemComponentsApiTest {

    private static ItemRegistry items;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        items = ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt");
        ItemSupport.install(ItemSupportImpl.INSTANCE);
    }

    private static ItemStack sword() { return ItemStack.of("diamond_sword"); }

    // ------------------------------------------------------------------ 타입 있는 값

    @Test
    void textNameAndLoreRoundTrip() {
        Text name = Text.text("검").color(org.domi.furnace.api.text.NamedTextColor.GOLD);
        ItemStack s = sword().with(ItemComponents.CUSTOM_NAME, name).with(ItemComponents.LORE, List.of(Text.text("첫 줄"), Text.text("둘째 줄")));
        assertEquals(name, s.get(ItemComponents.CUSTOM_NAME));
        assertEquals(List.of(Text.text("첫 줄"), Text.text("둘째 줄")), s.get(ItemComponents.LORE));
        // 저장 자리는 display.Name·display.Lore 의 JSON 글자
        var display = s.tag().nbt().getCompound("display");
        assertTrue(display.getString("Name").contains("gold"), display.toString());
        assertNull(s.get(ItemComponents.ITEM_NAME), "1.20.1 에 없는 값");
        assertThrows(IllegalArgumentException.class, () -> sword().with(ItemComponents.ITEM_NAME, Text.text("x")));
    }

    @Test
    void numbersUseVanillaTagKeys() {
        ItemStack s = sword().with(ItemComponents.DAMAGE, 7).with(ItemComponents.CUSTOM_MODEL_DATA, 12).with(ItemComponents.REPAIR_COST, 3);
        assertEquals(7, s.get(ItemComponents.DAMAGE));
        assertEquals(12, s.get(ItemComponents.CUSTOM_MODEL_DATA));
        assertEquals(3, s.get(ItemComponents.REPAIR_COST));
        assertEquals(org.domi.furnace.api.item.ItemTag.parse("{Damage:7,CustomModelData:12,RepairCost:3}"), s.tag());
        assertThrows(IllegalArgumentException.class, () -> sword().with(ItemComponents.DAMAGE, -1));
        assertThrows(IllegalArgumentException.class, () -> sword().with(ItemComponents.MAX_STACK_SIZE, 16), "겹치는 수는 종류에 매인다");
        assertThrows(IllegalArgumentException.class, () -> sword().with(ItemComponents.MAX_DAMAGE, 100));
        assertThrows(IllegalArgumentException.class, () -> sword().with(ItemComponents.OMINOUS_BOTTLE_AMPLIFIER, 1));
        assertThrows(IllegalArgumentException.class, () -> sword().with(ItemComponents.DAMAGE, null));
    }

    @Test
    void unbreakableAndHideFlags() {
        ItemStack s = sword().with(ItemComponents.UNBREAKABLE, new Unbreakable(false)).with(ItemComponents.HIDE_ADDITIONAL_TOOLTIP);
        assertEquals(new Unbreakable(false), s.get(ItemComponents.UNBREAKABLE));
        assertEquals(Marker.PRESENT, s.get(ItemComponents.HIDE_ADDITIONAL_TOOLTIP));
        assertEquals(org.domi.furnace.api.item.ItemTag.parse("{Unbreakable:1b,HideFlags:36}"), s.tag(), "가림은 HideFlags 비트 4 와 32");
        assertFalse(sword().has(ItemComponents.HIDE_ADDITIONAL_TOOLTIP));
        assertThrows(IllegalArgumentException.class, () -> sword().with(ItemComponents.HIDE_TOOLTIP));
        assertThrows(IllegalArgumentException.class, () -> sword().with(ItemComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    }

    @Test
    void enchantmentsAndAttributeModifiers() {
        ItemEnchantments ench = ItemEnchantments.EMPTY.with("sharpness", 5).with("minecraft:unbreaking", 3).withShowInTooltip(false);
        ItemStack s = sword().with(ItemComponents.ENCHANTMENTS, ench);
        assertEquals(ench, s.get(ItemComponents.ENCHANTMENTS));
        assertEquals(5, s.get(ItemComponents.ENCHANTMENTS).level("minecraft:sharpness"));
        assertEquals(0, ItemEnchantments.EMPTY.with("sharpness", 5).without("sharpness").levels().size(), "레벨 0 은 넣지 않는다");
        assertThrows(IllegalArgumentException.class, () -> ItemEnchantments.EMPTY.with("sharpness", 256));
        ItemStack book = ItemStack.of("enchanted_book").with(ItemComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY.with("mending", 1));
        assertEquals(1, book.get(ItemComponents.STORED_ENCHANTMENTS).level("mending"));

        var mod = new AttributeModifiers.Entry("generic.attack_damage", "furnace:bonus", 2.5, AttributeModifiers.Operation.ADD_VALUE, "mainhand");
        ItemStack m = sword().with(ItemComponents.ATTRIBUTE_MODIFIERS, AttributeModifiers.EMPTY.with(mod));
        var got = m.get(ItemComponents.ATTRIBUTE_MODIFIERS);
        assertEquals(1, got.modifiers().size());
        assertEquals("minecraft:generic.attack_damage", got.modifiers().get(0).attribute());
        assertEquals(2.5, got.modifiers().get(0).amount());
        assertEquals("mainhand", got.modifiers().get(0).slot());
    }

    @Test
    void dyedColorStringsAndMaps() {
        ItemStack s = ItemStack.of("leather_chestplate").with(ItemComponents.DYED_COLOR, new DyedColor(0xFF8800, false));
        assertEquals(new DyedColor(0xFF8800, false), s.get(ItemComponents.DYED_COLOR));
        ItemStack st = ItemStack.of("oak_log").with(ItemComponents.BLOCK_STATE, Map.of("axis", "x")).with(ItemComponents.LOCK, "열쇠");
        assertEquals(Map.of("axis", "x"), st.get(ItemComponents.BLOCK_STATE));
        assertEquals("열쇠", st.get(ItemComponents.LOCK));
        ItemStack r = ItemStack.of("knowledge_book").with(ItemComponents.RECIPES, List.of("minecraft:stick"));
        assertEquals(List.of("minecraft:stick"), r.get(ItemComponents.RECIPES));
    }

    // ------------------------------------------------------------------ 바닐라식 기본값

    @Test
    void itemKindValuesAreReadOnly() {
        assertEquals(1, sword().get(ItemComponents.MAX_STACK_SIZE), "검은 쌓이지 않는다");
        assertEquals(64, ItemStack.of("stone").get(ItemComponents.MAX_STACK_SIZE));
        assertEquals(1561, sword().get(ItemComponents.MAX_DAMAGE));
        assertEquals(0, sword().getOrDefault(ItemComponents.DAMAGE, 0));
        assertEquals(Rarity.COMMON, sword().get(ItemComponents.RARITY));
        assertEquals(Marker.PRESENT, ItemStack.of("netherite_sword").get(ItemComponents.FIRE_RESISTANT));
        assertNull(sword().get(ItemComponents.FIRE_RESISTANT));
        assertEquals(1561, sword().without(ItemComponents.MAX_DAMAGE).get(ItemComponents.MAX_DAMAGE), "종류에 매인 값은 지울 수 없다");
    }

    @Test
    void removingTheLastValueDropsTheTag() {
        ItemStack named = sword().with(ItemComponents.CUSTOM_NAME, Text.text("x"));
        ItemStack unnamed = named.without(ItemComponents.CUSTOM_NAME);
        assertEquals(sword(), unnamed);
        assertFalse(unnamed.tag().present());
    }

    // ------------------------------------------------------------------ raw

    @Test
    void rawAccessesAnyTagKeyAsSnbt() {
        ItemComponent<String> key = ItemComponent.raw("MyPlugin");
        ItemStack s = ItemStack.of("stick").with(key, "{a:4,b:0.5f}");
        assertEquals("{a:4,b:0.5f}", s.get(key));
        assertEquals("{MyPlugin:{a:4,b:0.5f}}", s.tag().snbt());
        assertNull(ItemStack.of("stick").get(key));
        assertEquals(ItemStack.of("stick"), s.without(key));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.of("stick").with(key, "{a:"), "읽을 수 없는 SNBT");
    }

    // ------------------------------------------------------------------ 서버 스택·저장 왕복

    @Test
    void typedValuesSurviveServerConversionAndSave() {
        ItemStack s = sword().with(ItemComponents.CUSTOM_NAME, Text.text("이름")).with(ItemComponents.ENCHANTMENTS, ItemEnchantments.EMPTY.with("sharpness", 2))
                .with(ItemComponents.DAMAGE, 9).withPersistentData(c -> c.set("myplugin:level", PersistentDataType.INTEGER, 4));
        NbtCompound saved = org.domi.furnace.server.entity.ItemStackNbt.write(ApiConvert.item(s, items));
        ItemStack back = ApiConvert.item(org.domi.furnace.server.entity.ItemStackNbt.read(saved), items);
        assertEquals(s, back);
        assertEquals(Text.text("이름"), back.get(ItemComponents.CUSTOM_NAME));
        assertEquals(2, back.get(ItemComponents.ENCHANTMENTS).level("sharpness"));
        assertEquals(9, back.get(ItemComponents.DAMAGE));
        assertEquals(4, back.persistentData().get("myplugin:level", PersistentDataType.INTEGER));
    }

    // ------------------------------------------------------------------ 영속 데이터

    @Test
    void persistentDataSetGetRemove() {
        ItemStack base = sword();
        assertTrue(base.persistentData().isEmpty());
        ItemStack s = base.withPersistentData(c -> {
            c.set("myplugin:owner", PersistentDataType.STRING, "도미니코");
            c.set("myplugin:kills", PersistentDataType.LONG, 12L);
            c.set("myplugin:flag", PersistentDataType.BOOLEAN, true);
            c.set("myplugin:bytes", PersistentDataType.BYTE_ARRAY, new byte[] {1, 2, 3});
        });
        assertNotSame(base, s);
        assertTrue(base.persistentData().isEmpty(), "원래 스택은 그대로");
        var view = s.persistentData();
        assertEquals("도미니코", view.get("myplugin:owner", PersistentDataType.STRING));
        assertEquals(12L, view.get("myplugin:kills", PersistentDataType.LONG));
        assertEquals(Boolean.TRUE, view.get("myplugin:flag", PersistentDataType.BOOLEAN));
        assertArrayEquals(new byte[] {1, 2, 3}, view.get("myplugin:bytes", PersistentDataType.BYTE_ARRAY));
        assertTrue(view.has("myplugin:kills"));
        assertFalse(view.has("myplugin:kills", PersistentDataType.STRING));
        assertThrows(IllegalArgumentException.class, () -> view.get("myplugin:kills", PersistentDataType.STRING));
        assertEquals(4, view.keys().size());
        assertThrows(UnsupportedOperationException.class, () -> ((org.domi.furnace.api.persistence.PersistentDataContainer) view).remove("myplugin:owner"), "보기는 읽기 전용");

        ItemStack removed = s.withPersistentData(c -> {
            c.remove("myplugin:owner");
            c.remove("myplugin:kills");
            c.remove("myplugin:flag");
            c.remove("myplugin:bytes");
        });
        assertEquals(base, removed, "다 지우면 태그도 사라져 처음과 같다");
        assertFalse(removed.tag().present());
    }

    @Test
    void persistentDataStoredLikePaperAndKeepsOtherTags() {
        ItemStack s = sword().withTag("{other:1b,PublicBukkitValues:{\"keep:me\":5}}")
                .withPersistentData(c -> c.set("myplugin:k", PersistentDataType.INTEGER, 7));
        var tag = s.tag().nbt();
        assertEquals((byte) 1, tag.getByte("other"), "다른 태그는 그대로");
        var pbv = tag.getCompound("PublicBukkitValues");
        assertEquals(5, pbv.getInt("keep:me"), "다른 서버·플러그인이 쓴 값도 보존");
        assertEquals(7, pbv.getInt("myplugin:k"));
        ItemStack cleared = s.withPersistentData(c -> {
            c.remove("myplugin:k");
            c.remove("keep:me");
        });
        assertEquals("{other:1b}", cleared.tag().snbt(), "영속 데이터를 다 지워도 다른 태그는 남는다");
    }

    @Test
    void persistentDataNoChangeReturnsSameStackAndNestedContainers() {
        ItemStack base = sword();
        assertSame(base, base.withPersistentData(c -> {}));
        assertSame(base, base.withPersistentData(c -> c.remove("myplugin:none")));
        ItemStack s = base.withPersistentData(c -> {
            var inner = c.newContainer();
            inner.set("a:b", PersistentDataType.DOUBLE, 1.5);
            c.set("myplugin:inner", PersistentDataType.TAG_CONTAINER, inner);
        });
        assertEquals(1.5, s.persistentData().get("myplugin:inner", PersistentDataType.TAG_CONTAINER).get("a:b", PersistentDataType.DOUBLE));
        assertSame(s, s.withPersistentData(c -> c.set("myplugin:inner", PersistentDataType.TAG_CONTAINER, c.get("myplugin:inner", PersistentDataType.TAG_CONTAINER))),
                "같은 값을 다시 넣으면 바뀐 것이 없다");
        assertThrows(IllegalArgumentException.class, () -> base.withPersistentData(c -> c.set("Bad Key", PersistentDataType.INTEGER, 1)), "키 규칙");
        assertThrows(IllegalArgumentException.class, () -> base.withPersistentData(c -> c.set("a:b", PersistentDataType.INTEGER, null)));
    }

    @Test
    void persistentDataAffectsSimilarityAndAmountKeepsData() {
        ItemStack a = ItemStack.of("stick").withPersistentData(c -> c.set("p:x", PersistentDataType.INTEGER, 1));
        ItemStack b = ItemStack.of("stick").withPersistentData(c -> c.set("p:x", PersistentDataType.INTEGER, 2));
        ItemStack a2 = ItemStack.of("stick").withPersistentData(c -> c.set("p:x", PersistentDataType.INTEGER, 1));
        assertFalse(a.isSimilar(b));
        assertTrue(a.isSimilar(a2), "같은 데이터면 쌓인다");
        assertEquals(1, a.withAmount(5).persistentData().get("p:x", PersistentDataType.INTEGER));
    }

    @Test
    void persistentDataLists() {
        var strings = PersistentDataType.list(PersistentDataType.STRING);
        var ints = PersistentDataType.list(PersistentDataType.INTEGER);
        ItemStack s = sword().withPersistentData(c -> {
            c.set("p:names", strings, List.of("a", "b"));
            c.set("p:nums", ints, List.of(1, 2, 3));
            c.set("p:empty", ints, List.of());
            c.set("p:boxes", PersistentDataType.list(PersistentDataType.TAG_CONTAINER), List.of(c.newContainer()));
        });
        var view = s.persistentData();
        assertEquals(List.of("a", "b"), view.get("p:names", strings));
        assertEquals(List.of(1, 2, 3), view.get("p:nums", ints));
        assertEquals(List.of(), view.get("p:empty", ints));
        assertEquals(1, view.get("p:boxes", PersistentDataType.list(PersistentDataType.TAG_CONTAINER)).size());
        assertTrue(view.has("p:names", strings));
        assertFalse(view.has("p:names", ints), "원소 종류가 다르면 읽을 수 없다");
        assertThrows(IllegalArgumentException.class, () -> view.get("p:names", ints));
        assertThrows(UnsupportedOperationException.class, () -> view.get("p:nums", ints).add(4), "읽은 목록은 고칠 수 없다");
        assertEquals(strings, PersistentDataType.list(PersistentDataType.STRING));
        assertNotEquals(strings, ints);
        var nested = PersistentDataType.list(strings);
        ItemStack n = sword().withPersistentData(c -> c.set("p:nested", nested, List.of(List.of("a"), List.of("b", "c"))));
        assertEquals(List.of(List.of("a"), List.of("b", "c")), n.persistentData().get("p:nested", nested), "목록의 목록도 된다");
        assertFalse(n.persistentData().has("p:nested", strings), "바깥 목록의 원소 종류가 다르면 읽을 수 없다");
        assertThrows(IllegalArgumentException.class, () -> sword().withPersistentData(c -> c.set("p:x", strings, (List) List.of("a", 1))), "섞인 종류");
        assertThrows(IllegalArgumentException.class, () -> sword().withPersistentData(c -> c.set("p:x", ints, (List) List.of("a"))));
    }
}
