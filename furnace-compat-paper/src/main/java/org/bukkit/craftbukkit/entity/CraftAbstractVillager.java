package org.bukkit.craftbukkit.entity;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.MerchantRecipe;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.EntityStates;

/** Paper 1.21.1 CraftAbstractVillager: 거래 목록 읽기·쓰기. 돌려준 거래는 쓰면 바로 주민에게 반영된다(Paper CraftMerchantRecipe 처럼). */
public class CraftAbstractVillager extends org.bukkit.craftbukkit.entity.CraftAgeable implements org.bukkit.craftbukkit.inventory.CraftMerchant, org.bukkit.entity.AbstractVillager {

    private static final Class<MobState> M = MobState.class;

    public CraftAbstractVillager(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    private List<org.domi.furnace.api.entity.MerchantRecipe> raw() {
        return EntityStates.read(furnaceHandle(), M, MobState::merchantRecipes, List.<org.domi.furnace.api.entity.MerchantRecipe>of(), "AbstractVillager#getRecipes");
    }

    @Override
    public List<MerchantRecipe> getRecipes() {
        List<MerchantRecipe> out = new ArrayList<>();
        int n = raw().size();
        for (int i = 0; i < n; i++) out.add(live(i));
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public void setRecipes(List<MerchantRecipe> recipes) {
        List<org.domi.furnace.api.entity.MerchantRecipe> list = new ArrayList<>();
        for (MerchantRecipe r : recipes) list.add(toFurnace(r));
        EntityStates.write(furnaceHandle(), M, s -> s.setMerchantRecipes(list), "AbstractVillager#setRecipes");
    }

    @Override
    public MerchantRecipe getRecipe(int i) throws IndexOutOfBoundsException {
        return live(i);
    }

    @Override
    public void setRecipe(int i, MerchantRecipe recipe) throws IndexOutOfBoundsException {
        var list = new ArrayList<>(raw());
        list.set(i, toFurnace(recipe));
        EntityStates.write(furnaceHandle(), M, s -> s.setMerchantRecipes(list), "AbstractVillager#setRecipe");
    }

    @Override
    public int getRecipeCount() { return raw().size(); }

    @Override
    public boolean isTrading() { return getTrader() != null; }

    @Override
    public HumanEntity getTrader() {
        java.util.UUID id = EntityStates.read(furnaceHandle(), M, MobState::merchantTrader, null, "AbstractVillager#getTrader");
        return id == null ? null : org.bukkit.Bukkit.getPlayer(id);
    }

    @Override
    public org.bukkit.inventory.Inventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.of(this, furnaceHandle()); }

    @Override
    public void resetOffers() { EntityStates.write(furnaceHandle(), M, MobState::resetMerchantOffers, "AbstractVillager#resetOffers"); }

    private MerchantRecipe live(int i) {
        var list = raw();
        if (i < 0 || i >= list.size()) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + list.size());
        return new org.domi.furnace.compat.paper.LiveMerchantRecipe(r -> setRecipe(i, r), list.get(i));
    }

    static org.domi.furnace.api.entity.MerchantRecipe toFurnace(MerchantRecipe r) {
        List<org.bukkit.inventory.ItemStack> ing = r.getIngredients();
        var a = ing.size() > 0 ? CompatItems.toFurnace(ing.get(0)) : org.domi.furnace.api.item.ItemStack.EMPTY;
        var b = ing.size() > 1 ? CompatItems.toFurnace(ing.get(1)) : org.domi.furnace.api.item.ItemStack.EMPTY;
        return new org.domi.furnace.api.entity.MerchantRecipe(a, b, CompatItems.toFurnace(r.getResult()), r.getUses(), r.getMaxUses(),
                r.getVillagerExperience(), r.getPriceMultiplier(), r.hasExperienceReward(), r.getDemand(), r.getSpecialPrice(), r.shouldIgnoreDiscounts());
    }
}
