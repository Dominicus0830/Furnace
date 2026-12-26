package org.bukkit.craftbukkit.inventory;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.bukkit.inventory.MerchantRecipe;

/**
 * Paper CraftMerchantRecipe: Bukkit 거래 ↔ NMS MerchantOffer. MerchantOffer 는 전체 껍데기(ref 틀)이고,
 * 필드는 Paper 몸통 복사가 만든 객체의 값이다. 바이트코드(javap -c)와 같은 순서로 옮겼다.
 */
public class CraftMerchantRecipe extends MerchantRecipe {

    private final MerchantOffer handle;

    public CraftMerchantRecipe(MerchantOffer merchantRecipe) {
        super(CraftItemStack.asBukkitCopy(merchantRecipe.result), 0);
        this.handle = merchantRecipe;
        addIngredient(CraftItemStack.asBukkitCopy(merchantRecipe.baseCostA));
        addIngredient(CraftItemStack.asBukkitCopy(merchantRecipe.costB));
    }

    public CraftMerchantRecipe(org.bukkit.inventory.ItemStack result, int uses, int maxUses, boolean experienceReward, int experience, float priceMultiplier) {
        this(result, uses, maxUses, experienceReward, experience, priceMultiplier, 0, 0);
    }

    public CraftMerchantRecipe(org.bukkit.inventory.ItemStack result, int uses, int maxUses, boolean experienceReward, int experience, float priceMultiplier, boolean ignoreDiscounts) {
        this(result, uses, maxUses, experienceReward, experience, priceMultiplier, 0, 0, ignoreDiscounts);
    }

    public CraftMerchantRecipe(org.bukkit.inventory.ItemStack result, int uses, int maxUses, boolean experienceReward, int experience, float priceMultiplier, int demand, int specialPrice) {
        this(result, uses, maxUses, experienceReward, experience, priceMultiplier, demand, specialPrice, false);
    }

    public CraftMerchantRecipe(org.bukkit.inventory.ItemStack result, int uses, int maxUses, boolean experienceReward, int experience, float priceMultiplier,
            int demand, int specialPrice, boolean ignoreDiscounts) {
        super(result, uses, maxUses, experienceReward, experience, priceMultiplier, demand, specialPrice, ignoreDiscounts);
        this.handle = new MerchantOffer(ItemStack.EMPTY, ItemStack.EMPTY, CraftItemStack.asNMSCopy(result), uses, maxUses, experience, priceMultiplier, demand, ignoreDiscounts, this);
        setSpecialPrice(specialPrice);
        setExperienceReward(experienceReward);
    }

    @Override
    public int getSpecialPrice() { return handle.getSpecialPriceDiff(); }

    @Override
    public void setSpecialPrice(int specialPrice) { handle.specialPriceDiff = specialPrice; }

    @Override
    public int getDemand() { return handle.demand; }

    @Override
    public void setDemand(int demand) { handle.demand = demand; }

    @Override
    public int getUses() { return handle.uses; }

    @Override
    public void setUses(int uses) { handle.uses = uses; }

    @Override
    public int getMaxUses() { return handle.maxUses; }

    @Override
    public void setMaxUses(int maxUses) { handle.maxUses = maxUses; }

    @Override
    public boolean hasExperienceReward() { return handle.rewardExp; }

    @Override
    public void setExperienceReward(boolean flag) { handle.rewardExp = flag; }

    @Override
    public int getVillagerExperience() { return handle.xp; }

    @Override
    public void setVillagerExperience(int villagerExperience) { handle.xp = villagerExperience; }

    @Override
    public float getPriceMultiplier() { return handle.priceMultiplier; }

    @Override
    public void setPriceMultiplier(float priceMultiplier) { handle.priceMultiplier = priceMultiplier; }

    @Override
    public boolean shouldIgnoreDiscounts() { return handle.ignoreDiscounts; }

    @Override
    public void setIgnoreDiscounts(boolean ignoreDiscounts) { handle.ignoreDiscounts = ignoreDiscounts; }

    public MerchantOffer toMinecraft() {
        List<org.bukkit.inventory.ItemStack> ingredients = getIngredients();
        com.google.common.base.Preconditions.checkState(!ingredients.isEmpty(), "No offered ingredients");
        handle.baseCostA = CraftItemStack.asNMSCopy(ingredients.get(0));
        handle.costB = ingredients.size() > 1 ? CraftItemStack.asNMSCopy(ingredients.get(1)) : ItemStack.EMPTY;
        return handle;
    }

    public static CraftMerchantRecipe fromBukkit(MerchantRecipe recipe) {
        if (recipe instanceof CraftMerchantRecipe craft) return craft;
        CraftMerchantRecipe craft = new CraftMerchantRecipe(recipe.getResult(), recipe.getUses(), recipe.getMaxUses(), recipe.hasExperienceReward(),
                recipe.getVillagerExperience(), recipe.getPriceMultiplier(), recipe.getDemand(), recipe.getSpecialPrice(), recipe.shouldIgnoreDiscounts());
        craft.setIngredients(recipe.getIngredients());
        return craft;
    }
}
