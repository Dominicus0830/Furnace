package org.domi.furnace.compat.shimgen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Paper 추상 되돌리기(남은 shim 자동화 2단계, 2026-12-06): Paper 에서 추상인 메서드가 껍데기·합친 사본에서 던지는 몸통(NmsShell.unsupported)으로
 * 남은 것 중, 호환 세계(껍데기 jar + 호환 클래스)의 어떤 구체 클래스도 그 몸통을 고르지 않음이 증명된 것을 Paper 처럼 추상 선언으로 되돌린다.
 *
 * <p>증명(클래스 계층 분석, 닫힌 세계): 그 클래스의 하위 형식 중 구체 클래스마다 JVM 메서드 선택(클래스 사슬의 구체 선언 → 가장 구체적인 기본 메서드)을
 * 그대로 따라가 이 몸통이 뽑히지 않고, 어디서도 {@code invokespecial} 로 이 몸통을 바로 부르지 않는다. 플러그인 클래스는 Paper 에 맞춰 컴파일됐으므로
 * Paper 에서 추상인 메서드를 스스로 구현한다(아니면 Paper 에서도 AbstractMethodError). 선택이 모호하거나 사슬이 호환 세계 밖 라이브러리로
 * 나가면 닿는다고 본다. 구체 클래스는 객체가 그 클래스 자신이라 늘 닿는다 — 손대지 않는다. 열거형은 모든 상수를 상수 몸통 클래스({@code X$1}…)로
 * 만드는 것만 같은 방법으로 본다(2026-12-23). 이때 상수 하나가 만들다 던졌을 때 평범한 객체로 대신 만드는 길은, 까닭을 기록한 뒤 열거형 초기화가 실패하는
 * 길이 된다(추상 클래스는 객체를 만들 수 없다).
 *
 * <p>결과: 닿지 않는 몸통은 Paper 와 같은 모양(추상)이 되고(셈에서 "Paper 와 같음"), 닿는 것은 그대로 던지는 몸통으로 남아 보고서에 이름이 남는다.
 */
final class AbstractRestore {
    private record Cls(String name, String sup, String[] itfs, int access, Map<String, Integer> methods) {}

    private final Map<String, Cls> world = new HashMap<>();
    private final Map<String, List<String>> subs = new HashMap<>();
    private final Set<String> specialCalls = new HashSet<>();   // invokespecial 대상 소유#이름서술자(자기 클래스 안 호출 빼고)
    final List<String> restored = new ArrayList<>();
    final Map<String, String> reached = new TreeMap<>();      // 닿는 것 → 고르는 클래스(또는 이유)

