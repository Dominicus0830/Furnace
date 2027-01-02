// 바닐라 AbstractMinecart(+ VehicleEntity 의 피해 부분). 레일 위 움직임은 MinecartBehavior 가 한다. 서버가 전부 움직인다(플레이어가 타도 조종 승객이 없어 move_vehicle 을 받지 않는다).
// 바닐라처럼 Entity.baseTick 을 부르지 않는다(불 피해·탑승 기다림 감소가 없다).
package org.domi.furnace.server.entity;

import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.Shape;
import org.domi.furnace.server.block.types.BaseRailBlock;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.vehicle.AbstractMinecart")
public abstract class AbstractMinecart extends Entity implements ProjectileSolid {

    /** VehicleEntity: 8 맞은 시간, 9 맞은 방향, 10 피해. AbstractMinecart: 11 표시 블록(상태 번호), 12 표시 높이, 13 사용자 표시 블록 여부. */
    public static final int DATA_ID_HURT = EntityDataIds.VehicleEntity_DATA_ID_HURT, DATA_ID_HURTDIR = EntityDataIds.VehicleEntity_DATA_ID_HURTDIR, DATA_ID_DAMAGE = EntityDataIds.VehicleEntity_DATA_ID_DAMAGE, DATA_ID_DISPLAY_BLOCK = EntityDataIds.AbstractMinecart_DATA_ID_DISPLAY_BLOCK, DATA_ID_DISPLAY_OFFSET = EntityDataIds.AbstractMinecart_DATA_ID_DISPLAY_OFFSET,
            DATA_ID_CUSTOM_DISPLAY = EntityDataIds.AbstractMinecart_DATA_ID_CUSTOM_DISPLAY;

    /** AbstractMinecart.Type: 순번 그대로. */
    public enum Type { RIDEABLE, CHEST, FURNACE, TNT, SPAWNER, HOPPER, COMMAND_BLOCK }

    static final Prop SHAPE = B.prop("shape"), POWERED = B.prop("powered");
    static final int POWERED_RAIL = B.id("powered_rail"), ACTIVATOR_RAIL = B.id("activator_rail");

    /** EXITS: 레일 모양별 두 출구(Vec3i). 바닐라 표 그대로. */
    static int[][] exits(String shape) {
        return switch (shape) {
            case "north_south" -> new int[][] {{0, 0, -1}, {0, 0, 1}};
            case "east_west" -> new int[][] {{-1, 0, 0}, {1, 0, 0}};
            case "ascending_east" -> new int[][] {{-1, -1, 0}, {1, 0, 0}};
            case "ascending_west" -> new int[][] {{-1, 0, 0}, {1, -1, 0}};
            case "ascending_north" -> new int[][] {{0, 0, -1}, {0, -1, 1}};
            case "ascending_south" -> new int[][] {{0, -1, -1}, {0, 0, 1}};
            case "south_east" -> new int[][] {{0, 0, 1}, {1, 0, 0}};
            case "south_west" -> new int[][] {{0, 0, 1}, {-1, 0, 0}};
            case "north_west" -> new int[][] {{0, 0, -1}, {-1, 0, 0}};
            case "north_east" -> new int[][] {{0, 0, -1}, {1, 0, 0}};
            default -> throw new IllegalArgumentException(shape);
        };
    }

    private boolean flipped;
    private boolean onRails;
    private final MinecartBehavior behavior;

