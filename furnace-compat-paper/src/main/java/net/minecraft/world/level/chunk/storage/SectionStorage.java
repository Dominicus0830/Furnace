package net.minecraft.world.level.chunk.storage;

import com.mojang.datafixers.DataFixer;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.LevelHeightAccessor;

/**
 * 구역마다 값을 두는 저장소(Mojang 이름 shim, 2026-12-22): 칸은 Paper 와 같고 몸통은 전체 껍데기가 Paper 것을 붙인다. 서버 월드의 관심 지점 저장소
 * ({@code PoiManager})는 구역 값을 서버가 들고 있어 이 칸들이 늘 비어 있고, 디스크 저장소만 서버 저장에 묶여 있다.
 */
public class SectionStorage<R> extends RegionFileStorage implements AutoCloseable {

    private final Long2ObjectMap<Optional<R>> storage = new Long2ObjectOpenHashMap<>();
    private final LongLinkedOpenHashSet dirty = new LongLinkedOpenHashSet();
    private final Function<Runnable, Codec<R>> codec;
    private final Function<Runnable, R> factory;
    private final DataFixer fixerUpper;
    private final DataFixTypes type;
    public final RegistryAccess registryAccess;
    protected final LevelHeightAccessor levelHeightAccessor;

    /** 바닐라 생성자. */
    public SectionStorage(java.nio.file.Path folder, Function<Runnable, Codec<R>> codec, Function<Runnable, R> factory, DataFixer fixerUpper, DataFixTypes type,
                          boolean dsync, RegistryAccess registryAccess, LevelHeightAccessor levelHeightAccessor) {
        super(folder, dsync);
        this.codec = codec;
        this.factory = factory;
        this.fixerUpper = fixerUpper;
        this.type = type;
        this.registryAccess = registryAccess;
        this.levelHeightAccessor = levelHeightAccessor;
    }
}
