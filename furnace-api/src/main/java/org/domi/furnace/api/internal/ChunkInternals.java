// 청크 내부 읽기 다리(N2a). Bukkit·Paper 호환 계층의 NMS 청크 shim(LevelChunk·LevelChunkSection·PalettedContainer·Heightmap)이
// 서버 청크를 "보기"로 읽는 길이다. 블록 상태 번호(BlockTypes.stateId 와 같은 번호)와 바이옴 레지스트리 번호 단위로 다룬다.
//
// 불안정한 내부 다리다(Internals 와 같은 등급, 호환 계층 전용). 일반 플러그인은 World·Block API 를 쓴다.
// 쓰기는 두 가지다.
//   단일 칸 쓰기 둘: 바닐라 Level.setBlock(플래그·깊이 그대로)과 LevelChunk.setBlockState
//   N2b-2 의 주인 스레드 원시 쓰기: 섹션 칸, 바이옴 칸, 바닐라 개수, 하이트맵
package org.domi.furnace.api.internal;

import java.util.List;
import org.domi.furnace.api.world.World;

/**
 * 청크 섹션·하이트맵·바이옴의 번호 단위 읽기.
 *
 * <p>"Now" 가 붙은 메서드는 그 청크를 가진 region 스레드(전역 빌림 구간 포함)에서만 부를 수 있다.
 * 아니면 {@link org.domi.furnace.api.concurrent.ThreadOwnershipException} 을 던진다.
 *
 * <p>청크가 로드돼 있지 않으면 표시값(null·-1·{@link Integer#MIN_VALUE})을 돌려줄 뿐, 청크를 만들거나 불러오지 않는다.
 * 섹션 번호는 0 이 맨 아래 섹션이다(바닐라 getSectionIndex).
 */
public interface ChunkInternals {

    /** 그 차원의 가장 낮은 블록 y(바닐라 getMinBuildHeight). 아무 스레드. */
    int minY(World world);

    /** 그 차원의 높이(블록 수, 바닐라 getHeight). 아무 스레드. */
    int height(World world);

    /** 지금 로드돼 있는가(최근 값). 아무 스레드. */
    boolean isLoaded(World world, int chunkX, int chunkZ);

    /** 지금 스레드가 그 청크를 가진 region 스레드인가(전역 빌림 구간이면 빌려 본다). 아무 스레드. */
    boolean ownsChunk(World world, int chunkX, int chunkZ);

    /**
     * 그 청크의 살아 있는 엔티티(플레이어 포함). 아무 스레드 — Paper 의 {@code Chunk#getEntities}·{@code ChunkEntitySlices} 는 비동기에서도 읽는다.
     * region 스레드·전역 빌림 구간이면 {@link World#entitiesInChunkNow} 와 같고, 그 밖의 스레드는 기다리지 않고 색인의 그 순간 사본을 돌려준다.
     */
    List<org.domi.furnace.api.entity.Entity> entitiesInChunkAnyThread(World world, int chunkX, int chunkZ);

    /** 상자와 겹치는 엔티티. 아무 스레드 — Paper 의 NMS {@code Level#getEntities} 는 비동기에서도 읽는다. 스레드 규칙은 위와 같다. */
    List<org.domi.furnace.api.entity.Entity> entitiesInBoxAnyThread(World world, org.domi.furnace.api.world.Aabb box);

    /** 그 칸의 블록 상태 번호. 높이 밖은 공기(0)를 돌려주지 않으므로 요청하지 말 것. 높이 밖은 부르는 쪽이 거른다. 로드돼 있지 않으면 -1. */
    int stateIdNow(World world, int x, int y, int z);

    /** 섹션의 블록 상태 번호 4096개(YZX, 새 배열). 로드돼 있지 않으면 null. */
    int[] sectionStatesNow(World world, int chunkX, int sectionIndex, int chunkZ);

    /**
     * T-209: 섹션 블록 저장소의 사본({@link PackedStates}, 서버 배치 그대로). 주인 스레드 전용. 로드돼 있지 않거나 펼친 배열이 열려 있으면 null —
     * 그때는 {@link #sectionStatesNow}.
     */
    default PackedStates sectionStatesPackedNow(World world, int chunkX, int sectionIndex, int chunkZ) { return null; }

    /**
     * T-209: 섹션 블록 저장소(팔레트 + 묶인 칸 배열)를 서버 배치 그대로 — 팔레트 항목 순서·쓰이지 않는 옛 항목·비트 수까지. 서버 저장소는 바닐라
     * {@code PalettedContainer} 포팅이라(단일 값 0 비트 → 간접 4~8 비트 → 직접, 묶는 배치 같음) 바닐라가 읽을 수 있는 꼴이다 — 단 비트가 커질 때 바닐라는
     * 칸 순서대로 다시 매겨 옛 항목을 버리고(copyFrom) 서버는 옛 순서·옛 항목을 그대로 두어 팔레트가 다를 수 있다(칸 값은 같다). 호환 계층이 칸 4096개를 펼치지 않고
     * {@code PalettedContainer.data} 를 만든다. 칸 순서는 YZX, 묶는 배치는 바닐라 SimpleBitStorage 와 같다(한 long 에 64/bits 개, long 경계를 넘지 않음).
     * 불변 사본이라 아무 스레드나 읽는다.
     */
    interface PackedStates {
        /** 칸당 비트 수. 0 이면 모든 칸이 {@code paletteValue(0)}. */
        int bits();

        /** 팔레트 항목 수(쓰이지 않는 옛 항목 포함 — 같은 비트 수 안에서는 바닐라처럼 줄지 않고, 비트가 커져도 서버는 옛 항목을 남긴다). 직접 저장(칸에 상태 번호 그대로)이면 -1, 0 비트면 1. */
        int paletteSize();

        /** 팔레트 i 번째 상태 번호(i &lt; paletteSize()). */
        int paletteValue(int i);

        /** 묶인 칸 배열의 새 사본(부른 쪽이 고쳐도 된다). 0 비트면 빈 배열. */
        long[] rawCopy();
    }

    /**
     * 섹션의 공기 아닌 칸 수(air·cave_air·void_air 는 공기). 0 인지(바닐라 hasOnlyAir)는 바닐라와 같다.
     * 다만 값은 바닐라 nonEmptyBlockCount 와 다를 수 있다(바닐라는 유체 있는 칸을 한 번 더 센다). 로드돼 있지 않으면 -1.
     */
    int sectionNonAirNow(World world, int chunkX, int sectionIndex, int chunkZ);

    /** 섹션에 무작위 틱 받는 칸(블록 또는 그 유체)이 있는가(바닐라 isRandomlyTicking). 로드돼 있지 않으면 false. */
    boolean sectionRandomlyTickingNow(World world, int chunkX, int sectionIndex, int chunkZ);

    /**
     * 섹션의 바닐라 무작위 틱 판정을 비트로 나눠 돌려준다. 비트 1 은 isRandomlyTickingBlocks(tickingBlockCount > 0),
     * 비트 2 는 isRandomlyTickingFluids(tickingFluidCount > 0)다. 칸 쓰기로 놓은 물도 센다(바닐라 그대로). 로드돼 있지 않으면 0.
     */
    int sectionRandomTickingPartsNow(World world, int chunkX, int sectionIndex, int chunkZ);

    /** 섹션의 바이옴 레지스트리 번호 64개(4×4×4, YZX). 로드돼 있지 않으면 null. */
    int[] sectionBiomesNow(World world, int chunkX, int sectionIndex, int chunkZ);

    /**
     * 그 블록 상태가 무작위 틱을 받는가(바닐라 BlockState.isRandomlyTicking). 블록 자체만 보고 유체 쪽은 제외한다. 모르는 번호면 false. 아무 스레드(고정 표).
     */
    boolean stateRandomlyTicking(int stateId);

    /**
     * 로드된 청크의 "이번 로드"를 나타내는 불투명 객체. 같은 로드 동안에는 같은 객체이고, 내렸다 다시 올리면 다른 객체다. 로드돼 있지 않으면 null. 아무 스레드.
     *
     * <p>호환 계층이 청크 shim 의 정체성을 바닐라처럼 로드 동안 하나로 묶는 데 쓴다(N2b). 청크 객체가 아닌 전용 표시라서 쥐고 있어도 청크를 붙잡지 않는다.
     * 청크를 재생성해도 표시는 이어받는다(Paper 는 재생성해도 같은 LevelChunk 다).
     */
    Object loadedChunkToken(World world, int chunkX, int chunkZ);

    /** 바이옴 레지스트리의 키 목록(번호 순, 데이터 팩 바이옴 포함). 아무 스레드. */
    List<String> biomeKeys();

    /**
     * 바닐라 Level#getUncachedNoiseBiome: 월드 생성기가 그 quart 칸에 정하는 바이옴 번호({@link #biomeKeys()} 순 — 청크에 저장된 값이 아니다).
     * 아무 스레드. 바이옴 원천이 없는 생성기면 UnsupportedOperationException.
     */
    default int noiseBiome(World world, int quartX, int quartY, int quartZ) { throw new UnsupportedOperationException("noiseBiome"); }

    /** 플러그인이 바꾸기 전의 바닐라 바이옴 원천이 그 quart 칸에 정하는 바이옴 번호. */
    default int vanillaNoiseBiome(World world, int quartX, int quartY, int quartZ) { throw new UnsupportedOperationException("vanillaNoiseBiome"); }

    /** 바닐라 바이옴 원천이 낼 수 있는 바이옴 번호. */
    default java.util.Set<Integer> vanillaBiomeIds(World world) { throw new UnsupportedOperationException("vanillaBiomeIds"); }

    /**
     * 하이트맵의 첫 빈 칸 y(바닐라 Heightmap.getFirstAvailable, 곧 가장 높은 해당 블록 y + 1).
     * heightmap 은 바닐라 직렬화 키(WORLD_SURFACE·OCEAN_FLOOR·MOTION_BLOCKING·MOTION_BLOCKING_NO_LEAVES)다.
     * 로드돼 있지 않으면 {@link Integer#MIN_VALUE}, 모르는 키면 IllegalArgumentException.
     */
    int firstAvailableNow(World world, String heightmap, int x, int z);

    /**
     * 청크 홀더의 단계(바닐라 LevelChunk.getFullStatus — 티켓 레벨): 0 INACCESSIBLE, 1 FULL, 2 BLOCK_TICKING, 3 ENTITY_TICKING. 로드돼 있지 않으면 -1.
     * 바닐라 티켓 규칙의 값이다(Paper 는 플레이어 티켓을 시뮬레이션 거리로 걸어 다를 수 있다 — T-204 설계 4장).
     */
    int fullChunkStatusNow(World world, int chunkX, int chunkZ);

    /** 청크를 저장 대상으로 표시한다(바닐라 setUnsaved(true)). 로드돼 있지 않으면 false. */
    boolean markUnsavedNow(World world, int chunkX, int chunkZ);

    /**
     * 바닐라 Level.setBlock(pos, state, flags, maxUpdateDepth) 그대로 동작한다.
     * 플래그 1·2·16·32·64 와 남은 깊이를 따르고, 클라이언트 알림은 틱 끝에 모아 보내며, 길찾기·POI 갱신까지 한다.
     * 바뀌었으면 true, 높이 밖이거나 로드돼 있지 않거나 같은 상태면 false.
     */
    boolean setBlockNow(World world, int x, int y, int z, int stateId, int flags, int maxUpdateDepth);

    /** {@link #blockCollisionsNow} 의 칸 하나 — 칸 좌표·상태 번호·월드 좌표로 옮긴 그 칸 충돌 모양의 상자들(6개씩, 겹치지 않는 꼴). false 를 돌려주면 멈춘다. */
    @FunctionalInterface
    interface BlockCollisionSink {
        boolean accept(int x, int y, int z, int state, double[] boxes);
    }

    /**
     * 상자(box = {minX, minY, minZ, maxX, maxY, maxZ})와 겹칠 수 있는 블록 충돌 모양 — 서버 엔티티 이동이 쓰는 같은 수집(바닐라 {@code BlockCollisions} 의 칸·차례·문맥:
     * entity 가 있으면 그 엔티티 기준(비계·가루눈·액체 위 서기), null 이면 빈 문맥). 겹침 판정은 서버(바닐라) 것이라 부르는 쪽이 자기 기준으로 다시 거른다.
     * 상자가 걸친 청크 가운데 불러오지 않은 것은 그 칸들을 건너뛰고 청크 좌표({@code ChunkPos.asLong} 꼴)를 unloaded 에 먼저 넘긴다(z 바깥·x 안쪽 차례).
     * 상자 최소 구석 칸의 주인 스레드에서.
     */
    default void blockCollisionsNow(World world, org.domi.furnace.api.entity.Entity entity, double[] box, BlockCollisionSink sink,
                                    java.util.function.LongConsumer unloaded) {
        throw new UnsupportedOperationException("blockCollisionsNow");
    }

    /**
     * 상자와 겹치는 엔티티 가운데 self 와 부딪히는 것 — 관전자 아님, self 가 null 이면 {@code canBeCollidedWith}, 아니면 {@code self.canCollideWith}(서버 getEntityCollisions 와
     * 같은 조건·차례, 플레이어는 뒤). 상자는 넓히거나 좁히지 않는다(부르는 쪽이 정한다). self 는 빼고 센다. 상자 최소 구석 칸의 주인 스레드에서.
     */
    default List<org.domi.furnace.api.entity.Entity> entityCollidersNow(World world, org.domi.furnace.api.entity.Entity self, double[] box) {
        throw new UnsupportedOperationException("entityCollidersNow");
    }

    /**
     * 그 칸을 가진 region 의 습격 가운데 중심이 distSqr(거리 제곱) 안인 활성 습격 중 가장 가까운 것(바닐라 Raids#getNearbyRaid), 없으면 null.
     * 소유 스레드에서만(아니면 ThreadOwnershipException).
     */
    default org.domi.furnace.api.world.RaidInfo raidNearNow(World world, int x, int y, int z, int distSqr) {
        throw new UnsupportedOperationException("raidNearNow");
    }

    /**
     * 서버 습격의 바닐라 메서드 하나(12-22, 설계 docs/compat/entity-kind-fields-2026-12-22.md 습격). op 는 바닐라 메서드 이름: tick·updateBossbar·updatePlayers·updateRaiders·
     * moveRaidCenterToNearbyVillageSection·shouldSpawnGroup·save·removeLeader(wave)·getValidSpawnPos()·findRandomSpawnPos(n)·spawnGroup(pos)·playSound(pos)·setCenter(pos)·
     * setLeader(wave, raider)·addWaveMob(wave, raider, flag)·joinRaid(wave, raider, pos, flag)·removeFromRaid(raider, flag). 안 쓰는 칸은 0·null·false.
     */
    record RaidCall(String op, int wave, int n, java.util.UUID raider, org.domi.furnace.api.world.BlockPos pos, boolean flag) {
        public RaidCall { java.util.Objects.requireNonNull(op, "op"); }

        public RaidCall(String op) { this(op, 0, 0, null, null, false); }
    }

    /**
     * {@link RaidCall} 하나를 그 습격의 소유 스레드({@code World.editRaidNow} 콜백 안)에서. 돌려줌: save 는 NbtCompound, 위치 찾기는 API BlockPos(없으면 null), shouldSpawnGroup·addWaveMob 은
     * Boolean, 나머지 null. 습격자가 이 region 에 없거나 옮길 중심이 다른 region 이면 IllegalArgumentException.
     */
    default Object raidCallNow(org.domi.furnace.api.world.RaidAccess raid, RaidCall call) { throw new UnsupportedOperationException("raidCallNow"); }

    /**
     * 습격 목록에 없는 습격 하나(바닐라 {@code new Raid(id, level, center)} 와, tag 가 있으면 {@code new Raid(level, tag)} — 그때 id·center 는 태그의 것). 중심 칸의 소유 스레드에서.
     * view 는 {@link #raiderOutsideRaidNow} 가 돌려줄 호환 객체를 담는 그릇이다. 돌려준 것은 {@link #raidOutsideEditNow} 에만 쓴다. 그 칸에 region 이 없으면 IllegalStateException.
     */
    default Object raidOutsideNow(World world, int id, org.domi.furnace.api.world.BlockPos center, org.domi.furnace.api.nbt.NbtCompound tag, java.util.concurrent.atomic.AtomicReference<Object> view) {
        throw new UnsupportedOperationException("raidOutsideNow");
    }

    /** {@link #raidOutsideNow} 가 만든 습격을 읽고 고친다. 지금 중심 칸의 소유 스레드에서(아니면 ThreadOwnershipException). */
    default void raidOutsideEditNow(World world, Object raid, java.util.function.Consumer<org.domi.furnace.api.world.RaidAccess> edit) {
        throw new UnsupportedOperationException("raidOutsideEditNow");
    }

    /** 그 습격자가 {@link #raidOutsideNow} 로 만든 습격에 들어 있으면 그 습격의 view 값, 아니면 null. 습격자의 소유 스레드에서. */
    default Object raiderOutsideRaidNow(org.domi.furnace.api.entity.Entity raider) { throw new UnsupportedOperationException("raiderOutsideRaidNow"); }

    /**
     * 월드 습격 목록의 바닐라 메서드 하나: tick(지금 이 스레드가 가진 region 의 습격만 한 틱 더 — 하나도 없으면 ThreadOwnershipException), nextId(바닐라 getUniqueId, Integer),
     * save(raids.dat 의 data 태그, NbtCompound — 다른 region 의 습격은 마지막으로 올린 모습).
     */
    default Object raidsCallNow(World world, String op) { throw new UnsupportedOperationException("raidsCallNow"); }

    /** 블록 엔티티 틱 목록의 한 칸(바닐라 {@code TickingBlockEntity}): 칸, 종류 이름({@code minecraft:hopper}), 플러그인이 넣은 것이면 그 객체(아니면 null). */
    record TickerInfo(int x, int y, int z, String type, PluginTicker plugin) {}

    /** 플러그인이 틱 목록에 넣은 것(바닐라 {@code Level#addBlockEntityTicker}). 그 칸을 가진 region 의 스레드에서 불린다. */
    interface PluginTicker {
        int x();

        int y();

        int z();

        boolean removed();

        void tick();
    }

    /** 월드의 블록 엔티티 틱 목록(바닐라 {@code Level.blockEntityTickers}) 사본: region 마다 도는 순서대로. 다른 region 의 것은 그 region 이 채우면 끝난다. */
    default java.util.concurrent.CompletableFuture<List<TickerInfo>> blockEntityTickers(World world) { throw new UnsupportedOperationException("blockEntityTickers"); }

    /** 바닐라 {@code Level#addBlockEntityTicker}: 그 칸의 region 틱 목록 끝에 넣는다(그 칸을 가진 스레드에서). region 이 없으면 false. */
    default boolean addBlockEntityTickerNow(World world, PluginTicker ticker) { throw new UnsupportedOperationException("addBlockEntityTickerNow"); }

    /**
     * 바닐라 {@code ChunkHolder#sectionLightChanged}: 그 청크 구역의 빛을 이번 틱 끝에 보는 사람들에게 다시 보낸다(그 청크를 가진 스레드에서). 로드돼 있지 않으면 false.
     */
    default boolean markLightChangedNow(World world, int chunkX, int sectionY, int chunkZ, boolean sky) { throw new UnsupportedOperationException("markLightChangedNow"); }

    /**
     * 드래곤 전투의 바닐라 필드 하나({@code World.editDragonFightNow} 콜백 안, 12-22). 원시형은 상자 값, {@code respawnStage} 는 상수 이름(없으면 null),
     * {@code dragonUUID} 는 UUID, {@code portalLocation} 은 API BlockPos, {@code respawnCrystals} 는 수정 UUID 목록(부활 중이 아니면 null).
     */
    default Object dragonFightFieldNow(org.domi.furnace.api.world.DragonFightAccess fight, String field) { throw new UnsupportedOperationException("dragonFightFieldNow"); }

    /** {@link #dragonFightFieldNow} 의 쓰기(바닐라 필드 대입처럼 값만). {@code gateways} 는 같은 값의 목록 객체를 넘겨받아 그 뒤로 전투가 그 객체를 쓴다. */
    default void dragonFightFieldNow(org.domi.furnace.api.world.DragonFightAccess fight, String field, Object value) { throw new UnsupportedOperationException("dragonFightFieldNow"); }

    /**
     * 드래곤 전투의 바닐라 메서드 하나(콜백 안). op 는 바닐라 이름: tick·scanState·findOrCreateDragon·updatePlayers·updateCrystalCount·resetSpikeCrystals·spawnNewGateway(pos null 이면 다음 번호)·
     * spawnExitPortal(flag)·setRespawnStage(text)·createNewDragon(돌려줌 드래곤 UUID)·updateDragon(id)·setDragonKilled(id)·tryRespawn(Boolean)·respawnDragon(ids, Boolean)·
     * onCrystalDestroyed(id, hurt). 엔티티가 전투 region 에 없으면 IllegalArgumentException.
     */
    record DragonFightCall(String op, java.util.UUID id, java.util.List<java.util.UUID> ids, org.domi.furnace.api.world.BlockPos pos, String text, boolean flag, EntityOverrides.Hurt hurt) {
        public DragonFightCall { java.util.Objects.requireNonNull(op, "op"); }

        public DragonFightCall(String op) { this(op, null, null, null, null, false, null); }

        public DragonFightCall(String op, java.util.UUID id) { this(op, id, null, null, null, false, null); }
    }

    default Object dragonFightCallNow(org.domi.furnace.api.world.DragonFightAccess fight, DragonFightCall call) { throw new UnsupportedOperationException("dragonFightCallNow"); }

    /**
     * 바닐라 {@code Raids#createOrExtendRaid}(player 가 있으면) 또는 {@code Raids#getOrCreateRaid}(player 가 null): 그 칸의 소유 스레드에서. 만들지 않으면 null.
     * getOrCreateRaid 가 새로 만든 습격은 바닐라처럼 목록에 넣지 않는다 — 그래서 보기로 비출 수 없어 이미 있는 습격만 돌려주고, 없으면 IllegalStateException.
     */
    default org.domi.furnace.api.world.RaidInfo raidStartNow(World world, java.util.UUID player, org.domi.furnace.api.world.BlockPos pos) {
        throw new UnsupportedOperationException("raidStartNow");
    }

    /**
     * 청크의 구조물(바닐라 {@code ChunkAccess.structureStarts}·{@code structuresRefences}). starts 는 이 청크가 시작점인 유효한 시작점(조각 상자 포함),
     * startReferences 는 그 시작점마다 바닐라 {@code StructureStart.getReferences()}(같은 차례), references 는 구조물 id → 참조한 시작 청크({@code ChunkPos.asLong}, 저장 차례).
     */
    record ChunkStructures(List<org.domi.furnace.api.world.StructureStartInfo> starts, int[] startReferences, java.util.Map<String, long[]> references) {}

    /** 그 청크가 시작점인 구조물의 저장 꼴(바닐라 {@code StructureStart.createTag} — 조각 전부). 그 시작점이 없거나 로드돼 있지 않으면 null. 그 청크의 주인 스레드에서만. */
    default org.domi.furnace.api.nbt.NbtCompound structureStartNow(World world, int chunkX, int chunkZ, String structure) {
        throw new UnsupportedOperationException("structureStartNow");
    }

    /** 그 청크의 구조물 시작점·참조. 로드돼 있지 않으면 null. 그 청크의 주인 스레드에서만. */
    default ChunkStructures chunkStructuresNow(World world, int chunkX, int chunkZ) {
        throw new UnsupportedOperationException("chunkStructuresNow");
    }

    /**
     * Paper {@code Level.preventPoiUpdated}: 칸 (x, z) 의 주인 region 레벨에서 관심 지점(POI) 갱신을 끈 채 action 을 돌린다 — 그 안의 블록 쓰기
     * ({@link #setBlockNow}·{@link #destroyBlockNow}, 이웃·모양 갱신으로 이어진 쓰기 포함)는 바닐라 {@code onBlockStateChange} 만 건너뛰고 나머지는 그대로다.
     * 끝나면 원래 값으로 되돌린다. 그 칸의 주인 스레드에서만. 로드돼 있지 않으면 action 을 그냥 돌린다(쓰기가 거짓을 낸다).
     */
    default <T> T withoutPoiUpdatesNow(World world, int x, int z, java.util.function.Supplier<T> action) {
        throw new UnsupportedOperationException("withoutPoiUpdatesNow");
    }

    /**
     * 바닐라 {@code FluidState#tick(level, pos)}: 그 칸에서 그 유체 값으로 서버의 흐르는 유체 예약 틱(FlowingFluid.tick)을 한 번 돈다 — 칸의 지금 유체가 아니라
     * 받은 값을 쓴다(바닐라와 같다). 빈 유체는 아무것도 하지 않는다. 그 칸의 주인 region 스레드에서만. 로드돼 있지 않으면 false.
     */
    boolean fluidTickNow(World world, int x, int y, int z, org.domi.furnace.api.world.FluidData fluid);

    /**
     * 바닐라 {@code BlockState#tick(level, pos, random)}: 그 상태 번호의 블록 예약 틱 동작(Block#tick)을 그 칸에서 한 번 돈다 — 칸의 지금 상태가 아니라 받은 상태를
     * 쓴다(바닐라와 같다). 난수는 부른 쪽의 것. 그 칸의 주인 region 스레드에서만. 로드돼 있지 않으면 false.
     */
    boolean blockTickNow(World world, int x, int y, int z, int stateId, java.util.random.RandomGenerator random);

    /** 이 월드의 생성기가 장식에 쓰는 씨앗(furnace.yml seeds.features): configured feature 이름 → 씨앗. 정하지 않았으면 빈 표. 아무 스레드. */
    default java.util.Map<String, Long> featureSeeds(World world) { return java.util.Map.of(); }

    /**
     * 그 칸의 발사기·공급기를 지금 한 번 작동한다(바닐라 {@code dispenseFrom}). 그 칸의 주인 region 스레드에서만. 로드돼 있지 않거나 그 블록이 아니면 false.
     */
    default boolean dispenseNow(World world, int x, int y, int z) { throw new UnsupportedOperationException("dispenseNow"); }

    /**
     * 바닐라 {@code SculkShriekerBlockEntity#tryShriek}: player 가 원인인 비명(player 가 null 이면 바닐라처럼 아무 일도 없다). 주인 스레드에서만.
     * 로드돼 있지 않거나 비명체가 아니면 false.
     */
    default boolean tryShriekNow(World world, int x, int y, int z, org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("tryShriekNow"); }

    /**
     * 그 칸의 스컬크 촉매를 피어나게 하고(바닐라 {@code bloom}) 칸 (cx, cy, cz) 에 charge 만큼 번짐 덩어리를 넣는다(SculkBloomEvent). 주인 스레드에서만.
     * 로드돼 있지 않거나 촉매가 아니면 false.
     */
    default boolean bloomNow(World world, int x, int y, int z, int cx, int cy, int cz, int charge) { throw new UnsupportedOperationException("bloomNow"); }

    /** 바닐라 {@code ItemStack.OPTIONAL_STREAM_CODEC} 의 바이트(빈 스택은 VarInt 0 하나). 아무 스레드. 알 수 없는 아이템·컴포넌트면 IllegalArgumentException. */
    byte[] itemStackWireBytes(org.domi.furnace.api.item.ItemStack stack);

    /**
     * 바닐라 {@code ItemStack.OPTIONAL_STREAM_CODEC} 읽기: src 의 지금 위치부터 스택 하나를 읽는다(src 의 위치는 바꾸지 않는다 — 쓴 바이트 수를 돌려준다).
     * 아무 스레드. 바이트가 모자라거나 알 수 없는 아이템이면 서버 코덱의 예외.
     */
    ItemWire readItemStackWire(java.nio.ByteBuffer src);

    /** {@link #readItemStackWire} 의 결과: 읽은 스택(빈 것은 EMPTY)과 그것이 차지한 바이트 수. */
    record ItemWire(org.domi.furnace.api.item.ItemStack stack, int length) {}

    /**
     * 바닐라 LevelChunk.setBlockState 그대로 동작한다. 그 칸만 바꾸고 놓기·치우기 반응, 블록 엔티티, 빛, 하이트맵, 저장 표시까지 처리한다.
     * 이웃·모양 갱신, 클라이언트 알림, POI 는 하지 않는다.
     * 옛 상태 번호를 돌려준다. 바뀌지 않았거나(같은 상태, 공기뿐인 섹션에 공기), 치우기 반응이 칸을 갈아 치웠거나, 높이 밖이거나, 로드돼 있지 않으면 -1.
     */
    int setBlockStateNow(World world, int x, int y, int z, int stateId, boolean moved);

    /**
     * 쪼갠 Level.setBlock 조각(T-204, 주인 스레드) — {@link #blockEffectNow} 의 종류. a·b·c·other 의 뜻은 종류마다 다르다(상태는 바닐라 상태 번호, 블록은
     * 그 블록의 아무 상태 번호):
     * <ul>
     *   <li>SEND_BLOCK_UPDATED(a 옛 상태, b 새 상태): ServerLevel.sendBlockUpdated — 변경 방송 + 충돌 모양이 바뀌면 길찾기 다시</li>
     *   <li>BLOCK_CHANGED: ServerChunkCache.blockChanged — 변경 방송만</li>
     *   <li>UPDATE_NEIGHBORS(a 블록): Level.blockUpdated·updateNeighborsAt — 갱신기(플러그인 BlockPhysicsEvent 포함)</li>
     *   <li>OUTPUT_SIGNAL(a 블록): Level.updateNeighbourForOutputSignal</li>
     *   <li>POI(a 옛 상태, b 새 상태): ServerLevel.onBlockStateChange</li>
     *   <li>ON_PLACE(a 상태, b 옛 상태, c 피스톤 1/0): BlockState.onPlace</li>
     *   <li>NEIGHBOR_CHANGED(a 상태, b 원천 블록, c 피스톤, other 원천 칸 BlockPos.asLong): BlockState.handleNeighborChanged — 갱신기를 거치지 않는다</li>
     *   <li>NEIGHBOUR_SHAPES·INDIRECT_SHAPES(a 상태, b 플래그, c 남은 깊이): BlockState.updateNeighbourShapes·updateIndirectNeighbourShapes</li>
     *   <li>TRIGGER_EVENT(a 상태, b 종류, c 값): BlockState.triggerEvent — 1/0</li>
     *   <li>FROM_NEIGHBOUR_SHAPES(a 상태): Block.updateFromNeighbourShapes — 새 상태</li>
     *   <li>SCHEDULE_BLOCK_TICK(a 블록, b 지연, c 우선순위 -3..3): LevelAccessor.scheduleTick(pos, Block, …) — 그 칸 청크가 없으면 순번만 쓰고 버린다(바닐라)</li>
     *   <li>SCHEDULE_FLUID_TICK(a 유체 종류 0..4 — 빈 것·흐르는 물·물·흐르는 용암·용암, b 지연, c 우선순위): LevelAccessor.scheduleTick(pos, Fluid, …)</li>
     *   <li>POI_ADD(a 관심 지점 종류 번호 — {@link BlockStateInternals#poiTypes()} 인덱스): PoiManager.add(pos, type) — 그 칸 블록과 상관없이 넣는다(바닐라)</li>
     *   <li>POI_REMOVE: PoiManager.remove(pos) — 없으면 바닐라처럼 오류 기록만</li>
     *   <li>HAS_BLOCK_TICK·WILL_BLOCK_TICK(a 블록): getBlockTicks().hasScheduledTick·willTickThisTick — 1/0</li>
     *   <li>HAS_FLUID_TICK·WILL_FLUID_TICK(a 유체 종류 0..4): getFluidTicks().hasScheduledTick·willTickThisTick — 1/0</li>
     *   <li>BLOCK_EVENT(a 블록의 아무 상태, b 종류, c 값): ServerLevel.blockEvent — 틱 끝 블록 이벤트 큐에 넣는다(같은 것이 있으면 한 번, 바닐라)</li>
     * </ul>
     */
    int EFFECT_SEND_BLOCK_UPDATED = 0, EFFECT_BLOCK_CHANGED = 1, EFFECT_UPDATE_NEIGHBORS = 2, EFFECT_OUTPUT_SIGNAL = 3, EFFECT_POI = 4,
            EFFECT_ON_PLACE = 5, EFFECT_NEIGHBOR_CHANGED = 6, EFFECT_NEIGHBOUR_SHAPES = 7, EFFECT_INDIRECT_SHAPES = 8, EFFECT_TRIGGER_EVENT = 9,
            EFFECT_FROM_NEIGHBOUR_SHAPES = 10, EFFECT_SCHEDULE_BLOCK_TICK = 11, EFFECT_SCHEDULE_FLUID_TICK = 12, EFFECT_POI_ADD = 13, EFFECT_POI_REMOVE = 14,
            EFFECT_HAS_BLOCK_TICK = 15, EFFECT_WILL_BLOCK_TICK = 16, EFFECT_HAS_FLUID_TICK = 17, EFFECT_WILL_FLUID_TICK = 18,
            EFFECT_BLOCK_EVENT = 19;
    /** 그 칸부터 (a, b, c) 칸까지(같은 청크 안)의 기다리는 블록 이벤트를 버린다(바닐라 clearBlockEvents). */
    int EFFECT_CLEAR_BLOCK_EVENTS = 20;
    /**
     * 바닐라 갱신기({@code Level.neighborUpdater})에 넣는 넷 — 갱신이 도는 중이면 그 차례 뒤에 서고, 플러그인 BlockPhysicsEvent 를 거친다. 방향은 {@code Direction.ordinal},
     * 갱신이 나르는 방향(Orientation)은 번호 + 1(없으면 0).
     * <ul>
     *   <li>UPDATER_NEIGHBORS(a 원천 블록, b 건너뛸 방향 또는 -1, c 방향): updateNeighborsAtExceptFromFacing</li>
     *   <li>UPDATER_NEIGHBOR(a 원천 블록, c 방향): neighborChanged(pos, block, orientation) — 그 칸의 상태는 차례가 왔을 때 읽는다</li>
     *   <li>UPDATER_NEIGHBOR_STATE(a 상태, b 원천 블록, c 방향 × 2 + 피스톤 1/0): neighborChanged(state, pos, block, orientation, moved)</li>
     *   <li>UPDATER_SHAPE(a 이웃 상태, b 플래그, c 남은 깊이 × 8 + 방향, other 이웃 칸): shapeUpdate</li>
     * </ul>
     */
    int EFFECT_UPDATER_NEIGHBORS = 21, EFFECT_UPDATER_NEIGHBOR = 22, EFFECT_UPDATER_NEIGHBOR_STATE = 23, EFFECT_UPDATER_SHAPE = 24;

    /**
     * 그 칸의 주인 스레드에서 쪼갠 Level.setBlock 조각 하나를 서버의 같은 코드로 한다(T-204). 원점 칸의 청크가 로드돼 있지 않으면 -1, 값이 있는 종류는
     * 그 값, 나머지는 0. 소유 스레드가 아니면 ThreadOwnershipException.
     */
    int blockEffectNow(World world, int kind, int x, int y, int z, int a, int b, int c, long other);

