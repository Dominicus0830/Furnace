// 힙 큰 페이지: /proc/self/maps 에서 힙 자리를 바로 찾는지, 이 기계의 진짜 힙에 부탁이 들어가는지.
package org.domi.furnace.server.mem;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

public class HugePagesTest {

    private static final long G = 1L << 30;

    @Test
    void readsTheSelectedMode() {
        assertEquals("madvise", HugePages.selected("always [madvise] never\n"));
        assertEquals("never", HugePages.selected("always madvise [never]"));
        assertEquals("", HugePages.selected("?"));
    }

    // 쓴 부분과 아직 안 쓴 부분이 이어진 힙 전체. 파일을 붙인 영역(CDS)과 떨어진 영역은 들지 않는다
    @Test
    void findsTheWholeReservedHeap() {
        List<String> maps = List.of(
                "680000000-6a0000000 rw-p 00000000 00:00 0 ",
                "6a0000000-7ff000000 ---p 00000000 00:00 0 ",
                "7ff000000-800000000 rw-p 00d00000 fe:00 1234                       /usr/lib/jvm/lib/server/classes.jsa",
                "800000000-800c00000 rw-p 00000000 fe:00 1234                       /usr/lib/jvm/lib/server/classes.jsa",
                "7f0000000000-7f0000100000 rw-p 00000000 00:00 0 ",
                "ffffffffff600000-ffffffffff601000 --xp 00000000 00:00 0                  [vsyscall]");
        assertEquals(new HugePages.Area(0x680000000L, 0x7ff000000L, true), HugePages.heapArea(maps, 0x690000010L, 6 * G));
        assertEquals(new HugePages.Area(0x680000000L, 0x7ff000000L, true), HugePages.heapArea(maps, 0x680000000L, 6 * G));
        assertNull(HugePages.heapArea(maps, 0x7ff000010L, 6 * G));   // 파일 영역 안
        assertNull(HugePages.heapArea(maps, 0x10L, 6 * G));
    }

    // 힙 바로 옆에 다른 메모리가 붙어 있으면 힙이 닿을 수 있는 데까지만
    @Test
    void staysWithinReachOfTheHeap() {
        HugePages.Area a = HugePages.heapArea(List.of("7f0000000000-7f4000000000 rw-p 00000000 00:00 0 "), 0x7f2000000000L, G);
        assertTrue(a.start() >= 0x7f2000000000L - G - (4 << 20) && a.end() <= 0x7f2000000000L + G + (4 << 20), a.toString());
        assertTrue(a.start() < 0x7f2000000000L && a.end() > 0x7f2000000000L);
    }

    // 켠 뒤 힙 영역에 커널의 "큰 페이지" 표시(smaps 의 hg)가 붙는다. 커널 설정이 madvise 인 리눅스에서만 볼 수 있다
    @Test
    @EnabledOnOs(OS.LINUX)
    void marksTheRealHeap() throws Exception {
        Path enabled = Path.of("/sys/kernel/mm/transparent_hugepage/enabled");
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.exists(enabled) && HugePages.selected(Files.readString(enabled)).equals("madvise"));
        HugePages.start();
        boolean marked = false;
        for (String line : Files.readAllLines(Path.of("/proc/self/smaps"))) marked |= line.startsWith("VmFlags:") && (line + " ").contains(" hg ");
        assertTrue(marked, "표시가 붙은 영역이 없음");
    }
}
