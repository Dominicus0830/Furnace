package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.junit.jupiter.api.Test;

/** 창 종류 표(M 줄): 표의 클래스가 전부 창 클래스이고 생성기 전용 생성자를 가지며, 런타임 표가 파일과 같다. */
class NmsMenuKindsTest {

    @Test
    void everyMenuKindClassIsAWindowClassTheMirrorCanBuild() throws Exception {
        int n = 0;
        for (String l : Files.readAllLines(Path.of("src/shimspec/kind-menus-1.21.10.txt"))) {
            if (l.isBlank() || l.startsWith("#")) continue;
            String[] w = l.split(" ");
            assertEquals("M", w[0], l);
            Class<?> c = Class.forName(w[2]);
            assertTrue(AbstractContainerMenu.class.isAssignableFrom(c), w[2] + " is a window class");
            var ctor = c.getDeclaredConstructor(ShimCtor.class);   // 거울을 만드는 생성자
            assertTrue(ctor != null);
            assertEquals(w[2], NmsKinds.menuClass(w[1]), "the runtime table has " + w[1]);
            n++;
        }
        assertEquals(25, n, "vanilla 1.21.1 registers 25 window kinds, all with a window class here (generic_9x1..6 share ChestMenu)");
    }
}
