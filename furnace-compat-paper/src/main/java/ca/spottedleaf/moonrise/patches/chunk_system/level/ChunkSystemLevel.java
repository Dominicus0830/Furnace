package ca.spottedleaf.moonrise.patches.chunk_system.level;

import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.EntityLookup;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Paper(Moonrise) 월드의 청크 시스템 면. Paper jar 의 같은 이름 인터페이스와 같은 멤버(서명 대조 2026-12-06). {@code Level} 이 구현한다. */
public interface ChunkSystemLevel {

    EntityLookup moonrise$getEntityLookup();

    void moonrise$setEntityLookup(final EntityLookup entityLookup);

    LevelChunk moonrise$getFullChunkIfLoaded(final int chunkX, final int chunkZ);

    ChunkAccess moonrise$getAnyChunkIfLoaded(final int chunkX, final int chunkZ);

    ChunkAccess moonrise$getSpecificChunkIfLoaded(final int chunkX, final int chunkZ, final ChunkStatus leastStatus);

    void moonrise$midTickTasks();
}
