// 바닐라 1.20.1 EnchantmentHelper 중 인챈트 목록 읽기·쓰기({id, lvl}[]), 저주 판정, EnchantedBookItem.addEnchantment.
package org.domi.furnace.server.item;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort({"net.minecraft.world.item.enchantment.EnchantmentHelper", "net.minecraft.world.item.EnchantedBookItem", "net.minecraft.world.item.ItemStack"})
public final class EnchantTools {
    private EnchantTools() { }

    /** 태그 키: 걸린 인챈트, 인챈트 책에 담긴 인챈트. */
    public static final String ENCHANTMENTS = "Enchantments", STORED = "StoredEnchantments";

    public static boolean isBook(ItemStack s) { return "minecraft:enchanted_book".equals(ItemTools.itemName(s)); }

    /** getEnchantments(stack) 이 읽는 키: 인챈트 책은 담긴 목록. */
    public static String keyFor(ItemStack s) { return isBook(s) ? STORED : ENCHANTMENTS; }

    /** deserializeEnchantments: 아는 인챈트만, 같은 인챈트가 또 나오면 자리는 처음 것·레벨은 나중 것. */
    public static Map<String, Integer> levels(ItemStack s, String key) {
        if (s == null || s.isEmpty()) return new LinkedHashMap<>();
        return levels(key.equals(ENCHANTMENTS) ? s.tag().enchantments() : s.tag().storedEnchantments());
    }

    /** 고칠 수 있는 태그(null 이면 빈 목록)에서. */
    public static Map<String, Integer> levels(NbtCompound tag, String key) {
        return tag == null ? new LinkedHashMap<>() : levels(ItemTag.Enchants.of(tag, key));
    }

