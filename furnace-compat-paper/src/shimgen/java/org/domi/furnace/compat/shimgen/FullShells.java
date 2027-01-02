// T-260: 전체 껍데기 생성기. Paper 1.21.1 의 내부 클래스(net.minecraft·CraftBukkit 7,139개 + Paper 서버 전용 내부 클래스) 가운데
// 호환 계층에 아직 없는 것 전부를 "모양만" 바이트코드로 만든다. 입력은 개발자·CI 캐시의 서명표(커밋·배포 금지)와 이미 컴파일된 호환 계층 클래스다.
//
// 만드는 것(클래스마다, 서명표 그대로)
//  - 선언: 접근·final·abstract·종류(클래스·인터페이스·열거형·레코드·애노테이션)·상위·인터페이스·제네릭 서명·안쪽 클래스 관계.
//  - 멤버 전부(private 포함): 추상 메서드는 추상 그대로, 나머지 메서드·생성자는 던지는 몸통(NmsShell.unsupported — 계측 + UnsupportedNmsCall).
//    상수 필드(ConstantValue)는 값 그대로, 열거형 상수는 진짜 상수(이름·서수·values()·valueOf 는 바닐라와 같다), 나머지 필드는 선언만.
//  - 동작이 없는 멤버에는 보이지 않는 표지(@NmsShellMember)를 단다 → NmsSymbols 가 "없음"으로 보고 플러그인 호출 자리에 덫을 건다(기존 방침).
// 만들지 않는 것: 호환 계층에 이미 있는 클래스(손 shim·명세 생성·패킷 생성), 상위 형식이 없거나 final 인 손 shim 위에 서야 하는 클래스(보고서에 이유).
// 바닐라·Paper 의 몸통은 읽지도 옮기지도 않는다(서명표에 몸통이 없다). 결과물은 커밋하지 않는다.
package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.domi.furnace.tools.extract.FillTable;
import org.domi.furnace.tools.extract.SigTable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

public final class FullShells {
    /** 동작 없는 멤버 표지(보이지 않는 애노테이션 — 리플렉션의 getAnnotations 에는 안 나온다). */
    public static final String SHELL_MEMBER = "Lorg/domi/furnace/compat/nms/NmsShellMember;";
    static final String SHELL_HELPER = "org/domi/furnace/compat/nms/NmsShell";
    /** 껍데기를 만드는 이름공간. 7,139 = 앞 둘(Paper 감사 기준, 2026-11-17). */
    static final List<String> NMS_PREFIXES = List.of("net/minecraft/", "org/bukkit/craftbukkit/");
    /**
     * Paper 서버 전용 내부 클래스(paper-api 에 없는 것만). moonrise 청크 시스템(ca/spottedleaf)과 Alternate Current 레드스톤(alternate/current)도
     * 모양을 만든다 — NMS 껍데기의 멤버 서술자가 이 형식을 가리켜, 없으면 플러그인이 NMS 클래스에 getDeclaredMethods 만 불러도
     * NoClassDefFoundError 가 난다(Adventure platform 의 MinecraftReflection, packetevents 등, 2026-12-21 실측).
     */
    static final List<String> PAPER_INTERNAL_PREFIXES = List.of("io/papermc/", "com/destroystokyo/", "ca/spottedleaf/", "alternate/current/");
    /** Paper 내부 패치 인터페이스(moonrise 청크·추적) — Furnace 서버가 구현하지 않는다. NMS 껍데기의 상속 목록에서 뺀다(ShimLock 과 같은 규칙). 몸통이 부르는 것만 {@link InternalInterfaces} 가 되돌린다. */
    static final String DROPPED_SUPER_PREFIX = "ca/spottedleaf/";

    /**
     * 껍데기의 상속 목록에 남기는 인터페이스. 내부 인터페이스가 다른 내부 인터페이스를 늘린 것(1.21.4 의 PlatformHooks → ChunkSystemHooks)은 남긴다 —
     * 빼면 옮겨 온 몸통이 앞의 것으로 부르는 뒤의 메서드를 찾지 못한다.
     */
    static List<String> keptInterfaces(String n, SigTable.Cls c) {
        boolean internal = n.startsWith(DROPPED_SUPER_PREFIX) && isInterface(c.access());
        List<String> out = new ArrayList<>();
        for (String i : c.interfaces()) if (internal || !i.startsWith(DROPPED_SUPER_PREFIX)) out.add(i);
        return out;
    }

    /** 범위 종류(보고용). API = paper-api 의 클래스 가운데 호환 계층이 아직 재구현하지 않은 것(CraftBukkit 이 그것을 구현하므로 함께 필요하다). */
    enum Scope { NMS, MOJANG, PAPER_INTERNAL, API }

    final SigTable paper;
    final SigTable vanilla;
    final SigTable api;
    final Set<String> apiClasses;
    final Existing existing;
    /** T-262: 채움 표(없으면 null — 껍데기는 전부 던지는 몸통). */
    FillTable fillTable;
    /** T-262: 채우기 계획. */
    Fills fills = new Fills();
    /** T-263: 연결 줄(없으면 빈 것 — 껍데기는 그대로). */
    Links links = new Links();
    /**
     * 엔티티 데이터 설계 D3: 칸 번호표({@code entity_data/ids-<판>.txt} 의 A 줄) "클래스 이진 이름 지문" → 값 종류(BYTE 등). 비어 있으면 칸 필드를 채우지 않는다.
     * 정적 {@code EntityDataAccessor} 필드는 표에 줄이 있고 shim {@code EntityDataSerializers} 에 그 값 종류 상수가 있을 때만
     * {@code NmsEntityData.accessor(소유 클래스, "이름")} 으로 초기화한다 — 클래스 초기화가 실패할 일이 없는 것만(필드 하나가 터지면 클래스 전체가 죽는다).
     * 이름은 생성 때 서명표에서 오고 커밋하지 않는다.
     */
    Map<String, String> dataSlots = Map.of();
    private Set<String> shimSerializers;
    /** 지금 만드는 클래스의 초기화가 던지는가(그러면 연결하지 않는다 — 부를 수 없다). */
    private boolean curTrap;
    /** T-264 P4: 변환 가족 W/U(CraftBukkit 레지스트리 값 변환 정적 메서드의 진짜 몸통). */
    final CraftConversions conversions;

    /** 범위 안 클래스 → 종류. */
    final Map<String, Scope> scope = new TreeMap<>();
    /** 만들 클래스. */
    final Set<String> shells = new TreeSet<>();
    /** 못 만든 클래스 → 이유. */
    final Map<String, String> skipped = new TreeMap<>();
    /** 만들었지만 모양을 조금 바꾼 것(이유별 목록). */
    final Map<String, List<String>> deviations = new TreeMap<>();
    /** 클래스 → {껍데기 멤버 수, 채운 멤버 수}(기준선용). */
    final Map<String, int[]> classStats = new TreeMap<>();
    int shellMembers;
    int liveMembers;
    /** NMS 밖 범위에서 값 없는 필드가 있어 클래스 초기화가 던지는 껍데기 수. */
    int initTrapped;

    FullShells(SigTable paper, SigTable vanilla, SigTable api, Existing existing) {
        this.paper = paper;
        this.vanilla = vanilla;
        this.api = api;
        this.apiClasses = api.classes().keySet();
        this.existing = existing;
        this.conversions = new CraftConversions(paper);
    }

