// 바닐라 TamableAnimal: 길들이기(주인 UUID·앉기·길들임 비트), 주인에게 순간이동, 주인이 죽으면 메시지.
package org.domi.furnace.server.entity;

import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.navigation.PathType;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.TamableAnimal")
public abstract class TamableAnimal extends Animal {
    public static final int DATA_FLAGS_ID = EntityDataIds.TamableAnimal_DATA_FLAGS_ID, DATA_OWNERUUID_ID = EntityDataIds.TamableAnimal_DATA_OWNERUUID_ID;
    private boolean orderedToSit;

    protected TamableAnimal(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_FLAGS_ID, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        entityData.define(DATA_OWNERUUID_ID, SetEntityData.SERIALIZER_OPTIONAL_UUID, null);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        if (getOwnerUUID() != null) tag.putIntArray("Owner", uuidToInts(getOwnerUUID()));
        tag.putBoolean("Sitting", orderedToSit);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        UUID owner = null;
        if (tag.tags().get("Owner") instanceof int[] u && u.length == 4) {
            owner = new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
        }
        if (owner != null) {
            setOwnerUUID(owner);
            setTame(true, false);
        } else {   // 1.21.4: 태그에 주인이 없으면 길들임도 푼다(/data 로 지운 때)
            setOwnerUUID(null);
            setTame(false, true);
        }
        orderedToSit = tag.getBoolean("Sitting");
        setInSittingPose(orderedToSit, false);   // Paper: 불러올 때는 EntityToggleSitEvent 를 내지 않는다
    }

    public boolean isTame() { return ((Byte) entityData.get(DATA_FLAGS_ID) & 4) != 0; }

    public void setTame(boolean tame, boolean applyTamingSideEffects) {
        byte b = (Byte) entityData.get(DATA_FLAGS_ID);
        entityData.set(DATA_FLAGS_ID, (byte) (tame ? b | 4 : b & -5));
        if (applyTamingSideEffects) applyTamingSideEffects();
    }

    protected void applyTamingSideEffects() {}

    /** TamableAnimal.checkLeashDistance(bul:64): 앉은 자세면 당기지 않고, 10칸 넘으면 끊는다. */
    @Override
    protected boolean checkLeashDistance(Rider holder, float dist) {
        if (isInSittingPose()) {
            if (dist > 10.0F) unleash(org.domi.furnace.api.event.entity.UnleashReason.DISTANCE, true, true);
            return false;
        }
        return super.checkLeashDistance(holder, dist);
    }

    public boolean isInSittingPose() { return ((Byte) entityData.get(DATA_FLAGS_ID) & 1) != 0; }

    public void setInSittingPose(boolean sit) { setInSittingPose(sit, true); }

    /** Paper setInSittingPose(sit, fireEvent): 이벤트를 내면 플러그인 EntityToggleSitEvent 가 취소할 수 있다(취소면 그대로). */
    public void setInSittingPose(boolean sit, boolean fireEvent) {
        if (fireEvent && !level.gameEvents().entityToggleSit(this, sit)) return;
        byte b = (Byte) entityData.get(DATA_FLAGS_ID);
        entityData.set(DATA_FLAGS_ID, (byte) (sit ? b | 1 : b & -2));
    }

    public UUID getOwnerUUID() { return (UUID) entityData.get(DATA_OWNERUUID_ID); }

    public void setOwnerUUID(UUID u) { entityData.set(DATA_OWNERUUID_ID, u); }

    /** OwnableEntity.getOwner: 플레이어만 주인이 될 수 있다(안 보이는 곳에 있으면 null). */
    public Player getOwner() {
        UUID u = getOwnerUUID();
        return u == null ? null : level.getTargetableByUuid(u) instanceof Player p ? p : null;
    }

    /** TamableAnimal.die(bul:195): 주인이 접속 중이고 showDeathMessages 면 전투 기록의 사망 메시지를 주인에게 보낸다. */
    @Override
    public void die(Damage source) {
        if (!isRemoved() && !dead && level.gameRule("showDeathMessages") && getOwner() instanceof Player owner) {
            var msg = level.gameEvents().tameableDeathMessage(this, combatDeathMessage());   // Paper TameableDeathMessageEvent
            if (msg != null) owner.runOnOwner(() -> owner.sendSystemMessage(msg, false));   // 주인은 다른 region 일 수 있어 그 스레드에서 보낸다
        }
        super.die(source);
    }

    /** 플러그인 EntityTameEvent — 길들이기 확률에 성공한 뒤 묻는다(false 면 실패로 처리). */
    protected boolean tameAllowed(Player p) { return level.gameEvents().entityTame(this, p); }

