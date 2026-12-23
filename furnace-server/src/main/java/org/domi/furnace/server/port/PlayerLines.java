package org.domi.furnace.server.port;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerAttributes;
import org.domi.furnace.server.entity.PlayerFire;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.entity.Targetable;
import org.domi.furnace.server.entity.Vec3;

/**
 * 이식 줄의 {@code players} 표시가 부르는 몸통 — {@code Entity}·{@code LivingEntity} 메서드를 접속한 플레이어에게 부른 때다. 서버 플레이어는 서버
 * {@link Entity} 의 하위가 아니라서 여기서 바닐라의 ServerPlayer 가 하는 대로(Player·LivingEntity 재정의 순서) 답한다.
 * 메서드 이름·인자는 줄의 서버 메서드와 같다. 생성 구현이 {@link PortGuards#onPlayer} 로 주인 스레드에 온 뒤에 부른다.
 */
public final class PlayerLines {

    private PlayerLines() {}

    // ------------------------------------------------------------------ 눈·자리·방향

    public static Vec3 getEyePosition(Player p) { return new Vec3(p.x(), p.eyeY(), p.z()); }

    public static Vec3 getEyePosition(Player p, float partialTick) {
        Vec3 at = getPosition(p, partialTick);
        return new Vec3(at.x(), at.y() + p.eyeHeight(), at.z());
    }

    public static Vec3 getPosition(Player p, float partialTick) {
        var m = p.motion();
        double t = partialTick;
        return new Vec3(m.oldX() + t * (p.x() - m.oldX()), m.oldY() + t * (p.y() - m.oldY()), m.oldZ() + t * (p.z() - m.oldZ()));
    }

    /** 플레이어의 머리 방향은 몸 방향과 같다(Player.aiStep: yHeadRot = yRot). */
    public static Vec3 getViewVector(Player p, float partialTick) {
        var m = p.motion();
        float pitch = p.pitch(), yaw = p.yaw();
        if (partialTick != 1.0F) {
            pitch = m.oldPitch() + partialTick * (pitch - m.oldPitch());
            yaw = m.oldYaw() + partialTick * (yaw - m.oldYaw());
        }
        return Entity.rotationVector(pitch, yaw);
    }

    public static Pos getOnPos(Player p) {
        return Entity.onPos(level(p), p.motion().supportingBlockPos(), p.x(), p.y(), p.z(), 1.0E-5F);
    }

    public static double getRandomX(Player p, double scale) { return p.x() + p.bbWidth() * ((2.0 * p.random().nextDouble() - 1.0) * scale); }

    public static double getRandomY(Player p) { return p.y() + p.bbHeight() * p.random().nextDouble(); }

    public static double getRandomZ(Player p, double scale) { return p.z() + p.bbWidth() * ((2.0 * p.random().nextDouble() - 1.0) * scale); }

    /** Entity 의 기본 자리(x, 상자 윗면, z) — 플레이어는 덮지 않는다. */
    public static Vec3 getDismountLocationForPassenger(Player p, Rider passenger) { return new Vec3(p.x(), p.boundingBox().maxY(), p.z()); }

    // ------------------------------------------------------------------ 물·용암·얼음

    public static boolean isInWater(Player p) { return p.motion().isInWater(); }

    public static boolean isUnderWater(Player p) { return p.underWaterTick; }

    public static boolean isInBubbleColumn(Player p) { return PlayerFire.isInBubbleColumn(level(p), p); }

    public static boolean isInWaterOrBubble(Player p) { return isInWater(p) || isInBubbleColumn(p); }

    public static boolean isInWaterOrRain(Player p) { return isInWater(p) || PlayerFire.isInRain(level(p), p); }

    public static boolean isInWaterRainOrBubble(Player p) { return isInWaterOrRain(p) || isInBubbleColumn(p); }

    public static boolean isInLiquid(Player p) { return isInWaterOrBubble(p) || p.motion().isInLava(); }

    public static double getFluidJumpThreshold(Player p) { return p.eyeHeight() < 0.4 ? 0.0 : 0.4; }

