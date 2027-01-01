// 바닐라 PrimedTnt: 점화된 TNT. 중력 0.04·공기 0.98(땅에서 0.7)로 움직이고, 도화선(기본 80틱)이 다 타면 반경 4 폭발(TNT 규칙).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.item.PrimedTnt")
public class PrimedTnt extends Entity implements ProjectileSolid {
    public static final int DATA_FUSE_ID = EntityDataIds.PrimedTnt_DATA_FUSE_ID, DATA_BLOCK_STATE_ID = EntityDataIds.PrimedTnt_DATA_BLOCK_STATE_ID;
    private Targetable owner;
    private java.util.UUID ownerUuid;
    /** Paper PrimedTnt.yield·isIncendiary(Bukkit Explosive): 폭발 세기(바닐라 explosionPower — explosion_power 로 저장)·불(저장하지 않는다). */
    public float yield = 4.0F;
    public boolean isIncendiary;

    public PrimedTnt(ChunkLevel level, int id) {
        super(EntityType.TNT, level, id);
    }

    public PrimedTnt(ChunkLevel level, int id, double x, double y, double z, Targetable owner) {
        this(level, id);
        setPos(x, y, z);
        double d0 = level.random().nextDouble() * (float) (Math.PI * 2);
        setDeltaMovement(-Math.sin(d0) * 0.02, 0.2F, -Math.cos(d0) * 0.02);
        setFuse(80);
        xo = x;
        yo = y;
        zo = z;
        this.owner = owner;
        if (owner != null) ownerUuid = NeutralMob.uuidOf(owner);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_FUSE_ID, SetEntityData.SERIALIZER_INT, 80);
        entityData.define(DATA_BLOCK_STATE_ID, SetEntityData.SERIALIZER_BLOCK_STATE, org.domi.furnace.server.block.B.defaultState("tnt"));
    }

    public int getFuse() { return (Integer) entityData.get(DATA_FUSE_ID); }

    public void setFuse(int fuse) { entityData.set(DATA_FUSE_ID, fuse); }

    /** Paper CraftTNTPrimed.setSource: 불붙인 쪽을 바꾼다(null 이면 없앤다). */
    public void setOwner(Targetable o) {
        owner = o;
        ownerUuid = o == null ? null : NeutralMob.uuidOf(o);
    }

    public int getBlockState() { return (Integer) entityData.get(DATA_BLOCK_STATE_ID); }

    public void setBlockState(int state) { entityData.set(DATA_BLOCK_STATE_ID, state); }

    public Targetable getOwner() {
        if (owner != null && owner.isAlive()) return owner;
        if (ownerUuid != null) owner = level.getTargetableByUuid(ownerUuid);
        return owner;
    }

    /** 원인 사슬(적힌 것이 없을 때): [켠 생물 ignite] — 바닐라 주인만 안다. */
    @Override
    protected org.domi.furnace.api.event.cause.CauseChain derivedOrigin() {
        return owner == null ? org.domi.furnace.api.event.cause.CauseChain.NONE
                : org.domi.furnace.server.plugin.Causes.of(owner, org.domi.furnace.api.event.cause.CauseEntry.IGNITE);
    }

    @Override protected double defaultGravity() { return 0.04; }

    @Override public boolean fireImmune() { return true; }

    @Override public boolean isPickable() { return !isRemoved(); }

    /** Paper fixes.prevent-tnt-from-moving-in-water. */
    @Override
    public boolean isPushedByFluid() {
        return !level.game().bool(org.domi.furnace.server.config.game.GameKeys.TNT_IN_WATER_FIX) && super.isPushedByFluid();
    }

    @Override public double eyeYForExplosion() { return y(); }

    /** 폭발에 맞아도 밀리기만 하는가: 바닐라 Entity.hurt 는 점화된 TNT 에 아무 일도 하지 않는다. 플러그인이 재정의한 것은 원래 길로. */
    public boolean onlyPushedByBlast() { return overrides == null && getClass() == PrimedTnt.class; }

    @Override
    public void tick() {
        if (!level.takeTntTick()) return;   // 넘친 것은 이번 틱에 멈춰 있는다(심지도 줄지 않는다)
        applyGravity();
        move(MOVER_SELF, vx(), vy(), vz());
        applyEffectsFromBlocks();
        if (y() > level.game().i(org.domi.furnace.server.config.game.GameKeys.TNT_HEIGHT)) {   // Paper fixes.tnt-entity-height-nerf
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            return;
        }
        setDeltaMovement(vx() * 0.98, vy() * 0.98, vz() * 0.98);
        if (onGround()) setDeltaMovement(vx() * 0.7, vy() * -0.5, vz() * 0.7);
        int i = getFuse() - 1;
        setFuse(i);
        if (i <= 0) {
            explode();   // Paper: 터진 뒤 지운다(바닐라는 반대 — 폭발 이벤트 동안 TNT 가 살아 있다)
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.EXPLODE);
        } else {
            updateInWaterStateAndDoFluidPushing();
        }
    }

    /** PrimedTnt.explode(Paper): ExplosionPrimeEvent(세기 yield, 불 isIncendiary)를 취소하면 터지지 않는다. */
    private void explode() {
        var prime = level.gameEvents().explosionPrime(this, yield, isIncendiary);
        if (prime == null) return;
        level.explode(this, x(), y() + bbHeight() / 16.0F, z(), prime.radius(), prime.fire(), level.destroyType("TNT"));
    }

    /** 바닐라 usedPortal: 포털로 건너온 TNT 의 폭발은 지옥문을 부수지 않고, 지옥문 칸에서 약해지지도 않는다(USED_PORTAL_DAMAGE_CALCULATOR). 저장하지 않는다. */
    private boolean usedPortal;

    @Override protected void afterDimensionArrival() { usedPortal = true; }

    private static boolean netherPortal(int state) { return org.domi.furnace.server.block.B.is(state, "minecraft:nether_portal"); }

    @Override
    public float blockExplosionResistance(ChunkLevel level, org.domi.furnace.server.block.Pos pos, int state, float resistance) {
        return usedPortal && netherPortal(state) ? Float.NaN : resistance;
    }

    @Override
    public boolean shouldBlockExplode(ChunkLevel level, org.domi.furnace.server.block.Pos pos, int state, float power) {
        return !(usedPortal && netherPortal(state));
    }

    @Override public boolean plainBlockExplosion() { return !usedPortal; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        tag.putShort("fuse", (short) getFuse());
        tag.putCompound("block_state", org.domi.furnace.server.block.entity.PistonMovingBlockEntity.writeBlockState(getBlockState()));
        if (yield != 4.0F) tag.putFloat("explosion_power", yield);
        if (ownerUuid != null) tag.putIntArray("owner", uuidToInts(ownerUuid));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        setFuse(tag.getIntOr0("fuse") == 0 && !tag.contains("fuse") ? 80 : tag.getIntOr0("fuse"));
        if (tag.tags().get("block_state") instanceof NbtCompound c) setBlockState(org.domi.furnace.server.block.entity.PistonMovingBlockEntity.readBlockState(c));
        if (tag.containsNumber("explosion_power")) yield = Math.clamp(tag.getFloat("explosion_power"), 0.0F, 128.0F);
        if (tag.tags().get("owner") instanceof int[] u && u.length == 4) ownerUuid = new java.util.UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
    }
}