    /**
     * 그 조각이 상태 a·b 만 보고도 아무 일도 하지 않는가(이웃 갱신·놓기에 반응 없는 블록, 관심 지점이 아닌 블록끼리의 바뀜) — 부르는 쪽이 맞춤 지점까지
     * 건너뛴다. 번호가 이상하면 거짓({@link #blockEffectNow} 가 예외를 낸다). 아무 스레드.
     */
    default boolean blockEffectInert(int kind, int a, int b) { return false; }

    /**
     * 그 칸 둘레 여섯 칸이 모두 모양 갱신에 반응 없는 블록이라 UPDATE_NEIGHBOUR_SHAPES 를 보내도 아무 일도 없는가. 이 스레드가 이미 가진 청크만 답하고, 모르면
     * 거짓. 부르는 쪽이 여섯 칸이 든 청크의 거울을 먼저 맞춘다.
     */
    default boolean neighbourShapesQuiet(World world, int x, int y, int z) { return false; }

    /** 이 스레드가 이미 가진 region 에 올라온 청크의 shim. 붙은 것이 없거나 이 길로 모르면 null({@link #ownsChunk}·{@link #chunkShim} 으로 간다). */
    default Object ownedChunkShim(World world, int chunkX, int chunkZ) { return null; }

    /**
     * 이 스레드가 이미 가진 region 에 올라온 청크의 컬럼(불투명), 이 길로 모르면 null. 부른 자리에서 {@link #columnShim}·{@link #columnVanillaState} 에
     * 넘기는 데만 쓰고 쥐고 있지 않는다.
     */
    default Object ownedColumn(World world, int chunkX, int chunkZ) { return null; }

    /** 이 스레드가 이미 가진 칸의 상태 번호(World#blockNow 와 같은 값 — 높이 밖은 void_air). 다른 스레드 것이거나 안 올라왔거나 이 서버의 월드가 아니면 -1. */
    default int ownedBlockState(World world, int x, int y, int z) { return -1; }

    /** {@link #ownedColumn} 의 컬럼에 붙은 shim(없으면 null). */
    default Object columnShim(Object column) { return null; }

    /** {@link #ownedColumn} 의 컬럼에서 읽는 {@link #vanillaStateIdNow}(y 는 높이 안). */
    default int columnVanillaState(Object column, int x, int y, int z) { throw new UnsupportedOperationException(); }

    /**
     * 이 스레드가 이미 가진 region 에 올라온 청크들의 shim 을 한 번에: (chunkX+dx, chunkZ+dz), dx·dz = -radius..radius 를 z 먼저 순서로 out 에 넣는다(붙은 shim 이
     * 없으면 null). 돌려주는 값은 이 길로 답하지 못한 칸(다른 region 이거나 안 올라온 청크)의 비트. 가운데 청크부터 답하지 못하면 -1 — 부르는 쪽이
     * {@link #isLoaded}·{@link #ownsChunk}·{@link #chunkShim} 으로 간다.
     */
    default int ownedChunkShims(World world, int chunkX, int chunkZ, int radius, Object[] out) { return -1; }

    /** 관심 지점 조회의 종류({@link #poiQueryNow}): 반경 안 기록 목록. */
    int POI_RANGE = 0, POI_SQUARE = 1, POI_CHUNK = 2, POI_TAKE = 3, POI_RELEASE = 4, POI_EXISTS = 5, POI_TYPE = 6, POI_FREE_TICKETS = 7, POI_SECTIONS_TO_VILLAGE = 8;

    /** {@link #poiQueryNow} 의 한 칸 시험(종류 번호와 칸). */
    @FunctionalInterface
    interface PoiTest { boolean test(int type, int x, int y, int z); }

    /**
     * 그 칸의 주인 스레드에서 서버 관심 지점 저장소({@code PoiManager})의 조회 하나를 한다(NMS {@code PoiManager} 보기). 종류 번호는 {@link BlockStateInternals#poiTypes()} 인덱스,
     * occupancy 는 0 HAS_SPACE · 1 IS_OCCUPIED · 2 ANY. typePred 가 null 이면 모든 종류.
     * <ul>
     *   <li>RANGE·SQUARE(x,y,z 중심, radius, occupancy, typePred): 기록 {@code int[][] {x,y,z,type,freeTickets}} — 서버 순서(청크·섹션 순)</li>
     *   <li>CHUNK(x,z 는 청크 번호, occupancy, typePred): 같은 모양</li>
     *   <li>TAKE(중심, radius, typePred, test): 빈자리 있는 첫 기록 중 test 를 만족하는 것의 티켓을 잡고 {@code int[]{x,y,z}}, 없으면 null</li>
     *   <li>RELEASE(칸): 티켓을 놓았나(Boolean; 등록 안 된 칸이면 IllegalStateException)</li>
     *   <li>EXISTS(칸, typePred): Boolean · TYPE(칸): 종류 번호(Integer, 없으면 -1) · FREE_TICKETS(칸): Integer</li>
     *   <li>SECTIONS_TO_VILLAGE(x,y,z 는 구역 번호): Integer</li>
     * </ul>
     * 청크가 로드돼 있지 않으면 빈 결과(목록 빈 배열, TAKE·TYPE 은 null·-1, 나머지 false·0). 소유 스레드가 아니면 ThreadOwnershipException.
     */
    default Object poiQueryNow(World world, int op, int x, int y, int z, int radius, int occupancy, java.util.function.IntPredicate typePred, PoiTest test) {
        throw new UnsupportedOperationException("poiQueryNow");
    }

    /** Paper LevelChunk.setBlockState(pos, state, moved, doPlace): doPlace 가 거짓이면 놓기 반응(onPlace)을 건너뛴다. 그 밖은 {@link #setBlockStateNow}. */
    int setBlockStateNow(World world, int x, int y, int z, int stateId, boolean moved, boolean doPlace);

    /**
     * 그 월드의 예약 틱 수(바닐라 LevelTicks#count — fluid 면 유체 틱). region 마다 마지막 틱 끝에 잰 값의 합이라 아무 스레드에서 읽는다
     * (region 이 합쳐지거나 나뉜 직후에는 한 틱쯤 낡을 수 있다 — Paper 도 감시 스레드에서 이 값을 잠금 없이 읽는다).
     */
    int scheduledTickCount(World world, boolean fluid);

    /** 그 월드 차원의 바닐라 dimensionType().ultraWarm()(네더 참). 고정 값 — 아무 스레드. */
    boolean ultraWarm(World world);

    // ------------------------------------------------------------------ 놓기 상태 계산(T-204 3단계 — FAWE PlacementStateProcessor 등)

    /**
     * 놓기 계산이 읽는 레벨. 호환 계층이 NMS 레벨 객체의 가상 메서드로 답한다(플러그인이 재정의했으면 그것 — FAWE 의 편집 중 내용). 부른 스레드에서 읽는다.
     * {@link #serverWorld()} 가 null 이 아니면 서버 자신의 월드라 서버가 그 월드를 직접 읽는다(나머지 메서드는 쓰지 않는다 — 그 칸의 주인 스레드여야 한다).
     */
    interface PlacementLevel {
        /** 그 칸의 상태 번호. */
        int blockStateAt(int x, int y, int z);

        /** 그 칸의 유체: 종류(0 빈 것, 1 흐르는 물, 2 물, 3 흐르는 용암, 4 용암) | 양(1..8, 원천 8) &lt;&lt; 3 | 떨어짐 &lt;&lt; 7. */
        int fluidStateAt(int x, int y, int z);

        /** 그 칸의 블록 엔티티 저장 꼴(saveWithoutMetadata — 없으면 null). 서버는 그 칸 상태로 떨어진 블록 엔티티를 만들어 싣는다(FAWE 프록시와 같다). */
        org.domi.furnace.api.nbt.NbtCompound blockEntityAt(int x, int y, int z);

        int minBuildHeight();

        /** 상한(제외). */
        int maxBuildHeight();

        /** getWorldBorder().isWithinBounds(pos). */
        boolean withinBorder(int x, int y, int z);

        /** 서버 자신의 월드면 그 월드, 아니면 null. */
        default World serverWorld() { return null; }
    }

    /**
     * 바닐라 BlockPlaceContext 의 값(방향은 바닐라 3D 번호: 아래 0, 위 1, 북 2, 남 3, 서 4, 동 5). 가상 메서드로 답하므로 부를 때마다 다시 묻는다.
     * 놓는 플레이어가 있는 문맥은 아직 없다(호환 계층이 UnsupportedNmsCall).
     */
    interface PlacementContext {
        PlacementLevel level();

        /** getClickedPos — {x, y, z}. */
        int[] clickedPos();

        int clickedFace();

        /** getClickLocation — {x, y, z}. */
        double[] clickLocation();

        boolean isInside();

        /** getItemInHand(빈 것은 ItemStack.EMPTY). */
        org.domi.furnace.api.item.ItemStack itemInHand();

        /** getHand: 0 주 손, 1 보조 손(null 이면 0). */
        int hand();

        boolean replacingClickedOnBlock();

        boolean canPlace();

        int nearestLookingDirection();

        int nearestLookingVerticalDirection();

        int[] nearestLookingDirections();

        int horizontalDirection();

        boolean isSecondaryUseActive();

        float rotation();
    }

    /** Block.getStateForPlacement(ctx): 서버 블록 동작의 같은 메서드. block 은 그 블록의 아무 상태 번호. null 이면 -1. 부른 스레드에서. */
    int stateForPlacement(int block, PlacementContext ctx);

    /** BlockState.canBeReplaced(ctx). */
    boolean canBeReplaced(int state, PlacementContext ctx);

    /** BlockState.canSurvive(level, pos). */
    boolean canSurvive(int state, PlacementLevel level, int x, int y, int z);

    /**
     * 캐시 없는(hasDynamicShape) 상태의 BlockState.getCollisionShape(level, pos) — 빈 충돌 문맥으로 서버 블록 동작에 묻는다.
     * 상자 목록 꼴은 {@link BlockStateInternals#outlineBoxes} 와 같다.
     */
    default double[] collisionBoxes(int state, PlacementLevel level, int x, int y, int z) { throw new UnsupportedOperationException("collisionBoxes"); }

    /** 같은 충돌 모양이 꽉 찬 블록인가(바닐라 Block.isShapeFullBlock). */
    default boolean collisionFullBlock(int state, PlacementLevel level, int x, int y, int z) { throw new UnsupportedOperationException("collisionFullBlock"); }

    /** 캐시 없는 상태의 isFaceSturdy(level, pos, dir, type) — type 은 SupportType 서수(FULL 0·CENTER 1·RIGID 2), dir 은 Direction 서수. */
    default boolean isFaceSturdy(int state, PlacementLevel level, int x, int y, int z, int dir, int type) { throw new UnsupportedOperationException("isFaceSturdy"); }

    // ------------------------------------------------------------------ 원시 쓰기(N2b-2): 바닐라처럼 그 값만 바꾸고 부수 효과가 없다

    /**
     * 섹션 칸 원시 쓰기(cellIndex = y*256+z*16+x, 섹션 안).
     * vanillaCounts 면 바닐라 LevelChunkSection.setBlockState 로 쓰고(개수 셋 ±1), 아니면 살아 있는 블록 컨테이너 PalettedContainer.set/getAndSet 으로 쓴다(개수 그대로).
     *
     * <p>하이트맵, 빛, 하늘빛 원천, 저장 표시, 클라이언트, 블록 엔티티, POI, 이웃은 건드리지 않는다.
     * 하이트맵은 처음 쓸 때 고정 하이트맵 모드로 들어가 낡은 값을 든다.
     * 옛 상태 번호를 돌려주고, 로드돼 있지 않으면 -1. 범위 밖 번호는 IllegalArgumentException.
     */
    int setSectionStateRawNow(World world, int chunkX, int sectionIndex, int chunkZ, int cellIndex, int stateId, boolean vanillaCounts);

    /** 섹션 바이옴 칸 원시 쓰기(cellIndex = y*16+z*4+x, 4×4×4). 바닐라 바이옴 컨테이너 set/getAndSet 이다. 옛 바이옴 번호를 돌려주고, 로드돼 있지 않으면 -1. */
    int setSectionBiomeRawNow(World world, int chunkX, int sectionIndex, int chunkZ, int cellIndex, int biomeId);

    /**
     * 섹션의 바닐라 개수 {nonEmptyBlockCount, tickingBlockCount, tickingFluidCount}. 바닐라 그대로다.
     * 읽은 섹션은 유체 칸을 nonEmpty 에 두 번 센다. 칸 쓰기는 하나씩 ±1 하고, 컨테이너 원시 쓰기는 그대로 두며, 대입하면 그 값이 된다. 로드돼 있지 않으면 null.
     */
    int[] sectionCountsNow(World world, int chunkX, int sectionIndex, int chunkZ);

    /**
     * 로드된 청크의 머문 시간(InhabitedTime, 바닐라 ChunkAccess#getInhabitedTime). 소유 스레드에서만. 로드돼 있지 않으면 -1.
     */
    long inhabitedTimeNow(World world, int chunkX, int chunkZ);

    /** 로드된 청크의 머문 시간을 정한다(바닐라 ChunkAccess#setInhabitedTime, 음수도 그대로). 소유 스레드에서만. 로드돼 있지 않으면 false. */
    boolean setInhabitedTimeNow(World world, int chunkX, int chunkZ, long ticks);

    /**
     * 로드된 청크를 디스크에 쓰는 꼴 그대로 직렬화한 NBT(바닐라 ChunkSerializer#write). 소유 스레드에서만. 로드돼 있지 않으면 null(디스크 저장소가 없는 월드는 기본 바이옴 번호로 쓴다).
     */
    org.domi.furnace.api.nbt.NbtCompound loadedChunkNbtNow(World world, int chunkX, int chunkZ);

    /** 섹션의 바닐라 개수를 그 값으로(short 범위, 플러그인이 필드에 대입한 값). 무작위 틱 대상이 따라간다. 로드돼 있지 않으면 false. */
    boolean setSectionCountsNow(World world, int chunkX, int sectionIndex, int chunkZ, int nonEmptyBlockCount, int tickingBlockCount, int tickingFluidCount);

    /**
     * 바닐라 Heightmap.setRawData 와 같다. 길이가 바닐라 배열과 같으면 그 값을 그대로 쓰고(1), 다르면 경고를 남기고 그 종류만 지금 블록에서 prime 한다(0).
     * 고정 하이트맵 모드로 들어간다. 저장 표시는 하지 않는다. heightmap 은 바닐라 직렬화 키(살아 있는 네 종류)다. 로드돼 있지 않으면 -1.
     */
    int setHeightmapRawNow(World world, int chunkX, int chunkZ, String heightmap, long[] raw);

    /** 바닐라 Heightmap.update(x, y, z, state) 그대로다(주어진 상태로 술어를 보고, 내려갈 때 칸을 읽는다). 바뀌면 1, 아니면 0, 로드돼 있지 않으면 -1. 고정 모드로 들어간다. */
    int updateHeightmapNow(World world, String heightmap, int x, int y, int z, int stateId);

    // ------------------------------------------------------------------ 다른 스레드 읽기(N2b-3): 기다리지 않는 공개 스냅샷

    /**
     * 바닐라 LevelChunk.getBlockState 의 번호판이다. 섹션이 바닐라 hasOnlyAir(nonEmptyBlockCount == 0)면 공기(0), 아니면 그 칸의 값이다.
     * 높이 밖은 부르는 쪽이 거른다. 로드돼 있지 않으면 -1. ({@link #stateIdNow} 와 {@link #sectionCountsNow} 를 배열 없이 한 번에 하는 것이다.)
     */
    int vanillaStateIdNow(World world, int x, int y, int z);

    /**
     * 블록 엔티티가 있는 칸이다(바닐라 ChunkAccess.getBlockEntitiesPos. 블록 엔티티와 아직 만들지 않은 생성 블록 엔티티를 포함한다).
     * 월드 좌표를 바닐라 BlockPos.asLong 꼴로 돌려준다. 로드돼 있지 않으면 null.
     */
    long[] blockEntityPositionsNow(World world, int chunkX, int chunkZ);

    /**
     * 그 청크의 공개 스냅샷(아무 스레드, 기다리지 않음). 주인 region 이 틱 끝마다 새로 내며, 바뀐 것이 있을 때만 낸다.
     * 아직 없으면 null 을 주고 주인에게 다음 틱 끝에 공개해 달라고 부탁한다. 로드돼 있지 않아도 null 이다.
     * 다른 스레드가 이 메서드로 읽으면 그 청크의 공개가 이어진다(한동안 읽지 않으면 멈춘다).
     */
    ChunkView chunkView(World world, int chunkX, int chunkZ);

    /**
     * {@link #chunkView} 의 기다리는 버전이다(바닐라 ServerChunkCache.getChunk 가 다른 스레드에서 주 스레드를 기다리는 것과 같은 간선).
     * 주인 스레드면 곧바로 공개해 준다. region·전역이 아닌 스레드면 주인이 공개할 때까지 기다린다(상한 있음).
     * 다른 region 의 스레드와 전역 스레드에서는 교착을 피하려고 기다리지 않는다(규칙 6). 그때 공개본이 없으면 IllegalStateException 을 던진다.
     * 로드돼 있지 않으면 null.
     */
    ChunkView awaitChunkView(World world, int chunkX, int chunkZ);

    /**
     * 옛 주 스레드 코드(전역 스레드의 빌림 구간 — Bukkit 동기 작업·명령·이벤트)가 안 올라온 청크를 만질 때 Paper 처럼 그 자리에서 올린다
     * (Paper ServerChunkCache.getChunk(x, z, FULL, true) 가 주 스레드에서 디스크를 읽거나 생성한다). 이미 올라와 있으면 곧바로 true.
     * 구간 밖(region 스레드·비동기·구간을 안 연 전역 작업)이면 올리지 않고 false. 실패(생성 실패·한도 초과·닫힌 월드)도 false.
     */
    default boolean loadChunkForPrimary(World world, int chunkX, int chunkZ) { return isLoaded(world, chunkX, chunkZ); }

    /**
     * 전역 스레드의 빌림 구간에서 임시 월드({@link ScratchWorlds})의 청크를 기다리는 동안 부른다: 그 구간이 쥔 임시 월드 region 의 밀린 작업(청크 설치 등)을
     * 돌린다. 돌린 것이 있으면 true. 보통 월드이거나 구간 밖이면 아무것도 하지 않고 false.
     */
    default boolean runScratchTasks(World scratch) { return false; }

    /** 이번 로드에 붙은 호환 계층 청크 객체(LevelChunk shim). 없거나 사라졌으면(약한 참조) null. 아무 스레드. */
    Object chunkShim(World world, int chunkX, int chunkZ);

    /**
     * shim 을 이번 로드에 붙인다. 이미 살아 있는 shim 이 붙어 있으면 그것을 돌려준다(먼저 붙은 쪽이 이기고, 어느 스레드에서나 같은 객체다).
     * 서버는 shim 을 약하게만 쥔다. 붙은 shim 이 살아 있는 동안 주인이 공개 스냅샷을 이어 낸다(shim 이 다른 스레드로 넘어가도 읽히게 하려는 것이다, 설계 R16).
     * 주인 스레드에서 붙이면 그 자리에서 공개한다. 로드돼 있지 않으면 null.
     */
    Object attachChunkShim(World world, int chunkX, int chunkZ, Object shim);

    // ------------------------------------------------------------------ 거울·들여오기(N2b-4): 플러그인이 고친 거울을 주인이 서버 청크로 맞춘다

    /**
     * {@link #attachChunkShim(World, int, int, Object)} 에 거울을 함께 붙인다.
     * 서버는 shim 과 거울을 약하게 쥔다(둘은 서로를 강하게 쥐어 함께 사라진다).
     * 들여오지 않은 쓰기가 있는 동안({@link #requestMirrorSync})만 거울을 강하게 쥔다.
     * 주인 region 은 그 청크의 맞춤 지점(틱 끝 훑기, 주인 스레드 읽기, 저장, 언로드)마다 {@link ChunkMirror#sync} 를 부른다.
     */
    Object attachChunkShim(World world, int chunkX, int chunkZ, Object shim, ChunkMirror mirror);

    /**
     * 아무 스레드. 이 로드에 붙은 거울에 들여오지 않은 쓰기가 생겼다고 알린다.
     * 거울을 강하게 쥐고 주인에게 맞추기를 부탁한다(다음 맞춤 지점, 늦어도 그 틱 끝).
     * 같은 청크의 부탁은 주인이 맞출 때까지 한 번만 간다.
     * 이 로드에 붙은 거울이 아니면(내린 청크나 옛 로드의 거울) false 이고, 그 쓰기는 월드에 닿지 않는다.
     */
    boolean requestMirrorSync(World world, int chunkX, int chunkZ, ChunkMirror mirror);

    /**
     * 주인 스레드. 섹션을 통째로 들여온다(바닐라에 없는 단일 입구, 설계 3.4).
     * states(4096, YZX 상태 번호), biomes(64, 바이옴 번호), counts(바닐라 개수 셋) 중 null 인 것은 그대로 둔다.
     * 블록만 바꾸면 바닐라처럼 개수는 그대로다(바닐라는 컨테이너 데이터를 갈아도 다시 세지 않는다).
     *
     * <p>저장 표시, 빛, 하이트맵 재계산, 블록 엔티티, POI, 패킷, 이웃은 건드리지 않는다.
     * 블록을 바꾸면 하이트맵은 고정 모드로 들어가 낡은 값을 든다.
     * 로드돼 있지 않으면 false. 범위 밖 번호는 IllegalArgumentException.
     */
    boolean importSectionNow(World world, int chunkX, int sectionIndex, int chunkZ, int[] states, int[] biomes, int[] counts);

    /** 주인 스레드. 그 청크 내용의 버전 번호다(블록·바이옴·빛이 바뀌면 오르며, {@link ChunkView#contentStamp} 와 같은 수). 로드돼 있지 않으면 -1. */
    long contentStampNow(World world, int chunkX, int chunkZ);

    /**
     * 주인 스레드. 그 청크의 공개 스냅샷을 지금 낸다(바뀐 것이 없으면 앞 스냅샷). 로드돼 있지 않으면 null.
     * 거울이 들여온 섹션을 보기로 붙이기 직전에 부른다. 붙은 보기를 읽는 다른 스레드가 들여온 내용을 보게 하려는 것이다.
     */
    ChunkView publishChunkViewNow(World world, int chunkX, int chunkZ);

    /** 주인 스레드. 그 청크의 지금 내용 사본이다. {@link #publishChunkViewNow} 와 달리 공개하지 않는다(한 번 뜨는 청크 사본용). 로드돼 있지 않으면 null. */
    default ChunkCells chunkCellsNow(World world, int chunkX, int chunkZ) { throw new UnsupportedOperationException("chunkCellsNow"); }

    /** {@link #chunkCellsNow} 의 결과. biomeNames 는 바이옴 번호 순서의 이름이다(바뀌지 않는 목록). */
    record ChunkCells(ChunkView view, int minY, int height, boolean hasSkyLight, java.util.List<String> biomeNames) {}

    // ------------------------------------------------------------------ 블록 엔티티(T-198) — 서버 블록 엔티티 객체를 불투명 손잡이(Object)로 주고받는다

    /**
     * 주인 스레드: 그 칸의 블록 엔티티 손잡이(바닐라 LevelChunk.getBlockEntity(pos, 종류)). create 면 IMMEDIATE — 없고 블록이 블록 엔티티를 가지는 종류면
     * 블록이 새로 만들어 청크에 둔다(틱·게임 이벤트 등록 포함, 저장 표시 없음). 아직 해석하지 않은 생성 NBT 만 있는 칸은 그 NBT 의 손잡이를 준다.
     * 없으면(또는 로드돼 있지 않으면) null.
     */
    Object blockEntityNow(World world, int x, int y, int z, boolean create);

    /**
     * 주인 스레드: 바닐라 LevelChunk.removeBlockEntity — 그 칸의 블록 엔티티(생성 NBT 포함)를 청크에서 떼고 지움 표시, 틱·게임 이벤트에서 뺀다. 블록은 그대로,
     * 저장 표시 없음. 뗀 손잡이(없으면 null).
     */
    Object removeBlockEntityNow(World world, int x, int y, int z);

    /** 손잡이의 블록 엔티티가 지워졌는가(청크에서 떨어졌거나 갈렸다). 아무 스레드(경쟁 읽기 — Paper 의 isRemoved 와 같은 성질). */
    boolean blockEntityRemoved(Object blockEntity);

    /** 손잡이의 저장 꼴(바닐라 saveWithFullMetadata — id·x·y·z 포함, 새 트리). 살아 있는 것은 그 칸의 주인 스레드에서, 떨어진 것은 아무 스레드. */
    org.domi.furnace.api.nbt.NbtCompound blockEntitySaveNow(Object blockEntity);

    /**
     * 주인 스레드: 바닐라 BlockEntity.loadWithComponents(tag) — 종류별 필드·영속 데이터·컴포넌트를 싣는다. 저장 표시·패킷·이웃 알림은 없다(바닐라 그대로 —
     * 부르는 쪽이 setChanged 등을 고른다). 지워진(떨어진) 블록 엔티티에도 싣는다(그 객체에만 남는다). 싣지 못하면 false.
     */
    boolean blockEntityLoadNow(World world, Object blockEntity, org.domi.furnace.api.nbt.NbtCompound tag);

    /**
     * 주인 스레드: 바닐라 BlockEntity.setBlockState — 블록 엔티티가 든 상태만 바꾼다(칸의 블록·저장 표시·패킷은 그대로, NMS shim 5d). 서버가 해석하지 못하는
     * 생성 블록 엔티티나 지워진 것은 false.
     */
    default boolean blockEntitySetStateNow(World world, Object blockEntity, int stateId) {
        throw new UnsupportedOperationException("blockEntitySetStateNow");
    }

    /**
     * 손잡이의 클라이언트 갱신 태그(바닐라 getUpdatePacket 이 싣는 getUpdateTag — Paper 처럼 영속 데이터를 뺀 것, 새 트리). 그 종류가 갱신 패킷을 보내지
     * 않으면(상자 등 — 바닐라 null) null. 서버에 틀이 없는 생성 블록 엔티티도 null(청크 패킷에도 싣지 않는다). 살아 있는 것은 그 칸의 주인 스레드, 떨어진 것은 아무 스레드.
     */
    default org.domi.furnace.api.nbt.NbtCompound blockEntityUpdateTagNow(Object blockEntity) {
        throw new UnsupportedOperationException("blockEntityUpdateTagNow");
    }

    /**
     * 게임 이벤트(진동)를 그 자리에서 바로 보낸다 — NMS {@code ServerLevel.gameEvent(holder, Vec3, Context)}(2026-12-22). 그 칸의 주인 스레드만.
     * event 는 "minecraft:…" 이름, source 는 원인 엔티티(없으면 null), stateId 는 관련 블록 상태(없으면 -1).
     */
    default void gameEventNow(World world, String event, double x, double y, double z, org.domi.furnace.api.entity.Entity source, int stateId) {
        throw new UnsupportedOperationException("gameEventNow");
    }

    /**
     * 필드 리다이렉트 {@code => server}(블록 엔티티): 손잡이의 서버 블록 엔티티가 가진 같은 이름 원시형(또는 UUID) 인스턴스 필드 값. key 는
     * {@code "바닐라단순클래스이름#필드"}. 살아 있는 것은 그 칸의 주인 스레드에서, 떨어진 것은 아무 스레드. 그런 필드가 없거나 아직 해석하지 않은 생성 블록
     * 엔티티면 IllegalArgumentException.
     */
    default Object blockEntityNamedFieldNow(Object blockEntity, String key) {
        throw new UnsupportedOperationException("blockEntityNamedFieldNow");
    }

    /**
     * 주인 스레드: 스포너 블록 엔티티의 BaseSpawner 조작 하나(getSpawner 보기 — 수레의 {@link EntityEdit.OnSpawner} 와 같은 op, 위치는 블록의 칸).
     * 스포너 블록 엔티티가 아니면 IllegalArgumentException.
     */
    default Object blockEntitySpawnerOpNow(org.domi.furnace.api.world.World world, Object blockEntity, EntityEdit.OnSpawner op) {
        throw new UnsupportedOperationException("blockEntitySpawnerOpNow");
    }

        /** 전리품 용기 블록 엔티티의 다시 채우기 기록 조작 하나({@link EntityEdit.OnLootable}). 스레드 규칙은 {@link #blockEntityNamedFieldNow} 와 같다. 전리품 용기가 아니면 IllegalArgumentException. */
    default Object blockEntityLootableNow(org.domi.furnace.api.world.World world, Object blockEntity, EntityEdit.OnLootable op) {
        throw new UnsupportedOperationException("blockEntityLootableNow");
    }

    /**
     * 주인 스레드: 명령 블록 블록 엔티티의 BaseCommandBlock 필드 하나 읽기·쓰기({@link EntityEdit.OnCommandBlock} — 명령 블록 수레와 같은 op).
     * 명령 블록이 아니면 IllegalArgumentException.
     */
    default Object blockEntityCommandBlockNow(org.domi.furnace.api.world.World world, Object blockEntity, EntityEdit.OnCommandBlock op) {
        throw new UnsupportedOperationException("blockEntityCommandBlockNow");
    }

    /**
     * 주인 스레드: 블록 엔티티가 아이템에서 받아 둔(그 종류가 읽지 않은) 컴포넌트 — 이름 → SNBT(바닐라 BlockEntity.components). 해석한 서버 블록
     * 엔티티가 아니면 IllegalArgumentException.
     */
    default java.util.Map<String, String> blockEntityComponentsNow(Object blockEntity) {
        throw new UnsupportedOperationException("blockEntityComponentsNow");
    }

    /** {@link #blockEntityComponentsNow} 의 쓰기 — 바닐라 setComponents 처럼 통째로 바꾼다(저장 표시·패킷 없음). 알 수 없는 컴포넌트·잘못된 값이면 IllegalArgumentException. */
    default void blockEntitySetComponentsNow(Object blockEntity, java.util.Map<String, String> components) {
        throw new UnsupportedOperationException("blockEntitySetComponentsNow");
    }

    /** {@link #blockEntityNamedFieldNow} 의 쓰기 — 바닐라 필드 대입처럼 값만 바꾼다(저장 표시·패킷 없음). final 필드·형이 다른 값은 IllegalArgumentException. */
    default void blockEntitySetNamedFieldNow(Object blockEntity, String key, Object value) {
        throw new UnsupportedOperationException("blockEntitySetNamedFieldNow");
    }

    /** 아무 스레드: 레벨에 놓이지 않은 블록 엔티티(그 상태, tag 내용)의 클라이언트 갱신 태그. 갱신 패킷을 보내지 않는 종류·블록 엔티티가 없는 상태면 null. */
    default org.domi.furnace.api.nbt.NbtCompound detachedBlockEntityUpdateTag(int stateId, org.domi.furnace.api.nbt.NbtCompound tag) {
        throw new UnsupportedOperationException("detachedBlockEntityUpdateTag");
    }

    /**
     * 주인 스레드: 바닐라 정적 BlockEntity.setChanged(level, pos, state) — 그 청크 저장 표시(로드돼 있을 때), 그 칸 블록이 공기가 아니면 비교기 쪽 알림
     * (updateNeighbourForOutputSignal). 로드돼 있지 않으면 false.
     */
    boolean blockEntityChangedNow(World world, int x, int y, int z);

    /**
     * 틱 스레드가 아닌 스레드가 결과를 막고 기다릴 짧은 작업을 그 칸의 주인 region 에 보낸다(블록 엔티티 저장 왕복). 결과·실행 스레드는
     * {@code world.scheduler(pos).submit(task)} 와 같고, 주인이 틱 사이에 쉬고 있으면 다음 틱 머리를 기다리지 않고 곧바로 돈다(명령 큐 문과 같은
     * drain 차례·예산 — 예산을 넘으면 예전처럼 다음 틱 머리). 작업 하나가 한 틱(50ms)씩 걸려 FAWE 가 상자 512개를 12초에 지우던 것(T-198 실측)을 푼다.
     */
    default <T> java.util.concurrent.CompletableFuture<T> submitAwaited(World world, int x, int y, int z, java.util.function.Supplier<T> task) {
        return world.scheduler(new org.domi.furnace.api.world.BlockPos(x, y, z)).submit(task);
    }

    /**
     * 아무 스레드: 레벨에 놓이지 않은 블록 엔티티에 tag 를 실었다가 다시 저장한 꼴(바닐라 loadWithComponents → saveWithoutMetadata, id 포함). 그 상태가
     * 블록 엔티티를 만들지 않으면 null.
     */
    org.domi.furnace.api.nbt.NbtCompound normalizeBlockEntityNbt(int stateId, org.domi.furnace.api.nbt.NbtCompound tag);

    // ------------------------------------------------------------------ 빛 다시 계산(T-197)

    /** 청크 좌표 콜백. */
    @FunctionalInterface
    interface ChunkCallback {
        void accept(int chunkX, int chunkZ);
    }

    /**
     * 아무 스레드, 기다리지 않음. Paper(Starlight) {@code ThreadedLevelLightEngine#starlight$serverRelightChunks} 의 서버 쪽 구현이다.
     *
     * <p>chunkX[i]·chunkZ[i] 중 지금 로드된 청크만 받는다(순서 유지, 같은 청크는 한 번).
     * 받은 청크는 빛을 지금 블록으로 처음부터 다시 계산해 그 청크에만 끼운다. 둘레 청크의 빛은 그대로다(Paper 와 같다).
     * 끼운 청크는 저장 대상이 되고, 그 청크를 보는 모든 플레이어에게 전 섹션 빛 갱신 패킷이 간다.
     *
     * <p>청크마다 끝나면 chunkDone 을, 모두 끝나면 allDone(받은 수)을 부른다.
     * 요청마다 콜백 전용 스레드 한 줄에서 끝난 차례대로 부른다(Paper 는 빛 일꾼 한 스레드다).
     * 돌려주는 값은 받은 수다. 받은 청크는 끝날 때까지 내려가지 않는다. 콜백은 null 이어도 된다.
     */
    int relightChunks(World world, int[] chunkX, int[] chunkZ, ChunkCallback chunkDone, java.util.function.IntConsumer allDone);

    // ------------------------------------------------------------------ 빛 읽기·검사(T-205) — Paper 빛 엔진 표면(층 듣기·checkBlock·getRawBrightness)의 서버 몫
    // 빛 섹션 번호는 바닐라 SectionPos.y(절대값)다. 빛 섹션은 블록 섹션 아래위로 하나씩 더 있다(바닐라 getMinLightSection = 최저 섹션 − 1).

    /** 그 차원에 하늘빛이 있는가(바닐라 DimensionType.hasSkyLight). 아무 스레드. */
    boolean hasSkyLight(World world);

    /** 주인 스레드. 그 청크가 로드돼 있고 빛이 켜져 있는가(바닐라·Paper isLightCorrect 이고 LIGHT 단계 이상). 로드돼 있지 않으면 false. */
    boolean lightReadyNow(World world, int chunkX, int chunkZ);

    /**
     * 주인 스레드. 그 칸의 저장된 빛 값이다(sky 면 하늘빛, 아니면 블록빛, 0~15).
     * 로드돼 있지 않거나, 빛 자료가 없거나, 서버 빛 배열 높이 밖이면 -1 이다.
     * 빛 섹션 범위 밖 규칙은 부르는 쪽이 정한다(서버 빛 배열은 오버월드 빛 섹션 범위만 가진다).
     */
    int lightNow(World world, int x, int y, int z, boolean sky);

