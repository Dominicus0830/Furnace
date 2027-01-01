package org.bukkit.craftbukkit.entity;

import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Projectile;
import org.bukkit.projectiles.ProjectileSource;
import org.domi.furnace.api.event.cause.CauseEntry;
import org.domi.furnace.compat.paper.Compat;

/** 투사체 엔티티 위의 Bukkit {@link Projectile} 공통 몸통(Paper AbstractProjectile 자리 — 화살·화염구·라마 침·셜커 탄환도 이 사슬). 쏜 쪽은 핸들의 원인 사슬에서 SHOOT 항목을 찾아 읽는다(핸들을 만든 순간 값). */
public abstract class AbstractProjectile extends CraftEntity implements Projectile {

    protected AbstractProjectile(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code AbstractProjectile(server, entity)}. */
    public AbstractProjectile(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Entity entity) { super(server, entity); }

    @Override
    public UUID getOwnerUniqueId() {
        if (org.domi.furnace.compat.paper.EntityStates.live(furnaceHandle())) {
            UUID live = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), PS, org.domi.furnace.api.entity.ProjectileState::projectileOwner, null, "Projectile#getOwnerUniqueId");
            if (live != null) return live;
        }
        Optional<CauseEntry> shoot = furnaceHandle().origin().first(e -> CauseEntry.SHOOT.equals(e.action()) && e.uuid() != null);
        return shoot.map(CauseEntry::uuid).orElse(null);
    }

    /**
     * 쏜 쪽: 플레이어는 어디서나, 플레이어가 아닌 쪽은 투사체의 월드에서 UUID 로 찾는다({@link Compat#entityByUuid} — 틱 스레드에서는 그 엔티티를 가진
     * region 에서만 보이고, 실행 이력과 상관없이 같은 답이다). 쏜 쪽이 사라졌거나 다른 region 에 있으면 null.
     */
    @Override
    public ProjectileSource getShooter() {
        // 발사기 기록은 그 엔티티를 가진 스레드에서만 읽는다(다른 스레드에서는 주인 UUID 길 — getOwnerUniqueId 와 같다)
        var dispenser = !org.domi.furnace.compat.paper.EntityStates.live(furnaceHandle()) ? null
                : org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), PS, org.domi.furnace.api.entity.ProjectileState::projectileDispenser, null, "Projectile#getShooter");
        if (dispenser != null) return new org.bukkit.craftbukkit.projectiles.CraftBlockProjectileSource(getWorld().getBlockAt(dispenser.x(), dispenser.y(), dispenser.z()));
        UUID id = getOwnerUniqueId();
        if (id == null) return null;
        var player = org.bukkit.Bukkit.getPlayer(id);
        if (player != null) return player;
        // 투사체의 지금 월드(getWorld 와 같은 길 — 오래된 감싸개도 차원을 옮긴 뒤의 월드에서 찾는다, 바닐라 Projectile.getOwner 와 같다)
        var world = getWorld() instanceof org.bukkit.craftbukkit.CraftWorld cw ? cw.furnaceHandle() : Compat.furnace().world(furnaceHandle().location().world());
        var fake = Compat.detachedPlayer(id, world.dimension());   // NMS 로 만든 월드에 없는 플레이어(FAWE 가짜)가 쏜 것
        if (fake != null) return fake;
        return Compat.entityByUuid(world, id) instanceof ProjectileSource s ? s : null;
    }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> PS = org.domi.furnace.api.entity.ProjectileState.class;

    /** Paper: 엔티티면 그 엔티티를 주인으로, 아니면 바닐라 setOwner(null) 처럼 주인을 그대로 둔다. */
    @Override
    public void setShooter(ProjectileSource source) {
        UUID id = source instanceof org.bukkit.entity.Entity e ? e.getUniqueId() : null;
        // Paper: 블록이 쏜 것으로 두면 주인은 그대로 두고 쏜 쪽만 바꾼다. 그 밖에는 블록 기록을 지운다
        var at = source instanceof org.bukkit.projectiles.BlockProjectileSource b
                ? new org.domi.furnace.api.world.BlockPos(b.getBlock().getX(), b.getBlock().getY(), b.getBlock().getZ()) : null;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), PS, s -> {
            s.setProjectileDispenser(at);
            s.setProjectileOwner(id);
        }, "Projectile#setShooter");
    }

    @Override public boolean hasLeftShooter() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), PS, org.domi.furnace.api.entity.ProjectileState::projectileLeftOwner, false, "Projectile#hasLeftShooter"); }

    @Override public void setHasLeftShooter(boolean leftShooter) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), PS, s -> s.setProjectileLeftOwner(leftShooter), "Projectile#setHasLeftShooter"); }

    @Override public boolean hasBeenShot() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), PS, org.domi.furnace.api.entity.ProjectileState::projectileHasBeenShot, false, "Projectile#hasBeenShot"); }

    @Override public void setHasBeenShot(boolean beenShot) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), PS, s -> s.setProjectileHasBeenShot(beenShot), "Projectile#setHasBeenShot"); }

    @Override
    public boolean canHitEntity(org.bukkit.entity.Entity entity) {
        // Paper: getHandle().canHitEntity(((CraftEntity) entity).getHandle()) — 투사체 종류마다의 바닐라 재정의를 서버 투사체가 따른다. 사라진 투사체는 거짓
        org.domi.furnace.api.entity.Entity target = ((CraftEntity) entity).furnaceHandle();
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.ProjectileState.class,
                s -> s.canHitEntity(target), false, "Projectile#canHitEntity");
    }

    @Override
    public void hitEntity(org.bukkit.entity.Entity entity) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        hitEntity(entity, entity.getLocation().toVector());
    }

    @Override
    public void hitEntity(org.bukkit.entity.Entity entity, org.bukkit.util.Vector vector) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        com.google.common.base.Preconditions.checkArgument(vector != null, "Vector cannot be null");
        org.domi.furnace.api.entity.Entity target = ((CraftEntity) entity).furnaceHandle();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), PS,
                s -> s.hitEntity(target, vector.getX(), vector.getY(), vector.getZ()), "Projectile#hitEntity");
    }

    @Override
    @Deprecated
    public boolean doesBounce() { return false; }

    @Override
    @Deprecated
    public void setBounce(boolean doesBounce) {}
}
