// T-229·T-232: 연결 명세(src/shimspec/*.spec) 읽개. 사람이 쓰는 글이고 판과 무관하다 — 서술자·상속·플래그는 잠금 파일(shim-<판>.lock)이 서명표에서 채운다.
// 형식 전문: furnace-compat-paper/src/shimspec/README.md
package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class ShimSpec {

    /** 소유 검사 종류. 메서드 연결(->) 줄마다(손 몸통·빈 몸통 포함, 생성자 제외) 하나를 반드시 적는다. */
    enum Kind {
        /** 공유 상태 없음(값 계산). 검사 없음. */
        PURE("pure"),
        /** 어느 스레드든 읽어도 됨(불변·원자 값). 검사 없음. */
        READ_ANY("read=any"),
        /** 공개 스냅샷을 읽음(다른 스레드는 직전 틱 값). 검사 없음 — 대상이 스냅샷을 돌려준다. */
        READ_SNAPSHOT("read=snapshot"),
        /** 주인 스레드에서만 읽기. 몸통 첫 호출이 소유 규칙 클래스의 read(this, 이름) — 생성 몸통은 생성기가 넣고, 손 몸통은 빌드 시험이 본다. */
        READ_OWNER("read=owner"),
        /** 쓰기. 몸통 첫 호출이 소유 규칙 클래스의 write(this, 이름) — 생성 몸통은 생성기가 넣고, 손 몸통은 빌드 시험이 본다. */
        WRITE("write"),
        /**
         * 필드 리다이렉트(=&gt;) 줄 전용: 대상이 서버 쪽에서 스스로 소유 검사를 한다(이식 다리 생성 스텁 {@code <Area>Ports.…} — 설계
         * docs/roadmap/port-bridge-2026-11-27.md 7.2). 접근자에 호환 쪽 검사를 넣지 않는다. {@code write} 를 함께 적으면 쓰기도 같은 뜻.
         */
        PORT("port");

        final String token;

        Kind(String token) { this.token = token; }

        static Kind of(String token) {
            for (Kind k : values()) if (k.token.equals(token)) return k;
            return null;
        }

        boolean checked() { return this == READ_OWNER || this == WRITE; }
    }

    /** 몸통 종류. */
    enum Body {
        /** 선언만: 바닐라가 추상인 메서드(추상 선언), 초기값 없는 필드, 열거형 상수. */
        DECLARE,
        /** 정적 위임: 대상 클래스의 정적 메서드(인스턴스면 this 를 첫 인자로). */
        DELEGATE,
        /** 같은 클래스의 다른 메서드로(바닐라 별칭). */
        SELF,
        /** 손 조각(src/shims/java)이 몸통을 쓴다. 생성기는 아무것도 쓰지 않고 시험이 있는지 본다. */
        HAND,
        /** 핫 경로 맞춤 설계(설계 4.6) — 손 조각이 쓰고, 근거 설계 문서를 적는다. */
        FAST,
        /** 빈 몸통(void 메서드·생성자). read=owner·write 면 소유 검사만 있는 몸통. */
        EMPTY,
        /** 필드 초기값(자바 식). */
        VALUE,
        /**
         * 서버 엔티티 shim 의 자기 필드(2026-12-22, 설계 docs/compat/entity-kind-fields-2026-12-22.md): {@code 이름 => client [= 처음 값]}.
         * Paper 서버에서도 플러그인이 직접 쓰기 전까지 처음 값 그대로인 필드(클라이언트에서만 바뀌는 보간·애니메이션 칸)만 적는다. shim 객체가 값을 들고,
         * 이 필드를 쓰는 Paper 몸통은 그대로 복사된다({@code @NmsClientField}).
         */
        CLIENT,
        /**
         * 인스턴스 필드 리다이렉트(설계 shell-refs-and-field-redirect-2026-11-27 4장): {@code 이름 => 대상클래스.메서드 읽기검사 [write]}.
         * 생성 접근자(FieldRedirects)가 소유 검사 뒤 대상 정적 메서드 한 쌍({@code m(Decl)T}·{@code m(Decl,T)V})을 부른다. 연결기가 플러그인 바이트코드의
         * GETFIELD·PUTFIELD 를 그 접근자 호출로, 리플렉션 걸개가 {@code Field.get*·set*}·핸들을 접근자로 바꾼다. shim 에는 같은 모양의 거울 필드(값 없음, 신원뿐)를 둔다.
         */
        REDIRECT,
        /**
         * 상위 공통 연결(T-231): 바닐라가 추상인 메서드는 추상 그대로 두고, 이를 물려받는 생성 구체 클래스마다(스스로 잇지 않았으면)
         * 대상 정적 메서드로 위임하는 몸통을 만든다. 쓰기: {@code newBlockEntity -> @each(NmsBlockEntityClasses.newBlockEntity) read=any}.
         */
        EACH,
        /**
         * 엔티티 종류 표(E 줄)의 클래스마다 명세 없이 붙는 바닐라 생성자 {@code (EntityType, Level)}: 아직 월드에 없는 엔티티를 만든다
         * ({@code EntityType#create} 와 같은 객체 — 재료를 표지에 실어 생성기 전용 생성자로 넘긴다). 명세에 직접 쓰지 않는다.
         */
        FRESH
    }

    /** 엔티티 종류 클래스의 바닐라 생성자 서술자({@link Body#FRESH}). */
    static final String FRESH_CTOR_DESC = "(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V";
    /** 1.21.2 부터 배·뗏목의 생성자: 셋째 인자는 부서질 때 떨어뜨릴 아이템. */
    static final String FRESH_BOAT_CTOR_DESC = "(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;Ljava/util/function/Supplier;)V";

    /** 클래스가 스스로 선언한 생성자 가운데 FRESH 로 붙일 것의 서술자(없으면 null). declares: 생성자 서술자 → 선언했는지. */
    static String freshCtor(java.util.function.Predicate<String> declares) {
        return declares.test(FRESH_CTOR_DESC) ? FRESH_CTOR_DESC : declares.test(FRESH_BOAT_CTOR_DESC) ? FRESH_BOAT_CTOR_DESC : null;
    }

    /** 멤버 줄. desc 는 적힌 만큼(없으면 null, 메서드는 "(…)" 만 적어도 된다). write 는 리다이렉트 줄의 쓰기 허용({@code write} 낱말), finalWrite 는 바닐라 final 필드의 생성자 쓰기({@code write-final}). */
    record Member(String name, String desc, Body body, String target, Kind kind, String file, int line, boolean write, boolean finalWrite) {
        Member(String name, String desc, Body body, String target, Kind kind, String file, int line) { this(name, desc, body, target, kind, file, line, false); }

        Member(String name, String desc, Body body, String target, Kind kind, String file, int line, boolean write) { this(name, desc, body, target, kind, file, line, write, false); }

        String where() { return file + ":" + line; }

        /** 필드 줄인가(이름 뒤 ':' 서술자, '=' 값, 또는 열거형 상수·필드 선언처럼 괄호 없이 적은 줄 — 잠금 파일에서 판정). */
        boolean fieldDesc() { return desc != null && !desc.startsWith("("); }

        /** 필드만 맞는 줄인가(서술자가 필드이거나 리다이렉트 줄). 잠금·서명표 멤버를 고를 때 메서드를 거른다. */
        boolean fieldOnly() { return fieldDesc() || body == Body.REDIRECT || body == Body.CLIENT; }
    }

    /**
     * class 줄과 그 아래 멤버들. ref 면 {@code ref} 줄(껍데기 참조 틀 — 설계 docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md 2장):
     * 전체 껍데기에만 있는 형식을 손 코드가 이름으로 쓰게 컴파일용 모양만 만든다(실행 때는 껍데기 jar 의 진짜 껍데기가 이긴다).
     */
    record Cls(String name, String owner, List<Member> members, String file, int line, boolean ref) {
        Cls(String name, String owner, List<Member> members, String file, int line) { this(name, owner, members, file, line, false); }

        String where() { return file + ":" + line; }
    }

    final Map<String, Cls> classes = new LinkedHashMap<>();

    /** 종류 표(kind-classes-&lt;판&gt;.txt, T-231): 레지스트리 종류 → 바닐라 클래스. 줄: B|I|E 이름 클래스(E 는 엔티티 종류, T-232). 비어 있으면 표가 없다. */
    final List<String[]> kinds = new ArrayList<>();

    /** 종류 표 파일 이름 앞부분. 판마다 하나만 둔다(판 이름은 잠금 파일과 같다). */
    static final String KIND_TABLE_PREFIX = "kind-classes-";

    /** 폴더의 *.spec 전부(이름 순) + 종류 표. 종류 표의 클래스는 명세에 없으면 멤버 없는 class 줄로 더한다(instanceof·상속 사슬용 선언). */
    static ShimSpec readDir(Path dir) throws IOException {
        ShimSpec s = new ShimSpec();
        if (!Files.isDirectory(dir)) return s;
        try (Stream<Path> st = Files.list(dir)) {
            for (Path p : st.filter(x -> x.getFileName().toString().endsWith(".spec")).sorted().toList()) {
                s.parse(dir.relativize(p).toString(), Files.readString(p, StandardCharsets.UTF_8));
            }
        }
        List<Path> kindFiles;
        try (Stream<Path> st = Files.list(dir)) {
            kindFiles = st.filter(x -> { String f = x.getFileName().toString(); return f.startsWith(KIND_TABLE_PREFIX) && f.endsWith(".txt"); }).sorted().toList();
        }
        if (kindFiles.size() > 1) throw new IllegalArgumentException("more than one kind table (keep only the current version's): " + kindFiles);
        for (Path p : kindFiles) s.parseKinds(dir.relativize(p).toString(), Files.readString(p, StandardCharsets.UTF_8));
        // 창 종류 표(M 줄, kind-menus-<판>.txt): 바닐라 MenuType 등록 순서에서 손으로 옮긴 표 — 서버가 연 창의 보기를 바닐라 창 클래스로 만든다
        try (Stream<Path> st = Files.list(dir)) {
            for (Path p : st.filter(x -> { String f = x.getFileName().toString(); return f.startsWith("kind-menus-") && f.endsWith(".txt"); }).sorted().toList()) {
                s.parseKinds(dir.relativize(p).toString(), Files.readString(p, StandardCharsets.UTF_8));
            }
        }
        return s;
    }

    void parseKinds(String file, String text) {
        String[] lines = text.split("\r?\n", -1);
        Map<String, Integer> firstLine = new LinkedHashMap<>();
        for (int n = 0; n < lines.length; n++) {
            String t = lines[n].strip();
            if (t.isEmpty() || t.startsWith("#")) continue;
            String[] w = t.split("\\s+");
            if (w.length != 3 || !(w[0].equals("B") || w[0].equals("I") || w[0].equals("E") || w[0].equals("M"))) throw err(file, n + 1, "kind table lines are 'B|I|E|M <registry name> <class>': " + t);
            if (!w[2].startsWith("net.minecraft.")) throw err(file, n + 1, "kind classes are net.minecraft classes: " + w[2]);
            kinds.add(w);
            firstLine.putIfAbsent(w[2], n + 1);
        }
        for (Map.Entry<String, Integer> e : firstLine.entrySet()) {
            Cls prev = classes.get(e.getKey());
            if (prev != null && prev.ref()) throw err(file, e.getValue(), "a kind class is generated, it cannot be a ref line (" + prev.where() + "): " + e.getKey());
            if (prev == null) classes.put(e.getKey(), new Cls(e.getKey(), null, List.of(), file, e.getValue()));
        }
        // 엔티티 종류 클래스: 바닐라 생성자 (EntityType, Level) — 플러그인이 new Shulker(EntityType.SHULKER, level) 처럼 직접 만든다
        for (String[] k : kinds) {
            if (k[0].equals("E") && firstLine.containsKey(k[2])) addFresh(k[2], FRESH_CTOR_DESC, file, firstLine.get(k[2]));
        }
    }

    /** 클래스(점 이름)에 FRESH 생성자를 붙인다(이미 있으면 그대로). 명세에 없는 클래스는 멤버 하나뿐인 class 줄로 더한다. */
    private void addFresh(String cls, String desc, String file, int line) {
        Cls c = classes.get(cls);
        if (c == null) c = new Cls(cls, null, List.of(), file, line);
        for (Member m : c.members()) if (m.name().equals("<init>") && desc.equals(m.desc())) return;
        List<Member> ms = new ArrayList<>(c.members());
        ms.add(new Member("<init>", desc, Body.FRESH, null, null, file, line));
        classes.put(cls, new Cls(c.name(), c.owner(), List.copyOf(ms), c.file(), c.line(), c.ref()));
    }

    /**
     * 종류 표 때문에 붙인 FRESH 생성자를 그 클래스가 실제로 선언한 모양으로 바꾸고(1.21.3 의 배·뗏목은 {@code (EntityType, Level, Supplier)}), 없으면 뺀다.
     * freshOf: 클래스(내부 이름) → {@link #freshCtor} 의 서술자.
     */
    void fitFresh(java.util.function.Function<String, String> freshOf) {
        for (Cls c : List.copyOf(classes.values())) {
            boolean fresh = c.members().stream().anyMatch(m -> m.body() == Body.FRESH);
            if (!fresh) continue;
            String desc = freshOf.apply(c.name().replace('.', '/'));
            if (FRESH_CTOR_DESC.equals(desc)) continue;
            List<Member> rest = c.members().stream().filter(m -> m.body() != Body.FRESH || desc != null)
                    .map(m -> m.body() != Body.FRESH ? m : new Member(m.name(), desc, Body.FRESH, null, null, m.file(), m.line())).toList();
            classes.put(c.name(), new Cls(c.name(), c.owner(), rest, c.file(), c.line(), c.ref()));
        }
    }

    /**
     * 엔티티 종류 클래스의 상위 사슬({@code Entity} 까지, 추상 클래스 포함)에도 바닐라 생성자 {@code (EntityType, Level)} 를 FRESH 로 붙인다(2026-12-21).
     * 바닐라·Paper 의 하위 생성자는 {@code super(type, level)}·{@code this(type, level)} 로 이 생성자를 거쳐 {@code Entity(EntityType, Level)} 까지 간다 —
     * 이 생성자가 없으면 그 사슬을 거치는 생성자(투사체·수레·몹의 다른 모양 생성자)와 그것을 부르는 Paper 몸통이 모두 막힌다. FRESH 는 표지를 실어
     * 그 클래스의 생성기 전용 생성자로 넘기므로 {@code EntityType#create} 와 같은 월드 밖 엔티티가 된다(객체의 클래스는 {@code new} 한 클래스).
     * 사슬은 판에 따라 바뀌므로 명세에 적지 않고 잠금(서명표)에서 푼다: {@code superOf} 는 내부 이름의 상위(모르면 null),
     * {@code freshOf} 는 그 클래스가 선언한 바닐라 생성자의 서술자({@link #freshCtor}). 잠금을 풀 때와 생성할 때 같은 규칙으로 부른다.
     */
    void addFreshAncestors(java.util.function.Function<String, String> superOf, java.util.function.Function<String, String> freshOf) {
        for (String[] k : List.copyOf(kinds)) {
            if (!k[0].equals("E")) continue;
            Cls kind = classes.get(k[2]);
            String n = superOf.apply(k[2].replace('.', '/'));
            while (n != null && n.startsWith("net/minecraft/")) {
                String desc = freshOf.apply(n);
                if (desc != null) addFresh(n.replace('/', '.'), desc, kind.file(), kind.line());
                n = superOf.apply(n);
            }
        }
    }

    private static final Pattern NAME = Pattern.compile("[A-Za-z_$<][A-Za-z0-9_$<>]*");

    void parse(String file, String text) {
        Map<String, String> imports = new LinkedHashMap<>();
        String[] lines = text.split("\r?\n", -1);
        String curName = null;
        String curOwner = null;
        boolean curRef = false;
        List<Member> cur = null;
        int curLine = 0;
        for (int n = 0; n < lines.length; n++) {
            String raw = lines[n];
            String line = stripComment(raw);
            if (line.isBlank()) continue;
            int no = n + 1;
            boolean indented = Character.isWhitespace(raw.charAt(0));
            String t = line.strip();
            if (!indented) {
                if (cur != null) { put(new Cls(curName, curOwner, List.copyOf(cur), file, curLine, curRef)); cur = null; }
                if (t.startsWith("import ")) {
                    String fq = t.substring(7).strip();
                    imports.put(fq.substring(fq.lastIndexOf('.') + 1), fq);
                    continue;
                }
                curRef = t.startsWith("ref ");
                if (!t.startsWith("class ") && !curRef) throw err(file, no, "only import, class or ref lines start at column 0: " + t);
                String[] w = t.substring(curRef ? 4 : 6).strip().split("\\s+");
                curName = w[0];
                // ref 줄은 Paper 의 바닐라 몸통이 부르는 Paper 시간 측정 형식(co.aikar.timings)도 틀로 받는다 — 손 클래스가 그 형식을 구현한다.
                // Paper 서버가 바닐라 클래스 사슬에 끼운 Paper 클래스(io.papermc.paper — 예: 레시피의 RecipeBookExactChoiceRecipe)도 틀로 받는다(2026-12-20)
                // 플러그인이 직접 만든 청크의 빛 배열(ca.spottedleaf.moonrise)도 틀로 받는다 — 손 조각 ChunkAccess 가 그 형식을 쥔다(2026-12-22)
                if (!curName.startsWith("net.minecraft.") && !curName.startsWith("com.destroystokyo.paper.loottable.") && !(curRef && (curName.startsWith("com.mojang.math.") || curName.startsWith("co.aikar.timings.") || curName.startsWith("io.papermc.paper.") || curName.startsWith("ca.spottedleaf.moonrise.") || curName.startsWith("ca.spottedleaf.concurrentutil.") || curName.startsWith("com.destroystokyo.paper.util.") || curName.startsWith("alternate.current.") || curName.startsWith("com.destroystokyo.paper.antixray.")))) {
                    throw err(file, no, "the spec covers net.minecraft classes only (ref lines also com.mojang.math, co.aikar.timings, io.papermc.paper, ca.spottedleaf.moonrise, ca.spottedleaf.concurrentutil, com.destroystokyo.paper.util, alternate.current, com.destroystokyo.paper.loottable, com.destroystokyo.paper.antixray): " + curName);
                }
                // 전리품 용기 다시 채우기 기록(com.destroystokyo.paper.loottable.PaperLootableInventoryData)도 ref 로 받는다 — 호환 보기가 그 클래스를 잇는다(2026-12-22)
                curOwner = null;
                for (int i = 1; i < w.length; i++) {
                    if (w[i].startsWith("owner=")) {
                        try {
                            curOwner = resolve(imports, w[i].substring(6));
                        } catch (IllegalArgumentException e) {
                            throw err(file, no, e.getMessage());
                        }
                    }
                    else throw err(file, no, "unknown class attribute: " + w[i]);
                }
                if (curRef && curOwner != null) throw err(file, no, "a ref line takes no owner= (it generates no bodies): " + t);
                cur = new ArrayList<>();
                curLine = no;
                continue;
            }
            if (cur == null) throw err(file, no, "member line before any class line: " + t);
            Member m = member(imports, t, file, no);
            // ref 줄의 예외(2026-12-16): => bound 리다이렉트 — 껍데기 필드가 자기 값의 자리이고 묶인 보기만 서버로 간다(설계 docs/compat/bound-mob-ai-views-2026-12-16.md)
            if (curRef && m.body() != Body.DECLARE && !(m.body() == Body.REDIRECT && isBoundField(m.target()))) {
                throw err(file, no, "ref members are names only (the full shell, fills and links decide the bodies; field lines take => bound only): " + t);
            }
            cur.add(m);
        }
        if (cur != null) put(new Cls(curName, curOwner, List.copyOf(cur), file, curLine, curRef));
    }

    private void put(Cls c) {
        Cls prev = classes.put(c.name(), c);
        if (prev != null) throw new IllegalArgumentException(c.where() + ": the same class appears twice (first at " + prev.where() + "): " + c.name());
        Map<String, Member> seen = new LinkedHashMap<>();
        for (Member m : c.members()) {
            String key = m.name() + (m.desc() == null ? "" : m.desc());
            Member p = seen.put(key, m);
            if (p != null) throw new IllegalArgumentException(m.where() + ": the same member appears twice (first at " + p.where() + "): " + key);
        }
    }

    private static Member member(Map<String, String> imports, String t, String file, int no) {
        // 이름[서술자]
        Matcher nm = NAME.matcher(t);
        if (!nm.lookingAt()) throw err(file, no, "no member name: " + t);
        String name = nm.group();
        int i = nm.end();
        String desc = null;
        if (i < t.length() && t.charAt(i) == '(') {
            int close = t.indexOf(')', i);
            if (close < 0) throw err(file, no, "unclosed descriptor parenthesis: " + t);
            int end = close + 1;
            while (end < t.length() && !Character.isWhitespace(t.charAt(end)) && t.charAt(end) != '=') end++;
            desc = t.substring(i, end);
            i = end;
        } else if (i < t.length() && t.charAt(i) == ':') {
            int end = i + 1;
            while (end < t.length() && !Character.isWhitespace(t.charAt(end))) end++;
            desc = t.substring(i + 1, end);
            i = end;
        }
        String rest = t.substring(i).strip();
        if (rest.isEmpty()) return new Member(name, desc, Body.DECLARE, null, null, file, no);
        if (rest.startsWith("=>") && rest.substring(2).strip().matches("client(\\s*=.*)?")) {
            String init = rest.substring(2).strip().substring("client".length()).strip();
            return new Member(name, desc, Body.CLIENT, init.isEmpty() ? null : init.substring(1).strip(), null, file, no);
        }
        if (rest.startsWith("=>")) return redirect(imports, t, name, desc, rest.substring(2).strip(), file, no);
        if (rest.startsWith("=")) {
            String expr = rest.substring(1).strip();
            if (expr.isEmpty()) throw err(file, no, "no value (Java expression) after =: " + t);
            if (expr.equals("@hand")) return new Member(name, desc, Body.HAND, null, null, file, no);
            return new Member(name, desc, Body.VALUE, expr, null, file, no);
        }
        if (!rest.startsWith("->")) throw err(file, no, "after the name write -> target, = value, or nothing: " + t);
        // 묶인 보기 메서드(2026-12-16, ref 줄): 묶였으면 서버로, 아니면 Paper 몸통 — 몸통은 껍데기가 갖고 생성기는 머리만 붙인다(BoundCalls)
        if (rest.substring(2).strip().equals(BOUND_CALL)) {
            if (desc == null || !desc.startsWith("(") || name.equals("<init>") || name.equals("<clinit>")) throw err(file, no, "-> @bound is for instance methods with a descriptor: " + t);
            return new Member(name, desc, Body.DECLARE, BOUND_CALL, null, file, no);
        }
        String[] w = rest.substring(2).strip().split("\\s+");
        String target = w[0];
        Kind kind = null;
        for (int k = 1; k < w.length; k++) {
            Kind kk = Kind.of(w[k]);
            if (kk == null) throw err(file, no, "unknown attribute: " + w[k] + " (pure, read=any, read=snapshot, read=owner, write)");
            if (kk == Kind.PORT) throw err(file, no, "port is for field redirect lines (name => Class.method port [write]): " + t);
            if (kind != null) throw err(file, no, "only one check kind per line: " + t);
            kind = kk;
        }
        Body body;
        String tgt = null;
        if (target.equals("@hand")) body = Body.HAND;
        else if (target.equals("@empty")) body = Body.EMPTY;
        else if (target.startsWith("@each(") && target.endsWith(")")) {
            body = Body.EACH;
            String inner = target.substring(6, target.length() - 1);
            int dot = inner.lastIndexOf('.');
            if (dot <= 0) throw err(file, no, "write the @each target as Class.method: " + target);
            try {
                tgt = resolve(imports, inner.substring(0, dot)) + "." + inner.substring(dot + 1);
            } catch (IllegalArgumentException e) {
                throw err(file, no, e.getMessage());
            }
        }
        else if (target.startsWith("@fast(") && target.endsWith(")")) {
            body = Body.FAST;
            tgt = target.substring(6, target.length() - 1);
            if (tgt.isBlank()) throw err(file, no, "@fast needs the design note path: " + t);
        } else if (target.startsWith("this.")) {
            body = Body.SELF;
            tgt = target.substring(5);
        } else {
            int dot = target.lastIndexOf('.');
            if (dot <= 0) throw err(file, no, "write the delegate target as Class.method: " + target);
            body = Body.DELEGATE;
            try {
                tgt = resolve(imports, target.substring(0, dot)) + "." + target.substring(dot + 1);
            } catch (IllegalArgumentException e) {
                throw err(file, no, e.getMessage());
            }
        }
        // 메서드 연결 줄은 전부(손 몸통·빈 몸통 포함) 검사 종류를 적는다 — 생성 몸통은 생성기가, 손 몸통은 빌드 시험(ShimSpecBuildTest)이
        // read=owner·write 의 첫 호출이 소유 검사인지 본다. 생성자는 아직 주인이 없으니 적지 않는다.
        if (name.equals("<init>")) {
            if (kind != null) throw err(file, no, "constructors take no check kind (the object has no owner yet): " + t);
        } else if (kind == null) {
            throw err(file, no, "a method line needs a check kind (pure, read=any, read=snapshot, read=owner, write), hand bodies too: " + t);
        }
        return new Member(name, desc, body, tgt, kind, file, no);
    }

    /**
     * 리다이렉트 줄: {@code 이름[:서술자] => 대상클래스.메서드 읽기검사 [write]}. 읽기검사는 pure·read=any·read=snapshot·read=owner·port 중 하나(반드시),
     * {@code write} 는 쓰기 허용(없으면 읽기 전용 — PUTFIELD 는 덫). port 면 쓰기 검사도 대상(서버 쪽)이 한다.
     */
    /**
     * 리다이렉트 대상 낱말 {@code server}: 서버 엔티티 클래스(같은 단순 이름)의 같은 이름 원시형 인스턴스 필드.
     * 서버 클래스 이름이 바닐라와 다르면 {@code server=<서버 단순 이름>}(예: EnderMan → {@code server=Enderman}).
     * 블록 엔티티 클래스면 서버 블록 엔티티 객체의 같은 이름 필드(port 만 — NmsBlockEntityFields).
     */
    static final String SERVER_FIELD = "server";

    /** {@code server} 또는 {@code server=<이름>} 대상인가. */
    static boolean isServerField(String target) { return target.equals(SERVER_FIELD) || target.startsWith(SERVER_FIELD + "="); }

    /**
     * 리다이렉트 대상 낱말 {@code goal}: 몹 목표 shim 이 보는 서버 목표의 같은 이름 원시형 인스턴스 필드(NmsGoalFields — 읽기검사는 port:
     * 스레드 규칙은 목표 호출 경로가 지킨다). 서버 클래스는 바닐라 단순 이름과 같아야 한다.
     */
    static final String GOAL_FIELD = "goal";

    static boolean isGoalField(String target) { return target.equals(GOAL_FIELD); }

    /**
     * 리다이렉트 대상 낱말 {@code goal-own}(2026-12-22, 설계 docs/compat/plugin-built-goals-2026-12-22.md): {@code goal} 과 같되 서버 목표에 같은 이름 원시형 필드가
     * 있다고 증명하지 않는 필드(몹·표적·위치 같은 객체, 서버가 다른 꼴로 갖는 값). 플러그인이 만든 목표는 자기 필드, 서버 목표의 보기는 {@code NmsGoals#boundField} 가
     * 답할 수 있는 것만 답하고 나머지는 이름을 밝힌 UnsupportedNmsCall 이다(조용히 빈 값을 주지 않는다).
     */
    static final String GOAL_OWN_FIELD = "goal-own";

    static boolean isGoalOwnField(String target) { return target.equals(GOAL_OWN_FIELD); }

    /** 접근자가 NmsBoundFields(묶였으면 서버, 아니면 자기 필드)로 가는 낱말인가. */
    static boolean isOwnValueField(String target) { return isBoundField(target) || isGoalField(target) || isGoalOwnField(target); }

    /**
     * 리다이렉트 대상 낱말 {@code bound}(2026-12-16, 설계 docs/compat/bound-mob-ai-views-2026-12-16.md): "묶였으면 서버, 아니면 자기 필드".
     * 객체가 서버 객체에 묶인 보기({@code NmsBoundView} — 몹의 길찾기·제어 보기)면 서버 객체의 같은 이름 원시형 필드(key {@code 단순클래스이름#필드}),
     * 아니면(플러그인이 new 로 만든 것) 껍데기 필드 자신이 값의 자리다. 그래서 거울이 아니라 진짜 필드다 — 선언 클래스 생성자의 쓰기는 그 필드에 바로 간다.
     * 읽기검사는 port 만(묶인 쪽은 보기의 서버 통로가 스레드 규칙을 지킨다). ref 줄에도 적을 수 있는 유일한 필드 줄.
     */
    static final String BOUND_FIELD = "bound";

    static boolean isBoundField(String target) { return target.equals(BOUND_FIELD); }

    /** 메서드 줄 {@code -> @bound}: 묶인 보기면 서버로 가는 머리를 껍데기 몸통 앞에 붙인다(ref 줄 전용, 설계 docs/compat/bound-mob-ai-views-2026-12-16.md 3장). */
    static final String BOUND_CALL = "@bound";

    static boolean isBoundCall(Member m) { return m.body() == Body.DECLARE && BOUND_CALL.equals(m.target()); }

    /** 서버 필드 열쇠의 클래스 이름: 별칭이 있으면 그것, 아니면 바닐라 단순 이름. */
    static String serverClassName(String target, String nmsSimple) {
        return target.startsWith(SERVER_FIELD + "=") ? target.substring(SERVER_FIELD.length() + 1) : nmsSimple;
    }

    private static Member redirect(Map<String, String> imports, String t, String name, String desc, String rest, String file, int no) {
        if (name.startsWith("<")) throw err(file, no, "=> redirects instance fields, not constructors: " + t);
        if (desc != null && desc.startsWith("(")) throw err(file, no, "=> redirects fields; write a field descriptor as name:D, not a method descriptor: " + t);
        String[] w = rest.isEmpty() ? new String[0] : rest.split("\\s+");
        if (w.length == 0) throw err(file, no, "no target after =>: " + t);
        String target = w[0];
        int dot = target.lastIndexOf('.');
        String tgt;
        if (isServerField(target)) {
            if (!target.matches("server(=[A-Z][A-Za-z0-9]*)?")) throw err(file, no, "write the server class as server=SimpleName (a top-level class of org.domi.furnace.server.entity): " + target);
            tgt = target;   // 서버 엔티티 클래스의 같은 이름 원시형 필드(NmsEntityFields.named — 생성기가 몸통을 낸다)
        } else if (isGoalField(target) || isGoalOwnField(target)) {
            tgt = target;   // 서버 목표의 보기면 서버 몹 목표의 같은 이름 필드, 플러그인이 만든 목표면 자기 필드(NmsBoundFields — 생성기가 몸통을 낸다)
        } else if (isBoundField(target)) {
            tgt = target;   // 묶였으면 서버, 아니면 자기 필드(NmsBoundFields — 생성기가 몸통을 낸다)
        } else {
            if (target.startsWith("@") || target.startsWith("this.") || dot <= 0) throw err(file, no, "write the redirect target as Class.method (a static read/write pair) or server: " + target);
            try {
                tgt = resolve(imports, target.substring(0, dot)) + "." + target.substring(dot + 1);
            } catch (IllegalArgumentException e) {
                throw err(file, no, e.getMessage());
            }
        }
        Kind read = null;
        boolean write = false, finalWrite = false;
        for (int k = 1; k < w.length; k++) {
            if (w[k].equals("write-final")) {
                if (read == null || write || k != w.length - 1) throw err(file, no, "write-final comes last, after the read check, instead of write: " + t);
                write = finalWrite = true;
                continue;
            }
            Kind kk = Kind.of(w[k]);
            if (kk == null) throw err(file, no, "unknown attribute: " + w[k] + " (one read check of pure, read=any, read=snapshot, read=owner, port, then optional write)");
            if (kk == Kind.WRITE) {
                if (write) throw err(file, no, "write appears twice: " + t);
                write = true;
                continue;
            }
            if (read != null) throw err(file, no, "only one read check per redirect line: " + t);
            if (write) throw err(file, no, "write the read check before write: " + t);
            read = kk;
        }
        if (read == null) throw err(file, no, "a redirect line needs a read check (pure, read=any, read=snapshot, read=owner, port), then optional write: " + t);
        return new Member(name, desc, Body.REDIRECT, tgt, read, file, no, write, finalWrite);
    }

    private static String resolve(Map<String, String> imports, String name) {
        if (name.contains(".")) return name;
        String fq = imports.get(name);
        if (fq == null) throw new IllegalArgumentException("name not imported: " + name + " (add an import line or use the full name)");
        return fq;
    }

    /** '#' 뒤는 주석(따옴표 안의 '#' 은 그대로). */
    static String stripComment(String line) {
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"' && (i == 0 || line.charAt(i - 1) != '\\')) q = !q;
            if (c == '#' && !q) return line.substring(0, i);
        }
        return line;
    }

    private static IllegalArgumentException err(String file, int line, String msg) {
        return new IllegalArgumentException(file + ":" + line + ": " + msg);
    }
}
