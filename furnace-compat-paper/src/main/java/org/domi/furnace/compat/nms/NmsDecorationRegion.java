package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.worldgen.DecorationRegion;
import org.domi.furnace.api.worldgen.GenerationHeightmap;
import org.domi.furnace.compat.paper.CompatBlockData;

/**
 * 플러그인이 건넨 NMS 레벨을 장식 영역으로 보는 것 — Paper {@code new CraftLimitedRegion(WorldGenLevel, ChunkPos)}(2026-12-22). 읽기·쓰기는 모두 그 레벨의
 * 메서드로 간다. 영역 검사는 {@code CraftLimitedRegion} 이 먼저 하고, 쓸 수 있는 칸인지는 그 레벨이 정한다({@code ensureCanWrite}).
 */
public final class NmsDecorationRegion implements DecorationRegion {

    private final WorldGenLevel level;
    private final ChunkPos center;

    public NmsDecorationRegion(WorldGenLevel level, ChunkPos center) {
        this.level = java.util.Objects.requireNonNull(level, "level");
        this.center = center;
    }

    public WorldGenLevel level() { return level; }

    @Override public String world() { return level.getLevel().getWorld().getKey().toString(); }

    @Override public int originChunkX() { return center.x; }

    @Override public int originChunkZ() { return center.z; }

    @Override public long seed() { return level.getSeed(); }

    @Override
    public long decorationSeed() {
        // 바닐라 장식 난수(ChunkGenerator#applyBiomeDecoration)
        return new net.minecraft.world.level.levelgen.WorldgenRandom(new net.minecraft.world.level.levelgen.XoroshiroRandomSource(0L))
                .setDecorationSeed(seed(), center.x << 4, center.z << 4);
    }

    @Override public int minY() { return level.getMinY(); }

    @Override public int maxY() { return level.getMaxY(); }

    private boolean near(int x, int y, int z, int chunks) {
        return y >= minY() && y <= maxY() && Math.abs((x >> 4) - center.x) <= chunks && Math.abs((z >> 4) - center.z) <= chunks;
    }

    @Override public boolean canRead(int x, int y, int z) { return near(x, y, z, 2); }

    @Override public boolean canWrite(int x, int y, int z) { return near(x, y, z, 1) && level.ensureCanWrite(new BlockPos(x, y, z)); }

    @Override public BlockData block(int x, int y, int z) { return CompatBlockData.ofState(level.getBlockState(new BlockPos(x, y, z))).furnace(); }

    /** Paper {@code CraftBlock.at(level, pos).getState()}. */
    public org.bukkit.craftbukkit.block.CraftBlockState blockState(int x, int y, int z) {
        BlockPos at = new BlockPos(x, y, z);
        var state = org.domi.furnace.compat.paper.CompatBlockStates.create(level.getLevel().getWorld().furnaceHandle().dimension(),
                new org.domi.furnace.api.world.BlockPos(x, y, z), CompatBlockData.ofState(level.getBlockState(at)));
        if (state instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState tile) {
            var be = level.getBlockEntity(at);
            if (be != null) tile.loadData(be.saveWithFullMetadata(level.registryAccess()));
        }
        state.setWorldHandle(level);
        return state;
    }

    @Override public String blockType(int x, int y, int z) { return block(x, y, z).type(); }

    @Override
    public boolean setBlock(int x, int y, int z, BlockData data) {
        // Paper CraftRegionAccessor#setBlockData: 알림 3
        return level.setBlock(new BlockPos(x, y, z), ((CraftBlockData) CompatBlockData.of(data)).getState(), 3);
    }

