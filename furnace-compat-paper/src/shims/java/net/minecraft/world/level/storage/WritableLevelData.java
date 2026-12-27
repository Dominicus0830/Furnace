package net.minecraft.world.level.storage;

import net.minecraft.core.BlockPos;

/** 바닐라 쓸 수 있는 레벨 데이터(Mojang 이름 shim): 스폰을 정한다. */
interface WritableLevelData {

    void setXSpawn(int x);

    void setYSpawn(int y);

    void setZSpawn(int z);

    void setSpawnAngle(float angle);

    default void setSpawn(BlockPos pos, float angle) {
        setXSpawn(pos.getX());
        setYSpawn(pos.getY());
        setZSpawn(pos.getZ());
        setSpawnAngle(angle);
    }
}
