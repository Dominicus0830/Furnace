// 바닐라 FallingBlockEntity: 떨어지는 모래·자갈·모루 등. 중력 0.04 로 떨어져 땅에 닿으면 그 칸에 다시 놓이고(놓을 수 없으면 아이템으로 떨어지고),
// 모루처럼 피해를 주는 종류는 내려앉는 거리에 비례해 아래 생물을 다치게 한다. 콘크리트 가루는 물에 닿으면 굳는다.
// TileEntityData(blockData): /summon 으로 준 블록 엔티티 데이터를 내려앉은 뒤 그 칸 블록 엔티티에 덮어쓴다.
// TODO: 플레이어 건축 막기(blocksBuilding).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockItems;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Clip;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.types.AnvilBlock;
import org.domi.furnace.server.block.types.ConcretePowderBlock;
import org.domi.furnace.server.block.types.FallingBlock;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.BlockUpdate;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.item.FallingBlockEntity")
public class FallingBlockEntity extends Entity implements ProjectileSolid {
    @Override public boolean onlyOpCanSetNbt() { return true; }

    public static final int DATA_START_POS = EntityDataIds.FallingBlockEntity_DATA_START_POS;
    private static final Prop WATERLOGGED = B.prop("waterlogged");
    private int blockState = B.defaultState("sand");
    public int time;
    public boolean dropItem = true;
    public boolean cancelDrop, hurtEntities;
    public int fallDamageMax = 40;
    public float fallDamagePerDistance;
    /** Paper 필드: 오래 떠 있으면 저절로 사라지는가(기본 참). */
    public boolean autoExpire = true;
    /** TileEntityData: 내려앉은 뒤 블록 엔티티에 덮어쓸 최상위 키들(없으면 null). */
    private NbtCompound blockData;

    public NbtCompound blockData() { return blockData; }

    public void setBlockData(NbtCompound tag) { blockData = tag; }

    /** Paper CraftFallingBlock.setBlockData: 블록 상태를 바꾸고 타일 데이터를 비운다. 바뀌었으면 보는 사람에게 다시 스폰한다. */
    public void setBlockStateByApi(int state) {
        int old = blockState;
        blockState = state;
        blockData = null;
        if (old != state && level != null) level.refreshViews(this, null, true);
    }

    public FallingBlockEntity(ChunkLevel level, int id) { super(EntityType.FALLING_BLOCK, level, id); }

    private FallingBlockEntity(ChunkLevel level, int id, double x, double y, double z, int state) {
        this(level, id);
        this.blockState = WATERLOGGED.has(state) ? WATERLOGGED.with(state, false) : state;
        setPos(x, y, z);
        setDeltaMovement(0.0, 0.0, 0.0);
        xo = x;
        yo = y;
        zo = z;
        setStartPos(blockPosition());
    }

    /** new FallingBlockEntity(level, x, y, z, state)(Paper World#spawn 의 FallingBlock — 월드에는 넣지 않는다). */
    static FallingBlockEntity atBlock(ChunkLevel level, double x, double y, double z, int state) {
        return new FallingBlockEntity(level, level.nextEntityId(), x, y, z, state);
    }

    /** Paper CraftWorld#spawnFallingBlock: 생성자 그대로(칸을 바꾸지 않음), time = 1. 월드에는 넣지 않는다. */
    public static FallingBlockEntity forApi(ChunkLevel level, double x, double y, double z, int state) {
        FallingBlockEntity e = new FallingBlockEntity(level, level.nextEntityId(), x, y, z, state);
        e.time = 1;
        return e;
    }

