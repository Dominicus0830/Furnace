package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 합친 던지는 몸통이 잘 돌던 손 하위의 몸통을 가리지 않는지 — 실제 서명표로 만든 껍데기 jar 로 본다(2026-12-22).
 * 추상 상위(CraftBlockData)에 던지는 몸통이 붙으면 플러그인 로더가 그 이름으로 부른 호출을 막는다. 객체는 하위(CompatBlockData)라 몸통이 있는데도 못 부르게 되어
 * FAWE 의 편집이 통째로 안 됐다. 손 shim 만으로도 모든 실제 객체에 몸통이 있는 메서드는 덧붙이지 않아야 한다.
 */
@Tag("full-shells")
class FullShellsShadowTest {

    private record Type(int access, String superName, List<String> interfaces, Map<String, Integer> methods, Set<String> throwing, Map<String, String> bridges) {
        boolean concrete() { return (access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE)) == 0; }
    }

    @Test
    void mergedThrowingBodiesDoNotShadowHandImplementations() throws IOException {
        Map<String, Type> hand = read(Path.of(System.getProperty("furnace.fullShells.compatJar")));
        Map<String, Type> shells = read(Path.of(System.getProperty("furnace.fullShells.jar")));
        assertFalse(hand.isEmpty());
        assertFalse(shells.isEmpty());
        Map<String, List<String>> subtypes = new HashMap<>();
        hand.forEach((name, t) -> {
            if (t.superName() != null) subtypes.computeIfAbsent(t.superName(), k -> new ArrayList<>()).add(name);
            for (String i : t.interfaces()) subtypes.computeIfAbsent(i, k -> new ArrayList<>()).add(name);
        });
        Set<String> shadowed = new TreeSet<>();
        shells.forEach((name, shell) -> {
            Type original = hand.get(name);
            if (original == null) return;
            for (String key : shell.throwing()) {
                if (key.startsWith("<") || original.methods().containsKey(key) || !inheritsAbstract(hand, original, key)) continue;
                if (everyObjectImplements(hand, subtypes, name, key)) shadowed.add(name + "#" + key);
            }
        });
        assertEquals(Set.of(), shadowed);
    }

    /**
     * 덧붙인 던지는 몸통(과 그것만 부르는 다리)이 손 상위 클래스의 도는 몸통을 가리지 않는다. 반환형을 좁혀 다시 선언한 CraftInventoryCrafting.getItem 이 던지는 채
     * 다리까지 옮겨져, 상위의 getItem 으로 잘 돌던 인벤토리 클릭 처리기(WorldGuard)가 끊긴 일이 있다(2026-12-27).
     */
    @Test
    void mergedThrowingBodiesDoNotHideLiveSuperclassMethods() throws IOException {
        Map<String, Type> hand = read(Path.of(System.getProperty("furnace.fullShells.compatJar")));
        Map<String, Type> shells = read(Path.of(System.getProperty("furnace.fullShells.jar")));
        Set<String> hidden = new TreeSet<>();
        shells.forEach((name, shell) -> {
            Type original = hand.get(name);
            if (original == null || SERVER_OWNED.contains(name)) return;
            Set<String> keys = new TreeSet<>(shell.throwing());
            shell.bridges().forEach((bridge, target) -> { if (shell.throwing().contains(target)) keys.add(bridge); });
            for (String key : keys) {
                if (key.startsWith("<") || original.methods().containsKey(key)) continue;
                for (Type t = hand.get(original.superName()); t != null; t = hand.get(t.superName())) {
                    Integer a = t.methods().get(key);
                    if (a == null || (a & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) != 0) continue;
                    if ((a & Opcodes.ACC_ABSTRACT) == 0 && !t.throwing().contains(key)) hidden.add(name + "#" + key);
                    break;
                }
            }
        });
        hidden.removeAll(DELIBERATE_SHELLS);
        assertEquals(Set.of(), hidden);
    }

    /** 일부러 남긴 던지는 껍데기({@code ServerVirtuals.PLAYER_SHELLS}): 접속한 플레이어의 틱은 이 단위로 나뉘지 않는다. */
    private static final Set<String> DELIBERATE_SHELLS = Set.of("net/minecraft/world/entity/player/Player#aiStep()V",
            "net/minecraft/world/entity/player/Player#jumpFromGround()V");

    /** 서버가 이 종류의 객체를 만들지 않는 것: 전용 서버 몸통과 Paper 설정 읽기(Furnace 는 자기 서버와 설정 읽기를 쓴다). */
    private static final Set<String> SERVER_OWNED = Set.of("net/minecraft/server/dedicated/DedicatedServer", "io/papermc/paper/configuration/PaperConfigurations");

    /** 위쪽 어딘가에 추상 선언이 있고 몸통은 없다. */
    private static boolean inheritsAbstract(Map<String, Type> hand, Type from, String key) {
        boolean[] declared = {false};
        return !hasBody(hand, from, key, declared) && declared[0];
    }

    /** n 자신과 손 하위 가운데 객체가 되는 것이 하나 이상 있고, 모두 몸통을 갖는다. */
    private static boolean everyObjectImplements(Map<String, Type> hand, Map<String, List<String>> subtypes, String n, String key) {
        ArrayDeque<String> todo = new ArrayDeque<>(List.of(n));
        Set<String> seen = new HashSet<>();
        boolean any = false;
        while (!todo.isEmpty()) {
            String name = todo.poll();
            Type t = hand.get(name);
            if (t == null || !seen.add(name)) continue;
            todo.addAll(subtypes.getOrDefault(name, List.of()));
            if (!t.concrete()) continue;
            if (!hasBody(hand, t, key, new boolean[1])) return false;
            any = true;
        }
        return any;
    }

    /** 클래스 사슬을 먼저, 없으면 인터페이스 default 를 본다. declared 에는 추상 선언을 봤는지를 남긴다. */
    private static boolean hasBody(Map<String, Type> hand, Type from, String key, boolean[] declared) {
        ArrayDeque<String> interfaces = new ArrayDeque<>();
        for (Type t = from; t != null; t = hand.get(t.superName())) {
            Integer a = t.methods().get(key);
            if (a != null && (a & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) == 0) {
                if ((a & Opcodes.ACC_ABSTRACT) == 0) return true;
                declared[0] = true;
                return false;
            }
            interfaces.addAll(t.interfaces());
        }
        Set<String> seen = new HashSet<>();
        boolean body = false;
        while (!interfaces.isEmpty()) {
            String name = interfaces.poll();
            Type t = hand.get(name);
            if (t == null || !seen.add(name)) continue;
            Integer a = t.methods().get(key);
            if (a != null && (a & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) == 0) {
                if ((a & Opcodes.ACC_ABSTRACT) == 0) body = true;
                else declared[0] = true;
            }
            interfaces.addAll(t.interfaces());
        }
        return body;
    }

    private static Map<String, Type> read(Path jar) throws IOException {
        Map<String, Type> out = new HashMap<>();
        try (JarFile file = new JarFile(jar.toFile())) {
            for (var entry : file.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                ClassReader reader = new ClassReader(file.getInputStream(entry).readAllBytes());
                Map<String, Integer> methods = new HashMap<>();
                Set<String> throwing = new HashSet<>();
                Map<String, String> bridges = new HashMap<>();
                int[] access = {0};
                String[] superName = {null};
                List<String> interfaces = new ArrayList<>();
                reader.accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(int version, int a, String name, String signature, String sup, String[] itfs) {
                        access[0] = a;
                        superName[0] = sup;
                        interfaces.addAll(List.of(itfs));
                    }

                    @Override
                    public MethodVisitor visitMethod(int a, String name, String descriptor, String signature, String[] exceptions) {
                        String key = name + descriptor;
                        methods.put(key, a);
                        // 순수한 던지는 몸통만 본다(ldc, unsupported, athrow). 플러그인이 만든 창의 보기 가드처럼 다른 명령 뒤에서 던지는 것은 제 몸통이 있다
                        return new MethodVisitor(Opcodes.ASM9) {
                            private int seen;

                            @Override
                            public void visitLdcInsn(Object value) {
                                seen = seen == 0 ? 1 : -1;
                            }

                            @Override
                            public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean isInterface) {
                                if (seen == 1 && owner.endsWith("/NmsShell") && method.equals("unsupported")) throwing.add(key);
                                seen = -1;
                                if (owner.equals(reader.getClassName()) && method.equals(name) && !desc.equals(descriptor)
                                        && desc.startsWith(descriptor.substring(0, descriptor.indexOf(')') + 1))) bridges.put(key, method + desc);
                            }

                            @Override
                            public void visitVarInsn(int opcode, int var) {
                                seen = -1;
                            }

                            @Override
                            public void visitFieldInsn(int opcode, String owner, String field, String desc) {
                                seen = -1;
                            }

                            @Override
                            public void visitTypeInsn(int opcode, String type) {
                                seen = -1;
                            }

                            @Override
                            public void visitInsn(int opcode) {
                                seen = -1;
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                out.put(reader.getClassName(), new Type(access[0], superName[0], interfaces, methods, throwing, bridges));
            }
        }
        return out;
    }
}
