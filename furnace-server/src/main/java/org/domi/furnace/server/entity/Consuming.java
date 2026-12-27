// 먹기·마시기(바닐라 LivingEntity.startUsingItem/completeUsingItem): 음식·물약·우유·꿀을 오래 쓰다 끝나면 적용한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.item.PotionItems;
import org.domi.furnace.server.item.ItemProps;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.effect.Potions;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;

public final class Consuming {
    private Consuming() { }

    /** BowlFoodItem: 먹으면 그릇이 남는다. */
    private static final java.util.Set<String> BOWL_FOOD = java.util.Set.of("minecraft:mushroom_stew", "minecraft:rabbit_stew", "minecraft:beetroot_soup");

    /** 효과를 거는 자리(LivingEntity.addEffect·PlayerVitals.addEffect). */
    interface EffectSink { Object add(MobEffectInstance e, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause); }

    /** LivingEntity.addEatEffect: 효과마다 레벨 난수 하나, 확률 미만이면 건다. */
    static void addEatEffect(ItemStack s, org.domi.furnace.server.block.RandomSource levelRandom, EffectSink sink) {
        ItemProps.Food f = ItemProps.of(s).food();
        if (f == null) return;
        for (ItemProps.FoodEffect e : f.effects()) {
            if (levelRandom.nextFloat() < e.probability()) {
                sink.add(new MobEffectInstance(MobEffect.byName(e.effect()), e.duration(), e.amplifier()), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.FOOD);
            }
        }
    }

    private static final int DRINK_TICKS = 32, HONEY_TICKS = 40, SPYGLASS_TICKS = 1200;

    /** SpyglassItem.stopUsing: 쓰기를 멈추는 소리(플레이어 본인에겐 안 보낸다). */
    public static void spyglassStopSound(Player p) {
        var level = p.currentLevel;
        if (level != null) Shields.playSoundExceptSelf(p, level, "minecraft:item.spyglass.stop_using", 1.0F, 1.0F);
    }

    /** 그 아이템을 지금 쓸 수 있으면 사용 시간(틱), 아니면 -1. */
    public static int duration(Player p, ItemStack s) {
        String n = ItemTools.itemName(s);
        switch (n) {
            case "minecraft:potion": return DRINK_TICKS;
            case "minecraft:milk_bucket": return DRINK_TICKS;
            case "minecraft:honey_bottle": return HONEY_TICKS;   // HoneyBottleItem.use = ItemUtils.startUsingInstantly — 배가 불러도 마신다(허기 검사 없음)
            default: break;
        }
        ItemProps.Food f = ItemProps.of(s).food();
        return f == null || !p.vitals().canEat(f.alwaysEat()) ? -1 : f.eatTicks();
    }

    /** 사용 시작: 쓸 수 있으면 true. */
    public static boolean tryStart(Player p, int hand, ItemStack s) {
        if (Shields.isShield(s)) return Shields.tryStart(p, hand, s);
        if (n0(s).equals("minecraft:spyglass")) {   // SpyglassItem.use: 소리·사용 통계 → ItemUtils.startUsingInstantly (CONSUME)
            var level = p.currentLevel;
            if (level != null) Shields.playSoundExceptSelf(p, level, "minecraft:item.spyglass.use", 1.0F, 1.0F);
            p.awardStat("minecraft:used:minecraft:spyglass", 1);
            p.startUsingItem(hand, SPYGLASS_TICKS);
            return true;
        }
        int d = duration(p, s);
        if (d < 0) return false;
        p.startUsingItem(hand, d);
        return true;
    }

    public static void stop(Player p) { p.stopUsingItem(); }

