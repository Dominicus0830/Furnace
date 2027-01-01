// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 structure_block 의 블록 상태(Paper CraftStructureBlock 이름). */
public class CraftStructureBlock extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.Structure {

    public CraftStructureBlock(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftStructureBlock(org.bukkit.World world, net.minecraft.world.level.block.entity.StructureBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    private static final int MAX_SIZE = 48;

    @Override
    public String getStructureName() { return snapshotNbt().getString("name"); }

    @Override
    public void setStructureName(String name) {
        com.google.common.base.Preconditions.checkArgument(name != null, "Structure Name cannot be null");
        snapshotNbt().putString("name", name);
    }

    @Override
    public String getAuthor() { return snapshotNbt().getString("author"); }

    @Override
    public void setAuthor(String author) {
        com.google.common.base.Preconditions.checkArgument(author != null && !author.isEmpty(), "Author name cannot be null nor empty");
        snapshotNbt().putString("author", author);
    }

    @Override
    public void setAuthor(org.bukkit.entity.LivingEntity livingEntity) {
        com.google.common.base.Preconditions.checkArgument(livingEntity != null, "Structure Block author entity cannot be null");
        snapshotNbt().putString("author", livingEntity.getName());
    }

    private org.bukkit.util.BlockVector vector(String prefix, int fallbackY) {
        var n = snapshotNbt();
        return new org.bukkit.util.BlockVector(n.getInt(prefix + "X"), n.contains(prefix + "Y") ? n.getInt(prefix + "Y") : fallbackY, n.getInt(prefix + "Z"));
    }

    private void vector(String prefix, org.bukkit.util.BlockVector v) {
        snapshotNbt().putInt(prefix + "X", v.getBlockX()).putInt(prefix + "Y", v.getBlockY()).putInt(prefix + "Z", v.getBlockZ());
    }

    private static boolean within(int v, int min, int max) { return v >= min && v <= max; }

    @Override
    public org.bukkit.util.BlockVector getRelativePosition() { return vector("pos", 1); }

    @Override
    public void setRelativePosition(org.bukkit.util.BlockVector vector) {
        com.google.common.base.Preconditions.checkArgument(within(vector.getBlockX(), -MAX_SIZE, MAX_SIZE), "Structure Size (X) must be between -%s and %s", MAX_SIZE, MAX_SIZE);
        com.google.common.base.Preconditions.checkArgument(within(vector.getBlockY(), -MAX_SIZE, MAX_SIZE), "Structure Size (Y) must be between -%s and %s", MAX_SIZE, MAX_SIZE);
        com.google.common.base.Preconditions.checkArgument(within(vector.getBlockZ(), -MAX_SIZE, MAX_SIZE), "Structure Size (Z) must be between -%s and %s", MAX_SIZE, MAX_SIZE);
        vector("pos", vector);
    }

    @Override
    public org.bukkit.util.BlockVector getStructureSize() { return vector("size", 0); }

    @Override
    public void setStructureSize(org.bukkit.util.BlockVector vector) {
        com.google.common.base.Preconditions.checkArgument(within(vector.getBlockX(), 0, MAX_SIZE), "Structure Size (X) must be between %s and %s", 0, MAX_SIZE);
        com.google.common.base.Preconditions.checkArgument(within(vector.getBlockY(), 0, MAX_SIZE), "Structure Size (Y) must be between %s and %s", 0, MAX_SIZE);
        com.google.common.base.Preconditions.checkArgument(within(vector.getBlockZ(), 0, MAX_SIZE), "Structure Size (Z) must be between %s and %s", 0, MAX_SIZE);
        vector("size", vector);
    }

    private <E extends Enum<E>> E named(Class<E> type, String key, E fallback) {
        for (E e : type.getEnumConstants()) if (e.name().equals(snapshotNbt().getString(key))) return e;
        return fallback;
    }

    @Override
    public org.bukkit.block.structure.Mirror getMirror() { return named(org.bukkit.block.structure.Mirror.class, "mirror", org.bukkit.block.structure.Mirror.NONE); }

    @Override
    public void setMirror(org.bukkit.block.structure.Mirror mirror) {
        com.google.common.base.Preconditions.checkArgument(mirror != null, "Mirror cannot be null");
        snapshotNbt().putString("mirror", mirror.name());
    }

    @Override
    public org.bukkit.block.structure.StructureRotation getRotation() {
        return named(org.bukkit.block.structure.StructureRotation.class, "rotation", org.bukkit.block.structure.StructureRotation.NONE);
    }

    @Override
    public void setRotation(org.bukkit.block.structure.StructureRotation rotation) {
        com.google.common.base.Preconditions.checkArgument(rotation != null, "StructureRotation cannot be null");
        snapshotNbt().putString("rotation", rotation.name());
    }

    @Override
    public org.bukkit.block.structure.UsageMode getUsageMode() {
        return named(org.bukkit.block.structure.UsageMode.class, "mode", org.bukkit.block.structure.UsageMode.DATA);
    }

    @Override
    public void setUsageMode(org.bukkit.block.structure.UsageMode mode) {
        com.google.common.base.Preconditions.checkArgument(mode != null, "UsageMode cannot be null");
        snapshotNbt().putString("mode", mode.name());
    }

    @Override
    public boolean isIgnoreEntities() { return !snapshotNbt().contains("ignoreEntities") || snapshotNbt().getBoolean("ignoreEntities"); }

    @Override
    public void setIgnoreEntities(boolean flag) { snapshotNbt().putBoolean("ignoreEntities", flag); }

    @Override
    public boolean isShowAir() { return snapshotNbt().getBoolean("showair"); }

    @Override
    public void setShowAir(boolean showAir) { snapshotNbt().putBoolean("showair", showAir); }

    @Override
    public boolean isBoundingBoxVisible() { return !snapshotNbt().contains("showboundingbox") || snapshotNbt().getBoolean("showboundingbox"); }

    @Override
    public void setBoundingBoxVisible(boolean showBoundingBox) { snapshotNbt().putBoolean("showboundingbox", showBoundingBox); }

    @Override
    public float getIntegrity() { return snapshotNbt().contains("integrity") ? snapshotNbt().getFloat("integrity") : 1.0F; }

    @Override
    public void setIntegrity(float integrity) {
        com.google.common.base.Preconditions.checkArgument(integrity >= 0.0F && integrity <= 1.0F, "Integrity must be between 0.0f and 1.0f");
        snapshotNbt().putFloat("integrity", integrity);
    }

    @Override
    public long getSeed() { return snapshotNbt().getLong("seed"); }

    @Override
    public void setSeed(long seed) { snapshotNbt().putLong("seed", seed); }

    @Override
    public String getMetadata() { return snapshotNbt().getString("metadata"); }

    @Override
    public void setMetadata(String metadata) {
        com.google.common.base.Preconditions.checkArgument(metadata != null, "Structure metadata cannot be null");
        if (getUsageMode() == org.bukkit.block.structure.UsageMode.DATA) snapshotNbt().putString("metadata", metadata);
    }
}
