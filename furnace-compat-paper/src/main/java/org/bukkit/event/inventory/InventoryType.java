package org.bukkit.event.inventory;

/**
 * 인벤토리 종류(Paper 1.21.1 과 같은 상수·기본 크기·기본 제목). 호환 계층이 만드는 인벤토리는 플레이어 인벤토리, createInventory 의
 * CHEST·DISPENSER·DROPPER·HOPPER(·ENDER_CHEST·BARREL·SHULKER_BOX 모양 상자), 이벤트 시점 창 내용이다.
 */
public enum InventoryType {
    CHEST(27, "Chest"),
    DISPENSER(9, "Dispenser"),
    DROPPER(9, "Dropper"),
    FURNACE(3, "Furnace"),
    WORKBENCH(10, "Crafting"),
    CRAFTING(5, "Crafting", false),
    ENCHANTING(2, "Enchanting"),
    BREWING(5, "Brewing"),
    PLAYER(41, "Player"),
    CREATIVE(9, "Creative", false),
    MERCHANT(3, "Villager", false),
    ENDER_CHEST(27, "Ender Chest"),
    ANVIL(3, "Repairing"),
    SMITHING(4, "Upgrade Gear"),
    BEACON(1, "container.beacon"),
    HOPPER(5, "Item Hopper"),
    SHULKER_BOX(27, "Shulker Box"),
    BARREL(27, "Barrel"),
    BLAST_FURNACE(3, "Blast Furnace"),
    LECTERN(1, "Lectern"),
    SMOKER(3, "Smoker"),
    LOOM(4, "Loom"),
    CARTOGRAPHY(3, "Cartography Table"),
    GRINDSTONE(3, "Repair & Disenchant"),
    STONECUTTER(2, "Stonecutter"),
    COMPOSTER(1, "Composter", false),
    CHISELED_BOOKSHELF(6, "Chiseled Bookshelf", false),
    JUKEBOX(1, "Jukebox", false),
    DECORATED_POT(1, "Decorated Pot", false),
    CRAFTER(9, "Crafter"),
    @Deprecated(since = "1.20.1", forRemoval = true)
    SMITHING_NEW(4, "Upgrade Gear");

    private final int size;
    private final String title;
    private final boolean creatable;

    InventoryType(int size, String title) { this(size, title, true); }

    InventoryType(int size, String title, boolean creatable) {
        this.size = size;
        this.title = title;
        this.creatable = creatable;
    }

    public int getDefaultSize() { return size; }

    @Deprecated
    public String getDefaultTitle() { return title; }

    /** Paper: 기본 제목(Component.text(제목)). */
    public net.kyori.adventure.text.Component defaultTitle() { return net.kyori.adventure.text.Component.text(title); }

    /** Bukkit.createInventory 로 만들 수 있는 종류인가(Paper 의 표 — Furnace 가 실제로 만들 수 있는 것은 그 일부다). */
    public boolean isCreatable() { return creatable; }

    /** 창 안 칸의 쓰임. */
    /** Paper: 이 형을 여는 창 종류(없으면 null). enum.name() 문자열 switch 라 합성 클래스가 없다. */
    public org.bukkit.inventory.MenuType getMenuType() {
        return switch (name()) {
            case "CHEST" -> org.bukkit.inventory.MenuType.GENERIC_9X3;
            case "DISPENSER" -> org.bukkit.inventory.MenuType.GENERIC_3X3;
            case "DROPPER" -> org.bukkit.inventory.MenuType.GENERIC_3X3;
            case "FURNACE" -> org.bukkit.inventory.MenuType.FURNACE;
            case "WORKBENCH" -> org.bukkit.inventory.MenuType.CRAFTING;
            case "ENCHANTING" -> org.bukkit.inventory.MenuType.ENCHANTMENT;
            case "BREWING" -> org.bukkit.inventory.MenuType.BREWING_STAND;
            case "PLAYER" -> org.bukkit.inventory.MenuType.GENERIC_9X4;
            case "MERCHANT" -> org.bukkit.inventory.MenuType.MERCHANT;
            case "ENDER_CHEST" -> org.bukkit.inventory.MenuType.GENERIC_9X3;
            case "ANVIL" -> org.bukkit.inventory.MenuType.ANVIL;
            case "SMITHING" -> org.bukkit.inventory.MenuType.SMITHING;
            case "BEACON" -> org.bukkit.inventory.MenuType.BEACON;
            case "HOPPER" -> org.bukkit.inventory.MenuType.HOPPER;
            case "SHULKER_BOX" -> org.bukkit.inventory.MenuType.SHULKER_BOX;
            case "BARREL" -> org.bukkit.inventory.MenuType.GENERIC_9X3;
            case "BLAST_FURNACE" -> org.bukkit.inventory.MenuType.BLAST_FURNACE;
            case "LECTERN" -> org.bukkit.inventory.MenuType.LECTERN;
            case "SMOKER" -> org.bukkit.inventory.MenuType.SMOKER;
            case "LOOM" -> org.bukkit.inventory.MenuType.LOOM;
            case "CARTOGRAPHY" -> org.bukkit.inventory.MenuType.CARTOGRAPHY_TABLE;
            case "GRINDSTONE" -> org.bukkit.inventory.MenuType.GRINDSTONE;
            case "STONECUTTER" -> org.bukkit.inventory.MenuType.STONECUTTER;
            case "CRAFTER" -> org.bukkit.inventory.MenuType.CRAFTER_3X3;
            case "SMITHING_NEW" -> org.bukkit.inventory.MenuType.SMITHING;
            default -> null;
        };
    }

    public enum SlotType {
        RESULT, CRAFTING, ARMOR, CONTAINER, QUICKBAR, OUTSIDE, FUEL
    }
}
