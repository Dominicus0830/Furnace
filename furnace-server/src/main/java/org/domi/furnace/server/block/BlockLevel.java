// 블록 동작이 보는 월드(바닐라 Level/LevelAccessor/LevelReader 중 블록 코드가 쓰는 부분). 서버 쪽만(isClientSide = false).
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort({
    "net.minecraft.world.level.Level",
    "net.minecraft.world.level.LevelAccessor",
    "net.minecraft.world.level.LevelReader"
})
public interface BlockLevel {
    // ------------------------------------------------------------------ 디버그 구독(바닐라 LevelDebugSynchronizers)

    /** 이 종류를 받는 구독자가 있는가. 없으면 값을 만들지 않는다. */
    default boolean debugWants(org.domi.furnace.server.debug.DebugKind kind) { return false; }

    default void debugBlockValue(Pos pos, org.domi.furnace.server.debug.DebugKind kind, org.domi.furnace.server.debug.DebugValues.Value value) {}

    default void debugEntityValue(org.domi.furnace.server.entity.Entity e, org.domi.furnace.server.debug.DebugKind kind,
                                  org.domi.furnace.server.debug.DebugValues.Value value) {}

    default void debugEvent(Pos pos, org.domi.furnace.server.debug.DebugKind kind, org.domi.furnace.server.debug.DebugValues.Value value) {}

    /** updatePoi: POI 의 남은 자리가 바뀌었다. */
    default void debugPoiChanged(Pos pos) {}

    /** 플레이어가 그 칸을 때리기 시작했거나 그만뒀다 — 엑스레이 막기가 둘레의 진짜 블록을 보낸다. 꺼져 있으면 아무것도 안 한다. */
    default void antiXrayLeftClick(Pos pos) {}


    // ------------------------------------------------------------------ 읽기

    int getBlockState(Pos pos);

    /** 좌표 객체 없이 읽기(신호 계산처럼 같은 둘레를 수없이 읽는 곳). 늘 {@link #getBlockState(Pos)} 와 같은 답이어야 한다. */
    default int getBlockState(int x, int y, int z) { return getBlockState(new Pos(x, y, z)); }

    /** Paper Level#getBlockStateIfLoaded: 높이 안인데 청크가 안 올라왔으면 -1, 아니면 {@link #getBlockState(Pos)}. */
    default int getBlockStateIfLoaded(Pos pos) {
        if (!isOutsideBuildHeight(pos.y()) && !hasChunkAt(pos)) return -1;
        return getBlockState(pos);
    }

    /** 유체 상태(Fluids). */
    int getFluidState(Pos pos);

    int minBuildHeight();

    /** 상한(제외). */
    int maxBuildHeight();

    default boolean isOutsideBuildHeight(int y) { return y < minBuildHeight() || y >= maxBuildHeight(); }

    /** isInWorldBounds: 높이 안이고 x,z 가 ±30000000 안. */
    default boolean isInWorldBounds(Pos p) {
        return !isOutsideBuildHeight(p.y()) && p.x() >= -30000000 && p.z() >= -30000000 && p.x() < 30000000 && p.z() < 30000000;
    }

    /** 그 청크가 로드돼 있는가(hasChunkAt). */
    boolean hasChunkAt(Pos pos);

    default boolean isEmptyBlock(Pos pos) { return BlockInfo.get().isAir(getBlockState(pos)); }

    default boolean isWaterAt(Pos pos) { return Fluids.isWater(getFluidState(pos)); }

    /**
     * 상자(월드 좌표)에 걸친 엔티티 수 — 플레이어 포함, 관전자·블록 동작을 무시하는 엔티티 제외(압력판 getEntityCount·덫줄).
     * livingOnly 면 생물만(돌 압력판).
     */
    default int countTriggeringEntities(double x0, double y0, double z0, double x1, double y1, double z1, boolean livingOnly) { return 0; }

    /**
     * 압력판 판: 위와 같되 plate 가 null 이 아니면 센 엔티티마다 Paper 처럼 플레이어는 PlayerInteractEvent(PHYSICAL), 그 밖은 EntityInteractEvent 를 불러
     * 취소된 것은 세지 않는다. stopAtFirst 면 첫 취소 안 된 엔티티에서 멈춘다(일반 압력판), 아니면 모두 불러 센다(무게 압력판). 순서는 엔티티 목록 → 플레이어.
     */
    default int countTriggeringEntities(double x0, double y0, double z0, double x1, double y1, double z1, boolean livingOnly, Pos plate, int plateState, boolean stopAtFirst) {
        return countTriggeringEntities(x0, y0, z0, x1, y1, z1, livingOnly);
    }

    /** Level.getEntitiesOfClass(AbstractArrow, 상자) 의 첫 화살(없으면 null) — 화살로 눌리는 버튼. */
    default Object firstArrowIn(double x0, double y0, double z0, double x1, double y1, double z1) { return null; }

    /**
     * ComparatorBlock.getItemFrame + ItemFrame.getAnalogOutput: 그 칸 안에서 facing 쪽을 향한 아이템 액자가 정확히 하나일 때 그 신호
     * (빈 액자 0, 아니면 돌림 % 8 + 1). 하나가 아니면 Integer.MIN_VALUE(바닐라 null → MIN_VALUE).
     */
    default int itemFrameAnalogOutput(Pos pos, int facing) { return Integer.MIN_VALUE; }

    /** EntityGetter.isUnobstructed(null, shape): 건설을 막는 엔티티(관전자 제외)의 상자와 겹치지 않는가. shape 는 월드 좌표. */
    boolean isUnobstructed(Shape worldShape);

