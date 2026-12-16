// 생성자 필드 채우기(2026-12-16, Fable 연구 제안 나): 손 shim 에 없는 Paper 인스턴스 필드 가운데 "Paper 생성자에서만 쓰이고 값 형식이 불변"인 것을
// 손 shim 에 더하고, 손 생성자가 Paper 생성자의 그 필드 조각을 그대로 돌려 같은 값을 넣게 한다. 몸통 복사(BodyCopies)가 이 필드를 읽는 Paper 몸통을 옮길 수 있게 된다.
// 이 파일은 증명 부분(조각 자르기·불변 형식·열거형 상수 인자)만 한다. 계획·고정점·쓰기는 BodyCopies.
//
// 증명(셋 다 만족할 때만 — 추측해 채우지 않는다)
//  1. 생성자에서만: Paper 전체에서 그 필드를 쓰는 곳(PUTFIELD·필드 쓰기 핸들)이 선언 클래스의 생성자뿐이다 → 만든 뒤에는 값이 바뀌지 않는다.
//  2. 불변 형식: 원시형·허용 목록 형식(IMMUTABLE_LEAVES)·java.util.function 함수형·열거형·성분이 전부 불변인 레코드·필드가 전부 final·불변인 final 클래스,
//     그리고 형식 인자가 전부 불변인 Optional·Guava Immutable* 모음 → 같은 값을 손 상태가 다른 꼴로 들고 바꿀 일이 없다.
//  3. 같은 입력: 손 생성자마다 그 값을 Paper 와 같은 입력에서 계산할 수 있다.
//     A) 손 생성자 서술자가 Paper 생성자와 같다 → 그 Paper 생성자의 조각(인자·상수만 쓰는 곧은 코드)을 같은 인자로 돌린다.
//     E) 손 열거형 상수가 Paper 와 이름·순서가 같다 → 서수로 Paper 정적 초기화가 그 상수에 넘긴 인자를 골라 Paper 생성자 조각을 돌린다.
//     C) Paper 의 모든 생성자가 같은 상수 조각(인자·this 없음, 상수·final 정적 필드·순수 공장만)으로 넣는다 → 클래스 상수라 어느 손 생성자에도 같은 값.
//  조각은 생성자에서 한 번만, 분기·try 밖에서, 인자 칸을 바꾸기 전에 실행되고, this 는 받는 쪽과 람다 붙잡기로만 쓴다(다른 필드를 읽지 않음).
package org.domi.furnace.compat.shimgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.signature.SignatureReader;
import org.objectweb.asm.signature.SignatureVisitor;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

final class CtorFills {
    private CtorFills() {}

    /** 불변으로 보는 형식(허용 목록). 함수형 인터페이스(java/util/function/)·열거형·레코드·final 값 클래스는 따로 증명한다. */
    static final Set<String> IMMUTABLE_LEAVES = Set.of(
            "java/lang/String", "java/lang/Integer", "java/lang/Long", "java/lang/Short", "java/lang/Byte", "java/lang/Character", "java/lang/Boolean",
            "java/lang/Float", "java/lang/Double", "java/lang/Class", "java/util/UUID", "java/util/Locale", "java/time/Instant", "java/time/Duration",
            "java/util/OptionalInt", "java/util/OptionalLong", "java/util/OptionalDouble",
            // DFU 코덱·수명: 만든 뒤 바뀌지 않는 값 객체(조합 함수만 새 객체를 낸다)
            "com/mojang/serialization/Codec", "com/mojang/serialization/MapCodec", "com/mojang/serialization/Lifecycle",
            // 이름 값(최종 필드 문자열·키)
            "net/minecraft/resources/ResourceLocation", "net/minecraft/resources/ResourceKey", "net/minecraft/tags/TagKey");

    /** 형식 인자까지 불변이어야 하는 감싸개 모음(서명에서 형식 인자를 읽는다). */
    private static boolean container(String c) {
        return c.equals("java/util/Optional") || (c.startsWith("com/google/common/collect/Immutable") && c.indexOf('$') < 0);
    }

