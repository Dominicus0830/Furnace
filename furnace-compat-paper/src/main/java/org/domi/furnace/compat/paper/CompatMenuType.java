// Paper MenuType 의 호환 구현 — 레지스트리 Registry.MENU 의 값. 칸 수가 정해진 일반 창(상자·디스펜서·호퍼·셜커 상자 …)은 만들어 열 수 있고,
// 나머지 종류는 열리지 않은 대리 창(LazyMenuView)을 돌려주고 open() 때 서버가 그 창을 준 제목으로 연다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.function.BiFunction;
import org.domi.furnace.api.menu.BlockMenu;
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

public final class CompatMenuType implements MenuType.Typed<InventoryView, org.bukkit.inventory.view.builder.InventoryViewBuilder<InventoryView>> {

    private final NamespacedKey key;
    private final Class<? extends InventoryView> viewClass;
    /** 만들 수 있는 일반 창의 인벤토리 종류(없으면 create 불가). */
    private final InventoryType inventoryType;
    /** CHEST 일 때 칸 수. */
    private final int size;
    /** 서버가 열 때 만드는 바닐라 작업 창(모루·제작대 …) — 있으면 create 는 열리지 않은 대리 창을 준다. */
    private final BiFunction<CraftPlayer, Component, InventoryView> opener;
    private final InventoryType lazyType;

    private CompatMenuType(String key, Class<? extends InventoryView> viewClass, InventoryType type, int size) {
        this(key, viewClass, type, size, null, null);
    }

    private CompatMenuType(String key, Class<? extends InventoryView> viewClass, InventoryType type, int size, InventoryType lazyType,
            BiFunction<CraftPlayer, Component, InventoryView> opener) {
        this(key, viewClass, type, size, lazyType, opener, null);
    }

    /** 블록에 매인 작업 창 — 자리를 정하지 않으면 플레이어 자리에서 늘 열린 채(force)로 연다. */
    private CompatMenuType(String key, Class<? extends InventoryView> viewClass, InventoryType lazyType, BlockMenu block) {
        this(key, viewClass, null, 0, lazyType, (p, t) -> p.furnaceOpenMenu(block, t), block);
    }

    private final BlockMenu block;

    private CompatMenuType(String key, Class<? extends InventoryView> viewClass, InventoryType type, int size, InventoryType lazyType,
            BiFunction<CraftPlayer, Component, InventoryView> opener, BlockMenu block) {
        this.block = block;
        this.key = NamespacedKey.minecraft(key);
        this.viewClass = viewClass;
        this.inventoryType = type;
        this.size = size;
        this.lazyType = lazyType;
        this.opener = opener;
    }

