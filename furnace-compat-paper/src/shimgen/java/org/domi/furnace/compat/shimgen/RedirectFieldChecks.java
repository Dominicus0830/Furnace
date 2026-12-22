package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 거울 필드 바로 읽기·쓰기 금지(설계 docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md 4.2-5, 검토 9). 리다이렉트 필드의 shim 거울은 값이 없는 신원이라
 * 호환 계층 자신의 바이트코드와 껍데기 jar(T-262 채움·T-263 연결 몸통·T-261 합친 멤버)가 그 필드를 GETFIELD·PUTFIELD(핸들 상수·부트스트랩 인자 포함)하면
 * 조용히 기본값을 본다. 그런 자리를 찾아 빌드를 멈춘다 — 그 멤버는 접근자(FieldRedirects)로 잇는다.
 * 예외: final 거울의 기본값 넣기(선언 클래스 생성자의 PUTFIELD — 생성기가 내는 초기화 블록).
 */
public final class RedirectFieldChecks {

    /** 리다이렉트 한 줄(색인의 앞 세 칸). */
    public record Redirect(String decl, String name, String desc, String accessors, String getter, String setter, boolean bound, boolean objectSelf, boolean objectValue) {
        public Redirect(String decl, String name, String desc) { this(decl, name, desc, null, null, null, false, false, false); }

        public Redirect(String decl, String name, String desc, String accessors, String getter, String setter) { this(decl, name, desc, accessors, getter, setter, false, false, false); }

        /** 접근자의 self 형(공개가 아닌 선언 클래스면 Object — 색인 열한째 칸 object-self). */
        public String selfType() { return objectSelf ? "java/lang/Object" : decl; }

        /** 접근자가 주고받는 값의 서술자(공개가 아닌 형이면 Object — 색인 열한째 칸 object-value). */
        public String valueDesc() { return objectValue ? "Ljava/lang/Object;" : desc; }
    }

    private RedirectFieldChecks() {}

    /** 색인 글(ShimGenerator.FIELD_REDIRECTS_INDEX)을 읽는다. */
    public static List<Redirect> parse(String index) {
        List<Redirect> out = new ArrayList<>();
        for (String l : index.split("\n")) {
            if (l.isBlank()) continue;
            String[] f = l.strip().split("\t");
            // 색인 칸: 선언·이름·서술자·접근 플래그·접근자 클래스·읽기 메서드·쓰기 메서드(없으면 -)
            // 열째 칸 bound(2026-12-16): 껍데기 필드가 자기 값의 자리(묶인 보기만 서버) — 선언 클래스 생성자의 쓰기는 거울 쓰기가 아니다
            out.add(f.length >= 7 ? new Redirect(f[0], f[1], f[2], f[4], f[5], f[6].equals("-") ? null : f[6], f.length >= 10 && f[9].equals(ShimSpec.BOUND_FIELD),
                    f.length >= 11 && f[10].equals(ShimGenerator.OBJECT_SELF),
                    f.length >= 11 && f[10].equals(ShimGenerator.OBJECT_VALUE))
                    : new Redirect(f[0], f[1], f[2]));
        }
        return out;
    }

    /** 로더에서 색인을 읽는다(없으면 빈 목록). */
    public static List<Redirect> read(ClassLoader loader) throws IOException {
        try (InputStream in = loader.getResourceAsStream(ShimGenerator.FIELD_REDIRECTS_INDEX)) {
            return in == null ? List.of() : parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /**
     * classes(내부 이름 → 바이트)의 필드 명령·핸들이 리다이렉트 필드에 닿는지 본다. 소유에서 선언 클래스까지는 superOf(모르면 null)로 올라간다 —
     * 모르는 상위를 지나야 하면 닿는다고 본다(조용히 넘기지 않는다). 문제 글 목록(정렬).
     */
    public static List<String> check(Map<String, byte[]> classes, Function<String, String> superOf, List<Redirect> redirects) {
        Set<String> problems = new TreeSet<>();
        if (redirects.isEmpty()) return List.of();
        Set<String> keys = new HashSet<>();
        for (Redirect r : redirects) keys.add(r.name() + ' ' + r.desc());
        for (Map.Entry<String, byte[]> e : classes.entrySet()) {
            String self = e.getKey();
            new ClassReader(e.getValue()).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String mname, String mdesc, String signature, String[] exceptions) {
                    String where = self + "." + mname + mdesc;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitFieldInsn(int opcode, String owner, String name, String desc) {
                            if (opcode == Opcodes.GETSTATIC || opcode == Opcodes.PUTSTATIC || !keys.contains(name + ' ' + desc)) return;
                            Redirect r = hit(owner, name, desc, superOf, redirects);
                            if (r == null) return;
                            if (opcode == Opcodes.PUTFIELD && self.equals(r.decl()) && mname.equals("<init>")) return;   // final 거울 기본값
                            problems.add(where + ": " + (opcode == Opcodes.GETFIELD ? "reads" : "writes") + " the mirror of redirected field " + r.decl() + "#" + name
                                    + " (always the default value) - call the accessor in " + ShimGenerator.FIELD_REDIRECTS + " instead");
                        }

                        @Override
                        public void visitLdcInsn(Object value) {
                            if (value instanceof Handle h) handle(h);
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String name, String descriptor, Handle bsm, Object... args) {
                            for (Object a : args) if (a instanceof Handle h) handle(h);
                        }

                        private void handle(Handle h) {
                            int t = h.getTag();
                            if ((t != Opcodes.H_GETFIELD && t != Opcodes.H_PUTFIELD) || !keys.contains(h.getName() + ' ' + h.getDesc())) return;
                            Redirect r = hit(h.getOwner(), h.getName(), h.getDesc(), superOf, redirects);
                            if (r != null) problems.add(where + ": a field handle names the mirror of redirected field " + r.decl() + "#" + h.getName()
                                    + " - call the accessor in " + ShimGenerator.FIELD_REDIRECTS + " instead");
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return List.copyOf(problems);
    }

    /** owner 에서 올라가 이 이름·서술자의 리다이렉트 선언 클래스에 닿으면 그 줄, 아니면 null. 모르는 상위를 지나면 그 이름의 첫 줄(닿는다고 본다). */
    static Redirect hit(String owner, String name, String desc, Function<String, String> superOf, List<Redirect> redirects) {
        Set<String> seen = new HashSet<>();
        for (String c = owner; c != null && seen.add(c); ) {
            for (Redirect r : redirects) if (r.decl().equals(c) && r.name().equals(name) && r.desc().equals(desc)) return r;
            if (c.equals("java/lang/Object")) return null;
            String s = superOf.apply(c);
            if (s == null) {
                for (Redirect r : redirects) if (r.name().equals(name) && r.desc().equals(desc)) return r;
                return null;
            }
            c = s;
        }
        return null;
    }
}