    /**
     * args: 출력 클래스 폴더, 보고서 파일, 지문 파일(커밋된 것), 지문 쓰기(true/false), 이미 있는 클래스 경로(경로 구분자로 여럿 — 폴더·jar),
     * Paper 서버 서명표, 바닐라 서명표, paper-api 서명표, 바닐라 라이브러리 jar 폴더(vanilla-extract 캐시의 work/libs — DFU·brigadier·Guava·netty 등,
     * Paper 처럼 서버 라이브러리로 실행 때 있다), [선택] 합칠 클래스 폴더(호환 jar 자신의 클래스 폴더, 경로 구분자로 여럿 — T-261: 그 안의 범위 클래스에
     * 빠진 멤버를 껍데기 멤버로 덧붙여 같은 이름으로 함께 낸다).
     */
    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        Path report = Path.of(args[1]);
        Path baselinePath = args.length > 10 && !args[10].equals("-") ? Path.of(args[10]) : null;
        Path areasPath = args.length > 11 && !args[11].equals("-") ? Path.of(args[11]) : null;
        boolean writeBaseline = args.length > 12 && Boolean.parseBoolean(args[12]);
        FullShells g = prepare(args);
        Map<String, byte[]> classes = g.generate();
        ShellMerge merge = g.mergeFromArgs(args, classes);
        g.checkLinks(merge);
        List<String> refProblems = pendingRefs(Path.of(args[2]), ShellRefChecks.check(g, classes));
        if (!refProblems.isEmpty() && g.copies != null) g.copies.report(new StringBuilder(), report.toAbsolutePath().getParent());   // 왜 던지는지 body-copies-*.tsv 로 거슬러 본다
        if (!refProblems.isEmpty()) throw new IllegalStateException("shell ref checks failed (docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md 2.4):\n" + String.join("\n", refProblems));
        List<String> mirrorProblems = RedirectFieldChecks.check(classes, n -> superOf(n, classes, g.existing), g.existing.redirects());
        if (!mirrorProblems.isEmpty()) throw new IllegalStateException("shell jar reads field redirect mirrors (docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md 4.2-5):\n"
                + String.join("\n", mirrorProblems));
        main2(g, classes, merge, out, report, baselinePath, areasPath, writeBaseline);
    }

    /**
     * 새 판을 올리는 동안만 있는 미룬 목록({@code shell-refs-pending-<판>.txt}, 지문 파일 옆): 검사에 걸린 줄 가운데 목록에 적힌 것은 알리기만 한다.
     * 목록은 줄기만 한다 — 이제 안 걸리는 줄이 남아 있으면 실패한다. 파일이 없으면 걸린 줄을 모두 돌려준다(공개하는 판). 첫 기동 묶음에는 판 없이 {@code shell-refs-pending.txt} 로 실린다.
     */
    static List<String> pendingRefs(Path fingerprint, List<String> problems) throws IOException {
        Path file = fingerprint.resolveSibling(fingerprint.getFileName().toString().replace("full-shells", "shell-refs-pending").replaceFirst("\\.fp$", ".txt"));
        if (!java.nio.file.Files.isRegularFile(file)) return problems;
        java.util.Set<String> pending = new java.util.TreeSet<>();
        for (String l : java.nio.file.Files.readAllLines(file)) if (!l.isBlank() && !l.startsWith("#")) pending.add(l.strip());
        List<String> out = new java.util.ArrayList<>();
        for (String p : problems) {
            // 걸린 줄의 끝(": " 뒤)이 멤버다 — 문장이 바뀌어도 목록은 그대로 쓴다
            String member = p.substring(p.lastIndexOf(": ") + 2);
            if (pending.contains(member)) System.out.println("[full-shells] pending shell ref: " + p);
            else out.add(p);
        }
        for (String m : pending) if (problems.stream().noneMatch(p -> p.endsWith(": " + m))) out.add(file.getFileName() + ": no longer a problem - remove the line: " + m);
        return out;
    }

    /** 실행 때 로더가 보는 상위: 껍데기 jar 에 든 것(합친 사본 포함)이 먼저, 그다음 호환 클래스·라이브러리·JDK. 모르면 null. */
    static String superOf(String n, Map<String, byte[]> classes, Existing existing) {
        byte[] b = classes.get(n);
        if (b != null) return new ClassReader(b).getSuperName();
        Existing.Info i = existing.info(n);
        return i == null ? null : i.superName();
    }

    /** main 의 인자로 서명표·채움·연결·칸 번호표를 읽고 지문을 검사한 생성기(아직 generate 전). T-263 추론 도구(LinkInfer)도 같은 인자로 쓴다. */
    static FullShells prepare(String[] args) throws IOException {
        Path fp = Path.of(args[2]);
        boolean writeFp = Boolean.parseBoolean(args[3]);
        List<Path> existingRoots = new ArrayList<>();
        for (String p : args[4].split(java.io.File.pathSeparator)) if (!p.isBlank()) existingRoots.add(Path.of(p));
        Path paperTable = Path.of(args[5]);
        Path vanillaTable = Path.of(args[6]);
        Path apiTable = Path.of(args[7]);
        Path libsDir = Path.of(args[8]);
        Path fillPath = args.length > 9 && !args[9].isBlank() && !args[9].equals("-") ? Path.of(args[9]) : null;
        Path paperFillPath = args.length > 13 && !args[13].equals("-") ? Path.of(args[13]) : null;
        Path fillFp = args.length > 14 && !args[14].equals("-") ? Path.of(args[14]) : null;
        for (Path f : new Path[]{fillPath, paperFillPath}) {
            if (f != null && !Files.isRegularFile(f)) throw new IllegalStateException("fill table missing: " + f + " - run tools/compat/sig-tables.sh");
        }
        // 채움은 바닐라 표와 Paper 표에서 줄이 같은 것만 — 한쪽만 있으면 채우지 않고 알린다(Paper 가 바꾼 클래스를 바닐라 값으로 채우면 안 된다)
        if ((fillPath == null) != (paperFillPath == null)) {
            if (fillFp != null && Files.isRegularFile(fillFp)) {
                throw new IllegalStateException("the committed fill fingerprint " + fillFp + " needs both fill tables (vanilla and Paper) in the cache - run tools/compat/sig-tables.sh with the Paper tables");
            }
            System.out.println("[full-shells] only one of the vanilla/Paper fill tables is present - building without fills (run tools/compat/sig-tables.sh with the Paper tables)");
            fillPath = null;
            paperFillPath = null;
        }
        if (!Files.isDirectory(libsDir)) throw new IllegalStateException("vanilla library folder missing: " + libsDir + " - run tools/compat/sig-tables.sh");
        existingRoots.add(libsDir);
        for (Path t : List.of(paperTable, vanillaTable, apiTable)) {
            if (!Files.isRegularFile(t)) {
                throw new IllegalStateException("signature table missing: " + t + " - run tools/compat/sig-tables.sh (needs Mojang and Paper hosts),"
                        + " or build without the full shells with -PnoFullShells=true");
            }
        }
        String fingerprint = fingerprint(paperTable, vanillaTable, apiTable);
        if (writeFp) {
            Files.writeString(fp, fingerprint, StandardCharsets.UTF_8);
            System.out.println("[full-shells] wrote " + fp);
        } else {
            String want = Files.isRegularFile(fp) ? Files.readString(fp, StandardCharsets.UTF_8).replace("\r\n", "\n") : "";
            if (!want.equals(fingerprint)) {
                throw new IllegalStateException("signature tables differ from the committed fingerprint " + fp + ":\n--- committed\n" + want + "--- now\n" + fingerprint
                        + "If the tables were rebuilt on purpose (new format or version), rerun with -PfullShellsFpWrite=true and commit the file.");
            }
        }
        SigTable paper = SigTable.read(paperTable);
        SigTable vanilla = SigTable.read(vanillaTable);
        Map<String, byte[]> whole = WholeClasses.read(System.getProperty(BodyCopies.PAPER_JAR_PROP, ""));
        Existing existing = new Existing(existingRoots);
        whole.keySet().removeIf(existing::has);   // 손으로 쓴 클래스가 먼저다
        existing.whole.putAll(whole);
        FullShells g = new FullShells(paper, vanilla, SigTable.read(apiTable), existing);
        if (fillPath != null) {
            g.fillTable = FillTable.read(fillPath).intersect(FillTable.read(paperFillPath));
            if (fillFp != null) checkFillFingerprint(fillPath, paperFillPath, fillFp, writeFp);
        }
        if (args.length > 16 && !args[16].isBlank() && !args[16].equals("-")) g.links = Links.read(args[16]);   // 연결 폴더(들) — 경로 구분자로 이식 연결 폴더가 뒤에 붙는다
        // 엔티티 데이터 D3: 칸 번호표(서버 리소스) — 정적 EntityDataAccessor 필드 초기화
        if (args.length > 17 && !args[17].isBlank() && !args[17].equals("-")) g.dataSlots = readDataSlots(Path.of(args[17]));
        return g;
    }

    /** T-261 합치기(인자 15 가 있으면): 합친 클래스를 classes 에 더하고 합치기를 돌려준다. 없으면 null. */
    ShellMerge mergeFromArgs(String[] args, Map<String, byte[]> classes) throws IOException {
        ShellMerge merge = null;
        if (args.length > 15 && !args[15].isBlank()) {
            Set<String> overlay = new HashSet<>();
            for (String p : args[15].split(java.io.File.pathSeparator)) if (!p.isBlank()) overlay.addAll(Existing.classesIn(Path.of(p)));
            merge = mergeWith(overlay, classes);
        }
        // 몸통 복사(12-05 완화): 껍데기·합치기가 끝난 세계에서 Paper 몸통으로 채울 수 있는 던지는 메서드를 채운다(설정 없으면 안 함)
        copies = BodyCopies.apply(this, classes);
        if (copies != null) {
            System.out.println("[full-shells] " + copies.summary());
            System.out.println("[full-shells] " + copies.ctorFillSummary());
            // 생성자 필드 채우기로 손 shim 에 생긴 필드는 "Paper 에 있으나 아직 없음" 색인에서 뺀다
            if (merge != null) merge.instanceFields.removeIf(l -> copies.ctorFilledFields.contains(l.substring(0, l.lastIndexOf('\t'))));
        }
        // Paper 추상 되돌리기(12-06): 닿지 않음이 증명된 던지는 몸통을 Paper 처럼 추상 선언으로
        abstracts = AbstractRestore.apply(this, classes);
        System.out.println("[full-shells] " + abstracts.summary());
        // 묶인 보기 메서드(2026-12-16): 몸통(복사든 던지는 것이든) 앞에 "묶였으면 서버로" 머리
        System.out.println("[full-shells] " + BoundCalls.apply(classes, existing.boundCalls()));
        BoundCalls.slots(classes);
        // 옮겨 온 몸통이 부르는 Paper 내부 인터페이스를 상속 목록에 되돌린다(2026-12-23)
        internalInterfaces = InternalInterfaces.apply(classes, existing::bytesOf, n -> {
            SigTable.Cls c = paper.classes().get(n);
            return c == null ? null : c.interfaces();
        });
        System.out.println("[full-shells] Paper-internal interfaces restored: " + internalInterfaces);
        System.out.println("[full-shells] " + FieldOrder.apply(classes, System.getProperty(BodyCopies.PAPER_JAR_PROP, "")));
        List<String> stale = staleViewHooks(classes);
        if (!stale.isEmpty()) throw new IllegalStateException("furnaceView$ hooks that match no Paper method (renamed or reshaped in this version):\n" + String.join("\n", stale));
        List<String> gone = WholeClasses.missing(existing.whole, n -> classes.containsKey(n) ? classes.get(n) : existing.bytesOf(n));
        if (!gone.isEmpty()) throw new IllegalStateException("packages carried whole (WholeClasses) use members missing from the shim world:\n" + String.join("\n", gone));
        classes.putAll(existing.whole);
        System.out.println("[full-shells] classes carried whole: " + existing.whole.size());
        return merge;
    }

    /** 서버 창 보기 손 메서드({@code furnaceView$이름}) 가운데 같은 이름·서술자의 Paper 메서드가 없는 것 — 아무도 부르지 않아 창이 조용히 던지는 껍데기로 남는다. */
    private List<String> staleViewHooks(Map<String, byte[]> classes) {
        List<String> out = new ArrayList<>();
        for (var e : classes.entrySet()) {
            if (!e.getKey().startsWith("net/minecraft/world/inventory/")) continue;
            new ClassReader(e.getValue()).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
                    if (name.startsWith(ServerViewMenus.VIEW_HOOK)) {
                        String real = name.substring(ServerViewMenus.VIEW_HOOK.length());
                        if (paper.members(e.getKey()).stream().noneMatch(m -> m.kind() == 'M' && m.name().equals(real) && m.desc().equals(desc))) out.add(e.getKey() + "#" + real + desc);
                    }
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return out;
    }

    /** 클래스 → 상속 목록에 되돌린 Paper 내부 인터페이스. */
    Map<String, List<String>> internalInterfaces = Map.of();

    /** 몸통 복사 결과(안 돌았으면 null). */
    BodyCopies copies;

    /** Paper 추상 되돌리기 결과(합치기 전이면 null). */
    AbstractRestore abstracts;

    /** 합칠 대상 클래스들(호환 클래스 폴더의 것)로 합치고 결과를 classes 에 더한다. 껍데기 참조 틀은 합치지 않는다 — 껍데기를 그대로 만든다. */
    ShellMerge mergeWith(Set<String> overlay, Map<String, byte[]> classes) {
        Set<String> o = new HashSet<>(overlay);
        o.removeAll(existing.refs());
        ShellMerge merge = new ShellMerge(this, o, classes);
        classes.putAll(merge.merge());
        return merge;
    }

    private static void main2(FullShells g, Map<String, byte[]> classes, ShellMerge merge, Path out, Path report, Path baselinePath, Path areasPath,
            boolean writeBaseline) throws IOException {
        System.out.println("[full-shells] entity data slot fields: " + g.dataSlotsFilled + " in shells, " + (merge == null ? 0 : merge.dataSlots) + " merged into hand shims");
        if (g.fills != null) {
            System.out.println("[full-shells] shape table fields (T-263 S5): planned " + g.fills.shapeCount + ", merged into hand shims " + (merge == null ? 0 : merge.shapeTableFields) + ", not filled " + g.fills.shapeSkips);
        }
        deleteTree(out);
        for (Map.Entry<String, byte[]> e : classes.entrySet()) {
            Path p = out.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        if (merge != null) {
            write(out.resolve(ShellMerge.INSTANCE_FIELDS), String.join("\n", merge.instanceFields) + "\n");
            List<String> merged = new ArrayList<>();
            for (String n : classes.keySet()) if (!g.shells.contains(n) && !g.existing.whole.containsKey(n)) merged.add(n);
            write(out.resolve(ShellMerge.MERGED), String.join("\n", merged) + "\n");
            write(out.resolve(ShellMerge.REPLACED_STUBS), String.join("\n", merge.replacedStubs) + "\n");
            write(out.resolve(VALUE_BODIES), String.join("\n", g.valueFilled) + "\n");
        }
        if (g.copies != null) write(out.resolve(BodyCopies.INDEX), g.copies.index());
        CraftRoles roles = new CraftRoles(g);
        write(out.resolve(CraftRoles.PATH), roles.build(merge == null ? Set.of() : merge.bridges, g.conversions.converted));
        System.out.println("[full-shells] " + roles.summary());
        Files.createDirectories(report.toAbsolutePath().getParent());
        StringBuilder rep = new StringBuilder(g.report());
        if (merge != null) merge.report(rep);
        if (g.copies != null) g.copies.report(rep, report.toAbsolutePath().getParent());
        if (g.abstracts != null) g.abstracts.report(rep);
        g.conversions.report(rep);
        Files.writeString(report, rep.toString(), StandardCharsets.UTF_8);
        System.out.println("[full-shells] " + g.summary());
        if (baselinePath != null && areasPath != null && g.fillTable != null) {
            Map<String, String> files = g.baseline(Files.readAllLines(areasPath, StandardCharsets.UTF_8));
            if (writeBaseline) {
                deleteTree(baselinePath);
                Files.createDirectories(baselinePath);
                for (var e : files.entrySet()) Files.writeString(baselinePath.resolve(e.getKey()), e.getValue(), StandardCharsets.UTF_8);
                System.out.println("[full-shells] wrote " + baselinePath);
            } else {
                checkBaseline(baselinePath, files);
            }
        }
        if (merge != null) System.out.println("[full-shells] " + merge.summary());
        System.out.println("[full-shells] " + g.conversions.summary());
    }

    /** 채움 표 지문(바닐라 표·Paper 표). 서명표 지문과 따로 둬서 추출기만 바꾸는 PR 이 서명표 지문을 건드리지 않게 한다. */
    static void checkFillFingerprint(Path vanillaFill, Path paperFill, Path fp, boolean write) throws IOException {
        String now = "# T-262 fill tables: sha256 of the fill tables (vanilla jar and Paper server jar) - no names\nfill " + sha256(vanillaFill) + "\nfill-paper " + sha256(paperFill) + "\n";
        if (write) {
            Files.writeString(fp, now, StandardCharsets.UTF_8);
            System.out.println("[full-shells] wrote " + fp);
            return;
        }
        String want = Files.isRegularFile(fp) ? Files.readString(fp, StandardCharsets.UTF_8).replace("\r\n", "\n") : "";
        if (!want.equals(now)) {
            throw new IllegalStateException("fill tables differ from the committed fingerprint " + fp + ":\n--- committed\n" + want + "--- now\n" + now
                    + "If the extractor changed on purpose, rerun with -PfullShellsFpWrite=true on a computer with the Paper tables and commit the file.");
        }
    }

    /**
     * 기준선 검사(되돌아감만 실패): 커밋된 영역 파일의 클래스(해시)마다 지금 채운 수가 줄었으면 실패한다. 늘었거나 손 shim 이 생겨
     * 껍데기에서 빠진 클래스(지금 없음)는 괜찮다 — 정확한 다시 쓰기는 {@code -PfullShellsBaselineWrite=true}(Paper 표가 있는 곳)에서 몰아서 한다.
     */
    static void checkBaseline(Path dir, Map<String, String> current) throws IOException {
        if (!Files.isDirectory(dir)) throw new IllegalStateException("fill baseline folder missing: " + dir + " - run once with -PfullShellsBaselineWrite=true and commit it");
        Map<String, Integer> now = new HashMap<>();
        for (String c : current.values()) for (String l : c.split("\n")) if (l.startsWith("c\t")) {
            String[] f = l.split("\t");
            now.put(f[1], Integer.parseInt(f[3]));
        }
        List<String> regress = new ArrayList<>();
        int improved = 0;
        int dropped = 0;
        try (var s = Files.list(dir)) {
            for (Path p : s.filter(x -> x.toString().endsWith(".txt")).sorted().toList()) {
                for (String l : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                    if (!l.startsWith("c\t")) continue;
                    String[] f = l.split("\t");
                    Integer cur = now.get(f[1]);
                    int was = Integer.parseInt(f[3]);
                    if (cur == null) dropped++;
                    else if (cur < was) regress.add(p.getFileName() + " " + f[1] + " filled " + was + " -> " + cur);
                    else if (cur > was) improved++;
                }
            }
        }
        System.out.println("[full-shells] fill baseline: improved=" + improved + " droppedFromShells=" + dropped + " regressed=" + regress.size());
        if (!regress.isEmpty()) {
            throw new IllegalStateException("fewer members are filled than the committed fill baseline " + dir + " (a fill got lost):\n" + String.join("\n", regress.subList(0, Math.min(30, regress.size()))));
        }
    }

    private static void write(Path p, String text) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, text, StandardCharsets.UTF_8);
    }

    /** 지문: 서명표 두 개의 sha256(이름 원문 없이 커밋한다). 표가 바뀌면 껍데기의 바탕이 바뀐 것이다. */
    static String fingerprint(Path paperTable, Path vanillaTable, Path apiTable) throws IOException {
        return "# T-260 full shells: sha256 of the signature tables the shells are built from (no names - the tables are never committed)\n"
                + "paper-server " + sha256(paperTable) + "\n"
                + "vanilla " + sha256(vanillaTable) + "\n"
                + "paper-api " + sha256(apiTable) + "\n";
    }

    static String sha256(Path p) throws IOException {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            // gzip 은 시각 0·같은 입력 같은 바이트(SigTable.write)지만, 압축기 차이를 피하려고 풀린 글로 잰다
            try (InputStream in = new java.util.zip.GZIPInputStream(Files.newInputStream(p))) {
                byte[] buf = new byte[1 << 16];
                for (int n; (n = in.read(buf)) > 0; ) d.update(buf, 0, n);
            }
            return HexFormat.of().formatHex(d.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ───────────────────────── 범위 ─────────────────────────

    /** 범위를 정하고 만들 클래스를 고른다. */
    void select() {
        for (String n : paper.classes().keySet()) {
            Scope s = null;
            if (startsWithAny(n, NMS_PREFIXES)) s = Scope.NMS;
            else if (BodyCopies.PAPER_PURE.contains(n)) s = Scope.NMS;   // NMS 가 상속하는 Paper 순수 계산 클래스 — 초기화 덫 없이 몸통 복사(BodyCopies.PAPER_PURE)
            else if (n.startsWith("com/mojang/") && vanilla.classes().containsKey(n)) s = Scope.MOJANG;   // 바닐라 jar 의 com/mojang(수학 등) — 라이브러리는 뺀다
            else if (startsWithAny(n, PAPER_INTERNAL_PREFIXES) && !apiClasses.contains(n)) s = Scope.PAPER_INTERNAL;
            if (s != null) scope.put(n, s);
        }
        for (String n : api.classes().keySet()) scope.putIfAbsent(n, Scope.API);
        for (String n : scope.keySet()) if (!existing.has(n)) shells.add(n);
        // 상위 형식 검사 — 고칠 수 없는 것은 빼고(그 하위도), 이유를 남긴다
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String n : List.copyOf(shells)) {
                String why = blocker(n);
                if (why != null) {
                    shells.remove(n);
                    skipped.put(n, why);
                    changed = true;
                }
            }
        }
    }

    /** 이 클래스의 선언이 있는 표(API 범위는 paper-api, 나머지는 Paper 서버). */
    SigTable table(String n) { return scope.get(n) == Scope.API ? api : paper; }

    SigTable.Cls decl(String n) { return table(n).classes().get(n); }

    /** 이 클래스를 만들 수 없는 이유(없으면 null). */
    String blocker(String n) {
        SigTable.Cls c = decl(n);
        List<String> supers = new ArrayList<>();
        if (c.superName() != null) supers.add(c.superName());
        supers.addAll(keptInterfaces(n, c));
        for (String s : supers) {
            boolean wantInterface = !s.equals(c.superName());
            if (shells.contains(s)) {
                SigTable.Cls sc = decl(s);
                if (isInterface(sc.access()) != wantInterface) return "supertype kind differs: " + s;
                if (!wantInterface && (sc.access() & Opcodes.ACC_FINAL) != 0) return "final superclass: " + s;
                continue;
            }
            if (skipped.containsKey(s)) return "supertype not generated: " + s;
            Existing.Info info = existing.info(s);
            if (info == null) return "supertype not in compat, the vanilla libraries or the JDK: " + s;
            if (info.isInterface() != wantInterface) return "supertype kind differs from the hand shim: " + s + (info.isInterface() ? " (interface)" : " (class)");
            if (!wantInterface && info.isFinal()) return "hand shim superclass is final (vanilla/Paper: not final): " + s;
        }
        // 바깥 클래스가 있어야 안쪽 클래스의 모양(InnerClasses)이 맞는다 — 바깥이 없으면 안쪽도 만들지 않는다
        int d = n.lastIndexOf('$');
        if (d > 0) {
            String outer = n.substring(0, d);
            if (skipped.containsKey(outer)) return "outer class not generated: " + outer;
            if (!shells.contains(outer) && !existing.has(outer) && scope.containsKey(outer)) return "outer class missing: " + outer;
        }
        return null;
    }

    // ───────────────────────── 생성 ─────────────────────────

    Map<String, byte[]> generate() {
        select();
        if (fillTable != null) {
            fills = Fills.plan(this, fillTable);
            fills.planStaticReads(this, fillTable);   // 정적 필드 반환(G0 R)은 계획이 선 뒤 살아 있는 필드만
        }
        if (!links.lines.isEmpty() || !links.problems.isEmpty()) {
            links.resolve(new LinkWorld(this));
            links.indexStaticFields(links.lineClasses());
        }
        Map<String, byte[]> out = new TreeMap<>();
        Map<String, List<String>> nested = new HashMap<>();
        for (String n : shells) {
            int d = n.lastIndexOf('$');
            if (d > 0) nested.computeIfAbsent(n.substring(0, d), k -> new ArrayList<>()).add(n);
        }
        for (String n : shells) out.put(n, shell(n, nested.getOrDefault(n, List.of())));
        return out;
    }

    byte[] shell(String n, List<String> nestedShells) {
        SigTable.Cls c = decl(n);
        SigTable t = table(n);
        boolean isEnum = (c.access() & Opcodes.ACC_ENUM) != 0 && !isInterface(c.access());
        boolean isRecord = (c.access() & 0x10000) != 0;   // ASM 의 ACC_RECORD(서명표가 ASM 접근 값을 그대로 적는다)
        int access = c.access() & 0xFFFF;                 // ACC_RECORD·ACC_DEPRECATED 같은 ASM 전용 비트는 클래스 파일 플래그가 아니다
        List<String> enumConstants = isEnum ? enumOrder(n) : List.of();
        Fills.ClassFill cf = fills.of(n);
        if (isEnum && (access & Opcodes.ACC_ABSTRACT) != 0) {
            // 상수별 몸통이 있는 열거형: 상수의 실제 클래스(익명 하위)를 선언만으로는 짝지을 수 없다 → 클래스의 abstract 만 떼고 상수를 이 클래스로 만든다
            access &= ~Opcodes.ACC_ABSTRACT;
            deviation("abstract enum made concrete (constants are instances of the enum class itself, not of their anonymous bodies)", n);
        }
        int shellBefore = shellMembers;
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        List<String> itfs = keptInterfaces(n, c);
        if (itfs.size() != c.interfaces().size()) deviation("Paper-internal ca/spottedleaf interfaces dropped", n);
        String sig = c.signature();
        if (sig != null && itfs.size() != c.interfaces().size() && sig.contains("L" + DROPPED_SUPER_PREFIX)) sig = null;   // 위에서 뺀 인터페이스를 서명이 가리키면 서명을 버린다(서술자는 같다)
        cw.visit(Opcodes.V21, access, n, sig, c.superName(), itfs.toArray(String[]::new));
        // 안쪽 클래스 관계: 자기 자신(안쪽이면)과 만들어지는 안쪽 클래스들
        // 바깥 클래스가 손으로 쓴 shim 이면 그쪽 InnerClasses 에 이 클래스가 없다 — 한쪽만 적으면 리플렉션이 IncompatibleClassChangeError 를 던지므로 적지 않는다
        boolean outerHand = n.indexOf('$') > 0 && existing.has(n.substring(0, n.lastIndexOf('$')));
        // 단 바깥이 생성 shim 이고 그 소스 안에 껍데기 참조 틀로 이 클래스가 있었으면 바깥이 InnerClasses·NestMembers 에 적었다 — 같이 적는다(검사 1 이 맞춰 본다)
        boolean[] listed = outerHand && existing.refs().contains(n) ? ShellRefChecks.outerLists(existing, n) : new boolean[]{false, false};
        if ((!outerHand || listed[0]) && (c.innerAccess() >= 0 || n.indexOf('$') > 0)) innerClass(cw, n);
        if (listed[1]) cw.visitNestHost(n.substring(0, n.lastIndexOf('$')));
        for (String inner : nestedShells) innerClass(cw, inner);
        if (n.indexOf('$') > 0 && isAnonymousOrLocal(n)) cw.visitOuterClass(n.substring(0, n.lastIndexOf('$')), null, null);
        // 클래스 표지: 껍데기임(없는 이벤트 처리기 건너뛰기 등), NMS 밖 범위에 값 없는 필드가 있으면 초기화 덫 표시(Class.forName 다리가 "없음"으로 바꿈)
        boolean trapInit = !judgedPerMember(n) && hasShellField(n, t, isEnum, cf);
        org.objectweb.asm.AnnotationVisitor ca = cw.visitAnnotation(SHELL_MEMBER, false);
        if (trapInit) ca.visit("initTrap", Boolean.TRUE);
        ca.visitEnd();
        if (isRecord) {
            for (String rc : recordComponents(n)) {
                int k = rc.indexOf(':');
                cw.visitRecordComponent(rc.substring(0, k), rc.substring(k + 1), null).visitEnd();
            }
        }
        Set<String> finals = isInterface(access) ? Set.of() : existing.finalMethodsAbove(c.superName(), this);
        boolean madeConcrete = isEnum && (c.access() & Opcodes.ACC_ABSTRACT) != 0;
        // NMS·Paper 내부 밖 범위(Bukkit API·Mojang)는 연결기 덫이 필드 참조를 보지 않는다(플러그인 클래스를 다 바꾸지 않으려고 NMS 이름이 든 클래스만 변환).
        // 값 없는 필드가 있으면 클래스 초기화에서 던진다 — 필드가 조용히 null/0 을 주지 않게, 예전의 "클래스 없음"처럼 크게 실패하고 계측에 센다.
        if (trapInit) initTrapped++;
        curTrap = trapInit;
        int linkedBefore = links.linkedMembers;
        String enumCtor = null;
        Set<String> declared = new HashSet<>();
        for (SigTable.Member m : t.members(n)) {
            if (m.kind() == 'F') field(cw, n, m, isEnum, cf);
            else {
                if (finals.contains(m.name() + m.desc())) {
                    deviation("method left out: a hand shim superclass declares it final", n + "#" + m.name() + m.desc());
                    continue;
                }
                if (isEnum && m.name().equals("<init>") && enumCtor == null && m.desc().startsWith("(Ljava/lang/String;I")) enumCtor = m.desc();
                method(cw, n, m, isEnum, access, madeConcrete, cf);
                declared.add(m.name() + m.desc());
            }
        }
        // 구체로 바꾼 추상 열거형: 상수 몸통에만 있던 인터페이스 구현도 던지는 몸통으로(AbstractMethodError 대신 같은 오류·계측)
        if (madeConcrete) for (String[] im : abstractInterfaceMethods(c, declared)) shellBody(cw, n, Opcodes.ACC_PUBLIC, im[0], im[1], null);
        if (isEnum) enumSupport(cw, n, enumConstants, enumCtor, trapInit, cf);
        else if (trapInit) initTrap(cw, n);
        else if (cf != null && (!cf.statics.isEmpty() || !cf.shapes.isEmpty()) || !dataSlotFields(n).isEmpty()) staticClinit(cw, n, cf);
        cw.visitEnd();
        int filledN = cf == null || trapInit ? 0 : cf.ctors.size() + cf.getters.size() + cf.statics.size() + cf.shapes.size() + cf.objectMethods.size() + cf.values.size() + (cf.enumConsts == null ? 0 : cf.enumConsts.size());
        filledN += links.linkedMembers - linkedBefore;
        if (!trapInit) filledN += dataSlotFields(n).size();
        classStats.put(n, new int[]{shellMembers - shellBefore, filledN});
        return cw.toByteArray();
    }

    private void innerClass(ClassWriter cw, String inner) {
        SigTable.Cls ic = decl(inner);
        int d = inner.lastIndexOf('$');
        String simple = inner.substring(d + 1);
        boolean anonOrLocal = isAnonymousOrLocal(inner);
        String innerName = anonOrLocal ? stripDigits(simple) : simple;
        if (innerName != null && innerName.isEmpty()) innerName = null;
        int ia = ic.innerAccess() >= 0 ? ic.innerAccess() : ic.access() & 0xFFFF;
        cw.visitInnerClass(inner, anonOrLocal ? null : inner.substring(0, d), innerName, ia & 0xFFFF);
    }

    static boolean isAnonymousOrLocal(String n) {
        String simple = n.substring(n.lastIndexOf('$') + 1);
        return !simple.isEmpty() && Character.isDigit(simple.charAt(0));
    }

    private static String stripDigits(String s) {
        int i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
        return s.substring(i);
    }

    private void field(ClassWriter cw, String owner, SigTable.Member m, boolean isEnum, Fills.ClassFill cf) {
        Object value = null;
        if ((m.access() & (Opcodes.ACC_STATIC | Opcodes.ACC_FINAL)) == (Opcodes.ACC_STATIC | Opcodes.ACC_FINAL)) value = constant(owner, m.name());
        boolean enumConstant = isEnum && (m.access() & Opcodes.ACC_ENUM) != 0;
        FieldVisitor fv = cw.visitField(m.access() & 0xFFFF, m.name(), m.desc(), m.signature(), value);
        boolean filled = cf != null && cf.liveFields.contains(m.name()) || dataSlotField(owner, m);
        if (value == null && !enumConstant && !filled) {
            fv.visitAnnotation(SHELL_MEMBER, false).visitEnd();
            shellMembers++;
        } else {
            liveMembers++;
        }
        fv.visitEnd();
    }

    /** 서버 엔티티의 가상 호출로 보내는 메서드인가({@link ServerVirtuals}). */
    boolean serverVirtual(String owner, String key) {
        return ServerVirtuals.is(owner, key, c -> {
            SigTable.Cls d = decl(c);
            return d == null ? null : d.superName();
        });
    }

    private void method(ClassWriter cw, String owner, SigTable.Member m, boolean isEnum, int classAccess, boolean madeConcrete, Fills.ClassFill cf) {
        int acc = m.access() & 0xFFFF & ~Opcodes.ACC_NATIVE;
        if (madeConcrete && (acc & Opcodes.ACC_ABSTRACT) != 0) {
            // 상수가 이 클래스의 진짜 객체이므로 추상 메서드가 실제로 불린다 — 추상으로 두면 AbstractMethodError(덫·계측 없음).
            // 연결 줄이 있으면 상수별 동작을 그 대상이 준다(예: AxisCycle)
            if (!curTrap && links.lineFor(owner, m.name() + m.desc()) != null) {
                MethodVisitor lv = cw.visitMethod(acc & ~Opcodes.ACC_ABSTRACT, m.name(), m.desc(), m.signature(), null);
                if (!links.emit(lv, owner, acc & ~Opcodes.ACC_ABSTRACT, m.name(), m.desc())) {
                    throw new IllegalStateException("link line could not be planned for an abstract enum method: " + owner + "#" + m.name() + m.desc());
                }
                liveMembers++;
                return;
            }
            shellBody(cw, owner, acc & ~Opcodes.ACC_ABSTRACT, m.name(), m.desc(), m.signature());
            return;
        }
        boolean isAbstract = (acc & Opcodes.ACC_ABSTRACT) != 0;
        boolean enumHelper = isEnum && (acc & Opcodes.ACC_STATIC) != 0
                && (m.name().equals("values") && m.desc().equals("()[L" + owner + ";")
                    || m.name().equals("valueOf") && m.desc().equals("(Ljava/lang/String;)L" + owner + ";"));
        if (enumHelper) return;   // enumSupport 가 진짜 몸통으로 쓴다
        MethodVisitor mv = cw.visitMethod(acc, m.name(), m.desc(), m.signature(), null);
        if (isAbstract) {
            liveMembers++;   // 추상 선언은 모양 그대로 — 해석은 바닐라와 같다
            mv.visitEnd();
            return;
        }
        if (serverVirtual(owner, m.name() + m.desc())) {
            ServerVirtuals.body(mv, owner, m.name() + m.desc());
            liveMembers++;
            return;
        }
        CraftConversions.Conv conv = conversions.match(owner, m);
        if (conv != null) {
            CraftConversions.body(mv, owner, m, conv);
            liveMembers++;
            return;
        }
        if (cf != null && filledBody(cw, mv, owner, m, cf)) {
            liveMembers++;
            return;
        }
        if (!curTrap && links.emit(mv, owner, acc, m.name(), m.desc())) {
            liveMembers++;
            return;
        }
        mv.visitAnnotation(SHELL_MEMBER, false).visitEnd();
        shellMembers++;
        mv.visitCode();
        if (isEnum && m.name().equals("<init>") && m.desc().startsWith("(Ljava/lang/String;I")) {
            // 열거형 생성자: 상수를 만들 때만 쓰인다(플러그인은 열거형 생성자를 부를 수 없다) — Enum(String,int) 로 이름·서수만 넣는다
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitVarInsn(Opcodes.ALOAD, 1);
            mv.visitVarInsn(Opcodes.ILOAD, 2);
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, decl(owner).superName(), "<init>", "(Ljava/lang/String;I)V", false);
            mv.visitInsn(Opcodes.RETURN);
        } else {
            mv.visitLdcInsn(owner.replace('/', '.') + "#" + m.name() + m.desc());
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, SHELL_HELPER, "unsupported", "(Ljava/lang/String;)Ljava/lang/RuntimeException;", false);
            mv.visitInsn(Opcodes.ATHROW);
        }
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    /** 열거형: 상수 만들기(<clinit>), values(), valueOf(String). 바닐라와 같은 이름·서수·순서. */
    private void enumSupport(ClassWriter cw, String n, List<String> constants, String ctor, boolean trapInit, Fills.ClassFill cf) {
        String desc = "L" + n + ";";
        String arr = "[" + desc;
        if (ctor == null && !constants.isEmpty()) throw new IllegalStateException("enum without a (String,int...) constructor in the table: " + n);
        cw.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_SYNTHETIC, "$VALUES", arr, null, null).visitEnd();
        MethodVisitor ci;
        if (trapInit) {
            initTrap(cw, n);   // 상수를 만들지 않는다(뒤 코드는 닿지 않음 — 프레임 없이 쓰려고 아예 내지 않는다)
            ci = null;
        } else {
            ci = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        }
        if (ci != null) enumConstants(ci, n, constants, ctor, desc, arr, cf);
        enumHelpers(cw, n, constants, desc, arr);
    }

    private void enumConstants(MethodVisitor ci, String n, List<String> constants, String ctor, String desc, String arr, Fills.ClassFill cf) {
        ci.visitCode();
        for (int i = 0; i < constants.size(); i++) {
            ci.visitTypeInsn(Opcodes.NEW, n);
            ci.visitInsn(Opcodes.DUP);
            ci.visitLdcInsn(constants.get(i));
            ci.visitLdcInsn(i);
            if (cf != null && cf.enumConsts != null) {
                // 채운 열거형: 바닐라 정적 초기화가 넘기던 리터럴 인자 그대로(값만 — 코드는 안 옮긴다)
                FillTable.EnumConst ec = cf.enumConsts.get(i);
                for (FillTable.Val v : ec.args()) push(ci, v);
                ci.visitMethodInsn(Opcodes.INVOKESPECIAL, n, "<init>", ec.ctorDesc(), false);
            } else {
                Type[] args = ctor == null ? new Type[0] : Type.getArgumentTypes(ctor);
                for (int a = 2; a < args.length; a++) zero(ci, args[a]);
                ci.visitMethodInsn(Opcodes.INVOKESPECIAL, n, "<init>", ctor, false);
            }
            ci.visitFieldInsn(Opcodes.PUTSTATIC, n, constants.get(i), desc);
        }
        ci.visitLdcInsn(constants.size());
        ci.visitTypeInsn(Opcodes.ANEWARRAY, n);
        for (int i = 0; i < constants.size(); i++) {
            ci.visitInsn(Opcodes.DUP);
            ci.visitLdcInsn(i);
            ci.visitFieldInsn(Opcodes.GETSTATIC, n, constants.get(i), desc);
            ci.visitInsn(Opcodes.AASTORE);
        }
        ci.visitFieldInsn(Opcodes.PUTSTATIC, n, "$VALUES", arr);
        if (cf != null) putStatics(ci, n, cf);
        putDataSlots(ci, n);
        ci.visitInsn(Opcodes.RETURN);
        ci.visitMaxs(0, 0);
        ci.visitEnd();
    }

    private void enumHelpers(ClassWriter cw, String n, List<String> constants, String desc, String arr) {
        MethodVisitor v = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "values", "()" + arr, null, null);
        v.visitCode();
        v.visitFieldInsn(Opcodes.GETSTATIC, n, "$VALUES", arr);
        v.visitMethodInsn(Opcodes.INVOKEVIRTUAL, arr, "clone", "()Ljava/lang/Object;", false);
        v.visitTypeInsn(Opcodes.CHECKCAST, arr);
        v.visitInsn(Opcodes.ARETURN);
        v.visitMaxs(0, 0);
        v.visitEnd();
        MethodVisitor vo = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "valueOf", "(Ljava/lang/String;)" + desc, null, null);
        vo.visitCode();
        vo.visitLdcInsn(Type.getObjectType(n));
        vo.visitVarInsn(Opcodes.ALOAD, 0);
        vo.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Enum", "valueOf", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;", false);
        vo.visitTypeInsn(Opcodes.CHECKCAST, n);
        vo.visitInsn(Opcodes.ARETURN);
        vo.visitMaxs(0, 0);
        vo.visitEnd();
        liveMembers += 2 + constants.size();
    }


    // ───────────────────────── 채운 몸통(T-262) ─────────────────────────

    /** 채운 멤버면 표지 없는 진짜 몸통을 쓰고 true. mv 는 이미 열린 메서드(방문 시작 전). */
    private boolean filledBody(ClassWriter cw, MethodVisitor mv, String owner, SigTable.Member m, Fills.ClassFill cf) {
        String key = m.name() + m.desc();
        if (m.name().equals("<init>")) {
            FillTable.Ctor c = cf.ctors.get(m.desc());
            if (c == null) return false;
            mv.visitCode();
            Map<Integer, Type> slots = new HashMap<>();
            int slot = 1;
            for (Type at : Type.getArgumentTypes(m.desc())) {
                slots.put(slot, at);
                slot += at.getSize();
            }
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            Type[] sat = Type.getArgumentTypes(c.superDesc());
            for (int i = 0; i < c.superArgs().size(); i++) pushOrLoad(mv, c.superArgs().get(i), sat[i], slots);
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, c.superOwner(), "<init>", c.superDesc(), false);
            for (FillTable.Step s : c.steps()) {
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                pushOrLoad(mv, s.value(), Type.getType(s.desc()), slots);
                mv.visitFieldInsn(Opcodes.PUTFIELD, owner, s.field(), s.desc());
            }
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
            return true;
        }
        FillTable.Getter g = cf.getters.get(key);
        if (g != null) {
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitFieldInsn(Opcodes.GETFIELD, owner, g.field(), g.fieldDesc());
            mv.visitInsn(Type.getReturnType(m.desc()).getOpcode(Opcodes.IRETURN));
            mv.visitMaxs(0, 0);
            mv.visitEnd();
            return true;
        }
        FillTable.Method vm = cf.values.get(key);
        if (vm != null) {
            valueBody(mv, m, vm);
            valueFilled.add(owner + "#" + key);
            return true;
        }
        String om = switch (key) {
            case "toString()Ljava/lang/String;" -> "toString";
            case "hashCode()I" -> "hashCode";
            case "equals(Ljava/lang/Object;)Z" -> "equals";
            default -> null;
        };
        if (om != null && cf.objectMethods.contains(om)) {
            mv.visitCode();
            recordMethod(mv, owner, om);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
            return true;
        }
        return false;
    }

    /** 짧은 값 몸통을 쓴 멤버(소유자#이름+서술자) — 껍데기 jar 에 목록으로 넣어 FillParityTest 가 손 shim 에 더한 것까지 대조한다. */
    final Set<String> valueFilled = new java.util.TreeSet<>();
    static final String VALUE_BODIES = "META-INF/furnace/full-shells/value-bodies.txt";

    /** 짧은 값 몸통(T-263 G0): 빈 void · 리터럴 · 인자(this) · 정적 필드를 돌려준다. */
    static void valueBody(MethodVisitor mv, SigTable.Member m, FillTable.Method vm) {
        Type rt = Type.getReturnType(m.desc());
        mv.visitCode();
        switch (vm.kind()) {
            case 'E' -> { }
            case 'K' -> pushOrLoad(mv, FillTable.Val.decode(vm.value()), rt, Map.of());
            case 'A' -> {
                int slot = Integer.parseInt(vm.value().substring(2));
                Type at = Type.getObjectType("java/lang/Object");   // this
                int s = vm.isStatic() ? 0 : 1;
                for (Type t : Type.getArgumentTypes(m.desc())) {
                    if (s == slot) at = t;
                    s += t.getSize();
                }
                mv.visitVarInsn(at.getOpcode(Opcodes.ILOAD), slot);
            }
            case 'R' -> {
                int dot = vm.value().indexOf('.'), colon = vm.value().indexOf(':', dot);
                mv.visitFieldInsn(Opcodes.GETSTATIC, vm.value().substring(0, dot), vm.value().substring(dot + 1, colon), vm.value().substring(colon + 1));
            }
            default -> throw new IllegalStateException("value body kind " + vm.kind());
        }
        mv.visitInsn(rt.getOpcode(Opcodes.IRETURN));
        // 크기를 직접 적는다 — 합치기(ShellMerge)의 ClassWriter 는 크기를 계산하지 않는다
        int locals = (vm.isStatic() ? 0 : 1) + (Type.getArgumentsAndReturnSizes(m.desc()) >> 2) - 1;
        mv.visitMaxs(rt.getSize(), locals);
        mv.visitEnd();
    }

    /** javac 가 레코드에 쓰는 것과 같은 ObjectMethods 부트스트랩(성분 이름 목록 + 필드 읽기 핸들). */
    private void recordMethod(MethodVisitor mv, String owner, String name) {
        List<String> comps = recordComponents(owner);
        StringBuilder names = new StringBuilder();
        Object[] bsmArgs = new Object[2 + comps.size()];
        bsmArgs[0] = Type.getObjectType(owner);
        for (int i = 0; i < comps.size(); i++) {
            int k = comps.get(i).indexOf(':');
            String cn = comps.get(i).substring(0, k);
            if (i > 0) names.append(';');
            names.append(cn);
            bsmArgs[2 + i] = new org.objectweb.asm.Handle(Opcodes.H_GETFIELD, owner, cn, comps.get(i).substring(k + 1), false);
        }
        bsmArgs[1] = names.toString();
        org.objectweb.asm.Handle bsm = new org.objectweb.asm.Handle(Opcodes.H_INVOKESTATIC, "java/lang/runtime/ObjectMethods", "bootstrap",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/TypeDescriptor;Ljava/lang/Class;Ljava/lang/String;[Ljava/lang/invoke/MethodHandle;)Ljava/lang/Object;", false);
        String self = "L" + owner + ";";
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        switch (name) {
            case "toString" -> {
                mv.visitInvokeDynamicInsn("toString", "(" + self + ")Ljava/lang/String;", bsm, bsmArgs);
                mv.visitInsn(Opcodes.ARETURN);
            }
            case "hashCode" -> {
                mv.visitInvokeDynamicInsn("hashCode", "(" + self + ")I", bsm, bsmArgs);
                mv.visitInsn(Opcodes.IRETURN);
            }
            default -> {
                mv.visitVarInsn(Opcodes.ALOAD, 1);
                mv.visitInvokeDynamicInsn("equals", "(" + self + "Ljava/lang/Object;)Z", bsm, bsmArgs);
                mv.visitInsn(Opcodes.IRETURN);
            }
        }
    }

    private static void pushOrLoad(MethodVisitor mv, FillTable.Val v, Type want, Map<Integer, Type> slots) {
        if (v.isParam()) {
            int slot = (Integer) v.value();
            mv.visitVarInsn(slots.get(slot).getOpcode(Opcodes.ILOAD), slot);
        } else {
            push(mv, v);
        }
    }

    static void push(MethodVisitor mv, FillTable.Val v) {
        switch (v.kind()) {
            case 'n' -> mv.visitInsn(Opcodes.ACONST_NULL);
            default -> mv.visitLdcInsn(v.value());
        }
    }

    /** 정적 리터럴 대입(열거형이 아닌 클래스의 정적 초기화). */
    private void staticClinit(ClassWriter cw, String n, Fills.ClassFill cf) {
        MethodVisitor ci = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        ci.visitCode();
        if (cf != null) putStatics(ci, n, cf);
        putDataSlots(ci, n);
        ci.visitInsn(Opcodes.RETURN);
        ci.visitMaxs(0, 0);
        ci.visitEnd();
    }

    static final String DATA_ACCESSOR_DESC = "Lnet/minecraft/network/syncher/EntityDataAccessor;";

    /** 엔티티 데이터 칸 필드인가(D3): 껍데기 클래스의 정적 EntityDataAccessor 필드 + 칸 번호표에 줄 + shim 에 값 종류 상수. */
    boolean dataSlotField(String owner, SigTable.Member m) {
        if (m.kind() != 'F' || (m.access() & Opcodes.ACC_STATIC) == 0 || !m.desc().equals(DATA_ACCESSOR_DESC)) return false;
        // 껍데기 클래스, 또는 합치기(ShellMerge)가 빠진 정적 필드를 더하는 NMS 범위의 손 shim
        if (!shells.contains(owner) && !(existing.has(owner) && scope.get(owner) == Scope.NMS)) return false;
        String kind = dataSlots.get(owner.replace('/', '.') + " " + Links.fingerprint(owner, m.name()).substring(1));
        return kind != null && shimSerializers().contains(kind);
    }

    /** 그 클래스의 칸 필드 이름(서명표 순). */
    List<String> dataSlotFields(String n) {
        if (dataSlots.isEmpty() || !shells.contains(n)) return List.of();
        List<String> out = new ArrayList<>();
        for (SigTable.Member m : table(n).members(n)) if (dataSlotField(n, m)) out.add(m.name());
        return out;
    }

    /** shim EntityDataSerializers 의 정적 필드 이름(값 종류 상수) — 이미 있는 호환 계층 클래스에서 읽는다. */
    private Set<String> shimSerializers() {
        if (shimSerializers != null) return shimSerializers;
        Set<String> out = new HashSet<>();
        byte[] b = existing.bytesOf("net/minecraft/network/syncher/EntityDataSerializers");
        if (b != null) {
            new org.objectweb.asm.ClassReader(b).accept(new org.objectweb.asm.ClassVisitor(Opcodes.ASM9) {
                @Override
                public FieldVisitor visitField(int access, String name, String desc, String sig, Object v) {
                    if ((access & Opcodes.ACC_STATIC) != 0 && desc.equals("Lnet/minecraft/network/syncher/EntityDataSerializer;")) out.add(name);
                    return null;
                }
            }, org.objectweb.asm.ClassReader.SKIP_CODE);
        }
        return shimSerializers = out;
    }

    /** 칸 필드 = NmsEntityData.accessor(이 클래스, "이름"). */
    private void putDataSlots(MethodVisitor ci, String n) {
        for (String f : dataSlotFields(n)) {
            putDataSlot(ci, n, f);
            dataSlotsFilled++;
        }
    }

    /** 칸 필드 하나: 스택 2칸, 지역 변수 없음(합치기가 손 shim 의 정적 초기화 앞에 끼울 때도 같은 코드). */
    static void putDataSlot(MethodVisitor ci, String n, String f) {
        ci.visitLdcInsn(Type.getObjectType(n));
        ci.visitLdcInsn(f);
        ci.visitMethodInsn(Opcodes.INVOKESTATIC, "org/domi/furnace/compat/nms/NmsEntityData", "accessor", "(Ljava/lang/Class;Ljava/lang/String;)" + DATA_ACCESSOR_DESC, false);
        ci.visitFieldInsn(Opcodes.PUTSTATIC, n, f, DATA_ACCESSOR_DESC);
    }

    /** 칸 번호표 A 줄 읽기: "A 클래스 지문 번호 종류" → "클래스 지문" → 종류. */
    static Map<String, String> readDataSlots(Path p) throws IOException {
        Map<String, String> out = new HashMap<>();
        for (String l : Files.readAllLines(p, java.nio.charset.StandardCharsets.UTF_8)) {
            String[] f = l.trim().split(" ");
            if (f.length == 5 && f[0].equals("A")) out.put(f[1] + " " + f[2], f[4]);
        }
        return out;
    }

    int dataSlotsFilled;

    private static void putStatics(MethodVisitor ci, String n, Fills.ClassFill cf) {
        for (FillTable.Static s : cf.statics.values()) {
            push(ci, s.value());
            ci.visitFieldInsn(Opcodes.PUTSTATIC, n, s.field(), s.desc());
        }
        for (FillTable.Shape x : cf.shapes.values()) ShapeValue.parse(x.value()).emitPut(ci, n, x.field(), x.desc());   // T-263 S5
    }

    /** 표지 달린 던지는 몸통 하나. */
    private void shellBody(ClassWriter cw, String owner, int acc, String name, String desc, String signature) {
        MethodVisitor mv = cw.visitMethod(acc, name, desc, signature, null);
        mv.visitAnnotation(SHELL_MEMBER, false).visitEnd();
        shellMembers++;
        mv.visitCode();
        mv.visitLdcInsn(owner.replace('/', '.') + "#" + name + desc);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, SHELL_HELPER, "unsupported", "(Ljava/lang/String;)Ljava/lang/RuntimeException;", false);
        mv.visitInsn(Opcodes.ATHROW);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    /** 클래스 초기화에서 던진다: {@code NmsShell.unsupportedClass("소유")} — Error 라 JVM 이 싸지 않고 첫 번부터 NoClassDefFoundError 로 낸다. */
    private void initTrap(ClassWriter cw, String n) {
        MethodVisitor ci = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        ci.visitCode();
        ci.visitLdcInsn(n.replace('/', '.'));
        ci.visitMethodInsn(Opcodes.INVOKESTATIC, SHELL_HELPER, "unsupportedClass", "(Ljava/lang/String;)Ljava/lang/Error;", false);
        ci.visitInsn(Opcodes.ATHROW);
        ci.visitMaxs(0, 0);
        ci.visitEnd();
    }

    /** 값 없는(표지가 붙을) 필드가 있나 — 상수 값 필드·열거형 상수는 진짜 값이 있다. */
    /**
     * 바닐라 jar 의 Mojang 수학(Transformation, 24·48 가지 돌림 묶음 OctahedralGroup·SymmetricGroup3)은 서버·월드에 닿지 않는 순수 계산이라, 값 없는 필드가 있어도 클래스 초기화를 막지 않는다
     * (정적 값은 Paper 정적 초기화 조각이 채우고, 못 채우는 멤버는 BodyCopies 가 멤버 단위로 막는다). 2026-12-22: Transformation 하나가 12개 몸통을 막고 있었다.
     */
    static boolean pureMath(String n) {
        return n.equals("com/mojang/math/Transformation") || n.equals("com/mojang/math/MatrixUtil") || n.equals("com/mojang/math/GivensParameters")
                || n.equals("com/mojang/math/OctahedralGroup") || n.equals("com/mojang/math/SymmetricGroup3")
                || n.equals("com/mojang/math/Axis") || n.equals("com/mojang/math/Divisor");
    }

    /**
     * 값 없는 필드를 클래스 초기화 덫 대신 멤버 단위로 막는 클래스인가. 그 필드를 만지는 몸통은 BodyCopies 가 막고, 플러그인이 바로 읽는 자리는 연결기(NmsSymbols#linkJudged),
     * 리플렉션은 NmsReflect 가 던진다. Paper 내부도 2026-12-27 부터(클래스 하나에 값 없는 필드가 하나만 있어도 멀쩡한 메서드까지 모두 던졌다: 1.20.1 에서 약 1,400개).
     */
    private boolean judgedPerMember(String n) {
        Scope s = scope.get(n);
        return s == Scope.NMS || s == Scope.PAPER_INTERNAL || pureMath(n);
    }

    /** 이 껍데기의 클래스 초기화가 던지는가(멤버 단위로 막지 않는 범위 + 값 없는 필드). shell() 과 같은 판단. */
    boolean initTraps(String n) {
        if (!shells.contains(n) || judgedPerMember(n)) return false;
        SigTable.Cls c = decl(n);
        boolean isEnum = (c.access() & Opcodes.ACC_ENUM) != 0 && !isInterface(c.access());
        return hasShellField(n, table(n), isEnum, fills.of(n));
    }

    /** T-263: 연결 줄 검사 — 어긴 줄·쓰이지 않은 줄(낡은 줄)이 있으면 멈춘다. 생성·합치기가 끝난 뒤 부른다. */
    void checkLinks(ShellMerge merge) {
        if (links.lines.isEmpty() && links.problems.isEmpty()) return;
        List<String> bad = new ArrayList<>(links.problems);
        int handPort = links.consumeHandPortCalls(existing::has, existing::bytesOf);
        if (handPort > 0) System.out.println("[full-shells] links: " + handPort + " port lines used by hand shim bodies");
        bad.addAll(links.unconsumed(ln -> {
            String c = ln.cls();
            if (shells.contains(c)) {
                if (initTraps(c)) return "the class init throws (fields without a value outside the NMS scope)";
                return "the member already has behaviour (T-262 fill) or is not a shell";
            }
            if (skipped.containsKey(c)) return "the class is not generated (" + skipped.get(c) + ")";
            if (existing.has(c)) return merge == null ? "the class is a hand shim and merging is off"
                    : "the hand shim (or its supertypes) already has the member, or merging left it out (a hand body for a port line must call its stub)";
            return "the class is not in scope";
        }));
        if (!bad.isEmpty()) {
            throw new IllegalStateException("links: " + bad.size() + " problem(s) - fix or delete the lines:\n" + String.join("\n", bad.subList(0, Math.min(50, bad.size()))));
        }
        System.out.println("[full-shells] links: " + links.linkedMembers + " linked members from " + links.lines.size() + " lines");
    }

    private boolean hasShellField(String n, SigTable t, boolean isEnum, Fills.ClassFill cf) {
        for (SigTable.Member m : t.members(n)) {
            if (m.kind() != 'F') continue;
            if (cf != null && cf.liveFields.contains(m.name())) continue;
            if (dataSlotField(n, m)) continue;
            if (isEnum && (m.access() & Opcodes.ACC_ENUM) != 0) continue;
            boolean sf = (m.access() & (Opcodes.ACC_STATIC | Opcodes.ACC_FINAL)) == (Opcodes.ACC_STATIC | Opcodes.ACC_FINAL);
            if (sf && constant(n, m.name()) != null) continue;
            return true;
        }
        return false;
    }

    /** 이 클래스가 (상위 인터페이스까지) 구현해야 하나 선언하지 않은 추상 인스턴스 메서드(이름, 서술자). 서명표에 있는 인터페이스만 본다. */
    private List<String[]> abstractInterfaceMethods(SigTable.Cls c, Set<String> declared) {
        Map<String, String[]> out = new java.util.LinkedHashMap<>();
        Set<String> concrete = new HashSet<>();
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>(c.interfaces());
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String i = todo.poll();
            if (!seen.add(i)) continue;
            SigTable it = paper.classes().containsKey(i) ? paper : api.classes().containsKey(i) ? api : null;
            if (it == null) continue;
            for (SigTable.Member m : it.members(i)) {
                if (m.kind() != 'M' || (m.access() & Opcodes.ACC_STATIC) != 0 || m.name().startsWith("<")) continue;
                String k = m.name() + m.desc();
                if ((m.access() & Opcodes.ACC_ABSTRACT) != 0) out.putIfAbsent(k, new String[]{m.name(), m.desc()});
                else concrete.add(k);   // 기본 메서드
            }
            todo.addAll(it.classes().get(i).interfaces());
        }
        List<String[]> r = new ArrayList<>();
        for (var e : out.entrySet()) if (!declared.contains(e.getKey()) && !concrete.contains(e.getKey()) && !OBJECT_METHODS.contains(e.getKey())) r.add(e.getValue());
        return r;
    }

    private static final Set<String> OBJECT_METHODS = Set.of("equals(Ljava/lang/Object;)Z", "hashCode()I", "toString()Ljava/lang/String;",
            "compareTo(Ljava/lang/Object;)I", "name()Ljava/lang/String;", "ordinal()I", "getDeclaringClass()Ljava/lang/Class;");

    private static void zero(MethodVisitor mv, Type t) {
        switch (t.getSort()) {
            case Type.LONG -> mv.visitInsn(Opcodes.LCONST_0);
            case Type.FLOAT -> mv.visitInsn(Opcodes.FCONST_0);
            case Type.DOUBLE -> mv.visitInsn(Opcodes.DCONST_0);
            case Type.OBJECT, Type.ARRAY -> mv.visitInsn(Opcodes.ACONST_NULL);
            default -> mv.visitInsn(Opcodes.ICONST_0);
        }
    }

    List<String> enumOrder(String n) {
        List<String> e = table(n).enumConstants(n);
        if (e.isEmpty()) e = vanilla.enumConstants(n);
        if (e.isEmpty()) {
            // 형식 1 표이거나 상수 없는 열거형: 선언 순서를 모르면 만들지 않는다(서수가 틀리면 안 된다)
            boolean any = false;
            for (SigTable.Member m : table(n).members(n)) if (m.kind() == 'F' && (m.access() & Opcodes.ACC_ENUM) != 0) any = true;
            if (any) throw new IllegalStateException("no enum constant order for " + n + " - rebuild the signature tables (format 2) with tools/compat/sig-tables.sh");
        }
        return e;
    }

    List<String> recordComponents(String n) {
        List<String> r = table(n).recordComponents(n);
        return r.isEmpty() ? vanilla.recordComponents(n) : r;
    }

    Object constant(String owner, String name) {
        Object v = table(owner).constantValue(owner, name);
        return v != null ? v : vanilla.constantValue(owner, name);
    }

    void deviationPublic(String why, String what) { deviation(why, what); }

    private void deviation(String why, String what) {
        deviations.computeIfAbsent(why, k -> new ArrayList<>()).add(what);
    }

    // ───────────────────────── 보고 ─────────────────────────

    String summary() {
        Map<Scope, int[]> by = counts();
        StringBuilder sb = new StringBuilder();
        for (Scope s : Scope.values()) {
            int[] c = by.get(s);
            sb.append(s).append(": ").append(c[0]).append(" in scope, ").append(c[1]).append(" already in compat, ").append(c[2]).append(" generated, ")
                    .append(c[3]).append(" skipped; ");
        }
        sb.append("fills: ").append(String.join(", ", Fills.kindCounts(fills))).append("; ");
        sb.append(shellMembers).append(" shell members, ").append(liveMembers).append(" live members (abstract, constants, enum support), ").append(initTrapped).append(" non-NMS shells whose class init throws (fields without a value)");
        return sb.toString();
    }


    /** 기준선(T-262): 영역 파일 이름 → 내용. 영역 합계 한 줄 + 클래스(이름 해시 앞 8자리)별 남은 껍데기 멤버 수·채운 멤버 수. Mojang 이름은 쓰지 않는다. */
    Map<String, String> baseline(List<String> areaLines) {
        List<String[]> areas = new ArrayList<>();
        for (String l : areaLines) {
            if (l.isBlank() || l.startsWith("#")) continue;
            areas.add(l.split("\t", -1));
        }
        Map<String, String> areaName = new TreeMap<>();
        areaName.put("0", "other");
        for (String[] a : areas) areaName.put(a[0], a[1]);
        Map<String, List<String>> lines = new TreeMap<>();
        Map<String, int[]> sums = new TreeMap<>();
        for (var e : classStats.entrySet()) {
            int[] st = e.getValue();
            if (st[0] == 0 && st[1] == 0) continue;
            String area = "0";
            int best = -1;
            for (String[] a : areas) {
                for (String p : a[2].split(",")) if (e.getKey().startsWith(p) && p.length() > best) { best = p.length(); area = a[0]; }
            }
            int[] pa = sums.computeIfAbsent(area, k -> new int[3]);
            pa[0]++;
            pa[1] += st[0];
            pa[2] += st[1];
            lines.computeIfAbsent(area, k -> new ArrayList<>()).add("c\t" + hash8(e.getKey()) + "\t" + st[0] + "\t" + st[1]);
        }
        Map<String, String> out = new TreeMap<>();
        for (var e : lines.entrySet()) {
            e.getValue().sort(null);
            int[] v = sums.get(e.getKey());
            StringBuilder sb = new StringBuilder("#furnace-fills-baseline 2\n");
            sb.append("# T-262: area ").append(e.getKey()).append(' ').append(areaName.get(e.getKey())).append(". Generated by FullShells (-PfullShellsBaselineWrite=true); names are hashed (sha256 prefix).\n");
            sb.append("# A classes shellMembers filled  |  c hash8 shellMembers filled. CI fails only when a class's filled count drops.\n");
            sb.append("A\t").append(v[0]).append('\t').append(v[1]).append('\t').append(v[2]).append('\n');
            for (String l : e.getValue()) sb.append(l).append('\n');
            out.put(String.format("%02d-%s.txt", Integer.parseInt(e.getKey()), areaName.get(e.getKey())), sb.toString());
        }
        return out;
    }

    private static String hash8(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d, 0, 4);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<Scope, int[]> counts() {
        Map<Scope, int[]> by = new LinkedHashMap<>();
        for (Scope s : Scope.values()) by.put(s, new int[4]);
        for (Map.Entry<String, Scope> e : scope.entrySet()) {
            int[] c = by.get(e.getValue());
            c[0]++;
            if (shells.contains(e.getKey())) c[2]++;
            else if (skipped.containsKey(e.getKey())) c[3]++;
            else c[1]++;
        }
        return by;
    }

    String report() {
        StringBuilder sb = new StringBuilder("# T-260 full shells report (generated; contains Mojang/Paper names - do not commit or share)\n\n");
        sb.append(summary()).append("\n\n## skipped (").append(skipped.size()).append(")\n");
        Map<String, Integer> reasons = new TreeMap<>();
        for (String why : skipped.values()) reasons.merge(why.replaceAll(":.*", ""), 1, Integer::sum);
        reasons.forEach((k, v) -> sb.append("- ").append(k).append(": ").append(v).append('\n'));
        sb.append('\n');
        skipped.forEach((k, v) -> sb.append(k).append('\t').append(v).append('\n'));
        sb.append("\n## deviations\n");
        deviations.forEach((k, v) -> {
            sb.append("### ").append(k).append(" (").append(v.size()).append(")\n");
            for (String x : v) sb.append(x).append('\n');
        });
        return sb.toString();
    }

    // ───────────────────────── 이미 있는 클래스 ─────────────────────────

    /** 호환 계층(과 그 실행 의존)의 클래스 선언 — 클래스 파일 머리만 읽는다(몸통 건너뜀). JDK 클래스는 플랫폼 로더에서. */
    static final class Existing {
        record Info(boolean isInterface, boolean isFinal, String superName, Set<String> finalMethods) {}

        private final Map<String, Path> dirFiles = new HashMap<>();
        /** Paper 에서 통째로 옮기는 클래스({@link WholeClasses}) — 처음부터 있던 클래스처럼 보인다. */
        final Map<String, byte[]> whole = new java.util.TreeMap<>();
        private final Map<String, ZipFile> jarOf = new HashMap<>();
        private final Map<String, Info> cache = new HashMap<>();
        /** 라이브러리(바닐라 서버가 싣는 jar)의 클래스 — 상위 형식으로는 있지만 "이미 있는 클래스"(껍데기 안 만듦)는 아니다. */
        private final Set<String> libraryClasses = new HashSet<>();
        /**
         * 껍데기 참조 틀(명세 ref 줄, 호환 클래스 폴더의 {@code META-INF/furnace/shell-refs.txt}) — 컴파일용 틀일 뿐이라 "이미 있음"이 아니다:
         * 껍데기를 만들고, 합치지 않고, 상위 형식 정보로도 쓰지 않는다(바이트는 {@link #refBytes} 로만).
         */
        private final Set<String> refs = new TreeSet<>();
        private final List<RedirectFieldChecks.Redirect> redirects = new ArrayList<>();
        /** 묶인 보기 메서드(명세 {@code -> @bound}, 호환 클래스 폴더의 {@code META-INF/furnace/bound-calls.tsv}): "클래스\t이름\t서술자". */
        private final List<String> boundCalls = new ArrayList<>();

        /** roots: 호환 계층 클래스 폴더·jar. 폴더 안의 jar 는 라이브러리로 본다(work/libs). */
        Existing(List<Path> roots) throws IOException {
            for (Path r : roots) {
                if (Files.isDirectory(r)) {
                    try (var s = Files.walk(r)) {
                        for (Path p : s.filter(Files::isRegularFile).sorted().toList()) {
                            String f = p.toString();
                            if (f.endsWith(".class")) {
                                String n = r.relativize(p).toString().replace('\\', '/');
                                dirFiles.putIfAbsent(n.substring(0, n.length() - 6), p);
                            } else if (f.endsWith(".jar")) {
                                addJar(p, true);
                            }
                        }
                    }
                } else if (Files.isRegularFile(r) && r.toString().endsWith(".jar")) {
                    addJar(r, false);
                }
                readRefs(r);
            }
        }

        private void readRefs(Path root) throws IOException {
            String text = null;
            if (Files.isDirectory(root)) {
                Path p = root.resolve(ShimGenerator.SHELL_REFS_INDEX);
                if (Files.isRegularFile(p)) text = Files.readString(p, StandardCharsets.UTF_8);
            } else if (Files.isRegularFile(root) && root.toString().endsWith(".jar")) {
                try (ZipFile z = new ZipFile(root.toFile())) {
                    ZipEntry e = z.getEntry(ShimGenerator.SHELL_REFS_INDEX);
                    if (e != null) try (InputStream in = z.getInputStream(e)) { text = new String(in.readAllBytes(), StandardCharsets.UTF_8); }
                }
            }
            if (text != null) for (String l : text.split("\n")) if (!l.isBlank()) refs.add(l.strip());
            if (Files.isDirectory(root)) {
                Path p = root.resolve(ShimGenerator.FIELD_REDIRECTS_INDEX);
                if (Files.isRegularFile(p)) redirects.addAll(RedirectFieldChecks.parse(Files.readString(p, StandardCharsets.UTF_8)));
                Path bc = root.resolve(ShimGenerator.BOUND_CALLS_INDEX);
                if (Files.isRegularFile(bc)) for (String l : Files.readAllLines(bc, StandardCharsets.UTF_8)) if (!l.isBlank()) boundCalls.add(l.strip());
            }
        }

        /** 껍데기 참조 틀 클래스(내부 이름). */
        Set<String> refs() { return java.util.Collections.unmodifiableSet(refs); }

        /** 묶인 보기 메서드 색인. */
        List<String> boundCalls() { return List.copyOf(boundCalls); }

        /** 필드 리다이렉트 색인(호환 클래스 폴더의 {@code META-INF/furnace/field-redirects.tsv}) — 거울 바로 읽기 검사용. */
        List<RedirectFieldChecks.Redirect> redirects() { return List.copyOf(redirects); }

        /** 틀 클래스의 바이트(검사 1용). */
        byte[] refBytes(String n) {
            try {
                return rawBytes(n);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }

        private void addJar(Path jar, boolean library) throws IOException {
            ZipFile z = new ZipFile(jar.toFile());
            var en = z.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (!n.endsWith(".class") || n.startsWith("META-INF/")) continue;
                String c = n.substring(0, n.length() - 6);
                if (jarOf.putIfAbsent(c, z) == null && library) libraryClasses.add(c);
            }
        }

        /** 호환 계층에 이미 있는 클래스(껍데기를 만들지 않는다). 라이브러리는 넣지 않는다. */
        boolean has(String n) { return !refs.contains(n) && (whole.containsKey(n) || dirFiles.containsKey(n) || jarOf.containsKey(n) && !libraryClasses.contains(n)); }

        /** 클래스 폴더(호환 계층 자신)의 클래스 이름들 — jar·라이브러리·틀은 빼고. */
        Set<String> dirClasses() {
            if (refs.isEmpty()) return dirFiles.keySet();
            Set<String> out = new HashSet<>(dirFiles.keySet());
            out.removeAll(refs);
            return out;
        }

        Info info(String n) {
            if (cache.containsKey(n)) return cache.get(n);
            Info i = null;
            try {
                byte[] b = bytes(n);
                if (b != null) i = read(b);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            cache.put(n, i);
            return i;
        }

        /** 폴더 안 클래스 이름 전부(합칠 대상 고르기). */
        static Set<String> classesIn(Path root) throws IOException {
            Set<String> out = new HashSet<>();
            if (!Files.isDirectory(root)) return out;
            try (var s = Files.walk(root)) {
                for (Path p : s.filter(Files::isRegularFile).toList()) {
                    String n = root.relativize(p).toString().replace('\\', '/');
                    if (n.endsWith(".class") && !n.startsWith("META-INF/")) out.add(n.substring(0, n.length() - 6));
                }
            }
            return out;
        }

        byte[] bytesOf(String n) {
            try {
                return bytes(n);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }

        private byte[] bytes(String n) throws IOException {
            return refs.contains(n) ? null : rawBytes(n);
        }

        private byte[] rawBytes(String n) throws IOException {
            byte[] w = whole.get(n);
            if (w != null) return w;
            Path p = dirFiles.get(n);
            if (p != null) return Files.readAllBytes(p);
            ZipFile z = jarOf.get(n);
            if (z != null) try (InputStream in = z.getInputStream(z.getEntry(n + ".class"))) { return in.readAllBytes(); }
            if (n.startsWith("java/") || n.startsWith("javax/") || n.startsWith("jdk/") || n.startsWith("sun/")
                    || n.startsWith("org/w3c/dom/") || n.startsWith("org/xml/sax/")) {   // java.xml 모듈
                try (InputStream in = ClassLoader.getPlatformClassLoader().getResourceAsStream(n + ".class")) {
                    if (in != null) return in.readAllBytes();
                }
                try (InputStream in = Object.class.getResourceAsStream("/" + n + ".class")) {
                    if (in != null) return in.readAllBytes();
                }
            }
            return null;
        }

        private static Info read(byte[] b) {
            Object[] head = new Object[3];
            Set<String> finals = new HashSet<>();
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    head[0] = (access & Opcodes.ACC_INTERFACE) != 0;
                    head[1] = (access & Opcodes.ACC_FINAL) != 0;
                    head[2] = superName;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if ((access & Opcodes.ACC_FINAL) != 0 && (access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) == 0) finals.add(name + descriptor);
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return new Info((Boolean) head[0], (Boolean) head[1], (String) head[2], Set.copyOf(finals));
        }

        /** 상위 사슬에서 이미 있는 클래스(손 shim·JDK)가 final 로 선언한 인스턴스 메서드(이름+서술자). 껍데기 상위는 서명표로 본다. */
        Set<String> finalMethodsAbove(String superName, FullShells g) {
            Set<String> out = new HashSet<>();
            for (String s = superName; s != null; ) {
                if (g.shells.contains(s)) {
                    SigTable.Cls c = g.decl(s);
                    for (SigTable.Member m : g.table(s).members(s)) {
                        if (m.kind() == 'M' && (m.access() & Opcodes.ACC_FINAL) != 0 && (m.access() & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) == 0) out.add(m.name() + m.desc());
                    }
                    s = c.superName();
                } else {
                    Info i = info(s);
                    if (i == null) break;
                    out.addAll(i.finalMethods());
                    s = i.superName();
                }
            }
            return out;
        }
    }

    // ───────────────────────── 도우미 ─────────────────────────

    static boolean isInterface(int access) { return (access & Opcodes.ACC_INTERFACE) != 0; }

    static boolean startsWithAny(String n, List<String> prefixes) {
        for (String p : prefixes) if (n.startsWith(p)) return true;
        return false;
    }

    static void deleteTree(Path p) throws IOException {
        if (!Files.exists(p)) return;
        try (var s = Files.walk(p)) {
            for (Path x : s.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(x);
        }
    }
}
