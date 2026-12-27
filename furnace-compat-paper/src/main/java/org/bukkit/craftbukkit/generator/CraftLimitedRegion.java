package org.bukkit.craftbukkit.generator;

import java.util.List;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.CraftRegionAccessor;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.LimitedRegion;
import org.domi.furnace.api.worldgen.DecorationRegion;
import org.domi.furnace.api.worldgen.GenerationHeightmap;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatBlockData;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/**
 * Paper CraftLimitedRegion — 중심 청크 둘레 16칸(3×3 청크), y 는 월드 높이 안. populate 가 끝나면 끊긴다(T-264 P2c: 옛 BukkitChunkGenerators.Region).
 * 상위는 Paper 처럼 {@link CraftRegionAccessor}. Furnace 생성자(월드·생성 영역 손잡이)는 패키지 전용이라 호환 모듈은 CraftAccess 로 만든다.
 */
public class CraftLimitedRegion extends CraftRegionAccessor implements LimitedRegion {
    private static final int BUFFER = 16;
    private final World world;
    private volatile DecorationRegion handle;
    private final int centerX, centerZ;
    private final int minX, minY, minZ, maxX, maxY, maxZ;   // 끝은 제외(BoundingBox#contains)

    CraftLimitedRegion(World world, DecorationRegion handle) {
        this.world = world;
        this.handle = handle;
        this.centerX = handle.originChunkX();
        this.centerZ = handle.originChunkZ();
        this.minX = (centerX << 4) - BUFFER;
        this.minZ = (centerZ << 4) - BUFFER;
        this.maxX = (centerX << 4) + BUFFER + 16;
        this.maxZ = (centerZ << 4) + BUFFER + 16;
        this.minY = handle.minY();
        this.maxY = handle.maxY() + 1;
    }

    /** Paper: 플러그인이 건넨 NMS 레벨의 영역(구조물 변형기를 직접 쓸 때). */
    public CraftLimitedRegion(net.minecraft.world.level.WorldGenLevel access, net.minecraft.world.level.ChunkPos center) {
        this(access.getMinecraftWorld().getWorld(), new org.domi.furnace.compat.nms.NmsDecorationRegion(access, center));
    }

    /** Paper: 이어진 NMS 레벨. 서버 생성기가 준 영역에는 NMS 레벨이 없다. */
    public net.minecraft.world.level.WorldGenLevel getHandle() {
        if (h() instanceof org.domi.furnace.compat.nms.NmsDecorationRegion r) return r.level();
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftLimitedRegion#getHandle", "the server's own generation region has no NMS level");
    }

    /** Paper: 생성 단계가 끝나면 끊는다 — 그 뒤 읽기·쓰기는 IllegalStateException. */
    public void breakLink() { handle = null; }

    /** 소환해 둔 엔티티(Paper entities) — populate 가 다 끝나면 {@link #saveEntities} 가 청크에 넣는다. 생성 스레드 하나만 쓴다. */
    private final List<net.minecraft.world.entity.Entity> entities = new java.util.ArrayList<>();

    private boolean entitiesLoaded;
    /** 읽어 온 엔티티 중 영역 상자 밖의 것 — 그대로 되돌려 놓는다. */
    private final List<org.domi.furnace.api.nbt.NbtCompound> outsideEntities = new java.util.ArrayList<>();

    /** Paper loadEntities: 둘레 3×3 청크에 이미 담긴 생성 엔티티(구조물 등)를 객체로 읽어 온다. 청크에서는 빼고 {@link #saveEntities} 가 다시 담는다. */
    public void loadEntities() {
        if (entitiesLoaded) return;
        var level = ((org.bukkit.craftbukkit.CraftWorld) world).getHandle();
        for (var tag : h().takeEntities()) {
            var made = net.minecraft.world.entity.EntityType.create(net.minecraft.nbt.CompoundTag.fromFurnace(tag), level).orElse(null);
            if (made != null && contains(made.getX(), made.getY(), made.getZ())) entities.add(made);
            else outsideEntities.add(tag);
        }
        entitiesLoaded = true;
    }

