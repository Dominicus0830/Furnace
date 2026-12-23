package org.domi.furnace.compat.shimgen;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Paper 내부 인터페이스 되돌리기(2026-12-23). 껍데기는 {@link FullShells#DROPPED_SUPER_PREFIX} 인터페이스를 상속 목록에서 빼는데, 옮겨 온 Paper 몸통은
 * 그 인터페이스로 바꿔 부르는 곳이 있다. 그대로 두면 몸통은 살아 있는 것으로 세어지고 부르면 {@code IncompatibleClassChangeError}·{@code ClassCastException} 이 난다.
 * 그래서 산출물의 코드가 실제로 부르거나 형을 바꾸는 인터페이스만, Paper 가 그 클래스에 직접 적은 자리에 되돌린다. 메서드는 이미 합치기가 모두 넣어 두었다.
 */
final class InternalInterfaces {
    private InternalInterfaces() {}

    /**
     * classes: 산출물(고쳐 쓴다). other: 산출물에 없는 클래스의 바이트(없으면 null). paper: 그 클래스가 Paper 에서 직접 구현하는 인터페이스(모르는 클래스는 null).
     * 돌려주는 값: 클래스 → 되돌린 인터페이스.
     */
    static Map<String, List<String>> apply(Map<String, byte[]> classes, Function<String, byte[]> other, Function<String, List<String>> paper) {
        Set<String> used = new TreeSet<>();
        for (byte[] b : classes.values()) collectUses(b, used);
        used.removeIf(i -> !classes.containsKey(i) && other.apply(i) == null);
        Map<String, List<String>> restored = new TreeMap<>();
        for (String n : new ArrayList<>(classes.keySet())) {
            List<String> declared = paper.apply(n);
            if (declared == null) continue;
            List<String> add = new ArrayList<>();
            for (String i : declared) if (used.contains(i) && !inherits(n, i, classes, other, new HashSet<>())) add.add(i);
            if (add.isEmpty()) continue;
            classes.put(n, withInterfaces(classes.get(n), add));
            restored.put(n, add);
        }
        return restored;
    }

    private static void collectUses(byte[] b, Set<String> used) {
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean isInterface) {
                        if (opcode == Opcodes.INVOKEINTERFACE && owner.startsWith(FullShells.DROPPED_SUPER_PREFIX)) used.add(owner);
                    }

                    @Override
                    public void visitTypeInsn(int opcode, String type) {
                        if (opcode == Opcodes.CHECKCAST && type.startsWith(FullShells.DROPPED_SUPER_PREFIX)) used.add(type);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }

    private static boolean inherits(String n, String wanted, Map<String, byte[]> classes, Function<String, byte[]> other, Set<String> seen) {
        if (n == null || !seen.add(n)) return false;
        if (n.equals(wanted)) return true;
        byte[] b = classes.get(n);
        if (b == null) b = other.apply(n);
        if (b == null) return false;
        ClassReader r = new ClassReader(b);
        for (String i : r.getInterfaces()) if (inherits(i, wanted, classes, other, seen)) return true;
        return inherits(r.getSuperName(), wanted, classes, other, seen);
    }

    private static byte[] withInterfaces(byte[] b, List<String> add) {
        ClassReader cr = new ClassReader(b);
        ClassWriter cw = new ClassWriter(cr, 0);
        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                List<String> all = new ArrayList<>(interfaces == null ? List.of() : List.of(interfaces));
                all.addAll(add);
                // 제네릭 서명이 있으면 같은 인터페이스를 거기에도 적어야 리플렉션이 둘을 같게 본다
                String sig = signature;
                if (sig != null) for (String i : add) sig += "L" + i + ";";
                super.visit(version, access, name, sig, superName, all.toArray(String[]::new));
            }
        }, 0);
        return cw.toByteArray();
    }
}
