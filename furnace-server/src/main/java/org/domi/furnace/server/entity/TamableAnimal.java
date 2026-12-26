// 바닐라 TamableAnimal: 길들이기(주인 UUID·앉기·길들임 비트), 끈, 죽으면 주인에게 메시지.
package org.domi.furnace.server.entity;

import java.util.UUID;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.TamableAnimal")
public abstract class TamableAnimal extends Animal {
    public static final int DATA_FLAGS_ID = EntityDataIds.TamableAnimal_DATA_FLAGS_ID, DATA_OWNERUUID_ID = EntityDataIds.TamableAnimal_DATA_OWNERUUID_ID;
    private boolean orderedToSit;

    protected TamableAnimal(EntityType type, ChunkLevel level, int id) {
        super(type, level, id);
        reassessTameGoals();
    }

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
            setTame(true);
        }
        orderedToSit = tag.getBoolean("Sitting");
        setInSittingPose(orderedToSit, false);   // Paper: 불러올 때는 EntityToggleSitEvent 를 내지 않는다
    }

    public boolean isTame() { return ((Byte) entityData.get(DATA_FLAGS_ID) & 4) != 0; }

    public void setTame(boolean tame) {
        byte b = (Byte) entityData.get(DATA_FLAGS_ID);
        entityData.set(DATA_FLAGS_ID, (byte) (tame ? b | 4 : b & -5));
        reassessTameGoals();
    }

    /** 길들임 여부가 바뀌면(생성자에서도 한 번) 목표를 다시 고른다. 생성자에서 불릴 때 하위 클래스 필드는 아직 비어 있다. */
    protected void reassessTameGoals() {}

    @Override
    public boolean canBeLeashed() { return !isLeashed(); }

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
        setTame(true);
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

    /** TamableAnimal.isAlliedTo: 길들였으면 주인과 주인의 아군이 아군(주인이 안 보이면 팀 규칙). */
    @Override
    public boolean isAlliedTo(Targetable other) {
        if (isTame()) {
            Player owner = getOwner();
            if (other == owner) return true;
            if (owner != null) return owner.isAlliedTo(other);
        }
        return super.isAlliedTo(other);
    }

    public boolean isOwnedBy(Targetable t) { return t == getOwner(); }

    public boolean wantsToAttack(Targetable target, Targetable owner) { return true; }

    @Override
    public boolean canAttackType(Targetable t) { return !isOwnedBy(t) && super.canAttackType(t); }

    public boolean isOrderedToSit() { return orderedToSit; }

    public void setOrderedToSit(boolean v) { orderedToSit = v; }

    /** FollowOwnerGoal 의 순간이동: 플러그인이 막거나 자리를 바꿀 수 있다(Paper EntityTeleportEvent). 옮겼으면 true. */
    public boolean teleportNearOwner(double x, double y, double z) {
        var to = level.gameEvents().entityTeleport(this, new org.domi.furnace.server.plugin.GameEvents.TeleportTarget(dimensionKey(), x, y, z, yRot(), xRot()));
        if (to == null) return false;
        moveTo(to.x(), to.y(), to.z(), to.yaw(), to.pitch());
        return true;
    }
}
