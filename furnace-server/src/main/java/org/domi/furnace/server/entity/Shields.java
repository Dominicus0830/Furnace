// 방패 막기(바닐라 ShieldItem·LivingEntity.isBlocking/isDamageSourceBlocked·Player.hurtCurrentlyUsedShield/blockUsingShield/disableShield).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;

public final class Shields {
    private Shields() { }

    /** ShieldItem.getUseDuration. */
    public static final int USE_DURATION = 72000;
    /** isBlocking: 사용 시작 뒤 이만큼 지나야 막는다. */
    public static final int BLOCK_DELAY = 5;
    /** disableShield: 재사용 대기 100틱. */
    public static final int DISABLE_TICKS = 100;

    /**
     * 막을 수 있는지 볼 피해 원인. 위치가 없으면(hasPos=false) 막지 못한다(DamageSource.getSourcePosition == null).
     * directLiving: 직접 원인이 LivingEntity(투사체가 아님) — blockUsingShield 대상. piercing: 관통 화살.
     */
    public record Source(String typeKey, boolean hasPos, double x, double y, double z, Targetable attacker, boolean directLiving, boolean piercing,
                         org.domi.furnace.server.block.BlockLevel level) {
        public static Source none(String typeKey) { return new Source(typeKey, false, 0, 0, 0, null, false, false, null); }
    }

    public static boolean isShield(ItemStack s) {
        return !s.isEmpty() && "minecraft:shield".equals(ItemTools.itemName(s));
    }

    public static int shieldId() {
        Integer id = ItemContext.installed() ? ItemContext.id("minecraft:item", "minecraft:shield") : null;
        return id == null ? -1 : id;
    }

    /** AxeItem 인가(LivingEntity.canDisableShield: 주 손이 도끼). */
    public static boolean isAxe(ItemStack s) {
        return !s.isEmpty() && ItemTools.itemName(s).endsWith("_axe");
    }

    /** LivingEntity.canDisableShield. */
    public static boolean canDisableShield(Targetable t) {
        if (t instanceof LivingEntity le) return isAxe(le.getMainHandItem());
        if (t instanceof Player p) return isAxe(p.inventory().get(p.inventory().heldWindowSlot()));
        return false;
    }

