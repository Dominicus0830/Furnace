// 플레이어의 오래 쓰기(바닐라 LivingEntity.startUsingItem·updatingUsingItem·completeUsingItem)와 물약 내용 읽기. 먹고 마신 효과는 Consumables.
package org.domi.furnace.server.entity;

import java.util.List;
import java.util.Map;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.effect.Potions;
import org.domi.furnace.server.item.ItemTools;

public final class Consuming {
    private Consuming() { }

    private static final int SPYGLASS_TICKS = 1200;

    /** 사용 시작: 쓰기 시작했으면 true. 0 틱짜리 consumable 은 여기서 바로 다 쓴다. */
    public static boolean tryStart(Player p, int hand, ItemStack s) {
        if (blocks(s)) return Shields.tryStart(p, hand, s);
        if (isSpyglass(s)) {   // SpyglassItem.use: 소리·사용 통계 → ItemUtils.startUsingInstantly (CONSUME)
            var level = p.currentLevel;
            if (level != null) Shields.playSoundExceptSelf(p, level, "minecraft:item.spyglass.use", 1.0F, 1.0F);
            p.awardStat("minecraft:used:minecraft:spyglass", 1);
            p.startUsingItem(hand, SPYGLASS_TICKS);
            return true;
        }
        switch (Consumables.start(p, hand, s)) {
            case STARTED: return true;
            case INSTANT:
                ItemStack r = Consumables.finishUsing(p, s);
                if (r != s) p.inventory().set(handSlot(p, hand), r);
                return true;
            default: return false;
        }
    }

    /** Item.use 를 스스로 하는 것 가운데 여기서 시작하는 것(막기·망원경). 나머지 consumable 은 {@code ItemUse.use} 의 끝에서 시작한다. */
    public static boolean startsHere(ItemStack s) { return blocks(s) || isSpyglass(s); }

    /** Item.use: consumable·바꿔 입는 장비가 아니고 blocks_attacks 가 있으면 막기. */
    private static boolean blocks(ItemStack s) {
        var equippable = org.domi.furnace.server.item.Equippable.of(s);
        return org.domi.furnace.server.item.BlocksAttacks.of(s) != null && Consumables.of(s) == null && (equippable == null || !equippable.swappable());
    }

    public static boolean isSpyglass(ItemStack s) { return n0(s).equals("minecraft:spyglass"); }

    public static void stop(Player p) { p.stopUsingItem(); }

    private static int handSlot(Player p, int hand) { return hand == 0 ? p.inventory().heldWindowSlot() : 45; }

    /**
     * LivingEntity.updatingUsingItem·updateUsingItem: 손의 아이템이 다른 것으로 바뀌었으면 취소, 아니면 onUseTick 을 하고 남은 틱을 줄여 0 이 되면 끝낸다
     * (쇠뇌는 놓을 때까지, 처음부터 0 인 엔더의 눈은 끝나지 않는다).
     */
    public static void tick(Player p, org.domi.furnace.server.world.Region region) {
        if (p.usingHand < 0) return;
        ItemStack s = p.inventory().get(handSlot(p, p.usingHand));
        var adv = p.advancements();
        if (adv != null && !s.isEmpty() && adv.hasListeners("minecraft:using_item")) {   // ServerPlayer.updateUsingItem: 쓰는 동안 매 틱 using_item
            adv.trigger("minecraft:using_item", org.domi.furnace.server.ServerCore.lootStackOf(s));
        }
        if (p.itemHold != null) {   // 플러그인 아이템 동작이 시작한 오래 쓰기: 바닐라 아이템 처리 대신
            p.itemHold.tick(p, s);
            return;
        }
        if (s.isEmpty() || s.itemId() != p.usingItemId) { p.stopUsingItem(); return; }
        Consumables.useTick(ItemUser.of(p, region), s, p.usingTicks);
        if (org.domi.furnace.server.menu.BundleContents.isBundle(s)) Bundles.useTick(p, region, handSlot(p, p.usingHand), s, p.usingTicks);
        if (Brushing.isBrush(s) && (region == null || !region.tickBrush(p))) {   // 솔: 시선이 블록을 벗어나면 놓는다
            p.stopUsingItem();
            return;
        }
        RangedWeapons.onUseTick(p, region == null ? null : region.level(), s, p.usingTicks);   // 쇠뇌 장전 소리
        if (--p.usingTicks == 0 && !MobItemUse.useOnRelease(s)) complete(p, region);
    }

