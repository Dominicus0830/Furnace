package org.domi.furnace.compat.shimgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * 묶인 보기 메서드(2026-12-16, 명세 {@code -> @bound}): 전체 껍데기의 몸통(Paper 몸통 복사든 던지는 껍데기든) 앞에 머리를 붙인다.
 * <pre>
 *   if (NmsBoundCalls.bound(this)) return (R) NmsBoundCalls.call(this, "단순클래스#이름", new Object[]{인자…});
 *   ...원래 몸통...
 * </pre>
 * 서버 객체의 보기(몹 두뇌가 돌려준 행동 등)는 서버 객체가 그 메서드를 돌리고, 플러그인이 {@code new} 로 만든 것은 Paper 몸통 그대로다.
 * 바닐라에서 final 이라 하위 클래스 보기가 덮을 수 없는 메서드(Behavior.tryStart 등)를 위한 것. 설계 docs/compat/bound-mob-ai-views-2026-12-16.md 3장.
 */
final class BoundCalls {

    static final String CALLS = "org/domi/furnace/compat/nms/NmsBoundCalls";

    private BoundCalls() {}

    /** 블록 엔티티나 월드에 딸려 묶이는 객체의 클래스. 손잡이를 전역 표가 아니라 객체의 칸에 둔다({@code NmsBoundCalls#bind}) — 전역 표에 두면 손잡이가 블록 엔티티를 붙들어 영영 안 지워지고, 보기가 사라져도 다음에 표를 만질 때까지 손잡이(와 내린 월드)가 남는다. */
    private static final List<String> SLOT_CLASSES = List.of(
            "net/minecraft/world/level/block/entity/BeehiveBlockEntity$BeeData",
            "net/minecraft/world/level/block/entity/ContainerOpenersCounter",
            "net/minecraft/world/level/block/entity/ChestLidController",
            "net/minecraft/world/level/gameevent/vibrations/VibrationSystem$Data",
            "net/minecraft/world/level/gameevent/vibrations/VibrationSelector",
            "net/minecraft/world/level/biome/MultiNoiseBiomeSource",
            "net/minecraft/world/level/block/SculkSpreader",
            "net/minecraft/world/level/dimension/end/EndDragonFight",
            "net/minecraft/world/level/chunk/storage/RegionFileStorage",
            "net/minecraft/world/level/chunk/storage/RegionFile");

