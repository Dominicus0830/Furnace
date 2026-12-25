package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Paper 추상 되돌리기(AbstractRestore, 남은 shim 자동화 2단계): 실제 껍데기 jar 에서
 * <ul>
 *   <li>닿지 않는 던지는 몸통은 Paper 처럼 추상 선언이 됐고(패킷 듣는 쪽 인터페이스 — 서버에 구현이 없다),</li>
 *   <li>호환 세계의 구체 클래스가 고르는 몸통(손 레지스트리가 물려받는 Registry 기본 메서드)은 그대로 던지는 몸통이고 보고서에 고르는 클래스와 함께 남는다.</li>
 * </ul>
 */
@Tag("full-shells")
class AbstractRestoreTest {
    private static final String CLIENT_LISTENER = "net/minecraft/network/protocol/game/ClientGamePacketListener";

    @Test
    void unreachablePaperAbstractBodiesAreAbstractAgain() throws Exception {
        Map<String, Integer> listener = methods(CLIENT_LISTENER);
        long abstracts = listener.entrySet().stream().filter(e -> e.getKey().startsWith("handle") && (e.getValue() & Opcodes.ACC_ABSTRACT) != 0).count();
        assertTrue(abstracts >= 100, "ClientGamePacketListener 의 handle* 가 Paper 처럼 추상이어야 한다: " + abstracts);
        // 손 레지스트리(NmsMappedRegistry 등)가 물려받는 기본 메서드는 닿으므로 몸통이 남는다
        Integer keys = methods("net/minecraft/core/Registry").get("keys(Lcom/mojang/serialization/DynamicOps;)Ljava/util/stream/Stream;");
        assertNotNull(keys);
        assertEquals(0, keys & Opcodes.ACC_ABSTRACT, "Registry.keys 는 손 레지스트리가 고르는 몸통이라 남는다");
    }

    @Test
    void reportListsWhatStaysReachable() throws Exception {
        Path jar = Path.of(System.getProperty("furnace.fullShells.jar"));
        String report = Files.readString(jar.resolveSibling("report.md"));
        assertTrue(report.contains("## Paper abstract restore (AbstractRestore)"), "보고서에 되돌리기 절이 있어야 한다");
        // 예는 일부러 막아 둔 몸통으로 든다: Feature.place 는 축소 빌드용 예비 객체(FurnaceFeature)만 고른다
        assertTrue(report.contains("- reachable net/minecraft/world/level/levelgen/feature/Feature#place(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z <- "),
                "닿는 몸통은 고르는 클래스와 함께 보고된다");
    }

    private static Map<String, Integer> methods(String owner) throws Exception {
        Map<String, Integer> out = new HashMap<>();
        try (ZipFile z = new ZipFile(System.getProperty("furnace.fullShells.jar")); InputStream in = z.getInputStream(z.getEntry(owner + ".class"))) {
            new ClassReader(in.readAllBytes()).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    out.put(name + desc, access);
                    return null;
                }
            }, ClassReader.SKIP_CODE);
        }
        return out;
    }
}