    /** Paper getNMSEntities: 이미 있던 것과 소환해 둔 것의 사본. */
    public java.util.Collection<net.minecraft.world.entity.Entity> getNMSEntities() {
        loadEntities();
        return new java.util.ArrayList<>(entities);
    }

    /**
     * Paper CraftLimitedRegion#saveEntities(끊기 전): 살아 있는 소환 엔티티마다 addFreshEntityWithPassengers — 생성 중 청크에 NBT 로 담긴다.
     * 영역 밖으로 옮겨 놓았으면 Paper 처럼 IllegalStateException.
     */
    public void saveEntities() {
        DecorationRegion d = h();
        for (net.minecraft.world.entity.Entity e : entities) {
            if (!e.isAlive()) continue;
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            if (!e.save(tag)) continue;   // 탄 엔티티는 탈것과 함께 저장된다(바닐라 save 와 같다)
            if (!d.addEntity(tag.furnace())) throw new IllegalStateException("Entity " + e + " is not in the region");
        }
        entities.clear();
        for (var tag : outsideEntities) d.addEntity(tag);
        outsideEntities.clear();
        entitiesLoaded = false;
    }

    // ------------------------------------------------------------------ 엔티티 소환(Paper CraftRegionAccessor#spawn → CraftLimitedRegion#addEntityToWorld)

    @Override
    public org.bukkit.entity.Entity spawnEntity(Location location, org.bukkit.entity.EntityType type) { return spawnEntity(location, type, true); }

    @Override
    public org.bukkit.entity.Entity spawnEntity(Location location, org.bukkit.entity.EntityType type, boolean randomizeData) {
        if (type == null || type == org.bukkit.entity.EntityType.UNKNOWN) throw new IllegalArgumentException("Cannot spawn an entity of type " + type);
        return spawn(location, type, org.bukkit.entity.Entity.class, null, randomizeData);
    }

    @Override
    public <T extends org.bukkit.entity.Entity> T spawn(Location location, Class<T> clazz) { return spawn(location, clazz, (java.util.function.Consumer<? super T>) null, true); }

    @Override
    public <T extends org.bukkit.entity.Entity> T spawn(Location location, Class<T> clazz, org.bukkit.util.Consumer<T> function) {
        return spawn(location, clazz, function == null ? null : function::accept, true);
    }

    @Override
    public <T extends org.bukkit.entity.Entity> T spawn(Location location, Class<T> clazz, org.bukkit.util.Consumer<T> function,
            org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) {
        return spawn(location, clazz, function == null ? null : function::accept, true);
    }

    @Override
    public <T extends org.bukkit.entity.Entity> T spawn(Location location, Class<T> clazz, boolean randomizeData, org.bukkit.util.Consumer<T> function) {
        return spawn(location, clazz, function == null ? null : function::accept, randomizeData);
    }

    /**
     * Paper 순서: 영역 검사 → 만들기(생물: absMoveTo·머리 방향) → randomize 면 몹 finalizeSpawn(COMMAND, 생성 영역의 난수·난이도) → function →
     * 목록에 넣기(저장은 populate 가 끝난 뒤). 돌려주는 Bukkit 엔티티는 아직 월드에 없는 엔티티다(쓰기는 저장할 때 함께 담긴다).
     * 생물이 아닌 종류(투사체·걸개·아이템 등 Paper 가 종류마다 따로 만드는 것)는 아직 길이 없다(UnsupportedFeature).
     */
    private <T extends org.bukkit.entity.Entity> T spawn(Location location, Class<T> clazz, java.util.function.Consumer<? super T> function, boolean randomize) {
        if (clazz == null) throw new IllegalArgumentException("Entity class cannot be null");
        org.bukkit.entity.EntityType type = typeOf(clazz);
        if (type == null) throw new IllegalArgumentException("Cannot spawn an entity for " + clazz.getName());
        return spawn(location, type, clazz, function, randomize);
    }