    /**
     * ServerPlayer·LivingEntity.completeUsingItem: 엔티티 이벤트 9(본인) → PlayerItemConsumeEvent → finishUsingItem → 바뀐 스택을 손에 → 사용 끝.
     * 취소면 효과·소비 없이 클라이언트가 먼저 적용한 것을 되돌린다.
     */
    private static void complete(Player p, org.domi.furnace.server.world.Region region) {
        int hand = p.usingHand;
        ItemStack s = p.inventory().get(handSlot(p, hand));
        p.send(new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) 9));
        if (!p.vitals().env().gameEvents().playerConsume(p, s, hand)) {
            Consumables.cancelUsing(p, s);
            org.domi.furnace.server.plugin.ClientResync.inventory(p);
            p.send(p.vitals().currentHealthPacket());
            p.stopUsingItem();
            return;
        }
        ItemStack held = p.inventory().get(handSlot(p, hand));
        boolean still = held == s || held.equals(s);   // 이벤트에서 플러그인이 손을 비우거나 바꿨으면 되쓰지 않는다
        ItemStack r = Consumables.finishUsing(ItemUser.of(p, region), s);
        if (r != s && still) p.inventory().set(handSlot(p, hand), r);
        p.stopUsingItem();
    }

    private static String n0(ItemStack s) { return s.isEmpty() ? "" : ItemTools.itemName(s); }

    /** PotionContents.getAllEffects: 기본 물약 효과 + 사용자 지정 효과. */
    public static List<MobEffectInstance> potionEffects(ItemStack s) {
        List<MobEffectInstance> list = new java.util.ArrayList<>();
        if (!(ItemTools.component(s, "minecraft:potion_contents") instanceof Map<?, ?> pc)) return list;
        if (pc.get("potion") instanceof String id) for (var e : Potions.effectsOf(id)) list.add(e.deepCopy());
        if (pc.get("custom_effects") instanceof List<?> ce) for (Object o : ce) if (o instanceof Map<?, ?> m) list.add(fromMap(m));
        return list;
    }

    /** PotionContents.getPotion 이 물인가. */
    public static boolean isWaterPotion(ItemStack s) {
        return ItemTools.component(s, "minecraft:potion_contents") instanceof Map<?, ?> pc && "minecraft:water".equals(pc.get("potion"))
                && !(pc.get("custom_effects") instanceof List<?> l && !l.isEmpty());
    }

    /** PotionContents.getColor: 사용자 지정 색, 없으면 보이는 효과 색의 (단계+1) 가중 평균(불투명), 그것도 없으면 물 색(-13083194). */
    public static int potionColor(ItemStack s) {
        if (ItemTools.component(s, "minecraft:potion_contents") instanceof Map<?, ?> pc && pc.get("custom_color") instanceof Number n) return n.intValue();
        return Creeper.effectsColor(potionEffects(s));
    }

    static MobEffectInstance fromMap(Map<?, ?> e) {
        MobEffect eff = MobEffect.byName(String.valueOf(e.get("id")));
        int amp = e.get("amplifier") instanceof Number x ? x.intValue() : 0;
        int dur = e.get("duration") instanceof Number x ? x.intValue() : 0;
        boolean amb = Boolean.TRUE.equals(e.get("ambient"));
        boolean particles = !Boolean.FALSE.equals(e.get("show_particles"));
        boolean icon = !Boolean.FALSE.equals(e.get("show_icon"));
        return new MobEffectInstance(eff, dur, amp, amb, particles, icon);
    }
}