    protected AbstractMinecart(EntityType type, ChunkLevel level, int id) {
        super(type, level, id);
        behavior = useExperimentalMovement() ? new NewMinecartBehavior(this) : new OldMinecartBehavior(this);
        // blocksBuilding = true
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_ID_HURT, SetEntityData.SERIALIZER_INT, 0);
        entityData.define(DATA_ID_HURTDIR, SetEntityData.SERIALIZER_INT, 1);
        entityData.define(DATA_ID_DAMAGE, SetEntityData.SERIALIZER_FLOAT, 0.0F);
        entityData.define(DATA_ID_DISPLAY_BLOCK, SetEntityData.SERIALIZER_INT, 0);   // Block.getId(AIR)
        entityData.define(DATA_ID_DISPLAY_OFFSET, SetEntityData.SERIALIZER_INT, 6);
        entityData.define(DATA_ID_CUSTOM_DISPLAY, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    /** createMinecart(level, x, y, z, type, stack, player): 종류별 수레를 그 자리에(xo 까지) 만든다. TODO(아이템 컴포넌트): 이름·엔티티 데이터. */
    public static AbstractMinecart create(ChunkLevel level, double x, double y, double z, Type type) {
        AbstractMinecart m = switch (type) {
            case CHEST -> new MinecartChest(level, level.nextEntityId());
            case FURNACE -> new MinecartFurnace(level, level.nextEntityId());
            case TNT -> new MinecartTNT(level, level.nextEntityId());
            case SPAWNER -> new MinecartSpawner(level, level.nextEntityId());
            case HOPPER -> new MinecartHopper(level, level.nextEntityId());
            case COMMAND_BLOCK -> new MinecartCommandBlock(level, level.nextEntityId());
            default -> new Minecart(level, level.nextEntityId());
        };
        m.setInitialPos(x, y, z);
        return m;
    }

    /** setInitialPos: 자리와 지난 자리를 함께 둔다. */
    public void setInitialPos(double x, double y, double z) {
        setPos(x, y, z);
        xo = x;
        yo = y;
        zo = z;
    }

    public MinecartBehavior getBehavior() { return behavior; }

    /** useExperimentalMovement: 새 광산 수레 움직임(minecart_improvements 실험)을 켰는가. */
    static boolean useExperimentalMovement() { return org.domi.furnace.server.data.FeatureFlags.isEnabled("minecraft:minecart_improvements"); }

    /** AbstractMinecart.createMinecart(…, stack, player): 만들고 위치를 둔 뒤 아이템의 이름·entity_data 를 입힌다. player 가 null 이면 발사기. */
    public static AbstractMinecart create(ChunkLevel level, double x, double y, double z, Type type, ItemStack stack,
            org.domi.furnace.server.block.BlockActor player) {
        AbstractMinecart m = create(level, x, y, z, type);
        EntityStackConfig.apply(level, stack, player, m);
        return m;
    }

    public abstract Type getMinecartType();

    public final boolean isRideable() { return getMinecartType() == Type.RIDEABLE; }

    public final boolean isFurnace() { return getMinecartType() == Type.FURNACE; }

    // ------------------------------------------------------------------ 데이터

    public int getHurtTime() { return (Integer) entityData.get(DATA_ID_HURT); }

    public void setHurtTime(int v) { entityData.set(DATA_ID_HURT, v); }

    public int getHurtDir() { return (Integer) entityData.get(DATA_ID_HURTDIR); }

    public void setHurtDir(int v) { entityData.set(DATA_ID_HURTDIR, v); }

    public float getDamage() { return (Float) entityData.get(DATA_ID_DAMAGE); }

    public void setDamage(float v) { entityData.set(DATA_ID_DAMAGE, v); }

    public boolean hasCustomDisplay() { return (Boolean) entityData.get(DATA_ID_CUSTOM_DISPLAY); }

    public void setCustomDisplay(boolean v) { entityData.set(DATA_ID_CUSTOM_DISPLAY, v); }

    /** getDisplayBlockState: 사용자 지정이 없으면 종류의 기본 블록. */
    public int getDisplayBlockState() { return !hasCustomDisplay() ? getDefaultDisplayBlockState() : (Integer) entityData.get(DATA_ID_DISPLAY_BLOCK); }

    public int getDefaultDisplayBlockState() { return B.defaultState("air"); }

    public int getDisplayOffset() { return !hasCustomDisplay() ? getDefaultDisplayOffset() : (Integer) entityData.get(DATA_ID_DISPLAY_OFFSET); }

    public int getDefaultDisplayOffset() { return 6; }

    public void setDisplayBlockState(int state) {
        entityData.set(DATA_ID_DISPLAY_BLOCK, state);
        setCustomDisplay(true);
    }

    public void setDisplayOffset(int v) {
        entityData.set(DATA_ID_DISPLAY_OFFSET, v);
        setCustomDisplay(true);
    }

    public boolean isOnRails() { return onRails; }

    public void setOnRails(boolean v) { onRails = v; }

    public boolean isFlipped() { return flipped; }

    public void setFlipped(boolean v) { flipped = v; }

    public boolean isFirstTick() { return firstTick; }

    /**
     * 바닐라 MinecartCollisionContext(1.21.3): 새 움직임의 수레가 레일 위에 있으면 레일 아래 칸, 비탈이면 오르는 쪽 옆 칸의 충돌을 없는 것으로 본다.
     * 그런 칸이 없으면 null.
     */
    public Pos[] ignoredCollisionBlocks() {
        if (!useExperimentalMovement()) return null;
        Pos pos = getCurrentBlockPosOrRailBelow();
        int state = level.getBlockState(pos);
        if (!org.domi.furnace.server.block.types.BaseRailBlock.isRail(state)) return null;
        Pos side = switch (SHAPE.valueName(state)) {
            case "ascending_east" -> pos.east();
            case "ascending_west" -> pos.west();
            case "ascending_north" -> pos.north();
            case "ascending_south" -> pos.south();
            default -> null;
        };
        return side == null ? new Pos[] {pos.below()} : new Pos[] {pos.below(), side};
    }

    /** getCurrentBlockPosOrRailBelow: 서 있는 칸, 바로 아래가 레일이면 그 칸. */
    public Pos getCurrentBlockPosOrRailBelow() {
        int i = floor(x()), j = floor(y()), k = floor(z());
        if (useExperimentalMovement()) {
            int below = floor(y() - 0.1 - 1.0E-5F);
            if (B.isTag(level.getBlockState(new Pos(i, below, k)), "minecraft:rails")) j = below;
        } else if (B.isTag(level.getBlockState(new Pos(i, j - 1, k)), "minecraft:rails")) {
            j--;
        }
        return new Pos(i, j, k);
    }

    // ------------------------------------------------------------------ 성질

    @Override public boolean isPushable() { return true; }

    @Override public boolean isPickable() { return !isRemoved(); }

    /** canCollideWith = Boat.canVehicleCollide. */
    @Override public boolean canCollideWith(Entity e) { return (e.canBeCollidedWith() || e.isPushable()) && !isPassengerOfSameVehicle(e) && collides(e); }

    @Override public boolean canCollideWithPlayer(Player p) { return p.isPushableByEntities() && !isPassengerOfSameVehicle(p) && collides(p); }

    /** VehicleEntityCollisionEvent. */
    boolean collides(Rider other) { return level.gameEvents().vehicleEntityCollision(this, other); }

    @Override public boolean collidesOnlyWithHardColliders() { return false; }

    @Override protected double defaultGravity() { return isInWater() ? 0.005 : 0.04; }

    protected double getMaxSpeed() { return behavior.getMaxSpeed(); }

    /** getKnownMovement: 조종하는 플레이어의 움직임(없으면 제 속도)을 움직임 방식의 한도로 묶는다. */
    @Override
    public Vec3 getKnownMovement() { return behavior.getKnownMovement(super.getKnownMovement()); }

    /** Paper 필드: 최고 속도(기본 0.4 = 바닐라 8 블록/초)·빈 수레 감속·탈선 속도 배율(기본 0.5)·비행 속도 배율(기본 0.95). */
    public double maxSpeed = 0.4;
    /** 플러그인이 최고 속도를 정했는가(새 움직임은 정하지 않으면 게임 규칙 minecartMaxSpeed). */
    public boolean maxSpeedSet;
    public boolean slowWhenEmpty = true;
    /** Paper Frictional.frictionState(0 NOT_SET, 1 FALSE, 2 TRUE) — 저장 키 Paper.FrictionState. */
    public int frictionState;
    public double derailedX = 0.5, derailedY = 0.5, derailedZ = 0.5;
    public double flyingX = 0.95, flyingY = 0.95, flyingZ = 0.95;

    /** getBlockSpeedFactor: 레일 위면 1. */
    @Override
    protected float getBlockSpeedFactor() {
        return B.isTag(level.getBlockState(blockPosition()), "minecraft:rails") ? 1.0F : super.getBlockSpeedFactor();
    }

    /** getDropItem: 부서질 때 떨어뜨릴 아이템 이름. */
    protected abstract String dropItem();

    public int getMotionDirection() { return behavior.getMotionDirection(); }

    // ------------------------------------------------------------------ 피해(VehicleEntity.hurt)

    @Override protected boolean hurtBody(Damage source, float amount) { return hurtBy(source, amount, null); }

    @Override
    protected boolean hurtByBody(Damage source, float amount, Targetable attacker) {
        if (isRemoved()) return true;
        if (isInvulnerableTo(source)) return false;
        amount = level.gameEvents().vehicleDamage(this, attacker, amount);   // Paper VehicleDamageEvent: 취소(NaN)면 피해 없음
        if (Float.isNaN(amount)) return false;
        setHurtDir(-getHurtDir());
        setHurtTime(10);
        markHurt();
        setDamage(getDamage() + amount * 10.0F);
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DAMAGE, attacker);   // VehicleEntity.hurt: source.getEntity()
        boolean creative = attacker instanceof Player p && p.vitals().instabuild();
        if ((creative || !(getDamage() > 40.0F)) && !shouldSourceDestroy(source)) {
            if (creative) {
                if (!level.gameEvents().vehicleDestroy(this, attacker)) { setDamage(40.0F); return true; }   // Paper VehicleDestroyEvent
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DEATH);
            }
        } else {
            if (!level.gameEvents().vehicleDestroy(this, attacker)) { setDamage(40.0F); return true; }
            destroy(source, attacker);
        }
        return true;
    }

    /** shouldSourceDestroy: 기본 아니오(TNT 수레는 불·폭발). */
    protected boolean shouldSourceDestroy(Damage source) { return false; }

    /** destroy(source) = destroy(getDropItem()). attacker 는 부순 쪽(없으면 null). */
    protected void destroy(Damage source, Targetable attacker) { destroyAsItem(dropItem()); }

    /** destroy(item): 지우고 엔티티 드롭 규칙이면 그 아이템(이름이 있으면 아이템도 그 이름). */
    protected final void destroyAsItem(String item) {
        kill();
        if (level.gameRule("doEntityDrops")) spawnAtLocation(namedItem(item));
    }

    @Override public boolean ignoreExplosion(org.domi.furnace.server.block.Explosion explosion) { return VehicleRules.ignoreExplosion(level, explosion); }

    @Override public int getDimensionChangingDelay() { return VehicleRules.DIMENSION_CHANGING_DELAY; }

    /** Entity.spawnAtLocation(stack): 발 위치에 아이템 엔티티(줍기 지연 10). */
    protected void spawnAtLocation(ItemStack stack) {
        if (stack.isEmpty()) return;
        var ie = new ItemEntity(level, level.nextEntityId(), x(), y(), z(), stack);
        ie.setDefaultPickUpDelay();
        dropItemEntity(ie);
    }

    /** animateHurt 의 서버 쪽 몫은 없다(클라이언트 전용). */

    // ------------------------------------------------------------------ 틱

    /** AbstractMinecart.move: 움직일 때마다(한 틱에 여러 번) 바로 블록 효과를 받는다. */
    @Override
    protected void moveBody(int mover, double dx, double dy, double dz) {
        if (useExperimentalMovement()) {
            double tx = x() + dx, ty = y() + dy, tz = z() + dz;
            super.moveBody(mover, dx, dy, dz);
            if (behavior.pushAndPickupEntities()) super.moveBody(mover, tx - x(), ty - y(), tz - z());
            if (mover == MOVER_PISTON) onRails = false;
            return;
        }
        super.moveBody(mover, dx, dy, dz);
        applyEffectsFromBlocks();
    }

    /** 수레는 지나온 길이 아니라 지금 자리의 칸만 본다(새 움직임은 길을 본다). */
    @Override
    public void applyEffectsFromBlocks() {
        if (useExperimentalMovement()) super.applyEffectsFromBlocks();
        else applyEffectsFromBlocks(x(), y(), z(), x(), y(), z());
    }

    @Override
    public void tick() {
        double fx = x(), fy = y(), fz = z();   // Paper VehicleMoveEvent: 틱 시작 위치·방향
        float fyaw = yRot(), fpitch = xRot();
        if (getHurtTime() > 0) setHurtTime(getHurtTime() - 1);
        if (getDamage() > 0.0F) setDamage(getDamage() - 1.0F);
        checkBelowWorld();
        handlePortalEntry();
        behavior.tick();
        var events = level.gameEvents();
        if (events.vehicleTracked()) {   // Paper: 움직이고 밀고 태운 뒤 VehicleUpdateEvent, 위치·방향이 달라졌으면 VehicleMoveEvent
            events.vehicleUpdate(this);
            if (Double.doubleToLongBits(fx) != Double.doubleToLongBits(x()) || Double.doubleToLongBits(fy) != Double.doubleToLongBits(y())
                    || Double.doubleToLongBits(fz) != Double.doubleToLongBits(z()) || Float.floatToIntBits(fyaw) != Float.floatToIntBits(yRot())
                    || Float.floatToIntBits(fpitch) != Float.floatToIntBits(xRot())) events.vehicleMove(this, fx, fy, fz, fyaw, fpitch);
        }
        updateInWaterStateAndDoFluidPushing();
        if (isInLava()) {
            lavaHurt();
            fallDistance *= 0.5F;
        }
        firstTick = false;
    }

    /** activateMinecart(x, y, z, powered): 활성화 레일 위(종류별). */
    public void activateMinecart(int x, int y, int z, boolean powered) {}

    /** comeOffTrack: 최고 속도로 묶고, 땅이면 절반, 움직인 뒤 공중이면 0.95. */
    protected void comeOffTrack() {
        double d = getMaxSpeed();
        setDeltaMovement(Math.clamp(vx(), -d, d), vy(), Math.clamp(vz(), -d, d));
        if (onGround()) setDeltaMovement(vx() * derailedX, vy() * derailedY, vz() * derailedZ);
        move(MOVER_SELF, vx(), vy(), vz());
        if (!onGround()) setDeltaMovement(vx() * flyingX, vy() * flyingY, vz() * flyingZ);
    }

    /** getRedstoneDirection: 켜진 전동 레일 옆의 단단한 블록이 미는 방향(없으면 0). */
    public Vec3 getRedstoneDirection(Pos pos) {
        int state = level.getBlockState(pos);
        if (!B.is(state, POWERED_RAIL) || !POWERED.is(state)) return Vec3.ZERO;
        switch (SHAPE.valueName(state)) {
            case "east_west" -> {
                if (isRedstoneConductor(pos.west())) return new Vec3(1.0, 0.0, 0.0);
                if (isRedstoneConductor(pos.east())) return new Vec3(-1.0, 0.0, 0.0);
            }
            case "north_south" -> {
                if (isRedstoneConductor(pos.north())) return new Vec3(0.0, 0.0, 1.0);
                if (isRedstoneConductor(pos.south())) return new Vec3(0.0, 0.0, -1.0);
            }
            default -> {}
        }
        return Vec3.ZERO;
    }

    protected double makeStepAlongTrack(Pos pos, String shape, double remaining) { return behavior.stepAlongTrack(pos, shape, remaining); }

    boolean isRedstoneConductor(Pos p) {
        int s = level.getBlockState(p);
        return B.behavior(s).isRedstoneConductor(s, level, p);
    }

    /** applyNaturalSlowdown(velocity): 움직임 방식의 감속을 곱하고(세로는 0) 물속이면 0.95 배 더. */
    protected Vec3 applyNaturalSlowdown(Vec3 v) {
        double d = behavior.getSlowdownFactor();
        Vec3 out = v.multiply(d, 0.0, d);
        return isInWater() ? out.scale(0.95F) : out;
    }

    // ------------------------------------------------------------------ 밀기

    /** push(entity): 수레끼리는 진행 방향과 거의 나란할 때만(화로 수레가 끄는 쪽), 나머지는 나는 반대로·상대는 1/4. */
    @Override
    public void push(Entity en) {
        if (en.noPhysics || noPhysics) return;
        if (!level.game().bool(org.domi.furnace.server.config.game.GameKeys.VEHICLE_COLLISIONS)
                && level.game().bool(org.domi.furnace.server.config.game.GameKeys.ONLY_PLAYERS_COLLIDE)) return;   // Paper 처럼 둘 다일 때만
        if (hasPassenger(en) || !collides(en)) return;
        double dx = en.x() - x(), dz = en.z() - z();
        double dd = dx * dx + dz * dz;
        if (!(dd >= 1.0E-4F)) return;
        dd = Math.sqrt(dd);
        dx /= dd;
        dz /= dd;
        double f = 1.0 / dd;
        if (f > 1.0) f = 1.0;
        dx *= f;
        dz *= f;
        dx *= 0.1F;
        dz *= 0.1F;
        dx *= 0.5;
        dz *= 0.5;
        if (en instanceof AbstractMinecart other) {
            boolean experimental = useExperimentalMovement();
            Vec3 way = (experimental ? new Vec3(vx(), 0.0, vz()) : new Vec3(en.x() - x(), 0.0, en.z() - z())).normalize();
            Vec3 facing = new Vec3(Mth.cos(yRot() * (float) (Math.PI / 180.0)), 0.0, Mth.sin(yRot() * (float) (Math.PI / 180.0))).normalize();
            if (!experimental && Math.abs(way.dot(facing)) < 0.8F) return;
            double ax = vx(), ay = vy(), az = vz();
            double bx = en.vx(), by = en.vy(), bz = en.vz();
            if (other.isFurnace() && !isFurnace()) {
                setDeltaMovement(ax * 0.2, ay, az * 0.2);
                push(bx - dx, 0.0, bz - dz);
                en.setDeltaMovement(bx * 0.95, by, bz * 0.95);
            } else if (!other.isFurnace() && isFurnace()) {
                en.setDeltaMovement(bx * 0.2, by, bz * 0.2);
                en.push(ax + dx, 0.0, az + dz);
                setDeltaMovement(ax * 0.95, ay, az * 0.95);
            } else {
                double mx = (bx + ax) / 2.0, mz = (bz + az) / 2.0;
                setDeltaMovement(ax * 0.2, ay, az * 0.2);
                push(mx - dx, 0.0, mz - dz);
                en.setDeltaMovement(bx * 0.2, by, bz * 0.2);
                en.push(mx + dx, 0.0, mz + dz);
            }
        } else {
            push(-dx, 0.0, -dz);
            en.push(dx / 4.0, 0.0, dz / 4.0);
        }
    }

    /** push(player): 플레이어가 걸어 들어와 미는 쪽(Entity 판 push 와 같은 식, 플레이어 쪽 1/4 은 클라이언트 권위라 버린다). */
    @Override
    public void pushByPlayer(Player p) { pushedBy(p); }

    public void pushedBy(Player p) {
        if (noPhysics || hasPassenger(p) || !collides(p)) return;
        double dx = p.x() - x(), dz = p.z() - z();
        double dd = dx * dx + dz * dz;
        if (!(dd >= 1.0E-4F)) return;
        dd = Math.sqrt(dd);
        dx /= dd;
        dz /= dd;
        double f = 1.0 / dd;
        if (f > 1.0) f = 1.0;
        dx *= f;
        dz *= f;
        dx *= 0.1F;
        dz *= 0.1F;
        dx *= 0.5;
        dz *= 0.5;
        push(-dx, 0.0, -dz);
    }

    // ------------------------------------------------------------------ 승객

    /** getPassengerAttachmentPoint: 주민·떠돌이 상인은 (0, 0, 0), 나머지는 기본 부착점. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Rider r, float scale) {
        if (r instanceof Villager || r instanceof WanderingTrader) return Vec3.ZERO;
        return super.getPassengerAttachmentPoint(r, scale);
    }

    /** 자세별 내릴 높이 후보(POSE_DISMOUNT_HEIGHTS): 서기·웅크리기 0, 1, -1, 헤엄 0, 1. */
    private static final int[][] DISMOUNT_HEIGHTS = {{0, 1, -1}, {0, 1, -1}, {0, 1}};

    /** getDismountLocationForPassenger: 진행 방향 둘레 8 칸 × 높이 후보에서 바닥(오를 수 있는 블록 제외)이 맞고 몸이 끼지 않는 곳. */
    @Override
    public Vec3 getDismountLocationForPassenger(Rider r) {
        int dir = getMotionDirection();
        int[][] offsets = offsetsForDirection(dir);
        Pos pos = blockPosition();
        float[][] poses = DismountHelper.dismountBounds(r);
        for (int pi = 0; pi < poses.length; pi++) {
            float hw = Math.min(poses[pi][0], 1.0F) / 2.0F;
            for (int dy : DISMOUNT_HEIGHTS[pi]) {
                for (int[] off : offsets) {
                    Pos m = new Pos(pos.x() + off[0], pos.y() + dy, pos.z() + off[1]);
                    double h = DismountHelper.nonClimbableFloorHeight(level, m);
                    if (DismountHelper.isBlockFloorValid(h)) {
                        double vx = m.x() + 0.5, vy = m.y() + h, vz = m.z() + 0.5;
                        AABB box = new AABB(vx - hw, vy, vz - hw, vx + hw, vy + poses[pi][1], vz + hw);
                        if (DismountHelper.canDismountTo(level, r, box)) return new Vec3(vx, vy, vz);   // TODO(자세): 고른 자세로 승객 자세 바꾸기
                    }
                }
            }
        }
        // 바닐라는 여기서 머리 위 천장을 보아 자세만 고른다(TODO(자세)). 위치는 기본.
        return super.getDismountLocationForPassenger(r);
    }

    /** DismountHelper.offsetsForDirection(dir): 옆·옆·뒤옆·뒤옆·앞옆·앞옆·뒤·앞 순. */
    static int[][] offsetsForDirection(int dir) {
        int a = Dir.clockWise(dir), b = Dir.opposite(a), c = Dir.opposite(dir);
        return new int[][] {
            {Dir.DX[a], Dir.DZ[a]}, {Dir.DX[b], Dir.DZ[b]},
            {Dir.DX[c] + Dir.DX[a], Dir.DZ[c] + Dir.DZ[a]}, {Dir.DX[c] + Dir.DX[b], Dir.DZ[c] + Dir.DZ[b]},
            {Dir.DX[dir] + Dir.DX[a], Dir.DZ[dir] + Dir.DZ[a]}, {Dir.DX[dir] + Dir.DX[b], Dir.DZ[dir] + Dir.DZ[b]},
            {Dir.DX[c], Dir.DZ[c]}, {Dir.DX[dir], Dir.DZ[dir]}
        };
    }

    // ------------------------------------------------------------------ 저장

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        if (hasCustomDisplay()) {
            tag.putBoolean("CustomDisplayTile", true);
            tag.putCompound("DisplayState", org.domi.furnace.server.block.entity.PistonMovingBlockEntity.writeBlockState(getDisplayBlockState()));
            tag.putInt("DisplayOffset", getDisplayOffset());
        }
        tag.putBoolean("FlippedRotation", flipped);
        tag.putBoolean("HasTicked", firstTick);   // 바닐라가 이름과 반대로 첫 틱 여부를 넣는다
        if (frictionState != 0) tag.putString("Paper.FrictionState", LivingEntity.FRICTION_NAMES[frictionState]);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        if (tag.getBoolean("CustomDisplayTile")) {
            setDisplayBlockState(tag.tags().get("DisplayState") instanceof NbtCompound c
                    ? org.domi.furnace.server.block.entity.PistonMovingBlockEntity.readBlockState(c) : B.defaultState("air"));
            setDisplayOffset(tag.getIntOr0("DisplayOffset"));
        }
        flipped = tag.getBoolean("FlippedRotation");
        firstTick = tag.getBoolean("HasTicked");
        if (tag.contains("Paper.FrictionState")) {
            int read = java.util.Arrays.asList(LivingEntity.FRICTION_NAMES).indexOf(tag.getString("Paper.FrictionState"));
            if (read >= 0) frictionState = read;   // Paper: 모르는 이름은 그대로 둔다
        }
    }

    /** getPickResult: 그 수레 아이템. 스포너 수레만 빈 수레다. */
    @Override public ItemStack pickResult() { return plainItem(type().name()); }
}