    /** 위 클래스에 손잡이 칸(합성 필드 {@code furnace$bound})을 더한다. 없는 클래스는 생성 실패. */
    static void slots(Map<String, byte[]> classes) {
        for (String n : SLOT_CLASSES) {
            byte[] b = classes.get(n);
            if (b == null) throw new IllegalStateException("bound slot class not in the shell jar: " + n);
            ClassReader cr = new ClassReader(b);
            ClassWriter cw = new ClassWriter(cr, 0);
            boolean[] has = {false};   // 손으로 쓴 클래스는 칸을 스스로 갖고 있기도 하다
            cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                    if (name.equals("furnace$bound")) has[0] = true;
                    return super.visitField(access, name, desc, sig, value);
                }

                @Override
                public void visitEnd() {
                    if (!has[0]) super.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_TRANSIENT, "furnace$bound", "Ljava/lang/Object;", null, null).visitEnd();
                    super.visitEnd();
                }
            }, 0);
            classes.put(n, cw.toByteArray());
        }
    }

    /** lines: "클래스\t이름\t서술자". 없는 클래스·메서드, 정적·추상 메서드는 생성 실패. 돌려줌: 요약 한 줄. */
    static String apply(Map<String, byte[]> classes, List<String> lines) {
        Map<String, Set<String>> want = new HashMap<>();
        for (String l : lines) {
            String[] f = l.split("\t");
            if (f.length != 3) throw new IllegalStateException("bad bound-calls line: " + l);
            want.computeIfAbsent(f[0], k -> new HashSet<>()).add(f[1] + f[2]);
        }
        List<String> problems = new ArrayList<>();
        int done = 0;
        for (Map.Entry<String, Set<String>> e : want.entrySet()) {
            byte[] b = classes.get(e.getKey());
            if (b == null) { problems.add(e.getKey() + ": not in the shell jar"); continue; }
            Set<String> left = new HashSet<>(e.getValue());
            String simple = e.getKey().substring(e.getKey().lastIndexOf('/') + 1);
            ClassReader cr = new ClassReader(b);
            ClassWriter cw = new ClassWriter(cr, 0);
            cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    MethodVisitor mv = super.visitMethod(access, name, desc, sig, ex);
                    if (!left.remove(name + desc)) return mv;
                    if ((access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) {
                        problems.add(e.getKey() + "#" + name + desc + ": static, abstract or native");
                        return mv;
                    }
                    return new Head(mv, simple + "#" + name, desc);
                }
            }, 0);
            for (String m : left) problems.add(e.getKey() + "#" + m + ": no such method in the shell");
            classes.put(e.getKey(), cw.toByteArray());
            done += e.getValue().size() - left.size();
        }
        if (!problems.isEmpty()) throw new IllegalStateException("bound calls (-> @bound) failed:\n" + String.join("\n", problems));
        return "bound call heads: " + done + " methods in " + want.size() + " classes";
    }

    /** 몸통 앞에 머리를 넣는다. 머리 뒤 첫 명령 앞에 F_SAME 틀(원래 몸통이 그 자리에 틀을 이미 두면 그것을 쓴다). */
    private static final class Head extends MethodVisitor {
        private final String key;
        private final String desc;
        private boolean pendingFrame;

        Head(MethodVisitor mv, String key, String desc) {
            super(Opcodes.ASM9, mv);
            this.key = key;
            this.desc = desc;
        }

        @Override
        public void visitCode() {
            super.visitCode();
            Label own = new Label();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, CALLS, "bound", "(Ljava/lang/Object;)Z", false);
            mv.visitJumpInsn(Opcodes.IFEQ, own);
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitLdcInsn(key);
            Type[] args = Type.getArgumentTypes(desc);
            push(mv, args.length);
            mv.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
            int slot = 1;
            for (int i = 0; i < args.length; i++) {
                mv.visitInsn(Opcodes.DUP);
                push(mv, i);
                mv.visitVarInsn(args[i].getOpcode(Opcodes.ILOAD), slot);
                box(mv, args[i]);
                mv.visitInsn(Opcodes.AASTORE);
                slot += args[i].getSize();
            }
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, CALLS, "call", "(Ljava/lang/Object;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/Object;", false);
            Type r = Type.getReturnType(desc);
            if (r.getSort() == Type.VOID) {
                mv.visitInsn(Opcodes.POP);
            } else {
                unbox(mv, r);
            }
            mv.visitInsn(r.getOpcode(Opcodes.IRETURN));
            mv.visitLabel(own);
            pendingFrame = true;
        }

        private void flush() {
            if (!pendingFrame) return;
            pendingFrame = false;
            mv.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
        }

        @Override
        public void visitFrame(int type, int numLocal, Object[] local, int numStack, Object[] stack) {
            pendingFrame = false;
            super.visitFrame(type, numLocal, local, numStack, stack);
        }

        @Override public void visitInsn(int opcode) { flush(); super.visitInsn(opcode); }
        @Override public void visitIntInsn(int opcode, int operand) { flush(); super.visitIntInsn(opcode, operand); }
        @Override public void visitVarInsn(int opcode, int var) { flush(); super.visitVarInsn(opcode, var); }
        @Override public void visitTypeInsn(int opcode, String type) { flush(); super.visitTypeInsn(opcode, type); }
        @Override public void visitFieldInsn(int opcode, String owner, String name, String d) { flush(); super.visitFieldInsn(opcode, owner, name, d); }
        @Override public void visitMethodInsn(int opcode, String owner, String name, String d, boolean itf) { flush(); super.visitMethodInsn(opcode, owner, name, d, itf); }
        @Override public void visitInvokeDynamicInsn(String name, String d, Handle bsm, Object... bsmArgs) { flush(); super.visitInvokeDynamicInsn(name, d, bsm, bsmArgs); }
        @Override public void visitJumpInsn(int opcode, Label label) { flush(); super.visitJumpInsn(opcode, label); }
        @Override public void visitLdcInsn(Object value) { flush(); super.visitLdcInsn(value); }
        @Override public void visitIincInsn(int var, int increment) { flush(); super.visitIincInsn(var, increment); }
        @Override public void visitTableSwitchInsn(int min, int max, Label dflt, Label... labels) { flush(); super.visitTableSwitchInsn(min, max, dflt, labels); }
        @Override public void visitLookupSwitchInsn(Label dflt, int[] keys, Label[] labels) { flush(); super.visitLookupSwitchInsn(dflt, keys, labels); }
        @Override public void visitMultiANewArrayInsn(String d, int dims) { flush(); super.visitMultiANewArrayInsn(d, dims); }

        @Override
        public void visitMaxs(int maxStack, int maxLocals) {
            // 머리: this·key·배열·배열·번호·값(긴 값 2칸) = 7
            super.visitMaxs(Math.max(maxStack, 7), maxLocals);
        }

        private static void push(MethodVisitor mv, int i) {
            if (i <= 5) mv.visitInsn(Opcodes.ICONST_0 + i);
            else mv.visitIntInsn(Opcodes.BIPUSH, i);
        }

        private static void box(MethodVisitor mv, Type t) {
            String w = wrapper(t);
            if (w == null) return;
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, w, "valueOf", "(" + t.getDescriptor() + ")L" + w + ";", false);
        }

        private static void unbox(MethodVisitor mv, Type t) {
            String w = wrapper(t);
            if (w == null) {
                if (!t.getInternalName().equals("java/lang/Object")) mv.visitTypeInsn(Opcodes.CHECKCAST, t.getInternalName());
                return;
            }
            mv.visitTypeInsn(Opcodes.CHECKCAST, w);
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, w, t.getClassName() + "Value", "()" + t.getDescriptor(), false);
        }

        private static String wrapper(Type t) {
            return switch (t.getSort()) {
                case Type.BOOLEAN -> "java/lang/Boolean";
                case Type.BYTE -> "java/lang/Byte";
                case Type.CHAR -> "java/lang/Character";
                case Type.SHORT -> "java/lang/Short";
                case Type.INT -> "java/lang/Integer";
                case Type.LONG -> "java/lang/Long";
                case Type.FLOAT -> "java/lang/Float";
                case Type.DOUBLE -> "java/lang/Double";
                default -> null;
            };
        }
    }
}
