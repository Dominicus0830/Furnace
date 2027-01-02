package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.domi.furnace.api.entity.CustomMerchant;
import org.domi.furnace.api.entity.MerchantRecipe;

/**
 * 바닐라 {@code AbstractVillager.offers}(2026-12-18): 서버 상인의 거래 목록에 묶인 껍데기 목록 하나(상인마다 같은 객체).
 * 서버가 주인이다. 플러그인이 이 목록이나 거래 값(MerchantOffer)을 고치면 다음 두 때에 서버로 되쓴다 — 이 필드를 다시 읽을 때, 그리고 서버가
 * 거래 목록을 읽기 직전(서버 상인의 {@code offers()} 갈고리). 서버가 목록을 바꿨으면(거래·재입고·수요) 다음에 읽을 때 껍데기 목록이 따라간다.
 * 월드에 없는 상인은 껍데기 목록이 제 값이다(서버가 없다). 거래 값의 컴포넌트 조건은 거래 아이템의 모든 컴포넌트다(Paper 가 만든 값과 같다).
 */
public final class NmsLinkedOffers {

    /** 거래 목록의 주인: 월드의 상인 엔티티 또는 플러그인이 만든 상인. */
    private interface Owner {
        boolean linked();

        Object edit(String op, List<MerchantRecipe> value, Runnable pull);
    }

    private final Owner owner;
    private final MerchantOffers list = new MerchantOffers();
    /** 서버와 마지막으로 맞춘 값(껍데기 목록이 이 값과 다르면 플러그인이 고친 것). */
    private List<MerchantRecipe> synced;
    private boolean hooked;
    private boolean pushing;

    public NmsLinkedOffers(Mob mob) {
        this.owner = new Owner() {
            @Override public boolean linked() { return mob.furnaceHandleOrNull() != null; }

            @Override public Object edit(String op, List<MerchantRecipe> value, Runnable pull) {
                return mob.furnaceOffersEdit("AbstractVillager#offers", op, value, pull);
            }
        };
    }

    public NmsLinkedOffers(CustomMerchant merchant) {
        this.owner = new Owner() {
            @Override public boolean linked() { return true; }

            @Override public Object edit(String op, List<MerchantRecipe> value, Runnable pull) {
                switch (op) {
                    case "read" -> { return merchant.trades(); }
                    case "hook" -> merchant.furnaceOffersHook(pull);
                    case "write" -> merchant.setTrades(value);
                    case "reset" -> merchant.setTrades(List.of());
                    default -> throw new IllegalArgumentException(op);
                }
                return null;
            }
        };
    }

    private boolean linked() { return owner.linked(); }

    /** 필드 읽기: 고친 것은 서버로 되쓰고, 서버가 바꾼 것은 가져온다. */
    public synchronized MerchantOffers view() {
        if (!linked()) return list;
        hook();
        List<MerchantRecipe> mine = recipes(list);
        if (synced != null && !mine.equals(synced)) { push(mine); return list; }
        @SuppressWarnings("unchecked")
        List<MerchantRecipe> server = (List<MerchantRecipe>) owner.edit("read", null, null);
        if (!server.equals(synced)) {
            list.clear();
            for (MerchantRecipe r : server) list.add(offer(r));
            synced = server;
        }
        return list;
    }

    /** 필드 쓰기: 받은 목록의 내용을 서버 거래 목록으로 삼는다(같은 객체면 되쓰기만). null 은 버리고 다시 만든다. */
    public synchronized void assign(MerchantOffers value) {
        if (value == null) {
            if (linked()) { owner.edit("reset", null, null); synced = null; }
            list.clear();
            return;
        }
        if (value != list) { List<MerchantOffer> copy = new ArrayList<>(value); list.clear(); list.addAll(copy); }
        if (linked()) { hook(); push(recipes(list)); }
    }

    private void hook() {
        if (hooked) return;
        hooked = true;
        owner.edit("hook", null, this::pull);
    }

    /** 서버가 거래 목록을 읽기 직전: 고친 것이 있으면 되쓴다(서버 스레드에서 불린다). */
    private void pull() {
        if (pushing) return;
        synchronized (this) {
            if (synced == null) return;
            List<MerchantRecipe> mine = recipes(list);
            if (!mine.equals(synced)) push(mine);
        }
    }

    private void push(List<MerchantRecipe> mine) {
        pushing = true;
        try {
            owner.edit("write", mine, null);
            synced = mine;
        } finally {
            pushing = false;
        }
    }

    static List<MerchantRecipe> recipes(List<MerchantOffer> offers) {
        List<MerchantRecipe> out = new ArrayList<>(offers.size());
        for (MerchantOffer o : offers) {
            Optional<ItemCost> b = o.getItemCostB();
            out.add(new MerchantRecipe(o.getItemCostA().itemStack().furnaceValue(),
                    b.isPresent() ? b.get().itemStack().furnaceValue() : org.domi.furnace.api.item.ItemStack.EMPTY,
                    o.getResult().furnaceValue(), o.getUses(), o.getMaxUses(), o.getXp(), o.getPriceMultiplier(), o.shouldRewardExp(),
                    o.getDemand(), o.getSpecialPriceDiff(), o.ignoreDiscounts));
        }
        return out;
    }

    static MerchantOffer offer(MerchantRecipe r) {
        ItemStack a = ItemStack.fromFurnace(r.ingredient1(), r.ingredient1().amount());
        Optional<ItemCost> b = r.ingredient2().isEmpty() ? Optional.empty()
                : Optional.of(cost(ItemStack.fromFurnace(r.ingredient2(), r.ingredient2().amount())));
        ItemStack result = ItemStack.fromFurnace(r.result(), r.result().amount());
        MerchantOffer o = new MerchantOffer(cost(a), b, result, r.uses(), r.maxUses(), r.xp(), r.priceMultiplier(), r.demand());
        o.specialPriceDiff = r.specialPrice();
        o.rewardExp = r.rewardExp();
        o.ignoreDiscounts = r.ignoreDiscounts();
        return o;
    }

    private static ItemCost cost(ItemStack s) {
        return new ItemCost(s.getItemHolder(), s.getCount(), DataComponentExactPredicate.allOf(s.getComponents()), s);
    }
}