    /** 주인 스레드. 빛 섹션 하나의 니블 배열 사본이다(2048 바이트, 바닐라 DataLayer 순서 YZX). 로드돼 있지 않거나 빛 자료가 없거나 빛 섹션 범위 밖이면 null. */
    byte[] lightLayerNow(World world, int chunkX, int sectionY, int chunkZ, boolean sky);

    /**
     * 아무 스레드, 기다리지 않음. 그 칸의 빛 검사를 건다(Paper {@code LevelLightEngine#checkBlock}).
     * 그 칸의 블록이 바뀌었을 수 있으니 하늘빛 원천과 두 빛을 지금 블록으로 다시 본다.
     *
     * <p>계산은 그 청크 주인 region 의 다음 빛 계산(틱 끝)에서 하고, 바뀐 빛은 저장 대상이 되며 보는 플레이어에게 간다.
     * 다른 스레드에서 부르면 주인에게 보내고(주인이 그 청크의 거울 쓰기를 먼저 들여온다), 빛 다시 계산(relight)이 그 둘레를 계산하는 동안에는 끼운 뒤로 미룬다.
     * 높이 밖이거나 로드되지 않았거나 빛이 켜지지 않은 청크는 버린다(Paper 와 같다).
     * 받았으면 true 다(다른 스레드에서는 주인에게 보냈으면 true).
     */
    boolean checkLight(World world, int x, int y, int z);

    // ------------------------------------------------------------------ 레벨 공통(T-211 3단계)

    /** 아무 스레드. 이 서버에 켜진 기능 플래그 이름(바닐라 등록 순서, 예: "minecraft:vanilla") — 바닐라 {@code Level#enabledFeatures}. */
    default List<String> enabledFeatureFlags() { throw new UnsupportedOperationException("enabledFeatureFlags"); }

    /**
     * 바닐라 {@code Level#getCurrentDifficultyAt}: {난이도 번호, 실효 난이도}. 청크가 로드돼 있으면 그 칸 주인 스레드(빌림 포함)에서만 — 아니면
     * ThreadOwnershipException — 그 청크의 머문 시간·달 밝기를 넣고, 로드돼 있지 않으면 아무 스레드에서 둘 다 0 으로 계산한다.
     */
    default float[] currentDifficultyNow(World world, int x, int y, int z) { throw new UnsupportedOperationException("currentDifficultyNow"); }

    /**
     * 주인 스레드. 바닐라 {@code Level#destroyBlock(pos, drop, breaker, maxUpdateDepth)} — 부순 블록이 있었고 바꿨으면 true.
     * breaker 는 null 이거나 이 스레드가 가진 엔티티(아니면 IllegalArgumentException). 청크가 로드돼 있지 않으면 false.
     */
    default boolean destroyBlockNow(World world, int x, int y, int z, boolean drop, org.domi.furnace.api.entity.Entity breaker, int maxUpdateDepth) {
        throw new UnsupportedOperationException("destroyBlockNow");
    }

    /**
     * 주인 스레드. 바닐라 {@code Clearable#clearContent}: {@link #blockEntityNow} 가 준 서버 블록 엔티티의 내용을 바닐라처럼 비운다
     * (주크박스는 재생을 멈추고, 장식 단지는 전리품을 먼저 푼다). 비울 수 있는 종류가 아니거나 서버가 모르는 블록 엔티티면 false.
     */
    default boolean clearBlockEntityContentNow(World world, Object blockEntity) { throw new UnsupportedOperationException("clearBlockEntityContentNow"); }

    // ------------------------------------------------------------------ NMS 엔티티(T-212: FAWE 엔티티 복사·지우기)

    /**
     * 그 엔티티를 가진 스레드(전역 빌림 포함). 바닐라 {@code Entity#save}: 승객(탄 것은 탈것이 저장)·저장하지 않는 종류(플레이어)·저장하지 않는 지움 이유면
     * null, 아니면 "id" 가 든 저장 NBT(승객까지). 엔티티가 이미 사라졌으면 null(Paper 에서 지워진 엔티티의 save 는 거짓). 주인이 아니면 ThreadOwnershipException.
     */
    default org.domi.furnace.api.nbt.NbtCompound entitySaveNow(org.domi.furnace.api.entity.Entity entity) {
        throw new UnsupportedOperationException("entitySaveNow");
    }

    /**
     * 그 엔티티를 가진 스레드(전역 빌림 포함). 바닐라 {@code Entity#discard} — 지움 이유 DISCARDED, 이벤트 없음(Paper 도 원인이 없으면 EntityRemoveEvent 를 내지 않는다).
     * 이미 사라졌으면 아무 일도 하지 않는다. 플레이어는 IllegalArgumentException. 주인이 아니면 ThreadOwnershipException.
     */
    default void entityDiscardNow(org.domi.furnace.api.entity.Entity entity) { throw new UnsupportedOperationException("entityDiscardNow"); }

    /**
     * 그 엔티티를 가진 스레드(전역 빌림 포함). 바닐라 {@code Entity#saveAsPassenger}: {@link #entitySaveNow} 와 같되 승객이어도 저장한다. 저장하지 않는
     * 종류(플레이어)·저장하지 않는 지움 이유·이미 사라진 엔티티는 null. 주인이 아니면 ThreadOwnershipException.
     */
    default org.domi.furnace.api.nbt.NbtCompound entitySaveAsPassengerNow(org.domi.furnace.api.entity.Entity entity) {
        throw new UnsupportedOperationException("entitySaveAsPassengerNow");
    }

    /**
     * 그 엔티티를 가진 스레드(전역 빌림 포함). 바닐라 {@code Entity#remove(reason)} — reason 은 바닐라 지움 이유 이름(KILLED·DISCARDED·…), 이벤트 없음
     * (Paper 도 원인이 없으면 EntityRemoveEvent 를 내지 않는다). 이미 사라졌으면 아무 일도 하지 않는다. 플레이어는 IllegalArgumentException.
     */
    default void entityRemoveNow(org.domi.furnace.api.entity.Entity entity, String reason) { throw new UnsupportedOperationException("entityRemoveNow"); }

    /**
     * {@link #entityRemoveNow(org.domi.furnace.api.entity.Entity, String)} 에 Paper 지움 원인(EntityRemoveEvent.Cause 이름, null 이면 원인 없음)을 더한 꼴:
     * 원인이 있으면 지우기 직전 EntityRemoveEvent 를 낸다(Paper {@code remove(reason, cause)}·{@code discard(cause)}).
     */
    default void entityRemoveNow(org.domi.furnace.api.entity.Entity entity, String reason, String cause) {
        if (cause == null) {
            entityRemoveNow(entity, reason);
            return;
        }
        throw new UnsupportedOperationException("entityRemoveNow(cause)");
    }

    /**
     * 그 종류(바닐라 이름, 예: minecraft:cat)의 바닐라 처음 칸 값, 칸 번호 순(엔티티 데이터 설계 3.1) — {@link #detachedEntityData}(kind, 빈 목록)와 같고
     * 종류마다 한 번 만들어 둔다. 아무 스레드. 서버가 만들 수 없는 종류(플레이어·낚시찌 외 공장 없는 종류)는 IllegalArgumentException.
     */
    default java.util.List<EntityDataSlot> entityDataDefaults(String kind) { throw new UnsupportedOperationException("entityDataDefaults"); }

    /** 서버의 엔티티 번호 발급 상태 그 자체(NMS {@code Entity.ENTITY_COUNTER} — 플러그인이 가짜 엔티티 번호를 여기서 올려 받는다). */
    default java.util.concurrent.atomic.AtomicInteger entityIdCounter() { throw new UnsupportedOperationException("entityIdCounter"); }

    /**
     * 서버 전역 엔티티 번호를 잡는다(엔더 드래곤은 본체+파트 9개를 연달아 잡고 첫 번호를 돌려준다 — 바닐라 생성자의 번호 발급과 같다. kind = 바닐라 이름, 예: minecraft:cow)(바닐라 {@code Entity} 생성자의 번호 발급과 같은 때: NMS {@code EntityType#create}). 월드에 넣을 때 {@link EntityOp.EntityId} 로 같은 번호를 쓴다.
     */
    default int reserveEntityId(World world, String kind) {
        throw new UnsupportedOperationException("reserveEntityId");
    }

    /**
     * 아직 월드에 없는 NMS 엔티티의 칸(엔티티 데이터 설계 3.2): 서버가 어느 월드에도 속하지 않은 빈 레벨에서 그 종류를 만들어 ops 를
     * {@link #addNmsEntityNow} 와 같은 길로 차례로 재생한 뒤 칸을 읽고 버린다. 서버 엔티티 정의 한 곳만 정답이다(로드한 태그·setter 의 칸 효과 포함).
     * 전역 엔티티 번호·월드 난수를 쓰지 않는다. 아무 스레드. 만들 수 없는 종류는 IllegalArgumentException.
     */
    default java.util.List<EntityDataSlot> detachedEntityData(String kind, java.util.List<EntityOp> ops) {
        throw new UnsupportedOperationException("detachedEntityData");
    }

    /**
     * {@link #detachedEntityData} 를 이어서 쓰는 꼴: 빈 레벨의 엔티티를 버리지 않고 쥐고 있어, 조작이 하나 붙을 때마다 그 조작만 재생한다
     * (월드 밖 엔티티에 조작이 n 개 쌓이면 매번 처음부터 재생하는 n² 을 n 으로). 결과는 같은 ops 로 {@link #detachedEntityData} 를 부른 것과 같다.
     * 만들 수 없는 종류는 IllegalArgumentException.
     */
    default DetachedEntityData openDetachedEntityData(String kind, java.util.List<EntityOp> ops) {
        throw new UnsupportedOperationException("openDetachedEntityData");
    }

    /**
     * 월드 밖 엔티티 하나의 칸 재생 상태({@link #openDetachedEntityData}). 아무 스레드(안에서 동기화한다). 어떤 조작이 실패하면 그 뒤로는 늘 그 예외를
     * 다시 던진다 — 처음부터 재생할 때도 그 조작에서 늘 실패하는 것과 같다.
     */
    /**
     * 서버 엔티티 난수 보기(호환 {@code Entity.random}). 바닐라처럼 같은 난수 객체를 돌려 호출 순서·수열이 같다. 주인 스레드(월드 밖이면 그 세션 잠금 안)에서만 부른다.
     * 이름이 {@link EntityOp.EntityRandom}(씨앗 조작)과 겹쳐 보기 꼴은 {@code EntityRandomView} 다.
     */
    interface EntityRandomView extends org.domi.furnace.api.internal.port.PortRandom {
        /** 바닐라 {@code LegacyRandomSource#setSeed}(가우스 보관값도 지운다). */
        void setSeed(long seed);

        /** 지금 상태. */
        EntityOp.RandomState state();
    }

    interface DetachedEntityData {
        /** 지금 칸, 칸 번호 순. */
        java.util.List<EntityDataSlot> slots();

        /** 조작 하나를 더 재생하고 지금 칸을 돌려준다. {@link EntityOp.EntityRandom} 은 맨 앞에만 올 수 있어 여기서는 IllegalArgumentException. */
        java.util.List<EntityDataSlot> apply(EntityOp op);

        /**
         * 샌드박스 몹의 목표 보기(몹 목표 설계 M3): 몹이 아니면 null. 읽기만 쓴다 — 바꾸는 것은 {@link EntityOp} 의 목표 조작을 {@link #apply} 로. 이 객체의 잠금
         * 안에서 돈다(아무 스레드). 플러그인 코드를 이 안에서 부르지 않는다.
         */
        default MobGoals mobGoals() { return null; }

        /**
         * 샌드박스 몹 길찾기의 읽기 하나({@link NavEdit.Kind}·{@code Held}·{@code Test}·{@code Get}·{@code GetNamedField}, 또는 그것을 감싼 {@code On}). 바꾸는 조작은 {@link EntityEdit.OnNav} 를
         * {@link #apply} 로. 월드가 필요한 조작(길 찾기·움직이기)이면 IllegalArgumentException.
         */
        default Object navigation(NavEdit read) { throw new UnsupportedOperationException("navigation"); }

        /**
         * 월드에 있는 엔티티의 조작 가운데 읽기 하나를 샌드박스 엔티티로: 두뇌의 기억·활동·일정({@link EntityEdit.OnBrain}), 막대 가속 상태({@link EntityEdit.OnSteering}).
         * 바꾸는 조작은 {@link #apply} 로 한다. 월드가 필요하거나 읽기가 아니면 IllegalArgumentException.
         */
        default Object readEdit(EntityEdit read) { throw new UnsupportedOperationException("readEdit"); }

        /** 샌드박스 서버 엔티티로 읽기 전용 몸통을 돌린다({@link DetachedPortReceiver}). 이 객체의 잠금 안에서(아무 스레드). */
        default <T> T portRead(java.util.function.Function<Object, T> call) { throw new UnsupportedOperationException("portRead"); }

        /** 목표 조작의 ref 에 묶인 샌드박스 서버 객체(없으면 null). */
        default Object goalRef(Object ref) { return null; }

        /**
         * 샌드박스 엔티티의 지금 몸 크기 {너비, 키, 눈높이}(바닐라 getBbWidth·getBbHeight·getEyeHeight). 재생한 칸(자세·아기·크기)에 따라 서버 엔티티의
         * refreshDimensions 가 정한 값이다 — 월드에 넣은 뒤와 같은 규칙. 이 객체의 잠금 안에서 읽는다(아무 스레드).
         */
        default float[] dimensions() { throw new UnsupportedOperationException("dimensions"); }

        /** 샌드박스 엔티티의 지금 충돌 상자(바닐라 getBoundingBox — 재생한 자리·몸 크기, 걸린 엔티티 같은 종류별 상자 규칙 그대로). 이 객체의 잠금 안에서 읽는다(아무 스레드). */
        default org.domi.furnace.api.world.Aabb boundingBox() { throw new UnsupportedOperationException("boundingBox"); }

        /** 이 엔티티의 UUID(바닐라 생성자의 난수 선택 또는 {@link EntityOp.SetUuid}) — 넣은 엔티티와 같다(같은 씨앗). 이 객체의 잠금 안에서 읽는다. */
        default java.util.UUID entityUuid() { throw new UnsupportedOperationException("entityUuid"); }

        /**
         * 이 엔티티의 상태 손잡이가 구현하는 API 인터페이스(EntityState 와 그 하위: LivingEntityState·ArmorStandState). 호환 계층이 그 형의 기록 프록시를 만든다.
         */
        default java.util.List<Class<?>> stateTypes() { throw new UnsupportedOperationException("stateTypes"); }

        /**
         * 읽기 호출 {@link EntityOp.StateCall#path}(기록하지 않는다)를 샌드박스 엔티티의 상태 손잡이에 부른 결과. 이 객체의 잠금 안에서(아무 스레드). 상태를 바꾸는
         * 호출은 여기서 부르지 않는다 — {@link #apply} 로(그래야 기록과 한 번만 재생된다).
         */
        default Object read(java.util.List<Call> path) { throw new UnsupportedOperationException("read"); }

        /** 가장 최근 {@link #apply} 한 {@link EntityOp.StateCall} 의 결과(바로 그 apply 를 부른 같은 잠금 구간 안에서 읽는다). 아니었으면 null. */
        default Object lastResult() { throw new UnsupportedOperationException("lastResult"); }

        /**
         * 샌드박스 엔티티를 지금까지 재생한 상태 그대로 저장한 NBT(바닐라 {@code Entity#save}(withId, 승객까지)·{@code saveWithoutId}("id" 없이, /data get 과 같은 내용)).
         * 월드에 넣은 뒤 서버가 저장하는 꼴과 같다. 이 객체의 잠금 안에서 읽는다(아무 스레드). 저장하지 않는 종류면 null.
         */
        default org.domi.furnace.api.nbt.NbtCompound save(boolean withId) { throw new UnsupportedOperationException("save"); }

        /** 샌드박스 엔티티의 {@code addAdditionalSaveData} 가 적은 것({@link EntityEdit.SaveAdditional}). */
        default org.domi.furnace.api.nbt.NbtCompound saveAdditional() { throw new UnsupportedOperationException("saveAdditional"); }

        /**
         * 샌드박스 엔티티의 효과 변경 이벤트(Paper {@code EntityPotionEffectEvent} — 월드 밖 엔티티도 Paper 는 부른 때 낸다)를 받을 처리기. 이 뒤에 {@link #apply} 하는
         * {@link EntityOp.StateCall} 이 효과를 바꾸면 서버가 처리기를 부른다(그 호출을 하는 스레드에서, 이 객체의 잠금 안에서). 처리기가 -1 을 돌려주면 그 변경은 취소되고 0/1 은
         * 같은 종류가 있을 때 덮을지다. 서버는 결정을 {@link EntityOp.StateCall#potionDecisions} 에 남겨, 다시 재생할 때 이벤트 없이 같은 결정을 쓴다. 처리기가 없으면 이벤트가 없다.
         * <p>주의: 처리기는 이 객체의 잠금 안에서 돈다(결정이 그 자리에서 필요하다) — 처리기 안에서 다른 스레드의 끝을 기다리면 그 스레드가 이 엔티티를 건드릴 때 교착한다(같은 스레드의 되부름은 괜찮다).
         * 처리기가 던지면 효과를 쓰던 도중에 멈춘 것이므로 이 세션은 잠기고(뒤의 호출은 같은 예외) 조작 목록에는 그 호출이 남지 않는다.
         */
        default void potionHook(PotionHook hook) { throw new UnsupportedOperationException("potionHook"); }

        /**
         * 월드 밖에서 서로 태운 연결을 이 세션들에도 거울처럼 둔다(규칙 판정용 — 넣을 때는 서버가 묶음에서 새로 태운다). {@code vehicle} 은 다른 세션.
         * force 가 아니면 승객 쪽 canRide·탈것 쪽 canAddPassenger 를 본다(보트 2명·수레 1명·다시 타기 기다림). 탔으면 true. 두 세션을 함께 만지므로 부르는 쪽이
         * 두 엔티티의 연결 변경을 한 잠금으로 직렬화한다 — 이 세 메서드는 세션 잠금을 잡지 않는다(효과 처리기가 세션 잠금을 쥔 채 도는 동안 교착하지 않게). 이벤트는 내지 않는다(월드 밖은 valid 가 아니다).
         */
        default boolean ride(DetachedEntityData vehicle, boolean force) { throw new UnsupportedOperationException("ride"); }

        /** 탈것에서 내린다(연결만). 타 있었으면 true. */
        default boolean dismount() { throw new UnsupportedOperationException("dismount"); }

        /** 승객을 모두 내린다(연결만). 있었으면 true. */
        default boolean eject() { throw new UnsupportedOperationException("eject"); }

        /** 샌드박스 엔티티의 영속 데이터(BukkitValues)의 사본 보기. 이 객체의 잠금 안에서. */
        default org.domi.furnace.api.persistence.PersistentDataView persistentData() { throw new UnsupportedOperationException("persistentData"); }

        /** 샌드박스 엔티티의 바닐라 필드 하나({@link EntityEdit.GetField} 와 같은 값 꼴). 이 객체의 잠금 안에서 읽는다(아무 스레드). */
        default Object field(EntityField field) { throw new UnsupportedOperationException("field"); }

        /** 샌드박스 엔티티의 같은 이름 필드({@link EntityEdit.GetNamedField} 와 같은 값 꼴). 이 객체의 잠금 안에서 읽는다(아무 스레드). */
        default Object namedField(String key) { throw new UnsupportedOperationException("namedField"); }

        /** 샌드박스 엔티티의 난수({@link EntityEdit.GetRandom} 과 같은 보기). 이 객체의 잠금 안에서 부르고, 부른 뒤 {@link EntityRandomView#state()} 를 기록한다. */
        default EntityRandomView random() { throw new UnsupportedOperationException("random"); }

        /**
         * 영속 데이터를 고친다. 콜백은 사본에 돌려 성공해야 샌드박스 엔티티에 반영한다(콜백이 던지면 아무것도 바뀌지 않고 그 예외를 던진다 — 샌드박스와
         * 호출 기록이 어긋나지 않게). 돌려줌: 고친 뒤의 영속 데이터 전체({@link EntityOp.SetPersistentData} 로 기록해 넣을 때 재생). 이 객체의 잠금 안에서 부른다.
         */
        default org.domi.furnace.api.nbt.NbtCompound editPersistentData(java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
            throw new UnsupportedOperationException("editPersistentData");
        }
    }

    /** 월드 밖 엔티티의 효과 변경 이벤트 처리기: old·neu 는 한쪽이 null 일 수 있다. -1 취소, 아니면 덮을지(1/0). */
    @FunctionalInterface
    interface PotionHook {
        int decide(org.domi.furnace.api.entity.MobEffect oldEffect, org.domi.furnace.api.entity.MobEffect newEffect,
                   org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action action, boolean override);
    }

    /**
     * 칸 하나: 바닐라 {@code DataItem} 의 initialValue(defineSynchedData 값 — getNonDefaultValues 의 기준), value(지금 값), dirty(packDirty 가 보낼 것).
     * 생성자가 엔티티 난수로 고르는 칸(좀비 주민 직업)은 서버가 그 엔티티 하나에서 고른 값이다(바닐라도 생성마다 다르다).
     */
    record EntityDataSlot(int index, org.domi.furnace.api.packet.clientbound.ClientboundSetEntityDataPacket.Value definedValue,
                          org.domi.furnace.api.packet.clientbound.ClientboundSetEntityDataPacket.Value value, boolean dirty) {}

    /**
     * 칸 (x, z) 의 주인 스레드(전역 빌림 포함). NMS 로 만든 엔티티(바닐라 {@code EntityType#create} 뒤 아직 월드에 없는 것)를 서버 엔티티로 만들어
     * ops 를 차례로 재생(바닐라 {@code Entity#load}·{@code absMoveTo}·{@code setUUID})하고, spawnReason(Bukkit 이름, null 이면 서버 기본)을 붙여 월드에 넣는다.
     * spawnReason 은 스폰 이벤트에 실리고, 엔티티에 아직 이유가 없을 때만(저장에서 읽지도 플러그인이 정하지도 않음) 그 엔티티의 이유가 된다(Paper {@code addEntity}).
     * fireEvents 면 Paper {@code ServerLevel#addFreshEntity(entity, reason)} — 스폰 이벤트를 내고, 빈 아이템 엔티티는 넣지 않는다. 아니면 Paper
     * {@code EntityLookup#addNewEntity} — 이벤트 없이 넣는다. (x, z) 는 재생 뒤 자리여야 한다(아니면 ThreadOwnershipException).
     * 넣었으면 {@link NmsEntityAdd#added} 가 그 핸들, 넣지 못했으면(UUID 겹침·이벤트 취소·처리기가 지움·청크가 로드되지 않음) null 이고,
     * {@link NmsEntityAdd#discarded} 는 Paper 가 그 엔티티를 지우는 경우(스폰 이벤트 취소·처리기가 지움 — {@code CraftEventFactory#doEntityAddEventCalling})만 참.
     * id 를 서버가 만들 수 없으면 IllegalArgumentException.
     */
    default NmsEntityAdd addNmsEntityNow(World world, int x, int z, String id, java.util.List<EntityOp> ops, String spawnReason, boolean fireEvents) {
        throw new UnsupportedOperationException("addNmsEntityNow");
    }

    /**
     * 칸 (x, z) 의 주인 스레드(전역 빌림 포함). 바닐라 {@code EntityType#loadEntityRecursive} 로 만든 엔티티 묶음(탈것과 승객)을 서버 엔티티로 만들어 ops 를
     * 재생하고 승객을 강제로 태운 뒤(태울 수 없으면 그 승객과 그 위는 빠진다), 서버의 승객 함께 넣기(이벤트 냄, 하나라도 취소하면 전부 안 넣음)로 넣는다.
     * 돌려줌: 뿌리부터 깊이 우선 차례(바닐라 getSelfAndPassengers)로 spec 마다 넣은 핸들(못 넣은 것은 null)과 {@link GroupResult}(UUID 겹침과 이벤트 취소를 구분).
     * 승객은 넣기 전에 탈것 위치로 옮긴다(바닐라는 다음 틱 positionRider 가 하는 일 — 묶음이 한 region 에 들게).
     */
    default NmsGroupAdd addNmsEntityWithPassengersNow(World world, int x, int z, NmsEntitySpec root, String spawnReason) {
        throw new UnsupportedOperationException("addNmsEntityWithPassengersNow");
    }

    /** {@link #addNmsEntityWithPassengersNow} 의 엔티티 하나: 종류 이름, 재생할 조작, 태울 승객. */
    record NmsEntitySpec(String id, java.util.List<EntityOp> ops, java.util.List<NmsEntitySpec> passengers) {}

    /**
     * 호환 계층의 몹 목표 정체성 객체(몹 목표 설계 M3) — 목표 조작 기록의 ref 로 쓰면, 넣을 몹의 재생을 마친 뒤(스폰 이벤트 전, 주인 스레드) 서버가
     * 짝지은 진짜 서버 목표·감싼 목표로 {@link #bindWorld} 를 부른다. 짝이 없는 ref 는 부르지 않는다.
     */
    interface GoalRef {
        /** 진짜 서버 객체로 옮긴다. 돌려준 보기 shim(없으면 null)을 서버가 그 객체의 보기로 붙인다. */
        Object bindWorld(Object server);
    }

    /** {@link #addNmsEntityNow} 의 결과: 넣은 엔티티(못 넣었으면 null)와, 못 넣은 엔티티를 Paper 처럼 지운 것으로 볼지. */
    record NmsEntityAdd(org.domi.furnace.api.entity.Entity added, boolean discarded, boolean uuidTaken) {
        public static final NmsEntityAdd REFUSED = new NmsEntityAdd(null, false, false);
        /** 같은 UUID 가 이미 월드에 있어 넣지 못했다(지우지 않는다). */
        public static final NmsEntityAdd UUID_TAKEN = new NmsEntityAdd(null, false, true);
    }

    /** {@link #addNmsEntityWithPassengersNow} 의 결과: 넣은 핸들(뿌리부터 깊이 우선, 못 넣은 것은 null)과 거절 이유. */
    record NmsGroupAdd(java.util.List<org.domi.furnace.api.entity.Entity> added, GroupResult result) {}

    /** 묶음 넣기의 결과: 청크가 로드되지 않음, 넣음, 묶음 안 누군가의 UUID 가 이미 월드에 있음(아무것도 안 넣음), 스폰 이벤트 취소(아무것도 안 넣음). */
    enum GroupResult { NOT_LOADED, ADDED, UUID_TAKEN, CANCELLED }

    /**
     * 바닐라 {@code new ServerPlayer(server, level, profile, clientInformation)}(T-212 다 묶음 — FAWE 가짜 플레이어): 월드·접속자 목록에 들지 않는
     * 서버 플레이어를 만들어 그 API 핸들을 준다. 자리·방향은 그 월드의 공용 스폰이다(바닐라 Player 생성자: 칸 가운데·한 칸 위, 스폰 각도, 숙임 0).
     * 연결이 없어 패킷은 버리고, 처음부터 접속이 끊긴 것으로 보인다({@code isOnline()} 거짓 — Paper 도 목록에 없는 플레이어라 거짓). 파일을 읽지도
     * 쓰지도 않는다. region 상태를 건드리지 않아 어느 스레드에서나 부를 수 있다.
     */
    default org.domi.furnace.api.entity.Player detachedPlayer(World world, java.util.UUID uuid, String name,
                                                              List<org.domi.furnace.api.entity.ProfileProperty> properties) {
        throw new UnsupportedOperationException("detachedPlayer");
    }

    /**
     * {@link #detachedPlayer} 로 만든 플레이어의 자리·방향(바닐라 {@code Entity#absMoveTo} 가 고른 값 그대로). 어느 region 에도 없는 객체라 부른 스레드가
     * 바로 쓴다. 그런 플레이어가 아니면 IllegalArgumentException.
     */
    /**
     * 필드 리다이렉트(설계 shell-refs-and-field-redirect-2026-11-27 4.7): 플레이어(접속했거나 월드 밖 가짜 플레이어)의 바닐라 인스턴스 필드 하나.
     * 어느 스레드에서든 부를 수 있다(서버 플레이어가 스스로 잠근다). 지금은 {@link EntityField#HURT_TIME}·{@link EntityField#HURT_DURATION} 만 —
     * 속도·hurtMarked 는 서버가 플레이어 속도를 바닐라처럼 계산한 뒤({@link UnsupportedOperationException}).
     */
    default Object playerField(org.domi.furnace.api.entity.Player player, EntityField field) {
        throw new UnsupportedOperationException("playerField");
    }

    /** 플레이어 {@code addDeltaMovement}: 서버 속도에 더한다(읽고 더하기를 주인 스레드 작업 안에서 한 번에 — 연달아 불러도 앞의 것이 사라지지 않는다). */
    default void addPlayerDeltaMovement(org.domi.furnace.api.entity.Player player, double x, double y, double z) {
        throw new UnsupportedOperationException("addPlayerDeltaMovement");
    }

    /** {@link #playerField} 의 쓰기. */
    default void setPlayerField(org.domi.furnace.api.entity.Player player, EntityField field, Object value) {
        throw new UnsupportedOperationException("setPlayerField");
    }

    /** {@link #detachedPlayer} 로 만든 플레이어의 네트워크 번호를 바꾼다(바닐라 {@code Entity#setId}). 다른 플레이어면 IllegalArgumentException. */
    default void renumberDetachedPlayer(org.domi.furnace.api.entity.Player player, int id) {
        throw new UnsupportedOperationException("renumberDetachedPlayer");
    }

    /**
     * 월드에 없는 가짜 플레이어의 틱 메서드({@code tick}·{@code doTick}·{@code baseTick}·{@code aiStep}) 한 번: 그 플레이어 자신의 카운터만 진행한다
     * (월드를 읽거나 쓰지 않아 어느 스레드에서나).
     */
    default void tickDetachedPlayer(org.domi.furnace.api.entity.Player player, String method) {
        throw new UnsupportedOperationException("tickDetachedPlayer");
    }

    default void moveDetachedPlayer(org.domi.furnace.api.entity.Player player, double x, double y, double z, float yRot, float xRot) {
        throw new UnsupportedOperationException("moveDetachedPlayer");
    }

    /**
     * 바닐라 {@code ServerPlayer#sendSystemMessage(Component, boolean)}: 채팅을 숨긴 클라이언트는 overlay(액션바 자리)만 받는다(NMS shim 2번 묶음).
     * 보내기 큐에 넣을 뿐이라 어느 스레드에서나 부를 수 있다.
     */
    default void sendSystemMessage(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.text.Text message, boolean overlay) {
        throw new UnsupportedOperationException("sendSystemMessage");
    }

    /**
     * 바닐라 {@code ComponentUtils#updateForEntity(source, text, subject, 0)}(Paper {@code UnsafeValues#resolveWithContext}): 글 안의 선택자·점수·NBT 를
     * 값으로 풀어 쓴다. context 는 명령 소스(보내는 쪽·자리·실행 엔티티 — null 이면 바닐라처럼 선택자·점수·NBT 는 빈 글), subject 는
     * {@code {"score":{"name":"*"}}} 가 가리키는 엔티티(null 가능). selectorsAllowed 면 소스 권한과 관계없이 선택자를 쓸 수 있고(Paper bypassSelectorPermissions),
     * 아니면 선택자는 권한 0 처럼 거부된다. 서버 스레드면 엔티티·칸의 region 을 빌려 바로, 다른 스레드면 주인 스레드의 결과를 기다린다.
     * 선택자 권한·대상이 여럿인 점수 이름 같은 명령 오류는 {@link org.domi.furnace.api.command.CommandParseException}.
     */
    default org.domi.furnace.api.text.Text resolveText(org.domi.furnace.api.text.Text text, org.domi.furnace.api.command.CommandSourceView context,
                                                      org.domi.furnace.api.entity.Entity subject, boolean selectorsAllowed)
            throws org.domi.furnace.api.command.CommandParseException {
        throw new UnsupportedOperationException("resolveText");
    }

    /**
     * 칸 (x, z) 의 주인 스레드(전역 빌림 포함). 바닐라 {@code ServerPlayerGameMode#destroyBlock(pos)}(NMS shim 3번 묶음): 그 플레이어가 손으로 부순 것과
     * 같은 길이다 — 블록 부수기 이벤트(취소하면 안 부수고 블록을 되돌려 보낸다)·드롭·경험치·도구 닳기·허기.
     * <ul>
     *   <li>접속한 플레이어: 손은 그 플레이어의 인벤토리다(main·off 는 쓰지 않고 null 을 준다). 플레이어는 다른 region 에 있어도 된다.</li>
     *   <li>{@link #detachedPlayer} 로 만든 플레이어: 넘겨 받은 두 손으로 부수고 쓴 뒤 두 손을 돌려준다.</li>
     * </ul>
     * 청크가 로드되지 않았으면 IllegalStateException, 서버 플레이어가 아니면 IllegalArgumentException.
     */
    default BlockDestroy destroyBlockAsPlayer(World world, org.domi.furnace.api.entity.Player player, int x, int y, int z,
                                              org.domi.furnace.api.item.ItemStack main, org.domi.furnace.api.item.ItemStack off) {
        throw new UnsupportedOperationException("destroyBlockAsPlayer");
    }

    /** 접속한 플레이어 인벤토리의 칸이 바뀐 횟수({@code Inventory#getTimesChanged}). 아무 스레드. */
    default int inventoryChangesNow(org.domi.furnace.api.entity.Player player) {
        throw new UnsupportedOperationException("inventoryChangesNow");
    }

    /**
     * 칸 (x, z) 의 주인 스레드. 바닐라 {@code ServerPlayerGameMode#useItemOn}: 접속한 플레이어가 지금 손에 든 것으로 그 블록을 우클릭한 것과 같은
     * 처리(PlayerInteractEvent → 블록 반응 → 아이템 사용). 거리·보호 검사와 팔 휘두르기는 하지 않는다(그것은 패킷 처리 쪽 일). face 는 바닐라
     * Direction 번호, hit* 는 맞은 점. 돌려주는 값은 InteractionResult 이름. 청크가 로드되지 않았으면 IllegalStateException.
     */
    default String useItemOnAsPlayer(World world, org.domi.furnace.api.entity.Player player, int hand, int x, int y, int z, int face,
                                     double hitX, double hitY, double hitZ, boolean inside) {
        throw new UnsupportedOperationException("useItemOnAsPlayer");
    }

    /** {@link #destroyBlockAsPlayer} 의 결과: 부쉈는가, 쓴 뒤 두 손(접속한 플레이어는 null). */
    record BlockDestroy(boolean destroyed, org.domi.furnace.api.item.ItemStack mainHand, org.domi.furnace.api.item.ItemStack offHand) {}

    /**
     * 접속한 플레이어의 손 칸 지금 값(NMS shim 5번 묶음 — {@code getMainHandItem}). 아무 스레드(인벤토리가 잠금으로 지킨다). 접속하지 않은 플레이어는
     * IllegalArgumentException. {@code mainHand} 거짓이면 왼손(창 번호 45).
     */
    default HandSlot handSlotNow(org.domi.furnace.api.entity.Player player, boolean mainHand) {
        throw new UnsupportedOperationException("handSlotNow");
    }

