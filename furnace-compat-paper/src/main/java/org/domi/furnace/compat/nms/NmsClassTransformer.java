package org.domi.furnace.compat.nms;

import org.domi.furnace.compat.i18n.CompatLang;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.domi.furnace.api.plugin.ClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bukkit 호환 플러그인 jar 의 클래스 바이트 변환(H6 + H7a). 한 클래스마다 차례로:
 * <ol>
 *   <li>클래스·메서드·필드 참조의 CraftBukkit 버전 접미사({@code org/bukkit/craftbukkit/v1_21_R1/}) → 접미사 없는 이름(H6).</li>
 *   <li>shim 에 없는 NMS·CraftBukkit 심볼을 가리키는 명령 → 그 자리에서 {@link UnsupportedNmsCall} 을 던지는 덫({@link NmsLinker}, H7a).
 *       없는 NMS 를 상속한 클래스는 정의 때 거절한다.</li>
 *   <li>리플렉션 호출 → 다리: {@code Class.forName}·{@code ClassLoader.loadClass}·{@code Lookup.findClass}({@link CraftNames}, 문자열 이름의
 *       접미사를 실행 때 푼다. {@code Class.forName(String)} 은 호출자 민감이라 부른 클래스를 상수로 넘긴다), NMS 이름을 담은 클래스의
 *       {@code Class#getDeclaredField} 류·{@code Lookup#find*}({@link NmsReflect}, 없으면 경고 한 번 뒤 원래 예외).</li>
 *   <li>Paper 가 옛 플러그인을 위해 바꿔 주는 Bukkit 필드 이름({@link ApiRenames} — 예: {@code ItemFlag.HIDE_POTION_EFFECTS} →
 *       {@code HIDE_ADDITIONAL_TOOLTIP})과 그 {@code valueOf}, 클래스에서 인터페이스가 된 Bukkit 형의 호출({@link ApiInterfaces} — 예: 옛
 *       {@code InventoryView} 의 {@code INVOKEVIRTUAL} → {@code INVOKEINTERFACE}).</li>
 *   <li>옵션 {@code version-package=versioned} 이면 {@code Class#getName}·{@code getPackageName}·{@code Package#getName} → 접미사를 붙여 읽는 다리.</li>
 *   <li>NMS 청크 거울 쓰기 장벽(N2b-4): 참조 배열 {@code VarHandle} 쓰기({@link NmsArrays} — NMS 이름 힌트가 없는 클래스에도, FAWE 의 섹션 CAS 는
 *       worldedit-core 에 있다)와, NMS 이름 힌트가 있는 클래스의 {@code Field.get}(앞)·{@code Field.set*}(뒤, 범주 1 값)({@link NmsReflect#beforeFieldGet}·
 *       {@link NmsReflect#afterFieldSet}). 원래 호출은 그대로 플러그인 메서드에서 한다(호출자 민감성 유지).</li>
 *   <li>필드 리다이렉트(설계 shell-refs-and-field-redirect-2026-11-27 4.3·4.4): 색인 필드의 {@code GETFIELD}·{@code PUTFIELD}·핸들 → 접근자({@link NmsLinker}),
 *       리다이렉트가 있으면 <b>모든</b> 클래스의 {@code Field.get*}·{@code set*}(범주 1 값) 뒤 걸개와 {@code Lookup} 필드 핸들 다리({@link NmsReflect#afterFieldGet}·
 *       {@link NmsReflect#unreflectGetter} 등 — 거울 필드의 값을 접근자로). 인스턴스 필드 꼴의 {@code VarHandle} 읽기·쓰기는 {@link NmsVarHandles#site}.</li>
 * </ol>
 * 바꿀 것이 없는 클래스는 null(원래 바이트)이다. 덫·다리는 분기·지역 변수와 프레임 지점의 스택 모양을 바꾸지 않으므로 스택 맵 프레임은 그대로
 * 옮기고 최대 스택만 다시 센다(COMPUTE_FRAMES 의 공통 상위 클래스 계산이 클래스를 로딩하는 문제를 피한다).
 *
 * <p>Spigot 이름 대응표({@link Options#spigot()}, H7d)가 있고 jar 가 Spigot 이름이면 1번 앞에 Spigot → Mojang 이름 바꾸기를 같은 걸음에 건다
 * ({@link SpigotRemapper}) — 덫 판정은 바뀐 Mojang 이름으로 한다. 리플렉션 다리도 그 플러그인의 Spigot 문자열 이름을 바꿔 찾는다.
 */
public final class NmsClassTransformer implements ClassTransformer {

    private static final Logger LOG = LoggerFactory.getLogger("Furnace");

    static final String BRIDGE = Type.getInternalName(CraftNames.class);
    static final String REFLECT = Type.getInternalName(NmsReflect.class);
    static final String ARRAYS = Type.getInternalName(NmsArrays.class);
    static final String VARHANDLE = "java/lang/invoke/VarHandle";
    private static final Handle VARHANDLE_SITE = new Handle(Opcodes.H_INVOKESTATIC, Type.getInternalName(NmsVarHandles.class), "site",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false);

    /**
     * 서버 옵션.
     *
     * @param strict           {@code plugins.compat.nms.strict} — 미지원 NMS 심볼이 하나라도 있으면 플러그인 로드를 거절한다
     * @param versionedPackage {@code plugins.compat.nms.version-package=versioned} — 플러그인이 읽는 CraftBukkit 이름에 버전 접미사를 붙인다
     * @param spigot           Spigot 이름 → Mojang 이름 대응표(H7d, {@code plugins.compat.nms.spigot-mappings}). null 이면 바꾸지 않는다.
     *                         있어도 매니페스트가 Mojang 이름이라고 밝힌 jar 에는 쓰지 않는다
     * @param reflectOnly      true 면 {@code spigot} 대응표를 클래스·멤버 이름 바꾸기에는 쓰지 않고 문자열 리플렉션 조회(Class#getDeclaredMethod 등)에만 쓴다
     *                         (paper-plugin.yml 만 있고 이름 공간이 없는 jar — Paper 도 이름 바꾸기는 건너뛰고 리플렉션 재작성만 건다)
     */
    public record Options(boolean strict, boolean versionedPackage, SpigotMappings spigot, boolean reflectOnly) {
        public static final Options DEFAULT = new Options(false, false, null);

        public Options(boolean strict, boolean versionedPackage, SpigotMappings spigot) { this(strict, versionedPackage, spigot, false); }

        /** Spigot 이름 대응표 없이. */
        public Options(boolean strict, boolean versionedPackage) { this(strict, versionedPackage, null, false); }
    }

    /** 이 바이트 조각이 하나도 없으면 바꿀 것이 없다(상수 풀의 UTF-8 이름을 바로 훑는다). */
    private static final String[] NEEDLES = utf8(concat(new String[]{CraftNames.VERSIONED_INTERNAL, "forName", "loadClass", "findClass", "net/minecraft/",
            "org/bukkit/craftbukkit/", CraftNames.LEGACY_EVENTS_INTERNAL, VARHANDLE, OldConsumer.OLD}, concat(NmsSymbols.PAPER_INTERNAL, concat(ApiRenames.OWNERS, ApiInterfaces.OWNERS))));
    /** 리플렉션 멤버 다리는 NMS 이름(리터럴 조각 포함)을 담은 클래스에만 건다 — 일반 플러그인 코드의 리플렉션은 건드리지 않는다. */
    private static final String[] NMS_HINTS = utf8("minecraft", "craftbukkit");
    private static final String[] NAME_READS = utf8("getName", "getPackageName");

    private final String plugin;
    private final Set<String> own;
    private final Options options;
    private final NmsSymbols symbols;
    /** 이 플러그인에 거는 Spigot 이름 바꾸기(null = 없음). */
    private final SpigotRemapper spigot;
    private final AtomicBoolean announced = new AtomicBoolean();
    /** 플러그인 jar 클래스 머리(필드 리다이렉트 해석). jar 를 모르면 늘 null. */
    private final JarHeads heads;
    /** 필드 리다이렉트 이름 조각(첫 거름 — 자기 하위 클래스 필드를 쓰는 클래스에는 NMS 이름이 없을 수 있다). */
    private volatile String[] redirectNeedles;

    /** @param plugin 로그에 쓰는 플러그인 이름 */
    public NmsClassTransformer(String plugin) { this(plugin, Set.of(), Options.DEFAULT, NmsSymbols.RUNTIME); }

    /**
     * @param own 이 플러그인 jar 의 클래스(내부 이름) — NMS 이름이어도 판정하지 않는다
     */
    public NmsClassTransformer(String plugin, Set<String> own, Options options, NmsSymbols symbols) { this(plugin, own, options, symbols, null); }

    /** @param jar 플러그인 jar(필드 리다이렉트가 플러그인 상속 클래스의 상위를 jar 안에서 따라간다). null 이면 모름 */
    NmsClassTransformer(String plugin, Set<String> own, Options options, NmsSymbols symbols, Path jar) {
        this.plugin = plugin;
        this.own = own;
        this.options = options;
        this.symbols = symbols;
        this.spigot = options.spigot() == null || options.reflectOnly() ? null : new SpigotRemapper(options.spigot(), symbols, own,
                jar == null ? null : new RawHeads(jar, own)::head);   // 원래 이름 머리 — 물려받은 NMS 멤버 이름 바꾸기
        this.heads = new JarHeads(jar, own, spigot);
    }

    /**
     * jar 를 한 번 훑어 호환 보고를 남기고 변환기를 만든다. strict 이고 미지원 심볼이 있으면 {@link UnsupportedNmsCall}(플러그인 로드 거절).
     */
    public static NmsClassTransformer forJar(String plugin, Path jar, Options options) { return forJar(plugin, jar, options, null); }

    /**
     * 위와 같고, 대응표를 지금 갖고 있지 않으면({@code options.spigot()} 이 null) jar 가 Spigot 이름 대응표를 필요로 한다고 확인된 뒤에만
     * {@code lateSpigot} 에 물어 얻는다 — 서버가 jar 를 따로 훑어 필요 여부를 묻지 않아도 되게(jar 를 한 번만 읽는다). null 을 돌려주면 바꾸지 않는다.
     */
    public static NmsClassTransformer forJar(String plugin, Path jar, Options options, java.util.function.Supplier<SpigotMappings> lateSpigot) {
        NmsCompatReport report;
        boolean reflectJar;   // Spigot 이름 jar 가 아니어도 NMS 이름을 담아 문자열 리플렉션 조회에 대응표가 필요하다
        try {
            NmsCompatReport.Read read = NmsCompatReport.read(jar);
            reflectJar = read.needsReflectMappings() && !read.needsSpigotMappings();
            if (options.spigot() == null && lateSpigot != null && (read.needsSpigotMappings() || read.needsReflectMappings())) {
                SpigotMappings late = lateSpigot.get();
                if (late != null) options = new Options(options.strict(), options.versionedPackage(), late, reflectJar);
            }
            report = NmsCompatReport.analyze(plugin, read, NmsSymbols.RUNTIME, options.spigot());
        } catch (IOException e) {
            LOG.warn(CompatLang.t("compat.nms-report-failed", plugin, e.toString()));
            SpigotMappings.register(plugin, null);
            return new NmsClassTransformer(plugin, Set.of(), new Options(options.strict(), options.versionedPackage()), NmsSymbols.RUNTIME, null);
        }
        // 매니페스트가 Mojang 이름이라고 밝힌 jar 는 바꾸지 않는다(Paper 와 같다)
        if (options.spigot() != null && !report.spigotMapped() && !options.reflectOnly()) {
            options = reflectJar ? new Options(options.strict(), options.versionedPackage(), options.spigot(), true)
                    : new Options(options.strict(), options.versionedPackage());
        }
        SpigotMappings.register(plugin, options.spigot());
        report.log();
        if (options.strict() && report.unsupported() > 0) {
            throw new UnsupportedNmsCall("loading plugin " + plugin,
                    CompatLang.t("nms.strict-refused", report.unsupported(), report.missing().subList(0, Math.min(5, report.missing().size()))));
        }
        return new NmsClassTransformer(plugin, report.ownClasses(), options, NmsSymbols.RUNTIME, jar);
    }

    @Override
    public byte[] transform(String className, byte[] bytes) { return transform(null, className, bytes); }

    /** 서버가 부르는 쪽: files 로 jar 밖(libraries·다른 플러그인) 상위 클래스도 따라간다(필드 리다이렉트 해석). */
    @Override
    public byte[] transform(ClassFiles files, String className, byte[] bytes) {
        String hay = latin1(bytes);   // 문턱 조각 찾기는 이 한 벌로(복사 한 번)
        boolean names = options.versionedPackage() && contains(hay, NAME_READS);
        // Spigot 이름 jar 는 NMS 이름이 없는 일반 도우미 클래스(예: Reflex.getMethod(Class, String, ...))도 이름을 문자열로 받아 리플렉션하므로
        // Paper 의 ReflectionRemapper 처럼 Class 멤버 호출을 모두 연다(런타임에 NMS 클래스일 때만 바꾸고 나머지는 이름 그대로)
        boolean spigotMembers = spigot != null || (options.spigot() != null && options.reflectOnly());
        boolean linkable = contains(hay, NEEDLES) || names || mayRedirect(hay, bytes);
        if (!linkable && !(spigotMembers && callsRewrittenReflection(bytes))) return null;
        // 이름 바꾸기 없이 리플렉션 조회만 옮기는 jar 는 리플렉션 호출만 갈아 끼운다 — 없는 클래스 리터럴을 NmsLinker 덫으로 바꾸면 Mojang·Spigot 이름을 차례로 시도하는 코드의 ClassNotFoundException 처리가 깨진다
        boolean reflectionOnly = !linkable && spigot == null;
        boolean members = contains(hay, NMS_HINTS);
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        boolean[] changed = new boolean[4];   // [0] 접미사 이름을 바꿨다, [1] 리플렉션·이름 읽기 호출을 바꿨다, [2] 덫을 넣었다, [3] Spigot 이름을 바꿨다
        SpigotRemapper sp = spigot;
        Remapper remapper = new Remapper() {
            @Override
            public String map(String internalName) {
                String n = internalName;
                if (sp != null) {
                    n = sp.map(internalName);
                    if (!n.equals(internalName)) changed[3] = true;
                }
                String c = CraftNames.canonicalInternal(n);
                if (c != n) changed[0] = true;
                return c;
            }

            @Override
            public String mapMethodName(String owner, String name, String descriptor) {
                if (sp == null) return name;
                String n = sp.mapMethodName(owner, name, descriptor);
                if (!n.equals(name)) changed[3] = true;
                return n;
            }

            @Override
            public String mapFieldName(String owner, String name, String descriptor) {
                if (sp == null) return name;
                String n = sp.mapFieldName(owner, name, descriptor);
                if (!n.equals(name)) changed[3] = true;
                return n;
            }

            @Override
            public String mapInvokeDynamicMethodName(String name, String descriptor) {
                if (sp == null) return name;
                String n = sp.mapInvokeDynamicMethodName(name, descriptor);
                if (!n.equals(name)) changed[3] = true;
                return n;
            }
        };
        // 상위가 있는 CraftBukkit 클래스면 생성자가 부르는 상위 생성자가 있는지 먼저 본다(T-264 — 없으면 NmsLinker 가 껍데기로). 이름을 다시 붙인 결과를 한 번만 읽는다
        String craftSuper = craftSuper(reader.getSuperName(), sp);
        org.objectweb.asm.tree.ClassNode pre = null;
        String missingCtor = null;
        if (craftSuper != null) {
            pre = new org.objectweb.asm.tree.ClassNode();
            reader.accept(SpigotShadowedSupers.wrap(reader, new ClassRemapper(pre, remapper), sp), 0);
            missingCtor = NmsLinker.missingCraftSuperConstructor(pre, craftSuper, symbols);
        }
        // Field.setLong·setDouble 걸개는 값(범주 2)을 지역 변수 하나에 잠시 둔다 — 그 메서드의 원래 maxLocals 뒤 칸(이름·서술자는 이름을 바꾼 뒤)
        Map<String, Integer> wideLocals = symbols.hasRedirects() && callsWideFieldSet(bytes) ? maxLocals(reader, remapper) : null;
        ClassVisitor chain = new ReflectionRewriter(new ApiInterfaces(writer, changed), changed, plugin, members, spigotMembers, names, symbols.hasRedirects(), wideLocals);
        if (!reflectionOnly) chain = new NmsLinker(chain, symbols, plugin, own, changed, 2, missingCtor, heads.with(files));
        chain = new OldConsumer(chain, changed);   // NmsLinker 가 없는 메서드로 보기 전에
        if (pre != null) pre.accept(chain);
        else reader.accept(SpigotShadowedSupers.wrap(reader, new ClassRemapper(chain, remapper), sp), 0);
        if (!changed[0] && !changed[1] && !changed[2] && !changed[3]) return null;
        if (changed[0] && announced.compareAndSet(false, true)) {
            LOG.info(CompatLang.t("compat.nms-version-suffix", plugin, CraftNames.VERSION));
        }
        return writer.toByteArray();
    }

    /** 상위 클래스(Spigot·접미사 이름을 바꾼 뒤)가 플러그인 것이 아닌, 호환 계층에 있는 CraftBukkit 클래스면 그 내부 이름, 아니면 null. */
    private String craftSuper(String superName, SpigotRemapper sp) {
        if (superName == null) return null;
        String s = sp != null ? sp.map(superName) : superName;
        s = CraftNames.canonicalInternal(s);
        return s.startsWith("org/bukkit/craftbukkit/") && !own.contains(s) && symbols.hasClass(s) ? s : null;
    }

    static boolean mayNeed(byte[] bytes) { return contains(latin1(bytes), NEEDLES); }

    /**
     * 리다이렉트 때문에 열어야 하는가: 리다이렉트 필드 이름이 상수 풀에 있거나, Field·Lookup·VarHandle 이름이 있고 ReflectionRewriter 가 바꾸는 리플렉션 호출을 실제로 한다.
     * 걸개는 문턱 없이 단다(설계 4.4 검토 4) — 예전엔 Field·Lookup 이름만 있어도 열어, getDeclaredField·setAccessible 만 쓰는 흔한 라이브러리까지
     * 변환해 실제 플러그인 100개 기준 변환 시간이 6할 늘었다. 거름 목록은 걸개 목록({@link ReflectionRewriter#REWRITTEN_CALLS})에서 만들어
     * 예전에 바뀌던 클래스는 그대로 바뀐다(Class·Lookup 의 NMS 멤버 다리 포함 — 금 파일 scene-compat-asm-prefilter 무변경).
     */
    private boolean mayRedirect(String hay, byte[] bytes) {
        String[] n = redirectNeedles;
        if (n == null) redirectNeedles = n = utf8(symbols.redirectNames().toArray(String[]::new));
        if (n.length == 0) return false;
        if (contains(hay, n)) return true;
        return contains(hay, REFLECT_OWNERS) && callsRewrittenReflection(bytes);
    }

    private static final String[] REFLECT_OWNERS = utf8("java/lang/reflect/Field", "java/lang/invoke/MethodHandles$Lookup", VARHANDLE);

    /** 상수 풀에 Field.setLong·setDouble 참조가 있는가(넓은 쓰기 걸개를 다는 클래스만 maxLocals 를 미리 읽는다). */
    static boolean callsWideFieldSet(byte[] bytes) {
        ClassReader r;
        try {
            r = new ClassReader(bytes);
        } catch (RuntimeException e) {
            return false;
        }
        char[] buf = new char[r.getMaxStringLength()];
        for (int i = 1, n = r.getItemCount(); i < n; i++) {
            int off = r.getItem(i);
            if (off == 0 || bytes[off - 1] != 10 || !r.readClass(off, buf).equals("java/lang/reflect/Field")) continue;
            String name = r.readUTF8(r.getItem(r.readUnsignedShort(off + 2)), buf);
            if (name.equals("setLong") || name.equals("setDouble")) return true;
        }
        return false;
    }

    /** 메서드(이름 + 서술자, 이름을 바꾼 뒤)마다 원래 maxLocals. */
    private static Map<String, Integer> maxLocals(ClassReader reader, Remapper remapper) {
        Map<String, Integer> out = new java.util.HashMap<>();
        reader.accept(new ClassRemapper(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMaxs(int maxStack, int maxLocal) { out.put(name + descriptor, maxLocal); }
                };
            }
        }, remapper), ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return out;
    }

    /** 상수 풀에 ReflectionRewriter 가 바꾸는 메서드 참조(소유 + 이름)가 있는가(INVOKEVIRTUAL 은 반드시 그 참조를 둔다). 못 읽는 클래스는 연다(예전과 같게). */
    static boolean callsRewrittenReflection(byte[] bytes) {
        ClassReader r;
        try {
            r = new ClassReader(bytes);
        } catch (RuntimeException e) {
            return true;
        }
        char[] buf = new char[r.getMaxStringLength()];
        for (int i = 1, n = r.getItemCount(); i < n; i++) {
            int off = r.getItem(i);
            if (off == 0 || bytes[off - 1] != 10) continue;   // CONSTANT_Methodref 만(long·double 뒤 빈 칸은 0)
            Set<String> names = ReflectionRewriter.REWRITTEN_CALLS.get(r.readClass(off, buf));
            if (names != null && names.contains(r.readUTF8(r.getItem(r.readUnsignedShort(off + 2)), buf))) return true;
        }
        return false;
    }

    /**
     * 플러그인 jar 클래스의 원래(Spigot) 이름 머리. 처음 물을 때 jar 를 한 번 열어 모든 클래스 머리를 읽는다(클래스마다 jar 를 다시 열지 않게 —
     * Spigot 이름 플러그인의 모든 클래스 멤버 이름 바꾸기가 묻는다). 플러그인 클래스가 아니면 null.
     */
    static final class RawHeads {
        private final Path jar;
        private final Set<String> own;
        private volatile Map<String, NmsSymbols.ClassHead> all;

        RawHeads(Path jar, Set<String> own) {
            this.jar = jar;
            this.own = own;
        }

        NmsSymbols.ClassHead head(String internalName) {
            if (!own.contains(internalName)) return null;
            Map<String, NmsSymbols.ClassHead> m = all;
            if (m == null) {
                synchronized (this) {
                    if (all == null) all = readAll();
                    m = all;
                }
            }
            return m.getOrDefault(internalName, NmsSymbols.UNREADABLE);
        }

        private Map<String, NmsSymbols.ClassHead> readAll() {
            JarHeads parser = new JarHeads(jar, own, new Remapper() {});
            Map<String, NmsSymbols.ClassHead> out = new java.util.HashMap<>();
            try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(jar.toFile())) {
                var en = z.entries();
                while (en.hasMoreElements()) {
                    java.util.zip.ZipEntry e = en.nextElement();
                    String n = e.getName();
                    if (!n.endsWith(".class")) continue;
                    String internal = n.substring(0, n.length() - 6);
                    if (!own.contains(internal)) continue;
                    try (java.io.InputStream in = z.getInputStream(e)) { out.put(internal, parser.parse(in.readAllBytes())); }
                }
            } catch (IOException | RuntimeException ex) {
                // 못 읽으면 모두 모름(UNREADABLE) — 물려받은 멤버 이름을 바꾸지 않는다(전과 같다)
            }
            return out;
        }
    }

    /**
     * 플러그인 jar 클래스 머리(필드 리다이렉트 해석, 설계 shell-refs-and-field-redirect-2026-11-27 4.3 검토 3). jar 를 그때 열어 읽고 기억한다 —
     * 리다이렉트 이름이 맞는 필드 접근이 플러그인 클래스를 소유로 가리킬 때만 불린다. 이름은 변환과 같게 Spigot·접미사 이름을 바꾼 뒤.
     * jar 밖(libraries 라이브러리·다른 플러그인)의 클래스는 서버가 준 클래스 파일 읽기({@link ClassTransformer.ClassFiles})로 읽는다 — Paper 에서
     * 보이는 상위 클래스를 "풀 수 없음"으로 덫에 걸지 않게(PR 680 검토 필수 1). jar 를 모르면 플러그인 클래스도 그 길로만 찾는다.
     */
    static final class JarHeads {
        private final Path jar;
        private final Set<String> own;
        private final Remapper names;
        private final java.util.concurrent.ConcurrentHashMap<String, NmsSymbols.ClassHead> cache = new java.util.concurrent.ConcurrentHashMap<>();
        /** jar 밖 머리(없음은 NONE). 플러그인 하나의 로더가 주는 길이라 변환기 하나에 하나.
         *  "없음"도 기억한다 — 의존을 적은 상위 플러그인은 먼저 준비되므로 괜찮다. 의존을 적지 않은 플러그인 클래스는 준비 순서에 따라
         *  못 찾을 수 있으나 Paper 도 그때 로드에 실패하므로 동작 차이는 아니다. */
        private final java.util.concurrent.ConcurrentHashMap<String, NmsSymbols.ClassHead> outside = new java.util.concurrent.ConcurrentHashMap<>();
        private static final NmsSymbols.ClassHead NONE = new NmsSymbols.ClassHead(null, java.util.List.of(), Set.of());

        JarHeads(Path jar, Set<String> own, SpigotRemapper spigot) {
            this(jar, own, new Remapper() {
                @Override
                public String map(String internalName) {
                    return CraftNames.canonicalInternal(spigot != null ? spigot.map(internalName) : internalName);
                }
            });
        }

        /** {@code names} 로 이름을 바꿔 읽는다(바꾸지 않는 Remapper 면 jar 의 원래 이름 그대로). */
        JarHeads(Path jar, Set<String> own, Remapper names) {
            this.jar = jar;
            this.own = own;
            this.names = names;
        }

        /** 이번 변환에 쓸 머리(files 가 null 이면 jar 밖은 모름 — 풀 수 없음). */
        NmsSymbols.Heads with(ClassTransformer.ClassFiles files) {
            return new NmsSymbols.Heads() {
                @Override
                public NmsSymbols.ClassHead head(String internalName) {
                    if (jar == null || !own.contains(internalName)) return null;
                    return cache.computeIfAbsent(internalName, JarHeads.this::read);
                }

                @Override
                public NmsSymbols.ClassHead outside(String internalName) {
                    if (files == null) return null;
                    NmsSymbols.ClassHead h = outside.computeIfAbsent(internalName, n -> {
                        byte[] b;
                        try {
                            b = files.find(n);
                        } catch (RuntimeException e) {
                            return NONE;
                        }
                        return b == null ? NONE : parse(b);
                    });
                    return h == NONE ? null : h;
                }
            };
        }

        private NmsSymbols.ClassHead read(String internalName) {
            try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(jar.toFile())) {
                java.util.zip.ZipEntry e = z.getEntry(internalName + ".class");
                if (e == null) return NmsSymbols.UNREADABLE;
                try (java.io.InputStream in = z.getInputStream(e)) { return parse(in.readAllBytes()); }
            } catch (IOException | RuntimeException ex) {
                return NmsSymbols.UNREADABLE;
            }
        }

        private NmsSymbols.ClassHead parse(byte[] bytes) {
            try {
                ClassReader r = new ClassReader(bytes);
                java.util.List<String> itfs = new java.util.ArrayList<>();
                for (String i : r.getInterfaces()) itfs.add(names.mapType(i));
                Set<String> fields = new java.util.HashSet<>();
                r.accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public org.objectweb.asm.FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                        fields.add(name + ' ' + names.mapDesc(descriptor));
                        return null;
                    }
                }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                String sup = r.getSuperName();
                return new NmsSymbols.ClassHead(sup == null ? null : names.mapType(sup), java.util.List.copyOf(itfs), Set.copyOf(fields));
            } catch (RuntimeException ex) {
                return NmsSymbols.UNREADABLE;
            }
        }
    }

    /**
     * 조각이 하나라도 있는가. 클래스 바이트를 그대로 Latin-1 문자열로 보고({@link #latin1}) String.indexOf(JIT 벡터 내장)로 찾는다 — 바이트 하나가 글자 하나라
     * 결과는 바이트 비교와 같고, 실제 플러그인 100개(14만여 클래스) 기준 바이트 하나씩 훑기보다 몇 배 빠르다(문턱은 모든 클래스가 지난다).
     */
    static boolean contains(String hay, String[] needles) {
        for (String n : needles) if (hay.indexOf(n) >= 0) return true;
        return false;
    }

    static String latin1(byte[] bytes) { return new String(bytes, StandardCharsets.ISO_8859_1); }

    private static String[] concat(String[] a, String[] b) {
        String[] out = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    /** 조각: UTF-8 바이트를 Latin-1 글자로(클래스 바이트를 읽는 {@link #latin1} 과 같은 눈). */
    private static String[] utf8(String... s) {
        String[] out = new String[s.length];
        for (int i = 0; i < s.length; i++) out[i] = latin1(s[i].getBytes(StandardCharsets.UTF_8));
        return out;
    }

    /** 리플렉션·이름 읽기 호출을 다리로 돌린다. 이름은 이미 ClassRemapper 를 거친 것이다. */
    /**
     * 리플렉션 호출 바꾸기. <b>새 갈래(바꾸는 호출)를 넣을 때는 아래 목록 상수에 이름을 두고 그 상수로 판정한다</b> — 리다이렉트 문턱
     * ({@link #callsRewrittenReflection})이 {@link #REWRITTEN_CALLS} 로 열 클래스를 거르므로, 목록 밖 이름으로 판정하면 그 호출만 있는 클래스는 열리지 않는다.
     */
    private static final class ReflectionRewriter extends ClassVisitor {
        private static final String S = "Ljava/lang/String;";
        /** 알림을 다는 Field 쓰기(이름 + 서술자) — 값이 범주 1(참조·int 이하·float)인 것만. */
        private static final Set<String> FIELD_SETS = Set.of("set(Ljava/lang/Object;Ljava/lang/Object;)V", "setShort(Ljava/lang/Object;S)V",
                "setInt(Ljava/lang/Object;I)V", "setByte(Ljava/lang/Object;B)V", "setChar(Ljava/lang/Object;C)V", "setBoolean(Ljava/lang/Object;Z)V",
                "setFloat(Ljava/lang/Object;F)V");
        /** 리다이렉트 읽기 걸개를 다는 Field 읽기(이름 + 서술자). 걸개 이름은 "afterField" + 메서드 이름(첫 글자 대문자). */
        /** 리다이렉트 쓰기 걸개를 다는 Field 쓰기 중 값이 범주 2 인 것(지역 변수 한 칸에 값을 둔다). setLong 은 long·float·double 필드에 닿는다. */
        static final Set<String> FIELD_WIDE_SETS = Set.of("setLong(Ljava/lang/Object;J)V", "setDouble(Ljava/lang/Object;D)V");
        private static final Set<String> FIELD_GETS = Set.of("get(Ljava/lang/Object;)Ljava/lang/Object;", "getBoolean(Ljava/lang/Object;)Z",
                "getByte(Ljava/lang/Object;)B", "getChar(Ljava/lang/Object;)C", "getShort(Ljava/lang/Object;)S", "getInt(Ljava/lang/Object;)I",
                "getLong(Ljava/lang/Object;)J", "getFloat(Ljava/lang/Object;)F", "getDouble(Ljava/lang/Object;)D");

        /** Lookup 의 NMS 멤버 다리(이름 힌트 있는 클래스). */
        static final Set<String> LOOKUP_MEMBER_BRIDGES = Set.of("findVirtual", "findStatic", "findConstructor", "findGetter", "findSetter",
                "findStaticGetter", "findStaticSetter");
        /** 이름 힌트 없는 클래스에도 다는 Lookup 리다이렉트(이름 + 서술자). */
        static final Set<String> LOOKUP_REDIRECT_FINDS = Set.of(
                "findGetter(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/invoke/MethodHandle;",
                "findSetter(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/invoke/MethodHandle;",
                "findStaticGetter(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/invoke/MethodHandle;",
                "findStaticSetter(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/invoke/MethodHandle;");
        static final Set<String> LOOKUP_REDIRECT_HANDLES = Set.of(
                "unreflectGetter(Ljava/lang/reflect/Field;)Ljava/lang/invoke/MethodHandle;",
                "unreflectSetter(Ljava/lang/reflect/Field;)Ljava/lang/invoke/MethodHandle;",
                "findVarHandle(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/invoke/VarHandle;",
                "unreflectVarHandle(Ljava/lang/reflect/Field;)Ljava/lang/invoke/VarHandle;");
        /** Class 의 NMS 멤버 다리(이름 힌트 있는 클래스). */
        static final Set<String> CLASS_MEMBER_BRIDGES = Set.of("getDeclaredField", "getField", "getDeclaredMethod", "getMethod",
                "getDeclaredConstructor", "getConstructor");

        /**
         * 이 변환기가 바꾸는 리플렉션 호출(소유 → 메서드 이름) — 위 목록에서 만든다. 리다이렉트 문턱({@link NmsClassTransformer#callsRewrittenReflection})이
         * 이것으로 거른다. 서술자는 여기서 보지 않는다(넉넉히). findClass 는 문턱 조각에도 있지만 같은 소유라 함께 둔다.
         */
        static final java.util.Map<String, Set<String>> REWRITTEN_CALLS = java.util.Map.of(
                "java/lang/reflect/Field", names(FIELD_GETS, FIELD_SETS, FIELD_WIDE_SETS),
                "java/lang/invoke/MethodHandles$Lookup", names(Set.of("findClass"), LOOKUP_MEMBER_BRIDGES, LOOKUP_REDIRECT_FINDS, LOOKUP_REDIRECT_HANDLES),
                VARHANDLE, names(NmsVarHandles.GETS, NmsVarHandles.SETS),   // 핸들을 만든 클래스와 쓰는 클래스가 다를 수 있다
                "java/lang/Class", names(CLASS_MEMBER_BRIDGES));

        @SafeVarargs
        private static Set<String> names(Set<String>... sets) {
            Set<String> out = new java.util.HashSet<>();
            for (Set<String> set : sets) for (String m : set) out.add(m.indexOf('(') < 0 ? m : m.substring(0, m.indexOf('(')));
            return Set.copyOf(out);
        }

        static String hook(String fieldMethod) { return "afterField" + Character.toUpperCase(fieldMethod.charAt(0)) + fieldMethod.substring(1); }

        private final boolean[] changed;
        private final String plugin;
        private final boolean members;
        /** Spigot 이름 jar — Class 멤버 다리를 NMS 이름 문턱 없이 단다. */
        private final boolean classMembers;
        private final boolean names;
        /** 필드 리다이렉트가 있다 — Field.get*·set*·Lookup 필드 핸들 걸개를 NMS 이름 문턱 없이 단다(설계 4.4). */
        private final boolean redirect;
        private String self;
        private boolean canLdcClass;

        /** Field.setLong·setDouble 이 있는 클래스의 메서드별 원래 maxLocals(없으면 null — 그 호출이 없다). */
        private final Map<String, Integer> wideLocals;

        ReflectionRewriter(ClassVisitor next, boolean[] changed, String plugin, boolean members, boolean classMembers, boolean names, boolean redirect,
                Map<String, Integer> wideLocals) {
            super(Opcodes.ASM9, next);
            this.changed = changed;
            this.plugin = plugin;
            this.members = members;
            this.classMembers = classMembers;
            this.names = names;
            this.redirect = redirect;
            this.wideLocals = wideLocals;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            self = name;
            canLdcClass = (version & 0xFFFF) >= Opcodes.V1_5;   // 클래스 상수(ldc Foo.class)는 49 부터
            super.visit(version, access, name, signature, superName, interfaces);
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
            Integer spare = wideLocals == null ? null : wideLocals.get(name + descriptor);
            return mv == null ? null : new MethodVisitor(Opcodes.ASM9, mv) {
                @Override
                public void visitFieldInsn(int opcode, String owner, String fname, String desc) {
                    String renamed = opcode == Opcodes.GETSTATIC ? ApiRenames.field(owner, fname) : fname;
                    if (!renamed.equals(fname)) changed[1] = true;
                    super.visitFieldInsn(opcode, owner, renamed, desc);
                }

                /** 원래 스택 뒤에 플러그인 이름을 얹고 다리를 부른다. */
                private void bridge(String owner, String mname, String desc) {
                    super.visitLdcInsn(plugin);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, owner, mname, desc, false);
                    changed[1] = true;
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String mname, String desc, boolean itf) {
                    // 거울 쓰기 장벽(N2b-4): 참조 배열 VarHandle 쓰기 — 힌트 게이트 밖
                    String arrayDesc = opcode == Opcodes.INVOKEVIRTUAL && owner.equals(VARHANDLE) ? NmsArrays.normalize(desc) : null;
                    if (arrayDesc != null && NmsArrays.rewrites(mname, arrayDesc)) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, ARRAYS, mname, "(Ljava/lang/invoke/VarHandle;" + arrayDesc.substring(1), false);
                        Type ret = Type.getReturnType(desc);
                        if ((ret.getSort() == Type.OBJECT || ret.getSort() == Type.ARRAY) && !ret.getInternalName().equals("java/lang/Object")) {
                            super.visitTypeInsn(Opcodes.CHECKCAST, ret.getInternalName());   // NMS 원소 형 꼴: 원래 반환 형으로
                        }
                        changed[1] = true;
                        return;
                    }
                    if (redirect && opcode == Opcodes.INVOKEVIRTUAL && owner.equals(VARHANDLE) && NmsVarHandles.rewrites(mname, desc)) {
                        super.visitInvokeDynamicInsn(mname, "(Ljava/lang/invoke/VarHandle;" + desc.substring(1), VARHANDLE_SITE);
                        changed[1] = true;
                        return;
                    }
                    if (redirect && opcode == Opcodes.INVOKEVIRTUAL && owner.equals("java/lang/reflect/Field")) {
                        if (FIELD_GETS.contains(mname + desc)) {
                            if (members && mname.equals("get")) {
                                super.visitInsn(Opcodes.DUP2);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, REFLECT, "beforeFieldGet", "(Ljava/lang/reflect/Field;Ljava/lang/Object;)V", false);
                            }
                            // [f, t] → [f, t, f, t] → 원래 get → [f, t, v] → 걸개(원래 값 또는 접근자 값)
                            super.visitInsn(Opcodes.DUP2);
                            super.visitMethodInsn(opcode, owner, mname, desc, itf);
                            String ret = desc.substring(desc.indexOf(')') + 1);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, REFLECT, hook(mname), "(Ljava/lang/reflect/Field;Ljava/lang/Object;" + ret + ")" + ret, false);
                            changed[1] = true;
                            return;
                        }
                        if (FIELD_SETS.contains(mname + desc)) {
                            // [f, t, v] → [f, t, v, f, t, v] (값은 범주 1) → 원래 set → [f, t, v] → 걸개(넘긴 값 그대로 접근자로, barrier 면 예전 알림도)
                            super.visitInsn(Opcodes.DUP2_X1);
                            super.visitInsn(Opcodes.POP);
                            super.visitInsn(Opcodes.DUP2_X2);
                            super.visitInsn(Opcodes.POP);
                            super.visitInsn(Opcodes.DUP2_X1);
                            super.visitInsn(Opcodes.POP);
                            super.visitMethodInsn(opcode, owner, mname, desc, itf);
                            super.visitInsn(members ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
                            String value = desc.substring("(Ljava/lang/Object;".length(), desc.indexOf(')'));
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, REFLECT, hook(mname), "(Ljava/lang/reflect/Field;Ljava/lang/Object;" + value + "Z)V", false);
                            changed[1] = true;
                            return;
                        }
                        if (FIELD_WIDE_SETS.contains(mname + desc)) {
                            // 미리 읽은 칸 수가 없으면 변환 버그다 — 걸개 없이 지나가면 거울에만 써지고 접근자는 못 본다(조용히 틀리지 않게 던진다)
                            if (spare == null) throw new IllegalStateException("no maxLocals for " + name + descriptor + " (wide Field set needs a spare local)");
                            // 범주 2 값은 스택만으로 [f, t, v, f, t, v] 를 만들 수 없다 — 원래 maxLocals 뒤 한 칸(두 슬롯)에 잠시 둔다. 이 두 명령 사이에는 분기 대상이
                            // 없어 기존 스택 맵 프레임이 이 칸을 몰라도 검증된다(이 칸은 걸개 호출 뒤 다시 읽지 않는다)
                            boolean isLong = mname.equals("setLong");
                            int store = isLong ? Opcodes.LSTORE : Opcodes.DSTORE, load = isLong ? Opcodes.LLOAD : Opcodes.DLOAD;
                            super.visitVarInsn(store, spare);                 // [f, t]
                            super.visitInsn(Opcodes.DUP2);                    // [f, t, f, t]
                            super.visitVarInsn(load, spare);                  // [f, t, f, t, v]
                            super.visitMethodInsn(opcode, owner, mname, desc, itf);   // 원래 쓰기(플러그인 메서드에서 — 호출자 민감 검사 그대로) → [f, t]
                            super.visitVarInsn(load, spare);                  // [f, t, v]
                            super.visitInsn(members ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, REFLECT, hook(mname), "(Ljava/lang/reflect/Field;Ljava/lang/Object;" + (isLong ? "J" : "D") + "Z)V", false);
                            changed[1] = true;
                            return;
                        }
                    }
                    if (members && opcode == Opcodes.INVOKEVIRTUAL && owner.equals("java/lang/reflect/Field")) {
                        if (mname.equals("get") && desc.equals("(Ljava/lang/Object;)Ljava/lang/Object;")) {
                            super.visitInsn(Opcodes.DUP2);   // [f, t] → [f, t, f, t]
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, REFLECT, "beforeFieldGet", "(Ljava/lang/reflect/Field;Ljava/lang/Object;)V", false);
                            super.visitMethodInsn(opcode, owner, mname, desc, itf);
                            changed[1] = true;
                            return;
                        }
                        if (FIELD_SETS.contains(mname + desc)) {
                            // [f, t, v] → [f, t, f, t, v] (값은 범주 1) — 원래 set 뒤에 [f, t] 로 알린다
                            super.visitInsn(Opcodes.DUP_X2);
                            super.visitInsn(Opcodes.POP);
                            super.visitInsn(Opcodes.DUP2_X1);
                            super.visitInsn(Opcodes.DUP2_X1);
                            super.visitInsn(Opcodes.POP2);
                            super.visitMethodInsn(opcode, owner, mname, desc, itf);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, REFLECT, "afterFieldSet", "(Ljava/lang/reflect/Field;Ljava/lang/Object;)V", false);
                            changed[1] = true;
                            return;
                        }
                    }
                    if (opcode == Opcodes.INVOKESTATIC && mname.equals("values") && ApiRenames.reroutesValues(owner, desc)) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, ApiRenames.INTERNAL, "valuesMaterial", desc, false);
                        changed[1] = true;
                        return;
                    }
                    if (opcode == Opcodes.INVOKESTATIC && mname.equals("valueOf") && ApiRenames.reroutesValueOf(owner, desc)) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, ApiRenames.INTERNAL, ApiRenames.valueOfName(owner), desc, false);
                        changed[1] = true;
                        return;
                    }
                    if (opcode == Opcodes.INVOKESTATIC && mname.equals("getByName") && ApiRenames.reroutesGetByName(owner, desc)) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, ApiRenames.INTERNAL, ApiRenames.getByNameName(owner), desc, false);
                        changed[1] = true;
                        return;
                    }
                    if (opcode == Opcodes.INVOKESTATIC && owner.equals("java/lang/Class") && mname.equals("forName")) {
                        if (desc.equals("(Ljava/lang/String;)Ljava/lang/Class;") && canLdcClass) {
                            super.visitLdcInsn(Type.getObjectType(self));
                            bridge(BRIDGE, "forName", "(Ljava/lang/String;Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Class;");
                            return;
                        }
                        if (desc.equals("(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;")) {
                            bridge(BRIDGE, "forName", "(Ljava/lang/String;ZLjava/lang/ClassLoader;Ljava/lang/String;)Ljava/lang/Class;");
                            return;
                        }
                    }
                    if (opcode == Opcodes.INVOKEVIRTUAL && mname.equals("loadClass") && desc.equals("(Ljava/lang/String;)Ljava/lang/Class;")
                            && (owner.equals("java/lang/ClassLoader") || owner.equals("java/net/URLClassLoader") || owner.equals("java/security/SecureClassLoader"))) {
                        bridge(BRIDGE, "loadClass", "(Ljava/lang/ClassLoader;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/Class;");
                        return;
                    }
                    if (opcode == Opcodes.INVOKEVIRTUAL && owner.equals("java/lang/invoke/MethodHandles$Lookup")) {
                        String lk = "Ljava/lang/invoke/MethodHandles$Lookup;";
                        if (mname.equals("findClass") && desc.equals("(Ljava/lang/String;)Ljava/lang/Class;")) {
                            bridge(BRIDGE, "findClass", "(" + lk + S + S + ")Ljava/lang/Class;");
                            return;
                        }
                        if (members && desc.startsWith("(Ljava/lang/Class;") && LOOKUP_MEMBER_BRIDGES.contains(mname)) {
                            bridge(REFLECT, mname, "(" + lk + desc.substring(1, desc.indexOf(')')) + S + desc.substring(desc.indexOf(')')));
                            return;
                        }
                        if (redirect && LOOKUP_REDIRECT_FINDS.contains(mname + desc)) {
                            // NMS 이름 힌트가 없는 클래스(범용 리플렉션 도우미): 리다이렉트와 Spigot 이름 되돌리기만
                            bridge(REFLECT, mname.equals("findGetter") ? "redirectFindGetter" : mname.equals("findSetter") ? "redirectFindSetter" : mname,
                                    "(" + lk + desc.substring(1, desc.indexOf(')')) + S + desc.substring(desc.indexOf(')')));
                            return;
                        }
                        if (redirect && LOOKUP_REDIRECT_HANDLES.contains(mname + desc)) {
                            bridge(REFLECT, mname, "(" + lk + desc.substring(1, desc.indexOf(')')) + S + desc.substring(desc.indexOf(')')));
                            return;
                        }
                    }
                    if (opcode == Opcodes.INVOKEVIRTUAL && owner.equals("java/lang/Class")) {
                        if ((members || classMembers) && CLASS_MEMBER_BRIDGES.contains(mname)) {
                            bridge(REFLECT, mname, "(Ljava/lang/Class;" + desc.substring(1, desc.indexOf(')')) + S + desc.substring(desc.indexOf(')')));
                            return;
                        }
                        if (names && desc.equals("()Ljava/lang/String;") && (mname.equals("getName") || mname.equals("getPackageName"))) {
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, REFLECT, mname.equals("getName") ? "versionedName" : "versionedPackageName",
                                    "(Ljava/lang/Class;)Ljava/lang/String;", false);
                            changed[1] = true;
                            return;
                        }
                    }
                    if (names && opcode == Opcodes.INVOKEVIRTUAL && owner.equals("java/lang/Package") && mname.equals("getName") && desc.equals("()Ljava/lang/String;")) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, REFLECT, "versionedPackage", "(Ljava/lang/Package;)Ljava/lang/String;", false);
                        changed[1] = true;
                        return;
                    }
                    super.visitMethodInsn(opcode, owner, mname, desc, itf);
                }
            };
        }
    }
}
