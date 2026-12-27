// 바닐라 Projectile: 소유자(UUID)·쏜 뒤 소유자에게서 벗어났는지(leftOwner)·shoot 속도, 틱마다 움직임에 따른 맞음 판정(블록 충돌 + 엔티티·플레이어 훑기).
package org.domi.furnace.server.entity;

import java.util.UUID;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Clip;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.Projectile")
public abstract class Projectile extends Entity {
    private UUID ownerUUID;
    private Targetable owner;
    public boolean leftOwner;
    public boolean hasBeenShot;
    /** Paper projectileSource 가 발사기인 경우의 발사기 자리(바닐라에 없고 저장하지 않는다). 없으면 null. */
    private Pos dispenserSource;

    public void setDispenserSource(Pos pos) { dispenserSource = pos; }

    public Pos dispenserSource() { return dispenserSource; }

    /** 맞은 대상: 블록이면 pos·face, 엔티티/플레이어면 target. 빗나감은 null. */
    public record Hit(Targetable target, Pos blockPos, int face, double x, double y, double z) {
        public boolean isEntity() { return target != null; }
    }

    protected Projectile(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    /** Paper: null 이면 주인·발사기 출처를 모두 지운다. */
    public void setOwner(Targetable o) {
        if (o != null) {
            ownerUUID = NeutralMob.uuidOf(o);
            owner = o;
        } else {
            ownerUUID = null;
            owner = null;
            dispenserSource = null;
        }
    }

    /** 주인을 UUID 로만 정한다(그 주인이 이 레벨에 없을 때): 캐시를 비워 다음에 서버가 UUID 로 다시 찾는다(바닐라 ownerUUID 대입 + cachedOwner 비움). */
    public void setOwnerUuid(UUID id) {
        ownerUUID = id;
        owner = null;
    }

    public UUID ownerUuid() { return ownerUUID; }

    /** 시선 방향 단위 벡터(getLookAngle). */
    static double[] lookOf(Targetable t) {
        if (t instanceof Player p) return org.domi.furnace.server.block.Clip.viewVector(p.pitch(), p.yaw());
        if (EntityTarget.unwrap(t) instanceof Entity e) return org.domi.furnace.server.block.Clip.viewVector(e.xRot(), e.yRot());
        return new double[] {0.0, 0.0, 0.0};
    }

    /**
     * Paper Projectile.preOnHit: ProjectileHitEvent 를 부르고 onHit 으로 넘긴다. 취소하면 엔티티 적중은 없던 일이 되고,
     * 블록 적중은 블록 반응(onProjectileHit)만 빠진다(투사체는 그대로 박히거나 사라진다).
     */
    protected void preOnHit(Hit hit) {
        hitCancelled = !pluginAllowsHit(hit);
        if (!hit.isEntity() || !hitCancelled) onHit(hit);
    }

    /** 플러그인 Projectile#hitEntity: 그 대상을 그 자리에서 맞힌 것처럼(주인 스레드). */
    public void hitBy(Targetable target, double x, double y, double z) { preOnHit(new Hit(target, null, 0, x, y, z)); }

    /** 생물이 아닌 대상도 적중 대상으로 감싼다. */
    public static Targetable asTarget(Rider r) { return r instanceof Targetable t ? t : new EntityTarget((Entity) r); }

    /** Paper Projectile.hitCancelled: 마지막 적중을 플러그인이 취소했는가(관통 화살이 다음 적중 때 본다). */
    protected boolean hitCancelled;

    private boolean pluginAllowsHit(Hit hit) {
        var ge = level.gameEvents();
        if (!ge.has(org.domi.furnace.api.event.entity.ProjectileHitEvent.class) && !ge.has(org.domi.furnace.api.event.entity.ProjectileCollideEvent.class)) return true;
        Targetable t = hit.target();
        Entity hitEntity = t instanceof EnderDragonPart part ? part.parent : EntityTarget.unwrap(t) instanceof Entity e ? e : null;
        Player hitPlayer = t instanceof Player p ? p : null;
        Pos bp = hit.isEntity() ? null : hit.blockPos();
        return ge.projectileHit(this, hitEntity, hitPlayer, bp, bp == null ? 0 : level.getBlockState(bp), hit.face());
    }

    /** 마지막으로 찾은 주인(살아 있는지 보지 않는다 — 바닐라 getOwner 는 제거되지 않았으면 죽었어도 돌려준다). */
    protected Targetable lastOwner() { return owner; }

    /** 월드에서 빠졌는가. 죽는 중인 주인은 아직 빠지지 않았다 — 쏜 가스트가 죽어도 불덩이는 계속 난다. */
    static boolean removed(Targetable t) { return t instanceof Rider r ? r.isRemoved() : !t.isAlive(); }

    public Targetable getOwner() {
        if (owner != null && !removed(owner)) return owner;
        if (ownerUUID != null) {
            owner = level.getTargetableByUuid(ownerUUID);
            return owner;
        }
        return null;
    }

    /** 원인 사슬: [쏜 쪽 shoot](주인을 아는 만큼 — 주인을 찾으러 가지 않는다). */
    @Override
    protected org.domi.furnace.api.event.cause.CauseChain derivedOrigin() {
        return owner == null ? org.domi.furnace.api.event.cause.CauseChain.NONE
                : org.domi.furnace.server.plugin.Causes.of(owner, org.domi.furnace.api.event.cause.CauseEntry.SHOOT);
    }

    public int ownerId() { return owner == null ? 0 : owner.id(); }

    @Override
    public int spawnData() { return owner == null ? 0 : owner.id(); }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        if (ownerUUID != null) tag.putIntArray("Owner", uuidToInts(ownerUUID));
        if (leftOwner) tag.putBoolean("LeftOwner", true);
        tag.putBoolean("HasBeenShot", hasBeenShot);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        if (tag.tags().get("Owner") instanceof int[] u && u.length == 4) {
            ownerUUID = new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
            owner = null;
        }
        leftOwner = tag.getBoolean("LeftOwner");
        hasBeenShot = tag.getBoolean("HasBeenShot");
    }

