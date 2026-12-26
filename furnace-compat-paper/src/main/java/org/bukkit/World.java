package org.bukkit;

import org.bukkit.boss.DragonBattle;
import org.bukkit.generator.structure.Structure;
import org.bukkit.generator.structure.StructureType;
import org.bukkit.util.StructureSearchResult;

import java.io.File;
import org.bukkit.generator.ChunkGenerator;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.MaterialData;
import org.bukkit.metadata.Metadatable;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageRecipient;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/** 월드(차원 하나). Paper 1.21.1 World 의 일부(T-141 로 물결마다 넓힌다). */
public interface World extends RegionAccessor, Keyed, org.bukkit.metadata.Metadatable, PersistentDataHolder, org.bukkit.generator.WorldInfo, net.kyori.adventure.audience.ForwardingAudience {

    /** Paper: 이 월드에 있는 플레이어들(부를 때의 목록). */
    @Override
    default Iterable<? extends net.kyori.adventure.audience.Audience> audiences() { return getPlayers(); }

    String getName();

    /** 이 월드에서 UUID 로 엔티티를 찾는다(Paper World#getEntity(UUID)). 없으면 null. */
    default org.bukkit.entity.Entity getEntity(UUID uuid) { return null; }

    UUID getUID();

    Environment getEnvironment();

    long getSeed();

    Block getBlockAt(int x, int y, int z);

    default Block getBlockAt(Location location) { return getBlockAt(location.getBlockX(), location.getBlockY(), location.getBlockZ()); }

    /** Paper: adventure Keyed#key — getKey() 와 같다. */
    default net.kyori.adventure.key.Key key() { return getKey(); }

    Chunk getChunkAt(int x, int z);

    /** Paper: generate=false 면 만들지 않는다. Furnace 는 어느 쪽이든 청크를 동기로 불러오지 않고 좌표 핸들을 돌려준다({@link #getChunkAt(int, int)} 와 같다). */
    default Chunk getChunkAt(int x, int z, boolean generate) { return getChunkAt(x, z); }

    /** Paper: 빈 청크 사본(공기·하늘빛 가득). includeBiome·includeBiomeTempRain 이면 생성기 바이옴. 청크를 불러오지 않는다. */
    org.bukkit.ChunkSnapshot getEmptyChunkSnapshot(int x, int z, boolean includeBiome, boolean includeBiomeTempRain);

    /** Paper: 플러그인 청크 티켓 걸기(반경 2). 새로 걸렸으면 true. */
    boolean addPluginChunkTicket(int x, int z, org.bukkit.plugin.Plugin plugin);

    boolean removePluginChunkTicket(int x, int z, org.bukkit.plugin.Plugin plugin);

    void removePluginChunkTickets(org.bukkit.plugin.Plugin plugin);

    Collection<org.bukkit.plugin.Plugin> getPluginChunkTickets(int x, int z);

    Map<org.bukkit.plugin.Plugin, Collection<Chunk>> getPluginChunkTickets();

    default Chunk getChunkAt(Location location) { return getChunkAt(location.getBlockX() >> 4, location.getBlockZ() >> 4); }

    default Chunk getChunkAt(Block block) { return getChunkAt(block.getX() >> 4, block.getZ() >> 4); }

    /**
     * loc 에 엔티티를 만든다(바닐라 /summon 과 같은 경로). 소유 region 스레드에서만 된다(아니면 ThreadOwnershipException).
     * 청크가 로드돼 있지 않으면 IllegalStateException, 다른 플러그인이 스폰 이벤트를 취소하면 IllegalStateException.
     * Furnace API 가 소환할 수 없는 종류(플레이어·낚시찌, EntityType.UNKNOWN)는 IllegalArgumentException.
     */
    Entity spawnEntity(Location loc, EntityType type);

    /** Paper: /forceload 로 붙잡은 청크인가. */
    boolean isChunkForceLoaded(int x, int z);

    /** Paper: 청크를 붙잡거나 놓는다(바닐라 setChunkForced). */
    void setChunkForceLoaded(int x, int z, boolean forced);

    /** Paper: 붙잡은 청크 전부(읽기 전용 사본). */
    @NotNull
    Collection<Chunk> getForceLoadedChunks();







    /** Paper: 칸을 바꾸지 않고 (x, y, z) 그대로 떨어지는 블록을 만든다(time = 1, 스폰 원인 CUSTOM). */
    @NotNull
    org.bukkit.entity.FallingBlock spawnFallingBlock(@NotNull Location location, @NotNull org.bukkit.block.data.BlockData data) throws IllegalArgumentException;

    /** @deprecated 옛 자료 값은 무시한다(Paper 와 같다 — 기본 상태). */
    @Deprecated
    @NotNull
    org.bukkit.entity.FallingBlock spawnFallingBlock(@NotNull Location location, @NotNull org.bukkit.material.MaterialData data) throws IllegalArgumentException;

    /** @deprecated 자료 값 byte 는 무시한다(Paper 와 같다). */
    @Deprecated
    @NotNull
    org.bukkit.entity.FallingBlock spawnFallingBlock(@NotNull Location location, @NotNull Material material, byte data) throws IllegalArgumentException;

    /** Paper 와 같다: 번개를 쳐 피해·불을 낸다. 이벤트(LightningStrikeEvent CUSTOM)가 취소돼도 만든 번개를 돌려준다. */
    @NotNull
    org.bukkit.entity.LightningStrike strikeLightning(@NotNull Location loc);

    org.bukkit.entity.Arrow spawnArrow(@NotNull Location location, @NotNull org.bukkit.util.Vector direction, float speed, float spread);

    <T extends org.bukkit.entity.AbstractArrow> T spawnArrow(@NotNull Location location, @NotNull org.bukkit.util.Vector direction, float speed, float spread, @NotNull Class<T> clazz);



    /** Paper: loc 열에서 벼락이 칠 피뢰침 위 칸(없으면 null). */
    Location findLightningRod(@NotNull Location location);

    /** Paper: loc 열에서 벼락이 칠 칸 — 피뢰침, 없으면 하늘이 보이는 생물(그래도 없으면 null). */
    Location findLightningTarget(@NotNull Location location);

    /** 피해·불 없이 보이기만 하는 번개. */
    @NotNull
    org.bukkit.entity.LightningStrike strikeLightningEffect(@NotNull Location loc);

    /** clazz 형의 엔티티를 만들어 CUSTOM 으로 넣는다(Paper 와 같다). 종류가 정해지지 않는 형은 IllegalArgumentException. */
    <T extends Entity> T spawn(Location location, Class<T> clazz);

    /** function 은 월드에 넣기 전(스폰 이벤트 전)에 부른다(Paper 와 같다). */
    <T extends Entity> T spawn(Location location, Class<T> clazz, java.util.function.Consumer<? super T> function);

    /** loc 둘레(x·y·z 반 길이 상자)와 충돌 상자가 겹치는 엔티티(플레이어 포함, Paper 와 같다). 소유 스레드 조건은 {@link #getNearbyEntities(org.bukkit.util.BoundingBox)} 와 같다. */
    Collection<Entity> getNearbyEntities(Location loc, double x, double y, double z);

    /** loc 둘레 상자(x·y·z 반 길이)와 충돌 상자가 겹치는 엔티티 가운데 filter 에 맞는 것(Paper 와 같다 — null 이면 모두). */
    Collection<Entity> getNearbyEntities(Location loc, double x, double y, double z, Predicate<? super Entity> filter);

    /**
     * box 와 충돌 상자가 겹치는(경계만 닿는 것은 제외) 엔티티(플레이어 포함). region 스레드에서는 지금 스레드가 돌리는 region 의 엔티티만, 전역 빌림 구간에서는 겹치는 region 모두
     * (아니면 ThreadOwnershipException). 그 region 이 갖지 않은 청크의 엔티티는 보이지 않는다.
     */
    Collection<Entity> getNearbyEntities(org.bukkit.util.BoundingBox box);