    /** C) 클래스 상수 조각에서 부를 수 있는 순수 공장(같은 인자면 같은 값, 전역 상태 없음). */
    static final Set<String> PURE_FACTORIES = Set.of(
            "java/util/Optional#empty", "java/util/Optional#of", "java/util/OptionalInt#empty", "java/util/OptionalLong#empty", "java/util/OptionalDouble#empty",
            "java/util/List#of", "java/util/Set#of", "java/util/Map#of",
            "com/google/common/collect/ImmutableList#of", "com/google/common/collect/ImmutableSet#of", "com/google/common/collect/ImmutableMap#of",
            "java/lang/Integer#valueOf", "java/lang/Long#valueOf", "java/lang/Short#valueOf", "java/lang/Byte#valueOf", "java/lang/Character#valueOf",
            "java/lang/Boolean#valueOf", "java/lang/Float#valueOf", "java/lang/Double#valueOf");

    // ───────────────────────── 불변 형식 ─────────────────────────

    /** 형식이 불변인지 증명한다. 아니면 이유. paper: Paper 서버 jar 의 클래스(없으면 null). */
    static final class Immutability {
        private final Function<String, ClassNode> paper;
        private final Map<String, String> memo = new HashMap<>();
        private final Set<String> inProgress = new HashSet<>();

        Immutability(Function<String, ClassNode> paper) { this.paper = paper; }

        String why(String desc, String signature) {
            Type t = Type.getType(desc);
            if (t.getSort() == Type.ARRAY) return "array (contents can change)";
            if (t.getSort() != Type.OBJECT) return null;
            String c = t.getInternalName();
            if (container(c)) {
                if (signature == null) return "raw container " + c + " (element type unknown)";
                List<String[]> args = typeArgs(signature);
                if (args == null || args.isEmpty()) return "container " + c + " with type variables or wildcards";
                for (String[] a : args) {
                    String w = why(a[0], a[1]);
                    if (w != null) return "element of " + c + ": " + w;
                }
                return null;
            }
            return why(c);
        }

        /** 클래스 이름 하나(형식 인자 없음). */
        String why(String c) {
            if (IMMUTABLE_LEAVES.contains(c) || c.startsWith("java/util/function/")) return null;
            if (memo.containsKey(c)) return memo.get(c);
            if (!inProgress.add(c)) return null;   // 고리: 다른 갈래가 정한다(모두 불변이면 불변)
            String r = compute(c);
            inProgress.remove(c);
            memo.put(c, r);
            return r;
        }

        private String compute(String c) {
            ClassNode cn = paper.apply(c);
            if (cn == null) return "type outside the allow list: " + c;
            if ((cn.access & Opcodes.ACC_ENUM) != 0) return null;
            boolean record = "java/lang/Record".equals(cn.superName);
            if (!record && ((cn.access & Opcodes.ACC_FINAL) == 0 || (cn.access & (Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT)) != 0)) {
                return "non-final class (a subclass may hold changing state): " + c;
            }
            for (String s = c; s != null && !s.equals("java/lang/Object") && !s.equals("java/lang/Record"); ) {
                ClassNode sn = paper.apply(s);
                if (sn == null) return "superclass outside the Paper jar: " + s;
                for (FieldNode f : sn.fields) {
                    if ((f.access & Opcodes.ACC_STATIC) != 0) continue;
                    if ((f.access & Opcodes.ACC_FINAL) == 0) return "non-final field " + s + "." + f.name;
                    String w = why(f.desc, f.signature);
                    if (w != null) return "field " + s + "." + f.name + ": " + w;
                }
                s = sn.superName;
            }
            return null;
        }
    }

