// 짝 카드: G4 서버 이식 짝(LinkG4Ports)마다 바닐라·서버 바이트코드 요약, 차이, 필요한 받는 틀(kind), 플러그인 호출 수, 판정을 한 장에 모은다.
// 클래스 하나에 파일 하나(cards/<영역>/<클래스>.md) + 전체 표(cards/queue.tsv, 호출 수 순) + 틀 수요표(cards/INDEX.md).
// 카드는 "어디를 읽을지"만 알려 준다. 채택은 지금처럼 정답기(바닐라 대조 시험)가 최종이다 — "차이 없음"은 증명이 아니다.
// 이름 든 결과(Mojang 이름)는 build/reports/link-infer/cards/ 에만 쓴다(커밋·배포 금지, G4 목록과 같은 취급). 디컴파일 소스는 넣지 않는다(이름·숫자 요약만).
package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

final class LinkG4Cards {
    /** 카드 문구(한글) — 소스에 한글 문자열을 두지 않으려고 cards-ko.properties 에서 읽는다(LangBundlesTest 규칙). */
    static final class T {
        static final java.util.Properties P = new java.util.Properties();

        static {
            try (java.io.Reader r = new java.io.InputStreamReader(LinkG4Cards.class.getResourceAsStream("cards-ko.properties"), StandardCharsets.UTF_8)) {
                P.load(r);
            } catch (IOException | NullPointerException e) {
                throw new IllegalStateException("cards-ko.properties not readable", e);
            }
        }

        static String t(String key) { return P.getProperty(key); }
    }

    enum Verdict {
        READY(T.t("k000")), CHECK(T.t("k001")), FIX(T.t("k002")), WAIT(T.t("k003")), DONE(T.t("k004")), FILL(T.t("k005"));
        final String label;

        Verdict(String label) { this.label = label; }
    }

    /** 메서드 한 개의 상세 요약(순서 있음). */
    static final class Detail {
        int insns, branches;
        final List<String> calls = new ArrayList<>();      // "Owner.name" 순서대로, java/ 제외
        final List<String> randoms = new ArrayList<>();    // 난수 호출 순서
        final Set<String> fieldReads = new LinkedHashSet<>(), fieldWrites = new LinkedHashSet<>();
        final List<Object> consts = new ArrayList<>();
    }

    record Card(LinkG4Ports.Pair pair, LinkInfer.Shell shell, String area, String cls, Detail vanilla, Detail server, List<String> argKinds, String retKind,
            String recvKind, Set<String> missing, int calls, Verdict verdict, List<String> strong, List<String> weak, List<String> notes) {
        double score() { return pair == null ? 0 : pair.score(); }
    }

    static final Set<String> LEVEL_TYPES = Set.of(
            "net/minecraft/world/level/Level", "net/minecraft/server/level/ServerLevel", "net/minecraft/world/level/LevelAccessor",
            "net/minecraft/world/level/LevelReader", "net/minecraft/world/level/BlockGetter", "net/minecraft/world/level/WorldGenLevel",
            "net/minecraft/world/level/ServerLevelAccessor", "net/minecraft/world/level/CommonLevelAccessor", "net/minecraft/world/level/LevelWriter",
            "net/minecraft/world/level/SignalGetter", "net/minecraft/world/level/LevelSimulatedReader");
    static final Map<String, String> KNOWN = Map.of(
            "net/minecraft/world/level/block/state/BlockState", "state", "net/minecraft/core/BlockPos", "pos",
            "net/minecraft/util/RandomSource", "random", "net/minecraft/world/item/ItemStack", "item",
            "net/minecraft/world/level/block/Block", "block");
    /** 서버에서 늘 거짓·무의미해 차이로 세지 않는 이름. */
    static final Set<String> IGNORABLE = Set.of("isclientside", "level", "getlevel", "getx", "gety", "getz", "random", "getrandom");
    /** 난수를 안쪽에서 부르는 바닐라 도우미 — 서버가 풀어 쓰면 난수 호출 이름이 달라 보인다(값·순서는 같다). */
    static final Set<String> RANDOM_HELPERS = Set.of("randombetween", "nextint", "nextfloat", "nextdouble", "randomelement",
            "rangeuniform", "sample", "randombetweeninclusive", "normal");
    /** 클라이언트 전용(보간·애니메이션) 필드 이름 — 서버에서 관측되지 않는다. */
    static final Set<String> CLIENT_ONLY_FIELDS = Set.of("squish", "targetSquish", "interestedAngle", "flapSpeed", "flyDist", "nextFlap");
    static final Pattern CLASS_LINE = Pattern.compile("^class\\s+(\\S+)\\s*=.*");
    static final Pattern MEMBER_LINE = Pattern.compile("^\\s+(static\\s+)?(\\S+?)\\s*->.*");

