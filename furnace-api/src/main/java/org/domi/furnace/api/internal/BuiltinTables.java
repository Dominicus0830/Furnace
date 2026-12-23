package org.domi.furnace.api.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 블록·아이템 표를 서버 밖 모듈(호환 계층)도 읽는 곳. 배포 jar 에는 표가 없고 서버가 첫 기동 때 만든 폴더를 알려 준다. */
public final class BuiltinTables {

    private static volatile Path root;

    private BuiltinTables() {}

    /** 서버가 표 폴더를 알린다. */
    public static void install(Path tables) {
        root = tables;
    }

    /** 클래스패스에 있으면(개발 실행·시험) 그것이 먼저, 아니면 만든 표. 둘 다 없으면 null. */
    public static InputStream stream(String resource) {
        InputStream in = BuiltinTables.class.getClassLoader().getResourceAsStream(resource);
        if (in != null) return in;
        Path tables = root;
        if (tables == null || !Files.isRegularFile(tables.resolve(resource))) return null;
        try {
            return Files.newInputStream(tables.resolve(resource));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
