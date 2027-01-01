// 몸통 복사(2026-12-05 도미니코 "원칙 일부 완화"): 아직 던지는 껍데기 메서드 가운데, Paper 몸통이 부르는 메서드·읽고 쓰는 필드·쓰는 클래스가
// shim 세계에서 전부 살아 있는 것만 Paper 서버 jar(Mojang 이름, 개발자 캐시)의 바이트코드를 그대로 옮겨 진짜 몸통으로 만든다.
// - 빌드 때만 돈다(generateFullShells). 저장소에는 아무 이름·몸통도 커밋하지 않는다 — 몸통은 캐시의 Paper jar 에서 매번 읽는다.
// - Paper 몸통을 쓴다: Paper 가 바닐라를 고친 곳은 Paper 동작(호환 면은 Paper), 같은 곳은 바닐라 동작 그대로.
// - "살아 있다" = 던지는 껍데기(@NmsShellMember)가 아님: 손 shim·T-262 채움·연결 줄·JDK·라이브러리, 그리고 이번에 복사되는 다른 메서드(고정점).
// - 필드: 정적은 값이 있는 것만. 인스턴스 필드는 객체가 바닐라 생성자로만 만들어지는 클래스의 것만(손 shim 이 ShimCtor 로 감싸 만드는
//   클래스·그 조상의 필드는 비어 있으므로 안 된다). 필드 리다이렉트 거울은 안 된다.
// - 다른 클래스의 private 은 Paper 에서 같은 nest(바깥·안쪽 클래스)이고 셋 다 순수 껍데기일 때만 — 쓸 때 nest 속성을 Paper 와 같게 붙인다(3차).
// - 손 shim 에 없는(또는 비어 있는) 인스턴스 필드는 Paper 의 단순 접근자(몸통이 그 필드 읽기·쓰기 하나뿐, 하위가 덮지 않음)가 shim 에서 살아 있으면
//   그 호출로 바꿔 옮긴다(4차) — getfield X.random → invokevirtual X.getRandom().
// - 람다는 같은 클래스의 합성 몸통(lambda$…)도 같이 옮기되 손 shim 의 javac 람다와 이름이 겹치지 않게 lambda$copy$… 로 바꾼다.
// - 한 번 걸러진 메서드에 기대는 메서드도 걸러진다(가장 큰 고정점: 서로 부르는 메서드도 함께 살아남는다).
// - 값 없는 정적 필드(2차): Paper <clinit> 을 스택이 빈 자리마다 잘라, 그 필드만 넣는 곧은 조각(분기·지역 변수·try 없음)을 메서드처럼
//   같은 고정점에 넣는다. 살아남은 조각은 Paper 순서대로 껍데기 <clinit> 끝(return 앞)에 붙는다. 클래스 초기화 때 도는 코드라
//   게임 레지스트리 등록(Registry.register*)·스레드·실행기를 (Paper 몸통을 따라가며) 닿는 조각은 넣지 않는다 — 그런 값은 서버 객체에 잇는 연결 줄 몫.
// 설계·규칙: docs/feature-parity/context-notes/2026-12-05-body-copies.md
package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

final class BodyCopies {
    /** Paper 서버 jar(캐시 work/paper-server-mojmap.jar) 경로 — 없으면 복사하지 않는다. */
    static final String PAPER_JAR_PROP = "furnace.copies.paperJar";
    /** 바닐라 서버 jar(캐시 work/server-mojmap.jar) 경로 — {@link #VANILLA_BODIED} 꾸러미의 몸통을 여기서 읽는다. */
    static final String VANILLA_JAR_PROP = "furnace.copies.vanillaJar";
    /**
     * 몸통을 바닐라 jar 에서 읽는 꾸러미(2026-12-05 완화 — 서버 몸통이 바닐라와 다르면 바닐라 동작을 옮겨도 된다).
     * 클래스 단위로 통째 바닐라 몸통이라 한 클래스 안에서 Paper·바닐라 몸통이 섞이지 않는다. 모양 격자(phys/shapes)는 12-23 부터 여기 없다 —
     * Paper 판이 기대는 충돌 계산(CollisionUtil 과 캐시 레코드)을 {@link #PAPER_PURE} 로 함께 옮겨 Paper 몸통 그대로 돈다.
     * "/" 로 끝나면 꾸러미, 아니면 그 클래스와 안쪽 클래스($).
     * GameEvent: Paper 는 등록을 PaperRegistryListenerManager(플러그인 레지스트리 이벤트 — shim 세계 밖)로 돌리는 것만 다르다(멤버 같음). 듣는 플러그인이 없을 때
     * Paper 결과는 바닐라 Registry.registerForHolder 와 같다.
     */
    static final List<String> VANILLA_BODIED = List.of("net/minecraft/world/level/gameevent/GameEvent");
    /** true 면 복사를 끈다(-PnoBodyCopies). */
    static final String OFF_PROP = "furnace.copies.off";

    /**
     * 켜면(측정용, 2026-12-21) 막힌 몸통을 첫 이유에서 멈추지 않고 끝까지 읽어 모든 이유와 못 옮긴 의존을 body-copies-all-reasons.txt 에 적는다.
     * 뿌리 목록(sole-roots)은 첫 이유만 세서 생성자처럼 다른 이유로도 막힌 몸통을 부풀린다 — 한 뿌리를 풀면 실제로 몇 개가 사는지 미리 볼 때 쓴다.
     * 생성 결과(옮긴 몸통)는 같다. gradle -PbodyCopiesAllReasons.
     */
    static final String ALL_REASONS_PROP = "furnace.copies.allReasons";
    private final boolean allReasons = Boolean.getBoolean(ALL_REASONS_PROP);
    static final String LAMBDA_PREFIX = "lambda$";
    static final String COPY_LAMBDA_PREFIX = "lambda$copy$";
    private static final String SHIM_CTOR = "Lorg/domi/furnace/compat/nms/ShimCtor;";
    /** 감싸개 손 shim 의 연결 객체 필드 표지(읽기만 복사해도 된다). */
    private static final String LINKED_FIELD = "Lorg/domi/furnace/compat/nms/NmsLinkedField;";
    /** 감싸개 손 shim 의 자기 필드 표지(명세 {@code => client} — 읽기·쓰기 몸통 모두 복사해도 된다). */
    private static final String CLIENT_FIELD = "Lorg/domi/furnace/compat/nms/NmsClientField;";
    /** 손 조각의 ShimCtor 생성자가 컴파일 틀 전용이다(감싸개 아님) — {@code NmsFrameCtorOnly}. */
    private static final String FRAME_CTOR_ONLY = "Lorg/domi/furnace/compat/nms/NmsFrameCtorOnly;";
    /** 손 메서드의 몸통을 같은 클래스의 다른 이름 Paper 메서드 몸통으로 바꾸는 표지({@code NmsPaperBody}). */
    private static final String PAPER_BODY = "Lorg/domi/furnace/compat/nms/NmsPaperBody;";
    private static final String FIELD_CHAIN = "Lorg/domi/furnace/compat/nms/NmsFieldChain;";

    record Key(String owner, String name, String desc) {
        String id() { return owner + "#" + name + desc; }
    }

    /** 한 클래스의 shim 세계 모습: 생성 결과(껍데기·합친 손 shim)가 먼저, 없으면 호환 계층·라이브러리·JDK. */
    private static final class Model {
        String name;
        int access;
        String superName;
        List<String> interfaces = List.of();
        boolean inOut;          // 생성 결과에 있다(껍데기 또는 합친 손 shim)
        boolean generated;      // 껍데기(서명표에서 만든 클래스)
        boolean hand;           // 호환 계층 손 shim(합쳤든 안 합쳤든)
        boolean library;        // JDK·라이브러리(살아 있다고 본다)
        boolean initTrap;       // 클래스 초기화가 던진다
        boolean shimCtor;       // ShimCtor 생성자가 있다(감싸개 — 서버 객체를 감싸 만든다)
        boolean frameCtorOnly;  // 그 ShimCtor 생성자는 컴파일 틀 전용(NmsFrameCtorOnly) — 실행 때 객체는 바닐라 생성자로 만든다
        final Map<String, Integer> methods = new HashMap<>();      // 이름+서술자 → 접근
        final Set<String> shellMethods = new HashSet<>();          // @NmsShellMember 메서드
        final Map<String, Integer> fields = new HashMap<>();       // 이름:서술자 → 접근
        final Set<String> shellFields = new HashSet<>();
        final Set<String> clientFields = new HashSet<>();          // @NmsClientField(shim 객체가 값을 드는 필드)
        final Set<String> linkedFields = new HashSet<>();          // @NmsLinkedField(감싸개의 연결 객체 필드)
        final Set<String> paperBodies = new HashSet<>();           // @NmsPaperBody 손 메서드(shellMethods 에도 든다 — 껍데기 수로는 세지 않는다)
        final Map<String, String> fieldChains = new HashMap<>();   // @NmsFieldChain: "필드:서술자|부름이름서술자" → 손 메서드 이름+서술자
    }

    /** 몸통 하나를 읽어 얻은 조건. */
    private static final class Deps {
        String dead;                                     // null 이 아니면 곧바로 못 씀(이유)
        String deadOn;                                   // 막은 멤버(보고용)
        final Set<Key> needs = new LinkedHashSet<>();    // 살아 남아야 하는 다른 후보(복사될 메서드)
        final Set<String> needCtorsOf = new LinkedHashSet<>();   // 생성자가 전부 살아 있어야 하는 클래스(인스턴스 필드)
        final Set<Key> lambdas = new LinkedHashSet<>();  // 같이 옮길 합성 람다 몸통
        final Map<String, String[]> acc = new HashMap<>();   // 이 몸통에서 접근자로 바꿀 필드 접근("소유.이름:서술자|op" → {이름, 서술자})
        boolean namesRecord;                             // 몸통이 java/lang/Record 를 형식으로 적는다(상위 생성자 호출 제외)
        String namesLooseRecord;                         // 몸통이 적는 "Record 를 상속 안 한 레코드 shim"(하나만 기억)
        boolean viewGuard;                               // 플러그인이 만든 바닐라 창의 필드를 쓴다 — 서버 창 보기면 던지는 가드를 앞에 끼운다(ServerViewMenus)

        final List<String> allDead = new ArrayList<>();         // ALL_REASONS_PROP 때만 채운다

        void dead(String why, String on) {
            allDead.add(why + "\t" + on);
            if (dead == null) {
                dead = why;
                deadOn = on;
            }
        }
    }

    private final FullShells g;
    /** 플러그인이 만든 바닐라 창 클래스(2026-12-21). */
    private final ServerViewMenus menus;
    private final Map<String, byte[]> out;
    private final ZipFile paper;
    private ZipFile vanilla;   // null 이면 VANILLA_BODIED 꾸러미는 옮기지 않는다
    private final Map<String, Model> models = new HashMap<>();
    private final Map<String, ClassNode> paperNodes = new HashMap<>();
    private final Set<String> mirrors = new HashSet<>();
    private final Map<String, RedirectFieldChecks.Redirect> redirectOf = new HashMap<>();
    private final Set<String> handAncestors = new HashSet<>();
    private final Map<Key, Deps> deps = new HashMap<>();
    private final Set<Key> alive = new LinkedHashSet<>();
    private final Map<Key, String> removedWhy = new HashMap<>();
    private final Map<Key, String> removedOn = new HashMap<>();
    /** 정적 초기화 조각: 키(이름 "<clinit>", 서술자 "#번호") → 곧은 몸통(끝에 return). */
    private final Map<Key, MethodNode> slices = new HashMap<>();
    /** 조각이 넣는 필드(이름:서술자). */
    private final Map<Key, List<String>> sliceFields = new HashMap<>();
    /** "클래스.이름:서술자" → 그 필드를 넣는 조각. */
    private final Map<String, Key> fieldSlice = new HashMap<>();
    /** 조각을 붙일 클래스의 Paper <clinit> 최대 스택(조각 하나의 상한). */
    private final Map<String, Integer> clinitStack = new HashMap<>();
    /** 껍데기 열거형의 상수 만들기 조각(서술자 "#e<서수>", 서수 순) — Paper 정적 초기화가 넘기던 인자 그대로 Paper 생성자로 만든다. */
    private final Map<String, List<Key>> enumConstSlices = new HashMap<>();
    /** 상수 조각이 다 있는 껍데기 열거형의 생성자(복사 후보). */
    private final Set<Key> enumCtors = new HashSet<>();
    /**
     * 상수마다 몸통이 있는 열거형(2026-12-22): 열거형 → 상수 몸통 클래스(익명 하위 {@code X$1}…)들. 껍데기는 상수를 열거형 자신의 객체로 만들지만, 상수 조각을
     * 다 옮길 수 있으면 Paper 처럼 몸통 클래스의 객체가 된다.
     */
    private final Map<String, Set<String>> enumBodies = new java.util.TreeMap<>();
    /** 그 열거형의 상수 조각이 함께 필요로 하는 몸통 메서드: 지금 열거형 쪽에서 이미 도는 답(연결 줄)을 던지는 몸통으로 바꾸지 않게. */
    private final Map<String, List<Key>> enumBodyNeeds = new HashMap<>();
    int copiedEnumConsts;
    int copiedStatics;
    int staticCandidates;
    /** 결과: 클래스 → 옮긴 메서드(람다 포함). */
    final Map<String, List<Key>> copied = new TreeMap<>();
    int copiedShells;
    int copiedMerged;
    int copiedLambdas;
    int candidates;
    int paperDiffers;

    private BodyCopies(FullShells g, Map<String, byte[]> out, ZipFile paper) {
        this.g = g;
        this.menus = new ServerViewMenus(g.existing::bytesOf);
        this.out = out;
        this.paper = paper;
        for (RedirectFieldChecks.Redirect r : g.existing.redirects()) {
            mirrors.add(r.decl() + "." + r.name() + ":" + r.desc());
            redirectOf.put(r.decl() + "." + r.name() + ":" + r.desc(), r);
        }
    }

    /** 설정이 있으면 out 의 껍데기 몸통을 Paper 몸통으로 바꾼다. 돌려준 것은 보고용(안 돌았으면 null). */
    static BodyCopies apply(FullShells g, Map<String, byte[]> out) throws IOException {
        if (Boolean.getBoolean(OFF_PROP)) return null;
        String jar = System.getProperty(PAPER_JAR_PROP, "");
        if (jar.isBlank()) return null;
        Path p = Path.of(jar);
        if (!Files.isRegularFile(p)) {
            throw new IllegalStateException("body copies need the Mojang-named Paper server jar " + p + " - run tools/compat/sig-tables.sh (or build with -PnoBodyCopies=true)");
        }
        String vjar = System.getProperty(VANILLA_JAR_PROP, "");
        Path v = vjar.isBlank() ? null : Path.of(vjar);
        if (v != null && !Files.isRegularFile(v)) {
            throw new IllegalStateException("body copies need the Mojang-named vanilla server jar " + v + " - run tools/compat/sig-tables.sh (or build with -PnoBodyCopies=true)");
        }
        return apply(g, out, p, v);
    }

    static BodyCopies apply(FullShells g, Map<String, byte[]> out, Path paperJar, Path vanillaJar) throws IOException {
        if (vanillaJar == null) return apply(g, out, paperJar);
        try (ZipFile z = new ZipFile(paperJar.toFile()); ZipFile vz = new ZipFile(vanillaJar.toFile())) {
            BodyCopies c = new BodyCopies(g, out, z);
            c.vanilla = vz;
            c.run();
            return c;
        }
    }

    static boolean vanillaBodied(String n) {
        for (String p : VANILLA_BODIED) if (p.endsWith("/") ? n.startsWith(p) : n.equals(p) || n.startsWith(p + "$")) return true;
        return false;
    }

    /** Paper 서버 jar 를 직접 주는 꼴(시험용). */
    static BodyCopies apply(FullShells g, Map<String, byte[]> out, Path paperJar) throws IOException {
        try (ZipFile z = new ZipFile(paperJar.toFile())) {
            BodyCopies c = new BodyCopies(g, out, z);
            c.run();
            return c;
        }
    }

    // ───────────────────────── 계획 ─────────────────────────

    private void run() {
        addSyntheticFields();
        addGoalOuters();
        addInnerAccess();
        addSwitchMaps();
        markHandAncestors();
        planCtorFills();   // 손 shim 에 없는 생성자 전용 불변 필드(CtorFills) — 필드를 모델에 미리 넣고, 그 값 조각을 후보로
        // 후보: 생성 결과에서 던지는 몸통을 가진 메서드(범위 NMS·Mojang 수학, 초기화 덫 없음, Paper 몸통 있음)
        for (String n : out.keySet()) {
            if (!copyScope(n)) continue;
            Model m = model(n);
            if (m == null || m.initTrap || hierarchyDiffers(n)) continue;
            boolean isEnum = (m.access & Opcodes.ACC_ENUM) != 0;
            planSlices(n, m);   // 열거형도: 상수·$VALUES 는 이미 값이 있어 그 조각은 안 고르고, 뒤의 CODEC·찾기표 같은 값만 고른다
            for (String k : m.shellMethods) {
                int acc = m.methods.get(k);
                if ((acc & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) continue;
                int p = k.indexOf('(');
                String name = k.substring(0, p);
                if (name.equals("<clinit>")) continue;
                Key key = new Key(n, name, k.substring(p));
                // 열거형 생성자는 상수 만들기 전용(FullShells.enumSupport) — 상수 조각을 다 옮길 수 있는 열거형만 Paper 몸통으로
                if (isEnum && name.equals("<init>") && !enumCtors.contains(key) && !handEnumCtor(m, key)) continue;
                if (paperMethod(key) == null) continue;
                String sub = overrideHole(key, acc);
                if (sub != null) {
                    removedWhy.put(key, "a Paper subclass overrides it but the shim subclass would inherit the copy");
                    removedOn.put(key, sub);
                    continue;
                }
                alive.add(key);
            }
        }
        for (String[] pm : pendingMutable) checkMutableGroup(pm[0], pm[1], new Key(pm[0], "<clinit>", pm[2]));
        candidates = (int) alive.stream().filter(k -> !isSlice(k) && !isCtorFill(k)).count();
        // 몸통 분석(람다는 발견되는 대로 후보에 더한다)
        ArrayDeque<Key> todo = new ArrayDeque<>(alive);
        while (!todo.isEmpty()) {
            Key k = todo.poll();
            if (deps.containsKey(k)) continue;
            Deps d = analyze(k);
            Set<Key> g2 = mutableGroup.get(k);
            if (g2 != null) d.needs.addAll(g2);
            if (isEnumConst(k)) for (Key b : enumBodyNeeds.getOrDefault(k.owner(), List.of())) {
                if (alive.contains(b)) d.needs.add(b);
                else d.dead("the constant body would replace a working answer with a throwing one", b.id());
            }
            if (enumCtors.contains(k)) d.needs.addAll(enumConstSlices.get(k.owner()));   // 상수 하나라도 못 옮기면 생성자도(빈 필드 상수가 섞이지 않게)
            if (isCtorFill(k)) for (Key s : ctorFill.get(ctorFillField.get(k))) if (!s.equals(k)) d.needs.add(s);   // 한 필드의 조각은 다 같이(어느 손 생성자도 빈 값을 남기지 않게)
            deps.put(k, d);
            for (Key l : d.lambdas) {
                if (!deps.containsKey(l)) {
                    alive.add(l);
                    todo.add(l);
                }
            }
        }
        fixpoint();
        // 결과: 람다는 살아남은 뿌리 메서드에서 닿는 것만
        Set<Key> emit = new LinkedHashSet<>();
        for (Key k : alive) if (!isLambda(k)) emit.add(k);
        ArrayDeque<Key> walk = new ArrayDeque<>(emit);
        while (!walk.isEmpty()) {
            for (Key l : deps.get(walk.poll()).lambdas) if (alive.contains(l) && emit.add(l)) walk.add(l);
        }
        for (Key k : emit) {
            if (isCtorFill(k)) continue;   // 생성자 필드 조각은 writeCtorFills 가 쓴다(람다는 위에서 같이 모였다)
            copied.computeIfAbsent(k.owner(), x -> new ArrayList<>()).add(k);
            if (isLambda(k)) copiedLambdas++;
            else if (isEnumConst(k)) copiedEnumConsts++;
            else if (isSlice(k)) copiedStatics += sliceFields.get(k).size();
            else if (g.shells.contains(k.owner())) copiedShells++;
            else copiedMerged++;
        }
        rewrite();
        writeCtorFills();
    }

    /**
     * 덮어쓰기 구멍: Paper 에서 하위 클래스 S 가 이 메서드를 덮어쓰는데 shim 의 S 는 선언하지 않으면(합치기가 "상위로 풀린다"며 건너뜀 등)
     * 복사하는 순간 S 객체가 상위 몸통을 타게 된다(지금은 던짐 → 복사 뒤엔 다른 답). 그런 S 이름(없으면 null).
     */
    private String overrideHole(Key k, int acc) {
        if (k.name().equals("<init>") || (acc & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) != 0) return null;
        String key = k.name() + k.desc();
        ArrayDeque<String> todo = new ArrayDeque<>(subs().getOrDefault(k.owner(), List.of()));
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String sub = todo.poll();
            if (!seen.add(sub)) continue;
            boolean declares = false;
            for (var m : g.paper.members(sub)) {
                if (m.kind() == 'M' && (m.name() + m.desc()).equals(key) && (m.access() & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0) { declares = true; break; }
            }
            Model sm = model(sub);
            if (declares) {
                if (sm != null && !sm.methods.containsKey(key)) return sub;
                continue;   // 그 아래는 S 가 정한다
            }
            todo.addAll(subs().getOrDefault(sub, List.of()));
        }
        return null;
    }

    /**
     * 블록 생성자의 거울 쓰기(12-05): 블록 하위 클래스가 자기 생성자에서 자기 리다이렉트 필드를 넣는 PUTFIELD 는 그대로 둔다. 블록 생성자는
     * 맨 앞 상위 생성자 사슬이 손 Block(Properties) 에 닿아 늘 던진다(Paper 도 얼린 레지스트리의 createIntrusiveHolder 에서 던진다) — 그 뒤 쓰기는
     * 닿지 않는다. 서버 블록 표의 블록은 ShimCtor 생성자로 만들어져 이 생성자를 거치지 않는다. 검사 RedirectFieldChecks 도 선언 클래스 생성자 쓰기는 받는다.
     */
    private boolean blockConstructorWrite(Key self, String fieldOwner) {
        if (!self.name().equals("<init>") || !self.owner().equals(fieldOwner)) return false;
        Set<String> seen = new HashSet<>();
        for (String c = fieldOwner; c != null && seen.add(c); ) {
            if (c.equals("net/minecraft/world/level/block/Block")) return true;
            var pc = g.paper.classes().get(c);
            c = pc == null ? null : pc.superName();
        }
        return false;
    }

    private Map<String, List<String>> paperSubs;

    private Map<String, List<String>> subs() {
        if (paperSubs == null) {
            paperSubs = new HashMap<>();
            for (var c : g.paper.classes().values()) {
                if (c.superName() != null) paperSubs.computeIfAbsent(c.superName(), x -> new ArrayList<>()).add(c.name());
                for (String i : c.interfaces()) paperSubs.computeIfAbsent(i, x -> new ArrayList<>()).add(c.name());
            }
        }
        return paperSubs;
    }

    /** 복사 범위: NMS, 바닐라 jar 의 Mojang 수학, 껍데기로 남은 CraftBukkit·Paper 내부(값 없는 필드는 멤버마다 막는다 — FullShells#judgedPerMember). */
    private static boolean copyScope(String n) {
        return n.startsWith("net/minecraft/") || n.startsWith("com/mojang/math/") || PAPER_PURE.contains(n) || n.startsWith("org/bukkit/craftbukkit/") || n.startsWith("ca/spottedleaf/")
                || n.startsWith("io/papermc/") || n.startsWith("com/destroystokyo/");
    }

    /**
     * NMS 클래스가 상속하는 Paper 클래스 가운데 서버·Bukkit 에 닿지 않는 순수 계산(필드·NMS 호출뿐)이라 몸통을 그대로 옮겨도 되는 것.
     * RecipeBookExactChoiceRecipe: 조합법(ShapedRecipe·ShapelessRecipe·AbstractCookingRecipe …)의 상위 — 생성자가 던지면 조합법 생성자가 다 막힌다.
     */
    static final Set<String> PAPER_PURE = Set.of("io/papermc/paper/inventory/recipe/RecipeBookExactChoiceRecipe",
            // 전리품 용기 다시 채우기 기록(2026-12-22): 필드 세 칸만 호환 보기(NmsLinkedLootableData)가 서버에 묶는다 — 판정·난수·NBT 몸통은 Paper 그대로
            "com/destroystokyo/paper/loottable/PaperLootableInventoryData", "com/destroystokyo/paper/loottable/PaperLootableInventoryData$1", "com/destroystokyo/paper/loottable/PaperLootableInventoryData$2",
            // 충돌 문맥을 처음 물을 때 만드는 감싸개(필드 둘과 바닐라 CollisionContext 호출뿐, 12-23)
            "ca/spottedleaf/moonrise/patches/collisions/CollisionUtil$LazyEntityCollisionContext",
            // 정수 비트 계산(정적 메서드뿐, 상태 없음): GoalSelector 의 깃발 훑기
            "ca/spottedleaf/concurrentutil/util/IntegerUtil",
            // 세계의 가벼운 난수(ServerLevel.simpleRandom): 씨앗 한 칸과 바닐라 난수 계산뿐
            "ca/spottedleaf/moonrise/common/util/SimpleThreadUnsafeRandom",
            // SNBT 파서의 깊이 제한 예외: TagParser.increaseDepth 가 던진다(정적 예외 종류 하나뿐)
            "io/papermc/paper/brigadier/TagParseCommandSyntaxException",
            // 양조기 창의 숫자 세 칸(양조 시간 기본값만 다르다)과 명령 소스 감싸개(모두 넘겨주기만 한다)
            "io/papermc/paper/inventory/BrewingSimpleContainerData", "io/papermc/paper/commands/DelegatingCommandSource",
            // 패킷에 넣을 아이템에서 남이 보면 안 되는 내용을 비우는 코덱(스레드마다 스위치 하나)과, 레지스트리 조회기를 감싼 값 바꾸개
            "io/papermc/paper/util/DataSanitizationUtil", "io/papermc/paper/util/DataSanitizationUtil$DataSanitizer", "io/papermc/paper/util/DataSanitizationUtil$DataSanitizationCodec",
            // 도는 중에 빼고 넣어도 되는 순서 있는 묶음(모음 자료 구조, 12-23): EntityTickList 가 쥔다
            "ca/spottedleaf/moonrise/common/list/IteratorSafeOrderedReferenceSet", "ca/spottedleaf/moonrise/common/list/IteratorSafeOrderedReferenceSet$BaseIterator",
            "ca/spottedleaf/moonrise/common/list/IteratorSafeOrderedReferenceSet$Iterator", "ca/spottedleaf/moonrise/common/list/IteratorSafeOrderedReferenceSet$1",
            "io/papermc/paper/registry/data/util/Conversions",
            // 빛 계산의 정적 도우미(빈 빛 배열 만들기)와 청크 저장 때 뜨는 값 묶음(12-23)
            "ca/spottedleaf/moonrise/patches/starlight/light/StarLightEngine", "ca/spottedleaf/moonrise/patches/starlight/light/StarLightEngine$AxisDirection",
            "ca/spottedleaf/moonrise/patches/starlight/util/SaveUtil", "ca/spottedleaf/moonrise/patches/chunk_system/async_save/AsyncChunkSaveData",
            // 대체 레드스톤 계산기(레벨의 블록을 읽고 쓰기만 한다, 12-23)
            "alternate/current/wire/WireHandler", "alternate/current/wire/WireHandler$Directions", "alternate/current/wire/WireHandler$NodeProvider", "alternate/current/wire/WireNode",
            "alternate/current/wire/WireConnectionManager", "alternate/current/wire/WireConnection", "alternate/current/wire/UpdateOrder", "alternate/current/wire/UpdateOrder$1",
            "alternate/current/wire/UpdateOrder$2", "alternate/current/wire/UpdateOrder$3", "alternate/current/wire/UpdateOrder$4", "alternate/current/wire/SimpleQueue",
            "alternate/current/wire/SimpleQueue$SimpleIterator", "alternate/current/wire/PriorityQueue", "alternate/current/wire/Node", "alternate/current/wire/LevelHelper",
            // 구조물 조각이 상자·스포너를 놓을 때 레벨을 감싸는 것(넘겨주기와 플러그인 변형기 한 겹)과 그 변형기
            "org/bukkit/craftbukkit/util/DelegatedGeneratorAccess", "org/bukkit/craftbukkit/util/TransformerGeneratorAccess",
            "org/bukkit/craftbukkit/util/CraftStructureTransformer", "org/bukkit/craftbukkit/util/CraftStructureTransformer$CraftTransformationState",
            // 주민·꿀벌이 쓰는 관심 지점 찾기(PoiManager·SectionStorage 를 읽는 정적 계산)
            "io/papermc/paper/util/PoiAccess",
            // 청크 빛 한 칸(배열 두 벌과 상태 숫자, 스레드마다 빌려 쓰는 배열 통)
            "ca/spottedleaf/moonrise/patches/starlight/light/SWMRNibbleArray", "ca/spottedleaf/moonrise/patches/starlight/light/SWMRNibbleArray$SaveState",
            // 구조물 확인이 청크마다 적어 두는 잠금 걸린 표 두 가지, Bukkit 난수를 바닐라 난수로 감싼 것, 스레드의 호출 기록을 로그에 적는 것
            "ca/spottedleaf/moonrise/common/map/SynchronisedLong2ObjectMap", "ca/spottedleaf/moonrise/common/map/SynchronisedLong2BooleanMap",
            "org/bukkit/craftbukkit/util/RandomSourceWrapper", "org/bukkit/craftbukkit/util/RandomSourceWrapper$RandomWrapper",
            "io/papermc/paper/util/TraceUtil",
            // 청크 하나의 관심 지점 구역 묶음(배열과 표시 두 칸, NBT 읽고 쓰기)
            "ca/spottedleaf/moonrise/patches/chunk_system/level/poi/PoiChunk",
            // 값을 담는 통 두 가지(순서 있는 묶음, 구역의 무작위 틱 칸)와, 청크마다 둘레 플레이어를 적어 두는 표(2026-12-23)
            "ca/spottedleaf/moonrise/common/list/ReferenceList", "ca/spottedleaf/moonrise/common/list/ReferenceList$1", "ca/spottedleaf/moonrise/common/list/IBlockDataList",
            "ca/spottedleaf/moonrise/common/misc/SingleUserAreaMap", "ca/spottedleaf/moonrise/common/misc/NearbyPlayers", "ca/spottedleaf/moonrise/common/misc/NearbyPlayers$NearbyMapType",
            "ca/spottedleaf/moonrise/common/misc/NearbyPlayers$TrackedChunk", "ca/spottedleaf/moonrise/common/misc/NearbyPlayers$TrackedPlayer",
            // 1.21.3: 청크마다의 덤 자료(참조 수와 가까운 플레이어 표 한 칸)
            "ca/spottedleaf/moonrise/patches/chunk_system/level/chunk/ChunkData",
            // 폭발이 칸마다 적어 두는 값(필드뿐)과, 청크 패킷 하나의 구역 배치 기록(배열과 쓰기·읽기뿐)
            "ca/spottedleaf/moonrise/patches/collisions/ExplosionBlockCache", "io/papermc/paper/antixray/ChunkPacketInfo",
            // 모양 격자의 합치기·견주기 계산과 모양마다 적어 두는 값(배열·레코드뿐, 레벨을 읽는 셋은 손 CollisionUtil 이 갖는다)
            "ca/spottedleaf/moonrise/patches/collisions/CollisionUtil", "ca/spottedleaf/moonrise/patches/collisions/CollisionUtil$1", "ca/spottedleaf/moonrise/patches/collisions/CollisionUtil$MergedVoxelCoordinateList",
            "ca/spottedleaf/moonrise/patches/collisions/shape/CachedShapeData", "ca/spottedleaf/moonrise/patches/collisions/shape/CachedToAABBs",
            "ca/spottedleaf/moonrise/patches/collisions/shape/MergedORCache",
            "ca/spottedleaf/moonrise/common/util/FlatBitsetUtil", "ca/spottedleaf/moonrise/common/util/MixinWorkarounds",
            // 1.21.3: 청크 구역의 무작위 틱 칸(짧은 정수 통), 서버 종류마다 다른 훅(Paper 것은 대부분 빈 몸통)과 그 값
            "ca/spottedleaf/moonrise/common/list/ShortList",
            // 잠그지 않는 LCG 난수(엔티티마다 하나)와, 물이 지나갈 수 있는지 적어 두는 표의 열쇠 레코드
            "ca/spottedleaf/moonrise/common/util/ThreadUnsafeRandom", "ca/spottedleaf/moonrise/patches/collisions/util/FluidOcclusionCacheKey",
            "ca/spottedleaf/moonrise/common/PlatformHooks", "ca/spottedleaf/moonrise/common/PlatformHooks$Holder", "ca/spottedleaf/moonrise/paper/PaperHooks",
            // 1.21.4: PaperHooks 의 청크 시스템 훅 상위 클래스(생성자가 있어야 PlatformHooks.get() 이 선다)
            "ca/spottedleaf/moonrise/paper/util/BaseChunkSystemHooks",
            "ca/spottedleaf/moonrise/common/util/MoonriseConstants");

    private static boolean isLambda(Key k) { return k.name().startsWith(LAMBDA_PREFIX); }

    private static boolean isSlice(Key k) { return k.name().equals("<clinit>"); }

    private static boolean isEnumConst(Key k) { return isSlice(k) && k.desc().startsWith("#e"); }

    int syntheticFields;
    int switchMapClasses;
    int mutableGroups;
    private final List<String[]> pendingMutable = new ArrayList<>();
    private final Map<AbstractInsnNode, Key> clinitSliceOf = new IdentityHashMap<>();
    private final Map<Key, Set<Key>> mutableGroup = new HashMap<>();
    /** 쓰는 쪽 호출만 하는 정적 초기화 문장(아직 조각 아님): 명령 → {서수, 명령들, 최대 스택}. 바뀌는 모음 묶음이 고르면 조각이 된다. */
    private final Map<AbstractInsnNode, Object[]> effectSliceOf = new IdentityHashMap<>();
    private int effectSlices;

    /**
     * 서명표에 없는 Paper 합성 인스턴스 필드(안쪽 클래스의 바깥 참조 this$0, 지역·익명 클래스가 잡은 값 val$…)를 순수 껍데기에 더한다 —
     * 복사한 생성자가 거기에 넣고 복사한 메서드가 읽는다. 값은 생성자가 채우므로 인스턴스 필드 규칙(생성자가 전부 옮겨져야 산다)을 그대로 따른다.
     */
    private void addSyntheticFields() {
        for (String n : List.copyOf(out.keySet())) {
            if (!copyScope(n) || !g.shells.contains(n) || g.existing.has(n) || n.indexOf('$') < 0) continue;
            ClassNode pc = paperNode(n);
            if (pc == null) continue;
            ClassNode sc = new ClassNode();
            new ClassReader(out.get(n)).accept(sc, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            Set<String> have = new HashSet<>();
            for (var f : sc.fields) have.add(f.name + ":" + f.desc);
            List<org.objectweb.asm.tree.FieldNode> add = new ArrayList<>();
            for (var f : pc.fields) {
                if ((f.access & Opcodes.ACC_SYNTHETIC) == 0 || (f.access & Opcodes.ACC_STATIC) != 0) continue;
                if (!have.contains(f.name + ":" + f.desc)) add.add(f);
            }
            if (add.isEmpty()) continue;
            ClassReader cr = new ClassReader(out.get(n));
            ClassWriter cw = new ClassWriter(cr, 0);
            cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public void visitEnd() {
                    for (var f : add) super.visitField(f.access, f.name, f.desc, null, null).visitEnd();
                    super.visitEnd();
                }
            }, 0);
            out.put(n, cw.toByteArray());
            syntheticFields += add.size();
        }
    }

