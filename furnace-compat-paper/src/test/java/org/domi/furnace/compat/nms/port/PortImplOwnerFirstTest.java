package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import org.domi.furnace.server.port.PortAnyThread;
import org.domi.furnace.server.port.PortGuards;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * 이식 다리 소유 검사 규칙(설계 5장 check=port): 연결 몸통은 호환 쪽 소유 검사를 넣지 않는 대신, 서버 생성 구현(server.port.gen)의 모든 공개
 * 메서드가 처음 부르는 것이 PortGuards 여야 한다 — 바이트코드로 본다(생성기를 고쳐 검사를 빠뜨리면 여기서 멈춘다).
 */
class PortImplOwnerFirstTest {

    static final String GUARDS = PortGuards.class.getName().replace('.', '/');

    static final String PREFIX = "org/domi/furnace/server/port/gen/";

    /** 생성 구현 클래스들(중첩 클래스 빼고). */
    static List<ClassNode> generatedImpls() throws Exception {
        Path root = Path.of(PortGuards.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        String prefix = PREFIX;
        List<byte[]> classes = new ArrayList<>();
        if (Files.isDirectory(root)) {
            try (Stream<Path> s = Files.list(root.resolve(prefix))) {
                for (Path f : s.filter(p -> p.toString().endsWith(".class") && !p.getFileName().toString().contains("$")).toList()) classes.add(Files.readAllBytes(f));
            }
        } else {
            try (JarFile jar = new JarFile(root.toFile())) {
                for (JarEntry e : (Iterable<JarEntry>) jar.stream()::iterator) {
                    String n = e.getName();
                    if (!n.startsWith(prefix) || !n.endsWith(".class") || n.contains("$") || n.indexOf('/', prefix.length()) >= 0) continue;
                    try (InputStream in = jar.getInputStream(e)) {
                        classes.add(in.readAllBytes());
                    }
                }
            }
        }
        List<ClassNode> out = new ArrayList<>();
        for (byte[] bytes : classes) {
            ClassNode cn = new ClassNode();
            new ClassReader(bytes).accept(cn, 0);
            out.add(cn);
        }
        return out;
    }

    /** 공개 다리 메서드의 첫 호출(람다 만들기는 건너뜀). */
    static AbstractInsnNode firstCall(MethodNode m) {
        for (AbstractInsnNode i : m.instructions) {
            // entity 줄은 소유 검사에 넘길 작업을 람다로 먼저 만든다 — 람다 만들기(LambdaMetafactory)는 서버 코드를 돌리지 않으므로 건너뛰고, 그 다음 첫 호출이 PortGuards 여야 한다
            if (i instanceof InvokeDynamicInsnNode d && d.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")) continue;
            if (i instanceof MethodInsnNode || i instanceof InvokeDynamicInsnNode) return i;
        }
        return null;
    }

    static boolean isBridge(MethodNode m) {
        return (m.access & Opcodes.ACC_PUBLIC) != 0 && (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) == 0 && !m.name.equals("<init>");
    }

    @Test
    void everyPublicBridgeMethodCallsPortGuardsFirst() throws Exception {
        List<String> bad = new ArrayList<>();
        int methods = 0;
        for (ClassNode cn : generatedImpls()) {
            for (MethodNode m : cn.methods) {
                if (!isBridge(m)) continue;
                methods++;
                AbstractInsnNode first = firstCall(m);
                if (!(first instanceof MethodInsnNode mi) || mi.getOpcode() != Opcodes.INVOKESTATIC || !mi.owner.equals(GUARDS)) bad.add(cn.name + "#" + m.name + m.desc);
            }
        }
        assertTrue(methods >= 4, "too few generated bridge methods found (" + methods + ")");
        assertEquals(List.of(), bad, "generated bridge methods whose first call is not PortGuards");
    }

    /**
     * check=any 줄(첫 호출 PortGuards.any)이 부르는 서버 인스턴스 메서드는 모두 {@link PortAnyThread} 표지가 있어야 한다(PR #694 검토 필수 1 — 서버 클래스만
     * 보면 같은 클래스의 시드 바꾸기·청크 상태 읽기도 any 로 통과한다). 같은 생성 클래스의 비공개 run$ 도움 메서드는 따라 들어간다. 손 다리(server.port)의
     * 정적 메서드는 거기서 스스로 지킨다(PortKinds.serverWorld 는 월드 손잡이만 꺼낸다).
     */
    @Test
    void anyLinesCallOnlyServerMethodsMarkedAnyThread() throws Exception {
        List<String> bad = new ArrayList<>();
        int anyLines = 0;
        for (ClassNode cn : generatedImpls()) {
            for (MethodNode m : cn.methods) {
                if (!isBridge(m) || !(firstCall(m) instanceof MethodInsnNode f) || !f.owner.equals(GUARDS) || !f.name.equals("any")) continue;
                anyLines++;
                List<MethodInsnNode> calls = new ArrayList<>();
                collectCalls(cn, m, calls, new java.util.HashSet<>());
                for (MethodInsnNode c : calls) {
                    if (c.getOpcode() == Opcodes.INVOKESTATIC || !c.owner.startsWith("org/domi/furnace/server/")) continue;
                    // 자리 인자(데이터)로 만드는 불변 레코드 Pos 의 생성자는 공유 상태가 없다
                    if (c.name.equals("<init>") && c.owner.equals("org/domi/furnace/server/block/Pos")) continue;
                    if (!markedAnyThread(c)) bad.add(cn.name + "#" + m.name + " calls " + c.owner + "#" + c.name + c.desc);
                }
            }
        }
        assertTrue(anyLines >= 1, "no check=any bridge method found");
        assertEquals(List.of(), bad, "check=any lines calling server methods without @PortAnyThread");
    }

    private static void collectCalls(ClassNode cn, MethodNode m, List<MethodInsnNode> out, java.util.Set<String> seen) {
        if (!seen.add(m.name + m.desc)) return;
        for (AbstractInsnNode i : m.instructions) {
            if (!(i instanceof MethodInsnNode mi)) continue;
            if (mi.owner.equals(cn.name)) {
                for (MethodNode h : cn.methods) if (h.name.equals(mi.name) && h.desc.equals(mi.desc)) collectCalls(cn, h, out, seen);
            } else {
                out.add(mi);
            }
        }
    }

    private static boolean markedAnyThread(MethodInsnNode c) throws ClassNotFoundException {
        Class<?> k = Class.forName(c.owner.replace('/', '.'), false, PortImplOwnerFirstTest.class.getClassLoader());
        for (Class<?> t = k; t != null; t = t.getSuperclass()) {
            for (java.lang.reflect.Method dm : t.getDeclaredMethods()) {
                if (dm.getName().equals(c.name) && org.objectweb.asm.Type.getMethodDescriptor(dm).equals(c.desc)) return dm.isAnnotationPresent(PortAnyThread.class);
            }
        }
        for (java.lang.reflect.Method dm : k.getMethods()) {   // 인터페이스 기본 메서드
            if (dm.getName().equals(c.name) && org.objectweb.asm.Type.getMethodDescriptor(dm).equals(c.desc)) return dm.isAnnotationPresent(PortAnyThread.class);
        }
        return false;
    }
}