    /**
     * CollisionGetter.isUnobstructed(state, pos, ctx): 충돌 모양이 비었거나 엔티티와 겹치지 않으면. 문맥은 설치하는 행위자
     * (바닐라 BlockItem.canPlace: placementContext(player)) — 비계·가루눈은 빈 모양이라 몸 자리에도 놓인다.
     */
    default boolean isUnobstructed(int state, Pos pos, BlockActor collisionEntity) {
        Shape s = BlockBehaviors.of(state).getCollisionShape(state, this, pos, CollisionContext.placement(collisionEntity));
        return s.isEmpty() || isUnobstructed(s.move(pos.x(), pos.y(), pos.z()));
    }

    // ------------------------------------------------------------------ 쓰기(바닐라 플래그: Block.UPDATE_*)

    int UPDATE_NEIGHBORS = 1, UPDATE_CLIENTS = 2, UPDATE_INVISIBLE = 4, UPDATE_IMMEDIATE = 8, UPDATE_KNOWN_SHAPE = 16,
            UPDATE_SUPPRESS_DROPS = 32, UPDATE_MOVE_BY_PISTON = 64, UPDATE_NONE = 260, UPDATE_ALL = 3, UPDATE_ALL_IMMEDIATE = 11,
            UPDATE_LIMIT = 512;
    /** 레드스톤 선의 모양 갱신 건너뛰기 · 블록 엔티티를 지우기 전 부작용(내용물 쏟기 등) 건너뛰기 · 놓기 반응(onPlace) 건너뛰기. */
    int UPDATE_SKIP_SHAPE_UPDATE_ON_WIRE = 128, UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS = 256, UPDATE_SKIP_PLACE = 512, UPDATE_SKIP_ALL_SIDEEFFECTS = 816;

    boolean setBlock(Pos pos, int state, int flags, int recursionLeft);

    /** ServerLevel.updateNeighboursOnBlockSet: 반응 없이 놓은 칸의 이웃 알림을 나중에 한 번에(/setblock·/fill strict, /clone). */
    default void updateNeighboursOnBlockSet(Pos pos, int oldState) {
        int state = getBlockState(pos);
        var block = org.domi.furnace.server.block.B.block(state);
        if (org.domi.furnace.server.block.B.block(oldState) != block) BlockBehaviors.of(oldState).affectNeighborsAfterRemoval(oldState, this, pos, false);
        updateNeighborsAt(pos, block);
        if (BlockBehaviors.at(this, pos, state).hasAnalogOutputSignal(state)) updateNeighbourForOutputSignal(pos, block);
    }

    /** 뼛가루를 쓰는 동안 쓰기를 모으는 상자(Paper captureTreeGeneration). 없으면 null. */
    default BlockCapture blockCapture() { return null; }

    /** 기록 상자를 켜거나(null 이면 끈다) 한다. 지원하지 않는 레벨은 false(그러면 감싸지 않는다). */
    default boolean captureInto(BlockCapture capture) { return false; }

    default boolean setBlock(Pos pos, int state, int flags) { return setBlock(pos, state, flags, UPDATE_LIMIT); }

    default boolean setBlockAndUpdate(Pos pos, int state) { return setBlock(pos, state, UPDATE_ALL); }

    /** removeBlock: 그 자리 유체의 레거시 블록으로(3 | 이동 중이면 64). */
    default boolean removeBlock(Pos pos, boolean moving) {
        return setBlock(pos, Fluids.createLegacyBlock(getFluidState(pos)), UPDATE_ALL | (moving ? UPDATE_MOVE_BY_PISTON : 0));
    }

    boolean destroyBlock(Pos pos, boolean dropBlock, BlockActor breaker, int recursionLeft);

    default boolean destroyBlock(Pos pos, boolean dropBlock) { return destroyBlock(pos, dropBlock, null, UPDATE_LIMIT); }

    /** Level.destroyBlock(pos, drop, entity): 부순 쪽이 블록 행위자가 아닌 엔티티(투사체 등)일 때. 게임 이벤트 원인만 엔티티로 싣는다. */
    default boolean destroyBlockByEntity(Pos pos, boolean dropBlock, Object entity) { return destroyBlock(pos, dropBlock); }

    // ------------------------------------------------------------------ 이웃·모양 갱신

    default void updateNeighborsAt(Pos pos, int sourceBlock) {
        updateNeighborsAt(pos, sourceBlock, ExperimentalRedstoneUtils.initialOrientation(this, -1, -1));
    }

    /** orientation 은 레드스톤 실험 기능이 켜졌을 때만 있다(아니면 null — {@link ExperimentalRedstoneUtils}). */
    void updateNeighborsAt(Pos pos, int sourceBlock, Orientation orientation);

    void updateNeighborsAtExceptFromFacing(Pos pos, int sourceBlock, int skipDir, Orientation orientation);

    void neighborChanged(Pos pos, int sourceBlock, Orientation orientation);

    void neighborChanged(int state, Pos pos, int sourceBlock, Orientation orientation, boolean moved);

    void neighborShapeChanged(int dir, int neighborState, Pos pos, Pos neighborPos, int flags, int recursionLeft);

    default void blockUpdated(Pos pos, int block) { updateNeighborsAt(pos, block); }

    void updateNeighbourForOutputSignal(Pos pos, int block);

    // ------------------------------------------------------------------ 예약 틱

    void scheduleTick(Pos pos, int block, int delay, int priority);

