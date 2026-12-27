// Bukkit.createMerchant 가 돌려주는 상인(Paper CraftMerchantCustom): 제목과 거래 목록만 있다. 거래 목록은 서버가 쥐고 쓰면 곧바로 반영된다.
package org.bukkit.craftbukkit.inventory;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffers;
import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.compat.nms.NmsLinkedOffers;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;

public class CraftMerchantCustom extends CraftMerchant {

    public CraftMerchantCustom(String title) { this(new MinecraftMerchant(title)); }

    public CraftMerchantCustom(net.kyori.adventure.text.Component title) { this(new MinecraftMerchant(title)); }

    private CraftMerchantCustom(MinecraftMerchant merchant) {
        super(merchant);
        merchant.craftMerchant = this;
        furnaceHandle().attach(this);
    }

    /** 서버 쪽 상인에 붙은 이 객체(같은 상인은 늘 같은 객체). */
    public static CraftMerchantCustom of(CustomMerchant handle) {
        return handle.attachment() instanceof CraftMerchantCustom c ? c : new CraftMerchantCustom(new MinecraftMerchant(handle));
    }

    @Override
    public MinecraftMerchant getMerchant() { return (MinecraftMerchant) super.getMerchant(); }

    @Override
    public String toString() { return "CraftMerchantCustom"; }

    /** Paper: 플러그인이 만든 상인의 NMS 쪽. 거래 목록과 거래 중인 플레이어는 서버의 것이고, 나머지 메서드의 몸통은 Paper 그대로다(전체 껍데기가 채운다). */
    public static class MinecraftMerchant implements net.minecraft.world.item.trading.Merchant {

        private final CustomMerchant handle;
        private final Component title;
        private NmsLinkedOffers offers;
        private Player tradingPlayer;
        /** {@link #tradingPlayer} 가 플러그인이 넣은 값이 아니라 서버에서 읽은 값인가. */
        private boolean fromServer;
        protected CraftMerchant craftMerchant;

        public MinecraftMerchant(String title) {
            this(Compat.furnace().createMerchant(Compat.text(requireTitle(title))));
        }

        public MinecraftMerchant(net.kyori.adventure.text.Component title) {
            this(Compat.furnace().createMerchant(AdventureBridge.textOrEmpty(requireTitle(title))));
        }

        private MinecraftMerchant(CustomMerchant handle) {
            this.handle = handle;
            this.title = Component.fromFurnace(handle.title());
        }

        private static <T> T requireTitle(T title) {
            if (title == null) throw new IllegalArgumentException("Title cannot be null");
            return title;
        }

        /** 호환 모듈 전용: 서버 쪽 상인. */
        public CustomMerchant furnaceHandle() { return handle; }

        @Override
        public CraftMerchant getCraftMerchant() { return craftMerchant; }

        @Override
        public synchronized void setTradingPlayer(Player customer) {
            tradingPlayer = customer;
            fromServer = false;
        }

        @Override
        public synchronized Player getTradingPlayer() {
            java.util.UUID id = handle.tradingPlayer();
            var live = id == null ? null : org.bukkit.Bukkit.getPlayer(id);
            if (live != null || fromServer) {
                tradingPlayer = live == null ? null : ((org.bukkit.craftbukkit.entity.CraftPlayer) live).getHandle();
                fromServer = live != null;
            }
            return tradingPlayer;
        }

        /** 상인마다 같은 목록이고, 고치면 서버의 거래가 바뀐다. */
        @Override
        public synchronized MerchantOffers getOffers() {
            if (offers == null) offers = new NmsLinkedOffers(handle);
            return offers.view();
        }

        public Component getScoreboardDisplayName() { return title; }
    }
}
