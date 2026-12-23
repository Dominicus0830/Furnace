package org.domi.furnace.compat.nms;

import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** 바닐라 SmithingTemplateItem 생성자가 넣는 글·빈 칸 그림: 네더라이트 강화 형판이거나 갑옷 장식 형판(이름 {@code <무늬>_armor_trim_smithing_template}). */
public final class NmsSmithingTemplates {
    private NmsSmithingTemplates() {}

    private static final String TRIM_SUFFIX = "_armor_trim_smithing_template";

    private static String path(Item self) { return BuiltInRegistries.ITEM.getKey(self).getPath(); }

    private static boolean netherite(Item self) {
        String p = path(self);
        if (p.equals("netherite_upgrade_smithing_template")) return true;
        if (p.endsWith(TRIM_SUFFIX)) return false;
        throw new IllegalStateException("not a smithing template: " + p);
    }

    private static Component text(Item self, String netheriteKey, String trimKey, ChatFormatting style) {
        var c = Component.translatable("item.minecraft.smithing_template." + (netherite(self) ? "netherite_upgrade." + netheriteKey : "armor_trim." + trimKey));
        return style == null ? c : c.withStyle(style);
    }

    public static Component appliesTo(Item self) { return text(self, "applies_to", "applies_to", ChatFormatting.BLUE); }

    public static Component ingredients(Item self) { return text(self, "ingredients", "ingredients", ChatFormatting.BLUE); }

    public static Component upgradeDescription(Item self) {
        String key = netherite(self) ? "upgrade.minecraft.netherite_upgrade" : "trim_pattern.minecraft." + path(self).substring(0, path(self).length() - TRIM_SUFFIX.length());
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    public static Component baseSlotDescription(Item self) { return text(self, "base_slot_description", "base_slot_description", null); }

    public static Component additionsSlotDescription(Item self) { return text(self, "additions_slot_description", "additions_slot_description", null); }

    public static List<ResourceLocation> baseSlotIcons(Item self) {
        return netherite(self)
            ? icons("armor_slot_helmet", "slot_sword", "armor_slot_chestplate", "slot_pickaxe", "armor_slot_leggings", "slot_axe", "armor_slot_boots", "slot_hoe", "slot_shovel")
            : icons("armor_slot_helmet", "armor_slot_chestplate", "armor_slot_leggings", "armor_slot_boots");
    }

    public static List<ResourceLocation> additionalSlotIcons(Item self) {
        return netherite(self) ? icons("slot_ingot")
            : icons("slot_ingot", "slot_redstone_dust", "slot_lapis_lazuli", "slot_quartz", "slot_diamond", "slot_emerald", "slot_amethyst_shard");
    }

    private static List<ResourceLocation> icons(String... names) {
        return Arrays.stream(names).map(n -> ResourceLocation.withDefaultNamespace("item/empty_" + n)).toList();
    }
}
