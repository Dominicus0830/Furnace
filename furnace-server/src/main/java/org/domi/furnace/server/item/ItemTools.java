// 아이템의 도구 판정(바닐라 Tool 컴포넌트·ItemStack.getDestroySpeed/isCorrectToolForDrops)과 인챈트 레벨 읽기(EnchantmentHelper 일부).
// 컴포넌트 값은 기본값(아이템 보고서) 위에 스택 패치를 얹은 것. 파싱한 Tool 은 컴포넌트 값마다 캐시한다.
package org.domi.furnace.server.item;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.loot.ItemData;

@VanillaPort({
        "net.minecraft.world.item.ItemStack",
        "net.minecraft.world.item.component.Tool",
        "net.minecraft.world.item.enchantment.EnchantmentHelper"})
public final class ItemTools {
    private ItemTools() {}

    public static final String TOOL = "minecraft:tool", ENCHANTMENTS = "minecraft:enchantments";

    /** 아이템 이름(minecraft:…). 빈 스택이면 minecraft:air. */
    public static String itemName(ItemStack s) {
        if (s == null || s.isEmpty()) return "minecraft:air";
        String n = ItemContext.name("minecraft:item", s.itemId());
        return n == null ? "minecraft:air" : n;
    }

    /** 기본값 + 패치를 본 컴포넌트 값(없거나 지워졌으면 null). */
    public static Object component(ItemStack s, String name) {
        if (s == null || s.isEmpty()) return null;
        Map<String, Object> patch = s.patch().entries();
        if (patch.containsKey(name)) return patch.get(name);
        return ItemData.vanilla().defaultComponent(itemName(s), name);
    }

    /** ItemStack.canBeHurtBy: damage_resistant 가 가리키는 피해 태그에 그 피해가 들면 상하지 않는다. */
    public static boolean canBeHurtBy(ItemStack s, String damageType) {
        return !(component(s, "minecraft:damage_resistant") instanceof Map<?, ?> m)
                || !DamageType.keyHasTag(damageType, String.valueOf(m.get("types")).substring(1));
    }

    /** ItemStack.isValidRepairItem: 고칠 아이템의 repairable 목록(태그·아이템)에 재료가 든다. */
    public static boolean isValidRepairItem(ItemStack s, ItemStack material) {
        return component(s, "minecraft:repairable") instanceof Map<?, ?> m && holderSetContains("minecraft:item", m.get("items"), itemName(material));
    }

    /** ItemStack.isEnchantable: enchantable 이 있고 아직 마법 부여가 없다. */
    public static boolean isEnchantable(ItemStack s) {
        return component(s, "minecraft:enchantable") != null && component(s, ENCHANTMENTS) != null && !isEnchanted(s);
    }

    /** 컴포넌트에 적힌 HolderSet("#태그", 이름 하나, 이름 목록)에 그 이름이 드는가. */
    public static boolean holderSetContains(String registry, Object set, String name) {
        if (set instanceof List<?> l) return l.contains(name);
        if (!(set instanceof String one)) return false;
        if (!one.startsWith("#")) return one.equals(name);
        Integer id = ItemContext.id(registry, name);
        return id != null && ItemContext.isInGameplayTag(registry, one.substring(1), id);
    }

    /** 컴포넌트 하나를 (정규화해서) 설정한 새 스택 — 값이 아이템 기본값과 같으면 패치에서 빠진다. value null = 지움. */
    public static ItemStack with(ItemStack s, String component, Object rawValue) {
        java.util.LinkedHashMap<String, Object> raw = new java.util.LinkedHashMap<>();
        raw.put(component, rawValue);
        java.util.LinkedHashMap<String, Object> merged = new java.util.LinkedHashMap<>(s.patch().entries());
        merged.putAll(ComponentPatch.of(raw).entries());
        return new ItemStack(s.itemId(), s.count(), ComponentPatch.ofNormalized(merged).normalizedFor(itemName(s)));
    }

