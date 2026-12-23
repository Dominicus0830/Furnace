package org.domi.furnace.compat.nms;

import java.lang.reflect.InvocationTargetException;
import java.util.Map;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * {@code MenuType#create}: 등록 이름 → 바닐라 {@code MenuSupplier} 가 가리키는 생성자. 생성자는 전체 껍데기에만 있어 부를 때 반사로 찾는다.
 */
public final class NmsMenuFactories {

    private NmsMenuFactories() {}

    private static final Map<String, String> CLASSES = Map.ofEntries(
            Map.entry("minecraft:generic_3x3", "DispenserMenu"), Map.entry("minecraft:crafter_3x3", "CrafterMenu"),
            Map.entry("minecraft:anvil", "AnvilMenu"), Map.entry("minecraft:blast_furnace", "BlastFurnaceMenu"),
            Map.entry("minecraft:brewing_stand", "BrewingStandMenu"), Map.entry("minecraft:crafting", "CraftingMenu"),
            Map.entry("minecraft:enchantment", "EnchantmentMenu"), Map.entry("minecraft:furnace", "FurnaceMenu"),
            Map.entry("minecraft:grindstone", "GrindstoneMenu"), Map.entry("minecraft:hopper", "HopperMenu"),
            Map.entry("minecraft:lectern", "LecternMenu"), Map.entry("minecraft:loom", "LoomMenu"),
            Map.entry("minecraft:merchant", "MerchantMenu"), Map.entry("minecraft:shulker_box", "ShulkerBoxMenu"),
            Map.entry("minecraft:smithing", "SmithingMenu"), Map.entry("minecraft:smoker", "SmokerMenu"),
            Map.entry("minecraft:cartography_table", "CartographyTableMenu"), Map.entry("minecraft:stonecutter", "StonecutterMenu"));

    private static final String PACKAGE = "net.minecraft.world.inventory.";

    public static AbstractContainerMenu create(String key, int containerId, Inventory inventory) {
        try {
            if (key.startsWith("minecraft:generic_9x")) {
                String[] rows = {"oneRow", "twoRows", "threeRows", "fourRows", "fiveRows", "sixRows"};
                int n = key.charAt(key.length() - 1) - '1';
                return (AbstractContainerMenu) Class.forName(PACKAGE + "ChestMenu").getMethod(rows[n], int.class, Inventory.class)
                        .invoke(null, containerId, inventory);
            }
            // 신호기의 바닐라 생성자는 (int, Container)
            boolean beacon = key.equals("minecraft:beacon");
            String name = beacon ? "BeaconMenu" : CLASSES.get(key);
            if (name == null) throw new UnsupportedNmsCall("MenuType#create", "not a vanilla menu type: " + key);
            return (AbstractContainerMenu) Class.forName(PACKAGE + name).getConstructor(int.class, beacon ? Container.class : Inventory.class)
                    .newInstance(containerId, inventory);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error err) throw err;
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new UnsupportedNmsCall("MenuType#create", "no menu constructor for " + key);
        }
    }
}
