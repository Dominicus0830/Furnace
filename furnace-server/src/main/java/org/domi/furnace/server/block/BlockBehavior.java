// 블록 동작 기본값(바닐라 BlockBehaviour/Block). 정의 종류(바닐라 블록 클래스)마다 이 클래스를 상속해 바닐라 메서드를 그대로 옮긴다.
// 상태는 int(전역 상태 id), 블록은 블록 번호(Blocks), 위치는 Pos, 유체는 Fluids 인코딩. "null 상태"는 -1.
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort({
    "net.minecraft.world.level.block.state.BlockBehaviour",
    "net.minecraft.world.level.block.Block"
})
public class BlockBehavior {

    protected static final Blocks BLOCKS = Blocks.get();
    protected static final BlockInfo INFO = BlockInfo.get();
    protected static final Prop WATERLOGGED = BLOCKS.prop("waterlogged");

    /** 이 동작의 블록 번호. */
    protected final int block;

    public BlockBehavior(int block) { this.block = block; }

    public final int block() { return block; }

    public final String name() { return BLOCKS.name(block); }

    public final int defaultState() { return BLOCKS.defaultState(block); }

    /** state 가 이 블록의 상태인가(BlockState.is(this)). */
    protected final boolean isThis(int state) { return BLOCKS.blockOf(state) == block; }

    // ------------------------------------------------------------------ 설치

    /** Block.getStateForPlacement — 놓을 수 없으면 -1. */
    public int getStateForPlacement(PlaceContext ctx) { return defaultState(); }

    /** canBeReplaced(ctx): replaceable 이고, 손에 든 것이 이 블록의 아이템이 아니면. */
    public boolean canBeReplaced(int state, PlaceContext ctx) {
        return INFO.replaceable(state) && (ctx.itemInHand().isEmpty() || !ctx.holding(block));
    }

    /** canBeReplaced(fluid): replaceable 이거나 legacySolid 가 아니면. */
    public boolean canBeReplaced(int state, int fluidType) { return INFO.replaceable(state) || !INFO.legacySolid(state); }

    public boolean canSurvive(int state, BlockLevel level, Pos pos) { return true; }

    public void setPlacedBy(BlockLevel level, Pos pos, int state, BlockActor placer, ItemStack stack) {}

    // ------------------------------------------------------------------ 갱신

