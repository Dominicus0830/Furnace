package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.LegacyMaterials;
import org.domi.furnace.compat.paper.MetaKind;

/** Paper CraftItemFactory 의 자리 — 재료를 보고 종류별 메타({@link MetaKind})를 골라 주고, 메타끼리 비교·변환한다. */
public final class CraftItemFactory implements ItemFactory {

    /** 기본 가죽 색(Paper 와 같은 자리·접근). */
    static final Color DEFAULT_LEATHER_COLOR = Color.fromRGB(0xA06540);

    private static final CraftItemFactory INSTANCE = new CraftItemFactory();

    private CraftItemFactory() {}

    public static CraftItemFactory instance() { return INSTANCE; }

    @Override
    public ItemMeta getItemMeta(Material material) {
        Preconditions.checkArgument(material != null, "Material cannot be null");
        return metaFor(material, null);
    }

    /** meta 가 null 이면 새 빈 메타, 아니면 그 재료 종류로 옮긴 메타(이미 그 종류면 그대로). 공기는 null. */
    private static CraftMetaItem metaFor(Material material, CraftMetaItem meta) {
        material = LegacyMaterials.fromLegacy(material);
        return material == Material.AIR ? null : CraftMetaItem.convert(MetaKind.of(material), material.getKey().toString(), meta);
    }

    @Override
    public boolean isApplicable(ItemMeta meta, ItemStack stack) {
        if (stack == null) return false;
        return isApplicable(meta, stack.getType());
    }

    @Override
    public boolean isApplicable(ItemMeta meta, Material material) {
        if (material == null || meta == null) return false;
        return own(meta, "Meta of %s not created by %s").applicableTo(LegacyMaterials.fromLegacy(material));
    }

    @Override
    public boolean equals(ItemMeta meta1, ItemMeta meta2) {
        if (meta1 == meta2) return true;
        if (meta1 == null) return own(meta2, "Second meta of %s does not belong to %s").isEmpty();
        CraftMetaItem first = own(meta1, "First meta of %s does not belong to %s");
        return meta2 == null ? first.isEmpty() : equals(first, own(meta2, "Second meta of %s does not belong to %s"));
    }

    /** 공통 칸이 같고, 한쪽 종류만 아는 칸은 비어 있어야 같다. */
    boolean equals(CraftMetaItem meta1, CraftMetaItem meta2) {
        return meta1.equalsCommon(meta2) && meta1.notUncommon(meta2) && meta2.notUncommon(meta1);
    }

    @Override
    public ItemMeta asMetaFor(ItemMeta meta, ItemStack stack) {
        Preconditions.checkArgument(stack != null, "ItemStack stack cannot be null");
        return asMetaFor(meta, stack.getType());
    }

    @Override
    public ItemMeta asMetaFor(ItemMeta meta, Material material) {
        Preconditions.checkArgument(material != null, "Material cannot be null");
        return metaFor(material, own(meta, "ItemMeta of %s not created by %s"));
    }

    private static CraftMetaItem own(ItemMeta meta, String message) {
        if (!(meta instanceof CraftMetaItem cm)) {
            throw new IllegalArgumentException(String.format(message, meta != null ? meta.getClass().toString() : "null", CraftItemFactory.class.getName()));
        }
        return cm;
    }

    @Override
    public Color getDefaultLeatherColor() { return DEFAULT_LEATHER_COLOR; }

    /** 명령어의 아이템 글({@code minecraft:stone{태그}})로 한 개짜리 스택을 만든다. */
    @Override
    public ItemStack createItemStack(String input) {
        try {
            return CompatItems.copyOf(org.domi.furnace.compat.nms.NmsChunks.bridge().parseItem(input));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Could not parse ItemStack: " + input, e);
        }
    }

    @Override
    public Material getSpawnEgg(EntityType type) {
        if (type == null || type == EntityType.UNKNOWN) return null;
        Material egg = Material.matchMaterial(type.getKey() + "_spawn_egg");
        return egg != null && egg.isItem() ? egg : null;
    }

    /** 옛 {@code ItemFactory#getSpawnEgg}(스택을 돌려주던 때)로 컴파일한 플러그인이 여기로 온다. */
    public ItemStack getSpawnEgg0(EntityType type) {
        Material egg = getSpawnEgg(type);
        return egg == null ? null : CraftItemStack.asCraftCopy(new ItemStack(egg));
    }

