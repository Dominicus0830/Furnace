package org.domi.furnace.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 배포 jar 에는 블록·아이템 표가 없고 첫 기동 때 cache/ 에 만든다. 클래스 로더로 직접 읽으면 배포 jar 에서만 깨진다. */
class GeneratedTableAccessStaticTest {

    private static final Pattern TABLE = Pattern.compile("\"/?(blocks|items|entities|entity_data|registries)/[^\"]*(\\.(txt|json|gz)\"|-\")");

    @Test
    void generatedTablesAreReadThroughBuiltinTables() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String s = Files.readString(p);
                if (TABLE.matcher(s).find() && !s.contains("BuiltinTables.stream(")) bad.add(p.toString());
            }
        }
        assertEquals(List.of(), bad);
    }
}
