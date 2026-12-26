// 아이템 종류마다 정해진 값(바닐라 Item 의 필드: 최대 개수·최대 내구도·희귀도·음식·도구 …). 1.20.1 에서는 스택의 NBT 가 이 값을 바꾸지 못한다.
// 원본: items/properties_<판>.txt(ExportItemProps), items/foods_<판>.txt(ExportItemFoods), items/default_attributes_<판>.txt.
package org.domi.furnace.server.item;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort({
        "net.minecraft.world.item.Item",
        "net.minecraft.world.item.DiggerItem",
        "net.minecraft.world.item.SwordItem",
        "net.minecraft.world.item.ShearsItem",
        "net.minecraft.world.food.FoodProperties"})
public final class ItemProps {
    private ItemProps() {}

    /** 아이템 하나의 값. food·tool 은 없으면 null. */
    public record Props(int maxStackSize, int maxDamage, int enchantmentValue, String rarity, boolean fireResistant, Tool tool, boolean foil,
                        Food food, List<ItemTools.AttributeEntry> attributes) {
        /** Item.canBeDepleted. */
        public boolean depletable() { return maxDamage > 0; }
    }

    /** FoodProperties. */
    public record Food(int nutrition, float saturationModifier, boolean meat, boolean alwaysEat, boolean fast, List<FoodEffect> effects) {
        /** FoodData.eat 가 더하는 포화도: 허기 × 배율 × 2. */
        public float saturation() { return (float) nutrition * saturationModifier * 2.0F; }

        /** Item.getUseDuration: 빨리 먹는 음식 16틱, 그 밖 32틱. */
        public int eatTicks() { return fast ? 16 : 32; }
    }

    public record FoodEffect(String effect, int duration, int amplifier, float probability) {}

    /** 모르는 아이템(플러그인이 만든 이름 등): 바닐라 Item.Properties 기본값. */
    private static final Props UNKNOWN = new Props(64, 0, 0, "common", false, null, false, null, List.of());

    private static final class Table {
        static final Map<String, Props> BY_NAME = load();
    }

    /** 이름("minecraft:stone")의 값. 모르는 이름이면 바닐라 Item.Properties 기본값(64개, 내구도 없음). */
    public static Props of(String item) { return Table.BY_NAME.getOrDefault(item, UNKNOWN); }

    public static Props of(ItemStack s) {
        return s == null || s.isEmpty() ? of("minecraft:air") : of(s.itemId());
    }

    /** 아이템 번호 → 값. 번호표는 레지스트리를 깔 때마다 새로 만든다. */
    public static Props of(int itemId) {
        Props[] t = ItemContext.propsTable();
        return itemId >= 0 && itemId < t.length ? t[itemId] : UNKNOWN;
    }

    public static boolean exists(String item) { return Table.BY_NAME.containsKey(item); }

    public static Set<String> names() { return Table.BY_NAME.keySet(); }

    // ------------------------------------------------------------------ 도구

    /** 채굴 속도·드롭 판정을 재정의한 아이템 종류. */
    public abstract static sealed class Tool {
        /** Item.getDestroySpeed(stack, state). */
        public abstract float destroySpeed(int state);

        /** Item.isCorrectToolForDrops(state). */
        public abstract boolean isCorrectForDrops(int state);

        /** Item.mineBlock 이 깎는 내구도(부순 블록이 단단할 때). */
        public abstract int damagePerBlock();
    }

    private static final class Digger extends Tool {
        private final String blocks;
        private final float speed;
        private final int level;

        Digger(String blocks, float speed, int level) {
            this.blocks = blocks;
            this.speed = speed;
            this.level = level;
        }

        @Override public float destroySpeed(int state) { return B.isTag(state, blocks) ? speed : 1.0F; }

        @Override public boolean isCorrectForDrops(int state) {
            if (level < 3 && B.isTag(state, "minecraft:needs_diamond_tool")) return false;
            if (level < 2 && B.isTag(state, "minecraft:needs_iron_tool")) return false;
            return (level >= 1 || !B.isTag(state, "minecraft:needs_stone_tool")) && B.isTag(state, blocks);
        }

