package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * T-263 상태 정의 정답기. 연결 줄 중 상태 정의 짓기 관용구(@idiom(block-state-define, …))가 단 멤버마다, 바닐라(부트스트랩한 블록 등록)와
 * shim(실행 때와 같은 로더 + 시험 서버의 블록 표)에서 그 멤버가 소유 클래스의 선언에 닿는 블록 <b>모두</b>를 받는 쪽으로 두고, 새 상태 정의
 * 짓는 이({@code StateDefinition.Builder})를 넘겨 부른 뒤 짓는 이에 든 속성(지도 순서·이름·종류·값 클래스·가능한 값과 그 이름)을 견준다.
 * 같은 짓는 이에 한 번 더 불러 중복 속성 예외의 종류·문구까지 견준다.
 *
 * 멤버는 가상 호출이 아닌 그 선언 그대로 부르고, 가상 호출로 닿는 블록이 없으면(하위 클래스가 덮어쓰고 super 로만 부름) 소유 클래스의 인스턴스
 * 블록 모두를 받는 쪽으로 둔다.
 *
 * <p>센다: 증명(모든 받는 쪽에서 같음 + 속성이 하나 이상 + 두 번째 부름이 중복 예외), 받는 쪽 없음, shim "아직 지원 안 함". 다름은 실패.
 * 카나리(잘못 이은 몸통): 증명된 줄 A 의 받는 블록에서 shim 관용구 몸통을 직접 부른다 — A 의 값으로 부르면 바닐라 A 와 같아야 하고(되짚기),
 * 이웃한 줄 B 의 값으로 부르면(바닐라 A·B 의 속성 목록이 갈릴 때) 바닐라 A 와 달라야 한다. CI 로그에는 숫자만, 이름 든 표는 build/ 에만.
 */
@Tag("full-shells")
class StateDefinitionOracleTest {
    static final String UNSUPPORTED = "THREW:org.domi.furnace.compat.nms.UnsupportedNmsCall";
    static final String DUPLICATE = "THREW:java.lang.IllegalArgumentException:";

    record Proved(String label, String receiver, String values, String vanillaProps) {}

    @Test
    void linkedStateDefinitionsMatchVanilla() throws Exception {
        Path tmp = Files.createTempDirectory("o2-define");
        List<URL> vanUrls = new ArrayList<>();
        List<String> vanPaths = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            vanUrls.add(Path.of(line.trim()).toUri().toURL());
            vanPaths.add(line.trim());
        }
        EntityOracleTest.compileVanillaProbe(tmp, vanPaths, "VanillaBlockProbe");
        vanUrls.add(0, tmp.toUri().toURL());
        List<URL> shimUrls = new ArrayList<>();
        shimUrls.add(Path.of(System.getProperty("furnace.fullShells.jar")).toUri().toURL());
        for (String p : System.getProperty("java.class.path").split(File.pathSeparator)) if (!p.isBlank()) shimUrls.add(Path.of(p).toUri().toURL());

