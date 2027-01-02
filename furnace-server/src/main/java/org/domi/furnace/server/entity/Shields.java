// 아이템으로 막기(바닐라 BlocksAttacks·LivingEntity.getItemBlockingWith/applyItemBlocking·Player.blockUsingItem).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.item.BlocksAttacks;
import org.domi.furnace.server.item.ItemTools;

public final class Shields {
    private Shields() { }

    /** 막는 아이템의 getUseDuration. */
    public static final int USE_DURATION = 72000;

    /**
     * 막을 수 있는지 볼 피해 원인. 위치가 없으면(hasPos=false) 막지 못한다(DamageSource.getSourcePosition == null).
     * directLiving: 직접 원인이 LivingEntity(투사체가 아님) — blockUsingItem 대상. piercing: 관통 화살.
     */
    public record Source(String typeKey, boolean hasPos, double x, double z, Targetable attacker, boolean directLiving, boolean piercing,
                         org.domi.furnace.server.block.BlockLevel level) {
        public static Source none(String typeKey) { return new Source(typeKey, false, 0, 0, null, false, false, null); }
    }

    /** LivingEntity.getSecondsToDisableBlocking: 공격자가 든 무기의 weapon.disable_blocking_for_seconds. */
    public static float secondsToDisableBlocking(Targetable t) {
        if (t instanceof Warden) return 5.0F;   // Warden 은 든 것과 상관없다
        ItemStack weapon = t instanceof LivingEntity le ? le.getMainHandItem()
                : t instanceof Player p ? p.inventory().get(p.inventory().heldWindowSlot()) : ItemStack.EMPTY;
        return ItemTools.component(weapon, "minecraft:weapon") instanceof java.util.Map<?, ?> m
                && m.get("disable_blocking_for_seconds") instanceof Number n ? n.floatValue() : 0.0F;
    }

    /**
     * LivingEntity.applyItemBlocking 의 계산 부분: blocking 으로 damage 가운데 얼마를 막는가. 머리 방향 yRot, 서 있는 곳 (x, z).
     * bypassed_by 피해·관통 화살은 0. 원인 위치가 없으면 각이 π 다.
     */
    public static float blockedAmount(ItemStack blocking, float yRot, double x, double z, Source src, float damage) {
        if (blocking == null || damage <= 0.0F || src == null) return 0.0F;
        BlocksAttacks b = BlocksAttacks.of(blocking);
        if (b == null || b.bypasses(src.typeKey()) || src.piercing()) return 0.0F;
        double angle = (float) Math.PI;
        if (src.hasPos()) {
            float g = -yRot * (float) (Math.PI / 180.0);
            double vx = org.domi.furnace.server.entity.ai.control.Mth.sin(g), vz = org.domi.furnace.server.entity.ai.control.Mth.cos(g);
            double dx = src.x() - x, dz = src.z() - z;
            double len = Math.sqrt(dx * dx + dz * dz);   // Vec3.normalize: 1e-4 미만이면 0
            if (len < 1.0E-4) {
                dx = 0.0;
                dz = 0.0;
            } else {
                dx /= len;
                dz /= len;
            }
            angle = Math.acos(dx * vx + dz * vz);
        }
        return b.resolveBlockedDamage(src.typeKey(), damage, angle);
    }

    // ------------------------------------------------------------------ 플레이어

    /** 쓰고 있는 손의 창 칸(없으면 -1). */
    static int usingWindowSlot(Player p) {
        if (p.usingHand < 0) return -1;
        return p.usingHand == 0 ? p.inventory().heldWindowSlot() : 45;
    }

    /** Player.getItemBlockingWith: 쓰는 아이템에 blocks_attacks 가 있고 사용 시간이 지연을 넘었으면 그 스택. */
    public static ItemStack itemBlockingWith(Player p) {
        int ws = usingWindowSlot(p);
        if (ws < 0 || p.itemHold != null) return null;   // itemHold: 플러그인 동작의 오래 쓰기(막기가 아니다)
        ItemStack s = p.inventory().get(ws);
        BlocksAttacks b = BlocksAttacks.of(s);
        return b != null && USE_DURATION - p.usingTicks >= delayTicks(b, p.vitals().shieldBlockingDelay()) ? s : null;
    }