    default void scheduleTick(Pos pos, int block, int delay) { scheduleTick(pos, block, delay, 0); }

    void scheduleFluidTick(Pos pos, int fluidType, int delay);

    boolean hasScheduledTick(Pos pos, int block);

    /** 지금 틱에 실행될 예약이 있는가(getBlockTicks().willTickThisTick). */
    boolean willTickThisTick(Pos pos, int block);

    // ------------------------------------------------------------------ 레드스톤(바닐라 SignalGetter)

    /** 바닐라 SignalGetter.getDirectSignal: 그 블록이 dir 쪽으로 내는 직접 신호. */
    default int getDirectSignal(Pos pos, int dir) {
        int s = getBlockState(pos);
        return BlockBehaviors.of(s).getDirectSignal(s, this, pos, dir);
    }

    /** 바닐라 getDirectSignalTo: 6방향 이웃의 직접 신호 최댓값(15 면 멈춘다). */
    default int getDirectSignalTo(Pos pos) {
        return directSignalTo(pos.x(), pos.y(), pos.z(), -1);
    }

    private int directSignalTo(int x, int y, int z, int mute) {
        int best = 0;
        for (int d : Dir.ALL) {
            int ax = x + Dir.DX[d], ay = y + Dir.DY[d], az = z + Dir.DZ[d];
            int s = getBlockState(ax, ay, az);
            BlockBehavior b = BlockBehaviors.of(s);
            if (!b.mayEmitSignal() || b.block == mute) continue;
            best = Math.max(best, b.getDirectSignal(s, this, new Pos(ax, ay, az), d));
            if (best >= 15) return best;
        }
        return best;
    }

    /** getSignal(pos, dir): 그 블록이 dir 쪽(이웃 쪽에서 본 방향)으로 내는 신호 — 전도체면 직접 신호 최댓값. */
    default int getSignal(Pos pos, int dir) {
        return signal(pos.x(), pos.y(), pos.z(), dir, -1);
    }

    /** mute(블록 번호, -1 이면 없음)인 블록은 신호를 내지 않는 것으로 친다. 신호를 못 내는 블록은 부르지 않고, 부를 때만 좌표 객체를 만든다. */
    private int signal(int x, int y, int z, int dir, int mute) {
        int s = getBlockState(x, y, z);
        BlockBehavior b = BlockBehaviors.of(s);
        int i = b.mayEmitSignal() && b.block != mute ? b.getSignal(s, this, new Pos(x, y, z), dir) : 0;
        return BlockInfo.get().redstoneConductor(s) ? Math.max(i, directSignalTo(x, y, z, mute)) : i;
    }

    default boolean hasSignal(Pos pos, int dir) { return getSignal(pos, dir) > 0; }

    default boolean hasNeighborSignal(Pos pos) {
        int x = pos.x(), y = pos.y(), z = pos.z();
        for (int d : Dir.ALL) if (signal(x + Dir.DX[d], y + Dir.DY[d], z + Dir.DZ[d], d, -1) > 0) return true;
        return false;
    }

    default int getBestNeighborSignal(Pos pos) { return getBestNeighborSignal(pos, -1); }

    /** 블록 mute 가 내는 신호를 뺀 최댓값(가루는 세기를 셀 때 가루끼리의 신호를 뺀다). */
    default int getBestNeighborSignal(Pos pos, int mute) {
        int best = 0, x = pos.x(), y = pos.y(), z = pos.z();
        for (int d : Dir.ALL) {
            int v = signal(x + Dir.DX[d], y + Dir.DY[d], z + Dir.DZ[d], d, mute);
            if (v >= 15) return 15;
            best = Math.max(best, v);
        }
        return best;
    }

    // ------------------------------------------------------------------ 효과(소리·레벨 이벤트·블록 이벤트·게임 이벤트)

    /** Level.playSound(except, pos, 소리, 분류, 크기, 높이) — 블록 가운데에서. */
    void playSound(BlockActor except, Pos pos, String sound, String source, float volume, float pitch);