    /** ServerPlayer.completeUsingItem: 본인 클라이언트에 다 썼다고 알린다(엔티티 이벤트 9 — 클라이언트는 이것을 받아야 끝낸다). */
    private static void sendComplete(Player p) { p.send(new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) 9)); }

    /**
     * LivingEntity.triggerItemUseEffects(stack, count): 마시기 소리(레벨 난수) 또는 먹기 입자(보이지 않지만 플레이어 난수를 하나에 셋 쓴다)와 소리. 본인에게는 안 보낸다.
     */
    private static void useEffects(Player p, org.domi.furnace.server.block.ChunkLevel level, ItemStack s, int count) {
        if (level == null) return;
        MobItemUse.Anim anim = MobItemUse.anim(s);
        if (anim == MobItemUse.Anim.DRINK) {
            Shields.playSoundExceptSelf(p, level, MobItemUse.drinkingSound(s), 0.5F, level.random().nextFloat() * 0.1F + 0.9F);
        } else if (anim == MobItemUse.Anim.EAT) {
            var r = p.random();
            for (int i = 0; i < count * 3; i++) r.nextFloat();
            float vol = 0.5F + 0.5F * (float) r.nextInt(2);
            float a = r.nextFloat(), b = r.nextFloat();
            Shields.playSoundExceptSelf(p, level, MobItemUse.eatingSound(s), vol, (a - b) * 0.2F + 1.0F);
        }
    }

    /** 틱마다: 손의 아이템이 바뀌었으면 취소, 다 되면 끝낸다. */
    public static void tick(Player p, org.domi.furnace.server.world.Region region) {
        if (p.usingHand < 0) return;
        PlayerInventory inv = p.inventory();
        int ws = p.usingHand == 0 ? inv.heldWindowSlot() : 45;
        ItemStack s = inv.get(ws);
        if (p.itemHold == null && !p.stillUsing(s)) { p.stopUsingItem(); return; }   // 손의 아이템이 다른 종류로 바뀌었다
        var adv = p.advancements();
        if (adv != null && !s.isEmpty() && adv.hasListeners("minecraft:using_item")) {   // ServerPlayer.updateUsingItem: 쓰는 동안 매 틱 using_item
            adv.trigger("minecraft:using_item", org.domi.furnace.server.ServerCore.lootStackOf(s));
        }
        if (p.itemHold != null) {   // 플러그인 아이템 동작이 시작한 오래 쓰기: 바닐라 아이템 처리 대신
            p.itemHold.tick(p, s);
            return;
        }
        if (n0(s).equals("minecraft:goat_horn")) {   // 염소 뿔: 사용 시간(instrument 의 use_duration)이 지나면 끝
            if (--p.usingTicks <= 0) { sendComplete(p); p.stopUsingItem(); }
            return;
        }
        if (Brushing.isBrush(s)) {   // 솔: 매 틱 onUseTick(남은 틱은 줄이기 전 값), 시선이 블록을 벗어나면 놓는다
            if (region == null || !region.tickBrush(p)) { p.stopUsingItem(); return; }
            if (--p.usingTicks <= 0) { sendComplete(p); p.stopUsingItem(); }
            return;
        }
        if (RangedWeapons.usesRelease(s)) {   // 활·쇠뇌·삼지창: 놓을 때 처리
            RangedWeapons.tick(p, region == null ? null : region.level(), s);
            return;
        }
        if (n0(s).equals("minecraft:spyglass")) {   // 망원경: 1200틱이 다 되면 finishUsingItem → stopUsing(소리)
            if (--p.usingTicks <= 0) {
                sendComplete(p);
                p.stopUsingItem();
                spyglassStopSound(p);
            }
            return;
        }
        if (n0(s).equals("minecraft:ender_eye")) return;   // 엔더의 눈: startUsingItem 만 하고 사용 시간 0 — 놓거나 아이템이 바뀔 때까지 사용 중 표시가 남는다
        if (Shields.isShield(s)) {   // 방패: 72000틱이 다 되면 그냥 끝(finishUsingItem 은 그대로)
            if (--p.usingTicks <= 0) { sendComplete(p); p.stopUsingItem(); }
            return;
        }
        if (s.isEmpty() || duration0(s) < 0) { p.stopUsingItem(); return; }
        var level = region == null ? null : region.level();
        if (MobItemUse.shouldTriggerUseEffects(s, p.usingTicks)) useEffects(p, level, s, 5);
        if (--p.usingTicks > 0) return;
        sendComplete(p);
        useEffects(p, level, s, 16);
        int hand = p.usingHand;
        p.stopUsingItem();
        // 플러그인 PlayerItemConsumeEvent 취소: 효과·소비 없이, 클라이언트가 먼저 줄인 손 칸을 되돌린다
        if (!p.vitals().env().gameEvents().playerConsume(p, s, hand)) {
            org.domi.furnace.server.plugin.ClientResync.slot(p, ws);
            return;
        }
        finish(p, region, inv, ws, s);
    }

    private static String n0(ItemStack s) { return s.isEmpty() ? "" : ItemTools.itemName(s); }

    private static int duration0(ItemStack s) {
        String n = ItemTools.itemName(s);
        return n.equals("minecraft:potion") || n.equals("minecraft:milk_bucket") || n.equals("minecraft:honey_bottle")
                || ItemProps.of(s).food() != null ? 1 : -1;
    }

    private static void gameEventAt(Player p, org.domi.furnace.server.world.gameevent.GameEvent event) {
        var level = p.currentLevel;
        if (level != null) level.gameEvent(event, new Vec3(p.x(), p.y(), p.z()), org.domi.furnace.server.world.gameevent.GameEventContext.of(p));
    }

    private static void finish(Player p, org.domi.furnace.server.world.Region region, PlayerInventory inv, int ws, ItemStack s) {
        PlayerVitals v = p.vitals();
        String n = ItemTools.itemName(s);
        String leftover = null;
        if (n.equals("minecraft:potion")) {
            finishPotion(p, region == null ? null : region.level(), inv, ws, s);
            return;
        }
        ItemProps.Food f = ItemProps.of(s).food();
        if (f != null) {
            v.eatFood(f, s);
            // Player.eat: foodData.eat → 트림 소리(모두에게) → consume_item → super.eat(먹는 소리·효과)
            if (region != null) {
                var lr = region.level().random();
                region.level().playSound(null, p.x(), p.y(), p.z(), "minecraft:entity.player.burp", "players", 0.5F, lr.nextFloat() * 0.1F + 0.9F);
            }
            consumeTrigger(p, s);
            if (region != null) MobItemUse.eatSound(region.level(), p.x(), p.y(), p.z(), s);
            addEatEffect(s, region == null ? p.random() : region.level().random(), v::addEffect);
            gameEventAt(p, org.domi.furnace.server.world.gameevent.GameEvent.EAT);   // LivingEntity.eat 끝
        }
        if (n.equals("minecraft:suspicious_stew")) {   // SuspiciousStewItem.finishUsingItem: 먹은 뒤 효과
            for (MobEffectInstance e : PotionItems.stewEffects(s)) v.addEffect(e, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.FOOD);
            leftover = "minecraft:bowl";
        } else if (BOWL_FOOD.contains(n)) {
            leftover = "minecraft:bowl";
        }
        // 바닐라 HoneyBottle·MilkBucketItem.finishUsingItem: 고유 효과 전에 consume_item(꿀은 음식 경로와 합쳐 두 번)
        if (n.equals("minecraft:honey_bottle") || n.equals("minecraft:milk_bucket")) consumeTrigger(p, s);
        switch (n) {
            case "minecraft:honey_bottle" -> { v.removeEffect(MobEffect.byName("poison"), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.FOOD); leftover = "minecraft:glass_bottle"; }
            case "minecraft:milk_bucket" -> { v.removeAllEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.MILK); leftover = "minecraft:bucket"; }
            default -> { }
        }
        boolean creative = v.instabuild();
        if (!creative) {
            // BowlFoodItem·SuspiciousStewItem 은 남은 개수와 상관없이 그릇 하나를, MilkBucketItem 은 다 비웠을 때만 빈 양동이를 손에 남긴다
            ItemStack rest = "minecraft:bowl".equals(leftover) ? ItemStack.EMPTY : s.withCount(s.count() - 1);
            if (n.equals("minecraft:milk_bucket") && !rest.isEmpty()) leftover = null;
            inv.update(ws, s, rest);
            if (leftover != null) {
                ItemStack lo = new ItemStack(ItemContext.id("minecraft:item", leftover.replace("minecraft:", "")), 1);
                if (rest.isEmpty()) inv.set(ws, lo);
                else {
                    ItemStack left = inv.add(lo, false, 64, false);
                    if (!left.isEmpty()) region.playerDrop(p, left, false, true);
                }
            }
        }
        if (n.equals("minecraft:chorus_fruit") && region != null) ItemEffects.chorusFruitTeleport(p, region.level());   // 먹은 뒤 순간이동(크리에이티브도)
    }

    /**
     * consume_item 트리거와 사용 통계: 바닐라는 같은 자리에서 둘 다 낸다(Player.eat·PotionItem·MilkBucketItem·HoneyBottleItem 의
     * finishUsingItem). 꿀은 음식 경로와 꿀 고유 경로에서 각각 불려 두 번 오른다(바닐라도 둘 다 award).
     */
    private static void consumeTrigger(Player p, ItemStack s) {
        p.awardStat("minecraft:used:" + ItemTools.itemName(s), 1);
        var adv = p.advancements();
        if (adv != null) adv.trigger("minecraft:consume_item", org.domi.furnace.server.ServerCore.lootStackOf(s));
    }

    /**
     * Paper 1.20.1 PotionItem.finishUsingItem(플레이어): consume_item·사용 통계 → 지속 효과는 바로 걸고
     * 즉시 효과는 모아 둔다 → 크리에이티브가 아니면 하나 소모 → 모은 즉시 효과(근접도 1.0) → 크리에이티브가 아니면 유리병: 죽었고 keepInventory 가
     * 아니면 발밑에 떨어뜨리고 칸을 비운 채 끝(drink 게임 이벤트 없음), 물약이 다 떨어졌으면 그 칸에, 아니면 인벤토리에 넣는다(가득이면 사라진다 —
     * Inventory.add 의 반환값을 버린다) → drink 게임 이벤트. 바닐라는 즉시 효과를 목록 순서대로 그 자리에서 적용한다.
     */
    static void finishPotion(Player p, org.domi.furnace.server.block.ChunkLevel level, PlayerInventory inv, int ws, ItemStack s) {
        PlayerVitals v = p.vitals();
        consumeTrigger(p, s);
        List<MobEffectInstance> instant = new java.util.ArrayList<>();
        for (MobEffectInstance i : PotionItems.effects(s)) {
            if (i.effect().isInstantaneous()) instant.add(i);
            else v.addEffect(i, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.POTION_DRINK);
        }
        boolean creative = v.instabuild();
        ItemStack rest = creative ? s : s.withCount(s.count() - 1);
        if (!creative) inv.update(ws, s, rest);
        for (MobEffectInstance i : instant) ThrownPotion.applyInstant(p, i, 1.0, null, p);   // 직접·주인이 모두 마신 플레이어(indirectMagic) — pvp 가 꺼져 있으면 안 맞는다
        if (!creative) {
            ItemStack bottle = new ItemStack(ItemContext.id("minecraft:item", "glass_bottle"), 1);
            if (v.health() <= 0.0F && level != null && !level.gameRule("keepInventory")) {
                var ie = new ItemEntity(level, level.nextEntityId(), p.x(), p.y(), p.z(), bottle);   // spawnAtLocation(stack, 0)
                ie.setDefaultPickUpDelay();
                if (level.gameEvents().entityDropItem(p, ie)) level.addFreshEntity(ie);
                inv.set(ws, ItemStack.EMPTY);
                return;
            }
            if (rest.isEmpty()) inv.set(ws, bottle);
            else inv.add(bottle, false, 64, false);
        }
        gameEventAt(p, org.domi.furnace.server.world.gameevent.GameEvent.DRINK);
    }
}
