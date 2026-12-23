// 플러그인이 만든 상인(Furnace.createMerchant)의 손잡이 — 거래 목록은 서버 PluginMerchant 가 쥐고 어느 스레드에서든 바로 읽고 바꾼다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.api.entity.MerchantRecipe;
import org.domi.furnace.api.inventory.MerchantLink;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.menu.MerchantMenu;
import org.domi.furnace.server.trade.MerchantOffer;
import org.domi.furnace.server.trade.MerchantOffers;
import org.domi.furnace.server.trade.PluginMerchant;

final class PluginMerchantHandle implements CustomMerchant {

    private final PluginHost host;
    final PluginMerchant merchant;
    private volatile Object attachment;

    PluginMerchantHandle(PluginHost host, Text title) {
        this.host = host;
        this.merchant = new PluginMerchant(title);
        merchant.apiHandle = this;
    }

    private org.domi.furnace.server.world.ItemRegistry items() { return host.core().world().itemRegistry(); }

    @Override public Text title() { return merchant.title(); }

    @Override
    public List<MerchantRecipe> trades() {
        List<MerchantRecipe> out = new ArrayList<>();
        for (MerchantOffer o : merchant.offers()) out.add(EntityHandle.MerchantHandle.toApi(o, items()));
        return out;
    }

    @Override
    public void setTrades(List<MerchantRecipe> recipes) {
        MerchantOffers next = new MerchantOffers();
        for (MerchantRecipe r : recipes) next.add(EntityHandle.MerchantHandle.toServer(r, items()));
        merchant.setOffers(next);
    }

    @Override
    public java.util.UUID tradingPlayer() {
        var p = merchant.tradingPlayer();
        var ep = p == null ? null : p.entityPlayer();
        return ep == null ? null : ep.uuid();
    }

    @Override public Object attachment() { return attachment; }

    @Override public void attach(Object attachment) { this.attachment = attachment; }

    @Override public void furnaceOffersHook(Runnable pull) { merchant.beforeRead = pull; }

    /** 거래 창의 상대를 플러그인 쪽 손잡이로(없으면 null). */
    static MerchantLink link(PluginHost host, MerchantMenu menu) {
        var trader = menu.trader();
        var tc = menu.tradeContainer();
        java.util.function.IntSupplier selected = tc::selectionHint;
        java.util.function.IntSupplier active = () -> {
            var a = tc.activeOffer();
            return a == null ? -1 : indexOf(trader.offers(), a);
        };
        if (trader instanceof PluginMerchant pm) {
            return pm.apiHandle instanceof CustomMerchant cm ? new MerchantLink(null, cm, selected, active) : null;
        }
        if (trader instanceof org.domi.furnace.server.entity.Entity e
                && EntityHandle.of(host, e) instanceof org.domi.furnace.api.entity.Merchant m) {
            return new MerchantLink(m, null, selected, active);
        }
        return null;
    }

    private static int indexOf(MerchantOffers offers, MerchantOffer o) {
        for (int i = 0; i < offers.size(); i++) if (offers.get(i) == o) return i;
        return -1;
    }
}