    /** Paper 1.21.1 MenuType 상수 25개(순서도 같다). */
    public static List<MenuType> all() {
        List<MenuType> l = new ArrayList<>();
        for (int rows = 1; rows <= 6; rows++) l.add(new CompatMenuType("generic_9x" + rows, InventoryView.class, InventoryType.CHEST, rows * 9));
        l.add(new CompatMenuType("generic_3x3", InventoryView.class, InventoryType.DISPENSER, 0));
        l.add(new CompatMenuType("crafter_3x3", CrafterView.class, InventoryType.CRAFTER, BlockMenu.CRAFTER));
        l.add(new CompatMenuType("anvil", AnvilView.class, InventoryType.ANVIL, BlockMenu.ANVIL));
        l.add(new CompatMenuType("beacon", BeaconView.class, InventoryType.BEACON, BlockMenu.BEACON));
        l.add(new CompatMenuType("blast_furnace", FurnaceView.class, InventoryType.FURNACE, BlockMenu.BLAST_FURNACE));
        l.add(new CompatMenuType("brewing_stand", BrewingStandView.class, InventoryType.BREWING, BlockMenu.BREWING_STAND));
        l.add(new CompatMenuType("crafting", InventoryView.class, InventoryType.WORKBENCH, BlockMenu.CRAFTING_TABLE));
        l.add(new CompatMenuType("enchantment", EnchantmentView.class, InventoryType.ENCHANTING, BlockMenu.ENCHANTING_TABLE));
        l.add(new CompatMenuType("furnace", FurnaceView.class, InventoryType.FURNACE, BlockMenu.FURNACE));
        l.add(new CompatMenuType("grindstone", InventoryView.class, InventoryType.GRINDSTONE, BlockMenu.GRINDSTONE));
        l.add(new CompatMenuType("hopper", InventoryView.class, InventoryType.HOPPER, 0));
        l.add(new CompatMenuType("lectern", LecternView.class, InventoryType.LECTERN, BlockMenu.LECTERN));
        l.add(new CompatMenuType("loom", LoomView.class, InventoryType.LOOM, BlockMenu.LOOM));
        l.add(new CompatMenuType("merchant", MerchantView.class, null, 0, InventoryType.MERCHANT, (p, t) -> p.openMerchant(Bukkit.createMerchant(t), true)));
        l.add(new CompatMenuType("shulker_box", InventoryView.class, InventoryType.SHULKER_BOX, 0));
        l.add(new CompatMenuType("smithing", InventoryView.class, InventoryType.SMITHING, BlockMenu.SMITHING_TABLE));
        l.add(new CompatMenuType("smoker", FurnaceView.class, InventoryType.FURNACE, BlockMenu.SMOKER));
        l.add(new CompatMenuType("cartography_table", InventoryView.class, InventoryType.CARTOGRAPHY, BlockMenu.CARTOGRAPHY_TABLE));
        l.add(new CompatMenuType("stonecutter", StonecutterView.class, InventoryType.STONECUTTER, BlockMenu.STONECUTTER));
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
        if (opener != null) {
            return LazyMenuView.create(viewClass, p, lazyType, title, key.getKey(), opener);
        }
        if (inventoryType == null) throw new IllegalStateException("no way to create " + key);
        Inventory top = inventoryType == InventoryType.CHEST ? Bukkit.createInventory(null, size, title) : Bukkit.createInventory(null, inventoryType, title);
        return new CraftInventoryView(p, top, inventoryType, LegacyComponentSerializer.legacySection().serialize(title), null);
    }

    @Override
    public InventoryView create(HumanEntity player) {
        InventoryType type = opener != null ? lazyType : inventoryType;
        if (type == null) throw new IllegalStateException("no way to create " + key);
        return create(player, type.defaultTitle());
    }

    /** Paper: 9x1·9x2·9x4·9x5 는 보통 빌더, 상인은 상인 빌더, 나머지는 자리 빌더. */
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public org.bukkit.inventory.view.builder.InventoryViewBuilder<InventoryView> builder() {
        if (key.getKey().equals("merchant")) return new MerchantBuilder();
        return switch (key.getKey()) {
            case "generic_9x1", "generic_9x2", "generic_9x4", "generic_9x5" -> new Builder();
            default -> new LocationBuilder();
        };
    }

    private InventoryView buildPlain(HumanEntity player, Component title) {
        return title == null ? create(player) : create(player, title);
    }

    private final class Builder implements org.bukkit.inventory.view.builder.InventoryViewBuilder<InventoryView> {

        private Component title;

        @Override
        public Builder copy() {
            Builder b = new Builder();
            b.title = title;
            return b;
        }

        @Override
        public Builder title(Component title) {
            this.title = title;
            return this;
        }

        @Override
        public InventoryView build(HumanEntity player) { return buildPlain(player, title); }
    }

    /**
     * 자리를 정하는 빌더. 작업 창은 그 칸의 것으로 열고, 저장 창(상자 …)은 그 칸에 같은 크기의 컨테이너가 있으면 그 내용을 보인다.
     * checkReachable(기본 거짓, Paper)이 참이면 작업 창은 멀어지거나 블록이 없으면 닫힌다(저장 창은 거리를 보지 않는다).
     */
    private final class LocationBuilder implements org.bukkit.inventory.view.builder.LocationInventoryViewBuilder<InventoryView> {

        private Component title;
        private org.bukkit.Location location;
        private boolean checkReachable;

        @Override
        public LocationBuilder copy() {
            LocationBuilder b = new LocationBuilder();
            b.title = title;
            b.location = location;
            b.checkReachable = checkReachable;
            return b;
        }

        @Override
        public LocationBuilder title(Component title) {
            this.title = title;
            return this;
        }

        @Override
        public LocationBuilder checkReachable(boolean checkReachable) {
            this.checkReachable = checkReachable;
            return this;
        }

        @Override
        public LocationBuilder location(org.bukkit.Location location) {
            com.google.common.base.Preconditions.checkArgument(location != null, "The provided location must not be null");
            com.google.common.base.Preconditions.checkArgument(location.getWorld() != null, "The provided location must be associated with a world");
            this.location = location.clone();
            return this;
        }