    /** 필드 서명의 바깥 형식 인자들({서술자, 서명}). 형식 변수·와일드카드가 있으면 null. */
    static List<String[]> typeArgs(String signature) {
        List<String[]> out = new ArrayList<>();
        boolean[] bad = {false};
        new SignatureReader(signature).acceptType(new SignatureVisitor(Opcodes.ASM9) {
            int depth;

            @Override
            public void visitClassType(String name) { depth++; }

            @Override
            public SignatureVisitor visitTypeArgument(char wildcard) {
                if (wildcard != SignatureVisitor.INSTANCEOF) bad[0] = true;
                if (depth != 1) return new SignatureVisitor(Opcodes.ASM9) { };
                return new ArgCollector(out, bad);
            }

            @Override
            public void visitTypeArgument() { bad[0] = true; }

            @Override
            public void visitTypeVariable(String name) { bad[0] = true; }

            @Override
            public void visitEnd() { depth--; }
        });
        return bad[0] ? null : out;
    }

    /** 형식 인자 하나를 서술자·서명으로 다시 적는다. */
    private static final class ArgCollector extends SignatureVisitor {
        private final List<String[]> out;
        private final boolean[] bad;
        private final org.objectweb.asm.signature.SignatureWriter w = new org.objectweb.asm.signature.SignatureWriter();
        private String outer;
        private int depth;
        private boolean array;

        ArgCollector(List<String[]> out, boolean[] bad) {
            super(Opcodes.ASM9);
            this.out = out;
            this.bad = bad;
        }

        @Override
        public SignatureVisitor visitArrayType() {
            array = true;
            return this;
        }

        @Override
        public void visitBaseType(char d) {
            out.add(new String[] {(array ? "[" : "") + d, null});
        }

        @Override
        public void visitTypeVariable(String name) { bad[0] = true; }

        @Override
        public void visitClassType(String name) {
            if (depth++ == 0) outer = name;
            w.visitClassType(name);
        }

        @Override
        public void visitInnerClassType(String name) {
            outer = outer + "$" + name;
            w.visitInnerClassType(name);
        }

        @Override
        public void visitTypeArgument() {
            bad[0] = true;
            w.visitTypeArgument();
        }

        @Override
        public SignatureVisitor visitTypeArgument(char wildcard) {
            if (wildcard != SignatureVisitor.INSTANCEOF) bad[0] = true;
            w.visitTypeArgument(wildcard);
            return new SignatureVisitor(Opcodes.ASM9) {
                // 안쪽 인자는 서명에만 남기고(SignatureWriter 가 그대로 적도록 넘긴다)
                @Override
                public void visitClassType(String name) { w.visitClassType(name); }

                @Override
                public void visitInnerClassType(String name) { w.visitInnerClassType(name); }

                @Override
                public void visitBaseType(char d) { w.visitBaseType(d); }

                @Override
                public void visitTypeVariable(String name) { bad[0] = true; }

                @Override
                public SignatureVisitor visitArrayType() { return w.visitArrayType(); }

                @Override
                public void visitTypeArgument() { bad[0] = true; }

                @Override
                public SignatureVisitor visitTypeArgument(char wc) {
                    if (wc != SignatureVisitor.INSTANCEOF) bad[0] = true;
                    return w.visitTypeArgument(wc);
                }

                @Override
                public void visitEnd() { w.visitEnd(); }
            };
        }

        @Override
        public void visitEnd() {
            w.visitEnd();
            if (--depth == 0) {
                String sig = w.toString();
                out.add(new String[] {(array ? "[" : "") + "L" + outer + ";", sig.contains("<") ? (array ? "[" : "") + sig : null});
            }
        }
    }

    // ───────────────────────── 생성자 ─────────────────────────

    /** 상위·자기 생성자 호출(짝 없는 첫 INVOKESPECIAL <init>). javac 생성자에서 그 앞의 NEW 는 인자 안의 객체 만들기다. */
    static MethodInsnNode initCall(MethodNode ctor) {
        int pending = 0;
        for (AbstractInsnNode in : ctor.instructions) {
            if (in.getOpcode() == Opcodes.NEW) pending++;
            else if (in instanceof MethodInsnNode mi && mi.getOpcode() == Opcodes.INVOKESPECIAL && mi.name.equals("<init>")) {
                if (pending > 0) pending--;
                else return mi;
            }
        }
        return null;
    }

