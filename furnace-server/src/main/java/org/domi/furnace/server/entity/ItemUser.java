// 아이템을 쓰는 생물에게 시키는 일(바닐라 LivingEntity 가운데 Consumable·ConsumeEffect·UseRemainder·UseCooldown 이 부르는 것).
// 플레이어(Player·PlayerVitals)와 그 밖의 생물(LivingEntity)이 다른 클래스라 여기서 하나로 묶는다. region 스레드에서만 쓴다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.event.entity.DismountReason;
import org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.protocol.play.EntityEvent;
import org.domi.furnace.server.world.gameevent.GameEvent;
import org.domi.furnace.server.world.gameevent.GameEventContext;

interface ItemUser {
    /** 순간이동 이벤트가 취소됐다(Paper Optional.empty) — 더 시도하지 않는다. */
    Vec3 TELEPORT_CANCELLED = new Vec3(Double.NaN, Double.NaN, Double.NaN);

    /** 플레이어면 그 플레이어, 아니면 null. */
    Player player();

    /** 있는 레벨. 월드에 없는 플레이어(시험)면 null. */
    ChunkLevel level();

    RandomSource random();

    Vec3 position();

    String soundSource();

    /** Entity.playSound: 플레이어면 자신은 빼고, 조용한 엔티티면 내지 않는다. */
    void playSound(String sound, float volume, float pitch);

    /** Consumable.OverrideConsumeSound: 따로 내는 소리(없으면 null). */
    String consumeSound(ItemStack stack);

    boolean addEffect(MobEffectInstance effect, Cause cause);

    boolean removeEffect(MobEffect effect, Cause cause);

    boolean removeAllEffects(Cause cause);

    void applyInstant(MobEffect effect, int amplifier);

    /** hasInfiniteMaterials. */
    boolean infinite();

    /** handleExtraItemsCreatedOnUse: 손에 못 두는 나머지 아이템. */
    void giveExtra(ItemStack stack);

    void gameEvent(GameEvent event, Vec3 at);

    void stopRiding();

    /** randomTeleport(입자 켬): 옮겼으면 새 자리, 못 옮겼으면 null, 이벤트가 취소됐으면 {@link #TELEPORT_CANCELLED}. */
    Vec3 randomTeleport(double x, double y, double z);

    void resetFallDistance();

    /** 여우는 순간이동 소리가 다르다. */
    boolean isFox();

    static ItemUser of(Player p) { return of(p, p.ownerRegion); }

    /** region 은 이 플레이어의 주인(못 넣은 아이템을 떨어뜨리는 곳). 없으면 null. */
    static ItemUser of(Player p, org.domi.furnace.server.world.Region region) {
        return new ItemUser() {
            @Override public Player player() { return p; }
            @Override public ChunkLevel level() { return p.currentLevel; }
            @Override public RandomSource random() { return p.random(); }
            @Override public Vec3 position() { return new Vec3(p.x(), p.y(), p.z()); }
            @Override public String soundSource() { return "players"; }
            @Override public String consumeSound(ItemStack stack) { return null; }
            @Override public boolean addEffect(MobEffectInstance effect, Cause cause) { return p.vitals().addEffect(effect, cause); }
            @Override public boolean removeEffect(MobEffect effect, Cause cause) { return p.vitals().removeEffect(effect, cause); }
            @Override public boolean removeAllEffects(Cause cause) { return p.vitals().removeAllEffects(cause) > 0; }
            @Override public void applyInstant(MobEffect effect, int amplifier) { p.vitals().applyInstantaneousEffect(effect, amplifier, 1.0); }
            @Override public boolean infinite() { return p.hasInfiniteMaterials(); }
            @Override public boolean isFox() { return false; }
            @Override public void resetFallDistance() { p.vitals().resetFallDistance(); }

            @Override
            public void playSound(String sound, float volume, float pitch) {
                if (level() != null) Shields.playSoundExceptSelf(p, level(), sound, volume, pitch);
            }

            @Override
            public void giveExtra(ItemStack stack) {
                ItemStack left = p.inventory().add(stack, false, ItemStackCodecs.maxStackSize(stack), ItemTools.damage(stack) > 0);
                if (!left.isEmpty() && region != null) region.playerDrop(p, left, false, false);
            }

            @Override
            public void gameEvent(GameEvent event, Vec3 at) {
                if (level() != null) level().gameEvent(event, at, GameEventContext.of(p));
            }

            @Override
            public void stopRiding() { if (p.isPassenger()) Entity.stopRidingForced(p, DismountReason.TELEPORT); }

            @Override
            public Vec3 randomTeleport(double x, double y, double z) {
                double[] to = ItemEffects.randomTeleportTarget(p, level(), x, y, z);
                if (to == null) return null;
                var at = p.teleportTo(to[0], to[1], to[2], p.yaw(), p.pitch(), "CHORUS_FRUIT");
                if (at == null) return TELEPORT_CANCELLED;
                var ev = new EntityEvent(p.entityId(), (byte) 46);   // 순간이동 입자
                p.send(ev);
                p.vitals().broadcastToTrackers(ev);
                return new Vec3(at.x(), at.y(), at.z());
            }
        };
    }

    static ItemUser of(LivingEntity e) {
        return new ItemUser() {
            @Override public Player player() { return null; }
            @Override public ChunkLevel level() { return e.level(); }
            @Override public RandomSource random() { return e.random(); }
            @Override public Vec3 position() { return new Vec3(e.x(), e.y(), e.z()); }
            @Override public String soundSource() { return e.soundSource(); }
            @Override public void playSound(String sound, float volume, float pitch) { e.playSound(sound, volume, pitch); }
            @Override public String consumeSound(ItemStack stack) { return e.consumeSound(stack); }
            @Override public boolean addEffect(MobEffectInstance effect, Cause cause) { return e.addEffect(effect, cause); }
            @Override public boolean removeEffect(MobEffect effect, Cause cause) { return e.removeEffect(effect, cause); }
            @Override public boolean removeAllEffects(Cause cause) { return e.removeAllEffects(cause) > 0; }
            @Override public void applyInstant(MobEffect effect, int amplifier) { effect.applyInstantenousEffect(e.effectHost(), amplifier, 1.0); }
            @Override public boolean infinite() { return false; }
            @Override public void giveExtra(ItemStack stack) { }   // LivingEntity 는 아무것도 하지 않는다
            @Override public void gameEvent(GameEvent event, Vec3 at) { level().gameEvent(event, at, GameEventContext.of(e)); }
            @Override public void stopRiding() { if (e.isPassenger()) Entity.dismount(e, DismountReason.TELEPORT); }
            @Override public boolean isFox() { return e instanceof Fox; }
            @Override public void resetFallDistance() { e.resetFallDistance(); }

            @Override
            public Vec3 randomTeleport(double x, double y, double z) {
                Boolean moved = e.tryRandomTeleport(x, y, z, true);
                return moved == null ? TELEPORT_CANCELLED : moved ? position() : null;
            }
        };
    }
}
