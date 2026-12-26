package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * Paper·Craft 도우미(2026-12-17 2차) — shim 쪽. {@link PaperHelperShellTest} 가 전체 껍데기 jar 로더에서 부른다.
 * Paper 몸통이 손 도우미를 거쳐 도는지 본다: AdventureComponent.deepConverted(WRAPPER_AWARE_SERIALIZER), CraftBlockStates 블록 엔티티 NBT 상태.
 */
public final class ShimPaperHelperProbe {
    private ShimPaperHelperProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            Class<?> ac = Class.forName("io.papermc.paper.adventure.AdventureComponent");   // Paper 껍데기에만 있다 — 이름으로 부른다
            Object text = ac.getConstructor(net.kyori.adventure.text.Component.class).newInstance(net.kyori.adventure.text.Component.text("hello"));
            var converted = (net.minecraft.network.chat.Component) ac.getMethod("deepConverted").invoke(text);
            check(out, "AdventureComponent.deepConverted string", "hello", converted.getString());
            check(out, "AdventureComponent keeps the converted value", true, converted == ac.getMethod("deepConvertedIfPresent").invoke(text));
            var chest = org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(Blocks.CHEST.defaultBlockState(), null);
            check(out, "detached chest state type", org.bukkit.Material.CHEST, chest.getType());
            check(out, "detached chest state class", "CraftChest", chest.getClass().getSimpleName());
            var tag = new net.minecraft.nbt.CompoundTag();
            var name = new net.minecraft.nbt.CompoundTag();
            name.putString("minecraft:custom_name", "\"key\"");
            var lock = new net.minecraft.nbt.CompoundTag();
            lock.put("components", name);
            tag.put("lock", lock);
            var locked = (org.bukkit.block.Chest) org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(Blocks.CHEST.defaultBlockState(), tag);
            check(out, "block entity NBT loaded", "key", locked.getLock());
            var byMaterial = org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(net.minecraft.core.BlockPos.ZERO, org.bukkit.Material.STONE, null);
            check(out, "plain state by material", org.bukkit.Material.STONE, byMaterial.getType());
            var choice = new org.bukkit.inventory.RecipeChoice.MaterialChoice(org.bukkit.Material.STONE, org.bukkit.Material.DIRT);
            var ingredient = org.bukkit.craftbukkit.inventory.CraftRecipe.toIngredient(choice, true);
            check(out, "ingredient items", 2, (int) ingredient.items().count());
            check(out, "ingredient tests stone", true, ingredient.test(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE)));
            check(out, "ingredient round trip", java.util.List.of(org.bukkit.Material.STONE, org.bukkit.Material.DIRT),
                    ((org.bukkit.inventory.RecipeChoice.MaterialChoice) org.bukkit.craftbukkit.inventory.CraftRecipe.toBukkit(ingredient)).getChoices());
            String empty = null;
            try { org.bukkit.craftbukkit.inventory.CraftRecipe.toIngredient(null, false); } catch (UnsupportedOperationException e) { empty = e.getMessage(); }
            check(out, "empty choice", "Ingredients can't be empty", empty);   // 1.21.3: 빈 재료는 만들 수 없다
            check(out, "category", org.bukkit.inventory.recipe.CraftingBookCategory.REDSTONE,
                    org.bukkit.craftbukkit.inventory.CraftRecipe.getCategory(org.bukkit.craftbukkit.inventory.CraftRecipe.getCategory(org.bukkit.inventory.recipe.CraftingBookCategory.REDSTONE)));
            check(out, "cooking category", org.bukkit.inventory.recipe.CookingBookCategory.FOOD,
                    org.bukkit.craftbukkit.inventory.CraftRecipe.getCategory(org.bukkit.craftbukkit.inventory.CraftRecipe.getCategory(org.bukkit.inventory.recipe.CookingBookCategory.FOOD)));
            var mix = new io.papermc.paper.potion.PaperPotionMix(new io.papermc.paper.potion.PotionMix(new org.bukkit.NamespacedKey("probe", "mix"),
                    new org.bukkit.inventory.ItemStack(org.bukkit.Material.POTION), new org.bukkit.inventory.RecipeChoice.MaterialChoice(org.bukkit.Material.GLASS_BOTTLE),
                    new org.bukkit.inventory.RecipeChoice.MaterialChoice(org.bukkit.Material.SUGAR)));
            check(out, "potion mix input", true, mix.input().test(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE)));
            check(out, "potion mix ingredient rejects", false, mix.ingredient().test(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE)));
            var trade = new org.bukkit.craftbukkit.inventory.CraftMerchantRecipe(new org.bukkit.inventory.ItemStack(org.bukkit.Material.EMERALD, 2), 1, 9, true, 5, 0.25f, 3, 4, true);
            trade.addIngredient(new org.bukkit.inventory.ItemStack(org.bukkit.Material.WHEAT, 20));
            trade.addIngredient(new org.bukkit.inventory.ItemStack(org.bukkit.Material.PAPER, 3));
            check(out, "trade fields", java.util.List.of(1, 9, true, 5, 0.25f, 3, 4, true),
                    java.util.List.of(trade.getUses(), trade.getMaxUses(), trade.hasExperienceReward(), trade.getVillagerExperience(), trade.getPriceMultiplier(),
                            trade.getDemand(), trade.getSpecialPrice(), trade.shouldIgnoreDiscounts()));
            var offer = trade.toMinecraft();
            check(out, "offer cost A", 20, offer.baseCostA.count());
            check(out, "offer cost B", 3, offer.costB.orElseThrow().count());
            check(out, "offer result", 2, offer.result.getCount());
            trade.setUses(7);
            check(out, "uses written through to the offer", 7, offer.uses);
            var back = new org.bukkit.craftbukkit.inventory.CraftMerchantRecipe(offer);
            check(out, "offer to bukkit ingredients", 2, back.getIngredients().size());
            check(out, "offer to bukkit result", org.bukkit.Material.EMERALD, back.getResult().getType());
            // StackedContentsExtrasMap(손 복사): 정확한 재료 등록·계산
            var exactChoice = new org.bukkit.inventory.RecipeChoice.ExactChoice(new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE));
            var exactIngredient = org.bukkit.craftbukkit.inventory.CraftRecipe.toIngredient(exactChoice, true);
            var placement = net.minecraft.world.item.crafting.PlacementInfo.create(exactIngredient);
            var recipe = (net.minecraft.world.item.crafting.Recipe<?>) java.lang.reflect.Proxy.newProxyInstance(net.minecraft.world.item.crafting.Recipe.class.getClassLoader(),
                    new Class<?>[] {net.minecraft.world.item.crafting.Recipe.class}, (proxy, method, args) -> {
                        if (method.getName().equals("placementInfo")) return placement;
                        throw new UnsupportedOperationException(method.getName());
                    });
            var stacked = new net.minecraft.world.entity.player.StackedContents<io.papermc.paper.inventory.recipe.ItemOrExact>();
            var extra = new io.papermc.paper.inventory.recipe.StackedContentsExtrasMap(stacked);
            extra.initialize(recipe);
            check(out, "exact ingredients of the recipe", 1, extra.exactIngredients.size());
            var stone = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE);
            check(out, "exact stack accounted", true, extra.accountStack(stone, 3));
            check(out, "other stack not accounted", false, extra.accountStack(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT), 1));
            check(out, "counted under the exact key", 3, stacked.amounts.getInt(new io.papermc.paper.inventory.recipe.ItemOrExact.Exact(stone)));
            extra.resetExtras();
            check(out, "extras removed after reset", 0, stacked.amounts.size());
        } catch (Throwable t) {
            var w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            out.add("threw: " + w);
        } finally {
            if (server != null) server.close();
        }
        return out;
    }
}