    /** 자기 클래스의 다른 생성자로 넘기는가(this(…)). */
    static boolean delegates(String owner, MethodNode ctor) {
        MethodInsnNode c = initCall(ctor);
        return c != null && c.owner.equals(owner);
    }

    /** 생성자가 이 필드를 (어디서든) 쓰는가. */
    static boolean writes(MethodNode ctor, String owner, String name, String desc) {
        for (AbstractInsnNode in : ctor.instructions) {
            if (in instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTFIELD && f.owner.equals(owner) && f.name.equals(name) && f.desc.equals(desc)) return true;
        }
        return false;
    }

    /** 두 생성자의 처음부터 상위·자기 생성자 호출까지(그 호출 포함) 실제 명령이 같은가. */
    static boolean sameUntilInit(MethodNode a, MethodNode b) {
        List<AbstractInsnNode> x = untilInit(a), y = untilInit(b);
        if (x == null || y == null || x.size() != y.size()) return false;
        for (int i = 0; i < x.size(); i++) {
            AbstractInsnNode p = x.get(i), q = y.get(i);
            if (p instanceof VarInsnNode v) {
                if (!(q instanceof VarInsnNode w) || v.getOpcode() != w.getOpcode() || v.var != w.var) return false;
            } else if (!same(p, q)) return false;
        }
        return true;
    }

    private static List<AbstractInsnNode> untilInit(MethodNode m) {
        MethodInsnNode c = initCall(m);
        if (c == null) return null;
        List<AbstractInsnNode> out = new ArrayList<>();
        for (AbstractInsnNode in : m.instructions) {
            if (in.getOpcode() >= 0) out.add(in);
            if (in == c) return out;
        }
        return null;
    }

    /** 인자 칸 끝(this 포함, long·double 두 칸). */
    static int paramSlots(String desc) {
        int s = 1;
        for (Type t : Type.getArgumentTypes(desc)) s += t.getSize();
        return s;
    }

    /** 몸통에서 [from, to) 사이에 인자 칸(this 제외)에 쓰는 명령이 있는가. */
    static boolean storesParams(MethodNode m, AbstractInsnNode from, AbstractInsnNode to) {
        int end = paramSlots(m.desc);
        boolean on = from == null;
        for (AbstractInsnNode in : m.instructions) {
            if (in == from) on = true;
            if (in == to) break;
            if (!on) continue;
            if (in instanceof VarInsnNode v && v.getOpcode() >= Opcodes.ISTORE && v.getOpcode() <= Opcodes.ASTORE && v.var < end) return true;
            if (in instanceof IincInsnNode ii && ii.var < end) return true;
        }
        return false;
    }

    /** Paper 생성자의 필드 조각: 받는 쪽 ALOAD 0 과 PUTFIELD 사이의 곧은 코드(둘 다 뺀 실제 명령). */
    record Slice(List<AbstractInsnNode> code, boolean usesParams, boolean usesThis, int maxStack) {}

