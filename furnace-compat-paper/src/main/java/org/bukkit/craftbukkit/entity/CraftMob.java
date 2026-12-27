package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** AI 가 있는 몹(CraftBukkit 계층 칸). */
public abstract class CraftMob extends CraftLivingEntity implements org.bukkit.entity.Mob {

    /** 하위 종류가 부른다. */
    protected CraftMob(org.domi.furnace.api.entity.Mob handle) {
        super(handle);
        paperPathfinder = new com.destroystokyo.paper.entity.PaperPathfinder(this);
    }

    /** Paper {@code CraftMob(server, entity)}. */
    public CraftMob(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Mob entity) {
        super(server, entity);
        paperPathfinder = new com.destroystokyo.paper.entity.PaperPathfinder(this);
    }

    /** Paper: 만들 때 한 번(같은 객체를 돌려준다). */
    private final com.destroystokyo.paper.entity.PaperPathfinder paperPathfinder;

    @Override
    public com.destroystokyo.paper.entity.Pathfinder getPathfinder() { return paperPathfinder; }

    /** Paper 는 길찾기 객체에도 새 엔티티를 알린다 — 여기 길찾기 객체는 늘 이 객체의 손잡이를 읽으므로 상위 것으로 끝난다. */
    @Override
    public void setHandle(net.minecraft.world.entity.Entity entity) { super.setHandle(entity); }

    // Paper CraftMob: 몹의 전리품 표(DeathLootTable) — 정해 두지 않았으면 종류 기본 표.
    @Override public org.bukkit.loot.LootTable getLootTable() { return org.domi.furnace.compat.paper.CompatLoot.table(EntityStates.read(furnaceHandle(), M, MobState::lootTable, null, "Mob#getLootTable")); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table) { String k = org.domi.furnace.compat.paper.CompatLoot.key(table); EntityStates.write(furnaceHandle(), M, s -> s.setLootTable(k), "Mob#setLootTable"); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table, long seed) { setLootTable(table); setSeed(seed); }

    @Override public void setSeed(long seed) { EntityStates.write(furnaceHandle(), M, s -> s.setLootSeed(seed), "Mob#setSeed"); }

    @Override public long getSeed() { return EntityStates.read(furnaceHandle(), M, MobState::lootSeed, 0L, "Mob#getSeed"); }

    private static final Class<org.domi.furnace.api.entity.LeashableState> L = org.domi.furnace.api.entity.LeashableState.class;

    @Override
    public boolean isLeashed() { return EntityStates.read(furnaceHandle(), L, org.domi.furnace.api.entity.LeashableState::leashHolder, null, "LivingEntity#isLeashed") != null; }