    // ------------------------------------------------------------------ Tool

    /** 바닐라 Tool(rules, default_mining_speed, damage_per_block, can_destroy_blocks_in_creative). */
    public record Tool(Rule[] rules, float defaultMiningSpeed, int damagePerBlock, boolean canDestroyBlocksInCreative) {

        /** Tool.getMiningSpeed(state): 속도가 있는 첫 규칙, 없으면 기본 속도. */
        public float miningSpeed(int state) {
            for (Rule r : rules) if (r.speed != null && r.matches(state)) return r.speed;
            return defaultMiningSpeed;
        }

        /** Tool.isCorrectForDrops(state): correct_for_drops 가 있는 첫 규칙. */
        public boolean isCorrectForDrops(int state) {
            for (Rule r : rules) if (r.correctForDrops != null && r.matches(state)) return r.correctForDrops;
            return false;
        }
    }

    /** Tool.Rule — 블록 목록(태그 하나 또는 블록 id 들)·속도·드롭 정답 여부. */
    public static final class Rule {
        final String tag;
        final boolean[] blocks;
        final Float speed;
        final Boolean correctForDrops;

        Rule(String tag, boolean[] blocks, Float speed, Boolean correctForDrops) {
            this.tag = tag;
            this.blocks = blocks;
            this.speed = speed;
            this.correctForDrops = correctForDrops;
        }

        boolean matches(int state) { return tag != null ? B.isTag(state, tag) : blocks[B.block(state)]; }
    }

    private static final Map<Object, Tool> TOOL_CACHE = new ConcurrentHashMap<>();
    private static final Tool NONE = new Tool(new Rule[0], 1.0F, 0, true);

    /**
     * 최근에 푼 컴포넌트 값 객체 → Tool. TOOL_CACHE 의 키는 큰 맵이라 찾을 때마다 통째로 해시하는데(약 3µs), 종류 기본값은 늘 같은 객체다.
     * 칸은 바뀌지 않는 값이라 여러 스레드가 겹쳐 써도 된다(진 쪽은 다음에 다시 찾는다).
     */
    private record Recent(Object component, Tool tool) {}

    private static final Recent[] RECENT = new Recent[256];

    /** 그 스택의 Tool(없으면 null). */
    public static Tool tool(ItemStack s) {
        Object v = component(s, TOOL);
        if (!(v instanceof Map<?, ?> m)) return null;
        int slot = System.identityHashCode(m) >>> 4 & RECENT.length - 1;
        Recent r = RECENT[slot];
        if (r == null || r.component != m) RECENT[slot] = r = new Recent(m, TOOL_CACHE.computeIfAbsent(m, ItemTools::parseTool));
        return r.tool == NONE ? null : r.tool;
    }

    private static Tool parseTool(Object o) {
        Map<?, ?> m = (Map<?, ?>) o;
        List<?> rules = m.get("rules") instanceof List<?> l ? l : List.of();
        Rule[] out = new Rule[rules.size()];
        for (int i = 0; i < out.length; i++) {
            Map<?, ?> r = (Map<?, ?>) rules.get(i);
            Object blocks = r.get("blocks");
            String tag = null;
            boolean[] set = null;
            if (blocks instanceof String s && s.startsWith("#")) {
                tag = s.substring(1);
            } else {
                set = new boolean[B.BLOCKS.blockCount()];
                List<?> names = blocks instanceof List<?> bl ? bl : List.of(blocks);
                for (Object n : names) {
                    int b = B.id(String.valueOf(n));
                    if (b >= 0) set[b] = true;
                }
            }
            Float speed = r.get("speed") instanceof Number n ? n.floatValue() : null;
            Boolean correct = r.get("correct_for_drops") instanceof Boolean c ? c : null;
            out[i] = new Rule(tag, set, speed, correct);
        }
        float def = m.get("default_mining_speed") instanceof Number n ? n.floatValue() : 1.0F;
        int dmg = m.get("damage_per_block") instanceof Number n ? n.intValue() : 1;
        return new Tool(out, def, dmg, !(m.get("can_destroy_blocks_in_creative") instanceof Boolean c) || c);
    }

