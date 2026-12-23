package org.domi.furnace.compat.shimgen;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 플러그인이 만든 바닐라 창(2026-12-21, docs/compat/plugin-built-menus-2026-12-21.md). 명세로 만든 창 클래스(ChestMenu·FurnaceMenu …)의 객체는 두 가지다:
 * 서버가 연 창의 보기(ShimCtor 생성자 — Paper 필드가 비어 있다)와 플러그인이 Paper 생성자로 만든 창(Paper 필드가 Paper 와 같은 값). 그래서
 * <ul>
 *   <li>전체 껍데기 합치기({@link ShellMerge})가 이 클래스에 Paper 인스턴스 필드를 더하고,</li>
 *   <li>몸통 복사({@link BodyCopies})는 그 필드를 이 클래스(·하위·안쪽 클래스)의 몸통에서만 쓰게 하고, 필드를 쓰는 인스턴스 메서드 맨 앞에
 *       "서버 창 보기면 껍데기처럼 던지기"를 끼운다 — 보기 객체의 동작은 지금과 같고, 플러그인이 만든 창만 Paper 몸통으로 돈다.</li>
 * </ul>
 * 대상: {@code AbstractContainerMenu} 하위이고, 호환 쪽 클래스에 ShimCtor 생성자만 있는 클래스(손으로 Paper 생성자를 쓴 AnvilMenu·ItemCombinerMenu·
 * InventoryMenu·RecipeBookMenu 는 빠진다 — 그쪽은 손 몸통이 서버 창 짝을 맡는다).
 *
 * <p>몹 목표(2026-12-22, docs/compat/plugin-built-goals-2026-12-22.md)도 같은 틀이다: {@code Goal} 하위 클래스의 객체는 서버 목표의 보기이거나 플러그인이
 * Paper 몸통으로 만든 목표다. 다른 점은 {@link OwnGoals}(쌍둥이 생성자·{@code canUse}).
 */
final class ServerViewMenus {
    static final String MENU_ROOT = "net/minecraft/world/inventory/AbstractContainerMenu";
    /** 손 AbstractContainerMenu 의 판정 메서드: 서버가 연 창의 보기인가. */
    static final String VIEW_TEST = "furnaceServerView";
    private static final String BUKKIT_VIEW_PACKAGE = "org/bukkit/craftbukkit/inventory/";
    /** 서버 창 보기에서 대신 도는 손 메서드 이름의 앞머리, 그리고 {@link #guard} 의 상위 이름 자리에 쓰는 표지. */
    static final String VIEW_HOOK = "furnaceView$";
    private static final String PLAYER = "net/minecraft/world/entity/player/Player";
    private static final String SHIM_CTOR_PREFIX = "<init>(Lorg/domi/furnace/compat/nms/ShimCtor;";

    private final Function<String, byte[]> existing;
    private final Map<String, Boolean> memo = new HashMap<>();
    private final Map<String, String> supers = new HashMap<>();

    /** existing: 호환 쪽(합치기 전) 클래스 바이트 — 없으면 null. */
    ServerViewMenus(Function<String, byte[]> existing) { this.existing = existing; }

    private final Map<String, Boolean> goalMemo = new HashMap<>();

    /** 호환 쪽에 있는 바닐라 목표 클래스인가({@code Goal}·{@code WrappedGoal} 자신은 뺀다 — 그 둘은 손 몸통이 두 가지 객체를 다 맡는다). */
    boolean isGoal(String n) {
        Boolean b = goalMemo.get(n);
        if (b == null) goalMemo.put(n, b = goal(n));
        return b;
    }

    private boolean goal(String n) {
        if (n.equals(OwnGoals.ROOT) || n.equals(OwnGoals.WRAPPED) || !n.startsWith("net/minecraft/")) return false;
        String first = null;
        for (String s = n; s != null; ) {
            byte[] b = existing.apply(s);
            if (b == null) return false;
            ClassReader r = new ClassReader(b);
            if ((r.getAccess() & Opcodes.ACC_INTERFACE) != 0) return false;
            if (first == null) first = r.getSuperName();
            if (s.equals(OwnGoals.ROOT)) {
                supers.put(n, first);
                return true;
            }
            s = r.getSuperName();
        }
        return false;
    }

    boolean is(String n) {
        if (isGoal(n)) return true;
        Boolean b = memo.get(n);
        if (b == null) {
            b = compute(n);
            memo.put(n, b);
        }
        return b;
    }

    private boolean compute(String n) {
        byte[] bytes = existing.apply(n);
        if (bytes == null) return false;
        boolean[] ctor = {false, false};   // ShimCtor 있음, 다른 생성자 있음
        String[] sup = {null};
        boolean[] itf = {false};
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                sup[0] = superName;
                itf[0] = (access & Opcodes.ACC_INTERFACE) != 0;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                if (name.equals("<init>")) ctor[(name + descriptor).startsWith(SHIM_CTOR_PREFIX) ? 0 : 1] = true;
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (itf[0] || !ctor[0] || ctor[1]) return false;
        supers.put(n, sup[0]);
        for (String s = sup[0]; s != null; ) {
            if (s.equals(MENU_ROOT)) return true;
            byte[] sb = existing.apply(s);
            if (sb == null) return false;
            s = new ClassReader(sb).getSuperName();
        }
        return false;
    }

