package org.domi.furnace.compat.nms;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 이 서버가 실제로 가진 NMS·CraftBukkit 심볼 색인(H7a). 플러그인 바이트코드가 가리키는 클래스·필드·메서드가 shim 에 있는지를
 * 클래스를 <b>로딩하지 않고</b> 클래스 파일만 읽어(ASM, 코드 건너뜀) 답한다 — 변환 중에 클래스를 로딩하면 병렬 로더에서 순서가 꼬인다.
 * 멤버 찾기는 JVM 의 해석 규칙(JVMS 5.4.3.2·5.4.3.3)처럼 상위 클래스·상위 인터페이스를 따라간다(그 사이의 java.*·org.bukkit.* 도 읽는다).
 *
 * <p>대상 이름공간은 {@code net/minecraft/} 와 {@code org/bukkit/craftbukkit/} 뿐이다. 다른 이름(Bukkit API·서드파티)은 여기서 판정하지 않는다.
 */
public final class NmsSymbols {

    /** 모든 플러그인이 같이 쓰는 색인(호환 모듈의 클래스로더 기준 — 플러그인 로더의 부모). */
    public static final NmsSymbols RUNTIME = new NmsSymbols(NmsSymbols.class.getClassLoader());

    private static final Info MISSING = new Info(null, List.of(), false, false, false, 0, Set.of(), Set.of(), Set.of(), Set.of());

    private final ClassLoader loader;
    private final ConcurrentHashMap<String, Info> cache = new ConcurrentHashMap<>();

    NmsSymbols(ClassLoader loader) { this.loader = loader; }

    /** NMS·CraftBukkit 이름공간의 내부 이름인가(배열이면 원소 종류로). */
    public static boolean isNms(String internalName) {
        String n = element(internalName);
        return n != null && (n.startsWith("net/minecraft/") || n.startsWith("org/bukkit/craftbukkit/"));
    }

    /** Paper 서버 전용 내부 클래스가 있는 이름공간(paper-api 와 섞여 있어, 쓰는 쪽이 껍데기 표지까지 본다). */
    static final String[] PAPER_INTERNAL = {"io/papermc/paper/", "com/destroystokyo/paper/", "ca/spottedleaf/"};

    /** 플러그인 코드의 참조를 판정할 이름인가: NMS·CraftBukkit 전부와, Paper 내부 이름공간에서 껍데기이거나 껍데기 멤버가 섞인 손 클래스(paper-api 와 다 채운 손 클래스는 아니다). */
    boolean linkJudged(String internalName) {
        String n = element(internalName);
        if (n == null) return false;
        if (isNms(n)) return true;
        for (String p : PAPER_INTERNAL) if (n.startsWith(p)) return isShellClass(n) || !info(n).shell.isEmpty();
        return false;
    }

    /** 배열 서술자({@code [[Lfoo/Bar;})면 원소 클래스 내부 이름, 기본형 배열이면 null, 아니면 그대로. */
    static String element(String internalName) {
        if (internalName == null || internalName.isEmpty() || internalName.charAt(0) != '[') return internalName;
        int i = 0;
        while (i < internalName.length() && internalName.charAt(i) == '[') i++;
        if (i >= internalName.length() || internalName.charAt(i) != 'L') return null;
        return internalName.substring(i + 1, internalName.length() - 1);
    }

    /** 클래스(배열이면 원소 클래스)가 있는가. */
    public boolean hasClass(String internalName) {
        String n = element(internalName);
        return n == null || info(n) != MISSING;
    }

    /**
     * 껍데기 칸이지만 호환 코드가 값을 살려 두는 공개 칸(2026-12-21, 소유 이름 서술자): 레시피 관리자(NmsRecipeManager 가 서버 표를 비추는 보기를 꽂는다)와
     * Paper 생성자가 server.properties 로 채우는 서버 자원 팩 정보. 플러그인이 바로 읽는다(ItemsAdder).
     */
    private static final Set<String> LIVE_SHELL_FIELDS = Set.of(
            "net/minecraft/world/item/crafting/RecipeManager byType Lcom/google/common/collect/Multimap;",
            "net/minecraft/world/item/crafting/RecipeManager byName Ljava/util/Map;",
            "net/minecraft/server/dedicated/DedicatedServerProperties serverResourcePackInfo Ljava/util/Optional;");

