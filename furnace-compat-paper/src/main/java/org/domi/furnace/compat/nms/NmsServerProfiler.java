package org.domi.furnace.compat.nms;

import net.minecraft.util.profiling.EmptyProfileResults;
import net.minecraft.util.profiling.ProfileResults;
import net.minecraft.util.profiling.ResultField;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.domi.furnace.compat.CompatInternals;

/** {@code MinecraftServer} 의 프로파일러 메서드를 서버의 {@code /debug}·{@code /perf} 기록기로 잇는다. */
public final class NmsServerProfiler {

    private NmsServerProfiler() {}

    public static ProfileResults stopTimeProfiler() {
        long[] r = CompatInternals.get().stopTimeProfiler();
        return r == null ? EmptyProfileResults.EMPTY : new Results(r[0], (int) r[1]);
    }

    public static void startRecording(Consumer<ProfileResults> stopped, Consumer<Path> finished) {
        CompatInternals.get().startRecordingMetrics(
                r -> stopped.accept(r[0] == 0 && r[1] == 0 ? EmptyProfileResults.EMPTY : new Results((long) (r[0] * 1.0E9), (int) r[1])),
                zip -> finished.accept(unpack(zip)));
    }

    /** Paper 의 보고서 경로는 임시 폴더다(PerfCommand 가 압축한 뒤 지운다). 서버의 압축 파일은 남기고 내용만 임시 폴더에 푼다. */
    static Path unpack(Path zip) {
        try (InputStream in = Files.newInputStream(zip); ZipInputStream entries = new ZipInputStream(in)) {
            Path dir = Files.createTempDirectory("minecraft-profiling");
            for (ZipEntry e; (e = entries.getNextEntry()) != null; ) {
                Path to = dir.resolve(e.getName()).normalize();
                if (!to.startsWith(dir) || e.isDirectory()) continue;
                Files.createDirectories(to.getParent());
                Files.copy(entries, to);
            }
            return dir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 걸린 시간과 틱 수만 있는 결과(서버는 구역별로 재지 않는다 — Paper 의 이 프로파일러도 getTimes 는 비고 saveResults 는 거짓). */
    private static final class Results implements ProfileResults {
        private final long endNanos = System.nanoTime();
        private final int endTicks = NmsServerState.tickCount(net.minecraft.server.MinecraftServer.getServer());
        private final long nanos;
        private final int ticks;

        Results(long nanos, int ticks) {
            this.nanos = nanos;
            this.ticks = ticks;
        }

        public List<ResultField> getTimes(String path) { return List.of(); }
        public boolean saveResults(Path path) { return false; }
        public long getStartTimeNano() { return endNanos - nanos; }
        public int getStartTimeTicks() { return endTicks - ticks; }
        public long getEndTimeNano() { return endNanos; }
        public int getEndTimeTicks() { return endTicks; }
        public String getProfilerResults() { return ""; }
    }
}