    /**
     * 몹 안쪽 목표(2026-12-22, {@code Bee$BeePollinateGoal})의 바깥 몹 {@code this$0}. 호환 쪽 컴파일은 안 쓰는 바깥 참조를 필드로 남기지 않지만 Paper
     * 몸통은 이 필드로 몹을 본다. 필드를 더하고 보기 생성자({@code (바깥, ShimCtor)})가 받은 몹을 넣게 한다. 플러그인이 만든 목표는 Paper 생성자가 넣는다.
     */
    private void addGoalOuters() {
        for (String n : List.copyOf(out.keySet())) {
            int cut = n.lastIndexOf('$');
            if (cut < 0 || !copyScope(n) || !g.existing.has(n) || !menus.isGoal(n)) continue;
            String outer = "L" + n.substring(0, cut) + ";", viewCtor = "(" + outer + SHIM_CTOR + ")V";
            ClassNode pc = paperNode(n);
            if (pc == null || !declared(n).contains("<init>" + viewCtor)) continue;
            var field = pc.fields.stream().filter(f -> f.name.startsWith("this$") && f.desc.equals(outer) && (f.access & Opcodes.ACC_SYNTHETIC) != 0).findFirst().orElse(null);
            if (field == null) continue;
            ClassNode cn = new ClassNode();
            new ClassReader(out.get(n)).accept(cn, 0);
            if (cn.fields.stream().anyMatch(f -> f.name.equals(field.name))) continue;
            cn.fields.add(new org.objectweb.asm.tree.FieldNode(field.access, field.name, field.desc, null, null));
            for (MethodNode m : cn.methods) {
                if (!m.name.equals("<init>") || !m.desc.equals(viewCtor)) continue;
                InsnList put = new InsnList();
                put.add(new VarInsnNode(Opcodes.ALOAD, 0));
                put.add(new VarInsnNode(Opcodes.ALOAD, 1));
                put.add(new FieldInsnNode(Opcodes.PUTFIELD, n, field.name, field.desc));
                m.instructions.insert(put);
                m.maxStack = Math.max(m.maxStack, 2);
            }
            ClassWriter cw = new ClassWriter(0);
            cn.accept(cw);
            out.put(n, cw.toByteArray());
            goalOuters.add(n + "." + field.name + ":" + field.desc);
            syntheticFields++;
        }
    }

    /** {@link #addGoalOuters} 가 더한 필드: 보기든 플러그인이 만든 것이든 생성자가 채우므로 몸통에 보기 가드가 필요 없다. */
    private final Set<String> goalOuters = new HashSet<>();