    /** 필드가 있는가(선언 클래스 → 상위 인터페이스 → 상위 클래스 순, JVMS 5.4.3.2). */
    public boolean hasField(String owner, String name, String desc) {
        return findField(element(owner), name + ' ' + desc, new HashSet<>());
    }

    /** 메서드가 있는가(클래스 사슬 → 상위 인터페이스, JVMS 5.4.3.3/5.4.3.4). 배열의 clone 등 Object 메서드도 된다. */
    public boolean hasMethod(String owner, String name, String desc) {
        String key = name + ' ' + desc;
        if (name.equals("<init>")) {   // 생성자는 상속되지 않는다(JVM 은 그 클래스의 것만 링크한다)
            Info i = info(element(owner));
            return i.methods.contains(key) && !i.shell.contains(key);
        }
        if (owner.charAt(0) == '[') return info("java/lang/Object").methods.contains(key) || name.equals("clone");
        Set<String> seen = new HashSet<>();
        for (String c = owner; c != null; ) {
            Info i = info(c);
            if (i == MISSING) return false;
            // T-229: 생성기가 인터페이스 때문에 붙인 던지는 몸통은 "없음"(명세에 없는 멤버 — 링크 때 덫)
            // T-260: 전체 껍데기의 동작 없는 멤버(@NmsShellMember)도 "없음" — 그 클래스의 객체는 Furnace 에 없으니 다른 몸통으로 갈 일도 없다
            if (i.methods.contains(key)) return !i.shell.contains(key) && !unimplemented().contains(c + ' ' + key);
            c = i.superName;   // 인터페이스 클래스 파일의 상위는 java/lang/Object 다 — 인터페이스 메서드 해석도 Object 메서드를 본다
        }
        // 인터페이스 쪽(기본 메서드·추상 메서드 모두 해석은 된다)
        return findInInterfaces(owner, key, seen);
    }

    private boolean findInInterfaces(String c, String key, Set<String> seen) {
        if (c == null || !seen.add(c)) return false;
        Info i = info(c);
        if (i == MISSING) return false;
        for (String itf : i.interfaces) {
            Info ii = info(itf);
            if (ii.methods.contains(key)) return !ii.shell.contains(key);
            if (findInInterfaces(itf, key, seen)) return true;
        }
        return findInInterfaces(i.superName, key, seen);
    }

    private boolean findField(String c, String key, Set<String> seen) {
        if (c == null || !seen.add(c)) return false;
        Info i = info(c);
        if (i == MISSING) return false;
        if (i.fields.contains(key)) return !i.shell.contains(key) || LIVE_SHELL_FIELDS.contains(c + ' ' + key);
        for (String itf : i.interfaces) if (findField(itf, key, seen)) return true;
        return findField(i.superName, key, seen);
    }

    /**
     * shim 생성기(T-229)가 빌드 때 적은 "구현 없는 추상 메서드" 색인: 구체 생성 클래스가 생성 인터페이스·상위의 추상 메서드를 연결 명세에 안 적어
     * 던지는 몸통만 받은 것({@code 소유 이름 서술자}). 그 클래스(와 하위)로 부르는 플러그인 호출은 "없음"으로 보아 덫을 건다(설계 4.3).
     */
    Set<String> unimplemented() {
        Set<String> u = unimplemented;
        if (u == null) unimplemented = u = readUnimplemented(loader);
        return u;
    }

    private volatile Set<String> unimplemented;

    static final String UNIMPLEMENTED_INDEX = "META-INF/furnace/shim-unimplemented.txt";

    static Set<String> readUnimplemented(ClassLoader loader) {
        Set<String> out = readLines(loader, UNIMPLEMENTED_INDEX);
        out.removeAll(readLines(loader, REPLACED_STUBS));   // 껍데기 jar 가 Paper 몸통 자리로 바꾼 것
        return Set.copyOf(out);
    }

    /** 껍데기 합치기가 떼어 낸 생성기 몸통(같은 줄 꼴 — 껍데기 jar 가 없으면 없다). */
    static final String REPLACED_STUBS = "META-INF/furnace/full-shells/replaced-stubs.txt";

