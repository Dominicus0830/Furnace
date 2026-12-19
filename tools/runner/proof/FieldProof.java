// 필드 짝 증명(관문 0·1, 연구 furnace/research-2026-12-06/auto-blockers-research.md 2장): 명세의 "=> server" 줄마다 Paper 1.21.1(Mojang 이름) 필드 f 와
// 서버 엔티티 필드 g 가 같은 상태인지 바이트코드로 증명한다. 추측으로 잇지 않는다 — 하나라도 못 보이면 "못함".
//   관문 0(거부 규칙): 서버 클래스가 그 바닐라 클래스를 이식(@VanillaPort), 같은 이름·같은 형식(원시형·UUID, 넓히기 없음), 둘 다 인스턴스,
//                     쓰기 줄이면 둘 다 final 아님, Paper 필드 핸들 없음, 바이트코드 정렬이 다른 서버 필드를 가리키지 않음.
//   관문 1(쓰기 닫힘): Paper 에서 f 를 쓰는 메서드(생성자 밖) 전부가 서버 짝 메서드(이식 클래스·같은 이름·같은 인자 수)에서 g 를 쓰고,
//                     거꾸로 서버의 g 쓰기 메서드도 전부 Paper 쪽 짝이 있다. 짝마다 쓰는 상수 값(바로 앞 상수 명령)의 모음이 같고,
//                     생성자가 넣는 상수 값 모음도 같다. 그러면 쓰기 순서에 대한 귀납으로 f 와 g 는 늘 같은 값이다(짝 메서드가 같은 때 불린다는
//                     서버 전체의 바닐라 일치 전제 아래).
// 사용:
//   java -cp <asm, asm-tree> FieldProof.java <paper-mojmap.jar> <서버 classes 폴더> <서버 소스 폴더> <shimspec 폴더> <Mojang server.txt|-> <결과.tsv> [check <줄 목록>|all|suggest|wide [all]]
//     wide: 증명 범위를 넓혀(모든 서버 패키지·안쪽 클래스·상위 클래스 선언·문자열) 같은 관문으로 서버가 이식한 클래스의 값 필드 전수를 증명한다(명세 반영은 줄마다 따로).
//     check <파일>: 줄 목록(파일<TAB>NMS 클래스<TAB>줄, new-redirects.py 출력)만 검사.  all: 명세의 모든 => server 줄.  suggest: 아직 없는 증명 가능 줄을 명세 꼴로.
import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.tools.*;
import org.objectweb.asm.*;

public class FieldProof {
    static final String SERVER_ENTITY = "org/domi/furnace/server/entity/";

    /** 필드 접근 하나: 명령(G/P), 소유, 이름, 서술자, 쓰는 상수(바로 앞 명령이 상수면 그 값, 아니면 "?"). */
    record Acc(char op, String owner, String name, String desc, String cst) {}

    static final class Cls {
        String name, sup; int access;
        final Map<String, int[]> fields = new HashMap<>();              // 이름 → {접근}
        final Map<String, String> fieldDesc = new HashMap<>();
        final Map<String, List<Acc>> methods = new LinkedHashMap<>();   // 이름서술자 → 접근 순서
        final Set<String> handles = new HashSet<>();                    // LDC 필드 핸들 "소유.이름"
        final List<String> enumConsts = new ArrayList<>();             // 열거형 상수 이름(선언 순서)
    }

    static final Map<String, Cls> P = new HashMap<>(), S = new HashMap<>();
    static final Map<String, Set<String>> serverOf = new HashMap<>(), paperOf = new HashMap<>();   // 이식 짝(@VanillaPort)
    static Set<String> vanillaFields;                                                                // Mojang 매핑의 "소유.이름"(없으면 null)
    static final Map<String, Map<String, int[]>> votes = new HashMap<>();                            // Paper 필드 → 서버 필드 → {표, 쓰기 표}