    @Override
    public ItemStack enchantWithLevels(ItemStack itemStack, int levels, boolean allowTreasure, java.util.Random random) {
        Preconditions.checkArgument(itemStack != null, "Argument 'itemStack' must not be null");
        Preconditions.checkArgument(itemStack.getType() != Material.AIR, "Argument 'itemStack' must not be of type AIR");
        Preconditions.checkArgument(itemStack.getAmount() > 0, "Argument 'itemStack' amount must be greater than 0");
        Preconditions.checkArgument(levels > 0 && levels <= 30, "Argument 'levels' must be in range [1, 30] (attempted " + levels + ")");
        Preconditions.checkArgument(random != null, "Argument 'random' must not be null");
        return CompatItems.copyOf(org.domi.furnace.compat.nms.NmsChunks.bridge().enchantWithLevels(CompatItems.toFurnace(itemStack), levels, allowTreasure, random));
    }

    /** Paper: 서버 언어(en_us)로 편 번역 키(Language.getOrDefault(Item.getDescriptionId(stack))) — 붙인 이름은 보지 않는다. */
    @Override
    public String getI18NDisplayName(ItemStack item) {
        String key = org.domi.furnace.compat.paper.ItemTranslationKeys.of(CompatItems.toFurnace(item));
        String s = org.domi.furnace.api.text.Translators.translate(key, org.domi.furnace.api.text.Translators.SERVER_LOCALE);
        return s != null ? s : key;
    }

    /** Paper: show_item 호버(종류 키·개수·태그)를 op 로 고친 것. */
    @Override
    public net.kyori.adventure.text.event.HoverEvent<net.kyori.adventure.text.event.HoverEvent.ShowItem> asHoverEvent(ItemStack item,
            java.util.function.UnaryOperator<net.kyori.adventure.text.event.HoverEvent.ShowItem> op) {
        var tag = CraftItemStack.asNMSCopy(item).getTag();
        return net.kyori.adventure.text.event.HoverEvent.showItem(op.apply(net.kyori.adventure.text.event.HoverEvent.ShowItem.showItem(
                item.getType().getKey(), item.getAmount(), tag == null ? null : net.kyori.adventure.nbt.api.BinaryTagHolder.binaryTagHolder(tag.toString()))));
    }

    /** Paper: 바닐라 ItemStack.getDisplayName([이름], 희귀도 색, show_item 호버)을 Adventure 로. */
    @Override
    public net.kyori.adventure.text.Component displayName(ItemStack itemStack) {
        return org.domi.furnace.compat.paper.AdventureBridge.component(
                org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().itemDisplayName(CompatItems.toFurnace(itemStack)));
    }

    @Override
    public ItemStack ensureServerConversions(ItemStack item) {
        return CraftItemStack.asCraftMirror(CraftItemStack.asNMSCopy(item));
    }

    // ------------------------------------------------------------------ BungeeCord 호버 내용·메타에 맞춘 종류

    /** 메타가 정하는 종류(옛 스폰 알 메타는 태그의 몹에 맞는 알로 바꾼다). */
    @Override
    public org.bukkit.Material updateMaterial(org.bukkit.inventory.meta.ItemMeta meta, org.bukkit.Material material) {
        return ((CraftMetaItem) meta).updateMaterial(material);
    }

    @Override
    public net.md_5.bungee.api.chat.hover.content.Content hoverContentOf(org.bukkit.inventory.ItemStack itemStack) {
        var tag = CraftItemStack.asNMSCopy(itemStack).getTag();
        return new net.md_5.bungee.api.chat.hover.content.Item(itemStack.getType().getKey().toString(), itemStack.getAmount(),
                net.md_5.bungee.api.chat.ItemTag.ofNbt(tag == null ? "{}" : tag.toString()));
    }

    @Override
    public net.md_5.bungee.api.chat.hover.content.Content hoverContentOf(org.bukkit.entity.Entity entity) {
        String name = entity.getCustomName();
        return hoverContentOf(entity, name == null || name.isBlank() ? null : new net.md_5.bungee.api.chat.TextComponent(name));
    }

    @Override
    public net.md_5.bungee.api.chat.hover.content.Content hoverContentOf(org.bukkit.entity.Entity entity, String customName) {
        return hoverContentOf(entity, customName == null || customName.isBlank() ? null : new net.md_5.bungee.api.chat.TextComponent(customName));
    }

    @Override
    public net.md_5.bungee.api.chat.hover.content.Content hoverContentOf(org.bukkit.entity.Entity entity, net.md_5.bungee.api.chat.BaseComponent customName) {
        return new net.md_5.bungee.api.chat.hover.content.Entity(entity.getType().getKey().toString(), entity.getUniqueId().toString(), customName);
    }

    @Override
    public net.md_5.bungee.api.chat.hover.content.Content hoverContentOf(org.bukkit.entity.Entity entity, net.md_5.bungee.api.chat.BaseComponent[] customName) {
        return hoverContentOf(entity, new net.md_5.bungee.api.chat.TextComponent(customName));
    }
}