    /** classes 의 던지는 몸통 중 Paper 추상이고 닿지 않는 것을 추상으로 바꾼다(classes 를 고친다). */
    static AbstractRestore apply(FullShells g, Map<String, byte[]> classes) {
        AbstractRestore r = new AbstractRestore();
        for (byte[] b : classes.values()) r.load(b);
        for (String n : g.existing.dirClasses()) {
            if (classes.containsKey(n)) continue;
            byte[] b = g.existing.bytesOf(n);
            if (b != null) r.load(b);
        }
        for (Cls c : r.world.values()) {
            if (c.sup() != null) r.subs.computeIfAbsent(c.sup(), k -> new ArrayList<>()).add(c.name());
            for (String i : c.itfs()) r.subs.computeIfAbsent(i, k -> new ArrayList<>()).add(c.name());
        }
        for (String n : new ArrayList<>(classes.keySet())) {
            Cls c = r.world.get(n);
            if (c == null || ((c.access() & Opcodes.ACC_ENUM) != 0 ? !r.everyConstantHasBody(n, classes.get(n))
                    : (c.access() & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE)) == 0)) continue;
            Set<String> targets = new LinkedHashSet<>();
            for (String md : throwing(classes.get(n))) {
                int at = md.indexOf('(');
                if (!paperAbstract(g, n, md.substring(0, at), md.substring(at))) continue;
                String why = r.reachedBy(n, md);
                if (why == null) targets.add(md);
                else r.reached.put(n + "#" + md, why);
            }
            if (targets.isEmpty()) continue;
            classes.put(n, makeAbstract(classes.get(n), targets));
            for (String md : targets) r.restored.add(n + "#" + md);
        }
        return r;
    }

    String summary() {
        return "paper-abstract restored: " + restored.size() + " throwing bodies made abstract like Paper (unreachable), " + reached.size() + " still reachable";
    }

    /** 보고서: 되돌린 것과 닿아서 남긴 것. */
    void report(StringBuilder rep) {
        rep.append("\n## Paper abstract restore (AbstractRestore)\n\n").append(summary()).append("\n\n");
        for (Map.Entry<String, String> e : reached.entrySet()) rep.append("- reachable ").append(e.getKey()).append(" <- ").append(e.getValue()).append('\n');
    }

    private void load(byte[] b) {
        ClassReader cr = new ClassReader(b);
        String self = cr.getClassName();
        Map<String, Integer> ms = new HashMap<>();
        cr.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                ms.put(name + desc, access);
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int op, String owner, String mn, String md, boolean itf) {
                        if (op == Opcodes.INVOKESPECIAL && !mn.equals("<init>") && !owner.equals(self)) specialCalls.add(owner + "#" + mn + md);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        world.putIfAbsent(self, new Cls(self, cr.getSuperName(), cr.getInterfaces(), cr.getAccess(), ms));
    }

    /** 열거형의 상수 수만큼 상수 몸통 클래스(자기 하위)를 정적 초기화에서 하나씩 만드는가. */
    private boolean everyConstantHasBody(String n, byte[] b) {
        int[] constants = {0};
        Set<String> made = new HashSet<>();
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                if ((access & Opcodes.ACC_ENUM) != 0) constants[0]++;
                return null;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                if (!name.equals("<clinit>")) return null;
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitTypeInsn(int op, String type) {
                        Cls t = op == Opcodes.NEW ? world.get(type) : null;
                        if (t != null && n.equals(t.sup())) made.add(type);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return constants[0] > 0 && made.size() == constants[0];
    }

    /** 이 몸통을 고르는 구체 하위 클래스나 바로 부르는 곳(이유 글), 없으면 null. */
    private String reachedBy(String owner, String md) {
        if (specialCalls.contains(owner + "#" + md)) return "invokespecial";
        Deque<String> q = new ArrayDeque<>(subs.getOrDefault(owner, List.of()));
        Set<String> seen = new HashSet<>();
        while (!q.isEmpty()) {
            String x = q.poll();
            if (!seen.add(x)) continue;
            q.addAll(subs.getOrDefault(x, List.of()));
            Cls c = world.get(x);
            if ((c.access() & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE)) != 0) continue;
            String sel = select(x, md);
            if (owner.equals(sel)) return x;
            if (sel != null && sel.startsWith("?")) return x + " " + sel;
        }
        return null;
    }

    /** JVM 메서드 선택(JVMS 5.4.6): 클래스 사슬의 선언(추상이면 null), 없으면 가장 구체적인 비추상 인터페이스 메서드. 모르면 "?…". */
    private String select(String x, String md) {
        for (String c = x; c != null; ) {
            Cls k = world.get(c);
            if (k == null) {
                if (c.startsWith("java/")) break;   // JDK 상위(Object 등)는 NMS 메서드를 선언하지 않는다
                return "?library " + c;
            }
            Integer acc = k.methods().get(md);
            if (acc != null && (acc & Opcodes.ACC_STATIC) == 0 && (acc & Opcodes.ACC_PRIVATE) == 0) return (acc & Opcodes.ACC_ABSTRACT) != 0 ? null : c;
            c = k.sup();
        }
        Set<String> itfs = new LinkedHashSet<>();
        for (String c = x; c != null; ) {
            Cls k = world.get(c);
            if (k == null) break;
            collect(k.itfs(), itfs);
            c = k.sup();
        }
        List<String> cand = new ArrayList<>();
        for (String i : itfs) {
            Cls k = world.get(i);
            if (k == null) {
                if (!i.startsWith("java/")) return "?library " + i;
                continue;
            }
            Integer acc = k.methods().get(md);
            if (acc != null && (acc & Opcodes.ACC_STATIC) == 0 && (acc & Opcodes.ACC_PRIVATE) == 0) cand.add(i);
        }
        cand.removeIf(i -> cand.stream().anyMatch(j -> !j.equals(i) && superInterfaces(j).contains(i)));
        List<String> concrete = cand.stream().filter(i -> (world.get(i).methods().get(md) & Opcodes.ACC_ABSTRACT) == 0).toList();
        if (concrete.size() == 1) return concrete.get(0);
        return concrete.isEmpty() ? null : "?ambiguous " + concrete;
    }

    private Set<String> superInterfaces(String i) {
        Set<String> s = new HashSet<>();
        Cls k = world.get(i);
        if (k != null) collect(k.itfs(), s);
        return s;
    }

    private void collect(String[] is, Set<String> out) {
        for (String i : is) {
            if (!out.add(i)) continue;
            Cls k = world.get(i);
            if (k != null) collect(k.itfs(), out);
        }
    }

    /** NmsShell.unsupported* 를 부르는 구체 메서드(이름서술자). */
    private static Set<String> throwing(byte[] b) {
        Set<String> out = new LinkedHashSet<>();
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE | Opcodes.ACC_STATIC)) != 0 || name.startsWith("<")) return null;
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int op, String owner, String mn, String md, boolean itf) {
                        if (owner.equals(FullShells.SHELL_HELPER) && mn.startsWith("unsupported")) out.add(name + desc);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return out;
    }

    /** Paper 서명표에서 그 메서드가 추상인가. */
    private static boolean paperAbstract(FullShells g, String owner, String name, String desc) {
        org.domi.furnace.tools.extract.SigTable t = g.table(owner);
        if (t == null || t.classes().get(owner) == null) return false;
        for (org.domi.furnace.tools.extract.SigTable.Member m : t.members(owner)) {
            if (m.kind() == 'M' && m.name().equals(name) && m.desc().equals(desc)) return (m.access() & Opcodes.ACC_ABSTRACT) != 0;
        }
        return false;
    }

    /** targets 메서드를 몸통 없는 추상 선언으로(접근·서명·예외·주석은 그대로, 껍데기 표지 주석은 뺀다 — 추상 선언은 Paper 와 같은 "있음"이다). */
    private static byte[] makeAbstract(byte[] b, Set<String> targets) {
        ClassReader cr = new ClassReader(b);
        ClassWriter cw = new ClassWriter(cr, 0);
        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public void visit(int version, int access, String name, String sig, String sup, String[] itfs) {
                super.visit(version, access | Opcodes.ACC_ABSTRACT, name, sig, sup, itfs);   // 열거형 껍데기는 구체로 만들어져 있다
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                if (!targets.contains(name + desc)) return super.visitMethod(access, name, desc, sig, ex);
                MethodVisitor out = super.visitMethod((access | Opcodes.ACC_ABSTRACT) & ~(Opcodes.ACC_FINAL | Opcodes.ACC_SYNCHRONIZED | Opcodes.ACC_STRICT | Opcodes.ACC_NATIVE), name, desc, sig, ex);
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public org.objectweb.asm.AnnotationVisitor visitAnnotation(String d, boolean visible) {
                        return d.equals(FullShells.SHELL_MEMBER) ? null : out.visitAnnotation(d, visible);
                    }

                    @Override
                    public org.objectweb.asm.AnnotationVisitor visitParameterAnnotation(int p, String d, boolean visible) {
                        return out.visitParameterAnnotation(p, d, visible);
                    }

                    @Override
                    public void visitParameter(String n, int a) { out.visitParameter(n, a); }

                    @Override
                    public void visitEnd() { out.visitEnd(); }
                };
            }
        }, 0);
        return cw.toByteArray();
    }
}
