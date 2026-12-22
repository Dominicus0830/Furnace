package org.domi.furnace.compat.shimgen;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * 플러그인이 Paper 몸통으로 만드는 바닐라 몹 목표(2026-12-22, docs/compat/plugin-built-goals-2026-12-22.md).
 *
 * <p>손으로 쓴 바닐라 목표 생성자({@code new MeleeAttackGoal(mob, 1, true)})는 서버 목표를 만들고 그 보기가 된다. 그런데 <b>하위 클래스</b>가 같은 생성자를 상위
 * 생성자로 부르면 재정의가 서버에 닿지 않는다. 그래서 손 생성자마다 끝에 {@link #TWIN_ARG} 인자가 하나 더 있는 <b>쌍둥이</b>를 두고 거기에 Paper 생성자 몸통을
 * 넣는다. 하위 클래스의 상위 생성자 부름은 쌍둥이로 바꾼다 — 복사하는 Paper 몸통은 여기서({@link #toTwins}), 플러그인 클래스는 연결기(NmsLinker)가.
 */
final class OwnGoals {
    static final String ROOT = "net/minecraft/world/entity/ai/goal/Goal";
    static final String WRAPPED = "net/minecraft/world/entity/ai/goal/WrappedGoal";
    /** 쌍둥이 생성자의 마지막 인자 형(늘 null 을 넘긴다). */
    static final String TWIN_ARG = "org/domi/furnace/compat/nms/NmsOwnGoal";
    static final String CAN_USE = "canUse()Z";
    /** {@link ServerViewMenus#guard} 의 상위 이름 자리에 쓰는 표지: 서버 보기면 {@code NmsGoals.canUse(this)}. */
    static final String VIEW_CAN_USE = "@canUse";

    private OwnGoals() {}

    /** 생성자 서술자 → 쌍둥이 서술자. */
    static String twin(String desc) { return desc.substring(0, desc.length() - 2) + "L" + TWIN_ARG + ";)V"; }

    static boolean isTwin(String desc) { return desc.endsWith("L" + TWIN_ARG + ";)V"); }

    /** {@code return NmsGoals.canUse(this)} — 스택 1. */
    static void serverCanUse(MethodVisitor mv) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/domi/furnace/compat/nms/NmsGoals", "canUse", "(L" + ROOT + ";)Z", false);
        mv.visitInsn(Opcodes.IRETURN);
    }

    /** 생성자 (소유 클래스, 서술자)에 쌍둥이가 있는가. */
    interface Twins {
        boolean has(String owner, String desc);
    }

    /** 생성자 몸통의 상위·this 생성자 부름({@code new} 짝이 없는 것)이 쌍둥이가 있는 생성자면 쌍둥이로 바꾼다. */
    static void toTwins(MethodNode ctor, Twins twins) {
        int news = 0;
        for (AbstractInsnNode in : ctor.instructions.toArray()) {
            if (in.getOpcode() == Opcodes.NEW) news++;
            else if (in instanceof MethodInsnNode m && m.getOpcode() == Opcodes.INVOKESPECIAL && m.name.equals("<init>")) {
                if (news > 0) {
                    news--;
                    continue;
                }
                if (twins.has(m.owner, m.desc)) {
                    ctor.instructions.insertBefore(m, new InsnNode(Opcodes.ACONST_NULL));
                    m.desc = twin(m.desc);
                    ctor.maxStack++;
                }
                return;
            }
        }
    }

    /** Paper 생성자 몸통에 마지막 인자 하나를 더한 사본: 인자 뒤의 지역 변수를 한 칸씩 밀고, 프레임은 새 인자를 끼운 온전한 꼴(F_FULL)로 다시 쓴다. */
    static MethodNode twinOf(MethodNode ctor) {
        MethodNode t = new MethodNode(Opcodes.ASM9, Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC, "<init>", twin(ctor.desc), null, null);
        ctor.accept(t);
        t.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC;
        int slots = Type.getArgumentsAndReturnSizes(ctor.desc) >> 2;   // this 포함 — 새 인자의 자리
        List<Object> locals = startLocals(ctor.desc);
        for (AbstractInsnNode in : t.instructions) {
            if (in instanceof VarInsnNode v && v.var >= slots) v.var++;
            else if (in instanceof IincInsnNode i && i.var >= slots) i.var++;
            else if (in instanceof FrameNode f) {
                switch (f.type) {
                    case Opcodes.F_APPEND -> locals.addAll(f.local);
                    case Opcodes.F_CHOP -> locals.subList(locals.size() - f.local.size(), locals.size()).clear();
                    case Opcodes.F_FULL, Opcodes.F_NEW -> locals = new ArrayList<>(f.local);
                    default -> { }   // F_SAME·F_SAME1: 지역 변수는 그대로
                }
                List<Object> stack = f.type == Opcodes.F_SAME1 || f.type == Opcodes.F_FULL || f.type == Opcodes.F_NEW ? f.stack : List.of();
                f.type = Opcodes.F_FULL;
                f.local = withTwinArg(locals, slots);
                f.stack = stack == null ? List.of() : stack;
            }
        }
        t.maxLocals = ctor.maxLocals + 1;
        t.maxStack = ctor.maxStack;
        return t;
    }

    /** 생성자 첫 프레임의 지역 변수(만들다 만 this 와 인자). */
    private static List<Object> startLocals(String desc) {
        List<Object> out = new ArrayList<>();
        out.add(Opcodes.UNINITIALIZED_THIS);
        for (Type a : Type.getArgumentTypes(desc)) {
            out.add(switch (a.getSort()) {
                case Type.FLOAT -> Opcodes.FLOAT;
                case Type.LONG -> Opcodes.LONG;
                case Type.DOUBLE -> Opcodes.DOUBLE;
                case Type.OBJECT -> a.getInternalName();
                case Type.ARRAY -> a.getDescriptor();
                default -> Opcodes.INTEGER;
            });
        }
        return out;
    }

    /** 새 인자의 자리(칸 번호 slot)에 그 형을 끼운다. 프레임이 그 앞에서 끝나면(뒤 인자가 더 안 쓰인다) 그대로 둔다. */
    private static List<Object> withTwinArg(List<Object> locals, int slot) {
        List<Object> out = new ArrayList<>(locals.size() + 1);
        int at = 0;
        for (Object l : locals) {
            if (at == slot) out.add(TWIN_ARG);
            out.add(l);
            at += l == Opcodes.LONG || l == Opcodes.DOUBLE ? 2 : 1;
        }
        return out;
    }
}
