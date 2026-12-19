package org.domi.furnace.compat.nms;

import net.minecraft.world.inventory.MenuType;
import org.bukkit.inventory.Inventory;
import org.domi.furnace.compat.nms.link.LinkTarget;

/**
 * Paper {@code CraftContainer#getNotchInventoryType}(2026-12-19): Bukkit 인벤토리에 맞는 바닐라 창 종류. 상자꼴(플레이어·상자·엔더 상자·통)은 칸 수로 가르고
 * 나머지는 Paper {@code InventoryType#getMenuType} 표(없으면 9x3)를 따른다. 표는 Paper 1.21.1 API 바이트코드에서 읽었다.
 */
public final class NmsContainerLinks {
    private NmsContainerLinks() {}

    @LinkTarget(check = "pure")
    public static MenuType<?> getNotchInventoryType(Inventory inventory) {
        org.bukkit.event.inventory.InventoryType type = inventory.getType();
        switch (type) {
            case PLAYER, CHEST, ENDER_CHEST, BARREL -> {
                return switch (inventory.getSize()) {
                    case 9 -> MenuType.GENERIC_9x1;
                    case 18 -> MenuType.GENERIC_9x2;
                    case 27 -> MenuType.GENERIC_9x3;
                    case 36, 41 -> MenuType.GENERIC_9x4;
                    case 45 -> MenuType.GENERIC_9x5;
                    case 54 -> MenuType.GENERIC_9x6;
                    default -> throw new IllegalArgumentException("Unsupported custom inventory size " + inventory.getSize());
                };
            }
            default -> {
                return switch (type) {
                    case DISPENSER, DROPPER -> MenuType.GENERIC_3x3;
                    case FURNACE -> MenuType.FURNACE;
                    case WORKBENCH -> MenuType.CRAFTING;
                    case ENCHANTING -> MenuType.ENCHANTMENT;
                    case BREWING -> MenuType.BREWING_STAND;
                    case MERCHANT -> MenuType.MERCHANT;
                    case ANVIL -> MenuType.ANVIL;
                    case SMITHING, SMITHING_NEW -> MenuType.SMITHING;
                    case BEACON -> MenuType.BEACON;
                    case HOPPER -> MenuType.HOPPER;
                    case SHULKER_BOX -> MenuType.SHULKER_BOX;
                    case BLAST_FURNACE -> MenuType.BLAST_FURNACE;
                    case LECTERN -> MenuType.LECTERN;
                    case SMOKER -> MenuType.SMOKER;
                    case LOOM -> MenuType.LOOM;
                    case CARTOGRAPHY -> MenuType.CARTOGRAPHY_TABLE;
                    case GRINDSTONE -> MenuType.GRINDSTONE;
                    case STONECUTTER -> MenuType.STONECUTTER;
                    case CRAFTER -> MenuType.CRAFTER_3x3;
                    default -> MenuType.GENERIC_9x3;   // CRAFTING·CREATIVE·COMPOSTER·CHISELED_BOOKSHELF·JUKEBOX·DECORATED_POT 는 Paper 도 종류가 없다
                };
            }
        }
    }
}
