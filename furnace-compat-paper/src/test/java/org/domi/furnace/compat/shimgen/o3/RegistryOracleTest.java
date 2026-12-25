package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
 * 12-05 레지스트리 연결 정답기. Paper 정적 초기화 조각(몸통 복사)이 만든 shim 내장 레지스트리마다, 바닐라(부트스트랩한 레지스트리)와
 * 번호·이름·값 클래스를 번호 순서로 견준다. shim 에서 등록되지 않은 이름(조각이 안 옮겨짐)은 빈 번호로 남아야 하고 다른 이름의 번호를 밀면 안 된다.
 * 플러그인 자리의 등록은 바닐라처럼 얼린 레지스트리 오류여야 한다. CI 로그에는 숫자만, 이름 든 표는 build/ 에만.
 */
@Tag("full-shells")
class RegistryOracleTest {

    static String lambdaFree(String s) { return s.replaceAll("\\$\\$Lambda/0x[0-9a-f]+", "\\$\\$Lambda"); }

    @Test
    void bootstrapRegistriesMatchVanillaIds() throws Exception {
        Path tmp = Files.createTempDirectory("o3-registry");
        List<URL> vanUrls = new ArrayList<>();
        List<String> vanPaths = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            vanUrls.add(Path.of(line.trim()).toUri().toURL());
            vanPaths.add(line.trim());
        }
        EntityOracleTest.compileVanillaProbe(tmp, vanPaths, "VanillaRegistryProbe");
        vanUrls.add(0, tmp.toUri().toURL());
        int complete = 0, partial = 0, entries = 0, holes = 0, emptyFields = 0;
        int compSame = 0, compNotBuilt = 0, compVanillaError = 0, compShimError = 0;
        List<String> failures = new ArrayList<>();
        List<String> compFailures = new ArrayList<>();
        StringBuilder table = new StringBuilder("# registry oracle (names - build output only)\n\n| registry | result |\n|---|---|\n");
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader van = new URLClassLoader("vanilla", vanUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
             URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> vp = Class.forName("furnaceo3.VanillaRegistryProbe", true, van);
            Class<?> sp = Class.forName(ShimRegistryProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            java.io.PrintStream out = System.out, err = System.err;
            Thread.currentThread().setContextClassLoader(van);
            try {
                vp.getMethod("init").invoke(null);
            } finally {
                System.setOut(out);
                System.setErr(err);
            }
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init").invoke(null);
            try {
                String regs = (String) sp.getMethod("bootstrapRegistries").invoke(null);
                assertTrue(!regs.isEmpty(), "no bootstrap registry was created");
                // 손으로 적은 서버 표: 번호가 어긋나면 클라이언트가 다른 블록 엔티티로 읽는다
                String types = (String) vp.getMethod("dump", String.class).invoke(null, "minecraft:block_entity_type");
                assertEquals(types.lines().map(l -> l.split(" ")[1]).toList(),
                        List.of(org.domi.furnace.server.block.entity.BlockEntity.TYPES), "server block entity type ids");
                for (String reg : regs.split(",")) {
                    if (reg.startsWith("!")) {
                        emptyFields++;
                        table.append("| ").append(reg.substring(1)).append(" | field empty (slice not copied or threw) |\n");
                        continue;
                    }
                    String v = (String) vp.getMethod("dump", String.class).invoke(null, reg);
                    String s = (String) sp.getMethod("dump", String.class).invoke(null, reg);
                    String missing = (String) sp.getMethod("missing", String.class).invoke(null, reg);
                    // 람다 값의 클래스 이름은 숨은 클래스 번호가 붙는다(로더마다 다름) — 번호를 뗀다
                    String[] vl = lambdaFree(v).split("\n"), sl = s.isEmpty() ? new String[0] : lambdaFree(s).split("\n");
                    String wrong = null;
                    for (int i = 0; i < sl.length; i++) {
                        if (sl[i].endsWith(" null null") || sl[i].contains(" null ")) {
                            holes++;
                            continue;
                        }
                        entries++;
                        if (i >= vl.length || !vl[i].equals(sl[i])) {
                            wrong = "id " + i + ": vanilla=" + (i < vl.length ? vl[i] : "-") + " shim=" + sl[i];
                            break;
                        }
                    }
                    String frozen = (String) sp.getMethod("pluginRegister", String.class).invoke(null, reg);
                    if (!frozen.startsWith("Registry is already frozen")) wrong = "plugin-time register did not fail like vanilla: " + frozen;
                    if (wrong != null) {
                        failures.add(reg + ": " + wrong);
                        table.append("| ").append(reg).append(" | DIFFERS ").append(wrong).append(" |\n");
                    } else if (missing.equals("[]")) {
                        complete++;
                        table.append("| ").append(reg).append(" | same (").append(vl.length).append(") |\n");
                    } else {
                        partial++;
                        table.append("| ").append(reg).append(" | same where present, missing ").append(missing).append(" |\n");
                    }
                }
                // 아이템 기본 컴포넌트: Paper 몸통이 만든 데이터 컴포넌트 종류의 코덱으로 서버 값을 읽고 다시 쓴 저장 꼴이 바닐라가 쓴 것과 같은가
                String vc = (String) vp.getMethod("components").invoke(null);
                java.lang.reflect.Method comp = sp.getMethod("component", String.class, String.class);
                table.append("\n## item default components through Paper-built component codecs\n\n");
                for (String line : vc.split("\n")) {
                    if (line.isBlank()) continue;
                    String[] p = line.split(" ", 3);
                    String sv = (String) comp.invoke(null, p[0], p[1]);
                    if (sv.equals("-")) {
                        compNotBuilt++;
                    } else if (p[2].equals("!error")) {
                        compVanillaError++;   // 바닐라도 데이터 팩 레지스트리 없이는 못 쓰는 값(노래 등)
                    } else if (sv.equals(p[2])) {
                        compSame++;
                    } else if (sv.startsWith("!")) {
                        compShimError++;   // 아직 shim 이 못 하는 값(던지는 껍데기 등) — 다른 답이 아니라 실패로 센다
                        table.append("- ").append(p[0]).append(' ').append(p[1]).append(": shim cannot encode yet: ").append(sv).append('\n');
                    } else {
                        compFailures.add(p[0] + " " + p[1]);
                        table.append("- ").append(p[0]).append(' ').append(p[1]).append(": vanilla=").append(p[2]).append(" shim=").append(sv).append('\n');
                    }
                }
                // 아이템 스택 저장·읽기: Paper 몸통 CODEC(components 는 필드 사슬로 손 스택의 패치) — 바닐라가 쓴 SNBT 와 같고, 바닐라 SNBT 를 읽어 다시 써도 같다
                String vs = (String) vp.getMethod("stacks").invoke(null);
                String ss = (String) sp.getMethod("stacks").invoke(null);
                assertEquals(vs, ss, "ItemStack.saveOptional differs");
                assertEquals(vs, sp.getMethod("reparse", String.class).invoke(null, vs), "ItemStack.parseOptional of vanilla SNBT differs");
                assertEquals(vs, vp.getMethod("reparse", String.class).invoke(null, vs));
                System.out.printf("[registry oracle] item stack save/parse same=%d%n", vs.split("\n").length);
            } finally {
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        Path report = Path.of("build/reports/registry-oracle.md");
        Files.createDirectories(report.getParent());
        Files.writeString(report, table);
        System.out.printf("[registry oracle] complete=%d partial=%d emptyFields=%d entries=%d holes=%d differ=%d%n", complete, partial, emptyFields, entries, holes, failures.size());
        System.out.printf("[registry oracle] components same=%d differ=%d shimCannotEncode=%d notPaperBuilt=%d vanillaCannotEncode=%d%n", compSame, compFailures.size(),
                compShimError, compNotBuilt, compVanillaError);
        assertEquals(List.of(), failures);
        assertTrue(complete > 0, "no registry was complete");
        assertEquals(List.of(), compFailures, "item default components differ (see build/reports/registry-oracle.md)");
        assertTrue(compSame > 0, "no item component went through a Paper-built codec");
    }
}
