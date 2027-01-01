// 리눅스에서 자바 힙을 2MB 짜리 큰 메모리 페이지에 올려 달라고 커널에 부탁한다(madvise). -XX:+UseTransparentHugePages 를 켜고 java 를 띄운 것과 같은 일을
// 서버가 켜지면서 스스로 한다 — 서버장이 시작 옵션을 바꾸지 않아도 되게.
// 엔티티·청크가 많은 틱은 흩어진 객체를 읽느라 시간을 쓰고, 4KB 페이지로는 힙 몇 GB 의 주소 표(TLB)가 늘 모자라 읽을 때마다 표를 다시 찾는다.
// 메모리를 놓는 방식만 바뀌고 게임 계산·난수·쓰는 힙의 한도는 그대로다. 숫자와 확인법: context-notes/2026-12-28-gather500.md
package org.domi.furnace.server.mem;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.compress.NativeDeflate;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HugePages {

    private static final Logger log = LoggerFactory.getLogger(HugePages.class);

    private static final Path THP = Path.of("/sys/kernel/mm/transparent_hugepage");
    private static final int MADV_HUGEPAGE = 14, MADV_COLLAPSE = 25;   // linux/mman.h (모든 CPU 에서 같다)
    /** 이보다 큰 "큰 페이지"(64KB 페이지 커널의 512MB)는 조금만 써도 메모리를 통째로 먹으므로 쓰지 않는다. */
    private static final long MAX_PAGE = 4L << 20;
    /** 힙이 자라면 새로 붙은 자리는 부탁이 지워진 채라 이 간격으로 다시 부탁한다. 이미 되어 있으면 거의 공짜인 시스템 콜 하나다. */
    private static final long REPEAT_MILLIS = 1000;

    private HugePages() {}

    /** [start, end) — 이 프로세스의 메모리 영역 하나. 파일을 붙인 영역은 anonymous 가 거짓. */
    record Area(long start, long end, boolean anonymous) {}

    /** 서버를 켤 때 한 번, 힙을 많이 쓰기 전에. 못 하는 곳(다른 운영체제·다른 GC·이미 켜짐)에서는 아무 일도 하지 않는다. 끄기: -Dfurnace.hugePages=false */
    public static void start() {
        if ("false".equals(System.getProperty("furnace.hugePages")) || !Files.isDirectory(THP)) return;
        try {
            String mode = selected(Files.readString(THP.resolve("enabled")));
            if (mode.equals("never")) {
                log.info(Lang.t("mem.huge-pages-off", THP.resolve("enabled")));
                return;
            }
            // always 면 커널이 이미 모든 메모리에 쓴다
            if (!mode.equals("madvise") || flag("UseTransparentHugePages") || flag("UseLargePages")) return;
            if (!flag("UseG1GC") && !flag("UseParallelGC") && !flag("UseSerialGC")) return;   // ZGC 는 힙을 다른 방식(공유 메모리)으로 놓는다
            long page = Long.parseLong(Files.readString(THP.resolve("hpage_pmd_size")).strip());
            if (page > MAX_PAGE) return;
            NativeDeflate.loadLibrary();
            Area heap = heapArea(Files.readAllLines(Path.of("/proc/self/maps")), address0(new byte[16]), Runtime.getRuntime().maxMemory());
            if (heap == null || !advise(heap)) return;
            Thread t = new Thread(() -> keep(heap, page), "furnace-huge-pages");
            t.setDaemon(true);
            t.start();
            log.info(Lang.t("mem.huge-pages"));
        } catch (IOException | RuntimeException | LinkageError e) {
            log.debug("Huge pages are not available", e);   // 없어도 서버는 똑같이 돈다
        }
    }

    private static void keep(Area heap, long page) {
        // 부탁하기 전에 이미 쓴 자리(-XX:+AlwaysPreTouch 면 힙 전부)를 큰 페이지로 모은다. 안 쓴 자리는 커널이 바로 거절하고, 6.1 보다 옛 커널은 모두 거절한다(그때는 커널이 뒤에서 천천히 모은다)
        for (long at = Math.ceilDiv(heap.start, page) * page; at + page <= heap.end; at += page) advise0(at, page, MADV_COLLAPSE);
        while (true) {
            try {
                Thread.sleep(REPEAT_MILLIS);
            } catch (InterruptedException e) {
                return;
            }
            advise(heap);
        }
    }

    private static boolean advise(Area heap) { return advise0(heap.start, heap.end - heap.start, MADV_HUGEPAGE) == 0; }

    /** "always [madvise] never" 에서 고른 것. */
    static String selected(String line) {
        int a = line.indexOf('['), b = line.indexOf(']');
        return a < 0 || b < a ? "" : line.substring(a + 1, b);
    }

    private static boolean flag(String name) {
        var bean = ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class);
        try {
            return Boolean.parseBoolean(bean.getVMOption(name).getValue());
        } catch (IllegalArgumentException unknownOption) {
            return false;
        }
    }

    /**
     * /proc/self/maps 에서 힙(주소 inside 를 품은 이어진 익명 영역)을 찾는다. 못 찾으면 null. 힙은 처음에 통째로 예약돼 한 자리에 이어져 있다(안 쓴 부분은 접근 금지 영역).
     * 다른 메모리가 바로 옆에 붙어 있을 수 있어 inside 에서 maxHeap 넘게 떨어진 곳은 뺀다.
     */
    static Area heapArea(List<String> maps, long inside, long maxHeap) {
        List<Area> all = new ArrayList<>();
        int at = -1;
        for (String line : maps) {
            Area a = parse(line);
            if (Long.compareUnsigned(inside, a.start) >= 0 && Long.compareUnsigned(inside, a.end) < 0) at = all.size();
            all.add(a);
        }
        if (at < 0 || !all.get(at).anonymous) return null;
        int from = at, to = at;
        while (from > 0 && all.get(from - 1).anonymous && all.get(from - 1).end == all.get(from).start) from--;
        while (to + 1 < all.size() && all.get(to + 1).anonymous && all.get(to + 1).start == all.get(to).end) to++;
        long start = Math.max(all.get(from).start, inside - maxHeap & ~(MAX_PAGE - 1)), end = Math.min(all.get(to).end, inside + maxHeap + MAX_PAGE & ~(MAX_PAGE - 1));
        return new Area(start, end, true);
    }

    /** "680000000-800000000 rw-p 00000000 00:00 0 [이름]" — 뒤의 inode 가 0 이고 이름이 없거나 [anon…] 이면 익명. */
    private static Area parse(String line) {
        String[] f = line.trim().split("\\s+", 6);
        int dash = f[0].indexOf('-');
        boolean anonymous = f[4].equals("0") && (f.length < 6 || f[5].startsWith("[anon"));
        return new Area(Long.parseUnsignedLong(f[0], 0, dash, 16), Long.parseUnsignedLong(f[0], dash + 1, f[0].length(), 16), anonymous);
    }

    private static native long address0(byte[] a);

    private static native int advise0(long address, long length, int advice);
}