    /** {@link #getNearbyEntities(org.bukkit.util.BoundingBox)} 에서 filter 에 맞는 것만(null 이면 모두). */
    Collection<Entity> getNearbyEntities(org.bukkit.util.BoundingBox box, Predicate<? super Entity> filter);

    // ---- 광선 판정(Paper CraftWorld 와 같은 규칙). 블록은 시작점이 든 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException),
    // 그 region 이 갖지 않은(또는 로드되지 않은) 청크에 닿으면 거기서 빗나간 것으로 끝낸다. 엔티티는 getNearbyEntities(BoundingBox) 의 규칙을 따른다.

    org.bukkit.util.RayTraceResult rayTraceEntities(Location start, org.bukkit.util.Vector direction, double maxDistance);

    org.bukkit.util.RayTraceResult rayTraceEntities(Location start, org.bukkit.util.Vector direction, double maxDistance, double raySize);

    /**
     * Performs a ray trace that checks for entity collisions.
     * <p>
     * This may not consider entities in currently unloaded chunks. Some
     * implementations may impose artificial restrictions on the maximum
     * distance.
     *
     * @param start the start position
     * @param direction the ray direction
     * @param maxDistance the maximum distance
     * @param filter only entities that fulfill this predicate are considered,
     *     or <code>null</code> to consider all entities
     * @return the closest ray trace hit result, or <code>null</code> if there
     *     is no hit
     * @see #rayTraceEntities(Location, Vector, double, double, Predicate)
     */
    @Nullable
    public RayTraceResult rayTraceEntities(@NotNull Location start, @NotNull Vector direction, double maxDistance, @Nullable Predicate<Entity> filter);

    /**
     * Performs a ray trace that checks for entity collisions.
     * <p>
     * This may not consider entities in currently unloaded chunks. Some
     * implementations may impose artificial restrictions on the maximum
     * distance.
     *
     * @param start the start position
     * @param direction the ray direction
     * @param maxDistance the maximum distance
     * @param raySize entity bounding boxes will be uniformly expanded (or
     *     shrinked) by this value before doing collision checks
     * @param filter only entities that fulfill this predicate are considered,
     *     or <code>null</code> to consider all entities
     * @return the closest ray trace hit result, or <code>null</code> if there
     *     is no hit
     */
    @Nullable
    public RayTraceResult rayTraceEntities(@NotNull Location start, @NotNull Vector direction, double maxDistance, double raySize, @Nullable Predicate<Entity> filter);

    org.bukkit.util.RayTraceResult rayTraceEntities(io.papermc.paper.math.Position start, org.bukkit.util.Vector direction, double maxDistance, double raySize, Predicate<? super Entity> filter);

    org.bukkit.util.RayTraceResult rayTraceBlocks(Location start, org.bukkit.util.Vector direction, double maxDistance);

    org.bukkit.util.RayTraceResult rayTraceBlocks(Location start, org.bukkit.util.Vector direction, double maxDistance, FluidCollisionMode fluidCollisionMode);

    org.bukkit.util.RayTraceResult rayTraceBlocks(Location start, org.bukkit.util.Vector direction, double maxDistance, FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks);

    /** canCollide 가 false 를 주는 블록은 블록도 유체도 건너뛴다(null 이면 모두 본다). canCollide 는 광선을 도는 region 스레드에서 불린다. */
    org.bukkit.util.RayTraceResult rayTraceBlocks(io.papermc.paper.math.Position start, org.bukkit.util.Vector direction, double maxDistance, FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks, Predicate<? super Block> canCollide);

    /**
     * Performs a ray trace that checks for both block and entity collisions.
     * <p>
     * Block collisions use the blocks' precise collision shapes. The
     * <code>raySize</code> parameter is only taken into account for entity
     * collision checks.
     * <p>
     * If collisions with passable blocks are ignored, fluid collisions are
     * ignored as well regardless of the fluid collision mode.
     * <p>
     * Portal blocks are only considered passable if the ray starts within them.
     * Apart from that collisions with portal blocks will be considered even if
     * collisions with passable blocks are otherwise ignored.
     * <p>
     * This may cause loading of chunks! Some implementations may impose
     * artificial restrictions on the maximum distance.
     *
     * @param start the start location
     * @param direction the ray direction
     * @param maxDistance the maximum distance
     * @param fluidCollisionMode the fluid collision mode
     * @param ignorePassableBlocks whether to ignore passable but collidable
     *     blocks (ex. tall grass, signs, fluids, ..)
     * @param raySize entity bounding boxes will be uniformly expanded (or
     *     shrinked) by this value before doing collision checks
     * @param filter only entities that fulfill this predicate are considered,
     *     or <code>null</code> to consider all entities
     * @return the closest ray trace hit result with either a block or an
     *     entity, or <code>null</code> if there is no hit
     */
    @Nullable
    public RayTraceResult rayTrace(@NotNull Location start, @NotNull Vector direction, double maxDistance, @NotNull FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks, double raySize, @Nullable Predicate<Entity> filter);

    org.bukkit.util.RayTraceResult rayTrace(io.papermc.paper.math.Position start, org.bukkit.util.Vector direction, double maxDistance, FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks, double raySize, Predicate<? super Entity> filter, Predicate<? super Block> canCollide);

    // ---- Paper 의 getNearby* 편의 메서드(A15-06): getNearbyEntities 결과를 종류·조건으로 거른다(Paper 기본 메서드와 같다).

    default Collection<LivingEntity> getNearbyLivingEntities(Location loc, double radius) { return getNearbyEntitiesByType(LivingEntity.class, loc, radius, radius, radius); }

    default Collection<LivingEntity> getNearbyLivingEntities(Location loc, double xzRadius, double yRadius) { return getNearbyEntitiesByType(LivingEntity.class, loc, xzRadius, yRadius, xzRadius); }

    default Collection<LivingEntity> getNearbyLivingEntities(Location loc, double xRadius, double yRadius, double zRadius) { return getNearbyEntitiesByType(LivingEntity.class, loc, xRadius, yRadius, zRadius); }

    default Collection<LivingEntity> getNearbyLivingEntities(Location loc, double radius, Predicate<? super LivingEntity> predicate) { return getNearbyEntitiesByType(LivingEntity.class, loc, radius, radius, radius, predicate); }

    default Collection<LivingEntity> getNearbyLivingEntities(Location loc, double xzRadius, double yRadius, Predicate<? super LivingEntity> predicate) { return getNearbyEntitiesByType(LivingEntity.class, loc, xzRadius, yRadius, xzRadius, predicate); }

    default Collection<LivingEntity> getNearbyLivingEntities(Location loc, double xRadius, double yRadius, double zRadius, Predicate<? super LivingEntity> predicate) { return getNearbyEntitiesByType(LivingEntity.class, loc, xRadius, yRadius, zRadius, predicate); }

    default Collection<Player> getNearbyPlayers(Location loc, double radius) { return getNearbyEntitiesByType(Player.class, loc, radius, radius, radius); }

    default Collection<Player> getNearbyPlayers(Location loc, double xzRadius, double yRadius) { return getNearbyEntitiesByType(Player.class, loc, xzRadius, yRadius, xzRadius); }

    default Collection<Player> getNearbyPlayers(Location loc, double xRadius, double yRadius, double zRadius) { return getNearbyEntitiesByType(Player.class, loc, xRadius, yRadius, zRadius); }

    default Collection<Player> getNearbyPlayers(Location loc, double radius, Predicate<? super Player> predicate) { return getNearbyEntitiesByType(Player.class, loc, radius, radius, radius, predicate); }

