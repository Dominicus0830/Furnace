// 바닐라 EnchantmentHelper 중 전리품이 쓰는 부분 — 레벨 읽기·인챈트 붙이기·인챈트 테이블식 선택(enchantItem).
package org.domi.furnace.server.loot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.world.gen.noise.NoiseRandom;

@VanillaPort("net.minecraft.world.item.enchantment.EnchantmentHelper")
public final class Enchantments {
    private Enchantments() {}

    public static final String ENCHANTMENTS = "Enchantments";
    public static final String STORED = "StoredEnchantments";

    /** 바닐라 getItemEnchantmentLevel — Enchantments 목록에서 처음 맞는 것. */
    static int itemLevel(String enchantment, LootStack s) {
        if (s == null || s.isEmpty() || s.tag() == null) return 0;
        NbtList list = s.tag().getList(ENCHANTMENTS, NbtIo.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound e = list.getCompound(i);
            ResourceId id = ResourceId.tryParse(e.getString("id"));
            if (id != null && id.toString().equals(enchantment)) return Mth.clamp(e.getInt("lvl"), 0, 255);
        }
        return 0;
    }

    /** 바닐라 getEnchantmentLevel(entity) — 인챈트의 칸에 든 장비 중 최대 레벨. */
    static int entityLevel(Enchantment e, LootEntity entity) {
        int lvl = 0;
        for (String slot : new String[]{"mainhand", "offhand", "feet", "legs", "chest", "head"}) {
            if (!e.matchingSlot(slot)) continue;
            LootStack s = entity.equipment(slot);
            if (s != null && !s.isEmpty()) lvl = Math.max(lvl, itemLevel(e.id(), s));
        }
        return lvl;
    }

    /** 바닐라 ItemStack.enchant: 목록 끝에 붙인다(합치지 않는다). */
    static void enchant(LootStack s, String enchantment, int level) {
        ItemTools.list(s.getOrCreateTag(), ENCHANTMENTS, NbtIo.TAG_COMPOUND).add(EnchantTools.entry(enchantment, (byte) level));
    }

    /** 바닐라 EnchantedBookItem.addEnchantment: 이미 있으면 더 높은 레벨일 때만 올리고, 없으면 끝에 붙인다. */
    static void addStored(LootStack s, String enchantment, int level) {
        NbtList list = ItemTools.list(s.getOrCreateTag(), STORED, NbtIo.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound e = list.getCompound(i);
            ResourceId id = ResourceId.tryParse(e.getString("id"));
            if (id != null && id.toString().equals(enchantment)) {
                if (Mth.clamp(e.getInt("lvl"), 0, 255) < level) e.putShort("lvl", (short) level);
                return;
            }
        }
        list.add(EnchantTools.entry(enchantment, level));
    }

    record Instance(Enchantment enchantment, int level) {}

    /** 마법 부여대용: 고른 인챈트와 레벨. */
    public record TableEnchant(String id, int level) {}

    /** 마법 부여대·책 선택(바닐라 selectEnchantment, 보물 인챈트 제외). */
    public static List<TableEnchant> selectForTable(NoiseRandom r, String item, int cost, LootRegistries regs) {
        List<TableEnchant> out = new ArrayList<>();
        for (Instance i : select(r, new LootStack(item, 1), cost, candidates(false, regs), regs)) out.add(new TableEnchant(i.enchantment().id(), i.level()));
        return out;
    }

    /** 바닐라 getAvailableEnchantmentResults 가 훑는 인챈트: 레지스트리 순서, 발견 가능, 보물은 treasure 일 때만. */
    static List<Enchantment> candidates(boolean treasure, LootRegistries regs) {
        List<Enchantment> out = new ArrayList<>();
        for (Enchantment e : Enchantment.VANILLA.values()) {   // 1.20.1 의 마법부여는 코드에 박힌 레지스트리라 데이터 팩과 무관하다
            if ((!e.treasure() || treasure) && e.discoverable() && !EnchantmentToggles.isDisabled(e.id())) out.add(e);
        }
        return out;
    }