    @Override
    public String biome(int x, int y, int z) {
        return level.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z)).unwrapKey().map(k -> k.location().toString()).orElse(null);
    }

    @Override public int height(GenerationHeightmap heightmap, int x, int z) { return level.getHeight(Heightmap.Types.valueOf(heightmap.name()), x, z); }

    @Override
    public int highestBlockY(int x, int z) {
        for (int y = maxY(); y >= minY(); y--) if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) return y;
        return minY() - 1;
    }

    @Override
    public NbtCompound createEntity(String type, double x, double y, double z, float yaw, float pitch, boolean randomize) {
        EntityType<?> kind = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(ResourceLocation.parse(type));
        if (!(kind.create(level.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND) instanceof LivingEntity made)) return null;
        made.absMoveTo(x, y, z, yaw, pitch);
        made.setYHeadRot(yaw);
        if (randomize && made instanceof Mob mob) {
            Finalize.run(mob, level);
        }
        CompoundTag out = new CompoundTag();
        return made.furnaceSave(out) ? out.furnace() : null;
    }

    @Override
    public boolean addEntity(NbtCompound entity) {
        Entity made = EntityType.furnaceCreate(CompoundTag.fromFurnace(entity), level.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD).orElse(null);
        return made != null && canWrite(made.getBlockX(), Math.clamp(made.getBlockY(), minY(), maxY()), made.getBlockZ()) && level.addFreshEntity(made);
    }

    /** {@code Mob#finalizeSpawn} — 몸통이 전체 껍데기(Paper)에만 있고 컴파일 틀에는 없어 손잡이로 부른다. */
    private static final class Finalize {
        private static final java.lang.invoke.MethodHandle CALL;
        static {
            try {
                CALL = java.lang.invoke.MethodHandles.publicLookup().findVirtual(Mob.class, "finalizeSpawn", java.lang.invoke.MethodType.methodType(
                        net.minecraft.world.entity.SpawnGroupData.class, net.minecraft.world.level.ServerLevelAccessor.class,
                        net.minecraft.world.DifficultyInstance.class, EntitySpawnReason.class, net.minecraft.world.entity.SpawnGroupData.class));
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        static void run(Mob mob, WorldGenLevel level) {
            try {
                CALL.invoke(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.COMMAND, null);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @Override
    public String computedBiome(int x, int y, int z) {
        return level.getBiome(new BlockPos(x, y, z)).unwrapKey().map(k -> k.location().toString()).orElse(null);
    }

    @Override
    public boolean setBiome(int x, int y, int z, String biome) {
        var holder = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).getOrThrow(
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(biome)));
        level.getChunk(x >> 4, z >> 4).setBiome(x >> 2, y >> 2, z >> 2, holder);
        return true;
    }

    @Override
    public NbtCompound blockEntity(int x, int y, int z) {
        var be = level.getBlockEntity(new BlockPos(x, y, z));
        return be == null ? null : be.saveWithFullMetadata(level.registryAccess()).furnace();
    }

    @Override
    public boolean setBlockEntity(int x, int y, int z, NbtCompound nbt) {
        var be = level.getBlockEntity(new BlockPos(x, y, z));
        if (be == null) return false;
        be.loadWithComponents(CompoundTag.fromFurnace(nbt), level.registryAccess());
        return true;
    }

    @Override
    public java.util.List<org.domi.furnace.api.world.BlockPos> blockEntityPositions() {
        return level.getChunk(center.x, center.z).getBlockEntitiesPos().stream()
                .map(p -> new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ())).toList();
    }

    /** 이 레벨의 엔티티는 이미 월드에 있다 — 꺼내 갈 생성 청크가 없다. */
    @Override
    public java.util.List<NbtCompound> takeEntities() { return new java.util.ArrayList<>(); }

    @Override
    public boolean lineOfSight(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        var world = level.getLevel().getWorld();
        return world.lineOfSightExists(new org.bukkit.Location(world, fromX, fromY, fromZ), new org.bukkit.Location(world, toX, toY, toZ));
    }

    @Override
    public boolean collides(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return level.getLevel().getWorld().hasCollisionsIn(new org.bukkit.util.BoundingBox(minX, minY, minZ, maxX, maxY, maxZ));
    }
}