    private <T extends org.bukkit.entity.Entity> T spawn(Location location, org.bukkit.entity.EntityType type, Class<T> clazz,
            java.util.function.Consumer<? super T> function, boolean randomize) {
        if (location == null) throw new IllegalArgumentException("Location cannot be null");
        if (!isInRegion(location)) {
            throw new IllegalArgumentException("Coordinates " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ() + " are not in the region");
        }
        org.domi.furnace.api.nbt.NbtCompound made = h().createEntity(type.getKey().toString(), location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch(), randomize);
        if (made == null) {
            throw new UnsupportedFeature("LimitedRegion#spawn(" + clazz.getSimpleName() + ")", "only living entities can be spawned in a region being generated yet (T-218)");
        }
        net.minecraft.world.entity.Entity nms = net.minecraft.world.entity.EntityType
                .create(net.minecraft.nbt.CompoundTag.fromFurnace(made), ((org.bukkit.craftbukkit.CraftWorld) world).getHandle())
                .orElseThrow(() -> new IllegalArgumentException("Cannot spawn an entity for " + clazz.getName()));
        Object bukkit = nms.getBukkitEntity();
        if (!clazz.isInstance(bukkit)) throw new IllegalArgumentException("Cannot spawn an entity for " + clazz.getName());
        T out = clazz.cast(bukkit);
        if (function != null) function.accept(out);
        entities.add(nms);
        return out;
    }

    /** Bukkit 형 이름이 종류 이름과 다른 것(Paper EntityType 의 엔티티 클래스). */
    private static final java.util.Map<String, String> RENAMED = java.util.Map.of(
            "MushroomCow", "MOOSHROOM", "PigZombie", "ZOMBIFIED_PIGLIN", "Snowman", "SNOW_GOLEM");