        @Override public int damagePerBlock() { return 1; }
    }

    private static boolean is(int state, String block) { return B.block(state) == B.id(block); }

    private static final class Sword extends Tool {
        @Override public float destroySpeed(int state) {
            return is(state, "minecraft:cobweb") ? 15.0F : B.isTag(state, "minecraft:sword_efficient") ? 1.5F : 1.0F;
        }

        @Override public boolean isCorrectForDrops(int state) { return is(state, "minecraft:cobweb"); }

        @Override public int damagePerBlock() { return 2; }
    }

    private static final class Shears extends Tool {
        @Override public float destroySpeed(int state) {
            if (is(state, "minecraft:cobweb") || B.isTag(state, "minecraft:leaves")) return 15.0F;
            if (B.isTag(state, "minecraft:wool")) return 5.0F;
            return is(state, "minecraft:vine") || is(state, "minecraft:glow_lichen") ? 2.0F : 1.0F;
        }

        @Override public boolean isCorrectForDrops(int state) {
            return is(state, "minecraft:cobweb") || is(state, "minecraft:redstone_wire") || is(state, "minecraft:tripwire");
        }

        @Override public int damagePerBlock() { return 1; }
    }

    // ------------------------------------------------------------------ 표 읽기

    private static List<String> lines(String name) {
        String path = "items/" + name + "_" + GameVersion.RESOURCE_TAG + ".txt";
        List<String> out = new ArrayList<>();
        try (var in = org.domi.furnace.server.data.BuiltinResources.stream(path)) {
            if (in == null) throw new IllegalStateException(path + " is missing");
            var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) if (!line.isBlank() && !line.startsWith("#")) out.add(line);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    private static Map<String, Props> load() {
        Map<String, Food> foods = new HashMap<>();
        for (String line : lines("foods")) {
            String[] p = line.split(" ");
            List<FoodEffect> effects = new ArrayList<>();
            if (!p[6].equals("-")) {
                for (String e : p[6].split(",")) {
                    String[] f = e.split(":");   // 네임스페이스:이름:틱:세기:확률
                    effects.add(new FoodEffect(f[0] + ":" + f[1], Integer.parseInt(f[2]), Integer.parseInt(f[3]), Float.parseFloat(f[4])));
                }
            }
            foods.put(p[0], new Food(Integer.parseInt(p[1]), Float.parseFloat(p[2]), p[3].equals("true"), p[4].equals("true"), p[5].equals("true"),
                    List.copyOf(effects)));
        }
        Map<String, List<ItemTools.AttributeEntry>> attributes = new HashMap<>();
        for (String line : lines("default_attributes")) {
            String[] p = line.split(" ", 7);
            attributes.computeIfAbsent(p[0], k -> new ArrayList<>())
                    .add(new ItemTools.AttributeEntry(p[1], java.util.UUID.fromString(p[2]), p[6], Double.parseDouble(p[3]), operation(p[4]), p[5]));
        }
        Map<String, Props> out = new LinkedHashMap<>();
        for (String line : lines("properties")) {
            String[] p = line.split(" ");
            out.put(p[0], new Props(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), p[4], p[5].equals("true"), tool(p[6]),
                    p[7].equals("true"), foods.get(p[0]), Collections.unmodifiableList(attributes.getOrDefault(p[0], List.of()))));
        }
        return Collections.unmodifiableMap(out);
    }

    private static int operation(String name) {
        return switch (name) {
            case "addition" -> 0;
            case "multiply_base" -> 1;
            case "multiply_total" -> 2;
            default -> throw new IllegalStateException("unknown attribute operation: " + name);
        };
    }

    private static Tool tool(String s) {
        if (s.equals("-")) return null;
        if (s.equals("sword")) return new Sword();
        if (s.equals("shears")) return new Shears();
        String[] p = s.split(":");   // digger:네임스페이스:태그:속도:등급
        if (p.length != 5 || !p[0].equals("digger")) throw new IllegalStateException("unknown tool: " + s);
        return new Digger(p[1] + ":" + p[2], Float.parseFloat(p[3]), Integer.parseInt(p[4]));
    }
}
