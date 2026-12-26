// 상인 몸통(Paper CraftMerchant): 거래 목록은 서버가 쥐고 쓰면 곧바로 반영된다.
package org.bukkit.craftbukkit.inventory;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.MerchantRecipe;
import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.compat.paper.LiveMerchantRecipe;

/** 1.20.1 Paper 처럼 CraftMerchant 는 클래스이고 CraftMerchantCustom 이 잇는다. */
public class CraftMerchant implements org.bukkit.inventory.Merchant {

    private final CustomMerchant handle;

    protected CraftMerchant(CustomMerchant handle) {
        this.handle = handle;
        handle.attach(this);
    }

    public CustomMerchant furnaceHandle() { return handle; }

    private org.domi.furnace.compat.nms.NmsLinkedOffers offers;

    /** NMS {@code MerchantMenu#getOffers} 의 목록(상인마다 하나). */
    public synchronized org.domi.furnace.compat.nms.NmsLinkedOffers furnaceOffers() {
        if (offers == null) offers = new org.domi.furnace.compat.nms.NmsLinkedOffers(handle);
        return offers;
    }

    @Override
    public List<MerchantRecipe> getRecipes() {
        List<MerchantRecipe> out = new ArrayList<>();
        int n = handle.trades().size();
        for (int i = 0; i < n; i++) out.add(live(i));
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public void setRecipes(List<MerchantRecipe> recipes) {
        List<org.domi.furnace.api.entity.MerchantRecipe> list = new ArrayList<>();
        for (MerchantRecipe r : recipes) list.add(LiveMerchantRecipe.toFurnace(r));
        handle.setTrades(list);
    }

    @Override
    public MerchantRecipe getRecipe(int i) throws IndexOutOfBoundsException { return live(i); }

    @Override
    public void setRecipe(int i, MerchantRecipe recipe) throws IndexOutOfBoundsException {
        var list = new ArrayList<>(handle.trades());
        list.set(i, LiveMerchantRecipe.toFurnace(recipe));
        handle.setTrades(list);
    }

    @Override
    public int getRecipeCount() { return handle.trades().size(); }

    @Override
    public boolean isTrading() { return getTrader() != null; }

    @Override
    public HumanEntity getTrader() {
        java.util.UUID id = handle.tradingPlayer();
        return id == null ? null : org.bukkit.Bukkit.getPlayer(id);
    }

    private MerchantRecipe live(int i) {
        var list = handle.trades();
        if (i < 0 || i >= list.size()) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + list.size());
        return new LiveMerchantRecipe(r -> setRecipe(i, r), list.get(i));
    }

    @Override
    public String toString() { return "CraftMerchant"; }
}