    void playSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch);

    /** Level.playSeededSound: 소리 씨앗을 부르는 쪽이 정한다(노트 블록은 레벨 난수 nextLong). 구현이 없으면 씨앗 없이 낸다. */
    default void playSeededSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch, long seed) {
        playSound(except, x, y, z, sound, source, volume, pitch);
    }

    void levelEvent(BlockActor except, int type, Pos pos, int data);

    /**
     * ServerLevel.sendParticles(옵션, x,y,z, 개수, 퍼짐 dx,dy,dz, 속도): 주변(칸 가운데 32 미만) 플레이어에게 보내고 그 수를 돌려준다.
     * 위치 오프셋 난수는 클라이언트가 계산하므로 서버 난수를 쓰지 않는다. 입자를 모르는 레벨은 아무것도 보내지 않는다.
     */
    default int sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions p, double x, double y, double z,
            int count, double dx, double dy, double dz, double speed) { return 0; }

    /** ServerLevel.globalLevelEvent: globalSoundEvents 게임룰이면 모든 플레이어에게, 아니면 levelEvent. */
    default void globalLevelEvent(int type, Pos pos, int data) { levelEvent(null, type, pos, data); }

    void blockEvent(Pos pos, int block, int type, int data);

    /** 게임 이벤트(스컬크 감지 등) — 진동 체계가 들어오기 전까지는 기록만. */
    void gameEvent(String event, Pos pos, BlockActor source, int state);

    /** gameEvent 와 같되 출처가 엔티티(Entity·Player)일 수 있다. */
    default void gameEventFrom(String event, Pos pos, Object source, int state) {
        gameEvent(event, pos, source instanceof BlockActor a ? a : null, state);
    }

    // ------------------------------------------------------------------ 기타

    /**
     * Level.getRawBrightness(pos, skyDarken): max(하늘빛 - skyDarken, 블록빛).
     * TODO(빛): 빛 엔진 전까지 15(하늘이 보이는 바깥과 같은 값) — 어두운 지하에서만 바닐라와 달라진다.
     */
    default int getRawBrightness(Pos pos, int skyDarken) { return 15 - skyDarken; }

    /**
     * Level.skyDarken(updateSkyBrightness): 해 높이·비·천둥으로 정한 하늘빛 감소량(0..11).
     * 바닐라는 틱 머리에 한 번 계산해 두지만 같은 틱 안에서는 값이 같다.
     */
    default int skyDarken() { return skyDarken(rainLevel(), thunderLevel(), B.timeOfDay(this)); }

    /** skyDarken 의 계산(비 세기·천둥 세기·timeOfDay 로) — 레벨 없이(전역 스레드) 쓸 때. */
    static int skyDarken(float rain, float thunder, float timeOfDay) { return skyDarkenOf(rain, thunder * rain, timeOfDay); }

    /** updateSkyBrightness 의 식 그대로 — 인자는 getRainLevel(1.0F)·getThunderLevel(1.0F)(이미 비 세기가 곱해진 천둥 세기)·getTimeOfDay(1.0F). */
    static int skyDarkenOf(float rain, float thunder, float timeOfDay) {
        double d0 = 1.0 - rain * 5.0F / 16.0;
        double d1 = 1.0 - thunder * 5.0F / 16.0;
        double d2 = 0.5 + 2.0 * Math.clamp(Dir.cos(timeOfDay * (float) (Math.PI * 2)), -0.25, 0.25);
        return (int) ((1.0 - d2 * d0 * d1) * 11.0);
    }

    /** 숨은 블록이 부서질 때 좀벌레를 만든다(엔티티가 없는 레벨은 아무것도 안 한다). */
    default void spawnSilverfishAt(Pos pos) {}

    /** 거북알이 부화할 때 아기 거북 하나(나이 -24000, 집 = pos)를 만든다. index 는 알 번호. */
    default void spawnBabyTurtle(Pos pos, int index) {}

    /**
     * 개구리알이 부화할 때 올챙이 하나를 만든다(FrogspawnBlock.spawnTadpoles 의 한 번).
     * x·z 는 칸 좌표에 더할 오프셋, yRot 은 몸 방향. 올챙이는 persistenceRequired 다.
     */
    default void spawnTadpole(Pos pos, double xOffset, double zOffset, float yRot) {}

    /** 스니퍼 알이 부화할 때 아기 스니퍼를 칸 가운데(getCenter)에 만든다. yRot 은 몸 방향. */
    default void spawnBabySniffer(Pos pos, float yRot) {}

    /**
     * PiglinAi.angerNearbyPiglins: 플레이어 상자에서 16칸 안의 한가한 피글린을 그 플레이어에게 화나게 한다.
     * 엔티티가 없는 레벨·플레이어가 아닌 행위자는 아무것도 안 한다.
     */
    default void angerNearbyPiglins(BlockActor player, boolean requireLineOfSight) {}

    /** 호박 머리로 완성된 골렘을 만든다(눈 골렘 또는 플레이어가 만든 철 골렘). bottom 은 모양의 맨 아래 가운데 칸. */
    default boolean spawnGolem(boolean iron, Pos bottom, Runnable clear) { return false; }

    /**
     * 점화된 TNT 엔티티를 만든다(fuse < 0 이면 기본 80틱). 엔티티가 없는 레벨은 아무것도 안 한다.
     * why 는 켠 원인 사슬(원인 추적이 꺼져 있으면 null — plugin.Causes.tracking).
     */
    default void spawnPrimedTnt(Pos pos, BlockActor igniter, int fuse, org.domi.furnace.api.event.cause.CauseChain why) {}

    /** spawnPrimedTnt 와 같되 주인을 생물로 바로 준다(불붙은 투사체를 쏜 쪽, 폭발의 간접 원인). */
    default void spawnPrimedTntOwned(Pos pos, org.domi.furnace.server.entity.Targetable owner, int fuse, org.domi.furnace.api.event.cause.CauseChain why) {}

    /** FallingBlockEntity.fall(level, pos, state): 그 자리를 유체(없으면 공기)로 바꾸고 떨어지는 블록 엔티티를 만든다. 만든 엔티티(없으면 null). */
    default Object spawnFallingBlock(Pos pos, int state) { return null; }

    /** WitherSkullBlock.checkSpawn 성공: 위더를 (bottomCenter 칸 가운데, 높이 +0.55)에 무적 상태로 만든다. 줄이 x 축이면 axisX. */
    default boolean spawnWither(Pos bottomCenter, boolean axisX, Runnable clear) { return false; }

    /** 스폰 알: 그 종류 몹을 만든다(EntityType.spawn). 만들었으면 true. 몹이 없는 레벨은 false. */
    default boolean spawnMobFromEgg(String entityType, Pos pos, boolean snapToGround, boolean extendDown) { return false; }

    /** 스폰 이유를 지정하는 변형(발사기 = DISPENSER). 기본은 이유를 무시하고 위 메서드로. */
    default boolean spawnMobFromEgg(String entityType, Pos pos, boolean snapToGround, boolean extendDown,
            org.domi.furnace.server.entity.spawn.SpawnReason reason) { return spawnMobFromEgg(entityType, pos, snapToGround, extendDown); }

    /**
     * 아이템으로 놓는 몹(스폰 알): entityType.spawn(level, stack, player, …) — 아이템의 이름·entity_data 를 입힌다. player 가 null 이면 발사기.
     * 기본은 아이템을 무시한다.
     */
    default boolean spawnMobFromEgg(String entityType, Pos pos, boolean snapToGround, boolean extendDown,
            org.domi.furnace.server.entity.spawn.SpawnReason reason, org.domi.furnace.server.entity.ItemStack stack, BlockActor player) {
        return spawnMobFromEgg(entityType, pos, snapToGround, extendDown, reason);
    }

    /** LevelReader.getLightLevelDependentMagicValue(pos): f=밝기/15, g=f/(4-3f), lerp(ambientLight, g, 1.0F). */
    default float getLightLevelDependentMagicValue(Pos pos) {
        float f = (float) getMaxLocalRawBrightness(pos) / 15.0F;
        float g = f / (4.0F - 3.0F * f);
        return org.domi.furnace.server.entity.ai.control.Mth.lerp(dimensionType().ambientLight(), g, 1.0F);
    }

    /** LevelReader.getPathfindingCostFromLightLevels(pos) = getLightLevelDependentMagicValue(pos) - 0.5F. */
    default float getPathfindingCostFromLightLevels(Pos pos) { return getLightLevelDependentMagicValue(pos) - 0.5F; }

    /** LevelReader.getMaxLocalRawBrightness(pos) = getRawBrightness(pos, skyDarken). */
    default int getMaxLocalRawBrightness(Pos pos) { return getMaxLocalRawBrightness(pos, skyDarken()); }

    /** LevelReader.getMaxLocalRawBrightness(pos, amount): 월드 가로 ±3천만 밖은 15, 안은 getRawBrightness. */
    default int getMaxLocalRawBrightness(Pos pos, int skyDarken) {
        return pos.x() >= -30000000 && pos.z() >= -30000000 && pos.x() < 30000000 && pos.z() < 30000000 ? getRawBrightness(pos, skyDarken) : 15;
    }

    /** LevelAccessor.levelEvent(type, pos, data) = levelEvent(null, type, pos, data). */
    default void levelEvent(int type, Pos pos, int data) { levelEvent(null, type, pos, data); }

    /** Level.getBrightness(LightLayer.SKY, pos): 하늘빛. TODO(빛): 빛 엔진 전까지 15(하늘이 보이는 곳과 같은 값). */
    default int getSkyLight(Pos pos) { return 15; }

    /** Level.getBrightness(LightLayer.BLOCK, pos): 블록빛. TODO(빛): 빛 엔진 전까지 0(주변에 광원이 없는 곳과 같은 값). */
    default int getBlockLight(Pos pos) { return 0; }

    /** level.getBiome(pos).is(#태그). */
    default boolean biomeIs(Pos pos, String tag) { return false; }

    /** Level.isRainingAt(pos): 비가 오고, 하늘이 보이고, 그 바이옴이 비가 오는 곳. 기본 구현은 거짓(ChunkLevel 이 덮어쓴다). */
    default boolean isRainingAt(Pos pos) { return false; }

    // ------------------------------------------------------------------ 지형 생성 기능(묘목·뼛가루)

    /** registry 의 configured feature(없으면 null). 레지스트리에 없는 것과 미구현(supported()=false)을 구분한다. */
    default LevelFeature configuredFeature(String id) { return null; }

    /** registry 의 placed feature(없으면 null). */
    default LevelFeature placedFeature(String id) { return null; }

    /** 그 바이옴의 첫 꽃 feature 의 내부 placed feature(getFlowerFeatures().get(0).config().feature()). 없으면 null. */
    default LevelFeature biomeFlowerFeature(String biome, RandomSource random) { return null; }

    /**
     * ConfiguredFeature.place / PlacedFeature.place(level, generator, random, pos): 레벨 난수를 그대로 이어 쓰며 놓는다.
     * 미지원이면 false(아무것도 바꾸지 않음).
     */
    default boolean placeFeature(LevelFeature feature, Pos pos, RandomSource random) { return false; }

    /** placeFeature 에 "적용 전 확인" 을 붙인다: gate 는 쓴 칸 {x,y,z,상태} 를 받아 고친 목록(null=취소, 아무것도 안 놓고 false)을 돌려준다. */
    default boolean placeFeature(LevelFeature feature, Pos pos, RandomSource random, java.util.function.UnaryOperator<java.util.List<long[]>> gate) {
        return placeFeature(feature, pos, random);
    }

    /** Level.getBiome(pos) 의 바이옴 id(확대 지터 포함). 모르면 null. */
    default String biomeAt(int x, int y, int z) { return null; }

    RandomSource random();

    /** 레드스톤 횃불 과열 기록(바닐라 RedstoneTorchBlock.RECENT_TOGGLES 의 이 레벨 몫). 이 레벨을 가진 스레드만 쓴다. */
    RedstoneTorchToggles redstoneTorchToggles();

    long gameTime();

    long dayTime();

    boolean isRaining();

    boolean isThundering();

    /** Level.getRainLevel(1.0F). */
    default float rainLevel() { return isRaining() ? 1f : 0f; }

    /** 천둥 세기(비 세기를 곱하기 전). */
    default float thunderLevel() { return isThundering() ? 1f : 0f; }

    /** 게임룰 값(불리언). */
    boolean gameRule(String name);

    /** ServerLevel.anyPlayerCloseEnoughForSpawning: 관전자 아닌 플레이어가 이 칸의 청크 가까이(8청크 안, 청크 가운데에서 128블록 안) 있는가. */
    default boolean anyPlayerCloseEnoughForSpawning(Pos pos) { return true; }

    int gameRuleInt(String name);

    /** 0 평화 .. 3 어려움. */
    int difficulty();

    /** 차원 id(minecraft:overworld …). */
    String dimension();

    /** 이 레벨의 차원 타입. 기본: 차원 키가 바닐라 세 차원이면 그 타입, 아니면 오버월드(서버 레벨은 실제 타입). */
    default org.domi.furnace.server.world.DimensionType dimensionType() {
        var t = org.domi.furnace.server.world.DimensionType.byLevelKey(dimension());
        return t != null ? t : org.domi.furnace.server.world.DimensionType.OVERWORLD;
    }

    /** 플러그인 이벤트 입구(서버 레벨만 실제 구현, 나머지는 모두 허용). */
    default org.domi.furnace.server.plugin.GameEvents gameEvents() { return org.domi.furnace.server.plugin.GameEvents.NONE; }

    /** 이 월드의 furnace.yml 값(미리 푼 한 벌 — 배열 읽기). 서버 밖 레벨은 기본값. */
    default org.domi.furnace.server.config.game.GameValues game() { return org.domi.furnace.server.config.game.GameValues.DEFAULT; }

    boolean ultraWarm();

    /** dimensionType().hasSkyLight(). */
    default boolean hasSkyLight() { return true; }

    /** 월드 보더 안인가(isWithinBounds). */
    boolean withinBorder(Pos pos);

    /** Level.getHeight(WORLD_SURFACE, x, z): 가장 높은 블록 바로 위 y. 높이 지도가 없는 레벨은 상한. */
    default int worldSurfaceHeight(int x, int z) { return maxBuildHeight(); }

    /**
     * Block.pushEntitiesUp(from, to, level, pos): from → to 로 바뀌며 새로 생긴 충돌 부분에 걸친 엔티티를 그 위로 올린다. to 를 돌려준다.
     * 엔티티가 없는 레벨(월드 생성 등)은 아무것도 하지 않는다.
     */
    default int pushEntitiesUp(int from, int to, Pos pos) { return to; }

    /** ChestBlock.isCatSittingOnChest: 상자 위 칸(x,y+1,z ~ x+1,y+2,z+1)에 앉은 자세인 고양이가 있는가. 엔티티 없는 레벨은 false. */
    default boolean isCatSittingAbove(Pos chestPos) { return false; }

    /** 상자와 겹치는 플레이어들(Level.getEntitiesOfClass(Player.class, box) 의 플레이어 쪽). 플레이어가 없는 레벨은 아무도 없다. */
    default void forEachPlayerIn(org.domi.furnace.server.entity.AABB box, java.util.function.Consumer<org.domi.furnace.server.entity.Player> c) {}

    /** 블록 엔티티(없으면 null — 블록 엔티티 체계가 들어오기 전에는 상자만). */
    Object getBlockEntity(Pos pos);

    /** 클라이언트에 보낼 그 칸의 상태(다른 모양으로 보이는 사용자 블록이면 그 모양 — 되돌려 보내기 패킷용). */
    default int clientBlockState(Pos pos) { return CustomBlockHooks.clientState(this, pos, getBlockState(pos)); }

    /** 그 칸의 사용자 블록 표시(공개 API CustomBlocks), 없거나 이 레벨이 표시를 들지 않으면 null. */
    default CustomBlockEntry customBlockAt(Pos pos) { return null; }

    /**
     * state 를 쓰면서 그 칸에 사용자 블록 표시 entry 를 단다 — 표시는 칸을 쓴 바로 뒤, 놓기 반응·이웃 갱신보다 먼저 달린다. 칸이 이미 state 면 표시만 단다.
     * 달았으면 true. 표시를 들지 않는 레벨은 false.
     */
    default boolean setCustomBlock(Pos pos, int state, CustomBlockEntry entry, int flags) { return false; }

    /** ContainerOpenersCounter.getEntitiesOfClass(Player, 칸 상자 ± radius): 그 용기를 연 창을 가진 플레이어 수. */
    default int countContainerOpeners(Pos pos, double radius, Object container, java.util.function.DoubleConsumer ranges) { return 0; }

    /** Level.blockEntityChanged: 그 칸의 청크를 저장 대상으로. */
    default void blockEntityChanged(Pos pos) {}

    /** Level.setBlockEntity: 그 칸 상태가 블록 엔티티를 가질 때만 둔다(틱 받는 종류면 틱 목록에). */
    default void setBlockEntity(org.domi.furnace.server.block.entity.BlockEntity be) {}

    /** ServerLevel.isHandlingTick: 예약 틱(블록·유체)을 돌리는 중인가. */
    default boolean isHandlingTick() { return false; }

    void removeBlockEntity(Pos pos);

    /** Level.sendBlockUpdated(pos, old, new, flags): 그 칸을 변경 방송 대상으로(상태가 같아도 블록 갱신·블록 엔티티 데이터를 다시 보낸다). */
    default void sendBlockUpdated(Pos pos) {}

    /** Level.getPlayerByUUID: 이 레벨의 접속 중인 플레이어(없으면 null). */
    default org.domi.furnace.server.entity.Player playerByUuid(java.util.UUID uuid) { return null; }

    /**
     * SignBlockEntity.executeClickCommandsIfPresent 의 명령 실행: 권한 2, 위치 = 칸 가운데, 이름 = 플레이어(없으면 "Sign").
     * 명령은 전역 스레드에서 돈다(바닐라는 그 자리에서 바로 실행). 서버가 없는 레벨은 아무것도 안 한다.
     */
    default void runSignCommand(BlockActor player, Pos pos, String command) {}

    /**
     * 면(front)을 아는 표지판 클릭 명령. 플러그인이 명령 전처리 이벤트를 취소해 돌리지 않았으면 false(Paper: 이때 executeClickCommandsIfPresent 도 false 로 끝난다).
     * 기본은 면을 모르는 {@link #runSignCommand(BlockActor, Pos, String)} 로 넘기고 true.
     */
    default boolean runSignCommand(BlockActor player, Pos pos, boolean front, String command) {
        runSignCommand(player, pos, command);
        return true;
    }

    /**
     * SignBlockEntity.loadLine: 레벨에 놓인 표지판이 글을 읽을 때 줄마다 ComponentUtils.updateForEntity(표지판 소스(플레이어 없음·권한 2·칸 가운데), 줄, null)
     * 로 푼다(선택자·점수·NBT). 명령 오류면 원래 줄. 서버가 없는 레벨은 그대로.
     * 결과는 apply(그 칸의 주인 레벨, 풀린 줄들)로 받는다 — 다른 region 의 엔티티를 찾지 않으면 그 자리에서, 찾으면 끝난 뒤 그 칸의 주인 스레드에서.
     */
    default void resolveSignLines(Pos pos, java.util.List<org.domi.furnace.api.text.Text> lines,
                                  java.util.function.BiConsumer<BlockLevel, java.util.List<org.domi.furnace.api.text.Text>> apply) {
        apply.accept(this, lines);
    }

    /**
     * 독서대의 setBook/load: 서명된 책 쪽의 선택자·점수·NBT 글을 독서대 소스(플레이어 없음·권한 2·칸 가운데)로 푼다(WrittenBookItem.resolveBookComponents).
     * 서버가 없는 레벨은 그대로. 결과는 apply(그 칸의 주인 레벨, 풀린 책)로 — 다른 region 의 엔티티를 찾지 않으면 그 자리에서, 찾으면 끝난 뒤 주인 스레드에서.
     */
    default void resolveLecternBook(Pos pos, org.domi.furnace.server.entity.ItemStack book,
                                    java.util.function.BiConsumer<BlockLevel, org.domi.furnace.server.entity.ItemStack> apply) {
        apply.accept(this, book);
    }

    /**
     * 그 칸을 소유한 region 스레드에서 task 를 돌린다(이미 그 스레드면 바로, 아니면 큐로). 주인 region 이 없으면(청크 내려감) 버린다.
     * task 에는 그때 그 칸을 다루는 레벨이 온다(region 이 합쳐지면 처음 레벨과 다를 수 있다). 기본 구현은 바로 실행(시험·단독 레벨).
     */
    default void runOnOwner(Pos pos, java.util.function.Consumer<BlockLevel> task) { task.accept(this); }

    /** server.properties enable-command-block. */
    default boolean commandBlockEnabled() { return false; }

    /**
     * 명령 블록이 방금 보낸 명령의 결과를 이 틱 안에서 기다린다(이 레벨 스레드에서). 기다리는 동안 명령이 이 레벨에 보낸 작업을 돌리므로
     * 결과 콜백(runOnOwner)도 그 안에서 불릴 수 있다. done 이 참이 되면 참, 이번 틱 예산을 넘기면 거짓. 기본은 기다리지 않는다.
     */
    default boolean awaitCommand(java.util.function.BooleanSupplier done) { return done.getAsBoolean(); }

    /** 명령 블록 명령 실행(LevelServices.runBlockCommand). done 은 어느 스레드에서든 불린다. */
    default void runBlockCommand(BlockCommandSink sink, String command, java.util.function.IntConsumer done) { done.accept(0); }

    /** 행위자에게 액션바 메시지(예: build.tooHigh). */
    void sendActionBar(BlockActor actor, org.domi.furnace.api.text.Text text);

    /** 블록에서 아이템 떨구기(Block.popResource) — 아이템 엔티티를 만든다. */
    void popResource(Pos pos, ItemStack stack);

    /** Containers.dropContents(level, pos, container): 칸마다 dropItemStack(빈 칸도 위치 난수 3번), 칸은 비운다. */
    default void dropContents(Pos pos, ItemStack[] items) {}

    /**
     * Paper Level.captureDrops: 켜 두면 월드에 들어가려는 아이템 엔티티(스폰 이벤트 앞)를 목록에 모으기만 한다. 앞의 목록을 돌려준다(끄려면 null).
     * 플레이어가 블록을 부술 때 BlockDropItemEvent 를 위해 쓴다(소유 스레드 전용).
     */
    default java.util.List<org.domi.furnace.server.entity.ItemEntity> setCaptureDrops(java.util.List<org.domi.furnace.server.entity.ItemEntity> list) { return null; }

    /** 모아 둔 아이템 엔티티를 이제 월드에 넣는다(스폰 이벤트 포함, 모으기가 꺼진 뒤에만 부른다). */
    default void addCapturedDrop(org.domi.furnace.server.entity.ItemEntity e) {}

    /** 아이템 엔티티 하나를 그 자리에 만든다(기본 줍기 지연, 난수 소비 없음 — 위치는 부르는 쪽이 정한다). */
    default void spawnItemEntity(double x, double y, double z, ItemStack stack) {}

    /** Containers.dropItemStack(level, x, y, z, stack): 칸 안 임의 위치에서 쪼개 떨군다(위치·속도 난수는 레벨 난수). */
    default void dropItemStack(double x, double y, double z, ItemStack stack) {}

    /** 열지 않은 전리품 상자를 먼저 채운다(RandomizableContainer.getItem 의 unpackLootTable(null)). */
    default void unpackContainerLoot(Object container) {}

    /** Paper unpackLootTable(player, true): 표를 반드시 지우며 푼다(플레이어가 셜커 상자를 부술 때 — 아이템에 다시 채우기 기록이 남지 않게). */
    default void unpackContainerLootForced(Object container) { unpackContainerLoot(container); }

    /** 서버 레시피 매니저(org.domi.furnace.server.recipe.RecipeManager, 없으면 null). */
    default Object recipes() { return null; }

    /** Block.popResourceFromFace(level, pos, dir, stack). */
    void popResourceFromFace(Pos pos, int dir, ItemStack stack);

    // ------------------------------------------------------------------ 드롭(바닐라 Block.dropResources·getDrops·popExperience)

    /** 그 블록의 전리품 표(BLOCK 문맥) 결과 — origin 은 칸 가운데. explosionRadius 가 null 이면 폭발 아님. blockEntity 는 collectComponents(없으면 null). */
    default java.util.List<ItemStack> lootDrops(String lootTable, int state, Pos pos, BlockActor entity, ItemStack tool, Float explosionRadius,
                                                java.util.Map<String, Object> blockEntity) {
        return java.util.List.of();
    }

    /** Block.dropResources(state, level, pos, blockEntity, entity, tool): 드롭을 하나씩 popResource 한 뒤 spawnAfterBreak(…, true). */
    default void dropResources(int state, Pos pos, Object blockEntity, BlockActor entity, ItemStack tool) {
        dropResources(state, pos, blockEntity, entity, tool, true);
    }

    /** Paper Block.dropResources(…, dropExperience): spawnAfterBreak 에 dropExperience 를 그대로 넘긴다. */
    default void dropResources(int state, Pos pos, Object blockEntity, BlockActor entity, ItemStack tool, boolean dropExperience) {
        BlockBehavior b = BlockBehaviors.at(this, pos, state);
        for (ItemStack s : b.getDrops(state, this, pos, blockEntity, entity, tool)) popResource(pos, s);
        b.spawnAfterBreak(state, this, pos, tool, dropExperience);
    }

    /**
     * Paper Block.dropResources(state, level, pos, blockEntity, source): 물이 흘러들거나 피스톤이 밀어 부술 때.
     * 드롭 목록 → 경험치 표본(getExpDrop) → BlockBreakBlockEvent → 드롭 놓기 → spawnAfterBreak(…, false) → popExperience.
     */
    default void dropResourcesFromSource(int state, Pos pos, Object blockEntity, Pos source) {
        BlockBehavior b = BlockBehaviors.at(this, pos, state);
        java.util.List<ItemStack> drops = new java.util.ArrayList<>(b.getDrops(state, this, pos, blockEntity, null, ItemStack.EMPTY));
        int exp = b.expDrop(state, this, pos, ItemStack.EMPTY);
        org.domi.furnace.server.plugin.GameEvents ge = gameEvents();
        if (ge.wantsBlockBreakBlock()) exp = ge.blockBreakBlock(dimension(), pos, source, drops, exp);
        for (ItemStack s : drops) popResource(pos, s);
        b.spawnAfterBreak(state, this, pos, ItemStack.EMPTY, false);
        if (exp > 0) popExperience(pos, exp);
    }

    /** Block.dropResources(state, level, pos). */
    default void dropResources(int state, Pos pos) { dropResources(state, pos, null, null, ItemStack.EMPTY); }

    /** Block.popExperience: doTileDrops 이면 경험치 구슬(ExperienceOrb.award). 구슬은 자기 난수만 쓴다. */
    default void popExperience(Pos pos, int amount) { popExperience(pos, amount, experienceTrigger()); }

    /** 지금 블록을 부수는 플레이어(Paper 가 플레이어 파괴 구슬에 원인으로 붙이는 엔티티) — 그 밖에는 null. */
    default java.util.UUID experienceTrigger() { return null; }

    /** 플레이어 파괴 동안만 원인을 걸어 둔다(소유 스레드 전용). 앞의 값을 돌려준다. */
    default java.util.UUID setExperienceTrigger(java.util.UUID trigger) { return null; }

    /** Paper popExperience(level, pos, amount, entity): 구슬 까닭 BLOCK_BREAK, 원인은 부순 엔티티(없으면 null). */
    default void popExperience(Pos pos, int amount, java.util.UUID trigger) {}

    /** ExperienceOrb.award(level, 위치, amount). */
    default void awardExperience(double x, double y, double z, int amount) { awardExperience(x, y, z, amount, null, null, null); }

    /** Paper ExperienceOrb.award(level, 위치, amount, reason, trigger, source) — 까닭은 ExperienceOrb 의 이름 상수. */
    default void awardExperience(double x, double y, double z, int amount, String reason, java.util.UUID trigger, java.util.UUID source) {}

    /** ServerLevel.destroyBlockProgress: 부수는 사람을 뺀 32칸 안 플레이어에게 금 가는 단계(0..9, 그 밖이면 지움). */
    default void destroyBlockProgress(int breakerId, Pos pos, int progress) {}
}