    /** {@link #handSlotNow} 의 결과: 창 번호(주 손은 36 + 고른 핫바 칸, 왼손은 45)와 그 칸의 지금 값. */
    record HandSlot(int windowSlot, org.domi.furnace.api.item.ItemStack stack) {}

    /**
     * 접속한 플레이어의 창 칸(플레이어 창 번호 — 갑옷 머리 5·가슴 6·다리 7·발 8) 지금 값(NMS shim 5번 묶음 — {@code getItemBySlot}). 아무 스레드
     * ({@link #handSlotNow} 와 같은 잠금). 접속하지 않은 플레이어는 IllegalArgumentException.
     */
    default org.domi.furnace.api.item.ItemStack windowSlotNow(org.domi.furnace.api.entity.Player player, int windowSlot) {
        throw new UnsupportedOperationException("windowSlotNow");
    }

    /** 그 창 칸이 아직 expect(같은 값)이면 now 로 바꾸고 true — 그새 바뀌었으면 손대지 않고 false(비교 교체). 아무 스레드. */
    default boolean replaceSlotNow(org.domi.furnace.api.entity.Player player, int windowSlot, org.domi.furnace.api.item.ItemStack expect,
                                   org.domi.furnace.api.item.ItemStack now) {
        throw new UnsupportedOperationException("replaceSlotNow");
    }

    /** 그 창 칸을 now 로 바꾼다(비교 없이 — 바닐라 {@code Inventory#setItem}). 접속하지 않은 플레이어는 IllegalArgumentException. 아무 스레드. */
    default void setWindowSlotNow(org.domi.furnace.api.entity.Player player, int windowSlot, org.domi.furnace.api.item.ItemStack now) {
        throw new UnsupportedOperationException("setWindowSlotNow");
    }

    /**
     * 바닐라 {@code Inventory#add(ItemStack)}: 손상 없는 스택은 같은 아이템 칸(든 칸 → 왼손 → 0..35)에 먼저 합치고 남은 것은 빈 칸에 넣는다. 못 넣은 나머지
     * (다 넣었으면 EMPTY — 크리에이티브처럼 무한 재료이고 하나도 못 넣었으면 EMPTY)를 돌려준다. 접속하지 않은 플레이어는 IllegalArgumentException. 아무 스레드.
     */
    default org.domi.furnace.api.item.ItemStack addToInventoryNow(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.item.ItemStack stack) {
        throw new UnsupportedOperationException("addToInventoryNow");
    }

    /**
     * 열린 창이 바뀌었는지 보는 값(바닐라 {@code ServerPlayer.containerMenu} 객체 자체 — 같은 창이면 같은 객체). 서버 안의 창 형식을 밖으로 내지 않으려
     * Object 로 준다(비교만 하라). 아직 창이 만들어지지 않은 플레이어는 null. 아무 스레드(잠금 없이).
     */
    default Object menuTokenNow(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("menuTokenNow"); }

    /** 모루 창의 지금 값. 칸: 0 레벨 비용, 1 재료 소모 개수, 2 비용 한계, 3 마법 부여 레벨 제한 우회(0·1). */
    int ANVIL_COST = 0, ANVIL_MATERIAL_COUNT = 1, ANVIL_MAXIMUM_COST = 2, ANVIL_BYPASS = 3;

    /** {@code menuTokenNow} 의 창이 모루면 그 값, 아니면 null. */
    default Integer anvilValueNow(Object menuToken, int field) { return null; }

    /** 위의 쓰기. 모루 창이 아니면 false. */
    default boolean anvilSetNow(Object menuToken, int field, int value) { return false; }

    /** 모루 창의 이름 칸(모루 창이 아니거나 아직 없으면 null). */
    default String anvilNameNow(Object menuToken) { return null; }

    /** 바닐라 {@code ServerPlayer.nextContainerCounter}: 서버가 창을 열 때 쓰는 그 번호표를 하나 올려 준다(1..100 순환). 메뉴 잠금 안에서. */
    default int nextContainerCounterNow(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("nextContainerCounterNow"); }

    /** 바닐라 {@code ServerGamePacketListenerImpl#teleport(Location)}(Paper internalTeleport): 이벤트 없이 좌표·각도를 정하고 클라이언트에 보정 위치를 보낸다. */
    default void playerCorrectNow(org.domi.furnace.api.entity.Player player, double x, double y, double z, float yaw, float pitch) { throw new UnsupportedOperationException("playerCorrectNow"); }

    /** 바닐라 {@code ServerGamePacketListenerImpl#resetPosition}: 이동 검증의 처음·마지막 좋은 위치를 플레이어의 지금 위치로 맞춘다(탈것에 태운 직후 같은 때). */
    default void playerResetPositionNow(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("playerResetPositionNow"); }

    /**
     * Paper {@code internalTeleport(x, y, z, yaw, pitch, Set<RelativeMovement>)}: 이벤트 없이 보정 텔레포트. relative 는 {@code Entity.TP_RELATIVE_*} 비트 —
     * 그 축의 값은 지금 값에 더하는 변위이고 클라이언트에도 그 축의 상대 깃발과 변위 그대로 간다.
     */
    default void playerCorrectNow(org.domi.furnace.api.entity.Player player, double x, double y, double z, float yaw, float pitch, int relative) { throw new UnsupportedOperationException("playerCorrectNow"); }

    /** 도착 속도(vx, vy, vz)까지 정하는 판(바닐라 {@code internalTeleport(PositionMoveRotation, Set<Relative>)}). 속도 쪽 상대 비트의 축은 움직이던 속도에 더한다. */
    default void playerCorrectNow(org.domi.furnace.api.entity.Player player, double x, double y, double z, double vx, double vy, double vz, float yaw, float pitch, int relative) { throw new UnsupportedOperationException("playerCorrectNow"); }

    /**
     * Paper {@code ServerPlayer#teleport(TeleportTransition)} 의 같은 레벨 가지: PlayerTeleportEvent 를 거쳐 속도와 상대 축({@code Entity.TP_RELATIVE_*})째 옮긴다.
     * flags 는 {@code Entity.TP_RETAIN_*}. 취소됐거나 옮길 수 없으면 false.
     */
    default boolean playerTransitionNow(org.domi.furnace.api.entity.Player player, double x, double y, double z, double vx, double vy, double vz, float yaw, float pitch,
                                        int relative, String cause, int flags) { throw new UnsupportedOperationException("playerTransitionNow"); }

    /**
     * Paper {@code ServerGamePacketListenerImpl#teleport(…, Set<RelativeMovement>, TeleportCause)} 의 이벤트 부분: PlayerTeleportEvent(원인 이름·상대 비트)를
     * 부르고 취소됐으면 null, 아니면 이벤트가 정한 {x, y, z, yaw, pitch}(처리기가 setTo 로 바꿨으면 그 값 — 월드는 보지 않는다). 아무 스레드.
     */
    default double[] playerTeleportEventNow(org.domi.furnace.api.entity.Player player, double x, double y, double z, float yaw, float pitch, int relative, String cause) { throw new UnsupportedOperationException("playerTeleportEventNow"); }

    /**
     * 창의 모습(바닐라 {@code containerMenu}·{@code inventoryMenu} — NMS shim). {@code containerId} 가 -1 이면 지금 열린 창(없으면 인벤토리 창), 0 이면 인벤토리 창,
     * 그 밖이면 지금 열린 창이 그 번호일 때만(아니면 IllegalStateException). {@code type} 은 minecraft:menu 이름(인벤토리 창은 null),
     * {@code playerIndex[i]} 는 i 번 칸이 플레이어 인벤토리 칸이면 그 Inventory 번호(0..40), 창이 가진 컨테이너 칸이면 -1.
     * 창이 가진 컨테이너 칸은 {@code containerGroup[i]}(그 창의 서로 다른 컨테이너를 칸 차례로 처음 나온 순서대로 0, 1, …)과 {@code containerIndex[i]}(그 컨테이너 안 번호)
     * — 플레이어 칸은 둘 다 -1. 모루의 재료 칸·결과 칸처럼 컨테이너가 여럿인 창을 바닐라처럼 따로 본다.
     * 접속하지 않은 플레이어는 IllegalArgumentException. 아무 스레드(창 잠금 안에서 읽는다).
     */
    default MenuLook menuLookNow(org.domi.furnace.api.entity.Player player, int containerId) { throw new UnsupportedOperationException("menuLookNow"); }

    /**
     * Paper 창 닫기 조각(플러그인이 NMS 로 부른 닫기 — {@code CraftEventFactory.handleInventoryCloseEvent}·{@code ServerPlayer.closeContainer}·
     * {@code doCloseContainer}·{@code closeUnloadedInventory}·{@code ServerGamePacketListenerImpl.handleContainerClose}). 지금 창(없으면 인벤토리 창)에 대해 차례로:
     * {@code reason} 이 null 이 아니면 닫기 이벤트(Furnace 처리기와 Bukkit 다리 모두 — 서버가 스스로 닫을 때와 같은 이벤트), {@code close} 면 {@code packet} 일 때
     * 클라이언트에 닫으라 알리고, {@code removed} 면 창의 removed(커서·격자 돌려주기)·동기 상태 넘기기 뒤, 인벤토리 창으로 돌아간다.
     * {@code skipIfImmobile} 이면 죽었거나 자는 플레이어에게는 아무것도 하지 않는다(Paper handleContainerClose).
     * 블록에 매이지 않은 창은 지금 스레드에서, 매인 창은 그 칸의 주인 region 에서 메뉴 잠금 안에서 돌고 끝날 때까지 기다린다 — 다른 region 의 틱 스레드면
     * 기다리지 않고 그 region 에 넘긴다(교착 방지). 접속하지 않은 플레이어는 IllegalArgumentException.
     */
    default void closeMenuNow(org.domi.furnace.api.entity.Player player, String reason, boolean close, boolean packet, boolean removed, boolean skipIfImmobile) {
        throw new UnsupportedOperationException("closeMenuNow");
    }

    /** {@link #menuLookNow} 의 결과. */
    record MenuLook(int containerId, String type, int stateId, org.domi.furnace.api.item.ItemStack carried, int[] playerIndex, int[] containerGroup,
                    int[] containerIndex) {
        public int slotCount() { return playerIndex.length; }
    }

    /** 플레이어의 허기·포화·소모(바닐라 FoodData). 아무 스레드(바닐라 잠금 안에서 읽는다). */
    default FoodState foodNow(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("foodNow"); }

    /** {@link #foodNow} 의 결과. */
    record FoodState(int level, float saturation, float exhaustion) {}

    /** 허기(0..20 으로 자른다)·포화·소모 중 하나만 정한다(field 0 허기, 1 포화, 2 소모 — 나머지 값은 그 사이 틱이 바꾼 그대로 둔다). 아무 스레드. */
    default void setFoodFieldNow(org.domi.furnace.api.entity.Player player, int field, float value) {
        throw new UnsupportedOperationException("setFoodFieldNow");
    }

    /** 바닐라 FoodData.addExhaustion: 소모를 더한다(최대 40, 무적이어도 더한다). 아무 스레드. */
    default void addExhaustionNow(org.domi.furnace.api.entity.Player player, float amount) {
        throw new UnsupportedOperationException("addExhaustionNow");
    }

    /** 두 손의 칸을 서버 값으로 클라이언트에 다시 보낸다(Paper {@code ServerPlayer#resendItemInHands}). 아무 스레드. */
    default void resendItemInHandsNow(org.domi.furnace.api.entity.Player player) {
        throw new UnsupportedOperationException("resendItemInHandsNow");
    }

    /** 바닐라 {@code Player#causeFoodExhaustion}: 소모를 더한다(바닐라처럼 최대 40, 무적 능력이면 무시). 아무 스레드. */
    default void causeFoodExhaustionNow(org.domi.furnace.api.entity.Player player, float amount, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason reason) {
        throw new UnsupportedOperationException("causeFoodExhaustionNow");
    }

    /**
     * 바닐라 {@code Player#drop(stack, dropAround, includeThrower)}(Paper 는 callEvent 도 받는다): 눈 높이 - 0.3 에서 줍기 지연 40 으로 던져 월드에 넣고 그 아이템 엔티티를 돌려준다
     * (빈 스택이거나 PlayerDropItemEvent 취소면 null — 취소하면 든 칸·인벤토리로 되돌린다). 그 플레이어 자리의 주인 region 에서만(아니면 ThreadOwnershipException).
     */
    default org.domi.furnace.api.entity.Entity dropItemNow(World world, org.domi.furnace.api.entity.Player player, org.domi.furnace.api.item.ItemStack stack,
                                                          boolean dropAround, boolean includeThrower, boolean callEvent) {
        throw new UnsupportedOperationException("dropItemNow");
    }

    /**
     * Paper {@code BlockData#getDestroySpeed(item, considerEnchants)}: 그 도구의 Tool 규칙 속도(없으면 1), 1 보다 크고 considerEnchants 면
     * 거기에 그 아이템 인챈트의 채굴 효율 속성 값(MAINHAND 수정자만)을 더한다. 고정 표 — 아무 스레드.
     */
    default float destroySpeed(org.domi.furnace.api.item.ItemStack tool, int stateId, boolean considerEnchants) {
        throw new UnsupportedOperationException("destroySpeed");
    }

    /** 바닐라 {@code ItemStack#isCorrectToolForDrops(state)}: 그 도구의 Tool 규칙이 이 블록 상태(상태 번호)를 맞는 도구로 치는가. 고정 표 — 아무 스레드. */
    default boolean correctToolForDrops(org.domi.furnace.api.item.ItemStack tool, int stateId) {
        throw new UnsupportedOperationException("correctToolForDrops");
    }

    /**
     * 바닐라 {@code ItemStack#getTooltipLines(Item.TooltipContext.of(registries), player, flag)}(Paper {@code UnsafeValues#computeTooltipLines}):
     * 아이템 설명 줄. advanced 는 고급 정보(F3+H), creative 는 창작 보관함 표시, player 는 보는 플레이어(null 가능 — 기본 공격력·속도를 더할지).
     * Paper 처럼 틱 속도 20, 지도 데이터 없음으로 본다. 아무 스레드.
     */
    default java.util.List<org.domi.furnace.api.text.Text> tooltipLines(org.domi.furnace.api.item.ItemStack stack, boolean advanced, boolean creative,
                                                                         org.domi.furnace.api.entity.Player player) {
        throw new UnsupportedOperationException("tooltipLines");
    }

    /** 바닐라 {@code BlockState#requiresCorrectToolForDrops()}. 모르는 번호면 false. 고정 표 — 아무 스레드. */
    default boolean stateRequiresCorrectTool(int stateId) { throw new UnsupportedOperationException("stateRequiresCorrectTool"); }

    /**
     * 칸 (x, z) 의 주인 스레드(전역 빌림 포함). Paper {@code Block#getExpDrop(state, level, pos, tool, true)}: 그 상태(state, 블록 상태 번호)의 블록이
     * 부서질 때 줄 경험치 — 표본을 그 레벨의 난수로 뽑고 섬세한 손길이면 0. 청크가 로드되지 않았으면 IllegalStateException.
     */
    default int expDropNow(World world, int state, int x, int y, int z, org.domi.furnace.api.item.ItemStack tool) {
        throw new UnsupportedOperationException("expDropNow");
    }

    /**
     * 칸 (x, z) 의 주인 스레드(전역 빌림 포함). {@link #detachedPlayer} 로 만든 플레이어가 아이템을 쓴다(T-212 다 묶음 — FAWE {@code simulateItemUse}).
     * 행위자는 그 플레이어(자리·방향·게임 모드)와 넘겨 받은 두 손이다. 블록을 놓으면 접속한 플레이어와 같은 블록 놓기 이벤트를 낸다(Paper
     * {@code ItemStack#useOn} — 취소하면 놓지 않는다). 종류:
     * <ul>
     *   <li>{@link ItemUseKind#USE_ON}: 바닐라 {@code ItemStack#useOn(UseOnContext)} — 그 손의 스택으로, 맞은 칸·면·점(hit).</li>
     *   <li>{@link ItemUseKind#USE_ITEM_ON}: 바닐라 {@code BlockState#useItemOn(stack, level, player, hand, hit)} — 그 상태(state, 블록 상태 번호)와 stack 으로.</li>
     *   <li>{@link ItemUseKind#USE}: 바닐라 {@code Item#use(level, player, hand)} — 맞은 칸은 쓰지 않는다((x, z) 는 플레이어가 선 칸).</li>
     * </ul>
     * 결과 이름은 바닐라 {@code InteractionResult}(SUCCESS·SUCCESS_SERVER·CONSUME·FAIL·PASS·TRY_WITH_EMPTY_HAND) 상수 이름이다. 청크가 로드되지 않았으면
     * IllegalStateException, 그런 플레이어가 아니면 IllegalArgumentException, 아직 못 하는 아이템(USE 의 활·쇠뇌·삼지창·낚싯대)은
     * UnsupportedOperationException.
     */
    default ItemUse useItemNow(World world, org.domi.furnace.api.entity.Player player, ItemUseKind kind, boolean mainHand,
                               org.domi.furnace.api.item.ItemStack main, org.domi.furnace.api.item.ItemStack off, org.domi.furnace.api.item.ItemStack stack,
                               int state, int x, int y, int z, int face, double hitX, double hitY, double hitZ, boolean inside) {
        throw new UnsupportedOperationException("useItemNow");
    }

    /** {@link #useItemNow} 의 종류(바닐라 세 갈래). */
    enum ItemUseKind { USE_ON, USE_ITEM_ON, USE }

    /**
     * {@link #useItemNow} 의 결과: 결과 상수 이름, USE 뒤 손의 스택({@code Success#heldItemTransformedTo}, 안 바뀌었으면 손에 든 것. 다른 종류는 null), 쓴 뒤 두 손.
     */
    record ItemUse(String result, org.domi.furnace.api.item.ItemStack used, org.domi.furnace.api.item.ItemStack mainHand,
                   org.domi.furnace.api.item.ItemStack offHand) {}

    /**
     * 그 엔티티의 지금 자리 값 하나: 0·1·2 좌표, 3 몸 방향, 4 위아래 방향, 5 머리 방향(살아 있지 않은 엔티티는 몸 방향). 소유 스레드면 지금 값,
     * 월드에서 빠졌으면 마지막 값(바닐라 객체는 지워진 뒤에도 제자리를 답한다), 다른 스레드면 핸들을 만든 때의 값.
     */
    default double entityPlaceNow(org.domi.furnace.api.entity.Entity entity, int what) {
        var l = entity.location();
        return switch (what) {
            case 0 -> l.x();
            case 1 -> l.y();
            case 2 -> l.z();
            case 3 -> l.yaw();
            case 4 -> l.pitch();
            case 5 -> entity.headYaw();
            default -> throw new IllegalArgumentException("what: " + what);
        };
    }

    /** 그 엔티티가 지금 월드에 있고 지워지지 않았는가. 소유 스레드가 아니면 핸들을 만든 때의 값, 이미 빠진 엔티티는 어디서나 거짓. */
    default boolean entityValidNow(org.domi.furnace.api.entity.Entity entity) { return entity.isValid(); }

    /**
     * 그 엔티티를 가진 스레드(전역 빌림 포함). 월드에 있는 엔티티에 바닐라 조작 하나를 한다(NMS shim 5b — Axiom 엔티티 조작). 돌려주는 값은 조작마다
     * {@link EntityEdit} 에 적었다. 플레이어는 {@link EntityEdit.SaveWithoutId} 만 되고 나머지는 IllegalArgumentException(플레이어 이동·탑승은 접속
     * 처리기를 거친다). 엔티티가 사라졌으면 IllegalStateException, 주인이 아니면 ThreadOwnershipException.
     */
    default Object entityEditNow(org.domi.furnace.api.entity.Entity entity, EntityEdit edit) { throw new UnsupportedOperationException("entityEditNow"); }

    /** 플레이어 능력(바닐라 Abilities 의 일곱 값). 아무 스레드, 최근 값. */
    default PlayerAbilities playerAbilities(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("playerAbilities"); }

    /**
     * 바닐라 {@code ServerGamePacketListenerImpl.ackBlockChangesUpTo(seq)}(NMS shim 5d): 그 플레이어에게 seq 번 블록 요청까지 처리했다고 알린다. 알림은 그 플레이어가 선
     * 칸의 region 틱 끝, 그 틱의 블록 변경 방송 뒤에 나간다(서버 블록 요청 처리와 같은 길 — 여러 번이면 큰 번호 하나). 아무 스레드.
     *
     * @throws IllegalArgumentException 음수(바닐라와 같은 문구)이거나 접속한 서버 플레이어가 아닐 때
     */
    default void ackBlockChanges(org.domi.furnace.api.entity.Player player, int sequence) { throw new UnsupportedOperationException("ackBlockChanges"); }

    /** {@link #placeStepNow} 종류. */
    int PLACE_CUSTOM_DATA = 0, PLACE_APPLY_COMPONENTS = 1, PLACE_SET_PLACED_BY = 2;

    /**
     * 바닐라 BlockItem.place 의 뒷일 조각 하나를 그 칸 주인 스레드에서 서버의 같은 코드로 한다(NMS shim 5d — Axiom 블록 놓기). 청크가 로드돼 있지 않으면 -1.
     * <ul>
     *   <li>CUSTOM_DATA: BlockItem.updateCustomBlockEntityTag — 아이템의 block_entity_data 를 그 칸 블록 엔티티에 싣는다. 관리자만 쓸 수 있는 종류는
     *       opData 가 참일 때만(부르는 쪽이 Paper 규칙으로 정한다). 실었으면 1, 아니면 0</li>
     *   <li>APPLY_COMPONENTS: BlockEntity.applyComponentsFromItemStack — 그 칸 블록 엔티티(있으면)가 아이템 컴포넌트를 받는다. 0</li>
     *   <li>SET_PLACED_BY(state): Block.setPlacedBy(level, pos, state, placer, item) — placer 는 null 이거나 플레이어(월드에 없는 플레이어 포함). 0</li>
     * </ul>
     */
    default int placeStepNow(org.domi.furnace.api.world.World world, int kind, int x, int y, int z, int state, org.domi.furnace.api.entity.Player placer,
                             org.domi.furnace.api.item.ItemStack item, boolean opData) {
        throw new UnsupportedOperationException("placeStepNow");
    }

    /**
     * 바닐라 스폰 보호(DedicatedServer.isUnderSpawnProtection)를 그 월드의 칸에 본다: 오버월드이고, OP 가 한 명이라도 있고, 이 플레이어가 OP 가 아니며,
     * spawn-protection 이 0 보다 크고 월드 스폰과의 체비셰프 거리가 그 이하면 참(NMS shim 5d — Paper CraftEventFactory.canBuild 의 반대). 아무 스레드.
     */
    default boolean underSpawnProtection(org.domi.furnace.api.world.World world, org.domi.furnace.api.entity.Player player, int x, int z) {
        throw new UnsupportedOperationException("underSpawnProtection");
    }

    /** 플레이어 능력을 통째로 바꾼다. send 면 바닐라 {@code onUpdateAbilities} 처럼 그 플레이어에게 능력 패킷을 보낸다. 아무 스레드. */
    default void setPlayerAbilities(org.domi.furnace.api.entity.Player player, PlayerAbilities values, boolean send) {
        throw new UnsupportedOperationException("setPlayerAbilities");
    }

    /** {@link #playerAbilities} 의 값. */
    record PlayerAbilities(boolean invulnerable, boolean flying, boolean mayfly, boolean instabuild, boolean mayBuild, float flyingSpeed, float walkingSpeed) {}

    /** {@link #entityEditNow} 의 조작 하나. */
    sealed interface EntityEdit {
        /** 바닐라 {@code Entity#saveWithoutId}: "id" 없는 저장 NBT(/data get entity 와 같은 내용). 돌려줌: NbtCompound. */
        record SaveWithoutId() implements EntityEdit {}

        /** 바닐라 {@code Entity#addAdditionalSaveData}(종류마다 재정의 — 서버 엔티티의 같은 가상 메서드 한 번). 돌려줌: 그 종류가 적은 키만 든 NbtCompound. 플레이어도 된다. */
        record SaveAdditional() implements EntityEdit {}

        /** 바닐라 {@code Entity#readAdditionalSaveData}(서버 엔티티의 같은 가상 메서드 한 번). 돌려줌: null. */
        record ReadAdditional(org.domi.furnace.api.nbt.NbtCompound tag) implements EntityEdit, EntityOp {}

        /**
         * 인자 없는 바닐라 가상 메서드 한 번: {@code aiStep}·{@code baseTick}·{@code customServerAiStep}·{@code jumpFromGround}. 종류마다 재정의한 것은 서버 엔티티의
         * 가상 호출이 고른다(호환 쪽은 맨 위 클래스에만 몸통을 둔다). 그 메서드가 없는 종류면 IllegalArgumentException. 돌려줌: null.
         */
        record VirtualCall(String method) implements EntityEdit {}

        /** 바닐라 {@code LivingEntity#die(DamageSource)} 직접 호출: 체력은 그대로 두고 죽음 처리만 돈다(사망 이벤트에서 취소될 수 있다). source 의 양은 안 본다. 돌려줌: null. */
        record Die(EntityOverrides.Hurt source) implements EntityEdit {}

        /**
         * Paper {@code LivingEntity#addEffect(효과, 준 엔티티, 원인, fireEvent)}: fireEvent 가 거짓이면 EntityPotionEffectEvent 없이 건다. 효과를 돌리는 중이면 큐에 들어간다.
         * 돌려줌: 바뀌었으면 참. 생물이 아니면 IllegalArgumentException.
         */
        record AddEffect(org.domi.furnace.api.entity.MobEffect effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause, boolean fireEvent) implements EntityEdit {
            public AddEffect {
                java.util.Objects.requireNonNull(effect, "effect");
                java.util.Objects.requireNonNull(cause, "cause");
            }
        }

        /**
         * Paper {@code LivingEntity#removeEffectNoUpdate(종류, 원인)}: 이벤트를 내고 목록에서만 뺀다(속성·표시 정리는 부르는 쪽의 onEffectRemoved). 돌려줌: 뺀 효과
         * ({@code MobEffect}) — 없거나 취소됐거나 효과를 돌리는 중이라 큐에 넣었으면 null.
         */
        record RemoveEffectNoUpdate(String type, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) implements EntityEdit {
            public RemoveEffectNoUpdate {
                java.util.Objects.requireNonNull(type, "type");
                java.util.Objects.requireNonNull(cause, "cause");
            }
        }

        /** 바닐라 {@code Entity#load(tag)}. tag 의 UUID 가 지금과 다르면 IllegalArgumentException(살아 있는 엔티티의 UUID 는 바꾸지 않는다). 돌려줌: null. */
        record Load(org.domi.furnace.api.nbt.NbtCompound tag) implements EntityEdit {}

        /** 바닐라 {@code Entity#setPosRaw}. 돌려줌: null. */
        record SetPosRaw(double x, double y, double z, boolean force) implements EntityEdit {}

        /** 바닐라 {@code Entity#teleportTo(같은 레벨, x, y, z, 상대, yRot, xRot)}: moveTo·승객 자리·머리 각도. 돌려줌: null. */
        record TeleportSameLevel(double x, double y, double z, float yRot, float xRot) implements EntityEdit {}

        /** Paper {@code Entity#setRemoved(이유, 원인)}: 하위 종류의 remove 재정의를 거치지 않는다. 이름은 바닐라·Bukkit 상수, cause 는 null 가능. 돌려줌: null. */
        record SetRemoved(String reason, String cause) implements EntityEdit {}

        /**
         * 바닐라 {@code Entity#teleportTo(다른 레벨, …)}: 승객을 내리고 그 월드에 같은 종류를 새로 만들어 저장 데이터를 옮긴다(이벤트 없음). 도착은 목적지 region 이 받을 때.
         * 돌려줌: 떠났는가({@code Boolean}).
         */
        record TeleportToLevel(String dimension, double x, double y, double z, float yRot, float xRot) implements EntityEdit {}

        /**
         * Paper {@code Entity#changeDimension}: 이벤트를 내고 그 월드로 옮긴다(승객은 데려간다, 좌우 각은 yRot·위아래 각은 지금 값). 돌려줌: 옮겼거나 떠났는가({@code Boolean}).
         * arrived 는 닿은 엔티티를 가진 region 스레드에서 한 번(같은 월드면 곧바로, 되돌아오면 부르지 않는다).
         */
        record ChangeDimension(String dimension, double x, double y, double z, float yRot, double vx, double vy, double vz, Runnable arrived) implements EntityEdit {}

        /** 바닐라 {@code setYHeadRot}(살아 있는 엔티티만 값이 있다). 돌려줌: null. */
        record SetYHeadRot(float yHeadRot) implements EntityEdit {}

        /** 바닐라 {@code startRiding(vehicle, force)}. 탈것은 같은 region 의 엔티티. 돌려줌: Boolean. */
        record StartRiding(org.domi.furnace.api.entity.Entity vehicle, boolean force) implements EntityEdit {}

        /** 바닐라 {@code stopRiding}. 돌려줌: null. */
        record StopRiding(boolean suppressCancellation, boolean unlinkOnly) implements EntityEdit {
            public StopRiding() { this(false, false); }
        }

        /** 바닐라 {@code ejectPassengers}. 돌려줌: null. */
        record EjectPassengers() implements EntityEdit {}

        /**
         * 바닐라 {@code Clearable#clearContent}(상자 배·상자/깔때기 수레 = {@code ContainerEntity#clearChestVehicleContent}): 열지 않은 전리품 표를 연 사람 없이
         * 푼 뒤 칸을 모두 비운다. 담는 엔티티가 아니면 IllegalArgumentException. 돌려줌: null.
         */
        record ClearContent() implements EntityEdit {}

        /** 바닐라 {@code HangingEntity#getDirection}: 걸린 방향의 3D 데이터 값(아래 0·위 1·북 2·남 3·서 4·동 5). 돌려줌: Integer. */
        record HangingDirection() implements EntityEdit {}

        /** 바닐라 {@code HangingEntity#rotate(Rotation)}: rotation 은 {@code Rotation} 서수(0 없음·1 시계 90·2 180·3 반시계 90). 돌려줌: Float(새 yRot 후보). */
        record HangingRotate(int rotation) implements EntityEdit {}

        /** 바닐라 {@code ItemFrame#getRotation}: 액자 안 아이템의 돌림(0~7). 돌려줌: Integer. */
        record ItemFrameRotation() implements EntityEdit {}

        /** 바닐라 {@code ItemFrame#setRotation(int)}: 돌림을 8 로 나눈 나머지로 두고 액자가 붙은 블록 둘레에 비교기 갱신. 돌려줌: null. */
        record SetItemFrameRotation(int rotation) implements EntityEdit {}

        /** 바닐라 {@code Entity#teleportTo(x, y, z)}(플레이어가 아닌 엔티티): 지금 각도로 moveTo 하고 승객을 따라 옮긴다. 돌려줌: null. */
        record TeleportTo(double x, double y, double z) implements EntityEdit {}

        // ---- 아래 설정은 월드의 엔티티(돌려줌: null)와 아직 월드에 없는 엔티티(넣을 때 차례로 재생) 둘 다에 쓴다

        /** 바닐라 {@code Entity#setPos(x, y, z)}: 자리와 경계 상자. */
        record SetPos(double x, double y, double z) implements EntityEdit, EntityOp {}

        /** 바닐라 {@code Entity#setYRot}·{@code setXRot}(유한하지 않은 값은 버린다). null 이면 그 각은 그대로. */
        record SetRot(Float yRot, Float xRot) implements EntityEdit, EntityOp {}

        /** 바닐라 Entity 의 참·거짓 설정 하나({@link EntityFlag}). */
        record SetFlag(EntityFlag flag, boolean value) implements EntityEdit, EntityOp {}

        /** 바닐라 {@code Entity#setCustomName}(null = 지움). */
        record SetCustomName(org.domi.furnace.api.text.Text name) implements EntityEdit, EntityOp {}

        /** 바닐라 {@code Entity#setTicksFrozen}. */
        record SetTicksFrozen(int ticks) implements EntityEdit, EntityOp {}

        /**
         * Paper {@code LivingEntity#startUsingItem(hand, forceUpdate)}(hand 0 주 손·1 다른 손): 손 아이템이 있고 쓰는 중이 아니거나 force 면 쓰기 시작
         * (생물 깃발 사용 1·손 2, item_interact_start). 생물이 아니면 IllegalArgumentException.
         */
        record StartUsingItem(int hand, boolean force) implements EntityEdit, EntityOp {}

        /** 바닐라 {@code LivingEntity#stopUsingItem}: 사용 깃발을 끄고 쓰던 중이었으면 item_interact_finish. 생물이 아니면 IllegalArgumentException. */
        record StopUsingItem() implements EntityEdit, EntityOp {}

        /** 바닐라 {@code LivingEntity#animateHurt(yaw)}: hurtDuration = 10, hurtTime = hurtDuration(yaw 는 쓰지 않는다). 생물이 아니면 IllegalArgumentException. */
        record AnimateHurt() implements EntityEdit, EntityOp {}

        /**
         * 바닐라 낙타 자세: 0 {@code Camel#sitDown}, 1 {@code standUp}, 2 {@code standUpInstantly}. 낙타가 아니면 IllegalArgumentException.
         * gameTime 은 부른 때 엔티티 월드의 게임 시간 — 기록한 조작을 재생할 때(월드 밖 엔티티) 쓰고, 월드 안 엔티티는 그 월드의 지금 시간을 쓴다.
         */
        record CamelPose(int action, long gameTime) implements EntityEdit, EntityOp {}

        /**
         * Paper 앉은 자세(길들인 동물 {@code setInSittingPose(sit, fireEvent)}, 여우 {@code setSitting(sit, fireEvent)}). fireEvent 면 플러그인
         * EntityToggleSitEvent 가 취소할 수 있다. 길들인 동물·여우가 아니면 IllegalArgumentException. 돌려줌: null.
         */
        record SitPose(boolean sit, boolean fireEvent) implements EntityEdit, EntityOp {}

        /**
         * 몹 종류별 NMS 설정 하나(Paper 시그니처 그대로): op {@code slimeSize}(슬라임 {@code setSize(n, a)} — a 는 체력 다시 채우기),
         * {@code tame}(길들이는 동물 {@code setTame(a, b)} — b 는 길들임 부수 효과), {@code beeRolling}(벌 {@code setRolling(a)}).
         * 그 종류가 아니면 IllegalArgumentException, 모르는 op 도 같다. 돌려줌: null.
         */
        record MobCall(String op, int n, boolean a, boolean b) implements EntityEdit, EntityOp {
            public MobCall { java.util.Objects.requireNonNull(op, "op"); }
        }

        /**
         * 발사체 주인 정하기: {@code Projectile#setOwner(entity)}(arrow 거짓) 와 {@code AbstractArrow#setOwner(entity, resetPickup)}(arrow 참 — 주인이 플레이어이고
         * resetPickup 이면 줍기 금지를 허용으로). 발사체가 아니거나 arrow 인데 화살이 아니면 IllegalArgumentException. 주인을 못 찾으면 UUID 만 적는다. 돌려줌: null.
         */
        record OwnerCall(java.util.UUID owner, boolean arrow, boolean resetPickup) implements EntityEdit, EntityOp {
            public OwnerCall { java.util.Objects.requireNonNull(owner, "owner"); }
        }

