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

    /**
     * Paper CraftLimitedRegion#saveEntities(끊기 전): 살아 있는 소환 엔티티마다 addFreshEntityWithPassengers — 생성 중 청크에 NBT 로 담긴다.
     * 영역 밖으로 옮겨 놓았으면 Paper 처럼 IllegalStateException. 인벤토리를 꺼내 간 블록 상태의 내용도 여기서 영역에 싣는다.
     */
    public void saveEntities() {
        DecorationRegion d = h();
        for (org.bukkit.craftbukkit.block.CraftBlockEntityState state : held) {
            if (getType(state.getX(), state.getY(), state.getZ()) == state.getType()) d.setBlockEntity(state.getX(), state.getY(), state.getZ(), state.furnaceSnapshotCopy());
        }
        held.clear();
        for (net.minecraft.world.entity.Entity e : entities) {
            if (!e.isAlive()) continue;
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            if (!e.save(tag)) continue;   // 탄 엔티티는 탈것과 함께 저장된다(바닐라 save 와 같다)
            if (!d.addEntity(tag.furnace())) throw new IllegalStateException("Entity " + e + " is not in the region");
        }
        entities.clear();
    }

    /** 사본 인벤토리를 꺼내 간 블록 상태(Paper 는 그 인벤토리가 영역의 블록 엔티티라 바로 남는다). */
    private final java.util.Set<org.bukkit.craftbukkit.block.CraftBlockEntityState> held = new java.util.LinkedHashSet<>();

    /** 호환 모듈 전용: 위 목록에 넣는다. */
    public void furnaceHold(org.bukkit.craftbukkit.block.CraftBlockEntityState state) { held.add(state); }

    /** 호환 모듈 전용: 이 영역에서 뜬 상태의 update — 영역에 블록(과 블록 엔티티 내용)을 쓴다. */
    public boolean furnaceUpdate(org.bukkit.craftbukkit.block.CraftBlockState state, boolean force) {
        int x = state.getX(), y = state.getY(), z = state.getZ();
        if (!isInRegion(x, y, z)) return false;
        if (!force && getType(x, y, z) != state.getType()) return false;
        setBlockData(x, y, z, state.getBlockData());
        if (state instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState entity) h().setBlockEntity(x, y, z, entity.furnaceSnapshotCopy());
        return true;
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
     * 생물이 아닌 종류(투사체·걸개·아이템 등)는 그 자리에 NMS 엔티티를 바로 만든다(아이템은 Paper 처럼 흙 한 개, 걸개는 받칠 면이 있어야 한다).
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
        net.minecraft.world.entity.Entity nms = made != null
                ? net.minecraft.world.entity.EntityType.create(net.minecraft.nbt.CompoundTag.fromFurnace(made), level()).orElse(null)
                : plain(location, type, clazz);
        if (nms == null) throw new IllegalArgumentException("Cannot spawn an entity for " + clazz.getName());
        Object bukkit = nms.getBukkitEntity();
        if (!clazz.isInstance(bukkit)) throw new IllegalArgumentException("Cannot spawn an entity for " + clazz.getName());
        T out = clazz.cast(bukkit);
        if (function != null) function.accept(out);
        entities.add(nms);
        return out;
    }

    private net.minecraft.server.level.ServerLevel level() { return ((org.bukkit.craftbukkit.CraftWorld) world).getHandle(); }

    /** 생물이 아닌 종류(Paper CraftRegionAccessor#createEntity 의 종류별 생성자 자리). 만들 수 없는 종류면 null. */
    private net.minecraft.world.entity.Entity plain(Location location, org.bukkit.entity.EntityType type, Class<?> clazz) {
        var kind = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(new net.minecraft.resources.ResourceLocation(type.getKey().toString()));
        net.minecraft.world.entity.Entity e = kind.create(level());
        if (e == null || e instanceof net.minecraft.world.entity.LivingEntity) return null;
        e.absMoveTo(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
        if (e instanceof net.minecraft.world.entity.item.ItemEntity item) {
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            net.minecraft.nbt.CompoundTag stack = new net.minecraft.nbt.CompoundTag();
            stack.putString("id", "minecraft:dirt");
            stack.putByte("Count", (byte) 1);
            if (item.save(tag)) {
                tag.put("Item", stack);
                e = net.minecraft.world.entity.EntityType.create(tag, level()).orElse(null);
            }
        }
        if (org.bukkit.entity.Hanging.class.isAssignableFrom(type.getEntityClass())) e = hang(e, location, type, clazz);
        return e;
    }

    /** 걸개: 영역의 블록으로 받칠 면을 고른다(매듭은 면이 없다). 액자·그림은 저장 NBT 의 방향 칸으로 준다. */
    private net.minecraft.world.entity.Entity hang(net.minecraft.world.entity.Entity e, Location location, org.bukkit.entity.EntityType type, Class<?> clazz) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        if (!e.save(tag)) return e;
        int x = location.getBlockX(), y = location.getBlockY(), z = location.getBlockZ();
        tag.putInt("TileX", x);
        tag.putInt("TileY", y);
        tag.putInt("TileZ", z);
        if (type != org.bukkit.entity.EntityType.LEASH_HITCH) {
            boolean painting = type == org.bukkit.entity.EntityType.PAINTING;
            // 면: 걸개가 바라보는 쪽(받치는 블록은 그 반대). 2D 번호 남0 서1 북2 동3, 3D 번호 아래0 위1 북2 남3 서4 동5
            org.bukkit.block.BlockFace[] faces = painting
                    ? new org.bukkit.block.BlockFace[] {org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.WEST}
                    : new org.bukkit.block.BlockFace[] {org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.SOUTH,
                            org.bukkit.block.BlockFace.WEST, org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.DOWN};
            org.bukkit.block.BlockFace found = null;
            for (org.bukkit.block.BlockFace face : faces) {
                int bx = x - face.getModX(), by = y - face.getModY(), bz = z - face.getModZ();
                if (isInRegion(bx, by, bz) && getType(bx, by, bz).isSolid()) {
                    found = face;
                    break;
                }
            }
            if (found == null) throw new IllegalArgumentException("Cannot spawn hanging entity for " + clazz.getName() + " at " + location + " (no free face)");
            byte number = (byte) switch (found) {
                case SOUTH -> painting ? 0 : 3;
                case WEST -> painting ? 1 : 4;
                case EAST -> painting ? 3 : 5;
                case UP -> 1;
                case DOWN -> 0;
                default -> 2;
            };
            tag.putByte(painting ? "facing" : "Facing", number);
        }
        return net.minecraft.world.entity.EntityType.create(tag, level()).orElse(null);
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
        List<BlockState> out = new java.util.ArrayList<>();
        for (org.domi.furnace.api.world.BlockPos p : h().blockEntityPositions()) out.add(getBlockState(p.x(), p.y(), p.z()));
        return out;
    }

    @Override
    public Biome getBiome(int x, int y, int z) {
        check(x, y, z);
        return org.domi.furnace.compat.paper.BukkitChunkGenerators.biomeOf(h().biome(x, y, z));
    }

    @Override
    public Biome getComputedBiome(int x, int y, int z) {
        check(x, y, z);
        return org.domi.furnace.compat.paper.BukkitChunkGenerators.biomeOf(h().computedBiome(x, y, z));
    }

    /** UnsafeValues#getBiomeKey 용: 영역이 가진 바이옴 키 그대로. */
    public String biomeKey(int x, int y, int z) {
        check(x, y, z);
        return h().biome(x, y, z);
    }

    /** UnsafeValues#setBiomeKey 용. */
    public void setBiomeKey(int x, int y, int z, String biomeKey) {
        check(x, y, z);
        h().setBiome(x, y, z, biomeKey);
    }

    @Override
    public void setBiome(int x, int y, int z, Biome biome) {
        if (biome == Biome.CUSTOM) throw new IllegalArgumentException("Cannot set the biome to " + biome);
        setBiomeKey(x, y, z, biome.getKey().toString());
    }

    /** Paper: 그 칸의 상태(블록 엔티티 내용 포함, update 는 이 영역에 쓴다). */
    @Override
    public BlockState getBlockState(int x, int y, int z) {
        check(x, y, z);
        DecorationRegion d = h();
        if (d instanceof org.domi.furnace.compat.nms.NmsDecorationRegion r) return r.blockState(x, y, z);
        return stateOf(x, y, z, getBlockData(x, y, z), d.blockEntity(x, y, z));
    }

    /** 영역에 이어진 상태: 블록 엔티티가 있는 블록은 남긴 NBT 로(없거나 다른 종류면 갓 만든 것). */
    private org.bukkit.craftbukkit.block.CraftBlockState stateOf(int x, int y, int z, BlockData data, org.domi.furnace.api.nbt.NbtCompound saved) {
        org.domi.furnace.api.world.BlockPos at = new org.domi.furnace.api.world.BlockPos(x, y, z);
        String dimension = ((org.bukkit.craftbukkit.CraftWorld) world).furnaceHandle().dimension();
        String kind = Compat.furnace().gameRegistries().blockEntityType(((CompatBlockData) data).furnace().type());
        java.util.function.Supplier<org.bukkit.craftbukkit.block.CraftBlockState> make =
                () -> org.domi.furnace.compat.paper.CompatBlockStates.create(dimension, at, data);
        org.bukkit.craftbukkit.block.CraftBlockState state;
        if (kind == null) {
            state = make.get();
        } else {
            org.domi.furnace.api.nbt.NbtCompound tag = saved != null && (!saved.contains("id") || kind.equals(saved.getString("id")))
                    ? saved.copy() : new org.domi.furnace.api.nbt.NbtCompound();
            tag.putString("id", kind);
            tag.putInt("x", x);
            tag.putInt("y", y);
            tag.putInt("z", z);
            state = org.bukkit.craftbukkit.block.CraftBlockEntityState.furnaceWith(tag, make);
        }
        state.furnaceAttach(this);
        return state;
    }

    @Override
    public void setBlockState(int x, int y, int z, BlockState state) {
        check(x, y, z);
        BlockData now = getBlockData(x, y, z);
        if (!state.getBlockData().matches(now)) {
            throw new IllegalArgumentException("BlockData does not match! Expected " + state.getBlockData().getAsString(false) + ", got " + now.getAsString(false));
        }
        if (state instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState entity) h().setBlockEntity(x, y, z, entity.furnaceSnapshotCopy());
    }

    @Override
    public void scheduleBlockUpdate(int x, int y, int z) {
        check(x, y, z);
        h().scheduleBlockTick(x, y, z);
    }

    @Override
    public void scheduleFluidUpdate(int x, int y, int z) {
        check(x, y, z);
        h().scheduleFluidTick(x, y, z);
    }

    // ------------------------------------------------------------------ 엔티티 조회(Paper getNMSEntities: 청크에 담긴 것 + 소환한 것)

    private boolean loaded;

    /** Paper loadEntities: 영역 청크에 담긴 생성 엔티티를 객체로 올린다(saveEntities 가 다시 담는다). 처음 물을 때 한 번. */
    public void loadEntities() {
        if (loaded) return;
        loaded = true;
        for (org.domi.furnace.api.nbt.NbtCompound tag : h().takeEntities()) {
            net.minecraft.world.entity.Entity e = net.minecraft.world.entity.EntityType.create(net.minecraft.nbt.CompoundTag.fromFurnace(tag), level()).orElse(null);
            if (e != null) entities.add(e);
            else h().addEntity(tag);
        }
    }

    /** Paper getNMSEntities: 이미 있던 것과 소환해 둔 것의 사본. */
    public java.util.Collection<net.minecraft.world.entity.Entity> getNMSEntities() {
        loadEntities();
        return new java.util.ArrayList<>(entities);
    }

    @Override
    public List<org.bukkit.entity.Entity> getEntities() {
        loadEntities();
        List<org.bukkit.entity.Entity> out = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.Entity e : entities) out.add(e.getBukkitEntity());
        return out;
    }

    @Override
    public List<org.bukkit.entity.LivingEntity> getLivingEntities() {
        return new java.util.ArrayList<>(getEntitiesByClass(org.bukkit.entity.LivingEntity.class));
    }

    @Override
    public <T extends org.bukkit.entity.Entity> java.util.Collection<T> getEntitiesByClass(Class<T> cls) {
        List<T> out = new java.util.ArrayList<>();
        for (org.bukkit.entity.Entity e : getEntities()) if (cls.isInstance(e)) out.add(cls.cast(e));
        return out;
    }

    @Override
    public java.util.Collection<org.bukkit.entity.Entity> getEntitiesByClasses(Class<?>... classes) {
        List<org.bukkit.entity.Entity> out = new java.util.ArrayList<>();
        for (org.bukkit.entity.Entity e : getEntities()) {
            for (Class<?> c : classes) {
                if (c.isInstance(e)) {
                    out.add(e);
                    break;
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 나무(Paper CraftRegionAccessor#generateTree)

    @Override
    public boolean generateTree(Location location, java.util.Random random, org.bukkit.TreeType type) {
        return grow(location, random, type, false) != null;
    }

    @Override
    public boolean generateTree(Location location, java.util.Random random, org.bukkit.TreeType type,
            org.bukkit.util.Consumer<BlockState> stateConsumer) {
        if (stateConsumer == null) return generateTree(location, random, type);
        return growThrough(location, random, type, state -> {
            stateConsumer.accept(state);
            return true;
        });
    }

    @Override
    public boolean generateTree(Location location, java.util.Random random, org.bukkit.TreeType type,
            java.util.function.Predicate<? super BlockState> statePredicate) {
        if (statePredicate == null) return generateTree(location, random, type);
        return growThrough(location, random, type, statePredicate);
    }

    private java.util.Map<org.domi.furnace.api.world.BlockPos, org.domi.furnace.api.world.BlockData> grow(Location location, java.util.Random random,
            org.bukkit.TreeType type, boolean dryRun) {
        String id = org.domi.furnace.compat.paper.WorldEnums.treeFeature(type);
        return h().placeFeature(id == null ? "minecraft:chorus_plant" : id, random, location.getBlockX(), location.getBlockY(), location.getBlockZ(), dryRun);
    }

    /** 놓아 보고(영역은 그대로) 칸마다 술어가 참인 상태만 영역에 쓴다. */
    private boolean growThrough(Location location, java.util.Random random, org.bukkit.TreeType type, java.util.function.Predicate<? super BlockState> keep) {
        var writes = grow(location, random, type, true);
        if (writes == null) return false;
        for (var w : writes.entrySet()) {
            int x = w.getKey().x(), y = w.getKey().y(), z = w.getKey().z();
            if (!isInRegion(x, y, z)) continue;
            var state = stateOf(x, y, z, CompatBlockData.of(w.getValue()), null);
            if (keep.test(state)) furnaceUpdate(state, true);
        }
        return true;
    }

    @Override
    public io.papermc.paper.world.MoonPhase getMoonPhase() {
        return io.papermc.paper.world.MoonPhase.getPhase(getWorld().getFullTime() / 24000L);
    }

    @Override
    public boolean lineOfSightExists(Location from, Location to) {
        com.google.common.base.Preconditions.checkArgument(from != null, "from parameter in lineOfSightExists cannot be null");
        com.google.common.base.Preconditions.checkArgument(to != null, "to parameter in lineOfSightExists cannot be null");
        if (from.getWorld() != to.getWorld()) return false;
        if (from.toVector().distanceSquared(to.toVector()) > 128.0 * 128.0) return false;
        return h().lineOfSight(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ());
    }

    @Override
    public boolean hasCollisionsIn(org.bukkit.util.BoundingBox box) {
        return h().collides(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ());
    }

    @Override
    public net.minecraft.world.entity.Entity makeEntity(Location location, Class<? extends org.bukkit.entity.Entity> clazz) {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        org.bukkit.entity.EntityType type = typeOf(clazz);
        if (type == null) throw new IllegalArgumentException("Cannot spawn an entity for " + clazz.getName());
        var made = h().createEntity(type.getKey().toString(), location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch(), false);
        net.minecraft.world.entity.Entity nms = made != null
                ? net.minecraft.world.entity.EntityType.create(net.minecraft.nbt.CompoundTag.fromFurnace(made), level()).orElse(null)
                : plain(location, type, clazz);
        if (nms == null) throw new IllegalArgumentException("Cannot spawn an entity for " + clazz.getName());
        return nms;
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