    /**
     * LivingEntity.isDamageSourceBlocked: bypasses_shield 가 아니고, 막는 중이고, 관통 화살이 아니고, 원인 위치가 있으면
     * 원인→나 방향(3차원으로 정규화한 뒤 y 를 0 으로)과 보는 방향의 내적이 음수일 때.
     */
    public static boolean isDamageSourceBlocked(boolean blocking, Vec3 view, double x, double y, double z, Source src) {
        if (src.piercing()) return false;
        if (DamageType.keyHasTag(src.typeKey(), "bypasses_shield") || !blocking || !src.hasPos()) return false;
        double dx = x - src.x(), dy = y - src.y(), dz = z - src.z();
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);   // Vec3.normalize: 1e-4 미만이면 0
        if (len < 1.0E-4) return false;
        return dx / len * view.x() + dz / len * view.z() < 0.0;
    }

    // ------------------------------------------------------------------ 플레이어

    /** 쓰고 있는 손의 창 칸(없으면 -1). */
    static int usingWindowSlot(Player p) {
        if (p.usingHand < 0) return -1;
        return p.usingHand == 0 ? p.inventory().heldWindowSlot() : 45;
    }

    /** Player 의 isBlocking: 쓰는 아이템이 방패이고 72000 - 남은 틱 ≥ 5. */
    public static boolean isBlocking(Player p) {
        int ws = usingWindowSlot(p);
        if (ws < 0 || p.itemHold != null || !isShield(p.inventory().get(ws))) return false;   // itemHold: 플러그인 동작의 오래 쓰기(막기가 아니다)
        return USE_DURATION - p.usingTicks >= p.vitals().shieldBlockingDelay();   // Paper: 플러그인이 바꿀 수 있는 지연
    }

    /** ShieldItem.use: 재사용 대기가 아니면 사용 시작(72000). */
    public static boolean tryStart(Player p, int hand, ItemStack s) {
        if (!isShield(s)) return false;
        if (p.isOnCooldown(s.itemId())) return false;
        p.startUsingItem(hand, USE_DURATION);
        return true;
    }

    /**
     * Player.hurtCurrentlyUsedShield: 사용 통계, 피해 3 이상이면 1 + floor(피해) 만큼 hurtAndBreak(크리에이티브는 그대로, 내구성 확률 감소).
     * 부서지면 손 비우기·부서짐 이벤트(47/48)·broken 통계, 사용 끝, 다른 사람에게 item.shield.break.
     */
    public static void hurtCurrentlyUsedShield(Player p, float amount, org.domi.furnace.server.block.BlockLevel level, Object attacker) {
        int ws = usingWindowSlot(p);
        if (ws < 0) return;
        ItemStack stack = p.inventory().get(ws);
        if (!isShield(stack)) return;
        p.awardStat("minecraft:used:minecraft:shield", 1);
        if (amount < 3.0F) return;
        int dmg = 1 + (int) Math.floor(amount);
        int hand = p.usingHand;
        if (!hurtAndBreak(p, ws, stack, dmg, org.domi.furnace.api.event.entity.ItemDamageCause.SHIELD_BLOCK, attacker)) return;
        p.awardStat("minecraft:broken:minecraft:shield", 1);
        var ev = new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) (47 + hand));
        p.send(ev);
        p.vitals().broadcastToTrackers(ev);
        p.stopUsingItem();
        if (level != null) {
            float pitch = 0.8F + level.random().nextFloat() * 0.4F;
            playSoundExceptSelf(p, level, "minecraft:item.shield.break", 0.8F, pitch);
        }
    }

    /** ItemStack.hurtAndBreak(플레이어): 부서졌으면 true(칸은 하나 줄인다). */
    static boolean hurtAndBreak(Player p, int ws, ItemStack stack, int amount, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
        if (!ItemTools.isDamageable(stack) || p.hasInfiniteMaterials()) return false;
        int original = amount;
        amount -= org.domi.furnace.server.item.EnchantTools.unbreakingSaves(stack, amount, p.random());
        if (original > 0) amount = ItemDamage.fire(p.gameEvents(), p, stack, amount, original, cause, other);   // Paper PlayerItemDamageEvent
        if (amount <= 0) return false;
        int nd = ItemTools.damage(stack) + amount;
        AdvTriggers.durability(p, stack, nd);
        ItemStack damaged = ItemTools.withDamage(stack, nd);
        if (nd >= ItemTools.maxDamage(stack)) {
            ItemDamage.broken(p.gameEvents(), p, damaged);   // Paper PlayerItemBreakEvent
            p.inventory().set(ws, damaged.withCount(damaged.count() - 1));
            return true;
        }
        p.inventory().set(ws, damaged);
        return false;
    }

    /** Player.blockUsingShield(attacker): 막은 쪽이 0.5 밀리고(blockedByShield), 공격자가 도끼를 들었으면 disableShield(true). */
    public static void blockUsingShield(Player p, Targetable attacker) {
        blockedByShield(attacker, p);
        if (canDisableShield(attacker)) disableShield(p, true, attacker instanceof Rider r ? r : null);
    }

    /** attacker.blockedByShield(defender): 기본은 막은 쪽이 공격자 쪽으로 0.5 밀린다(이어지는 일반 0.4 와 거의 상쇄). 파괴수는 기절·밀치기. */
    public static void blockedByShield(Targetable attacker, Targetable defender) {
        if (attacker instanceof Ravager r) r.blockedByShield(defender);
        else defender.knockback(0.5, defender.x() - attacker.x(), defender.z() - attacker.z(),
                attacker instanceof Rider r ? r : null, "SHIELD_BLOCK");
    }

    /** Player.disableShield: 확률 25% + 효율 단계 × 5% (sprinting 이면 +75%, 난수는 늘 쓴다)로 방패 100틱 대기, 사용 끝, 엔티티 이벤트 30(본인·보는 사람). */
    static void disableShield(Player p, boolean sprinting, Rider attacker) {
        float f = 0.25F + Enchants.level("minecraft:efficiency", p) * 0.05F;
        if (sprinting) f += 0.75F;
        if (!(p.random().nextFloat() < f)) return;
        int ticks = p.gameEvents().shieldDisable(p, attacker, DISABLE_TICKS);   // Paper PlayerShieldDisableEvent
        if (ticks < 0) return;
        int id = shieldId();
        if (id >= 0) p.addCooldown(id, ticks);
        p.stopUsingItem();
        var ev = new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) 30);
        p.send(ev);
        p.vitals().broadcastToTrackers(ev);
    }

    /** Mob.maybeDisableShield: 도끼로 때린 상대가 방패를 쓰는 중이면 25% + 효율 단계 5% 로 재사용 대기를 건다(쓰기는 끊지 않는다). 난수는 몹 것. */
    static void maybeDisableShield(Mob mob, ItemStack weapon, Player p) {
        int ws = usingWindowSlot(p);
        if (ws < 0 || !isAxe(weapon) || !isShield(p.inventory().get(ws))) return;
        if (!(mob.random().nextFloat() < 0.25F + Enchants.level("minecraft:efficiency", mob) * 0.05F)) return;
        int id = shieldId();
        if (id >= 0) p.addCooldown(id, DISABLE_TICKS);
        var ev = new org.domi.furnace.server.net.protocol.play.EntityEvent(p.entityId(), (byte) 30);
        p.send(ev);
        p.vitals().broadcastToTrackers(ev);
    }

    /** Player.playSound: 그 플레이어 자신은 빼고(클라이언트가 직접 낸다). */
    public static void playSoundExceptSelf(Player p, org.domi.furnace.server.block.BlockLevel level, String sound, float vol, float pitch) {
        playSoundExceptSelf(p, level, sound, "players", vol, pitch);
    }

    /** 갈래를 고른다(사망 이벤트가 바꾼 소리). */
    public static void playSoundExceptSelf(Player p, org.domi.furnace.server.block.BlockLevel level, String sound, String category, float vol, float pitch) {
        playSoundExceptSelf(p, level, sound, category, p.x(), p.y(), p.z(), vol, pitch);
    }

    /** 자리를 준다(방금 옮긴 플레이어의 도착 자리). */
    static void playSoundExceptSelf(Player p, org.domi.furnace.server.block.BlockLevel level, String sound, String category, double x, double y, double z,
                                    float vol, float pitch) {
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
        level.playSound(self, x, y, z, sound, category, vol, pitch);
    }
}
