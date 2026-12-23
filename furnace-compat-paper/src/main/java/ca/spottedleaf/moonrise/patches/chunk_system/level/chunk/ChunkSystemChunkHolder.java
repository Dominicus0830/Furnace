package ca.spottedleaf.moonrise.patches.chunk_system.level.chunk;

import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.NewChunkHolder;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;

/** Paper(Moonrise) 청크 자리의 청크 시스템 면. Paper jar 의 같은 이름 인터페이스와 같은 멤버. {@code ChunkHolder} 가 구현한다. */
public interface ChunkSystemChunkHolder {

    NewChunkHolder moonrise$getRealChunkHolder();

    void moonrise$setRealChunkHolder(final NewChunkHolder newChunkHolder);

    void moonrise$addReceivedChunk(final ServerPlayer player);

    void moonrise$removeReceivedChunk(final ServerPlayer player);

    boolean moonrise$hasChunkBeenSent();

    boolean moonrise$hasChunkBeenSent(final ServerPlayer to);

    List<ServerPlayer> moonrise$getPlayers(final boolean onlyOnWatchDistanceEdge);

    LevelChunk moonrise$getFullChunk();
}