    default Collection<Player> getNearbyPlayers(Location loc, double xzRadius, double yRadius, Predicate<? super Player> predicate) { return getNearbyEntitiesByType(Player.class, loc, xzRadius, yRadius, xzRadius, predicate); }

    default Collection<Player> getNearbyPlayers(Location loc, double xRadius, double yRadius, double zRadius, Predicate<? super Player> predicate) { return getNearbyEntitiesByType(Player.class, loc, xRadius, yRadius, zRadius, predicate); }

    default <T extends Entity> Collection<T> getNearbyEntitiesByType(Class<? extends T> clazz, Location loc, double radius) { return getNearbyEntitiesByType(clazz, loc, radius, radius, radius, null); }

    default <T extends Entity> Collection<T> getNearbyEntitiesByType(Class<? extends T> clazz, Location loc, double xzRadius, double yRadius) { return getNearbyEntitiesByType(clazz, loc, xzRadius, yRadius, xzRadius, null); }

    default <T extends Entity> Collection<T> getNearbyEntitiesByType(Class<? extends T> clazz, Location loc, double xRadius, double yRadius, double zRadius) { return getNearbyEntitiesByType(clazz, loc, xRadius, yRadius, zRadius, null); }

    default <T extends Entity> Collection<T> getNearbyEntitiesByType(Class<? extends T> clazz, Location loc, double radius, Predicate<? super T> predicate) { return getNearbyEntitiesByType(clazz, loc, radius, radius, radius, predicate); }

    default <T extends Entity> Collection<T> getNearbyEntitiesByType(Class<? extends T> clazz, Location loc, double xzRadius, double yRadius, Predicate<? super T> predicate) { return getNearbyEntitiesByType(clazz, loc, xzRadius, yRadius, xzRadius, predicate); }

    /** clazz 가 null 이면 Entity. 종류는 객체의 클래스로 가른다(Paper 와 같다). */
    @SuppressWarnings("unchecked")
    default <T extends Entity> Collection<T> getNearbyEntitiesByType(Class<? extends Entity> clazz, Location loc, double xRadius, double yRadius, double zRadius, Predicate<? super T> predicate) {
        Class<? extends Entity> type = clazz == null ? Entity.class : clazz;
        List<T> nearby = new ArrayList<>();
        for (Entity e : getNearbyEntities(loc, xRadius, yRadius, zRadius)) {
            if (type.isAssignableFrom(e.getClass()) && (predicate == null || predicate.test((T) e))) nearby.add((T) e);
        }
        return nearby;
    }

    boolean isChunkLoaded(int x, int z);

    /** Paper: ChunkPos.asLong 키(x 가 아래 32비트)로 청크를 얻는다. */
    default Chunk getChunkAt(long chunkKey) { return getChunkAt(chunkKey, true); }

    /** Paper: ChunkPos.asLong 키로 청크를 얻는다(generate 를 {@link #getChunkAt(int, int, boolean)} 에 넘김). */
    default Chunk getChunkAt(long chunkKey, boolean generate) { return getChunkAt((int) chunkKey, (int) (chunkKey >> 32), generate); }

    /** Paper: 청크를 불러온다(없으면 만든다). */
    void loadChunk(Chunk chunk);

    /** Paper: loadChunk(x, z, true). */
    void loadChunk(int x, int z);

    /** Paper: 청크를 불러온다. generate=false 면 이미 저장된 청크만. 불러왔으면 true. */
    boolean loadChunk(int x, int z, boolean generate);

    /** Paper CraftWorld: 불러온 청크는 쓰이는 중으로 본다. */
    boolean isChunkInUse(int x, int z);

    /** Paper: 불러와져 엔티티가 로드된 청크에 있는 엔티티 수. */
    int getEntityCount();

    /** Paper: 블록 엔티티 수. */
    int getTileEntityCount();

    /** Paper: 틱 목록에 든 블록 엔티티 수. */
    int getTickableTileEntityCount();

    /** Paper: 틱 받는 청크 수(FullChunkStatus ≥ BLOCK_TICKING). */
    int getChunkCount();



    /** Paper: 그 청크를 내린다(저장). */
    default boolean unloadChunk(Chunk chunk) { return unloadChunk(chunk.getX(), chunk.getZ()); }

    /** Paper: unloadChunk(x, z, true). */
    default boolean unloadChunk(int x, int z) { return unloadChunk(x, z, true); }

    /** Paper: 청크를 지금 내린다. 다른 곳이 붙잡고 있으면 false, 이미 내려가 있으면 true. 청크 소유 스레드에서. */
    boolean unloadChunk(int x, int z, boolean save);

    /** Paper: 청크 내리기를 요청한다(서버가 틱에서 유휴 청크를 내린다). 이미 없거나 요청했으면 true. */
    boolean unloadChunkRequest(int x, int z);

    /** Paper: 청크가 로드돼 있는가(Chunk 의 좌표로). */
    default boolean isChunkLoaded(Chunk chunk) { return isChunkLoaded(chunk.getX(), chunk.getZ()); }

    /** 그 청크가 생성을 마쳤는가(로드돼 있거나 디스크에 완성된 청크가 있다). 디스크를 읽으면 끝날 때까지 기다린다(Paper 와 같다). */
    boolean isChunkGenerated(int x, int z);

    /** Paper: 청크 키(x 아래 32비트, z 위 32비트)로. */
    default boolean isChunkGenerated(long chunkKey) { return isChunkGenerated((int) chunkKey, (int) (chunkKey >> 32)); }

    /** 지금 로드된 청크 전부. */
    Chunk[] getLoadedChunks();

    /** 생성기의 해수면 높이(평지 -63, 오버월드 63, 네더 32). */
    int getSeaLevel();
    boolean hasSkyLight();
    boolean hasCeiling();
    boolean isUltraWarm();
    boolean isNatural();
    boolean isBedWorks();
    boolean isRespawnAnchorWorks();
    boolean isPiglinSafe();
    boolean hasRaids();







    /** Finds the nearest raid close to the given location (Paper locateNearestRaid). */
    @org.jetbrains.annotations.Nullable Raid locateNearestRaid(@org.jetbrains.annotations.NotNull Location location, int radius);



    /** Paper: 이 월드의 드래곤 전투(엔드가 아니거나 없으면 null). */
    @org.jetbrains.annotations.Nullable org.bukkit.boss.DragonBattle getEnderDragonBattle();

    /** Gets all raids that are going on over this world. */
    @org.jetbrains.annotations.NotNull java.util.List<Raid> getRaids();
    double getCoordinateScale();
    int getLogicalHeight();
    boolean isFixedTime();
    boolean isDayTime();

    /** 난이도. Furnace 난이도는 서버 전체에 하나다(어느 월드로 읽고 바꿔도 같은 값). */
    Difficulty getDifficulty();

    /** /difficulty 와 같다(하드코어면 HARD). */
    void setDifficulty(Difficulty difficulty);

    /** 이 월드를 저장한다: 청크를 디스크 기록 줄에 넣고 level.dat 을 쓴다(플레이어는 저장하지 않는다). 틱 스레드에서만. */
    void save();

    /** 주기 저장을 하는가(/save-off 면 false). */
    boolean isAutoSave();

    void setAutoSave(boolean value);

    /** 그 청크를 보는 플레이어에게 청크를 다시 보낸다. 올라와 있지 않으면 false(Paper 와 같다). */
    boolean refreshChunk(int x, int z);

    /** Paper 1.21.1: 이 버전에서는 지원되지 않아 UnsupportedOperationException(Paper 와 같다). */
    @Deprecated
    boolean regenerateChunk(int x, int z);

    /** Paper: 그 칸 가운데에서 게임 이벤트를 보낸다(진동 등). */
    void sendGameEvent(@org.jetbrains.annotations.Nullable org.bukkit.entity.Entity sourceEntity, @org.jetbrains.annotations.NotNull GameEvent data, @org.jetbrains.annotations.NotNull org.bukkit.util.Vector position);

