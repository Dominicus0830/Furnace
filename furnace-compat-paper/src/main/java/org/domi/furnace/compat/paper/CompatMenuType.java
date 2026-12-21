// Paper MenuType 의 호환 구현 — 레지스트리 Registry.MENU 의 값. 칸 수가 정해진 일반 창(상자·디스펜서·호퍼·셜커 상자 …)은 만들어 열 수 있고,
// 전용 보기(AnvilView·BeaconView …)가 필요한 종류는 create 만 UnsupportedFeature 다(상수·키·typed·getInventoryViewClass 는 Paper 와 같다).
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;
import org.bukkit.inventory.view.AnvilView;
import org.bukkit.inventory.view.BeaconView;
import org.bukkit.inventory.view.BrewingStandView;
import org.bukkit.inventory.view.CrafterView;
import org.bukkit.inventory.view.EnchantmentView;
import org.bukkit.inventory.view.FurnaceView;
import org.bukkit.inventory.view.LecternView;
import org.bukkit.inventory.view.LoomView;
import org.bukkit.inventory.view.MerchantView;
import org.bukkit.inventory.view.StonecutterView;

public final class CompatMenuType implements MenuType.Typed<InventoryView> {

    private final NamespacedKey key;
    private final Class<? extends InventoryView> viewClass;
    /** 만들 수 있는 일반 창의 인벤토리 종류(없으면 create 불가). */
    private final InventoryType inventoryType;
    /** CHEST 일 때 칸 수. */
    private final int size;

    private CompatMenuType(String key, Class<? extends InventoryView> viewClass, InventoryType type, int size) {
        this.key = NamespacedKey.minecraft(key);
        this.viewClass = viewClass;
        this.inventoryType = type;
        this.size = size;
    }

    /** Paper 1.21.1 MenuType 상수 25개(순서도 같다). */
    public static List<MenuType> all() {
        List<MenuType> l = new ArrayList<>();
        for (int rows = 1; rows <= 6; rows++) l.add(new CompatMenuType("generic_9x" + rows, InventoryView.class, InventoryType.CHEST, rows * 9));
        l.add(new CompatMenuType("generic_3x3", InventoryView.class, InventoryType.DISPENSER, 0));
        l.add(new CompatMenuType("crafter_3x3", CrafterView.class, null, 0));
        l.add(new CompatMenuType("anvil", AnvilView.class, null, 0));
        l.add(new CompatMenuType("beacon", BeaconView.class, null, 0));
        l.add(new CompatMenuType("blast_furnace", FurnaceView.class, null, 0));
        l.add(new CompatMenuType("brewing_stand", BrewingStandView.class, null, 0));
        l.add(new CompatMenuType("crafting", InventoryView.class, null, 0));
        l.add(new CompatMenuType("enchantment", EnchantmentView.class, null, 0));
        l.add(new CompatMenuType("furnace", FurnaceView.class, null, 0));
        l.add(new CompatMenuType("grindstone", InventoryView.class, null, 0));
        l.add(new CompatMenuType("hopper", InventoryView.class, InventoryType.HOPPER, 0));
        l.add(new CompatMenuType("lectern", LecternView.class, null, 0));
        l.add(new CompatMenuType("loom", LoomView.class, null, 0));
        l.add(new CompatMenuType("merchant", MerchantView.class, null, 0));
        l.add(new CompatMenuType("shulker_box", InventoryView.class, InventoryType.SHULKER_BOX, 0));
        l.add(new CompatMenuType("smithing", InventoryView.class, null, 0));
        l.add(new CompatMenuType("smoker", FurnaceView.class, null, 0));
        l.add(new CompatMenuType("cartography_table", InventoryView.class, null, 0));
        l.add(new CompatMenuType("stonecutter", StonecutterView.class, null, 0));
        return l;
    }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public InventoryView create(HumanEntity player, String title) {
        return create(player, LegacyComponentSerializer.legacySection().deserialize(title));
    }

    @Override
    public InventoryView create(HumanEntity player, Component title) {
        if (!(player instanceof CraftPlayer p)) throw new IllegalArgumentException("Cannot create a menu for " + player);
        if (inventoryType == null) {
            throw new UnsupportedFeature("MenuType#create(" + key.getKey() + ")", "Furnace has no plugin-created window of this kind yet (only chest, dispenser, hopper and shulker box windows)");
        }
        Inventory top = inventoryType == InventoryType.CHEST ? Bukkit.createInventory(null, size, title) : Bukkit.createInventory(null, inventoryType, title);
        return new CraftInventoryView(p, top, inventoryType, LegacyComponentSerializer.legacySection().serialize(title), null);
    }

    @Override
    public MenuType.Typed<InventoryView> typed() { return this; }

    @Override
    @SuppressWarnings("unchecked")
    public <V extends InventoryView> MenuType.Typed<V> typed(Class<V> viewClass) throws IllegalArgumentException {
        if (!viewClass.isAssignableFrom(this.viewClass)) throw new IllegalArgumentException("Cannot type MenuType with " + viewClass + " (expected " + this.viewClass + ")");
        return (MenuType.Typed<V>) this;
    }

    @Override
    public Class<? extends InventoryView> getInventoryViewClass() { return viewClass; }

    @Override
    public java.util.Set<org.bukkit.FeatureFlag> requiredFeatures() { return java.util.Set.of(org.bukkit.FeatureFlag.VANILLA); }

    @Override
    public String toString() { return "MenuType{" + key + "}"; }
}
