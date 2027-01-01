package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import org.bukkit.event.inventory.InventoryType;

/**
 * CraftBukkit {@code CraftContainer#setupSlots} 의 표: 인벤토리 종류마다 칸과 시프트 클릭을 맡길 바닐라 창. 창 생성자는 전체 껍데기에만 있다.
 * (열거형 switch 를 CraftContainer 안에 두면 합성 클래스 이름이 Paper 의 것과 겹쳐 여기에 둔다.)
 */
public final class NmsCraftContainerMenus {
    private NmsCraftContainerMenus() {}

    private static final int WINDOW = -1;   // CraftBukkit 이 주는 번호(이 창은 열리지 않는다)

    /** 칸을 직접 놓는 종류의 위쪽 칸 좌표(칸 번호 순), 아니면 null. */
    public static int[][] ownSlots(InventoryType type) {
        switch (type) {
            case WORKBENCH, CRAFTING -> {
                List<int[]> out = new ArrayList<>(List.of(new int[] {124, 35}));
                for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) out.add(new int[] {30 + col * 18, 17 + row * 18});
                return out.toArray(int[][]::new);
            }
            case ANVIL -> { return new int[][] {{27, 47}, {76, 47}, {134, 47}}; }
            case SMITHING, SMITHING_NEW -> { return new int[][] {{8, 48}, {26, 48}, {44, 48}, {98, 48}}; }
            default -> { return null; }
        }
    }

    /** 맡길 바닐라 창, CraftBukkit 이 맡기지 않는 종류면 null. */
    public static AbstractContainerMenu delegate(InventoryType type, Container top, Inventory bottom) {
        return switch (type) {
            case PLAYER, CHEST, ENDER_CHEST, BARREL -> menu("ChestMenu",
                    MethodType.methodType(void.class, MenuType.class, int.class, Inventory.class, Container.class, int.class),
                    MenuType.GENERIC_9x3, WINDOW, bottom, top, top.getContainerSize() / 9);
            case FURNACE -> withData("FurnaceMenu", top, bottom, 4);
            case BLAST_FURNACE -> withData("BlastFurnaceMenu", top, bottom, 4);
            case SMOKER -> withData("SmokerMenu", top, bottom, 4);
            case BREWING -> withData("BrewingStandMenu", top, bottom, 3);
            case DISPENSER, DROPPER -> withTop("DispenserMenu", top, bottom);
            case HOPPER -> withTop("HopperMenu", top, bottom);
            case SHULKER_BOX -> withTop("ShulkerBoxMenu", top, bottom);
            case ENCHANTING -> empty("EnchantmentMenu", bottom);
            case LOOM -> empty("LoomMenu", bottom);
            case CARTOGRAPHY -> empty("CartographyTableMenu", bottom);
            case GRINDSTONE -> empty("GrindstoneMenu", bottom);
            case STONECUTTER -> empty("StonecutterMenu", bottom);
            case MERCHANT -> empty("MerchantMenu", bottom);
            case WORKBENCH -> empty("CraftingMenu", bottom);
            case ANVIL -> empty("AnvilMenu", bottom);
            case CRAFTER -> empty("CrafterMenu", bottom);
            case BEACON -> menu("BeaconMenu", MethodType.methodType(void.class, int.class, Container.class), WINDOW, bottom);
            case LECTERN -> menu("LecternMenu",
                    MethodType.methodType(void.class, int.class, Container.class, ContainerData.class, Inventory.class), WINDOW, top, data(1), bottom);
            default -> null;
        };
    }

    private static AbstractContainerMenu withData(String menu, Container top, Inventory bottom, int count) {
        return menu(menu, MethodType.methodType(void.class, int.class, Inventory.class, Container.class, ContainerData.class), WINDOW, bottom, top, data(count));
    }

    private static AbstractContainerMenu withTop(String menu, Container top, Inventory bottom) {
        return menu(menu, MethodType.methodType(void.class, int.class, Inventory.class, Container.class), WINDOW, bottom, top);
    }

    private static AbstractContainerMenu empty(String menu, Inventory bottom) {
        return menu(menu, MethodType.methodType(void.class, int.class, Inventory.class), WINDOW, bottom);
    }

    private static Object data(int count) {
        return NmsShellCalls.construct(shell("SimpleContainerData"), MethodType.methodType(void.class, int.class), count);
    }

    private static AbstractContainerMenu menu(String name, MethodType type, Object... args) {
        return (AbstractContainerMenu) NmsShellCalls.construct(shell(name), type, args);
    }

    private static Class<?> shell(String name) {
        try {
            return Class.forName("net.minecraft.world.inventory." + name, true, NmsCraftContainerMenus.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new UnsupportedNmsCall("CraftContainer", name + " is only in the full compatibility shells");
        }
    }
}
