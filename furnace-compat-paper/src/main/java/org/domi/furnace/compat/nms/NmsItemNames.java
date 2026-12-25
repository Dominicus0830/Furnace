package org.domi.furnace.compat.nms;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;

/**
 * 바닐라 {@code Item#getName(ItemStack)} 을 재정의한 아이템(1.21.3: PotionItem·TippedArrowItem·ShieldItem·CompassItem·PlayerHeadItem·AirItem)의 이름.
 * 스택의 컴포넌트를 SNBT 로 읽는다 — 컴포넌트 값 클래스는 전체 껍데기에만 있는 것이 있다.
 */
public final class NmsItemNames {

    private NmsItemNames() {}

    /** 스택에 따라 정해지는 이름(그런 아이템이 아니거나 그 컴포넌트가 없으면 null — item_name 을 쓴다). */
    public static Component special(Item item, ItemStack stack) {
        String base = item.getDescriptionId();
        return switch (item.furnaceKey()) {
            case "minecraft:compass" -> raw(stack, "minecraft:lodestone_tracker") == null ? null : Component.translatable("item.minecraft.lodestone_compass");
            case "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:tipped_arrow" -> {
                String contents = raw(stack, "minecraft:potion_contents");
                yield contents == null ? null : Component.translatable(base + ".effect." + potionName(contents));
            }
            case "minecraft:shield" -> {
                String color = raw(stack, "minecraft:base_color");
                yield color != null && Snbt.parse(color) instanceof String c ? Component.translatable(base + "." + c) : null;
            }
            case "minecraft:player_head" -> {
                String profile = raw(stack, "minecraft:profile");
                Object v = profile == null ? null : Snbt.parse(profile);
                String name = v instanceof String s ? s : v instanceof NbtCompound c && c.contains("name") ? c.getString("name") : null;
                yield name == null ? null : Component.translatable(base + ".named", name);
            }
            case "minecraft:air" -> item.getName();   // AirItem: 빈 스택은 컴포넌트가 없어도 종류의 이름
            default -> null;
        };
    }

    private static String raw(ItemStack stack, String id) { return stack.furnaceRaw(id); }

    /**
     * 바닐라 PotionContents.getName 의 이름: custom_name, 없으면 물약의 기본 이름, 물약도 없으면 empty. 물약의 기본 이름은 레지스트리 경로에서
     * long_·strong_ 을 뗀 것이다(Potions 등록 대조).
     */
    static String potionName(String contentsSnbt) {
        Object v = Snbt.parse(contentsSnbt);
        if (v instanceof NbtCompound c && c.contains("custom_name")) return c.getString("custom_name");
        Object id = v instanceof NbtCompound c ? (c.contains("potion") ? c.getString("potion") : null) : v;
        if (!(id instanceof String s) || s.isEmpty()) return "empty";
        String path = s.substring(s.indexOf(':') + 1);
        if (path.startsWith("long_")) return path.substring(5);
        if (path.startsWith("strong_")) return path.substring(7);
        return path;
    }
}