    /**
     * Bukkit 형 → 종류: org.bukkit.entity 의 형 이름을 대문자 밑줄 이름으로(ZombieVillager → ZOMBIE_VILLAGER, 이름이 다른 셋은 표로). 소환할 수 없는 종류·
     * 종류가 하나로 정해지지 않는 형(Entity·Mob 등)은 null. 만든 Bukkit 객체가 그 형이 아니면 부르는 쪽이 거절한다.
     */
    private static org.bukkit.entity.EntityType typeOf(Class<?> clazz) {
        if (!clazz.isInterface() || !"org.bukkit.entity".equals(clazz.getPackageName())) return null;
        String simple = clazz.getSimpleName();
        String name = RENAMED.getOrDefault(simple, simple.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(java.util.Locale.ROOT));
        try {
            org.bukkit.entity.EntityType t = org.bukkit.entity.EntityType.valueOf(name);
            return t.isSpawnable() ? t : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 이어진 생성 영역(끊겼으면 IllegalStateException) — 구조물을 이 영역에 놓을 때(CraftAccess). */
    DecorationRegion furnaceRegion() { return h(); }

    private DecorationRegion h() {
        DecorationRegion d = handle;
        if (d == null) throw new IllegalStateException("GeneratorAccessSeed no longer present, are you using it in a different tick?");
        return d;
    }

    private boolean contains(double x, double y, double z) { return x >= minX && x < maxX && y >= minY && y < maxY && z >= minZ && z < maxZ; }

    private void check(int x, int y, int z) {
        if (!isInRegion(x, y, z)) throw new IllegalArgumentException("Coordinates " + x + ", " + y + ", " + z + " are not in the region");
    }

    private void checkColumn(int x, int z) {
        // CraftLimitedRegion: 상자 가운데 y 로 본다
        if (!isInRegion(x, (int) Math.floor((minY + maxY) / 2.0), z)) throw new IllegalArgumentException("Coordinates " + x + ", " + z + " are not in the region");
    }

    @Override public int getBuffer() { return BUFFER; }
    @Override public boolean isInRegion(Location location) { return contains(location.getX(), location.getY(), location.getZ()); }
    @Override public boolean isInRegion(int x, int y, int z) { return contains(x, y, z); }
    @Override public int getCenterChunkX() { return centerX; }
    @Override public int getCenterChunkZ() { return centerZ; }

    /** CraftLimitedRegion: 연결(생성 중 영역)을 거쳐 그 월드 — 끊긴 뒤에는 IllegalStateException. */
    @Override
    public World getWorld() {
        h();
        return world;
    }

    /** CraftRegionAccessor: 그 월드(차원) 키 — 끊긴 뒤에는 IllegalStateException. */
    @Override
    public org.bukkit.NamespacedKey getKey() {
        h();
        return world.getKey();
    }

    @Override
    public List<BlockState> getTileEntities() {
        throw new UnsupportedFeature("LimitedRegion#getTileEntities", "block entities of a region being generated are not available yet (T-218)");
    }

    @Override
    public Biome getBiome(int x, int y, int z) {
        check(x, y, z);
        return org.domi.furnace.compat.paper.BukkitChunkGenerators.biomeOf(h().biome(x, y, z));
    }

    /** UnsafeValues#getBiomeKey 용: 영역이 가진 바이옴 키 그대로. */
    public String biomeKey(int x, int y, int z) {
        check(x, y, z);
        return h().biome(x, y, z);
    }

    /** UnsafeValues#setBiomeKey 용 — setBiome 과 같은 한계(T-218). */
    public void setBiomeKey(int x, int y, int z, String biomeKey) {
        check(x, y, z);
        throw new UnsupportedFeature("LimitedRegion#setBiome", "changing biomes while decorating is not available yet (T-218)");
    }

    @Override
    public void setBiome(int x, int y, int z, Biome biome) {
        if (biome == Biome.CUSTOM) throw new IllegalArgumentException("Cannot set the biome to " + biome);
        check(x, y, z);
        throw new UnsupportedFeature("LimitedRegion#setBiome", "changing biomes while decorating is not available yet (T-218)");
    }

    /** Paper: 그 칸의 상태(블록 엔티티 내용 포함, update 는 이 영역에 쓴다). 서버 생성기가 준 영역은 블록 엔티티를 아직 읽을 수 없어 던진다(T-218). */
    @Override
    public BlockState getBlockState(int x, int y, int z) {
        if (!(h() instanceof org.domi.furnace.compat.nms.NmsDecorationRegion r)) return LimitedRegion.super.getBlockState(x, y, z);
        check(x, y, z);
        return r.blockState(x, y, z);
    }

    @Override
    public BlockData getBlockData(int x, int y, int z) {
        check(x, y, z);
        return CompatBlockData.of(h().block(x, y, z));
    }

    @Override
    public Material getType(int x, int y, int z) {
        check(x, y, z);
        return Compat.material(h().blockType(x, y, z));
    }

    @Override
    public void setBlockData(int x, int y, int z, BlockData blockData) {
        check(x, y, z);
        h().setBlock(x, y, z, org.domi.furnace.compat.paper.BukkitChunkGenerators.furnaceData(blockData));
    }

    @Override
    public int getHighestBlockYAt(int x, int z) {
        checkColumn(x, z);
        return h().height(GenerationHeightmap.MOTION_BLOCKING, x, z);
    }

    @Override
    public int getHighestBlockYAt(Location location) {
        if (!isInRegion(location)) {
            throw new IllegalArgumentException("Coordinates " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ() + " are not in the region");
        }
        return h().height(GenerationHeightmap.MOTION_BLOCKING, location.getBlockX(), location.getBlockZ());
    }

    @Override
    public int getHighestBlockYAt(int x, int z, HeightMap heightMap) {
        checkColumn(x, z);
        return h().height(GenerationHeightmap.valueOf(heightMap.name()), x, z);
    }

    @Override
    public int getHighestBlockYAt(Location location, HeightMap heightMap) {
        if (!isInRegion(location)) {
            throw new IllegalArgumentException("Coordinates " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ() + " are not in the region");
        }
        return h().height(GenerationHeightmap.valueOf(heightMap.name()), location.getBlockX(), location.getBlockZ());
    }
}