    private static Map<String, Integer> levels(ItemTag.Enchants e) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < e.size(); i++) if (e.ids()[i] != null && known(e.ids()[i])) out.put(e.ids()[i], e.levels()[i]);
        return out;
    }

    private static boolean known(String enchantment) { return !ItemContext.installed() || ItemContext.id("minecraft:enchantment", enchantment) != null; }

    /** getEnchantments(stack). */
    public static Map<String, Integer> forCrafting(ItemStack s) { return levels(s, keyFor(s)); }

    /** 걸린 인챈트나 담긴 인챈트가 있는가. */
    public static boolean hasAny(ItemStack s) { return !levels(s, ENCHANTMENTS).isEmpty() || !levels(s, STORED).isEmpty(); }

    /** 바닐라 DigDurabilityEnchantment.shouldIgnoreDurabilityDrop 을 amount 번 굴려 내구도를 아낀 횟수. 갑옷은 먼저 60% 로 아끼지 못한다. */
    public static int unbreakingSaves(ItemStack stack, int amount, org.domi.furnace.server.block.RandomSource random) {
        int level = ItemTools.enchantmentLevel(stack, "minecraft:unbreaking");
        if (level <= 0) return 0;
        boolean armor = org.domi.furnace.server.loot.Enchantment.Category.isArmor(ItemTools.itemName(stack));
        int saved = 0;
        for (int i = 0; i < amount; i++) {
            if (armor && random.nextFloat() < 0.6F) continue;
            if (random.nextInt(level + 1) > 0) saved++;
        }
        return saved;
    }

    /** ItemStack.isEnchantable: 이미 인챈트가 있으면(모르는 것이라도) 안 되고, 책은 1개, 그 밖은 쌓이지 않는 내구도 아이템. 안 부서지는 것도 된다. */
    public static boolean isEnchantable(ItemStack s) {
        if (s.isEmpty() || ItemTools.isEnchanted(s)) return false;
        if ("minecraft:book".equals(ItemTools.itemName(s))) return s.count() == 1;
        return ItemStackCodecs.maxStackSize(s) == 1 && ItemTools.maxDamage(s) > 0;
    }

    public static boolean isCurse(String enchantment) { return enchantment.equals("minecraft:binding_curse") || enchantment.equals("minecraft:vanishing_curse"); }

    /** Enchantment.getMaxLevel 이 1 인 인챈트. */
    private static final java.util.Set<String> SINGLE_LEVEL = java.util.Set.of("minecraft:aqua_affinity", "minecraft:silk_touch", "minecraft:flame",
            "minecraft:infinity", "minecraft:channeling", "minecraft:multishot", "minecraft:mending", "minecraft:binding_curse", "minecraft:vanishing_curse");

    /** Enchantment.getFullname(level): 저주는 빨강, 그 밖은 회색. 레벨이 하나뿐인 인챈트의 1 레벨은 숫자를 붙이지 않는다. */
    public static org.domi.furnace.api.text.Text fullName(String enchantment, int level) {
        var t = org.domi.furnace.api.text.Text.translatable("enchantment." + enchantment.replace(':', '.').replace('/', '.'))
                .color(isCurse(enchantment) ? org.domi.furnace.api.text.NamedTextColor.RED : org.domi.furnace.api.text.NamedTextColor.GRAY);
        if (level == 1 && SINGLE_LEVEL.contains(enchantment)) return t;
        return t.append(org.domi.furnace.api.text.Text.space()).append(org.domi.furnace.api.text.Text.translatable("enchantment.level." + level));
    }

    /** storeEnchantment: {id, lvl(short)}. */
    public static NbtCompound entry(String enchantment, int level) {
        NbtCompound e = new NbtCompound();
        e.putString("id", enchantment);
        e.putShort("lvl", (short) level);
        return e;
    }

    public static NbtList list(Map<String, Integer> levels) {
        NbtList l = new NbtList(NbtIo.TAG_COMPOUND);
        for (var e : levels.entrySet()) l.add(entry(e.getKey(), e.getValue()));
        return l;
    }

    /** EnchantmentHelper.setEnchantments: 걸린 목록을 통째로 바꾼다(비면 지운다). 인챈트 책은 담긴 목록에 하나씩 더한다 — 있던 것을 지우지 못한다. */
    public static ItemStack set(ItemStack s, Map<String, Integer> levels) {
        if (levels.isEmpty()) return s.withoutTagKey(ENCHANTMENTS);
        if (!isBook(s)) return s.edit(t -> t.putList(ENCHANTMENTS, list(levels)));
        for (var e : levels.entrySet()) s = addToBook(s, e.getKey(), e.getValue());
        return s;
    }

    /** 인챈트를 읽어 고친 뒤 다시 쓴 스택. */
    public static ItemStack update(ItemStack s, Consumer<Map<String, Integer>> edit) {
        Map<String, Integer> levels = forCrafting(s);
        edit.accept(levels);
        return set(s, levels);
    }

    /** ItemStack.enchant(enchantment, level): 목록 끝에 붙인다(Paper 는 붙인 뒤 id 순으로 둔다). */
    public static ItemStack enchant(ItemStack s, String enchantment, int level) {
        return s.edit(t -> {
            if (t.tags().get(ENCHANTMENTS) instanceof NbtList l && l.size() > 0 && l.elementType() != NbtIo.TAG_COMPOUND) return;   // 다른 종류의 목록이면 더한 것이 버려진다
            ItemTools.list(t, ENCHANTMENTS, NbtIo.TAG_COMPOUND).add(entry(enchantment, (byte) level));
            ItemTag.sortEnchantments(t);
        });
    }

    /** EnchantedBookItem.addEnchantment: 이미 있으면 더 높은 레벨일 때만 올리고, 없으면 끝에 붙인다. */
    public static ItemStack addToBook(ItemStack book, String enchantment, int level) {
        return book.edit(t -> {
            NbtList l = ItemTools.list(t, STORED, NbtIo.TAG_COMPOUND);
            boolean found = false;
            for (int i = 0; i < l.size() && !found; i++) {
                NbtCompound e = l.getCompound(i);
                var id = org.domi.furnace.server.data.ResourceId.tryParse(e.getString("id"));
                if (id == null || !id.toString().equals(enchantment)) continue;
                if (Math.clamp(e.getInt("lvl"), 0, 255) < level) e.putShort("lvl", (short) level);
                found = true;
            }
            if (!found) l.add(entry(enchantment, level));
        });
    }

    /** EnchantedBookItem.createForEnchantment. */
    public static ItemStack book(String enchantment, int level) {
        return addToBook(new ItemStack(ItemContext.id("minecraft:item", "minecraft:enchanted_book"), 1), enchantment, level);
    }

    /**
     * 데이터 팩의 enchantment_provider 를 찾아 걸고, 없으면(1.20.1 데이터 팩에는 이 폴더가 없다) 그대로 돌려준다. 난수는 넘긴 random 만 쓴다.
     */
    public static ItemStack enchantFromProvider(ItemStack s, org.domi.furnace.server.loot.LootData data, String providerId, float special,
                                                org.domi.furnace.server.block.RandomSource r) {
        if (data == null) return s;
        org.domi.furnace.server.loot.EnchantmentProvider p = data.enchantmentProvider(providerId);
        if (p == null) return s;
        var lootStack = new org.domi.furnace.server.loot.LootStack(ItemTools.itemName(s), s.count());
        var random = new org.domi.furnace.server.loot.LegacyNoiseRandom(r);
        return update(s, levels -> p.enchant(lootStack, levels, random, special, data.registries()));
    }
}