    /**
     * 안쪽 클래스가 바깥 클래스의 물려받은 보호 멤버(다른 꾸러미 상위의 것)를 쓰는 통로 {@code access$숫자}(2026-12-22, 벌·벡스 목표의 길찾기·움직임 제어): 컴파일러가 만든
     * 정적 메서드라 서명표에 없어 안쪽 클래스 몸통이 전부 막혔다. 던지는 껍데기로 더해 두면 보통 메서드처럼 Paper 몸통을 받는다.
     */
    private void addInnerAccess() {
        for (String n : List.copyOf(out.keySet())) {
            if (!copyScope(n)) continue;
            ClassNode pc = paperNode(n);
            if (pc == null || (pc.access & Opcodes.ACC_INTERFACE) != 0) continue;
            if (pc.methods.stream().noneMatch(m -> m.name.startsWith("access$"))) continue;
            Set<String> have = declared(n);
            List<MethodNode> add = new ArrayList<>();
            for (MethodNode m : pc.methods) {
                if (m.name.startsWith("access$") && (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC)) == (Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC)
                        && !have.contains(m.name + m.desc)) add.add(m);
            }
            if (add.isEmpty()) continue;
            ClassReader cr = new ClassReader(out.get(n));
            ClassWriter cw = new ClassWriter(cr, 0);
            cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public void visitEnd() {
                    for (MethodNode m : add) {
                        MethodVisitor mv = super.visitMethod(m.access, m.name, m.desc, null, null);
                        mv.visitAnnotation(FullShells.SHELL_MEMBER, false).visitEnd();
                        mv.visitCode();
                        mv.visitLdcInsn(n.replace('/', '.') + "#" + m.name + m.desc);
                        mv.visitMethodInsn(Opcodes.INVOKESTATIC, FullShells.SHELL_HELPER, "unsupported", "(Ljava/lang/String;)Ljava/lang/RuntimeException;", false);
                        mv.visitInsn(Opcodes.ATHROW);
                        mv.visitMaxs(1, (Type.getArgumentsAndReturnSizes(m.desc) >> 2) - 1);
                        mv.visitEnd();
                    }
                    super.visitEnd();
                }
            }, 0);
            out.put(n, cw.toByteArray());
        }
    }

    /**
     * 컴파일러가 만든 열거형 switch 표 클래스(`X$1` 의 `$SwitchMap$…` 정적 int 배열)를 Paper 그대로 채운다. 서명표에 없어 빈 껍데기라 그 표를 읽는
     * 메서드가 전부 막혔다. 초기화는 열거형 values()·상수·ordinal() 과 배열 쓰기뿐이고 상수가 없으면 NoSuchFieldError 를 받아 건너뛴다(javac 의 원래 뜻).
     * 열거형 values() 가 살아 있고 상수가 값 없는 껍데기 필드가 아닐 때만 옮긴다(아니면 초기화가 던진다).
     */
    private void addSwitchMaps() {
        for (String n : List.copyOf(out.keySet())) {
            if (!copyScope(n) || !g.shells.contains(n) || g.existing.has(n) || n.indexOf('$') < 0) continue;
            ClassNode pc = paperNode(n);
            if (pc == null || pc.fields.isEmpty() || pc.methods.size() != 1 || !pc.methods.get(0).name.equals("<clinit>")) continue;
            boolean ok = true;
            for (var f : pc.fields) {
                if ((f.access & (Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC)) != (Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC)
                        || !f.name.startsWith("$SwitchMap$") || !f.desc.equals("[I")) ok = false;
            }
            ClassNode sc = new ClassNode();
            new ClassReader(out.get(n)).accept(sc, ClassReader.SKIP_DEBUG);
            if (!ok || !sc.fields.isEmpty() || !sc.methods.isEmpty()) continue;
            MethodNode cl = pc.methods.get(0);
            for (TryCatchBlockNode tc : cl.tryCatchBlocks) if (!"java/lang/NoSuchFieldError".equals(tc.type)) ok = false;
            for (AbstractInsnNode in : cl.instructions) {
                if (!ok) break;
                int op = in.getOpcode();
                if (op < 0) continue;
                switch (in) {
                    case FieldInsnNode fi when fi.owner.equals(n) -> ok = fi.name.startsWith("$SwitchMap$");
                    case FieldInsnNode fi when op == Opcodes.GETSTATIC -> ok = switchEnumConstant(fi.owner, fi.name, fi.desc);
                    case MethodInsnNode mi when op == Opcodes.INVOKESTATIC && mi.name.equals("values") -> ok = switchEnumValues(mi.owner, mi.desc);
                    case MethodInsnNode mi when op == Opcodes.INVOKEVIRTUAL && mi.name.equals("ordinal") && mi.desc.equals("()I") -> ok = switchEnum(mi.owner) != null;
                    case JumpInsnNode ji -> ok = op == Opcodes.GOTO;
                    case VarInsnNode vi -> ok = op == Opcodes.ASTORE;
                    default -> ok = op == Opcodes.ARRAYLENGTH || op == Opcodes.NEWARRAY || op == Opcodes.IASTORE || op == Opcodes.RETURN
                            || (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) || op == Opcodes.BIPUSH || op == Opcodes.SIPUSH;
                }
            }
            if (!ok) continue;
            for (var f : pc.fields) sc.fields.add(new org.objectweb.asm.tree.FieldNode(f.access, f.name, f.desc, null, null));
            sc.methods.add(cl);
            ClassWriter cw = new ClassWriter(0);
            sc.accept(cw);
            out.put(n, cw.toByteArray());
            switchMapClasses++;
        }
    }

    private Model switchEnum(String e) {
        Model m = model(e);
        return m == null || m.initTrap || (m.access & Opcodes.ACC_ENUM) == 0 ? null : m;
    }

    private boolean switchEnumValues(String e, String desc) {
        Model m = switchEnum(e);
        String k = "values" + desc;
        return m != null && desc.equals("()[L" + e + ";") && m.methods.containsKey(k) && !m.shellMethods.contains(k);
    }

    /** 상수가 없으면 NoSuchFieldError 로 건너뛰니 괜찮다. 있으면 값이 있어야 한다(껍데기 값 없는 필드면 ordinal() 이 NPE). */
    private boolean switchEnumConstant(String e, String name, String desc) {
        Model m = switchEnum(e);
        return m != null && desc.equals("L" + e + ";") && !m.shellFields.contains(name + ":" + desc);
    }

    /**
     * Paper <clinit> 을 스택이 빈 자리마다 잘라 값 없는 정적 필드를 넣는 조각을 후보로 올린다. 조각은 곧아야 하고(분기·지역 변수·try·throw 없음),
     * 자기 클래스 필드에 넣는 것이 전부 값 없는 껍데기 필드여야 하며, 그 필드는 Paper <clinit> 에서 한 번만 넣어져야 한다.
     */
    private void planSlices(String n, Model m) {
        Set<String> want = new HashSet<>();
        for (String f : m.shellFields) if ((m.fields.get(f) & Opcodes.ACC_STATIC) != 0) want.add(f);
        Set<String> enumCtor = shellEnumCtors(n, m);
        if (want.isEmpty() && enumCtor == null) return;
        ClassNode pc = paperNode(n);
        MethodNode cl = null;
        if (pc != null) for (MethodNode mn : pc.methods) if (mn.name.equals("<clinit>")) cl = mn;
        if (cl == null || !singleExit(n)) return;
        Frame<BasicValue>[] fr;
        try {
            fr = new Analyzer<>(new BasicInterpreter()).analyze(n, cl);
        } catch (AnalyzerException e) {
            return;
        }
        AbstractInsnNode[] ins = cl.instructions.toArray();
        boolean[] inTry = new boolean[ins.length];
        for (TryCatchBlockNode tc : cl.tryCatchBlocks) {
            for (int i = cl.instructions.indexOf(tc.start); i < cl.instructions.indexOf(tc.end); i++) inTry[i] = true;
        }
        // 분기가 건너가는 자리는 경계가 아니다(스택이 비어 있어도 — 삼항 연산의 한쪽 가지만 잘리지 않게)
        boolean[] crossed = new boolean[ins.length + 1];
        for (int j = 0; j < ins.length; j++) {
            List<org.objectweb.asm.tree.LabelNode> targets = new ArrayList<>();
            switch (ins[j]) {
                case JumpInsnNode ji -> targets.add(ji.label);
                case TableSwitchInsnNode ts -> { targets.add(ts.dflt); targets.addAll(ts.labels); }
                case LookupSwitchInsnNode ls -> { targets.add(ls.dflt); targets.addAll(ls.labels); }
                default -> { }
            }
            for (var t : targets) {
                int ti = cl.instructions.indexOf(t);
                for (int x = Math.min(j, ti) + 1; x <= Math.max(j, ti); x++) crossed[x] = true;
            }
        }
        for (TryCatchBlockNode tc : cl.tryCatchBlocks) {
            int h = cl.instructions.indexOf(tc.handler);
            for (int x = cl.instructions.indexOf(tc.start) + 1; x <= Math.max(h, cl.instructions.indexOf(tc.end)); x++) crossed[x] = true;
        }
        joinLocals(n, cl, ins, crossed, enumCtor != null);
        Map<String, Integer> puts = new HashMap<>();
        for (AbstractInsnNode in : ins) {
            if (in instanceof FieldInsnNode fi && fi.getOpcode() == Opcodes.PUTSTATIC && fi.owner.equals(n)) puts.merge(fi.name + ":" + fi.desc, 1, Integer::sum);
        }
        List<AbstractInsnNode> cur = new ArrayList<>();
        List<Object[]> effects = new ArrayList<>();   // 표를 채울 수 있는 문장: {번호, 옮길 명령들이나 이미 만든 조각(못 옮기면 null), 최대 스택, 원래 명령들}
        boolean bad = false;
        int idx = 0, from = 0;
        Map<Integer, Object[]> consts = new TreeMap<>();   // 서수 → {상수 이름, 곧은 몸통}
        for (int i = 0; i <= ins.length; i++) {
            AbstractInsnNode in = i < ins.length ? ins[i] : null;
            boolean real = in != null && in.getOpcode() >= 0;
            if (in == null || (real && !crossed[i] && fr[i] != null && fr[i].getStackSize() == 0)) {
                List<AbstractInsnNode> origin = cur;
                if (!cur.isEmpty() && bad && !want.isEmpty()) {
                    List<AbstractInsnNode> call = outline(n, pc, cl, from, i, inTry, idx);   // 분기·지역 변수가 있는 문장(for 로 표 채우기, 삼항 값)은 메서드로 떼어 부른다
                    if (call != null) {
                        cur = call;
                        bad = false;
                    } else if (cur.stream().noneMatch(x -> x.getOpcode() == Opcodes.RETURN)) effects.add(new Object[] {idx++, null, 0, origin});
                }
                if (!cur.isEmpty() && !bad) {
                    Key sk = want.isEmpty() ? null : addSlice(n, idx++, cur, want, puts, cl.maxStack);
                    if (!want.isEmpty()) {
                        boolean stores = cur.stream().anyMatch(x -> x.getOpcode() == Opcodes.PUTSTATIC);   // A = register(new X()) 처럼 넣으면서 표도 채우는 문장
                        // 이미 값이 있는 필드(명세·손)에 넣는 문장은 그쪽이 표도 채웠다고 본다(StaticTableOracleTest 가 내용을 견준다)
                        boolean given = cur.stream().anyMatch(x -> x instanceof FieldInsnNode fi && x.getOpcode() == Opcodes.PUTSTATIC && !want.contains(fi.name + ":" + fi.desc));
                        if (sk != null || !given) effects.add(new Object[] {idx - 1, sk != null ? sk : stores ? null : cur, cl.maxStack, origin});
                    }
                    if (sk != null) for (AbstractInsnNode c : origin) clinitSliceOf.put(c, sk);
                    else if (enumCtor != null && origin.stream().anyMatch(x -> x instanceof FieldInsnNode fi && x.getOpcode() == Opcodes.PUTSTATIC)) enumConstSlice(n, enumCtor, cur, consts);
                    else if (!want.isEmpty() && (writerCallOnly(n, cur) || ownTableWrite(n, origin))) {
                        // 필드에 넣지 않고 자기 클래스 정적 메서드 하나만 부르는 문장(register(…)) — 바뀌는 모음의 쓰는 쪽이면 그 모음 묶음이 옮긴다(checkMutableGroup)
                        Object[] e = {idx - 1, new ArrayList<>(cur), cl.maxStack};
                        for (AbstractInsnNode c : origin) effectSliceOf.put(c, e);
                    }
                }
                cur = new ArrayList<>();
                bad = false;
                from = i;
            }
            if (!real) continue;
            int op = in.getOpcode();
            if (fr[i] == null || inTry[i] || in instanceof JumpInsnNode || in instanceof TableSwitchInsnNode || in instanceof LookupSwitchInsnNode
                    || in instanceof VarInsnNode || in instanceof IincInsnNode || op == Opcodes.ATHROW || (op >= Opcodes.IRETURN && op <= Opcodes.RETURN)) {
                bad = true;
            }
            cur.add(in);
        }
        if (enumCtor != null) enumConstGroup(n, m, enumCtor, consts, cl.maxStack);
        if (!effects.isEmpty()) fillGroups(n, pc, effects);
    }

    /**
     * 지역 변수에 담아 채운 뒤 필드에 넣는 여러 문장(list = new …; for (…) list.add(…); F = list.toArray())을 한 문장으로 묶는다: 넣는 자리와 읽는 자리
     * 사이는 경계가 아니다. 그 사이에 정적 필드를 넣는 문장이 있으면 그대로 둔다(따로 옮길 수 있는 값까지 한데 묶여 못 옮기게 된다).
     * 묶은 문장이 필드에 넣지도 자기 정적 표를 채우지도 않으면(표를 돌며 원소의 필드만 채우는 for) 묶지 않는다 — 읽기만 한 표까지 "못 옮기는 문장이 채우는 표"가 된다.
     */
    private void joinLocals(String n, MethodNode cl, AbstractInsnNode[] ins, boolean[] crossed, boolean enumClass) {
        boolean loads = false;
        for (AbstractInsnNode in : ins) loads |= in instanceof VarInsnNode v && v.getOpcode() >= Opcodes.ILOAD && v.getOpcode() <= Opcodes.ALOAD;
        if (!loads) return;
        Frame<org.objectweb.asm.tree.analysis.SourceValue>[] fr;
        try {
            fr = new Analyzer<>(new org.objectweb.asm.tree.analysis.SourceInterpreter()).analyze(n, cl);
        } catch (AnalyzerException e) {
            return;
        }
        int[] putsBefore = new int[ins.length + 1];
        for (int i = 0; i < ins.length; i++) putsBefore[i + 1] = putsBefore[i] + (ins[i].getOpcode() == Opcodes.PUTSTATIC ? 1 : 0);
        boolean[] joined = crossed.clone();
        for (int j = 0; j < ins.length; j++) {
            if (fr[j] == null || !(ins[j] instanceof VarInsnNode v) || v.getOpcode() < Opcodes.ILOAD || v.getOpcode() > Opcodes.ALOAD) continue;
            for (AbstractInsnNode store : fr[j].getLocal(v.var).insns) {
                int i = cl.instructions.indexOf(store);
                if (i < j && putsBefore[i] == putsBefore[j]) for (int x = i + 1; x <= j; x++) joined[x] = true;
            }
        }
        for (int from = 0, i = 1; i <= ins.length; i++) {
            if (i < ins.length && (joined[i] || ins[i].getOpcode() < 0 || fr[i] == null || fr[i].getStackSize() != 0)) continue;
            if (putsBefore[from] < putsBefore[i] || enumClass && fillsOwnTable(n, cl, ins, from, i)) System.arraycopy(joined, from, crossed, from, i - from);
            from = i;
        }
    }

    /** [from, to) 가 자기 클래스 정적 표를 채우는가(for (X x : values()) TABLE.put(…) — 열거형의 번호 표). */
    private boolean fillsOwnTable(String n, MethodNode cl, AbstractInsnNode[] ins, int from, int to) {
        for (int i = from; i < to; i++) {
            if (!(ins[i] instanceof FieldInsnNode fi) || fi.getOpcode() != Opcodes.GETSTATIC || !fi.owner.equals(n)) continue;
            List<AbstractInsnNode> writes = fieldEscapes(n, cl, fi.name, fi.desc);
            if (writes != null) for (AbstractInsnNode w : writes) {
                int at = cl.instructions.indexOf(w);
                if (at >= from && at < to) return true;
            }
        }
        return false;
    }

    /**
     * 분기·지역 변수가 있는 정적 초기화 문장 [from, to) 을 자기 클래스의 합성 메서드로 떼어 내고, 그것을 부르는 곧은 문장을 준다. 끝에서 자기 필드 하나에
     * 넣는 문장이면 그 값을 돌려주는 메서드다. try 안이거나 앞 문장의 지역 변수를 읽거나 중간에서 필드에 넣으면 null.
     */
    private List<AbstractInsnNode> outline(String n, ClassNode pc, MethodNode cl, int from, int to, boolean[] inTry, int idx) {
        AbstractInsnNode[] ins = cl.instructions.toArray();
        Set<Integer> stored = new HashSet<>();
        FieldInsnNode put = null;
        for (int i = from; i < to; i++) {
            AbstractInsnNode in = ins[i];
            int op = in.getOpcode();
            if (inTry[i] || put != null && op >= 0 || op == Opcodes.ATHROW || op >= Opcodes.IRETURN && op <= Opcodes.RETURN) return null;
            if (in instanceof VarInsnNode v) {
                if (op >= Opcodes.ISTORE && op <= Opcodes.ASTORE) stored.add(v.var);
                else if (!stored.contains(v.var)) return null;
            } else if (in instanceof IincInsnNode v && !stored.contains(v.var)) return null;
            if (op == Opcodes.PUTSTATIC) put = (FieldInsnNode) in;
        }
        if (put != null && !put.owner.equals(n)) return null;
        MethodNode frames = expandedClinit(n);
        if (frames == null || frames.instructions.size() != ins.length) return null;
        boolean itf = (pc.access & Opcodes.ACC_INTERFACE) != 0;
        MethodNode mn = new MethodNode(Opcodes.ASM9, Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, LAMBDA_PREFIX + "init$" + idx,
                put == null ? "()V" : "()" + put.desc, null, null);
        Map<org.objectweb.asm.tree.LabelNode, org.objectweb.asm.tree.LabelNode> labels = new HashMap<>();
        for (AbstractInsnNode in : frames.instructions) if (in instanceof org.objectweb.asm.tree.LabelNode l) labels.put(l, new org.objectweb.asm.tree.LabelNode());
        for (int i = from; i < to; i++) {
            AbstractInsnNode in = frames.instructions.get(i);
            if (put != null && in.getOpcode() == Opcodes.PUTSTATIC) mn.instructions.add(new InsnNode(Type.getType(put.desc).getOpcode(Opcodes.IRETURN)));
            else if (in instanceof org.objectweb.asm.tree.FrameNode f) mn.instructions.add(ownLocals(f, stored, labels));
            else mn.instructions.add(in.clone(labels));
        }
        if (put == null) mn.instructions.add(new InsnNode(Opcodes.RETURN));
        mn.maxStack = cl.maxStack;
        mn.maxLocals = cl.maxLocals;
        pc.methods.add(mn);
        List<AbstractInsnNode> call = new ArrayList<>();
        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, n, mn.name, mn.desc, itf));
        if (put != null) call.add(new FieldInsnNode(Opcodes.PUTSTATIC, n, put.name, put.desc));
        return call;
    }

    private String expandedOf;
    private MethodNode expanded;

    /** Paper 정적 초기화를 펼친 프레임으로 읽은 것(명령 자리는 {@link #paperNode} 와 같다). */
    private MethodNode expandedClinit(String n) {
        if (n.equals(expandedOf)) return expanded;
        expandedOf = n;
        expanded = null;
        ZipFile src = vanillaBodied(n) ? vanilla : paper;
        try (InputStream in = src.getInputStream(src.getEntry(n + ".class"))) {
            ClassNode cn = new ClassNode();
            new ClassReader(in.readAllBytes()).accept(cn, ClassReader.SKIP_DEBUG | ClassReader.EXPAND_FRAMES);
            for (MethodNode mn : cn.methods) if (mn.name.equals("<clinit>")) expanded = mn;
        } catch (IOException x) {
            throw new java.io.UncheckedIOException(x);
        }
        return expanded;
    }

    /** 떼어 낸 메서드의 프레임: 그 문장이 넣은 지역 변수만 남긴다. */
    private static org.objectweb.asm.tree.FrameNode ownLocals(org.objectweb.asm.tree.FrameNode f, Set<Integer> stored,
            Map<org.objectweb.asm.tree.LabelNode, org.objectweb.asm.tree.LabelNode> labels) {
        List<Object> local = new ArrayList<>();
        int slot = 0;
        for (Object o : f.local) {
            boolean wide = Opcodes.LONG.equals(o) || Opcodes.DOUBLE.equals(o);
            if (stored.contains(slot)) local.add(o instanceof org.objectweb.asm.tree.LabelNode l ? labels.get(l) : o);
            else for (int i = 0; i < (wide ? 2 : 1); i++) local.add(Opcodes.TOP);
            slot += wide ? 2 : 1;
        }
        while (!local.isEmpty() && Opcodes.TOP.equals(local.get(local.size() - 1))) local.remove(local.size() - 1);
        List<Object> stack = new ArrayList<>();
        for (Object o : f.stack) stack.add(o instanceof org.objectweb.asm.tree.LabelNode l ? labels.get(l) : o);
        return new org.objectweb.asm.tree.FrameNode(Opcodes.F_NEW, local.size(), local.toArray(), stack.size(), stack.toArray());
    }

    /**
     * 배열·fastutil 표처럼 만든 뒤 다른 문장이 채우는 정적 값(BlockStateData.MAP 은 bootstrap0()… 이 채운다): 그 필드에 닿는 문장도 함께 옮긴다.
     * 하나라도 못 옮기면 그 필드는 비워 둔다 — 덜 찬 표는 조용히 틀린 답을 준다. 바뀌는 모음 형식({@link #mutableState})은 checkMutableGroup 이 같은 일을 한다.
     */
    private void fillGroups(String n, ClassNode pc, List<Object[]> effects) {
        for (Object[] e : effects) {
            @SuppressWarnings("unchecked") List<AbstractInsnNode> origin = (List<AbstractInsnNode>) e[3];
            Set<Key> mains = new LinkedHashSet<>();
            for (String f : touchedStatics(n, pc, origin)) {
                Key main = fieldSlice.get(n + "." + f);
                String desc = f.substring(f.indexOf(':') + 1);
                if (main != null && !main.equals(e[1]) && alive.contains(main) && filledLater(desc)) mains.add(main);
            }
            if (mains.isEmpty()) continue;
            if (e[1] == null) {
                for (Key main : mains) {
                    alive.remove(main);
                    removedWhy.put(main, "a static table is also filled by a statement that cannot be sliced");
                    removedOn.put(main, main.id());
                }
                continue;
            }
            if (e[1] instanceof Key slice) {   // 값도 넣는 조각: 표는 이 조각이 살아야 산다(조각이 표를 쓰는 쪽은 몸통 의존이 이미 본다)
                for (Key main : mains) mutableGroup.merge(main, Set.of(slice), BodyCopies::union);
                continue;
            }
            Key k = effectSlice(n, e, mains.iterator().next());
            for (Key main : mains) {
                mutableGroup.merge(k, Set.of(main), BodyCopies::union);
                mutableGroup.merge(main, Set.of(k), BodyCopies::union);
            }
        }
    }

    private static Set<Key> union(Set<Key> a, Set<Key> b) {
        Set<Key> out = new LinkedHashSet<>(a);
        out.addAll(b);
        return out;
    }

    /** 만든 뒤 채우는 값의 형식: 배열, fastutil 모음, 번호 표. */
    private static boolean filledLater(String desc) {
        return desc.startsWith("[") || desc.startsWith("Lit/unimi/dsi/fastutil/") || desc.equals("Lnet/minecraft/core/IdMapper;")
                || desc.startsWith("Lcom/google/common/collect/") && !desc.startsWith("Lcom/google/common/collect/Immutable");
    }

    /** 문장이 읽는 자기 클래스 정적 필드(자기 메서드를 부르면 그 안까지). */
    private Set<String> touchedStatics(String n, ClassNode pc, List<AbstractInsnNode> code) {
        Set<String> out = new LinkedHashSet<>(), seen = new HashSet<>();
        ArrayDeque<Object> todo = new ArrayDeque<>(List.of(code));
        while (!todo.isEmpty()) {
            Object at = todo.poll();
            @SuppressWarnings("unchecked") Iterable<AbstractInsnNode> body = at instanceof MethodNode mn ? mn.instructions : (List<AbstractInsnNode>) at;
            for (AbstractInsnNode in : body) {
                List<String> calls = new ArrayList<>();
                if (in instanceof FieldInsnNode fi && fi.getOpcode() == Opcodes.GETSTATIC && fi.owner.equals(n)) {
                    List<AbstractInsnNode> w = at instanceof MethodNode mn ? fieldEscapes(n, mn, fi.name, fi.desc) : null;
                    if (w == null || !w.isEmpty()) out.add(fi.name + ":" + fi.desc);   // 읽기만 하는 메서드는 채우는 것이 아니다
                }
                else if (in instanceof MethodInsnNode mi && mi.owner.equals(n)) calls.add(mi.name + mi.desc);
                else if (in instanceof InvokeDynamicInsnNode id) for (Object a : id.bsmArgs) if (a instanceof Handle h && h.getOwner().equals(n)) calls.add(h.getName() + h.getDesc());
                for (String c : calls) if (seen.add(c)) for (MethodNode mn : pc.methods) if ((mn.name + mn.desc).equals(c)) todo.add(mn);
            }
        }
        return out;
    }

    /** 생성 열거형 껍데기의 (String,int…) 생성자 서술자들(전부 던지는 껍데기일 때). 손 열거형·채운 열거형(FillTable 리터럴 인자)은 null. */
    private Set<String> shellEnumCtors(String n, Model m) {
        if ((m.access & Opcodes.ACC_ENUM) == 0 || !m.generated || !"java/lang/Enum".equals(m.superName)) return null;
        Set<String> ctors = new HashSet<>();
        for (String k : m.methods.keySet()) {
            if (!k.startsWith("<init>(")) continue;
            // 상수마다 몸통이 있으면 생성자가 이미 채워졌어도(리터럴 인자) 상수를 몸통 클래스로 만들어야 상수별 메서드가 돈다
            if (!k.startsWith("<init>(Ljava/lang/String;I") || !m.shellMethods.contains(k) && enumBodyClasses(n).isEmpty()) return null;
            ctors.add(k.substring(6));
        }
        return ctors.isEmpty() ? null : ctors;
    }

    /**
     * 손 열거형의 Paper 생성자(2026-12-23): 상수는 손 클래스가 스스로 만들고, Paper 생성자가 채우는 필드를 손 클래스가 모두 든다 — 상수를 리플렉션으로 더하는
     * 플러그인만 부르므로 본문을 그대로 쓴다. 필드가 하나라도 없으면 그 필드를 읽는 몸통이 손 상수의 빈 값을 읽게 되니 옮기지 않는다.
     */
    private boolean handEnumCtor(Model m, Key k) {
        MethodNode mn = m.hand ? paperMethod(k) : null;
        if (mn == null) return false;
        for (AbstractInsnNode in : mn.instructions) {
            if (!(in instanceof FieldInsnNode fi) || fi.getOpcode() != Opcodes.PUTFIELD) continue;
            String f = fi.name + ":" + fi.desc;
            if (!m.fields.containsKey(f) || m.shellFields.contains(f)) return false;
        }
        return true;
    }

    /** 열거형 n 의 상수 몸통 클래스들(Paper 가 n 의 익명 하위로 만들고, 껍데기도 같은 상위로 있는 것). */
    private Set<String> enumBodyClasses(String n) {
        Set<String> out = new java.util.TreeSet<>();
        for (String s : subs().getOrDefault(n, List.of())) {
            Model sm = s.startsWith(n + "$") && Character.isDigit(s.charAt(n.length() + 1)) ? model(s) : null;
            if (sm != null && sm.generated && !sm.initTrap && n.equals(sm.superName)) out.add(s);
        }
        return out;
    }

    /** Paper 상수 하나 만들기: new 자기(이름, 서수, 인자…) → putstatic 자기.상수. 인자 코드는 곧은 조각 규칙 그대로. */
    private void enumConstSlice(String n, Set<String> ctors, List<AbstractInsnNode> code, Map<Integer, Object[]> consts) {
        List<AbstractInsnNode> real = new ArrayList<>();
        for (AbstractInsnNode in : code) if (in.getOpcode() >= 0) real.add(in);
        if (real.size() < 6) return;
        if (!(real.get(0) instanceof TypeInsnNode t0 && t0.getOpcode() == Opcodes.NEW)) return;
        boolean body = !t0.desc.equals(n);   // 상수 몸통 클래스(new X$1(이름, 서수, 인자…))
        if (body && !enumBodyClasses(n).contains(t0.desc)) return;
        if (real.get(1).getOpcode() != Opcodes.DUP || !(real.get(2) instanceof LdcInsnNode l2 && l2.cst instanceof String name)) return;
        Integer ord = intConst(real.get(3));
        AbstractInsnNode last = real.get(real.size() - 1), call = real.get(real.size() - 2);
        if (ord == null || !fieldIs(last, Opcodes.PUTSTATIC, n, name, "L" + n + ";")) return;
        if (!(call instanceof MethodInsnNode mi && mi.getOpcode() == Opcodes.INVOKESPECIAL && mi.owner.equals(t0.desc) && mi.name.equals("<init>")
                && (body ? mi.desc.startsWith("(Ljava/lang/String;I") : ctors.contains(mi.desc)))) return;
        for (int i = 0; i < real.size() - 1; i++) if (real.get(i).getOpcode() == Opcodes.PUTSTATIC) return;
        MethodNode mn = new MethodNode(Opcodes.ASM9, Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        for (AbstractInsnNode in : code) mn.instructions.add(in.clone(Map.of()));
        mn.instructions.add(new InsnNode(Opcodes.RETURN));
        consts.put(ord, new Object[] {name, mn, body ? new Key(t0.desc, "<init>", mi.desc) : null});
    }

    private static Integer intConst(AbstractInsnNode in) {
        int op = in.getOpcode();
        if (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) return op - Opcodes.ICONST_0;
        if (in instanceof IntInsnNode ii && (op == Opcodes.BIPUSH || op == Opcodes.SIPUSH)) return ii.operand;
        if (in instanceof LdcInsnNode l && l.cst instanceof Integer v) return v;
        return null;
    }

    /** 상수 조각이 껍데기 상수와 이름·서수까지 하나씩 맞을 때만 생성자·조각을 후보로(하나라도 빠지면 아무것도 안 옮긴다). */
    private void enumConstGroup(String n, Model m, Set<String> ctors, Map<Integer, Object[]> consts, int maxStack) {
        List<String> gen = new ArrayList<>();
        ClassNode cn = new ClassNode();
        new ClassReader(out.get(n)).accept(cn, ClassReader.SKIP_DEBUG);
        for (MethodNode mn : cn.methods) {
            if (!mn.name.equals("<clinit>")) continue;
            for (AbstractInsnNode in : mn.instructions) {
                if (in instanceof FieldInsnNode fi && fi.getOpcode() == Opcodes.PUTSTATIC && fi.owner.equals(n) && fi.desc.equals("L" + n + ";")
                        && (m.fields.getOrDefault(fi.name + ":" + fi.desc, 0) & Opcodes.ACC_ENUM) != 0) gen.add(fi.name);
            }
        }
        if (gen.isEmpty() || gen.size() != consts.size()) return;
        for (int i = 0; i < gen.size(); i++) {
            Object[] c = consts.get(i);
            if (c == null || !gen.get(i).equals(c[0])) return;
        }
        List<Key> keys = new ArrayList<>();
        for (int i = 0; i < gen.size(); i++) {
            Key k = new Key(n, "<clinit>", "#e" + i);
            slices.put(k, (MethodNode) consts.get(i)[1]);
            sliceFields.put(k, List.of(gen.get(i) + ":L" + n + ";"));
            keys.add(k);
            alive.add(k);
        }
        clinitStack.merge(n, maxStack, Math::max);
        enumConstSlices.put(n, keys);
        for (String c : ctors) enumCtors.add(new Key(n, "<init>", c));
        List<Key> needs = new ArrayList<>();
        for (Object[] c : consts.values()) {
            if (!(c[2] instanceof Key bc)) continue;
            enumCtors.add(bc);
            enumConstSlices.put(bc.owner(), keys);
            if (!enumBodies.computeIfAbsent(n, x -> new java.util.TreeSet<>()).add(bc.owner())) continue;
            Model bm = model(bc.owner());
            for (String k : bm.shellMethods) {
                if (k.startsWith("<") || !m.methods.containsKey(k) || m.shellMethods.contains(k)) continue;
                int p = k.indexOf('(');
                needs.add(new Key(bc.owner(), k.substring(0, p), k.substring(p)));
            }
        }
        if (!needs.isEmpty()) enumBodyNeeds.put(n, needs);
    }

    private Key addSlice(String n, int idx, List<AbstractInsnNode> code, Set<String> want, Map<String, Integer> puts, int maxStack) {
        List<String> fields = new ArrayList<>();
        String mutable = null;
        for (AbstractInsnNode in : code) {
            if (in instanceof FieldInsnNode fi && fi.getOpcode() == Opcodes.PUTSTATIC && fi.owner.equals(n)) {
                String f = fi.name + ":" + fi.desc;
                if (!want.contains(f) || puts.getOrDefault(f, 0) != 1) return null;   // 값 있는 필드를 덮거나 여러 번 넣는 조각은 안 된다
                // 바닐라가 초기화 뒤에 바꾸는 상태(캐시·모음·카운터, 다른 곳에서 다시 넣는 필드)는 처음 값이 지금 값이 아니다 — 서버 쪽 객체에 잇는 몫
                if (!ownState(n, fi.name) && writtenOutsideClinit().contains(n + "." + f)) return null;
                if (mutableState(fi.desc) && !immutableValue(code, in)) {
                    if (mutable != null) return null;
                    mutable = f;
                }
                fields.add(f);
            }
        }
        if (fields.isEmpty()) return null;   // 필드에 넣지 않는 조각(부수 효과만)은 옮기지 않는다
        Key k = new Key(n, "<clinit>", "#" + idx);
        MethodNode mn = new MethodNode(Opcodes.ASM9, Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        for (AbstractInsnNode in : code) mn.instructions.add(in.clone(Map.of()));
        mn.instructions.add(new InsnNode(Opcodes.RETURN));
        mn.maxStack = maxStack;
        slices.put(k, mn);
        sliceFields.put(k, fields);
        for (String f : fields) fieldSlice.put(n + "." + f, k);
        clinitStack.merge(n, maxStack, Math::max);
        alive.add(k);
        staticCandidates += fields.size();
        if (mutable != null) pendingMutable.add(new String[] {n, mutable, k.desc()});
        return k;
    }

    /**
     * 모음 형식 필드라도 넣는 값이 바뀌지 않는 모음이면 처음 값이 곧 지금 값이다: 바로 앞 명령이 불변 모음을 만드는 호출(Guava Immutable*·List/Set/Map.of·
     * copyOf·Collections.unmodifiable·empty*·Stream.toList)이거나, 조각 전체가 다른 클래스 정적 필드를 그대로 옮기는 것(같은 객체를 나눠 씀 — Paper 와 같다).
     */
    static boolean immutableValue(List<AbstractInsnNode> code, AbstractInsnNode put) {
        int i = code.indexOf(put);
        AbstractInsnNode prev = null;
        for (int j = i - 1; j >= 0; j--) if (code.get(j).getOpcode() >= 0) { prev = code.get(j); break; }
        if (prev instanceof FieldInsnNode src && src.getOpcode() == Opcodes.GETSTATIC) {
            long real = code.stream().filter(x -> x.getOpcode() >= 0).count();
            return real == 2;
        }
        if (prev instanceof org.objectweb.asm.tree.TypeInsnNode t && t.getOpcode() == Opcodes.CHECKCAST) {
            for (int j = code.indexOf(prev) - 1; j >= 0; j--) if (code.get(j).getOpcode() >= 0) { prev = code.get(j); break; }
        }
        if (!(prev instanceof MethodInsnNode mi)) return false;
        String o = mi.owner, nm = mi.name;
        // Arrays.asList 에 문자열 상수만 담은 목록(인자 종류의 EXAMPLES): 크기는 못 바뀌고 채우는 곳도 초기화뿐이다
        if (o.equals("java/util/Arrays") && nm.equals("asList")) return stringLiteralArray(code, i);
        if (o.startsWith("com/google/common/collect/Immutable")) {
            return mi.getOpcode() == Opcodes.INVOKESTATIC ? !nm.equals("builder") && !nm.startsWith("builderWith") : nm.equals("build") || nm.equals("buildOrThrow") || nm.equals("buildKeepingLast");
        }
        if ((o.equals("java/util/List") || o.equals("java/util/Set") || o.equals("java/util/Map")) && mi.getOpcode() == Opcodes.INVOKESTATIC) {
            return nm.equals("of") || nm.equals("copyOf") || nm.equals("ofEntries");
        }
        // ThreadLocal 은 담는 값이 스레드마다 호출 안에서만 바뀐다(설정→쓰기→되돌리기) — 정적 값은 그릇 객체 하나뿐이라 처음 값이 곧 지금 값이다
        if (o.equals("java/lang/ThreadLocal") || o.equals("java/lang/InheritableThreadLocal")) {
            return nm.equals("withInitial") || nm.equals("<init>") && mi.getOpcode() == Opcodes.INVOKESPECIAL;
        }
        if (o.equals("java/util/Collections")) return nm.startsWith("unmodifiable") || nm.startsWith("empty") || nm.equals("singleton") || nm.equals("singletonList") || nm.equals("singletonMap");
        return o.equals("java/util/stream/Stream") && nm.equals("toList");
    }

    /** put 앞 명령이 문자열 상수 배열 하나를 만들어 Arrays.asList 에 넘기는 것뿐인가. */
    private static boolean stringLiteralArray(List<AbstractInsnNode> code, int put) {
        boolean array = false;
        for (int j = 0; j < put; j++) {
            AbstractInsnNode in = code.get(j);
            int op = in.getOpcode();
            if (op < 0 || op == Opcodes.DUP || op == Opcodes.AASTORE || intConst(in) != null) continue;
            if (in instanceof org.objectweb.asm.tree.TypeInsnNode t && op == Opcodes.ANEWARRAY && t.desc.equals("java/lang/String")) array = true;
            else if (in instanceof LdcInsnNode l && l.cst instanceof String) continue;
            else if (!(in instanceof MethodInsnNode mi && mi.owner.equals("java/util/Arrays"))) return false;
        }
        return array;
    }

    /**
     * 바뀌는 모음 정적 필드 F(예: 클래스 초기화가 register 로 채우는 HashMap)는 Paper 에서 F 를 채우는 곳이 전부 이 클래스 초기화 안일 때만 옮긴다:
     * F 에 닿는 다른 클래스는 읽기만 하고({@code VillagerTrades.TRADES.get(…)}), F 를 바꾸거나 밖으로 내보내는 메서드(쓰는 쪽)는 자기 클래스 초기화(나 다른 쓰는 쪽)에서만 불리며, 초기화 안에서 F 를
     * 바꾸는 자리는 전부 조각에 들어 있어야 한다. 그러면 F 를 만드는 조각은 그 조각들과 쓰는 쪽 메서드가 모두 복사될 때만 산다(하나라도 빠지면 덜 찬 모음).
     */
    private void checkMutableGroup(String n, String f, Key slice) {
        String fk = n + "." + f;
        String fname = f.substring(0, f.indexOf(':')), fdesc = f.substring(f.indexOf(':') + 1);
        boolean own = ownState(n, fname);   // 초기화 안에서 채우는 문장만 다 옮기면 된다(그 밖의 쓰기는 Paper 처럼 나중에 일어나는 일)
        boolean ok = own || onlyReadElsewhere(n, fname, fdesc, jarIndex().fieldUsers.getOrDefault(fk, Set.of()));
        String why = ok ? null : "other classes touch it";
        ClassNode pc = paperNode(n);
        Set<String> writers = new HashSet<>();
        List<AbstractInsnNode> clinitWrites = new ArrayList<>();
        if (ok) {
            for (MethodNode mn : pc.methods) {
                List<AbstractInsnNode> w = fieldEscapes(n, mn, fname, fdesc);
                if (own && !mn.name.equals("<clinit>")) {
                    if ((w == null || !w.isEmpty()) && (mn.access & Opcodes.ACC_STATIC) != 0) writers.add(mn.name + mn.desc);
                    continue;
                }
                if (w == null) { ok = false; why = "cannot follow its use in " + mn.name; break; }
                if (w.isEmpty()) continue;
                if (mn.name.equals("<clinit>")) clinitWrites.addAll(w);
                else if ((mn.access & Opcodes.ACC_STATIC) == 0 && !mn.name.equals("<init>")) { ok = false; why = "instance method changes it: " + mn.name; break; }   // 하위 클래스로 부르는 길을 다 못 셈
                else writers.add(mn.name + mn.desc);
            }
        }
        // 쓰는 쪽을 부르는 곳: 자기 클래스 초기화(그 자리도 조각 안이어야 함)나 다른 쓰는 쪽만
        ArrayDeque<String> todo = new ArrayDeque<>(writers);
        Set<String> bootWriters = new LinkedHashSet<>();
        MethodNode cl = null;
        for (MethodNode mn : pc.methods) if (mn.name.equals("<clinit>")) cl = mn;
        while (ok && !todo.isEmpty()) {
            String w = todo.poll();
            for (String c : jarIndex().callers.getOrDefault(n + "#" + w, Set.of())) {
                int h = c.indexOf('#');
                String cc = c.substring(0, h), cm = c.substring(h + 1);
                // 바닐라 Bootstrap.bootStrap 이 시작 때 한 번 부르는 등록 메서드: 껍데기에는 부트스트랩이 없어 아무도 안 부르니, 정적 초기화 끝에서 한 번 부른 것으로 본다
                // (바닐라도 서버가 쓰기 전에 늘 부트스트랩이 끝나 있다 — 쓰는 쪽이 보는 값이 같다)
                if (!cc.equals(n) && c.equals("net/minecraft/server/Bootstrap#bootStrap()V") && w.equals("bootStrap()V")) { bootWriters.add(w); continue; }
                if (own && !cc.equals(n)) continue;
                if (!cc.equals(n)) { ok = false; why = "called from another class: " + w + " by " + c; break; }
                if (cm.startsWith("<clinit>")) continue;
                if (writers.add(cm)) todo.add(cm);
            }
        }
        Set<Key> group = new LinkedHashSet<>();
        if (ok && !bootWriters.isEmpty()) {
            Key bk = new Key(n, "<clinit>", "#1000000");
            MethodNode bm = new MethodNode(Opcodes.ASM9, Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
            bm.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, n, "bootStrap", "()V", false));
            bm.instructions.add(new InsnNode(Opcodes.RETURN));
            bm.maxStack = 0;
            slices.put(bk, bm);
            sliceFields.put(bk, List.of());
            clinitStack.merge(n, 2, Math::max);
            alive.add(bk);
            mutableGroup.put(bk, Set.of(slice));
            group.add(bk);
            effectSlices++;
        }
        if (ok && cl != null) {
            for (AbstractInsnNode in : cl.instructions) {
                boolean w = clinitWrites.contains(in);
                if (in instanceof MethodInsnNode mi && mi.owner.equals(n) && writers.contains(mi.name + mi.desc)) w = true;
                if (in instanceof InvokeDynamicInsnNode id) for (Object a : id.bsmArgs) if (a instanceof org.objectweb.asm.Handle hd && hd.getOwner().equals(n) && writers.contains(hd.getName() + hd.getDesc())) w = true;
                if (!w) continue;
                Key sk = clinitSliceOf.get(in);
                if (sk == null && effectSliceOf.containsKey(in)) sk = effectSlice(n, effectSliceOf.get(in), slice);
                if (sk == null) { ok = false; why = "changed outside a copyable slice of the static initializer"; break; }
                if (!sk.equals(slice)) group.add(sk);
            }
        }
        if (ok && !own) {   // 자기 상태는 초기화 문장이 부르는 메서드만 살아 있으면 된다(조각의 의존으로 이미 본다)
            for (String w : writers) {
                if (w.startsWith("lambda$")) continue;   // 람다는 부르는 몸통이 함께 옮긴다
                Key mk = new Key(n, w.substring(0, w.indexOf('(')), w.substring(w.indexOf('(')));
                if (!alive.contains(mk)) { ok = false; why = "writer is not a copy candidate: " + w; break; }   // 손 구현이면 그 몸통은 F 를 채우지 않는다
                group.add(mk);
            }
        }
        if (!ok) {
            alive.remove(slice);
            removedWhy.put(slice, "a changing collection is also filled outside its static initializer");
            removedOn.put(slice, fk + " — " + why);
            return;
        }
        mutableGroup.merge(slice, group, BodyCopies::union);
        mutableGroups++;
    }

    /**
     * 정적 초기화 문장이 자기 클래스 정적 메서드 하나를 부르는 것뿐인가: 마지막 명령이 그 호출(void)이고, 앞은 인자 만들기뿐
     * (다른 클래스 정적 값 읽기·상수·람다 메타팩토리·new/dup/생성자) — 다른 부수 효과가 없다. 정적 필드에 넣지 않는다.
     */
    private static boolean writerCallOnly(String n, List<AbstractInsnNode> code) {
        List<AbstractInsnNode> real = code.stream().filter(x -> x.getOpcode() >= 0).toList();
        if (real.isEmpty() || !(real.get(real.size() - 1) instanceof MethodInsnNode last) || last.getOpcode() != Opcodes.INVOKESTATIC
                || !last.owner.equals(n) || !last.desc.endsWith(")V")) return false;
        for (AbstractInsnNode x : real.subList(0, real.size() - 1)) {
            int op = x.getOpcode();
            if (x instanceof FieldInsnNode fi && op == Opcodes.GETSTATIC) continue;
            if (x instanceof org.objectweb.asm.tree.LdcInsnNode || (op >= Opcodes.ACONST_NULL && op <= Opcodes.SIPUSH) || op == Opcodes.DUP) continue;
            if (x instanceof TypeInsnNode t && (op == Opcodes.NEW || op == Opcodes.ANEWARRAY)) continue;
            if (op >= Opcodes.IASTORE && op <= Opcodes.SASTORE) continue;
            if (x instanceof MethodInsnNode mi && op == Opcodes.INVOKESPECIAL && mi.name.equals("<init>")) continue;
            if (x instanceof InvokeDynamicInsnNode id && id.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")) continue;
            return false;
        }
        return true;
    }

    /** 정적 초기화 문장이 자기 상태 표({@link #ownState}) 하나를 꺼내 채우는 것뿐인가(FIX.set(2)·SET.add("…")): 첫 명령이 그 필드 읽기이고 어느 정적 필드에도 넣지 않는다. */
    private static boolean ownTableWrite(String n, List<AbstractInsnNode> code) {
        List<AbstractInsnNode> real = code.stream().filter(x -> x.getOpcode() >= 0).toList();
        return !real.isEmpty() && real.get(0) instanceof FieldInsnNode f && f.getOpcode() == Opcodes.GETSTATIC && f.owner.equals(n) && ownState(n, f.name) && mutableState(f.desc)
                && real.stream().noneMatch(x -> x.getOpcode() == Opcodes.PUTSTATIC);
    }

    /** 자기 밖의 Paper 클래스가 F 를 읽기만 하는가(바꾸는 호출·내보내기·따라가지 못하는 자리가 하나도 없다). */
    private boolean onlyReadElsewhere(String n, String fname, String fdesc, Set<String> users) {
        if (!users.contains(n)) return false;
        for (String u : users) {
            if (u.equals(n) || u.startsWith("net/minecraft/data/loot/")) continue;   // 전리품표 데이터 생성기는 서버가 돌리지 않는다
            ClassNode c = paperNode(u);
            if (c == null) return false;
            for (MethodNode mn : c.methods) {
                List<AbstractInsnNode> w = fieldEscapes(n, mn, fname, fdesc);
                if (w == null || !w.isEmpty()) return false;
            }
        }
        return true;
    }

    /** 쓰는 쪽 호출 문장을 조각으로 만든다(모음을 만드는 조각 main 이 살아야 산다). 이미 만들었으면 그 조각. */
    private Key effectSlice(String n, Object[] e, Key main) {
        @SuppressWarnings("unchecked") List<AbstractInsnNode> code = (List<AbstractInsnNode>) e[1];
        Key k = new Key(n, "<clinit>", "#" + e[0]);
        if (slices.containsKey(k)) return k;
        MethodNode mn = new MethodNode(Opcodes.ASM9, Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        for (AbstractInsnNode in : code) mn.instructions.add(in.clone(Map.of()));
        mn.instructions.add(new InsnNode(Opcodes.RETURN));
        mn.maxStack = (Integer) e[2];
        slices.put(k, mn);
        sliceFields.put(k, List.of());
        for (AbstractInsnNode c : code) clinitSliceOf.put(c, k);
        clinitStack.merge(n, mn.maxStack, Math::max);
        alive.add(k);
        mutableGroup.merge(k, Set.of(main), BodyCopies::union);
        effectSlices++;
        return k;
    }

    static final Set<String> COLLECTION_READS = Set.of("get", "getOrDefault", "containsKey", "containsValue", "contains", "size", "isEmpty", "stream", "forEach",
            "keySet", "values", "entrySet", "iterator", "toArray", "hashCode", "equals", "toString", "getInt", "getBoolean", "getDouble", "getLong", "getFirst", "getLast",
            "indexOf", "first", "last", "containsAll", "spliterator", "parallelStream");

    /**
     * mn 안에서 n.F 값이 쓰이는 자리 가운데 읽기가 아닌 것(바꾸는 호출·내보내기·저장). 읽기 = 모음 읽기 이름의 받는 쪽, 버림, 불변 사본(copyOf·unmodifiable)의 인자.
     * 따라가지 못하면(분기 건너 남음·DUP) null.
     */
    private List<AbstractInsnNode> fieldEscapes(String n, MethodNode mn, String fname, String fdesc) {
        List<AbstractInsnNode> out = new ArrayList<>();
        AbstractInsnNode[] ins = mn.instructions.toArray();
        Frame<BasicValue>[] fr = null;
        for (int i = 0; i < ins.length; i++) {
            if (!(ins[i] instanceof FieldInsnNode fi) || fi.getOpcode() != Opcodes.GETSTATIC || !fi.owner.equals(n) || !fi.name.equals(fname) || !fi.desc.equals(fdesc)) continue;
            if (fr == null) {
                try {
                    fr = new Analyzer<>(new BasicInterpreter()).analyze(n, mn);
                } catch (AnalyzerException e) {
                    return null;
                }
            }
            if (fr[i] == null) continue;   // 닿지 않는 코드
            if (boundRead(ins, i)) continue;   // F::get 같은 읽기 메서드 참조
            int d = fr[i].getStackSize() + 1;   // F 는 d-1 자리
            AbstractInsnNode consumer = null;
            int at = -1;
            for (int j = i + 1; j < ins.length; j++) {
                AbstractInsnNode x = ins[j];
                if (x.getOpcode() < 0) {
                    if (x instanceof org.objectweb.asm.tree.LabelNode && j + 1 < ins.length && fr[j + 1] != null) continue;
                    continue;
                }
                if (x instanceof JumpInsnNode || x instanceof TableSwitchInsnNode || x instanceof LookupSwitchInsnNode) return null;
                if (fr[j] == null) return null;
                // 복제·맞바꿈은 스택 위 몇 칸만 건드린다 — F 보다 위 칸만 건드리면(예: F.put(k, new V(..)) 의 new;dup) F 는 그대로 남는다
                if (x.getOpcode() >= Opcodes.DUP && x.getOpcode() <= Opcodes.SWAP) {
                    if (fr[j].getStackSize() - stackTouched(x.getOpcode()) < d) return null;
                    continue;
                }
                int pops = pops(x);
                Frame<BasicValue> after = j + 1 < ins.length ? fr[j + 1] : null;
                if (pops >= 0 ? fr[j].getStackSize() - pops < d : (after == null || after.getStackSize() < d)) { consumer = x; at = j; break; }
            }
            if (consumer == null) return null;
            int size = fr[at].getStackSize();
            boolean read = false;
            if (consumer.getOpcode() == Opcodes.POP || consumer.getOpcode() == Opcodes.ARRAYLENGTH) read = true;
            else if (consumer.getOpcode() >= Opcodes.IALOAD && consumer.getOpcode() <= Opcodes.SALOAD) read = true;
            else if (consumer instanceof MethodInsnNode mi) {
                int args = Type.getArgumentTypes(mi.desc).length;
                if (mi.getOpcode() != Opcodes.INVOKESTATIC && size - args - 1 == d - 1) read = COLLECTION_READS.contains(mi.name);
                else if (mi.getOpcode() == Opcodes.INVOKESTATIC) read = mi.name.equals("copyOf") || mi.name.startsWith("unmodifiable") || copies(mi);
                else if (mi.name.equals("<init>")) read = copies(mi);
            } else if (consumer instanceof org.objectweb.asm.tree.TypeInsnNode t && t.getOpcode() == Opcodes.CHECKCAST) {
                return null;
            }
            if (!read) out.add(consumer);
        }
        return out;
    }

    /** 넘긴 모음을 새 모음에 옮겨 담기만 하는 호출인가({@code Lists.newArrayList(F)}·{@code new ArrayList(F)} — F 는 읽기만 한다). */
    private static boolean copies(MethodInsnNode mi) {
        Type[] args = Type.getArgumentTypes(mi.desc);
        if (args.length != 1) return false;
        String a = args[0].getInternalName();
        if (mi.name.equals("<init>")) {
            return a.equals("java/util/Collection") && Set.of("java/util/ArrayList", "java/util/LinkedList", "java/util/HashSet", "java/util/LinkedHashSet").contains(mi.owner);
        }
        return a.equals("java/lang/Iterable") && (mi.owner.equals("com/google/common/collect/Lists") || mi.owner.equals("com/google/common/collect/Sets")) && mi.name.startsWith("new");
    }

    /** `F::get` 꼴: GETSTATIC F; DUP; Objects.requireNonNull; POP; invokedynamic(람다 메타팩토리, 구현이 F 의 읽기 메서드, F 하나만 잡음). */
    private static boolean boundRead(AbstractInsnNode[] ins, int i) {
        List<AbstractInsnNode> r = new ArrayList<>();
        for (int j = i + 1; j < ins.length && r.size() < 4; j++) if (ins[j].getOpcode() >= 0) r.add(ins[j]);
        if (r.size() < 4 || r.get(0).getOpcode() != Opcodes.DUP || !(r.get(1) instanceof MethodInsnNode rn) || !rn.owner.equals("java/util/Objects")
                || !rn.name.equals("requireNonNull") || r.get(2).getOpcode() != Opcodes.POP || !(r.get(3) instanceof InvokeDynamicInsnNode id)) return false;
        if (!id.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory") || Type.getArgumentTypes(id.desc).length != 1 || id.bsmArgs.length < 2) return false;
        return id.bsmArgs[1] instanceof org.objectweb.asm.Handle h && (h.getTag() == Opcodes.H_INVOKEINTERFACE || h.getTag() == Opcodes.H_INVOKEVIRTUAL)
                && COLLECTION_READS.contains(h.getName());
    }

    /** 복제·맞바꿈 명령이 건드리는 스택 위 값 수의 상한(ASM 프레임은 long·double 도 한 값으로 센다 — DUP2 계열은 넉넉히 잡는다). */
    private static int stackTouched(int op) {
        return switch (op) {
            case Opcodes.DUP -> 1;
            case Opcodes.DUP_X1, Opcodes.DUP2, Opcodes.SWAP -> 2;
            case Opcodes.DUP_X2, Opcodes.DUP2_X1 -> 3;
            default -> 4;   // DUP2_X2
        };
    }

    /** 값을 가져가는 명령이 스택에서 꺼내는 수(메서드·필드·배열 넣기·반환). 그 밖은 -1(뒤 스택 크기로 판단). */
    private static int pops(AbstractInsnNode x) {
        int op = x.getOpcode();
        if (x instanceof MethodInsnNode mi) return Type.getArgumentTypes(mi.desc).length + (op == Opcodes.INVOKESTATIC ? 0 : 1);
        if (x instanceof InvokeDynamicInsnNode id) return Type.getArgumentTypes(id.desc).length;
        if (op == Opcodes.PUTFIELD) return 2;
        if (op == Opcodes.PUTSTATIC || op == Opcodes.GETFIELD || op == Opcodes.ARETURN || op == Opcodes.ATHROW || op == Opcodes.MONITORENTER || op == Opcodes.MONITOREXIT) return 1;
        if (op >= Opcodes.IASTORE && op <= Opcodes.SASTORE) return 3;
        return -1;
    }

    private record JarIndex(Map<String, Set<String>> fieldUsers, Map<String, Set<String>> callers, Set<String> staticPuts, Set<String> clinitPuts, Map<String, Set<String>> writers,
            Set<String> nonDefaultPuts) {}

    /** Paper 어디서도(초기화 포함) 넣지 않고 상수 값도 없는 정적 필드 — Paper 의 값은 늘 JVM 기본값(0·false·null)이라 껍데기 필드와 같다. */
    private boolean neverWritten(String owner, String name, String desc) {
        if (jarIndex().staticPuts.contains(owner + "." + name + ":" + desc)) return false;
        ClassNode pc = paperNode(owner);
        if (pc == null) return false;
        for (var f : pc.fields) if (f.name.equals(name) && f.desc.equals(desc)) return f.value == null && (f.access & Opcodes.ACC_STATIC) != 0;
        return false;
    }
    /** 인자 없이 JVM 기본값(0·false·null)을 쌓는 명령. */
    private static final Set<Integer> DEFAULT_PUSH = Set.of(Opcodes.ACONST_NULL, Opcodes.ICONST_0, Opcodes.LCONST_0, Opcodes.FCONST_0, Opcodes.DCONST_0);

    /**
     * Paper jar 어디서든(초기화 포함) 넣는 값이 늘 JVM 기본값인 정적 필드(12-20, {@code DispenserBlock.eventFired} 처럼 되돌리기만 하고 다른 값을 넣는 곳이 없는 깃발) —
     * Paper 에서도 값이 영영 기본값이라 껍데기 필드의 기본값과 같다. 상수 값(ConstantValue)·final 필드는 뺀다.
     */
    private boolean onlyDefaultWritten(String owner, String name, String desc) {
        String key = owner + "." + name + ":" + desc;
        if (!jarIndex().staticPuts.contains(key) || jarIndex().nonDefaultPuts.contains(key)) return false;
        ClassNode pc = paperNode(owner);
        if (pc == null) return false;
        for (var f : pc.fields)
            if (f.name.equals(name) && f.desc.equals(desc)) return f.value == null && (f.access & (Opcodes.ACC_STATIC | Opcodes.ACC_FINAL)) == Opcodes.ACC_STATIC;
        return false;
    }

    /**
     * 초기화(<clinit>)가 값을 넣지 않고 상수 값도 없는 정적 필드(메서드가 나중에 바꾸는 상태) — Paper 의 처음 값은 JVM 기본값이라 껍데기 필드와 같다.
     * 바꾸는 메서드가 모두 Paper 안의 다른 메서드에게 불려야 한다(StrongholdPieces.resetPieces 처럼 Paper 코드가 스스로 상태를 세우는 것) —
     * 부르는 쪽이 Paper 밖(서버 기동·클라이언트)인 상태(GrassColor.pixels)는 껍데기에서 영영 안 세워져 말없이 틀린 값을 읽으므로 안 된다. 순수 껍데기 클래스만.
     */
    private boolean defaultInitialized(String owner, String name, String desc, Model m) {
        if (!m.generated || m.hand || jarIndex().clinitPuts.contains(owner + "." + name + ":" + desc)) return false;
        ClassNode pc = paperNode(owner);
        if (pc == null) return false;
        Set<String> writers = jarIndex().writers.get(owner + "." + name + ":" + desc);
        if (writers == null || writers.isEmpty()) return false;
        // 자기 상태({@link #ownState})는 서버가 따로 쥔 값이 없으니 넣는 메서드를 Paper 가 안 불러도 기본값이 처음 값이다
        if (!ownState(owner, name)) for (String w : writers) if (!calledInPaper(w)) return false;
        for (var f : pc.fields)
            if (f.name.equals(name) && f.desc.equals(desc))
                return f.value == null && (f.access & (Opcodes.ACC_STATIC | Opcodes.ACC_FINAL)) == Opcodes.ACC_STATIC;
        return false;
    }
    /** 그 메서드("클래스#이름서술자")를 Paper 의 다른 메서드가 부르는가 — 상위 클래스·인터페이스가 같은 서명으로 선언한 것을 부르는 것(가상 호출)도 센다. */
    private boolean calledInPaper(String site) {
        String cls = site.substring(0, site.indexOf('#')), nd = site.substring(site.indexOf('#') + 1);
        ArrayDeque<String> todo = new ArrayDeque<>(List.of(cls));
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String c = todo.poll();
            if (!seen.add(c)) continue;
            String key = c + "#" + nd;
            Set<String> callers = jarIndex().callers.get(key);
            if (callers != null && callers.stream().anyMatch(x -> !x.equals(site))) return true;
            ClassNode n = paperNode(c);
            if (n == null) continue;
            if (n.superName != null) todo.add(n.superName);
            todo.addAll(n.interfaces);
        }
        return false;
    }
    private JarIndex jarIndex;

    /** Paper jar 전체: 필드 "클래스.이름:서술자" → 닿는 클래스, 메서드 "클래스#이름서술자" → 부르는(또는 핸들로 가리키는) "클래스#이름서술자". */
    private JarIndex jarIndex() {
        if (jarIndex != null) return jarIndex;
        Map<String, Set<String>> fu = new HashMap<>(), ca = new HashMap<>();
        Set<String> sp = new HashSet<>(), cp = new HashSet<>();
        Map<String, Set<String>> wr = new HashMap<>();   // 정적 필드 → <clinit> 밖에서 넣는 메서드("클래스#이름서술자")
        Set<String> nd = new HashSet<>();   // 기본값(0·false·null) 상수가 아닌 값을 넣는 곳이 있는 정적 필드
        var en = paper.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            if (!e.getName().endsWith(".class")) continue;
            try (InputStream in = paper.getInputStream(e)) {
                new ClassReader(in.readAllBytes()).accept(new ClassVisitor(Opcodes.ASM9) {
                    String cls;

                    @Override
                    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                        cls = name;
                    }

                    @Override
                    public MethodVisitor visitMethod(int access, String mName, String mDesc, String signature, String[] exceptions) {
                        String site = cls + "#" + mName + mDesc;
                        return new MethodVisitor(Opcodes.ASM9) {
                            int last = -1;   // 바로 앞 명령이 인자 없는 명령이면 그 opcode, 아니면(이름표·다른 명령) -1

                            @Override
                            public void visitInsn(int opcode) { last = opcode; }

                            @Override
                            public void visitLabel(org.objectweb.asm.Label l) { last = -1; }

                            @Override
                            public void visitIntInsn(int opcode, int operand) { last = -1; }

                            @Override
                            public void visitVarInsn(int opcode, int var) { last = -1; }

                            @Override
                            public void visitTypeInsn(int opcode, String type) { last = -1; }

                            @Override
                            public void visitJumpInsn(int opcode, org.objectweb.asm.Label l) { last = -1; }

                            @Override
                            public void visitIincInsn(int var, int inc) { last = -1; }

                            @Override
                            public void visitTableSwitchInsn(int min, int max, org.objectweb.asm.Label dflt, org.objectweb.asm.Label... labels) { last = -1; }

                            @Override
                            public void visitLookupSwitchInsn(org.objectweb.asm.Label dflt, int[] keys, org.objectweb.asm.Label[] labels) { last = -1; }

                            @Override
                            public void visitMultiANewArrayInsn(String desc, int dims) { last = -1; }

                            @Override
                            public void visitFieldInsn(int opcode, String owner, String name, String desc) {
                                fu.computeIfAbsent(owner + "." + name + ":" + desc, x -> new HashSet<>()).add(cls);
                                if (opcode == Opcodes.PUTSTATIC) {
                                    if (!DEFAULT_PUSH.contains(last)) nd.add(owner + "." + name + ":" + desc);
                                    sp.add(owner + "." + name + ":" + desc);
                                    if (mName.equals("<clinit>")) cp.add(owner + "." + name + ":" + desc);
                                    else wr.computeIfAbsent(owner + "." + name + ":" + desc, x -> new HashSet<>()).add(site);
                                }
                            }

                            @Override
                            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                                last = -1;
                                ca.computeIfAbsent(owner + "#" + name + desc, x -> new HashSet<>()).add(site);
                            }

                            @Override
                            public void visitInvokeDynamicInsn(String name, String desc, org.objectweb.asm.Handle bsm, Object... args) {
                                last = -1;
                                for (Object a : args) handle(a);
                            }

                            @Override
                            public void visitLdcInsn(Object v) {
                                last = -1;
                                handle(v);
                            }

                            private void handle(Object a) {
                                if (!(a instanceof org.objectweb.asm.Handle h)) return;
                                if (h.getTag() <= Opcodes.H_PUTSTATIC) fu.computeIfAbsent(h.getOwner() + "." + h.getName() + ":" + h.getDesc(), x -> new HashSet<>()).add(cls);
                                if (h.getTag() == Opcodes.H_PUTSTATIC) {
                                    nd.add(h.getOwner() + "." + h.getName() + ":" + h.getDesc());
                                    sp.add(h.getOwner() + "." + h.getName() + ":" + h.getDesc());
                                    cp.add(h.getOwner() + "." + h.getName() + ":" + h.getDesc());   // 핸들로 넣는 곳은 어디서든 초기 값을 장담 못 한다
                                }
                                else ca.computeIfAbsent(h.getOwner() + "#" + h.getName() + h.getDesc(), x -> new HashSet<>()).add(site);
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            } catch (IOException x) {
                throw new java.io.UncheckedIOException(x);
            }
        }
        return jarIndex = new JarIndex(fu, ca, sp, cp, wr, nd);
    }

    /** 담긴 것이 바뀌는 형식(모음·동시성·원자 카운터·ThreadLocal·StringBuilder). */
    static boolean mutableState(String desc) {
        if (!desc.startsWith("L")) return false;
        String n = desc.substring(1, desc.length() - 1);
        return MUTABLE.contains(n) || n.startsWith("java/util/concurrent/") && !n.equals("java/util/concurrent/ThreadFactory");   // 공장은 상태가 없다
    }

    /**
     * 처음 값을 껍데기에 넣고 Paper 몸통이 그대로 읽고 쓰는 정적 상태(2026-12-22) — 서버가 따로 쥔 값이 없어 어긋날 것이 없다: 게임 시험(바닐라도 개발 실행에서만
     * 켠다)·성능 기록기·데이터 생성기 갈래와 데이터 고침 표, 그리고 {@link #OWN_STATE} 의 필드.
     */
    static boolean ownState(String owner, String field) {
        return owner.startsWith("net/minecraft/gametest/") || owner.startsWith("net/minecraft/util/profiling/") || owner.startsWith("net/minecraft/util/datafix/")
                || owner.startsWith("net/minecraft/data/") || OWN_STATE.contains(owner + "." + field);
    }

    /** 초기화 뒤 안 바뀌는 표(밖으로 내보내기만 한다), 계산 결과를 기억하는 표, 이 객체들끼리만 쓰는 번호. */
    static final Set<String> OWN_STATE = Set.of(
            "net/minecraft/commands/arguments/DimensionArgument.EXAMPLES", "net/minecraft/commands/arguments/GameModeArgument.EXAMPLES",
            "net/minecraft/commands/arguments/EntityAnchorArgument$Anchor.BY_NAME", "net/minecraft/commands/arguments/item/ItemPredicateArgument.PSEUDO_COMPONENTS",
            "net/minecraft/commands/arguments/item/ItemPredicateArgument.PSEUDO_PREDICATES", "net/minecraft/server/commands/data/DataCommands.SOURCE_PROVIDERS",
            "net/minecraft/server/commands/data/DataCommands.TARGET_PROVIDERS", "net/minecraft/network/chat/ComponentSerialization.LOCALIZED_CODECS",
            "net/minecraft/network/chat/contents/KeybindResolver.keyResolver", "net/minecraft/server/ReloadableServerResources.DATA_RELOAD_INITIAL_TASK",
            "net/minecraft/server/rcon/thread/GenericThread.UNIQUE_THREAD_ID", "net/minecraft/util/MemoryReserve.reserve",
            "net/minecraft/world/level/GrassColor.pixels", "net/minecraft/world/level/FoliageColor.pixels",
            // 옛 청크 고침 표: 안쪽 열거형(BlockFixers)의 생성자가 처음 쓰일 때 채운다. 속성 번호는 이 객체들끼리만 견준다
            "net/minecraft/world/level/chunk/UpgradeData.MAP", "net/minecraft/world/level/chunk/UpgradeData.CHUNKY_FIXERS",
            "net/minecraft/world/level/block/state/properties/Property.ID_GENERATOR",
            // 그 클래스 안에서만 쓰는 스레드 번호·다 쓴 계산기 묶음, 디버그로 켰을 때만 쌓이는 기록(서버는 넣지 않는다 — Paper 도 꺼져 있으면 비어 있다)
            "io/papermc/paper/util/ServerWorkerThread.threadId", "io/papermc/paper/chunk/system/scheduling/ThreadedTicketLevelPropagator$Propagator.CACHED_PROPAGATORS",
            "com/destroystokyo/paper/io/SyncLoadFinder.SYNC_LOADS",
            // 플러그인·개발 도구만 갈아 끼우는 손잡이(Paper 의 처음 값은 아무것도 안 하는 것), 초기화 안에서만 채우는 공식 표
            "net/minecraft/server/packs/VanillaPackResourcesBuilder.developmentConfig", "net/minecraft/world/level/storage/loot/functions/ApplyBonusCount.FORMULAS");

    static final Set<String> MUTABLE = Set.of(
            "java/util/Map", "java/util/HashMap", "java/util/LinkedHashMap", "java/util/TreeMap", "java/util/IdentityHashMap", "java/util/WeakHashMap", "java/util/EnumMap",
            "java/util/SortedMap", "java/util/NavigableMap", "java/util/List", "java/util/ArrayList", "java/util/LinkedList", "java/util/Set", "java/util/HashSet",
            "java/util/LinkedHashSet", "java/util/TreeSet", "java/util/EnumSet", "java/util/SortedSet", "java/util/NavigableSet", "java/util/Collection", "java/util/Queue",
            "java/util/Deque", "java/util/ArrayDeque", "java/util/PriorityQueue", "java/util/Vector", "java/util/Stack", "java/util/Hashtable", "java/util/BitSet",
            "java/lang/ThreadLocal", "java/lang/InheritableThreadLocal", "java/lang/StringBuilder", "java/lang/StringBuffer");

    private Set<String> putOutside;

    /** Paper jar 에서 <clinit> 밖(다른 메서드)이 PUTSTATIC 하는 필드 "클래스.이름:서술자" — 한 번 훑는다. */
    private Set<String> writtenOutsideClinit() {
        if (putOutside != null) return putOutside;
        putOutside = new HashSet<>();
        var en = paper.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            String name = e.getName();
            if (!name.endsWith(".class") || !(name.startsWith("net/minecraft/") || name.startsWith("com/mojang/"))) continue;
            try (InputStream in = paper.getInputStream(e)) {
                new ClassReader(in.readAllBytes()).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public MethodVisitor visitMethod(int access, String mName, String descriptor, String signature, String[] exceptions) {
                        if (mName.equals("<clinit>")) return null;
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override
                            public void visitFieldInsn(int opcode, String owner, String fName, String fDesc) {
                                if (opcode == Opcodes.PUTSTATIC) putOutside.add(owner + "." + fName + ":" + fDesc);
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            } catch (IOException x) {
                throw new java.io.UncheckedIOException(x);
            }
        }
        return putOutside;
    }

    /** 생성 결과의 <clinit> 이 없거나 return 이 하나뿐이다(조각을 그 앞에 붙인다). */
    private boolean singleExit(String n) {
        ClassNode cn = new ClassNode();
        new ClassReader(out.get(n)).accept(cn, ClassReader.SKIP_DEBUG);
        for (MethodNode mn : cn.methods) {
            if (!mn.name.equals("<clinit>")) continue;
            int r = 0;
            for (AbstractInsnNode in : mn.instructions) if (in.getOpcode() == Opcodes.RETURN) r++;
            return r == 1;
        }
        return true;
    }

    /** 클래스 초기화 때 돌면 안 되는 JDK 호출(스레드·실행기 — 서버가 직접 다룬다). "#*" 는 그 클래스 전부. */
    static final Set<String> INIT_DENIED = Set.of(
            "java/lang/Thread#<init>", "java/lang/Thread#start", "java/lang/Thread#ofPlatform", "java/lang/Thread#ofVirtual", "java/util/concurrent/Executors#*",
            "java/util/concurrent/ForkJoinPool#<init>", "java/util/concurrent/ThreadPoolExecutor#<init>", "java/util/concurrent/ScheduledThreadPoolExecutor#<init>",
            "java/util/Timer#<init>");

    /**
     * 12-05 레지스트리 연결: 서버 값으로 만든 손 레지스트리 가운데 같은 이름이면 서버 값을 돌려주는 것(BuiltInRegistries 필드 이름).
     * 데이터 컴포넌트 종류는 Paper 가 만든 종류를 그 이름 자리에 잇는다(값은 그 종류의 코덱으로 저장 꼴과 주고받음 — NmsDataComponentTypes).
     */
    static final Set<String> CONNECTED_REGISTRIES = Set.of("BLOCK", "ITEM", "ENTITY_TYPE", "FLUID", "BLOCK_ENTITY_TYPE", "SOUND_EVENT", "MOB_EFFECT",
            "ATTRIBUTE", "PARTICLE_TYPE", "POINT_OF_INTEREST_TYPE", "VILLAGER_TYPE", "VILLAGER_PROFESSION", "CAT_VARIANT", "FROG_VARIANT",
            "MAP_DECORATION_TYPE", "CHUNK_STATUS", "DATA_COMPONENT_TYPE");
    private static final String BUILT_IN_REGISTRIES = "net/minecraft/core/registries/BuiltInRegistries";

    /** 분석 중인 몸통(조각이 Registry.register 를 곧바로 부를 때 어느 레지스트리인지 본다). */
    private MethodNode sliceBody;

    /**
     * 내장 레지스트리 부트스트랩 람다(BuiltInRegistries 의 {@code registry -> X.FIRST}): 그 GETSTATIC 은 값을 쓰려는 것이 아니라 X 의 클래스 초기화
     * (등록)를 일으키려는 것이다 — 그 필드가 비어 있어도(조각이 안 옮겨짐) 람다는 옮긴다. 아니면 클래스의 첫 상수 하나 때문에 레지스트리 전체가 빠진다.
     */
    private static boolean bootstrapTrigger(Key self) {
        return self.owner().equals(BUILT_IN_REGISTRIES) && isLambda(self) && self.desc().equals("(Lnet/minecraft/core/Registry;)Ljava/lang/Object;");
    }

    private static boolean registryWrite(String owner, String name) { return owner.equals("net/minecraft/core/Registry") && name.startsWith("register"); }

    /**
     * 몸통 mn 이 부르는 Registry.register* 가 클래스 초기화에서 돌아도 되는가(되면 null). 그 몸통이 읽는 BuiltInRegistries 필드가 모두
     * shim 이 Paper 조각으로 만드는 레지스트리(껍데기 필드 — NmsBootstrapRegistry, 바닐라 번호에 넣는다)이거나 서버 값에 잇는 손 레지스트리여야 한다.
     * 레지스트리를 인자로 받는 몸통(어느 레지스트리인지 모름)은 막는다.
     */
    private String registryWriteDenied(MethodNode mn) {
        Model bm = model(BUILT_IN_REGISTRIES);
        boolean any = false;
        for (AbstractInsnNode in : mn.instructions) {
            if (!(in instanceof FieldInsnNode fi) || fi.getOpcode() != Opcodes.GETSTATIC || !fi.owner.equals(BUILT_IN_REGISTRIES)) continue;
            any = true;
            boolean shell = bm != null && bm.shellFields.contains(fi.name + ":" + fi.desc);
            if (!shell && !CONNECTED_REGISTRIES.contains(fi.name)) return "registers into a game registry at class initialization";
        }
        if (any || registryBootstrap(mn)) return null;
        return "registers into a game registry at class initialization";
    }

    /** 바닐라 레지스트리 부트스트랩 꼴 static bootstrap(Registry): BuiltInRegistries 조각이 부트스트랩으로 넘기고, shim 은 처음 읽을 때 그 레지스트리로 부른다. */
    private static boolean registryBootstrap(MethodNode mn) {
        return (mn.access & Opcodes.ACC_STATIC) != 0 && mn.name.equals("bootstrap") && mn.desc.startsWith("(Lnet/minecraft/core/Registry;)");
    }

    /** shim 에 던지는 껍데기가 아닌 몸통이 있는 메서드인가(손 shim·채움·연결 — 몸통 복사 후보는 아니다). */
    private boolean liveInShim(String owner, String nameDesc) {
        Model m = model(owner);
        return m != null && (m.inOut || m.hand) && m.methods.containsKey(nameDesc) && !m.shellMethods.contains(nameDesc);
    }

    private final Map<String, String> effectMemo = new HashMap<>();
    private final Set<String> effectStack = new HashSet<>();
    private boolean effectHitStack;

    /**
     * 이 호출이 (Paper 몸통을 따라가면) 게임 레지스트리에 등록하거나 스레드·실행기를 만드는가 — 그 이유(아니면 null).
     * 되부름 고리에 걸린 중간 결과는 기억하지 않는다(나쁜 결과는 언제나 기억).
     */
    private String effects(String owner, String name, String desc) { return effects(owner, name, desc, false); }

    /** boot: 레지스트리 부트스트랩({@code static bootstrap(Registry)}) 안 — 거기서의 등록은 shim 이 처음 읽을 때 부트스트랩 문맥으로 받는다. */
    private String effects(String owner, String name, String desc, boolean boot) {
        // 캐시 풀은 만들 때 스레드가 없고, 쓰고 나면 60초 뒤 스스로 비운다(HttpUtil.DOWNLOAD_EXECUTOR)
        if (owner.equals("java/util/concurrent/Executors") && name.equals("newCachedThreadPool")) return null;
        if (INIT_DENIED.contains(owner + "#" + name) || INIT_DENIED.contains(owner + "#*")) return "starts threads or executors at class initialization";
        if (!copyScope(owner)) return null;
        if (liveInShim(owner, name + desc)) return null;   // shim 에 몸통이 있다(손·채움·연결) — 실행 때 도는 것은 그 몸통이지 Paper 몸통이 아니다
        String id = owner + "#" + name + desc + (boot ? "#boot" : "");
        if (effectMemo.containsKey(id)) return effectMemo.get(id);
        if (!effectStack.add(id)) {
            effectHitStack = true;
            return null;
        }
        boolean outer = effectHitStack;
        effectHitStack = false;
        String r = null;
        MethodNode mn = paperBody(owner, name, desc);
        Model om = model(owner);
        if (mn != null && om != null && om.shellMethods.contains(name + desc)) {
            String lib = missingLib(mn);   // 복사될(또는 던지는) 몸통이 실행 때 없을 수 있는 라이브러리를 쓴다
            if (lib != null) r = "uses a library that may be missing at runtime (class initialization)";
        }
        if (mn != null && r == null) {
            boot |= registryBootstrap(mn);
            for (AbstractInsnNode in : mn.instructions) {
                if (in instanceof MethodInsnNode mi) r = registryWrite(mi.owner, mi.name) ? (boot ? null : registryWriteDenied(mn)) : effects(mi.owner, mi.name, mi.desc, boot);
                if (r != null) break;
            }
        }
        effectStack.remove(id);
        if (r != null || !effectHitStack) effectMemo.put(id, r);
        effectHitStack |= outer;
        return r;
    }

    /**
     * 실행 때 shim 세계에 늘 있는 라이브러리인가: JDK·서버 의존(slf4j·Gson·Netty), 그리고 호환 계층 jar 자신이 닿는 라이브러리 묶음 —
     * 서버는 그 묶음을 "호환 핵심"으로 Bukkit 플러그인이 있으면 늘 붙인다(PluginBootstrapper.compatCore, 묶음·표지는 ServerLibraries).
     * 그 밖(Mojang logging·jopt 등)은 붙지 않을 수 있어 클래스 초기화에서 닿으면 안 된다.
     */
    boolean runtimeLib(String n) {
        if (n.startsWith("java/") || n.startsWith("javax/") || n.startsWith("jdk/") || n.startsWith("org/w3c/dom/") || n.startsWith("org/slf4j/") || n.startsWith("com/google/gson/") || n.startsWith("io/netty/")) return true;
        for (String p : corePrefixes()) if (n.startsWith(p)) return true;
        return false;
    }

    /** ServerLibraries 의 묶음: 표지 접두 → 함께 붙는 접두(requires 포함). */
    static final Map<String, List<String>> LIB_GROUPS = Map.of(
            "com/google/common/", List.of("com/google/common/"),
            "it/unimi/dsi/fastutil/", List.of("it/unimi/dsi/fastutil/"),
            "org/joml/", List.of("org/joml/"),
            "com/mojang/brigadier/", List.of("com/mojang/brigadier/"),
            "com/mojang/authlib/", List.of("com/mojang/authlib/", "com/google/common/", "org/apache/commons/io/", "org/apache/commons/lang3/"),
            "com/mojang/serialization/", List.of("com/mojang/serialization/", "com/mojang/datafixers/", "com/google/common/", "it/unimi/dsi/fastutil/"),
            "com/mojang/datafixers/", List.of("com/mojang/serialization/", "com/mojang/datafixers/", "com/google/common/", "it/unimi/dsi/fastutil/"));

    private Set<String> corePrefixes;

    /** 호환 계층 손 클래스(폴더)가 닿는 묶음의 접두들 — 클래스 바이트에 표지 문자열이 있으면 닿는다고 본다(ServerLibraries.scan 과 같은 방식). */
    private Set<String> corePrefixes() {
        if (corePrefixes != null) return corePrefixes;
        corePrefixes = new HashSet<>();
        for (String c : g.existing.dirClasses()) {
            byte[] b = g.existing.bytesOf(c);
            if (b == null) continue;
            String text = new String(b, StandardCharsets.ISO_8859_1);
            for (var e : LIB_GROUPS.entrySet()) if (text.contains(e.getKey())) corePrefixes.addAll(e.getValue());
        }
        return corePrefixes;
    }

    static boolean isLogUtils(String owner, String name, String desc) {
        return owner.equals("com/mojang/logging/LogUtils") && name.equals("getLogger") && desc.equals("()Lorg/slf4j/Logger;");
    }

    /** {@code assert} 문의 켜짐 표시 읽기 — 껍데기에는 그 합성 필드가 없고, Paper 도 assert 를 끄고 돈다. */
    static boolean isAssertSwitch(int op, String name) { return op == Opcodes.GETSTATIC && name.equals("$assertionsDisabled"); }

    /** Paper 가 Mojang 라이브러리에 더한 메서드 — 실행 때 붙는 원본 라이브러리에는 없어 {@link #renamer} 가 같은 뜻의 slf4j 부름으로 바꾼다. */
    static boolean isClassLogger(String owner, String name) {
        return owner.equals("com/mojang/logging/LogUtils") && name.equals("getClassLogger");
    }

    /** {@code getClassLogger} 가 쓰는 이름: 클래스의 짧은 이름. */
    static String loggerName(String owner) { return owner.substring(Math.max(owner.lastIndexOf('/'), owner.lastIndexOf('$')) + 1); }

    /** 몸통이 닿는 라이브러리 클래스 가운데 실행 때 없을 수 있는 것(없으면 null). LogUtils.getLogger() 는 바꿔 쓰므로 뺀다. */
    private String missingLib(MethodNode mn) {
        for (AbstractInsnNode in : mn.instructions) {
            List<String> names = new ArrayList<>();
            switch (in) {
                case MethodInsnNode mi -> {
                    if (isLogUtils(mi.owner, mi.name, mi.desc) || isClassLogger(mi.owner, mi.name)) continue;
                    names.add(mi.owner);
                    descNames(mi.desc, names);
                }
                case FieldInsnNode fi -> {
                    names.add(fi.owner);
                    descNames(fi.desc, names);
                }
                case TypeInsnNode ti -> descNames(ti.desc.startsWith("[") ? ti.desc : "L" + ti.desc + ";", names);
                case MultiANewArrayInsnNode ma -> descNames(ma.desc, names);
                case LdcInsnNode ld -> {
                    if (ld.cst instanceof Type t) descNames(t.getDescriptor(), names);
                }
                case InvokeDynamicInsnNode id -> {
                    descNames(id.desc, names);
                    for (Object a : id.bsmArgs) if (a instanceof Handle h) names.add(h.getOwner());
                }
                default -> { }
            }
            for (String n : names) {
                Model m = model(n);
                if (m != null && m.library && !runtimeLib(n)) return n;
            }
        }
        return null;
    }

    private static void descNames(String desc, List<String> out) {
        Type t = Type.getType(desc);
        if (t.getSort() == Type.METHOD) {
            for (Type a : t.getArgumentTypes()) descNames(a.getDescriptor(), out);
            descNames(t.getReturnType().getDescriptor(), out);
            return;
        }
        if (t.getSort() == Type.ARRAY) t = t.getElementType();
        if (t.getSort() == Type.OBJECT) out.add(t.getInternalName());
    }

    /** Paper 클래스 사슬을 따라 몸통을 찾는다(정적·특수 호출은 선언 클래스, 가상 호출은 받는 쪽의 위쪽 몸통). */
    private MethodNode paperBody(String owner, String name, String desc) {
        for (String s = owner; s != null; ) {
            ClassNode cn = paperNode(s);
            if (cn == null) return null;
            for (MethodNode mn : cn.methods) if (mn.name.equals(name) && mn.desc.equals(desc)) return mn;
            if (name.equals("<init>")) return null;
            s = cn.superName;
        }
        return null;
    }

    /** 손 shim(호환 계층의 범위 클래스)이 상위로 두는 생성 클래스 — 그 객체는 ShimCtor 로 만들어져 필드가 비어 있을 수 있다. */
    private void markHandAncestors() {
        for (String n : g.existing.dirClasses()) {
            // 바닐라 꾸러미 밖에서는 Paper 에도 있는 클래스만 본다 — 호환 보기(NmsLinked…)는 Paper 생성자로 만들어 필드가 찬다
            if (!g.scope.containsKey(n) && !n.startsWith("net/minecraft/") && !n.startsWith("com/mojang/math/")) continue;
            Model m = model(n);
            for (String s = m == null ? null : m.superName; s != null; ) {
                Model sm = model(s);
                if (sm == null) break;
                if (sm.generated) handAncestors.add(s);
                s = sm.superName;
            }
        }
    }

    private void fixpoint() {
        Map<Key, List<Key>> dependents = new HashMap<>();
        Map<String, List<Key>> ctorDependents = new HashMap<>();
        ArrayDeque<Key> removed = new ArrayDeque<>();
        for (Key k : List.copyOf(alive)) {
            Deps d = deps.get(k);
            if (d.dead != null) {
                remove(k, d.dead, d.deadOn, removed);
                continue;
            }
            for (Key n : d.needs) dependents.computeIfAbsent(n, x -> new ArrayList<>()).add(k);
            for (Key n : d.lambdas) dependents.computeIfAbsent(n, x -> new ArrayList<>()).add(k);
            for (String c : d.needCtorsOf) ctorDependents.computeIfAbsent(c, x -> new ArrayList<>()).add(k);
        }
        // 필요하다고 적었지만 애초에 후보가 아닌 것(없는 멤버)은 분석이 이미 dead 로 만든다. 여기서는 사라지는 것을 퍼뜨린다.
        Set<String> deadCtorClasses = new HashSet<>();
        while (!removed.isEmpty()) {
            Key r = removed.poll();
            for (Key d : dependents.getOrDefault(r, List.of())) {
                if (alive.contains(d)) remove(d, "needs a member that was not copied", r.id(), removed);
            }
            if (r.name().equals("<init>") && deadCtorClasses.add(r.owner())) {
                for (Key d : ctorDependents.getOrDefault(r.owner(), List.of())) {
                    if (alive.contains(d)) remove(d, "reads an instance field of a class whose constructor was not copied", r.id(), removed);
                }
            }
        }
    }

    private void remove(Key k, String why, String on, ArrayDeque<Key> removed) {
        if (!alive.remove(k)) return;
        removedWhy.put(k, why);
        if (on != null) removedOn.put(k, on);
        removed.add(k);
    }

    // ───────────────────────── 몸통 분석 ─────────────────────────

    private Deps analyze(Key k) {
        Deps d = new Deps();
        MethodNode mn = paperMethod(k);
        if (mn == null) {
            d.dead("no Paper body", k.id());
            return d;
        }
        if (!sameAsVanilla(k, mn)) paperDiffers++;
        // 몹 목표: 손 Goal(·상위 목표)이 서버 보기를 맡는 메서드 — 보기면 상위로, 플러그인이 만든 목표만 Paper 몸통
        if (goalOverride(k, mn)) d.viewGuard = true;
        sliceBody = mn;
        if (isSlice(k)) {
            String lib = missingLib(mn);
            if (lib != null) {
                d.dead("uses a library that may be missing at runtime (class initialization)", lib);
                return d;
            }
        }
        MethodInsnNode cut = alwaysThrowCut(k);
        if (cut == null) for (TryCatchBlockNode tc : mn.tryCatchBlocks) if (tc.type != null) needClass(d, tc.type);
        AbstractInsnNode skip = null;
        int pendingNew = 0;
        ctorAfterSuper = false;
        for (AbstractInsnNode in : mn.instructions) {
            if (d.dead != null && !allReasons) break;
            // 생성자 안 상위·this 생성자 호출 뒤인지(NEW 짝이 없는 INVOKESPECIAL <init>) — 그 뒤의 리다이렉트 필드 쓰기는 this 가 이미 만들어진 뒤다
            if (in.getOpcode() == Opcodes.NEW) pendingNew++;
            else if (in instanceof MethodInsnNode cm && cm.getOpcode() == Opcodes.INVOKESPECIAL && cm.name.equals("<init>")) {
                if (pendingNew > 0) pendingNew--;
                else ctorAfterSuper = true;
            }
            if (cut != null && in == cut) {
                method(d, k, cut.getOpcode(), cut.owner, cut.name, cut.desc);
                break;   // 그 뒤는 닿지 않는다 — emitCut 이 잘라 낸다
            }
            if (in == skip) continue;   // 필드 사슬(@NmsFieldChain)로 손 메서드가 맡은 부름
            if (in instanceof FieldInsnNode f0) {
                AbstractInsnNode c = fieldChain(d, k, f0);
                if (c != null) {
                    skip = c;
                    continue;
                }
            }
            switch (in) {
                case MethodInsnNode mi -> method(d, k, mi.getOpcode(), mi.owner, mi.name, mi.desc);
                case FieldInsnNode fi -> field(d, k, fi.getOpcode(), fi.owner, fi.name, fi.desc);
                case TypeInsnNode ti -> {
                    needClass(d, ti.desc);
                    if (ti.getOpcode() == Opcodes.NEW) needInit(d, ti.desc);
                }
                case MultiANewArrayInsnNode ma -> needClass(d, ma.desc);
                case LdcInsnNode ld -> {
                    if (ld.cst instanceof Type t) needClass(d, t.getSort() == Type.METHOD ? null : t.getDescriptor());
                    else if (ld.cst instanceof Handle h) handle(d, k, h);
                    else if (!(ld.cst instanceof String || ld.cst instanceof Number)) d.dead("ldc constant dynamic or handle kind", k.id());
                }
                case InvokeDynamicInsnNode id -> indy(d, k, id);
                case FrameNode fr -> {
                    for (List<Object> l : java.util.Arrays.asList(fr.local, fr.stack)) {
                        if (l == null) continue;
                        for (Object o : l) if (o instanceof String s) needClass(d, s);
                    }
                }
                default -> { }
            }
        }
        return d;
    }

    private boolean goalOverride(Key k, MethodNode mn) {
        if (!menus.isGoal(k.owner()) || (mn.access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) != 0 || k.name().startsWith("<")) return false;
        String key = k.name() + k.desc();
        return key.equals(OwnGoals.CAN_USE) || menus.handSuper(k.owner(), key) != null;
    }

    /**
     * 필드 사슬: 손 shim 에 없는 필드를 읽고 곧바로 그 값의 메서드 하나를 부르는 꼴({@code this.components.asPatch()})을, 손 shim 이
     * {@code @NmsFieldChain("필드:서술자|이름서술자")} 로 적은 같은 뜻의 손 메서드 하나로 바꾼다. 바꿀 수 있으면 건너뛸 부름 명령, 아니면 null.
     */
    private AbstractInsnNode fieldChain(Deps d, Key self, FieldInsnNode fi) {
        if (fi.getOpcode() != Opcodes.GETFIELD) return null;
        Model m = model(fi.owner);
        if (m == null || m.fieldChains.isEmpty() || m.fields.containsKey(fi.name + ":" + fi.desc)) return null;
        AbstractInsnNode next = fi.getNext();
        while (next != null && next.getOpcode() < 0) {
            if (next instanceof FrameNode) return null;
            next = next.getNext();
        }
        if (!(next instanceof MethodInsnNode mi) || mi.getOpcode() == Opcodes.INVOKESTATIC || !("L" + mi.owner + ";").equals(fi.desc)) return null;
        String hand = m.fieldChains.get(fi.name + ":" + fi.desc + "|" + mi.name + mi.desc);
        if (hand == null) return null;
        String hn = hand.substring(0, hand.indexOf('(')), hd = hand.substring(hand.indexOf('('));
        if (!Type.getReturnType(hd).equals(Type.getReturnType(mi.desc)) || Type.getArgumentTypes(hd).length != 0 || Type.getArgumentTypes(mi.desc).length != 0) return null;
        method(d, self, Opcodes.INVOKEVIRTUAL, fi.owner, hn, hd);
        d.acc.put(fi.owner + "." + fi.name + ":" + fi.desc + "|" + fi.getOpcode(), new String[] {hn, hd, "chain", mi.owner + "." + mi.name + mi.desc});
        viaChainCount++;
        return mi;
    }

    int viaChainCount;

    /** 프로세스·JVM 전역을 바꾸는 JDK 호출(복사 몸통이 서버를 끄거나 전역 상태를 바꾸지 않게 — Furnace 가 직접 다룬다). */
    static final Set<String> DENIED = Set.of(
            "java/lang/System#exit", "java/lang/Runtime#exit", "java/lang/Runtime#halt", "java/lang/Runtime#addShutdownHook", "java/lang/Runtime#removeShutdownHook",
            "java/lang/System#setOut", "java/lang/System#setErr", "java/lang/System#setIn", "java/lang/System#setProperty", "java/lang/System#clearProperty",
            "java/lang/System#setProperties", "java/lang/System#setSecurityManager", "java/lang/System#load", "java/lang/System#loadLibrary",
            "java/lang/Runtime#load", "java/lang/Runtime#loadLibrary", "java/lang/Runtime#exec", "java/lang/ProcessBuilder#start", "java/lang/Thread#stop");

    /** 다른 곳에 있는 상태를 Paper 의 빈 표에서 읽어 거짓 답을 내는 몸통: Furnace 는 플러그인을 자기 관리자에서 읽어 이 표가 늘 비어 있다(/paper dumpplugins 가 "플러그인 없음"을 적는다). */
    private static final Set<String> READS_EMPTY_STATE = Set.of("io/papermc/paper/command/subcommands/DumpPluginsCommand#writeProviders");

    /** 못 받아들일 자료를 만나면 서버를 끄는 몸통: 끄는 대신 부른 쪽에 예외를 준다({@code NmsShell.refuseExit}, 12-23). */
    private static final Set<String> EXIT_THROWS = Set.of("net/minecraft/world/level/chunk/storage/SerializableChunkData");

    private static boolean exitThrows(String owner, String callee, String name) {
        return EXIT_THROWS.contains(owner) && callee.equals("java/lang/System") && name.equals("exit");
    }

    private void method(Deps d, Key self, int op, String owner, String name, String desc) {
        if (exitThrows(self.owner(), owner, name)) return;
        if (READS_EMPTY_STATE.contains(owner + "#" + name)) {
            d.dead("reads Paper state that Furnace keeps elsewhere", owner + "#" + name);
            return;
        }
        if (DENIED.contains(owner + "#" + name)) {
            d.dead("process-wide JDK call", owner + "#" + name);
            return;
        }
        if (owner.startsWith("[")) {
            needClass(d, owner);   // 배열의 clone 등 — Object 멤버
            return;
        }
        if (op == Opcodes.INVOKESPECIAL && owner.equals(RECORD) && name.equals("<init>")) {
            // 레코드 생성자의 상위 호출 — shim 이 정말 Record 를 상속할 때만 검증기가 받는다
            Model sm = model(self.owner());
            if (sm == null || !RECORD.equals(sm.superName)) d.dead("record shim does not extend java.lang.Record (super constructor call)", self.owner());
            return;
        }
        if (!needClass(d, owner)) return;
        for (Type t : Type.getArgumentTypes(desc)) if (!needType(d, t)) return;
        if (!needType(d, Type.getReturnType(desc))) return;
        if (owner.equals(self.owner()) && name.startsWith(LAMBDA_PREFIX)) {
            Key l = new Key(owner, name, desc);
            if (paperMethod(l) == null) d.dead("missing lambda body", l.id());
            else d.lambdas.add(l);
            return;
        }
        if (isClassLogger(owner, name)) return;
        if (isSlice(self) && isLogUtils(owner, name, desc)) return;   // sliceCode 가 LoggerFactory.getLogger(자기 클래스) 로 바꾼다
        if (isCtorFill(self) && (registryWrite(owner, name) || effects(owner, name, desc) != null)) {
            d.dead("a constructor field slice registers or starts threads", owner + "#" + name + desc);
            return;
        }
        if (isSlice(self) && registryWrite(owner, name)) {
            String e = registryWriteDenied(sliceBody);
            if (e != null) {
                d.dead(e, owner + "#" + name + desc);
                return;
            }
        }
        if (isSlice(self)) {
            String e = effects(owner, name, desc);
            if (e != null) {
                d.dead(e, owner + "#" + name + desc);
                return;
            }
        }
        if (signaturePolymorphic(owner, name)) return;   // 부르는 자리의 서술자로 어떤 모양이든 받는다(JVM 명세 2.9.3)
        Found f = resolveMethod(owner, name, desc, op == Opcodes.INVOKESPECIAL && !name.equals("<init>") ? false : op != Opcodes.INVOKESPECIAL);
        if (f == null) {
            d.dead("calls a member missing from the shim world", owner + "#" + name + desc);
            return;
        }
        // => bound 리다이렉트 필드(2026-12-20, 벌집 BeeData): 바깥 클래스의 비공개 필드 접근도 공개 접근자로 간다(아래 거울 갈래)
        RedirectFieldChecks.Redirect pr = redirectOf.get(f.owner + "." + name + ":" + desc);
        boolean viaBound = pr != null && pr.bound() && pr.accessors() != null && mirrors.contains(f.owner + "." + name + ":" + desc);
        if ((f.access & Opcodes.ACC_PRIVATE) != 0 && !f.owner.equals(self.owner()) && !sameNest(self.owner(), f.owner) && !viaBound) {
            d.dead("private member of another class (no nest attributes in shells)", f.owner + "#" + name + desc);
            return;
        }
        if (op == Opcodes.INVOKESTATIC && f.model.initTrap) {
            d.dead("class initialization throws", f.owner);
            return;
        }
        live(d, f, name, desc);
    }

    /** {@code MethodHandle}·{@code VarHandle} 의 서명 다형 메서드인가 — 선언은 {@code native Object… 하나}뿐이라 부르는 자리의 서술자로는 찾을 수 없다. */
    static boolean signaturePolymorphic(String owner, String name) {
        Class<?> c = owner.equals("java/lang/invoke/VarHandle") ? java.lang.invoke.VarHandle.class
                : owner.equals("java/lang/invoke/MethodHandle") ? java.lang.invoke.MethodHandle.class : null;
        if (c == null) return false;
        for (var m : c.getDeclaredMethods()) {
            if (m.getName().equals(name) && m.isVarArgs() && java.lang.reflect.Modifier.isNative(m.getModifiers())
                    && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Object[].class) return true;
        }
        return false;
    }

    private void live(Deps d, Found f, String name, String desc) {
        if (f.model.library) return;
        if ((f.access & Opcodes.ACC_ABSTRACT) != 0) return;   // 받는 쪽 구현이 정한다(껍데기면 그쪽이 던진다)
        if (!f.model.shellMethods.contains(name + desc)) return;
        // Paper 에서 추상인데 생성 shim 이 던지는 몸통으로 채운 것(예: 레일 모양 속성) — 추상처럼 받는 쪽 구현이 정한다
        if (paperAbstract(f.owner, name, desc)) return;
        Key t = new Key(f.owner, name, desc);
        if (!deps.containsKey(t) && !alive.contains(t)) {
            d.dead("calls a throwing shell member", t.id());
            return;
        }
        d.needs.add(t);
    }

    /**
     * Paper 생성자가 늘 같은 처음 상태의 새 객체를 넣는 final 필드 가운데 접근자의 보기도 새 엔티티에서 바로 그 상태인 것(2026-12-22): 생성자의 쓰기를 거울
     * 칸에 그대로 둔다(거울은 아무도 읽지 않는다). {@code new PaperLootableInventoryData()} 는 인자가 없다. 수레의 명령 블록·스포너·틱 함수와 주민의
     * 소문 표도 자기 자신만 받아 빈 상태로 시작한다.
     */
    private static final Set<String> CTOR_FRESH_VIEWS = Set.of(
            "net/minecraft/world/entity/vehicle/AbstractMinecartContainer.lootableData", "net/minecraft/world/entity/vehicle/ChestBoat.lootableData",
            "net/minecraft/world/entity/vehicle/MinecartCommandBlock.commandBlock", "net/minecraft/world/entity/vehicle/MinecartSpawner.spawner",
            "net/minecraft/world/entity/vehicle/MinecartSpawner.ticker", "net/minecraft/world/entity/npc/Villager.gossips");

    /** 필드 접근: 바로 읽고 쓸 수 없으면(손 shim 에 없는 필드 등) Paper 의 단순 접근자(getX/setX — 몸통이 그 필드 읽기·쓰기 하나뿐)로 바꿔 본다. */
    /** 지금 훑는 생성자에서 상위·this 생성자 호출을 지났는가(필드 쓰기 판정용). */
    private boolean ctorAfterSuper;

    private void field(Deps d, Key self, int op, String owner, String name, String desc) {
        Deps t = new Deps();
        fieldDirect(t, self, op, owner, name, desc);
        // 생성자 안 GETFIELD 는 검증기상 상위 생성자 호출 뒤일 수밖에 없어 접근자 호출로 바꿔도 된다(PUTFIELD 는 앞일 수 있어 안 됨)
        RedirectFieldChecks.Redirect deadR = t.dead != null && t.dead.startsWith("field redirect mirror") ? redirectOf.get(t.deadOn) : null;
        boolean boundSubCtorPut = deadR != null && deadR.bound() && op == Opcodes.PUTFIELD && !self.owner().equals(deadR.decl());
        if (t.dead == null || op == Opcodes.GETSTATIC || op == Opcodes.PUTSTATIC || (self.name().equals("<init>") && op != Opcodes.GETFIELD && !boundSubCtorPut && !ctorAfterSuperPut(self, deadR)) || isSlice(self)
                || !(t.dead.startsWith("field missing") || t.dead.startsWith("instance field") || t.dead.startsWith("field redirect mirror")
                        || t.dead.startsWith("private field of another class"))) {
            merge(d, t);
            return;
        }
        // 리다이렉트 필드: 플러그인 바이트코드처럼 생성 접근자(FieldRedirects)로 — 서버 객체의 값(소유 검사 포함)
        if (t.dead.startsWith("field redirect mirror")) {
            RedirectFieldChecks.Redirect r = redirectOf.get(t.deadOn);
            String m = r == null ? null : op == Opcodes.GETFIELD ? r.getter() : r.setter();
            // 생성자 쓰기는 상위 생성자 호출 앞일 수 있어 막지만, => bound 의 남(하위 클래스) 생성자 쓰기는 상위 클래스 필드라 늘 그 뒤다
            boolean ctorPut = op == Opcodes.PUTFIELD && self.name().equals("<init>") && !ctorAfterSuper && !(r != null && r.bound() && !self.owner().equals(r.decl()));
            if (m != null && r.accessors() != null && !ctorPut) {
                String md = op == Opcodes.GETFIELD ? "(L" + r.selfType() + ";)" + r.valueDesc() : "(L" + r.selfType() + ";" + r.valueDesc() + ")V";
                // 공개가 아닌 형(object-value): Object 로 받은 값을 필드의 형으로 좁힌다
                String cast = op == Opcodes.GETFIELD && r.objectValue() ? r.desc().substring(1, r.desc().length() - 1) : null;
                d.acc.put(owner + "." + name + ":" + desc + "|" + op, cast == null ? new String[] {m, md, "static", r.accessors()} : new String[] {m, md, "static", r.accessors(), cast});
                viaRedirectCount++;
                return;
            }
        }
        String[] acc = accessor(self, op, owner, name, desc);
        if (acc == null) {
            merge(d, t);
            return;
        }
        Deps a = new Deps();
        method(a, self, Opcodes.INVOKEVIRTUAL, owner, acc[0], acc[1]);
        // 접근자는 이미 shim 에 살아 있어야 한다(손·연결·라이브러리). 복사 후보면 같은 필드 길이 죽었거나 자기 자신을 부른다.
        if (a.dead != null || !a.needs.isEmpty() || !a.needCtorsOf.isEmpty()) {
            merge(d, t);
            return;
        }
        merge(d, a);
        d.acc.put(owner + "." + name + ":" + desc + "|" + op, acc);
        viaAccessorCount++;
    }

    private static void merge(Deps d, Deps t) {
        if (t.dead != null) d.dead(t.dead, t.deadOn);
        d.needs.addAll(t.needs);
        d.needCtorsOf.addAll(t.needCtorsOf);
        d.lambdas.addAll(t.lambdas);
        d.acc.putAll(t.acc);
        d.viewGuard |= t.viewGuard;
    }

    /** 상위 생성자 호출 뒤의 리다이렉트 필드 쓰기는 생성 중인 객체에도 접근자(월드 밖 객체는 기록)로 보낼 수 있다. */
    private boolean ctorAfterSuperPut(Key self, RedirectFieldChecks.Redirect r) {
        return ctorAfterSuper && r != null && r.accessors() != null;
    }

    int viaAccessorCount;
    int viaRedirectCount;
    private final Map<String, String[]> accessorMemo = new HashMap<>();

    /**
     * Paper 에서 이 인스턴스 필드를 선언한 클래스의 단순 접근자: 읽기는 {@code aload0; getfield; xreturn} 만인 ()X, 쓰기는
     * {@code aload0; xload1; putfield; return} 만인 (X)V. 어느 Paper 하위 클래스도 덮지 않고, 부르는 쪽에서 접근할 수 있어야 한다(public 또는 같은 패키지).
     */
    private String[] accessor(Key self, int op, String owner, String name, String desc) {
        String memo = owner + "." + name + ":" + desc + "|" + op;
        String[] r;
        if (accessorMemo.containsKey(memo)) r = accessorMemo.get(memo);
        else {
            r = findAccessor(owner, name, desc, op == Opcodes.GETFIELD);
            accessorMemo.put(memo, r);
        }
        if (r == null) return null;
        boolean pub = (Integer.parseInt(r[2]) & Opcodes.ACC_PUBLIC) != 0;
        if (!pub && !pkg(r[3]).equals(pkg(self.owner()))) return null;
        return r;
    }

    private static String pkg(String n) { return n.lastIndexOf('/') < 0 ? "" : n.substring(0, n.lastIndexOf('/')); }

    private String[] findAccessor(String owner, String name, String desc, boolean get) {
        for (String s = owner; s != null; ) {
            ClassNode cn = paperNode(s);
            if (cn == null) return null;
            boolean declares = false;
            for (var f : cn.fields) if (f.name.equals(name) && f.desc.equals(desc) && (f.access & Opcodes.ACC_STATIC) == 0) declares = true;
            if (!declares) {
                s = cn.superName;
                continue;
            }
            Type ft = Type.getType(desc);
            for (MethodNode m : cn.methods) {
                if ((m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_ABSTRACT)) != 0) continue;
                if (!m.desc.equals(get ? "()" + desc : "(" + desc + ")V")) continue;
                List<AbstractInsnNode> real = new ArrayList<>();
                for (AbstractInsnNode in : m.instructions) if (in.getOpcode() >= 0) real.add(in);
                boolean ok = get
                        ? real.size() == 3 && isThis(real.get(0)) && fieldIs(real.get(1), Opcodes.GETFIELD, cn.name, name, desc) && real.get(2).getOpcode() == ft.getOpcode(Opcodes.IRETURN)
                        : real.size() == 4 && isThis(real.get(0)) && real.get(1) instanceof VarInsnNode v && v.var == 1 && v.getOpcode() == ft.getOpcode(Opcodes.ILOAD)
                                && fieldIs(real.get(2), Opcodes.PUTFIELD, cn.name, name, desc) && real.get(3).getOpcode() == Opcodes.RETURN;
                if (!ok || overriddenBelow(cn.name, m.name + m.desc)) continue;
                return new String[] {m.name, m.desc, Integer.toString(m.access), cn.name};
            }
            return null;
        }
        return null;
    }

    private static boolean isThis(AbstractInsnNode in) { return in instanceof VarInsnNode v && v.getOpcode() == Opcodes.ALOAD && v.var == 0; }

    private static boolean fieldIs(AbstractInsnNode in, int op, String owner, String name, String desc) {
        return in instanceof FieldInsnNode f && f.getOpcode() == op && f.owner.equals(owner) && f.name.equals(name) && f.desc.equals(desc);
    }

    /** Paper 의 어느 하위 클래스(인터페이스 구현 포함)가 이 메서드를 다시 선언하는가. */
    private boolean overriddenBelow(String cls, String key) {
        ArrayDeque<String> todo = new ArrayDeque<>(subs().getOrDefault(cls, List.of()));
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String sub = todo.poll();
            if (!seen.add(sub)) continue;
            for (var m : g.paper.members(sub)) if (m.kind() == 'M' && (m.name() + m.desc()).equals(key) && (m.access() & Opcodes.ACC_STATIC) == 0) return true;
            todo.addAll(subs().getOrDefault(sub, List.of()));
        }
        return false;
    }

    private void fieldDirect(Deps d, Key self, int op, String owner, String name, String desc) {
        if (!needClass(d, owner) || !needType(d, Type.getType(desc))) return;
        if (isAssertSwitch(op, name)) return;   // renamer 가 true 로 바꾼다
        boolean isStatic = op == Opcodes.GETSTATIC || op == Opcodes.PUTSTATIC;
        if (isSlice(self) && op == Opcodes.PUTSTATIC) {
            if (!owner.equals(self.owner()) || !sliceFields.get(self).contains(name + ":" + desc)) d.dead("a static initializer slice writes another field", owner + "." + name + ":" + desc);
            return;
        }
        FoundField f = resolveField(owner, name, desc);
        String what = owner + "." + name + ":" + desc;
        if (f == null) {
            d.dead("field missing from the shim world", what);
            return;
        }
        // => bound 리다이렉트 필드(2026-12-20, 벌집 BeeData): 바깥 클래스의 비공개 필드 접근도 공개 접근자로 간다(아래 거울 갈래)
        RedirectFieldChecks.Redirect pr = redirectOf.get(f.owner + "." + name + ":" + desc);
        boolean viaBound = pr != null && pr.bound() && pr.accessors() != null && mirrors.contains(f.owner + "." + name + ":" + desc);
        if ((f.access & Opcodes.ACC_PRIVATE) != 0 && !f.owner.equals(self.owner()) && !sameNest(self.owner(), f.owner) && !viaBound) {
            d.dead("private field of another class (no nest attributes in shells)", what);
            return;
        }
        if (((f.access & Opcodes.ACC_STATIC) != 0) != isStatic) {
            d.dead("field static-ness differs from Paper", what);
            return;
        }
        Model m = f.model;
        if (m.library) return;
        List<Key> cf = isStatic ? null : ctorFill.get(f.owner + "." + name + ":" + desc);
        if (cf != null) {
            // 생성자 필드(CtorFills): 손 생성자가 Paper 조각으로 넣는다 — 그 조각이 다 살아 있어야(Paper 에서도 생성자 밖에서는 쓰지 않는다)
            if (op == Opcodes.PUTFIELD && !(self.name().equals("<init>") && self.owner().equals(f.owner))) d.dead("writes a constructor-filled field outside its constructor", what);
            else for (Key c : cf) if (!c.equals(self)) d.needs.add(c);
            return;
        }
        if (isStatic) {
            if (m.initTrap) d.dead("class initialization throws", f.owner);
            else if (m.shellFields.contains(name + ":" + desc) && !bootstrapTrigger(self)) {
                Key s = fieldSlice.get(f.owner + "." + name + ":" + desc);
                if (s == null || !(alive.contains(s) || deps.containsKey(s))) {
                    if (!neverWritten(f.owner, name, desc) && !defaultInitialized(f.owner, name, desc, m) && !onlyDefaultWritten(f.owner, name, desc)) d.dead("static field without a value", f.owner + "." + name + ":" + desc);
                }
                else if (!s.equals(self)) d.needs.add(s);
            }
            return;
        }
        if (mirrors.contains(f.owner + "." + name + ":" + desc)) {
            if (op == Opcodes.PUTFIELD && blockConstructorWrite(self, f.owner)) return;
            if (op == Opcodes.PUTFIELD && self.name().equals("<init>") && self.owner().equals(f.owner) && CTOR_FRESH_VIEWS.contains(f.owner + "." + name)) return;
            // => bound(2026-12-16): 껍데기 필드가 new 로 만든 객체의 값 자리 — 선언 클래스 생성자의 쓰기는 그대로(묶인 보기는 생성 중엔 묶이지 않은 것으로 본다)
            RedirectFieldChecks.Redirect br = redirectOf.get(f.owner + "." + name + ":" + desc);
            if (op == Opcodes.PUTFIELD && br != null && br.bound() && self.name().equals("<init>") && self.owner().equals(f.owner)) return;
            d.dead("field redirect mirror (the value lives on the server object)", f.owner + "." + name + ":" + desc);
            return;
        }
        if (goalOuters.contains(f.owner + "." + name + ":" + desc)) return;
        if (menus.is(f.owner)) {
            // 플러그인이 만든 바닐라 창(2026-12-21, ServerViewMenus): 합치기가 더한 Paper 필드. 값은 Paper 생성자가 넣고 서버 창 보기에서는 비어 있다 —
            // 이 클래스(·하위)와 그 안쪽 클래스의 몸통만 쓰고(안쪽 객체는 Paper 생성자 안에서만 생긴다), 이 클래스 인스턴스 메서드는 보기 가드를 받는다
            boolean own = menus.within(self.owner(), f.owner);
            if (!own && !self.owner().startsWith(f.owner + "$")) {
                d.dead("instance field of a menu class whose objects can be server window views, used from another class", what);
                return;
            }
            if (own && !self.name().equals("<init>") && !self.name().startsWith(LAMBDA_PREFIX)) {
                MethodNode pm = paperMethod(self);
                if (pm != null && (pm.access & Opcodes.ACC_STATIC) == 0) d.viewGuard = true;
            }
            d.needCtorsOf.add(f.owner);
            for (String k : m.shellMethods) {
                if (!k.startsWith("<init>(") || k.startsWith("<init>(" + SHIM_CTOR)) continue;
                Key c = new Key(f.owner, "<init>", k.substring(6));
                if (!alive.contains(c) && !deps.containsKey(c)) {
                    d.dead("instance field of a class whose constructor cannot be copied", c.id());
                    return;
                }
                if (!c.equals(self)) d.needs.add(c);
            }
            return;
        }
        if (m.generated) {
            if (handAncestors.contains(f.owner)) {
                d.dead("instance field of a class hand shims extend (wrapper objects leave it empty)", f.owner + "." + name + ":" + desc);
                return;
            }
            d.needCtorsOf.add(f.owner);
            for (String k : m.shellMethods) {
                if (!k.startsWith("<init>(") || k.startsWith("<init>(" + SHIM_CTOR)) continue;
                Key c = new Key(f.owner, "<init>", k.substring(6));
                if (alwaysThrowCut(c) != null) {
                    d.dead("instance field of a class whose constructor always throws (objects come from the server table)", c.id());
                    return;
                }
                if (!alive.contains(c) && !deps.containsKey(c)) {
                    d.dead("instance field of a class whose constructor cannot be copied", c.id());
                    return;
                }
                d.needs.add(c);
            }
            return;
        }
        // 손 shim: 손으로 선언한 필드만(합치기는 인스턴스 필드를 더하지 않는다), 감싸개 클래스(ShimCtor) 는 연결 객체 필드 읽기만
        if (m.clientFields.contains(name + ":" + desc)) return;
        if (LAZY_CACHES.contains(f.owner + "." + name)) return;   // 빈 값에서 처음 쓸 때 짜 넣는 캐시 — 감싸개 객체도 같은 처음 상태
        if (m.shimCtor && !m.frameCtorOnly) {
            if (op != Opcodes.GETFIELD || !m.linkedFields.contains(name + ":" + desc)) d.dead("instance field of a wrapper hand shim", f.owner + "." + name + ":" + desc);
        }
        else if (m.shellFields.contains(name + ":" + desc)) d.dead("instance field without a value", f.owner + "." + name + ":" + desc);
    }

    private void indy(Deps d, Key self, InvokeDynamicInsnNode id) {
        String bsm = id.bsm.getOwner();
        for (Type t : Type.getArgumentTypes(id.desc)) if (!needType(d, t)) return;
        if (!needType(d, Type.getReturnType(id.desc))) return;
        switch (bsm) {
            case "java/lang/invoke/StringConcatFactory" -> { }
            case "java/lang/invoke/LambdaMetafactory" -> {
                for (Object a : id.bsmArgs) {
                    if (a instanceof Handle h) handle(d, self, h);
                    else if (a instanceof Type t) {
                        if (t.getSort() == Type.METHOD) {
                            for (Type x : t.getArgumentTypes()) if (!needType(d, x)) return;
                            if (!needType(d, t.getReturnType())) return;
                        } else needClass(d, t.getDescriptor());
                    }
                }
            }
            case "java/lang/runtime/SwitchBootstraps" -> {
                for (Object a : id.bsmArgs) {
                    if (a instanceof Type t) needClass(d, t.getDescriptor());
                    else if (!(a instanceof String || a instanceof Integer)) d.dead("switch bootstrap argument kind", self.id());
                }
            }
            case "java/lang/runtime/ObjectMethods" -> {
                // 레코드 equals·hashCode·toString: 자기 클래스와 자기 필드 읽기 핸들만(접근자로 바꿀 수 없으니 필드가 곧바로 살아 있어야)
                for (Object a : id.bsmArgs) {
                    if (a instanceof Type t) {
                        if (!t.getInternalName().equals(self.owner())) d.dead("record bootstrap for another class", t.getInternalName());
                    } else if (a instanceof Handle h) {
                        if (h.getTag() != Opcodes.H_GETFIELD || !h.getOwner().equals(self.owner())) d.dead("record bootstrap handle kind", h.getOwner() + "." + h.getName());
                        else fieldDirect(d, self, Opcodes.GETFIELD, h.getOwner(), h.getName(), h.getDesc());
                    } else if (!(a instanceof String)) d.dead("record bootstrap argument kind", self.id());
                }
            }
            default -> d.dead("invokedynamic bootstrap not supported", bsm + "#" + id.bsm.getName());
        }
    }

    private void handle(Deps d, Key self, Handle h) {
        int tag = h.getTag();
        if (tag >= Opcodes.H_GETFIELD && tag <= Opcodes.H_PUTSTATIC) {
            d.dead("field handle", h.getOwner() + "." + h.getName());
            return;
        }
        int op = switch (tag) {
            case Opcodes.H_INVOKESTATIC -> Opcodes.INVOKESTATIC;
            case Opcodes.H_INVOKESPECIAL, Opcodes.H_NEWINVOKESPECIAL -> Opcodes.INVOKESPECIAL;
            case Opcodes.H_INVOKEINTERFACE -> Opcodes.INVOKEINTERFACE;
            default -> Opcodes.INVOKEVIRTUAL;
        };
        if (tag == Opcodes.H_NEWINVOKESPECIAL) needInit(d, "L" + h.getOwner() + ";");
        method(d, self, op, h.getOwner(), h.getName(), h.getDesc());
    }

    /** NEW C: C 의 클래스 초기화가 던지면 안 된다. */
    private void needInit(Deps d, String internal) {
        Model m = model(internal.startsWith("L") ? internal.substring(1, internal.length() - 1) : internal);
        if (m != null && m.initTrap) d.dead("class initialization throws", m.name);
    }

    private boolean needType(Deps d, Type t) {
        if (t.getSort() == Type.ARRAY) t = t.getElementType();
        if (t.getSort() != Type.OBJECT) return true;
        return needClass(d, t.getInternalName());
    }

    /** 이름(내부 이름·서술자·배열)이 가리키는 클래스가 shim 세계에 있어야 한다. */
    private boolean needClass(Deps d, String n) {
        if (n == null) return true;
        if (n.startsWith("[")) {
            Type t = Type.getType(n).getElementType();
            if (t.getSort() != Type.OBJECT) return true;
            n = t.getInternalName();
        } else if (n.startsWith("L") && n.endsWith(";")) {
            n = n.substring(1, n.length() - 1);
        }
        if (model(n) == null) {
            d.dead("class missing from the shim world", n);
            return false;
        }
        if (hierarchyDiffers(n)) {
            d.dead("class hierarchy differs from Paper (the verifier would reject the copy)", n);
            return false;
        }
        recordMention(d, n);
        return d.dead == null;
    }

    private final Map<String, Boolean> hierarchyDiff = new HashMap<>();

    private static final String RECORD = "java/lang/Record";
    private static final String OBJECT = "java/lang/Object";

    /** Paper 에선 레코드인데 shim 은 Object 를 상속하는 클래스(hierarchyDiffers 가 채운다). */
    private final Set<String> looseRecords = new HashSet<>();

    /**
     * 검증기가 "느슨한 레코드" 형식을 java/lang/Record 와 견주는 것은 한 몸통에 두 이름이 함께 적힐 때뿐이다(형식은 서술자·프레임·
     * 형 변환에서만 온다). 그러면 그 몸통은 버린다.
     */
    private void recordMention(Deps d, String n) {
        if (n.equals(RECORD)) d.namesRecord = true;
        else if (looseRecords.contains(n)) d.namesLooseRecord = n;
        else return;
        if (d.namesRecord && d.namesLooseRecord != null)
            d.dead("record shim does not extend java.lang.Record and the body uses Record as a type", d.namesLooseRecord);
    }

    /**
     * shim 의 상위 클래스 사슬이 Paper 와 다른가(손 shim 이 상위를 바꾼 곳). 복사 몸통의 프레임·생성자 호출은 Paper 사슬을 가정하므로
     * 다르면 검증기가 클래스 전체를 거절한다(VerifyError — 한 메서드 때문에 클래스의 모든 멤버가 죽는다). 인터페이스는 검증기가 보지 않는다.
     */
    private boolean hierarchyDiffers(String n) {
        Boolean c = hierarchyDiff.get(n);
        if (c != null) return c;
        boolean diff = false;
        String s = n;
        while (s != null) {
            Model m = model(s);
            if (m == null || m.library) break;
            var pc = g.paper.classes().get(s);
            if (pc == null) break;   // Paper 표 밖(호환 계층 전용 등) — 그 위는 비교할 것이 없다
            if (!java.util.Objects.equals(pc.superName(), m.superName)) {
                // 손 shim 이 레코드를 평범한 final 클래스로 쓴 곳(Paper 상위 Record, shim 상위 Object): Record 형식과 만나는
                // 몸통만 검증기가 거절하므로 클래스 전체를 막지 않고 몸통마다 본다(needClass·method 의 Record 검사).
                if (s.equals(n) && RECORD.equals(pc.superName()) && OBJECT.equals(m.superName)) {
                    looseRecords.add(n);
                    break;
                }
                diff = true;
                break;
            }
            s = m.superName;
        }
        hierarchyDiff.put(n, diff);
        return diff;
    }

    // ───────────────────────── 해석(JVM 규칙을 줄인 것) ─────────────────────────

    /** Paper 서명표에서 그 메서드가 추상인가. */
    private boolean paperAbstract(String owner, String name, String desc) {
        org.domi.furnace.tools.extract.SigTable t = g.table(owner);
        if (t == null || t.classes().get(owner) == null) return false;
        for (org.domi.furnace.tools.extract.SigTable.Member m : t.members(owner)) {
            if (m.kind() == 'M' && m.name().equals(name) && m.desc().equals(desc)) return (m.access() & Opcodes.ACC_ABSTRACT) != 0;
        }
        return false;
    }

    private record Found(String owner, int access, Model model) {}

    private record FoundField(String owner, int access, Model model) {}

    /** 메서드 해석: 클래스 사슬 먼저, 그다음 상위 인터페이스(구체 기본 메서드 우선). */
    private Found resolveMethod(String owner, String name, String desc, boolean virtual) {
        String key = name + desc;
        Model m0 = model(owner);
        if (m0 == null) return null;
        if (name.equals("<init>")) {
            Integer a = m0.methods.get(key);
            return a == null ? null : new Found(owner, a, m0);
        }
        List<String> itfs = new ArrayList<>();
        for (String s = owner; s != null; ) {
            Model m = model(s);
            if (m == null) return null;
            Integer a = m.methods.get(key);
            if (a != null) return new Found(s, a, m);
            itfs.addAll(m.interfaces);
            s = m.superName;
        }
        Found abs = null;
        ArrayDeque<String> todo = new ArrayDeque<>(itfs);
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String s = todo.poll();
            if (!seen.add(s)) continue;
            Model m = model(s);
            if (m == null) return null;
            Integer a = m.methods.get(key);
            if (a != null && (a & Opcodes.ACC_STATIC) == 0) {
                if ((a & Opcodes.ACC_ABSTRACT) == 0) return new Found(s, a, m);
                if (abs == null) abs = new Found(s, a, m);
            }
            todo.addAll(m.interfaces);
        }
        return abs;
    }

    /** 필드 해석: 자기 → 상위 인터페이스 → 상위 클래스. */
    private FoundField resolveField(String owner, String name, String desc) {
        String key = name + ":" + desc;
        Set<String> seen = new HashSet<>();
        for (String s = owner; s != null; ) {
            Model m = model(s);
            if (m == null) return null;
            Integer a = m.fields.get(key);
            if (a != null) return new FoundField(s, a, m);
            FoundField fi = fieldInInterfaces(m.interfaces, key, seen);
            if (fi != null) return fi;
            s = m.superName;
        }
        return null;
    }

    private FoundField fieldInInterfaces(List<String> itfs, String key, Set<String> seen) {
        for (String i : itfs) {
            if (!seen.add(i)) continue;
            Model m = model(i);
            if (m == null) continue;
            Integer a = m.fields.get(key);
            if (a != null) return new FoundField(i, a, m);
            FoundField f = fieldInInterfaces(m.interfaces, key, seen);
            if (f != null) return f;
        }
        return null;
    }

    private Model model(String n) {
        if (models.containsKey(n)) return models.get(n);
        byte[] b = out.get(n);
        boolean inOut = b != null;
        if (b == null) b = g.existing.bytesOf(n);
        Model m = null;
        if (b != null) {
            m = read(b);
            m.inOut = inOut;
            m.generated = g.shells.contains(n);
            m.hand = !m.generated && g.existing.has(n);
            m.library = !m.generated && !m.hand;
            if (n.equals("com/mojang/brigadier/tree/CommandNode")) paperBrigadier(m);
        }
        models.put(n, m);
        return m;
    }

    /** Paper 가 Brigadier 에 더한 멤버 — 실행 때 {@code BrigadierPatch} 가 같은 것을 넣는다(바닐라 라이브러리 jar 에는 없다). */
    private static void paperBrigadier(Model m) {
        m.methods.put("removeCommand(Ljava/lang/String;)V", Opcodes.ACC_PUBLIC);
        m.fields.put("clientNode:Lcom/mojang/brigadier/tree/CommandNode;", Opcodes.ACC_PUBLIC);
    }

    private static Model read(byte[] b) {
        Model m = new Model();
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                m.name = name;
                m.access = access;
                m.superName = superName;
                m.interfaces = interfaces == null ? List.of() : List.of(interfaces);
            }

            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                if (descriptor.equals(FRAME_CTOR_ONLY)) m.frameCtorOnly = true;
                if (!descriptor.equals(FullShells.SHELL_MEMBER)) return null;
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(String name, Object value) {
                        if (name.equals("initTrap") && Boolean.TRUE.equals(value)) m.initTrap = true;
                    }
                };
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                String k = name + ":" + descriptor;
                m.fields.put(k, access);
                return new FieldVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                        if (desc.equals(FullShells.SHELL_MEMBER)) m.shellFields.add(k);
                        if (desc.equals(LINKED_FIELD)) m.linkedFields.add(k);
                        if (desc.equals(CLIENT_FIELD)) m.clientFields.add(k);
                        return null;
                    }
                };
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                String k = name + descriptor;
                m.methods.put(k, access);
                if (name.equals("<init>") && descriptor.startsWith("(" + SHIM_CTOR)) m.shimCtor = true;
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                        if (desc.equals(FullShells.SHELL_MEMBER)) m.shellMethods.add(k);
                        if (desc.equals(PAPER_BODY)) {
                            m.shellMethods.add(k);
                            m.paperBodies.add(k);
                        }
                        if (!desc.equals(FIELD_CHAIN)) return null;
                        return new AnnotationVisitor(Opcodes.ASM9) {
                            @Override
                            public void visit(String n, Object value) {
                                if (n.equals("value") && value instanceof String v) m.fieldChains.put(v, k);
                            }
                        };
                    }
                };
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return m;
    }

    // ───────────────────────── Paper 몸통 ─────────────────────────

    private MethodNode paperMethod(Key k) {
        if (isSlice(k)) return slices.get(k);
        if (isCtorFill(k)) return ctorFillBodies.get(k);
        ClassNode cn = paperNode(k.owner());
        if (cn == null) return null;
        for (MethodNode mn : cn.methods) {
            if (mn.name.equals(k.name()) && mn.desc.equals(k.desc())) return mn.instructions.size() == 0 ? null : mn;
        }
        return null;
    }

    private ClassNode paperNode(String n) {
        if (paperNodes.containsKey(n)) return paperNodes.get(n);
        ClassNode cn = null;
        ZipFile src = vanillaBodied(n) ? vanilla : paper;
        ZipEntry e = src == null ? null : src.getEntry(n + ".class");
        if (e != null) {
            try (InputStream in = src.getInputStream(e)) {
                cn = new ClassNode();
                new ClassReader(in.readAllBytes()).accept(cn, ClassReader.SKIP_DEBUG);
            } catch (IOException x) {
                throw new java.io.UncheckedIOException(x);
            }
        }
        if (cn != null) {
            goalTwins(cn);
            paperBodyTwins(n, cn);
        }
        paperNodes.put(n, cn);
        return cn;
    }

    /** {@code @NmsPaperBody} 를 단 손 메서드마다 그 이름의 Paper 메서드 쌍둥이를 더한다(몸통은 표지가 가리키는 메서드의 것). 없는 이름을 가리키면 던진다. */
    private void paperBodyTwins(String n, ClassNode paperClass) {
        byte[] b = out.get(n);
        if (b == null || g.shells.contains(n)) return;
        ClassNode hand = new ClassNode();
        new ClassReader(b).accept(hand, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        for (MethodNode h : hand.methods) {
            if (h.invisibleAnnotations == null) continue;
            for (var a : h.invisibleAnnotations) {
                if (!a.desc.equals(PAPER_BODY)) continue;
                String name = (String) a.values.get(1);
                if ((h.access & Opcodes.ACC_PRIVATE) == 0) throw new IllegalStateException("@NmsPaperBody method must be private: " + n + "#" + h.name);
                MethodNode from = null;
                for (MethodNode p : paperClass.methods) if (p.name.equals(name) && p.desc.equals(h.desc) && p.instructions.size() > 0) from = p;
                if (from == null) throw new IllegalStateException("@NmsPaperBody names no Paper method with a body: " + n + "#" + name + h.desc);
                if (((h.access ^ from.access) & Opcodes.ACC_STATIC) != 0) throw new IllegalStateException("@NmsPaperBody method must be static exactly when Paper's is: " + n + "#" + h.name);
                MethodNode twin = new MethodNode(Opcodes.ASM9, h.access, h.name, h.desc, h.signature, null);
                from.accept(twin);
                twin.visibleAnnotations = twin.invisibleAnnotations = null;
                paperClass.methods.add(twin);
            }
        }
    }

    /**
     * 플러그인이 만들어 패킷 생성자에만 넘기는 점수판 값 클래스(점수판 라이브러리가 상속한다). 서버는 그 객체를 갖지 않고, 패킷 생성자가
     * 바닐라처럼 가상 메서드로 읽으므로 재정의가 그대로 통한다.
     */
    private static final Set<String> PACKET_VALUES =
            Set.of("net/minecraft/world/scores/Objective", "net/minecraft/world/scores/Score", "net/minecraft/world/scores/PlayerTeam");

    /** {@code Goal} 의 하위 클래스인가(껍데기 전용 클래스 포함, {@code Goal}·{@code WrappedGoal} 자신은 뺀다). */
    private boolean ownGoal(String n) {
        if (n.equals(OwnGoals.WRAPPED) || n.equals(OwnGoals.ROOT)) return false;
        for (String s = n; s != null; ) {
            if (s.equals(OwnGoals.ROOT)) return true;
            Model m = model(s);
            if (m == null || m.library) return false;
            s = m.superName;
        }
        return false;
    }

    /** 손 생성자가 서버 목표를 만드는 목표 클래스 owner 의 생성자 desc 인가(그 쌍둥이가 Paper 몸통을 갖는다). */
    private boolean hasGoalTwin(String owner, String desc) {
        if (!menus.isGoal(owner) || OwnGoals.isTwin(desc)) return false;
        return goalCtors.computeIfAbsent(owner, this::declared).contains("<init>" + OwnGoals.twin(desc));
    }

    private final Map<String, Set<String>> goalCtors = new HashMap<>();

    /** 지금 결과 바이트가 선언한 메서드(이름+서술자). 계획 앞 단계에서 쓰므로 {@link #model} 을 부르지 않는다(모델은 채움이 다 붙은 뒤에 읽어 굳힌다). */
    private Set<String> declared(String n) {
        byte[] b = out.get(n);
        if (b == null) return Set.of();
        ClassNode cn = new ClassNode();
        new ClassReader(b).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        Set<String> have = new HashSet<>();
        for (MethodNode m : cn.methods) have.add(m.name + m.desc);
        return have;
    }

    /** 몹 목표(2026-12-22, OwnGoals): 상위 생성자 부름을 쌍둥이로 돌리고, 이 클래스의 손 생성자마다 Paper 몸통의 쌍둥이를 더한다. */
    private void goalTwins(ClassNode cn) {
        if (cn.superName == null || !cn.superName.startsWith("net/minecraft/")) return;
        List<MethodNode> twins = new ArrayList<>();
        for (MethodNode mn : cn.methods) {
            if (!mn.name.equals("<init>") || mn.instructions.size() == 0) continue;
            OwnGoals.toTwins(mn, this::hasGoalTwin);
            if (hasGoalTwin(cn.name, mn.desc)) twins.add(OwnGoals.twinOf(mn));
        }
        cn.methods.addAll(twins);
    }

    /** 보고용: 같은 이름의 바닐라 몸통(서명표 해시)이 없으므로 Paper 만의 클래스 이름 공간(org/bukkit·io/papermc 참조)을 쓰는지로만 가른다. */
    private static boolean sameAsVanilla(Key k, MethodNode mn) {
        for (AbstractInsnNode in : mn.instructions) {
            String o = switch (in) {
                case MethodInsnNode mi -> mi.owner;
                case FieldInsnNode fi -> fi.owner;
                case TypeInsnNode ti -> ti.desc;
                default -> null;
            };
            if (o != null && (o.startsWith("org/bukkit/") || o.startsWith("io/papermc/") || o.startsWith("com/destroystokyo/"))) return false;
        }
        return true;
    }

    // ───────────────────────── 쓰기 ─────────────────────────

    // ───────────────────────── nest(같은 바깥 클래스의 private 접근) ─────────────────────────

    /** 쓴 nest: 바깥(host) 이름. 쓰기 전에 host 에 NestMembers, 구성원에 NestHost 를 Paper 와 같게 붙인다. */
    private final Set<String> usedNests = new java.util.TreeSet<>();

    /**
     * Paper 에서 같은 nest(바깥 클래스와 그 안쪽 클래스들)이면 복사 몸통의 private 접근을 허용한다(쓰기 때 nest 속성을 붙인다). 손 shim 과 합쳐진 클래스는
     * javac 가 붙인 속성을 남기고 빠진 구성원만 더한다 — 손 쪽이 Paper 와 다른 바깥을 적었으면 허용하지 않는다.
     */
    private boolean sameNest(String a, String b) {
        String ha = nestHost(a), hb = nestHost(b);
        if (ha == null || !ha.equals(hb)) return false;
        usedNests.add(ha);
        return true;
    }

    private String nestHost(String n) {
        ClassNode cn = paperNode(n);
        if (cn == null) return null;
        String h = cn.nestHostClass == null ? n : cn.nestHostClass;
        if (n.equals(h)) return nestable(h, h) ? h : null;
        ClassNode hn = paperNode(h);
        if (hn == null || hn.nestMembers == null || !hn.nestMembers.contains(n)) return null;
        if (!joined(n, h) && !(nestable(n, h) && nestable(h, h))) return null;
        return h;
    }

    /** javac 가 이미 같은 nest 로 묶어 둔 손 클래스인가(더 쓸 것이 없으니 전체 껍데기에 없어도 된다). */
    private boolean joined(String n, String h) {
        ClassNode member = nestHead(n), host = nestHead(h);
        return member != null && host != null && h.equals(member.nestHostClass) && host.nestMembers != null && host.nestMembers.contains(n);
    }

    /** 전체 껍데기에 쓰는 클래스이고, 이미 가진 nest 속성이 있으면 바깥 h 와 맞는가. */
    private boolean nestable(String n, String h) {
        if (!out.containsKey(n) || !g.shells.contains(n) && !g.existing.has(n)) return false;
        ClassNode cn = nestHead(n);
        return n.equals(h) ? cn.nestHostClass == null : (cn.nestHostClass == null || cn.nestHostClass.equals(h)) && (cn.nestMembers == null || cn.nestMembers.isEmpty());
    }

    private ClassNode nestHead(String n) {
        byte[] b = out.containsKey(n) ? out.get(n) : g.existing.has(n) ? g.existing.bytesOf(n) : null;
        if (b == null) return null;
        ClassNode cn = new ClassNode();
        new ClassReader(b).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return cn;
    }

    private void writeNests() {
        for (String h : usedNests) {
            if (!out.containsKey(h)) continue;   // javac 가 묶어 둔 그대로
            List<String> had = nestHead(h).nestMembers == null ? List.of() : nestHead(h).nestMembers;
            List<String> members = new ArrayList<>();
            for (String m : paperNode(h).nestMembers == null ? List.<String>of() : paperNode(h).nestMembers) if (!had.contains(m) && nestable(m, h)) members.add(m);
            if (!members.isEmpty()) nestAttr(h, null, members);
            for (String m : members) if (nestHead(m).nestHostClass == null) nestAttr(m, h, List.of());
        }
    }

    private void nestAttr(String n, String host, List<String> members) {
        ClassReader cr = new ClassReader(out.get(n));
        ClassWriter cw = new ClassWriter(cr, 0);
        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                super.visit(version, access, name, signature, superName, interfaces);
                if (host != null) super.visitNestHost(host);
            }

            @Override
            public void visitEnd() {
                for (String m : members) super.visitNestMember(m);
                super.visitEnd();
            }
        }, 0);
        out.put(n, cw.toByteArray());
    }

    int copiedBridges;

    /** Paper 클래스 n 의 다리 메서드(합성 인스턴스 메서드, 인자 싣기·형 맞추기·부르기·돌려주기뿐) 가운데 같은 클래스의 옮긴 메서드 하나만 부르는 것. */
    private List<MethodNode> bridgesTo(String n, Set<String> targets) {
        List<MethodNode> out = new ArrayList<>();
        ClassNode pc = paperNode(n);
        if (pc == null) return out;
        for (MethodNode m : pc.methods) {
            // Paper 의 Mojang 이름 jar 는 다리 표시(ACC_BRIDGE)를 잃고 합성(ACC_SYNTHETIC)만 남는다 — 몸통 꼴로 다리를 알아본다
            if ((m.access & (Opcodes.ACC_BRIDGE | Opcodes.ACC_SYNTHETIC)) == 0 || (m.access & Opcodes.ACC_STATIC) != 0 || m.name.startsWith("<")) continue;
            MethodInsnNode call = null;
            int calls = 0;
            for (AbstractInsnNode in : m.instructions) {
                if (in instanceof MethodInsnNode mi) {
                    calls++;
                    call = mi;
                } else if (in.getOpcode() >= 0 && !(in instanceof VarInsnNode) && !(in instanceof TypeInsnNode && in.getOpcode() == Opcodes.CHECKCAST)
                        && !(in.getOpcode() >= Opcodes.IRETURN && in.getOpcode() <= Opcodes.RETURN)) {
                    calls = -1;   // 다리 꼴(인자 싣기·형 맞추기·부르기·돌려주기)이 아니다
                    break;
                }
            }
            if (calls == 1 && call.owner.equals(n) && targets.contains(call.name + call.desc)) out.add(m);
        }
        return out;
    }

    /** 다리 b({@link #bridgesTo})가 부르는 메서드(이름+서술자). */
    private static String bridgeTarget(MethodNode b) {
        for (AbstractInsnNode in : b.instructions) if (in instanceof MethodInsnNode mi) return mi.name + mi.desc;
        throw new IllegalStateException("not a bridge: " + b.name + b.desc);
    }

    /** n 이 key 를 던지는 껍데기로만 가졌나. */
    private boolean shellOnly(String n, String key) {
        Model m = model(n);
        return m != null && m.shellMethods.contains(key);
    }

    /** n 의 상위 클래스 가운데 key 를 껍데기 아닌 몸통으로 선언한 것이 있나. */
    private boolean liveInSupers(String n, String key) {
        Model m = model(n);
        for (String s = m == null ? null : m.superName; s != null; s = m.superName) {
            m = model(s);
            if (m == null) return false;
            Integer acc = m.methods.get(key);
            if (acc != null && (acc & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0) {
                return (acc & Opcodes.ACC_ABSTRACT) == 0 && (!m.shellMethods.contains(key) || copied.getOrDefault(s, List.of()).stream().anyMatch(k -> (k.name() + k.desc()).equals(key)));
            }
        }
        return false;
    }

    /**
     * 합치기가 낸 좁힘 다리(ShellMerge, 예: CraftCreeper.getHandle()Creeper)의 서술자. 상위의 넓은 메서드를 가상 호출로 부르므로, 그 넓은 서술자의 다리를 여기서
     * 또 옮기면 둘이 서로를 끝없이 부른다. 필요한 넓힘 다리는 합치기가 이미 냈다.
     */
    private static Set<String> narrowingBridges(ClassReader cr) {
        Set<String> out = new HashSet<>();
        cr.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String d, boolean visible) {
                        if (d.equals(ShellMerge.CRAFT_BRIDGE)) out.add(name + desc);
                        return null;
                    }
                };
            }
        }, ClassReader.SKIP_CODE);
        return out;
    }

    private void rewrite() {
        writeNests();
        for (var e : copied.entrySet()) {
            String n = e.getKey();
            Map<String, Key> want = new HashMap<>();
            List<Key> lambdas = new ArrayList<>();
            List<Key> sl = new ArrayList<>();
            List<Key> ec = new ArrayList<>();
            Set<String> assigned = new HashSet<>();
            for (Key k : e.getValue()) {
                if (isLambda(k)) lambdas.add(k);
                else if (isEnumConst(k)) ec.add(k);
                else if (isSlice(k)) {
                    sl.add(k);
                    assigned.addAll(sliceFields.get(k));
                } else want.put(k.name() + k.desc(), k);
            }
            sl.sort(java.util.Comparator.comparingInt(k -> Integer.parseInt(k.desc().substring(1))));
            int sliceMax = sl.isEmpty() && ec.isEmpty() ? 0 : Math.max(2, clinitStack.getOrDefault(n, 0) + 1);
            boolean clinitEdit = !sl.isEmpty() || !ec.isEmpty();
            boolean[] hadClinit = {false};
            Set<String> present = new HashSet<>();
            boolean inheritable = PACKET_VALUES.contains(n) || ownGoal(n) && e.getValue().stream().anyMatch(k -> k.name().equals("<init>"));
            if (out.get(n) == null) continue;   // 손으로 쓴 클래스(복사 범위에는 들지만 껍데기가 없다)
            ClassReader cr = new ClassReader(out.get(n));
            Set<String> narrowed = narrowingBridges(cr);
            ClassWriter cw = new ClassWriter(cr, 0);
            cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    super.visit(version, access, name, signature, superName, interfaces);
                    // 몹 목표(2026-12-22): Paper 생성자 몸통이 살아 있으면 플러그인이 상속할 수 있다(없는 생성자는 연결기가 그 생성자만 덫으로). 점수판 값(2026-12-27)
                    if (inheritable) super.visitAnnotation("L" + ShimGenerator.INHERITABLE.replace('.', '/') + ";", false).visitEnd();
                }

                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    FieldVisitor fv = super.visitField(access, name, descriptor, signature, value);
                    if (!assigned.contains(name + ":" + descriptor)) return fv;
                    return new FieldVisitor(Opcodes.ASM9, fv) {
                        @Override
                        public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                            return desc.equals(FullShells.SHELL_MEMBER) ? null : super.visitAnnotation(desc, visible);   // 이제 값이 있다
                        }
                    };
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    present.add(name + descriptor);
                    if (clinitEdit && name.equals("<clinit>") && descriptor.equals("()V")) {
                        hadClinit[0] = true;
                        MethodVisitor target = cv.visitMethod(access, name, descriptor, signature, exceptions);
                        return new MethodNode(Opcodes.ASM9, access, name, descriptor, signature, exceptions) {
                            @Override
                            public void visitEnd() {
                                for (Key k : ec) enumConstCode(n, k, this);
                                if (!sl.isEmpty()) for (AbstractInsnNode in : instructions.toArray()) if (in.getOpcode() == Opcodes.RETURN) instructions.insertBefore(in, sliceCode(n, sl, tryCatchBlocks));
                                maxStack = Math.max(maxStack, sliceMax);
                                accept(target);
                            }
                        };
                    }
                    Key k = want.get(name + descriptor);
                    if (k == null) return super.visitMethod(access, name, descriptor, signature, exceptions);
                    MethodVisitor mv = cv.visitMethod(access, name, descriptor, signature, exceptions);
                    MethodInsnNode cut = alwaysThrowCut(k);
                    if (cut != null) emitCut(mv, n, paperMethod(k), deps.get(k).acc, cut);
                    else if (deps.get(k).viewGuard) emitGuarded(mv, n, paperMethod(k), deps.get(k).acc);
                    else emit(mv, n, paperMethod(k), deps.get(k).acc);
                    return null;   // 던지는 몸통·@NmsShellMember 는 버린다
                }

                @Override
                public void visitEnd() {
                    // javac 의 형 지움 다리(예: CacheLoader.load(Object) → load(Key)): 껍데기에는 없으니, 다리가 부르는 메서드가 이 클래스에 있으면(옮긴 몸통이든
                    // 던지는 껍데기든) 다리도 옮긴다 — 없으면 상위 형(Guava·JDK·DFU)으로 부르는 곳이 껍데기 오류 대신 AbstractMethodError
                    Set<String> targets = new HashSet<>(present);
                    targets.addAll(want.keySet());
                    targets.removeAll(narrowed);
                    for (MethodNode b : bridgesTo(n, targets)) {
                        // 부르는 메서드가 던지는 껍데기인데 상위에 살아 있는 몸통이 있으면 옮기지 않는다 — 다리가 상위의 산 메서드를 가려 던지게 된다
                        // (CraftInventoryCrafting.getItem: 상위 CraftInventory 의 것이 돌아야 한다)
                        if (want.get(bridgeTarget(b)) == null && shellOnly(n, bridgeTarget(b)) && liveInSupers(n, b.name + b.desc)) continue;
                        if (!present.add(b.name + b.desc)) continue;
                        b.accept(cv);
                        copiedBridges++;
                    }
                    for (Key l : lambdas) {
                        MethodNode mn = paperMethod(l);
                        MethodVisitor mv = cv.visitMethod(mn.access, rename(l.name()), mn.desc, mn.signature, null);
                        emit(mv, n, mn, deps.get(l).acc);
                    }
                    if (!ec.isEmpty()) {
                        // 상수 비상용 생성자: Enum(이름, 서수)만 — 필드는 빈 채(옮기기 전 생성 생성자와 같은 몸통)
                        MethodVisitor mv = cv.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, "<init>", ENUM_FALLBACK_CTOR, null, null);
                        mv.visitCode();
                        mv.visitVarInsn(Opcodes.ALOAD, 0);
                        mv.visitVarInsn(Opcodes.ALOAD, 1);
                        mv.visitVarInsn(Opcodes.ILOAD, 2);
                        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Enum", "<init>", "(Ljava/lang/String;I)V", false);
                        mv.visitInsn(Opcodes.RETURN);
                        mv.visitMaxs(3, 4);
                        mv.visitEnd();
                    }
                    if (!sl.isEmpty() && !hadClinit[0]) {
                        MethodVisitor mv = cv.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
                        mv.visitCode();
                        List<TryCatchBlockNode> h = new ArrayList<>();
                        InsnList code = sliceCode(n, sl, h);
                        for (TryCatchBlockNode tc : h) tc.accept(mv);
                        code.accept(mv);
                        mv.visitInsn(Opcodes.RETURN);
                        mv.visitMaxs(sliceMax, 0);
                        mv.visitEnd();
                    }
                    super.visitEnd();
                }
            }, clinitEdit ? ClassReader.EXPAND_FRAMES : 0);
            out.put(n, cw.toByteArray());
            int[] st = g.classStats.get(n);
            Set<String> twins = model(n).paperBodies;
            int roots = want.size() + assigned.size() - (int) want.keySet().stream().filter(twins::contains).count();
            if (st != null) {
                st[0] -= roots;
                st[1] += roots;
            }
            if (g.shells.contains(n)) {
                g.shellMembers -= roots;
                g.liveMembers += roots;
            }
        }
    }

    /** 껍데기 jar 안 목록(이름 들어감 — 빌드 결과에만): 옮긴 뿌리 메서드 "클래스#이름서술자". 대조 시험(FillParityTest)이 읽는다. */
    static final String INDEX = "META-INF/furnace/full-shells/body-copies.txt";

    String index() {
        StringBuilder sb = new StringBuilder();
        for (var e : copied.entrySet()) {
            for (Key k : e.getValue()) {
                if (isEnumConst(k)) continue;   // 상수는 전에도 값이 있었다(생성자가 목록에 오른다)
                if (isSlice(k)) for (String f : sliceFields.get(k)) sb.append(k.owner()).append('.').append(f).append('\n');
                else if (!isLambda(k)) sb.append(k.id()).append('\n');
            }
        }
        return sb.toString();
    }

    static String rename(String lambda) { return COPY_LAMBDA_PREFIX + lambda.substring(LAMBDA_PREFIX.length()); }

    /** 정적 초기화 조각들을 Paper 순서대로 이은 코드(각 조각 끝의 return 은 뺀다, 람다 이름 바꿈). */
    // 조각마다 try { 조각 } catch (Throwable t) { NmsShell.staticValueFailed(자기 클래스, t); } — 한 조각이 던져도 클래스 초기화는 이어진다
    // (필드는 옮기기 전처럼 빈 채). 프레임은 펼친 꼴(F_NEW, 지역 변수 없음): 클래스를 EXPAND_FRAMES 로 읽어 다시 쓴다.
    private InsnList sliceCode(String owner, List<Key> sl, List<TryCatchBlockNode> handlers) {
        MethodNode tmp = new MethodNode(Opcodes.ASM9, Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        MethodVisitor r = renamer(owner, tmp, Map.of());
        for (Key k : sl) {
            org.objectweb.asm.tree.LabelNode start = new org.objectweb.asm.tree.LabelNode(), end = new org.objectweb.asm.tree.LabelNode(),
                    handler = new org.objectweb.asm.tree.LabelNode(), next = new org.objectweb.asm.tree.LabelNode();
            tmp.instructions.add(start);
            for (AbstractInsnNode in : slices.get(k).instructions) {
                if (in.getOpcode() == Opcodes.RETURN) continue;
                if (in instanceof MethodInsnNode mi && isLogUtils(mi.owner, mi.name, mi.desc)) {
                    // LogUtils.getLogger() = LoggerFactory.getLogger(부른 클래스) — 부른 클래스가 곧 자기 클래스다
                    tmp.visitLdcInsn(Type.getObjectType(owner));
                    tmp.visitMethodInsn(Opcodes.INVOKESTATIC, "org/slf4j/LoggerFactory", "getLogger", "(Ljava/lang/Class;)Lorg/slf4j/Logger;", false);
                    continue;
                }
                in.accept(r);
            }
            tmp.instructions.add(end);
            tmp.instructions.add(new JumpInsnNode(Opcodes.GOTO, next));
            tmp.instructions.add(handler);
            tmp.instructions.add(new FrameNode(Opcodes.F_NEW, 0, new Object[0], 1, new Object[] {"java/lang/Throwable"}));
            tmp.visitLdcInsn(Type.getObjectType(owner));
            tmp.visitInsn(Opcodes.SWAP);
            tmp.visitMethodInsn(Opcodes.INVOKESTATIC, "org/domi/furnace/compat/nms/NmsShell", "staticValueFailed", "(Ljava/lang/Class;Ljava/lang/Throwable;)V", false);
            tmp.instructions.add(next);
            tmp.instructions.add(new FrameNode(Opcodes.F_NEW, 0, new Object[0], 0, new Object[0]));
            handlers.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));
        }
        return tmp.instructions;
    }

    /**
     * 생성 <clinit> 의 상수 하나 만들기(new 자기(이름, 서수, 빈 인자…) → putstatic)를 Paper 조각으로 바꾼다:
     * try { Paper 조각 } catch (Throwable t) { NmsShell.staticValueFailed(자기 클래스, t); new 자기(이름, 서수, (ShimCtor) null) } — 인자 계산이나
     * Paper 생성자가 던져도 상수는 있다(필드만 빈 채). 비상용 생성자는 이름·서수만 넣는 private 합성 생성자({@link #ENUM_FALLBACK_CTOR}).
     */
    static final String ENUM_FALLBACK_CTOR = "(Ljava/lang/String;I" + SHIM_CTOR + ")V";

    private void enumConstCode(String n, Key k, MethodNode cl) {
        String field = sliceFields.get(k).get(0);
        String fname = field.substring(0, field.indexOf(':'));
        AbstractInsnNode put = null;
        for (AbstractInsnNode in : cl.instructions) if (fieldIs(in, Opcodes.PUTSTATIC, n, fname, "L" + n + ";")) { put = in; break; }
        if (put == null) throw new IllegalStateException("generated enum constant missing: " + n + "." + fname);
        AbstractInsnNode first = put;
        while (first != null && !(first instanceof TypeInsnNode t && t.getOpcode() == Opcodes.NEW && t.desc.equals(n))) first = first.getPrevious();
        if (first == null) throw new IllegalStateException("generated enum constant without new: " + n + "." + fname);
        AbstractInsnNode at = put.getNext();   // 원래 자리: 옮길 코드 바로 뒤 명령 앞
        List<AbstractInsnNode> orig = new ArrayList<>();
        for (AbstractInsnNode in = first; ; in = in.getNext()) {
            orig.add(in);
            if (in == put) break;
        }
        MethodNode tmp = new MethodNode(Opcodes.ASM9, Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        MethodVisitor r = renamer(n, tmp, Map.of());
        org.objectweb.asm.tree.LabelNode start = new org.objectweb.asm.tree.LabelNode(), end = new org.objectweb.asm.tree.LabelNode(),
                handler = new org.objectweb.asm.tree.LabelNode(), next = new org.objectweb.asm.tree.LabelNode();
        tmp.instructions.add(start);
        for (AbstractInsnNode in : slices.get(k).instructions) if (in.getOpcode() != Opcodes.RETURN) in.accept(r);
        tmp.instructions.add(end);
        tmp.instructions.add(new JumpInsnNode(Opcodes.GOTO, next));
        tmp.instructions.add(handler);
        tmp.instructions.add(new FrameNode(Opcodes.F_NEW, 0, new Object[0], 1, new Object[] {"java/lang/Throwable"}));
        tmp.visitLdcInsn(Type.getObjectType(n));
        tmp.visitInsn(Opcodes.SWAP);
        tmp.visitMethodInsn(Opcodes.INVOKESTATIC, "org/domi/furnace/compat/nms/NmsShell", "staticValueFailed", "(Ljava/lang/Class;Ljava/lang/Throwable;)V", false);
        for (AbstractInsnNode in : orig) cl.instructions.remove(in);
        tmp.visitTypeInsn(Opcodes.NEW, n);
        tmp.visitInsn(Opcodes.DUP);
        tmp.visitLdcInsn(fname);
        tmp.visitLdcInsn(Integer.parseInt(k.desc().substring(2)));
        tmp.visitInsn(Opcodes.ACONST_NULL);
        tmp.visitMethodInsn(Opcodes.INVOKESPECIAL, n, "<init>", ENUM_FALLBACK_CTOR, false);
        tmp.visitFieldInsn(Opcodes.PUTSTATIC, n, fname, "L" + n + ";");
        tmp.instructions.add(next);
        tmp.instructions.add(new FrameNode(Opcodes.F_NEW, 0, new Object[0], 0, new Object[0]));
        cl.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));
        if (at == null) cl.instructions.add(tmp.instructions);
        else cl.instructions.insertBefore(at, tmp.instructions);
    }

    /**
     * 늘 던지는 생성자(2026-12-20): 상위·this 생성자 부름 {@code cut} 까지만 옮기고 그 뒤를 "닿지 않음" 던지기로 바꾼다. 상위 생성자가 늘 던지므로 뒤는 Paper 에서도
     * 돌지 않는다 — 껍데기에 없는 필드·멤버(하위 아이템 필드 등)를 적은 꼬리가 검증·연결에 끼지 않게 잘라 낸다. javac 생성자의 상위 부름 앞에는 뒤로 가는 분기·예외
     * 구간이 없으므로 앞쪽 프레임은 그대로 맞다.
     */
    private static void emitCut(MethodVisitor mv, String owner, MethodNode mn, Map<String, String[]> acc, MethodInsnNode cut) {
        MethodNode head = new MethodNode(Opcodes.ASM9, mn.access, mn.name, mn.desc, mn.signature, null);
        int at = mn.instructions.indexOf(cut);
        for (int i = 0; i <= at; i++) mn.instructions.get(i).accept(head);
        MethodNode copy = new MethodNode(Opcodes.ASM9, mn.access, mn.name, mn.desc, mn.signature, null);
        head.accept(renamer(owner, copy, acc));
        mv.visitCode();
        copy.instructions.accept(mv);
        mv.visitTypeInsn(Opcodes.NEW, "java/lang/IllegalStateException");
        mv.visitInsn(Opcodes.DUP);
        mv.visitLdcInsn("unreachable: the super constructor always throws");
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V", false);
        mv.visitInsn(Opcodes.ATHROW);
        mv.visitMaxs(Math.max(mn.maxStack, 3), mn.maxLocals);
        mv.visitEnd();
    }

    /**
     * 어느 생성자도 쓰지 않고 Paper 몸통의 "비었으면 짜 넣기" 만 쓰는 인스턴스 필드(2026-12-23): 감싸개 객체(ShimCtor)도 Paper 객체의 처음 상태와 같아
     * 그 몸통을 그대로 돌릴 수 있다. 서버가 따로 바꾸는 상태는 여기 넣지 않는다.
     */
    private static final java.util.Set<String> LAZY_CACHES = java.util.Set.of(
            "net/minecraft/world/level/block/CarvedPumpkinBlock.snowGolemBase", "net/minecraft/world/level/block/CarvedPumpkinBlock.snowGolemFull",
            "net/minecraft/world/level/block/CarvedPumpkinBlock.ironGolemBase", "net/minecraft/world/level/block/CarvedPumpkinBlock.ironGolemFull");

    /**
     * 손 shim 의 늘 던지는 생성자: 새 블록·아이템 종류. Paper 도 서버가 뜬 뒤에는 얼린 레지스트리의 createIntrusiveHolder 에서 던지고, 손 생성자도 같은 호출 뒤
     * 늘 던진다(조각 Block.java·Item.java). 블록·아이템 객체는 서버 표가 ShimCtor 생성자로 만든다.
     */
    static final Set<String> ALWAYS_THROW_CTORS = Set.of(
            "net/minecraft/world/item/Item#<init>(Lnet/minecraft/world/item/Item$Properties;)V",
            "net/minecraft/world/level/block/Block#<init>(Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)V");

    private final Map<Key, Optional<MethodInsnNode>> cutMemo = new HashMap<>();

    /** 생성자 k 의 첫 this·상위 생성자 부름이 늘 던지는 생성자(바로 또는 같은 꼴의 사슬)면 그 부름 명령, 아니면 null. */
    MethodInsnNode alwaysThrowCut(Key k) {
        if (!k.name().equals("<init>") || ALWAYS_THROW_CTORS.contains(k.id()) || isSlice(k) || isCtorFill(k)) return null;
        Optional<MethodInsnNode> m = cutMemo.get(k);
        if (m != null) return m.orElse(null);
        cutMemo.put(k, Optional.empty());   // 사슬이 돌면 아님
        MethodInsnNode r = null;
        ClassNode cn = paperNode(k.owner());
        MethodNode mn = cn == null ? null : paperMethod(k);
        if (mn != null) {
            Set<String> made = new HashSet<>();
            for (AbstractInsnNode in : mn.instructions) {
                if (in instanceof TypeInsnNode ti && ti.getOpcode() == Opcodes.NEW) made.add(ti.desc);
                if (!(in instanceof MethodInsnNode mi) || mi.getOpcode() != Opcodes.INVOKESPECIAL || !mi.name.equals("<init>")) continue;
                if (made.contains(mi.owner) || !(mi.owner.equals(cn.superName) || mi.owner.equals(cn.name))) continue;
                Key t = new Key(mi.owner, "<init>", mi.desc);
                if (ALWAYS_THROW_CTORS.contains(t.id()) || alwaysThrowCut(t) != null) r = mi;
                break;
            }
        }
        cutMemo.put(k, Optional.ofNullable(r));
        return r;
    }

    /**
     * 플러그인이 쓸 때만 받는 라이브러리(ServerLibraries 의 Configurate)의 예외를 던지는 자리: 검증기가 "던질 수 있는 형인가"를 보려고 그 예외 클래스를 읽어,
     * 라이브러리가 없으면 그 메서드를 부르지 않아도 클래스 전체(예: WorldConfiguration$Entities$Spawning)가 NoClassDefFoundError 로 못 뜬다. 던지기 바로 앞에서
     * Throwable 로 맞추면 읽지 않는다(던지는 객체는 같다).
     */
    private static void widenLibraryThrows(MethodNode copy) {
        boolean lib = false;
        for (AbstractInsnNode in : copy.instructions) lib |= in instanceof TypeInsnNode t && t.getOpcode() == Opcodes.NEW && t.desc.startsWith("org/spongepowered/configurate/");
        if (!lib) return;
        for (AbstractInsnNode in : copy.instructions.toArray()) {
            if (in.getOpcode() == Opcodes.ATHROW) copy.instructions.insertBefore(in, new TypeInsnNode(Opcodes.CHECKCAST, "java/lang/Throwable"));
        }
    }

    /** Paper 몸통을 그대로(프레임 포함, 디버그 정보 없이) 쓴다. 같은 클래스의 합성 람다 이름만 바꾼다. */
    private static void emit(MethodVisitor mv, String owner, MethodNode mn, Map<String, String[]> acc) {
        MethodNode copy = new MethodNode(Opcodes.ASM9, mn.access, mn.name, mn.desc, mn.signature, null);
        mn.accept(renamer(owner, copy, acc));
        widenLibraryThrows(copy);
        mv.visitCode();
        copy.instructions.accept(mv);
        for (TryCatchBlockNode tc : copy.tryCatchBlocks) tc.accept(mv);
        mv.visitMaxs(copy.maxStack, copy.maxLocals);
        mv.visitEnd();
    }

    /**
     * 플러그인이 만든 바닐라 창의 필드를 쓰는 인스턴스 메서드(2026-12-21, ServerViewMenus): 맨 앞에 "서버 창 보기면 껍데기처럼 던지기"를 끼우고 Paper 몸통을 잇는다.
     * 끼운 곳의 프레임은 첫 프레임 앞이라 처음 지역 변수와 같다(F_SAME) — Paper 몸통의 첫 명령 자리에 이미 프레임이 있으면 그것이 같은 자리를 맡는다.
     */
    int viewGuards;

    private void emitGuarded(MethodVisitor mv, String owner, MethodNode mn, Map<String, String[]> acc) {
        MethodNode copy = new MethodNode(Opcodes.ASM9, mn.access, mn.name, mn.desc, mn.signature, null);
        mn.accept(renamer(owner, copy, acc));
        boolean frameAtStart = false;
        for (AbstractInsnNode in = copy.instructions.getFirst(); in != null; in = in.getNext()) {
            if (in instanceof FrameNode) { frameAtStart = true; break; }
            if (in.getOpcode() >= 0) break;
        }
        mv.visitCode();
        String up = menus.isGoal(owner) && (mn.name + mn.desc).equals(OwnGoals.CAN_USE) ? OwnGoals.VIEW_CAN_USE
                : menus.hasViewHook(owner, mn.name, mn.desc) ? ServerViewMenus.VIEW_HOOK
                : menus.handSuper(owner, mn.name + mn.desc) == null ? null : model(owner).superName;
        ServerViewMenus.guard(mv, owner, mn.name, mn.desc, !frameAtStart, up);
        copy.instructions.accept(mv);
        for (TryCatchBlockNode tc : copy.tryCatchBlocks) tc.accept(mv);
        mv.visitMaxs(Math.max(copy.maxStack, up == null ? 1 : ServerViewMenus.superCallStack(mn.desc)), copy.maxLocals);
        mv.visitEnd();
        viewGuards++;
    }

    private static MethodVisitor renamer(String owner, MethodVisitor copy, Map<String, String[]> viaAccessor) {
        return new MethodVisitor(Opcodes.ASM9, copy) {
            String chained;   // 필드 사슬: 손 메서드가 맡아 건너뛸 다음 부름

            @Override
            public void visitFieldInsn(int opcode, String o, String name, String descriptor) {
                if (isAssertSwitch(opcode, name)) {
                    super.visitInsn(Opcodes.ICONST_1);
                    return;
                }
                String[] acc = viaAccessor.get(o + "." + name + ":" + descriptor + "|" + opcode);
                if (acc != null && acc.length > 3 && "chain".equals(acc[2])) {
                    super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, o, acc[0], acc[1], false);   // 받는 객체 → 사슬 끝 값
                    chained = acc[3];
                } else if (acc != null && acc.length > 3 && "static".equals(acc[2])) {   // 리다이렉트 접근자(같은 스택 효과)
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, acc[3], acc[0], acc[1], false);
                    if (acc.length > 4) super.visitTypeInsn(Opcodes.CHECKCAST, acc[4]);
                } else if (acc != null) super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, o, acc[0], acc[1], false);   // 같은 스택 효과(받는 객체 → 값 / 받는 객체·값 → 없음)
                else super.visitFieldInsn(opcode, o, name, descriptor);
            }

            @Override
            public void visitMethodInsn(int opcode, String o, String name, String descriptor, boolean isInterface) {
                if (chained != null) {
                    if (!chained.equals(o + "." + name + descriptor)) throw new IllegalStateException("field chain broken: expected " + chained + ", got " + o + "." + name + descriptor);
                    chained = null;
                    return;
                }
                if (exitThrows(owner, o, name)) {
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, FullShells.SHELL_HELPER, "refuseExit", "(I)V", false);
                    return;
                }
                if (isClassLogger(o, name)) {   // 부른 클래스(=자기 클래스)의 짧은 이름으로 만든 기록기
                    super.visitLdcInsn(loggerName(owner));
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, "org/slf4j/LoggerFactory", "getLogger", "(Ljava/lang/String;)Lorg/slf4j/Logger;", false);
                    return;
                }
                super.visitMethodInsn(opcode, o, o.equals(owner) && name.startsWith(LAMBDA_PREFIX) ? rename(name) : name, descriptor, isInterface);
            }

            @Override
            public void visitInvokeDynamicInsn(String name, String descriptor, Handle bsm, Object... args) {
                Object[] a = args.clone();
                for (int i = 0; i < a.length; i++) {
                    if (a[i] instanceof Handle h && h.getOwner().equals(owner) && h.getName().startsWith(LAMBDA_PREFIX)) {
                        a[i] = new Handle(h.getTag(), h.getOwner(), rename(h.getName()), h.getDesc(), h.isInterface());
                    }
                }
                super.visitInvokeDynamicInsn(name, descriptor, bsm, a);
            }
        };
    }

    // ───────────────────────── 생성자 필드 채우기(CtorFills) ─────────────────────────

    static final String CTOR_FILL_PREFIX = "$furnace$ctorFill$";
    /** "클래스.이름:서술자" → 그 필드의 값 조각들(손 생성자 갈래마다 — 같은 조각을 여러 생성자가 함께 쓴다). */
    private final Map<String, List<Key>> ctorFill = new HashMap<>();
    private final Map<Key, String> ctorFillField = new HashMap<>();
    /** 값 조각 몸통(Paper 이름 — 분석·쓰기 때 다른 복사 몸통처럼 renamer 를 거친다). 잡는 곳은 쓸 때 붙인다. */
    private final Map<Key, MethodNode> ctorFillBodies = new HashMap<>();
    private final Map<String, List<FillPlan>> ctorFillPlans = new TreeMap<>();
    /** 채운 인스턴스 필드("소유\t이름\t서술자") — 껍데기 jar 의 인스턴스 필드 색인(NmsShellFields)에서 뺀다. */
    final Set<String> ctorFilledFields = new java.util.TreeSet<>();
    int ctorFillCandidates;
    final Map<String, Integer> ctorFillRejected = new TreeMap<>();
    final Map<Character, Integer> ctorFillModes = new TreeMap<>();
    private Map<String, List<String[]>> paperWrites;
    /** 필드마다 결과(보고 build/full-shells/body-copies-ctor-fills.tsv — 이름 들어감, 커밋 안 함). */
    private final Map<String, String> ctorFillLog = new TreeMap<>();

    /** 필드 하나의 계획: 손 생성자 서술자 → 값 조각, 조각 → 방식(A 같은 서술자·E 열거형 서수·C 클래스 상수). */
    private record FillPlan(org.objectweb.asm.tree.FieldNode field, Map<String, Key> byCtor, Map<Key, Character> mode) {}

    private boolean isCtorFill(Key k) { return ctorFillField.containsKey(k); }

    /** Paper jar 전체의 인스턴스 필드 쓰기(PUTFIELD·필드 쓰기 핸들): "이름:서술자" → {참조 소유, 쓰는 클래스, 쓰는 메서드 이름}. */
    private Map<String, List<String[]>> paperWrites() {
        if (paperWrites != null) return paperWrites;
        Map<String, List<String[]>> w = new HashMap<>();
        for (var en = paper.entries(); en.hasMoreElements(); ) {
            ZipEntry e = en.nextElement();
            if (!e.getName().endsWith(".class")) continue;
            byte[] b;
            try (InputStream in = paper.getInputStream(e)) {
                b = in.readAllBytes();
            } catch (IOException x) {
                throw new java.io.UncheckedIOException(x);
            }
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                String cls;

                @Override
                public void visit(int v, int a, String name, String sig, String sup, String[] itf) { cls = name; }

                @Override
                public MethodVisitor visitMethod(int a, String mname, String mdesc, String sig, String[] ex) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        void add(String o, String n, String d) { w.computeIfAbsent(n + ":" + d, x -> new ArrayList<>()).add(new String[] {o, cls, mname}); }

                        void handle(Object c) { if (c instanceof Handle h && h.getTag() == Opcodes.H_PUTFIELD) add(h.getOwner(), h.getName(), h.getDesc()); }

                        @Override
                        public void visitFieldInsn(int op, String o, String n, String d) { if (op == Opcodes.PUTFIELD) add(o, n, d); }

                        @Override
                        public void visitLdcInsn(Object c) { handle(c); }

                        @Override
                        public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... args) { for (Object x : args) handle(x); }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return paperWrites = w;
    }

    /** Paper 에서 이 필드(n 이나 그 하위를 통한 참조)를 쓰는 곳이 n 의 생성자뿐인가. */
    private boolean ctorOnly(String n, String name, String desc) {
        for (String[] w : paperWrites().getOrDefault(name + ":" + desc, List.of())) {
            if (!paperSubOrSelf(w[0], n)) continue;
            if (!w[1].equals(n) || !w[2].equals("<init>")) return false;
        }
        return true;
    }

    private boolean paperSubOrSelf(String c, String n) {
        Set<String> seen = new HashSet<>();
        for (String s = c; s != null && seen.add(s); ) {
            if (s.equals(n)) return true;
            var pc = g.paper.classes().get(s);
            s = pc == null ? null : pc.superName();
        }
        return false;
    }

    private void planCtorFills() {
        CtorFills.Immutability imm = new CtorFills.Immutability(this::paperNode);
        Set<String> names = new java.util.TreeSet<>(out.keySet());
        names.addAll(g.existing.dirClasses());
        for (String n : names) {
            if (!copyScope(n) || vanillaBodied(n)) continue;
            Model m = model(n);
            if (m == null || !m.hand || m.generated || m.initTrap || hierarchyDiffers(n)) continue;
            ClassNode pc = paperNode(n);
            if (pc == null || (pc.access & Opcodes.ACC_INTERFACE) != 0 || (m.access & Opcodes.ACC_INTERFACE) != 0) continue;
            byte[] b = out.containsKey(n) ? out.get(n) : g.existing.bytesOf(n);
            if (b == null) continue;
            ClassNode hc = new ClassNode();
            new ClassReader(b).accept(hc, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            List<MethodNode> hand = new ArrayList<>();
            for (MethodNode c : hc.methods) if (c.name.equals("<init>") && !m.shellMethods.contains(c.name + c.desc) && !CtorFills.delegates(n, c)) hand.add(c);
            if (hand.isEmpty()) continue;
            for (org.objectweb.asm.tree.FieldNode f : pc.fields) {
                if ((f.access & (Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC)) != 0) continue;
                if (resolveField(n, f.name, f.desc) != null) continue;   // 손 shim 이 이미 갖고 있다(또는 상위에서 찾아진다)
                ctorFillCandidates++;
                String why = planField(n, m, pc, hc, hand, f, imm);
                ctorFillLog.put(n + "." + f.name + ":" + f.desc, why == null ? "planned" : why);
                if (why != null) {
                    int c = why.indexOf(": ");
                    ctorFillRejected.merge(c < 0 ? why : why.substring(0, c), 1, Integer::sum);
                }
            }
        }
    }

    /** 필드 하나를 계획한다(되면 모델에 필드를, 후보에 값 조각을 넣고 null). 안 되면 이유. */
    private String planField(String n, Model m, ClassNode pc, ClassNode hc, List<MethodNode> hand, org.objectweb.asm.tree.FieldNode f, CtorFills.Immutability imm) {
        String key = f.name + ":" + f.desc;
        if (mirrors.contains(n + "." + key)) return "field redirect mirror";
        for (String c : m.fieldChains.keySet()) if (c.startsWith(key + "|")) return "served by a hand field chain";
        if (!ctorOnly(n, f.name, f.desc)) return "written outside its constructors";
        String w = imm.why(f.desc, f.signature);
        if (w != null) return "value type not proven immutable: " + w;
        String[] acc = findAccessor(n, f.name, f.desc, true);
        if (acc != null && liveInShim(acc[3], acc[0] + acc[1])) return "reads already go through a live hand accessor";
        for (MethodNode h : hand) {
            String why = handCtorReady(n, h);
            if (why != null) return why;
        }
        Map<String, CtorFills.Slice> slices = new HashMap<>();
        Map<String, String> sliceWhy = new HashMap<>();
        for (MethodNode pcn : pc.methods) {
            if (!pcn.name.equals("<init>")) continue;
            if (CtorFills.delegates(n, pcn)) {
                // this(…) 뒤에 다시 넣으면(예: 기본값을 넣는 생성자로 넘긴 뒤 인자로 덮어씀) 넘겨받은 생성자의 조각만으로는 값이 다르다
                if (CtorFills.writes(pcn, n, f.name, f.desc)) return "a delegating Paper constructor writes the field again";
                continue;
            }
            CtorFills.Slice[] s = new CtorFills.Slice[1];
            String why = CtorFills.slice(n, pcn, f.name, f.desc, s);
            if (why == null) slices.put(pcn.desc, s[0]);
            else sliceWhy.put(pcn.desc, why);
        }
        Type ft = Type.getType(f.desc);
        Map<String, Key> byCtor = new HashMap<>();
        Map<Key, Character> mode = new HashMap<>();
        Map<Key, MethodNode> bodies = new HashMap<>();
        if ((pc.access & Opcodes.ACC_ENUM) != 0 && (hc.access & Opcodes.ACC_ENUM) != 0) {
            List<CtorFills.EnumConst> consts = CtorFills.enumConsts(pc, this::paperNode);
            if (consts == null || consts.isEmpty()) return "Paper enum constants are not built by plain constructor calls";
            if (!CtorFills.enumOrder(hc).equals(consts.stream().map(CtorFills.EnumConst::name).toList())) return "hand enum constants differ from Paper";
            for (CtorFills.EnumConst c : consts) {
                if (!slices.containsKey(c.ctorDesc())) return "enum constructor slice: " + sliceWhy.getOrDefault(c.ctorDesc(), "delegating constructor");
            }
            Key k = new Key(n, CTOR_FILL_PREFIX + f.name, "(L" + n + ";I)" + f.desc);
            for (MethodNode h : hand) {
                if (!h.desc.startsWith("(Ljava/lang/String;I")) return "hand enum constructor without name and ordinal";
                byCtor.put(h.desc, k);
            }
            bodies.put(k, enumHelper(n, k, consts, slices, ft));
            mode.put(k, 'E');
        } else {
            CtorFills.Slice constant = null;   // C: 모든 Paper 생성자가 같은 상수 조각으로 넣는다
            if (!slices.isEmpty() && sliceWhy.isEmpty()) {
                CtorFills.Slice first = slices.values().iterator().next();
                boolean ok = CtorFills.constant(first);
                for (CtorFills.Slice s : slices.values()) ok &= CtorFills.sameCode(first, s);
                if (ok) constant = first;
            }
            int i = 0;
            for (MethodNode h : hand) {
                CtorFills.Slice s = slices.get(h.desc);
                Key k;
                if (s != null) {
                    String d = handDelegationDiffers(n, hc, pc);
                    if (d != null) return d;
                    k = new Key(n, CTOR_FILL_PREFIX + f.name + "$" + i++, "(L" + n + ";" + h.desc.substring(1, h.desc.indexOf(')')) + ")" + f.desc);
                    bodies.put(k, helper(k, s, ft));
                    mode.put(k, 'A');
                } else if (constant != null) {
                    k = new Key(n, CTOR_FILL_PREFIX + f.name + "$c", "(L" + n + ";)" + f.desc);
                    bodies.putIfAbsent(k, helper(k, constant, ft));
                    mode.put(k, 'C');
                } else {
                    return "hand constructor arguments: " + sliceWhy.getOrDefault(h.desc, "no Paper constructor with the same arguments and no class-constant value");
                }
                byCtor.put(h.desc, k);
            }
        }
        for (Key k : bodies.keySet()) if (m.methods.containsKey(k.name() + k.desc())) return "helper name taken";
        ctorFill.put(n + "." + key, List.copyOf(bodies.keySet()));
        for (Key k : bodies.keySet()) {
            ctorFillField.put(k, n + "." + key);
            alive.add(k);
        }
        ctorFillBodies.putAll(bodies);
        m.fields.put(key, f.access);
        ctorFillPlans.computeIfAbsent(n, x -> new ArrayList<>()).add(new FillPlan(f, byCtor, mode));
        return null;
    }

    /**
     * A 의 전제: 손 shim 의 this(…) 생성자 가운데 Paper 에도 같은 서술자가 있는 것은 Paper 와 같은 생성자로 같은 인자 코드를 넘긴다 —
     * 그래야 그 생성자로 만든 손 객체의 인자(그래서 필드 값)가 Paper 객체와 같다. 다르면 이유.
     */
    private static String handDelegationDiffers(String n, ClassNode hc, ClassNode pc) {
        for (MethodNode h : hc.methods) {
            if (!h.name.equals("<init>") || !CtorFills.delegates(n, h)) continue;
            MethodNode p = null;
            for (MethodNode x : pc.methods) if (x.name.equals("<init>") && x.desc.equals(h.desc)) p = x;
            if (p == null) continue;   // 손만의 생성자 — 견줄 Paper 객체가 없다
            if (!CtorFills.delegates(n, p) || !CtorFills.sameUntilInit(h, p)) return "a hand this(...) constructor passes other arguments than Paper";
        }
        return null;
    }

    /** 손 생성자에 넣을 자리: 상위 생성자 호출이 문장이고(뒤 스택이 빔) 그 앞에서 인자 칸을 바꾸지 않는다. */
    private static String handCtorReady(String n, MethodNode h) {
        MethodInsnNode sup = CtorFills.initCall(h);
        if (sup == null) return "hand constructor without a super constructor call";
        if (CtorFills.storesParams(h, null, sup)) return "hand constructor changes an argument before super(...)";
        Frame<BasicValue>[] fr;
        try {
            fr = new Analyzer<>(new BasicInterpreter()).analyze(n, h);
        } catch (AnalyzerException e) {
            return "hand constructor does not analyse";
        }
        AbstractInsnNode next = sup.getNext();
        while (next != null && next.getOpcode() < 0) next = next.getNext();
        Frame<BasicValue> after = next == null ? null : fr[h.instructions.indexOf(next)];
        if (after == null || after.getStackSize() != 0) return "hand super constructor call is not a statement";
        return null;
    }

    /** A·C 값 조각: static 필드형 이름(자기, Paper 생성자 인자…) { Paper 조각; return 값; } — 인자 칸이 Paper 생성자와 같다(0 = 자기). */
    private static MethodNode helper(Key k, CtorFills.Slice s, Type ft) {
        MethodNode mn = new MethodNode(Opcodes.ASM9, Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, k.name(), k.desc(), null, null);
        for (AbstractInsnNode in : s.code()) mn.instructions.add(in.clone(Map.of()));
        mn.instructions.add(new InsnNode(ft.getOpcode(Opcodes.IRETURN)));
        return mn;
    }

    /**
     * E 값 조각: static 필드형 이름(자기, 서수) { switch(서수) { case i: Paper 정적 초기화가 상수 i 에 넘긴 인자를 Paper 생성자 칸에 넣고 그 생성자 조각; return 값; } }.
     * 손 열거형 상수가 Paper 와 이름·순서가 같아 서수 i 의 상수 = Paper 의 상수 i.
     */
    private static MethodNode enumHelper(String n, Key k, List<CtorFills.EnumConst> consts, Map<String, CtorFills.Slice> slices, Type ft) {
        MethodNode mn = new MethodNode(Opcodes.ASM9, Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, k.name(), k.desc(), null, null);
        org.objectweb.asm.tree.LabelNode dflt = new org.objectweb.asm.tree.LabelNode();
        org.objectweb.asm.tree.LabelNode[] cases = new org.objectweb.asm.tree.LabelNode[consts.size()];
        for (int i = 0; i < cases.length; i++) cases[i] = new org.objectweb.asm.tree.LabelNode();
        Object[] locals = {n, Opcodes.INTEGER};
        mn.instructions.add(new VarInsnNode(Opcodes.ILOAD, 1));
        mn.instructions.add(new TableSwitchInsnNode(0, cases.length - 1, dflt, cases));
        for (int i = 0; i < cases.length; i++) {
            CtorFills.EnumConst c = consts.get(i);
            mn.instructions.add(cases[i]);
            mn.instructions.add(new FrameNode(Opcodes.F_NEW, 2, locals, 0, new Object[0]));
            for (AbstractInsnNode in : c.args()) if (in.getOpcode() >= 0) mn.instructions.add(in.clone(Map.of()));
            Type[] pt = Type.getArgumentTypes(c.ctorDesc());
            int[] slot = new int[pt.length];
            for (int j = 0, sl = 1; j < pt.length; sl += pt[j].getSize(), j++) slot[j] = sl;
            for (int j = pt.length - 1; j >= 0; j--) mn.instructions.add(new VarInsnNode(pt[j].getOpcode(Opcodes.ISTORE), slot[j]));
            for (AbstractInsnNode in : slices.get(c.ctorDesc()).code()) mn.instructions.add(in.clone(Map.of()));
            mn.instructions.add(new InsnNode(ft.getOpcode(Opcodes.IRETURN)));
        }
        mn.instructions.add(dflt);
        mn.instructions.add(new FrameNode(Opcodes.F_NEW, 2, locals, 0, new Object[0]));
        pushDefault(mn, ft);
        mn.instructions.add(new InsnNode(ft.getOpcode(Opcodes.IRETURN)));
        return mn;
    }

    private static void pushDefault(MethodNode mn, Type t) {
        mn.instructions.add(new InsnNode(switch (t.getSort()) {
            case Type.LONG -> Opcodes.LCONST_0;
            case Type.FLOAT -> Opcodes.FCONST_0;
            case Type.DOUBLE -> Opcodes.DCONST_0;
            case Type.OBJECT, Type.ARRAY -> Opcodes.ACONST_NULL;
            default -> Opcodes.ICONST_0;
        }));
    }

    /** 쓸 몸통: 값 조각 전체를 try 로 감싸 던지면 NmsShell.ctorValueFailed 후 기본값(손 객체 만들기는 이어진다 — 필드만 빈 채). */
    private static MethodNode withHandler(String n, MethodNode body, Type ft) {
        MethodNode mn = new MethodNode(Opcodes.ASM9, body.access, body.name, body.desc, null, null);
        org.objectweb.asm.tree.LabelNode start = new org.objectweb.asm.tree.LabelNode(), end = new org.objectweb.asm.tree.LabelNode(),
                handler = new org.objectweb.asm.tree.LabelNode();
        Map<org.objectweb.asm.tree.LabelNode, org.objectweb.asm.tree.LabelNode> lm = new HashMap<>();
        for (AbstractInsnNode in : body.instructions) if (in instanceof org.objectweb.asm.tree.LabelNode l) lm.put(l, new org.objectweb.asm.tree.LabelNode());
        mn.instructions.add(start);
        for (AbstractInsnNode in : body.instructions) mn.instructions.add(in.clone(lm));
        mn.instructions.add(end);
        mn.instructions.add(handler);
        mn.instructions.add(new FrameNode(Opcodes.F_NEW, 1, new Object[] {n}, 1, new Object[] {"java/lang/Throwable"}));
        mn.instructions.add(new LdcInsnNode(Type.getObjectType(n)));
        mn.instructions.add(new InsnNode(Opcodes.SWAP));
        mn.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "org/domi/furnace/compat/nms/NmsShell", "ctorValueFailed", "(Ljava/lang/Class;Ljava/lang/Throwable;)V", false));
        pushDefault(mn, ft);
        mn.instructions.add(new InsnNode(ft.getOpcode(Opcodes.IRETURN)));
        mn.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));
        // 최대 스택·지역: 빈 클래스에 COMPUTE_MAXS 로 써 보고 읽는다(계층을 몰라도 된다)
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, n, null, "java/lang/Object", null);
        mn.accept(cw);
        cw.visitEnd();
        ClassNode back = new ClassNode();
        new ClassReader(cw.toByteArray()).accept(back, 0);
        mn.maxStack = back.methods.get(0).maxStack;
        mn.maxLocals = back.methods.get(0).maxLocals;
        return mn;
    }

    /** 살아남은 계획을 쓴다: 필드 선언(Paper 접근 그대로), 값 조각 메서드, 손 생성자의 상위 호출 바로 뒤에 this.필드 = 조각(…). */
    private void writeCtorFills() {
        for (var e : ctorFillPlans.entrySet()) {
            String n = e.getKey();
            List<FillPlan> done = new ArrayList<>();
            for (FillPlan p : e.getValue()) if (alive.containsAll(p.mode().keySet())) done.add(p);
            if (done.isEmpty()) continue;
            byte[] src = out.containsKey(n) ? out.get(n) : g.existing.bytesOf(n);
            ClassReader cr = new ClassReader(src);
            ClassWriter cw = new ClassWriter(cr, 0);
            cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                    if (!name.equals("<init>")) return mv;
                    List<FillPlan> ps = done.stream().filter(p -> p.byCtor().containsKey(desc)).toList();
                    if (ps.isEmpty()) return mv;
                    int need = 0;
                    for (FillPlan p : ps) {
                        char md = p.mode().get(p.byCtor().get(desc));
                        int args = md == 'A' ? CtorFills.paramSlots(desc) - 1 : md == 'E' ? 1 : 0;
                        need = Math.max(need, Math.max(2 + args, 1 + Type.getType(p.field().desc).getSize()));
                    }
                    int needStack = need;
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        int pending;
                        boolean inserted;

                        @Override
                        public void visitTypeInsn(int op, String t) {
                            if (op == Opcodes.NEW) pending++;
                            super.visitTypeInsn(op, t);
                        }

                        @Override
                        public void visitMethodInsn(int op, String o, String nm, String d, boolean itf) {
                            super.visitMethodInsn(op, o, nm, d, itf);
                            if (inserted || op != Opcodes.INVOKESPECIAL || !nm.equals("<init>")) return;
                            if (pending > 0) {
                                pending--;
                                return;
                            }
                            inserted = true;
                            for (FillPlan p : ps) {
                                Key k = p.byCtor().get(desc);
                                super.visitVarInsn(Opcodes.ALOAD, 0);
                                super.visitVarInsn(Opcodes.ALOAD, 0);
                                switch (p.mode().get(k)) {
                                    case 'A' -> {
                                        int sl = 1;
                                        for (Type t : Type.getArgumentTypes(desc)) {
                                            super.visitVarInsn(t.getOpcode(Opcodes.ILOAD), sl);
                                            sl += t.getSize();
                                        }
                                    }
                                    case 'E' -> super.visitVarInsn(Opcodes.ILOAD, 2);
                                    default -> { }
                                }
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, n, k.name(), k.desc(), false);
                                super.visitFieldInsn(Opcodes.PUTFIELD, n, p.field().name, p.field().desc);
                            }
                        }

                        @Override
                        public void visitMaxs(int maxStack, int maxLocals) { super.visitMaxs(Math.max(maxStack, needStack), maxLocals); }
                    };
                }

                @Override
                public void visitEnd() {
                    Set<Key> helpers = new LinkedHashSet<>();
                    for (FillPlan p : done) {
                        var f = p.field();
                        super.visitField(f.access, f.name, f.desc, signatureInShimWorld(f.signature) ? f.signature : null, null).visitEnd();
                        ctorFilledFields.add(n + "\t" + f.name + "\t" + f.desc);
                        helpers.addAll(p.mode().keySet());
                        for (char md : p.mode().values()) ctorFillModes.merge(md, 1, Integer::sum);
                    }
                    for (Key k : helpers) {
                        MethodNode body = withHandler(n, ctorFillBodies.get(k), Type.getReturnType(k.desc()));
                        emit(cv.visitMethod(body.access, k.name(), k.desc(), null, null), n, body, deps.get(k).acc);
                    }
                    super.visitEnd();
                }
            }, 0);
            out.put(n, cw.toByteArray());
        }
    }

    /** 제네릭 서명이 가리키는 클래스가 모두 shim 세계에 있는가(없으면 서명 없이 — 리플렉션 형식이 원시형). */
    private boolean signatureInShimWorld(String sig) {
        if (sig == null) return false;
        boolean[] ok = {true};
        new org.objectweb.asm.signature.SignatureReader(sig).acceptType(new org.objectweb.asm.signature.SignatureVisitor(Opcodes.ASM9) {
            @Override
            public void visitClassType(String name) { if (model(name) == null) ok[0] = false; }
        });
        return ok[0];
    }

    String ctorFillSummary() {
        int fields = ctorFilledFields.size();
        StringBuilder sb = new StringBuilder("constructor fields: " + fields + " instance fields filled from Paper constructors " + ctorFillModes
                + " (A=same constructor arguments, E=enum constant arguments, C=class constant) of " + ctorFillCandidates + " Paper fields missing from hand shims; not filled:");
        ctorFillRejected.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(12)
                .forEach(x -> sb.append(" {").append(x.getKey()).append("=").append(x.getValue()).append('}'));
        return sb.toString();
    }

    // ───────────────────────── 보고 ─────────────────────────

    String summary() {
        return "body copies: " + (copiedShells + copiedMerged) + " methods (" + copiedShells + " in shells, " + copiedMerged + " merged into hand shims, "
                + copiedLambdas + " lambda bodies) of " + candidates + " throwing candidates; " + copiedStatics + " static field values of " + staticCandidates
                + " sliced from Paper static initializers; " + syntheticFields + " synthetic fields added; " + switchMapClasses + " enum switch map classes; " + mutableGroups + " collections filled only by their static initializer (" + effectSlices + " writer-call statements); " + viaAccessorCount + " field accesses via accessors; " + viaRedirectCount + " via field redirects; " + viaChainCount + " via field chains; " + paperDiffers + " analysed bodies use Paper-only API; " + copiedBridges + " erasure bridges copied; " + copiedEnumConsts + " enum constants built by Paper constructors; " + viewGuards + " plugin-built menu bodies behind the server window view guard";
    }

    private Set<String> rootsOf(Key k, Map<Key, Set<String>> memo, Set<Key> stack) {
        Set<String> m = memo.get(k);
        if (m != null) return m;
        if (!stack.add(k)) return Set.of();
        Set<String> r = new LinkedHashSet<>();
        String why = removedWhy.get(k);
        if (why == null) {
            // 살아 있음 — 뿌리 없음
        } else if (!why.equals("needs a member that was not copied") && !why.startsWith("reads an instance field of a class whose constructor")) {
            r.add(why + "\t" + (removedOn.get(k) == null ? k.id() : removedOn.get(k)));
        } else {
            Deps d = deps.get(k);
            if (d != null) for (Key n : d.needs) {
                if (alive.contains(n)) continue;
                r.addAll(rootsOf(n, memo, stack));
                if (r.size() > 2) break;
            }
            if (r.isEmpty()) r.add(why + "\t" + removedOn.get(k));
        }
        stack.remove(k);
        memo.put(k, r);
        return r;
    }

    /** 보고서 절 + 빌드 폴더의 목록(이름 들어감 — 커밋하지 않는다). */
    void report(StringBuilder rep, Path dir) throws IOException {
        Map<String, Integer> why = new TreeMap<>();
        Map<String, Integer> blockers = new HashMap<>();
        for (var e : removedWhy.entrySet()) {
            if (isLambda(e.getKey())) continue;
            String w = (isSlice(e.getKey()) ? "static value: " : "") + e.getValue();
            why.merge(w, 1, Integer::sum);
            String on = removedOn.get(e.getKey());
            if (on != null) blockers.merge(w + "\t" + on, 1, Integer::sum);
        }
        rep.append("\n## body copies (Paper bodies copied at build time)\n").append(summary()).append("\n\n| reason a candidate was not copied | count |\n|---|---:|\n");
        why.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(x -> rep.append("| ").append(x.getKey()).append(" | ").append(x.getValue()).append(" |\n"));
        Files.createDirectories(dir);
        StringBuilder list = new StringBuilder("# body copies — copied members (build output only, never commit: Mojang names)\n");
        for (var e : copied.entrySet()) for (Key k : e.getValue()) list.append(k.id()).append('\n');
        Files.writeString(dir.resolve("body-copies.txt"), list.toString(), StandardCharsets.UTF_8);
        StringBuilder bl = new StringBuilder("# count\treason\tblocking member (direct cause) — build output only, never commit\n");
        blockers.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(2000)
                .forEach(x -> bl.append(x.getValue()).append('\t').append(x.getKey()).append('\n'));
        Files.writeString(dir.resolve("body-copies-blockers.tsv"), bl.toString(), StandardCharsets.UTF_8);
        if (allReasons) {
            StringBuilder all = new StringBuilder("# removed member, then every reason (DEAD) and every dependency that was not copied (NEED) — build output only, never commit\n");
            deps.entrySet().stream().filter(e -> !alive.contains(e.getKey())).sorted(Map.Entry.comparingByKey(java.util.Comparator.comparing(Key::id))).forEach(e -> {
                all.append(e.getKey().id()).append('\n');
                for (String r : new LinkedHashSet<>(e.getValue().allDead)) all.append("  DEAD\t").append(r).append('\n');
                for (Key n : e.getValue().needs) if (!alive.contains(n)) all.append("  NEED\t").append(n.id()).append('\t').append(removedWhy.get(n)).append('\n');
            });
            Files.writeString(dir.resolve("body-copies-all-reasons.txt"), all.toString(), StandardCharsets.UTF_8);
        }
        // 멤버마다 빠진 까닭(직접 원인) — 한 클래스·레지스트리가 왜 안 옮겨졌는지 거슬러 볼 때
        StringBuilder rm = new StringBuilder("# member\treason\tblocking member — build output only, never commit\n");
        removedWhy.entrySet().stream().sorted(Map.Entry.comparingByKey(java.util.Comparator.comparing(Key::id)))
                .forEach(x -> rm.append(x.getKey().id()).append('\t').append(x.getValue()).append('\t').append(removedOn.getOrDefault(x.getKey(), "-")).append('\n'));
        Files.writeString(dir.resolve("body-copies-removed.tsv"), rm.toString(), StandardCharsets.UTF_8);
        StringBuilder cf = new StringBuilder("# field\tresult (filled / planned but a slice was not copied / why not) — build output only, never commit\n");
        for (var e : ctorFillLog.entrySet()) {
            String f = e.getKey(), r = e.getValue();
            if (r.equals("planned")) {
                int dot = f.lastIndexOf('.', f.indexOf(':'));
                String fn = f.substring(dot + 1);
                r = ctorFilledFields.contains(f.substring(0, dot) + "\t" + fn.substring(0, fn.indexOf(':')) + "\t" + fn.substring(fn.indexOf(':') + 1)) ? "filled" : "planned but a slice was not copied";
            }
            cf.append(f).append('\t').append(r).append('\n');
        }
        Files.writeString(dir.resolve("body-copies-ctor-fills.tsv"), cf.toString(), StandardCharsets.UTF_8);
        // 뿌리 원인: "복사 안 된 멤버 의존" 사슬을 거슬러 처음 막힌 멤버와 그 이유로 모은다(무엇을 풀면 몇 개가 함께 풀리나).
        Map<String, Key> byId = new HashMap<>();
        for (Key k : removedWhy.keySet()) byId.put(k.id(), k);
        Map<String, Integer> roots = new HashMap<>();
        for (var e : removedWhy.entrySet()) {
            if (isLambda(e.getKey())) continue;
            Key k = e.getKey();
            Set<Key> seen = new HashSet<>();
            while (seen.add(k) && "needs a member that was not copied".equals(removedWhy.get(k))) {
                Key n = byId.get(removedOn.get(k));
                if (n == null) break;
                k = n;
            }
            roots.merge(removedWhy.get(k) + "\t" + (removedOn.get(k) == null ? k.id() : removedOn.get(k)), 1, Integer::sum);
        }
        StringBuilder rt = new StringBuilder("# count\troot reason\troot blocking member — build output only, never commit\n");
        roots.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3000)
                .forEach(x -> rt.append(x.getValue()).append('\t').append(x.getKey()).append('\n'));
        Files.writeString(dir.resolve("body-copies-roots.tsv"), rt.toString(), StandardCharsets.UTF_8);
        // 뿌리가 하나뿐인 것만: 그 뿌리 하나를 풀면 실제로 풀리는 수(여러 뿌리에 걸린 것은 안 셈)
        Map<Key, Set<String>> memo = new HashMap<>();
        Map<String, Integer> sole = new HashMap<>();
        for (Key k : removedWhy.keySet()) {
            if (isLambda(k)) continue;
            Set<String> r = rootsOf(k, memo, new HashSet<>());
            if (r.size() == 1) sole.merge(r.iterator().next(), 1, Integer::sum);
        }
        StringBuilder so = new StringBuilder("# count\tsole root reason\troot blocking member — build output only, never commit\n");
        sole.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3000)
                .forEach(x -> so.append(x.getValue()).append('\t').append(x.getKey()).append('\n'));
        Files.writeString(dir.resolve("body-copies-sole-roots.tsv"), so.toString(), StandardCharsets.UTF_8);
    }
}