    /**
     * 호환 쪽 상위 클래스(합치기 전 바이트)가 몸통 있는 인스턴스 메서드 key(이름+서술자)를 선언하면 그 클래스 — Paper 가 이 창 클래스에서 다시 선언한 메서드
     * (ChestMenu.stillValid 등)를 합치기가 "상위로 넘기기" 몸통으로 더하고, 몸통 복사가 Paper 몸통 앞 가드를 "서버 창 보기면 상위로"로 쓴다.
     */
    String handSuper(String n, String key) {
        if (!is(n)) return null;
        for (String s = supers.get(n); s != null; ) {
            byte[] b = existing.apply(s);
            if (b == null) return null;
            String[] sup = {null};
            boolean[] found = {false};
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) { sup[0] = superName; }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if ((name + descriptor).equals(key) && (access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) == 0) found[0] = true;
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (found[0]) return s;
            s = sup[0];
        }
        return null;
    }

    /** 손 조각이 서버 창 보기 몫으로 {@code furnaceView$이름} 을 같은 서술자로 선언한 창 클래스면 참. */
    boolean hasViewHook(String n, String name, String desc) {
        for (String s = n; s != null && is(s); s = supers.get(s)) {
            byte[] b = existing.apply(s);
            if (b == null) return false;
            boolean[] found = {false};
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String m, String d, String signature, String[] exceptions) {
                    if (m.equals(VIEW_HOOK + name) && d.equals(desc)) found[0] = true;
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (found[0]) return true;
        }
        return false;
    }

    /** {@code super.name(args)} 를 그대로 돌려주는 곧은 코드(지역 변수·프레임 없음). superName 은 n 의 바로 위. */
    static void superCall(MethodVisitor mv, String superName, String name, String desc) {
        org.objectweb.asm.Type mt = org.objectweb.asm.Type.getMethodType(desc);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        int slot = 1;
        for (org.objectweb.asm.Type a : mt.getArgumentTypes()) {
            mv.visitVarInsn(a.getOpcode(Opcodes.ILOAD), slot);
            slot += a.getSize();
        }
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, superName, name, desc, false);
        mv.visitInsn(mt.getReturnType().getOpcode(Opcodes.IRETURN));
    }

    /** superCall 이 쓰는 스택 크기. */
    static int superCallStack(String desc) {
        int args = org.objectweb.asm.Type.getArgumentsAndReturnSizes(desc) >> 2;   // this 포함
        int ret = org.objectweb.asm.Type.getArgumentsAndReturnSizes(desc) & 3;
        return Math.max(args, ret);
    }

    /** sub 가 cls 이거나 그 하위(둘 다 대상 클래스 사슬 안). */
    boolean within(String sub, String cls) {
        for (String s = sub; s != null && is(s); s = supers.get(s)) if (s.equals(cls)) return true;
        return false;
    }

    /** 메서드 맨 앞 가드: {@code if (this.furnaceServerView()) throw NmsShell.unsupported("C#m")}(superName 이 있으면 {@code return super.m(…)}). 뒤에 같은 지역 변수의 프레임(F_SAME)을 둔다. */
    static void guard(MethodVisitor mv, String owner, String name, String desc, boolean frame, String superName) {
        Label go = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, VIEW_TEST, "()Z", false);
        mv.visitJumpInsn(Opcodes.IFEQ, go);
        if (OwnGoals.VIEW_CAN_USE.equals(superName)) OwnGoals.serverCanUse(mv);   // 목표의 canUse: Goal 에서 추상이라 상위 대신 서버 목표에 바로 묻는다
        else if (VIEW_HOOK.equals(superName)) {
            org.objectweb.asm.Type mt = org.objectweb.asm.Type.getMethodType(desc);
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            int slot = 1;
            for (org.objectweb.asm.Type a : mt.getArgumentTypes()) {
                mv.visitVarInsn(a.getOpcode(Opcodes.ILOAD), slot);
                slot += a.getSize();
            }
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, VIEW_HOOK + name, desc, false);
            mv.visitInsn(mt.getReturnType().getOpcode(Opcodes.IRETURN));
        }
        else if (superName == null && name.equals("getBukkitView") && desc.startsWith("()L" + BUKKIT_VIEW_PACKAGE)) {   // 서버 창의 Bukkit 보기는 손 상위가 안다(종류별 보기는 형 변환)
            String result = desc.substring(3, desc.length() - 1);
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitLdcInsn(org.objectweb.asm.Type.getObjectType(result));
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "furnaceServerBukkitView", "(Ljava/lang/Class;)Ljava/lang/Object;", false);
            mv.visitTypeInsn(Opcodes.CHECKCAST, result);
            mv.visitInsn(Opcodes.ARETURN);
        }
        else if (superName != null) superCall(mv, superName, name, desc);   // 손 상위가 서버 창 보기를 맡는 메서드(stillValid·quickMoveStack 등)
        else if (name.equals("removed") && desc.equals("(L" + PLAYER + ";)V")) superCall(mv, MENU_ROOT, name, desc);   // 창 뿌리의 removed 연결 줄이 서버 창을 닫는다(컨테이너 stopOpen 도 서버가)
        else {
            mv.visitLdcInsn(owner.replace('/', '.') + "#" + name + desc);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, FullShells.SHELL_HELPER, "unsupported", "(Ljava/lang/String;)Ljava/lang/RuntimeException;", false);
            mv.visitInsn(Opcodes.ATHROW);
        }
        mv.visitLabel(go);
        if (frame) mv.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
    }
}
