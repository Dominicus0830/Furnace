// Bukkit Structure#place 의 몸통(Paper CraftStructure#place 의 뒤쪽·CraftStructureTransformer) — Paper 클래스 안에 람다를 새로 넣지 않으려고 따로 둔다.
package org.domi.furnace.compat.paper;

import java.util.Collection;
import java.util.Objects;
import java.util.Random;
import org.bukkit.RegionAccessor;
import org.bukkit.block.BlockState;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.craftbukkit.generator.CraftLimitedRegion;
import org.bukkit.util.BlockTransformer;
import org.bukkit.util.BlockVector;
import org.bukkit.util.EntityTransformer;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.structure.PlaceOptions;
import org.domi.furnace.api.structure.StructureMirror;
import org.domi.furnace.api.structure.Template;
import org.domi.furnace.api.structure.TemplateBlock;
import org.domi.furnace.api.structure.TemplateTransform;
import org.domi.furnace.api.worldgen.DecorationRegion;

public final class CompatStructures {

    private CompatStructures() {}

    /** Paper 생성자는 NMS 저장소·레지스트리를 받는다 — Furnace 는 서버 API 로 닿으므로 패키지 안 생성자를 반사로 부른다(CraftServer 의 필드). */
    public static org.bukkit.structure.StructureManager newManager() {
        try {
            var c = org.bukkit.craftbukkit.structure.CraftStructureManager.class.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Paper: StructurePlaceSettings(대칭·회전·엔티티·BlockRotProcessor(integrity)·플러그인 난수, 팔레트 번호) 로 placeInWorld(flag 2), 변형기가 있으면
     * CraftStructureTransformer(원점 청크의 LimitedRegion). 음수 팔레트는 난수로 고른다(Paper 의 palette &gt;= 0 검사).
     */
    public static void place(Template template, RegionAccessor regionAccessor, BlockVector location, boolean includeEntities, StructureRotation structureRotation,
                             Mirror mirror, int palette, float integrity, Random random, Collection<BlockTransformer> blockTransformers,
                             Collection<EntityTransformer> entityTransformers) {
        PlaceOptions options = new PlaceOptions(org.domi.furnace.api.structure.StructureRotation.valueOf(structureRotation.name()), StructureMirror.valueOf(mirror.name()),
                includeEntities, integrity, 0L, Math.max(-1, palette));
        var pos = new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        // Paper 는 CraftRegionAccessor 로 캐스트한다 — 월드와 생성 중 영역(LimitedRegion)
        org.bukkit.craftbukkit.CraftRegionAccessor accessor = (org.bukkit.craftbukkit.CraftRegionAccessor) regionAccessor;
        if (accessor instanceof org.bukkit.craftbukkit.CraftWorld world) {
            Transformers t = Transformers.of(world, blockTransformers, entityTransformers);
            Compat.furnace().structures().placeTemplateNow(template, world.furnaceHandle(), pos, options, random, t);
            return;
        }
        CraftLimitedRegion limited = (CraftLimitedRegion) accessor;
        Transformers t = Transformers.of(limited.getWorld(), blockTransformers, entityTransformers);
        Compat.furnace().structures().placeTemplateInto(template, CraftAccess.limitedRegionHandle(limited), pos, options, random, t);
    }

    /** Paper CraftStructureTransformer(WorldGenLevel, ChunkPos, 블록·엔티티 변형기) — 변형기가 하나도 없으면 null(Paper 도 변형기 없이 놓는다). */
    static final class Transformers implements TemplateTransform {

        private final org.bukkit.World world;
        private final BlockTransformer[] blockTransformers;
        private final EntityTransformer[] entityTransformers;
        private CraftLimitedRegion limitedRegion;

        private Transformers(org.bukkit.World world, BlockTransformer[] blocks, EntityTransformer[] entities) {
            this.world = world;
            this.blockTransformers = blocks;
            this.entityTransformers = entities;
        }

        static Transformers of(org.bukkit.World world, Collection<BlockTransformer> blocks, Collection<EntityTransformer> entities) {
            if (blocks.isEmpty() && entities.isEmpty()) return null;
            return new Transformers(world, blocks.toArray(BlockTransformer[]::new), entities.toArray(EntityTransformer[]::new));
        }

        private CraftLimitedRegion region(DecorationRegion handle) {
            if (limitedRegion == null) limitedRegion = CraftAccess.newLimitedRegion(world, handle);
            return limitedRegion;
        }

        @Override
        public boolean transformsBlocks() { return blockTransformers.length != 0; }

        @Override
        public TemplateBlock block(DecorationRegion handle, TemplateBlock current) {
            CraftLimitedRegion region = region(handle);
            var at = new org.domi.furnace.api.world.BlockPos(current.x(), current.y(), current.z());
            String dimension = world.getKey().toString();
            // Paper placeInWorld: 놓을 상태의 사본(블록 엔티티면 NBT 를 싣는다 — 전리품 상자의 시드는 서버가 뽑아 넣어 두었다)
            org.bukkit.craftbukkit.block.CraftBlockState originalState = fresh(dimension, at, current.data());
            if (current.nbt() != null && originalState instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState entityState) {
                entityState.furnaceLoadNbt(current.nbt());
            }
            BlockState blockState = originalState.copy();
            // 그 칸의 지금 월드 상태(생성 영역 읽기 — 블록 엔티티 내용은 아직 읽을 수 없다, T-218)
            BlockState worldState = fresh(dimension, at, handle.block(current.x(), current.y(), current.z()));
            State transformationState = new State(originalState, worldState);
            for (BlockTransformer transformer : blockTransformers) {
                blockState = Objects.requireNonNull(transformer.transform(region, current.x(), current.y(), current.z(), blockState, transformationState), "BlockState can't be null");
                transformationState.destroyCopies();
            }
            NbtCompound nbt = blockState instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState e ? e.furnaceSnapshotCopy() : null;
            return new TemplateBlock(current.x(), current.y(), current.z(), ((org.bukkit.craftbukkit.block.data.CraftBlockData) blockState.getBlockData()).furnace(), nbt);
        }

        /** 실제 월드의 블록 엔티티를 읽지 않는 상태 — 그 칸은 아직 생성 중이라 월드에 없다(생성 스레드에서 읽을 수도 없다). */
        private static org.bukkit.craftbukkit.block.CraftBlockState fresh(String dimension, org.domi.furnace.api.world.BlockPos at, org.domi.furnace.api.world.BlockData data) {
            return org.bukkit.craftbukkit.block.CraftBlockEntityState.furnaceFresh(() -> CompatBlockStates.create(dimension, at, CompatBlockData.of(data)));
        }

        @Override
        public NbtCompound entity(DecorationRegion handle, NbtCompound tag) {
            if (entityTransformers.length == 0) return tag;
            CraftLimitedRegion region = region(handle);
            var level = ((org.bukkit.craftbukkit.CraftWorld) world).getHandle();
            var made = net.minecraft.world.entity.EntityType.furnaceCreate(net.minecraft.nbt.CompoundTag.fromFurnace(tag), level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
            if (made.isEmpty()) return tag;   // 호환 계층이 만들 수 없는 종류 — 서버가 그대로 넣는다
            net.minecraft.world.entity.Entity entity = made.get();
            org.bukkit.entity.Entity craftEntity = entity.getBukkitEntity();
            int x = entity.getBlockX(), y = entity.getBlockY(), z = entity.getBlockZ();
            boolean allowedToSpawn = true;
            for (EntityTransformer transformer : entityTransformers) allowedToSpawn = transformer.transform(region, x, y, z, craftEntity, allowedToSpawn);
            if (!allowedToSpawn) return null;
            net.minecraft.nbt.CompoundTag out = new net.minecraft.nbt.CompoundTag();
            return entity.furnaceSave(out) ? out.furnace() : tag;
        }

        @Override
        public void finish(DecorationRegion handle) {
            // Paper discard: 영역에 소환한 엔티티를 넣고 끊는다
            if (limitedRegion == null) return;
            limitedRegion.saveEntities();
            limitedRegion.breakLink();
        }
    }

    /** 구조물 생성 이벤트에 단 변형기 묶음 — 처리기가 모두 끝난 뒤 처음 쓸 때 정한다(Paper 는 callEvent 뒤에 배열로 떠 둔다). */
    static final class EventTransform implements TemplateTransform {

        final org.bukkit.event.world.AsyncStructureGenerateEvent event;
        private Transformers set;

        EventTransform(org.bukkit.event.world.AsyncStructureGenerateEvent event) { this.event = event; }

        private Transformers set() {
            if (set == null) {
                set = new Transformers(event.getWorld(), event.getBlockTransformers().values().toArray(BlockTransformer[]::new),
                        event.getEntityTransformers().values().toArray(EntityTransformer[]::new));
            }
            return set;
        }

        @Override public boolean transformsBlocks() { return set().transformsBlocks(); }
        @Override public TemplateBlock block(DecorationRegion region, TemplateBlock current) { return set().block(region, current); }
        @Override public NbtCompound entity(DecorationRegion region, NbtCompound entity) { return set().entity(region, entity); }
        @Override public void finish(DecorationRegion region) { set().finish(region); }
    }

    /** Paper CraftStructureTransformer.CraftTransformationState — 원래 상태·월드 상태의 사본을 변형기 하나 동안 캐시한다. */
    static final class State implements BlockTransformer.TransformationState {
        private final BlockState original;
        private final BlockState world;
        private BlockState originalCopy;
        private BlockState worldCopy;

        State(BlockState original, BlockState world) {
            this.original = original;
            this.world = world;
        }

        @Override
        public BlockState getOriginal() { return originalCopy != null ? originalCopy : (originalCopy = original.copy()); }

        @Override
        public BlockState getWorld() { return worldCopy != null ? worldCopy : (worldCopy = world.copy()); }

        void destroyCopies() {
            originalCopy = null;
            worldCopy = null;
        }
    }
}
