package ca.spottedleaf.moonrise.patches.chunk_system.storage;

import net.minecraft.world.level.chunk.storage.RegionFileStorage;

/** Paper(Moonrise) 청크 저장소의 면. Paper jar 의 같은 이름 인터페이스와 같은 멤버. {@code ChunkStorage} 가 구현한다. */
public interface ChunkSystemChunkStorage {

    RegionFileStorage moonrise$getRegionStorage();
}
