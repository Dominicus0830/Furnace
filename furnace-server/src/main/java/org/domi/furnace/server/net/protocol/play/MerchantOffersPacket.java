// 거래 목록(clientbound merchant_offers): 창 id, 거래들, 주민 레벨, 경험치, 진행 막대 표시, 재입고 가능.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.trade.ItemCost;
import org.domi.furnace.server.trade.MerchantOffer;
import org.domi.furnace.server.trade.MerchantOffers;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket")
public record MerchantOffersPacket(int containerId, MerchantOffers offers, int villagerLevel, int villagerXp, boolean showProgress, boolean canRestock)
        implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_MERCHANT_OFFERS;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, containerId);
        Types.writeVarInt(buf, offers.size());
        for (MerchantOffer o : offers) {
            ContainerSetContent.writeSlot(buf, o.baseCostA().stack());
            ContainerSetContent.writeSlot(buf, o.result());
            ContainerSetContent.writeSlot(buf, o.costB().map(ItemCost::stack).orElse(ItemStack.EMPTY));
            buf.writeBoolean(o.isOutOfStock());
            buf.writeInt(o.uses());
            buf.writeInt(o.maxUses());
            buf.writeInt(o.xp());
            buf.writeInt(o.specialPriceDiff());
            buf.writeFloat(o.priceMultiplier());
            buf.writeInt(o.demand());
        }
        Types.writeVarInt(buf, villagerLevel);
        Types.writeVarInt(buf, villagerXp);
        buf.writeBoolean(showProgress);
        buf.writeBoolean(canRestock);
    }
}