    /** ItemStack.getDestroySpeed(state): 도구가 있으면 규칙 속도, 없으면 1. */
    public static float destroySpeed(ItemStack s, int state) {
        Tool t = tool(s);
        return t == null ? 1.0F : t.miningSpeed(state);
    }

    /** ItemStack.isCorrectToolForDrops(state). */
    public static boolean isCorrectToolForDrops(ItemStack s, int state) {
        Tool t = tool(s);
        return t != null && t.isCorrectForDrops(state);
    }

    // ------------------------------------------------------------------ 인챈트

    /** EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack) — enchantments 컴포넌트만. */
    public static int enchantmentLevel(ItemStack s, String enchantment) {
        if (component(s, ENCHANTMENTS) instanceof Map<?, ?> l && l.get(enchantment) instanceof Number n) {
            return n.intValue();
        }
        return 0;
    }

    /** EnchantmentHelper.hasTag(stack, #태그): 붙은 인챈트 중 그 인챈트 태그에 든 것이 있는가. */
    public static boolean hasEnchantmentTag(ItemStack s, String tag) {
        if (!(component(s, ENCHANTMENTS) instanceof Map<?, ?> l)) return false;
        for (var e : l.entrySet()) {
            if (!(e.getValue() instanceof Number n) || n.intValue() <= 0) continue;
            Integer id = ItemContext.id("minecraft:enchantment", String.valueOf(e.getKey()));
            if (id != null && ItemContext.isInTag("minecraft:enchantment", tag, id)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 내구도

    /** isDamageableItem: max_damage·damage 가 있고 unbreakable 이 없다. */
    public static boolean isDamageable(ItemStack s) {
        return component(s, "minecraft:max_damage") != null && component(s, "minecraft:damage") != null
                && component(s, "minecraft:unbreakable") == null;
    }

    /** isDamaged: 부술 수 있는 아이템이고 피해를 입었다. */
    public static boolean isDamaged(ItemStack s) { return isDamageable(s) && damage(s) > 0; }

    /** isBroken: 부술 수 있는 아이템이고 내구도를 다 썼다. */
    public static boolean isBroken(ItemStack s) { return isDamageable(s) && damage(s) >= maxDamage(s); }

    /** nextDamageWillBreak: 한 번 더 닳으면 부서진다. */
    public static boolean nextDamageWillBreak(ItemStack s) { return isDamageable(s) && damage(s) >= maxDamage(s) - 1; }

    /** isStackable: 최대 개수가 1 보다 크고, 부술 수 있는 아이템이면 멀쩡할 때만. */
    public static boolean isStackable(ItemStack s) {
        return ItemStackCodecs.maxStackSize(s) > 1 && (!isDamageable(s) || !isDamaged(s));
    }

    /** isEnchanted: 마법 부여 목록(저장된 마법 부여 아님)이 비어 있지 않다. */
    public static boolean isEnchanted(ItemStack s) { return !EnchantTools.levels(s, ENCHANTMENTS).isEmpty(); }

    public static int maxDamage(ItemStack s) { return component(s, "minecraft:max_damage") instanceof Number n ? n.intValue() : 0; }

    public static int damage(ItemStack s) {
        return component(s, "minecraft:damage") instanceof Number n ? Math.clamp(n.intValue(), 0, maxDamage(s)) : 0;
    }

    /**
     * 바닐라 ItemStack.applyComponents(PatchedDataComponentMap.applyPatch): 항목마다 차례로 — 값이면 set(기본값과 같으면 패치에서 뺌),
     * 지움이면 remove(기본값이 있으면 지움 표시, 없으면 패치에서 뺌). 새 항목은 뒤에 붙고 있던 항목은 제자리에서 바뀐다.
     */
    public static ItemStack applyComponents(ItemStack s, ComponentPatch changes) {
        if (changes.isEmpty()) return s;
        String item = itemName(s);
        java.util.LinkedHashMap<String, Object> patch = new java.util.LinkedHashMap<>(s.patch().entries());
        for (var e : changes.entries().entrySet()) {
            Object def = ItemData.vanilla().defaultComponent(item, e.getKey());
            Object v = e.getValue();
            boolean drop = v == null ? def == null : DataComponents.require(e.getKey()).same(v, def);
            if (drop) patch.remove(e.getKey());
            else patch.put(e.getKey(), v);
        }
        return new ItemStack(s.itemId(), s.count(), ComponentPatch.ofNormalized(patch));
    }

    /** setDamage: 기본값(0)과 같으면 패치에서 뺀다. */
    public static ItemStack withDamage(ItemStack s, int damage) {
        int d = Math.clamp(damage, 0, maxDamage(s));
        java.util.LinkedHashMap<String, Object> patch = new java.util.LinkedHashMap<>(s.patch().entries());
        Object def = ItemData.vanilla().defaultComponent(itemName(s), "minecraft:damage");
        if (def instanceof Number n && n.intValue() == d) patch.remove("minecraft:damage");
        else patch.put("minecraft:damage", d);
        return new ItemStack(s.itemId(), s.count(), ComponentPatch.ofNormalized(patch));
    }

    /** 속성 수정자 하나(아이템의 attribute_modifiers 항목). display 는 설명 줄 모양({type: hidden·override, value?}, 기본이면 null). */
    public record AttributeEntry(String type, String id, double amount, String operation, String slot, Object display) {}

    /** ItemStack.forEachModifier 의 원본 목록(attribute_modifiers). */
    public static java.util.List<AttributeEntry> attributeEntries(ItemStack s) {
        if (s == null || s.isEmpty()) return java.util.List.of();
        java.util.List<AttributeEntry> out = new java.util.ArrayList<>();
        if (component(s, "minecraft:attribute_modifiers") instanceof java.util.List<?> list) {
            for (Object o : list) {
                if (!(o instanceof java.util.Map<?, ?> e) || !(e.get("amount") instanceof Number n)) continue;
                out.add(new AttributeEntry(String.valueOf(e.get("type")), e.get("id") == null ? "" : String.valueOf(e.get("id")), n.doubleValue(),
                        e.get("operation") == null ? "add_value" : String.valueOf(e.get("operation")), e.get("slot") == null ? "any" : String.valueOf(e.get("slot")), e.get("display")));
            }
        }
        return out;
    }

    /** slot 이 그 칸 그룹에 드는가(EquipmentSlotGroup.test): any 모두, hand = 주/보조 손, armor = 방어구 넷. */
    public static boolean slotGroupMatches(String group, String slot) {
        return switch (group) {
            case "any" -> true;
            case "hand" -> slot.equals("mainhand") || slot.equals("offhand");
            case "armor" -> slot.equals("feet") || slot.equals("legs") || slot.equals("chest") || slot.equals("head");
            default -> group.equals(slot);
        };
    }

    /** 그 칸에 들었을 때의 add_value 합 — type 은 "minecraft:armor" 같은 전체 이름. */
    public static float attributeBonus(ItemStack s, String type, String slot) {
        float sum = 0.0F;
        for (AttributeEntry e : attributeEntries(s)) {
            if (e.type().equals(type) && e.operation().equals("add_value") && slotGroupMatches(e.slot(), slot)) sum += (float) e.amount();
        }
        return sum;
    }

    /** 손에 든 아이템의 attack_damage 속성(add_value, 주 손)의 합. */
    public static float attackDamageBonus(ItemStack s) { return attributeBonus(s, "minecraft:attack_damage", "mainhand"); }
}
