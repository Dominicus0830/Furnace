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
import org.domi.furnace.compat.paper.MetaKind;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/** Paper 1.21.1 CraftItemFactory 의 자리 — 재료를 보고 종류별 메타({@link MetaKind})를 골라 주고, 메타끼리 비교·변환한다. */
public final class CraftItemFactory implements ItemFactory {

    /** 기본 가죽 색(Paper 와 같은 자리·접근). */
    static final Color DEFAULT_LEATHER_COLOR = Color.fromRGB(0xA06540);

    private static final CraftItemFactory INSTANCE = new CraftItemFactory();

    private CraftItemFactory() {}

    public static CraftItemFactory instance() { return INSTANCE; }

    @Override
    public ItemMeta getItemMeta(Material material) {
        if (material == null) throw new IllegalArgumentException("Material cannot be null");
        return metaFor(material, null);
    }

    /** meta 가 null 이면 새 빈 메타, 아니면 그 재료 종류로 옮긴 메타. */
    private static CraftMetaItem metaFor(Material material, CraftMetaItem meta) {
        if (material == Material.AIR) return null;
        String type = material.getKey().toString();
        if (!material.isItem()) {
            // 아이템이 아닌 재료는 일반 메타(Paper: new CraftMetaItem(meta))
            return meta == null ? CraftMetaItem.of(MetaKind.UNSPECIFIC, new org.domi.furnace.api.item.ItemStack(type, 1)) : meta.asKind(MetaKind.UNSPECIFIC);
        }
        MetaKind kind = MetaKind.of(type);
        if (meta == null) return CraftMetaItem.of(kind, new org.domi.furnace.api.item.ItemStack(type, 1));
        return meta.asKind(kind);
    }

    @Override
    public boolean isApplicable(ItemMeta meta, ItemStack stack) {
        if (stack == null) return false;
        return isApplicable(meta, stack.getType());
    }

    @Override
    public boolean isApplicable(ItemMeta meta, Material material) {
        if (material == null || meta == null) return false;
        return own(meta, "Meta of %s not created by %s").appliesToItem(material.getKey().toString());
    }

    @Override
    public boolean equals(ItemMeta meta1, ItemMeta meta2) {
        if (meta1 == meta2) return true;
        if (meta1 != null) {
            own(meta1, "First meta of %s does not belong to %s");
        } else {
            return own(meta2, "Second meta of %s does not belong to %s").isEmpty();
        }
        if (meta2 != null) {
            own(meta2, "Second meta of %s does not belong to %s");
        } else {
            return ((CraftMetaItem) meta1).isEmpty();
        }
        return meta1.equals(meta2);
    }

    @Override
    public ItemMeta asMetaFor(ItemMeta meta, ItemStack stack) {
        if (stack == null) throw new IllegalArgumentException("ItemStack stack cannot be null");
        return asMetaFor(meta, stack.getType());
    }

    @Override
    public ItemMeta asMetaFor(ItemMeta meta, Material material) {
        if (material == null) throw new IllegalArgumentException("Material cannot be null");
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

    @Override
    public ItemStack createItemStack(String input) {
        throw new UnsupportedFeature("ItemFactory#createItemStack", "the compat adapter has no item string parser yet");
    }

    @Override
    public Material getSpawnEgg(EntityType type) {
        if (type == null || type == EntityType.UNKNOWN) return null;
        Material egg = Material.matchMaterial(type.getKey() + "_spawn_egg");
        return egg != null && egg.isItem() ? egg : null;
    }

    @Override
    public ItemStack enchantItem(Entity entity, ItemStack item, int level, boolean allowTreasures) {
        Preconditions.checkArgument(entity != null, "The entity must not be null");
        return enchantItem(item, level, allowTreasures);
    }

    @Override
    public ItemStack enchantItem(World world, ItemStack item, int level, boolean allowTreasures) {
        Preconditions.checkArgument(world != null, "The world must not be null");
        return enchantItem(item, level, allowTreasures);
    }

    @Override
    public ItemStack enchantItem(ItemStack item, int level, boolean allowTreasures) {
        Preconditions.checkArgument(item != null, "ItemStack must not be null");
        Preconditions.checkArgument(!item.getType().isAir(), "ItemStack must not be air");
        return enchant(item, level, allowTreasures, false, new java.util.Random());   // Paper: 서버 난수 — 플러그인이 값을 정할 수 없다
    }

    @Override
    public ItemStack enchantWithLevels(ItemStack itemStack, int levels, boolean allowTreasure, java.util.Random random) {
        Preconditions.checkArgument(itemStack != null, "Argument 'itemStack' must not be null");
        Preconditions.checkArgument(!itemStack.isEmpty(), "Argument 'itemStack' cannot be empty");
        Preconditions.checkArgument(levels > 0 && levels <= 30, "Argument 'levels' must be in range [1, 30] (attempted " + levels + ")");
        Preconditions.checkArgument(random != null, "Argument 'random' must not be null");
        return enchant(itemStack, levels, allowTreasure, true, random);
    }

    private static ItemStack enchant(ItemStack item, int level, boolean treasure, boolean clear, java.util.Random random) {
        return CompatItems.copyOf(org.domi.furnace.compat.nms.NmsChunks.bridge().enchantWithLevels(CompatItems.toFurnace(item), level, treasure, clear, random));
    }

    /** Paper: 서버 언어(en_us)로 편 번역 키(Language.getOrDefault(Item.getDescriptionId(stack))) — 붙인 이름은 보지 않는다. */
    @Override
    public String getI18NDisplayName(ItemStack item) {
        String key = org.domi.furnace.compat.paper.ItemTranslationKeys.of(item.asFurnace());
        String s = org.domi.furnace.api.text.Translators.translate(key, org.domi.furnace.api.text.Translators.SERVER_LOCALE);
        return s != null ? s : key;
    }

    /** Paper: show_item 호버(종류 키·개수·컴포넌트 패치)를 op 로 고친 것. */
    @Override
    public net.kyori.adventure.text.event.HoverEvent<net.kyori.adventure.text.event.HoverEvent.ShowItem> asHoverEvent(ItemStack item,
            java.util.function.UnaryOperator<net.kyori.adventure.text.event.HoverEvent.ShowItem> op) {
        var patch = item.getType() == org.bukkit.Material.AIR ? org.domi.furnace.api.item.ItemStack.EMPTY : item.asFurnace();
        return net.kyori.adventure.text.event.HoverEvent.showItem(op.apply(net.kyori.adventure.text.event.HoverEvent.ShowItem.showItem(
                item.getType().getKey(), item.getAmount(), org.domi.furnace.compat.paper.AdventureBridge.dataComponents(patch))));
    }

    /** Paper: 바닐라 ItemStack.getDisplayName([이름], 희귀도 색, show_item 호버)을 Adventure 로. */
    @Override
    public net.kyori.adventure.text.Component displayName(ItemStack itemStack) {
        return org.domi.furnace.compat.paper.AdventureBridge.component(
                org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().itemDisplayName(itemStack.isEmpty() ? org.domi.furnace.api.item.ItemStack.EMPTY : itemStack.asFurnace()));
    }

    @Override
    public ItemStack ensureServerConversions(ItemStack item) {
        if (item == null) throw new IllegalArgumentException("item cannot be null");
        return item.clone();
    }
}