    /**
     * owner 의 생성자 ctor 에서 필드 name:desc 를 넣는 조각을 자른다. 성공하면 out[0] 에 조각, 이유 null. 실패하면 이유.
     * 조건: 넘기지 않는(this(…) 아닌) 생성자, 그 필드 PUTFIELD 가 정확히 하나, 그 자리와 조각에 분기가 건너가지 않고 try 밖,
     * 조각은 스택이 빈 자리(ALOAD 0 = 받는 쪽)에서 시작, 지역 변수는 인자 읽기뿐(그 앞에서 인자 칸에 쓰지 않음),
     * 받는 쪽 말고 this 는 람다 붙잡기(invokedynamic 인자)로만, 정적 필드 쓰기·던지기·되돌리기·모니터 없음.
     */
    static String slice(String owner, MethodNode ctor, String name, String desc, Slice[] out) {
        if (delegates(owner, ctor)) return "constructor delegates to this(...)";
        AbstractInsnNode[] ins = ctor.instructions.toArray();
        int put = -1;
        for (int i = 0; i < ins.length; i++) {
            if (ins[i] instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTFIELD && f.name.equals(name) && f.desc.equals(desc)) {
                if (!f.owner.equals(owner) || put >= 0) return "field written more than once or through another owner";
                put = i;
            }
        }
        if (put < 0) return "constructor does not write the field";
        Frame<BasicValue>[] fr;
        try {
            fr = new Analyzer<>(new BasicInterpreter()).analyze(owner, ctor);
        } catch (AnalyzerException e) {
            return "constructor does not analyse: " + e.getMessage();
        }
        // 분기가 건너가는 자리·try 범위(조각 자리가 한 번 곧게 실행되어야)
        boolean[] crossed = new boolean[ins.length + 1];
        for (int j = 0; j < ins.length; j++) {
            List<LabelNode> targets = new ArrayList<>();
            switch (ins[j]) {
                case JumpInsnNode ji -> targets.add(ji.label);
                case TableSwitchInsnNode ts -> { targets.add(ts.dflt); targets.addAll(ts.labels); }
                case LookupSwitchInsnNode ls -> { targets.add(ls.dflt); targets.addAll(ls.labels); }
                default -> { }
            }
            for (LabelNode t : targets) {
                int ti = ctor.instructions.indexOf(t);
                // 앞으로 가는 분기는 사이를, 뒤로 가는 분기(고리)는 대상부터 그 자리까지 — 조각이 거기 있으면 여러 번이거나 건너뛸 수 있다
                for (int x = Math.min(j, ti); x <= Math.max(j, ti); x++) crossed[x] = true;
            }
        }
        for (TryCatchBlockNode tc : ctor.tryCatchBlocks) {
            int h = ctor.instructions.indexOf(tc.handler);
            for (int x = ctor.instructions.indexOf(tc.start); x <= Math.max(h, ctor.instructions.indexOf(tc.end)); x++) crossed[x] = true;
        }
        // 조각 처음: PUTFIELD 에서 거슬러 스택이 빈 첫 실제 명령
        int start = -1;
        for (int i = put; i >= 0; i--) {
            if (ins[i].getOpcode() < 0) continue;
            if (fr[i] == null) return "unreachable field write";
            if (fr[i].getStackSize() == 0) {
                start = i;
                break;
            }
        }
        if (start < 0) return "no statement start before the field write";
        if (!(ins[start] instanceof VarInsnNode v0) || v0.getOpcode() != Opcodes.ALOAD || v0.var != 0) return "statement does not start with the receiver this";
        for (int i = 0; i <= put; i++) if (crossed[i]) return "a branch or try block reaches the field write";
        MethodInsnNode sup = initCall(ctor);
        if (sup == null || ctor.instructions.indexOf(sup) > start) return "field written before the super constructor call";
        if (storesParams(ctor, null, ins[start])) return "constructor changes an argument before the field write";
        int slots = paramSlots(ctor.desc);
        List<AbstractInsnNode> code = new ArrayList<>();
        boolean usesParams = false, usesThis = false;
        int maxStack = 0;
        for (int i = start + 1; i < put; i++) {
            AbstractInsnNode in = ins[i];
            int op = in.getOpcode();
            if (op < 0) continue;
            maxStack = Math.max(maxStack, stackSlots(fr[i]));
            if (in instanceof VarInsnNode v) {
                if (op >= Opcodes.ISTORE) return "slice stores a local";
                if (v.var >= slots) return "slice reads a local that is not an argument";
                if (v.var == 0) {
                    if (!capturedByLambda(ins, i)) return "slice uses this other than as a lambda capture";
                    usesThis = true;
                } else usesParams = true;
            } else if (in instanceof IincInsnNode) return "slice changes a local";
            else if (op == Opcodes.PUTSTATIC) return "slice writes a static field";
            else if (op == Opcodes.ATHROW || (op >= Opcodes.IRETURN && op <= Opcodes.RETURN) || op == Opcodes.MONITORENTER || op == Opcodes.MONITOREXIT) {
                return "slice throws, returns or locks";
            }
            code.add(in);
        }
        maxStack = Math.max(maxStack, stackSlots(fr[put]));
        out[0] = new Slice(code, usesParams, usesThis, maxStack);
        return null;
    }