    protected boolean ownedBy(Targetable t) { return ownerUUID != null && ownerUUID.equals(NeutralMob.uuidOf(t)); }

    @Override
    public void tick() {
        if (!hasBeenShot) {   // cnp:83 첫 틱에 주인이 원인인 PROJECTILE_SHOOT
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.PROJECTILE_SHOOT, getOwner());
            hasBeenShot = true;
        }
        if (!leftOwner) leftOwner = checkLeftOwner();
        super.tick();
    }

    /** getRootVehicle: 탈것이 없으면 자기 자신. */
    static Object rootOf(Object x) {
        if (x instanceof Entity e) return e.rootVehicle();
        if (x instanceof EntityTarget w) return w.entity.rootVehicle();
        if (x instanceof Player p) return p.rootVehicle();
        return x;
    }

    /** 바닐라: 뿌리 탈것이 소유자와 같은 맞출 수 있는 엔티티가 겹쳐 있는 동안은 아직 소유자를 벗어나지 않은 것. */
    private boolean checkLeftOwner() {
        Targetable o = getOwner();
        if (o != null) {
            Object ownerRoot = rootOf(o);
            AABB box = boundingBox().expandTowards(vx(), vy(), vz()).inflate(1.0);
            for (Entity e : level.getEntities(this, box, x -> x.isPickable())) {
                if (rootOf(e) == ownerRoot) return false;
            }
            boolean[] inside = {false};
            level.forEachPlayerIn(box, q -> { if (rootOf(q) == ownerRoot) inside[0] = true; });
            if (inside[0]) return false;
        }
        return true;
    }

    /** Projectile.canHitEntity: 맞출 수 있고, 소유자는 한 번 벗어나기 전에는 안 맞는다. */
    protected final boolean canHitTarget(Targetable t) { return canHit(t); }

    /**
     * Paper {@code Projectile.canHitEntity(Entity)}(공개): 이 투사체가 그 엔티티(Entity 또는 Player)를 맞출 수 있는가. 하위 클래스 재정의까지 따른다
     * (화살 관통 제외·불덩이류/셜커 탄환 noPhysics·낚시찌 아이템·바람 돌격). 소유 스레드에서 부른다.
     */
    public final boolean canHitEntity(Rider r) { return canHit(r); }

    /**
     * 바닐라 canHitEntity 의 몸통. t 는 찾기가 넘기는 Targetable(생물·플레이어·{@link EntityTarget} 껍데기) 또는 그 밖의 Entity 다.
     * canBeHitByProjectile(살아 있고 맞출 수 있음) → Paper: 소유자·대상이 둘 다 플레이어이고 소유자가 대상을 못 보면(플러그인 숨김) 거짓 →
     * 소유자와 같은 탈것(뿌리 탈것이 같음)인 대상은 소유자를 한 번 벗어나기 전에는 못 맞힌다.
     */
    protected boolean canHit(Object t) {
        if (!(t instanceof Targetable tt ? tt.isPickable() : t instanceof Entity e && e.isAlive() && e.isPickable())) return false;
        Targetable o = getOwner();
        if (o instanceof Player op && t instanceof Player tp && op != tp
                && !org.domi.furnace.server.entity.view.EntityViewRules.canSee(op, tp.uuid())) return false;
        return o == null || leftOwner || rootOf(o) != rootOf(t);
    }

    /** 대상 엔티티의 noPhysics(플레이어는 관전자일 때 — 그때는 이미 맞출 수 없다). */
    static boolean targetNoPhysics(Object t) {
        if (t instanceof Entity e) return e.noPhysics;
        if (t instanceof EntityTarget w) return w.entity.noPhysics;
        return false;
    }

    /** Projectile.shoot(x, y, z, speed, inaccuracy): 방향에 무작위 흩어짐(엔티티 난수 3번)을 더해 속도로. */
    public void shoot(double dx, double dy, double dz, float speed, float inaccuracy) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double nx = len < 1.0E-4 ? 0.0 : dx / len, ny = len < 1.0E-4 ? 0.0 : dy / len, nz = len < 1.0E-4 ? 0.0 : dz / len;   // Vec3.normalize
        double spread = 0.0172275 * inaccuracy;
        nx += random.triangle(0.0, spread);
        ny += random.triangle(0.0, spread);
        nz += random.triangle(0.0, spread);
        double sx = nx * speed, sy = ny * speed, sz = nz * speed;
        setDeltaMovement(sx, sy, sz);
        double h = Math.sqrt(sx * sx + sz * sz);
        setYRot((float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(sx, sz) * (double) (180.0F / (float) Math.PI)));
        setXRot((float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(sy, h) * (double) (180.0F / (float) Math.PI)));
        yRotO = yRot();
        xRotO = xRot();
    }

    /**
     * Projectile.shootFromRotation: 쏜 쪽의 시선(xRot, yRot)과 z 오프셋으로 방향을 정해 shoot 하고, 쏜 쪽의 속도(getDeltaMovement)를 더한다
     * (땅에 서 있으면 y 는 더하지 않는다).
     */
    public void shootFromRotation(float xRot, float yRot, float zOffset, float power, float inaccuracy, double[] shooterMovement, boolean shooterOnGround) {
        float rad = (float) (Math.PI / 180.0);
        float f = -org.domi.furnace.server.entity.ai.control.Mth.sin(yRot * rad) * org.domi.furnace.server.entity.ai.control.Mth.cos(xRot * rad);
        float f1 = -org.domi.furnace.server.entity.ai.control.Mth.sin((xRot + zOffset) * rad);
        float f2 = org.domi.furnace.server.entity.ai.control.Mth.cos(yRot * rad) * org.domi.furnace.server.entity.ai.control.Mth.cos(xRot * rad);
        shoot(f, f1, f2, power, inaccuracy);
        if (level.game().bool(org.domi.furnace.server.config.game.GameKeys.ABSOLUTE_PROJECTILE_VELOCITY)) return;   // Paper misc.disable-relative-projectile-velocity
        setDeltaMovement(vx() + shooterMovement[0], vy() + (shooterOnGround ? 0.0 : shooterMovement[1]), vz() + shooterMovement[2]);
    }

    /** 이동 선분에서 맞은 것(블록 → 엔티티 순으로 가장 가까운 것). */
    protected Hit findHit(double fx, double fy, double fz, double tx, double ty, double tz) {
        Hit best = null;
        Clip.Result r = Clip.clipCollider(level, org.domi.furnace.server.block.CollisionContext.of(this), fx, fy, fz, tx, ty, tz);   // ProjectileUtil: 투사체 문맥
        double limit = 1.0;
        if (!r.miss()) {
            best = new Hit(null, r.pos(), r.face(), r.x(), r.y(), r.z());
            tx = r.x();
            ty = r.y();
            tz = r.z();
        }
        Hit ent = findHitEntity(fx, fy, fz, tx, ty, tz);
        return ent != null ? ent : best;
    }

    protected Hit findHitEntity(double fx, double fy, double fz, double tx, double ty, double tz) {
        AABB box = boundingBox().expandTowards(vx(), vy(), vz()).inflate(1.0);
        double bestD = Double.MAX_VALUE;
        Targetable bestT = null;
        double[] bestP = null;
        // 바닐라 Level.getEntities: 드래곤이 잡히면 바로 뒤에 파트 8개를 상자 검사 없이 조건만으로 붙인다
        java.util.List<Targetable> cands = new java.util.ArrayList<>();
        // 맞을 수 있는 종류만 훑는다 — 투사체·아이템이 몰린 곳에서 서로를 모두 견주지 않는다
        for (Entity e : level.getEntitiesOfType(Targetable.class, box, x -> x != this)) {
            cands.add((Targetable) e);
            if (e instanceof EnderDragon d) java.util.Collections.addAll(cands, d.subEntities);
        }
        for (Entity e : level.getEntitiesOfType(ProjectileSolid.class, box, x -> x != this)) cands.add(new EntityTarget(e));
        for (Targetable t : cands) {
            if (!canHitTarget(t) || !shouldHit(t)) continue;
            double[] p = clipTarget(t, fx, fy, fz, tx, ty, tz);
            if (p == null) continue;
            double d = (p[0] - fx) * (p[0] - fx) + (p[1] - fy) * (p[1] - fy) + (p[2] - fz) * (p[2] - fz);
            if (d < bestD) {
                bestD = d;
                bestT = t;
                bestP = p;
            }
        }
        java.util.List<Player> players = new java.util.ArrayList<>();
        level.forEachPlayerIn(box, players::add);
        for (Player pl : players) {
            if (!canHitTarget(pl) || !shouldHit(pl)) continue;
            double[] p = clipTarget(pl, fx, fy, fz, tx, ty, tz);
            if (p == null) continue;
            double d = (p[0] - fx) * (p[0] - fx) + (p[1] - fy) * (p[1] - fy) + (p[2] - fz) * (p[2] - fz);
            if (d < bestD) {
                bestD = d;
                bestT = pl;
                bestP = p;
            }
        }
        return bestT == null ? null : new Hit(bestT, null, 0, bestP[0], bestP[1], bestP[2]);
    }

    protected boolean shouldHit(Targetable t) { return true; }

    /** ProjectileUtil.getEntityHitResult 의 한 칸: 상자를 0.3 키워 선분과 교차. 이미 상자 안에서 떠나면 맞지 않는다(들어가는 면이 없다). */
    protected static double[] clipTarget(Targetable t, double fx, double fy, double fz, double tx, double ty, double tz) {
        return t.boundingBox().inflate(0.3F).clip(fx, fy, fz, tx, ty, tz);
    }

    protected void onHit(Hit hit) {
        Targetable at = hit.target();   // EntityHitResult(entity).getLocation: 맞은 엔티티가 선 자리(상자에 닿은 점이 아니다)
        if (hit.target() instanceof EnderDragonPart part) {
            // 파트는 Entity·LivingEntity 가 아니라 각 투사체가 hurtByMob 으로 부른다 — 주인(플레이어 포함)·투사체를 실어 둔다
            part.beginProjectileHit(getOwner(), this);
            try {
                onHitEntity(hit);
            } finally {
                part.endProjectileHit();
            }
            level.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.PROJECTILE_LAND, new Vec3(at.x(), at.y(), at.z()), org.domi.furnace.server.world.gameevent.GameEventContext.of(this));
            return;
        }
        if (hit.isEntity()) {
            onHitEntity(hit);
            level.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.PROJECTILE_LAND, new Vec3(at.x(), at.y(), at.z()), org.domi.furnace.server.world.gameevent.GameEventContext.of(this));
        } else {
            onHitBlock(hit);
            if (hit.blockPos() != null) level.gameEventFrom("projectile_land", hit.blockPos(), this, level.getBlockState(hit.blockPos()));   // cnp:177 칸 가운데 + 블록 상태
        }
    }

    /** Entity.doEnchantDamageEffects(쏜 쪽, 맞은 쪽): 가시와 때린 뒤 마법. 둘 다 생물(플레이어 포함)일 때만. */
    protected final void enchantDamageEffects(Targetable owner, Targetable target) {
        if (!(owner instanceof LivingEntity || owner instanceof Player) || !(target instanceof LivingEntity || target instanceof Player)) return;
        EnchantEffects.doPostHurt(level, target, owner);
        EnchantEffects.doPostDamage(owner, target);
    }

    /** Projectile.getEffectSource: 주인, 없으면 자신. */
    protected final Rider effectSource() { return getOwner() instanceof Rider r ? r : this; }

    protected void onHitEntity(Hit hit) {}

    /** Projectile.onHitBlock: 맞은 블록의 onProjectileHit(하위 클래스는 super 를 부른다). Paper: 적중 이벤트가 취소됐으면 블록은 반응하지 않는다. */
    protected void onHitBlock(Hit hit) {
        if (hitCancelled || hit.blockPos() == null || !(level instanceof org.domi.furnace.server.block.BlockLevel bl)) return;
        int state = bl.getBlockState(hit.blockPos());
        org.domi.furnace.server.block.B.behavior(state).onProjectileHit(bl, state, hit, this);
    }

    /**
     * Projectile.mayInteract(level, pos): 쏜 쪽이 플레이어면 그 플레이어의 mayInteract(스폰 보호 밖이고 월드 보더 안),
     * 아니면 쏜 쪽이 없거나 게임룰 mobGriefing.
     */
    @Override
    public boolean mayInteract(org.domi.furnace.server.block.BlockLevel level, Pos pos) {
        Targetable o = getOwner();
        if (o instanceof Player p) return p.mayInteract(level, pos);
        return o == null || level.gameRule("mobGriefing");
    }

    /** 블록을 깰 수 있는 투사체(1.20.1 은 게임 규칙 없이 impact_projectiles 종류면 된다). */
    public boolean mayBreak(org.domi.furnace.server.block.BlockLevel level) {
        return type().is("minecraft:impact_projectiles");
    }

    /** ProjectileUtil.rotateTowardsMovement: 날아가는 방향으로 factor 만큼 튼다(updateRotation 과 각도 기준이 다르다). */
    protected final void rotateTowardsMovement(float factor) {
        double mx = vx(), my = vy(), mz = vz();
        if (mx * mx + my * my + mz * mz == 0.0) return;
        double h = Math.sqrt(mx * mx + mz * mz);
        setYRot((float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(mz, mx) * (double) (180.0F / (float) Math.PI)) + 90.0F);
        setXRot((float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(h, my) * (double) (180.0F / (float) Math.PI)) - 90.0F);
        while (xRot() - xRotO < -180.0F) xRotO -= 360.0F;
        while (xRot() - xRotO >= 180.0F) xRotO += 360.0F;
        while (yRot() - yRotO < -180.0F) yRotO -= 360.0F;
        while (yRot() - yRotO >= 180.0F) yRotO += 360.0F;
        setXRot(xRotO + (xRot() - xRotO) * factor);
        setYRot(yRotO + (yRot() - yRotO) * factor);
    }

    /** Projectile.updateRotation: 이동 방향으로 0.2 보간. */
    protected static float lerpRotation(float old, float cur) {
        while (cur - old < -180.0F) old -= 360.0F;
        while (cur - old >= 180.0F) old += 360.0F;
        return old + (cur - old) * 0.2F;
    }
}
