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

    /** 맞은 대상: 블록이면 pos·face, 엔티티/플레이어면 target. 월드 보더에 막혔으면 border(그때 pos 는 막힌 칸). 빗나감은 null. */
    public record Hit(Targetable target, Pos blockPos, int face, double x, double y, double z, boolean border) {
        public Hit(Targetable target, Pos blockPos, int face, double x, double y, double z) { this(target, blockPos, face, x, y, z, false); }

        public boolean isEntity() { return target != null; }
    }

    protected Projectile(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    public void setOwner(Targetable o) {
        if (o != null) {
            ownerUUID = NeutralMob.uuidOf(o);
            owner = o;
        }
    }

    /** 주인을 UUID 로만 정한다(그 주인이 이 레벨에 없을 때): 캐시를 비워 다음에 서버가 UUID 로 다시 찾는다(바닐라 ownerUUID 대입 + cachedOwner 비움). */
    public void setOwnerUuid(UUID id) {
        ownerUUID = id;
        owner = null;
    }

    public UUID ownerUuid() { return ownerUUID; }

    /** ProjectileDeflection: NONE 튕기지 않음, AIM 튕긴 쪽의 시선(단위), REVERSE 반대로 반 속도·방향 170~190도 틀기, BREEZE 브리즈 튕김 소리 + REVERSE. */
    public enum Deflection { NONE, AIM, REVERSE, BREEZE }

    /** tags/entity_type redirectable_projectile(fireball·wind_charge·breeze_wind_charge): 맞을 수 있고 튕겨 낼 수 있다(Projectile.isPickable). */
    public boolean isRedirectable() {
        String n = type().name();
        return n.equals("minecraft:fireball") || n.equals("minecraft:wind_charge") || n.equals("minecraft:breeze_wind_charge");
    }

    @Override public boolean isPickable() { return isRedirectable(); }

    private Targetable lastDeflectedBy;

    /**
     * Projectile.deflect(deflection, deflecter, owner, byAttack): 서버에서 방식대로 속도를 바꾸고 주인을 owner 로 바꾼 뒤 onDeflection.
     * 튕김을 받지 않으면(canDeflect 거짓) false. AIM 은 튕긴 쪽이 없으면(null) 속도를 건드리지 않는다.
     */
    public boolean deflect(Deflection d, Targetable deflecter, Targetable newOwner, boolean byAttack) {
        if (!canDeflect()) return false;
        switch (d) {
            case AIM -> {
                if (deflecter != null) {
                    double[] v = lookOf(deflecter);
                    double len = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
                    if (len < 1.0E-5) setDeltaMovement(0.0, 0.0, 0.0);
                    else setDeltaMovement(v[0] / len, v[1] / len, v[2] / len);
                    hasImpulse = true;
                }
            }
            case BREEZE -> {
                if (deflecter instanceof Entity e) level.playSound(null, e, "entity.breeze.deflect", "hostile", 1.0F, 1.0F);
                reverse();
            }
            case REVERSE -> reverse();
            case NONE -> { }
        }
        if (this instanceof AbstractArrow arrow) arrow.setOwner(newOwner, false);   // Paper: 튕겨도 줍기 규칙은 그대로
        else setOwner(newOwner);
        onDeflection(byAttack);
        return true;
    }

    /** ProjectileDeflection.REVERSE: 속도 -0.5배, 바라보는 방향 170 + 난수(0~20)도 틀기. */
    private void reverse() {
        float turn = 170.0F + random.nextFloat() * 20.0F;
        setDeltaMovement(vx() * -0.5, vy() * -0.5, vz() * -0.5);
        setYRot(yRot() + turn);
        yRotO += turn;
        hasImpulse = true;
    }

    private static double[] lookOf(Targetable t) {
        if (t instanceof Player p) return org.domi.furnace.server.block.Clip.viewVector(p.pitch(), p.yaw());
        if (t instanceof Entity e) return org.domi.furnace.server.block.Clip.viewVector(e.xRot(), e.yRot());
        return new double[] {0.0, 0.0, 0.0};
    }

    /** Projectile.deflect(AIM_DEFLECT, deflecter, owner, byAttack): 시선 방향 단위 벡터가 속도가 된다(플레이어 공격). */
    public boolean deflectAim(Player deflecter, Targetable newOwner, boolean byAttack) { return deflect(Deflection.AIM, deflecter, newOwner, byAttack); }

    /**
     * Projectile.hitTargetOrDeflectSelf: 맞은 엔티티가 튕기는 쪽(브리즈)이면 이 투사체가 튕겨 나가고 onHit 은 부르지 않는다. 튕겼으면 true.
     * 그 밖에는 redirectable_projectile 을 맞췄을 때 그쪽을 시선 방향으로 튕긴 뒤 onHit. 월드 보더에 막힌 화살·낚시찌는 보더에서 튕겨 나온다.
     */
    protected boolean hitTargetOrDeflectSelf(Hit hit) {
        hitCancelled = !pluginAllowsHit(hit);
        if (hitCancelled) return false;   // 플러그인 ProjectileHitEvent 취소(Paper preHitTargetOrDeflectSelf): 이번 적중을 무시
        if (hit.isEntity() && !(hit.target() instanceof EnderDragonPart)) {
            Targetable t = hit.target();
            Deflection d = t.projectileDeflection(this);
            if (d != Deflection.NONE) {
                if (t != lastDeflectedBy && deflect(d, t, getOwner(), false)) lastDeflectedBy = t;
                return true;
            }
            // 바닐라: redirectable_projectile(불덩이·바람 돌격)을 맞히면 그것을 쏜 쪽의 시선 방향으로 튕긴 뒤 onHit
            if (EntityTarget.unwrap(t) instanceof Projectile other && other.isRedirectable()) other.deflect(Deflection.AIM, getOwner(), getOwner(), true);
        }
        if (hit.border() && shouldBounceOnWorldBorder() && deflect(Deflection.REVERSE, null, getOwner(), false)) {
            setDeltaMovement(vx() * 0.2, vy() * 0.2, vz() * 0.2);
            return true;
        }
        onHit(hit);
        return false;
    }

    /** 월드 보더에 막히면 튕기는가. 아니면 블록에 맞은 것처럼 끝난다. */
    protected boolean shouldBounceOnWorldBorder() { return false; }

    /** 플러그인 Projectile#hitEntity: 그 대상을 그 자리에서 맞힌 것처럼(주인 스레드). */
    public void hitBy(Targetable target, double x, double y, double z) { hitTargetOrDeflectSelf(new Hit(target, null, 0, x, y, z)); }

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

    /** 투사체는 포털에서 나온 뒤 2틱이면 다시 포털을 쓸 수 있다. */
    @Override public int getDimensionChangingDelay() { return 2; }

    /** 튕김을 받는가(바람 구슬은 처음 5틱 동안 거짓). */
    protected boolean canDeflect() { return true; }

    /** Projectile.onDeflection(entity, byAttack): 기본은 아무것도 안 한다. */
    protected void onDeflection(boolean byAttack) {}

    /** 마지막으로 찾은 주인(살아 있는지 보지 않는다 — 바닐라 getOwner 는 제거되지 않았으면 죽었어도 돌려준다). */
    protected Targetable lastOwner() { return owner; }

    /** 월드에서 빠졌는가. 죽는 중인 주인은 아직 빠지지 않았다 — 쏜 가스트가 죽어도 불덩이는 계속 난다. */
    static boolean removed(Targetable t) { return t instanceof Rider r ? r.isRemoved() : !t.isAlive(); }

    public Targetable getOwner() {
        if (owner != null && !removed(owner)) return owner;
        if (ownerUUID != null) {
            owner = findOwner(ownerUUID);
            return owner;
        }
        return null;
    }

    /** 그 UUID 의 주인. 같은 레벨에서만 찾는다(엔더 진주는 모든 레벨에서). */
    protected Targetable findOwner(UUID id) { return level.getTargetableByUuid(id); }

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
            setOwnerUuid(new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL));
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
        double nx = dx / len, ny = dy / len, nz = dz / len;
        double spread = 0.0172275 * inaccuracy;
        nx += random.triangle(0.0, spread);
        ny += random.triangle(0.0, spread);
        nz += random.triangle(0.0, spread);
        double sx = nx * speed, sy = ny * speed, sz = nz * speed;
        setDeltaMovement(sx, sy, sz);
        hasImpulse = true;
        double h = Math.sqrt(sx * sx + sz * sz);
        setYRot((float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(sx, sz) * (double) (180.0F / (float) Math.PI)));
        setXRot((float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(sy, h) * (double) (180.0F / (float) Math.PI)));
        yRotO = yRot();
        xRotO = xRot();
    }

    /**
     * Projectile.shootFromRotation: 쏜 쪽의 시선(xRot, yRot)과 z 오프셋으로 방향을 정해 shoot 하고, 쏜 쪽의 알려진 이동량을 더한다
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
        Hit block = clipIncludingBorder(fx, fy, fz, tx, ty, tz);
        Hit ent = block == null ? findHitEntity(fx, fy, fz, tx, ty, tz) : findHitEntity(fx, fy, fz, block.x(), block.y(), block.z());
        return ent != null ? ent : block;
    }

    /** 이번 틱 속도만큼 움직이는 길에서 맞은 것(ProjectileUtil.getHitResultOnMoveVector). */
    protected final Hit findHitOnMove() { return findHit(x(), y(), z(), x() + vx(), y() + vy(), z() + vz()); }

    /** CollisionGetter.clipIncludingBorder: 블록 충돌 모양에 맞은 것. 보더 안에서 떠나 보더를 넘으면 넘은 자리를 보더 안쪽으로 당겨 거기서 막힌다. */
    protected final Hit clipIncludingBorder(double fx, double fy, double fz, double tx, double ty, double tz) {
        Clip.Result r = Clip.clipCollider(level, org.domi.furnace.server.block.CollisionContext.of(this), fx, fy, fz, tx, ty, tz);   // ProjectileUtil: 투사체 문맥
        double[] b = level.borderBounds();
        if (withinBounds(b, fx, fz) && !withinBounds(b, r.x(), r.z())) {
            double cx = Math.clamp(r.x(), b[0], b[2] - 1.0E-5F), cz = Math.clamp(r.z(), b[1], b[3] - 1.0E-5F);
            int face = Dir.approximateNearest((float) (r.x() - fx), (float) (r.y() - fy), (float) (r.z() - fz));
            return new Hit(null, new Pos(floor(cx), floor(r.y()), floor(cz)), face, cx, r.y(), cz, true);
        }
        return r.miss() ? null : new Hit(null, r.pos(), r.face(), r.x(), r.y(), r.z());
    }

    private static boolean withinBounds(double[] b, double x, double z) { return x >= b[0] && x < b[2] && z >= b[1] && z < b[3]; }

    protected Hit findHitEntity(double fx, double fy, double fz, double tx, double ty, double tz) {
        AABB box = boundingBox().expandTowards(vx(), vy(), vz()).inflate(1.0);
        double bestD = Double.MAX_VALUE;
        Targetable bestT = null;
        double[] bestP = null;
        // 바닐라 Level.getEntities: 엔티티 뒤에 상자에 걸친 드래곤 파트를 붙인다
        java.util.List<Targetable> cands = new java.util.ArrayList<>();
        // 맞을 수 있는 종류만 훑는다 — 투사체·아이템이 몰린 곳에서 서로를 모두 견주지 않는다
        for (Entity e : level.getEntitiesOfType(Targetable.class, box, x -> x != this)) {
            cands.add((Targetable) e);
        }
        level.entities().forEachDragonPart(box, this, cands::add);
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

    /** Projectile.calculateHorizontalHurtKnockbackDirection: 기본은 투사체 속도 (x, z). 맞은 쪽은 이 반대로 밀린다. */
    public double[] hurtKnockbackDirection(Targetable target) { return new double[] {vx(), vz()}; }

    /** ProjectileUtil.computeMargin(1.21.5~): 갓 쏜 투사체는 맞는 여유가 0 이고, 3틱째부터 틱마다 0.05 씩 0.3 까지 는다. */
    protected final float hitMargin() { return Math.max(0.0F, Math.min(0.3F, (tickCount - 2) / 20.0F)); }

    /** ProjectileUtil.getEntityHitResult 의 한 칸: 상자를 {@link #hitMargin} 만큼 키워 선분과 교차. 이미 상자 안에서 떠나면 맞지 않는다(들어가는 면이 없다). */
    protected final double[] clipTarget(Targetable t, double fx, double fy, double fz, double tx, double ty, double tz) {
        return t.boundingBox().inflate(hitMargin()).clip(fx, fy, fz, tx, ty, tz);
    }

    /** 투사체는 다치지 않는다. 무적이 아니면 속도만 다시 보낸다. */
    @Override
    protected boolean hurtBody(Damage source, float amount) {
        if (!isInvulnerableToBase(source)) markHurt();
        return false;
    }

    /** Projectile.Delayed.spawn: 월드에 넣고, 들어갔으면 쏜 아이템의 발사체 생성 효과를 건다. 플러그인이 막으면 거짓. */
    public final boolean spawnInto(ChunkLevel level, ItemStack ammo) {
        if (!level.addFreshEntity(this)) return false;
        applyOnProjectileSpawned(ammo);
        return true;
    }

    /** 쏜 아이템의 발사체 생성 효과, 그다음 (다른 아이템이면) 쏜 무기의 것. */
    public void applyOnProjectileSpawned(ItemStack ammo) {
        onProjectileSpawned(ammo);
        if (this instanceof AbstractArrow arrow) {
            ItemStack weapon = arrow.getWeaponItem();
            if (weapon != null && !weapon.isEmpty() && weapon.itemId() != ammo.itemId()) onProjectileSpawned(weapon);
        }
    }

    /** 화염(projectile_spawned → ignite 100초). Paper Ignite 는 주인이 있으면 EntityCombustByEntityEvent(쏜 쪽, 화살). */
    private void onProjectileSpawned(ItemStack stack) {
        if (org.domi.furnace.server.item.ItemTools.enchantmentLevel(stack, "minecraft:flame") > 0) {
            Combust.byEntity(level, this, getOwner() instanceof Rider r ? r : null, 100.0F);
        }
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

    protected void onHitEntity(Hit hit) {}

    /** Projectile.onHitBlock: 맞은 블록의 onProjectileHit(하위 클래스는 super 를 부른다). */
    protected void onHitBlock(Hit hit) {
        if (hit.blockPos() == null || !(level instanceof org.domi.furnace.server.block.BlockLevel bl)) return;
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
        if (o instanceof Player p) {
            Player.InventoryHost inv = p.inventoryHost();
            return (inv == null || inv.mayInteract(pos.x(), pos.z())) && level.withinBorder(pos);
        }
        return o == null || level.gameRule("mobGriefing");
    }

    /** Projectile.mayBreak(level): impact_projectiles 종류이고 게임룰 projectilesCanBreakBlocks. */
    public boolean mayBreak(org.domi.furnace.server.block.BlockLevel level) {
        return type().is("minecraft:impact_projectiles") && level.gameRule("projectilesCanBreakBlocks");
    }

    /** Projectile.updateRotation: 지난 틱 방향에서 이동 방향으로 0.2 만큼 튼다. */
    protected final void updateRotation() {
        double h = Math.sqrt(vx() * vx() + vz() * vz());
        setXRot(lerpRotation(xRotO, (float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(vy(), h) * (double) (180.0F / (float) Math.PI))));
        setYRot(lerpRotation(yRotO, (float) (org.domi.furnace.server.entity.ai.control.Mth.atan2(vx(), vz()) * (double) (180.0F / (float) Math.PI))));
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

    /** 움직인 자리가 이번 틱에 포털 안이면 바로 포털을 본다(빠른 투사체가 포털을 지나치지 않게). */
    protected final void handlePortalIfInside() {
        if (portalProcess != null && portalProcess.isInsidePortalThisTick()) handlePortalEntry();
    }

    /** 이동 방향으로 0.2 보간. */
    protected static float lerpRotation(float old, float cur) {
        while (cur - old < -180.0F) old -= 360.0F;
        while (cur - old >= 180.0F) old += 360.0F;
        return old + (cur - old) * 0.2F;
    }

    /** 투사체는 거품 기둥이 지금 속도에 더하기만 한다(상한 없음). */
    @Override
    public void onAboveBubbleCol(boolean down, org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos) {
        setDeltaMovement(vx(), vy() + (down ? -0.03 : 0.1), vz());
        org.domi.furnace.server.block.types.BubbleColumnBlock.sendSurfaceParticles(level, pos);
    }

    @Override
    public void onInsideBubbleColumn(boolean down) {
        setDeltaMovement(vx(), vy() + (down ? -0.03 : 0.06), vz());
        resetFallDistance();
    }
}
