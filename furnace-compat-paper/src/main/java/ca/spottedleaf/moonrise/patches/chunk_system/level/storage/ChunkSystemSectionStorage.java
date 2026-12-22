package ca.spottedleaf.moonrise.patches.chunk_system.level.storage;

import java.io.IOException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;

/** Paper(Moonrise) 구역 저장소의 면. Paper jar 의 같은 이름 인터페이스와 같은 멤버. {@code SectionStorage} 가 구현한다. */
public interface ChunkSystemSectionStorage {

    CompoundTag moonrise$read(final int chunkX, final int chunkZ) throws IOException;

    void moonrise$write(final int chunkX, final int chunkZ, final CompoundTag data) throws IOException;

    RegionFileStorage moonrise$getRegionStorage();

    void moonrise$close() throws IOException;
}