    final LinkG4Ports g4;
    final ZipFile vanilla;
    final Map<String, Map<String, Detail>> vcache = new HashMap<>(), scache = new HashMap<>();
    final Map<String, Set<String>> portClasses = new HashMap<>();   // NMS 내부 이름 → 이미 있는 멤버(이름+서술자)
    final Map<String, Integer> pluginCalls = new HashMap<>();       // 소유#이름서술자 → 플러그인 수
    final List<Card> cards = new ArrayList<>();

    LinkG4Cards(LinkG4Ports g4, ZipFile vanilla, Path portsDir, Path auditTsv) throws IOException {
        this.g4 = g4;
        this.vanilla = vanilla;
        readPorts(portsDir);
        readCalls(auditTsv);
    }

    /** ports-<판>/*.ports 의 머리줄(받는 틀이 있는 NMS 클래스)과 이미 쓴 멤버. */
    void readPorts(Path dir) throws IOException {
        if (dir == null || !Files.isDirectory(dir)) return;
        List<Path> files;
        try (Stream<Path> s = Files.list(dir)) {
            files = s.filter(p -> p.toString().endsWith(".ports")).sorted().toList();
        }
        for (Path f : files) {
            Set<String> cur = null;
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                Matcher c = CLASS_LINE.matcher(line);
                if (c.matches()) {
                    cur = portClasses.computeIfAbsent(c.group(1).replace('.', '/'), k -> new HashSet<>());
                    continue;
                }
                Matcher m = MEMBER_LINE.matcher(line);
                if (cur != null && m.matches() && !line.strip().startsWith("#")) cur.add(m.group(2));
            }
        }
    }

    /** nmsShimAudit 의 .tsv(분류 종류 소유 이름 서술자 shim서명 플러그인수 jar). 없으면 호출 수 0. */
    void readCalls(Path tsv) throws IOException {
        if (tsv == null || !Files.isRegularFile(tsv)) return;
        for (String line : Files.readAllLines(tsv, StandardCharsets.UTF_8)) {
            String[] c = line.split("\t", -1);
            if (c.length < 7 || c[0].equals(T.t("k006"))) continue;
            try {
                pluginCalls.merge(c[2].replace('.', '/') + "#" + c[3] + c[4], Integer.parseInt(c[6].strip()), Math::max);
            } catch (NumberFormatException ignored) {
                // 머리줄·깨진 줄
            }
        }
    }

    void run() {
        for (LinkG4Ports.Pair p : g4.pairs) {
            LinkInfer.Shell m = p.m();
            Detail v = detail(vcache, m.owner(), LinkG4Ports.bytes(vanilla, m.owner()), m.name() + m.desc());
            Detail s = detail(scache, p.server(), g4.serverBytes(p.server()), p.target().name + p.target().desc);
            if (v == null || s == null) continue;
            cards.add(build(m, p, v, s));
        }
        // 서버에 같은 일을 하는 메서드가 없는(짝 없음·애매) 멤버 — 바닐라 식으로 서버를 채울 후보
        for (LinkInfer.Shell m : g4.unpaired) {
            Detail v = detail(vcache, m.owner(), LinkG4Ports.bytes(vanilla, m.owner()), m.name() + m.desc());
            if (v != null) cards.add(build(m, null, v, null));
        }
    }

    static Detail detail(Map<String, Map<String, Detail>> cache, String owner, byte[] bytes, String key) {
        return cache.computeIfAbsent(owner, o -> details(bytes)).get(key);
    }

    static String simple(String internal) {
        String s = internal.substring(internal.lastIndexOf('/') + 1);
        return s.substring(s.lastIndexOf('$') + 1);
    }

    static Map<String, Detail> details(byte[] b) {
        Map<String, Detail> out = new HashMap<>();
        if (b == null) return out;
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                if (name.startsWith("<") || (access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) != 0) return null;
                Detail d = new Detail();
                out.put(name + desc, d);
                return new MethodVisitor(Opcodes.ASM9) {
                    // isClientSide 가 참일 때만 도는 분기(클라이언트 전용)는 서버가 비워 두는 게 맞으니 요약에서 뺀다.
                    // `if (level.isClientSide) {…}` 는 IFEQ 로 컴파일되어 빠뜨릴 구간이 다음 레이블까지다.
                    Label skipUntil;
                    boolean armed;

                    boolean skip() {
                        armed = false;
                        return skipUntil != null;
                    }

                    @Override
                    public void visitLabel(Label l) {
                        if (l == skipUntil) skipUntil = null;
                    }

                    @Override public void visitInsn(int op) { if (skip()) return; d.insns++; }

                    @Override
                    public void visitIntInsn(int op, int v) {
                        if (skip()) return;
                        d.insns++;
                        if (op != Opcodes.NEWARRAY) d.consts.add(v);
                    }

                    @Override public void visitVarInsn(int op, int v) { if (skip()) return; d.insns++; }
                    @Override public void visitTypeInsn(int op, String t) { if (skip()) return; d.insns++; }

                    @Override
                    public void visitFieldInsn(int op, String o, String n, String dd) {
                        if (skip()) return;
                        if (op == Opcodes.GETFIELD && n.equals("isClientSide")) { armed = true; return; }
                        d.insns++;
                        if (o.startsWith("java/")) return;
                        String f = simple(o) + "." + n;
                        if (op == Opcodes.GETFIELD || op == Opcodes.GETSTATIC) d.fieldReads.add(f);
                        else d.fieldWrites.add(f);
                    }

                    @Override
                    public void visitMethodInsn(int op, String o, String n, String dd, boolean itf) {
                        if (skip()) return;
                        d.insns++;
                        if (LinkG4Ports.RANDOM.contains(n)) d.randoms.add(n);
                        if (!o.startsWith("java/") && !n.startsWith("<")) d.calls.add(simple(o) + "." + n);
                    }

                    @Override
                    public void visitJumpInsn(int op, Label l) {
                        boolean wasArmed = armed;
                        if (skip()) return;
                        if (wasArmed && op == Opcodes.IFEQ) { skipUntil = l; return; }
                        d.insns++;
                        if (op != Opcodes.GOTO) d.branches++;
                    }

                    @Override
                    public void visitLdcInsn(Object v) {
                        if (skip()) return;
                        d.insns++;
                        if (v instanceof Number || v instanceof String) d.consts.add(v instanceof Float x ? (Object) x.doubleValue() : v);
                    }

                    @Override public void visitIincInsn(int v, int inc) { if (skip()) return; d.insns++; }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return out;
    }

    static String last(String qualified) { return qualified.substring(qualified.lastIndexOf('.') + 1); }

    static String norm(String s) { return s.toLowerCase(Locale.ROOT).replaceFirst("^(get|is|has)", ""); }

    /** 이 NMS 형식을 서버 다리가 받을 수 있나: 받으면 kind 이름, 아니면 null. */
    static String kindOf(Type t) {
        if (t.getSort() == Type.VOID) return "void";
        if (t.getSort() != Type.OBJECT) return t.getSort() == Type.ARRAY ? null : "prim";
        String n = t.getInternalName();
        if (n.equals("java/lang/String")) return "string";
        if (n.equals("java/util/UUID")) return "uuid";
        if (LEVEL_TYPES.contains(n)) return "level";
        return KNOWN.get(n);
    }

    String receiverKind(String owner) {
        for (String c = owner; c != null; c = superOf(c)) {
            if (portClasses.containsKey(c)) return c.equals(owner) ? T.t("k007") : T.t("k008") + simple(c) + T.t("k009");
        }
        return null;
    }

    final Map<String, String> supers = new HashMap<>();

    String superOf(String c) {
        String r = supers.computeIfAbsent(c, k -> {
            byte[] b = LinkG4Ports.bytes(vanilla, k);
            if (b == null) return "";
            String sup = new ClassReader(b).getSuperName();
            return sup == null || sup.equals("java/lang/Object") ? "" : sup;
        });
        return r.isEmpty() ? null : r;
    }

    static boolean clientOnlyField(String f) {
        String n = last(f);
        return f.startsWith("Vec3.") || CLIENT_ONLY_FIELDS.contains(n) || n.matches("o[A-Z]\\w*") || n.contains("Anim");
    }

    void diff(LinkInfer.Shell m, LinkG4Ports.Pair p, Detail v, Detail s, List<String> strong, List<String> weak, List<String> notes) {
        if (!v.randoms.equals(s.randoms)) {
            String msg = T.t("k010") + v.randoms + T.t("k011") + s.randoms;
            boolean helper = v.calls.stream().anyMatch(c -> RANDOM_HELPERS.contains(norm(last(c))));
            if (helper) weak.add(msg + " (바닐라가 난수 도우미를 부름 — 서버가 풀어 쓴 같은 호출인지 확인)");
            else strong.add(msg);
        }
        Set<String> sConst = new HashSet<>();
        s.consts.forEach(c -> sConst.add(String.valueOf(c)));
        List<String> vOnlyConst = new ArrayList<>();
        for (Object c : new LinkedHashSet<>(v.consts)) if (!sConst.contains(String.valueOf(c))) vOnlyConst.add(String.valueOf(c));
        // 프로파일러 구간 이름("goatBrain", "mob tick" …)은 서버 결과에 영향이 없다.
        if (v.calls.stream().anyMatch(c -> c.startsWith("ProfilerFiller."))) vOnlyConst.removeIf(c -> c.matches("[a-z][A-Za-z0-9 ]*"));
        if (!vOnlyConst.isEmpty()) strong.add(T.t("k012") + vOnlyConst);
        Set<String> sFields = new HashSet<>();
        s.fieldReads.forEach(f -> sFields.add(norm(last(f))));
        s.fieldWrites.forEach(f -> sFields.add(norm(last(f))));
        List<String> vOnlyFields = new ArrayList<>();
        List<String> vOnlyConstRefs = new ArrayList<>();   // 바닐라 static final 상수 이름(ALL_CAPS) — 서버는 값을 직접 쓰기도 해서 약한 차이로만 센다
        for (String f : v.fieldReads) {
            if (sFields.contains(norm(last(f))) || IGNORABLE.contains(norm(last(f))) || clientOnlyField(f)) continue;
            if (last(f).matches("[A-Z][A-Z0-9_]*")) vOnlyConstRefs.add(f);
            else vOnlyFields.add(T.t("k013") + f);
        }
        for (String f : v.fieldWrites) if (!sFields.contains(norm(last(f))) && !IGNORABLE.contains(norm(last(f))) && !clientOnlyField(f)) vOnlyFields.add(T.t("k014") + f);
        if (!vOnlyConstRefs.isEmpty()) weak.add(T.t("k015") + vOnlyConstRefs + T.t("k016"));
        if (!vOnlyFields.isEmpty()) strong.add(T.t("k017") + vOnlyFields + T.t("k018"));
        Set<String> sCalls = new HashSet<>();
        s.calls.forEach(c -> sCalls.add(norm(last(c))));
        s.fieldReads.forEach(f -> sCalls.add(norm(last(f))));
        List<String> vOnlyCalls = new ArrayList<>();
        for (String c : new LinkedHashSet<>(v.calls)) if (!sCalls.contains(norm(last(c))) && !IGNORABLE.contains(norm(last(c)))) vOnlyCalls.add(c);
        if (!vOnlyCalls.isEmpty()) weak.add(T.t("k019") + vOnlyCalls);
        Set<String> vCalls = new HashSet<>();
        v.calls.forEach(c -> vCalls.add(norm(last(c))));
        v.fieldReads.forEach(f -> vCalls.add(norm(last(f))));
        List<String> sOnlyCalls = new ArrayList<>();
        for (String c : new LinkedHashSet<>(s.calls)) if (!vCalls.contains(norm(last(c))) && !IGNORABLE.contains(norm(last(c)))) sOnlyCalls.add(c);
        if (!sOnlyCalls.isEmpty()) weak.add(T.t("k020") + sOnlyCalls);
        if (v.branches != s.branches) weak.add(T.t("k021") + v.branches + " / " + s.branches);
        if (p.why().contains("ARITY DIFFERS")) weak.add(T.t("k022"));
        if (!LinkG2Census.norm(m.name()).equals(LinkG2Census.norm(p.target().name))) weak.add(T.t("k023") + m.name() + " ↔ " + p.target().name + T.t("k024"));
        if (p.score() < 8) notes.add(T.t("k025") + String.format(Locale.ROOT, "%.1f", p.score()) + T.t("k026"));
    }

    Card build(LinkInfer.Shell m, LinkG4Ports.Pair p, Detail v, Detail s) {
        Set<String> missing = new TreeSet<>();
        List<String> argKinds = new ArrayList<>();
        for (Type a : Type.getArgumentTypes(m.desc())) {
            String k = kindOf(a);
            argKinds.add(k != null ? k : T.t("k027") + simple(a.getInternalName()) + ")");
            if (k == null) missing.add(a.getSort() == Type.ARRAY ? T.t("k028") : simple(a.getInternalName()));
        }
        Type rt = Type.getReturnType(m.desc());
        String rk = kindOf(rt);
        if (rk == null) missing.add(rt.getSort() == Type.ARRAY ? T.t("k029") : simple(rt.getInternalName()));
        String retKind = rk != null ? rk : T.t("k030") + simple(rt.getInternalName()) + ")";
        boolean isStatic = (m.access() & Opcodes.ACC_STATIC) != 0;
        String recv;
        if (isStatic) recv = T.t("k031");
        else {
            String r = receiverKind(m.owner());
            recv = r != null ? r : T.t("k032") + simple(m.owner()) + ")";
            if (r == null) missing.add(T.t("k033") + simple(m.owner()));
        }
        // 차이
        List<String> strong = new ArrayList<>(), weak = new ArrayList<>(), notes = new ArrayList<>();
        if (p != null) diff(m, p, v, s, strong, weak, notes);
        else notes.add(T.t("k034"));

        int calls = pluginCalls.getOrDefault(m.owner() + "#" + m.name() + m.desc(), 0);
        Verdict verdict;
        Set<String> done = portClasses.get(m.owner());
        if (done != null && done.contains(m.name() + m.desc())) verdict = Verdict.DONE;
        else if (!missing.isEmpty()) verdict = Verdict.WAIT;
        else if (p == null) verdict = Verdict.FILL;
        else if (!strong.isEmpty()) verdict = Verdict.FIX;
        else if (!weak.isEmpty() || !notes.isEmpty()) verdict = Verdict.CHECK;
        else verdict = Verdict.READY;
        return new Card(p, m, LinkInfer.area(g4.areas, m.owner()), simple(m.owner()), v, s, argKinds, retKind, recv, missing, calls, verdict, strong, weak, notes);
    }

    static String list(Detail d) {
        return T.t("k035") + d.insns + T.t("k036") + d.branches + T.t("k037") + d.randoms.size();
    }

    static String clip(Object o, int max) {
        String s = String.valueOf(o);
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    void write(Path out) throws IOException {
        Path dir = out.resolve("cards");
        Files.createDirectories(dir);
        Map<String, Map<String, List<Card>>> byClass = new TreeMap<>();
        for (Card c : cards) byClass.computeIfAbsent(c.area(), k -> new TreeMap<>()).computeIfAbsent(c.shell().owner(), k -> new ArrayList<>()).add(c);
        Map<String, int[]> demand = new TreeMap<>();   // 틀 이름 → {짝 수, 플러그인 호출 합}
        Map<Verdict, Integer> total = new LinkedHashMap<>();
        for (Verdict v : Verdict.values()) total.put(v, 0);
        StringBuilder queue = new StringBuilder(T.t("k038"));
        List<Card> all = new ArrayList<>(cards);
        all.sort(Comparator.comparingInt((Card c) -> -c.calls()).thenComparingDouble(c -> -c.score()));
        for (Card c : all) {
            total.merge(c.verdict(), 1, Integer::sum);
            if (c.verdict() == Verdict.WAIT) for (String k : c.missing()) {
                int[] d = demand.computeIfAbsent(k, x -> new int[2]);
                d[0]++;
                d[1] += c.calls();
            }
            queue.append(c.verdict().label).append('\t').append(c.calls()).append('\t').append(String.format(Locale.ROOT, "%.1f", c.score())).append('\t')
                    .append(c.area()).append('\t').append(c.shell().owner().replace('/', '.')).append('\t').append(c.shell().name()).append(c.shell().desc()).append('\t')
                    .append(c.pair() == null ? "-" : c.pair().server().replace('/', '.') + "#" + c.pair().target().name + c.pair().target().desc).append('\t')
                    .append(String.join(",", c.missing())).append('\n');
        }
        Files.writeString(dir.resolve("queue.tsv"), queue.toString(), StandardCharsets.UTF_8);

        StringBuilder idx = new StringBuilder(T.t("k039"))
                .append(T.t("k040"))
                .append(T.t("k041"))
                .append(T.t("k042"))
                .append(T.t("k043"));
        total.forEach((k, v) -> idx.append("| ").append(k.label).append(" | ").append(v).append(" |\n"));
        idx.append(T.t("k044"));
        demand.entrySet().stream().sorted((a, b) -> b.getValue()[0] - a.getValue()[0]).limit(60)
                .forEach(e -> idx.append("| ").append(e.getKey()).append(" | ").append(e.getValue()[0]).append(" | ").append(e.getValue()[1]).append(" |\n"));
        idx.append(T.t("k045"));
        record Row(String area, String cls, int[] n, int calls) {}
        List<Row> rows = new ArrayList<>();

        for (Map.Entry<String, Map<String, List<Card>>> ae : byClass.entrySet()) {
            Path adir = dir.resolve(ae.getKey());
            Files.createDirectories(adir);
            for (Map.Entry<String, List<Card>> ce : ae.getValue().entrySet()) {
                List<Card> cs = ce.getValue();
                cs.sort(Comparator.comparingInt((Card c) -> -c.calls()).thenComparingDouble(c -> -c.score()));
                int[] n = new int[5];
                int calls = 0;
                StringBuilder sb = new StringBuilder(T.t("k046")).append(ce.getKey().replace('/', '.')).append(T.t("k047"))
                        .append(cs.stream().filter(x -> x.pair() != null).map(x -> x.pair().server().replace('/', '.')).findFirst().orElse(T.t("k048"))).append(T.t("k049")).append(cs.size()).append(T.t("k050"));
                for (Card c : cs) {
                    calls += c.calls();
                    if (c.verdict() == Verdict.FILL) n[4]++;
                    else if (c.verdict().ordinal() < 4) n[c.verdict().ordinal()]++;
                    LinkG4Ports.Pair p = c.pair();
                    sb.append("\n## `").append(c.shell().name()).append(c.shell().desc()).append("` — ").append(c.verdict().label).append("\n\n");
                    if (p != null) sb.append(T.t("k051")).append(p.target().name).append(p.target().desc).append(T.t("k052")).append(String.format(Locale.ROOT, "%.1f", p.score()))
                            .append(T.t("k053")).append(String.format(Locale.ROOT, "%.1f", p.second())).append("; ").append(p.why()).append(")\n");
                    sb.append(T.t("k054")).append(c.calls()).append("\n")
                            .append(T.t("k055")).append(list(c.vanilla())).append(T.t("k056")).append(clip(new LinkedHashSet<>(c.vanilla().calls), 300))
                            .append(T.t("k057")).append(clip(c.vanilla().fieldReads, 200)).append(T.t("k058")).append(clip(c.vanilla().fieldWrites, 200))
                            .append(T.t("k059")).append(clip(new LinkedHashSet<>(c.vanilla().consts), 200)).append(T.t("k060")).append(c.vanilla().randoms).append('\n');
                    if (c.server() != null) sb.append(T.t("k061")).append(list(c.server())).append(T.t("k062")).append(clip(new LinkedHashSet<>(c.server().calls), 300))
                            .append(T.t("k063")).append(clip(new LinkedHashSet<>(c.server().consts), 200)).append(T.t("k064")).append(c.server().randoms).append('\n');
                    sb.append(T.t("k065"));
                    if (c.strong().isEmpty() && c.weak().isEmpty()) sb.append(T.t("k066"));
                    else {
                        sb.append('\n');
                        for (String s : c.strong()) sb.append(T.t("k067")).append(s).append('\n');
                        for (String s : c.weak()) sb.append(T.t("k068")).append(s).append('\n');
                    }
                    for (String s : c.notes()) sb.append(T.t("k069")).append(s).append('\n');
                    sb.append(T.t("k070")).append(c.recvKind()).append(T.t("k071")).append(c.argKinds()).append(T.t("k072")).append(c.retKind())
                            .append(c.missing().isEmpty() ? "" : T.t("k073") + c.missing()).append('\n');
                }
                Files.writeString(adir.resolve(simple(ce.getKey()) + ".md"), sb.toString(), StandardCharsets.UTF_8);
                rows.add(new Row(ae.getKey(), ce.getKey().replace('/', '.'), n, calls));
            }
        }
        rows.sort((a, b) -> b.calls() != a.calls() ? b.calls() - a.calls() : (b.n()[0] + b.n()[1] + b.n()[4]) - (a.n()[0] + a.n()[1] + a.n()[4]));
        rows.stream().limit(40).forEach(r -> idx.append("| ").append(r.area()).append(" | ").append(simple(r.cls())).append(" | ").append(r.n()[0]).append(" | ")
                .append(r.n()[1]).append(" | ").append(r.n()[2]).append(" | ").append(r.n()[3]).append(" | ").append(r.n()[4]).append(" | ").append(r.calls()).append(" |\n"));
        Files.writeString(dir.resolve("INDEX.md"), idx.toString(), StandardCharsets.UTF_8);
        System.out.println("[link-infer] pair cards: " + cards.size() + " (" + total + ") -> " + dir);
    }
}
