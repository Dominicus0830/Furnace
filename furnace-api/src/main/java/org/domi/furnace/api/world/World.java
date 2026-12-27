// 차원 하나의 월드. 블록 접근은 소유 region 스레드로 넘어가므로 비동기이며, 동기 접근은 소유 스레드에서만 허용한다(위반 시 예외).
package org.domi.furnace.api.world;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.sched.TaskScheduler;

public interface World {

    /** 레벨 이름. Paper 와 같은 규칙이며 오버월드는 world, 네더는 world_nether, 엔드는 world_the_end 이다. 불변. 아무 스레드. */
    String name();

    /** 차원 키(minecraft:overworld). 불변. 아무 스레드. */
    String dimension();

    /** 이 월드의 생성 시드(차원별 시드를 정하지 않았으면 주 월드 시드이며, 바닐라와 같다). */
    long seed();

    /** 차원 타입 키(minecraft:overworld, 플러그인 타입이면 myplugin:deep). 불변. */
    default String dimensionType() { return dimension(); }

    /** 저장 폴더 배치·기본 생성기를 정한 환경. 불변. */
    default WorldEnvironment environment() { return WorldEnvironment.NORMAL; }

    /** 아직 올라와 있는가(추가 월드를 내리면 false). 최근 값. */
    default boolean isLoaded() { return true; }

    /** 이 월드의 게임룰 값(문자열 true/false/숫자). 모르는 이름이면 null. 최근 값이며 아무 스레드. */
    String gameRule(String name);

    /** 이 월드의 게임 규칙 값(바닐라·플러그인 규칙). 없는 규칙이면 IllegalArgumentException. 아무 스레드. */
    default <T> T gameRule(GameRule<T> rule) { throw new UnsupportedOperationException("gameRule"); }

    /**
     * 이 월드의 게임 규칙만 바꾼다(다른 월드는 그대로, 효과·알림은 /gamerule 과 같다). 모든 월드를 바꾸려면 {@link GameRuleRegistry#set}.
     * 없는 규칙이면 IllegalArgumentException. 아무 스레드.
     */
    default <T> void setGameRule(GameRule<T> rule, T value) { throw new UnsupportedOperationException("setGameRule"); }

    /** 이 월드에 적용되는 furnace.yml 게임 설정(읽기·바꾸기). 아무 스레드. */
    default WorldSettings settings() { throw new UnsupportedOperationException("settings"); }

    /** 지금 로드된 청크 수(근사, 진단용). */
    int loadedChunkCount();

    /**
     * 그 칸의 살아 있는 손잡이. 아무것도 읽지 않고 만들기도 싸다. 읽기·쓰기는 {@link Block} 의 규칙(소유 스레드 동기, 아니면 Async)을 따른다.
     * 아무 스레드.
     */
    Block block(BlockPos pos);

    /**
     * 그 칸의 블록 복사본. 소유 region 스레드에서 읽는다. 청크가 로드돼 있지 않으면 empty(청크를 만들지 않는다).
     * 아무 스레드에서 부를 수 있다. 결과를 같은 region 스레드에서 {@code get()} 으로 기다리지 말 것.
     */
    CompletableFuture<Optional<BlockSnapshot>> blockAt(BlockPos pos);

    /**
     * 그 칸을 data 로 바꾼다. 이웃을 갱신하고 클라이언트에 방송한다(바닐라 setBlock 플래그 11). 소유 region 스레드에서 실행된다.
     * 청크가 로드돼 있지 않거나 높이 밖이면 false 로 끝나고, 알 수 없는 블록·속성이면 IllegalArgumentException 으로 완료된다.
     * BlockPlace/BlockBreak 이벤트는 거치지 않는다.
     */
    CompletableFuture<Boolean> setBlock(BlockPos pos, BlockData data);

