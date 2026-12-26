// 월드 폴더 안의 심볼릭 링크 검사(바닐라 DirectoryValidator·PathAllowList 1.20.1).
package org.domi.furnace.server.world.storage;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SymlinkCheckTest {
    @TempDir Path tmp;

    @Test
    void forbiddenLinkInsideWorldStopsOpening() throws Exception {
        Path outside = Files.createDirectory(tmp.resolve("outside"));
        Path world = Files.createDirectory(tmp.resolve("world"));
        LevelStorage.open(world).close();
        Files.createSymbolicLink(world.resolve("region"), outside);
        var e = assertThrows(SymlinkCheck.ForbiddenSymlinksException.class, () -> LevelStorage.open(world));
        assertEquals("Failed to validate '" + world + "'. Found forbidden symlinks: " + world.resolve("region") + "->" + outside, e.getMessage());

        Path list = tmp.resolve(SymlinkCheck.ALLOW_FILE);
        Files.writeString(list, "# 주석\n\n/nowhere\n");
        assertThrows(SymlinkCheck.ForbiddenSymlinksException.class, () -> LevelStorage.open(world));
        for (String ok : new String[] {outside.toString(), "[prefix]" + tmp, "[glob]" + tmp + "/out*", "[regex].*side"}) {
            Files.writeString(list, ok + "\n");
            LevelStorage.open(world).close();
        }
        Files.writeString(list, outside + "\n[what]x\n");   // 못 읽는 줄이 있으면 모두 막는다
        assertThrows(SymlinkCheck.ForbiddenSymlinksException.class, () -> LevelStorage.open(world));
    }

    @Test
    void worldFolderItselfMayBeALink() throws Exception {
        Path real = Files.createDirectory(tmp.resolve("real"));
        Path world = Files.createSymbolicLink(tmp.resolve("world"), real);
        LevelStorage.open(world).close();
        Files.createSymbolicLink(real.resolve("x"), tmp.resolve("gone"));
        assertThrows(SymlinkCheck.ForbiddenSymlinksException.class, () -> LevelStorage.open(world));
        LevelStorage.open(tmp.resolve("new")).close();
    }
}