    public void tame(Player p) {
        setTame(true, true);
        setOwnerUUID(p.uuid());
        var me = KillCredit.snapshot(lootEntity());   // 바닐라 TamableAnimal.tame: tame_animal
        p.runOnOwner(() -> {
            var adv = p.advancements();
            if (adv != null) adv.triggerTame(me);
        });
    }

    /** TamableAnimal.getTeam: 길들였고 주인이 보이면 주인의 팀(점수판 이름 UUID 가 아니라), 아니면 Entity.getTeam. */
    @Override
    public org.domi.furnace.server.scores.PlayerTeam getTeam() {
        if (isTame()) {
            Player owner = getOwner();
            if (owner != null) return owner.team();
        }
        return super.getTeam();
    }

    /** 길들였으면 주인과 주인의 아군이 아군(주인이 안 보이면 팀 규칙). */
    @Override
    public boolean considersEntityAsAlly(Targetable other) {
        if (isTame()) {
            Player owner = getOwner();
            if (other == owner) return true;
            if (owner != null) return owner.considersEntityAsAlly(other);
        }
        return super.considersEntityAsAlly(other);
    }

    public boolean isOwnedBy(Targetable t) { return t == getOwner(); }

    public boolean wantsToAttack(Targetable target, Targetable owner) { return true; }

    @Override
    public boolean canAttackType(Targetable t) { return !isOwnedBy(t) && super.canAttackType(t); }

    public boolean isOrderedToSit() { return orderedToSit; }

    public void setOrderedToSit(boolean v) { orderedToSit = v; }

    public boolean unableToMoveToOwner() { return isOrderedToSit() || isPassenger() || mayBeLeashed() || getOwner() != null && getOwner().vitals().isSpectator(); }

    public boolean shouldTryTeleportToOwner() {
        Player o = getOwner();
        if (o == null) return false;
        double dx = x() - o.x(), dy = y() - o.y(), dz = z() - o.z();
        return dx * dx + dy * dy + dz * dz >= 144.0;
    }

    public void tryToTeleportToOwner() {
        Player o = getOwner();
        if (o != null) teleportToAroundBlockPos(o.blockPosition());
    }

    private void teleportToAroundBlockPos(Pos pos) {
        for (int i = 0; i < 10; i++) {
            int dx = random.nextIntBetweenInclusive(-3, 3);
            int dz = random.nextIntBetweenInclusive(-3, 3);
            if (Math.abs(dx) >= 2 || Math.abs(dz) >= 2) {
                int dy = random.nextIntBetweenInclusive(-1, 1);
                if (maybeTeleportTo(pos.x() + dx, pos.y() + dy, pos.z() + dz)) return;
            }
        }
    }

    private boolean maybeTeleportTo(int x, int y, int z) {
        if (!canTeleportTo(new Pos(x, y, z))) return false;
        var to = level.gameEvents().entityTeleport(this,
                new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(dimensionKey(), x + 0.5, y, z + 0.5, yRot(), xRot()));
        if (to == null) return false;
        moveTo(to.x(), to.y(), to.z(), to.yaw(), to.pitch());
        navigation.stop();
        return true;
    }

    private boolean canTeleportTo(Pos pos) {
        var type = org.domi.furnace.server.entity.ai.navigation.WalkNodeEvaluator.getPathTypeStatic(new org.domi.furnace.server.entity.ai.navigation.PathfindingContext(level, this), pos);
        if (type != PathType.WALKABLE) return false;
        int below = level.getBlockState(pos.below());
        if (!canFlyToOwner() && org.domi.furnace.server.block.B.isTag(below, "minecraft:leaves")) return false;
        Pos here = blockPosition();
        return level.noCollision(this, boundingBox().move(pos.x() - here.x(), pos.y() - here.y(), pos.z() - here.z()));
    }

    protected boolean canFlyToOwner() { return false; }

    public final boolean unableToMove() { return isInSittingPose() || isPassenger() || getOwner() != null && getOwner().vitals().isSpectator(); }


    /** TamableAnimal.TamableAnimalPanicGoal: 놀라 달리다가도 주인이 너무 멀면(앉아 있지 않을 때) 곁으로 순간이동한다. */
    public static class TamablePanicGoal extends org.domi.furnace.server.entity.ai.goal.PanicGoal {
        private final TamableAnimal tamable;

        public TamablePanicGoal(TamableAnimal mob, double speed, String tag) {
            super(mob, speed, tag);
            this.tamable = mob;
        }

        public TamablePanicGoal(TamableAnimal mob, double speed) {
            super(mob, speed);
            this.tamable = mob;
        }

        @Override
        public void tick() {
            if (!tamable.unableToMoveToOwner() && tamable.shouldTryTeleportToOwner()) tamable.tryToTeleportToOwner();
            super.tick();
        }
    }
}