    /** 바닐라 EnchantmentHelper.enchantItem(random, stack, level, treasure) — 책이면 고른 뒤 마법 부여된 책으로 바꾼다. */
    public static LootStack enchantItem(NoiseRandom r, LootStack stack, int levels, boolean treasure, LootRegistries regs) {
        List<Instance> picked = select(r, stack, levels, candidates(treasure, regs), regs);
        boolean book = stack.is("minecraft:book");
        if (book) stack = new LootStack("minecraft:enchanted_book", 1);
        for (Instance i : picked) {
            if (book) addStored(stack, i.enchantment.id(), i.level);
            else enchant(stack, i.enchantment.id(), i.level);
        }
        return stack;
    }

    /** 바닐라 selectEnchantment — 난수 호출 순서까지 같다. */
    static List<Instance> select(NoiseRandom r, LootStack stack, int cost, List<Enchantment> candidates, LootRegistries regs) {
        List<Instance> result = new ArrayList<>();
        int value = ItemData.vanilla().enchantmentValue(stack.item());
        if (value <= 0) return result;
        cost += 1 + r.nextInt(value / 4 + 1) + r.nextInt(value / 4 + 1);
        float f = (r.nextFloat() + r.nextFloat() - 1.0f) * 0.15f;
        cost = Mth.clamp(Math.round((float) cost + (float) cost * f), 1, Integer.MAX_VALUE);
        List<Instance> available = available(cost, stack, candidates, regs);
        if (!available.isEmpty()) {
            Instance first = weighted(r, available);
            if (first != null) result.add(first);
            while (r.nextInt(50) <= cost) {
                if (!result.isEmpty()) {
                    Instance last = result.get(result.size() - 1);
                    available.removeIf(i -> !Enchantment.areCompatible(last.enchantment, i.enchantment, regs));
                }
                if (available.isEmpty()) break;
                Instance next = weighted(r, available);
                if (next != null) result.add(next);
                cost /= 2;
            }
        }
        return result;
    }

    private static List<Instance> available(int cost, LootStack stack, List<Enchantment> candidates, LootRegistries regs) {
        List<Instance> list = new ArrayList<>();
        boolean book = stack.is("minecraft:book");
        for (Enchantment e : candidates) {
            if (!book && !e.isPrimaryItem(stack, regs)) continue;   // 분류(category)만 본다
            for (int lvl = e.maxLevel(); lvl >= 1; lvl--) {
                if (cost >= e.minCost(lvl) && cost <= e.maxCost(lvl)) {
                    list.add(new Instance(e, lvl));
                    break;
                }
            }
        }
        return list;
    }

    /** 바닐라 WeightedRandom.getRandomItem. */
    private static Instance weighted(NoiseRandom r, List<Instance> items) {
        long total = 0;
        for (Instance i : items) total += i.enchantment.weight();
        if (total > Integer.MAX_VALUE) throw new IllegalArgumentException("Sum of weights must be <= 2147483647");
        if (total == 0) return null;
        int n = r.nextInt((int) total);
        for (Instance i : items) {
            n -= i.enchantment.weight();
            if (n < 0) return i;
        }
        return null;
    }

    /** 집합(null 이면 모든 마법부여)의 정의 — 꺼진 마법부여는 뺀다(EnchantmentToggles). */
    static List<Enchantment> resolve(HolderSet set, LootRegistries regs) {
        if (set == null) return EnchantmentToggles.enabled(new ArrayList<>(regs.enchantments().values()));
        List<Enchantment> out = new ArrayList<>();
        for (String id : set.resolve(regs)) {
            Enchantment e = regs.enchantment(id);
            if (e != null && !EnchantmentToggles.isDisabled(id)) out.add(e);
        }
        return Collections.unmodifiableList(out);
    }
}
