package net.minecraft.world.level.chunk.storage;

import ca.spottedleaf.moonrise.patches.chunk_system.storage.ChunkSystemChunkStorage;
import com.mojang.datafixers.DataFixer;
import java.nio.file.Path;
import net.minecraft.world.level.levelgen.structure.LegacyStructureDataHandler;
import org.domi.furnace.compat.nms.NmsLevelStorages;

/**
 * 청크 저장소(Mojang 이름 shim, 2026-12-22): 칸은 Paper 와 같고 읽기·쓰기·검사 몸통은 전체 껍데기가 Paper 것을 붙인다. 플러그인이 만들면 그 폴더의 지역 파일을
 * Paper 처럼 스스로 열어 쓰고, 서버 월드의 것({@code ChunkMap})은 저장소가 서버 저장에 묶여 있다({@link NmsLevelStorages}).
 */
public class ChunkStorage implements AutoCloseable, ChunkSystemChunkStorage {

    protected final DataFixer fixerUpper;
    private volatile LegacyStructureDataHandler legacyStructureHandler;
    private final RegionFileStorage storage;

    /** 바닐라 생성자. folder 가 null(폴더 없는 시험용 월드)이면 저장소 없이 만든다. */
    public ChunkStorage(RegionStorageInfo info, Path folder, DataFixer fixerUpper, boolean dsync) {
        this.fixerUpper = fixerUpper;
        this.storage = NmsLevelStorages.orNull(folder, () -> new IOWorker(info, folder, dsync).storage);
    }

    @Override
    public final RegionFileStorage moonrise$getRegionStorage() { return storage; }

    @Override
    public void close() throws java.io.IOException { if (storage != null) storage.close(); }
}
