package org.domi.furnace.compat.paper;

import java.util.List;
import java.util.function.Consumer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;

/** 상인의 거래 하나를 비추는 Bukkit 거래(Paper CraftMerchantRecipe 처럼): 값을 바꾸면 곧바로 sink 가 그 자리에 쓴다. */
public final class LiveMerchantRecipe extends MerchantRecipe {

    private final Consumer<MerchantRecipe> sink;
    private boolean loading = true;

    public LiveMerchantRecipe(Consumer<MerchantRecipe> sink, org.domi.furnace.api.entity.MerchantRecipe d) {
        super(CompatItems.copyOf(d.result()), d.uses(), d.maxUses(), d.rewardExp(), d.xp(), d.priceMultiplier(), d.demand(), d.specialPrice(), d.ignoreDiscounts());
        this.sink = sink;
        super.addIngredient(CompatItems.copyOf(d.ingredient1()));
        if (!d.ingredient2().isEmpty()) super.addIngredient(CompatItems.copyOf(d.ingredient2()));
        loading = false;
    }

    private void flush() {
        if (!loading) sink.accept(this);
    }

    @Override public void setUses(int uses) { super.setUses(uses); flush(); }
    @Override public void setMaxUses(int maxUses) { super.setMaxUses(maxUses); flush(); }
    @Override public void setDemand(int demand) { super.setDemand(demand); flush(); }
    @Override public void setSpecialPrice(int specialPrice) { super.setSpecialPrice(specialPrice); flush(); }
    @Override public void setExperienceReward(boolean flag) { super.setExperienceReward(flag); flush(); }
    @Override public void setVillagerExperience(int xp) { super.setVillagerExperience(xp); flush(); }
    @Override public void setPriceMultiplier(float m) { super.setPriceMultiplier(m); flush(); }
    @Override public void setIgnoreDiscounts(boolean v) { super.setIgnoreDiscounts(v); flush(); }
    @Override public void addIngredient(ItemStack item) { super.addIngredient(item); flush(); }
    @Override public void removeIngredient(int i) { super.removeIngredient(i); flush(); }
    @Override public void setIngredients(List<ItemStack> ingredients) { super.setIngredients(ingredients); flush(); }

    /** Bukkit 거래 → Furnace 거래 레코드. */
    public static org.domi.furnace.api.entity.MerchantRecipe toFurnace(MerchantRecipe r) {
        java.util.List<org.bukkit.inventory.ItemStack> ing = r.getIngredients();
        var a = ing.size() > 0 ? CompatItems.toFurnace(ing.get(0)) : org.domi.furnace.api.item.ItemStack.EMPTY;
        var b = ing.size() > 1 ? CompatItems.toFurnace(ing.get(1)) : org.domi.furnace.api.item.ItemStack.EMPTY;
        return new org.domi.furnace.api.entity.MerchantRecipe(a, b, CompatItems.toFurnace(r.getResult()), r.getUses(), r.getMaxUses(),
                r.getVillagerExperience(), r.getPriceMultiplier(), r.hasExperienceReward(), r.getDemand(), r.getSpecialPrice(), r.shouldIgnoreDiscounts());
    }
}