    private static int stackSlots(Frame<BasicValue> f) {
        int s = 0;
        for (int i = 0; i < f.getStackSize(); i++) s += f.getStack(i).getSize();
        return s;
    }

    /** ins[i] 의 ALOAD 0 이 바로 뒤 invokedynamic(람다)의 붙잡는 인자인가 — 사이에는 값을 더 싣는 명령만. */
    private static boolean capturedByLambda(AbstractInsnNode[] ins, int i) {
        int pushes = 1;
        for (int j = i + 1; j < ins.length; j++) {
            AbstractInsnNode in = ins[j];
            if (in.getOpcode() < 0) continue;
            if (in instanceof InvokeDynamicInsnNode id) {
                return id.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory") && Type.getArgumentTypes(id.desc).length >= pushes;
            }
            if (!pushOnly(in)) return false;
            pushes++;
        }
        return false;
    }

    private static boolean pushOnly(AbstractInsnNode in) {
        int op = in.getOpcode();
        return (in instanceof VarInsnNode && op <= Opcodes.ALOAD) || in instanceof LdcInsnNode || in instanceof IntInsnNode && op != Opcodes.NEWARRAY
                || (op >= Opcodes.ACONST_NULL && op <= Opcodes.DCONST_1);
    }

    /** C) 클래스 상수 조각인가: 인자·this 를 안 쓰고 상수·정적 필드 읽기·순수 공장·형 맞추기만. */
    static boolean constant(Slice s) {
        if (s.usesParams() || s.usesThis()) return false;
        for (AbstractInsnNode in : s.code()) {
            int op = in.getOpcode();
            if (op >= Opcodes.ACONST_NULL && op <= Opcodes.LDC) continue;   // 상수(BIPUSH·SIPUSH·LDC 포함)
            if (op == Opcodes.GETSTATIC || op == Opcodes.CHECKCAST) continue;
            if (in instanceof MethodInsnNode mi && op == Opcodes.INVOKESTATIC && PURE_FACTORIES.contains(mi.owner + "#" + mi.name)) continue;
            return false;
        }
        return true;
    }

    /** 두 조각이 같은 명령열인가(C — 모든 Paper 생성자가 같은 상수를 넣는지). */
    static boolean sameCode(Slice a, Slice b) {
        if (a.code().size() != b.code().size()) return false;
        for (int i = 0; i < a.code().size(); i++) if (!same(a.code().get(i), b.code().get(i))) return false;
        return true;
    }

    private static boolean same(AbstractInsnNode x, AbstractInsnNode y) {
        if (x.getOpcode() != y.getOpcode()) return false;
        return switch (x) {
            case LdcInsnNode l -> l.cst.equals(((LdcInsnNode) y).cst);
            case IntInsnNode i -> i.operand == ((IntInsnNode) y).operand;
            case FieldInsnNode f -> f.owner.equals(((FieldInsnNode) y).owner) && f.name.equals(((FieldInsnNode) y).name) && f.desc.equals(((FieldInsnNode) y).desc);
            case MethodInsnNode m -> m.owner.equals(((MethodInsnNode) y).owner) && m.name.equals(((MethodInsnNode) y).name) && m.desc.equals(((MethodInsnNode) y).desc);
            case TypeInsnNode t -> t.desc.equals(((TypeInsnNode) y).desc);
            case InsnNode n -> true;
            default -> false;
        };
    }

    // ───────────────────────── 열거형 상수 ─────────────────────────