    /** Entity.isFreezing + LivingEntity.canFreeze: 관전이 아니고 가죽 방어구를 안 입었다. */
    public static boolean isFreezing(Player p) {
        if (!p.inPowderSnowThisTick() || p.isSpectator()) return false;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (org.domi.furnace.server.item.ItemTags.is(p.equipment(slot), "minecraft:freeze_immune_wearables")) return false;
        }
        return true;
    }

    public static void setIsInPowderSnow(Player p, boolean in) {
        if (in) p.markInPowderSnow();
        else p.resetInPowderSnowTick();
    }

    // ------------------------------------------------------------------ 불

    public static boolean fireImmune(Player p) { return false; }

    public static int remainingFireTicks(Player p) { return p.remainingFireTicks(); }

    public static void setRemainingFireTicks(Player p, int ticks) { p.setRemainingFireTicks(ticks); }

    public static void clearFire(Player p) { p.clearFire(); }

    public static void igniteForTicks(Player p, int ticks) { p.igniteForTicks(ticks); }

    // ------------------------------------------------------------------ 깃발·값

    public static boolean isInvulnerable(Player p) { return p.vitals().invulnerableFlag(); }

    public static void setInvulnerable(Player p, boolean v) { p.vitals().setInvulnerableFlag(v); }

    public static boolean hasGlowingTag(Player p) { return p.hasGlowingTag(); }

    public static boolean isCurrentlyGlowing(Player p) { return p.isCurrentlyGlowing(); }

    /** 서버 플레이어에는 붙인 이름이 없다(Bukkit {@code Player#customName} 도 null). */
    public static boolean hasCustomName(Player p) { return false; }

    public static boolean isDescending(Player p) { return p.sneaking(); }

    public static boolean isDiscrete(Player p) { return p.sneaking(); }

    public static void setShiftKeyDown(Player p, boolean v) { p.sneaking(v); }

    public static void setSprinting(Player p, boolean v) { p.sprinting(v); }

    public static double getGravity(Player p) { return PlayerAttributes.value(p, Attribute.GRAVITY); }

    public static boolean isOnPortalCooldown(Player p) { return p.portalCooldown > 0; }

    public static void setPortalCooldown(Player p) { p.portalCooldown = Player.DIMENSION_CHANGING_DELAY; }

    public static float getAgeScale(Player p) { return 1.0F; }

    public static boolean showVehicleHealth(Player p) { return true; }

    public static int getArmorValue(Player p) { return (int) Math.floor(PlayerAttributes.value(p, Attribute.ARMOR)); }

    public static boolean isDeadOrDying(Player p) { return p.vitals().isDeadOrDying(); }

    public static boolean isSleeping(Player p) { return p.isSleeping(); }

    public static int getNoActionTime(Player p) { return p.noActionTime(); }

    public static void setNoActionTime(Player p, int ticks) { p.setNoActionTime(ticks); }

    public static void setDiscardFriction(Player p, boolean v) { p.discardFriction = v; }

    public static void skipDropExperience(Player p) { p.vitals().skipDropExperience(); }

    public static boolean wasExperienceConsumed(Player p) { return p.vitals().wasExperienceConsumed(); }

    // ------------------------------------------------------------------ 싸움 기록·겨냥

    public static boolean canBeSeenAsEnemy(Player p) { return p.canBeSeenAsEnemy(); }

    /** Player.canBeHitByProjectile: 관전이 아니고 살아 있다. */
    public static boolean canBeHitByProjectile(Player p) { return !p.isSpectator() && p.isAlive(); }

    public static Targetable getKillCredit(Player p) { return p.getKillCredit(); }

    public static Targetable getLastHurtMob(Player p) { return p.getLastHurtMob(); }

    public static void setLastHurtByMob(Player p, Targetable by) { p.setLastHurtByMob(by); }

    public static void setLastHurtByPlayer(Player p, Player by) { p.setLastHurtByPlayerOnly(by); }

    /** 바닐라: LivingEntity 가 아니면 null. */
    public static void setLastHurtMob(Player p, Rider target) { p.setLastHurtMob(target instanceof Targetable t ? t : null); }

    // ------------------------------------------------------------------ 소리·이름·값

    /** Entity.playSwimSound + Player.playSound(본인을 뺀 둘레에게)·Player.getSwimSound. */
    public static void playSwimSound(Player p, float volume) {
        playOwn(p, "minecraft:entity.player.swim", volume, 1.0F + (p.random().nextFloat() - p.random().nextFloat()) * 0.4F);
    }

    public static void playEntityOnFireExtinguishedSound(Player p) {
        playOwn(p, "minecraft:entity.generic.extinguish_fire", 0.7F, 1.6F + (p.random().nextFloat() - p.random().nextFloat()) * 0.4F);
    }

    private static void playOwn(Player p, String sound, float volume, float pitch) {
        org.domi.furnace.server.entity.Shields.playSoundExceptSelf(p, level(p), sound, volume, pitch);
    }

    /** Player.shouldShowName 은 늘 참. */
    public static boolean shouldShowName(Player p) { return true; }

    public static float getAbsorptionAmount(Player p) { return p.vitals().absorption(); }

    /** Player.getSpeed: 이동 속도 속성 값. */
    public static float getSpeed(Player p) { return (float) PlayerAttributes.value(p, Attribute.MOVEMENT_SPEED); }

    // ------------------------------------------------------------------ 탑승

    public static boolean canRide(Player p, Rider vehicle) { return !p.sneaking() && p.boardingCooldown() <= 0; }

    public static boolean isVehicle(Player p) { return p.isVehicle(); }

    public static Rider firstPassenger(Player p) { return p.firstPassenger(); }

    public static boolean hasPassenger(Player p, Rider r) { return p.hasPassenger(r); }

    public static boolean hasIndirectPassenger(Player p, Rider r) { return p.hasIndirectPassenger(r); }

    public static Rider rootVehicle(Player p) { return p.rootVehicle(); }

    public static boolean isPassengerOfSameVehicle(Player p, Rider r) { return p.isPassengerOfSameVehicle(r); }

    public static Entity getControlledVehicle(Player p) {
        return p.vehicle() instanceof Entity v && v.getControllingPassenger() == p ? v : null;
    }

    /** Entity.getControllingPassenger 는 null 이고 플레이어는 덮지 않는다. */
    public static boolean hasControllingPassenger(Player p) { return false; }

    public static boolean canCollideWith(Player p, Rider other) {
        return other instanceof Entity e && e.canBeCollidedWith() && !p.isPassengerOfSameVehicle(other);
    }

    private static ChunkLevel level(Player p) {
        ChunkLevel level = p.currentLevel;
        if (level == null) throw new IllegalStateException("the player is not in a world yet: " + p.name());
        return level;
    }
}
