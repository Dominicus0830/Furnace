package org.bukkit.craftbukkit.metadata;

import org.bukkit.block.Block;
import org.bukkit.metadata.MetadataStore;
import org.bukkit.metadata.MetadataStoreBase;

/** 블록 메타데이터 — 월드 UID 와 칸 좌표로 가른다(블록이 바뀌어도 칸에 남는다 — Paper 와 같다). */
public final class BlockMetadataStore extends MetadataStoreBase<Block> implements MetadataStore<Block> {

    /** Paper: 저장소가 맡는 월드(Furnace 서버가 쓰는 공용 저장소는 null — 월드를 가리지 않는다). */
    private final org.bukkit.World owningWorld;

    public BlockMetadataStore() { this.owningWorld = null; }

    public BlockMetadataStore(org.bukkit.World owningWorld) { this.owningWorld = owningWorld; }

    private void requireOwned(Block block) {
        if (owningWorld == null) return;
        com.google.common.base.Preconditions.checkArgument(block.getWorld() == owningWorld, "Block does not belong to world %s", owningWorld.getName());
    }

    @Override
    public java.util.List<org.bukkit.metadata.MetadataValue> getMetadata(Block block, String metadataKey) {
        requireOwned(block);
        return super.getMetadata(block, metadataKey);
    }

    @Override
    public boolean hasMetadata(Block block, String metadataKey) {
        requireOwned(block);
        return super.hasMetadata(block, metadataKey);
    }

    @Override
    public void removeMetadata(Block block, String metadataKey, org.bukkit.plugin.Plugin owningPlugin) {
        requireOwned(block);
        super.removeMetadata(block, metadataKey, owningPlugin);
    }

    @Override
    public void setMetadata(Block block, String metadataKey, org.bukkit.metadata.MetadataValue newMetadataValue) {
        requireOwned(block);
        super.setMetadata(block, metadataKey, newMetadataValue);
    }

    /** 월드를 내리면 그 월드 블록의 값도 사라진다(Paper 는 저장소가 CraftWorld 에 있다). */
    public void worldUnloaded(org.bukkit.World world) { removePrefix(world.getUID() + ":"); }

    @Override
    protected String disambiguate(Block block, String metadataKey) {
        return block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ() + ":" + metadataKey;
    }
}
