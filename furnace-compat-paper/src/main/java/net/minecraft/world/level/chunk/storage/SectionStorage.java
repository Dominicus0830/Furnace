package net.minecraft.world.level.chunk.storage;

import ca.spottedleaf.moonrise.patches.chunk_system.level.storage.ChunkSystemSectionStorage;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.LevelHeightAccessor;

/**
 * 구역마다 값을 두는 저장소(Mojang 이름 shim, 2026-12-22): 칸은 Paper 와 같고 몸통은 전체 껍데기가 Paper 것을 붙인다. 서버 월드의 관심 지점 저장소
 * ({@code PoiManager})는 구역 값을 서버가 들고 있어 이 칸들이 늘 비어 있고, 디스크 저장소만 서버 저장에 묶여 있다.
 */
public abstract class SectionStorage<R> implements AutoCloseable, ChunkSystemSectionStorage {

    private final Long2ObjectMap<Optional<R>> storage = new Long2ObjectOpenHashMap<>();
    private final LongLinkedOpenHashSet dirty = new LongLinkedOpenHashSet();
    private final Function<Runnable, Codec<R>> codec;
    private final Function<Runnable, R> factory;
    private final RegistryAccess registryAccess;
    private final ChunkIOErrorReporter errorReporter;
    protected final LevelHeightAccessor levelHeightAccessor;
    private final RegionFileStorage regionStorage;

    /** 바닐라 생성자. simpleRegionStorage 가 null(폴더 없는 시험용 월드)이면 디스크 저장소 없이 만든다. */
    public SectionStorage(SimpleRegionStorage simpleRegionStorage, Function<Runnable, Codec<R>> codec, Function<Runnable, R> factory,
                          RegistryAccess registryAccess, ChunkIOErrorReporter errorReporter, LevelHeightAccessor levelHeightAccessor) {
        this.codec = codec;
        this.factory = factory;
        this.registryAccess = registryAccess;
        this.errorReporter = errorReporter;
        this.levelHeightAccessor = levelHeightAccessor;
        this.regionStorage = simpleRegionStorage == null ? null : simpleRegionStorage.worker.storage;
    }

    @Override
    public final RegionFileStorage moonrise$getRegionStorage() { return regionStorage; }

    @Override
    public void close() throws java.io.IOException { moonrise$close(); }
}
