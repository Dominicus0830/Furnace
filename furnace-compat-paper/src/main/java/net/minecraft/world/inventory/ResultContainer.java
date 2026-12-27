package net.minecraft.world.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.InventoryHolder;

/** 제작·모루·대장장이 창의 결과 칸 하나짜리 컨테이너. 칸 번호와 상관없이 늘 그 한 칸이다. */
public class ResultContainer implements Container, RecipeHolder {

    private final NonNullList<ItemStack> itemStacks = NonNullList.withSize(1, ItemStack.EMPTY);
    private Recipe<?> recipeUsed;
    private int maxStack = 64;
    private Supplier<? extends InventoryHolder> holderCreator;
    private InventoryHolder holder;

    public ResultContainer() {}

    /** Paper: 주인은 처음 물을 때 만든다. */
    public ResultContainer(Supplier<? extends InventoryHolder> holderCreator) { this.holderCreator = holderCreator; }

    @Override public int getContainerSize() { return 1; }

    @Override public boolean isEmpty() { return itemStacks.get(0).isEmpty(); }

    @Override public ItemStack getItem(int index) { return itemStacks.get(0); }

    /** 결과는 나눠 꺼낼 수 없다: 몇 개를 달라고 하든 통째로 꺼낸다. */
    @Override public ItemStack removeItem(int index, int amount) { return removeItemNoUpdate(index); }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        ItemStack was = itemStacks.get(0);
        itemStacks.set(0, ItemStack.EMPTY);
        return was;
    }

    @Override public void setItem(int index, ItemStack stack) { itemStacks.set(0, stack); }

    @Override public void setChanged() {}

    @Override public boolean stillValid(Player player) { return true; }

    @Override public void clearContent() { itemStacks.set(0, ItemStack.EMPTY); }

    public void setRecipeUsed(Recipe<?> recipe) { recipeUsed = recipe; }

    public Recipe<?> getRecipeUsed() { return recipeUsed; }

    @Override public int getMaxStackSize() { return maxStack; }

    @Override public void setMaxStackSize(int size) { maxStack = size; }

    @Override public List<ItemStack> getContents() { return itemStacks; }

    @Override
    public InventoryHolder getOwner() {
        if (holder == null && holderCreator != null) holder = holderCreator.get();
        return holder;
    }

    @Override public void onOpen(CraftHumanEntity who) {}

    @Override public void onClose(CraftHumanEntity who) {}

    @Override public List<HumanEntity> getViewers() { return new ArrayList<>(); }

    @Override public org.bukkit.Location getLocation() { return null; }
}
