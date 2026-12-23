package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/** 서버가 연 석재 절단기의 레시피 목록과 거래 창의 거래 목록·지불 칸 옮기기(껍데기 로더 안). */
public final class ShimMenuInnerProbe {
    private ShimMenuInnerProbe() {}

    /** 틀린 점 목록(비면 통과). */
    public static List<String> run(String vanillaRoot) throws Exception {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        DataPackManager packs = null;
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            Path world = Files.createTempDirectory("o3-menu-inner");
            packs = DataPackManager.start(Path.of(vanillaRoot), world,
                    LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of()),
                    RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
            server.internals().dataPacks(packs);
            TestPlayer t = server.join("Cutter");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();
            var at = p.getLocation().add(1, 0, 0);
            var spot = new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            server.onRegion(spot, () -> {
                at.getBlock().setType(Material.STONECUTTER);
                return null;
            });
            server.tick(2);
            t.sendPacket(0x38, b -> {
                Types.writeVarInt(b, 0);
                b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
                Types.writeVarInt(b, 1);
                b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
                b.writeBoolean(false);
                Types.writeVarInt(b, 1);
            });
            server.tick(3);
            server.onRegion(spot, () -> {
                try {
                    AbstractContainerMenu menu = FieldRedirects.get$Player$containerMenu(sp);
                    menu.getSlot(0).set(new ItemStack(Items.STONE, 4));
                    @SuppressWarnings("unchecked")
                    List<Object> recipes = (List<Object>) call(menu, "getRecipes");
                    if (recipes.size() < 3) out.add("stone recipes: " + recipes.size());
                    if (recipes != call(menu, "getRecipes")) out.add("getRecipes gave another list object");
                    Object manager = call(sp.level(), "getRecipeManager");
                    var byKey = manager.getClass().getMethod("byKey", net.minecraft.resources.ResourceLocation.class);
                    Object first = recipes.get(0);
                    Object looked = ((java.util.Optional<?>) byKey.invoke(manager, call(first, "id"))).orElseThrow();
                    if (looked != first) out.add("recipe element is not the manager's object");
                    Object second = recipes.get(1);
                    int before = recipes.size();
                    recipes.remove(0);
                    if (recipes.size() != before - 1 || recipes.get(0) != second) out.add("remove did not reach the window: " + recipes.size());
                    if (!(boolean) menu.getClass().getMethod("clickMenuButton", net.minecraft.world.entity.player.Player.class, int.class).invoke(menu, sp, 0)) {
                        out.add("button refused");
                    }
                    if (menu.getSlot(1).getItem().isEmpty()) out.add("no result after the button");
                    recipes.clear();
                    if (!recipes.isEmpty()) out.add("clear left " + recipes.size());
                    return null;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            p.closeInventory();
            server.tick(2);
            org.bukkit.inventory.Merchant merchant = Bukkit.createMerchant("t");
            var trade = new org.bukkit.inventory.MerchantRecipe(new org.bukkit.inventory.ItemStack(Material.DIAMOND), 9);
            trade.addIngredient(new org.bukkit.inventory.ItemStack(Material.EMERALD, 3));
            merchant.setRecipes(List.of(trade));
            server.onRegion(spot, () -> p.openMerchant(merchant, true));
            server.tick(3);
            server.onRegion(spot, () -> {
                try {
                    AbstractContainerMenu menu = FieldRedirects.get$Player$containerMenu(sp);
                    Object offers = call(menu, "getOffers");
                    if (offers != call(menu, "getOffers")) out.add("getOffers gave another list object");
                    if (((List<?>) offers).size() != 1) out.add("offers: " + ((List<?>) offers).size());
                    Object offer = ((List<?>) offers).get(0);
                    offer.getClass().getField("specialPriceDiff").setInt(offer, 2);
                    call(menu, "getOffers");
                    if (merchant.getRecipe(0).getSpecialPrice() != 2) out.add("edited offer did not reach the merchant: " + merchant.getRecipe(0).getSpecialPrice());
                    p.getInventory().setItem(0, new org.bukkit.inventory.ItemStack(Material.EMERALD, 10));
                    var cost = offer.getClass().getMethod("getItemCostA").invoke(offer);
                    var move = menu.getClass().getDeclaredMethod("moveFromInventoryToPaymentSlot", int.class, Class.forName("net.minecraft.world.item.trading.ItemCost"));
                    move.setAccessible(true);
                    move.invoke(menu, 0, cost);
                    if (menu.getSlot(0).getItem().getCount() != 10 || p.getInventory().getItem(0) != null) {
                        out.add("payment slot " + menu.getSlot(0).getItem().getCount() + ", inventory " + p.getInventory().getItem(0));
                    }
                    return null;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            t.close();
        } finally {
            if (packs != null) packs.close();
            server.close();
        }
        return out;
    }

    private static Object call(Object target, String name) throws Exception {
        var m = target.getClass().getMethod(name);
        m.setAccessible(true);
        return m.invoke(target);
    }
}