        @Override
        public InventoryView build(HumanEntity player) {
            if (location == null) return buildPlain(player, title);
            if (!(player instanceof CraftPlayer p)) throw new IllegalArgumentException("Cannot create a menu for " + player);
            if (block != null) {
                // 다른 월드의 자리는 거리를 볼 수 없어 늘 열린 채로 둔다
                boolean force = !checkReachable || !location.getWorld().equals(p.getWorld());
                org.bukkit.Location at = location.clone();
                return LazyMenuView.create(viewClass, p, lazyType, title != null ? title : lazyType.defaultTitle(), key.getKey(),
                        (who, shown) -> who.furnaceOpenMenu(block, at, force, shown));
            }
            if (location.getBlock().getState(false) instanceof org.bukkit.block.Container c && fits(c.getInventory())) {
                Component shown = title != null ? title : c.customName() != null ? c.customName() : inventoryType.defaultTitle();
                return new CraftInventoryView(p, c.getInventory(), c.getInventory().getType(), LegacyComponentSerializer.legacySection().serialize(shown), null);
            }
            return buildPlain(player, title);
        }

        private boolean fits(Inventory inventory) {
            return inventoryType == InventoryType.CHEST ? (inventory.getType() == InventoryType.CHEST || inventory.getType() == InventoryType.BARREL
                    || inventory.getType() == InventoryType.ENDER_CHEST) && inventory.getSize() == size : inventory.getType() == inventoryType;
        }
    }

    private final class MerchantBuilder implements org.bukkit.inventory.view.builder.MerchantInventoryViewBuilder<InventoryView> {

        private Component title;
        private org.bukkit.inventory.Merchant merchant;
        private boolean checkReachable;

        @Override
        public MerchantBuilder copy() {
            MerchantBuilder b = new MerchantBuilder();
            b.title = title;
            b.merchant = merchant;
            b.checkReachable = checkReachable;
            return b;
        }

        @Override
        public MerchantBuilder title(Component title) {
            this.title = title;
            return this;
        }

        @Override
        public MerchantBuilder merchant(org.bukkit.inventory.Merchant merchant) {
            this.merchant = merchant;
            return this;
        }

        /** 거리 검사는 서버의 거래 창 규칙을 그대로 따른다(값만 기억한다). */
        @Override
        public MerchantBuilder checkReachable(boolean checkReachable) {
            this.checkReachable = checkReachable;
            return this;
        }

        @Override
        public InventoryView build(HumanEntity player) {
            if (merchant == null) return buildPlain(player, title);
            if (!(player instanceof CraftPlayer p)) throw new IllegalArgumentException("Cannot create a menu for " + player);
            org.bukkit.inventory.Merchant target = merchant;
            boolean titled = title != null;
            return LazyMenuView.create(viewClass, p, InventoryType.MERCHANT, titled ? title : InventoryType.MERCHANT.defaultTitle(), key.getKey(), (who, shown) -> {
                InventoryView view = who.openMerchant(target, true);
                if (view != null && titled) view.setTitle(LegacyComponentSerializer.legacySection().serialize(shown));
                return view;
            });
        }
    }

    @Override
    public MenuType.Typed<InventoryView, org.bukkit.inventory.view.builder.InventoryViewBuilder<InventoryView>> typed() { return this; }

    @Override
    @SuppressWarnings("unchecked")
    public <V extends InventoryView, B extends org.bukkit.inventory.view.builder.InventoryViewBuilder<V>> MenuType.Typed<V, B> typed(Class<V> viewClass) throws IllegalArgumentException {
        if (!viewClass.isAssignableFrom(this.viewClass)) throw new IllegalArgumentException("Cannot type MenuType with " + viewClass + " (expected " + this.viewClass + ")");
        return (MenuType.Typed<V, B>) (MenuType.Typed<?, ?>) this;
    }

    @Override
    public Class<? extends InventoryView> getInventoryViewClass() { return viewClass; }

    @Override
    public java.util.Set<org.bukkit.FeatureFlag> requiredFeatures() { return java.util.Set.of(org.bukkit.FeatureFlag.VANILLA); }

    @Override
    public String toString() { return "MenuType{" + key + "}"; }
}