    @Override
    public org.bukkit.entity.Entity getLeashHolder() throws IllegalStateException {
        java.util.UUID id = EntityStates.read(furnaceHandle(), L, org.domi.furnace.api.entity.LeashableState::leashHolder, null, "LivingEntity#getLeashHolder");
        com.google.common.base.Preconditions.checkState(id != null, "Entity not leashed");
        return org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public boolean setLeashHolder(org.bukkit.entity.Entity holder) {
        if (holder == null) return EntityStates.change(furnaceHandle(), L, org.domi.furnace.api.entity.LeashableState::unleash, false, "LivingEntity#setLeashHolder");
        if (holder.isDead()) return false;
        java.util.UUID id = holder.getUniqueId();
        return EntityStates.change(furnaceHandle(), L, s -> s.leashTo(id), false, "LivingEntity#setLeashHolder");
    }

    @Override
    public org.bukkit.Sound getAmbientSound() {
        String key = EntityStates.read(furnaceHandle(), MobState.class, MobState::mobAmbientSound, null, "Mob#getAmbientSound");
        if (key == null) return null;
        org.bukkit.Sound sound = org.bukkit.Registry.SOUNDS.get(org.bukkit.NamespacedKey.fromString(key));
        if (sound == null) throw new IllegalArgumentException();
        return sound;
    }

    private org.domi.furnace.api.entity.Mob mob() { return (org.domi.furnace.api.entity.Mob) furnaceHandle(); }

    /**
     * Paper CraftMob#setTarget: setTarget(target, null, false) — 이벤트 없이 바꾼다. 같은 월드에 없는 대상이면 아무 일도 없다.
     * 몹을 가진 스레드가 아니면 그 스레드의 다음 틱에 바꾼다.
     */
    @Override
    public void setTarget(org.bukkit.entity.LivingEntity target) {
        java.util.UUID id;
        if (target == null) id = null;
        else if (target instanceof CraftEntity c) id = c.furnaceHandle().uniqueId();
        else return;
        var mob = mob();
        try {
            var ai = mob.aiNow();
            if (ai.isPresent()) setOn(ai.get(), id);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            mob.editAi(a -> {
                setOn(a, id);
                return null;
            });
        }
    }

    /** 같은 월드에 없는 대상이면 MobAi 가 false 로 끝낸다(Furnace 몹은 같은 월드의 대상만 잡는다). */
    private static void setOn(org.domi.furnace.api.entity.ai.MobAi ai, java.util.UUID id) { ai.setTarget(id, false); }

    /** 지금 공격 대상. 몹을 가진 스레드에서만 읽힌다(아니면 ThreadOwnershipException — 다른 몹 상태 읽기와 같다). */
    @Override
    public CraftLivingEntity getTarget() {
        var id = mob().aiNow().flatMap(org.domi.furnace.api.entity.ai.MobAi::target);
        if (id.isEmpty()) return null;
        return org.bukkit.Bukkit.getEntity(id.get()) instanceof CraftLivingEntity l ? l : null;
    }

    private static final Class<MobState> M = MobState.class;

    @Override public boolean isAware() { return EntityStates.read(furnaceHandle(), M, MobState::aware, true, "Mob#isAware"); }

    @Override public void setAware(boolean aware) { EntityStates.write(furnaceHandle(), M, s -> s.setAware(aware), "Mob#setAware"); }

    @Override public boolean isLeftHanded() { return EntityStates.read(furnaceHandle(), M, MobState::leftHanded, false, "Mob#isLeftHanded"); }

    @Override public void setLeftHanded(boolean leftHanded) { EntityStates.write(furnaceHandle(), M, s -> s.setLeftHanded(leftHanded), "Mob#setLeftHanded"); }

    /** Paper: getHandle().isSunBurnTick() — 몹 난수를 한 번 쓴다. */
    @Override public boolean isInDaylight() { return EntityStates.read(furnaceHandle(), M, MobState::sunBurnTick, false, "Mob#isInDaylight"); }

    @Override public int getHeadRotationSpeed() { return EntityStates.read(furnaceHandle(), M, MobState::headRotSpeed, 10, "Mob#getHeadRotationSpeed"); }

    @Override public int getMaxHeadPitch() { return EntityStates.read(furnaceHandle(), M, MobState::maxHeadXRot, 40, "Mob#getMaxHeadPitch"); }

    /** Paper: getExperienceReward(level, null). */
    @Override public int getPossibleExperienceReward() { return EntityStates.read(furnaceHandle(), M, MobState::experienceReward, 0, "Mob#getPossibleExperienceReward"); }

    @Override
    public void lookAt(org.bukkit.Location location) {
        sameWorld(location);
        lookAt(location.getX(), location.getY(), location.getZ());
    }

    @Override
    public void lookAt(org.bukkit.Location location, float headRotationSpeed, float maxHeadPitch) {
        sameWorld(location);
        lookAt(location.getX(), location.getY(), location.getZ(), headRotationSpeed, maxHeadPitch);
    }

    /** Paper: checkNotNull(location, …) 뒤 checkArgument(같은 월드, …). */
    private void sameWorld(org.bukkit.Location location) {
        java.util.Objects.requireNonNull(location, "location cannot be null");
        if (!java.util.Objects.equals(location.getWorld(), getWorld())) throw new IllegalArgumentException("location in a different world");
    }

    @Override
    public void lookAt(org.bukkit.entity.Entity entity) {
        java.util.UUID id = sameWorld(entity);
        EntityStates.write(furnaceHandle(), M, s -> s.lookAtEntity(id, s.headRotSpeed(), s.maxHeadXRot()), "Mob#lookAt");
    }

    @Override
    public void lookAt(org.bukkit.entity.Entity entity, float headRotationSpeed, float maxHeadPitch) {
        java.util.UUID id = sameWorld(entity);
        EntityStates.write(furnaceHandle(), M, s -> s.lookAtEntity(id, headRotationSpeed, maxHeadPitch), "Mob#lookAt");
    }

    private java.util.UUID sameWorld(org.bukkit.entity.Entity entity) {
        java.util.Objects.requireNonNull(entity, "entity cannot be null");
        if (!java.util.Objects.equals(entity.getWorld(), getWorld())) throw new IllegalArgumentException("entity in a different world");
        return entity.getUniqueId();
    }

    /** 바닐라 LookControl.setLookAt(x, y, z) = 몹 자신의 고개 속도·최대 각도로. */
    @Override
    public void lookAt(double x, double y, double z) {
        EntityStates.write(furnaceHandle(), M, s -> s.lookAt(x, y, z, s.headRotSpeed(), s.maxHeadXRot()), "Mob#lookAt");
    }

    @Override
    public void lookAt(double x, double y, double z, float headRotationSpeed, float maxHeadPitch) {
        EntityStates.write(furnaceHandle(), M, s -> s.lookAt(x, y, z, headRotationSpeed, maxHeadPitch), "Mob#lookAt");
    }
}
