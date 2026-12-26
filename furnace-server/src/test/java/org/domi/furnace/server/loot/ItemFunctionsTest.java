// 바닐라 1.20.1 아이템 함수 시험. 결정적인 함수는 바닐라 서버의 /item modify 결과(loot/1.20.1/modifiers.txt)와 견주고,
// 나머지(난수 순서·copy_nbt 원본)는 바이트코드 기준의 단위 시험이다. 바닐라 데이터 없이 돈다(빈 리소스 매니저).
package org.domi.furnace.server.loot;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.data.PackRepository;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ItemFunctionsTest {

    static LootData data;
    static LootRegistries regs;

    @BeforeAll
    static void load() throws Exception {
        PackRepository repo = new PackRepository(null, null);
        repo.reload();
        TagRegistries tags = new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
        try (var rm = repo.openResourceManager()) {
            regs = new LootRegistries(tags, tags.loadAll(rm));
            data = LootData.load(rm, regs);
        }
    }

    static final LootWorld WORLD = new LootWorld() {
        public NoiseRandom random() { return new LegacyRandom(1L); }
        public NoiseRandom randomSequence(ResourceId id) { return new LegacyRandom(1L); }
    };

    static LootStack apply(String json, LootStack s, LootParams params, long seed) {
        LootFunction f = LootFunction.parse(JsonParser.parseString(json), regs);
        return f.apply(s, new LootContext(data, WORLD, params, new LegacyRandom(seed)));
    }

    static LootStack apply(String json, LootStack s) { return apply(json, s, new LootParams(), 1L); }

    static NbtCompound snbt(String s) {
        try {
            return TagParser.parseTag(s);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void modifiersMatchVanillaServer() throws Exception {
        List<String> failures = new ArrayList<>();
        int cases = 0;
        for (String line : BlockEntityLootTest.lines("modifiers.txt")) {
            String[] p = line.split("\t", -1);
            LootStack s = new LootStack(p[1], 1, p[2].isEmpty() ? null : snbt(p[2]));
            String actual = LootAnswers.describe(apply(p[3], s));
            String expected = LootAnswers.parse(p[4]).get(0).text();
            cases++;
            if (!expected.equals(actual)) failures.add(p[0] + "\n  바닐라 " + expected + "\n  Furnace " + actual);
        }
        assertEquals(26, cases);
        assertTrue(failures.isEmpty(), failures.size() + "건 불일치:\n" + String.join("\n", failures));
    }

    private static LootEntity zombie(NbtCompound nbt) {
        return new LootEntity() {
            public String type() { return "minecraft:zombie"; }
            public NbtCompound nbt() { return nbt; }
        };
    }

    private static final String COPY = "{\"function\":\"minecraft:copy_nbt\",\"source\":\"this\",\"ops\":["
            + "{\"source\":\"Health\",\"target\":\"a.h\",\"op\":\"replace\"},"
            + "{\"source\":\"tags[]\",\"target\":\"list\",\"op\":\"append\"},"
            + "{\"source\":\"Brain\",\"target\":\"a\",\"op\":\"merge\"}]}";

    @Test
    void copyNbtReplaceAppendMerge() {
        LootParams p = new LootParams().with(LootParams.THIS_ENTITY, zombie(snbt("{Health:20.0f,tags:[\"a\",\"b\"],Brain:{x:1b,y:{z:2}}}")));
        LootStack s = apply(COPY, new LootStack("minecraft:stick", 1), p, 1L);
        assertEquals(LootAnswers.canon(snbt("{a:{h:20.0f,x:1b,y:{z:2}},list:[\"a\",\"b\"]}")), LootAnswers.canon(s.tag()));
    }

    @Test
    void copyNbtWithoutSourceLeavesStackAlone() {
        assertNull(apply(COPY, new LootStack("minecraft:stick", 1)).tag(), "대상 엔티티가 없으면 태그를 만들지 않는다");
        LootParams p = new LootParams().with(LootParams.THIS_ENTITY, zombie(snbt("{a:1}")));
        assertNull(apply(COPY, new LootStack("minecraft:stick", 1), p, 1L).tag(), "맞는 경로가 없으면 태그를 만들지 않는다");
    }

    @Test
    void copyNbtFromStorage() {
        NbtCompound st = snbt("{value:5}");
        LootWorld w = new LootWorld() {
            public NoiseRandom random() { return new LegacyRandom(1L); }
            public NoiseRandom randomSequence(ResourceId id) { return new LegacyRandom(1L); }
            public NbtCompound storageNbt(String storage) { return storage.equals("minecraft:test") ? st : null; }
        };
        LootFunction f = LootFunction.parse(JsonParser.parseString("{\"function\":\"minecraft:copy_nbt\","
                + "\"source\":{\"type\":\"minecraft:storage\",\"source\":\"test\"},\"ops\":[{\"source\":\"value\",\"target\":\"v\",\"op\":\"replace\"}]}"), regs);
        LootStack s = f.apply(new LootStack("minecraft:stick", 1), new LootContext(data, w, new LootParams(), new LegacyRandom(1L)));
        assertEquals(5, s.tag().getInt("v"));
    }

    /** 속성 함수는 칸을 먼저 뽑고(Util.getRandom) 그다음 값을 뽑는다. */
    @Test
    void setAttributesDrawsSlotBeforeAmount() {
        String fn = "{\"function\":\"minecraft:set_attributes\",\"modifiers\":[{\"name\":\"n\",\"attribute\":\"minecraft:generic.attack_damage\","
                + "\"operation\":\"addition\",\"amount\":{\"type\":\"minecraft:uniform\",\"min\":1,\"max\":3},\"slot\":[\"mainhand\",\"offhand\",\"head\"]}]}";
        LootStack s = apply(fn, new LootStack("minecraft:iron_sword", 1), new LootParams(), 42L);
        NbtCompound e = s.tag().getList("AttributeModifiers", NbtIo.TAG_COMPOUND).getCompound(0);
        LegacyRandom r = new LegacyRandom(42L);
        String slot = List.of("mainhand", "offhand", "head").get(r.nextInt(3));
        float amount = 1 + r.nextFloat() * 2;
        assertEquals(slot, e.getString("Slot"));
        assertEquals((double) amount, e.getDouble("Amount"));
        assertEquals(4, e.getIntArray("UUID").length, "id 가 없으면 임의 UUID");
    }

    @Test
    void setContentsOnEmptyStackDoesNothing() {
        LootStack out = apply("{\"function\":\"minecraft:set_contents\",\"type\":\"minecraft:shulker_box\",\"entries\":"
                + "[{\"type\":\"minecraft:item\",\"name\":\"minecraft:diamond\"}]}", LootStack.empty());
        assertNull(out.tag());
    }

    @Test
    void fillPlayerHeadNeedsPlayerAndHead() {
        LootEntity victim = new LootEntity() {
            public String type() { return "minecraft:player"; }
            public java.util.Map<String, Object> gameProfile() { return java.util.Map.of("name", "Steve", "id", List.of(1, 2, 3, 4)); }
        };
        LootParams p = new LootParams().with(LootParams.THIS_ENTITY, victim);
        String fn = "{\"function\":\"minecraft:fill_player_head\",\"entity\":\"this\"}";
        assertEquals(LootAnswers.canon(snbt("{SkullOwner:{Name:\"Steve\",Id:[I;1,2,3,4]}}")),
                LootAnswers.canon(apply(fn, new LootStack("minecraft:player_head", 1), p, 1L).tag()));
        assertNull(apply(fn, new LootStack("minecraft:stick", 1), p, 1L).tag());
        assertNull(apply(fn, new LootStack("minecraft:player_head", 1), new LootParams(), 1L).tag());
    }

    /** SmeltItemFunction: 구운 결과의 태그를 살리고 개수는 원래 것. 레시피가 없으면 그대로. */
    @Test
    void furnaceSmeltKeepsCountAndResultTag() {
        LootWorld w = new LootWorld() {
            public NoiseRandom random() { return new LegacyRandom(1L); }
            public NoiseRandom randomSequence(ResourceId id) { return new LegacyRandom(1L); }
            public LootStack smeltingResult(LootStack s) {
                return s.is("minecraft:porkchop") ? new LootStack("minecraft:cooked_porkchop", 1, snbt("{a:1b}")) : null;
            }
        };
        LootFunction f = LootFunction.parse(JsonParser.parseString("{\"function\":\"minecraft:furnace_smelt\"}"), regs);
        LootContext ctx = new LootContext(null, w, new LootParams(), new LegacyRandom(1L));
        LootStack cooked = f.apply(new LootStack("minecraft:porkchop", 3), ctx);
        assertEquals("minecraft:cooked_porkchop", cooked.item());
        assertEquals(3, cooked.count());
        assertEquals(1, cooked.tag().getByte("a"));
        LootStack stone = new LootStack("minecraft:bone", 2);
        assertSame(stone, f.apply(stone, ctx));
    }

    @Test
    void everyVanillaFunctionTypeIsKnown() {
        // 바닐라 1.20.1 LootItemFunctions 의 26종 — 모르는 함수로 던지는 일이 없어야 한다(필수 필드가 없어 실패하는 것은 정상).
        List<String> types = List.of("set_count", "enchant_with_levels", "enchant_randomly", "set_enchantments", "set_nbt", "furnace_smelt",
                "looting_enchant", "set_damage", "set_attributes", "set_name", "exploration_map", "set_stew_effect", "copy_name", "set_contents",
                "limit_count", "apply_bonus", "set_loot_table", "explosion_decay", "set_lore", "fill_player_head", "copy_nbt", "copy_state",
                "set_banner_pattern", "set_potion", "set_instrument", "reference");
        assertEquals(26, types.size());
        for (String t : types) {
            try {
                LootFunction.parse(JsonParser.parseString("{\"function\":\"minecraft:" + t + "\"}"), regs);
            } catch (LootParseException e) {
                assertFalse(e.getMessage().startsWith("loot function not supported yet"), t + " 미지원: " + e.getMessage());
            } catch (RuntimeException ignored) {
                // 필수 필드 누락 — 함수 종류는 알고 있다
            }
        }
        for (String removed : List.of("set_custom_data", "modify_contents", "set_components", "set_fireworks")) {
            assertThrows(LootParseException.class, () -> LootFunction.parse(JsonParser.parseString("{\"function\":\"minecraft:" + removed + "\"}"), regs), removed);
        }
    }
}
