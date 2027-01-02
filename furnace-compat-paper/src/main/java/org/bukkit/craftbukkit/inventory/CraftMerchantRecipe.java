package org.bukkit.craftbukkit.inventory;

import java.util.Optional;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.bukkit.inventory.MerchantRecipe;

/**
 * Paper CraftMerchantRecipe: Bukkit 거래 ↔ NMS MerchantOffer. MerchantOffer·ItemCost 는 전체 껍데기(ref 틀)이고,
 * 필드는 Paper 몸통 복사가 만든 객체의 값이다. 바이트코드(javap -c)와 같은 순서로 옮겼다.
 */
public class CraftMerchantRecipe extends MerchantRecipe {

    private final MerchantOffer handle;

    public CraftMerchantRecipe(MerchantOffer merchantRecipe) {
        super(CraftItemStack.asBukkitCopy(merchantRecipe.result), 0);
        this.handle = merchantRecipe;
        addIngredient(CraftItemStack.asBukkitCopy(merchantRecipe.baseCostA.itemStack()));
        merchantRecipe.costB.ifPresent(cost -> addIngredient(CraftItemStack.asBukkitCopy(cost.itemStack())));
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
        this.handle = new MerchantOffer(new ItemCost(Items.AIR.builtInRegistryHolder(), 1, DataComponentExactPredicate.EMPTY, new ItemStack(Items.AIR, 1)),
                Optional.empty(), CraftItemStack.asNMSCopy(result), uses, maxUses, experience, priceMultiplier, demand, ignoreDiscounts, this);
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

    private static ItemCost cost(org.bukkit.inventory.ItemStack ingredient) {
        ItemStack stack = CraftItemStack.asNMSCopy(ingredient);
        // Paper: DataComponentExactPredicate.allOf(PatchedDataComponentMap.fromPatch(EMPTY, patch)) — 바뀐 값(지운 것 제외)만 순서대로 기대값으로
        DataComponentExactPredicate.Builder builder = DataComponentExactPredicate.builder();
        for (var entry : stack.getComponentsPatch().entrySet()) {
            if (entry.getValue().isPresent()) expect(builder, entry.getKey(), entry.getValue().get());
        }
        DataComponentExactPredicate predicate = builder.build();
        return new ItemCost(stack.getItemHolder(), stack.getCount(), predicate, stack);
    }

    @SuppressWarnings("unchecked")
    private static <T> void expect(DataComponentExactPredicate.Builder builder, net.minecraft.core.component.DataComponentType<?> type, Object value) {
        builder.expect((net.minecraft.core.component.DataComponentType<? super T>) type, (T) value);
    }

    public MerchantOffer toMinecraft() {
        com.google.common.base.Preconditions.checkState(!getIngredients().isEmpty(), "No offered ingredients");
        handle.baseCostA = cost(getIngredients().get(0));
        if (getIngredients().size() > 1) {
            handle.costB = Optional.of(cost(getIngredients().get(1)));
        } else {
            handle.costB = Optional.empty();
        }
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
