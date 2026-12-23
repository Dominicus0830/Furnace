package org.bukkit.craftbukkit.metadata;

import org.bukkit.block.Block;
import org.bukkit.metadata.MetadataStore;
import org.bukkit.metadata.MetadataStoreBase;

/** 블록 메타데이터 — 월드 UID 와 칸 좌표로 가른다(블록이 바뀌어도 칸에 남는다 — Paper 와 같다). */
public final class BlockMetadataStore extends MetadataStoreBase<Block> implements MetadataStore<Block> {

    /** 월드를 내리면 그 월드 블록의 값도 사라진다(Paper 는 저장소가 CraftWorld 에 있다). */
    public void worldUnloaded(org.bukkit.World world) { removePrefix(world.getUID() + ":"); }

    @Override
    protected String disambiguate(Block block, String metadataKey) {
        return block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ() + ":" + metadataKey;
    }
}