    /** updateShape: dir 은 이 블록에서 이웃 쪽 방향. 공기를 돌려주면 부서진다. */
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) { return state; }

    public void updateIndirectNeighbourShapes(int state, BlockLevel level, Pos pos, int flags, int recursionLeft) {}

    public void neighborChanged(int state, BlockLevel level, Pos pos, int sourceBlock, Orientation orientation, boolean moved) {}

    /** 갱신기가 부르는 입구. sourcePos 는 갱신을 일으킨 칸(한 칸만 알린 갱신이면 pos 자신 — 바닐라 1.21.3 은 좌표를 나르지 않는다)으로, 플러그인 블록만 쓴다. */
    public void neighborChangedFrom(int state, BlockLevel level, Pos pos, int sourceBlock, Orientation orientation, boolean moved, Pos sourcePos) {
        neighborChanged(state, level, pos, sourceBlock, orientation, moved);
    }

    public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {}

    /** Block.onProjectileHit: 투사체가 이 블록에 맞았다(Projectile.onHitBlock 이 맞은 블록에 부른다). */
    public void onProjectileHit(BlockLevel level, int state, org.domi.furnace.server.entity.Projectile.Hit hit,
                                org.domi.furnace.server.entity.Projectile projectile) {}

    /** shouldChangedStateKeepBlockEntity: 옛 상태에서 이 블록으로 바뀔 때 블록 엔티티를 그대로 두는가(구리 상자·조각상의 산화·왁스·긁기). */
    public boolean shouldChangedStateKeepBlockEntity(int oldState) { return false; }

    /** EntityBlock.newBlockEntity — 블록 엔티티를 가진 블록이 만든다(아직 이식하지 않은 종류는 null). */
    public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(Pos pos, int state) { return null; }

    /** onRemove 기본: 블록 엔티티가 있던 블록이 다른 블록이 되면 블록 엔티티를 지운다(새 블록이 이어받지 않는 한). */
    public void onRemove(int state, BlockLevel level, Pos pos, int newState, boolean moved) {
        if (INFO.hasBlockEntity(state) && BLOCKS.blockOf(newState) != block
                && !BlockBehaviors.of(newState).shouldChangedStateKeepBlockEntity(state)) level.removeBlockEntity(pos);
    }

    // ------------------------------------------------------------------ 파괴

    /**
     * Block.playerWillDestroy: 파괴 효과(2001, 부순 사람 제외) → piglin 분노(#guarded_by_piglins) → 게임 이벤트. 돌려준 상태가 이후 destroy 에 쓰인다.
     */
    public int playerWillDestroy(BlockLevel level, Pos pos, int state, BlockActor player) {
        level.levelEvent(player, 2001, pos, state);
        // 금 블록·상자류를 캐면 주변 피글린이 화낸다(캐기는 시야를 보지 않는다).
        if (B.isTag(state, "minecraft:guarded_by_piglins")) level.angerNearbyPiglins(player, false);
        level.gameEvent("minecraft:block_destroy", pos, player, state);
        return state;
    }

    /**
     * Block.playerDestroy(level, player, pos, state, blockEntity, tool): 플레이어가 부순 뒤(칸은 이미 지워짐) — 통계 mined·허기 0.005·드롭.
     */
    public final void playerDestroy(BlockLevel level, BlockActor player, Pos pos, int state, Object blockEntity, ItemStack tool) {
        playerDestroy(level, player, pos, state, blockEntity, tool, true, true);
    }

    /** Paper Block.playerDestroy(…, includeDrops, includeExp): BlockBreakEvent 의 setDropItems 가 includeDrops, 경험치는 이벤트 값으로 따로 뽑아 includeExp 가 꺼진다. */
    public void playerDestroy(BlockLevel level, BlockActor player, Pos pos, int state, Object blockEntity, ItemStack tool, boolean includeDrops, boolean includeExp) {
        player.awardStat("minecraft:mined:" + name());
        player.causeFoodExhaustion(0.005F);
        if (includeDrops) level.dropResources(state, pos, blockEntity, player, tool, includeExp);
    }

    /** Block.dropFromExplosion: 폭발이 부술 때 전리품을 떨구는가. */
    public boolean dropFromExplosion() { return true; }

    /** Fallable.getFallDamageSource: 떨어지는 블록이 맞힐 때의 피해 종류. */
    public String fallDamageType() { return "falling_block"; }

    /** Fallable.onLand: 떨어지던 블록이 내려앉았다(replaced 는 원래 그 자리 상태). */
    public void onLand(BlockLevel level, Pos pos, int state, int replaced, boolean silent) {}

    /** Fallable.onBrokenAfterFall: 내려앉지 못하고 부서졌다. */
    public void onBrokenAfterFall(BlockLevel level, Pos pos, boolean silent) {}

    /** Fallable.falling(entity): 떨어지는 엔티티가 만들어질 때 손볼 것(모루 피해 설정). 엔티티는 FallingBlockEntity. */
    public void falling(Object fallingBlockEntity) {}

    /** Block.onExplosionHit 가운데 칸을 비우기 전에 할 일(크리킹 심장). */
    public void beforeExplosionHit(int state, BlockLevel level, Pos pos, Explosion explosion) {}

    /** Block.onExplosionHit 의 덧붙임: 폭발이 맞았을 때. 부수는 폭발이면 부순 뒤에 부르고, 움직이는 블록은 canTriggerBlocks 를 본다. */
    public void onExplosionHit(int state, BlockLevel level, Pos pos, Explosion explosion) {}

    /** Block.wasExploded: 폭발에 부서진 뒤(TNT 는 점화). */
    public void wasExploded(BlockLevel level, Pos pos, Explosion explosion) {}

    /** BlockBehaviour.getDrops: 전리품 표가 비었으면 없음, 아니면 BLOCK 문맥(block_state = 이 상태, block_entity = 파괴 직전 블록 엔티티)으로 평가. */
    public java.util.List<ItemStack> getDrops(int state, BlockLevel level, Pos pos, Object blockEntity, BlockActor entity, ItemStack tool) {
        return getDrops(state, level, pos, blockEntity, entity, tool, null);
    }

    /** getDrops — 폭발 반경(없으면 null)까지. */
    public java.util.List<ItemStack> getDrops(int state, BlockLevel level, Pos pos, Object blockEntity, BlockActor entity, ItemStack tool,
                                              Float explosionRadius) {
        String table = INFO.lootTable(block);
        if (table == null || table.equals("minecraft:empty")) return java.util.List.of();
        // block_entity: 부르는 쪽(이 칸의 region 스레드)에서 컴포넌트를 모아 넘긴다
        java.util.Map<String, Object> be = blockEntity instanceof org.domi.furnace.server.block.entity.BlockEntity b ? b.collectComponents() : null;
        return level.lootDrops(table, state, pos, entity, tool, explosionRadius, be);
    }

    /** Block.handlePrecipitation(state, level, pos, "rain"|"snow"): 비·눈이 내린 칸(가마솥만 반응). */
    public void handlePrecipitation(int state, BlockLevel level, Pos pos, String precipitation) {}

    /**
     * BlockBehaviour.spawnAfterBreak(state, level, pos, tool, dropExperience): 경험치·좀벌레 등. 경험치를 주는 블록은
     * dropExperience 일 때 {@link #expDrop} 만큼 popExperience 한다(바닐라 tryDropExperience 와 같은 난수·순서).
     */
    public void spawnAfterBreak(int state, BlockLevel level, Pos pos, ItemStack tool, boolean dropExperience) {}

    /**
     * 부서질 때 줄 경험치(Paper Block.getExpDrop(state, level, pos, tool, true)). 기본 0. 표본을 뽑으므로 레벨 난수를 쓴다.
     * Block#breakNaturally(…, dropExperience) 가 드롭과 효과 뒤에 따로 부른다.
     */
    public int expDrop(int state, BlockLevel level, Pos pos, ItemStack tool) { return 0; }

    /**
     * Block.tryDropExperience 의 양 계산(IntProvider[min..max]): 표본(uniform 이면 레벨 난수 nextInt) → 섬세한 손길이면 0
     * (EnchantmentHelper.processBlockExperience — block_experience 효과).
     */
    protected static int experienceSample(BlockLevel level, ItemStack tool, int min, int max) {
        int sample = min == max ? min : level.random().nextInt(max - min + 1) + min;
        return org.domi.furnace.server.item.ItemTools.enchantmentLevel(tool, "minecraft:silk_touch") > 0 ? 0 : sample;
    }

    /** Block.tryDropExperience 의 마무리: 0 보다 크면 popExperience. */
    protected static void popExperienceIfAny(BlockLevel level, Pos pos, int xp) {
        if (xp > 0) level.popExperience(pos, xp);
    }

    /**
     * BlockBehaviour.getDestroyProgress(state, player, level, pos): 경도가 -1 이면 0, 아니면 플레이어 파괴 속도 / 경도 / (맞는 도구 30, 아니면 100).
     */
    public float getDestroyProgress(int state, BlockActor player, BlockLevel level, Pos pos) {
        float hardness = INFO.destroyTime(block);
        if (hardness == -1.0F) return 0.0F;
        int div = player.hasCorrectToolForDrops(state) ? 30 : 100;
        return player.destroySpeed(state) / hardness / (float) div;
    }

    /** 이 블록을 캐면 드롭이 나오는 도구인가(Player.hasCorrectToolForDrops(state)). 사용자 블록은 흉내 낼 상태로 판정한다. */
    public boolean correctToolForDrops(BlockActor player, int state) { return player.hasCorrectToolForDrops(state); }

    /** Block.destroy(level, pos, state): 플레이어 파괴로 칸이 지워진 뒤. */
    public void destroy(BlockLevel level, Pos pos, int state) {}

    // ------------------------------------------------------------------ 틱

    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {}

    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) {}

    /** isRandomlyTicking(state) — 기본은 Properties.isRandomlyTicking. */
    public boolean isRandomlyTicking(int state) { return INFO.randomlyTicking(block); }

    // ------------------------------------------------------------------ 상호작용

    public InteractionResult useItemOn(ItemStack stack, int state, BlockLevel level, Pos pos, BlockActor player, int hand, Hit hit) {
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    public InteractionResult useWithoutItem(int state, BlockLevel level, Pos pos, BlockActor player, Hit hit) {
        return InteractionResult.PASS;
    }

    /** 왼쪽 클릭(attack). */
    public void attack(int state, BlockLevel level, Pos pos, BlockActor player) {}

    /** 블록 이벤트(triggerEvent) — 피스톤·음표 블록·상자 뚜껑 등. */
    public boolean triggerEvent(int state, BlockLevel level, Pos pos, int type, int data) { return false; }

    // ------------------------------------------------------------------ 유체

    /** getFluidState — 기본은 비어 있음, waterlogged=true 면 물 원천. */
    public int getFluidState(int state) {
        return WATERLOGGED.has(state) && WATERLOGGED.is(state) ? Fluids.WATER_SOURCE : Fluids.EMPTY;
    }

    /** LiquidBlockContainer 인가 — 기본은 SimpleWaterloggedBlock(waterlogged 속성이 있는 블록). 켈프·해초도(언제나 거절). */
    public boolean isLiquidContainer(int state) { return WATERLOGGED.has(state); }

    /** LiquidBlockContainer.canPlaceLiquid(player, level, pos, state, fluid) — SimpleWaterloggedBlock: 물 원천만. */
    public boolean canPlaceLiquid(BlockActor player, BlockLevel level, Pos pos, int state, int fluidType) {
        return WATERLOGGED.has(state) && fluidType == Fluids.T_WATER;
    }

    /** LiquidBlockContainer.placeLiquid(level, pos, state, fluidState) — SimpleWaterloggedBlock: 잠기지 않았고 물 원천이면 잠그고 물 틱. */
    public boolean placeLiquid(BlockLevel level, Pos pos, int state, int fluidState) {
        if (WATERLOGGED.has(state) && !WATERLOGGED.is(state) && Fluids.type(fluidState) == Fluids.T_WATER) {
            level.setBlock(pos, WATERLOGGED.with(state, true), 3);
            level.scheduleFluidTick(pos, Fluids.T_WATER, Fluids.tickDelay(fluidState, level));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 레드스톤

    public boolean isSignalSource(int state) { return false; }

    /** getSignal(state, level, pos, dir): dir 은 신호를 받는 쪽에서 이 블록을 향하는 방향의 반대(바닐라 그대로). */
    public int getSignal(int state, BlockLevel level, Pos pos, int dir) { return 0; }

    public int getDirectSignal(int state, BlockLevel level, Pos pos, int dir) { return 0; }

    /** getSignal·getDirectSignal 을 덮은 종류인가. 거짓이면 늘 0 이라 신호 계산이 부르지 않는다. */
    public final boolean mayEmitSignal() { return emits; }

    private final boolean emits = EMITS.get(getClass());

    private static final ClassValue<Boolean> EMITS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> c) {
            try {
                Class<?>[] args = {int.class, BlockLevel.class, Pos.class, int.class};
                return c.getMethod("getSignal", args).getDeclaringClass() != BlockBehavior.class
                        || c.getMethod("getDirectSignal", args).getDeclaringClass() != BlockBehavior.class;
            } catch (NoSuchMethodException e) {
                throw new AssertionError(e);
            }
        }
    };

    public boolean hasAnalogOutputSignal(int state) { return INFO.hasAnalogOutputSignal(state); }

    public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos) { return 0; }

    /** side: 비교기가 있는 쪽. 면에 따라 값이 다른 블록(선반)만 덮어쓴다. */
    public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos, int side) { return getAnalogOutputSignal(state, level, pos); }

    /** isRedstoneConductor(state, level, pos). 상태만으로 정해진다 — 신호 계산이 표({@link BlockInfo#redstoneConductor})를 바로 읽으므로 덮지 못하게 한다. */
    public final boolean isRedstoneConductor(int state, BlockLevel level, Pos pos) { return INFO.redstoneConductor(state); }

    // ------------------------------------------------------------------ 모양

    public Shape getShape(int state, BlockLevel level, Pos pos) { return INFO.shape(state); }

    /** getVisualShape(state, level, pos): 시선 검사(ClipContext.Block.VISUAL)가 보는 모양 — 기본은 충돌 모양. */
    public Shape getVisualShape(int state, BlockLevel level, Pos pos, CollisionContext ctx) { return getCollisionShape(state, level, pos, ctx); }

    // ------------------------------------------------------------------ 엔티티(바닐라 BlockBehaviour·Block 의 엔티티 훅)

    /** entityInside(state, level, pos, entity): 엔티티 몸통이 이 칸에 걸쳐 있을 때 매 이동. */
    public void entityInside(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Entity entity) {}

    /** stepOn(level, pos, state, entity): 땅에 선 엔티티가 디딘 블록. */
    public void stepOn(BlockLevel level, Pos pos, int state, org.domi.furnace.server.entity.Entity entity) {}

    /** fallOn(level, state, pos, entity, fallDistance): 떨어져 내려앉았다 — 기본은 낙하 피해(배수 1). */
    public void fallOn(BlockLevel level, int state, Pos pos, org.domi.furnace.server.entity.Entity entity, float fallDistance) {
        entity.causeFallDamage(fallDistance, 1.0F, org.domi.furnace.server.entity.Entity.Damage.FALL);
    }

    /** updateEntityAfterFallOn(level, entity): 세로로 부딪힌 뒤 — 기본은 세로 속도를 0 으로(곱하기 0). */
    public void updateEntityAfterFallOn(BlockLevel level, org.domi.furnace.server.entity.Entity entity) {
        entity.setDeltaMovement(entity.vx() * 1.0, entity.vy() * 0.0, entity.vz() * 1.0);
    }

    /**
     * getCollisionShape(state, level, pos, ctx): 충돌 모양. 대부분의 블록은 상태만으로 정해진다(BlockInfo 표). 문맥에 따라 다른 블록(비계·물·용암·
     * 가루눈)과 칸에 따라 다른 블록(움직이는 피스톤)만 덮어쓴다 — 덮어쓰면 충돌 수집(ChunkLevel.CollisionTable)이 칸마다 부른다.
     * ctx 는 null 이 아니다: 문맥 없음은 CollisionContext.EMPTY(바닐라 CollisionContext.empty()).
     */
    public Shape getCollisionShape(int state, BlockLevel level, Pos pos, CollisionContext ctx) { return INFO.collisionShape(state); }

    /**
     * 바닐라 OffsetType.XZ 의 한 축 어긋남(BlockBehaviour.Properties 의 offsetType 람다): Mth.getSeed(x, 0, z) 의 낮은 4비트가 x 축, 8비트 위 4비트가 z 축,
     * ((비트 / 15f) - 0.5) * 0.5 를 ±maxHorizontal(블록 getMaxHorizontalOffset — 기본 0.25, 뾰족한 점적석 0.125)로 자른다.
     */
    protected static double offsetXZ(Pos pos, float maxHorizontal, boolean zAxis) {
        long seed = org.domi.furnace.server.world.gen.MathHelper.getSeed(pos.x(), 0, pos.z());
        long bits = (zAxis ? seed >> 8 : seed) & 15L;
        return org.domi.furnace.server.world.gen.MathHelper.clamp(((double) ((float) bits / 15.0F) - 0.5) * 0.5, -maxHorizontal, maxHorizontal);
    }

    public boolean isFaceSturdy(int state, BlockLevel level, Pos pos, int dir, int supportType) {
        return INFO.faceSturdy(state, dir, supportType);
    }

    @Override
    public String toString() { return getClass().getSimpleName() + "(" + name() + ")"; }

    /** getCloneItemStack: 가운데 클릭으로 고를 아이템(없으면 빈 스택). includeData 는 크리에이티브의 Ctrl. region 스레드. */
    public ItemStack cloneItem(int state, BlockLevel level, Pos pos, boolean includeData) { return itemNamed(BlockItems.asItem(block)); }

    /** 그 이름의 아이템 하나(없거나 공기면 빈 스택). */
    protected static ItemStack itemNamed(String name) {
        Integer id = name.equals("minecraft:air") || !org.domi.furnace.server.item.ItemContext.installed() ? null
                : org.domi.furnace.server.item.ItemContext.id("minecraft:item", name);
        return id == null ? ItemStack.EMPTY : new ItemStack(id, 1);
    }
}
