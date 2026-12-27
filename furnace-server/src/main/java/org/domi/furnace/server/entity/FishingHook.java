// 바닐라 FishingHook(낚시찌): 날다가 물에 닿으면 떠다니고(BOBBING), 엔티티에 걸리면 따라다닌다(HOOKED_IN_ENTITY).
// 물속에서 catchingFish 로 입질 타이머(timeUntilLured → timeUntilHooked → nibble)를 돌리고, retrieve 에서 보상·끌어당기기.
package org.domi.furnace.server.entity;

import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Clip;
import org.domi.furnace.server.block.FluidTicker;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.LegacyRandomSource;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.FishingHook")
public class FishingHook extends Projectile {

    /** 바닐라 FishingHook.canHitEntity: 보통 규칙이거나, 살아 있는 아이템 엔티티(소유자 규칙 없이). */
    /** FishingHook.canChangeDimensions: 차원문을 지나지 않는다. */
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }

    @Override
    protected boolean canHit(Object t) { return super.canHit(t) || t instanceof ItemEntity ie && ie.isAlive(); }
    public static final int DATA_HOOKED_ENTITY = EntityDataIds.FishingHook_DATA_HOOKED_ENTITY, DATA_BITING = EntityDataIds.FishingHook_DATA_BITING;

    enum FishHookState { FLYING, HOOKED_IN_ENTITY, BOBBING }

    enum OpenWaterType { ABOVE_WATER, INSIDE_WATER, INVALID }

    private static final int WATER = B.id("water"), LILY_PAD = B.id("lily_pad");

    /** syncronizedRandom: 틱마다 UUID 하위 비트 ^ 게임 시간으로 다시 심는다. */
    private final LegacyRandomSource syncronizedRandom = new LegacyRandomSource(0L);
    private boolean biting;
    int outOfWaterTime;
    int life;
    int nibble;
    int timeUntilLured;
    int timeUntilHooked;
    private float fishAngle;
    boolean openWater = true;
    /** 걸린 엔티티(Entity 또는 Player). */
    private Object hookedIn;
    FishHookState currentState = FishHookState.FLYING;
    int luck;
    int lureSpeed;
    // Paper 의 낚시찌 조절 값(기다림·끌림의 처음 값은 furnace.yml fishing, 각도 0~360)
    int minWaitTime, maxWaitTime, minLureTime, maxLureTime;
    float minLureAngle = 0.0F, maxLureAngle = 360.0F;
    boolean applyLure = true, rainInfluenced = true, skyInfluenced = true;
    /** Paper CraftFishHook.biteChance: 정하지 않으면 -1(읽을 때 비 오는 곳 0.0033 아니면 0.002). 낚시 논리는 읽지 않는다. */
    double biteChance = -1.0;

    public FishingHook(ChunkLevel level, int id) { this(level, id, 0, 0); }

    private FishingHook(ChunkLevel level, int id, int luck, int lureSpeed) {
        super(EntityType.FISHING_BOBBER, level, id);
        var game = level.game();
        minWaitTime = game.i(GameKeys.FISHING_MIN_WAIT);
        maxWaitTime = game.i(GameKeys.FISHING_MAX_WAIT);
        minLureTime = game.i(GameKeys.FISHING_MIN_APPROACH);
        maxLureTime = game.i(GameKeys.FISHING_MAX_APPROACH);
        this.luck = Math.max(0, luck);
        this.lureSpeed = Math.max(0, lureSpeed);
    }

    /** FishingHook(player, level, luck, lureSpeed): 눈 높이에서 시선 쪽으로 0.6 + 흔들림(엔티티 난수 triangle 3번). */
    public FishingHook(Player owner, ChunkLevel level, int id, int luck, int lureSpeed) {
        this(level, id, luck, lureSpeed);
        setOwner(owner);
        float xr = owner.pitch(), yr = owner.yaw();
        float f2 = Mth.cos(-yr * (float) (Math.PI / 180.0) - (float) Math.PI);
        float f3 = Mth.sin(-yr * (float) (Math.PI / 180.0) - (float) Math.PI);
        float f4 = -Mth.cos(-xr * (float) (Math.PI / 180.0));
        float f5 = Mth.sin(-xr * (float) (Math.PI / 180.0));
        moveTo(owner.x() - f3 * 0.3, owner.eyeY(), owner.z() - f2 * 0.3, yr, xr);
        double vx = -f3, vy = Math.clamp(-(f5 / f4), -5.0F, 5.0F), vz = -f2;
        double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double mx = 0.6 / len + random.triangle(0.5, 0.0103365);
        double my = 0.6 / len + random.triangle(0.5, 0.0103365);
        double mz = 0.6 / len + random.triangle(0.5, 0.0103365);
        vx *= mx;
        vy *= my;
        vz *= mz;
        setDeltaMovement(vx, vy, vz);
        setYRot((float) (Mth.atan2(vx, vz) * (double) (180.0F / (float) Math.PI)));
        setXRot((float) (Mth.atan2(vy, Math.sqrt(vx * vx + vz * vz)) * (double) (180.0F / (float) Math.PI)));
        yRotO = yRot();
        xRotO = xRot();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_HOOKED_ENTITY, SetEntityData.SERIALIZER_INT, 0);
        entityData.define(DATA_BITING, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    private void setBiting(boolean v) { entityData.set(DATA_BITING, v); }

    /**
     * FishingHook.onSyncedDataUpdated: 무는 칸이 바뀌면 biting 을 맞추고, 물면 아래로 잡아당긴다(동기 난수).
     * 걸린 엔티티 칸은 0 일 때만 비운다 — 번호로 엔티티를 바로 찾는 길이 region 안에 없어, 0 이 아닌 값은 setHookedEntity 가 이미 넣은 대상을 쓴다.
     */
    @Override
    protected void onSyncedDataUpdated(int index) {
        if (index == DATA_HOOKED_ENTITY && (Integer) entityData.get(DATA_HOOKED_ENTITY) <= 0) hookedIn = null;
        if (index == DATA_BITING) {
            biting = (Boolean) entityData.get(DATA_BITING);
            if (biting) setDeltaMovement(vx(), -0.4F * nextFloat(syncronizedRandom, 0.6F, 1.0F), vz());
        }
        super.onSyncedDataUpdated(index);
    }

    public boolean isBiting() { return biting; }

    public Object hookedIn() { return hookedIn; }

    public boolean isOpenWaterFishing() { return openWater; }

    // ------------------------------------------------------------------ 소유자

    @Override
    public void setOwner(Targetable o) {
        super.setOwner(o);
        updateOwnerInfo(this);
    }

    public Player getPlayerOwner() { return getOwner() instanceof Player p ? p : null; }

    private void updateOwnerInfo(FishingHook hook) {
        Player p = getPlayerOwner();
        if (p != null) p.fishing = hook;
    }

    @Override
    public void remove(RemovalReason reason, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause cause) {
        updateOwnerInfo(null);
        super.remove(reason, cause);
    }

    @Override
    public int spawnData() {
        Targetable o = getOwner();
        return o == null ? id() : o.id();
    }

    /** 저장하지 않는다(EntityType noSave). */
    @Override public boolean shouldSave() { return false; }

    @Override protected void addAdditionalSaveData(NbtCompound tag) {}

    @Override protected void readAdditionalSaveData(NbtCompound tag) {}

    // ------------------------------------------------------------------ 틱

    @Override
    public void tick() {
        syncronizedRandom.setSeed(uuid().getLeastSignificantBits() ^ level.gameTime());
        super.tick();
        Player owner = getPlayerOwner();
        if (owner == null) {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            return;
        }
        if (shouldStopFishing(owner)) return;
        if (onGround()) {
            life++;
            if (life >= 1200) {
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                return;
            }
        } else {
            life = 0;
        }
        float f = 0.0F;
        Pos pos = blockPosition();
        int fluid = level.getFluidState(pos);
        if (Fluids.isWater(fluid)) f = FluidTicker.height(fluid, level, pos);
        boolean inWater = f > 0.0F;
        if (currentState == FishHookState.FLYING) {
            if (hookedIn != null) {
                setDeltaMovement(0.0, 0.0, 0.0);
                currentState = FishHookState.HOOKED_IN_ENTITY;
                return;
            }
            if (inWater) {
                setDeltaMovement(vx() * 0.3, vy() * 0.2, vz() * 0.3);
                currentState = FishHookState.BOBBING;
                return;
            }
            checkCollision();
        } else {
            if (currentState == FishHookState.HOOKED_IN_ENTITY) {
                if (hookedIn != null) {
                    if (!hookedRemoved()) setPos(hx(), hy() + hHeight() * 0.8, hz());
                    else {
                        setHookedEntity(null);
                        currentState = FishHookState.FLYING;
                    }
                }
                return;
            }
            if (currentState == FishHookState.BOBBING) {
                double d = y() + vy() - pos.y() - f;
                if (Math.abs(d) < 0.01) d += Math.signum(d) * 0.1;
                setDeltaMovement(vx() * 0.9, vy() - d * random.nextFloat() * 0.2, vz() * 0.9);
                if (nibble <= 0 && timeUntilHooked <= 0) openWater = true;
                else openWater = openWater && outOfWaterTime < 10 && calculateOpenWater(pos);
                if (inWater) {
                    outOfWaterTime = Math.max(0, outOfWaterTime - 1);
                    if (biting) setDeltaMovement(vx(), vy() + -0.1 * syncronizedRandom.nextFloat() * syncronizedRandom.nextFloat(), vz());
                    catchingFish(pos);
                } else {
                    outOfWaterTime = Math.min(10, outOfWaterTime + 1);
                }
            }
        }
        if (!Fluids.isWater(fluid)) setDeltaMovement(vx(), vy() - 0.03, vz());
        move(MOVER_SELF, vx(), vy(), vz());
        updateRotation();
        if (currentState == FishHookState.FLYING && (onGround() || horizontalCollision)) setDeltaMovement(0.0, 0.0, 0.0);
        setDeltaMovement(vx() * 0.92, vy() * 0.92, vz() * 0.92);
        setPos(x(), y(), z());   // reapplyPosition
    }

    /** Projectile.updateRotation. */
    private void updateRotation() {
        double h = Math.sqrt(vx() * vx() + vz() * vz());
        setXRot(lerpRotation(xRotO, (float) (Mth.atan2(vy(), h) * (double) (180.0F / (float) Math.PI))));
        setYRot(lerpRotation(yRotO, (float) (Mth.atan2(vx(), vz()) * (double) (180.0F / (float) Math.PI))));
    }

    /** shouldStopFishing: 소유자가 살아 있고 어느 손에든 낚싯대가 있고 32 칸 안이면 계속, 아니면 없앤다. */
    boolean shouldStopFishing(Player p) {
        var inv = p.inventory();
        boolean main = isRod(inv.get(inv.heldWindowSlot())), off = isRod(inv.get(45));
        if (!p.isDisconnected() && p.isAlive() && (main || off) && distanceToSqr(p) <= 1024.0) return false;
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
        return true;
    }

    static boolean isRod(ItemStack s) { return ItemTools.itemName(s).equals("minecraft:fishing_rod"); }

    private double distanceToSqr(Targetable t) {
        double dx = x() - t.x(), dy = y() - t.y(), dz = z() - t.z();
        return dx * dx + dy * dy + dz * dz;
    }

    // ------------------------------------------------------------------ 맞음

    /** checkCollision: getHitResultOnMoveVector — 블록, 맞출 수 있는 엔티티, 살아 있는 아이템 엔티티 중 가장 가까운 것. */
    private void checkCollision() {
        double fx = x(), fy = y(), fz = z(), tx = fx + vx(), ty = fy + vy(), tz = fz + vz();
        Clip.Result r = Clip.clipCollider(level, org.domi.furnace.server.block.CollisionContext.of(this), fx, fy, fz, tx, ty, tz);
        Hit block = null;
        if (!r.miss()) {
            block = new Hit(null, r.pos(), r.face(), r.x(), r.y(), r.z());
            tx = r.x();
            ty = r.y();
            tz = r.z();
        }
        Hit ent = findHitEntity(fx, fy, fz, tx, ty, tz);
        double best = ent == null ? Double.MAX_VALUE : sq(ent.x() - fx, ent.y() - fy, ent.z() - fz);
        AABB box = boundingBox().expandTowards(vx(), vy(), vz()).inflate(1.0);
        for (Entity e : level.getEntitiesOfType(ItemEntity.class, box, Entity::isAlive)) {
            double[] p = e.boundingBox().inflate(0.3F).clip(fx, fy, fz, tx, ty, tz);
            if (p == null) continue;
            double d = sq(p[0] - fx, p[1] - fy, p[2] - fz);
            if (d < best) {
                best = d;
                ent = new Hit(new EntityTarget(e), null, 0, p[0], p[1], p[2]);
            }
        }
        // 다른 투사체와 같은 길: 튕김 판정과 맞음 이벤트를 거친 뒤 onHit
        if (ent != null) preOnHit(ent);
        else if (block != null) preOnHit(block);
    }

    private static double sq(double a, double b, double c) { return a * a + b * b + c * c; }

    @Override
    protected void onHitEntity(Hit hit) { setHookedEntity(hit.target()); }

    /** onHitBlock: 맞은 점까지의 거리만큼으로 속도를 줄인다. */
    @Override
    protected void onHitBlock(Hit hit) {
        super.onHitBlock(hit);   // 바닐라는 먼저 맞은 블록의 onProjectileHit
        double len = Math.sqrt(sq(vx(), vy(), vz()));
        double dist = Math.sqrt(sq(hit.x() - x(), hit.y() - y(), hit.z() - z()));
        if (len < 1.0E-4) setDeltaMovement(0.0, 0.0, 0.0);
        else setDeltaMovement(vx() / len * dist, vy() / len * dist, vz() / len * dist);
    }

    /** 호환 필드 리다이렉트 {@code hookedIn} 쓰기: 바닐라 필드 대입처럼 값만(동기화 값은 Paper 몸통이 이어서 쓴다). */
    public void setHookedInField(Object e) { hookedIn = e; }

    private void setHookedEntity(Object e) {
        hookedIn = EntityTarget.unwrap(e);
        entityData.set(DATA_HOOKED_ENTITY, e == null ? 0 : hId() + 1);
    }

    private int hId() { return hookedIn instanceof Entity e ? e.id() : ((Targetable) hookedIn).id(); }

    private double hx() { return hookedIn instanceof Entity e ? e.x() : ((Targetable) hookedIn).x(); }

    private double hy() { return hookedIn instanceof Entity e ? e.y() : ((Targetable) hookedIn).y(); }

    private double hz() { return hookedIn instanceof Entity e ? e.z() : ((Targetable) hookedIn).z(); }

    private float hHeight() { return hookedIn instanceof Entity e ? e.bbHeight() : ((Targetable) hookedIn).bbHeight(); }

    private boolean hookedRemoved() {
        if (hookedIn instanceof Entity e) return e.isRemoved() || e.level() != level;
        return hookedIn instanceof Player p && p.isDisconnected();
    }

    // ------------------------------------------------------------------ 플러그인 PlayerFishEvent

    /** 취소면 -1, 아니면 expToDrop. 소유 플레이어가 없으면 이벤트를 부르지 않는다. */
    private int fishEvent(int state, Entity caughtEntity, Player caughtPlayer, int exp) {
        Player p = getPlayerOwner();
        return p == null ? exp : level.gameEvents().playerFish(p, this, caughtEntity, caughtPlayer, state, exp, -1);   // Paper 1.20.1: 던질 때(FISHING)만 손을 싣는다
    }

    // ------------------------------------------------------------------ 입질(catchingFish)

    /** catchingFish: 비 +1(25%), 하늘 막힘 −1(50%) 속도로 타이머를 줄인다. 난수 호출 순서는 바닐라와 같다. */
    void catchingFish(Pos pos) {
        int i = 1;
        Pos above = pos.above();
        if (rainInfluenced && random.nextFloat() < 0.25F && level.isRainingAt(above)) i++;
        if (skyInfluenced && random.nextFloat() < 0.5F && !level.canSeeSky(above)) i--;
        if (nibble > 0) {
            nibble--;
            if (nibble <= 0) {
                timeUntilLured = 0;
                timeUntilHooked = 0;
                setBiting(false);
                fishEvent(org.domi.furnace.server.plugin.GameEvents.FISH_FAILED_ATTEMPT, null, null, 0);   // 플러그인 PlayerFishEvent(FAILED_ATTEMPT)
            }
        } else if (timeUntilHooked > 0) {
            timeUntilHooked -= i;
            if (timeUntilHooked > 0) {
                fishAngle = fishAngle + (float) random.triangle(0.0, 9.188);
                float a = fishAngle * (float) (Math.PI / 180.0);
                float s = Mth.sin(a), c = Mth.cos(a);
                double px = x() + s * timeUntilHooked * 0.1F;
                double py = Entity.floor(y()) + 1.0F;
                double pz = z() + c * timeUntilHooked * 0.1F;
                int st = level.getBlockState(new Pos(Entity.floor(px), Entity.floor(py - 1.0), Entity.floor(pz)));
                if (B.is(st, WATER)) {
                    if (random.nextFloat() < 0.15F) particle("bubble", px, py - 0.1F, pz, 1, s, 0.1, c, 0.0);
                    float s2 = s * 0.04F, c2 = c * 0.04F;
                    particle("fishing", px, py, pz, 0, c2, 0.01, -s2, 1.0);
                    particle("fishing", px, py, pz, 0, -c2, 0.01, s2, 1.0);
                }
            } else {
                if (fishEvent(org.domi.furnace.server.plugin.GameEvents.FISH_BITE, null, null, 0) < 0) return;   // 플러그인 PlayerFishEvent(BITE) 취소
                playSound("entity.fishing_bobber.splash", 0.25F, 1.0F + (random.nextFloat() - random.nextFloat()) * 0.4F);
                int count = (int) (1.0F + bbWidth() * 20.0F);
                particle("bubble", x(), y() + 0.5, z(), count, bbWidth(), 0.0, bbWidth(), 0.2F);
                particle("fishing", x(), y() + 0.5, z(), count, bbWidth(), 0.0, bbWidth(), 0.2F);
                nibble = nextInt(random, 20, 40);
                setBiting(true);
            }
        } else if (timeUntilLured > 0) {
            timeUntilLured -= i;
            float chance = 0.15F;
            if (timeUntilLured < 20) chance += (20 - timeUntilLured) * 0.05F;
            else if (timeUntilLured < 40) chance += (40 - timeUntilLured) * 0.02F;
            else if (timeUntilLured < 60) chance += (60 - timeUntilLured) * 0.01F;
            if (random.nextFloat() < chance) {
                float a = nextFloat(random, 0.0F, 360.0F) * (float) (Math.PI / 180.0);
                float r = nextFloat(random, 25.0F, 60.0F);
                double px = x() + Mth.sin(a) * r * 0.1;
                double py = Entity.floor(y()) + 1.0F;
                double pz = z() + Mth.cos(a) * r * 0.1;
                int st = level.getBlockState(new Pos(Entity.floor(px), Entity.floor(py - 1.0), Entity.floor(pz)));
                if (B.is(st, WATER)) particle("splash", px, py, pz, 2 + random.nextInt(2), 0.1F, 0.0, 0.1F, 0.0);
            }
            if (timeUntilLured <= 0) {
                fishAngle = nextFloat(random, minLureAngle, maxLureAngle);
                timeUntilHooked = nextInt(random, minLureTime, maxLureTime);
            }
        } else {
            resetTimeUntilLured();
        }
    }

    private void particle(String name, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple(name), x, y, z, count, dx, dy, dz, speed);
    }

    /** Paper resetTimeUntilLured: 기다림 범위에서 뽑고, 미끼 속도(applyLure)만큼 줄인다(속도가 최대 기다림 이상이면 1 만 줄인다). */
    public void resetTimeUntilLured() {
        timeUntilLured = nextInt(random, minWaitTime, maxWaitTime);
        timeUntilLured -= applyLure ? (lureSpeed * 20 * 5 >= maxWaitTime ? timeUntilLured - 1 : lureSpeed * 20 * 5) : 0;
    }

    // ------------------------------------------------------------------ 플러그인 접근(Paper CraftFishHook)

    public int minWaitTime() { return minWaitTime; }
    public int maxWaitTime() { return maxWaitTime; }
    public int minLureTime() { return minLureTime; }
    public int maxLureTime() { return maxLureTime; }
    public float minLureAngle() { return minLureAngle; }
    public float maxLureAngle() { return maxLureAngle; }
    public boolean applyLure() { return applyLure; }
    public boolean rainInfluenced() { return rainInfluenced; }
    public boolean skyInfluenced() { return skyInfluenced; }
    public void setMinWaitTime(int v) { minWaitTime = v; }
    public void setMaxWaitTime(int v) { maxWaitTime = v; }
    public void setMinLureTime(int v) { minLureTime = v; }
    public void setMaxLureTime(int v) { maxLureTime = v; }
    public void setMinLureAngle(float v) { minLureAngle = v; }
    public void setMaxLureAngle(float v) { maxLureAngle = v; }
    public void setApplyLure(boolean v) { applyLure = v; }
    public void setRainInfluenced(boolean v) { rainInfluenced = v; }
    public void setSkyInfluenced(boolean v) { skyInfluenced = v; }

    /** 플러그인이 정한 입질 확률, 정하지 않았으면 Paper 의 기본(비 오는 곳 1/300 아니면 0.002). */
    public double biteChance() {
        if (biteChance != -1.0) return biteChance;
        return level.isRainingAt(blockPosition().above()) ? 0.0033333333333333335 : 0.002;
    }

    public void setBiteChance(double v) { biteChance = v; }

    public int waitTime() { return timeUntilLured; }
    public void setWaitTime(int v) { timeUntilLured = v; }
    public int timeUntilHooked() { return timeUntilHooked; }

    /** Paper CraftFishHook#setTimeUntilBite: 아직 끌리는 중이 아니면 끌림을 끝내고 물고기 각도를 뽑는다. */
    public void setTimeUntilBite(int ticks) {
        boolean lured = timeUntilHooked > 0 && timeUntilLured <= 0;
        if (!lured) {
            fishAngle = nextFloat(random, minLureAngle, maxLureAngle);
            timeUntilLured = 0;
        }
        timeUntilHooked = ticks;
    }

    public void resetFishingState() {
        resetTimeUntilLured();
        timeUntilHooked = 0;
    }

    /** Paper getState 의 순서(UNHOOKED, HOOKED_ENTITY, BOBBING). */
    public int hookStateOrdinal() { return currentState.ordinal(); }

    public boolean isInOpenWater() { return outOfWaterTime < 10 && calculateOpenWater(blockPosition()); }

    /** 걸린 엔티티(엔티티 또는 플레이어), 없으면 null. */
    public Object hookedEntity() { return hookedIn; }

    public void setHookedEntityObject(Object e) { setHookedEntity(e); }

    /** Paper pullHookedEntity: 걸린 것이 없으면 거짓, 있으면 소유자 쪽으로 당긴다. */
    public boolean pullHookedEntity() {
        if (hookedIn == null) return false;
        pullEntity(hookedIn);
        return true;
    }

    /** Mth.nextInt(random, min, max). */
    static int nextInt(org.domi.furnace.server.block.RandomSource r, int min, int max) { return min >= max ? min : r.nextInt(max - min + 1) + min; }

    /** Mth.nextFloat(random, min, max). */
    static float nextFloat(org.domi.furnace.server.block.RandomSource r, float min, float max) { return min >= max ? min : r.nextFloat() * (max - min) + min; }

    // ------------------------------------------------------------------ 열린 물(calculateOpenWater)

    /** calculateOpenWater: 아래 1칸부터 위 2칸까지 5×5 층이 물속 → 물 위 순으로만 이어져야 한다. */
    boolean calculateOpenWater(Pos pos) {
        OpenWaterType prev = OpenWaterType.INVALID;
        for (int dy = -1; dy <= 2; dy++) {
            OpenWaterType t = openWaterTypeForArea(pos.x() - 2, pos.y() + dy, pos.z() - 2, pos.x() + 2, pos.z() + 2);
            switch (t) {
                case ABOVE_WATER -> { if (prev == OpenWaterType.INVALID) return false; }
                case INSIDE_WATER -> { if (prev == OpenWaterType.ABOVE_WATER) return false; }
                case INVALID -> { return false; }
            }
            prev = t;
        }
        return true;
    }

    private OpenWaterType openWaterTypeForArea(int x0, int y, int z0, int x1, int z1) {
        OpenWaterType acc = null;
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                OpenWaterType t = openWaterTypeForBlock(new Pos(x, y, z));
                acc = acc == null ? t : acc == t ? acc : OpenWaterType.INVALID;
            }
        }
        return acc == null ? OpenWaterType.INVALID : acc;
    }

    private OpenWaterType openWaterTypeForBlock(Pos pos) {
        int state = level.getBlockState(pos);
        if (!B.isAir(state) && !B.is(state, LILY_PAD)) {
            int fluid = level.getFluidState(pos);
            return Fluids.isWater(fluid) && Fluids.isSource(fluid) && BlockBehaviors.of(state).getCollisionShape(state, level, pos, org.domi.furnace.server.block.CollisionContext.EMPTY).isEmpty()
                    ? OpenWaterType.INSIDE_WATER : OpenWaterType.INVALID;
        }
        return OpenWaterType.ABOVE_WATER;
    }

    // ------------------------------------------------------------------ 거두기(retrieve)

    /** 전리품 조건이 보는 낚시찌(type_specific.in_open_water). */
    public org.domi.furnace.server.loot.LootEntity lootEntity() {
        double[] at = {x(), y(), z()};
        boolean ow = openWater;
        return new org.domi.furnace.server.loot.LootEntity() {
            public String type() { return "minecraft:fishing_bobber"; }
            public double[] position() { return at; }
            public Object typeSpecific(String key) { return key.equals("in_open_water") ? ow : null; }
        };
    }

    /**
     * retrieve(rod): 걸린 엔티티는 끌어당기고(3/5), 입질 중이면 낚시 전리품 표를 평가해 아이템을 플레이어 쪽으로 던지고 경험치(1~6)를 준다(1).
     * 땅에 있으면 2. 낚시찌는 없앤다. 반환값은 낚싯대 내구도 소모량.
     */
    public int retrieve(ItemStack rod) {
        Player p = getPlayerOwner();
        if (p == null || shouldStopFishing(p)) return 0;
        int i = 0;
        if (hookedIn != null) {
            if (fishEvent(org.domi.furnace.server.plugin.GameEvents.FISH_CAUGHT_ENTITY, hookedIn instanceof Entity he ? he : null,
                    hookedIn instanceof Player hp ? hp : null, 0) < 0) return 0;   // 플러그인 PlayerFishEvent(CAUGHT_ENTITY) 취소
            pullEntity(hookedIn);
            fishingTrigger(p, rod, List.of());
            broadcastEntityEvent((byte) 31);
            i = hookedIn instanceof ItemEntity ? 3 : 5;
        } else if (nibble > 0) {
            // 행운 = 낚싯대 바다의 행운 + 플레이어 행운 속성(player.getLuck(): 행운 효과·속성 수정자)
            List<ItemStack> list = level.fishingLoot(lootEntity(), x(), y(), z(), rod, luck + (float) PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.LUCK));
            fishingTrigger(p, rod, list);
            for (ItemStack s : list) {
                var ie = new ItemEntity(level, level.nextEntityId(), x(), y(), z(), s);
                int exp = fishEvent(org.domi.furnace.server.plugin.GameEvents.FISH_CAUGHT_FISH, ie, null, random.nextInt(6) + 1);   // 플러그인 PlayerFishEvent(CAUGHT_FISH)
                if (exp < 0) return 0;
                double dx = p.x() - x(), dy = p.y() - y(), dz = p.z() - z();
                ie.setDeltaMovement(dx * 0.1, dy * 0.1 + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08, dz * 0.1);   // Paper: 이벤트 뒤에 정한다
                level.addFreshEntity(ie);
                if (exp > 0) level.addFreshEntity(new ExperienceOrb(level, level.nextEntityId(), p.x(), p.y() + 0.5, p.z() + 0.5, exp, ExperienceOrb.FISHING, p.uuid(), uuid()));
                if (ItemContext.isInTag("minecraft:item", "minecraft:fishes", s.itemId())) p.awardStat("minecraft:fish_caught", 1);
            }
            i = 1;
        }
        if (onGround()) {
            if (fishEvent(org.domi.furnace.server.plugin.GameEvents.FISH_IN_GROUND, null, null, 0) < 0) return 0;   // 플러그인 PlayerFishEvent(IN_GROUND) 취소
            i = 2;
        }
        if (i == 0 && fishEvent(org.domi.furnace.server.plugin.GameEvents.FISH_REEL_IN, null, null, 0) < 0) return 0;   // 플러그인 PlayerFishEvent(REEL_IN) 취소
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
        return i;
    }

    /** FISHING_ROD_HOOKED.trigger(player, rod, hook, loot): 문맥 엔티티는 걸린 엔티티(없으면 낚시찌 자신). */
    private void fishingTrigger(Player p, ItemStack rod, List<ItemStack> loot) {
        Object h = hookedIn;
        var ent = h instanceof Rider r ? KillCredit.lootOf(r) : KillCredit.snapshot(lootEntity());
        var hookedItem = h instanceof ItemEntity ie ? org.domi.furnace.server.ServerCore.lootStackOf(ie.getItem()) : null;
        var rodSnap = org.domi.furnace.server.ServerCore.lootStackOf(rod);
        var lootSnap = new java.util.ArrayList<org.domi.furnace.server.loot.LootStack>();
        for (ItemStack s : loot) lootSnap.add(org.domi.furnace.server.ServerCore.lootStackOf(s));
        p.triggerAdvancement(a -> a.triggerFishing(rodSnap, ent, hookedItem, lootSnap));
    }

    /** pullEntity: 소유자 쪽으로 차이 × 0.1 만큼 속도를 더한다. */
    private void pullEntity(Object e) {
        Targetable o = getOwner();
        if (o == null) return;
        double dx = (o.x() - x()) * 0.1, dy = (o.y() - y()) * 0.1, dz = (o.z() - z()) * 0.1;
        if (e instanceof Entity en) en.addDeltaMovement(dx, dy, dz);
        else if (e instanceof Targetable t) t.addDeltaMovement(dx, dy, dz);
    }
}
