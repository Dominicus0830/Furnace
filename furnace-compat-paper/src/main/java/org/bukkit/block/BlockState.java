package org.bukkit.block;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

/**
 * 블록 상태 스냅숏(Bukkit 의 일부). Furnace 호환 계층은 아직 구현을 만들지 않는다 — 이벤트 서명(BlockPlaceEvent 등)이 쓰는 타입으로만 있다.
 * 구현이 생기면 Paper 처럼 스냅숏을 바꾼 뒤 {@link #update()} 로 월드에 쓴다.
 */
public interface BlockState extends org.bukkit.metadata.Metadatable {

    Block getBlock();

    BlockData getBlockData();

    Material getType();

    World getWorld();

    int getX();

    int getY();

    int getZ();

    Location getLocation();

    Location getLocation(Location loc);

    Chunk getChunk();

    void setBlockData(BlockData data);

    void setType(Material type);

    boolean update();

    boolean update(boolean force);

    boolean update(boolean force, boolean applyPhysics);

    boolean isPlaced();

    /** 지금 스냅숏의 사본(같은 자리·같은 값, 고쳐도 서로 닿지 않는다). */
    BlockState copy();

    /** 사본을 location 에 놓인 상태로 만든다(world 가 null 이면 놓이지 않은 상태). */
    BlockState copy(Location location);

    @Deprecated
    org.bukkit.material.MaterialData getData();

    @Deprecated
    void setData(org.bukkit.material.MaterialData data);

    @Deprecated
    byte getRawData();

    @Deprecated
    void setRawData(byte data);

    /** 놓인 블록의 빛 세기(놓이지 않았으면 IllegalStateException). */
    byte getLightLevel();

    /** 충돌 상자가 있는가. */
    boolean isCollidable();

    /** 이 스냅숏이 놓인 칸의 드롭, 도구 없이(놓이지 않았으면 IllegalStateException). */
    java.util.Collection<org.bukkit.inventory.ItemStack> getDrops();

    /** 이 스냅숏이 놓인 칸의 드롭, 도구를 들고 부쉈을 때. */
    java.util.Collection<org.bukkit.inventory.ItemStack> getDrops(org.bukkit.inventory.ItemStack tool);

    /** 이 스냅숏이 놓인 칸의 드롭(놓이지 않았으면 IllegalStateException). */
    java.util.Collection<org.bukkit.inventory.ItemStack> getDrops(org.bukkit.inventory.ItemStack tool, org.bukkit.entity.Entity entity);
}
