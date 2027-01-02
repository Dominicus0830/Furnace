package org.bukkit.craftbukkit.structure;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.RegionAccessor;
import org.bukkit.World;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.structure.Palette;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockTransformer;
import org.bukkit.util.BlockVector;
import org.bukkit.util.EntityTransformer;
import org.domi.furnace.api.structure.Template;
import org.domi.furnace.api.structure.TemplateEntity;
import org.domi.furnace.compat.paper.Compat;

/**
 * Paper CraftStructure — 서버 템플릿 손잡이를 감싼다. 같은 템플릿을 감싼 Structure 끼리는 채우기(fill)가 서로 보인다.
 * 놓기·채우기는 Paper 처럼 부른 스레드에서 곧바로 한다(주 스레드 = 전역 빌림 구간). Furnace 는 청크를 동기로 불러오지 않아 영역의 청크가 올라와 있어야 한다.
 */
public class CraftStructure implements Structure {

    private final Template structure;
    private PersistentDataContainer pdc;

    /** 플러그인에 내준(또는 건네받은) NMS 템플릿. 아직 없으면 null — 있으면 쓸 때마다 서버 템플릿과 맞춘다. */
    private volatile net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate nms;

    CraftStructure(Template structure) { this.structure = structure; }

    /** Paper 생성자: NMS 템플릿을 감싼다. 그 뒤 어느 쪽을 고쳐도 서로 보인다. */
    public CraftStructure(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate structure, net.minecraft.core.RegistryAccess registry) {
        this.structure = org.domi.furnace.compat.nms.NmsTemplateRepository.serverOf(structure);
        this.nms = structure;
    }

    /** Paper getHandle: 이 구조물의 NMS 템플릿(늘 같은 객체). */
    public net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate getHandle() {
        if (nms == null) nms = org.domi.furnace.compat.nms.NmsTemplateRepository.nmsOf(structure);
        else sync();
        return nms;
    }

    private void sync() {
        var t = nms;
        if (t != null) org.domi.furnace.compat.nms.NmsTemplateRepository.serverOf(t);
    }

    Template template() {
        sync();
        return structure;
    }

    @Override
    public void place(Location location, boolean includeEntities, StructureRotation structureRotation, Mirror mirror, int palette, float integrity, Random random) {
        this.place(location, includeEntities, structureRotation, mirror, palette, integrity, random, Collections.emptyList(), Collections.emptyList());
    }

