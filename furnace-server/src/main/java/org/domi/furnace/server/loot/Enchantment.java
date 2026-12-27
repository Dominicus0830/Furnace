// 바닐라 1.20.1 인챈트(내장 레지스트리 — 데이터 팩으로 바뀌지 않는다). 목록 순서 = 레지스트리 순서. 플러그인이 넣은 것은 그 뒤에 붙는다(all).
package org.domi.furnace.server.loot;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import org.domi.furnace.api.internal.CustomEnchantment;
import org.domi.furnace.api.internal.CustomEnchantments;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.world.item.enchantment.Enchantment", "net.minecraft.world.item.enchantment.Enchantments",
        "net.minecraft.world.item.enchantment.EnchantmentCategory"})
public record Enchantment(String id, Rarity rarity, int maxLevel, Category category, List<String> slots,
                          boolean treasure, boolean curse, boolean tradeable, boolean discoverable,
                          IntUnaryOperator minCostByLevel, IntUnaryOperator maxCostByLevel, CustomEnchantment custom) {

    public enum Rarity {
        COMMON(10, 1), UNCOMMON(5, 2), RARE(2, 4), VERY_RARE(1, 8);

        final int weight, anvilCost;

        Rarity(int weight, int anvilCost) {
            this.weight = weight;
            this.anvilCost = anvilCost;
        }
    }

    /** 바닐라 EnchantmentCategory — 아이템 분류. */
    public enum Category {
        ARMOR, ARMOR_FEET, ARMOR_LEGS, ARMOR_CHEST, ARMOR_HEAD, WEAPON, DIGGER, FISHING_ROD, TRIDENT, BREAKABLE, BOW, WEARABLE, CROSSBOW, VANISHABLE;

        public boolean canEnchant(LootStack s) {
            String n = s.item();
            return switch (this) {
                case ARMOR -> isArmor(n);
                case ARMOR_FEET -> isArmor(n) && n.endsWith("_boots");
                case ARMOR_LEGS -> isArmor(n) && n.endsWith("_leggings");
                case ARMOR_CHEST -> isArmor(n) && n.endsWith("_chestplate");
                case ARMOR_HEAD -> isArmor(n) && n.endsWith("_helmet");
                case WEAPON -> n.endsWith("_sword");
                case DIGGER -> isDigger(n);
                case FISHING_ROD -> n.equals("minecraft:fishing_rod");
                case TRIDENT -> n.equals("minecraft:trident");
                case BREAKABLE -> s.isDamageable();
                case BOW -> n.equals("minecraft:bow");
                case WEARABLE -> isEquipable(n);
                case CROSSBOW -> n.equals("minecraft:crossbow");
                // Vanishable 인터페이스(Equipable 포함) 또는 내구도가 있는 아이템
                case VANISHABLE -> isEquipable(n) || WEAPON.canEnchant(s) || DIGGER.canEnchant(s) || BOW.canEnchant(s)
                        || CROSSBOW.canEnchant(s) || TRIDENT.canEnchant(s) || FISHING_ROD.canEnchant(s)
                        || n.equals("minecraft:compass") || s.isDamageable();
            };
        }

        /** 바닐라 ArmorItem 인가(거북 등딱지 투구 포함, 말 갑옷·겉날개 제외). */
        public static boolean isArmor(String n) {
            return n.endsWith("_helmet") || n.endsWith("_chestplate") || n.endsWith("_leggings") || n.endsWith("_boots");
        }

        private static boolean isDigger(String n) {
            return n.endsWith("_pickaxe") || n.endsWith("_axe") || n.endsWith("_shovel") || n.endsWith("_hoe");
        }

        /** 바닐라 Equipable: 갑옷·겉날개·방패·머리(해골류)·조각한 호박. */
        private static boolean isEquipable(String n) {
            return isArmor(n) || n.equals("minecraft:elytra") || n.equals("minecraft:shield") || n.equals("minecraft:carved_pumpkin")
                    || n.endsWith("_skull") || n.endsWith("_head") && !n.equals("minecraft:piston_head");
        }
    }

    /** 바닐라 것은 모두 1. */
    public int minLevel() { return custom == null ? 1 : custom.minLevel(); }

    public int weight() { return rarity.weight; }

    /** 모루 비용(바닐라 AnvilMenu 의 희귀도별 값). */
    public int anvilCost() { return rarity.anvilCost; }

    public int minCost(int level) { return minCostByLevel.applyAsInt(level); }

    public int maxCost(int level) { return maxCostByLevel.applyAsInt(level); }

    /** 바닐라 Enchantment.canEnchant(stack) — 하위 클래스의 덧붙임 포함(모루·enchant_randomly 가 쓴다). */
    public boolean isSupportedItem(LootStack s, LootRegistries regs) {
        if (custom != null) return custom.canEnchant(s.item());
        return switch (id) {
            case "minecraft:binding_curse" -> !s.is("minecraft:shield") && category.canEnchant(s);
            case "minecraft:sharpness", "minecraft:smite", "minecraft:bane_of_arthropods" -> s.item().endsWith("_axe") || category.canEnchant(s);
            case "minecraft:efficiency" -> s.is("minecraft:shears") || category.canEnchant(s);
            case "minecraft:unbreaking" -> s.isDamageable() || category.canEnchant(s);
            case "minecraft:thorns" -> Category.ARMOR.canEnchant(s) || category.canEnchant(s);
            default -> category.canEnchant(s);
        };
    }

    public boolean supports(String item, LootRegistries regs) { return isSupportedItem(new LootStack(item, 1), regs); }

    /** 마법 부여대 선택의 기준 — 하위 클래스 덧붙임 없이 분류만 본다. */
    public boolean isPrimaryItem(LootStack s, LootRegistries regs) { return custom == null ? category.canEnchant(s) : custom.isPrimaryItem(s.item()); }

    /** 바닐라 Enchantment.isCompatibleWith(양쪽 checkCompatibility). */
    public static boolean areCompatible(Enchantment a, Enchantment b, LootRegistries regs) {
        if (a.id.equals(b.id)) return false;
        if (a.custom != null) return a.custom.compatibleWith(b.id);
        if (b.custom != null) return b.custom.compatibleWith(a.id);
        return compatible(a.id, b.id) && compatible(b.id, a.id);
    }

    private static boolean isDamage(String id) {
        return id.equals("minecraft:sharpness") || id.equals("minecraft:smite") || id.equals("minecraft:bane_of_arthropods");
    }

    private static boolean isProtection(String id) { return id.endsWith("protection"); }

    private static boolean compatible(String self, String other) {
        return switch (self) {
            case "minecraft:protection", "minecraft:fire_protection", "minecraft:blast_protection", "minecraft:projectile_protection" ->
                    !isProtection(other);   // 낙하 보호(feather_falling)만 함께 붙는다
            case "minecraft:feather_falling" -> !self.equals(other);
            case "minecraft:sharpness", "minecraft:smite", "minecraft:bane_of_arthropods" -> !isDamage(other);
            case "minecraft:infinity" -> !other.equals("minecraft:mending");
            case "minecraft:piercing" -> !other.equals("minecraft:multishot");
            case "minecraft:multishot" -> !other.equals("minecraft:piercing");
            case "minecraft:frost_walker" -> !other.equals("minecraft:depth_strider");
            case "minecraft:depth_strider" -> !other.equals("minecraft:frost_walker");
            case "minecraft:looting", "minecraft:fortune", "minecraft:luck_of_the_sea" -> !other.equals("minecraft:silk_touch");
            case "minecraft:silk_touch" -> !other.equals("minecraft:fortune");
            case "minecraft:riptide" -> !other.equals("minecraft:loyalty") && !other.equals("minecraft:channeling");
            default -> true;
        };
    }

    /** 바닐라 Enchantment.getSlotItems 의 칸. */
    public boolean matchingSlot(String slot) {
        for (String g : slots) {
            boolean m = switch (g) {
                case "any" -> true;
                case "armor" -> slot.equals("feet") || slot.equals("legs") || slot.equals("chest") || slot.equals("head");
                default -> g.equals(slot);
            };
            if (m) return true;
        }
        return false;
    }

    /** 플러그인 목록에서 만든 사본(목록이 바뀔 때만 다시 만든다). */
    private record Merged(List<CustomEnchantment> from, Map<String, Enchantment> all) {}

    private static volatile Merged merged;

    /**
     * 지금의 마법 부여 전부(레지스트리 순서). 플러그인이 넣은 것이 없으면 {@link #VANILLA} 그대로라 뽑기 순서·난수가 바닐라와 같다.
     */
    public static Map<String, Enchantment> all() {
        List<CustomEnchantment> custom = CustomEnchantments.all();
        if (custom.isEmpty()) return VANILLA;
        Merged m = merged;
        if (m == null || m.from() != custom) {
            Map<String, Enchantment> all = new LinkedHashMap<>(VANILLA);
            for (CustomEnchantment c : custom) {
                Rarity[] rarities = Rarity.values();
                all.putIfAbsent(c.id(), new Enchantment(c.id(), rarities[Math.max(0, Math.min(c.rarity(), rarities.length - 1))], c.maxLevel(),
                        null, List.of(), c.treasure(), c.curse(), c.tradeable(), c.discoverable(), c::minCost, c::maxCost, c));
            }
            merged = m = new Merged(custom, Collections.unmodifiableMap(all));
        }
        return m.all();
    }

    /** 그 id 의 마법 부여. 없으면 null. */
    public static Enchantment byId(String id) { return all().get(id); }

    /** 레지스트리 번호(클라이언트에 보내는 값): 바닐라 뒤로 등록 순서. 없으면 -1. */
    public static int numericId(String id) {
        int i = 0;
        for (String k : all().keySet()) {
            if (k.equals(id)) return i;
            i++;
        }
        return -1;
    }

    /** 레지스트리 순서의 바닐라 인챈트. */
    public static final Map<String, Enchantment> VANILLA;

    static {
        Map<String, Enchantment> m = new LinkedHashMap<>();
        List<String> armor = List.of("armor"), feet = List.of("feet"), legs = List.of("legs"), hand = List.of("mainhand"), any = List.of("any");
        // 보호류: 최소 = 기본 + (레벨-1)×증가, 최대 = 최소 + 증가
        protection(m, "protection", Rarity.COMMON, Category.ARMOR, armor, 1, 11);
        protection(m, "fire_protection", Rarity.UNCOMMON, Category.ARMOR, armor, 10, 8);
        protection(m, "feather_falling", Rarity.UNCOMMON, Category.ARMOR_FEET, armor, 5, 6);
        protection(m, "blast_protection", Rarity.RARE, Category.ARMOR, armor, 5, 8);
        protection(m, "projectile_protection", Rarity.UNCOMMON, Category.ARMOR, armor, 3, 6);
        add(m, "respiration", Rarity.RARE, 3, Category.ARMOR_HEAD, armor, l -> 10 * l, l -> 10 * l + 30);
        add(m, "aqua_affinity", Rarity.RARE, 1, Category.ARMOR_HEAD, armor, l -> 1, l -> 41);
        add(m, "thorns", Rarity.VERY_RARE, 3, Category.ARMOR_CHEST, armor, l -> 10 + 20 * (l - 1), l -> base(l) + 50);
        add(m, "depth_strider", Rarity.RARE, 3, Category.ARMOR_FEET, armor, l -> l * 10, l -> l * 10 + 15);
        treasure(m, "frost_walker", Rarity.RARE, 2, Category.ARMOR_FEET, feet, false, true, l -> l * 10, l -> l * 10 + 15);
        treasure(m, "binding_curse", Rarity.VERY_RARE, 1, Category.WEARABLE, armor, true, true, l -> 25, l -> 50);
        treasure(m, "soul_speed", Rarity.VERY_RARE, 3, Category.ARMOR_FEET, feet, false, false, l -> l * 10, l -> l * 10 + 15);
        treasure(m, "swift_sneak", Rarity.VERY_RARE, 3, Category.ARMOR_LEGS, legs, false, false, l -> l * 25, l -> l * 25 + 50);
        add(m, "sharpness", Rarity.COMMON, 5, Category.WEAPON, hand, l -> 1 + (l - 1) * 11, l -> 1 + (l - 1) * 11 + 20);
        add(m, "smite", Rarity.UNCOMMON, 5, Category.WEAPON, hand, l -> 5 + (l - 1) * 8, l -> 5 + (l - 1) * 8 + 20);
        add(m, "bane_of_arthropods", Rarity.UNCOMMON, 5, Category.WEAPON, hand, l -> 5 + (l - 1) * 8, l -> 5 + (l - 1) * 8 + 20);
        add(m, "knockback", Rarity.UNCOMMON, 2, Category.WEAPON, hand, l -> 5 + 20 * (l - 1), l -> base(l) + 50);
        add(m, "fire_aspect", Rarity.RARE, 2, Category.WEAPON, hand, l -> 10 + 20 * (l - 1), l -> base(l) + 50);
        add(m, "looting", Rarity.RARE, 3, Category.WEAPON, hand, l -> 15 + (l - 1) * 9, l -> base(l) + 50);
        add(m, "sweeping", Rarity.RARE, 3, Category.WEAPON, hand, l -> 5 + (l - 1) * 9, l -> 5 + (l - 1) * 9 + 15);
        add(m, "efficiency", Rarity.COMMON, 5, Category.DIGGER, hand, l -> 1 + 10 * (l - 1), l -> base(l) + 50);
        add(m, "silk_touch", Rarity.VERY_RARE, 1, Category.DIGGER, hand, l -> 15, l -> base(l) + 50);
        add(m, "unbreaking", Rarity.UNCOMMON, 3, Category.BREAKABLE, hand, l -> 5 + (l - 1) * 8, l -> base(l) + 50);
        add(m, "fortune", Rarity.RARE, 3, Category.DIGGER, hand, l -> 15 + (l - 1) * 9, l -> base(l) + 50);
        add(m, "power", Rarity.COMMON, 5, Category.BOW, hand, l -> 1 + (l - 1) * 10, l -> 1 + (l - 1) * 10 + 15);
        add(m, "punch", Rarity.RARE, 2, Category.BOW, hand, l -> 12 + (l - 1) * 20, l -> 12 + (l - 1) * 20 + 25);
        add(m, "flame", Rarity.RARE, 1, Category.BOW, hand, l -> 20, l -> 50);
        add(m, "infinity", Rarity.VERY_RARE, 1, Category.BOW, hand, l -> 20, l -> 50);
        add(m, "luck_of_the_sea", Rarity.RARE, 3, Category.FISHING_ROD, hand, l -> 15 + (l - 1) * 9, l -> base(l) + 50);
        add(m, "lure", Rarity.RARE, 3, Category.FISHING_ROD, hand, l -> 15 + (l - 1) * 9, l -> base(l) + 50);
        add(m, "loyalty", Rarity.UNCOMMON, 3, Category.TRIDENT, hand, l -> 5 + l * 7, l -> 50);
        add(m, "impaling", Rarity.RARE, 5, Category.TRIDENT, hand, l -> 1 + (l - 1) * 8, l -> 1 + (l - 1) * 8 + 20);
        add(m, "riptide", Rarity.RARE, 3, Category.TRIDENT, hand, l -> 10 + l * 7, l -> 50);
        add(m, "channeling", Rarity.VERY_RARE, 1, Category.TRIDENT, hand, l -> 25, l -> 50);
        add(m, "multishot", Rarity.RARE, 1, Category.CROSSBOW, hand, l -> 20, l -> 50);
        add(m, "quick_charge", Rarity.UNCOMMON, 3, Category.CROSSBOW, hand, l -> 12 + (l - 1) * 20, l -> 50);
        add(m, "piercing", Rarity.COMMON, 4, Category.CROSSBOW, hand, l -> 1 + (l - 1) * 10, l -> 50);
        treasure(m, "mending", Rarity.RARE, 1, Category.BREAKABLE, any, false, true, l -> l * 25, l -> l * 25 + 50);
        treasure(m, "vanishing_curse", Rarity.VERY_RARE, 1, Category.VANISHABLE, any, true, true, l -> 25, l -> 50);
        VANILLA = Collections.unmodifiableMap(m);
    }

    /** 바닐라 Enchantment.getMinCost 기본값(super.getMinCost 를 부르는 인챈트의 최대 비용 기준). */
    private static int base(int level) { return 1 + level * 10; }

    private static void add(Map<String, Enchantment> m, String name, Rarity r, int max, Category c, List<String> slots,
                            IntUnaryOperator min, IntUnaryOperator maxCost) {
        m.put("minecraft:" + name, new Enchantment("minecraft:" + name, r, max, c, slots, false, false, true, true, min, maxCost, null));
    }

    private static void treasure(Map<String, Enchantment> m, String name, Rarity r, int max, Category c, List<String> slots,
                                 boolean curse, boolean tradeable, IntUnaryOperator min, IntUnaryOperator maxCost) {
        // 영혼 속도·신속한 잠행은 거래 불가이자 발견 불가
        m.put("minecraft:" + name, new Enchantment("minecraft:" + name, r, max, c, slots, true, curse, tradeable, tradeable, min, maxCost, null));
    }

    private static void protection(Map<String, Enchantment> m, String name, Rarity r, Category c, List<String> slots, int min, int per) {
        add(m, name, r, 4, c, slots, l -> min + (l - 1) * per, l -> min + (l - 1) * per + per);
    }
}