    private static Set<String> readLines(ClassLoader loader, String index) {
        Set<String> out = new HashSet<>();
        try {
            java.util.Enumeration<java.net.URL> urls = loader == null ? ClassLoader.getSystemResources(index) : loader.getResources(index);
            while (urls.hasMoreElements()) {
                try (InputStream in = urls.nextElement().openStream()) {
                    for (String l : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                        if (!l.isBlank()) out.add(l.strip());
                    }
                }
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException("cannot read the shim index: " + index, e);
        }
        return out;
    }

    /** 이 클래스의 바로 위 클래스(없거나 모르면 null). */
    String superOf(String internalName) { return info(internalName).superName; }

    boolean isInterface(String internalName) { return info(internalName).isInterface; }

    /** 이 클래스가 final 인가(shim 은 바닐라와 달리 final 인 클래스가 있어 상속 정의가 깨진다 — 껍데기는 그 위에 세우지 않는다). 없으면 false. */
    boolean isFinal(String internalName) { return info(internalName).isFinal; }

    /** 플러그인이 상속해도 되는 shim 인가({@link NmsInheritable} 이 붙었나). 없으면 false. */
    boolean isInheritable(String internalName) { return info(internalName).inheritable; }

    /** 이 클래스 자신이 선언한 메서드인가(상위를 따라가지 않는다 — 생성자 찾기). */
    boolean declaresMethod(String owner, String name, String desc) { return info(owner).methods.contains(name + ' ' + desc); }

    /** 이 클래스가 바로 구현하는 인터페이스(없거나 모르면 빈 목록). */
    List<String> interfacesOf(String internalName) { return info(internalName).interfaces; }

    private Info info(String internalName) {
        Info i = cache.get(internalName);
        if (i != null) return i;
        Info read = read(internalName);
        Info prev = cache.putIfAbsent(internalName, read);
        return prev != null ? prev : read;
    }

    private Info read(String internalName) {
        try (InputStream in = loader == null ? ClassLoader.getSystemResourceAsStream(internalName + ".class")
                : loader.getResourceAsStream(internalName + ".class")) {
            if (in == null) return MISSING;
            ClassReader r = new ClassReader(in.readAllBytes());
            Set<String> fields = new HashSet<>();
            Set<String> privateFields = new HashSet<>();
            Set<String> methods = new HashSet<>();
            Set<String> shell = new HashSet<>();
            Object[] head = new Object[6];
            head[4] = Boolean.FALSE;
            head[5] = 0;   // 껍데기 클래스 표지: 0 없음, 1 껍데기, 2 껍데기 + 초기화 덫
            r.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    head[0] = superName;
                    head[1] = interfaces == null ? List.of() : List.of(interfaces);
                    head[2] = (access & Opcodes.ACC_INTERFACE) != 0;
                    head[3] = (access & Opcodes.ACC_FINAL) != 0;
                }

                @Override
                public org.objectweb.asm.AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                    if (descriptor.equals(INHERITABLE)) head[4] = Boolean.TRUE;
                    if (descriptor.equals(SHELL_MEMBER)) {
                        head[5] = 1;
                        return new org.objectweb.asm.AnnotationVisitor(Opcodes.ASM9) {
                            @Override
                            public void visit(String name, Object value) {
                                if (name.equals("initTrap") && Boolean.TRUE.equals(value)) head[5] = 2;
                            }
                        };
                    }
                    return null;
                }

                @Override
                // private 멤버는 다른 클래스에서 링크할 수 없다 — 플러그인 바이트코드가 보기에는 없는 것과 같다(링크용 fields 에는 안 넣는다).
                // 단 껍데기 표지는 private 도 모은다: 리플렉션(getDeclaredField + setAccessible)으로는 읽히므로 NmsReflect 가 막아야 한다
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    String key = name + ' ' + descriptor;
                    if ((access & Opcodes.ACC_PRIVATE) == 0) fields.add(key);
                    else privateFields.add(key);   // 필드 리다이렉트 해석(JVMS 5.4.3.2 는 private 도 찾고 접근 검사에서 막는다)
                    return new FieldVisitor(Opcodes.ASM9) {
                        @Override
                        public org.objectweb.asm.AnnotationVisitor visitAnnotation(String d, boolean visible) {
                            if (d.equals(SHELL_MEMBER)) shell.add(key);
                            return null;
                        }
                    };
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if ((access & Opcodes.ACC_PRIVATE) != 0) return null;
                    String key = name + ' ' + descriptor;
                    methods.add(key);
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public org.objectweb.asm.AnnotationVisitor visitAnnotation(String d, boolean visible) {
                            if (d.equals(SHELL_MEMBER)) shell.add(key);
                            return null;
                        }
                    };
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            @SuppressWarnings("unchecked") List<String> itfs = (List<String>) head[1];
            return new Info((String) head[0], itfs, (Boolean) head[2], (Boolean) head[3], (Boolean) head[4], (Integer) head[5], Set.copyOf(fields), Set.copyOf(methods), Set.copyOf(shell), Set.copyOf(privateFields));
        } catch (IOException | RuntimeException e) {
            // 있는 클래스를 못 읽으면(보통 ASM 보다 새 Java 의 클래스 파일) 그 상속 멤버가 전부 "없음"으로 보인다 — 조용히 넘기지 않는다
            if (UNREADABLE_WARNED.compareAndSet(false, true))
                org.slf4j.LoggerFactory.getLogger("FurnaceCompat").warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.nms-class-unreadable", internalName, e.toString()));
            return MISSING;
        }
    }

    private static final java.util.concurrent.atomic.AtomicBoolean UNREADABLE_WARNED = new java.util.concurrent.atomic.AtomicBoolean();

    private static final String INHERITABLE = "L" + NmsInheritable.class.getName().replace('.', '/') + ";";

    /** 전체 껍데기(T-260)의 동작 없는 멤버 표지(보이지 않는 애노테이션). */
    static final String SHELL_MEMBER = "L" + NmsShellMember.class.getName().replace('.', '/') + ";";

    /** 이 필드가 전체 껍데기의 동작 없는 필드인가(리플렉션 다리 {@link NmsReflect} 가 묻는다). 클래스 파일만 읽는다. */
    public boolean isShellField(String owner, String name, String desc) { return info(owner).shell.contains(name + ' ' + desc); }

    /** 이 클래스가 전체 껍데기(T-260)인가(클래스 표지). 없으면 false. */
    public boolean isShellClass(String internalName) { return info(internalName).shellClass > 0; }

    /**
     * 이 클래스를 초기화하면 껍데기 초기화 덫이 걸리나: 자기나 상위 클래스·상위 인터페이스(초기화가 따라 올라가는 곳) 가운데 덫 표지가 있는 것.
     * {@code Class.forName} 다리가 그 실패를 "클래스 없음"으로 바꿀 때 쓴다.
     */
    public boolean initTrapped(String internalName) { return initTrapped(internalName, new HashSet<>()); }

    private boolean initTrapped(String c, Set<String> seen) {
        if (c == null || !seen.add(c)) return false;
        Info i = info(c);
        if (i == MISSING) return false;
        if (i.shellClass == 2) return true;
        for (String itf : i.interfaces) if (initTrapped(itf, seen)) return true;
        return initTrapped(i.superName, seen);
    }

    private record Info(String superName, List<String> interfaces, boolean isInterface, boolean isFinal, boolean inheritable, int shellClass, Set<String> fields,
                        Set<String> methods, Set<String> shell, Set<String> privateFields) {}

    // ───────────────────────── 필드 리다이렉트(설계 shell-refs-and-field-redirect-2026-11-27 4.3) ─────────────────────────

    /** 생성기(ShimGenerator.FIELD_REDIRECTS_INDEX)가 쓰는 색인. */
    static final String FIELD_REDIRECTS_INDEX = "META-INF/furnace/field-redirects.tsv";

    /**
     * 리다이렉트 한 줄: 선언 클래스·이름·서술자·Paper 접근 플래그, 접근자 클래스와 읽기·쓰기 정적 메서드(쓰기가 없으면 setter null).
     * 읽기 {@code getter(Ldecl;)desc}, 쓰기 {@code setter(Ldecl;desc)V}.
     */
    record FieldRedirect(String decl, String name, String desc, int access, String accessor, String getter, String setter, boolean objectSelf,
                         boolean objectValue) {
        FieldRedirect(String decl, String name, String desc, int access, String accessor, String getter, String setter) {
            this(decl, name, desc, access, accessor, getter, setter, false, false);
        }

        /** 접근자의 self 형(공개가 아닌 선언 클래스면 Object — 색인 열한째 칸 object-self). */
        String selfType() { return objectSelf ? "java/lang/Object" : decl; }

        /** 접근자가 주고받는 값의 서술자(공개가 아닌 형이면 Object — 색인 열한째 칸 object-value). */
        String valueDesc() { return objectValue ? "Ljava/lang/Object;" : desc; }

        String getterDesc() { return "(L" + selfType() + ";)" + valueDesc(); }

        String setterDesc() { return "(L" + selfType() + ";" + valueDesc() + ")V"; }
    }

    /** 플러그인 jar 클래스의 머리(필드 해석용): 상위·인터페이스·선언 필드 전부("이름 서술자", private 포함). 이름은 shim 이름공간으로 바꾼 뒤. */
    record ClassHead(String superName, List<String> interfaces, Set<String> fields) {}

    /** jar 클래스 머리를 주는 쪽. 플러그인 클래스가 아니면(또는 모르면) null. 읽을 수 없는 jar 클래스면 {@link #UNREADABLE}. */
    interface Heads {
        ClassHead head(String internalName);

        /** 이 색인의 로더에도 없는 클래스를 플러그인이 보는 다른 곳(libraries·다른 플러그인 jar)에서 읽은 머리. 없으면 null(그때만 풀 수 없음). */
        default ClassHead outside(String internalName) { return null; }
    }

    /** jar 에 있다고 알지만 읽지 못한 클래스(해석 불가로 본다). */
    static final ClassHead UNREADABLE = new ClassHead(null, List.of(), Set.of());

    /** 필드 해석 결과. REDIRECT 면 redirect 가 있다. DECLARED 는 리다이렉트가 아닌 클래스가 선언(JVM 대로 둔다), NOT_FOUND 는 어디에도 없음. */
    enum FieldOutcome { REDIRECT, DECLARED, UNRESOLVABLE, NOT_FOUND }

    record FieldResolution(FieldOutcome outcome, FieldRedirect redirect, String at) {}

    private record Redirects(java.util.Map<String, FieldRedirect> byDecl, Set<String> keys, Set<String> names, java.util.Map<String, List<FieldRedirect>> byClass) {}

    private volatile Redirects redirects;

    private Redirects redirects() {
        Redirects r = redirects;
        if (r == null) redirects = r = readRedirects(loader);
        return r;
    }

    private static Redirects readRedirects(ClassLoader loader) {
        java.util.Map<String, FieldRedirect> by = new java.util.HashMap<>();
        Set<String> keys = new HashSet<>();
        Set<String> names = new HashSet<>();
        try {
            java.util.Enumeration<java.net.URL> urls = loader == null ? ClassLoader.getSystemResources(FIELD_REDIRECTS_INDEX) : loader.getResources(FIELD_REDIRECTS_INDEX);
            while (urls.hasMoreElements()) {
                try (InputStream in = urls.nextElement().openStream()) {
                    for (String l : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                        if (l.isBlank()) continue;
                        String[] f = l.strip().split("\t");
                        if (f.length < 7) throw new IllegalStateException("bad field redirect index line: " + l);
                        FieldRedirect fr = new FieldRedirect(f[0], f[1], f[2], Integer.parseInt(f[3]), f[4], f[5], f[6].equals("-") ? null : f[6],
                                f.length >= 11 && f[10].equals("object-self"), f.length >= 11 && f[10].equals("object-value"));
                        by.put(f[0] + ' ' + f[1] + ' ' + f[2], fr);
                        keys.add(f[1] + ' ' + f[2]);
                        names.add(f[1]);
                    }
                }
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException("cannot read the field redirect index: " + FIELD_REDIRECTS_INDEX, e);
        }
        java.util.Map<String, List<FieldRedirect>> byClass = new java.util.HashMap<>();
        for (FieldRedirect fr : by.values()) byClass.computeIfAbsent(fr.decl(), k -> new java.util.ArrayList<>()).add(fr);
        byClass.replaceAll((k, v) -> List.copyOf(v));
        return new Redirects(java.util.Map.copyOf(by), Set.copyOf(keys), Set.copyOf(names), java.util.Map.copyOf(byClass));
    }

    /** 이 (이름, 서술자)가 어느 리다이렉트에 있나 — 아니면 연결기가 해석하지 않는다(값싼 첫 거름). */
    boolean mayRedirect(String name, String desc) { return redirects().keys.contains(name + ' ' + desc); }

    /** 리다이렉트가 하나라도 있나(없으면 리플렉션 걸개를 걸지 않는다). */
    boolean hasRedirects() { return !redirects().byDecl.isEmpty(); }

    /** 리다이렉트 필드 이름들(변환기 첫 거름 — 클래스 상수 풀에 이 이름이 없으면 리다이렉트할 것이 없다). */
    Set<String> redirectNames() { return redirects().names; }

    /** 이 클래스가 선언한 리다이렉트 필드들(거울 — 리플렉션 걸개용). */
    List<FieldRedirect> redirectsOf(String decl) { return redirects().byClass.getOrDefault(decl, List.of()); }

    /** 선언 클래스·이름·서술자의 리다이렉트(없으면 null). */
    FieldRedirect redirect(String decl, String name, String desc) { return redirects().byDecl.get(decl + ' ' + name + ' ' + desc); }

    /**
     * 이 NMS 소유 필드 참조가 리다이렉트 접근자로 이어지나(시작 보고서용 — 소유가 NMS 라 플러그인 jar 머리는 필요 없다). put 이면 쓰기 접근자도 있어야 한다.
     * 접근 플래그 판정은 연결기 몫이다(Paper 의 공개 필드가 대부분).
     */
    boolean redirectsField(String owner, String name, String desc, boolean put) {
        if (!mayRedirect(name, desc)) return false;
        FieldResolution r = resolveField(owner, name, desc, c -> null);
        return r.outcome() == FieldOutcome.REDIRECT && (!put || r.redirect().setter() != null);
    }

    /**
     * 필드 해석(JVMS 5.4.3.2 와 같은 순서: 자기 선언 → 상위 인터페이스 → 상위 클래스). 각 클래스에서 먼저 리다이렉트 색인을 본다(shim 이 선언한 거울보다 앞).
     * 플러그인 jar 클래스는 heads 로, 나머지는 이 색인의 로더로, 거기도 없으면 heads.outside(libraries·다른 플러그인)로 읽는다.
     * 어디에도 없는 클래스를 지나야 하면 UNRESOLVABLE(Paper 에서도 그 클래스는 NoClassDefFoundError).
     */
    FieldResolution resolveField(String owner, String name, String desc, Heads heads) {
        String key = name + ' ' + desc;
        FieldResolution r = lookupField(NmsSymbols.element(owner), name, desc, key, heads, new HashSet<>());
        return r != null ? r : new FieldResolution(FieldOutcome.NOT_FOUND, null, null);
    }

    private FieldResolution lookupField(String c, String name, String desc, String key, Heads heads, Set<String> seen) {
        if (c == null || !seen.add(c)) return null;
        FieldRedirect fr = redirect(c, name, desc);
        if (fr != null) return new FieldResolution(FieldOutcome.REDIRECT, fr, c);
        ClassHead h = heads.head(c);
        String sup;
        List<String> itfs;
        if (h != null) {
            if (h == UNREADABLE) return new FieldResolution(FieldOutcome.UNRESOLVABLE, null, c);
            if (h.fields().contains(key)) return new FieldResolution(FieldOutcome.DECLARED, null, c);
            sup = h.superName();
            itfs = h.interfaces();
        } else {
            Info i = info(c);
            if (i == MISSING) {
                ClassHead o = heads.outside(c);
                if (o == null || o == UNREADABLE) return new FieldResolution(FieldOutcome.UNRESOLVABLE, null, c);
                if (o.fields().contains(key)) return new FieldResolution(FieldOutcome.DECLARED, null, c);
                sup = o.superName();
                itfs = o.interfaces();
            } else {
                if (i.fields.contains(key) || i.privateFields.contains(key)) return new FieldResolution(FieldOutcome.DECLARED, null, c);
                sup = i.superName;
                itfs = i.interfaces;
            }
        }
        for (String itf : itfs) {
            FieldResolution r = lookupField(itf, name, desc, key, heads, seen);
            if (r != null) return r;
        }
        return lookupField(sup, name, desc, key, heads, seen);
    }

    /**
     * sub 가 sup 이거나 그 하위 클래스인가(클래스 사슬만). 모르는 클래스를 지나면 null.
     */
    Boolean isSubclass(String sub, String sup, Heads heads) {
        Set<String> seen = new HashSet<>();
        for (String c = sub; c != null; ) {
            if (c.equals(sup)) return Boolean.TRUE;
            if (!seen.add(c)) return Boolean.FALSE;
            ClassHead h = heads.head(c);
            if (h == UNREADABLE) return null;
            if (h != null) c = h.superName();
            else {
                Info i = info(c);
                if (i != MISSING) c = i.superName;
                else {
                    ClassHead o = heads.outside(c);
                    if (o == null || o == UNREADABLE) return null;
                    c = o.superName();
                }
            }
        }
        return Boolean.FALSE;
    }
}
