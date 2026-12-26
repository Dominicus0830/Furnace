package net.minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.state.BlockState;

/** 오류 보고의 한 갈래(Mojang 이름, Paper 1.20.1): 이름표 붙은 값들과 스택 줄. {@link CrashReport#addCategory} 가 만든다. */
public class CrashReportCategory {

    private final String title;
    private final List<Entry> entries = new ArrayList<>();
    private StackTraceElement[] stackTrace = new StackTraceElement[0];

    public CrashReportCategory(String title) { this.title = title; }

    public static String formatLocation(LevelHeightAccessor world, double x, double y, double z) {
        return String.format(Locale.ROOT, "%.2f,%.2f,%.2f - %s", x, y, z, formatLocation(world, BlockPos.containing(x, y, z)));
    }

    public static String formatLocation(LevelHeightAccessor world, BlockPos pos) { return formatLocation(world, pos.getX(), pos.getY(), pos.getZ()); }

    /** 월드 자리, 섹션(16칸)·지역 파일(32청크)에서의 자리. 높이를 못 물으면 그 조각만 못 찾았다고 적는다(바닐라). */
    public static String formatLocation(LevelHeightAccessor world, int x, int y, int z) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append(String.format(Locale.ROOT, "World: (%d,%d,%d)", x, y, z));
        } catch (Throwable t) {
            sb.append("(Error finding world loc)");
        }
        sb.append(", ");
        try {
            int cx = x >> 4, cy = y >> 4, cz = z >> 4;
            sb.append(String.format(Locale.ROOT, "Section: (at %d,%d,%d in %d,%d,%d; chunk contains blocks %d,%d,%d to %d,%d,%d)",
                    x & 15, y & 15, z & 15, cx, cy, cz, cx << 4, world.getMinBuildHeight(), cz << 4,
                    (cx + 1 << 4) - 1, world.getMaxBuildHeight() - 1, (cz + 1 << 4) - 1));
        } catch (Throwable t) {
            sb.append("(Error finding chunk loc)");
        }
        sb.append(", ");
        try {
            int rx = x >> 9, rz = z >> 9;
            sb.append(String.format(Locale.ROOT, "Region: (%d,%d; contains chunks %d,%d to %d,%d, blocks %d,%d,%d to %d,%d,%d)",
                    rx, rz, rx << 5, rz << 5, (rx + 1 << 5) - 1, (rz + 1 << 5) - 1, rx << 9, world.getMinBuildHeight(), rz << 9,
                    (rx + 1 << 9) - 1, world.getMaxBuildHeight() - 1, (rz + 1 << 9) - 1));
        } catch (Throwable t) {
            sb.append("(Error finding world loc)");
        }
        return sb.toString();
    }

    public CrashReportCategory setDetail(String name, CrashReportDetail<String> callable) {
        try {
            setDetail(name, (Object) callable.call());
        } catch (Throwable t) {
            setDetailError(name, t);
        }
        return this;
    }

    public CrashReportCategory setDetail(String name, Object detail) {
        entries.add(new Entry(name, detail));
        return this;
    }

    public void setDetailError(String name, Throwable throwable) { setDetail(name, (Object) throwable); }

    /** 지금 스레드의 스택에서 이 메서드와 부른 쪽 {@code ignoredCallCount} 줄을 뺀 것. 남은 줄 수를 돌려준다. */
    public int fillInStackTrace(int ignoredCallCount) {
        StackTraceElement[] all = Thread.currentThread().getStackTrace();
        if (all.length <= 0) return 0;
        stackTrace = new StackTraceElement[all.length - 3 - ignoredCallCount];
        System.arraycopy(all, 3 + ignoredCallCount, stackTrace, 0, stackTrace.length);
        stackTrace = io.papermc.paper.util.StacktraceDeobfuscator.INSTANCE.deobfuscateStacktrace(stackTrace);
        return stackTrace.length;
    }

    /** 첫 두 줄이 원인 예외의 줄과 이어지는가. 이어지면 첫 줄을 원인의 것(줄 번호가 맞는 쪽)으로 바꾼다. */
    public boolean validateStackTrace(StackTraceElement prev, StackTraceElement next) {
        if (stackTrace.length == 0 || prev == null) return false;
        StackTraceElement first = stackTrace[0];
        if (first.isNativeMethod() != prev.isNativeMethod() || !first.getClassName().equals(prev.getClassName())
                || !first.getFileName().equals(prev.getFileName()) || !first.getMethodName().equals(prev.getMethodName())) return false;
        if (next != null != stackTrace.length > 1) return false;
        if (next != null && !stackTrace[1].equals(next)) return false;
        stackTrace[0] = prev;
        return true;
    }

    public void trimStacktrace(int callCount) {
        StackTraceElement[] out = new StackTraceElement[stackTrace.length - callCount];
        System.arraycopy(stackTrace, 0, out, 0, out.length);
        stackTrace = out;
    }

    public void getDetails(StringBuilder sb) {
        sb.append("-- ").append(title).append(" --\n").append("Details:");
        for (Entry e : entries) sb.append("\n\t").append(e.getKey()).append(": ").append(e.getValue());
        if (stackTrace != null && stackTrace.length > 0) {
            sb.append("\nStacktrace:");
            for (StackTraceElement e : stackTrace) sb.append("\n\tat ").append(e);
        }
    }

    public StackTraceElement[] getStacktrace() { return stackTrace; }

    public static void populateBlockDetails(CrashReportCategory element, LevelHeightAccessor world, BlockPos pos, BlockState state) {
        if (state != null) element.setDetail("Block", Objects.requireNonNull(state)::toString);
        element.setDetail("Block location", () -> formatLocation(world, pos));
    }

    static class Entry {
        private final String key;
        private final String value;

        public Entry(String name, Object detail) {
            this.key = name;
            this.value = detail == null ? "~~NULL~~"
                    : detail instanceof Throwable t ? "~~ERROR~~ " + t.getClass().getSimpleName() + ": " + t.getMessage() : detail.toString();
        }

        public String getKey() { return key; }

        public String getValue() { return value; }
    }
}