        /**
         * 바닐라·Paper {@code Entity#setPose}(pose 는 바닐라 Pose 번호): 고정 자세({@code fixedPose})면 그대로, 같은 자세면 아무것도 안 하고,
         * 아니면 플러그인 EntityPoseChangeEvent 를 낸 뒤 바꾼다. 돌려줌: null.
         */
        record SetPose(int pose) implements EntityEdit, EntityOp {
            public SetPose {
                if (pose < 0 || pose >= org.domi.furnace.api.entity.Pose.values().length) throw new IllegalArgumentException("pose " + pose);
            }
        }

        /**
         * 바이트 칸의 깃발 하나 켜고 끄기(엔티티 데이터 설계 D5): 주인 스레드에서 한 번에 읽고 {@code b | mask} 또는 {@code b & ~mask} 를 쓴다
         * (바닐라 {@code set(accessor, value)} 와 같은 훅). 칸이 바이트가 아니면 IllegalArgumentException. 돌려줌: null.
         */
        record SetDataFlag(int index, int mask, boolean value) implements EntityEdit {}

        /**
         * 바닐라 인스턴스 필드 하나 읽기(필드 리다이렉트 — 설계 shell-refs-and-field-redirect 4장). 돌려줌: {@link EntityField#type} 의 값
         * ({@code Integer}·{@code Boolean}·{@code double[3]} 사본). 그 필드가 없는 엔티티(생물이 아닌데 hurtTime)는 IllegalArgumentException.
         */
        record GetField(EntityField field) implements EntityEdit {}

        /**
         * 서버 엔티티 클래스의 같은 이름 원시형 인스턴스 필드 하나 읽기(필드 리다이렉트의 {@code server} 대상). key 는 {@code "단순클래스이름#필드"}
         * (예: {@code "LivingEntity#yBodyRot"}) — 서버 엔티티 패키지의 그 이름 클래스가 그 필드를 선언해야 한다. 돌려줌: 상자 값({@code Integer}·{@code Float}…).
         * 그 클래스가 아닌 엔티티·없는 필드는 IllegalArgumentException.
         */
        record GetNamedField(String key) implements EntityEdit {
            public GetNamedField { java.util.Objects.requireNonNull(key, "key"); }
        }

        /** 엔티티 난수 보기(바닐라 {@code Entity.random} — 호환 필드 리다이렉트). 돌려줌: {@link EntityRandomView}(서버 엔티티의 난수 그 자체, 사본 아님). */
        record GetRandom() implements EntityEdit {}

        /** 몹 두뇌 조작({@link BrainEdit} — 바닐라 {@code Brain} 의 같은 이름 메서드, 호환 {@code LivingEntity.brain}). 서버 몹(두뇌가 있는 엔티티)만, 아니면 IllegalArgumentException. 돌려줌: 조작마다 다르다. */
        record OnBrain(BrainEdit edit) implements EntityEdit, EntityOp {
            public OnBrain { java.util.Objects.requireNonNull(edit, "edit"); }
        }

        /** 몹 길찾기 조작({@link NavEdit} — 바닐라 {@code PathNavigation} 의 같은 이름 메서드, 호환 {@code Mob.navigation}). 서버 몹의 지금 길찾기에. 몹이 아니면 IllegalArgumentException. */
        record OnNav(NavEdit edit) implements EntityEdit, EntityOp {
            public OnNav { java.util.Objects.requireNonNull(edit, "edit"); }
        }

        /**
         * 몹 길 종류별 비용({@code Mob.getPathfindingMalus}·{@code setPathfindingMalus}). type 은 바닐라 {@code PathType} 상수 이름. set 이 거짓이면 읽기 —
         * 돌려줌: Float(조종하는 탈것이 비용을 물려주면 그 몹의 표, 표에 없으면 종류 기본값). set 이 참이면 이 몹의 표에 넣고 null 을 돌려준다.
         * 몹이 아니면 IllegalArgumentException, 모르는 이름이면 IllegalArgumentException.
         */
        record OnMalus(String type, boolean set, float value) implements EntityEdit {
            public OnMalus { java.util.Objects.requireNonNull(type, "type"); }
        }

        /**
         * 몹 시야 확인({@code Mob.getSensing().hasLineOfSight(target)} — 틱마다 비우는 캐시). target 은 같은 레벨 엔티티·플레이어 UUID(없으면 IllegalArgumentException).
         * 돌려줌: Boolean. 몹이 아니면 IllegalArgumentException.
         */
        record OnSight(java.util.UUID target) implements EntityEdit {
            public OnSight { java.util.Objects.requireNonNull(target, "target"); }
        }

        /**
         * 스포너 수레({@code MinecartSpawner.getSpawner()} 의 묶인 보기 — 바닐라 {@code BaseSpawner} 의 같은 이름 메서드·필드). op 는
         * {@code getInt}(key 의 정수 칸, 돌려줌 Integer — key 는 저장 키 Delay·MinSpawnDelay·MaxSpawnDelay·SpawnCount·MaxNearbyEntities·RequiredPlayerRange·SpawnRange),
         * {@code setInt}(key 칸에 value, 검사 없이 필드 대입 — 바닐라와 같다, null), {@code near}(x,y,z 칸 가운데 {@code isNearPlayer}, Boolean),
         * {@code setEntityId}(text 엔티티 종류 이름을 다음 스폰 데이터에, null), {@code delay}(바닐라 {@code delay}: 다음 지연 뽑기·후보 고르기·이벤트 1, null),
         * {@code tick}(x,y,z 칸에서 {@code serverTick}, null), {@code broadcast}(value 번 엔티티 이벤트, null), {@code save}(스포너 태그를 만들어 돌려줌, NbtCompound),
         * {@code load}(tag 를 읽음, null), {@code setNext}(tag 는 코덱 꼴 스폰 데이터 — 다음 스폰 데이터를 바꾼다, 틀린 꼴이면 false·성공이면 true), {@code setPotentials}(tag 의 SpawnPotentials 목록으로 후보를 바꾼다, 같은 돌려줌). 스포너 수레가 아니면 IllegalArgumentException, 모르는 op·key 도 같다.
         */
        record OnSpawner(String op, String key, int value, int x, int y, int z, String text, org.domi.furnace.api.nbt.NbtCompound tag) implements EntityEdit, EntityOp {
            public OnSpawner { java.util.Objects.requireNonNull(op, "op"); }

            public OnSpawner(String op, String key, int value) { this(op, key, value, 0, 0, 0, null, null); }

            public OnSpawner(String op, int x, int y, int z) { this(op, null, 0, x, y, z, null, null); }
        }

        /**
         * 명령 블록·명령 블록 수레의 {@code BaseCommandBlock}(NMS {@code getCommandBlock()} 의 묶인 보기) 필드 하나. key 는 바닐라 필드 이름 — {@code command}(String)·
         * {@code customName}(Text, 없으면 null)·{@code lastOutput}(Text, 없으면 null)·{@code successCount}(Integer)·{@code trackOutput}(Boolean)·
         * {@code updateLastExecution}(Boolean)·{@code lastExecution}(Long), 수레만 {@code sync}(쓰기, 칸 데이터를 지금 값으로 맞춤 — 바닐라 {@code MinecartCommandBase.onUpdated}). write 가 거짓이면 읽어 돌려주고, 참이면 value 를 바닐라 필드 대입처럼 그대로 넣는다
         * (명령을 바꿔도 성공 횟수는 그대로 — 바닐라 {@code setCommand} 가 아니라 필드 대입이다, null). 명령 블록이 아니거나 모르는 key 면 IllegalArgumentException.
         */
        record OnCommandBlock(String key, boolean write, Object value) implements EntityEdit, EntityOp {
            public OnCommandBlock { java.util.Objects.requireNonNull(key, "key"); }

            public OnCommandBlock(String key) { this(key, false, null); }
        }

        /**
         * 전리품 용기(상자류 블록 엔티티·상자 수레·상자 배)의 다시 채우기 기록({@code PaperLootableInventoryData} 의 묶인 보기) 조작 하나. op: {@code get}(key = lastFill·nextRefill: Long, numRefills: Integer),
         * {@code set}(key, value — 바닐라 필드 대입처럼 값만), {@code hasLooted}(player, Boolean), {@code lastLooted}(player, Long 또는 null), {@code setLooted}(player, value Boolean),
         * {@code load}(value 는 NbtCompound — Paper loadNbt 처럼 있는 칸만 덮어씀, null), {@code save}(Paper saveNbt 가 채운 새 NbtCompound 를 돌려줌). 전리품 용기가 아니면 IllegalArgumentException.
         */
        record OnLootable(String op, String key, Object value, java.util.UUID player) implements EntityEdit {
            public OnLootable { java.util.Objects.requireNonNull(op, "op"); }

            public OnLootable(String op, String key) { this(op, key, null, null); }
        }

        /**
         * 워든 분노 관리({@code Warden.angerManagement} 의 묶인 보기 — 바닐라 {@code AngerManagement} 의 같은 이름 메서드). op 는 {@code increase}(target 에 amount 더함, 돌려줌 Integer),
         * {@code clear}(target 분노 지움, null), {@code active}(target 의 분노 — target 이 null 이면 가장 높은 값, Integer), {@code activeEntity}(필터를 통과한 맨 위 용의자의 UUID 또는 null),
         * {@code tick}(분노 식히기·UUID 변환 한 번, null). target 은 같은 레벨 엔티티·플레이어 UUID(없으면 IllegalArgumentException). 워든이 아니면 IllegalArgumentException.
         */
        record OnAnger(String op, java.util.UUID target, int amount) implements EntityEdit {
            public OnAnger { java.util.Objects.requireNonNull(op, "op"); }
        }

        /**
         * 엔더 드래곤 단계 관리자({@code EnderDragon.getPhaseManager()} 의 묶인 보기). op: {@code id}(지금 단계 id 0~10, Integer), {@code sitting}(id 단계의 isSitting, Boolean — 지금 단계가 아니어도 된다),
         * {@code hasFight}·{@code setFight}(id 1 이면 이 레벨의 전투, 0 이면 없음)·{@code closestNode}(vec 없으면 자기 자리, Integer)·{@code findPath}(id 시작 번호,
         * vec 끝 번호와 마지막 노드 x·y·z — 없으면 끝 번호만, PathValue)·{@code checkWalls}(vec 상자 여섯 값, Boolean), {@code set}(id 단계로 바꾼다 — 같은 단계면 아무 일 없음, 바닐라 setPhase 처럼 끝 → 데이터 칸 → 시작, null),
         * {@code tick}·{@code begin}·{@code end}(id 단계 객체의 doServerTick·begin·end, null), {@code flySpeed}·{@code turnSpeed}(Float), {@code flyTarget}(double[3] 또는 null),
         * {@code setTarget}(StrafePlayer 단계의 공격 대상 = target 엔티티·플레이어 UUID, null), {@code setTargetVec}(ChargingPlayer 단계의 목표 = vec, null), {@code resetFlames}(SittingFlaming 의 불꽃 횟수 0, null),
         * {@code onHurt}(id 단계의 onHurt: type=피해 종류 키("minecraft:" 없는 id), target=직접 맞힌 엔티티 UUID 또는 null, vec[0]=피해량, 돌려줌 Float). 엔더 드래곤이 아니면 IllegalArgumentException, 모르는 op 도 같다.
         */
        record OnDragonPhase(String op, int id, java.util.UUID target, double[] vec, String type) implements EntityEdit {
            public OnDragonPhase { java.util.Objects.requireNonNull(op, "op"); }
            public OnDragonPhase(String op, int id) { this(op, id, null, null, null); }
            public OnDragonPhase(String op, int id, java.util.UUID target, double[] vec) { this(op, id, target, vec, null); }
        }

        /**
         * 생물의 걷기 애니메이션 상태({@code LivingEntity.walkAnimation} 의 NMS 보기와 {@code calculateEntityAnimation} 이 쓴다). op: {@code speed}(Float)·{@code speedPartial}(a=partialTick, Float)·
         * {@code position}(Float)·{@code positionPartial}(a, Float)·{@code moving}(Boolean)·{@code setSpeed}(a, null)·{@code stop}(null)·{@code update}(a=목표, b=비율, c=위치 배율, null),
         * {@code calc}(calculateEntityAnimation(a != 0 이면 날기), null — 서버가 지난 틱 이후 거리로 갱신)·{@code updateWalk}(updateWalkAnimation(a=거리), null — 낙타·개구리는 그 종류 식).
         * 생물이 아니면 IllegalArgumentException, 모르는 op 도 같다.
         */
        record OnWalk(String op, float a, float b, float c) implements EntityEdit {
            public OnWalk { java.util.Objects.requireNonNull(op, "op"); }
            public OnWalk(String op, float a, float b) { this(op, a, b, 0.0F); }
            public OnWalk(String op) { this(op, 0.0F, 0.0F); }
        }

        /**
         * 동물의 번식({@code Animal.spawnChildFromBreeding} 의 NMS 호출이 쓴다). op: {@code spawn}(이 동물이 partner 와 새끼를 낳는다 — 서버 번식 그대로: 새끼 만들기·EntityBreedEvent·
         * 부모 쿨다운·경험치 구슬·통계, null), {@code finalize}(이미 만든 새끼 child 로 {@code finalizeSpawnChildFromBreeding(level, partner, child, xp)} 만: 통계·bred_animals·부모 쿨다운·사랑 해제·하트·경험치 xp 구슬, null —
         * child 가 월드에 있으면 그 서버 엔티티, 월드 밖이면 childKind·childOps 로 버리는 서버 엔티티를 만들어 쓴다, 새끼를 넣지는 않는다). partner 는 같은 레벨의 동물 UUID(없으면 IllegalArgumentException). 동물이 아니면 IllegalArgumentException, 모르는 op 도 같다.
         */
        record OnBreed(String op, java.util.UUID partner, java.util.UUID child, String childKind, java.util.List<EntityOp> childOps, int xp) implements EntityEdit {
            public OnBreed { java.util.Objects.requireNonNull(op, "op"); }

            public OnBreed(String op, java.util.UUID partner) { this(op, partner, null, null, null, 0); }
        }

        /**
         * 돼지·스트라이더의 막대 가속 상태({@code Pig.steering}·{@code Strider.steering} 의 NMS 보기가 쓴다 — 서버 ItemBasedSteering 하나). op:
         * {@code boosting}(Boolean)·{@code setBoosting}(value 0/1)·{@code boostTime}(Integer)·{@code setBoostTime}(value) 은 바닐라 공개 필드 읽기·쓰기,
         * {@code boost}(value=새 총 시간: 가속 중이면 false, 아니면 시작하고 총 시간을 정해 true — Boolean), {@code tick}(tickBoost, null), {@code factor}(boostFactor, Float),
         * {@code total}(boostTimeTotal, Integer), {@code setTicks}(setBoostTicks(value), null), {@code saddle}(hasSaddle, Boolean), {@code setSaddle}(value 0/1, null),
         * {@code onSynced}(boosting=true·boostTime=0, null). 돼지·스트라이더가 아니면 IllegalArgumentException, 모르는 op 도 같다.
         */
        record OnSteering(String op, int value) implements EntityEdit, EntityOp {
            public OnSteering { java.util.Objects.requireNonNull(op, "op"); }

            /** 값을 읽기만 하는 op 인가. */
            public boolean reading() {
                return switch (op) {
                    case "boosting", "boostTime", "factor", "total", "saddle" -> true;
                    default -> false;
                };
            }

            public OnSteering(String op) { this(op, 0); }
        }

        /**
         * 엔티티(플레이어 포함)가 머무는 포털의 처리 상태({@code Entity.portalProcess} 의 NMS 보기 — 서버 PortalProcessor 하나). op:
         * {@code state}(돌려줌 {@link PortalState}, 없으면 null), {@code set}(portal=포털 블록 이름, x·y·z=들어온 칸, value=portalTime, flag=insidePortalThisTick
         * 로 새 처리기를 둔다 — 돌려줌 새 token), {@code clear}(없앤다), {@code entry}(들어온 칸을 x·y·z 로), {@code inside}(flag 로 이번 틱 표시),
         * {@code process}(processPortalTeleportation — flag=canChangeDimensions, 돌려줌 Boolean). state·set·clear 밖의 op 는 token 이 지금 처리기와
         * 다르면(그사이 바뀌었거나 없어짐) IllegalStateException. 포털이 아닌 블록 이름은 IllegalArgumentException.
         */
        record OnPortal(String op, int token, String portal, int x, int y, int z, int value, boolean flag) implements EntityEdit {
            public OnPortal { java.util.Objects.requireNonNull(op, "op"); }
            public OnPortal(String op, int token) { this(op, token, null, 0, 0, 0, 0, false); }
        }

        /**
         * 플레이어의 아이템 재사용 대기({@code Player.cooldowns} 의 NMS 보기 — 서버 플레이어의 대기 표 하나, 플레이어만). op: {@code span}(group → int[]{시작, 끝} 틱,
         * 없으면 null), {@code tick}(지금 틱 — Integer), {@code setTick}(ticks 로), {@code add}(group 에 ticks 만큼 — 클라이언트에 알림), {@code remove}(group 을 지우고
         * 끝났다고 알림), {@code tickAll}(바닐라 tick — 한 틱 가고 끝난 것을 지움), {@code all}(묶음 이름 → int[]{시작, 끝} 사본). 묶음은 use_cooldown 의 cooldown_group 이고 없으면 아이템 이름이다.
         */
        record OnCooldowns(String op, String group, int ticks) implements EntityEdit {
            public OnCooldowns { java.util.Objects.requireNonNull(op, "op"); }
        }

        /**
         * 바닐라 {@code CombatTracker} 의 같은 이름 메서드 하나(플레이어 포함 모든 생물의 서버 전투 기록): {@code recordDamage}(source·amount 를 쓴다)·{@code getDeathMessage}
         * (돌려줌: Text)·{@code getCombatDuration}(돌려줌: Integer)·{@code recheckStatus}.
         */
        record OnCombat(String op, EntityOverrides.Hurt source, float amount) implements EntityEdit {
            public OnCombat { java.util.Objects.requireNonNull(op, "op"); }
        }

        /**
         * 주민의 소문 표({@code Villager.gossips} 의 NMS 보기 — 서버 주민의 GossipContainer 하나, 주민만). op: {@code entries}(대상 UUID → int[5]{종류 선언 순서대로 값, 없으면 0} 사본),
         * {@code add}(target·type 에 value 를 더함 — 한도 규칙은 서버가 적용), {@code removeType}(target 의 type 을 지움, target 이 null 이면 모든 대상), {@code decay}(하루치),
         * {@code put}(target·type 의 값을 value 로 덮어씀, 0 이면 지움), {@code mergeMax}(target·type 의 값을 큰 쪽으로), {@code clear}(모두 지움).
         * type 은 Paper GossipType 의 선언 순서(0~4). 주민이 아니면 IllegalArgumentException.
         */
        record OnGossip(String op, java.util.UUID target, int type, int value) implements EntityEdit {
            public OnGossip { java.util.Objects.requireNonNull(op, "op"); }
        }

        /** {@link OnPortal} {@code state} 의 답: 처리기 표지(token — 같은 처리기면 같다), 포털 블록 이름, 들어온 칸, 머문 시간, 이번 틱 안에 있었는가. */
        record PortalState(int token, String portal, int x, int y, int z, int time, boolean inside) {}

        /** 습격자가 속한 습격({@code Raider.raid} — 읽기 전용): 돌려줌 {@code org.domi.furnace.api.world.RaidInfo}, 습격 밖이면 null. 습격자가 아니면 IllegalArgumentException. */
        record OnRaid() implements EntityEdit {}

        /**
         * 상인의 거래 목록({@code AbstractVillager.offers} 의 NMS 보기가 쓴다). op: {@code read}(거래 {@code List<MerchantRecipe>} 사본, 목록이 없으면 바닐라처럼 만든다),
         * {@code write}(recipes 로 통째로 바꾼다 — 다시 채우지 않는다), {@code reset}(버리고 처음 열 때처럼 다시 만든다),
         * {@code hook}(pull 을 서버 거래 목록을 읽기 전에 부르도록 건다; pull 이 null 이면 뗀다). 상인(주민·떠돌이 상인)이 아니면 IllegalArgumentException.
         */
        record OnOffers(String op, java.util.List<org.domi.furnace.api.entity.MerchantRecipe> recipes, Runnable pull) implements EntityEdit {
            public OnOffers { java.util.Objects.requireNonNull(op, "op"); }
        }

        /**
         * 몹 제어 조작({@link ControlEdit} — 바닐라 {@code MoveControl}·{@code LookControl}·{@code JumpControl}·{@code BodyRotationControl} 의 같은 이름 메서드,
         * 호환 {@code Mob.getMoveControl} 등의 묶인 보기). which 는 {@link ControlEdit#MOVE}·{@link ControlEdit#LOOK}·{@link ControlEdit#JUMP}·{@link ControlEdit#BODY}.
         * 서버 몹의 지금 제어 객체(바닐라 필드)에서. 몹이 아니면 IllegalArgumentException.
         */
        record OnControl(int which, ControlEdit edit) implements EntityEdit {
            public OnControl {
                java.util.Objects.requireNonNull(edit, "edit");
                if (which < ControlEdit.MOVE || which > ControlEdit.BODY) throw new IllegalArgumentException("control " + which);
            }
        }

        /** 접속한 플레이어의 덤 틱(플러그인이 {@code ServerPlayer} 의 틱 메서드를 직접 부름). method: tick·baseTick·aiStep·doTick. 돌려줌: null. */
        record PlayerTick(String method) implements EntityEdit {}

        /**
         * 걸개 메서드 하나의 서버 기본 몸통(T-237): 플러그인 하위 클래스 재정의 안의 {@code super.x()} 처럼, 그 엔티티의 걸개({@link EntityOverrides})를 거치지 않고
         * 서버 몸통을 한 번 돈다(재진입 없음 — 그 안에서 바닐라가 가상 호출하는 다른 메서드는 여전히 걸개를 본다). hook 은 {@link EntityOverrides#TICK} 같은
         * 비트 하나, args 는 그 메서드의 인자(TICK 은 없음). 돌려줌: 그 메서드의 값(void 는 null).
         */
        record DefaultCall(int hook, java.util.List<Object> args) implements EntityEdit {
            public DefaultCall {
                if (Integer.bitCount(hook) != 1) throw new IllegalArgumentException("one hook bit: " + hook);
                args = java.util.List.copyOf(args);
            }
        }

        /** {@link GetNamedField} 의 쓰기(값은 필드 형식의 상자 꼴 그대로, UUID 필드는 UUID 나 null, 열거형 필드는 상수 이름 문자열, 벡터 필드는 {@code double[3]}, 차원과 자리는 {@code GlobalPos}, final 배열 필드는 같은 크기의 배열 — 내용만 옮긴다). 바닐라 필드 대입처럼 다른 일은 하지 않는다. 월드 밖 엔티티는 기록했다가 넣을 때 재생. 돌려줌: null. */
        record SetNamedField(String key, Object value) implements EntityEdit, EntityOp {
            public SetNamedField {
                java.util.Objects.requireNonNull(key, "key");
                if (!(value == null || value instanceof java.util.UUID || value instanceof String || value instanceof Boolean || value instanceof Byte || value instanceof Short || value instanceof Character || value instanceof Integer
                        || value instanceof Long || value instanceof Float || value instanceof Double || value instanceof double[] || value instanceof float[] || value instanceof double[][] || value instanceof org.domi.furnace.api.world.GlobalPos
                        || value instanceof org.domi.furnace.api.world.BlockPos || value instanceof EntityOverrides.Hurt
                        || value instanceof org.domi.furnace.api.item.ItemStack || value instanceof java.util.List<?>)) {
                    throw new IllegalArgumentException(key + " takes a primitive, UUID, enum constant name, vector, array, position, damage source, item stack or list: " + value);
                }
            }
        }

        /** 바닐라 인스턴스 필드 하나 쓰기(값 꼴은 {@link GetField} 와 같다). 월드 밖 엔티티는 기록했다가 넣을 때 재생한다. 돌려줌: null. */
        record SetField(EntityField field, Object value) implements EntityEdit, EntityOp {
            public SetField {
                java.util.Objects.requireNonNull(field, "field");
                if (!field.type().isInstance(value)) throw new IllegalArgumentException(field + " takes " + field.type().getSimpleName() + ": " + value);
                if (value instanceof double[] v) {
                    if (v.length != 3) throw new IllegalArgumentException(field + " takes x, y, z");
                    value = v.clone();
                }
            }
        }
    }

    /**
     * 몹 두뇌 조작 하나({@link EntityEdit.OnBrain}). 기억·활동 이름은 레지스트리 이름({@code "minecraft:walk_target"}). 기억 값은 {@link BrainValue} 의 중립 꼴
     * (상자 원시값·UUID·{@code List<UUID>} 는 그대로).
     */
    /**
     * 몹 길찾기 조작 하나(바닐라 {@code PathNavigation} 의 같은 이름 메서드 — 서버 몹의 지금 길찾기 객체에서). 길은 {@link PathValue}, 칸은 API BlockPos.
     * 돌려줌은 조작마다 적었다.
     */
    sealed interface NavEdit {
        /** 길찾기 종류: "ground"·"wall_climber"·"flying"·"water"·"amphibious". */
        record Kind() implements NavEdit {}
        /** 지금 길찾기가 몹이 따로 쥔 것(익사체의 {@code waterNavigation}·{@code groundNavigation})이면 그 필드 이름, 아니면 null. */
        record Held() implements NavEdit {}
        /** 몹이 쥔 길찾기 {@code field} 를 지금 길찾기로 삼는다(바닐라 {@code navigation} 대입). 돌려줌: null. */
        record Select(String field) implements NavEdit {}
        /** {@code edit} 를 지금 길찾기가 아니라 몹이 쥔 길찾기 {@code field} 에 한다. */
        record On(String field, NavEdit edit) implements NavEdit {}
        /** {@code moveTo(x, y, z, accuracy, speed)}. 돌려줌: Boolean. */
        record MoveTo(double x, double y, double z, int accuracy, double speed) implements NavEdit {}
        /** {@code moveTo(entity, speed)} — 같은 레벨의 엔티티·플레이어(없으면 IllegalArgumentException). 돌려줌: Boolean. */
        record MoveToEntity(java.util.UUID target, double speed) implements NavEdit {}
        /** {@code moveTo(path, speed)}(null 이면 길을 버리고 false). 돌려줌: Boolean. */
        record MoveToPath(PathValue path, double speed) implements NavEdit {}
        /**
         * {@code createPath}: form 0 = (칸 하나, accuracy) — 종류별 재정의(땅은 칸을 땅 높이로), 1 = (칸 하나, range, accuracy), 2 = (칸 모음, accuracy).
         * 돌려줌: PathValue 또는 null.
         */
        record CreatePath(int form, java.util.List<org.domi.furnace.api.world.BlockPos> targets, int range, int accuracy) implements NavEdit {}
        /** {@code createPath(entity, accuracy)}. 돌려줌: PathValue 또는 null. */
        record CreatePathToEntity(java.util.UUID target, int accuracy) implements NavEdit {}
        /** {@code getPath}. 돌려줌: PathValue 또는 null. */
        record GetPath() implements NavEdit {}
        /** {@code stop}·{@code tick}·{@code recomputePath}·{@code resetMaxVisitedNodesMultiplier}. 돌려줌: null. */
        record Run(String what) implements NavEdit {}
        /** {@code isDone}·{@code isInProgress}·{@code canFloat}·{@code isStuck}·땅의 {@code canOpenDoors}·{@code canPassDoors}. 돌려줌: Boolean. */
        record Test(String what) implements NavEdit {}
        /** {@code setCanFloat}·땅의 {@code setCanOpenDoors}·{@code setCanPassDoors}·{@code setAvoidSun}·{@code setCanWalkOverFences}. 돌려줌: null. */
        record SetFlag(String what, boolean value) implements NavEdit {}
        /** {@code setSpeedModifier}·{@code setMaxVisitedNodesMultiplier}. 돌려줌: null. */
        record SetNumber(String what, double value) implements NavEdit {}
        /** {@code getTargetPos}(BlockPos 또는 null)·{@code getMaxDistanceToWaypoint}(Float)·"controlledMobVehicle"(몹이 조종하는 탈것 몹의 UUID 또는 null — 바닐라 getNavigation). */
        record Get(String what) implements NavEdit {}
        /** {@code isStableDestination(pos)}·{@code shouldRecomputePath(pos)}. 돌려줌: Boolean. */
        record TestPos(String what, org.domi.furnace.api.world.BlockPos pos) implements NavEdit {}
        /**
         * 필드 리다이렉트 {@code => bound}(2026-12-16): 서버 길찾기 객체(또는 그 평가기 — 바닐라 {@code NodeEvaluator} 단순 이름 키)의 같은 이름 원시형 필드.
         * key {@code "단순클래스이름#필드"} — 객체의 클래스 사슬에서 그 단순 이름 클래스에 선언된 필드만. 돌려줌: 상자 값. 없는 필드는 IllegalArgumentException.
         */
        record GetNamedField(String key) implements NavEdit {
            public GetNamedField { java.util.Objects.requireNonNull(key, "key"); }
        }
        /** {@link GetNamedField} 의 쓰기(바닐라 필드 대입처럼 값만 — final·다른 형식은 IllegalArgumentException). 돌려줌: null. */
        record SetNamedField(String key, Object value) implements NavEdit {
            public SetNamedField { java.util.Objects.requireNonNull(key, "key"); }
        }
    }

    /**
     * 몹 제어 조작 하나({@link EntityEdit.OnControl}) — 바닐라 제어 클래스의 같은 이름 메서드를 서버 몹의 지금 제어 객체에서. 돌려줌은 조작마다 적었다.
     */
    sealed interface ControlEdit {
        /** 이동 제어({@code Mob.moveControl} — 탈것 몹을 조종 중이면 바닐라 getMoveControl 처럼 호환 쪽이 그 몹으로 간다). */
        int MOVE = 0;
        /** 시선 제어({@code Mob.lookControl}). */
        int LOOK = 1;
        /** 점프 제어({@code Mob.jumpControl}). */
        int JUMP = 2;
        /** 몸통 회전 제어({@code Mob.bodyRotationControl}). */
        int BODY = 3;

        /**
         * 보기 종류: 서버 제어 객체의 클래스 사슬에서 처음 만나는 공개 바닐라 제어 클래스의 단순 이름 — 이동 "SmoothSwimmingMoveControl"·"FlyingMoveControl"·"MoveControl",
         * 시선 "SmoothSwimmingLookControl"·"LookControl", "JumpControl", "BodyRotationControl"(몹마다 다른 안쪽 클래스는 바닐라에서도 밖에서 이름을 못 쓴다).
         */
        record Kind() implements ControlEdit {}
        /** 이동 {@code tick}·점프 {@code jump}·{@code tick}·시선 {@code tick}·몸통 {@code clientTick}. 돌려줌: null. */
        record Run(String what) implements ControlEdit {}
        /** 이동 {@code hasWanted}·시선 {@code isLookingAtTarget}. 돌려줌: Boolean. */
        record Test(String what) implements ControlEdit {}
        /** 이동 {@code getSpeedModifier}·{@code getWantedX/Y/Z}, 시선 {@code getWantedX/Y/Z}. 돌려줌: Double. */
        record Get(String what) implements ControlEdit {}
        /** 이동 {@code setWantedPosition(x, y, z, speed)}. 돌려줌: null. */
        record SetWanted(double x, double y, double z, double speed) implements ControlEdit {}
        /** 이동 {@code strafe(forward, right)}. 돌려줌: null. */
        record Strafe(float forward, float right) implements ControlEdit {}
        /**
         * 시선 {@code setLookAt(x, y, z)}(yMax·xMax 가 null — 몹의 머리 회전 속도·최대 각) 또는 {@code setLookAt(x, y, z, yMax, xMax)}. 엔티티를 보는 바닐라 꼴
         * ({@code setLookAt(entity[, yMax, xMax])})은 호환 쪽이 바닐라처럼 그 엔티티의 x·눈높이(생물이 아니면 상자 가운데)·z 로 바꿔 보낸다. 돌려줌: null.
         */
        record LookAt(double x, double y, double z, Float yMax, Float xMax) implements ControlEdit {}
        /** 필드 리다이렉트 {@code => bound}: 서버 제어 객체의 같은 이름 원시형 필드(key {@code "단순클래스이름#필드"}). 돌려줌: 상자 값. */
        record GetNamedField(String key) implements ControlEdit {
            public GetNamedField { java.util.Objects.requireNonNull(key, "key"); }
        }
        /** {@link GetNamedField} 의 쓰기. 돌려줌: null. */
        record SetNamedField(String key, Object value) implements ControlEdit {
            public SetNamedField { java.util.Objects.requireNonNull(key, "key"); }
        }
    }

    /** 길찾기 노드 하나(바닐라 {@code Node} 의 값 — type 은 바닐라 PathType 순서). */
    record PathNode(int x, int y, int z, float walkedDistance, float costMalus, boolean closed, int type, float g, float h, float f) {}

    /**
     * 길 하나(바닐라 {@code Path} 의 값). token 은 서버 길 객체 — 서버가 준 값을 그대로 돌려주면(moveTo) 그 객체를 쓴다(바닐라처럼 같은 길).
     * token 이 null 이면 노드로 새 길을 만든다.
     */
    record PathValue(Object token, java.util.List<PathNode> nodes, org.domi.furnace.api.world.BlockPos target, boolean reached, int nextNodeIndex) {
        public PathValue { nodes = java.util.List.copyOf(nodes); java.util.Objects.requireNonNull(target, "target"); }
    }

    sealed interface BrainEdit {
        /** 두뇌를 바꾸지 않는 조작인가(월드 밖 몹에서 기록하지 않는다). */
        default boolean reading() {
            return this instanceof GetMemory || this instanceof MemoryNames || this instanceof GetActivities || this instanceof GetSchedule || this instanceof SensorNames
                    || this instanceof Save || this instanceof GetBrainField || this instanceof Sensors || this instanceof RunningBehaviors || this instanceof GetServerField
                    || this instanceof Targetable;
        }

        /** 바닐라 {@code getMemory}. 돌려줌: 등록 안 된 기억이면 null, 아니면 {@link BrainSlot}. */
        record GetMemory(String memory) implements BrainEdit {
            public GetMemory { java.util.Objects.requireNonNull(memory, "memory"); }
        }

        /**
         * 바닐라 {@code setMemoryInternal}: 등록 안 된 기억이면 아무 일도 없고, 값이 빈 모음이면 지운다. value null 은 지우기, ttl {@code Long.MAX_VALUE} 는 만료 없음
         * ({@code ExpirableValue.of(v)}). 서버에서 찾을 수 없는 엔티티·서버 안쪽 값은 IllegalArgumentException. 돌려줌: null.
         */
        record SetMemory(String memory, Object value, long ttl) implements BrainEdit {
            public SetMemory { java.util.Objects.requireNonNull(memory, "memory"); }
        }

        /** 바닐라 {@code clearMemories}(등록은 남기고 값만 비운다). 돌려줌: null. */
        record ClearMemories() implements BrainEdit {}

        /** 돌려줌: 등록된 기억 이름 목록({@code List<String>}). */
        record MemoryNames() implements BrainEdit {}