    @Override
    public void place(Location location, boolean includeEntities, StructureRotation structureRotation, Mirror mirror, int palette, float integrity, Random random,
                      Collection<BlockTransformer> blockTransformers, Collection<EntityTransformer> entityTransformers) {
        Preconditions.checkArgument(location != null, "Location cannot be null");
        location.checkFinite();
        World world = location.getWorld();
        Preconditions.checkArgument(world != null, "The World of Location cannot be null");
        BlockVector blockVector = new BlockVector(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        this.place(world, blockVector, includeEntities, structureRotation, mirror, palette, integrity, random, blockTransformers, entityTransformers);
    }

    @Override
    public void place(RegionAccessor regionAccessor, BlockVector location, boolean includeEntities, StructureRotation structureRotation, Mirror mirror, int palette,
                      float integrity, Random random) {
        this.place(regionAccessor, location, includeEntities, structureRotation, mirror, palette, integrity, random, Collections.emptyList(), Collections.emptyList());
    }

    @Override
    public void place(RegionAccessor regionAccessor, BlockVector location, boolean includeEntities, StructureRotation structureRotation, Mirror mirror, int palette,
                      float integrity, Random random, Collection<BlockTransformer> blockTransformers, Collection<EntityTransformer> entityTransformers) {
        Preconditions.checkArgument(location != null, "Location cannot be null");
        Preconditions.checkArgument(regionAccessor != null, "RegionAccessor cannot be null");
        Preconditions.checkArgument(blockTransformers != null, "BlockTransformers cannot be null");
        Preconditions.checkArgument(entityTransformers != null, "EntityTransformers cannot be null");
        location.checkFinite();
        Preconditions.checkArgument(integrity >= 0.0F && integrity <= 1.0F, "Integrity value (%S) must be between 0 and 1 inclusive", integrity);
        org.domi.furnace.compat.paper.CompatStructures.place(template(), regionAccessor, location, includeEntities, structureRotation, mirror, palette, integrity, random,
                blockTransformers, entityTransformers);
    }

    @Override
    public void fill(Location corner1, Location corner2, boolean includeEntities) {
        Preconditions.checkArgument(corner1 != null, "Location corner1 cannot be null");
        Preconditions.checkArgument(corner2 != null, "Location corner2 cannot be null");
        World world = corner1.getWorld();
        Preconditions.checkArgument(world != null, "World of corner1 Location cannot be null");
        Location origin = new Location(world, Math.min(corner1.getBlockX(), corner2.getBlockX()), Math.min(corner1.getBlockY(), corner2.getBlockY()),
                Math.min(corner1.getBlockZ(), corner2.getBlockZ()));
        BlockVector size = new BlockVector(Math.abs(corner1.getBlockX() - corner2.getBlockX()), Math.abs(corner1.getBlockY() - corner2.getBlockY()),
                Math.abs(corner1.getBlockZ() - corner2.getBlockZ()));
        this.fill(origin, size, includeEntities);
    }

    @Override
    public void fill(Location origin, BlockVector size, boolean includeEntities) {
        Preconditions.checkArgument(origin != null, "Location origin cannot be null");
        World world = origin.getWorld();
        Preconditions.checkArgument(world != null, "World of Location origin cannot be null");
        Preconditions.checkArgument(size != null, "BlockVector size cannot be null");
        Preconditions.checkArgument(size.getBlockX() >= 1 && size.getBlockY() >= 1 && size.getBlockZ() >= 1, "Size must be at least 1x1x1 but was %sx%sx%s",
                size.getBlockX(), size.getBlockY(), size.getBlockZ());
        Compat.furnace().structures().fillTemplateNow(template(), ((org.bukkit.craftbukkit.CraftWorld) world).furnaceHandle(),
                new org.domi.furnace.api.world.BlockPos(origin.getBlockX(), origin.getBlockY(), origin.getBlockZ()), size.getBlockX(), size.getBlockY(), size.getBlockZ(),
                includeEntities);
        sync();   // 내준 NMS 템플릿에도 채운 것이 보이게
    }

    @Override
    public BlockVector getSize() { return new BlockVector(template().sizeX(), template().sizeY(), template().sizeZ()); }

    @Override
    public List<Entity> getEntities() {
        // Paper: 첫 월드에서 월드에 넣지 않은 엔티티를 만들어 템플릿 안 위치에 둔다
        List<Entity> entities = new ArrayList<>();
        var level = ((org.bukkit.craftbukkit.CraftWorld) Bukkit.getServer().getWorlds().get(0)).getHandle();
        for (TemplateEntity entity : template().entities()) {
            net.minecraft.world.entity.EntityType.furnaceCreate(net.minecraft.nbt.CompoundTag.fromFurnace(entity.nbt()), level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE).ifPresent(dummyEntity -> {
                dummyEntity.setPos(entity.x(), entity.y(), entity.z());
                entities.add(dummyEntity.getBukkitEntity());
            });
        }
        return Collections.unmodifiableList(entities);
    }

    @Override
    public int getEntityCount() { return template().entityCount(); }

    @Override
    public List<Palette> getPalettes() {
        List<Palette> out = new ArrayList<>();
        for (int i = 0; i < template().paletteCount(); i++) out.add(new CraftPalette(template(), i));
        return out;
    }

    @Override
    public int getPaletteCount() { return template().paletteCount(); }

    @Override
    public PersistentDataContainer getPersistentDataContainer() {
        if (pdc == null) pdc = org.domi.furnace.compat.paper.PdcViews.craft(new org.domi.furnace.compat.paper.TemplatePdc(template()));
        return pdc;
    }
}
