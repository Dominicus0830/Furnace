package org.bukkit.craftbukkit.block;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockType;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.craftbukkit.util.Handleable;

/** 블록 종류(Paper 와 같은 이름): 재료 하나에 대응하는 블록 종류와, NMS 블록과 Bukkit 재료·종류를 오가는 정적 다리. */
public class CraftBlockType<B extends BlockData> implements BlockType.Typed<B>, Handleable<net.minecraft.world.level.block.Block>,
        io.papermc.paper.world.flag.PaperFeatureDependent {

    private final Material material;

    public CraftBlockType(final Material material) { this.material = material; }

    /** Paper 생성자(열쇠는 블록에서 나온다). */
    public CraftBlockType(final NamespacedKey key, final net.minecraft.world.level.block.Block handle) { this(minecraftToBukkit(handle)); }

    public static Material minecraftToBukkit(net.minecraft.world.level.block.Block block) { return CraftMagicNumbers.getMaterial(block); }

    public static net.minecraft.world.level.block.Block bukkitToMinecraft(Material material) { return CraftMagicNumbers.getBlock(material); }

    public static BlockType minecraftToBukkitNew(net.minecraft.world.level.block.Block block) {
        return org.bukkit.Registry.BLOCK.get(minecraftToBukkit(java.util.Objects.requireNonNull(block, "block")).getKey());
    }

    public static net.minecraft.world.level.block.Block bukkitToMinecraftNew(BlockType type) { return ((CraftBlockType<?>) type).getHandle(); }

    @Override
    public net.minecraft.world.level.block.Block getHandle() { return bukkitToMinecraft(this.material); }

    @Override
    public NamespacedKey getKey() { return this.material.getKey(); }

    @Override
    public Material asMaterial() { return this.material; }

    @Override
    @SuppressWarnings("unchecked")
    public BlockType.Typed<BlockData> typed() { return (BlockType.Typed<BlockData>) this; }

    @Override
    @SuppressWarnings("unchecked")
    public <Other extends BlockData> BlockType.Typed<Other> typed(final Class<Other> blockDataType) {
        if (blockDataType.isAssignableFrom(this.getBlockDataClass())) return (BlockType.Typed<Other>) this;
        throw new IllegalArgumentException("Cannot type block type " + this.getKey() + " to blockdata type " + blockDataType.getSimpleName());
    }

    @Override
    @SuppressWarnings("unchecked")
    public Class<B> getBlockDataClass() {
        // Paper 의 블록 데이터 클래스는 가장 좁은 인터페이스 하나만 적는다. 우리 것은 넓은 것(Bisected 등)도 함께 적으니 가장 좁은 것을 고른다
        Class<?> narrowest = BlockData.class;
        for (Class<?> i : this.material.createBlockData().getClass().getInterfaces()) if (narrowest.isAssignableFrom(i)) narrowest = i;
        return (Class<B>) narrowest;
    }

    @Override
    @SuppressWarnings("unchecked")
    public B createBlockData() { return (B) this.material.createBlockData(); }

    @Override
    @SuppressWarnings("unchecked")
    public B createBlockData(final String data) { return (B) this.material.createBlockData(data); }

    @Override
    public B createBlockData(final java.util.function.Consumer<? super B> consumer) {
        B data = this.createBlockData();
        if (consumer != null) consumer.accept(data);
        return data;
    }

    @Override
    public boolean equals(final Object o) { return o instanceof CraftBlockType<?> t && t.material == this.material; }

    @Override
    public int hashCode() { return this.material.hashCode(); }

    @Override
    public String toString() { return "CraftBlockType{" + this.getKey() + "}"; }

    @Override
    @SuppressWarnings("unchecked")
    public java.util.Collection<B> createBlockDataStates() {
        var out = com.google.common.collect.ImmutableList.<B>builder();
        for (var state : getHandle().getStateDefinition().getPossibleStates()) out.add((B) org.bukkit.craftbukkit.block.data.CraftBlockData.fromData(state));
        return out.build();
    }
}