        /** 돌려줌: {@link BrainActivities}. */
        record GetActivities() implements BrainEdit {}

        /** 바닐라 {@code Sensor.<판정>(이 몹, 대상)}: 공격 목표 기억이 대상이면 투명 무시 조건. 돌려줌: Boolean. 대상이 월드에 없으면 거짓. */
        record Targetable(java.util.UUID target, TargetTest test) implements BrainEdit {
            public Targetable {
                java.util.Objects.requireNonNull(target, "target");
                java.util.Objects.requireNonNull(test, "test");
            }
        }

        /**
         * 바닐라 {@code addActivityAndRemoveMemoriesWhenStopped}(다른 addActivity* 도 이 꼴로 온다): 활동 조건(기억 이름 → MemoryStatus 이름)을 바꾸고,
         * 멈출 때 지울 기억(비면 바꾸지 않음)을 정하고, 행동을 우선순위 자리에 더한다. 행동은 서버 두뇌가 바닐라 순서로 부른다. 돌려줌: null.
         * 두뇌 틱 도중이면 틱 끝에 반영된다.
         */
        record AddActivity(String activity, java.util.List<BehaviorEntry> behaviors, java.util.Map<String, String> conditions,
                           java.util.List<String> eraseWhenStopped) implements BrainEdit {
            public AddActivity {
                java.util.Objects.requireNonNull(activity, "activity");
                behaviors = java.util.List.copyOf(behaviors);
                conditions = java.util.Map.copyOf(conditions);
                eraseWhenStopped = java.util.List.copyOf(eraseWhenStopped);
            }
        }

        /** 바닐라 {@code removeAllBehaviors}: 모든 행동을 뺀다(돌고 있어도 멈추지 않는다 — 바닐라와 같다). 돌려줌: null. */
        record RemoveAllBehaviors() implements BrainEdit {}

        /** 바닐라 {@code getRunningBehaviors}. 돌려줌: 목록 — 플러그인이 넣은 행동은 그 {@link ForeignBehavior}, 서버 행동은 {@link ServerBehavior}. */
        record RunningBehaviors() implements BrainEdit {}

        /** 서버 행동 하나 다루기({@link ServerBehavior#token()}). 돌려줌: STATUS·TRY_START 는 Boolean(돌고 있는가·시작했는가), DEBUG_STRING 은 String, 나머지 null. */
        record OnServerBehavior(Object token, BehaviorOp op, long gameTime) implements BrainEdit {
            public OnServerBehavior {
                java.util.Objects.requireNonNull(token, "token");
                java.util.Objects.requireNonNull(op, "op");
            }
        }

        /**
         * 이 두뇌가 준 서버 객체(행동·감지기·기억 값 — token)의 같은 이름 필드(2026-12-16, {@code => bound}): key {@code 단순클래스이름#필드} — 서버 클래스 사슬에서
         * 그 이름 클래스에 선언된 원시형·열거형 필드. 돌려줌: 상자 값, 열거형은 상수 이름.
         */
        record GetServerField(Object token, String key) implements BrainEdit {
            public GetServerField {
                java.util.Objects.requireNonNull(token, "token");
                java.util.Objects.requireNonNull(key, "key");
            }
        }

        /** {@link GetServerField} 의 쓰기(값은 상자 꼴, 열거형은 상수 이름). final 필드는 거절. 돌려줌: null. */
        record SetServerField(Object token, String key, Object value) implements BrainEdit {
            public SetServerField {
                java.util.Objects.requireNonNull(token, "token");
                java.util.Objects.requireNonNull(key, "key");
            }
        }

        /** 서버 두뇌 자신의 같은 이름 필드(2026-12-17, {@code Brain.lastScheduleUpdate} 등). 돌려줌: 상자 값. */
        record GetBrainField(String key) implements BrainEdit {
            public GetBrainField { java.util.Objects.requireNonNull(key, "key"); }
        }

        /** {@link GetBrainField} 의 쓰기. 돌려줌: null. */
        record SetBrainField(String key, Object value) implements BrainEdit {
            public SetBrainField { java.util.Objects.requireNonNull(key, "key"); }
        }

        /** 바닐라 감지기(두뇌를 만든 순서, 플러그인 감지기 빼고). 돌려줌: {@code List<ServerSensor>}. */
        record Sensors() implements BrainEdit {}

        /** 바닐라 {@code Sensor.tick(level, entity)} 를 서버 감지기에(받은 레벨·엔티티 대신 이 몹). 돌려줌: null. */
        record TickServerSensor(Object token) implements BrainEdit {
            public TickServerSensor { java.util.Objects.requireNonNull(token, "token"); }
        }

        /** 바닐라 {@code tick(level, entity)}: 감지기·행동을 한 번 더 돌린다. 돌려줌: null. */
        record Tick() implements BrainEdit {}

        /** 바닐라 {@code stopAll(level, entity)}: 돌고 있는 행동을 모두 멈춘다. 돌려줌: null. */
        record StopAll() implements BrainEdit {}

        /** 바닐라 {@code getSchedule}. 돌려줌: {@link ScheduleValue}. */
        record GetSchedule() implements BrainEdit {}

        /** 바닐라 {@code setSchedule}. 돌려줌: null. 이 판에 없는 활동 이름은 IllegalArgumentException. */
        record SetSchedule(ScheduleValue schedule) implements BrainEdit {
            public SetSchedule { java.util.Objects.requireNonNull(schedule, "schedule"); }
        }

        /** 두뇌 저장 꼴(바닐라 {@code Brain.codec} 이 내는 것과 같은 NBT, 엔티티 저장의 "Brain"). 돌려줌: {@link org.domi.furnace.api.nbt.NbtCompound}. */
        record Save() implements BrainEdit {}

        /** 감지기 이름 목록(바닐라 SensorType 등록 이름, 두뇌를 만든 순서). 돌려줌: {@code List<String>}. */
        record SensorNames() implements BrainEdit {}

        /** 활동 바꾸기(바닐라 같은 이름 메서드). 돌려줌: null. 이 판에 없는 활동 이름은 IllegalArgumentException. */
        record SetActivity(ActivityOp op, java.util.List<String> activities, long dayTime, long gameTime) implements BrainEdit {
            public SetActivity {
                java.util.Objects.requireNonNull(op, "op");
                activities = java.util.List.copyOf(activities);
            }
        }
    }

    /**
     * 플러그인이 NMS 두뇌에 넣은 행동(바닐라 {@code BehaviorControl}): 서버 두뇌가 바닐라 행동과 같은 자리·순서로 부른다(소유 region 스레드, 두뇌 틱 안).
     * 예외를 던지면 서버가 그 행동을 두뇌에서 뗀다. 같은 객체를 여러 활동에 넣으면 같은 행동이다(상태를 함께 쓴다).
     */
    interface ForeignBehavior {
        /** 바닐라 {@code getStatus() == RUNNING}. */
        boolean running();

        boolean tryStart(long gameTime);

        void tickOrStop(long gameTime);

        void doStop(long gameTime);

        String debugString();
    }

    /** 우선순위 자리 하나의 행동. */
    record BehaviorEntry(int priority, ForeignBehavior behavior) {
        public BehaviorEntry { java.util.Objects.requireNonNull(behavior, "behavior"); }
    }

    /** 서버가 돌리는 행동 하나(바닐라 행동의 서버 판): 다룰 때 token 을 그대로 돌려준다. */
    record ServerBehavior(Object token, String debugString) {
        public ServerBehavior { java.util.Objects.requireNonNull(token, "token"); }
    }

    /** {@link BrainEdit.OnServerBehavior} 의 바닐라 메서드: getStatus·tryStart·tickOrStop·doStop. */
    enum BehaviorOp { STATUS, TRY_START, TICK_OR_STOP, DO_STOP, DEBUG_STRING }

    /**
     * 일정: 바닐라 등록 일정이면 key(empty·simple·villager_baby·villager_default), 아니면 하루 중 활동이 바뀌는 틱과 그 활동(틱 0 부터, 오름차순) —
     * 바닐라 {@code getActivityAt(틱)} 이 그 틱 이하 마지막 바뀜의 활동인 일정과 같다.
     */
    record ScheduleValue(String key, java.util.List<ScheduleChange> changes) {
        public ScheduleValue {
            if ((key == null) == (changes == null)) throw new IllegalArgumentException("a schedule is a key or a change list");
            if (changes != null) changes = java.util.List.copyOf(changes);
        }
    }

    record ScheduleChange(int tick, String activity) {
        public ScheduleChange { java.util.Objects.requireNonNull(activity, "activity"); }
    }

    /** 감지 판정(바닐라 {@code Sensor} 정적 메서드)의 종류: isEntityTargetable·isEntityAttackable·isEntityAttackableIgnoringLineOfSight. */
    enum TargetTest { TARGETABLE, ATTACKABLE, ATTACKABLE_IGNORING_LINE_OF_SIGHT }

    /** {@link BrainEdit.SetActivity} 의 바닐라 메서드: setActiveActivityIfPossible(활동 하나)·setActiveActivityToFirstValid·useDefaultActivity·setDefaultActivity(하나)·setCoreActivities·updateActivityFromSchedule(시간 둘). */
    enum ActivityOp { IF_POSSIBLE, FIRST_VALID, USE_DEFAULT, SET_DEFAULT, SET_CORE, FROM_SCHEDULE }

    /** 등록된 기억 하나: 값이 있는가, 중립 값(없으면 null), 남은 틱(바닐라 {@code getTimeUntilExpiry} — 값 없으면 0). */
    /** token: 서버 기억 값 객체(바닐라 ExpirableValue 의 짝 — 남은 틱을 => bound 로 읽고 쓴다), 없으면 null. */
    record BrainSlot(boolean present, Object value, long timeToLive, Object token) {
        public BrainSlot(boolean present, Object value, long timeToLive) { this(present, value, timeToLive, null); }
    }

    /** 서버 감지기 하나: token 은 서버 감지기, type 은 "minecraft:이름". */
    record ServerSensor(Object token, String type) {
        public ServerSensor {
            java.util.Objects.requireNonNull(token, "token");
            java.util.Objects.requireNonNull(type, "type");
        }
    }

    /** 두뇌 활동 상태: 켜진 활동(서버 순서)·핵심 활동·기본 활동. */
    record BrainActivities(java.util.List<String> active, java.util.List<String> core, String defaultActivity) {}

    /** 두뇌 기억 값의 중립 꼴(서버 값 ↔ NMS 값). Boolean·Integer·Long·UUID·{@code List<UUID>} 는 이 꼴 없이 그대로 오간다. */
    sealed interface BrainValue {
        /** {@code Unit} 값(표시만 하는 기억). */
        record Flag() implements BrainValue {}

        /** API 로 옮기지 않는 서버 안쪽 값(길·피해 원인 등). 읽기만 — 값이 "있다"는 것은 알 수 있다. */
        record Opaque(String kind) implements BrainValue {}

        /** 엔티티 하나(같은 레벨). */
        record EntityRef(java.util.UUID id) implements BrainValue {
            public EntityRef { java.util.Objects.requireNonNull(id, "id"); }
        }

        /** 엔티티 목록. visible 이 null 이 아니면 바닐라 {@code NearestVisibleLivingEntities}(가까운 것 전부와 그 가운데 보이는 것). */
        record Entities(java.util.List<java.util.UUID> nearby, java.util.List<java.util.UUID> visible) implements BrainValue {
            public Entities {
                nearby = java.util.List.copyOf(nearby);
                visible = visible == null ? null : java.util.List.copyOf(visible);
            }
        }

        record Pos(int x, int y, int z) implements BrainValue {}

        record GlobalPos(String dimension, int x, int y, int z) implements BrainValue {
            public GlobalPos { java.util.Objects.requireNonNull(dimension, "dimension"); }
        }

        /** {@code List<GlobalPos>}(set 거짓) 또는 {@code Set<GlobalPos>}(set 참, 넣은 순서). */
        record GlobalPositions(java.util.List<GlobalPos> positions, boolean set) implements BrainValue {
            public GlobalPositions { positions = java.util.List.copyOf(positions); }
        }

        /** 바닐라 {@code PositionTracker}: entity 가 있으면 {@code EntityTracker(entity, eyes)}, 없으면 그 자리의 {@code BlockPosTracker}(x·y·z 는 currentPosition). */
        record Tracker(java.util.UUID entity, boolean eyes, double x, double y, double z) implements BrainValue {}

        /** 바닐라 {@code WalkTarget}. */
        record Walk(Tracker target, float speed, int closeEnough) implements BrainValue {
            public Walk { java.util.Objects.requireNonNull(target, "target"); }
        }
    }

    /** {@link EntityEdit.GetField}·{@link EntityEdit.SetField} 의 필드: 바닐라 엔티티의 같은 이름 필드(DELTA_MOVEMENT 는 {@code get/setDeltaMovement}). */
    enum EntityField {
        /** {@code LivingEntity.hurtTime}. */
        HURT_TIME(Integer.class),
        /** {@code LivingEntity.hurtDuration}. */
        HURT_DURATION(Integer.class),
        /** {@code Entity.hurtMarked}: 다음 추적 때 속도를 한 번 보낸다. */
        HURT_MARKED(Boolean.class),
        /** {@code Entity.getDeltaMovement()}·{@code setDeltaMovement(x, y, z)}: {@code double[] {x, y, z}}. */
        DELTA_MOVEMENT(double[].class),
        /** {@code Entity.mainSupportingBlockPos}: {@code int[] {x, y, z}} 또는 null(읽기 전용 — 지지 블록은 서버 이동 계산이 정한다). */
        SUPPORTING_BLOCK(int[].class),
        /** Paper {@code Entity.lastLavaContact}: 마지막으로 닿은 용암 칸 {@code int[] {x, y, z}} 또는 null(읽기), 쓰기는 같은 꼴(비우려면 빈 배열). */
        LAST_LAVA_CONTACT(int[].class),
        /** Paper {@code LivingEntity.lastClimbablePos}(Optional&lt;BlockPos&gt;): 마지막으로 사다리·덩굴에 닿은 칸 {x,y,z}(없으면 null). 생물만 갖는다. */
        LAST_CLIMBABLE_POS(int[].class),
        /** 순찰 몬스터(Paper PatrollingMonster.patrolTarget)의 목표 칸. 없으면 빈 값. */
        PATROL_TARGET(int[].class),
        /** Paper {@code PathfinderMob.movingTarget}: 칸 찾아가기 목표가 정한 칸 {x, y, z} 또는 null(읽기), 쓰기는 같은 꼴(비우려면 빈 배열). */
        MOVING_TARGET(int[].class),
        /** Paper {@code LivingEntity.frictionState}(adventure TriState): 0 NOT_SET, 1 FALSE, 2 TRUE. 생물·플레이어. */
        FRICTION_STATE(Integer.class),
        /** Paper {@code Evoker.wololoTarget}: 목표 양의 UUID 또는 null(읽기), 쓰기는 같은 꼴(비우려면 UUID(0,0) — SetField 는 null 을 못 받는다). */
        EVOKER_WOLOLO_TARGET(java.util.UUID.class),
        /** Paper {@code Entity.invulnerableTime}: 피해 뒤 무적 시간(생물만 — 서버에 다른 엔티티는 없다, 읽으면 0). */
        INVULNERABLE_TIME(Integer.class),
        /** Paper {@code ExperienceOrb.sourceEntityId}: 구슬을 만든 엔티티 UUID 또는 null(읽기), 쓰기는 같은 꼴(비우려면 UUID(0,0)). */
        EXP_SOURCE_ENTITY_ID(java.util.UUID.class),
        /** Paper {@code Mob.handDropChances}(public final float[]): 서버 배열 그대로(읽기 전용 — 원소를 바꾸면 서버가 바뀐다). */
        HAND_DROP_CHANCES(float[].class),
        /** Paper {@code Mob.armorDropChances}(public final float[]): 서버 배열 그대로. */
        ARMOR_DROP_CHANCES(float[].class),
        /** Paper {@code Mob.bodyArmorDropChance}(protected float): 동물 갑옷 칸의 드롭 확률(몹만). */
        BODY_ARMOR_DROP_CHANCE(Float.class),
        /** Paper {@code Entity.maxAirTicks}: 최대 공기(플러그인이 안 바꿨으면 종류 기본값). 플레이어도 같다(PlayerVitals). */
        MAX_AIR(Integer.class),
        /** {@code Entity.fluidHeight}: {@code double[] {물, 용암}} 걸친 유체의 높이(읽기 전용 — 서버 유체 계산이 정한다). */
        FLUID_HEIGHT(double[].class),
        /** {@code Player.experienceLevel}: 경험치 레벨(플레이어만; 필드만 바꾼다 — 진행도·총량·패킷은 건드리지 않는다, 바닐라 필드 대입과 같다). */
        /** {@code Bee.hivePos}: {@code int[] {x, y, z}} 또는 null(읽기), 쓰기는 같은 꼴(없애려면 빈 배열 — SetField 는 null 을 못 받는다). */
        BEE_HIVE_POS(int[].class),
        /** {@code Bee.savedFlowerPos}: {@link #BEE_HIVE_POS} 와 같은 꼴. */
        BEE_FLOWER_POS(int[].class),
        /** {@code LivingEntity.useItem}: 쓰고 있는 아이템({@link org.domi.furnace.api.item.ItemStack}; 필드만 바꾼다 — 플레이어는 쓰는 손의 아이템이라 쓰기는 무시). */
        USE_ITEM(org.domi.furnace.api.item.ItemStack.class),
        /** {@code LivingEntity.useItemRemaining}: 아이템 사용 남은 틱(필드만 바꾼다). */
        USE_ITEM_REMAINING(Integer.class),
        /** Paper {@code Player.affectsSpawning}: 스폰·사라짐 판정에 들어가는 플레이어인가(플레이어만). */
        AFFECTS_SPAWNING(Boolean.class),
        /** Paper {@code Player.sleepCounter}(protected int): 자는 틱 수(서버 플레이어의 잠 세는 값 — 100 이면 충분히 잠). */
        SLEEP_COUNTER(Integer.class),
        EXPERIENCE_LEVEL(Integer.class),
        /** {@code Player.totalExperience}: 총 경험치(플레이어만; 필드만 바꾼다 — 다음 틱 값이 달라졌으면 클라이언트에 알린다). */
        EXPERIENCE_TOTAL(Integer.class),
        /** {@code Player.experienceProgress}: 다음 레벨까지의 진행도 0..1(플레이어만; 필드만 바꾼다). */
        EXPERIENCE_PROGRESS(Float.class),
        /** {@code Entity.fluidOnEyes}: {@code boolean[] {물, 용암}} 눈이 어느 유체 안인가(읽기 전용 — 서버 유체 계산이 정한다). */
        FLUID_ON_EYES(boolean[].class),
        /** {@code BlockAttachedEntity.pos}: {@code int[] {x, y, z}} 걸이 엔티티가 걸린 블록 칸(읽기 전용 — 걸이 엔티티만). */
        ATTACHED_POS(int[].class),
        /** {@code LivingEntity.swingingArm}: 휘두른 손(0 주 손, 1 보조 손; 읽기 전용 — 휘두르기는 swing 이 정한다). */
        SWINGING_ARM(Integer.class),
        /** {@code AbstractVillager.tradingPlayer}: 거래 중인 플레이어의 UUID(없으면 null; 읽기 전용 — 거래 창이 정한다). */
        TRADING_PLAYER(java.util.UUID.class),
        /** {@code Animal.breedItem}: 사랑 모드로 만든 먹이({@code org.domi.furnace.api.item.ItemStack}, 없으면 null). 읽고 쓸 수 있다(Paper 의 공개 필드). */
        BREED_ITEM(org.domi.furnace.api.item.ItemStack.class),
        /** {@code AbstractArrow.pickupItemStack}: 줍는 아이템(저장된 값 그대로, 빈 스택 가능; 읽고 쓸 수 있다). */
        PICKUP_ITEM(org.domi.furnace.api.item.ItemStack.class),
        /** {@code AbstractArrow.firedFromWeapon}: 쏜 무기(없으면 빈 스택 — SetField 는 null 을 못 받아 빈 스택이 "무기 없음"; 서버도 빈 무기와 없는 무기를 같게 다룬다). 읽고 쓸 수 있다. */
        FIRED_FROM_WEAPON(org.domi.furnace.api.item.ItemStack.class),
        /** {@code FishingHook.hookedIn}: 걸린 엔티티의 UUID 또는 null(읽기), 쓰기는 같은 꼴(비우려면 UUID(0,0)) — 낚시찌와 같은 월드의 엔티티만. 필드만 바꾼다. */
        HOOKED_IN(java.util.UUID.class),
        /** {@code FireworkRocketEntity.attachedToEntity}: 붙은 생물의 UUID 또는 null(읽기), 쓰기는 같은 꼴(비우려면 UUID(0,0)) — 로켓과 같은 region 이 보는 생물만. 필드만 바꾼다. */
        FIREWORK_ATTACHED_TO(java.util.UUID.class),
        /** {@code Entity.xo}: 지난 틱 시작 때의 X(접속한 플레이어는 서버 틱 시작 자리 — 필드만 바꾼다). */
        OLD_X(Double.class),
        /** {@code Entity.yo}: 지난 틱 시작 때의 Y. */
        OLD_Y(Double.class),
        /** {@code Entity.zo}: 지난 틱 시작 때의 Z. */
        OLD_Z(Double.class),
        /** {@code LivingEntity.shieldBlockingDelay}: 방패를 든 뒤 막기 시작까지 틱(플러그인이 바꿀 수 있다). 생물만 — 아니면 IllegalArgumentException. */
        SHIELD_DELAY(Integer.class),
        /** {@code Entity.eyeHeight}: 지금 몸 크기의 눈높이(읽기 전용 — 자세·크기가 정한다). */
        EYE_HEIGHT(Float.class),
        /** {@code Entity.inBlockState}: 발이 있는 칸의 블록 상태 번호(읽기 전용 — 서버가 틱마다 다시 구한다). 플레이어는 서버 틱이 구한 값, 아직 틱 전이면 -1. */
        IN_BLOCK_STATE(Integer.class);

        private final Class<?> type;

        EntityField(Class<?> type) { this.type = type; }

        public Class<?> type() { return type; }
    }

    /** {@link EntityEdit.SetFlag} 의 설정: 바닐라 Entity 의 같은 이름 메서드. */
    enum EntityFlag {
        /** {@code setInvisible}(공유 플래그 5). */
        INVISIBLE,
        /** {@code setGlowingTag}(NBT "Glowing", 공유 플래그 6 = isCurrentlyGlowing). */
        GLOWING_TAG,
        /** {@code setSharedFlagOnFire}(공유 플래그 0 = 값 또는 HasVisualFire). */
        ON_FIRE,
        /** {@code setSilent}. */
        SILENT,
        /** {@code setOnGround}(딛고 선 블록도 다시 찾는다). */
        ON_GROUND,
        /** {@code setCustomNameVisible}. */
        CUSTOM_NAME_VISIBLE
    }

    /**
     * 월드에 있는 엔티티의 칸 보기(엔티티 데이터 설계 D5). 주인 스레드에서 부른다(플레이어는 아무 스레드 — 소유 스레드가 틱마다 갈아 끼우는 전체 사본). 처음 부르면 서버가 그 엔티티의 칸 사본을 만들고, 그 뒤 칸이
     * 바뀔 때마다 주인 스레드에서 사본을 갈아 끼운다 — {@link WatchedEntityData#slots()} 는 어느 스레드에서도 막히지 않고 최근 사본을 읽는다.
     * 같은 엔티티는 같은 객체를 돌려준다. 칸 쓰기는 {@link #entityEditNow} 의 {@link EntityEdit.SetData}·{@link EntityEdit.SetDataFlag}.
     */
    default WatchedEntityData watchEntityData(org.domi.furnace.api.entity.Entity entity) { throw new UnsupportedOperationException("watchEntityData"); }

    /** {@link #watchEntityData} 의 값. */
    interface WatchedEntityData {
        /** 칸마다 (번호, 정의 값, 지금 값, 더러움=false) — 주인 스레드가 마지막으로 갈아 끼운 사본. 엔티티가 사라진 뒤에는 마지막 값. */
        java.util.List<EntityDataSlot> slots();
    }

    /**
     * 월드에 있는 몹의 목표 선택기(몹 목표 설계 M1 — 호환 계층의 {@code GoalSelector}·{@code WrappedGoal}·{@code Goal} 모양). 몹이 아니면 null.
     * 돌려준 객체와 그 메서드는 그 몹의 주인 스레드에서만 쓴다(다른 스레드면 ThreadOwnershipException). 서버 목표·감싼 목표는 불투명 객체로 오가고
     * 같은 서버 객체는 같은 객체다. 깃발은 {@link org.domi.furnace.api.entity.ai.GoalControl} 순서의 비트.
     */
    default MobGoals mobGoals(org.domi.furnace.api.entity.Entity entity) { throw new UnsupportedOperationException("mobGoals"); }

    /**
     * 바닐라 목표 생성자의 엔티티 클래스 매개변수(몹 목표 설계 M2b). {@code playersOnly} 면 플레이어만(바닐라 플레이어 검색 길), 아니면 종류 이름이
     * {@code types} 안인 엔티티(플레이어 없음).
     */
    record GoalTargets(boolean playersOnly, java.util.Set<String> types) {}

    /**
     * 바닐라 목표 생성자의 아이템 판정 매개변수(예 TemptGoal, 몹 목표 설계 M2b-2). {@code test} 가 null 이면 아이템 종류 이름이 {@code items} 안인 스택
     * ({@code items} 가 비었으면 빈 스택만 — 바닐라 빈 Ingredient). 아니면 그 판정을 주인 스레드에서 API 스택으로 부른다(플러그인 코드 — 예외면 로그 한 번 뒤
     * 늘 거짓). {@code owner} 는 로그에 쓸 플러그인 이름, {@code alive} 는 그 플러그인이 켜져 있는가(null 이면 늘 참) — 꺼지면 판정을 부르지 않고 그 목표가
     * 몹의 선택기에서 빠진다. 판정을 여러 몹이 나눠 쓰면 서로 다른 region 스레드가 동시에 부를 수 있다.
     */
    record GoalItems(java.util.Set<String> items, java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> test, String owner,
                     java.util.function.BooleanSupplier alive) {}

    /**
     * 바닐라 목표 생성자의 엔티티 판정 매개변수({@code Predicate<LivingEntity>}, 몹 목표 M2b-2). 서버가 후보 엔티티의 핸들로 주인 스레드에서 부른다
     * (플러그인 코드 — {@link GoalItems} 와 같은 예외·꺼짐 처리). 판정을 여러 몹이 나눠 쓰면 서로 다른 region 스레드가 동시에 부를 수 있다.
     */
    record GoalEntities(java.util.function.Predicate<org.domi.furnace.api.entity.Entity> test, String owner, java.util.function.BooleanSupplier alive) {}

    /**
     * 바닐라 PanicGoal 의 피해 종류 태그 매개변수(몹 목표 M2b-2). {@code dynamic} 이 null 이면 고정 태그 {@code tag}(null 이면 어느 피해도 맞지 않음 —
     * 다른 레지스트리의 태그), 아니면 판정 때마다 부르는 함수(플러그인 코드 — null 을 돌려주면 안 된다, 같은 예외·꺼짐 처리). 함수는 그 몹의 주인
     * 스레드에서 불리지만, 같은 함수 객체를 여러 몹에 쓰면 서로 다른 region 스레드가 동시에 부를 수 있다.
     */
    record GoalDamageTag(String tag, java.util.function.Supplier<String> dynamic, String owner, java.util.function.BooleanSupplier alive) {}

    /** 바닐라 목표의 클래스 목록 매개변수(예 HurtByTargetGoal 무시 클래스). 하나라도 맞으면 맞다 — 여기서는 플레이어와 종류가 함께여도 된다. */
    record GoalClassList(java.util.List<GoalTargets> any) {}

    /** 플러그인 목표 하나의 콜백(몹 목표 설계 M2a). 모두 그 몹의 주인 스레드에서 불린다. */
    interface GoalCallbacks {
        /** 플러그인 목표 객체(호환 보기·같음·{@code removeGoal} 판정에 쓴다). */
        Object target();

        /** 그 목표를 만든 플러그인 이름(로그용). */
        String owner();

        /** 그 플러그인이 켜져 있는가. */
        boolean alive();

        boolean canUse();

        boolean canContinueToUse();

        boolean isInterruptable();

        void start();

        void stop();

        boolean requiresUpdateEveryTick();

        void tick();

        /** 지금 깃발({@code GoalControl} 순서 비트: MOVE·LOOK·JUMP·TARGET). 확인할 때마다 읽는다. */
        int flags();
    }

    /** {@link #mobGoals} 의 값. {@code targets} 가 참이면 대상 선택기({@code targetSelector}), 아니면 행동 선택기({@code goalSelector}). */
    interface MobGoals {
        /** 선택기의 감싼 목표들(넣은 순서). */
        java.util.List<Object> available(boolean targets);

        /** {@link #available} 의 개수(복사 없이). */
        int availableSize(boolean targets);

        /** 같은 목표(안의 목표가 같은)를 감싼 것이 집합에 있는가(복사 없이). */
        boolean inSet(boolean targets, Object wrapped);

        /**
         * 바닐라 {@code removeGoal}: 그 목표를 돌고 있으면 멈추고 집합에서 뺀다. {@code goal} 은 서버 목표 또는 {@link #adopt} 에 넘긴
         * 플러그인 목표 객체({@link GoalCallbacks#target}, 같은 객체인지로 찾는다).
         */
        void removeGoal(boolean targets, Object goal);

        /**
         * 플러그인이 만든 목표(몹 목표 설계 M2a)를 서버 목표로 감싼다. 서버가 그 몹의 주인 스레드에서 콜백을 부른다. 콜백이 예외를 던지면 로그 한 번 남기고
         * 그 목표만 멈추며, 플러그인이 꺼지면 스스로 두 선택기에서 빠진다. 같은 {@code target} 을 감싼 서버 목표끼리는 같다(equals — 집합에 한 번만).
         */
        Object adopt(GoalCallbacks callbacks);

        /**
         * 바닐라 목표 생성자(몹 목표 설계 M2b): 이 몹으로 서버 목표를 만든다. {@code vanillaClass} 는 바닐라 목표 클래스의 짧은 이름(예 {@code MeleeAttackGoal}),
         * {@code args} 는 몹 다음의 매개변수(수·참거짓·{@link GoalTargets}). 맞는 생성자가 없으면 null. 바닐라 생성자의 검사 예외는 그대로 던진다.
         */
        Object vanillaGoal(String vanillaClass, Object... args);

        /**
         * 몹이 따로 쥔 목표 필드(12-22, 예 {@code Zombie#breakDoorGoal} — 선택기에 들었는지와 상관없다)의 서버 목표, 없으면 null.
         * {@code key} 는 {@link EntityEdit.GetNamedField} 와 같은 꼴.
         */
        Object heldGoal(String key);

        /** {@link #heldGoal} 필드에 서버 목표를 둔다(null 가능). 형이 맞지 않거나 final 이면 IllegalArgumentException. */
        void holdGoal(String key, Object goal);

        /**
         * 바닐라 목표를 만든 뒤 설정하는 메서드(몹 목표 M2b-2, 예 {@code HurtByTargetGoal#setAlertOthers} — {@code call} 은 "클래스#메서드").
         * {@code args} 는 {@link #vanillaGoal} 과 같은 종류. 그 목표·메서드 조합이 아니면 UnsupportedOperationException.
         */
        void configureGoal(Object goal, String call, Object... args);

        /** 집합에서만 뺀다(바닐라 {@code removeAllGoals}·{@code getAvailableGoals().remove…} — 돌던 목표도 멈추지 않는다). */
        void removeFromSet(boolean targets, java.util.function.Predicate<Object> wrapped);

        /** 감싼 목표를 집합에 넣는다(바닐라 {@code getAvailableGoals().add}). 같은 목표가 이미 있으면 거짓. */
        boolean addToSet(boolean targets, Object wrapped);

        /** 바닐라 {@code addGoal}: 서버 목표를 우선순위와 함께 감싸 넣는다. */
        void addGoal(boolean targets, int priority, Object goal);

        /** 바닐라 {@code Mob#isNoAi}·{@code setNoAi}. */
        boolean isNoAi();

        void setNoAi(boolean noAi);

        /**
         * 공격 대상 바꾸기: plain 이면 바닐라 {@code Mob#setTarget(target)}(종류별 재정의 — 크리퍼는 염소를 안 받는다), 아니면 Paper
         * {@code setTarget(target, reason, fireEvent)}(fireEvent 가 거짓이면 EntityTargetEvent 를 묻지 않는다, reason null 은 UNKNOWN 과 같다). target 은 같은 레벨의 엔티티·플레이어 UUID,
         * null 이면 대상을 없앤다. 그런 대상이 이 레벨에 없으면 IllegalArgumentException. 돌려줌: 바꿨는가(이벤트 취소·거절이면 false).
         */
        default boolean setTarget(java.util.UUID target, boolean plain, org.domi.furnace.api.event.entity.EntityTargetEvent.TargetReason reason,
                                  boolean fireEvent) {
            throw new UnsupportedOperationException("setTarget");
        }

        void tick(boolean targets);

        void tickRunningGoals(boolean targets, boolean force);

        /** 바닐라 {@code setControlFlag}(깃발 하나 — {@code GoalControl} 순서 번호). */
        void setControlFlag(boolean targets, int control, boolean enabled);

        /** Paper {@code inactiveTick}. */
        boolean inactiveTick(boolean targets);

        /** Paper {@code hasTasks}. */
        boolean hasTasks(boolean targets);

        // ---- 감싼 목표·목표 하나(서버 객체)

        int priority(Object wrapped);

        Object goal(Object wrapped);

        boolean isRunning(Object wrapped);

        boolean canBeReplacedBy(Object wrapped, Object other);

        /** 이 서버 목표에 가장 가까운 바닐라 목표 클래스 이름({@code net.minecraft.world.entity.ai.goal.…}). 감싼 목표면 {@code …WrappedGoal}. */
        String vanillaClass(Object goal);

        /**
         * 목표의 바닐라 클래스 이름 그대로(Paper 목표 이름표용 — 패키지 없이, 몹 안쪽 클래스는 {@code Bee$BeeAttackGoal}, 바닐라에도 이름 없는 클래스는
         * {@code AbstractSkeleton$1}). {@link #vanillaClass} 와 달리 가장 가까운 이식 부모로 올라가지 않는다. {@link #adopt} 로 넣은 플러그인 목표면 null,
         * Furnace API 로 넣은 목표면 그 이름표 {@code 이름공간:이름}.
         */
        default String goalName(Object goal) { throw new UnsupportedOperationException("goalName"); }

        /** 이 서버 객체에 붙인 호환 객체(없으면 null)와 붙이기. */
        Object view(Object serverObject);

        void setView(Object serverObject, Object view);

        boolean canUse(Object goal);

        boolean canContinueToUse(Object goal);

        boolean isInterruptable(Object goal);

        void start(Object goal);

        void stop(Object goal);

        boolean requiresUpdateEveryTick(Object goal);

        void tickGoal(Object goal);

        /** 쥐는 깃발({@code GoalControl} 순서의 비트). */
        int flags(Object goal);

        void setFlags(Object goal, int controls);

