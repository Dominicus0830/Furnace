// 주민 거래 목록(거래창을 열 때). 값은 ItemStack — 재료의 components 는 "같아야 하는 컴포넌트"(조건)이고, 결과는 빈 것이 안 된다.
// 조건 컴포넌트가 아닌 제거 표시 같은 틀린 재료는 보낼 때 코덱이 거절한다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundMerchantOffersPacket(int containerId, List<Offer> offers, int villagerLevel, int villagerXp, boolean showProgress, boolean canRestock)
        implements ClientboundPacket, FieldBacked {

    /** 거래 하나. outOfStock 이 참이면 받은 클라이언트는 uses 를 maxUses 로 맞춘다. */
    public record Offer(ItemStack baseCostA, ItemStack result, Optional<ItemStack> costB, boolean outOfStock, int uses, int maxUses, int xp,
                        int specialPriceDiff, float priceMultiplier, int demand) {
        public Offer {
            Objects.requireNonNull(baseCostA, "baseCostA");
            Objects.requireNonNull(result, "result");
            Objects.requireNonNull(costB, "costB");
        }
    }

    public ClientboundMerchantOffersPacket { offers = List.copyOf(Objects.requireNonNull(offers, "offers")); }

    @Override
    public PacketType<ClientboundMerchantOffersPacket> type() { return PacketTypes.Clientbound.MERCHANT_OFFERS; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> l = new ArrayList<>();
        for (Offer o : offers) {
            var m = new LinkedHashMap<String, Object>();
            m.put("base_cost_a", o.baseCostA());
            m.put("result", o.result());
            m.put("cost_b", o.costB());
            m.put("out_of_stock", o.outOfStock());
            m.put("uses", o.uses());
            m.put("max_uses", o.maxUses());
            m.put("xp", o.xp());
            m.put("special_price_diff", o.specialPriceDiff());
            m.put("price_multiplier", o.priceMultiplier());
            m.put("demand", o.demand());
            l.add(PacketStruct.of(m));
        }
        return PacketStruct.of().with("container_id", containerId).with("offers", l).with("villager_level", villagerLevel)
                .with("villager_xp", villagerXp).with("show_progress", showProgress).with("can_restock", canRestock);
    }

    @SuppressWarnings("unchecked")
    public static ClientboundMerchantOffersPacket of(PacketStruct f) {
        List<Offer> l = new ArrayList<>();
        for (Object x : (List<?>) f.get("offers")) {
            PacketStruct s = (PacketStruct) x;
            l.add(new Offer((ItemStack) s.get("base_cost_a"), (ItemStack) s.get("result"), (Optional<ItemStack>) s.get("cost_b"), (Boolean) s.get("out_of_stock"),
                    (Integer) s.get("uses"), (Integer) s.get("max_uses"), (Integer) s.get("xp"), (Integer) s.get("special_price_diff"),
                    (Float) s.get("price_multiplier"), (Integer) s.get("demand")));
        }
        return new ClientboundMerchantOffersPacket((Integer) f.get("container_id"), l, (Integer) f.get("villager_level"), (Integer) f.get("villager_xp"),
                (Boolean) f.get("show_progress"), (Boolean) f.get("can_restock"));
    }
}
