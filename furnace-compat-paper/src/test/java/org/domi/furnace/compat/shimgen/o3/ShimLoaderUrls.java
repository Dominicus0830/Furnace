package org.domi.furnace.compat.shimgen.o3;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 정답기 시험의 shim 로더 경로: 실행 때처럼 껍데기 jar 가 앞, 그다음 진짜 Mojang 라이브러리(DataFixerUpper·Brigadier·authlib — 시험 경로의 손 대역보다 먼저),
 * 그 뒤 시험 실행 클래스패스(호환 계층·서버·시험 서버), 마지막에 시험 경로에 없는 바닐라 라이브러리(Guava·fastutil 등 빈자리만).
 * 서버는 호환 계층이 닿는 묶음(DFU·Brigadier·authlib·Guava·fastutil …)을 진짜 jar 로 붙이므로(PluginBootstrapper.compatCore), 몸통 복사가 옮긴
 * 정적 값 조각이 대역에 없는 DFU 클래스를 검증 때 찾다 클래스 전체가 깨지는 일이 시험에서만 생기지 않게 한다.
 */
final class ShimLoaderUrls {
    private ShimLoaderUrls() {}

    static List<URL> urls() throws IOException {
        List<String> vanilla = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            String p = line.trim();
            if (p.isEmpty() || p.endsWith("server-mojmap.jar") || p.contains("log4j-slf4j2-impl")) continue;
            vanilla.add(p);
        }
        List<URL> out = new ArrayList<>();
        out.add(Path.of(System.getProperty("furnace.fullShells.jar")).toUri().toURL());
        for (String p : vanilla) if (p.contains("datafixerupper") || p.contains("brigadier") || p.contains("authlib")) out.add(Path.of(p).toUri().toURL());
        for (String p : System.getProperty("java.class.path").split(File.pathSeparator)) if (!p.isBlank()) out.add(Path.of(p).toUri().toURL());
        for (String p : vanilla) if (!(p.contains("datafixerupper") || p.contains("brigadier") || p.contains("authlib"))) out.add(Path.of(p).toUri().toURL());
        return out;
    }
}