    /**
     * 빠른 블록 쓰기(E7). edit 이 적은 칸들을 한꺼번에 바꾼다.
     *
     * <p>edit 은 지금 이 스레드에서 바로 불린다(월드를 읽지 않고 목록만 쌓는다).
     * 적용은 청크마다 그 청크를 가진 region 스레드에서 한다. 여러 region 에 걸치면 region 마다 따로, 동시에 적용한다.
     * <p>한 청크 안에서는 아래 섹션부터, 섹션 안에서는 y·z·x 순서로 바꾼다(적은 순서가 아니다). 순서가 결과를 바꾸는 편집
     * (지지대와 그 위 블록을 같은 편집에서 바꾸며 IMMEDIATE 이웃 갱신 등)은 나눠서 하거나 AFTER_EDIT 을 쓴다.
     * <p>로드되지 않은 청크는 건너뛴다(만들거나 불러오지 않는다). 칸마다 바닐라 Level.setBlock 과 같은 길을 지나므로 결과는
     * 같은 옵션의 setBlock 을 그 순서로 부른 것과 같다. BlockPlace/BlockBreak 이벤트는 거치지 않는다.
     * <p>알 수 없는 블록·속성이면 IllegalArgumentException 으로 완료된다(아무 칸도 바꾸지 않는다).
     * <p>결과를 같은 region 스레드에서 {@code get()} 으로 기다리지 않는다.
     */
    default CompletableFuture<BlockEditResult> editBlocks(BlockEditOptions options, java.util.function.Consumer<BlockEditor> edit) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("editBlocks"));
    }

    /** {@link BlockEditOptions#DEFAULT} 로 바꾼다. World.setBlock 을 칸마다 부른 것과 같은 결과를 한꺼번에 얻는다. */
    default CompletableFuture<BlockEditResult> editBlocks(java.util.function.Consumer<BlockEditor> edit) {
        return editBlocks(BlockEditOptions.DEFAULT, edit);
    }

    /**
     * {@link #editBlocks} 의 동기 버전. 적은 칸의 청크가 모두 이 스레드가 돌리는 region 것일 때만 된다(예: 그 region 이벤트 처리기 안).
     * 아니면 아무 칸도 바꾸지 않고 {@link org.domi.furnace.api.concurrent.ThreadOwnershipException} 을 던진다. chunksPerTick 은 무시하고 한 번에 다 한다.
     */
    default BlockEditResult editBlocksNow(BlockEditOptions options, java.util.function.Consumer<BlockEditor> edit) {
        throw new UnsupportedOperationException("editBlocksNow");
    }

    /**
     * 동기 읽기. 호출한 스레드가 그 칸을 가진 region 스레드일 때만 된다(예: 그 region 에서 발화한 이벤트 처리기 안).
     * 아니면 {@link org.domi.furnace.api.concurrent.ThreadOwnershipException} 을 던진다.
     */
    Optional<BlockSnapshot> blockNow(BlockPos pos);

    /** 그 칸을 가진 region 의 스케줄러. */
    TaskScheduler scheduler(BlockPos pos);

    // ------------------------------------------------------------------ 청크

    /** 청크 좌표 핸들(로드하지 않는다). 아무 스레드. */
    Chunk chunkAt(int chunkX, int chunkZ);

    default Chunk chunkAt(BlockPos pos) { return chunkAt(pos.chunkX(), pos.chunkZ()); }

    /** 지금 로드돼 있는가(최근 값). */
    boolean isChunkLoaded(int chunkX, int chunkZ);

    /** 지금 로드된 청크 좌표(x, z 차례로 이어 붙임). 아무 스레드, 최근 값. */
    default int[] loadedChunkCoords() { throw new UnsupportedOperationException("loadedChunkCoords"); }

    /** 그 청크가 생성을 마쳤는가(로드돼 있거나 디스크에 완성된 청크가 있다). 디스크를 읽으면 끝날 때까지 기다린다. 아무 스레드. */
    default boolean isChunkGeneratedNow(int chunkX, int chunkZ) { throw new UnsupportedOperationException("isChunkGeneratedNow"); }

    /** 생성기의 해수면 높이(바닐라 ChunkGenerator#getSeaLevel). */
    default int seaLevel() { throw new UnsupportedOperationException("seaLevel"); }

    /** 차원 타입 값(바닐라 DimensionType)·낮 여부. 값은 바뀌지 않거나 최근 값이라 아무 스레드. */
    default boolean hasSkyLight() { throw new UnsupportedOperationException("hasSkyLight"); }
    default boolean hasCeiling() { throw new UnsupportedOperationException("hasCeiling"); }
    default boolean isUltraWarm() { throw new UnsupportedOperationException("isUltraWarm"); }
    default boolean isNatural() { throw new UnsupportedOperationException("isNatural"); }
    default boolean isBedWorks() { throw new UnsupportedOperationException("isBedWorks"); }
    default boolean isRespawnAnchorWorks() { throw new UnsupportedOperationException("isRespawnAnchorWorks"); }
    default boolean isPiglinSafe() { throw new UnsupportedOperationException("isPiglinSafe"); }
    default boolean hasRaids() { throw new UnsupportedOperationException("hasRaids"); }
    default double coordinateScale() { throw new UnsupportedOperationException("coordinateScale"); }
    default int logicalHeight() { throw new UnsupportedOperationException("logicalHeight"); }
    default boolean hasFixedTime() { throw new UnsupportedOperationException("hasFixedTime"); }
    default boolean isDayTime() { throw new UnsupportedOperationException("isDayTime"); }

    /** 이 월드만 저장을 시작한다(청크를 디스크 기록 줄에 넣고 level.dat). 플레이어는 저장하지 않는다. 기록 줄에 다 넣으면 완료. */
    default CompletableFuture<Void> save() { throw new UnsupportedOperationException("save"); }

    /** 주기 저장을 하는가(/save-off 면 false — 내리기·종료 저장은 그대로 한다). */
    default boolean autoSave() { throw new UnsupportedOperationException("autoSave"); }

    /** 이 월드의 주기 저장을 켜거나 끈다. */
    default void setAutoSave(boolean value) { throw new UnsupportedOperationException("setAutoSave"); }

    /** 그 청크를 디스크에 저장하는가(기본 true). 아무 스레드. */
    default boolean isChunkSaving(int chunkX, int chunkZ) { throw new UnsupportedOperationException("isChunkSaving"); }

    /**
     * false 면 그 청크의 블록·블록 엔티티·엔티티·POI 를 디스크에 쓰지 않는다(주기 저장·내리기·종료 모두). 내려갔다 다시 올라오면
     * 마지막으로 저장된 모습으로 돌아간다(저장된 적이 없으면 새로 생성). 서버가 켜져 있는 동안만 기억하고, 플러그인이 꺼져도 풀리지 않는다
     * (종료 저장보다 플러그인 끄기가 먼저라). true 로 되돌리면 지금 모습이 다음 저장에 실린다. 아무 스레드.
     * 저장 안 하는 청크에서 저장하는 청크로 옮긴 엔티티는 그쪽에 저장되고, 반대로 옮긴 엔티티는 다시 올릴 때 사라질 수 있다.
     */
    default void setChunkSaving(int chunkX, int chunkZ, boolean save) { throw new UnsupportedOperationException("setChunkSaving"); }

    /** 이 월드가 도는 틱 속도(따로 정하지 않았으면 /tick rate 값, 기본 20). 아무 스레드. */
    default float tickRate() { throw new UnsupportedOperationException("tickRate"); }

    /**
     * 이 월드만 1~10000 의 틱 속도로 돌린다. 그 월드의 region 틱(몹·블록·예약 틱·플레이어 처리)과 접속자 화면의 속도가 바뀐다.
     * 시간·날씨와 전역 스케줄러는 서버 속도 그대로다. 정지(/tick freeze)는 서버 전체에 걸린다. 부르지 않으면 바닐라와 같다. 아무 스레드.
     */
    default void setTickRate(float rate) { throw new UnsupportedOperationException("setTickRate"); }

    /** 서버 속도로 되돌린다. 아무 스레드. */
    default void resetTickRate() { throw new UnsupportedOperationException("resetTickRate"); }

    /** 이 월드의 난이도(월드마다 따로 — level.dat). 아무 스레드. */
    default Difficulty difficulty() { throw new UnsupportedOperationException("difficulty"); }

    /**
     * 이 월드만 그 난이도로(/difficulty 를 이 월드에서 친 것과 같다 — 잠금은 무시, 하드코어 월드는 HARD). 접속자에게는 다음 접속·리스폰·
     * 월드 이동 때 보인다(Paper 와 같다). 플러그인 난이도 프로필은 내린다. 아무 스레드.
     */
    default void setDifficulty(Difficulty difficulty) { throw new UnsupportedOperationException("setDifficulty"); }

    /** 이 월드 level.dat 의 난이도 잠금(주 월드는 클라이언트의 잠금 단추, 다른 월드는 늘 거짓). */
    default boolean difficultyLocked() { throw new UnsupportedOperationException("difficultyLocked"); }

    /**
     * 그 청크를 올린다(Paper World#getChunkAtAsync). 이미 올라와 있으면 그대로 둔다.
     * generate 가 거짓이면 디스크에 저장된 청크만 올리고, 없으면 새로 만들지 않고 false 로 끝난다.
     *
     * <p>결과는 그 청크를 가진 region 스레드에서 완료된다. 그래서 이어 붙인 작업이 거기서 곧바로 청크를 만질 수 있다.
     * <p>단 이미 끝난 Future 에 붙인 작업은 붙인 스레드에서 돈다(CompletableFuture 규칙이며 Paper 도 같다). 비동기 스레드에서 붙일 때
     * region 스레드에서 돌게 하려면 {@code thenAcceptAsync(..., scheduler(pos)::execute)} 처럼 그 칸의 스케줄러를 실행기로 준다.
     * <p>올린 청크는 Paper 플러그인 티켓처럼 20틱 붙잡고(레벨 33, 올려만 둔다), 그 뒤 플레이어·티켓이 없으면 퇴출 유예가 지나 보통 규칙대로 내려간다.
     * <p>내린 월드면 RejectedExecutionException 으로 끝난다. 아무 스레드.
     */
    default CompletableFuture<Boolean> loadChunkAsync(int chunkX, int chunkZ, boolean generate) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("loadChunkAsync"));
    }

    /**
     * 그 청크를 보고 있는 플레이어에게 청크를 통째로 다시 보낸다(Paper World#refreshChunk). 올라와 있지 않으면 false.
     * 보내기는 그 청크를 가진 region 스레드에서 곧 일어난다(지금 상태가 실린다). 아무 스레드.
     */
    default boolean refreshChunk(int chunkX, int chunkZ) { throw new UnsupportedOperationException("refreshChunk"); }

    /**
     * 그 청크를 이 월드의 생성기(시드·월드젠 훅 포함)로 처음부터 다시 만들어 바꾼다(불만 표 41번).
     *
     * <p>결과 블록은 같은 시드의 새 월드에서 그 청크가 처음 만들어질 때와 같다. 이웃 청크에서 넘어오는 나무·구조물 조각도 포함하고,
     * 이 청크에서 이웃으로 넘치는 장식은 이웃을 바꾸지 않는다.
     * <p>블록·바이옴·블록 엔티티·예약 틱·구조물 참조·POI 를 바꾸고, 빛을 다시 계산하고, 그 청크를 보는 플레이어에게 다시 보낸다.
     * 그 청크를 가진 region 스레드에서만 바꾸므로 다른 region 은 건드리지 않는다.
     * <p>로드돼 있지 않으면 먼저 불러온다. 아무 스레드. 내린 월드면 false.
     */
    default CompletableFuture<Boolean> regenerateChunk(int chunkX, int chunkZ) {
        return regenerateChunk(chunkX, chunkZ, ChunkRegeneration.DEFAULT);
    }

    /** {@link #regenerateChunk(int, int)} 에 엔티티 처리를 고르는 버전. */
    default CompletableFuture<Boolean> regenerateChunk(int chunkX, int chunkZ, ChunkRegeneration options) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("regenerateChunk"));
    }

    // ------------------------------------------------------------------ 엔티티

    /**
     * type(minecraft:zombie) 엔티티를 at 에 만들어 넣는다. 그 칸을 가진 region 스레드에서 /summon 과 같은 경로로 만든다
     * (몹은 finalizeSpawn 으로 장비·변종을 고르고, 스폰 이유는 COMMAND 다). EntitySpawnEvent 를 거치며, 취소되면 null 로 완료된다.
     * 모르는 종류·플레이어·낚시찌는 IllegalArgumentException 으로 완료되고, 청크가 로드돼 있지 않으면 IllegalStateException 으로 완료된다(청크를 만들지 않는다).
     */
    CompletableFuture<Entity> spawnEntity(String type, Location at);

    /**
     * center 에서 radius 안(축 정렬 상자 안, 거리 제곱 비교)의 엔티티와 플레이어. center 칸을 가진 region 에서 읽는다.
     * 그 region 에 없는(다른 region 이 가진 청크에 있는) 엔티티는 빠진다. radius 는 0..128.
     */
    CompletableFuture<List<Entity>> nearbyEntities(Location center, double radius);

    /**
     * spawnEntity 의 동기 버전. center 칸을 가진 region 스레드에서만 된다(아니면 {@link org.domi.furnace.api.concurrent.ThreadOwnershipException} 을 던진다).
     * 곧바로 만들고 엔티티를 돌려준다. 스폰 이벤트가 취소되면 null 이다. 청크가 로드돼 있지 않으면 IllegalStateException, 종류·위치가 잘못이면 IllegalArgumentException 을 던진다.
     */
    default Entity spawnEntityNow(String type, Location at) { throw new UnsupportedOperationException("spawnEntityNow"); }

    /**
     * 스폰 까닭(Bukkit CreatureSpawnEvent.SpawnReason 이름)과 randomizeData(거짓이면 몹의 finalizeSpawn 을 건너뜀)를 정하는 spawnEntityNow.
     */
    default Entity spawnEntityNow(String type, Location at, String reason, boolean randomizeData) { throw new UnsupportedOperationException("spawnEntityNow"); }

    /**
     * Paper CraftWorld#spawn: /summon 이 아니라 종류별 생성자로 만들고, randomizeData 면 몹의 finalizeSpawn, 그다음 beforeAdd(아직 월드에 없는 엔티티), 그다음 reason 으로 넣는다.
     * 스폰 이벤트가 취소돼도 만든 엔티티를 돌려준다(Paper 와 같다). at 칸을 가진 region 스레드에서만 된다.
     */
    default Entity spawnWithSetupNow(String type, Location at, String reason, boolean randomizeData, java.util.function.Consumer<Entity> beforeAdd) {
        throw new UnsupportedOperationException("spawnWithSetupNow");
    }

    /**
     * spawnWithSetupNow 의 만들기만: 종류별 생성자로 만든 엔티티의 NBT(id·UUID 포함)를 돌려주고 월드에는 넣지 않는다. 몹의 finalizeSpawn 은 하지 않는다.
     * at 칸을 가진 region 스레드에서만 되고, 청크가 로드돼 있지 않으면 IllegalStateException 이다.
     */
    default org.domi.furnace.api.nbt.NbtCompound createEntityDataNow(String type, Location at, boolean randomizeData) { throw new UnsupportedOperationException("createEntityDataNow"); }

    /**
     * Paper BlockProjectileSource#launchProjectile: at 의 발사기에서 item(투사체 아이템)의 투사체를 발사기 방향으로 쏜다. 발사기 내용물은 줄지 않는다.
     * velocity(x,y,z)가 있으면 속도를 덮고, beforeAdd 는 월드에 넣기 전에 부른다. 발사기가 아니면 IllegalArgumentException.
     */
    default Entity shootFromDispenserNow(BlockPos at, String item, double[] velocity, java.util.function.Consumer<Entity> beforeAdd) {
        throw new UnsupportedOperationException("shootFromDispenserNow");
    }

    /**
     * Paper LivingEntity#launchProjectile: shooter(살아 있는 것·플레이어)의 시선으로 kind(snowball·arrow·tipped_arrow·splash_potion … 네임스페이스 없는 종류)
     * 투사체를 만들고, velocity 가 있으면 속도를 그것으로 바꾸고, beforeAdd 로 다듬은 뒤 ProjectileLaunchEvent 를 거쳐 월드에 넣는다. 취소돼도 만든 것을 돌려준다.
     * shooter 를 가진 스레드에서만. 그 종류를 쏠 수 없으면(모르는 종류, 플레이어가 아닌 것의 낚시찌) null.
     */
    default Entity launchProjectileNow(Entity shooter, String kind, double[] velocity, java.util.function.Consumer<Entity> beforeAdd) {
        throw new UnsupportedOperationException("launchProjectileNow");
    }

    /**
     * Paper CraftWorld#strikeLightning: 번개를 만들어 LightningStrikeEvent(CUSTOM)를 거쳐 월드에 넣는다. effect 가 참이면 피해·불이 없는 보이기용.
     * 이벤트가 취소돼도 만든 번개를 돌려준다(Paper 와 같다). center 칸을 가진 region 스레드에서만 된다.
     */
    default Entity strikeLightningNow(Location at, boolean effect) { throw new UnsupportedOperationException("strikeLightningNow"); }

    /**
     * Paper CraftWorld#spawnArrow: type(minecraft:arrow·spectral_arrow·trident)을 at 에 (yaw·pitch 포함) 만들어 shoot(dx, dy, dz, speed, spread) 한 뒤 DEFAULT 로 월드에 넣는다.
     * 스폰 이벤트가 취소돼도 만든 엔티티를 돌려준다(Paper 와 같다). at 칸을 가진 region 스레드에서만 된다.
     */
    default Entity spawnArrowNow(String type, Location at, double dx, double dy, double dz, float speed, float spread) { throw new UnsupportedOperationException("spawnArrowNow"); }

    /**
     * Paper CraftWorld#findLightningRod / #findLightningTarget: at 의 열(MOTION_BLOCKING 높이)에서 벼락이 칠 피뢰침 위 칸(없으면 null).
     * target 이 참이면 피뢰침이 없을 때 하늘이 보이는 생물의 칸까지 찾는다(그래도 없으면 null). 칸 좌표 그대로(중심 보정 없음). at 칸을 가진 region 스레드에서만 된다.
     */
    default Location findLightningNow(Location at, boolean target) { throw new UnsupportedOperationException("findLightningNow"); }

    /**
     * Paper CraftWorld#spawnFallingBlock: 떨어지는 블록을 (x, y, z) 그대로(칸 중심으로 옮기지 않고, 칸을 바꾸지 않고) time=1 로 만들어 CUSTOM 으로 월드에 넣는다.
     * 스폰 이벤트가 취소돼도 만든 엔티티를 돌려준다(Paper 와 같다). center 칸을 가진 region 스레드에서만 된다.
     */
    default Entity spawnFallingBlockNow(Location at, BlockData data) { throw new UnsupportedOperationException("spawnFallingBlockNow"); }

    /** /forceload 로 붙잡은 청크인가(Paper World#isChunkForceLoaded). 어느 스레드에서나 된다. */
    default boolean isChunkForced(int chunkX, int chunkZ) { throw new UnsupportedOperationException("isChunkForced"); }

    /** 청크를 붙잡거나 놓는다(바닐라 ServerLevel.setChunkForced, Paper World#setChunkForceLoaded). 바뀌었으면 true. 붙잡으면 주인 region 이 불러온다. */
    default boolean setChunkForced(int chunkX, int chunkZ, boolean forced) { throw new UnsupportedOperationException("setChunkForced"); }

    /** 붙잡은 청크의 ChunkPos.asLong 키(x 가 아래 32비트, z 가 위 32비트), 바닐라 파일 순서. */
    default long[] forcedChunkKeys() { throw new UnsupportedOperationException("forcedChunkKeys"); }

    /** nearbyEntities 의 동기 버전. center 칸을 가진 region 스레드에서만 되고(아니면 ThreadOwnershipException), 곧바로 목록을 돌려준다. 청크가 로드돼 있지 않으면 빈 목록. */
    default List<Entity> nearbyEntitiesNow(Location center, double radius) { throw new UnsupportedOperationException("nearbyEntitiesNow"); }

    /**
     * viewer 의 눈에서 시선 방향으로 maxDistance(1~120) 칸 안에서 처음 맞는 엔티티(Paper LivingEntity#getTargetEntity 의 서버 쪽).
     * 관전자가 아니고 맞출 수 있는(isPickable) 엔티티·플레이어만 보고, 투사체는 맞춤 반경 1 칸을 더해 본다. 상자 안에서 시작하면 그 엔티티는 맞지 않는다.
     * viewer 를 가진 region 스레드에서만 된다(아니면 ThreadOwnershipException). 범위 밖 maxDistance 는 IllegalArgumentException.
     */
    default Optional<EntityRayHit> targetEntityNow(Entity viewer, int maxDistance) { throw new UnsupportedOperationException("targetEntityNow"); }

    /**
     * box 와 충돌 상자가 겹치는(경계만 닿는 것은 제외) 엔티티와 플레이어(바닐라 Level.getEntities(null, box)).
     *
     * <p>region 스레드에서는 지금 스레드가 돌리는 region 의 엔티티만 본다. 상자 가운데가 어디든, 상자가 아무리 커도 예외 없이 남의 region 엔티티는 빠진다.
     * <p>전역 스레드의 빌림 구간({@code openRegionAccess})에서는 상자와 겹치는 로드된 region 을 모두 빌려 합친다.
     * 그 밖의 스레드는 {@link org.domi.furnace.api.concurrent.ThreadOwnershipException} 을 던진다. 사라진 엔티티는 빠진다.
     * <p>기본 설정(region-section-shift=3, region-merge-radius=1)에서 다른 region 은 지금 region 의 칸에서 축마다 적어도 129블록 떨어져 있다.
     * 그래서 지금 region 안의 점에서 128블록 이내 상자는 빠짐없이 보이고, 그보다 크면 빌림 구간을 쓴다(예전 기본 shift 4 에서는 256블록까지였다).
     */
    default List<Entity> entitiesInBoxNow(Aabb box) { throw new UnsupportedOperationException("entitiesInBoxNow"); }

    /**
     * 블록 광선 판정(바닐라 Level.clip). 선분 (fx,fy,fz)에서 (tx,ty,tz)까지 처음 맞는 블록을 찾는다.
     * 시작점이 든 칸의 region 스레드에서만 된다(아니면 ThreadOwnershipException). 안 맞으면 empty 다.
     *
     * <p>ignorePassable 이면 충돌 모양(지나갈 수 있는 블록은 건너뛴다)을, 아니면 윤곽 모양을 쓴다.
     * <p>canCollide 가 false 를 주는 칸은 블록도 유체도 건너뛴다(null 이면 모두 본다. Paper 의 canCollide). canCollide 는 그 region 스레드에서 불린다.
     * <p>로드되지 않은(또는 그 region 이 갖지 않은) 청크에 닿으면 거기서 빗나간 것으로 끝낸다(청크를 만들지 않는다).
     * <p>기본 설정(region-section-shift=3)에서 다른 region 은 시작 region 의 칸에서 축마다 적어도 129블록 떨어져 있다.
     * 그래서 128블록 이내 광선은 Paper 와 같고, 그보다 길면 남의 region 에 닿는 곳에서 빗나간 것으로 끝날 수 있다(예전 기본 shift 4 에서는 256블록까지).
     */
    default Optional<BlockHit> rayTraceBlocksNow(double fx, double fy, double fz, double tx, double ty, double tz, FluidPick fluid, boolean ignorePassable,
            java.util.function.Predicate<BlockPos> canCollide) {
        throw new UnsupportedOperationException("rayTraceBlocksNow");
    }

    /**
     * 칸 하나만 광선 판정(Paper Block#rayTrace — BlockGetter.clip(ClipContext, pos)): 그 칸의 윤곽 모양(상호작용 모양이 더 가까우면 그 면)과 유체 모양 중
     * 가까운 것. 공기거나 안 맞으면 empty. 소유 스레드 전용, 청크가 없으면 IllegalStateException.
     */
    default Optional<BlockHit> rayTraceBlockNow(BlockPos pos, double fx, double fy, double fz, double tx, double ty, double tz, FluidPick fluid) {
        throw new UnsupportedOperationException("rayTraceBlockNow");
    }

    /**
     * 네트워크 엔티티 id({@link Entity#entityId()}, 패킷이 엔티티를 가리키는 번호)로 이 월드의 엔티티나 플레이어를 찾는다(Paper 의
     * ServerLevel#getEntity(int)). 그 엔티티를 가진 region 에서 읽은 새 핸들로 완료하고, 없거나 다른 월드에 있거나 사라졌으면 empty 다.
     * 엔티티가 region 을 옮겨 가는 도중이면 몇 번 다시 찾는다. 아무 스레드.
     */
    default CompletableFuture<Optional<Entity>> entityById(int entityId) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("entityById"));
    }

    /**
     * 그 id 의 엔티티·플레이어 UUID(없으면 empty). 엔티티 상태는 읽지 않고 id 에서 UUID 만 보므로 어느 스레드에서나 기다림 없이 된다.
     * 패킷의 엔티티 id 를 UUID 로 바꾸거나, 이미 가진 핸들을 소유 스레드가 아닌 곳에서 id 로 찾을 때 쓴다({@link #entityIdByUuid} 의 반대 방향).
     */
    default Optional<java.util.UUID> entityUuidById(int entityId) { throw new UnsupportedOperationException("entityUuidById"); }

    /**
     * entityById 의 동기 버전. 그 엔티티를 가진 region 스레드에서만 곧바로 핸들을 돌려준다(옛 동기 작업의 빌림 구간 포함, 아니면
     * {@link org.domi.furnace.api.concurrent.ThreadOwnershipException} 을 던진다). 없으면 empty 다.
     * 플레이어는 어느 스레드에서나 된다.
     */
    default Optional<Entity> entityByIdNow(int entityId) { throw new UnsupportedOperationException("entityByIdNow"); }

    /**
     * UUID 로 이 월드의 엔티티나 플레이어를 찾는다(Paper 의 ServerLevel#getEntity(UUID)). {@link #entityById} 와 같은 규칙이다. 그 엔티티를 가진
     * region 에서 읽은 새 핸들로 완료하고, 없거나 다른 월드에 있거나 사라졌으면 empty 다. 아무 스레드.
     */
    default CompletableFuture<Optional<Entity>> entityByUuid(java.util.UUID uuid) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("entityByUuid"));
    }

    /**
     * entityByUuid 의 동기 버전. 그 엔티티를 가진 region 스레드에서만 곧바로 핸들을 돌려준다(옛 동기 작업의 빌림 구간 포함, 아니면
     * {@link org.domi.furnace.api.concurrent.ThreadOwnershipException} 을 던진다). 없으면 empty 다. 플레이어는 어느 스레드에서나 된다.
     * 결과는 실행 이력(그 엔티티를 전에 본 적이 있는가)과 상관없이 그 순간 월드에 있는가로만 정해진다.
     */
    default Optional<Entity> entityByUuidNow(java.util.UUID uuid) { throw new UnsupportedOperationException("entityByUuidNow"); }

    /** 그 UUID 엔티티·플레이어의 네트워크 id(없으면 empty). 엔티티 상태는 읽지 않으므로 어느 스레드에서나 기다림 없이 된다. */
    default java.util.OptionalInt entityIdByUuid(java.util.UUID uuid) { throw new UnsupportedOperationException("entityIdByUuid"); }

    // ------------------------------------------------------------------ 블록 칸

    /**
     * 그 칸 블록 엔티티의 칸(상자·통·셜커 상자·깔때기·발사기·공급기·화로류·양조기·제작기). 칸이 없는 블록이거나 로드되지 않았으면 empty.
     * 큰 상자는 그 반쪽(27칸)만 다룬다. 두 반쪽을 합친 보기는 다음 단계에서 만든다. 읽기·쓰기는 그 칸을 가진 region 스레드에서 실행되고,
     * 그 사이 블록이 부서졌으면 IllegalStateException 으로 완료된다. 그 region 스레드에서 부르면 읽기·쓰기는 곧바로 끝난 Future 를 준다
     * (이어 붙인 thenAccept 도 그 자리에서 돈다). 다른 스레드에서 부르면 그 region 의 대기열에 들어간다.
     */
    CompletableFuture<Optional<Inventory>> inventoryAt(BlockPos pos);

    /**
     * {@link #inventoryAt} 의 소유 스레드 버전이다. 그 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException). 돌려준 Inventory 의 읽기·쓰기는
     * 그 region 스레드에서 부르면 곧바로 끝난 Future 를 준다(Bukkit 블록 인벤토리처럼 동기로 쓸 수 있다).
     */
    default Optional<Inventory> inventoryAtNow(BlockPos pos) { throw new UnsupportedOperationException("inventoryAtNow"); }

    /** 그 청크의 로드 단계(티켓 단계). 그 청크를 가진 region 스레드에서만(아니면 ThreadOwnershipException). */
    default ChunkLoadLevel chunkLoadLevelNow(int chunkX, int chunkZ) { throw new UnsupportedOperationException("chunkLoadLevelNow"); }

    /** 그 칸의 바닐라 노이즈 라우터 값(읽기만, 시드와 좌표만의 함수라 아무 스레드). 노이즈 생성기 월드가 아니면(평지·플러그인 생성기) empty. */
    default Optional<NoiseSample> noiseSample(int x, int y, int z) { throw new UnsupportedOperationException("noiseSample"); }

    // ------------------------------------------------------------------ 바이옴

    /**
     * 그 칸의 바이옴 키(minecraft:plains, 플러그인 바이옴은 myplugin:glow). 바이옴은 4칸 단위 칸(quart)이라 같은 칸의 블록은 같은 값이다.
     * 소유 region 스레드에서 읽는다. 청크가 로드돼 있지 않으면 empty(청크를 만들지 않는다). 아무 스레드.
     */
    default CompletableFuture<Optional<String>> biomeAt(BlockPos pos) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("biomeAt"));
    }

    /**
     * 그 칸이 든 바이옴 칸(4x4x4)을 biome 으로 바꾸고, 그 청크를 보는 플레이어에게 바이옴을 다시 보낸다(/fillbiome 과 같은 경로).
     * 청크가 로드돼 있지 않으면 false. 모르는 바이옴 키면 IllegalArgumentException 으로 완료된다.
     */
    default CompletableFuture<Boolean> setBiome(BlockPos pos, String biome) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("setBiome"));
    }

    /** {@link #biomeAt} 의 동기 버전이다. 그 칸을 가진 region 스레드에서만 된다(아니면 ThreadOwnershipException). 높이 밖은 끝 칸으로 죈다. 청크가 없으면 empty. */
    default Optional<String> biomeNow(BlockPos pos) { throw new UnsupportedOperationException("biomeNow"); }

    /**
     * 그 칸이 든 4×4×4 바이옴 칸 하나를 바꾸는 동기 버전이다. 그 칸을 가진 region 스레드에서만 된다(아니면 ThreadOwnershipException). 높이 밖은 끝 칸으로 죈다.
     * 클라이언트에 다시 보내지 않는다(Paper CraftWorld.setBiome 과 같다). 모르는 키는 IllegalArgumentException, 청크가 없으면 false.
     */
    default boolean setBiomeNow(BlockPos pos, String biome) { throw new UnsupportedOperationException("setBiomeNow"); }

    /**
     * 가장 가까운 바이옴(바닐라 BiomeSource.findClosestBiome3d — /locate biome 과 같은 검색). 출발점 (x, y, z), 반경 radius 칸, 가로·세로 표본 간격.
     * 바이옴은 키 집합으로 준다. 어느 스레드에서 불러도 된다(청크를 읽지 않는다, 바이옴 원천만 훑는다 — 반경이 크면 오래 걸린다). 못 찾으면 empty.
     */
    default Optional<BiomeFound> locateBiomeNow(int x, int y, int z, int radius, int horizontalInterval, int verticalInterval, java.util.Set<String> biomes) {
        throw new UnsupportedOperationException("locateBiomeNow");
    }

    /**
     * 가장 가까운 구조물(바닐라 ChunkGenerator.findNearestMapStructure — /locate structure·탐험 지도와 같은 검색). radius 는 청크,
     * findUnexplored 면 이미 찾아 둔 시작점은 건너뛴다(바닐라 skipKnownStructures). 어느 스레드에서 불러도 된다. 못 찾거나 구조물을 만들지 않는 월드면 empty.
     */
    default Optional<StructureFound> locateStructureNow(int x, int y, int z, int radius, boolean findUnexplored, java.util.List<String> structures) {
        throw new UnsupportedOperationException("locateStructureNow");
    }

    // ------------------------------------------------------------------ 소리·입자

    /**
     * 그 지점에서 소리를 낸다(바닐라 Level.playSeededSound): 이 차원 접속자 중 크기에 따른 거리(크기 1 이하 16칸, 넘으면 16×크기) 안에 있는 사람에게 들린다.
     * seed 는 소리 변형을 고르는 클라이언트 난수 씨앗. 아무 스레드.
     */
    default void playSound(org.domi.furnace.api.audience.Sound sound, double x, double y, double z, long seed) {
        throw new UnsupportedOperationException("playSound");
    }

    /**
     * 제외할 플레이어가 있는 소리(바닐라 ServerLevel.playSeededSound(except, …) → PlayerList.broadcast): 이 차원 접속자 중 거리 제곱 &lt; range² 인 사람.
     * except 는 받지 않고, CraftBukkit 처럼 except 를 못 보는(숨긴) 플레이어도 받지 않는다. range 는 소리의 SoundEvent.getRange(크기). 아무 스레드.
     */
    default void playSound(org.domi.furnace.api.audience.Sound sound, double x, double y, double z, long seed, double range,
                           org.domi.furnace.api.entity.Player except) {
        throw new UnsupportedOperationException("playSound");
    }

    /** 씨앗을 서버 난수로 정한다. */
    default void playSound(org.domi.furnace.api.audience.Sound sound, double x, double y, double z) {
        playSound(sound, x, y, z, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    /**
     * 엔티티에 붙어 따라 움직이는 소리(sound_entity). 그 엔티티를 화면에 보고 있는 사람과, 엔티티가 플레이어면 그 자신에게 보낸다
     * (Paper World#playSound(Entity, …) 와 같다). 엔티티가 이 월드에 없으면 아무 일도 없다. 아무 스레드.
     */
    default void playSound(org.domi.furnace.api.audience.Sound sound, org.domi.furnace.api.entity.Entity entity, long seed) {
        throw new UnsupportedOperationException("playSound");
    }

    /**
     * 입자를 낸다(바닐라 ServerLevel.sendParticles): receivers(null 이면 이 차원 접속자 모두) 중 칸 가운데가 그 지점에서 32칸(force 면 512칸)
     * 미만인 사람에게 한 패킷을 보낸다. 퍼짐·속도는 float 로 줄여 싣는다. 모르는 입자 종류면 IllegalArgumentException. 아무 스레드.
     */
    default void spawnParticle(ParticleEffect particle, java.util.Collection<? extends org.domi.furnace.api.entity.Player> receivers,
                               double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double speed, boolean force) {
        throw new UnsupportedOperationException("spawnParticle");
    }

    // ------------------------------------------------------------------ region 정보

    /**
     * 그 청크를 가진 region 의 관측 사본. 그 청크의 구역이 어느 region 에도 속하지 않으면 empty. 아무 스레드.
     * 값은 잰 순간의 것이다(region 은 합쳐지거나 나뉜다).
     */
    default java.util.Optional<RegionInfo> regionAt(int chunkX, int chunkZ) { return java.util.Optional.empty(); }

    default java.util.Optional<RegionInfo> regionAt(BlockPos pos) { return regionAt(pos.chunkX(), pos.chunkZ()); }

    /** 이 차원의 살아 있는 region 모두(id 순). */
    default List<RegionInfo> regions() { return List.of(); }

    // ------------------------------------------------------------------ 스폰 정책·엔티티 수

    /** 이 월드의 자연 스폰 정책(기본은 바닐라 상수이며, 바꾸지 않으면 스폰 루프는 바닐라 그대로다). 아무 스레드. */
    default SpawnPolicy spawnPolicy() { throw new UnsupportedOperationException("spawnPolicy"); }

    /**
     * 지금 로드된 청크 전체의 엔티티 수(플레이어 포함). region 마다 자기 청크를 세어 합친다. 그래서 서로 다른
     * 틱 순간의 값이 섞일 수 있다. 로드되지 않은 청크의 엔티티는 세지 않는다.
     */
    default CompletableFuture<EntityCounts> entityCounts() {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("entityCounts"));
    }

    /**
     * {틱 받는 청크 수, 그 청크들의 블록 엔티티 수, 블록 엔티티 틱 목록 크기}(Paper getChunkCount·getTileEntityCount·getTickableTileEntityCount).
     * region 마다 자기 몫을 세어 합친다(틱 순간이 섞일 수 있다).
     */
    default CompletableFuture<int[]> blockEntityCounts() {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("blockEntityCounts"));
    }

    /**
     * 게임 이벤트(진동 등)를 그 칸 가운데에서 보낸다(Paper CraftWorld#sendGameEvent = ServerLevel.gameEvent(entity, event, pos)).
     * eventKey 는 "minecraft:..." 키, source 는 원인 엔티티의 uuid(없으면 null). 그 칸의 청크가 로드돼 있지 않으면 아무 일도 없다. 아무 스레드.
     */
    default CompletableFuture<Void> sendGameEvent(String eventKey, BlockPos pos, java.util.UUID source) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("sendGameEvent"));
    }

    // ------------------------------------------------------------------ 마을·POI·습격

    /**
     * 그 칸이 마을 안인가(바닐라 isVillage. 점유된 마을 POI 가 든 구역에서 구역 1칸 이내). 그 칸을 가진 region 이 올려 둔 청크만 본다.
     * 청크가 로드돼 있지 않으면 false.
     */
    default CompletableFuture<Boolean> isVillage(BlockPos pos) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("isVillage"));
    }

    /**
     * 그 칸이 든 구역에서 마을 중심 구역까지의 구역(16칸) 거리(0 = 마을 중심 구역, 최대 6 이고 더 멀면 7). 청크가 로드돼 있지 않으면 7.
     */
    default CompletableFuture<Integer> sectionsToVillage(BlockPos pos) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("sectionsToVillage"));
    }

    /**
     * center 에서 radius(칸, 구 모양 거리 안) 안의 POI. types 가 비어 있으면 모든 종류(키: minecraft:home …). 가까운 순.
     * 그 칸을 가진 region 이 올려 둔 청크만 본다(다른 region 청크의 POI 는 빠진다). radius 는 0..128.
     */
    default CompletableFuture<java.util.List<PointOfInterest>> pointsOfInterest(BlockPos center, int radius, java.util.Set<String> types, PoiOccupancy occupancy) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("pointsOfInterest"));
    }

    default CompletableFuture<java.util.List<PointOfInterest>> pointsOfInterest(BlockPos center, int radius) {
        return pointsOfInterest(center, radius, java.util.Set.of(), PoiOccupancy.ANY);
    }

    /** 지금 올라와 있는 활성 습격 전부(번호 순). 중심 청크가 내려가 쉬는 습격은 빠진다. */
    default CompletableFuture<java.util.List<RaidInfo>> raids() {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("raids"));
    }

    /** 그 칸 가까이(바닐라 96칸 안)의 활성 습격 중 중심이 가장 가까운 것. 없으면 empty. 그 칸을 가진 region 의 습격만 본다. */
    default CompletableFuture<Optional<RaidInfo>> raidAt(BlockPos pos) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("raidAt"));
    }

    /**
     * 그 청크가 참조하는 구조물 시작점 전체(바닐라 StructureManager.startsForStructure, 참조 순서). 그 청크와 시작 청크가 모두 이 스레드가 소유한 로드된
     * 청크일 때만 값이 있고, 하나라도 아니면 empty(아니면 ThreadOwnershipException: 그 청크 소유 스레드가 아님). 불러 와야 하면 {@link #structureStarts}.
     */
    default Optional<java.util.List<StructureStartInfo>> structureStartsNow(int chunkX, int chunkZ) {
        throw new UnsupportedOperationException("structureStartsNow");
    }

    /** {@link #structureStartsNow} 와 같은데, 필요한 청크를 모두 생성해서 불러 온 뒤 각 소유 스레드에서 읽는다(바닐라 STRUCTURE_STARTS 단계까지). */
    default CompletableFuture<java.util.List<StructureStartInfo>> structureStarts(int chunkX, int chunkZ) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("structureStarts"));
    }

    /** 그 청크가 시작점인 구조물의 영속 데이터(청크 structures 의 시작점 BukkitValues)를 그 청크 소유 스레드에서 곧바로 고친다. 그 시작점이 없으면 false. */
    default boolean editStructurePersistentDataNow(int startChunkX, int startChunkZ, String structure,
                                                   java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        throw new UnsupportedOperationException("editStructurePersistentDataNow");
    }

    /** Paper Chunk#getTileEntities 의 칸 목록: 그 청크(로드됨)의 블록 엔티티 칸. 로드되지 않았으면 비어 있다. 소유 스레드가 아니면 ThreadOwnershipException. */
    default java.util.Optional<java.util.List<BlockPos>> blockEntityPositionsNow(int chunkX, int chunkZ) {
        throw new UnsupportedOperationException("blockEntityPositionsNow");
    }

    /** Paper CraftWorld#unloadChunk: 로드된 청크를 지금 내린다(항상 저장 — Paper 와 같다). 구독자·티켓·플레이어 시야가 붙잡고 있으면 false, 이미 없으면 true. 청크 소유 스레드에서. */
    default boolean unloadChunkNow(int chunkX, int chunkZ) {
        throw new UnsupportedOperationException("unloadChunkNow");
    }

    /** Paper World#getPersistentDataContainer 의 살아 있는 쪽: 월드 PDC 를 어느 스레드에서든 고친다(오버월드·추가 월드는 level.dat BukkitValues 로 저장). */
    default void editWorldPersistentData(java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        throw new UnsupportedOperationException("editWorldPersistentData");
    }

    /** Paper Chunk#getPersistentDataContainer 의 살아 있는 쪽: 그 청크(로드됨)의 ChunkBukkitValues 를 지금 스레드에서 고친다. 소유 스레드가 아니면 ThreadOwnershipException, 로드되지 않았으면 false. */
    default boolean editChunkPersistentDataNow(int chunkX, int chunkZ, java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        throw new UnsupportedOperationException("editChunkPersistentDataNow");
    }

    /** {@link #editStructurePersistentDataNow} 를 그 청크 소유 스레드에서 돌린다(로드된 청크만). */
    default CompletableFuture<Boolean> editStructurePersistentData(int startChunkX, int startChunkZ, String structure,
                                                                   java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("editStructurePersistentData"));
    }

    /**
     * 탐험 지도 한 장(Paper Server.createExplorerMap): 새 지도(위치 추적·무제한 추적, 중심 x,z, 배율 scale 0..4)에 바이옴 미리보기를 그리고
     * decoration(예: "monument", "mansion")으로 그 자리에 "+" 표식을 붙인다. 아무 스레드. 이 월드에 생성기가 없으면(평지) IllegalStateException,
     * 모르는 표식이면 IllegalArgumentException.
     */
    default org.domi.furnace.api.item.ItemStack createExplorerMapNow(int x, int z, int scale, String decoration) {
        throw new UnsupportedOperationException("createExplorerMapNow");
    }

    /** 멈췄거나 끝난 것까지 포함한(바닐라 Raids.raidMap 전부) 습격 전부, 번호 순. 중심 청크가 내려가 쉬는 습격은 빠진다. */
    default CompletableFuture<java.util.List<RaidInfo>> allRaids() {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("allRaids"));
    }

    /** 그 칸에서 거리(칸) radius 안의 활성 습격 중 중심이 가장 가까운 것(바닐라 Raids.getNearbyRaid). 그 칸을 가진 region 의 습격만 본다. */
    default CompletableFuture<Optional<RaidInfo>> raidNear(BlockPos pos, int radius) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("raidNear"));
    }

    /** 그 번호의 습격을 멈춘다(바닐라 Raid.stop. 보스바가 사라지고 습격자는 남는다). 멈췄으면 true, 모르는 번호면 false. */
    default CompletableFuture<Boolean> stopRaid(int id) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("stopRaid"));
    }

    /**
     * 그 번호의 습격을 곧바로 읽고 고친다(Paper CraftRaid 가 쓴다). center 는 알고 있는 중심(그 청크를 가진 region 이 습격을 든다).
     * 그 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException). 그 자리에 그 번호의 습격이 없으면 false. 접근 객체는 콜백 안에서만 쓴다.
     */
    default boolean editRaidNow(BlockPos center, int id, java.util.function.Consumer<RaidAccess> edit) {
        throw new UnsupportedOperationException("editRaidNow");
    }

    /** {@link #editRaidNow} 를 그 칸을 가진 region 스레드에서 돌린다. center 에 없으면 모든 region 에서 그 번호를 찾는다. 없으면 false. */
    default CompletableFuture<Boolean> editRaid(BlockPos center, int id, java.util.function.Consumer<RaidAccess> edit) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("editRaid"));
    }

    /** region 번호로(같은 차원 안에서 유일). 없거나 그새 합쳐져 사라졌으면 empty. */
    default java.util.Optional<RegionInfo> region(int id) {
        for (RegionInfo r : regions()) if (r.id() == id) return java.util.Optional.of(r);
        return java.util.Optional.empty();
    }

    /**
     * 그 청크를 가진 region 의 최근 5초 TPS(초당 게임 틱 수). region 이 없거나 막 생겨 아직 잴 수 없으면 empty.
     * 값은 그 region 의 목표({@code /tick rate}, 기본 20)를 넘을 수 있다(/tick sprint 중). 아무 스레드.
     */
    default java.util.OptionalDouble tpsAt(int chunkX, int chunkZ) {
        return regionAt(chunkX, chunkZ).filter(r -> !Double.isNaN(r.tps())).map(r -> java.util.OptionalDouble.of(r.tps()))
                .orElse(java.util.OptionalDouble.empty());
    }

    default java.util.OptionalDouble tpsAt(BlockPos pos) { return tpsAt(pos.chunkX(), pos.chunkZ()); }

    // ------------------------------------------------------------------ 블록 엔티티 NBT (/data block 과 같은 의미)

    /**
     * 그 칸 블록 엔티티(상자·표지판·생성기·신호기 …)의 NBT 사본(/data get block 과 같은 내용 — x·y·z·id·components 포함).
     * 그 칸을 가진 region 스레드에서 읽는다. 로드되지 않았거나 블록 엔티티가 없으면 empty(청크를 만들지 않는다).
     */
    CompletableFuture<Optional<NbtCompound>> blockEntityNbt(BlockPos pos);

    /**
     * 그 칸을 가진 region 스레드에서 블록 엔티티 NBT 를 읽어 edit 로 고치고, 바뀌었으면 다시 싣는다(/data modify·merge block 과 같은 경로로,
     * 바닐라 loadWithComponents, setChanged, 클라이언트 갱신 순서다). 바뀌었으면 true, 그대로거나 블록 엔티티가 없거나 로드되지 않았으면 false.
     * 위치 키(x·y·z)를 바꿔도 블록 엔티티는 옮겨지지 않는다(바닐라와 같다).
     */
    CompletableFuture<Boolean> editBlockEntityNbt(BlockPos pos, java.util.function.Consumer<NbtCompound> edit);

    /**
     * {@link #blockEntityNbt} 의 소유 스레드 버전이다. 그 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException).
     * 로드되지 않았거나 블록 엔티티가 없으면 empty.
     */
    default Optional<NbtCompound> blockEntityNbtNow(BlockPos pos) { throw new UnsupportedOperationException("blockEntityNbtNow"); }

    /** 이 월드에 드래곤 전투가 있는지(엔드, 전투 데이터가 실렸고 중앙 주인이 만들었을 때). */
    default boolean hasDragonFight() { throw new UnsupportedOperationException("hasDragonFight"); }

    /**
     * 드래곤 전투를 소유 스레드(엔드 (0,0) 청크 주인 region)에서 연다. 전투가 없으면 false. 그 스레드가 아니면 ThreadOwnershipException.
     */
    default boolean editDragonFightNow(java.util.function.Consumer<DragonFightAccess> edit) { throw new UnsupportedOperationException("editDragonFightNow"); }

    /** {@link #editDragonFightNow} 를 그 스레드로 예약한다. 전투가 없으면 false 로 끝난다. */
    default CompletableFuture<Boolean> editDragonFight(java.util.function.Consumer<DragonFightAccess> edit) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("editDragonFight"));
    }

    /**
     * 그 칸 둘레에 스폰을 일으키는 살아 있는 플레이어가 range 안에 있는지(바닐라 BaseSpawner.isNearPlayer — Paper 스포너 블록 상태 isActivated).
     * 그 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException). 로드되지 않았으면 false.
     */
    default boolean spawnerActivatedNow(BlockPos pos, int requiredPlayerRange) { throw new UnsupportedOperationException("spawnerActivatedNow"); }

    /**
     * 스포너 블록 상태 사본(Paper CraftCreatureSpawner)에 바닐라 스포너 동작을 이 월드·칸으로 돌린다: nextEntity 가 null 이면 resetTimer(delay — 레벨 난수,
     * 블록 이벤트 1), 아니면 다음 스폰 데이터를 그 엔티티로. 다음 데이터가 바뀌면 진짜 칸도 갱신을 다시 보낸다(Paper 와 같다). 사본의 스포너 키를 돌려준다.
     * 그 칸을 가진 region 스레드에서만. 로드되지 않았으면 사본 그대로.
     */
    default NbtCompound spawnerSnapshotNow(BlockPos pos, NbtCompound snapshot, NbtCompound nextEntity) { throw new UnsupportedOperationException("spawnerSnapshotNow"); }

    /** 종의 지금 값 {흔들림 0/1, 흔들림 틱, 공명 0/1}(Paper CraftBell 스냅숏 읽기). 종이 아니면 비어 있다. 소유 region 스레드에서. */
    default Optional<int[]> bellStateNow(BlockPos pos) { throw new UnsupportedOperationException("bellStateNow"); }

    /** Paper CraftBell#ring: BellBlock.attemptToRing. face 는 north/south/east/west/up/down, null 이면 종이 보는 쪽. sourceEntityId 가 음수면 원인 엔티티 없음. 종이 없으면 false. */
    default boolean ringBellNow(BlockPos pos, int sourceEntityId, String face) { throw new UnsupportedOperationException("ringBellNow"); }

    /** Paper CraftJukebox#isPlaying: 음반 재생 중인가. 주크박스가 없으면 비어 있다. 소유 region 스레드에서. */
    default Optional<Boolean> jukeboxPlayingNow(BlockPos pos) { throw new UnsupportedOperationException("jukeboxPlayingNow"); }

    /** Paper CraftJukebox#startPlaying: 음반이 있고 재생 중이 아니면 노래를 틀고 true(노래가 아닌 음반이어도 true). 아니면 false. */
    default boolean jukeboxStartNow(BlockPos pos) { throw new UnsupportedOperationException("jukeboxStartNow"); }

    /** Paper CraftJukebox#stopPlaying: 재생을 멈춘다(음반은 그대로). 주크박스가 없으면 아무 일도 없다. */
    default void jukeboxStopNow(BlockPos pos) { throw new UnsupportedOperationException("jukeboxStopNow"); }

    /** Paper 1.20.1 CraftJukebox#update 의 마무리: 음반이 있으면 트는 신호(1010), 없으면 멈추는 신호(1011)를 주변에 보낸다. 재생 상태는 적힌 NBT 그대로다. */
    default void jukeboxRefreshNow(BlockPos pos) { throw new UnsupportedOperationException("jukeboxRefreshNow"); }

    /** Paper CraftJukebox#eject: 음반이 있으면 칸 위로 내보내고 true. */
    default boolean jukeboxEjectNow(BlockPos pos) { throw new UnsupportedOperationException("jukeboxEjectNow"); }

    /** 상자·통·엔더 상자·셜커 상자의 플러그인 열림 표시(Paper Lidded#isOpen). 그런 블록 엔티티가 아니면 비어 있다. 소유 region 스레드에서. */
    default Optional<Boolean> lidOpenNow(BlockPos pos) { throw new UnsupportedOperationException("lidOpenNow"); }

    /** Paper Lidded#open/close: 소리·열림 상태를 내고 표시를 바꾼다. 그런 블록 엔티티가 없으면 false. 소유 region 스레드에서. */
    default boolean setLidOpenNow(BlockPos pos, boolean open) { throw new UnsupportedOperationException("setLidOpenNow"); }

    /** 벌집·벌통의 벌을 모두 내보낸다(Paper CraftBeehive#releaseEntities: releaseBees(state, BEE_RELEASED, force=true) — 밤·비여도). 나온 벌의 UUID. 그 칸이 벌집이 아니면 비어 있다. 소유 region 스레드에서. */
    default Optional<java.util.List<java.util.UUID>> beehiveReleaseNow(BlockPos pos) { throw new UnsupportedOperationException("beehiveReleaseNow"); }

    /** 벌집·벌통이 연기(켜진 모닥불이 아래 5칸 안)로 진정 상태인가(Paper Beehive#isSedated). 그 칸이 벌집이 아니면 비어 있다. 소유 region 스레드에서. */
    default Optional<Boolean> beehiveSedatedNow(BlockPos pos) { throw new UnsupportedOperationException("beehiveSedatedNow"); }

    /** 청크 한 개의 읽기 전용 사본(Paper Chunk#getChunkSnapshot). 로드되지 않았으면 비어 있다. 소유 region 스레드에서. */
    default Optional<ChunkCapture> chunkCaptureNow(int chunkX, int chunkZ, boolean includeLight) { throw new UnsupportedOperationException("chunkCaptureNow"); }

    /**
     * 빈 청크 사본(Paper World#getEmptyChunkSnapshot): 블록은 모두 공기, 하늘빛은 하늘이 있는 차원이면 15·아니면 0, 블록빛 0, 높이는 minY - 1.
     * includeBiome 이면 생성기가 그 칸에 정하는 바이옴(아니면 plains 하나). 청크를 불러오지 않으며 아무 스레드.
     */
    default ChunkCapture emptyChunkCapture(int chunkX, int chunkZ, boolean includeBiome) { throw new UnsupportedOperationException("emptyChunkCapture"); }

    /**
     * 소유 스레드에서 블록 엔티티 NBT 를 통째로 싣는다(/data 쓰기와 같은 길로 loadWithComponents, setChanged, 클라이언트 갱신 순서이며, 위치 키는 그 칸으로 맞춘다).
     * 블록 엔티티가 없거나 로드되지 않았으면 false. 그 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException).
     */
    default boolean setBlockEntityNbtNow(BlockPos pos, NbtCompound nbt) { throw new UnsupportedOperationException("setBlockEntityNbtNow"); }

    /**
     * 그 칸 블록 엔티티의 플러그인 영속 데이터(저장 위치는 Paper 와 같은 블록 엔티티 NBT 의 PublicBukkitValues 이며 클라이언트로는 안 나간다)를
     * 소유 region 스레드에서 곧바로 고친다. 컨테이너는 콜백 안에서만 쓴다. 나머지 블록 엔티티 필드는 건드리지 않고(전체 NBT 를 다시 싣지 않음)
     * 블록 엔티티를 바뀜으로 표시한다. 로드되지 않았거나 블록 엔티티가 없으면 false. 그 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException).
     */
    default boolean editBlockEntityPersistentDataNow(BlockPos pos, java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        throw new UnsupportedOperationException("editBlockEntityPersistentDataNow");
    }

    /** {@link #editBlockEntityPersistentDataNow} 를 그 칸을 가진 region 스레드에서 돌린다. 블록 엔티티가 없거나 로드되지 않았으면 false. */
    default CompletableFuture<Boolean> editBlockEntityPersistentData(BlockPos pos, java.util.function.Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        throw new UnsupportedOperationException("editBlockEntityPersistentData");
    }

    /**
     * 그 칸 표지판의 글 편집 화면을 그 플레이어에게 연다(Paper Player.openSign). 편집을 허락할 사람으로 그 플레이어를 적고
     * 블록 갱신 + open_sign_editor 를 보낸다. 칸을 가진 region 스레드에서 돈다. 표지판이 없거나 로드되지 않았거나 플레이어가 접속 중이 아니면 false.
     */
    default CompletableFuture<Boolean> openSignEditor(BlockPos pos, boolean front, java.util.UUID player) {
        throw new UnsupportedOperationException("openSignEditor");
    }

    /** patch 를 합친다(/data merge block). 바뀌었으면 true. */
    default CompletableFuture<Boolean> mergeBlockEntityNbt(BlockPos pos, NbtCompound patch) {
        NbtCompound p = patch.copy();
        return editBlockEntityNbt(pos, n -> n.merge(p));
    }

    // ---- 시간·날씨·스폰·폴더(T-141). 바꾸기는 그 월드에만 듣는다(Paper 와 같다). 추가 월드는 자기 level.dat 에 저장한다.
    // 네더·엔드는 바닐라처럼 오버월드와 값을 함께 쓰다가, 플러그인이 한 월드만 바꾸면 그때부터 따로 흐른다(주 level.dat 에 저장).
    // 읽기·쓰기 모두 아무 스레드.

    /** 하루 시각(바닐라 Level.getDayTime, 24000 을 넘어 계속 는다). */
    default long dayTime() { throw new UnsupportedOperationException("dayTime"); }

    /** 하루 시각을 바꾸고 이 월드의 접속자에게 곧바로 알린다(Paper CraftWorld#setFullTime). 바꿀 수 없는 월드면 false. */
    default boolean setDayTime(long time) { throw new UnsupportedOperationException("setDayTime"); }

    /** 월드가 흐른 틱(바닐라 Level.getGameTime). */
    default long gameTime() { throw new UnsupportedOperationException("gameTime"); }

    /** 이 월드가 자기 시계를 가졌는가. 오버월드와 시간·날씨를 함께 쓰는 네더·엔드만 false(그 월드의 시간·날씨를 바꾸면 true 가 된다). */
    default boolean ownsClock() { return true; }

    /** level.dat 의 생성기가 평지(또는 빈 월드)인가(바닐라 isFlatWorld). 클라이언트의 지평선·안개가 달라진다. 불변. */
    default boolean isFlat() { return false; }

    /** 이 월드를 만들 때 준 바이옴 공급자(T-210, {@link WorldCreator.Builder#biomeProvider}). 없으면 null. 불변. */
    default org.domi.furnace.api.worldgen.BiomeProvider biomeProvider() { return null; }

    /** 이 월드를 만들 때 단 월드젠 훅 객체(T-217, {@link WorldCreator.Builder#generationHooksObject}). 없으면 null. 불변. */
    default org.domi.furnace.api.worldgen.ChunkGenerationHooks generationHooksObject() { return null; }

    /**
     * 이 월드의 장식 단계 끝(바닐라 장식과 월드젠 훅의 decorate 뒤)에 도는 일을 단다(T-217 — Bukkit World#getPopulators 와 같은 자리).
     * 생성기와 무관하게 모든 월드에서 돌고, 바닐라 장식을 끈 청크에서도 돈다. 디버그 월드는 장식 단계가 없어 돌지 않는다(바닐라와 같다).
     * 단 뒤에 처음 생성되는 청크부터 적용되고, 단 순서대로 돈다. 생성 스레드 여러 개에서 동시에 불린다.
     */
    default void addChunkDecorator(org.domi.furnace.api.worldgen.ChunkDecorator decorator) { throw new UnsupportedOperationException("addChunkDecorator"); }

    /** {@link #addChunkDecorator} 로 단 것을 뗀다. 달려 있었으면 true. */
    default boolean removeChunkDecorator(org.domi.furnace.api.worldgen.ChunkDecorator decorator) { return false; }

    /** level.dat 의 구조물 생성 깃발(바닐라 WorldOptions.generateStructures). 불변. */
    default boolean generatesStructures() { return true; }

    /** 이 월드에서 플레이어끼리 피해를 줄 수 있는가(월드별 pvp. 바꾸지 않았으면 server.properties pvp). */
    default boolean isPvp() { throw new UnsupportedOperationException("isPvp"); }

    /**
     * 폭발을 일으킨다(Paper CraftWorld#createExplosion → ServerLevel.explode). 중심 칸을 가진 region 스레드에서만 된다(아니면 ThreadOwnershipException).
     * 플러그인이 EntityExplodeEvent/BlockExplodeEvent 를 취소하지 않았으면 true. source 는 null 이거나 이 월드의 엔티티·플레이어.
     * excludeSource 가 false 면 원인 엔티티도 피해를 받는다.
     */
    default boolean createExplosionNow(org.domi.furnace.api.entity.Entity source, double x, double y, double z, float power, boolean fire,
                                       ExplosionInteraction interaction, boolean excludeSource) { throw new UnsupportedOperationException("createExplosionNow"); }

    /**
     * {@link #createExplosionNow} 과 같되 규칙 덮어쓰기({@link ExplosionRules})를 받고 터진 칸·밀린 플레이어를 돌려준다. 폭발 패킷도 보낸다.
     * 중심 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException).
     */
    default ExplosionOutcome explodeNow(ExplosionSpec spec) { throw new UnsupportedOperationException("explodeNow"); }

    /** 비 세기 0..1(틱 사이 보간 전, 하늘빛 없는 차원은 0). 아무 스레드. */
    default float rainStrength() { throw new UnsupportedOperationException("rainStrength"); }

    /** 천둥 세기 0..1(보간 전, 비 세기를 곱하지 않은 값, 하늘빛 없는 차원은 0). 아무 스레드. */
    default float thunderStrength() { throw new UnsupportedOperationException("thunderStrength"); }

    /** 이 월드의 pvp 를 켜거나 끈다(저장되지 않는다. 플러그인이 켤 때마다 건다). 아무 스레드. */
    default void setPvp(boolean on) { throw new UnsupportedOperationException("setPvp"); }

    /** 그 종류의 자연 스폰 주기(틱). 바꾸지 않았으면 바닐라·Paper 기본(동물 400, 나머지 1). 0 이면 새로 스폰되지 않는다. MISC 는 IllegalArgumentException. */
    default long spawnIntervalTicks(org.domi.furnace.api.worldgen.SpawnCategory category) { throw new UnsupportedOperationException("spawnIntervalTicks"); }

    /** 주기를 바꾼다(Paper 처럼 음수도 그대로 쓴다). 저장되지 않는다. 아무 스레드. */
    default void setSpawnIntervalTicks(org.domi.furnace.api.worldgen.SpawnCategory category, long ticks) { throw new UnsupportedOperationException("setSpawnIntervalTicks"); }

    /** 바꾼 주기를 지우고 기본으로 돌린다. */
    default void resetSpawnIntervalTicks(org.domi.furnace.api.worldgen.SpawnCategory category) { throw new UnsupportedOperationException("resetSpawnIntervalTicks"); }

    /** 허공 피해가 켜져 있는가(Paper 기본 켜짐). 꺼지면 최소 높이 아래 엔티티가 피해도 제거도 받지 않는다. */
    default boolean isVoidDamageEnabled() { throw new UnsupportedOperationException("isVoidDamageEnabled"); }

    default void setVoidDamageEnabled(boolean on) { throw new UnsupportedOperationException("setVoidDamageEnabled"); }

    /** 허공 피해량(생물이 받는 out_of_world 피해, 기본 4.0). */
    default float voidDamageAmount() { throw new UnsupportedOperationException("voidDamageAmount"); }

    default void setVoidDamageAmount(float amount) { throw new UnsupportedOperationException("setVoidDamageAmount"); }

    /** 최소 건축 높이에 더하는 허공 높이 오프셋(기본 -64). */
    default double voidDamageMinBuildHeightOffset() { throw new UnsupportedOperationException("voidDamageMinBuildHeightOffset"); }

    default void setVoidDamageMinBuildHeightOffset(double offset) { throw new UnsupportedOperationException("setVoidDamageMinBuildHeightOffset"); }

    /** 이 월드에서 동물이 자연 스폰되는가(바꾸지 않았으면 server.properties spawn-animals). */
    default boolean allowsAnimalSpawns() { throw new UnsupportedOperationException("allowsAnimalSpawns"); }

    /** 이 월드에서 몬스터가 자연 스폰되는가(바꾸지 않았으면 server.properties spawn-monsters). */
    default boolean allowsMonsterSpawns() { throw new UnsupportedOperationException("allowsMonsterSpawns"); }

    /** 이 월드의 몬스터·동물 자연 스폰을 켜거나 끈다(이미 있는 몹은 그대로. 저장되지 않는다). 아무 스레드. */
    default void setSpawnFlags(boolean monsters, boolean animals) { throw new UnsupportedOperationException("setSpawnFlags"); }

    /** 하드코어 월드인가(level.dat hardcore. 추가 월드는 주 월드 값을 따른다). */
    default boolean isHardcore() { return false; }

    /** 이 월드의 hardcore 를 바꾼다(Paper CraftWorld#setHardcore — level.dat 설정만, 난이도·접속 중 플레이어는 그대로). 아무 스레드. */
    default void setHardcore(boolean hardcore) { throw new UnsupportedOperationException("setHardcore"); }

    /** 날씨 상태(level.dat 의 raining·thundering·rainTime·thunderTime·clearWeatherTime). */
    default WeatherState weather() { throw new UnsupportedOperationException("weather"); }

    /** 비 깃발·남은 틱들을 바꾼다(null 인 칸은 그대로). 다음 전역 틱의 날씨 순환이 이어받는다. 바꿀 수 없는 월드면 false. */
    default boolean setWeather(Boolean raining, Boolean thundering, Integer rainTime, Integer thunderTime, Integer clearWeatherTime) {
        throw new UnsupportedOperationException("setWeather");
    }

    /** 월드 스폰(바닐라 공유 스폰: 블록 좌표와 바라보는 각도). */
    default Location spawnLocation() { throw new UnsupportedOperationException("spawnLocation"); }

    /**
     * 월드 스폰을 바꾼다(바닐라 ServerLevel.setDefaultSpawnPos: 스폰 청크 티켓을 옮기고 모든 접속자에게 알린다). 이 월드만 바뀐다 — 오버월드를
     * 바꾸면 자기 스폰을 받은 적 없는 네더·엔드는 따라간다(바닐라 DerivedLevelData).
     */
    default boolean setSpawnLocation(int x, int y, int z, float angle) { throw new UnsupportedOperationException("setSpawnLocation"); }

    /** 이 차원의 저장 폴더(오버월드 환경은 월드 폴더, 네더 환경은 그 아래 DIM-1, 엔드 환경은 DIM1). */
    default java.nio.file.Path folder() { throw new UnsupportedOperationException("folder"); }

    /**
     * 이 월드의 레벨 폴더(level.dat 이 있는 곳 — CraftBukkit 의 월드 저장 손잡이 levelDirectory). 월드마다 따로이며 이름은
     * world, world_nether, world_the_end, 추가 월드는 그 이름이다(네더 청크는 그 아래 DIM-1). 아무 스레드.
     */
    default java.nio.file.Path levelFolder() { throw new UnsupportedOperationException("levelFolder"); }

    /**
     * 이 월드의 모든 엔티티(플레이어 포함) 핸들 스냅숏이다. 아무 스레드. 서버의 엔티티 색인(동시 맵)을 읽을 뿐이라 region 상태를 건드리지 않는다.
     * 핸들로 상태를 읽고 쓰는 것은 여느 때처럼 소유 스레드 규칙을 따른다.
     */
    default List<Entity> entitiesSnapshot() { throw new UnsupportedOperationException("entitiesSnapshot"); }

    /**
     * 그 청크 안(블록 좌표 기준)에 있는 살아 있는 엔티티와 플레이어(Paper Chunk#getEntities — isValid 로 거름). 그 청크를 가진 region 스레드 전용
     * (전역 스레드의 region 빌림 구간 포함), 아니면 ThreadOwnershipException.
     */
    default List<Entity> entitiesInChunkNow(int chunkX, int chunkZ) { throw new UnsupportedOperationException("entitiesInChunkNow"); }

    /** 그 칸의 밝기. 하늘빛(지금 하늘 어두움을 뺀 값)과 블록빛 중 큰 값(바닐라 getMaxLocalRawBrightness). 소유 스레드 전용. 청크가 없으면 IllegalStateException. */
    default int lightLevelNow(BlockPos pos) { throw new UnsupportedOperationException("lightLevelNow"); }

    /** 그 칸의 하늘빛(0..15, 낮밤 무관). 소유 스레드 전용. */
    default int skyLightNow(BlockPos pos) { throw new UnsupportedOperationException("skyLightNow"); }

    /** 그 칸의 블록빛(0..15). 소유 스레드 전용. */
    default int blockLightNow(BlockPos pos) { throw new UnsupportedOperationException("blockLightNow"); }

    // ---- 레드스톤(바닐라 SignalGetter). 소유 스레드 전용, 청크가 없으면 IllegalStateException.

    /** 여섯 이웃이 이 칸으로 내는 직접 신호의 최댓값(바닐라 getDirectSignalTo). */
    default int directSignalToNow(BlockPos pos) { throw new UnsupportedOperationException("directSignalToNow"); }

    /** 그 칸이 dir 쪽으로 내는 신호(전도체면 직접 신호 최댓값과 견준다 — 바닐라 getSignal(pos, dir)). */
    default int signalNow(BlockPos pos, Direction dir) { throw new UnsupportedOperationException("signalNow"); }

    /** 여섯 이웃 중 하나라도 이 칸 쪽으로 신호를 내는가(바닐라 hasNeighborSignal). */
    default boolean hasNeighborSignalNow(BlockPos pos) { throw new UnsupportedOperationException("hasNeighborSignalNow"); }

    // ---- 블록 질의(Paper CraftBlock). 소유 스레드 전용, 청크가 없으면 IllegalStateException.

    /**
     * 그 칸 블록의 모양 상자(칸 원점 기준 minX,minY,minZ,maxX,maxY,maxZ 반복). collision 이면 빈 충돌 문맥의 getCollisionShape(level, pos),
     * 아니면 getShape(level, pos)(외곽선). 빈 모양이면 길이 0.
     */
    default double[] blockShapeNow(BlockPos pos, boolean collision) { throw new UnsupportedOperationException("blockShapeNow"); }

    /** 그 플레이어가 이 칸을 한 틱에 부수는 정도(바닐라 BlockState.getDestroyProgress — 손 도구·효과·물속·공중 반영). */
    default float destroyProgressNow(BlockPos pos, org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("destroyProgressNow"); }

    /** data 상태가 이 칸에 버틸 수 있는가(바닐라 BlockState.canSurvive(level, pos)). */
    default boolean canSurviveNow(BlockPos pos, BlockData data) { throw new UnsupportedOperationException("canSurviveNow"); }

    /** 그 칸의 지금 블록 상태로 예약 틱(바닐라 BlockState.tick, 레벨 난수)을 한 번 돌린다. */
    default void blockTickNow(BlockPos pos) { throw new UnsupportedOperationException("blockTickNow"); }

    /** 그 칸의 지금 블록 상태로 무작위 틱(바닐라 BlockState.randomTick, 레벨 난수)을 한 번 돌린다. */
    default void randomTickNow(BlockPos pos) { throw new UnsupportedOperationException("randomTickNow"); }

    /** 그 칸의 지금 유체로 유체 틱(바닐라 FluidState.tick)을 한 번 돌린다. 유체가 없으면 아무 일도 없다. */
    default void fluidTickNow(BlockPos pos) { throw new UnsupportedOperationException("fluidTickNow"); }

    /** 그 칸의 바이옴(바닐라 Level.getBiome(pos) — 확대 지터 포함, {@link #biomeNow} 는 지터 없는 저장 칸). */
    default Optional<String> computedBiomeNow(BlockPos pos) { throw new UnsupportedOperationException("computedBiomeNow"); }

    /**
     * 그 칸을 이 도구로 부수면 나올 드롭(전리품 표를 굴리므로 월드 난수를 쓴다). tool 이 null 이면 도구 검사 없이 빈손으로 굴린다.
     * 도구가 있는데 맞는 도구가 아니면(도구가 필요한 블록) 빈 목록. 소유 스레드 전용.
     */
    default List<org.domi.furnace.api.item.ItemStack> dropsNow(BlockPos pos, org.domi.furnace.api.item.ItemStack tool) {
        throw new UnsupportedOperationException("dropsNow");
    }

    /** {@link #dropsNow(BlockPos, org.domi.furnace.api.item.ItemStack)} 에 전리품 문맥의 엔티티(this_entity)까지. entity 가 null 이면 같다. */
    default List<org.domi.furnace.api.item.ItemStack> dropsNow(BlockPos pos, org.domi.furnace.api.item.ItemStack tool, Entity entity) {
        if (entity == null) return dropsNow(pos, tool);
        throw new UnsupportedOperationException("dropsNow(entity)");
    }

    /**
     * 플레이어 없이 그 칸을 부순다(Paper Block#breakNaturally). 공기(air)가 아니고 도구 조건이 맞으면 드롭을 떨구고, triggerEffect 면 부서짐 효과를,
     * dropExperience 면 경험치를 낸다. 그 뒤 칸을 그 자리 유체(없으면 공기)로 바꾼다. 얼음은 물이 되고 거북알은 하나 줄어든다.
     * 칸을 바꿨고 드롭 조건도 맞았을 때만 true. 소유 스레드 전용, 청크가 없으면 IllegalStateException.
     */
    default boolean applyBoneMealNow(BlockPos pos, String face) {
        throw new UnsupportedOperationException("applyBoneMealNow");
    }

    default boolean breakNaturallyNow(BlockPos pos, org.domi.furnace.api.item.ItemStack tool, boolean triggerEffect, boolean dropExperience) {
        throw new UnsupportedOperationException("breakNaturallyNow");
    }

    /**
     * 지형 생성 configured feature(예: "minecraft:oak") 하나를 pos 에 놓는다(Paper CraftRegionAccessor#generateTree 의 feature place).
     * random 이 feature 난수로 그대로 쓰여 그 Random 의 상태도 나아간다. apply 면 월드에 바로 반영하고(쓰기 flag 는 바닐라와 같다),
     * 아니면 월드를 바꾸지 않고 쓸 칸만 {@link FeaturePlacement#writes()} 로 돌려준다(가장자리 모양 갱신·블록 엔티티와, Paper 처럼 부술 수 없는 블록 칸은 빠진다).
     * 그 칸의 3×3 청크 밖이나 로드되지 않은·다른 region 청크에 닿으면 아무것도 하지 않고 placed=false.
     * 모르는 id 면 IllegalArgumentException, Furnace 가 아직 구현하지 않은 feature 면 UnsupportedOperationException.
     * 소유 스레드 전용, 그 칸 청크가 없으면 IllegalStateException.
     */
    default FeaturePlacement placeFeatureNow(String configuredFeature, BlockPos pos, java.util.Random random, boolean apply) {
        throw new UnsupportedOperationException("placeFeatureNow");
    }

    /** 후렴 식물을 키운다(바닐라 ChorusFlowerBlock.generatePlant(…, 8), flag 2). 바닥·주변을 검사하지 않고 항상 placed=true(닿지 못하면 false). 나머지는 placeFeatureNow 와 같다. */
    default FeaturePlacement growChorusPlantNow(BlockPos pos, java.util.Random random, boolean apply) {
        throw new UnsupportedOperationException("growChorusPlantNow");
    }

    /**
     * 떨어진 아이템을 만든다(Paper CraftWorld#dropItem: 줍기 지연 10틱, 스폰 이유 CUSTOM). naturally 면 바닐라처럼 월드 난수로 각 축
     * 0.25~0.75 를 더한 자리. beforeSpawn 은 월드에 넣기 전에 부른다(null 가능). 소유 region 스레드 전용. 스폰이 취소되면 null.
     */
    default Entity dropItemNow(Location at, org.domi.furnace.api.item.ItemStack stack, boolean naturally, java.util.function.Consumer<Entity> beforeSpawn) {
        throw new UnsupportedOperationException("dropItemNow");
    }

    /** 이 월드의 스폰 청크(1.20.1 START 티켓, 거리 11)를 올려 두기 시작한다. 주 월드는 늘 켜져 있고, 추가 월드는 부르기 전에는 꺼져 있다. */
    default void enableSpawnChunks() {}

    /** 스폰 청크를 올려 두는 월드인가(기본 참). */
    default boolean keepsSpawnInMemory() { return true; }

    /** 거짓이면 스폰 청크를 놓아 주고, 참이면 다시 올려 둔다(Paper World#setKeepSpawnInMemory). */
    default void keepSpawnInMemory(boolean keep) { throw new UnsupportedOperationException("keepSpawnInMemory"); }

    /** 이 월드의 시야 거리(청크). 설정 파일이나 {@link #setViewDistance} 로 따로 정하지 않았으면 서버 값이다. */
    default int viewDistance() { throw new UnsupportedOperationException("viewDistance"); }

    /**
     * 이 월드의 시야 거리만 바꾼다(2~32 로 자름, Paper World#setViewDistance). 이 월드에 있는 플레이어에게 바뀐 거리를 알리고 다음 틱부터 청크를 더 보내거나 내린다.
     * 다시 켜면 설정 파일 값으로 돌아간다. 아무 스레드.
     */
    default void setViewDistance(int chunks) { throw new UnsupportedOperationException("setViewDistance"); }

    /** 이 월드의 시뮬레이션 거리(청크). 따로 정하지 않았으면 서버 값이다. */
    default int simulationDistance() { throw new UnsupportedOperationException("simulationDistance"); }

    /** 이 월드의 시뮬레이션 거리만 바꾼다(2~32 로 자름, 음수면 서버 값을 따른다). 아무 스레드. */
    default void setSimulationDistance(int chunks) { throw new UnsupportedOperationException("setSimulationDistance"); }

    /** 이 월드에서 청크를 보내는 거리의 상한(청크). 따로 정하지 않았으면 시야 거리와 같다. */
    default int sendViewDistance() { throw new UnsupportedOperationException("sendViewDistance"); }

    /** 이 월드에서 청크를 보내는 거리의 상한을 정한다(음수면 정하지 않음). 불러오고 틱하는 범위는 그대로다. 플레이어별 값이 이긴다. 아무 스레드. */
    default void setSendViewDistance(int chunks) { throw new UnsupportedOperationException("setSendViewDistance"); }
}