    // ---- 비동기 청크(Paper async chunks API). 결과는 그 청크를 가진 region 스레드에서 완료된다(Paper 는 주 스레드).

    /**
     * 그 청크를 올린다. gen 이 거짓이면 저장된 청크만(없으면 null). urgent 는 Furnace 에 우선순위 줄이 없어 무시한다.
     */
    java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean gen, boolean urgent);

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean gen) { return getChunkAtAsync(x, z, gen, false); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(int x, int z) { return getChunkAtAsync(x, z, true); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(Location loc) { return getChunkAtAsync((int) Math.floor(loc.getX()) >> 4, (int) Math.floor(loc.getZ()) >> 4, true); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(Location loc, boolean gen) { return getChunkAtAsync((int) Math.floor(loc.getX()) >> 4, (int) Math.floor(loc.getZ()) >> 4, gen); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(Block block) { return getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, true); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(Block block, boolean gen) { return getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, gen); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsyncUrgently(int x, int z) { return getChunkAtAsync(x, z, true, true); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsyncUrgently(Location loc) { return getChunkAtAsync((int) Math.floor(loc.getX()) >> 4, (int) Math.floor(loc.getZ()) >> 4, true, true); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsyncUrgently(Location loc, boolean gen) { return getChunkAtAsync((int) Math.floor(loc.getX()) >> 4, (int) Math.floor(loc.getZ()) >> 4, gen, true); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsyncUrgently(Block block) { return getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, true, true); }

    default java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsyncUrgently(Block block, boolean gen) { return getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, gen, true); }

    /** 콜백판: 예외는 Paper 처럼 "Exception in chunk load callback" 경고로 남긴다. */
    default void getChunkAtAsync(int x, int z, java.util.function.Consumer<? super Chunk> cb) { org.domi.furnace.compat.paper.ChunkCallbacks.run(getChunkAtAsync(x, z, true), cb); }

    default void getChunkAtAsync(int x, int z, boolean gen, java.util.function.Consumer<? super Chunk> cb) { org.domi.furnace.compat.paper.ChunkCallbacks.run(getChunkAtAsync(x, z, gen), cb); }

    default void getChunkAtAsync(Location loc, java.util.function.Consumer<? super Chunk> cb) { getChunkAtAsync((int) Math.floor(loc.getX()) >> 4, (int) Math.floor(loc.getZ()) >> 4, true, cb); }

    default void getChunkAtAsync(Location loc, boolean gen, java.util.function.Consumer<? super Chunk> cb) { getChunkAtAsync((int) Math.floor(loc.getX()) >> 4, (int) Math.floor(loc.getZ()) >> 4, gen, cb); }

    default void getChunkAtAsync(Block block, java.util.function.Consumer<? super Chunk> cb) { getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, true, cb); }

    default void getChunkAtAsync(Block block, boolean gen, java.util.function.Consumer<? super Chunk> cb) { getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, gen, cb); }

    /** @deprecated Paper 1.13.1 부터. Consumer 판과 같다. */
    @Deprecated
    interface ChunkLoadCallback extends java.util.function.Consumer<Chunk> {
        void onLoad(Chunk chunk);

        @Override
        default void accept(Chunk chunk) { onLoad(chunk); }
    }

    @Deprecated
    default void getChunkAtAsync(int x, int z, ChunkLoadCallback cb) { org.domi.furnace.compat.paper.ChunkCallbacks.run(getChunkAtAsync(x, z, true), cb); }

    @Deprecated
    default void getChunkAtAsync(Location loc, ChunkLoadCallback cb) { org.domi.furnace.compat.paper.ChunkCallbacks.run(getChunkAtAsync(loc, true), cb); }

    @Deprecated
    default void getChunkAtAsync(Block block, ChunkLoadCallback cb) { org.domi.furnace.compat.paper.ChunkCallbacks.run(getChunkAtAsync(block, true), cb); }

    List<Player> getPlayers();

    /** Paper CraftWorld#getSpawnLimit — 이 월드의 종류별 스폰 상한(월드 값이 없으면 서버 기본값). MISC 는 IllegalArgumentException. */
    default int getSpawnLimit(SpawnCategory category) { throw new UnsupportedOperationException("getSpawnLimit"); }

    /** Paper CraftWorld#setSpawnLimit — 음수면 월드 값을 지우고 서버 기본값을 따른다. */
    default void setSpawnLimit(SpawnCategory category, int limit) { throw new UnsupportedOperationException("setSpawnLimit"); }

    default int getMonsterSpawnLimit() { return getSpawnLimit(SpawnCategory.MONSTER); }
    default void setMonsterSpawnLimit(int limit) { setSpawnLimit(SpawnCategory.MONSTER, limit); }
    default int getAnimalSpawnLimit() { return getSpawnLimit(SpawnCategory.ANIMAL); }
    default void setAnimalSpawnLimit(int limit) { setSpawnLimit(SpawnCategory.ANIMAL, limit); }
    default int getWaterAnimalSpawnLimit() { return getSpawnLimit(SpawnCategory.WATER_ANIMAL); }
    default void setWaterAnimalSpawnLimit(int limit) { setSpawnLimit(SpawnCategory.WATER_ANIMAL, limit); }
    default int getWaterAmbientSpawnLimit() { return getSpawnLimit(SpawnCategory.WATER_AMBIENT); }
    default void setWaterAmbientSpawnLimit(int limit) { setSpawnLimit(SpawnCategory.WATER_AMBIENT, limit); }
    default int getWaterUndergroundCreatureSpawnLimit() { return getSpawnLimit(SpawnCategory.WATER_UNDERGROUND_CREATURE); }
    default void setWaterUndergroundCreatureSpawnLimit(int limit) { setSpawnLimit(SpawnCategory.WATER_UNDERGROUND_CREATURE, limit); }
    default int getAmbientSpawnLimit() { return getSpawnLimit(SpawnCategory.AMBIENT); }
    default void setAmbientSpawnLimit(int limit) { setSpawnLimit(SpawnCategory.AMBIENT, limit); }

    /** Paper CraftWorld#getTicksPerSpawns — 그 종류를 몇 틱마다 자연 스폰하나(0 이면 안 함). MISC 는 IllegalArgumentException. */
    default long getTicksPerSpawns(SpawnCategory category) { throw new UnsupportedOperationException("getTicksPerSpawns"); }

    default void setTicksPerSpawns(SpawnCategory category, int ticksPerCategorySpawn) { throw new UnsupportedOperationException("setTicksPerSpawns"); }

    default long getTicksPerAnimalSpawns() { return getTicksPerSpawns(SpawnCategory.ANIMAL); }
    default void setTicksPerAnimalSpawns(int ticksPerAnimalSpawns) { setTicksPerSpawns(SpawnCategory.ANIMAL, ticksPerAnimalSpawns); }
    default long getTicksPerMonsterSpawns() { return getTicksPerSpawns(SpawnCategory.MONSTER); }
    default void setTicksPerMonsterSpawns(int ticksPerMonsterSpawns) { setTicksPerSpawns(SpawnCategory.MONSTER, ticksPerMonsterSpawns); }
    default long getTicksPerWaterSpawns() { return getTicksPerSpawns(SpawnCategory.WATER_ANIMAL); }
    default void setTicksPerWaterSpawns(int ticksPerWaterSpawns) { setTicksPerSpawns(SpawnCategory.WATER_ANIMAL, ticksPerWaterSpawns); }
    default long getTicksPerWaterAmbientSpawns() { return getTicksPerSpawns(SpawnCategory.WATER_AMBIENT); }
    default void setTicksPerWaterAmbientSpawns(int ticksPerAmbientSpawns) { setTicksPerSpawns(SpawnCategory.WATER_AMBIENT, ticksPerAmbientSpawns); }
    default long getTicksPerWaterUndergroundCreatureSpawns() { return getTicksPerSpawns(SpawnCategory.WATER_UNDERGROUND_CREATURE); }
    default void setTicksPerWaterUndergroundCreatureSpawns(int ticksPerWaterUndergroundCreatureSpawns) { setTicksPerSpawns(SpawnCategory.WATER_UNDERGROUND_CREATURE, ticksPerWaterUndergroundCreatureSpawns); }
    default long getTicksPerAmbientSpawns() { return getTicksPerSpawns(SpawnCategory.AMBIENT); }
    default void setTicksPerAmbientSpawns(int ticksPerAmbientSpawns) { setTicksPerSpawns(SpawnCategory.AMBIENT, ticksPerAmbientSpawns); }

    /** Paper CraftWorld#getPVP — 이 월드의 pvp. */
    default boolean getPVP() { throw new UnsupportedOperationException("getPVP"); }

    default void setPVP(boolean pvp) { throw new UnsupportedOperationException("setPVP"); }













    /** Paper CraftWorld#getAllowAnimals / getAllowMonsters — 청크 소스의 자연 스폰 허용 칸. */
    default boolean getAllowAnimals() { throw new UnsupportedOperationException("getAllowAnimals"); }

    default boolean getAllowMonsters() { throw new UnsupportedOperationException("getAllowMonsters"); }

    /** Paper CraftWorld#setSpawnFlags(allowMonsters, allowAnimals). */
    default void setSpawnFlags(boolean allowMonsters, boolean allowAnimals) { throw new UnsupportedOperationException("setSpawnFlags"); }

    /** Paper CraftWorld#getPlayerCount — 이 월드에 있는 플레이어 수. */
    default int getPlayerCount() { return getPlayers().size(); }

    /** Paper CraftWorld#getHighestBlockAt(int,int) — getHighestBlockYAt 줄의 블록. */
    default Block getHighestBlockAt(int x, int z) { return getBlockAt(x, getHighestBlockYAt(x, z), z); }

    default Block getHighestBlockAt(int x, int z, HeightMap heightMap) { return getBlockAt(x, getHighestBlockYAt(x, z, heightMap), z); }

    default Block getHighestBlockAt(Location location) { return getHighestBlockAt(location.getBlockX(), location.getBlockZ()); }

    default Block getHighestBlockAt(Location location, HeightMap heightMap) { return getHighestBlockAt(location.getBlockX(), location.getBlockZ(), heightMap); }

    /** 레벨 이벤트를 64칸 안 플레이어에게(Paper World#playEffect). */
    default void playEffect(Location location, Effect effect, int data) { playEffect(location, effect, data, 64); }

    /** 레벨 이벤트를 radius 칸 안 플레이어에게. */
    void playEffect(Location location, Effect effect, int data, int radius);

    /** 데이터가 효과마다 정해진 종류(Effect#getData)인 레벨 이벤트를 64칸 안 플레이어에게. */
    default <T> void playEffect(Location location, Effect effect, T data) { playEffect(location, effect, data, 64); }

    /** 데이터가 효과마다 정해진 종류인 레벨 이벤트를 radius 칸 안 플레이어에게. */
    <T> void playEffect(Location location, Effect effect, T data, int radius);

    // ---- 시간·날씨·스폰·폴더(T-141). Paper 처럼 바꾸기는 그 월드에만 듣는다.

    /** 하루 시각 0..23999(getFullTime 의 24000 나머지). */
    long getTime();

    /** 하루 안의 시각을 바꾼다 — 앞으로만 간다(Paper: 차이를 24000 나머지로 더한다). */
    void setTime(long time);

    /** 하루 시각(계속 는다, /time set 이 바꾸는 값). */
    long getFullTime();

    /** 하루 시각을 바꾸고 이 월드 접속자에게 곧바로 알린다. */
    void setFullTime(long time);

    /** 월드가 흐른 틱(바꿀 수 없다). */
    long getGameTime();

    /** 비가 오는가(날씨 깃발 — 비 세기가 아니다). */
    boolean hasStorm();

    /** 비 깃발을 바꾸고 남은 비 시간·맑음 붙잡기를 0 으로(Paper 와 같다 — 다음 틱에 날씨 순환이 새 시간을 뽑는다). */
    void setStorm(boolean hasStorm);

    /** 비 깃발이 바뀔 때까지 남은 틱. */
    int getWeatherDuration();

    void setWeatherDuration(int duration);

    boolean isThundering();

    /** 천둥 깃발을 바꾸고 남은 천둥 시간·맑음 붙잡기를 0 으로. */
    void setThundering(boolean thundering);

    int getThunderDuration();

    void setThunderDuration(int duration);

    /** 비도 천둥도 아닌가. */
    boolean isClearWeather();

    /** /weather clear 처럼 맑음을 붙잡는 남은 틱. */
    void setClearWeatherDuration(int duration);

    int getClearWeatherDuration();

    /** 월드 스폰(블록 좌표, 바라보는 각도). */
    Location getSpawnLocation();

    /** 이 월드의 위치가 아니면 false. */
    boolean setSpawnLocation(Location location);

    /** 월드 스폰을 바꾼다. 네더·엔드는 오버월드 스폰을 함께 써서 false. */
    boolean setSpawnLocation(int x, int y, int z, float angle);

    default boolean setSpawnLocation(int x, int y, int z) { return setSpawnLocation(x, y, z, 0.0F); }

    /** 월드 폴더. Paper 처럼 환경과 상관없이 그 월드 이름의 폴더(네더 청크는 그 아래 DIM-1, 엔드는 DIM1). */
    java.io.File getWorldFolder();

    /**
     * 이 월드의 모든 엔티티(플레이어 포함) 스냅숏 — 아무 스레드에서 부를 수 있다. 엔티티를 읽고 고치는 것은 그 엔티티를 가진 region 스레드에서만
     * (Folia 와 같은 규칙).
     */
    List<Entity> getEntities();

    List<LivingEntity> getLivingEntities();

    /** 그 형인 엔티티만. */
    @SuppressWarnings("unchecked")
    default <T extends Entity> Collection<T> getEntitiesByClass(Class<T> cls) {
        List<T> out = new ArrayList<>();
        for (Entity e : getEntities()) if (cls.isAssignableFrom(e.getClass())) out.add((T) e);
        return out;
    }

    /** Paper: 주어진 형 가운데 하나인 엔티티만(getEntitiesByClasses 와 같다). */
    @SuppressWarnings("unchecked")
    default <T extends Entity> Collection<T> getEntitiesByClass(Class<T>... classes) { return (Collection<T>) getEntitiesByClasses(classes); }

    /** 주어진 형 가운데 하나인 엔티티만. */
    default Collection<Entity> getEntitiesByClasses(Class<?>... classes) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : getEntities()) {
            for (Class<?> c : classes) {
                if (c.isAssignableFrom(e.getClass())) {
                    out.add(e);
                    break;
                }
            }
        }
        return out;
    }

    /** 그 자리에 떨어진 아이템을 만든다(줍기 지연 10틱). 그 자리를 가진 region 스레드에서만. */
    default org.bukkit.entity.Item dropItem(Location location, org.bukkit.inventory.ItemStack item) { return dropItem(location, item, null); }

    /**
     * Drops an item at the specified {@link Location}
     * Note that functions will run before the entity is spawned
     *
     * @param location Location to drop the item
     * @param item ItemStack to drop
     * @param function the function to be run before the entity is spawned.
     * @return ItemDrop entity created as a result of this method
     */
    @NotNull
    public Item dropItem(@NotNull Location location, @NotNull ItemStack item, @Nullable Consumer<Item> function);

    /** 각 축 0.25~0.75 를 무작위로 더한 자리에 떨군다. */
    default org.bukkit.entity.Item dropItemNaturally(Location location, org.bukkit.inventory.ItemStack item) { return dropItemNaturally(location, item, null); }

    /**
     * Drops an item at the specified {@link Location} with a random offset
     * Note that functions will run before the entity is spawned
     *
     * @param location Location to drop the item
     * @param item ItemStack to drop
     * @param function the function to be run before the entity is spawned.
     * @return ItemDrop entity created as a result of this method
     */
    @NotNull
    public Item dropItemNaturally(@NotNull Location location, @NotNull ItemStack item, @Nullable Consumer<Item> function);

    /** 이 월드에 켜진 기능 플래그(Paper). */
    java.util.Set<FeatureFlag> getFeatureFlags();

    /** 이 차원 종류의 영원히 타는 블록(infiniburn 태그) 모음(Paper). */
    java.util.Collection<org.bukkit.Material> getInfiniburn();

    int getMinHeight();

    int getMaxHeight();

    /** 이 월드를 만들 때 준 플러그인 바이옴 공급자(T-210, 생성기의 기본 공급자 포함). 주지 않았으면 null. */
    default org.bukkit.generator.BiomeProvider getBiomeProvider() { return null; }

    /** 이 월드를 만들 때 준 플러그인 생성기(T-217). 주지 않았으면 null. */
    default org.bukkit.generator.ChunkGenerator getGenerator() { return null; }

    /**
     * 이 월드의 BlockPopulator 목록(바꿀 수 있다) — 새 청크마다 바닐라 장식 뒤 목록 순서대로 불린다(생성기와 무관하게 모든 월드, T-217).
     */
    default java.util.List<org.bukkit.generator.BlockPopulator> getPopulators() {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("World#getPopulators", "this world implementation has no populators");
    }

    /** Paper CraftWorld: level.dat 생성기가 평지면 FLAT, 아니면 NORMAL(큰 바이옴·증폭도 NORMAL). */
    WorldType getWorldType();

    /** 이 월드의 경계(Paper: 월드마다 하나). 바꾸면 Paper 와 같이 WorldBorder*Event 가 불린다. */
    WorldBorder getWorldBorder();

    /** level.dat 의 구조물 생성 깃발(Paper CraftWorld#canGenerateStructures). */
    boolean canGenerateStructures();

    // ---- 폭발(Paper CraftWorld#createExplosion). 취소되지 않았으면 true.

    boolean createExplosion(double x, double y, double z, float power);

    boolean createExplosion(double x, double y, double z, float power, boolean setFire);

    boolean createExplosion(double x, double y, double z, float power, boolean setFire, boolean breakBlocks);

    boolean createExplosion(double x, double y, double z, float power, boolean setFire, boolean breakBlocks, Entity source);

    boolean createExplosion(Location loc, float power);

    boolean createExplosion(Location loc, float power, boolean setFire);

    boolean createExplosion(Location loc, float power, boolean setFire, boolean breakBlocks);

    boolean createExplosion(Location loc, float power, boolean setFire, boolean breakBlocks, Entity source);



    /** Paper: 원인 위치에서, 불 켬·블록 부숨·원인은 피해에서 뺌(setFire 기본 true). */
    default boolean createExplosion(Entity source, float power) { return createExplosion(source, source.getLocation(), power, true, true); }

    default boolean createExplosion(Entity source, float power, boolean setFire) { return createExplosion(source, source.getLocation(), power, setFire, true); }

    default boolean createExplosion(Entity source, float power, boolean setFire, boolean breakBlocks) { return createExplosion(source, source.getLocation(), power, setFire, breakBlocks); }

    default boolean createExplosion(Entity source, Location loc, float power) { return createExplosion(source, loc, power, true, true); }

    default boolean createExplosion(Entity source, Location loc, float power, boolean setFire) { return createExplosion(source, loc, power, setFire, true); }

    // Paper start
    /**
     * Creates explosion at given location with given power and optionally
     * setting blocks on fire, with the specified entity as the source.
     *
     * @param source The source entity of the explosion
     * @param loc Location to blow up
     * @param power The power of explosion, where 4F is TNT
     * @param setFire Whether or not to set blocks on fire
     * @param breakBlocks Whether or not to have blocks be destroyed
     * @return false if explosion was canceled, otherwise true
     */
    public boolean createExplosion(@Nullable Entity source, @NotNull Location loc, float power, boolean setFire, boolean breakBlocks);

    /** 하드코어 월드인가(Paper CraftWorld#isHardcore). */
    boolean isHardcore();

    /** Paper CraftWorld#setHardcore. */
    void setHardcore(boolean hardcore);

    // ---- 거리(Paper 1.21.1 CraftWorld, T-141 E4c). Furnace 시야·시뮬레이션 거리는 서버 전체에 하나다 — 주 오버월드가 아닌 월드의 쓰기는 경고 한 번 뒤 무시.

    /** Paper: 불러오는 거리 − 1(기본은 서버 시야 거리). */
    int getViewDistance();

    /** Paper: min(시뮬레이션 거리, 시야 거리 + 1). */
    int getSimulationDistance();

    /** 2~32 밖이면 IllegalArgumentException. */
    void setViewDistance(int viewDistance);

    /** 2~32 밖이면 IllegalArgumentException. */
    void setSimulationDistance(int simulationDistance);

    @Deprecated
    default int getNoTickViewDistance() { return getViewDistance(); }

    @Deprecated
    default void setNoTickViewDistance(int viewDistance) { setViewDistance(viewDistance); }

    int getSendViewDistance();

    void setSendViewDistance(int viewDistance);

    // ---- 게임 규칙(T-141 E4a, Paper 1.21.1 CraftWorld). Furnace 게임 규칙은 서버 전체에 하나다 — 어느 월드로 읽고 바꿔도 같은 값이다
    // (Paper 는 플러그인이 만든 월드마다 따로 둔다). 바닐라 규칙만 보인다(Furnace 플러그인 규칙 "ns:이름"은 없는 이름).

    /** 게임 규칙 값(문자열 true/false/숫자). null 이면 null, 모르는 이름이면 빈 문자열(Paper 와 같다). */
    String getGameRuleValue(String rule);

    /** 문자열로 값을 바꾼다. null 인자·모르는 이름·이벤트 취소면 false. 정수 규칙에 숫자가 아니면 0(바닐라 deserialize, 경고 한 줄). 빈 이름은 IllegalArgumentException. */
    boolean setGameRuleValue(String rule, String value);

    /** 바닐라 규칙 이름 전부. */
    String[] getGameRules();

    /** 바닐라 규칙 이름인가. null·빈 문자열은 IllegalArgumentException. */
    boolean isGameRule(String rule);

    <T> T getGameRuleValue(GameRule<T> rule);

    <T> T getGameRuleDefault(GameRule<T> rule);

    /** 값을 바꾼다(WorldGameRuleChangeEvent 를 부르고, 취소되면 false). 범위 검사는 하지 않는다(Paper 와 같다). */
    <T> boolean setGameRule(GameRule<T> rule, T newValue);

    /** spawnChunkRadius 가 0 보다 큰가(Paper 1.21.1). */
    boolean getKeepSpawnInMemory();

    /** true 면 spawnChunkRadius 를 기본값(2)으로, false 면 0 으로(Paper 1.21.1). */
    void setKeepSpawnInMemory(boolean keepLoaded);

    // ---- 나무 생성(T-141 E5, Paper CraftWorld·CraftRegionAccessor#generateTree). 소유 region 스레드 전용.

    /** 서버 공용 난수로 나무를 키운다. 키웠으면 true. */
    boolean generateTree(Location location, TreeType type);

    /** 월드를 바꾸지 않고, 키웠으면 쓴 칸마다(처음 쓴 차례) delegate.setBlockData 를 부른 뒤 true. */
    boolean generateTree(Location location, TreeType type, BlockChangeDelegate delegate);

    /** 주어진 난수로 나무를 키운다(그 Random 의 상태가 나아간다). */
    boolean generateTree(Location location, java.util.Random random, TreeType type);

    // ---- 소리(H4 묶음 C). 분류를 적지 않으면 MASTER, 씨앗을 적지 않으면 서버 난수(Paper 와 같다).

    default void playSound(Location location, Sound sound, float volume, float pitch) { playSound(location, sound, SoundCategory.MASTER, volume, pitch); }

    default void playSound(Location location, String sound, float volume, float pitch) { playSound(location, sound, SoundCategory.MASTER, volume, pitch); }

    default void playSound(Location location, Sound sound, SoundCategory category, float volume, float pitch) {
        playSound(location, sound, category, volume, pitch, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    default void playSound(Location location, String sound, SoundCategory category, float volume, float pitch) {
        playSound(location, sound, category, volume, pitch, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }





    default void playSound(Entity entity, Sound sound, float volume, float pitch) { playSound(entity, sound, SoundCategory.MASTER, volume, pitch); }

    default void playSound(Entity entity, String sound, float volume, float pitch) { playSound(entity, sound, SoundCategory.MASTER, volume, pitch); }

    default void playSound(Entity entity, Sound sound, SoundCategory category, float volume, float pitch) {
        playSound(entity, sound, category, volume, pitch, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    default void playSound(Entity entity, String sound, SoundCategory category, float volume, float pitch) {
        playSound(entity, sound, category, volume, pitch, java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }





    // ---- 입자(H4 묶음 C). 퍼짐을 적지 않으면 0, extra(보통 속도)를 적지 않으면 1. force 를 적지 않으면 false(32칸) — 받는 사람을 고르는 Paper 판만 true.

    default void spawnParticle(Particle particle, Location location, int count) { spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count); }

    default void spawnParticle(Particle particle, double x, double y, double z, int count) { spawnParticle(particle, x, y, z, count, null); }

    default <T> void spawnParticle(Particle particle, Location location, int count, T data) { spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, data); }

    default <T> void spawnParticle(Particle particle, double x, double y, double z, int count, T data) { spawnParticle(particle, x, y, z, count, 0, 0, 0, data); }

    default void spawnParticle(Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ);
    }

    default void spawnParticle(Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ) {
        spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, null);
    }

    default <T> void spawnParticle(Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ, T data) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, data);
    }

    default <T> void spawnParticle(Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, T data) {
        spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, 1, data);
    }

    default void spawnParticle(Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra);
    }

    default void spawnParticle(Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, null);
    }

    default <T> void spawnParticle(Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, T data) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data);
    }

    /** force 는 false(Paper 1.21.1 CraftWorld 가 이 판을 force=false 로 부른다 — 인터페이스 기본 메서드의 true 는 쓰이지 않는다). */
    default <T> void spawnParticle(Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra, T data) {
        spawnParticle(particle, null, null, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, false);
    }

    default <T> void spawnParticle(Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force) {
        spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data, force);
    }

    default <T> void spawnParticle(Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force) {
        spawnParticle(particle, null, null, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, force);
    }

    /** Paper: 받는 사람을 고른다(null 이면 이 월드 모두). force 는 true. */
    default <T> void spawnParticle(Particle particle, List<Player> receivers, Player source, double x, double y, double z, int count,
                                   double offsetX, double offsetY, double offsetZ, double extra, T data) {
        spawnParticle(particle, receivers, source, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, true);
    }

    /**
     * Paper: receivers(null 이면 이 월드 접속자 모두) 중 칸 가운데가 32칸(force 면 512칸) 미만인 사람에게 보낸다. data 형이 {@link Particle#getDataType()}
     * 과 맞지 않거나 필요한데 null 이면 IllegalArgumentException. source(숨김 판정용)는 아직 쓰지 않는다 — Furnace 에 플레이어 숨기기가 없다.
     */
    <T> void spawnParticle(Particle particle, List<Player> receivers, Player source, double x, double y, double z, int count,
                           double offsetX, double offsetY, double offsetZ, double extra, T data, boolean force);

    // ---- 바이옴(H4 묶음 C). 그 칸을 가진 region 스레드에서만(아니면 ThreadOwnershipException). 플러그인 바이옴은 Biome.CUSTOM.

    /** 그 칸의 바이옴. 높이 밖이면 가까운 끝 칸(바닐라와 같다), 청크가 로드돼 있지 않으면 UnsupportedFeature(Paper 는 동기로 불러온다). */
    Biome getBiome(int x, int y, int z);

    default Biome getBiome(Location location) { return getBiome(location.getBlockX(), location.getBlockY(), location.getBlockZ()); }

    /** @deprecated 높이 0 의 바이옴. */
    @Deprecated
    default Biome getBiome(int x, int z) { return getBiome(x, 0, z); }

    /** 그 칸 바이옴(지터 없는 저장 칸)의 온도(바닐라 Biome.getTemperature — 높이 보정 포함). getBiome 과 같은 스레드·로드 규칙. */
    double getTemperature(int x, int y, int z);

    /** @deprecated 높이 0 의 온도. */
    @Deprecated
    double getTemperature(int x, int z);

    /** 그 칸 바이옴(지터 없는 저장 칸)의 강수량(바닐라 ClimateSettings.downfall). */
    double getHumidity(int x, int y, int z);

    /** @deprecated 높이 0 의 강수량. */
    @Deprecated
    double getHumidity(int x, int z);

    /** 그 칸이 든 4×4×4 바이옴 칸을 바꾼다. 클라이언트에 다시 보내지 않는다(Paper 와 같다). CUSTOM 이면 IllegalArgumentException, 청크가 로드돼 있지 않으면 아무 일도 없다. */
    void setBiome(int x, int y, int z, Biome biome);

    default void setBiome(Location location, Biome biome) { setBiome(location.getBlockX(), location.getBlockY(), location.getBlockZ(), biome); }

    /** @deprecated 그 열의 모든 높이. */
    @Deprecated
    default void setBiome(int x, int z, Biome biome) {
        for (int y = getMinHeight(); y < getMaxHeight(); y += 4) setBiome(x, y, z, biome);
    }

    enum Environment {
        NORMAL(0), NETHER(-1), THE_END(1), CUSTOM(0);

        private final int id;

        Environment(int id) { this.id = id; }

        public int getId() { return id; }
    }

    @Deprecated(forRemoval = true) // Paper
    public class Spigot {

        /**
         * Strikes lightning at the given {@link Location} and possibly without sound
         *
         * @param loc The location to strike lightning
         * @param isSilent Whether this strike makes no sound
         * @return The lightning entity.
         * @deprecated sound is now client side and cannot be removed
         * @see World#strikeLightning(org.bukkit.Location)
         */
        @NotNull
        @Deprecated
        public LightningStrike strikeLightning(@NotNull Location loc, boolean isSilent) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        /**
         * Strikes lightning at the given {@link Location} without doing damage and possibly without sound
         *
         * @param loc The location to strike lightning
         * @param isSilent Whether this strike makes no sound
         * @return The lightning entity.
         * @deprecated sound is now client side and cannot be removed
         * @see World#strikeLightningEffect(org.bukkit.Location)
         */
        @NotNull
        @Deprecated
        public LightningStrike strikeLightningEffect(@NotNull Location loc, boolean isSilent) {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }



    // Paper start
    /**
     * Gets the {@link Block} at the given block key
     *
     * @param key The block key. See {@link Block#getBlockKey()}
     * @return Block at the key
     * @see Block#getBlockKey(int, int, int)
     * @deprecated only encodes y block ranges from -512 to 511 and represents an already changed implementation detail
     */
    @NotNull
    @Deprecated(since = "1.18.1")
    public default Block getBlockAtKey(long key) {
        int x = Block.getBlockKeyX(key);
        int y = Block.getBlockKeyY(key);
        int z = Block.getBlockKeyZ(key);
        return getBlockAt(x, y, z);
    }

    /**
     * Gets the {@link Location} at the given block key
     *
     * @param key The block key. See {@link Location#toBlockKey()}
     * @return Location at the key
     * @see Block#getBlockKey(int, int, int)
     */
    @NotNull
    @Deprecated(since = "1.18.1")
    public default Location getLocationAtKey(long key) {
        int x = Block.getBlockKeyX(key);
        int y = Block.getBlockKeyY(key);
        int z = Block.getBlockKeyZ(key);
        return new Location(this, x, y, z);
    }











    /** Paper: 가장 가까운 구조물 찾기(옛 StructureType). 못 찾으면 null. */
    @Nullable
    @Deprecated
    public Location locateNearestStructure(@NotNull Location origin, @NotNull org.bukkit.StructureType structureType, int radius, boolean findUnexplored);

    /** Paper: 가장 가까운 구조물 찾기(구조물 종류). 못 찾으면 null. */
    @Nullable
    org.bukkit.util.StructureSearchResult locateNearestStructure(@NotNull Location origin, @NotNull org.bukkit.generator.structure.StructureType structureType, int radius, boolean findUnexplored);

    /** Paper: 가장 가까운 구조물 찾기(구조물 하나). 못 찾으면 null. */
    @Nullable
    org.bukkit.util.StructureSearchResult locateNearestStructure(@NotNull Location origin, @NotNull org.bukkit.generator.structure.Structure structure, int radius, boolean findUnexplored);

    // Paper start
    /**
     * Locates the nearest biome based on an origin, biome type, and radius to search.
     * Step defaults to {@code 8}.
     *
     * @param origin Origin location
     * @param biome Biome to find
     * @param radius radius to search
     * @return Location of biome or null if not found in specified radius
     */
    @Nullable
    Location locateNearestBiome(@NotNull Location origin, @NotNull Biome biome, int radius);

    /**
     * Locates the nearest biome based on an origin, biome type, and radius to search
     * and step
     *
     * @param origin Origin location
     * @param biome Biome to find
     * @param radius radius to search
     * @param step Search step 1 would mean checking every block, 8 would be every 8th block
     * @return Location of biome or null if not found in specified radius
     */
    @Nullable
    Location locateNearestBiome(@NotNull Location origin, @NotNull Biome biome, int radius, int step);





    // Paper start - Add heightmap API
    /**
     * Returns the highest block's y-coordinate at the specified block coordinates that match the specified heightmap's conditions.
     * <p>
     * <b>implNote:</b> Implementations are recommended to use an iterative search as a fallback before resorting to
     * throwing an {@code UnsupportedOperationException}.
     * </p>
     *
     * @param x The block's x-coordinate.
     * @param z The block's z-coordinate.
     * @param heightmap The specified heightmap to use. See {@link com.destroystokyo.paper.HeightmapType}
     * @return The highest block's y-coordinate at (x, z) that matches the specified heightmap's conditions.
     * @throws UnsupportedOperationException If the heightmap type is not supported.
     * @deprecated Upstream has added support for this, use {@link World#getHighestBlockYAt(int, int, HeightMap)}
     *
     * @see com.destroystokyo.paper.HeightmapType
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    public int getHighestBlockYAt(int x, int z, @NotNull com.destroystokyo.paper.HeightmapType heightmap) throws UnsupportedOperationException;

    /**
     * Returns the highest block's y-coordinate at the specified block coordinates that match the specified heightmap's conditions.
     * Note that the y-coordinate of the specified location is ignored.
     * <p>
     * <b>implNote:</b> Implementations are recommended to use an iterative search as a fallback before resorting to
     * throwing an {@code UnsupportedOperationException}.
     * </p>
     *
     * @param location The specified block coordinates.
     * @param heightmap The specified heightmap to use. See {@link com.destroystokyo.paper.HeightmapType}
     * @return The highest block's y-coordinate at {@code location} that matches the specified heightmap's conditions.
     * @throws UnsupportedOperationException If the heightmap type is not supported.
     * @deprecated Upstream has added support for this, use {@link World#getHighestBlockYAt(Location, HeightMap)}
     * @see com.destroystokyo.paper.HeightmapType
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    default int getHighestBlockYAt(@NotNull Location location, @NotNull com.destroystokyo.paper.HeightmapType heightmap) throws UnsupportedOperationException {
        return this.getHighestBlockYAt(location.getBlockX(), location.getBlockZ(), heightmap);
    }

    /**
     * Returns the highest {@link Block} at the specified block coordinates that match the specified heightmap's conditions.
     * <p>
     * <b>implNote:</b> Implementations are recommended to use an iterative search as a fallback before resorting to
     * throwing an {@code UnsupportedOperationException}.
     * </p>
     * @param x The block's x-coordinate.
     * @param z The block's z-coordinate.
     * @param heightmap The specified heightmap to use. See {@link com.destroystokyo.paper.HeightmapType}
     * @return The highest {@link Block} at (x, z) that matches the specified heightmap's conditions.
     * @throws UnsupportedOperationException If the heightmap type is not supported.
     * @deprecated Upstream has added support for this, use {@link World#getHighestBlockAt(int, int, HeightMap)}
     * @see com.destroystokyo.paper.HeightmapType
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    @NotNull
    default Block getHighestBlockAt(int x, int z, @NotNull com.destroystokyo.paper.HeightmapType heightmap) throws UnsupportedOperationException {
        return this.getBlockAt(x, this.getHighestBlockYAt(x, z, heightmap), z);
    }

    /**
     * Returns the highest {@link Block} at the specified block coordinates that match the specified heightmap's conditions.
     * Note that the y-coordinate of the specified location is ignored.
     * <p>
     * <b>implNote:</b> Implementations are recommended to use an iterative search as a fallback before resorting to
     * throwing an {@code UnsupportedOperationException}.
     * </p>
     * @param location The specified block coordinates.
     * @param heightmap The specified heightmap to use. See {@link com.destroystokyo.paper.HeightmapType}
     * @return The highest {@link Block} at {@code location} that matches the specified heightmap's conditions.
     * @throws UnsupportedOperationException If the heightmap type is not supported.
     * @deprecated Upstream has added support for this, use {@link World#getHighestBlockAt(Location, HeightMap)}
     * @see com.destroystokyo.paper.HeightmapType
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    @NotNull
    default Block getHighestBlockAt(@NotNull Location location, @NotNull com.destroystokyo.paper.HeightmapType heightmap) throws UnsupportedOperationException {
        return this.getHighestBlockAt(location.getBlockX(), location.getBlockZ(), heightmap);
    }

    /**
     * Checks if the world:
     * <ul>
     *     <li>evaporates water</li>
     *     <li>dries sponges</li>
     *     <li>has lava spread faster and further</li>
     * </ul>
     *
     * @return true if ultrawarm, false if not
     * @deprecated use {@link #isUltraWarm()}
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    boolean isUltrawarm();

    /**
     * Checks if the world has skylight access
     *
     * @return whether there is skylight
     * @deprecated use {@link #hasSkyLight()}
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    boolean hasSkylight();

    /**
     * Checks if the world has a bedrock ceiling
     *
     * @return whether the world has a bedrock ceiling
     * @deprecated use {@link #hasCeiling()}
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    boolean hasBedrockCeiling();

    /**
     * Checks if beds work
     *
     * @return whether beds work
     * @deprecated use {@link #isBedWorks()}
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    boolean doesBedWork();

    /**
     * Checks if respawn anchors work
     *
     * @return whether respawn anchors work
     * @deprecated use {@link #isRespawnAnchorWorks()}
     */
    @Deprecated(forRemoval = true) @org.jetbrains.annotations.ApiStatus.ScheduledForRemoval(inVersion = "1.21")
    boolean doesRespawnAnchorWork();
}