        List<BlockStateOracleTest.Member> members = BlockStateOracleTest.members(Path.of("src/shimspec/links-" + System.getProperty("furnace.vdiff.mc", "1.21.1")),
                idiom -> BlockStateOracleTest.idiomName(idiom).equals("block-state-define"));
        int proved = 0, noReceiver = 0, superOnly = 0, unsupported = 0, privateUnresolved = 0, receiversRun = 0, canaryCaught = 0, canaryMissed = 0;
        List<String> failures = new ArrayList<>();
        List<Proved> provedList = new ArrayList<>();
        StringBuilder table = new StringBuilder("# T-263 state definition oracle (member results, names - build output only)\n\n| member | receivers | result |\n|---|---|---|\n");
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader van = new URLClassLoader("vanilla", vanUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
             URLClassLoader shim = new URLClassLoader("shim", shimUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> vp = Class.forName("furnaceo3.VanillaBlockProbe", true, van);
            Class<?> sp = Class.forName(ShimBlockProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            java.io.PrintStream out = System.out, err = System.err;
            Thread.currentThread().setContextClassLoader(van);
            try {
                vp.getMethod("init").invoke(null);
            } finally {
                System.setOut(out);   // 바닐라 Bootstrap 이 표준 출력을 자기 로거로 바꾼다
                System.setErr(err);
            }
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init").invoke(null);
            try {
                BlockStateOracleTest.Probe v = new BlockStateOracleTest.Probe(vp, van), s = new BlockStateOracleTest.Probe(sp, shim);
                assertEquals(v.call("allBlocks"), s.call("allBlocks"), "block registry order differs");
                for (BlockStateOracleTest.Member m0 : members) {
                    String name = m0.name();
                    if (name.startsWith("#")) {
                        name = EntityOracleTest.resolve(Class.forName(m0.owner(), false, van), name, m0.desc());
                        if (name == null) {
                            privateUnresolved++;
                            continue;
                        }
                    }
                    String label = m0.owner() + "." + name + m0.desc();
                    String recv = v.call("receivers", m0.owner(), name, m0.desc());
                    boolean viaSuper = false;
                    if (recv.isEmpty()) {   // 하위 클래스가 덮어쓰고 super 로만 부르는 선언: 소유 클래스의 인스턴스 블록 모두에 그 선언 그대로
                        recv = v.call("instances", m0.owner());
                        viaSuper = true;
                    }
                    if (recv.isEmpty() || recv.equals("-")) {
                        noReceiver++;
                        table.append("| ").append(label).append(" | - | no block reaches this declaration |\n");
                        continue;
                    }
                    if (viaSuper) superOnly++;
                    String[] receivers = recv.split(",");
                    String wrong = null, firstVanilla = null, firstShim = null;
                    boolean anyUnsupported = false;
                    for (String r : receivers) {
                        String a = v.call("define", m0.owner(), name, m0.desc(), r), b = s.call("define", m0.owner(), name, m0.desc(), r);
                        receiversRun++;
                        if (firstVanilla == null) {
                            firstVanilla = a;
                            firstShim = b;
                        }
                        if (a.equals(b)) {
                            if (props(a).isEmpty() || !line(a, "first").equals("null") || !line(a, "again").startsWith(DUPLICATE)) {
                                wrong = label + " receiver=" + r + ": vanilla answer is not a plain definition: " + a;
                                break;
                            }
                            continue;
                        }
                        if (b.contains(UNSUPPORTED)) {
                            anyUnsupported = true;
                            continue;
                        }
                        wrong = label + " receiver=" + r + ":\n vanilla=" + a + "\n shim=" + b;
                        break;
                    }
                    if (wrong != null) {
                        failures.add(wrong);
                        table.append("| ").append(label).append(" | ").append(receivers.length).append(" | DIFFERS |\n");
                    } else if (anyUnsupported) {
                        unsupported++;
                        table.append("| ").append(label).append(" | ").append(receivers.length).append(" | shim unsupported |\n");
                    } else {
                        proved++;
                        String idiom = m0.idiom();
                        provedList.add(new Proved(label, receivers[0], idiom.substring(idiom.indexOf(',') + 1).trim(), props(firstVanilla)));
                        table.append("| ").append(label).append(" | ").append(receivers.length).append(" | proved (").append(props(firstVanilla).split("\n").length)
                                .append(" properties").append(viaSuper ? ", via super" : "").append(") |\n");
                    }
                }
                // 카나리(잘못 이은 몸통): 증명된 줄 A 의 받는 블록에서 shim 관용구 몸통을 직접 부른다 — A 의 값이면 바닐라 A 와 같아야 하고(되짚기),
                // 이웃한 줄 B 의 값이면(바닐라 A·B 의 속성 목록이 갈릴 때) 바닐라 A 와 달라야 한다
                for (int i = 0; i < provedList.size(); i++) {
                    Proved a = provedList.get(i);
                    String own = s.call("defineWith", a.receiver(), a.values());
                    if (!own.equals(a.vanillaProps())) failures.add("canary control: the idiom body called with its own values differs: " + a.label());
                    if (i + 1 == provedList.size()) continue;
                    Proved b = provedList.get(i + 1);
                    if (a.vanillaProps().equals(b.vanillaProps())) continue;
                    String wrongBody = s.call("defineWith", a.receiver(), b.values());
                    if (!wrongBody.equals(a.vanillaProps())) canaryCaught++;
                    else {
                        canaryMissed++;
                        failures.add("canary missed: " + a.label() + " linked with the values of " + b.label());
                    }
                }
            } finally {
                Thread.currentThread().setContextClassLoader(shim);
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        Path report = Path.of(System.getProperty("furnace.define.report", "build/reports/state-definition-oracle/report.md"));
        Files.createDirectories(report.getParent());
        Files.writeString(report, table.toString(), StandardCharsets.UTF_8);
        System.out.println("[state-definition-oracle] members=" + members.size() + " proved=" + proved + " noReceiver=" + noReceiver + " superOnly=" + superOnly + " shimUnsupported=" + unsupported
                + " privateUnresolved=" + privateUnresolved + " receivers=" + receiversRun + " canary caught=" + canaryCaught + " missed=" + canaryMissed);
        assertEquals(List.of(), failures, "linked state definitions must match vanilla on every receiving block");
        // 채택된 줄은 모두 증명되어야 한다(2026-12-04 측정: 128줄) — 하나라도 증명에서 빠지면 실패
        assertTrue(members.size() >= 128, "state definition idiom lines: " + members.size());
        assertEquals(members.size(), proved, "every adopted state definition line must be proved by the oracle");
        assertTrue(canaryCaught >= 50, "canaries that could be told apart: " + canaryCaught);
    }

    /** 탐침 답에서 속성 줄(prop…)만. */
    static String props(String answer) {
        StringBuilder sb = new StringBuilder();
        for (String l : answer.split("\n")) if (l.startsWith("prop")) sb.append(l).append('\n');
        return sb.toString();
    }

    /** 탐침 답에서 열쇠 key 의 값. */
    static String line(String answer, String key) {
        for (String l : answer.split("\n")) if (l.startsWith(key + "\t")) return l.substring(key.length() + 1);
        return "";
    }
}
