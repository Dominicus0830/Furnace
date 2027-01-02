package org.domi.furnace.server.plugin.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Paper 가 플러그인에 보이는 라이브러리를 Furnace 도 빠짐없이 보인다. 빠지면 그 라이브러리를 쓰는 플러그인·호환 코드가
 * NoClassDefFoundError 로 실패한다(Mojang logging 이 빠져 dynmap 이 안 켜졌던 것).
 */
class PaperLibraryCoverageTest {

    /** 받지 않는 것과 까닭. {@code 그룹:아티팩트} 의 앞머리. */
    private static final Map<String, String> ELSEWHERE = Map.ofEntries(
            Map.entry("io.papermc.paper:", "호환 모듈이 Paper API 를 싣는다"),
            Map.entry("io.netty:", "서버 jar 에 있다"),
            Map.entry("com.google.code.gson:gson", "서버 jar 에 있다"),
            Map.entry("org.slf4j:slf4j-api", "서버 jar 에 있다"),
            Map.entry("org.jline:jline-reader", "서버 jar 에 있다"),
            Map.entry("org.jline:jline-terminal:", "서버 jar 에 있다"),
            Map.entry("com.google.errorprone:", "서버 jar 에 있다"),
            Map.entry("org.ow2.asm:", "호환 모듈이 더 새 판을 싣는다"),
            Map.entry("com.google.guava:listenablefuture", "빈 jar"),
            Map.entry("org.apache.logging.log4j:log4j-slf4j2-impl", "서버 로그의 SLF4J 구현이 따로 있다"),
            Map.entry("ca.spottedleaf:concurrentutil", "호환 모듈이 싣는다"),
            Map.entry("com.velocitypowered:", "호환 모듈이 자바 구현을 싣는다"),
            Map.entry("com.destroystokyo.paper:paper-mojangapi", "호환 모듈이 그 클래스를 싣는다"),
            Map.entry("me.lucko:spark-", "spark 본체를 싣지 않는다(API 만 보이면 SparkProvider.get() 이 실패한다)"),
            Map.entry("io.papermc.parchment.data:", "인자 이름 표 — 클래스가 없고 Paper 안에서만 쓴다"),
            Map.entry("io.papermc:", "Paper 가 플러그인을 다시 잇는 데 쓰는 내부 도구"),
            Map.entry("net.neoforged", "Paper 가 플러그인을 다시 잇는 데 쓰는 내부 도구"));

    private static final Set<String> NOT_ON_CENTRAL = Set.of("net.md-5:bungeecord-chat",
            "org.spongepowered:configurate-core", "org.spongepowered:configurate-yaml");

    private static List<String[]> paper() throws IOException {
        try (InputStream in = PaperLibraryCoverageTest.class.getResourceAsStream("/plugin/paper-1.21.10-libraries.txt")) {
            List<String[]> out = new ArrayList<>();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (!line.isBlank() && !line.startsWith("#")) out.add(line.strip().split(" "));
            }
            return out;
        }
    }

    @Test
    void everyPaperLibraryIsProvided() throws IOException {
        Map<String, ServerLibraries.Artifact> ours = new LinkedHashMap<>();
        for (var g : ServerLibraries.DEFAULT.groups()) {
            for (var a : g.artifacts()) ours.put(a.library().group() + ":" + a.library().artifact(), a);
        }
        List<String> missing = new ArrayList<>();
        for (String[] p : paper()) {
            String coordinate = p[1];
            String[] c = coordinate.split(":");
            ServerLibraries.Artifact a = ours.get(c[0] + ":" + c[1]);
            if (a == null) {
                if (ELSEWHERE.keySet().stream().noneMatch((coordinate + ":")::startsWith)) missing.add(coordinate);
            } else if (!a.library().version().equals(c[2])) {
                // Paper 의 bungeecord-chat·Configurate(스냅샷) 판은 Maven Central 에 없다
                assertTrue(NOT_ON_CENTRAL.contains(c[0] + ":" + c[1]), "Paper 와 다른 판: " + coordinate);
            } else {
                assertEquals(p[0], a.sha256(), coordinate);
            }
        }
        assertTrue(missing.isEmpty(), "Paper 는 주는데 Furnace 에 없는 라이브러리: " + missing);
    }
}