    public static void main(String[] a) throws Exception {
        try (ZipFile z = new ZipFile(a[0])) {
            for (var en = z.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                if (e.getName().endsWith(".class") && e.getName().startsWith("net/minecraft/")) load(z.getInputStream(e).readAllBytes(), P);
            }
        }
        try (var st = Files.walk(Paths.get(a[1]))) {
            for (Path p : (Iterable<Path>) st::iterator) if (p.toString().endsWith(".class")) load(Files.readAllBytes(p), S);
        }
        vanillaPorts(Paths.get(a[2]));
        if (!a[4].equals("-")) vanillaFields = mojangFields(Paths.get(a[4]));
        align();
        List<String[]> lines = redirects(Paths.get(a[3]));   // {파일, NMS 클래스(점), 필드, 서술자|"", 별칭|"", write?, 원문}
        String mode = a.length > 6 ? a[6] : "all";
        List<String> out = new ArrayList<>();
        out.add("결과\t파일\t클래스\t필드\t근거 또는 이유");
        if (mode.equals("wide")) {
            // 넓힌 범위 전수: 서버가 이식한 모든 클래스의 인스턴스 필드 후보를 증명한다(명세에 이미 있는 줄은 "있음" 표시). 결과: 증명/못함<TAB>NMS 클래스.필드:서술자<TAB>서버 클래스<TAB>이유
            Set<String> have = new HashSet<>();
            for (String[] l : lines) have.add(l[1].replace('.', '/') + "." + l[2]);
            out.clear();
            out.add("결과\tNMS 필드\t서버 클래스\t근거 또는 이유\t명세\t주인 종류");
            for (String[] c : wideCandidates()) {
                String[] r = core(c[0], c[1], c[2], c[3], true, true);
                if (r[0].equals("못함") && r[1].startsWith("쓰기 줄인데 final")) {   // final 이면 읽기 전용 줄로(쓰기 허용 없이) 같은 증명
                    r = core(c[0], c[1], c[2], c[3], false, true);
                    if (r[0].equals("증명")) r = new String[] {"증명", r[1] + " [읽기 전용: final]", ""};
                }
                if (!r[0].equals("증명") && !(a.length > 7 && a[7].equals("all"))) continue;
                out.add(r[0] + "\t" + c[0] + "." + c[1] + ":" + c[2] + "\t" + c[3] + "\t" + r[1] + "\t" + (have.contains(c[0] + "." + c[1]) ? "있음" : "새로")
                        + "\t" + (c[0].indexOf('$') < 0 && c[3].indexOf('$') < 0 && isServerEntity(c[3]) ? "엔티티" : c[3].startsWith("org/domi/furnace/server/entity/ai/goal/") ? "목표" : "그 밖"));
            }
            Files.write(Paths.get(a[5]), out);
            long ok = out.stream().filter(s -> s.startsWith("증명")).count();
            long fresh = out.stream().filter(s -> s.startsWith("증명") && s.split("\t")[4].equals("새로")).count();
            System.out.println("증명 " + ok + " (명세에 아직 없는 줄 " + fresh + ")");
            return;
        }
        if (mode.equals("suggest")) {
            Set<String> have = new HashSet<>();
            for (String[] l : lines) have.add(l[1].replace('.', '/') + "." + l[2]);
            for (String[] c : candidates()) {
                if (have.contains(c[0] + "." + c[1])) continue;
                String[] r = prove(c[0], c[1], c[2], c[3], true);
                if (r[0].equals("증명")) out.add("제안\t-\t" + c[0].replace('/', '.') + "\t" + c[1] + "\t" + r[1] + "\t  " + c[1] + ":" + c[2]
                        + " => server" + (c[3].isEmpty() ? "" : "=" + c[3]) + " read=owner" + (r[2].equals("w") ? " write" : ""));
            }
        } else {
            Set<String> wanted = null;
            if (mode.equals("check")) wanted = new HashSet<>(Files.readAllLines(Paths.get(a[7])));
            for (String[] l : lines) {
                if (wanted != null && !wanted.contains(l[0] + "\t" + l[1] + "\t" + l[6].strip())) continue;
                String[] r = prove(l[1].replace('.', '/'), l[2], l[3], l[4], l[5].equals("w"));
                out.add(r[0] + "\t" + l[0] + "\t" + l[1] + "\t" + l[2] + "\t" + r[1]);
            }
        }
        Files.write(Paths.get(a[5]), out);
        long ok = out.stream().filter(s -> s.startsWith("증명") || s.startsWith("제안")).count();
        System.out.println("증명 " + ok + " / " + (out.size() - 1));
        if (mode.equals("check") && ok < out.size() - 1) System.exit(1);   // 관문: 새 줄 하나라도 못 보이면 실패
    }

