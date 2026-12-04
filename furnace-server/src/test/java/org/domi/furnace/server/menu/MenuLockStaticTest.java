package org.domi.furnace.server.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * 재검토 조건 1(이식 다리 설계 6.1): 서버 코드는 메뉴 잠금을 도우미({@link MenuLock#hold()}) 하나로만 잡는다 — 쥔 잠금 기록(R2)이 빠지는 자리가 없게.
 * 소스를 글자로 본다.
 */
class MenuLockStaticTest {

    private static final Pattern SYNC_MENU_LOCK = Pattern.compile("synchronized\\s*\\([^;{]*menuLock\\s*\\(\\s*\\)");
    private static final Pattern SLOT_LOCK = Pattern.compile("\\bslotLock\\s*\\(\\s*\\)");
    private static final List<String> SLOT_LOCK_ALLOWED = List.of("entity/PlayerInventory.java", "menu/MenuLock.java");

    private static List<Path> sources() throws IOException {
        List<Path> out = new ArrayList<>();
        for (String root : List.of("src/main/java", "src/test/java")) {
            Path r = Path.of(root);
            if (!Files.isDirectory(r)) continue;
            try (Stream<Path> s = Files.walk(r)) {
                s.filter(p -> p.toString().endsWith(".java")).forEach(out::add);
            }
        }
        return out;
    }

    @Test
    void noServerCodeSynchronizesOnMenuLock() throws IOException {
        List<String> bad = new ArrayList<>();
        int files = 0;
        for (Path p : sources()) {
            if (p.endsWith("MenuLockStaticTest.java")) continue;
            files++;
            String src = Files.readString(p);
            var m = SYNC_MENU_LOCK.matcher(src);
            while (m.find()) bad.add(p + ":" + (src.substring(0, m.start()).split("\n", -1).length));
        }
        assertTrue(files > 1000, "서버 소스를 찾지 못함(작업 폴더 " + Path.of("").toAbsolutePath() + ")");
        assertEquals(List.of(), bad, "메뉴 잠금은 try (var held = p.menuLock().hold()) 로만 잡는다");
    }

    /** 인벤토리 칸 잠금은 PlayerInventory 안에서도 MenuLock.acquire 로만 잡는다(쥔 잠금 기록·R2 를 지나지 않는 기다림이 없게). */
    @Test
    void inventoryLocksOnlyThroughAcquire() throws IOException {
        String src = Files.readString(Path.of("src/main/java/org/domi/furnace/server/entity/PlayerInventory.java"));
        var m = Pattern.compile("\\block\\s*\\.\\s*(lock|tryLock|lockInterruptibly)\\s*\\(").matcher(src);
        List<String> bad = new ArrayList<>();
        while (m.find()) bad.add("PlayerInventory.java:" + src.substring(0, m.start()).split("\n", -1).length);
        assertEquals(List.of(), bad, "PlayerInventory 는 칸 잠금을 MenuLock.acquire 로만 잡는다");
        assertTrue(src.contains("MenuLock.acquire(lock, owner)"), "PlayerInventory 의 잡기 도우미가 없다");
    }

    @Test
    void slotLockOnlyInsideMenuLock() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : sources()) {
            if (p.endsWith("MenuLockStaticTest.java")) continue;
            String rel = p.toString().replace('\\', '/');
            if (SLOT_LOCK_ALLOWED.stream().anyMatch(rel::endsWith)) continue;
            if (SLOT_LOCK.matcher(Files.readString(p)).find()) bad.add(rel);
        }
        assertEquals(List.of(), bad, "인벤토리 칸 잠금 자체는 MenuLock 만 쓴다(묶음은 holdSlots, 메뉴는 menuLock().hold())");
    }
}
