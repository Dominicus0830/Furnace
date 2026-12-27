package org.bukkit.craftbukkit.inventory;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ComplexRecipe;
import org.bukkit.inventory.ItemStack;

/** 갑옷 염색 같은 특수 제작 레시피(결과는 입력에 따라 달라 공기). 서버에 이미 있는 것이라 다시 올릴 수 없다. */
public class CraftComplexRecipe implements CraftRecipe, ComplexRecipe {

    private final NamespacedKey key;
    private final ItemStack result;

    public CraftComplexRecipe(NamespacedKey key, ItemStack result) {
        this.key = key;
        this.result = result;
    }

    public CraftComplexRecipe(NamespacedKey key, ItemStack result, net.minecraft.world.item.crafting.CustomRecipe recipe) { this(key, result); }

    /** Paper 생성자({@code CustomRecipe#toBukkitRecipe}). */
    public CraftComplexRecipe(net.minecraft.world.item.crafting.CustomRecipe recipe) {
        this(org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(recipe.getId()),
                org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(recipe.getResultItem(net.minecraft.server.MinecraftServer.getServer().registryAccess())));
    }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public ItemStack getResult() { return result.clone(); }

    @Override
    public void addToCraftingManager() {
        if (org.domi.furnace.compat.paper.Compat.furnace().recipes().get(getKey().toString()).isPresent()) {
            throw new IllegalStateException("Duplicate recipe ignored with ID " + getKey());
        }
        throw new UnsupportedOperationException("Cannot add custom complex recipe");
    }
}
