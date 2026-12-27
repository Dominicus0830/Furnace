// 상인 몸통(Paper CraftMerchant): NMS 상인의 거래 목록을 비춘다. 플러그인이 만든 상인의 목록은 서버가 쥐고 쓰면 곧바로 반영된다.
package org.bukkit.craftbukkit.inventory;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.trading.MerchantOffer;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.MerchantRecipe;
import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.compat.paper.LiveMerchantRecipe;

/** 1.20.1 Paper 처럼 CraftMerchant 는 클래스이고 CraftMerchantCustom 이 잇는다. */
public class CraftMerchant implements org.bukkit.inventory.Merchant {

    /** Paper: 감싼 NMS 상인(플러그인이 만든 상인은 {@link CraftMerchantCustom.MinecraftMerchant}). */
    protected final net.minecraft.world.item.trading.Merchant merchant;
    /** 플러그인이 만든 상인의 서버 쪽 짝. NMS 상인을 감쌌으면 null. */
    private final CustomMerchant handle;

    public CraftMerchant(net.minecraft.world.item.trading.Merchant merchant) {
        this.merchant = merchant;
        this.handle = merchant instanceof CraftMerchantCustom.MinecraftMerchant m ? m.furnaceHandle() : null;
    }

    public net.minecraft.world.item.trading.Merchant getMerchant() { return merchant; }

    public CustomMerchant furnaceHandle() { return handle; }

    @Override
    public List<MerchantRecipe> getRecipes() {
        List<MerchantRecipe> out = new ArrayList<>();
        if (handle == null) {
            for (MerchantOffer o : merchant.getOffers()) out.add(o.asBukkit());
            return List.copyOf(out);
        }
        int n = handle.trades().size();
        for (int i = 0; i < n; i++) out.add(live(i));
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public void setRecipes(List<MerchantRecipe> recipes) {
        if (handle == null) {
            var offers = merchant.getOffers();
            offers.clear();
            for (MerchantRecipe r : recipes) offers.add(CraftMerchantRecipe.fromBukkit(r).toMinecraft());
            return;
        }
        List<org.domi.furnace.api.entity.MerchantRecipe> list = new ArrayList<>();
        for (MerchantRecipe r : recipes) list.add(LiveMerchantRecipe.toFurnace(r));
        handle.setTrades(list);
    }

    @Override
    public MerchantRecipe getRecipe(int i) throws IndexOutOfBoundsException { return handle == null ? merchant.getOffers().get(i).asBukkit() : live(i); }

    @Override
    public void setRecipe(int i, MerchantRecipe recipe) throws IndexOutOfBoundsException {
        if (handle == null) {
            merchant.getOffers().set(i, CraftMerchantRecipe.fromBukkit(recipe).toMinecraft());
            return;
        }
        var list = new ArrayList<>(handle.trades());
        list.set(i, LiveMerchantRecipe.toFurnace(recipe));
        handle.setTrades(list);
    }

    @Override
    public int getRecipeCount() { return handle == null ? merchant.getOffers().size() : handle.trades().size(); }

    @Override
    public boolean isTrading() { return getTrader() != null; }

    @Override
    public HumanEntity getTrader() {
        var trader = merchant.getTradingPlayer();
        return trader == null ? null : (HumanEntity) trader.getBukkitEntity();
    }

    private MerchantRecipe live(int i) {
        var list = handle.trades();
        if (i < 0 || i >= list.size()) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + list.size());
        return new LiveMerchantRecipe(r -> setRecipe(i, r), list.get(i));
    }

    @Override
    public int hashCode() { return merchant.hashCode(); }

    @Override
    public boolean equals(Object obj) { return obj instanceof CraftMerchant m && m.merchant.equals(merchant); }
}
