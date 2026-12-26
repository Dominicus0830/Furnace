// 아이템 스택에서 자주 묻는 값: 도구 판정, 내구도, 인챈트 레벨, 속성 수정자(바닐라 1.20.1 ItemStack·EnchantmentHelper 일부).
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort({
        "net.minecraft.world.item.ItemStack",
        "net.minecraft.world.item.enchantment.EnchantmentHelper",
        "net.minecraft.world.entity.ai.attributes.AttributeModifier"})
public final class ItemTools {
    private ItemTools() {}

    /** 아이템 이름(minecraft:…). 빈 스택이면 minecraft:air. */
    public static String itemName(ItemStack s) {
        if (s == null || s.isEmpty()) return "minecraft:air";
        String n = ItemContext.name("minecraft:item", s.itemId());
        return n == null ? "minecraft:air" : n;
    }

    // ------------------------------------------------------------------ 도구

    /** 그 스택의 도구 규칙(채굴 속도·드롭 판정을 재정의한 아이템이 아니면 null). */
    public static ItemProps.Tool tool(ItemStack s) { return ItemProps.of(s).tool(); }

    /** ItemStack.getDestroySpeed(state). */
    public static float destroySpeed(ItemStack s, int state) {
        ItemProps.Tool t = tool(s);
        return t == null ? 1.0F : t.destroySpeed(state);
    }

    /** ItemStack.isCorrectToolForDrops(state). */
    public static boolean isCorrectToolForDrops(ItemStack s, int state) {
        ItemProps.Tool t = tool(s);
        return t != null && t.isCorrectForDrops(state);
    }

    // ------------------------------------------------------------------ 인챈트

    /** EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack): "Enchantments" 목록만 본다. */
    public static int enchantmentLevel(ItemStack s, String enchantment) {
        return s == null || s.isEmpty() ? 0 : s.tag().enchantments().level(enchantment);
    }

    /** 같은 인챈트가 여러 번 적혀 있으면 모두 더한 레벨(EnchantmentHelper.runIterationOnItem 으로 줄마다 더하는 계산용). */
    public static int enchantmentLevelSum(ItemStack s, String enchantment) {
        return s == null || s.isEmpty() ? 0 : s.tag().enchantments().levelSum(enchantment);
    }

    /** EnchantmentHelper.getItemEnchantmentLevel > 0 인가. */
    public static boolean hasEnchantment(ItemStack s, String enchantment) { return enchantmentLevel(s, enchantment) > 0; }

    /** isEnchanted: "Enchantments" 목록이 비어 있지 않다(모르는 인챈트여도). */
    public static boolean isEnchanted(ItemStack s) { return s != null && s.tag().enchantments().size() > 0; }

    // ------------------------------------------------------------------ 내구도

    /** isDamageableItem: 내구도가 있는 종류이고 Unbreakable 이 아니다. */
    public static boolean isDamageable(ItemStack s) { return maxDamage(s) > 0 && !s.tag().unbreakable(); }

    /** isDamaged: 부술 수 있는 아이템이고 피해를 입었다. */
    public static boolean isDamaged(ItemStack s) { return isDamageable(s) && damage(s) > 0; }

    /** isStackable: 최대 개수가 1 보다 크고, 부술 수 있는 아이템이면 멀쩡할 때만. */
    public static boolean isStackable(ItemStack s) { return ItemStackCodecs.maxStackSize(s) > 1 && !isDamaged(s); }

    public static int maxDamage(ItemStack s) { return ItemProps.of(s).maxDamage(); }

    /** getDamageValue: 태그에 적힌 그대로(최대 내구도로 자르지 않는다). */
    public static int damage(ItemStack s) { return s == null || s.isEmpty() ? 0 : s.tag().damage(); }

    /** setDamageValue: 0 이상으로. */
    public static ItemStack withDamage(ItemStack s, int damage) { return s.edit(t -> t.putInt("Damage", Math.max(0, damage))); }

    // ------------------------------------------------------------------ 이름·표시

    /** 붙인 이름의 JSON(display.Name), 없으면 null. 빈 글자도 이름이다(바닐라 hasCustomHoverName). */
    public static String customName(ItemStack s) {
        NbtCompound d = s == null || s.isEmpty() ? null : s.tag().element("display");
        return d != null && d.tags().get("Name") instanceof String n ? n : null;
    }

    public static boolean hasCustomName(ItemStack s) { return customName(s) != null; }

    /** setHoverName / resetHoverName(json 이 null). 지운 뒤 display 가 비면 display 를, 태그가 비면 태그를 없앤다. */
    public static ItemStack withCustomName(ItemStack s, String json) {
        if (json != null) return s.edit(t -> element(t, "display").putString("Name", json));
        if (!s.tag().present()) return s;
        NbtCompound t = s.tag().copy();
        if (t.tags().get("display") instanceof NbtCompound display) {
            display.remove("Name");
            if (display.isEmpty()) t.remove("display");
        }
        return new ItemStack(s.itemId(), s.count(), t.isEmpty() ? ItemTag.NONE : ItemTag.of(t));
    }