    /** FallingBlockEntity.fall(level, pos, state): 칸을 유체(없으면 공기)로 바꾸고 엔티티를 만든다. */
    public static FallingBlockEntity fall(ChunkLevel level, Pos pos, int state) {
        FallingBlockEntity e = new FallingBlockEntity(level, level.nextEntityId(), pos.x() + 0.5, pos.y(), pos.z() + 0.5, state);
        int leftover = Fluids.createLegacyBlock(level.getFluidState(pos));
        // CraftBukkit: 플러그인 EntityChangeBlockEvent 가 막으면 칸을 그대로 두고 엔티티는 월드에 넣지 않은 채 돌려준다
        if (!B.entityChange(level, e, pos, leftover)) return e;
        level.setBlock(pos, leftover, 3);
        level.addFreshEntity(e);
        return e;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_START_POS, SetEntityData.SERIALIZER_BLOCK_POS, new int[] {0, 0, 0});
    }

    public void setStartPos(Pos p) { entityData.set(DATA_START_POS, new int[] {p.x(), p.y(), p.z()}); }

    public int blockState() { return blockState; }

    /** FallingBlockEntity.getTypeName: "떨어지는 (블록 이름)". */
    @Override protected org.domi.furnace.api.text.Text typeText() {
        return org.domi.furnace.api.text.Text.translatable("entity.minecraft.falling_block_type",
                org.domi.furnace.api.text.Text.translatable("block." + org.domi.furnace.server.block.Blocks.get().name(org.domi.furnace.server.block.Blocks.get().blockOf(blockState)).replace(':', '.')));
    }

    public void disableDrop() { cancelDrop = true; }

    public void setHurtsEntities(float perDistance, int max) {
        hurtEntities = true;
        fallDamagePerDistance = perDistance;
        fallDamageMax = max;
    }

    /** 클라이언트에 보내는 블록 상태(그냥 놓인 블록의 보이는 상태를 따른다). */
    @Override public int spawnData() { return org.domi.furnace.server.block.CustomBlockHooks.vanillaLook(blockState); }

    @Override protected double defaultGravity() { return 0.04; }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isAttackable() { return false; }

    @Override
    public void tick() {
        if (B.isAir(blockState)) {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            return;
        }
        BlockBehavior behavior = BlockBehaviors.of(blockState);
        time++;
        applyGravity();
        move(MOVER_SELF, vx(), vy(), vz());
        if (portalDupe()) tickEndPortal();   // 바닐라: 엔드 차원문은 움직이는 도중 바로 떠난다. 끄면 틱이 끝난 뒤(postTick)
        if (!isRemoved() && y() > level.game().i(org.domi.furnace.server.config.game.GameKeys.FALLING_BLOCK_HEIGHT)) {   // Paper fixes.falling-block-height-nerf
            boolean drops = dropItem && level.gameRule("doEntityDrops");
            if (drops) spawnAtLocation(itemStack());
            discard(drops ? org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP : org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            return;
        }
        if (!isRemoved() || forceTickAfterTeleportToDuplicate) {
            Pos pos = blockPosition();
            boolean concrete = behavior instanceof ConcretePowderBlock;
            boolean waterConcrete = concrete && Fluids.isWater(level.getFluidState(pos));
            double speed = vx() * vx() + vy() * vy() + vz() * vz();
            if (concrete && speed > 1.0) {
                var hit = Clip.clipCollider(level, org.domi.furnace.server.block.CollisionContext.of(this), xo, yo, zo, x(), y(), z(), Clip.FluidMode.SOURCE_ONLY);
                if (!hit.miss() && Fluids.isWater(level.getFluidState(hit.pos()))) {
                    pos = hit.pos();
                    waterConcrete = true;
                }
            }
            if (!onGround() && !waterConcrete) {
                if (autoExpire && (time > 100 && (pos.y() <= level.minBuildHeight() || pos.y() > level.maxBuildHeight()) || time > 600)) {
                    if (dropItem && level.gameRule("doEntityDrops")) spawnAtLocation(itemStack());
                    discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP);
                }
            } else {
                int replaced = level.getBlockState(pos);
                setDeltaMovement(vx() * 0.7, vy() * -0.5, vz() * 0.7);
                if (!B.is(replaced, "moving_piston")) {
                    if (!cancelDrop) {
                        boolean canReplace = B.canBeReplaced(replaced, PlaceContext.directional(level, pos, Dir.DOWN, ItemStack.EMPTY, Dir.UP));
                        boolean hangs = FallingBlock.isFree(level.getBlockState(pos.below())) && (!concrete || !waterConcrete);
                        boolean canLand = B.canSurvive(blockState, level, pos) && !hangs;
                        if (canReplace && canLand) {
                            int place = blockState;
                            if (WATERLOGGED.has(place) && Fluids.isWater(level.getFluidState(pos))) place = WATERLOGGED.with(place, true);
                            // CraftBukkit: EntityChangeBlockEvent 를 막으면 놓지 않고 엔티티만 사라진다(드롭 없음, SPIGOT-6586)
                            if (!B.entityChange(level, this, pos, place)) {
                                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                                return;
                            }
                            if (level.setBlock(pos, place, 3)) {
                                // 바닐라: 틱 끝 청크 묶음을 기다리지 않고 바로 알린다(엔티티가 먼저 사라져 칸이 비어 보이지 않게).
                                if (tracker != null) tracker.broadcast(new BlockUpdate(pos.x(), pos.y(), pos.z(), level.clientBlockState(pos)));
                                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                                behavior.onLand(level, pos, place, replaced, isSilent());
                                applyBlockData(pos, place);
                            } else if (dropItem && level.gameRule("doEntityDrops")) {
                                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP);
                                behavior.onBrokenAfterFall(level, pos, isSilent());
                                spawnAtLocation(itemStack());
                            }
                        } else {
                            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DROP);
                            if (dropItem && level.gameRule("doEntityDrops")) {
                                behavior.onBrokenAfterFall(level, pos, isSilent());
                                spawnAtLocation(itemStack());
                            }
                        }
                    } else {
                        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                        behavior.onBrokenAfterFall(level, pos, isSilent());
                    }
                }
            }
        }
        setDeltaMovement(vx() * 0.98, vy() * 0.98, vz() * 0.98);
    }

    /**
     * gravity-block-portal-dupe=true 일 때만: 엔드와 다른 차원 사이를 포털로 넘어간 직후, 이미 빠진 옛 엔티티가 이번 틱 끝까지 마저 돌아
     * 제자리에 블록을 놓는다(바닐라 중력 블록 복제). 기본은 꺼짐 — Paper 는 이 복제를 막는다.
     */
    private boolean forceTickAfterTeleportToDuplicate;

    @Override
    protected void afterChangedDimension(String from, String to) {
        boolean end = "minecraft:the_end".equals(from) || "minecraft:the_end".equals(to);
        forceTickAfterTeleportToDuplicate = end && to != null && !from.equals(to) && portalDupe();
    }

    private static boolean portalDupe() { return org.domi.furnace.server.config.OperatorOptions.current().gravityBlockPortalDupe(); }

    /**
     * 내려앉은 칸 블록 엔티티의 현재 저장 꼴에 blockData 의 최상위 키를 복사해 덮고(재귀 합치기 아님) 다시 읽는다.
     * 바닐라는 읽기에 실패하면 오류만 남기고 넘어간다.
     */
    private void applyBlockData(Pos pos, int placed) {
        if (blockData == null || !org.domi.furnace.server.block.BlockInfo.get().hasBlockEntity(placed)) return;
        if (!(level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.BlockEntity be)) return;
        NbtCompound merged = be.saveWithoutMetadata();
        for (var e : blockData.tags().entrySet()) merged.put(e.getKey(), org.domi.furnace.server.net.io.nbt.NbtTags.copy(e.getValue()));
        try {
            be.loadInLevel(level, merged);
        } catch (RuntimeException ex) {
            // 바닐라는 읽기 실패를 기록만 하고 넘어간다(setChanged 는 그대로 부른다)
        }
        be.setChanged(level);
    }

    private static boolean isAnvil(int s) { return B.is(s, "anvil") || B.is(s, "chipped_anvil") || B.is(s, "damaged_anvil"); }

    private void spawnAtLocation(ItemStack stack) {
        var ie = new ItemEntity(level, level.nextEntityId(), x(), y(), z(), stack);
        ie.setDefaultPickUpDelay();
        dropItemEntity(ie);
    }

    private ItemStack itemStack() { return new ItemStack(BlockItems.asItemId(B.block(blockState)), 1); }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, Damage source) {
        if (!hurtEntities) return false;
        int i = (int) Math.ceil(distance - 1.0F);
        if (i < 0) return false;
        BlockBehavior behavior = BlockBehaviors.of(blockState);
        // DamageSources.fallingBlock·anvil·fallingStalactite(this): 원인도 직접 엔티티도 이 블록(그쪽에서 밀린다)
        var src = org.domi.furnace.server.entity.damage.DamageSource.by(org.domi.furnace.server.entity.damage.DamageType.byKey(behavior.fallDamageType()), this);
        float amount = Math.min((float) Math.floor(i * fallDamagePerDistance), fallDamageMax);
        for (Entity e : level.getEntities(this, boundingBox(), en -> en instanceof LivingEntity && en.isAlive())) ((LivingEntity) e).hurtBySource(src, amount);
        java.util.List<Player> players = new java.util.ArrayList<>();
        level.forEachPlayerIn(boundingBox(), players::add);
        for (Player p : players) {
            if (!p.vitals().isSpectator() && !p.vitals().isCreative() && !p.vitals().isDeadOrDying()) p.vitals().hurt(src, amount);
        }
        if (isAnvil(blockState) && amount > 0.0F && random.nextFloat() < 0.05F + i * 0.05F) {
            int damaged = AnvilBlock.damage(blockState);
            if (damaged < 0) cancelDrop = true;
            else blockState = damaged;
        }
        return false;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        tag.putCompound("BlockState", org.domi.furnace.server.block.entity.PistonMovingBlockEntity.writeBlockState(blockState));
        tag.putInt("Time", time);
        tag.putBoolean("DropItem", dropItem);
        tag.putBoolean("HurtEntities", hurtEntities);
        tag.putFloat("FallHurtAmount", fallDamagePerDistance);
        tag.putInt("FallHurtMax", fallDamageMax);
        if (blockData != null) tag.putCompound("TileEntityData", blockData);
        tag.putBoolean("CancelDrop", cancelDrop);
        if (!autoExpire) tag.putBoolean("Paper.AutoExpire", false);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        if (tag.tags().get("BlockState") instanceof NbtCompound c) blockState = org.domi.furnace.server.block.entity.PistonMovingBlockEntity.readBlockState(c);
        time = tag.getIntOr0("Time");
        if (tag.containsNumber("HurtEntities")) {
            hurtEntities = tag.getBoolean("HurtEntities");
            fallDamagePerDistance = tag.getFloat("FallHurtAmount");
            fallDamageMax = tag.getIntOr0("FallHurtMax");
        } else if (isAnvil(blockState)) {
            hurtEntities = true;
        }
        if (tag.containsNumber("DropItem")) dropItem = tag.getBoolean("DropItem");
        cancelDrop = tag.getBoolean("CancelDrop");
        // Paper filter-bad-tile-entity-nbt-from-falling-blocks(기본 켬): 명령·구조물·직소 블록의 데이터는 받지 않는다
        if (tag.tags().get("TileEntityData") instanceof NbtCompound c && !org.domi.furnace.server.block.BlockBreaking.isGameMasterBlock(blockState)) blockData = c.copy();
        if (B.isAir(blockState)) blockState = B.defaultState("sand");
        if (tag.contains("Paper.AutoExpire")) autoExpire = tag.getBoolean("Paper.AutoExpire");
    }
}