        /**
         * 필드 리다이렉트 {@code => goal} 의 읽기: 서버 목표({@code goal})의 바닐라 목표 클래스 필드(key {@code "단순클래스이름#필드"} — 그 이름의
         * 서버 클래스에 선언된 원시형 인스턴스 필드) 값. 상자 꼴. 호출은 그 몹의 주인 스레드에서만.
         */
        default Object namedField(Object goal, String key) { throw new UnsupportedOperationException("namedField"); }

        /**
         * 필드 리다이렉트 {@code => goal-own} 의 읽기(서버 목표의 보기일 때): {@link #namedField} 에 더해 엔티티 필드는 API 엔티티, 위치 필드는 {@code int[]{x, y, z}}, 위치 목록은 그 배열의 목록,
         * 빈 필드는 null. 서버 목표에 같은 이름의 값이 없으면 IllegalArgumentException.
         */
        default Object namedObject(Object goal, String key) { throw new UnsupportedOperationException("namedObject"); }

        /** {@link #namedField} 의 쓰기 — 바닐라 필드 대입처럼 값만 바꾼다(final·형이 다른 값은 IllegalArgumentException). */
        default void setNamedField(Object goal, String key, Object value) { throw new UnsupportedOperationException("setNamedField"); }
    }

    /** {@link #addNmsEntityNow} 가 재생할 엔티티 조작 하나. */
    sealed interface EntityOp {
        /** 바닐라 {@code Entity#load(tag)}. */
        record Load(org.domi.furnace.api.nbt.NbtCompound tag) implements EntityOp {}

        /** 바닐라 {@code Entity#absMoveTo(x, y, z, yRot, xRot)}. */
        record AbsMoveTo(double x, double y, double z, float yRot, float xRot) implements EntityOp {}

        /** Paper {@code Entity#moveTo(x, y, z, yRot, xRot)}: 이전 자리도 맞추고, 처음 한 번({@code preserveMotion})이 아니면 속도를 지운다. */
        record MoveTo(double x, double y, double z, float yRot, float xRot) implements EntityOp {}

        /** 바닐라 {@code Entity#setUUID(uuid)}. */
        record SetUuid(java.util.UUID uuid) implements EntityOp {}

        /** 바닐라 {@code Entity#setYHeadRot(yHeadRot)}(살아 있는 엔티티만 바뀐다). */
        record SetYHeadRot(float yHeadRot) implements EntityOp {}

        /** 바닐라 {@code HangingEntity#rotate(Rotation)}(걸이 엔티티만). rotation 은 {@code Rotation} 서수. */
        record HangingRotate(int rotation) implements EntityOp {}

        /** 바닐라 {@code ItemFrame#setRotation(int)}(액자만). */
        record SetItemFrameRotation(int rotation) implements EntityOp {}

        /**
         * 엔티티 난수의 씨앗(조작 목록의 맨 앞에만): 서버가 그 엔티티를 이 씨앗의 난수로 만든다. 바닐라 생성자의 난수 선택(좀비 주민 직업·UUID 등)이
         * 씨앗에 달려, 월드 밖에서 칸을 미리 본 엔티티({@link #detachedEntityData})와 넣은 엔티티가 같은 선택을 한다(바닐라는 둘이 같은 객체다).
         * 맨 앞이 아니면 IllegalArgumentException.
         */
        record EntityRandom(long seed) implements EntityOp {}

        /** 엔티티 난수 상태(월드 밖 엔티티의 난수를 호환 쪽이 돌린 뒤 기록 — 넣을 때 그 자리에서 같은 상태로 맞춘다). */
        record RandomState(long raw, boolean haveGaussian, double gaussian) implements EntityOp {}

        /**
         * 엔티티 번호(조작 목록의 맨 앞 묶음에만 — {@link EntityRandom} 과 같은 자리 규칙): 서버가 그 번호로 엔티티를 만든다. 바닐라는 생성자에서 번호를 받아
         * 월드에 넣은 뒤에도 같은 번호라, NMS 로 만든 엔티티는 만들 때 {@link ChunkInternals#reserveEntityId} 로 번호를 받아 두고 넣을 때 이 조작으로 같은 번호를 쓴다.
         * 맨 앞 묶음이 아니면 IllegalArgumentException.
         */
        record EntityId(int id) implements EntityOp {}

        /** 영속 데이터(BukkitValues) 전체를 이 값으로 바꾼다(비어 있으면 없앤다). 월드 밖 엔티티의 영속 데이터 편집을 기록한 것({@link DetachedEntityData#editPersistentData}). */
        record SetPersistentData(org.domi.furnace.api.nbt.NbtCompound values) implements EntityOp {}

        /**
         * 바닐라 {@code SynchedEntityData#set(accessor, value, force)}: 칸 하나에 쓰기(값이 다르거나 force 면 종류별 훅 — 크기·상자 등). 칸 번호·값 종류가 그 종류의
         * 배치와 다르면 IllegalArgumentException.
         */
        record SetData(int index, org.domi.furnace.api.packet.clientbound.ClientboundSetEntityDataPacket.Value value, boolean force) implements EntityOp, EntityEdit {}

        // ---- 몹 목표(몹 목표 설계 M3, furnace/designs/mob-goals-m3-detached-design-2026-11-24.md): 월드에 넣기 전 선택기 조작. ref 는 호환 계층의
        // 정체성 객체(같은 JVM — 서버는 열쇠로만 쓴다). 서버는 몹마다 ref → 서버 목표 표를 재생하며 만든다. 몹이 아니거나 모르는 ref 는 IllegalArgumentException.

        /**
         * 선택기의 index 번째 감싼 목표와 그 안의 목표를 ref 에 묶는다(보기 shim 을 처음 만들 때). 진짜 몹의 그 자리 목표가 기록한 바닐라 클래스·우선순위·깃발과
         * 다르면 묶지 않는다(그 ref 를 쓰는 뒤 조작은 IllegalArgumentException). flags 가 음수면 깃발은 견주지 않는다(플러그인 목표 — 그 코드를 부르지 않게).
         */
        record GoalPin(boolean targets, int index, Object wrappedRef, Object goalRef, String vanillaClass, int priority, int flags) implements EntityOp {}

        /**
         * 몹의 필드가 쥔 목표({@link MobGoals#heldGoal} — 스켈레톤의 활 목표처럼 선택기 밖에 있을 수 있다)를 ref 에 묶는다. 진짜 몹의 그 필드가 기록한 바닐라 클래스의
         * 목표가 아니면 묶지 않는다(그 ref 를 쓰는 뒤 조작은 IllegalArgumentException).
         */
        record GoalPinHeld(String key, Object goalRef, String vanillaClass) implements EntityOp {}

        /** 바닐라 목표 생성자({@link MobGoals#vanillaGoal}) — 만든 시점의 차례에 재생해 생성자 부작용 순서가 같다. 지원하지 않는 생성자는 UnsupportedOperationException. */
        record GoalCreate(Object ref, String vanillaClass, java.util.List<Object> args) implements EntityOp {}

        /** ref 목표의 원시형 필드 쓰기({@link MobGoals#setNamedField}). */
        record GoalSetField(Object goalRef, String key, Object value) implements EntityOp {}

        /** ref 목표의 깃발 바꾸기({@link MobGoals#setFlags}, GoalControl 순서 비트). */
        record GoalSetFlags(Object goalRef, int flags) implements EntityOp {}

        /** 플러그인 목표 어댑터({@link MobGoals#adopt}). */
        record GoalAdopt(Object ref, GoalCallbacks callbacks) implements EntityOp {}

        /** 바닐라 {@code addGoal(priority, goal)}. */
        record GoalAdd(boolean targets, int priority, Object goalRef) implements EntityOp {}

        /** 바닐라 {@code getAvailableGoals().add(wrapped)}. */
        record GoalAddWrapped(boolean targets, Object wrappedRef) implements EntityOp {}

        /** 바닐라 {@code removeGoal(goal)}(돌고 있으면 멈추고 뺀다). */
        record GoalRemove(boolean targets, Object goalRef) implements EntityOp {}

        /** 집합에서만 빼기 — 판정 함수는 호환 계층이 한 번 돌리고 빠진 감싼 목표만 적는다. */
        record GoalRemoveFromSet(boolean targets, java.util.List<Object> wrappedRefs) implements EntityOp {}

        /** 만든 뒤 설정({@link MobGoals#configureGoal}) — 샌드박스와 넣을 때 같은 차례로. */
        record GoalConfigure(Object goalRef, String call, java.util.List<Object> args) implements EntityOp {}

        /** 바닐라 {@code setControlFlag}(GoalControl 순서 번호). */
        record GoalControlFlag(boolean targets, int control, boolean enabled) implements EntityOp {}

        /**
         * 월드 밖에서 부른 이식 줄 하나({@code detached=write}): call 은 서버 엔티티를 받는 서버 쪽 몸통이다. 샌드박스에서 한 번 돌고 넣을 때 새 엔티티에 다시 돈다
         * (난수 상태가 같아 같은 값이 나온다).
         */
        record PortCall(String what, java.util.function.Function<Object, ?> call) implements EntityOp {
            public PortCall {
                java.util.Objects.requireNonNull(what, "what");
                java.util.Objects.requireNonNull(call, "call");
            }
        }

        /** 바닐라 {@code Mob#setNoAi}(넣기 전 몹의 AI 끄기 — 플러그인 하위 클래스 생성자가 흔히 부른다). */
        record GoalSetNoAi(boolean noAi) implements EntityOp {}

        /**
         * 넣을 엔티티의 재생을 마친 뒤, 스폰 이벤트 전에 주인 스레드에서 그 엔티티의 핸들로 부른다(넣기 전 객체가 이벤트 처리기 안에서 넣을 엔티티를 보게 —
         * 몹 목표 설계 M3 검토 3). 샌드박스 재생에서는 아무것도 안 한다.
         */
        record AddHook(java.util.function.Consumer<org.domi.furnace.api.entity.Entity> beforeEvents) implements EntityOp {}

        /**
         * 넣을 엔티티가 레벨 목록에 들어간 직후, 스폰 이벤트 전에 주인 스레드에서 그 엔티티의 핸들로 부른다 — 핸들로 서버 엔티티를 바로 찾을 수 있다
         * (넣기 전에 부른 이식 줄 설정자를 재생, T-212·T-237). 던지면 넣기를 되돌리고 그 예외가 넣은 쪽으로 간다. 샌드박스 재생에서는 아무것도 안 한다.
         */
        record AfterInsert(java.util.function.Consumer<org.domi.furnace.api.entity.Entity> hook) implements EntityOp {
            public AfterInsert { java.util.Objects.requireNonNull(hook, "hook"); }
        }

        /**
         * 플러그인 하위 클래스의 재정의 걸개(T-237): 넣을 때 재생을 마친 뒤, 스폰 이벤트 전에 주인 스레드에서 서버 엔티티에 단다(첫 틱부터 재정의가 돈다).
         * 샌드박스 재생에서는 아무것도 안 한다.
         */
        record Overrides(EntityOverrides overrides) implements EntityOp {
            public Overrides { java.util.Objects.requireNonNull(overrides, "overrides"); }
        }

        /**
         * 월드 밖 엔티티의 Bukkit 보기(설계 furnace/designs/detached-bukkit-entity-design-2026-11-27.md): 상태 손잡이({@code EntityState}·{@code LivingEntityState}·
         * {@code ArmorStandState})에 건 쓰기 호출 하나. 서버는 넣을 때(와 샌드박스에서) 새 서버 엔티티의 상태 손잡이에 {@link StateCall#path} 를 차례로 부른다 —
         * 첫 호출은 손잡이에, 다음 호출은 앞 호출의 결과에(속성 객체를 거친 쓰기). 앞 결과가 {@link java.util.Optional} 이고 다음 호출의 메서드가 Optional 의 것이
         * 아니면 그 안의 값에 부른다(비었으면 NoSuchElementException). 호출의 메서드는 {@code org.domi.furnace.api.entity} 의 인터페이스 메서드(또는 Optional)만 쓸 수 있다 —
         * 아니면 IllegalArgumentException(서버 구현 클래스의 메서드가 섞여 엉뚱한 곳을 부르지 않게).
         *
         * <p>{@link #potionDecisions}: 이 호출이 샌드박스에서 돌 때 {@link DetachedEntityData#potionHook} 가 정한 효과 이벤트의 결정(-1 취소, 0/1 덮기)을 차례로 담는다
         * (서버가 채운다). 다시 재생할 때(샌드박스를 처음부터 다시 열 때·넣을 때)는 이벤트를 다시 내지 않고 이 결정을 차례로 쓴다 — 이벤트는 부른 때 한 번만 난다.
         */
        record StateCall(java.util.List<Call> path, java.util.List<Integer> potionDecisions) implements EntityOp {
            public StateCall {
                path = java.util.List.copyOf(path);
                if (potionDecisions == null) potionDecisions = new java.util.ArrayList<>();
            }

            public StateCall(java.util.List<Call> path) { this(path, null); }
        }
    }

    /**
     * {@link EntityOp.StateCall} 의 호출 하나. 인자는 만들 때 복사·고정한다(목록·집합·지도·배열은 불변 복사 — 기록한 뒤 플러그인이 원본을 고쳐도 재생 값이 바뀌지 않는다).
     * 복사할 수 없는 가변 인자(알 수 없는 컬렉션 구현 등)는 IllegalArgumentException.
     */
    record Call(java.lang.reflect.Method method, java.util.List<Object> args) {
        public Call {
            java.util.Objects.requireNonNull(method, "method");
            Object[] copy = new Object[args.size()];
            for (int i = 0; i < copy.length; i++) copy[i] = freeze(args.get(i));
            args = java.util.Collections.unmodifiableList(java.util.Arrays.asList(copy));
        }

        private static Object freeze(Object o) {
            if (o == null || o instanceof String || o instanceof Number || o instanceof Boolean || o instanceof java.util.UUID || o instanceof Character || o instanceof Enum<?> || o instanceof Record) return o;
            if (o instanceof java.util.List<?> l) {
                Object[] c = new Object[l.size()];
                int i = 0;
                for (Object x : l) c[i++] = freeze(x);
                return java.util.Collections.unmodifiableList(java.util.Arrays.asList(c));
            }
            if (o instanceof java.util.Set<?> s) {
                java.util.Set<Object> c = new java.util.LinkedHashSet<>();
                for (Object x : s) c.add(freeze(x));
                return java.util.Collections.unmodifiableSet(c);
            }
            if (o instanceof java.util.Map<?, ?> m) {
                java.util.Map<Object, Object> c = new java.util.LinkedHashMap<>();
                for (var e : m.entrySet()) c.put(freeze(e.getKey()), freeze(e.getValue()));
                return java.util.Collections.unmodifiableMap(c);
            }
            if (o instanceof Object[] a) {
                Object[] c = a.clone();
                for (int i = 0; i < c.length; i++) c[i] = freeze(c[i]);
                return c;
            }
            if (o.getClass().isArray()) return cloneArray(o);
            if (o instanceof org.domi.furnace.api.text.Text || o instanceof org.domi.furnace.api.entity.Entity || o instanceof java.util.Optional<?>) return o;
            // API 값 객체(불변인 인터페이스 구현)는 그대로 — 그 밖의 알 수 없는 객체는 복사할 방법이 없다
            if (o.getClass().getName().startsWith("org.domi.furnace.api.")) return o;
            throw new IllegalArgumentException("cannot freeze a call argument of " + o.getClass().getName());
        }

        private static Object cloneArray(Object a) {
            int n = java.lang.reflect.Array.getLength(a);
            Object c = java.lang.reflect.Array.newInstance(a.getClass().getComponentType(), n);
            System.arraycopy(a, 0, c, 0, n);
            return c;
        }
    }

    /**
     * 호환 계층이 만든, 아직 월드에 없는 엔티티의 {@code api.entity.Entity} 구현의 표지. 서버가 엔티티 인자를 받는 입구에서 이것을 보면 서버 엔티티가 아니라는
     * 분명한 오류(UnsupportedOperationException)를 낸다 — ClassCastException 이나 영문 모를 "핸들이 아니다" 대신.
     */
    interface WorldlessEntity {}

    /**
     * 이식 줄({@code detached=read}·{@code detached=write})의 받는 쪽이 될 수 있는 월드 밖 엔티티: 서버가 넘긴 몸통을 그 엔티티의 샌드박스 서버 엔티티로 돌린다.
     */
    interface DetachedPortReceiver extends WorldlessEntity {
        /** 몸통을 돌린다. record 면 조작 목록에도 적어 넣을 때 새 서버 엔티티에 같은 차례로 다시 돌린다. 넣는 중이거나 이미 넣었으면 PortRefused. */
        <T> T portCall(String what, boolean record, java.util.function.Function<Object, T> call);
    }

    /**
     * 청크 shim 의 거울이다(호환 계층이 만들며, 플러그인이 볼 수 없는 내부 객체). 서버는 그 청크의 주인 region 스레드에서만 부르고, 이 객체의 모니터를 쓰지 않는다.
     */
    interface ChunkMirror {
        /** 맞추기. 거울의 바뀐 부분(칸 일지, 교체된 섹션, 필드 대입)을 서버 청크로 들여온다. 맞추는 동안 들어온 쓰기가 남았으면 true. */
        boolean sync();

        /** 틱 끝 공개 뒤에 부른다(view 는 방금 낸 스냅샷). 붙은 섹션의 개수 필드와 자기 쓰기 덧칠을 새 스냅샷에 맞춘다. */
        void published(ChunkView view);

        /** 청크가 내려가기 직전(맞춘 뒤, 아직 로드돼 있다)에 부른다. 섹션을 떼어 내 그 뒤 쓰기가 월드에 닿지 않게 한다(바닐라에서는 떨어진 LevelChunk 에 써질 뿐이다). */
        void unloaded();
    }

    /**
     * 공개 스냅샷이다. 주인 region 이 틱 끝에 낸 그 청크의 불변 사본이며, 기다리지 않고 아무 스레드에서 읽는다.
     * 값은 최대 한 틱 묵은 것일 수 있다(Paper 의 경쟁 읽기와 같은 성질).
     * 한 스냅샷 안의 값은 서로 맞는다(같은 순간). 섹션 번호 0 이 맨 아래이고, 칸 좌표는 월드 좌표(높이 안)다.
     */
    interface ChunkView {
        /** 스냅샷 버전 번호. 그 청크 로드 동안 1 부터 오르고, 바뀐 것이 없으면 같은 스냅샷이 이어진다. */
        long version();

        /** 이 스냅샷을 낸 로드의 표시({@link #loadedChunkToken} 과 같은 객체). */
        Object loadToken();

        /** 이 스냅샷을 낸 순간의 내용 버전 번호({@link #contentStampNow} 와 같은 수). */
        long contentStamp();

        int sectionCount();

        /** 칸의 상태 번호. */
        int stateId(int x, int y, int z);

        /** {@link #vanillaStateIdNow} 와 같은 판정이다(섹션 바닐라 nonEmpty == 0 이면 공기). */
        int vanillaStateId(int x, int y, int z);

        /** 섹션 칸 4096개(YZX, 새 배열). */
        int[] sectionStates(int sectionIndex);

        /** T-209: 섹션 블록 저장소({@link PackedStates}, 서버 배치 그대로). 펼친 배열만 가진 섹션이면 null — 그때는 {@link #sectionStates}. */
        default PackedStates sectionStatesPacked(int sectionIndex) { return null; }

        /** Furnace 의 정확한 비공기 칸 수({@link #sectionNonAirNow} 와 같은 뜻). */
        int sectionNonAir(int sectionIndex);

        /** 바닐라 개수 셋(새 배열, {@link #sectionCountsNow} 와 같은 뜻). */
        int[] sectionCounts(int sectionIndex);

        /** {@link #sectionRandomTickingPartsNow} 와 같은 비트. */
        int sectionRandomTickingParts(int sectionIndex);

        /** 바이옴 번호 64개(새 배열). */
        int[] sectionBiomes(int sectionIndex);

        /** {@link #sectionBiomes} 의 index 번째 하나(배열을 만들지 않는다). */
        default int biomeId(int sectionIndex, int index) { return sectionBiomes(sectionIndex)[index]; }

        /** {@link #firstAvailableNow} 와 같은 값(청크 안 x·z 0~15). 모르는 키면 IllegalArgumentException. */
        int firstAvailable(String heightmap, int localX, int localZ);

        /** {@link #blockEntityPositionsNow} 와 같은 값(새 배열). */
        long[] blockEntityPositions();

        /** 플레이어가 이 청크 가까이 머문 틱 수(이 스냅샷을 낸 순간). */
        default long inhabitedTime() { return 0L; }

        /** {@link #lightReadyNow} 와 같은 판정이다(이 스냅샷을 낸 순간). */
        boolean lightReady();

        /** {@link #lightNow} 와 같은 값이다(이 스냅샷을 낸 순간). 빛 자료가 없으면 -1. */
        int light(boolean sky, int x, int y, int z);

        /** {@link #lightLayerNow} 와 같은 값이다(새 배열, 이 스냅샷을 낸 순간). */
        byte[] lightLayer(boolean sky, int sectionY);
    }

    // ------------------------------------------------------------------ 지역 파일(NMS shim RegionFile·DedicatedServer, T-247)

    /**
     * 서버의 anvil 지역 파일(.mca) 구현으로 파일 하나를 연다. 플러그인이 자기 폴더에 두는 캐시(Orebfuscator)용이다. 외부 청크 파일(.mcc)은 path 와 같은
     * 폴더에 둔다. 월드 저장 파일을 열면 서버 저장과 같은 파일을 따로 쓰게 되므로 하지 않는다(바닐라·Paper 도 같다).
     */
    default RegionFileAccess openRegionFile(java.nio.file.Path path, boolean sync) throws java.io.IOException {
        throw new UnsupportedOperationException("openRegionFile");
    }

    /** {@link #openRegionFile} 이 연 파일. 스레드 안전하다(파일 하나에 잠금 하나). */
    interface RegionFileAccess extends java.io.Closeable {
        /** 청크 하나의 압축 푼 본문(절대 청크 좌표). 없거나 헤더·길이가 깨졌으면 null. */
        byte[] read(int chunkX, int chunkZ) throws java.io.IOException;

        /** 본문을 그 압축 종류(1 gzip, 2 deflate, 3 압축 없음, 4 lz4)로 써 넣는다. */
        void write(int chunkX, int chunkZ, byte[] data, int compression) throws java.io.IOException;

        /** 헤더에 그 청크 자리가 있는가(바닐라 RegionFile#hasChunk). */
        boolean hasChunk(int chunkX, int chunkZ);

        /** 지금까지 쓴 것을 디스크에 내린다. */
        void flush() throws java.io.IOException;
    }

    /** server.properties 의 region-file-compression 이 고른 압축 종류(1 gzip, 2 deflate, 3 없음, 4 lz4). */
    default int regionFileCompression() { return 2; }

    /** lz4-java 블록 스트림 형식(지역 파일 압축 종류 4)으로 압축하거나 푼다. 깨진 자료면 IOException. */
    default byte[] lz4Stream(byte[] data, boolean compress) throws java.io.IOException { throw new UnsupportedOperationException(); }

    /** server.properties 의 sync-chunk-writes(바닐라 DedicatedServer#forceSynchronousWrites). */
    default boolean syncChunkWrites() { return false; }

    /** 그 차원에 천장이 있는가(바닐라 DimensionType.hasCeiling, 네더 참). 고정 값 — 아무 스레드. */
    boolean hasCeiling(World world);

    /**
     * 차원 타입의 나머지 값(바닐라 DimensionType): 고정 시각(없으면 -1), 영원히 타는 블록 태그(# 없이), 하늘 효과 키, 그리고 몬스터 설정
     * (piglinSafe·hasRaids·monster_spawn_light_level 범위 — 같으면 고정값·monster_spawn_block_light_limit).
     */
    record DimensionTypeExtras(long fixedTime, String infiniburn, String effects, boolean piglinSafe, boolean hasRaids,
                               int monsterSpawnLightMin, int monsterSpawnLightMax, int monsterSpawnBlockLightLimit) {}

    /**
     * 서버가 그 월드의 저장 데이터(data/*.dat — 습격·명령 저장소·강제 청크)를 쓸 때(자동 저장·/save-all·월드 저장·내리기·종료) 함께 부를 일을 건다
     * (바닐라 ServerLevel.save 의 DimensionDataStorage.save 자리 — 플러그인 저장 데이터). 서버 저장과 같은 차례에서 부른 스레드로 돌고,
     * 던진 오류는 로그만 남는다. 걸면 풀지 않는다(월드가 내려가면 같이 버려진다).
     */
    default void onSavedDataSave(World world, Runnable save) { throw new UnsupportedOperationException("onSavedDataSave"); }

    /** 그 월드 차원 타입의 {@link DimensionTypeExtras}. 고정 값 — 아무 스레드. */
    default DimensionTypeExtras dimensionTypeExtras(World world) { throw new UnsupportedOperationException("dimensionTypeExtras"); }

    /** 그 월드 경계의 {중심 x, 중심 z, 크기}(바닐라 WorldBorder.getCenterX·getCenterZ·getSize, 지금 값). 아무 스레드. */
    double[] borderCenterAndSize(World world);

    /**
     * 그 월드 경계의 지금 값 한 묶음(스냅샷): {0 중심 x, 1 중심 z, 2 크기, 3 minX, 4 minZ, 5 maxX, 6 maxZ, 7 보간 목표, 8 보간 속도,
     * 9 블록당 피해, 10 안전 거리, 11 경고 블록, 12 경고 시간, 13 상태 번호(0 GROWING, 1 SHRINKING, 2 STATIONARY), 14 절대 최대 크기, 15 남은 보간 시간(ms)}.
     * 바닐라 WorldBorder 값. 아무 스레드(서버 경계는 동기화돼 있다).
     */
    double[] borderSnapshot(World world);

    /**
     * 월드에 묶이지 않은 새 경계(바닐라 {@code new WorldBorder()} — Bukkit createWorldBorder 의 가상 경계)를 만들어 열쇠 객체로 준다.
     * 이 열쇠를 {@link #borderSnapshot(Object)} 와 이식 다리 짝 열쇠로 쓴다. 틱·이벤트가 없다(시간은 부를 때 잰다). 서버가 주지 않으면 UnsupportedOperationException.
     */
    default Object newStandaloneBorder() { throw new UnsupportedOperationException("newStandaloneBorder"); }

    /**
     * Paper Player#setWorldBorder: 이 플레이어 화면에만 보이는 가상 보더를 건다(서버 판정은 월드 보더 그대로).
     * {@code standaloneBorder} 는 {@link #newStandaloneBorder()} 열쇠, null 이면 가상 보더를 풀고 지금 월드 보더를 다시 보낸다. 가상 보더가 바뀌면 이 플레이어에게만 알린다.
     */
    default void setPlayerBorder(org.domi.furnace.api.entity.Player player, Object standaloneBorder) { throw new UnsupportedOperationException("setPlayerBorder"); }

    /** 경계가 바뀐 것을 듣는 이(바닐라 BorderChangeListener 의 일곱 메서드를 한 번에). 뜻 없는 칸은 0. 바꾼 스레드에서 불린다. */
    @FunctionalInterface
    interface BorderListener {
        /** SIZE(a 새 크기) · LERP(a 시작 크기, b 끝 크기, time 걸리는 ms) · CENTER(a x, b z) · WARNING_TIME(time 초) · WARNING_BLOCKS(time 블록 수) · DAMAGE(a) · SAFE_ZONE(a). */
        int SIZE = 0, LERP = 1, CENTER = 2, WARNING_TIME = 3, WARNING_BLOCKS = 4, DAMAGE = 5, SAFE_ZONE = 6;

        void changed(int kind, double a, double b, long time);
    }

    /** 경계({@link World} 면 그 월드의 경계, 아니면 {@link #newStandaloneBorder()} 열쇠)에 듣는 이를 단다. 서버가 단 것 뒤에 선 순서로 불린다. 아무 스레드. */
    default void addBorderListener(Object worldOrStandalone, BorderListener listener) { throw new UnsupportedOperationException("addBorderListener"); }

    /** {@link #newStandaloneBorder()} 열쇠의 {@link #borderSnapshot(World)} 와 같은 묶음. */
    default double[] borderSnapshot(Object standaloneBorder) { throw new UnsupportedOperationException("borderSnapshot(Object)"); }

    /** 지도 데이터의 겉모양(바닐라 MapItemSavedData 의 centerX·centerZ·dimension·scale·trackingPosition·unlimitedTracking·locked). */
    record MapInfo(int centerX, int centerZ, String dimension, byte scale, boolean trackingPosition, boolean unlimitedTracking, boolean locked) {}

    /** 지도 표식 하나(바닐라 MapDecoration·Bukkit MapCursor): 종류 이름(minecraft:player), 칸 위치(-128..127, 절반 칸), 방향(0..15), 설명(없으면 null). */
    record MapCursorInfo(String type, byte x, byte y, byte direction, org.domi.furnace.api.text.Text caption) {}

    /** 그려진 지도: 색 128*128 바이트와 보낼 표식. */
    record MapRender(byte[] colors, List<MapCursorInfo> cursors) {}

    /** 지도 그리기 도구(Bukkit MapRenderer 모음) — 지도 데이터를 보낼 때마다 보는 사람에 대해 불린다. 보내는 스레드(보는 사람의 주인 스레드)에서 불린다. */
    interface MapRenderer {
        MapRender render(org.domi.furnace.api.entity.Player viewer);
    }

    /** 그 번호의 지도(서버 전체 — 바닐라 Level#getMapData 는 오버월드 저장소에서 읽는다). 없으면 null. 아무 스레드. */
    MapInfo mapInfo(int mapId);

    /**
     * 전리품 표 굴리기 매개변수(바닐라 {@code LootParams} 의 값 — 이름은 바닐라 {@code LootContextParams} 키). 없는 값은 null.
     * {@code origin} 은 {x, y, z}. {@code blockState} 는 블록 상태 번호. 엔티티는 {@link #lootRoll} 을 부르는 스레드가 주인이어야 한다.
     * 피해 원인은 종류 id·원인·직접 가해자, 블록 엔티티는 저장 꼴과 상태 번호, 동적 드롭은 id → 소비자.
     */
    record LootRollParams(double[] origin, org.domi.furnace.api.item.ItemStack tool, org.domi.furnace.api.entity.Entity thisEntity,
                          org.domi.furnace.api.entity.Entity lastDamagePlayer, org.domi.furnace.api.entity.Entity attackingEntity,
                          org.domi.furnace.api.entity.Entity directAttackingEntity, Integer blockState, Float explosionRadius,
                          Integer enchantmentLevel, Boolean enchantmentActive, float luck,
                          String damageType, org.domi.furnace.api.entity.Entity damageEntity, org.domi.furnace.api.entity.Entity damageDirectEntity,
                          Integer blockEntityStateId, org.domi.furnace.api.nbt.NbtCompound blockEntity,
                          java.util.Map<String, java.util.function.Consumer<java.util.function.Consumer<org.domi.furnace.api.item.ItemStack>>> dynamicDrops) {}

    /**
     * 바닐라 {@code LootTable#getRandomItems(LootParams, long)}: 그 월드의 데이터 팩 전리품 표 {@code tableId}(minecraft:chests/… )를 굴려 나온
     * 아이템(최대 스택 크기로 나눈 것)을 돌려준다. 표가 없으면 빈 목록. {@code seed} 가 0 이면 표의 random_sequence 또는 월드 난수(바닐라와 같다).
     * 위치·바이옴을 읽는 조건은 그 칸 청크를 이 스레드가 가진 경우에만 답한다(아니면 거짓). 엔티티 매개변수가 이 스레드 소유가 아니면
     * {@link org.domi.furnace.api.concurrent.ThreadOwnershipException}.
     */
    default java.util.List<org.domi.furnace.api.item.ItemStack> lootRoll(World world, String tableId, LootRollParams params, long seed) {
        throw new UnsupportedOperationException("lootRoll");
    }

    /** 데이터 팩 전리품 표 {@code tableId} 의 매개변수 집합 이름(minecraft:chest …). 표가 없거나 데이터 팩이 없으면 minecraft:empty. */
    default String lootParamSet(String tableId) { throw new UnsupportedOperationException("lootParamSet"); }

    /** 데이터 팩에 이 키의 전리품 표가 있는가(호환 계층 Server#getLootTable 이 없는 키는 null 로 돌려주려고 묻는다). */
    default boolean lootTableExists(String tableId) { throw new UnsupportedOperationException("lootTableExists"); }

    /**
     * Paper UnsafeValues#modifyItemStack: arguments 를 명령 아이템 문법("아이템[컴포넌트=값,!컴포넌트]")으로 읽어 그 컴포넌트만 stack 에 덧붙인
     * 새 스택(바닐라 ItemStack.applyComponents — 아이템 종류는 바꾸지 않는다). 읽을 수 없으면 IllegalArgumentException(명령 오류 문구). 아무 스레드.
     */
    default org.domi.furnace.api.item.ItemStack applyItemArguments(org.domi.furnace.api.item.ItemStack stack, String arguments) {
        throw new UnsupportedOperationException("applyItemArguments");
    }

    /**
     * Paper PotionBrewing#addPotionMix: 플러그인 양조 레시피를 더한다(나중에 더한 것이 먼저 맞춰진다). 같은 키가 이미 있으면 IllegalArgumentException.
     * 조건은 서버 스레드 어디서든 불릴 수 있다. 아무 스레드.
     */
    default void addPotionMix(String key, org.domi.furnace.api.item.ItemStack result, java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> input,
                              java.util.function.Predicate<org.domi.furnace.api.item.ItemStack> ingredient) { throw new UnsupportedOperationException("addPotionMix"); }

    /** 바닐라 {@code ItemStack.save}: {id, count, components} 저장 NBT(빈 스택은 빈 태그). 아무 스레드. */
    default org.domi.furnace.api.nbt.NbtCompound itemToNbt(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("itemToNbt"); }

    /** 바닐라 {@code ItemStack.parse}: {@link #itemToNbt} 의 반대. 읽을 수 없는 태그(모르는 아이템·count 없음)면 null. 아무 스레드. */
    default org.domi.furnace.api.item.ItemStack itemFromNbt(org.domi.furnace.api.nbt.NbtCompound tag) { throw new UnsupportedOperationException("itemFromNbt"); }

    /**
     * 바닐라 {@code ItemStack.CODEC} + JsonOps(Paper serializeItemAsJson): {id, count, components?} 를 Map·List·String·Boolean·수 나무로.
     * CustomData 류는 Paper 처럼 SNBT 문자열. 빈 스택이면 IllegalArgumentException. DataVersion 은 붙이지 않는다. 아무 스레드.
     */
    default java.util.Map<String, Object> itemToJson(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("itemToJson"); }

    /** {@link #itemToJson} 의 반대. dataVersion 이 옛것이면 데이터 픽서를 거친다. 읽을 수 없으면 IllegalArgumentException(코덱 오류 문구). 아무 스레드. */
    default org.domi.furnace.api.item.ItemStack itemFromJson(java.util.Map<String, Object> json, int dataVersion) { throw new UnsupportedOperationException("itemFromJson"); }

    /** Paper PotionBrewing#removePotionMix: 지웠으면 true. */
    default boolean removePotionMix(String key) { throw new UnsupportedOperationException("removePotionMix"); }

