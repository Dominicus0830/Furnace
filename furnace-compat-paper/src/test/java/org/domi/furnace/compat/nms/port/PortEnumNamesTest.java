package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 이식 줄 파일의 열거형 선언(`enum <NMS 열거형> = <서버 열거형>`, 설계 port-kinds-batch-2026-12-05 C2)마다 양쪽 상수 이름·순서가 같은가.
 * 경계는 상수 이름으로 건너므로 이름이 어긋나면 그 상수가 건널 때 거절된다 — 그 전에 빌드에서 잡는다.
 */
class PortEnumNamesTest {

    static final Path DIR = Path.of("src/shimspec/ports-1.21.10");

    @Test
    void declaredEnumsHaveTheSameConstants() throws Exception {
        List<String[]> decls = new ArrayList<>();
        int read = 0;
        try (var files = Files.list(DIR)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".ports")).sorted().toList()) {
                read++;
                for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                    String s = line.strip();
                    if (!s.startsWith("enum ")) continue;
                    String[] two = s.substring(5).split("=");
                    decls.add(new String[] {p.getFileName() + ": " + s, two[0].strip(), "org.domi.furnace.server." + two[1].strip()});
                }
            }
        }
        assertTrue(read > 0, "no .ports files found under " + DIR.toAbsolutePath());
        for (String[] d : decls) {
            Class<?> nms = Class.forName(d[1]), srv = Class.forName(d[2]);
            assertTrue(nms.isEnum() && srv.isEnum(), d[0] + ": both sides must be enums");
            assertEquals(names(nms), names(srv), d[0] + ": constants differ");
        }
    }

    static List<String> names(Class<?> e) {
        return Arrays.stream(e.getEnumConstants()).map(c -> ((Enum<?>) c).name()).toList();
    }
}
