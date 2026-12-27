package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 패킷 바이트 정답기: 진짜 바닐라 1.20.1 이 쓴 게임 단계 프레임(번호 + 본문)을 플러그인이 쓰는 길({@code ConnectionProtocol.PLAY})로 읽고 다시 쓰면 같은 바이트여야 한다.
 * 표본은 종류마다 바닐라가 읽어 낸 무작위 조각의 정본과, 바닐라 객체로 만든 것({@code VanillaPacketProbe#made}). 못 하는 종류는 {@link #GAPS} 에 까닭과 함께 적힌 것뿐이다.
 */
@Tag("full-shells")
class PacketCodecShellTest {

    /** 종류마다 무작위 조각을 몇 번 만들어 보나. 시간이 아니라 횟수로 끊어 어느 기계에서나 같은 표본이 나온다. */
    private static final int TRIES = 600;

    /** 아직 못 바꾸는 값: 종류 → 실패 글의 한 토막(모두 까닭을 밝힌 거절이고, 틀린 바이트는 없다). 고쳐졌는데 남아 있으면 시험이 알려 준다. */
    private static final Map<String, String> GAPS = Map.of(
            // 레지스트리에 없는 채팅 종류 번호 — 무작위 조각에만 나온다(클라이언트도 그런 번호에서 끊긴다)
            "clientbound/disguised_chat", "no chat type has the id");

    /**
     * 본문에 순서 없는 묶음(NBT 복합 태그, 발전 과제의 조건 이름, 태그의 레지스트리)이 든 종류. 바닐라는 HashMap 이 도는 차례로 써서 바닐라끼리도 다시 쓸 때마다, 라이브러리 판이나 실행마다
     * 순서가 달라진다(뜻이 없는 순서 — 클라이언트도 맵에 담는다). 그래서 이 종류만 바닐라가 읽을 수 있고 바이트 묶음이 같으면 받아들인다.
     */
    private static final Set<String> UNORDERED = Set.of("clientbound/container_set_content", "clientbound/container_set_slot", "clientbound/set_equipment",
            "clientbound/set_entity_data", "clientbound/block_entity_data", "clientbound/update_advancements", "clientbound/update_tags",
            "serverbound/container_click", "serverbound/set_creative_mode_slot");

    /** 빈 태그가 실린 블록 엔티티 패킷 — 바닐라 생성자는 빈 태그를 "없음"으로 바꿔 서버가 만들 수 없는 값이고, Furnace 값도 그렇게 담는다. */
    private static final byte[] EMPTY_TAG = {10, 0, 0, 0};

    /** 값끼리 바꾸는 다리가 없어 본문 바이트로 보여 주는 종류 — 다리를 지난 패킷도 바닐라 바이트 그대로여야 한다. */
    private static final Set<String> SHOWN_BY_BYTES = Set.of("clientbound/block_entity_data", "clientbound/boss_event", "clientbound/commands",
            "clientbound/explode", "clientbound/level_particles", "clientbound/login", "clientbound/map_item_data", "clientbound/merchant_offers",
            "clientbound/open_screen", "clientbound/recipe", "clientbound/respawn", "clientbound/set_objective",
            "clientbound/set_player_team", "clientbound/update_advancements", "clientbound/update_recipes", "clientbound/update_tags", "serverbound/custom_payload");

    @Test
    @SuppressWarnings("unchecked")
    void rewritesVanillaFramesByteForByte() throws Exception {
        Path tmp = Files.createTempDirectory("o3-packets");
        List<URL> vanUrls = new ArrayList<>();
        List<String> vanPaths = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")))) {
            if (line.isBlank()) continue;
            vanUrls.add(Path.of(line.trim()).toUri().toURL());
            vanPaths.add(line.trim());
        }
        EntityOracleTest.compileVanillaProbe(tmp, vanPaths, "VanillaPacketProbe");
        compilePlainSystemReport(tmp);
        vanUrls.add(0, tmp.toUri().toURL());
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader van = new URLClassLoader("vanilla", vanUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
             URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            var stdout = System.out;
            var stderr = System.err;
            Thread.currentThread().setContextClassLoader(van);
            Class<?> vp = Class.forName("furnaceo3.VanillaPacketProbe", true, van);
            Class.forName("net.minecraft.SharedConstants", true, van).getMethod("tryDetectVersion").invoke(null);
            Class.forName("net.minecraft.server.Bootstrap", true, van).getMethod("bootStrap").invoke(null);
            vp.getMethod("init").invoke(null);
            System.setOut(stdout);   // 바닐라 부트스트랩이 표준 출력을 로거로 바꿔 둔다
            System.setErr(stderr);
            var samples = vp.getMethod("samples", boolean.class, int.class, int.class, int.class, long.class);
            var canon = vp.getMethod("canon", boolean.class, byte[].class);
            var vanillaLeft = vp.getMethod("left", boolean.class, byte[].class);
            Map<String, List<byte[]>> made = (Map<String, List<byte[]>>) vp.getMethod("made").invoke(null);
            Thread.currentThread().setContextClassLoader(shim);
            Class<?> sp = Class.forName(PacketCodecProbe.class.getName(), true, shim);
            sp.getMethod("init").invoke(null);
            Map<String, String> failures = new TreeMap<>();
            List<String> empty = new ArrayList<>();
            Set<String> unusedGaps = new java.util.TreeSet<>(GAPS.keySet());
            Set<String> compared = new java.util.HashSet<>();
            int kinds = 0, frames = 0;
            try {
                var rewrite = sp.getMethod("rewrite", boolean.class, byte[].class);
                var shown = sp.getMethod("shown", boolean.class, byte[].class);
                var shimLeft = sp.getMethod("left", boolean.class, byte[].class);
                for (boolean cb : new boolean[] {true, false}) {
                    for (var e : new TreeMap<>((Map<String, Integer>) vp.getMethod("kinds", boolean.class).invoke(null, cb)).entrySet()) {
                        String name = (cb ? "clientbound/" : "serverbound/") + e.getKey();
                        Thread.currentThread().setContextClassLoader(van);
                        List<byte[]> s = new ArrayList<>((List<byte[]>) samples.invoke(null, cb, e.getValue(), 20, TRIES, 7L + e.getValue()));
                        s.addAll(made.getOrDefault(e.getKey(), List.of()));
                        kinds++;
                        frames += s.size();
                        if (s.isEmpty()) empty.add(name);
                        if (!s.isEmpty() && !GAPS.containsKey(name)) {
                            byte[] longer = Arrays.copyOf(s.getFirst(), s.getFirst().length + 3);
                            Object want = vanillaLeft.invoke(null, cb, longer);
                            Thread.currentThread().setContextClassLoader(shim);
                            Object left = shimLeft.invoke(null, cb, longer);
                            // 서버 코덱은 남는 바이트를 읽는 자리에서 바로 거절한다(-1). 바닐라는 디코더가 거절한다 — 조용히 삼키지만 않으면 된다
                            if (!want.equals(left) && !left.equals(-1)) failures.put(name + " (extra bytes)", "vanilla leaves " + want + " but " + left);
                        }
                        for (byte[] frame : s) {
                            Thread.currentThread().setContextClassLoader(shim);
                            Object got = rewrite.invoke(null, cb, frame);
                            Thread.currentThread().setContextClassLoader(van);
                            String why = got instanceof byte[] b ? difference(frame, b, (byte[]) canon.invoke(null, cb, b), UNORDERED.contains(name)) : (String) got;
                            if (why != null && GAPS.containsKey(name) && why.contains(GAPS.get(name))) {
                                unusedGaps.remove(name);
                                continue;
                            }
                            if (why != null) failures.merge(name, why, (a, b) -> a.contains(b) || a.length() > 1500 ? a : a + "\n    " + b);
                            if (!SHOWN_BY_BYTES.contains(name)) continue;
                            if (name.equals("clientbound/block_entity_data") && endsWith(frame, EMPTY_TAG)) continue;
                            Thread.currentThread().setContextClassLoader(shim);
                            Object through = shown.invoke(null, cb, frame);
                            if (through == null) continue;
                            compared.add(name);
                            Thread.currentThread().setContextClassLoader(van);
                            String lost = through instanceof byte[] b ? difference(frame, b, (byte[]) canon.invoke(null, cb, b), UNORDERED.contains(name)) : String.valueOf(through);
                            if (lost != null) failures.merge(name + " (shown)", lost, (a, b) -> a.contains(b) || a.length() > 1500 ? a : a + "\n    " + b);
                        }
                    }
                }
                Thread.currentThread().setContextClassLoader(shim);
                System.out.println("[packet-codec] kinds " + kinds + ", frames " + frames + ", no sample " + empty + ", failing " + failures.keySet());
                assertEquals(List.of(), empty, "kinds without a vanilla sample");
                assertTrue(failures.isEmpty(), () -> "bytes differ from vanilla: " + failures);
                assertEquals(SHOWN_BY_BYTES, compared, "kinds shown through their bytes that had a sample the server accepts");
                assertEquals(Set.of("clientbound/bundle_delimiter"), ((Map<String, String>) sp.getMethod("notShown").invoke(null)).keySet(), "kinds that packet listeners cannot see");
                assertEquals(Set.of(), unusedGaps, "gaps that are fixed now - remove them");
            } finally {
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }

    /**
     * 바닐라는 태그를 못 읽을 때마다 오류 보고서를 만들고, 그때마다 컴퓨터 사양을 조사한다(리눅스에서는 lshw 같은 명령을 돌린다 — GitHub 기계에서 이 시험이
     * 5분을 넘겼다). 무작위 조각은 수천 번 실패하므로 바닐라 로더 앞자리에 조사하지 않는 같은 이름의 클래스를 둔다. 읽고 쓰는 코드는 그대로다.
     */
    private static void compilePlainSystemReport(Path out) throws Exception {
        Path src = Files.createDirectories(out.resolve("src/net/minecraft")).resolve("SystemReport.java");
        Files.writeString(src, """
                package net.minecraft;
                public class SystemReport {
                    public void setDetail(String name, String value) {}
                    public void setDetail(String name, java.util.function.Supplier<String> value) {}
                    public void appendToCrashReportString(StringBuilder out) {}
                    public String toLineSeparatedString() { return ""; }
                }
                """);
        assertEquals(0, javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-d", out.toString(), src.toString()));
    }

    /** 같으면 null. */
    private static String difference(byte[] want, byte[] got, byte[] gotCanon, boolean anyOrder) {
        if (Arrays.equals(want, got)) return null;
        if (anyOrder && gotCanon != null && Arrays.equals(sorted(want), sorted(got))) return null;
        String w = HexFormat.of().formatHex(want), g = HexFormat.of().formatHex(got);
        return "vanilla " + w.substring(0, Math.min(120, w.length())) + " but " + g.substring(0, Math.min(120, g.length()));
    }

    private static boolean endsWith(byte[] b, byte[] tail) {
        return b.length >= tail.length && Arrays.equals(b, b.length - tail.length, b.length, tail, 0, tail.length);
    }

    private static byte[] sorted(byte[] b) {
        byte[] c = b.clone();
        Arrays.sort(c);
        return c;
    }
}