    /** Paper PaperPotionBrewer#resetPotionMixes: 플러그인 양조 레시피를 모두 지운다. */
    default void resetPotionMixes() { throw new UnsupportedOperationException("resetPotionMixes"); }

    /** 지금 데이터 팩의 발전 과제·태그·레시피를 접속자 전원에게 다시 보낸다(Paper Server#updateResources, 바닐라 PlayerList.reloadResources). 전역 스레드로 넘겨 돌린다. */
    default void updateResources() { throw new UnsupportedOperationException("updateResources"); }

    /** 데이터 팩을 다시 읽는다(바닐라 /reload 와 같다 — Paper Server#reloadData). 읽기는 뒤에서 끝난다. */
    default void reloadData() { throw new UnsupportedOperationException("reloadData"); }

    /** 바닐라 {@code LootTable#getRandomItemsRaw}: {@link #lootRoll} 과 같되 스택을 나누지 않고 빈 스택도 그대로 돌려준다. 스레드 규칙은 같다. */
    default java.util.List<org.domi.furnace.api.item.ItemStack> lootRollRaw(World world, String tableId, LootRollParams params, long seed) {
        throw new UnsupportedOperationException("lootRollRaw");
    }

    /**
     * 바닐라 {@code LootTable#fill(Container, LootParams, long)}: 칸 내용({@code contents}, 빈 칸은 빈 스택)에 표 결과를 바닐라 난수 순서
     * (전리품 → 빈 칸 섞기 → 나누기 → 아이템 섞기)대로 채운 새 내용을 같은 길이로 돌려준다. 가득 차면 바닐라처럼 경고하고 멈춘다. 표를 굴린 뒤 LootGenerateEvent 를 부르고(취소면 내용 그대로 돌려줌) 바뀐 전리품이 칸에 나뉜다. {@code plugin} 은 플러그인이 직접 채우라고 한 것(Paper fillInventory 의 plugin), {@code holderToken} 은 이벤트에 실을 컨테이너 손잡이(호환 계층만 쓴다). 스레드 규칙은 {@link #lootRoll} 과 같다.
     */
    default java.util.List<org.domi.furnace.api.item.ItemStack> lootFill(World world, String tableId, LootRollParams params, long seed,
                                                                         java.util.List<org.domi.furnace.api.item.ItemStack> contents,
                                                                         boolean plugin, Object holderToken) {
        throw new UnsupportedOperationException("lootFill");
    }

    /**
     * 그 번호 지도의 색 배열 **그 자체**(128*128 바이트, 바닐라 MapItemSavedData.colors 와 같은 공개 배열 — 쓰면 서버 지도가 바뀐다). 없으면 null.
     * 직접 고친 칸은 {@link #mapMarkColorsDirty}로 알린다. 아무 스레드(배열 칸 쓰기는 따로 동기화되지 않는다 — 바닐라와 같다).
     */
    default byte[] mapColors(int mapId) { return null; }

    /** 색 배열을 직접 고친 칸 (x, y)(0~127)을 알린다 — 저장 대상으로 올리고 그 지도를 든 플레이어에게 조각을 보낸다. 없는 지도면 무시. 아무 스레드. */
    default void mapMarkColorsDirty(int mapId, int x, int y) {}

    /** 바닐라 SavedData#setDirty: 그 지도를 저장 대상으로만 올린다(들고 있는 플레이어에게 다시 보내지 않는다). 없는 지도면 무시. 아무 스레드. */
    default void mapMarkDirty(int mapId) {}

    /**
     * 바닐라 Level#setMapData: 그 번호에 지도를 둔다(있던 것은 바뀐다). 색 배열은 복사하지 않고 그 배열을 서버 지도의 배열로 쓴다 — 길이 16384.
     * 서버 전체에 하나뿐인 저장소(바닐라는 오버월드 저장소)다. 아무 스레드.
     */
    default void mapPut(int mapId, MapInfo info, byte[] colors) { throw new UnsupportedOperationException("mapPut"); }

    /** Bukkit MapView 의 setScale·setCenterX·setCenterZ·setWorld·setLocked·setTrackingPosition·setUnlimitedTracking: 그 번호 지도의 겉모양을 고친다(저장 표시는 하지 않는다 — Paper 와 같다). 없는 번호면 무시. */
    default void mapUpdate(int mapId, MapInfo info) { throw new UnsupportedOperationException("mapUpdate"); }

    /** 그 번호 지도의 표식(이름 → 표식, 바닐라 MapItemSavedData.decorations 순서). 없으면 빈 맵. */
    default java.util.Map<String, MapCursorInfo> mapDecorations(int mapId) { return java.util.Map.of(); }

    /** 지도 깃발 표식 하나(바닐라 MapBanner): 위치, 색 이름(DyeColor 이름 white…), 이름(없으면 null). */
    record MapBannerInfo(int x, int y, int z, String color, org.domi.furnace.api.text.Text name) {}

    /**
     * 지도 표식 쓰기 한 가지(바닐라 MapItemSavedData 의 표식·깃발·액자·들고 있는 사람 쓰기). 서버 지도에 바로 닿는다. {@link #mapEdit} 가 받는다.
     * 이름(key)은 바닐라 decorations 맵의 열쇠(플레이어 이름, frame-&lt;번호&gt;, banner-x,y,z …)다.
     */
    sealed interface MapEdit {
        /** 공개 맵 decorations.put(key, d) 그대로 — 개수 세기·저장 표시·보내기 표시를 하지 않는다(바닐라 직접 쓰기와 같다). 돌려줌: 있던 표식 또는 null. */
        record PutRaw(String key, MapCursorInfo decoration) implements MapEdit {}

        /** 공개 맵 decorations.remove(key) 그대로. 돌려줌: 있던 표식 또는 null. */
        record RemoveRaw(String key) implements MapEdit {}

        /** 공개 맵 decorations.clear() 그대로. */
        record ClearRaw() implements MapEdit {}

        /**
         * 바닐라 addDecoration(type, level, key, x, z, rotation, name): 월드 좌표를 지도 칸으로 바꿔 넣는다(지도 밖 처리·개수 세기·보내기 표시 포함).
         * type 은 표식 종류 이름(minecraft:player), dayTime 은 레벨이 주어졌을 때 그 레벨 시각(네더 지도 회전, 레벨 없으면 null).
         */
        record Add(String type, Long dayTime, String key, double x, double z, double rotation, org.domi.furnace.api.text.Text name) implements MapEdit {}

        /** 바닐라 removeDecoration(key): 지우고 개수를 줄이고 보내기 표시. */
        record Remove(String key) implements MapEdit {}

        /** 바닐라 setDecorationsDirty(): 저장 표시 + 들고 있는 사람 모두에게 표식을 다시 보내게 한다. */
        record DecorationsDirty() implements MapEdit {}

        /** 바닐라 toggleBanner(level, pos): 그 칸의 깃발 블록 엔티티를 월드에서 읽어 표식을 넣거나 뺀다. 그 칸 청크의 주인 스레드. 돌려줌 Boolean. */
        record ToggleBanner(World world, int x, int y, int z) implements MapEdit {}

        /** 바닐라 checkBanners(level, x, z): 그 열의 깃발 표식 중 월드에서 사라진(달라진) 것을 지운다. 그 칸 청크의 주인 스레드. */
        record CheckBanners(World world, int x, int z) implements MapEdit {}

        /** 바닐라 removedFromFrame(pos, entityId): 액자 표식과 액자 기록을 지운다. */
        record RemovedFromFrame(int x, int y, int z, int entityId) implements MapEdit {}

        /**
         * 바닐라 tickCarriedBy(player, stack): 들고 있는 사람 등록·위치 표식 갱신·스택의 map_decorations 표식 더하기. frame 은 그 스택이 걸린 액자
         * {x, y, z, 방향*90, 엔티티 번호}(걸려 있지 않으면 null). 그 플레이어의 주인 스레드.
         */
        record TickCarriedBy(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.item.ItemStack stack, int[] frame) implements MapEdit {}

        /** 서버에 없던 지도(바닐라 locked() 사본, load() 로 읽은 것)를 {@link #mapPut} 으로 둔 뒤 함께 옮길 표식·깃발·액자·개수. */
        record Adopt(java.util.Map<String, MapCursorInfo> decorations, List<MapBannerInfo> banners, List<MapFrameInfo> frames, int trackedCount) implements MapEdit {}

        /** 바닐라 trackedDecorationCount 를 이 값으로(addClientSideDecorations 가 표식을 통째로 바꾼 뒤 새로 센 수). */
        record TrackedCount(int count) implements MapEdit {}
    }

    /** 지도에 적힌 액자 하나(바닐라 MapFrame): 위치, 방향*90, 엔티티 번호. */
    record MapFrameInfo(int x, int y, int z, int rotation, int entityId) {}

    /** 저장 파일 한 장에 든 것 전부(바닐라 MapItemSavedData 의 save·load 가 다루는 값과 load 가 거기서 만드는 표식). */
    record MapContents(MapInfo info, byte[] colors, java.util.Map<String, MapCursorInfo> decorations, List<MapBannerInfo> banners, List<MapFrameInfo> frames, int trackedCount) {}

    /**
     * 플레이어에게 보낼 바뀐 조각(바닐라 HoldingPlayer.nextUpdatePacket 이 만드는 패킷의 값). decorations 는 표식을 보낼 때가 아니면 null, patch 는 {시작 x, 시작 y, 너비, 높이}이고
     * 바뀐 색이 없으면 null(그때 colors 도 null).
     */
    record MapUpdate(byte scale, boolean locked, List<MapCursorInfo> decorations, int[] patch, byte[] colors) {}

    /** 그 번호 지도의 모든 값의 사본. 없는 지도면 null. 아무 스레드. */
    default MapContents mapContents(int mapId) { throw new UnsupportedOperationException("mapContents"); }

    /** 바닐라 MapItemSavedData.load: 저장 꼴(data 안쪽 묶음)을 읽은 값. dimension 은 문자열이어야 한다. 서버에 두지 않는다. 아무 스레드. */
    default MapContents mapRead(org.domi.furnace.api.nbt.NbtCompound tag) { throw new UnsupportedOperationException("mapRead"); }

    /** 바닐라 MapItemSavedData.save: {@link #mapRead} 의 반대. 아무 스레드. */
    default org.domi.furnace.api.nbt.NbtCompound mapWrite(MapContents contents) { throw new UnsupportedOperationException("mapWrite"); }

    /**
     * 바닐라 getUpdatePacket(mapId, player): 그 플레이어에게 아직 안 보낸 것을 꺼낸다(꺼내면 서버도 보낸 것으로 친다). 든 사람이 아니거나 보낼 것이 없으면 null. 그 플레이어의 주인 스레드.
     */
    default MapUpdate mapTakeUpdate(int mapId, org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("mapTakeUpdate"); }

    /** 그 번호 지도에 표식 쓰기를 한다(돌려주는 값은 각 쓰기 설명). 없는 지도면 null. */
    default Object mapEdit(int mapId, MapEdit edit) { throw new UnsupportedOperationException("mapEdit"); }

    /** 그 번호 지도의 세는 표식 수(바닐라 trackedDecorationCount). 없는 지도면 0. 아무 스레드. */
    default int mapTrackedCount(int mapId) { throw new UnsupportedOperationException("mapTrackedCount"); }

    /** 그 번호 지도를 들고 있는(서버가 갱신을 보내는) 플레이어들 — 바닐라 carriedBy 순서의 사본. 없는 지도면 빈 목록. 아무 스레드. */
    default List<org.domi.furnace.api.entity.Player> mapCarriers(int mapId) { throw new UnsupportedOperationException("mapCarriers"); }

    /** 바닐라 getHoldingPlayer: 그 플레이어를 든 사람으로 올린다(이미 있으면 그대로). 없는 지도면 아무 일도 없다. 그 플레이어의 주인 스레드. */
    default void mapHold(int mapId, org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("mapHold"); }

    /** 바닐라 {@code HoldingPlayer#markColorsDirty}·{@code markDecorationsDirty}: 그 사람에게만 그 칸의 색을(x 가 음수면 표식을) 다시 보낸다. 든 사람이 아니면 할 일이 없다. */
    default void mapMarkHolder(int mapId, org.domi.furnace.api.entity.Player player, int x, int y) { throw new UnsupportedOperationException("mapMarkHolder"); }

    /** 그 사람에게 아직 안 보낸 색 사각형(바닐라 {@code HoldingPlayer} 의 더러운 칸): 시작 x·y, 너비, 높이. 든 사람이 아니면 지도 전체. */
    default int[] mapHolderRect(int mapId, org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("mapHolderRect"); }

    /** 그 번호 지도의 깃발 표식(바닐라 getBanners — bannerMarkers 값). 없는 지도면 빈 목록. 아무 스레드. */
    default List<MapBannerInfo> mapBanners(int mapId) { throw new UnsupportedOperationException("mapBanners"); }

    /** 그 번호 지도를 보내는 그림을 플러그인 그리기 도구로 바꾼다. null 이면 바닐라 그림으로 되돌린다. */
    default void mapSetRenderer(int mapId, MapRenderer renderer) { throw new UnsupportedOperationException("mapSetRenderer"); }

    /** Bukkit Server#createMap / 바닐라 MapItem.createNewSavedData: 새 지도 데이터를 만들고 번호를 준다. 중심은 (x, z) 를 배율 격자에 맞춘다. */
    default int mapCreate(String dimension, int x, int z, byte scale, boolean trackingPosition, boolean unlimitedTracking) { throw new UnsupportedOperationException("mapCreate"); }

    /** Bukkit Player#sendMap: 그 플레이어에게 지도 데이터 한 장을 통째(0,0,128,128)로 보낸다. 연결이 없으면 아무것도 하지 않는다. */
    default void mapSend(org.domi.furnace.api.entity.Player player, int mapId, byte scale, boolean locked, MapRender render) { throw new UnsupportedOperationException("mapSend"); }

    /** 바닐라 Level#getFreeMapId: 새 지도 번호를 하나 올려 준다(첫 번호 0). 아무 스레드. */
    default int mapFreeId() { throw new UnsupportedOperationException("mapFreeId"); }

    /** 바이옴 기후·색(바닐라 Biome.ClimateSettings·BiomeSpecialEffects 의 값). 색 고정값이 없으면 -1. */
    record BiomeInfo(boolean hasPrecipitation, float temperature, boolean frozen, float downfall, int fogColor, int waterColor, int waterFogColor,
                     int skyColor, int foliageColor, int grassColor, String grassColorModifier) {}

    /** 그 바이옴 키의 기후·색(플러그인 바이옴이 먼저, 없으면 바닐라 데이터). 모르는 키는 null. 아무 스레드. */
    BiomeInfo biomeInfo(String biomeKey);

    /** 바닐라 Biome.BIOME_INFO_NOISE.getValue(x, z, false)(풀 색 swamp 보정이 쓴다). 아무 스레드. */
    double biomeInfoNoise(double x, double z);

    // ------------------------------------------------------------------ 디스크에 저장된 청크 NBT(NMS shim 5e — voxy)

    /** {@link #storedNbt} 의 저장소 종류(바닐라 RegionFileType 차례): 청크(region/)·관심 지점(poi/)·엔티티(entities/). */
    int STORED_CHUNK = 0, STORED_POI = 1, STORED_ENTITIES = 2;

    /**
     * 바닐라 ChunkStorage#read: 디스크에 저장된 그 청크의 NBT 그대로(옛 판 올림 없이). 그 파일의 IO 차례에서 읽어 앞서 넣은 저장 뒤에 선다. 없으면 null 로
     * 끝나고 읽기 실패는 예외로 끝난다. 아무 스레드(기다리지 않는다).
     */
    default java.util.concurrent.CompletableFuture<org.domi.furnace.api.nbt.NbtCompound> storedNbt(World world, int kind, int chunkX, int chunkZ) {
        throw new UnsupportedOperationException("storedNbt");
    }

    /** {@link #storedNbt} 와 같은 차례로 읽는, 풀지 않은 NBT 바이트(없으면 null). */
    default java.util.concurrent.CompletableFuture<byte[]> storedBytes(World world, int kind, int chunkX, int chunkZ) {
        throw new UnsupportedOperationException("storedBytes");
    }

    /**
     * 바닐라 RegionFileStorage#write: 저장된 그 청크의 NBT 바이트를 통째로 바꾼다(null 이면 지운다). 그 파일의 IO 차례에서 앞선 저장 뒤에 쓴다. 올라와 있는 청크는
     * 그대로이고 다음 저장이 다시 덮는다. 쓰기 실패는 예외로 끝난다. nbt 는 부른 뒤 고치지 않는다. 아무 스레드(기다리지 않는다).
     */
    default java.util.concurrent.CompletableFuture<Void> writeStoredBytes(World world, int kind, int chunkX, int chunkZ, byte[] nbt) {
        throw new UnsupportedOperationException("writeStoredBytes");
    }

    /** 그 저장소의 디스크에 지금 이 청크가 있는가(IO 차례에 선 저장은 세지 않는다). 아무 스레드. */
    default boolean hasStored(World world, int kind, int chunkX, int chunkZ) throws java.io.IOException { throw new UnsupportedOperationException("hasStored"); }

    /** 그 저장소에서 이 청크가 드는 지역 파일의 자리(파일이 아직 없어도). 디스크에 저장하지 않거나 내린 월드면 null. 아무 스레드. */
    default java.nio.file.Path storedRegionFile(World world, int kind, int chunkX, int chunkZ) { return null; }

    /** 지금까지 그 월드의 IO 차례에 넣은 읽기·저장이 모두 끝나면 끝난다. 아무 스레드. */
    default java.util.concurrent.CompletableFuture<Void> storedBarrier(World world) { throw new UnsupportedOperationException("storedBarrier"); }

    /** 바닐라 RegionFileStorage#flush: 지금까지 넣은 저장이 끝난 뒤 그 저장소의 파일을 디스크에 내린다. 아무 스레드(기다리지 않는다). */
    default java.util.concurrent.CompletableFuture<Void> flushStored(World world, int kind) { throw new UnsupportedOperationException("flushStored"); }

    /**
     * 저장된 청크 읽기({@link #storedChunk})의 결과. loaded 면 그 청크가 월드에 올라와 있다(view 는 null — 올라온 청크를 읽을 것). 아니면 view 는 디스크에 저장된
     * 다 만든 청크의 내용이고, 저장된 적이 없거나 다 만들지 않은 청크면 null.
     */
    record StoredChunk(boolean loaded, ChunkView view) {}

    /**
     * 바닐라 청크 불러오기의 첫 단계({@code ChunkStatus.EMPTY})만: 디스크에 저장된 청크의 내용을 월드에 올리지 않고 읽는다 — region·티켓·불러오기 이벤트·엔티티·생성이 없다.
     * 앞서 넣은 저장 뒤에 줄 선다. 읽기·디코드 실패와 받지 않는 판은 예외로 끝난다(백업·다시 생성은 하지 않는다). 아무 스레드(기다리지 않는다), 끝나는 스레드는 정해져 있지 않다.
     */
    default java.util.concurrent.CompletableFuture<StoredChunk> storedChunk(World world, int chunkX, int chunkZ) {
        throw new UnsupportedOperationException("storedChunk");
    }

    // ------------------------------------------------------------------ 엔티티 모습 읽기(NMS shim 5번 묶음)

    /**
     * 엔티티의 지금 모습: 공유 플래그(바닐라 DATA_SHARED_FLAGS 비트 — 웅크림 1·질주 3·수영 4·투명 5·발광 6·겉날개 7), 자세 번호, 바닐라 getKnownMovement,
     * 날고 있는가(플레이어 능력), 관전 모드인가, 권한 단계(플레이어는 바닐라 getProfilePermissions — op 단계, 아니면 0. 엔티티는 0), 탈것·승객의 UUID(타는 순서),
     * 지금 몸 크기(바닐라 getBbWidth·getBbHeight·getEyeHeight — 자세·아기·크기 칸에 따른 refreshDimensions 결과),
     * 생물 깃발(바닐라 DATA_LIVING_ENTITY_FLAGS — 사용 중 1·다른 손 2·회전 공격 4, 생물이 아니면 0).
     * <p>플레이어는 아무 스레드에서 최근 값을 읽는다(Paper 처럼 경쟁 읽기 — PlayerHandle 의 다른 읽기와 같다). 다른 엔티티는 그 엔티티의 주인 스레드에서만
     * (아니면 ThreadOwnershipException), 사라졌으면 IllegalStateException.
     */
    default EntityLook entityLook(org.domi.furnace.api.entity.Entity entity) { throw new UnsupportedOperationException("entityLook"); }

    /** {@link #entityLook} 의 값. */
    record EntityLook(byte sharedFlags, int pose, double knownX, double knownY, double knownZ, boolean flying, boolean spectator,
                      int permissionLevel, java.util.UUID vehicle, java.util.List<java.util.UUID> passengers,
                      float bbWidth, float bbHeight, float eyeHeight, byte livingFlags) {}
    // ------------------------------------------------------------------ 발전 과제 트리거(NMS CriteriaTriggers, 2026-12-18)

    /**
     * {@link #advancementTrigger} 의 사건 값(바닐라 {@code *Trigger.trigger(player, …)} 인자를 API 값으로). 트리거마다 쓰는 칸만 채우고 나머지는 null·0.
     * <ul>
     * <li>{@code entity}·{@code entity2}·{@code entity3}: 상대 엔티티 차례대로(죽은 것·길들인 것 / 부모·짝·새끼 / 좀비·주민 / 낚시 문맥 엔티티 / 번개 …)</li>
     * <li>{@code entities}: 엔티티 목록(번개 맞은 것·쇠뇌로 죽인 것·번개 근처), {@code item}: 아이템, {@code items}: 아이템 목록(낚은 것·재료)</li>
     * <li>{@code blockState}: 블록 상태 번호, {@code blockPos}: 칸 {x, y, z}, {@code position}: 위치 {x, y, z}(시작 위치 등)</li>
     * <li>{@code value}: 정수(새 피해 값·레벨·신호 세기·벌 수·지속 틱), {@code distanceSqr}: used_ender_eye 의 수평 거리 제곱</li>
     * <li>{@code dealt}·{@code taken}·{@code blocked}: 피해 트리거 값, {@code damageType}·{@code damageEntity}·{@code damageDirect}: 피해 원인(종류 id·원인·직접 가해자)</li>
     * <li>{@code id}·{@code id2}: 이름(물약·차원 출발/도착·레시피·전리품 표)</li>
     * </ul>
     */
    record AdvancementTriggerArgs(org.domi.furnace.api.entity.Entity entity, org.domi.furnace.api.entity.Entity entity2, org.domi.furnace.api.entity.Entity entity3,
                                  java.util.List<org.domi.furnace.api.entity.Entity> entities,
                                  org.domi.furnace.api.item.ItemStack item, java.util.List<org.domi.furnace.api.item.ItemStack> items,
                                  Integer blockState, int[] blockPos, double[] position, int value, double distanceSqr,
                                  float dealt, float taken, boolean blocked,
                                  String damageType, org.domi.furnace.api.entity.Entity damageEntity, org.domi.furnace.api.entity.Entity damageDirect,
                                  String id, String id2) {}

    /**
     * <b>호환 어댑터 전용</b>: 바닐라 {@code CriteriaTriggers.<트리거>.trigger(player, …)} — 그 플레이어의 서버 발전 과제에서 이 트리거를 기다리는 기준을
     * 서버 게임 진행과 같은 코드로 판정해 달성한다. {@code trigger} 는 등록 이름(예: {@code minecraft:item_durability_changed}).
     * 엔티티·아이템·블록 값은 지금 스레드에서 떠 두고(엔티티는 이 스레드가 주인이어야 한다 — 아니면 ThreadOwnershipException), 판정은 플레이어 주인
     * 스레드에서 한다(지금 스레드가 주인이면 바로, 아니면 그 플레이어의 다음 틱). 발전 과제가 없는 플레이어(월드 밖 등)는 아무것도 안 한다. 불안정.
     */
    default void advancementTrigger(org.domi.furnace.api.entity.Player player, String trigger, AdvancementTriggerArgs args) {
        throw new UnsupportedOperationException("advancementTrigger");
    }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code PlayerAdvancements#flushDirty} — 바뀐 진행·보이는 집합을 플레이어 주인 스레드에서 바로 보낸다. 불안정. */
    default void advancementsFlush(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("advancementsFlush"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code PlayerAdvancements#setSelectedTab} — 보이는 뿌리 과제면 그 탭(아니면 없음), 바뀌면 알린다. {@code id} 는 null 가능. 불안정. */
    default void advancementsSelectTab(org.domi.furnace.api.entity.Player player, String id) { throw new UnsupportedOperationException("advancementsSelectTab"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code PlayerAdvancements#save} — 그 플레이어의 진행을 지금 파일에 쓴다. 불안정. */
    default void advancementsSave(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("advancementsSave"); }

    /** 바닐라 PlayerAdvancements.reload: 그 플레이어의 저장 파일을 지금 과제 표로 다시 읽는다(저장하지 않은 진행은 버린다). */
    default void advancementsReload(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("advancementsReload"); }

    /** 바닐라 PlayerAdvancements.stopListening: 그 플레이어의 트리거 리스너를 모두 뗀다(다시 붙이는 것은 reload). */
    default void advancementsStopListening(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("advancementsStopListening"); }

    /** 바닐라 asData: 하나라도 이룬 진행의 파일 모양 JSON(발전 과제가 없는 플레이어는 "{}"). */
    default String advancementsData(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("advancementsData"); }

    /** 바닐라 applyFrom·startProgress: 그 JSON 의 진행을 덮어 넣는다(보상·알림·이벤트 없음). */
    default void advancementsApply(org.domi.furnace.api.entity.Player player, String json) { throw new UnsupportedOperationException("advancementsApply"); }

    /** 바닐라 markForVisibilityUpdate: 그 과제의 뿌리를 "보임 다시 셀 것"에 넣는다. */
    default void advancementsMarkVisibility(org.domi.furnace.api.entity.Player player, String id) {
        throw new UnsupportedOperationException("advancementsMarkVisibility");
    }

    /** 지금 그 플레이어에게 보이는 과제 id. */
    default java.util.Set<String> advancementsVisible(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("advancementsVisible"); }

    // ---- 폭발 결과 다리(NMS Level#explode — 2026-12-20) ----

    /**
     * 바닐라 Level#explode 의 ExplosionInteraction 이름(NONE·BLOCK·MOB·TNT·TRIGGER·STANDARD) → 이 월드 게임 규칙으로 정한 Explosion.BlockInteraction 이름
     * (KEEP·DESTROY·DESTROY_WITH_DECAY·TRIGGER_BLOCK). 아무 스레드.
     */
    default String explosionBlockInteraction(World world, String interaction) { throw new UnsupportedOperationException("explosionBlockInteraction"); }

    /**
     * 플러그인이 넘긴 바닐라 ExplosionDamageCalculator 되부르기. 폭발이 도는 그 스레드에서 부른다. {@link #overrides} 에 켠 것만 부르고
     * 나머지는 서버가 바닐라 기본 계산기(ExplosionDamageCalculator 몸통)대로 한다.
     */
    interface ExplosionCalculator {
        int RESISTANCE = 1, BLOCK_EXPLODE = 2, DAMAGE_ENTITY = 4, KNOCKBACK = 8, DAMAGE_AMOUNT = 16;

        /** 플러그인 계산기가 직접 정하는 것(위 비트의 합). */
        int overrides();

        /** getBlockExplosionResistance: 그 칸의 폭발 저항. null 이면 Optional.empty(광선이 줄지 않는다). */
        Float blockResistance(int x, int y, int z);

        /** shouldBlockExplode: 광선 힘 power 가 남은 그 칸이 터지는가. */
        boolean shouldBlockExplode(int x, int y, int z, float power);

        /** shouldDamageEntity: 그 엔티티(플레이어 포함)가 피해를 받는가. */
        boolean shouldDamageEntity(org.domi.furnace.api.entity.Entity target);

        /** getKnockbackMultiplier: 밀림 배수. */
        float knockbackMultiplier(org.domi.furnace.api.entity.Entity target);

        /** getEntityDamageAmount: 피해량. part 가 0 이상이면 그 엔더 드래곤(target)의 부위 번호(바닐라 subEntities 순서) 하나가 맞았다. seen 은 폭발이 보이는 비율. */
        float entityDamageAmount(org.domi.furnace.api.entity.Entity target, int part, float seen);
    }

    /**
     * 폭발 하나(바닐라 Explosion 생성자 인자 + Paper excludeSourceFromDamage).
     * @param source 폭발 원인 엔티티(Explosion.source, null 가능)
     * @param causingSet 참이면 피해 원인을 {@code causing} 으로 정한다(플러그인이 넘긴 DamageSource 의 getEntity — null 도 값), 거짓이면 서버 기본
     * @param blockInteraction Explosion.BlockInteraction 이름
     * @param damageType 피해 종류("minecraft:explosion"·"minecraft:player_explosion"·"minecraft:bad_respawn_point") — {@code damage} 가 있으면 쓰지 않는다
     * @param damage 바닐라 폭발 꼴이 아닌 피해 출처(플러그인이 넘긴 DamageSource 그대로, 모든 대상이 이것으로 맞는다). null 이면 {@code damageType} 꼴
     * @param smallParticle·largeParticle 폭발 패킷의 입자(옵션 포함), sound 소리 — {@code sendPackets} 일 때만 쓴다
     * @param sendPackets 참이면 바닐라 ServerLevel#explode(64칸 안 플레이어에게 폭발 패킷, KEEP 이면 목록 비우기), 거짓이면 Level#explode 몸통(패킷 없음)
     * @param calculator 플러그인 계산기(null 이면 바닐라처럼 원인 엔티티 기준 계산기)
     */
    record ExplosionRequest(org.domi.furnace.api.entity.Entity source, boolean causingSet, org.domi.furnace.api.entity.Entity causing,
                            double x, double y, double z, float radius, boolean fire, String blockInteraction, String damageType,
                            ExplosionDamage damage, boolean excludeSourceFromDamage, org.domi.furnace.api.particle.Particle smallParticle,
                            org.domi.furnace.api.particle.Particle largeParticle, ExplosionSound sound, boolean sendPackets,
                            ExplosionCalculator calculator) {}

    /**
     * 폭발 피해 출처(Paper DamageSource 그대로).
     * @param type 피해 종류 이름("minecraft:…")
     * @param causing getEntity(원인), direct getDirectEntity(직접), position 명시 위치(없으면 null)
     * @param block Paper directBlock 칸(없으면 null), statePos·state Paper directBlockState 의 칸·블록 상태(없으면 null)
     * @param customDamager Paper customEventDamager(직접 엔티티와 다를 때만, 아니면 null)
     * @param flags Paper 표시: 1 휩쓸기, 2 치명타, 4 독, 8 녹음
     */
    record ExplosionDamage(String type, org.domi.furnace.api.entity.Entity causing, org.domi.furnace.api.entity.Entity direct, double[] position,
                           org.domi.furnace.api.world.BlockPos block, org.domi.furnace.api.world.BlockPos statePos,
                           org.domi.furnace.api.world.BlockData state, org.domi.furnace.api.entity.Entity customDamager, int flags) {}

    /**
     * 폭발 패킷의 소리(바닐라 Holder&lt;SoundEvent&gt;): direct 가 거짓이면 레지스트리 참조(번호), 참이면 직접 정의(이름 + 고정 범위, 없으면 null = 가변 범위).
     */
    record ExplosionSound(String name, boolean direct, Float fixedRange) {}

    /** 폭발 결과: 취소 여부(Paper wasCanceled), 터진 칸 목록(Explosion.toBlow — 끝난 뒤의 값), 맞은 플레이어와 밀림 벡터(Explosion.hitPlayers). */
    record ExplosionResult(boolean canceled, List<org.domi.furnace.api.world.BlockPos> toBlow,
                           java.util.Map<org.domi.furnace.api.entity.Player, double[]> hitPlayers) {}

    /** 그 월드에서 폭발을 바로 일으킨다(바닐라 explode + finalizeExplosion). 폭발 중심 청크를 가진 region 스레드에서만. */
    default ExplosionResult explodeNow(World world, ExplosionRequest request) { throw new UnsupportedOperationException("explodeNow"); }

    /**
     * 발사기 동작 다리(2026-12-20, 호환 계층의 DispenserBlock.DISPENSER_REGISTRY 용). 플러그인이 등록한 동작이 서버 발사기 대신 불린다.
     * world·pos 는 발사기 칸, slot 은 지금 쏘는 칸(모르면 -1), 돌려주는 값은 그 칸에 남길 스택이다. 발사기를 가진 region 스레드에서 불린다.
     */
    @FunctionalInterface
    interface DispenseHook {
        org.domi.furnace.api.item.ItemStack dispense(World world, org.domi.furnace.api.world.BlockPos pos, int slot, org.domi.furnace.api.item.ItemStack stack);
    }

    /** 그 아이템(예: "minecraft:arrow")의 발사기 동작을 서버 등록에서 바꾼다(플러그인 registerBehavior). 아무 스레드. */
    default void registerDispense(String itemKey, DispenseHook hook) { throw new UnsupportedOperationException("registerDispense"); }

    /** 그 아이템의 발사기 등록을 서버 기본으로 되돌린다(registerBehavior 로 얹은 것을 뗀다). 아무 스레드. */
    default void unregisterDispense(String itemKey) { throw new UnsupportedOperationException("unregisterDispense"); }

    /**
     * 서버의 지금 동작(플러그인이 얹은 것 포함)으로 그 칸의 발사기가 stack 을 내보낸 결과(그 칸에 남길 스택)를 돌려준다.
     * slot 이 음수면 발사기 안에서 같은 스택이 든 칸을 찾고, 없으면 칸 없이 돈다. 발사기를 가진 region 스레드에서만. 발사기가 아니면 UnsupportedOperationException.
     */
    default org.domi.furnace.api.item.ItemStack dispenseNow(World world, org.domi.furnace.api.world.BlockPos pos, int slot, org.domi.furnace.api.item.ItemStack stack) {
        throw new UnsupportedOperationException("dispenseNow");
    }
    /**
     * 놓이지 않은 type 종류 블록 엔티티가 tag 를 읽고 다시 적은 NBT(바닐라 saveWithFullMetadata: id·x·y·z·종류별 칸·components). 블록 엔티티가 모르는
     * 칸은 빠진다. 만들 수 없는 종류면 tag 에 id·좌표만 채운 것. 아무 스레드.
     */
    default org.domi.furnace.api.nbt.NbtCompound blockEntityFullNbt(String type, int stateId, int x, int y, int z, org.domi.furnace.api.nbt.NbtCompound tag) {
        throw new UnsupportedOperationException("blockEntityFullNbt");
    }

    /**
     * Paper ItemFactory#enchantWithLevels·enchantItem: 마법부여대처럼 골라 붙인 새 스택(책이면 마법 부여된 책). treasure 가 거짓이면 마법부여대에 나오는
     * 것만 고른다. clear 면 있던 마법 부여를 먼저 지운다. 난수는 random 에서만 뽑는다. 아무 스레드.
     */
    default org.domi.furnace.api.item.ItemStack enchantWithLevels(org.domi.furnace.api.item.ItemStack stack, int levels, boolean treasure, boolean clear,
                                                                  java.util.Random random) {
        throw new UnsupportedOperationException("enchantWithLevels");
    }

}
