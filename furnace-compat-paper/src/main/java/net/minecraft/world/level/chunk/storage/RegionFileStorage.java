package net.minecraft.world.level.chunk.storage;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import org.domi.furnace.compat.nms.NmsBoundCalls;
import org.domi.furnace.compat.nms.NmsPaperBody;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 지역 파일 저장소(Mojang 이름 shim, 2026-12-26): 칸은 Paper 와 같고 몸통은 전체 껍데기가 Paper 것을 붙인다. 플러그인이 자기 폴더로 만든 것은 Paper 처럼 파일을 스스로 열고,
 * 서버 월드의 것은 서버 저장에 묶여 있어({@link org.domi.furnace.compat.nms.NmsLevelStorages}) 지역 파일을 찾는 곳과 내려 쓰기만 서버로 간다.
 */
public class RegionFileStorage implements AutoCloseable {

    public final Long2ObjectLinkedOpenHashMap<RegionFile> regionCache = new Long2ObjectLinkedOpenHashMap<>();
    private final Path folder;
    private final boolean sync;
    private final boolean isChunkData;
    private final LongLinkedOpenHashSet nonExistingRegionFiles = new LongLinkedOpenHashSet();
    /** 서버 손잡이 칸({@link NmsBoundCalls#bind}). 전역 표에 두면 손잡이가 월드를, 월드가 이 객체를 붙들어 내린 월드가 메모리에 남는다. */
    @SuppressWarnings("unused")
    private transient Object furnace$bound;

    /** Paper: 청크 하나가 이보다 크면 큰 엔티티를 따로 떼어 저장하던 옛 문턱. 1.20.1 Paper 에도 읽는 곳이 {@link #isOverzealous} 뿐이다. */
    private static int SIZE_THRESHOLD;

    static { resetFilterThresholds(); }

    private static void resetFilterThresholds() { SIZE_THRESHOLD = Math.max(1024 * 4, Integer.getInteger("Paper.FilterThreshhold", 1024 * 8)); }

    static boolean isOverzealous() { return SIZE_THRESHOLD == 1024; }

    protected RegionFileStorage(Path folder, boolean sync) { this(folder, sync, false); }

    RegionFileStorage(Path folder, boolean sync, boolean isChunkData) {
        this.folder = folder;
        this.sync = sync;
        this.isChunkData = isChunkData;
    }

    private static UnsupportedNmsCall noBody(String method) { return new UnsupportedNmsCall("RegionFileStorage#" + method, "this build has no Paper bodies for RegionFileStorage"); }

    /** Paper: 그 청크가 드는 지역 파일. lock 이면 그 파일의 자물쇠를 잡은 채 준다(부른 쪽이 푼다). */
    public synchronized RegionFile getRegionFile(ChunkPos pos, boolean existingOnly, boolean lock) throws IOException {
        if (!NmsBoundCalls.bound(this)) return paperRegionFile(pos, existingOnly, lock);
        RegionFile file = (RegionFile) NmsBoundCalls.call(this, "RegionFileStorage#getRegionFile", new Object[] {pos, existingOnly});
        if (file != null && lock) org.domi.furnace.compat.nms.NmsLevelStorages.lock(file);
        return file;
    }

    @NmsPaperBody("getRegionFile")
    private RegionFile paperRegionFile(ChunkPos pos, boolean existingOnly, boolean lock) throws IOException { throw noBody("getRegionFile"); }

    /** Paper: 이미 연 지역 파일만. */
    public synchronized RegionFile getRegionFileIfLoaded(ChunkPos pos) {
        if (NmsBoundCalls.bound(this)) return (RegionFile) NmsBoundCalls.call(this, "RegionFileStorage#getRegionFile", new Object[] {pos, true});
        return regionCache.getAndMoveToFirst(ChunkPos.asLong(pos.getRegionX(), pos.getRegionZ()));
    }

    public CompoundTag read(ChunkPos pos) throws IOException { return paperRead(pos); }

    @NmsPaperBody("read")
    private CompoundTag paperRead(ChunkPos pos) throws IOException { throw noBody("read"); }

    protected void write(ChunkPos pos, CompoundTag tag) throws IOException { paperWrite(pos, tag); }

    @NmsPaperBody("write")
    private void paperWrite(ChunkPos pos, CompoundTag tag) throws IOException { throw noBody("write"); }

    /** 호환 모듈 전용: {@link #write}(Paper 에서는 하위 클래스만 부른다). */
    public final void furnaceWrite(ChunkPos pos, CompoundTag tag) throws IOException { write(pos, tag); }

    /** 바닐라: 연 지역 파일을 모두 닫는다. 서버에 묶인 저장소는 연 파일이 없다. */
    @Override
    public synchronized void close() throws IOException { eachOpen(RegionFile::close); }

    private interface FileStep { void run(RegionFile file) throws IOException; }

    /** 연 파일마다 돈다. 하나가 던져도 나머지를 다 돌고, 첫 예외에 나머지를 붙여 던진다. */
    private void eachOpen(FileStep step) throws IOException {
        IOException failed = null;
        for (RegionFile file : regionCache.values()) {
            try {
                step.run(file);
            } catch (IOException e) {
                if (failed == null) failed = e;
                else failed.addSuppressed(e);
            }
        }
        if (failed != null) throw failed;
    }

    public synchronized void flush() throws IOException {
        if (NmsBoundCalls.bound(this)) NmsBoundCalls.call(this, "RegionFileStorage#flush", new Object[0]);
        else paperFlush();
    }

    @NmsPaperBody("flush")
    private void paperFlush() throws IOException { throw noBody("flush"); }
}