    /** Paper 열거형 상수 하나: 이름, 쓴 생성자 서술자, 인자를 싣는 곧은 코드(NEW·DUP 뒤 ~ INVOKESPECIAL 앞 — 이름·서수 포함). */
    record EnumConst(String name, String ctorDesc, List<AbstractInsnNode> args) {}

    /**
     * Paper 열거형 정적 초기화에서 상수들을 서수 순으로 읽는다(NEW 자기|자기 하위, DUP, 인자…, INVOKESPECIAL <init>, PUTSTATIC 자기.상수).
     * 인자 코드는 지역 변수·분기 없는 곧은 코드여야 한다. 꼴이 다르면 null.
     */
    static List<EnumConst> enumConsts(ClassNode pc, Function<String, ClassNode> paper) {
        MethodNode cl = null;
        for (MethodNode m : pc.methods) if (m.name.equals("<clinit>")) cl = m;
        if (cl == null) return null;
        List<String> order = new ArrayList<>();
        for (FieldNode f : pc.fields) if ((f.access & Opcodes.ACC_ENUM) != 0) order.add(f.name);
        Set<String> ctors = new HashSet<>();
        for (MethodNode m : pc.methods) if (m.name.equals("<init>")) ctors.add(m.desc);
        List<EnumConst> out = new ArrayList<>();
        AbstractInsnNode[] ins = cl.instructions.toArray();
        int i = 0;
        for (String name : order) {
            while (i < ins.length && ins[i].getOpcode() < 0) i++;
            if (i >= ins.length || !(ins[i] instanceof TypeInsnNode nw) || nw.getOpcode() != Opcodes.NEW) return null;
            if (!nw.desc.equals(pc.name)) {
                ClassNode sub = paper.apply(nw.desc);
                if (sub == null || !pc.name.equals(sub.superName)) return null;
            }
            i++;
            while (i < ins.length && ins[i].getOpcode() < 0) i++;
            if (i >= ins.length || ins[i].getOpcode() != Opcodes.DUP) return null;
            i++;
            List<AbstractInsnNode> args = new ArrayList<>();
            int pending = 0;
            MethodInsnNode init = null;
            for (; i < ins.length; i++) {
                AbstractInsnNode in = ins[i];
                if (in.getOpcode() < 0) {
                    if (in instanceof LabelNode || in instanceof org.objectweb.asm.tree.LineNumberNode) continue;
                    return null;   // 프레임 = 분기 대상
                }
                if (in.getOpcode() == Opcodes.NEW) pending++;
                if (in instanceof MethodInsnNode mi && mi.getOpcode() == Opcodes.INVOKESPECIAL && mi.name.equals("<init>")) {
                    if (pending == 0) {
                        init = mi;
                        i++;
                        break;
                    }
                    pending--;
                }
                if (in instanceof VarInsnNode || in instanceof IincInsnNode || in instanceof JumpInsnNode || in instanceof TableSwitchInsnNode
                        || in instanceof LookupSwitchInsnNode || in.getOpcode() == Opcodes.PUTSTATIC || in.getOpcode() == Opcodes.PUTFIELD || in.getOpcode() == Opcodes.ATHROW) return null;
                args.add(in);
            }
            if (init == null || !init.owner.equals(nw.desc) || !ctors.contains(init.desc)) return null;   // 하위(상수 몸통)는 같은 서술자로 그대로 넘긴다
            while (i < ins.length && ins[i].getOpcode() < 0) i++;
            if (i >= ins.length || !(ins[i] instanceof FieldInsnNode ps) || ps.getOpcode() != Opcodes.PUTSTATIC || !ps.owner.equals(pc.name) || !ps.name.equals(name)) return null;
            i++;
            out.add(new EnumConst(name, init.desc, args));
        }
        return out;
    }

    /** 클래스 파일의 열거형 상수 이름(선언 순 = javac 의 서수 순). */
    static List<String> enumOrder(ClassNode cn) {
        List<String> out = new ArrayList<>();
        for (FieldNode f : cn.fields) if ((f.access & Opcodes.ACC_ENUM) != 0) out.add(f.name);
        return out;
    }
}