    // ───────────────────────── 읽기 ─────────────────────────

    static void load(byte[] b, Map<String, Cls> into) {
        Cls c = new Cls();
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public void visit(int v, int acc, String n, String s, String sup, String[] itf) { c.name = n; c.sup = sup; c.access = acc; }
            @Override public FieldVisitor visitField(int acc, String n, String d, String s, Object v) {
                c.fields.put(n, new int[] {acc}); c.fieldDesc.put(n, d);
                if ((acc & Opcodes.ACC_ENUM) != 0) c.enumConsts.add(n);
                return null;
            }
            @Override public MethodVisitor visitMethod(int acc, String mn, String md, String s, String[] x) {
                List<Acc> seq = new ArrayList<>();
                c.methods.put(mn + md, seq);
                return new MethodVisitor(Opcodes.ASM9) {
                    String last = "?";
                    @Override public void visitInsn(int op) {
                        last = switch (op) {
                            case Opcodes.ACONST_NULL -> "null";
                            case Opcodes.ICONST_M1, Opcodes.ICONST_0, Opcodes.ICONST_1, Opcodes.ICONST_2, Opcodes.ICONST_3, Opcodes.ICONST_4, Opcodes.ICONST_5 -> "i" + (op - Opcodes.ICONST_0);
                            case Opcodes.LCONST_0, Opcodes.LCONST_1 -> "l" + (op - Opcodes.LCONST_0);
                            case Opcodes.FCONST_0, Opcodes.FCONST_1, Opcodes.FCONST_2 -> "f" + (op - Opcodes.FCONST_0);
                            case Opcodes.DCONST_0, Opcodes.DCONST_1 -> "d" + (op - Opcodes.DCONST_0);
                            default -> "?";
                        };
                    }
                    @Override public void visitIntInsn(int op, int v) { last = op == Opcodes.NEWARRAY ? "?" : "i" + v; }
                    @Override public void visitLdcInsn(Object v) {
                        if (v instanceof Handle h) { c.handles.add(h.getOwner() + "." + h.getName()); last = "?"; }
                        else last = v instanceof Integer ? "i" + v : v instanceof Long ? "l" + v : v instanceof Float ? "f" + v : v instanceof Double ? "d" + v : "?";
                    }
                    @Override public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... args) {
                        for (Object o : args) if (o instanceof Handle h) c.handles.add(h.getOwner() + "." + h.getName());
                        last = "?";
                    }
                    @Override public void visitFieldInsn(int op, String o, String n, String d) {
                        if (op == Opcodes.GETFIELD || op == Opcodes.PUTFIELD) seq.add(new Acc(op == Opcodes.GETFIELD ? 'G' : 'P', o, n, d, op == Opcodes.PUTFIELD ? last : ""));
                        last = op == Opcodes.GETSTATIC && d.equals("L" + o + ";") ? "e" + n : "?";   // 열거형 상수(이름으로 견준다 — 서버·Paper 열거형 클래스가 달라도)
                    }
                    @Override public void visitVarInsn(int op, int v) { last = "?"; }
                    @Override public void visitTypeInsn(int op, String t) { last = "?"; }
                    @Override public void visitMethodInsn(int op, String o, String n, String d, boolean i) { last = "?"; }
                    @Override public void visitJumpInsn(int op, Label l) { last = "?"; }
                    @Override public void visitLabel(Label l) { last = "?"; }   // 분기가 모이는 곳: 앞 상수가 그 값이라는 보장이 없다
                    @Override public void visitIincInsn(int v, int i) { last = "?"; }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (c.name != null) into.put(c.name, c);
    }

    /** 필드 해석(JVM 순서 근사: 자기 → 상위 클래스). 선언 클래스 이름 또는 null. */
    static String decl(Map<String, Cls> m, String owner, String name) {
        Cls c = m.get(owner);
        for (int g = 0; c != null && g < 32; g++) {
            if (c.fields.containsKey(name)) return c.name;
            c = m.get(c.sup);
        }
        return null;
    }

    /** 서버 소스의 @VanillaPort(소스 전용 표지)를 javac 파서로 읽어 이식 짝을 만든다. */
    static void vanillaPorts(Path src) throws IOException {
        List<File> files = new ArrayList<>();
        try (var s = Files.walk(src)) { s.filter(p -> p.toString().endsWith(".java")).forEach(p -> files.add(p.toFile())); }
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        var fm = jc.getStandardFileManager(null, null, null);
        for (int i = 0; i < files.size(); i += 300) {
            var units = fm.getJavaFileObjectsFromFiles(files.subList(i, Math.min(files.size(), i + 300)));
            JavacTask t = (JavacTask) jc.getTask(null, fm, d -> {}, List.of("-proc:none"), null, units);
            for (CompilationUnitTree cu : t.parse()) {
                String pkg = cu.getPackageName() == null ? "" : cu.getPackageName().toString().replace('.', '/');
                for (Tree td : cu.getTypeDecls()) if (td instanceof ClassTree ct) walk(pkg + "/", ct);
            }
        }
    }

    static void walk(String prefix, ClassTree ct) {
        String name = prefix + ct.getSimpleName();
        for (AnnotationTree an : ct.getModifiers().getAnnotations()) {
            if (!an.getAnnotationType().toString().endsWith("VanillaPort")) continue;
            String v = an.getArguments().toString().replaceAll("value\\s*=\\s*", "").replaceAll("[{}\"\\s]", "");
            for (String x : v.split(",")) {
                if (x.isEmpty()) continue;
                String pn = x.replace('.', '/');
                serverOf.computeIfAbsent(pn, k -> new TreeSet<>()).add(name);
                paperOf.computeIfAbsent(name, k -> new TreeSet<>()).add(pn);
            }
        }
        for (Tree m : ct.getMembers()) if (m instanceof ClassTree inner) walk(name + "$", inner);
    }

    static Set<String> mojangFields(Path txt) throws IOException {
        Set<String> r = new HashSet<>();
        String cls = null;
        for (String l : Files.readAllLines(txt)) {
            if (l.startsWith("#") || l.isBlank()) continue;
            if (!l.startsWith(" ")) { cls = l.substring(0, l.indexOf(" -> ")).replace('.', '/'); continue; }
            String s = l.strip();
            s = s.substring(0, s.indexOf(" -> "));
            if (s.contains("(")) continue;
            r.add(cls + "." + s.substring(s.lastIndexOf(' ') + 1));
        }
        return r;
    }

    /** 명세의 "=> server" 줄. */
    static List<String[]> redirects(Path dir) throws IOException {
        List<String[]> r = new ArrayList<>();
        try (var fs = Files.list(dir)) {
            for (Path p : fs.filter(f -> f.toString().endsWith(".spec")).sorted().toList()) {
                String cls = null;
                for (String raw : Files.readAllLines(p)) {
                    String s = raw.contains("#") ? raw.substring(0, raw.indexOf('#')) : raw;
                    String t = s.strip();
                    if (t.startsWith("class ")) { cls = t.split("\\s+")[1]; continue; }
                    if (cls == null || !s.startsWith(" ") || !t.contains(" => ")) continue;
                    String[] w = t.split("\\s+");
                    if (!w[1].equals("=>") || !(w[2].equals("server") || w[2].startsWith("server="))) continue;
                    String nm = w[0], desc = "";
                    if (nm.contains(":")) { desc = nm.substring(nm.indexOf(':') + 1); nm = nm.substring(0, nm.indexOf(':')); }
                    String alias = w[2].startsWith("server=") ? w[2].substring(7) : "";
                    boolean write = Arrays.asList(w).contains("write");
                    r.add(new String[] {p.getFileName().toString(), cls, nm, desc, alias, write ? "w" : "", raw});
                }
            }
        }
        return r;
    }

    // ───────────────────────── 정렬 표 ─────────────────────────

    /** 이식 짝 클래스의 같은 이름·인자 수 메서드(양쪽 하나뿐)마다 필드 접근 순서를 형식 맞춰 최장 공통 부분열로 정렬해 표를 모은다. */
    static void align() {
        for (var pe : serverOf.entrySet()) {
            Cls pc = P.get(pe.getKey());
            if (pc == null) continue;
            for (String sn : pe.getValue()) {
                Cls sc = S.get(sn);
                if (sc == null) continue;
                Map<String, List<String>> sm = byNameArity(sc), pm = byNameArity(pc);
                for (var me : pm.entrySet()) {
                    List<String> s2 = sm.get(me.getKey());
                    if (me.getValue().size() != 1 || s2 == null || s2.size() != 1) continue;
                    List<Acc> ps = pc.methods.get(me.getValue().get(0)), ss = sc.methods.get(s2.get(0));
                    int n = ps.size(), m = ss.size();
                    if (n == 0 || m == 0 || (long) n * m > 400_000) continue;
                    int[][] L = new int[n + 1][m + 1];
                    for (int i = n - 1; i >= 0; i--) for (int j = m - 1; j >= 0; j--)
                        L[i][j] = match(ps.get(i), ss.get(j)) ? L[i + 1][j + 1] + 1 : Math.max(L[i + 1][j], L[i][j + 1]);
                    for (int i = 0, j = 0; i < n && j < m; ) {
                        if (match(ps.get(i), ss.get(j)) && L[i][j] == L[i + 1][j + 1] + 1) {
                            String pf = fid(P, ps.get(i)), sf = fid(S, ss.get(j));
                            if (pf != null && sf != null) {
                                int[] v = votes.computeIfAbsent(pf, k -> new HashMap<>()).computeIfAbsent(sf, k -> new int[2]);
                                v[0]++;
                                if (ps.get(i).op() == 'P') v[1]++;
                            }
                            i++; j++;
                        } else if (L[i + 1][j] >= L[i][j + 1]) i++; else j++;
                    }
                }
            }
        }
    }

    static Map<String, List<String>> byNameArity(Cls c) {
        Map<String, List<String>> r = new HashMap<>();
        for (String k : c.methods.keySet()) r.computeIfAbsent(nameArity(k), q -> new ArrayList<>()).add(k);
        return r;
    }

    static String nameArity(String nameDesc) {
        int p = nameDesc.indexOf('(');
        return nameDesc.substring(0, p) + "/" + Type.getArgumentTypes(nameDesc.substring(p)).length;
    }

    /** 짝 이름 정규화: 서버 블록 엔티티는 NBT 읽기를 load(태그) 한 곳에 둔다 — Paper loadAdditional(태그, 조회) 의 짝(2026-12-19). */
    static String pairName(String nameArity) { return nameArity.equals("loadAdditional/2") ? "load/1" : nameArity; }

    static String fid(Map<String, Cls> m, Acc x) {
        String d = decl(m, x.owner(), x.name());
        return d == null ? null : d + "." + x.name();
    }

    static boolean match(Acc p, Acc s) {
        if (p.op() != s.op()) return false;
        String pd = p.desc(), sd = s.desc();
        char a = pd.charAt(0), b = sd.charAt(0);
        if ("ZBCSIJFD".indexOf(a) >= 0 || "ZBCSIJFD".indexOf(b) >= 0) return a == b;
        if (a == '[' || b == '[') return a == b;
        String pt = pd.substring(1, pd.length() - 1), st = sd.substring(1, sd.length() - 1);
        if (pt.startsWith("java/") || st.startsWith("java/")) return pt.equals(st);
        Set<String> sp = paperOf.get(st);
        return (sp != null && sp.contains(pt)) || simple(pt).equals(simple(st));
    }

    static String simple(String n) { return n.substring(Math.max(n.lastIndexOf('/'), n.lastIndexOf('$')) + 1); }

    // ───────────────────────── 증명 ─────────────────────────

    static final Set<String> VALUE = Set.of("Z", "B", "C", "S", "I", "J", "F", "D", "Ljava/util/UUID;");

    /** {결과("증명"|"못함"), 근거 또는 이유, 쓰기 허용("w"|"")} */
    static String[] prove(String nms, String fname, String desc, String alias, boolean write) {
        // 블록 엔티티(2026-12-19): 서버 block/entity 패키지 클래스를 넓은 규칙(상위 선언 포함·엔티티 하위 검사 없음)으로 증명한다
        if (nms.startsWith("net/minecraft/world/level/block/entity/"))
            return core(nms, fname, desc, "org/domi/furnace/server/block/entity/" + (alias.isEmpty() ? simple(nms) : alias), write, true);
        return core(nms, fname, desc, SERVER_ENTITY + (alias.isEmpty() ? simple(nms) : alias), write, false);
    }

    /**
     * 증명 본체. wide=false 는 기존 범위(서버 엔티티 최상위 클래스가 직접 선언한 원시형·UUID·열거형).
     * wide=true 는 같은 관문 0·1 을 그대로 두고 범위만 넓힌다(12-16): 서버 클래스는 어느 패키지든 상관없고(@VanillaPort 짝은 그대로 요구),
     * Paper·서버 클래스가 안쪽 클래스여도 되며, 서버 필드를 상위 클래스가 선언해도 되고, 문자열도 값으로 본다(불변 값 — 원시형과 같이 형식이 같아야 함).
     */
    static String[] core(String nms, String fname, String desc, String sn0, boolean write, boolean wide) {
        Cls pc = P.get(nms);
        if (pc == null) return no("Paper 클래스 없음");
        if (!wide && nms.indexOf('$') >= 0) return no("안쪽 클래스(=> server 는 최상위 엔티티 클래스만)");
        int[] pa = pc.fields.get(fname);
        if (pa == null) return no("Paper 필드 없음(그 클래스가 선언하지 않음)");
        String pd = pc.fieldDesc.get(fname);
        if (!desc.isEmpty() && !desc.equals(pd)) return no("서술자 다름 " + desc + " / Paper " + pd);
        if ((pa[0] & Opcodes.ACC_STATIC) != 0) return no("정적 필드");
        if (!VALUE.contains(pd) && !isEnum(P, pd) && !(wide && pd.equals("Ljava/lang/String;"))) return no("원시형·UUID·열거형 아님(" + pd + ") — kind 변환이 필요한 필드");
        String sn = sn0;
        Cls sc = S.get(sn);
        if (sc == null) return no((wide ? "서버 클래스 없음 " : "서버 엔티티 클래스 없음 ") + sn);
        if (!wide && !isServerEntity(sn)) return no("서버 " + simple(sn) + " 은 엔티티가 아님(=> server 는 서버 Entity 하위만)");
        if (!paperOf.getOrDefault(sn, Set.of()).contains(nms)) return no("서버 " + simple(sn) + " 이 " + simple(nms) + " 을 이식하지 않음(@VanillaPort)");
        if (wide) {
            String dn = decl(S, sn, fname);   // 상위 클래스가 선언한 필드도 같은 필드로 본다(정렬·쓰기 표는 이미 decl 로 센다)
            if (dn == null) return no("서버 " + simple(sn) + " 이(상위 포함) " + fname + " 을 선언하지 않음");
            sn = dn;
            sc = S.get(sn);
        }
        int[] sa = sc.fields.get(fname);
        if (sa == null) return no("서버 " + simple(sn) + " 이 " + fname + " 을 선언하지 않음");
        if ((sa[0] & Opcodes.ACC_STATIC) != 0) return no("서버 필드가 정적");
        String sd = sc.fieldDesc.get(fname);
        if (isEnum(P, pd)) {
            if (!isEnum(S, sd)) return no("Paper 는 열거형인데 서버 " + sd + " 는 아님");
            if (!P.get(pd.substring(1, pd.length() - 1)).enumConsts.equals(S.get(sd.substring(1, sd.length() - 1)).enumConsts)) {
                return no("열거형 상수 이름·순서가 다름 Paper " + pd + " / 서버 " + sd);
            }
        } else if (!sd.equals(pd)) return no("형식 다름 Paper " + pd + " / 서버 " + sd);
        boolean pFinal = (pa[0] & Opcodes.ACC_FINAL) != 0, sFinal = (sa[0] & Opcodes.ACC_FINAL) != 0;
        if (write && (pFinal || sFinal)) return no("쓰기 줄인데 final(Paper " + pFinal + ", 서버 " + sFinal + ")");
        String pf = nms + "." + fname, sf = sn + "." + fname;
        for (Cls c : P.values()) if (c.handles.contains(pf)) return no("Paper 에 필드 핸들 있음(" + c.name + ")");
        boolean paperOnly = vanillaFields != null && !vanillaFields.contains(pf);

        // 정렬: 다른 서버 필드를 가리키면 못함
        Map<String, int[]> v = votes.getOrDefault(pf, Map.of());
        int mine = v.containsKey(sf) ? v.get(sf)[0] : 0, other = 0;
        String otherName = null;
        for (var e : v.entrySet()) if (!e.getKey().equals(sf) && e.getValue()[0] > other) { other = e.getValue()[0]; otherName = e.getKey(); }
        if (other > 0 && other * 2 >= mine) return no("바이트코드 정렬이 다른 서버 필드도 가리킴: " + otherName + " " + other + "표 / 짝 " + mine + "표");

        // 쓰기 닫힘
        Map<String, List<String>> wp = writers(P, pf), ws = writers(S, sf);
        Set<String> usedS = new HashSet<>();
        int pairs = 0;
        for (var e : wp.entrySet()) {
            String m = e.getKey();
            String owner = m.substring(0, m.indexOf('#')), md = m.substring(m.indexOf('#') + 1);
            String hit = null;
            for (String s : ws.keySet()) {
                String so = s.substring(0, s.indexOf('#'));
                if (!paperOf.getOrDefault(so, Set.of()).contains(owner)) continue;
                if (!pairName(nameArity(s.substring(s.indexOf('#') + 1))).equals(pairName(nameArity(md)))) continue;
                if (hit != null) return no("서버 짝 쓰기 메서드가 둘 이상: " + m);
                hit = s;
            }
            if (hit == null) return no("Paper 쓰기 " + simple(owner) + "#" + md.substring(0, md.indexOf('(')) + " 의 서버 짝이 그 필드를 안 씀");
            List<String> a = new ArrayList<>(e.getValue()), b = new ArrayList<>(ws.get(hit));
            Collections.sort(a); Collections.sort(b);
            if (!a.equals(b)) return no("쓰는 값 다름 " + simple(owner) + "#" + md.substring(0, md.indexOf('(')) + " Paper " + a + " / 서버 " + b);
            usedS.add(hit);
            pairs++;
        }
        for (String s : ws.keySet()) if (!usedS.contains(s)) return no("서버만 쓰는 곳 " + simple(s.substring(0, s.indexOf('#'))) + "#" + s.substring(s.indexOf('#') + 1, s.indexOf('(')));
        // 처음 값: 생성자가 넣는 상수 모음
        List<String> ci = ctorWrites(P, pc, pf), cs = ctorWrites(S, sc, sf);
        if (!ci.equals(cs)) return no("생성자가 넣는 값 다름 Paper " + ci + " / 서버 " + cs);
        if (mine == 0 && pairs == 0) return no("증거 없음(정렬 표도 쓰기 짝도 없음)");
        String why = "정렬 " + mine + "표, 쓰기 짝 " + pairs + ", 처음 값 " + (ci.isEmpty() ? "기본값" : ci) + (paperOnly ? ", Paper 전용 필드(같은 이름)" : "");
        return new String[] {"증명", why, (!pFinal && !sFinal) ? "w" : ""};
    }

    static boolean isServerEntity(String sn) {
        Cls c = S.get(sn);
        for (int g = 0; c != null && g < 32; g++) {
            if (c.name.equals(SERVER_ENTITY + "Entity")) return true;
            c = S.get(c.sup);
        }
        return false;
    }

    /** 서술자가 그 클래스 모음의 열거형인가. */
    static boolean isEnum(Map<String, Cls> m, String desc) {
        if (desc == null || !desc.startsWith("L")) return false;
        Cls c = m.get(desc.substring(1, desc.length() - 1));
        return c != null && (c.access & Opcodes.ACC_ENUM) != 0;
    }

    static String[] no(String why) { return new String[] {"못함", why, ""}; }

    /** 생성자 밖에서 그 필드를 쓰는 메서드 → 쓰는 상수 목록. */
    static Map<String, List<String>> writers(Map<String, Cls> m, String field) {
        Map<String, List<String>> r = new TreeMap<>();
        for (Cls c : m.values()) for (var me : c.methods.entrySet()) {
            if (me.getKey().startsWith("<init>")) continue;
            for (Acc x : me.getValue()) if (x.op() == 'P' && field.equals(fid(m, x))) r.computeIfAbsent(c.name + "#" + me.getKey(), k -> new ArrayList<>()).add(x.cst());
        }
        return r;
    }

    /** 그 클래스 생성자들이 그 필드에 넣는 상수(정렬). 생성자가 여럿이면 모두 같은 모음이어야 한다 — 다르면 표시값. */
    static List<String> ctorWrites(Map<String, Cls> m, Cls c, String field) {
        Set<List<String>> seen = new HashSet<>();
        for (var me : c.methods.entrySet()) {
            if (!me.getKey().startsWith("<init>")) continue;
            List<String> w = new ArrayList<>();
            boolean delegates = false;
            for (Acc x : me.getValue()) if (x.op() == 'P' && field.equals(fid(m, x))) w.add(x.cst());
            Collections.sort(w);
            seen.add(w);
        }
        if (seen.size() <= 1) return seen.isEmpty() ? List.of() : seen.iterator().next();
        // 생성자마다 다르다(this(...) 로 넘기는 생성자는 빈 모음) — 빈 것을 빼고 하나로 모이면 그 값
        seen.remove(List.of());
        return seen.size() == 1 ? seen.iterator().next() : List.of("생성자마다 다름" + seen);
    }

    /** wide: 서버 클래스가 @VanillaPort 로 이식한 Paper 클래스(안쪽 포함)의 인스턴스 필드 중 값 형식(원시형·UUID·문자열·열거형)이고 서버 클래스가(상위 포함) 같은 이름으로 선언한 것. {NMS, 필드, 서술자, 서버 클래스} */
    static List<String[]> wideCandidates() {
        List<String[]> r = new ArrayList<>();
        for (var e : paperOf.entrySet()) {
            String sn = e.getKey();
            if (S.get(sn) == null) continue;
            for (String nms : e.getValue()) {
                Cls pc = P.get(nms);
                if (pc == null) continue;
                for (String f : new TreeSet<>(pc.fields.keySet())) {
                    String d = pc.fieldDesc.get(f);
                    if ((pc.fields.get(f)[0] & Opcodes.ACC_STATIC) != 0 || !(VALUE.contains(d) || d.equals("Ljava/lang/String;") || isEnum(P, d)) || decl(S, sn, f) == null) continue;
                    r.add(new String[] {nms, f, d, sn});
                }
            }
        }
        r.sort(Comparator.comparing((String[] x) -> x[0]).thenComparing(x -> x[1]).thenComparing(x -> x[3]));
        return r;
    }

    /** suggest: 서버 엔티티 클래스가 이식한 최상위 Paper 클래스의 원시형·UUID 인스턴스 필드 중 서버 클래스가 같은 이름으로 선언한 것. {NMS, 필드, 서술자, 별칭} */
    static List<String[]> candidates() {
        List<String[]> r = new ArrayList<>();
        for (var e : paperOf.entrySet()) {
            String sn = e.getKey();
            if (!sn.startsWith(SERVER_ENTITY) || sn.indexOf('$') >= 0 || sn.substring(SERVER_ENTITY.length()).contains("/")) continue;
            Cls sc = S.get(sn);
            if (sc == null) continue;
            for (String nms : e.getValue()) {
                Cls pc = P.get(nms);
                if (pc == null || nms.indexOf('$') >= 0) continue;
                String alias = simple(nms).equals(simple(sn)) ? "" : simple(sn);
                for (String f : new TreeSet<>(pc.fields.keySet())) {
                    String d = pc.fieldDesc.get(f);
                    if ((pc.fields.get(f)[0] & Opcodes.ACC_STATIC) != 0 || !(VALUE.contains(d) || isEnum(P, d)) || !sc.fields.containsKey(f)) continue;
                    r.add(new String[] {nms, f, d, alias});
                }
            }
        }
        r.sort(Comparator.comparing((String[] x) -> x[0]).thenComparing(x -> x[1]));
        return r;
    }
}
