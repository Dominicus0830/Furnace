// Bukkit.createMerchant 가 돌려주는 상인(Paper CraftMerchantCustom): 제목과 거래 목록만 있다. 거래 목록은 서버가 쥐고 쓰면 곧바로 반영된다.
package org.bukkit.craftbukkit.inventory;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.MerchantRecipe;
import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.LiveMerchantRecipe;

public class CraftMerchantCustom implements CraftMerchant {

    private final CustomMerchant handle;

    public CraftMerchantCustom(String title) {
        this(Compat.furnace().createMerchant(title == null ? org.domi.furnace.api.text.Text.empty() : Compat.text(title)));
    }

    public CraftMerchantCustom(net.kyori.adventure.text.Component title) {
        this(Compat.furnace().createMerchant(AdventureBridge.textOrEmpty(title)));
    }

    private CraftMerchantCustom(CustomMerchant handle) {
        this.handle = handle;
        handle.attach(this);
    }

    /** 서버 쪽 상인에 붙은 이 객체(같은 상인은 늘 같은 객체). */
    public static CraftMerchantCustom of(CustomMerchant handle) {
        return handle.attachment() instanceof CraftMerchantCustom c ? c : new CraftMerchantCustom(handle);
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
    public String toString() { return "CraftMerchantCustom"; }
}
