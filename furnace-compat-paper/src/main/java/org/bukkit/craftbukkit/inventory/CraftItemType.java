package org.bukkit.craftbukkit.inventory;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.craftbukkit.util.Handleable;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.compat.paper.CompatItemAttributes;

/** 아이템 종류(Paper 와 같은 이름): 재료 하나에 대응하는 아이템 종류와, NMS 아이템과 Bukkit 재료·종류를 오가는 정적 다리. */
public class CraftItemType<M extends ItemMeta> implements ItemType.Typed<M>, Handleable<net.minecraft.world.item.Item>,
        io.papermc.paper.world.flag.PaperFeatureDependent {

    private final Material material;

    public CraftItemType(final Material material) { this.material = material; }

    /** Paper 생성자(열쇠는 아이템에서 나온다). */
    public CraftItemType(final NamespacedKey key, final net.minecraft.world.item.Item handle) { this(minecraftToBukkit(handle)); }

    public static Material minecraftToBukkit(net.minecraft.world.item.Item item) { return CraftMagicNumbers.getMaterial(item); }

    public static net.minecraft.world.item.Item bukkitToMinecraft(Material material) { return CraftMagicNumbers.getItem(material); }

    public static ItemType minecraftToBukkitNew(net.minecraft.world.item.Item item) {
        return org.bukkit.Registry.ITEM.get(minecraftToBukkit(java.util.Objects.requireNonNull(item, "item")).getKey());
    }

    public static net.minecraft.world.item.Item bukkitToMinecraftNew(ItemType type) { return ((CraftItemType<?>) type).getHandle(); }

    @Override
    public net.minecraft.world.item.Item getHandle() { return bukkitToMinecraft(this.material); }

    @Override
    public NamespacedKey getKey() { return this.material.getKey(); }

    @Override
    public Material asMaterial() { return this.material; }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers() {
        return CompatItemAttributes.defaults(this.material, null);
    }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers(
            final org.bukkit.inventory.EquipmentSlot slot) {
        return CompatItemAttributes.defaults(this.material, slot);
    }

    @Override
    @SuppressWarnings("unchecked")
    public ItemType.Typed<ItemMeta> typed() { return (ItemType.Typed<ItemMeta>) this; }

    @Override
    @SuppressWarnings("unchecked")
    public <Other extends ItemMeta> ItemType.Typed<Other> typed(final Class<Other> itemMetaType) {
        if (itemMetaType.isAssignableFrom(this.metaClass())) return (ItemType.Typed<Other>) this;
        throw new IllegalArgumentException("Cannot type item type " + this.getKey() + " to meta type " + itemMetaType.getSimpleName());
    }

    @Override
    @SuppressWarnings("unchecked")
    public Class<M> getItemMetaClass() {
        if (this.material == Material.AIR) throw new UnsupportedOperationException("Air does not have ItemMeta");
        return (Class<M>) this.metaClass();
    }

    /** Paper 처럼 메타 클래스가 맨 먼저 적은 인터페이스. */
    private Class<? extends ItemMeta> metaClass() {
        ItemMeta meta = org.bukkit.Bukkit.getItemFactory().getItemMeta(this.material);
        for (Class<?> c = meta == null ? null : meta.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getInterfaces().length > 0) return c.getInterfaces()[0].asSubclass(ItemMeta.class);
        }
        return ItemMeta.class;
    }

    @Override
    public ItemStack createItemStack(final java.util.function.Consumer<? super M> metaConfigurator) { return this.createItemStack(1, metaConfigurator); }

    @Override
    public ItemStack createItemStack(final int amount, final java.util.function.Consumer<? super M> metaConfigurator) {
        ItemStack stack = this.createItemStack(amount);
        if (metaConfigurator != null) stack.editMeta(this.getItemMetaClass(), metaConfigurator);
        return stack;
    }

    @Override
    public boolean equals(final Object o) { return o instanceof CraftItemType<?> t && t.material == this.material; }

    @Override
    public int hashCode() { return this.material.hashCode(); }

    @Override
    public String toString() { return "CraftItemType{" + this.getKey() + "}"; }
}