    /** 바닐라 getOrCreateTagElement 를 고칠 수 있는 태그에: compound 가 아니면 새로 만들어 넣는다. */
    public static NbtCompound element(NbtCompound tag, String key) {
        if (tag.tags().get(key) instanceof NbtCompound c) return c;
        NbtCompound c = new NbtCompound();
        tag.putCompound(key, c);
        return c;
    }

    /** 바닐라 getList(key, type) 에 덧붙일 목록: 그 종류로 든 목록이면 그것, 아니면 새 목록을 넣어 돌려준다. */
    public static NbtList list(NbtCompound tag, String key, byte type) {
        if (tag.tags().get(key) instanceof NbtList l && l.size() > 0 && l.elementType() == type) return l;
        NbtList l = new NbtList(type);
        tag.putList(key, l);
        return l;
    }

    /** 바닐라 BlockItem.getBlockEntityData: BlockEntityTag(없으면 null). */
    public static NbtCompound blockEntityTag(ItemStack s) { return s == null || s.isEmpty() ? null : s.tag().element("BlockEntityTag"); }

    /** BlockItem.setBlockEntityData: 비었으면 BlockEntityTag 를 지우고, 아니면 id 를 넣어 싣는다. */
    public static ItemStack withBlockEntityTag(ItemStack s, String blockEntityType, NbtCompound data) {
        if (data.tags().isEmpty()) return s.withoutTagKey("BlockEntityTag");
        data.putString("id", blockEntityType);
        return s.edit(t -> t.putCompound("BlockEntityTag", data));
    }

    /** getBaseRepairCost. */
    public static int repairCost(ItemStack s) { return s.tag().contains("RepairCost", 3) ? s.tag().getInt("RepairCost") : 0; }

    /** setRepairCost. */
    public static ItemStack withRepairCost(ItemStack s, int cost) { return s.edit(t -> t.putInt("RepairCost", cost)); }

    /** Item.isFireResistant(네더라이트 아이템·고대 잔해): 불에 타지 않는다. */
    public static boolean isFireResistant(ItemStack s) { return ItemProps.of(s).fireResistant(); }

    // ------------------------------------------------------------------ 속성 수정자

    /** 속성 수정자 하나. type 은 속성 이름, operation 은 0 더하기·1 기본 곱·2 총 곱, slot 이 null 이면 모든 칸. */
    public record AttributeEntry(String type, UUID id, String name, double amount, int operation, String slot) {}

    /** getAttributeModifiers 의 원본 목록: 태그에 AttributeModifiers 목록이 있으면 그것만(비어 있어도), 없으면 아이템 기본값. */
    public static List<AttributeEntry> attributeEntries(ItemStack s) {
        if (s == null || s.isEmpty()) return List.of();
        if (!s.tag().contains("AttributeModifiers", NbtIo.TAG_LIST)) return ItemProps.of(s).attributes();
        return attributeEntries(s.tag().getList("AttributeModifiers", NbtIo.TAG_COMPOUND));
    }

    static List<AttributeEntry> attributeEntries(NbtList list) {
        List<AttributeEntry> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            NbtCompound e = list.getCompound(i);
            ResourceId type = ResourceId.tryParse(e.getString("AttributeName"));
            if (type == null || ItemContext.id("minecraft:attribute", type.toString()) == null) continue;
            if (!(e.tags().get("UUID") instanceof int[] u) || u.length != 4) continue;
            UUID id = new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
            if (id.getLeastSignificantBits() == 0L || id.getMostSignificantBits() == 0L) continue;
            int op = e.getInt("Operation");
            if (op < 0 || op > 2) continue;
            String slot = e.contains("Slot", NbtIo.TAG_STRING) ? e.getString("Slot") : null;
            out.add(new AttributeEntry(type.toString(), id, e.getString("Name"), e.getDouble("Amount"), op, slot));
        }
        return out;
    }

    /** 수정자가 그 칸에서 듣는가: 칸을 적지 않았으면 모든 칸. */
    public static boolean slotMatches(AttributeEntry e, String slot) { return e.slot() == null || e.slot().equals(slot); }

    /** getAttributeModifiers(slot): 그 칸에서 듣는 수정자. 속성과 UUID 가 같은 것은 먼저 나온 하나만. */
    public static List<AttributeEntry> attributeEntries(ItemStack s, String slot) {
        List<AttributeEntry> all = attributeEntries(s);
        if (all.isEmpty()) return all;
        List<AttributeEntry> out = new ArrayList<>(all.size());
        next:
        for (AttributeEntry e : all) {
            if (!slotMatches(e, slot)) continue;
            for (AttributeEntry o : out) if (o.type().equals(e.type()) && o.id().equals(e.id())) continue next;
            out.add(e);
        }
        return out;
    }

    /** 그 칸에 들었을 때의 더하기 합 — type 은 "minecraft:generic.armor" 같은 전체 이름. */
    public static float attributeBonus(ItemStack s, String type, String slot) {
        float sum = 0.0F;
        for (AttributeEntry e : attributeEntries(s, slot)) if (e.type().equals(type) && e.operation() == 0) sum += (float) e.amount();
        return sum;
    }

    /** 손에 든 아이템의 attack_damage 속성(더하기, 주 손)의 합. */
    public static float attackDamageBonus(ItemStack s) { return attributeBonus(s, "minecraft:generic.attack_damage", "mainhand"); }
}