    /** 막기 시작까지 틱: 아이템의 block_delay_seconds. 플러그인·world 설정(misc.shield-blocking-delay)이 기본 5 가 아니면 그 값. */
    public static int delayTicks(BlocksAttacks b, int override) { return override == 5 ? b.blockDelayTicks() : override; }

    public static boolean isBlocking(Player p) { return itemBlockingWith(p) != null; }

    /** Item.use 의 막기 갈래: 재사용 대기가 아니면 사용 시작(72000). */
    public static boolean tryStart(Player p, int hand, ItemStack s) {
        if (BlocksAttacks.of(s) == null || p.isOnCooldown(s)) return false;
        p.startUsingItem(hand, USE_DURATION);
        return true;
    }

    /**
     * BlocksAttacks.hurtBlockingItem: 사용 통계, item_damage 함수만큼 hurtAndBreak(크리에이티브는 그대로, 내구성 확률 감소).
     * 부서지면 손 비우기·부서짐 이벤트(47/48)·broken 통계, 사용 끝, 아이템의 부서짐 소리.
     */
    public static void hurtBlockingItem(Player p, float blocked, org.domi.furnace.server.block.BlockLevel level) {
        hurtBlockingItem(p, blocked, level, null);
    }

    public static void hurtBlockingItem(Player p, float blocked, org.domi.furnace.server.block.BlockLevel level, Object attacker) {
        int ws = usingWindowSlot(p);
        if (ws < 0) return;
        ItemStack stack = p.inventory().get(ws);
        BlocksAttacks b = BlocksAttacks.of(stack);
        if (b == null) return;
        String item = ItemTools.itemName(stack);
        p.awardStat("minecraft:used:" + item, 1);
        int dmg = b.itemDamage(blocked);
        if (dmg <= 0) return;
        int hand = p.usingHand;
        if (!hurtAndBreak(p, ws, stack, dmg, level == null ? null : level.random(), org.domi.furnace.api.event.entity.ItemDamageCause.SHIELD_BLOCK, attacker)) return;
        p.awardStat("minecraft:broken:" + item, 1);
        var ev = new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) (47 + hand));
        p.send(ev);
        p.vitals().broadcastToTrackers(ev);
        p.stopUsingItem();
    }

    /** ItemStack.hurtAndBreak(플레이어): 부서졌으면 true(칸은 하나 줄인다). */
    static boolean hurtAndBreak(Player p, int ws, ItemStack stack, int amount, RandomSource random, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
        if (!ItemTools.isDamageable(stack) || p.hasInfiniteMaterials()) return false;
        int original = amount;
        int unbreaking = ItemTools.enchantmentLevel(stack, "minecraft:unbreaking");
        if (unbreaking > 0 && random != null) {
            float chance = (float) unbreaking / (2.0F + (unbreaking - 1));
            int removed = 0;
            for (int j = 0; j < amount; j++) if (random.nextFloat() < chance) removed++;
            amount -= removed;
        }
        if (original > 0) amount = ItemDamage.fire(p.gameEvents(), p, stack, amount, original, cause, other);   // Paper PlayerItemDamageEvent
        if (amount <= 0) return false;
        int nd = ItemTools.damage(stack) + amount;
        AdvTriggers.durability(p, stack, nd);
        ItemStack damaged = ItemTools.withDamage(stack, nd);
        if (nd >= ItemTools.maxDamage(stack)) {
            ItemDamage.broken(p.gameEvents(), p, damaged);   // Paper PlayerItemBreakEvent
            p.inventory().update(ws, stack, damaged.withCount(damaged.count() - 1));
            return true;
        }
        p.inventory().update(ws, stack, damaged);
        return false;
    }

    /** Player.blockUsingItem(attacker): 막은 쪽이 공격자 쪽으로 0.5 밀리고(blockedByItem, 이어지는 일반 넉백 0.4 로 거의 상쇄), 공격자 무기가 막기를 끄면 disable. */
    public static void blockUsingItem(Player p, Targetable attacker, org.domi.furnace.server.block.BlockLevel level) {
        blockedByItem(attacker, p);
        ItemStack blocking = itemBlockingWith(p);
        float seconds = secondsToDisableBlocking(attacker);
        if (blocking != null && seconds > 0.0F) disable(p, blocking, seconds, level, attacker instanceof Rider r ? r : null);
    }

    /** attacker.blockedByItem(defender): 기본은 막은 쪽이 공격자 쪽으로 0.5 밀린다. 파괴수는 기절·밀치기. */
    public static void blockedByItem(Targetable attacker, Targetable defender) {
        if (attacker instanceof Ravager r) r.blockedByItem(defender);
        else defender.knockback(0.5, defender.x() - attacker.x(), defender.z() - attacker.z(),
                attacker instanceof Rider r ? r : null, "SHIELD_BLOCK");
    }

    /** BlocksAttacks.disable: 그 묶음 재사용 대기, 사용 끝, 아이템의 disabled_sound. */
    static void disable(Player p, ItemStack blocking, float seconds, org.domi.furnace.server.block.BlockLevel level, Rider attacker) {
        BlocksAttacks b = BlocksAttacks.of(blocking);
        int ticks = b.disableTicks(seconds);
        if (ticks <= 0) return;
        ticks = p.gameEvents().shieldDisable(p, attacker, ticks);   // Paper PlayerShieldDisableEvent
        if (ticks < 0) return;
        p.addCooldown(blocking, ticks);
        p.stopUsingItem();
        if (b.disabledSound() != null && level != null) {
            level.playSound(null, p.x(), p.y(), p.z(), b.disabledSound(), "players", 0.8F, 0.8F + level.random().nextFloat() * 0.4F);
        }
    }

    /** Player.playSound: 그 플레이어 자신은 빼고(클라이언트가 직접 낸다). */
    public static void playSoundExceptSelf(Player p, org.domi.furnace.server.block.BlockLevel level, String sound, float vol, float pitch) {
        playSoundExceptSelf(p, level, sound, "players", vol, pitch);
    }

    /** 갈래를 고른다(사망 이벤트가 바꾼 소리). */
    public static void playSoundExceptSelf(Player p, org.domi.furnace.server.block.BlockLevel level, String sound, String category, float vol, float pitch) {
        org.domi.furnace.server.block.BlockActor self = new org.domi.furnace.server.block.BlockActor() {
            public float yRot() { return p.yaw(); }
            public float xRot() { return p.pitch(); }
            public double x() { return p.x(); }
            public double y() { return p.y(); }
            public double z() { return p.z(); }
            public double eyeHeight() { return 1.62; }
            public boolean isSecondaryUseActive() { return false; }
            public boolean mayBuild() { return true; }
            public boolean instabuild() { return p.hasInfiniteMaterials(); }
            public boolean isSpectator() { return false; }
            public boolean isCreative() { return p.hasInfiniteMaterials(); }
            public int permissionLevel() { return 0; }
            public ItemStack itemInHand(int hand) { return ItemStack.EMPTY; }
            public void setItemInHand(int hand, ItemStack stack) { }
            public Object handle() { return p; }
        };
        level.playSound(self, p.x(), p.y(), p.z(), sound, category, vol, pitch);
    }

    /** 막은 뒤 소리(BlocksAttacks.onBlocked). blocking 이 null 이면(막기가 꺼졌거나 부서짐) 거짓 — 부르는 쪽이 damage_event 를 보낸다. */
    public static boolean onBlocked(ItemStack using, org.domi.furnace.server.block.BlockLevel level, double x, double y, double z, String category) {
        BlocksAttacks b = using == null ? null : BlocksAttacks.of(using);
        if (b == null) return false;
        if (b.blockSound() != null && level != null) level.playSound(null, x, y, z, b.blockSound(), category, 1.0F, 0.8F + level.random().nextFloat() * 0.4F);
        return true;
    }

    /** 지금 쓰는 아이템(LivingEntity.getUseItem). 안 쓰면 null. */
    public static ItemStack usingItem(Player p) {
        int ws = usingWindowSlot(p);
        return ws < 0 ? null : p.inventory().get(ws);
    }
}
