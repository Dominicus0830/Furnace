package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * T-263 S4 블록 상태 정답기(O2 첫판, 설계 3.3). 연결 줄 중 블록 상태 관용구(@idiom(block-state-…))가 단 멤버마다, 바닐라(부트스트랩한 블록 등록)와
 * shim(실행 때와 같은 로더 + 시험 서버의 블록 표)에서 그 멤버가 소유 클래스의 선언에 닿는 블록을 받는 쪽으로 두고, 그 블록의 **모든 상태**를 넣어
 * 결과를 견준다(정적 멤버는 모든 블록의 모든 상태). 상태가 아닌 기본형 인자는 정수 몇 값·참거짓 둘.
 *
 * <p>센다: 증명(다른 적 없음 + 바닐라의 던지지 않은 답이 둘 이상), 구분력 없음, 비교할 수 없는 값, 받는 쪽 없음, shim "아직 지원 안 함". 다름은 실패.
 * 돌연변이 카나리: 서술자가 같은 증명된 멤버 A·B 에서 바닐라는 A, shim 은 B 의 연결 몸통을 A 의 상태로 부른다 — 바닐라 A·B 가 갈리면 늘 잡아야 한다.
 * 상태가 아닌 참조 인자 중 블록 위치는 고정 위치, net.minecraft 인터페이스(BlockGetter 류·CollisionContext 등)는 두 쪽이 같은 중립 지도
 * (그 자리는 받은 상태, 아래는 돌, 나머지 공기)를 보는 Proxy 다(설계 3.3). 지도 모형에 없는 메서드가 불리면 Proxy 가 곧바로 던지고, 그런 입력이
 * 하나라도 있으면 그 멤버는 "증명 없음"(지도 밖 읽음)이다. 모양 표 찾기 관용구(block-shape-…)의 답은 상자 좌표로 견준다. CI 로그에는 숫자만.
 */
@Tag("full-shells")
class BlockStateOracleTest {
    static final String UNSUPPORTED = "THREW:org.domi.furnace.compat.nms.UnsupportedNmsCall";
    static final String OPAQUE = "<?>";
    static final String UNMODELED = "UNMODELED:";
    /** 중립 지도 되짚기 기대 글(탐침 neutralCheck): 판마다 그 자리·아래·위·북·남·동·서·두 칸 위의 상태, 아래 유체가 빈가, 지도 밖 메서드 던짐. */
    static final String NEUTRAL_CHECK;

    static {
        String air = "minecraft:air{}", stone = "minecraft:stone{}", glass = "minecraft:glass{}";
        String log = "minecraft:oak_log{axis=y}";
        String fence = "minecraft:oak_fence{east=false, north=false, south=false, waterlogged=false, west=false}";
        NEUTRAL_CHECK = String.join("\n",
                world(stone, air, true, air, air, air, air),
                world(air, air, true, air, air, air, air),
                world("minecraft:water{level=0}", stone, false, glass, glass, glass, glass),
                world("minecraft:dirt{}", "minecraft:water{level=0}", true, fence, fence, fence, fence),
                world("minecraft:sand{}", "minecraft:dirt{}", true, stone, stone, stone, stone),
                world(air, air, true, stone, air, air, air),
                world(log, air, true, air, air, air, air),
                world(air, log, true, air, air, air, air)) + "\n";
    }

    private static String world(String below, String above, boolean belowFluidEmpty, String north, String south, String east, String west) {
        String air = "state:minecraft:air{}";
        return "state:minecraft:oak_log{axis=y};state:" + below + ";state:" + above + ";state:" + north + ";state:" + south + ";state:" + east + ";state:" + west + ";"
                + air + ";" + belowFluidEmpty + ";UNMODELED:BlockGetter.getBlockEntity";
    }
    /** 상수 관용구 → 바닐라 몸통이 모든 입력에서 돌려주는 그 객체(탐침의 정준 글). 다른 증명된 줄과 섞인 틀린 연결 카나리로 구분력을 본다. */
    /** 블록 태그를 읽는 관용구 — 인스턴스 멤버는 받는 쪽 상태에 모든 블록의 기본 상태를 더해 부른다. */
    static final Set<String> TAG_IDIOMS = Set.of("block-state-tag", "block-neighbor-tag");
    static final Map<String, String> CONSTANTS = Map.of("block-shape-empty", "shape:EMPTY", "block-shape-full", "shape:BLOCK");

    /** idiom: 줄의 대상 글(@idiom( 뒤, 닫는 괄호 앞). */
    record Member(String owner, String name, String desc, String idiom) {}

    record Proved(Member m, String name, String receiver) {}

    /** 블록 속성 줄 둘의 차이: 블록 이름과 다른 필드 이름(값은 앞 80자). */
    static String propertyDiff(String a, String b) {
        String[] x = a.split("\t", 2), y = b.split("\t", 2);
        if (x.length < 2 || y.length < 2) return a + " <> " + b;
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        for (String kv : x[1].split(";")) if (kv.contains("=")) m.put(kv.substring(0, kv.indexOf('=')), kv.substring(kv.indexOf('=') + 1));
        StringBuilder out = new StringBuilder(x[0]);
        if (!y[1].contains("=")) return out.append(" ").append(y[1].length() > 160 ? y[1].substring(0, 160) : y[1]).toString();
        for (String kv : y[1].split(";")) {
            if (!kv.contains("=")) continue;
            String k = kv.substring(0, kv.indexOf('=')), w = kv.substring(kv.indexOf('=') + 1), u = m.get(k);
            if (!w.equals(u)) out.append(" ").append(k).append(": ").append(u == null ? "-" : u.length() > 80 ? u.substring(0, 80) : u).append(" <> ").append(w.length() > 80 ? w.substring(0, 80) : w);
        }
        return out.toString();
    }

    @Test
    void linkedBlockStateMembersMatchVanilla() throws Exception {
        Path tmp = Files.createTempDirectory("o2-vanilla");
        List<URL> vanUrls = new ArrayList<>();
        List<String> vanPaths = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            vanUrls.add(Path.of(line.trim()).toUri().toURL());
            vanPaths.add(line.trim());
        }
        EntityOracleTest.compileVanillaProbe(tmp, vanPaths, "VanillaBlockProbe");
        vanUrls.add(0, tmp.toUri().toURL());
        List<URL> shimUrls = ShimLoaderUrls.urls();

        List<Member> members = members(Path.of("src/shimspec/links-" + System.getProperty("furnace.vdiff.mc", org.domi.furnace.api.GameVersion.MINECRAFT)));
        int proved = 0, constants = 0, undiscriminating = 0, opaque = 0, unmodeled = 0, noReceiver = 0, unsupported = 0, privateUnresolved = 0, canaryCaught = 0, canaryMissed = 0;
        long inputs = 0;
        List<String> failures = new ArrayList<>();
        List<Proved> provedList = new ArrayList<>();
        StringBuilder table = new StringBuilder("# T-263 O2 block state oracle (member results, names - build output only)\n\n| member | receivers | result |\n|---|---|---|\n");
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader van = new URLClassLoader("vanilla", vanUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
             URLClassLoader shim = new URLClassLoader("shim", shimUrls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> vp = Class.forName("furnaceo3.VanillaBlockProbe", true, van);
            Class<?> sp = Class.forName(ShimBlockProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            java.io.PrintStream out = System.out, err = System.err;
            Thread.currentThread().setContextClassLoader(van);
            try {
                vp.getMethod("init").invoke(null);
            } finally {
                System.setOut(out);   // 바닐라 Bootstrap 이 표준 출력을 자기 로거로 바꾼다
                System.setErr(err);
            }
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init").invoke(null);
            try {
                Probe v = new Probe(vp, van), s = new Probe(sp, shim);
                String allBlocks = v.call("allBlocks");
                String allDefaults = String.join(",", java.util.Arrays.stream(allBlocks.split(",")).map(k -> k + "^").toList());
                assertEquals(allBlocks, s.call("allBlocks"), "block registry order differs");
                // 중립 지도 Proxy 되짚기: 두 쪽이 지도대로 답하고 지도 밖 메서드는 곧바로 던진다
                String neutral = v.call("neutralCheck");
                assertEquals(NEUTRAL_CHECK, neutral, "vanilla neutral map proxy");
                assertEquals(neutral, s.call("neutralCheck"), "shim neutral map proxy");
                // 상수 모양의 값: 정준 글은 같은 객체인지만 적으니(shape:EMPTY/BLOCK) 그 객체의 상자 값도 두 쪽이 같은지 한 번 견준다
                assertEquals("|0.0,0.0,0.0,1.0,1.0,1.0", v.call("constantBoxes"), "vanilla empty/full shape boxes");
                assertEquals(v.call("constantBoxes"), s.call("constantBoxes"), "shim empty/full shape boxes");
                // 블록 상태 캐시 값(충돌 모양·꽉 찬 충돌·면 지지·레드스톤 전도·칸마다 다른 어긋남): 모든 상태에서 두 쪽이 같아야 한다(지도 밖을 읽는 칸만 뺀다)
                List<String> vCache = List.of(v.call("cacheValues").split("\n")), sCache = List.of(s.call("cacheValues").split("\n"));
                assertEquals(vCache.size(), sCache.size(), "cache value lines");
                int cacheCells = 0, cacheUnmodeled = 0;
                List<String> cacheDiff = new ArrayList<>();
                for (int i = 0; i < vCache.size(); i++) {
                    String[] a = vCache.get(i).split("\t", 2), b = sCache.get(i).split("\t", 2);
                    assertEquals(a[0], b[0], "cache value state order");
                    String[] ac = a[1].split(";", -1), bc = b[1].split(";", -1);
                    for (int c = 0; c < ac.length; c++) {
                        if (ac[c].startsWith(UNMODELED) || bc[c].startsWith(UNMODELED)) {
                            cacheUnmodeled++;
                            continue;
                        }
                        cacheCells++;
                        if (!ac[c].equals(bc[c]) && cacheDiff.size() < 20) cacheDiff.add(a[0] + " #" + c + ": vanilla=" + ac[c] + " shim=" + bc[c]);
                    }
                }
                System.out.println("[block-state-oracle] cache values: states=" + vCache.size() + " cells=" + cacheCells + " unmodeled=" + cacheUnmodeled + " differ=" + cacheDiff.size());
                assertEquals(List.of(), cacheDiff, "block state cache values that differ between vanilla and shim");
                assertTrue(vCache.size() > 20_000 && cacheCells > 5 * 20_000, "cache value coverage: " + vCache.size() + " states, " + cacheCells + " cells");
                // 블록 정의 인자 필드(묶음·나무 종류·녹 단계·머리 종류 — 생성자 필드 리다이렉트): 그 필드를 읽는 바닐라 접근자 값이 두 쪽 같아야 한다
                List<String> vTyped = List.of(v.call("typedFields").split("\n")), sTyped = List.of(s.call("typedFields").split("\n"));
                assertEquals(vTyped.size(), sTyped.size(), "typed field lines");
                int typed = 0;
                List<String> typedDiff = new ArrayList<>();
                for (int i = 0; i < vTyped.size(); i++) {
                    if (!vTyped.get(i).endsWith("\t-")) typed++;
                    if (!vTyped.get(i).equals(sTyped.get(i)) && typedDiff.size() < 20) typedDiff.add("vanilla=" + vTyped.get(i) + " shim=" + sTyped.get(i));
                }
                System.out.println("[block-state-oracle] typed fields: blocks=" + vTyped.size() + " with accessor=" + typed + " differ=" + typedDiff.size());
                assertEquals(List.of(), typedDiff, "block definition fields that differ between vanilla and shim");
                assertTrue(typed > 100, "typed field coverage: " + typed);
                // 블록 소리 종류(BlockBehaviour.soundType 리다이렉트 → 바닐라 SoundType 상수): 모든 블록에서 같은 상수여야 한다
                List<String> vSound = List.of(v.call("soundTypes").split("\n")), sSound = List.of(s.call("soundTypes").split("\n"));
                List<String> soundDiff = new ArrayList<>();
                for (int i = 0; i < vSound.size(); i++) if (!vSound.get(i).equals(i < sSound.size() ? sSound.get(i) : "-") && soundDiff.size() < 20) soundDiff.add("vanilla=" + vSound.get(i) + " shim=" + (i < sSound.size() ? sSound.get(i) : "-"));
                System.out.println("[block-state-oracle] sound types: blocks=" + vSound.size() + " differ=" + soundDiff.size());
                assertEquals(List.of(), soundDiff, "block sound types that differ between vanilla and shim");
                assertTrue(vSound.stream().noneMatch(l -> l.contains("THREW") || l.endsWith("?")), "vanilla sound types resolve");
                // 입는 아이템(equippable 컴포넌트): 모든 갑옷의 칸·겉모습이 같아야 한다
                String vArmor = v.call("armorItems"), sArmor = s.call("armorItems");
                System.out.println("[block-state-oracle] armor items: " + vArmor.split("\n").length + " same=" + vArmor.equals(sArmor));
                assertEquals(vArmor, sArmor, "armor item slots and models");
                assertTrue(vArmor.split("\n").length >= 30 && !vArmor.contains("THREW"), "armor coverage: " + vArmor);
                // 블록 속성 묶음(properties() 리다이렉트 — 서버 블록 표로 다시 짠 Properties): 블록마다 필드 값·함수 적용 값이 같아야 한다
                List<String> vProps = List.of(v.call("blockProperties").split("\n")), sProps = List.of(s.call("blockProperties").split("\n"));
                List<String> propDiff = new ArrayList<>();
                for (int i = 0; i < Math.max(vProps.size(), sProps.size()); i++) {
                    String a = i < vProps.size() ? vProps.get(i) : "", b = i < sProps.size() ? sProps.get(i) : "";
                    if (!a.equals(b)) propDiff.add(propertyDiff(a, b));
                }
                System.out.println("[block-state-oracle] block properties: " + vProps.size() + " differ=" + propDiff.size());
                assertTrue(vProps.size() > 1000 && vProps.stream().noneMatch(l -> l.contains("THREW")), "vanilla properties coverage: " + vProps.size() + vProps.stream().filter(l -> l.contains("THREW")).limit(1).toList());
                assertEquals(List.of(), propDiff.subList(0, Math.min(40, propDiff.size())), "block properties that differ");
                // 상태 어긋남(BlockStateBase.offsetFunction 리다이렉트)·블록 requiredFeatures: 블록마다 같아야 한다
                String vOff = v.call("stateOffsets"), sOff = s.call("stateOffsets");
                System.out.println("[block-state-oracle] state offsets: " + vOff.split("\n").length + " same=" + vOff.equals(sOff));
                assertTrue(vOff.split("\n").length > 1000 && !vOff.contains("THREW") && vOff.contains("true "), "vanilla offsets coverage");
                assertEquals(vOff, sOff, "state offsets and block required features");
                // 블록·아이템 생성자가 정하는 값(스튜 효과·경험치·끈끈이·가마솥 날씨 리다이렉트, 화분·감염·염료 정적 표): 같아야 한다
                List<String> vCtor = List.of(v.call("ctorParamFields").split("\n")), sCtor = List.of(s.call("ctorParamFields").split("\n"));
                List<String> ctorDiff = new ArrayList<>();
                for (int i = 0; i < Math.max(vCtor.size(), sCtor.size()); i++) {
                    String a = i < vCtor.size() ? vCtor.get(i) : "-", b = i < sCtor.size() ? sCtor.get(i) : "-";
                    if (!a.equals(b) && ctorDiff.size() < 20) ctorDiff.add("vanilla=" + a + " shim=" + b);
                }
                System.out.println("[block-state-oracle] ctor param fields: " + vCtor.size() + " differ=" + ctorDiff.size());
                assertTrue(vCtor.stream().noneMatch(l -> l.contains("THREW")), "vanilla ctor param fields resolve: " + vCtor.stream().filter(l -> l.contains("THREW")).limit(3).toList());
                assertTrue(vCtor.stream().filter(l -> l.contains("\tstew=Optional") || l.contains("\txp=") || l.contains("\tsticky=true") || l.contains("\tprecipitation=SNOW")).count() >= 14 + 16 + 1 + 1,
                        "ctor param coverage");
                assertTrue(vCtor.stream().anyMatch(l -> l.startsWith("stackingIds\t[")), "stacking ids line");
                assertEquals(List.of(), ctorDiff, "block and item constructor values that differ between vanilla and shim");
                // 상태가 만들 때 잡아 두는 값(NmsBlockStateFields 리다이렉트 — 큰 충돌 모양·악기·입자·질식·시야·발광): 모든 상태에서 같아야 한다
                List<String> vInit = List.of(v.call("stateInitFields").split("\n")), sInit = List.of(s.call("stateInitFields").split("\n"));
                List<String> initDiff = new ArrayList<>();
                for (int i = 0; i < Math.max(vInit.size(), sInit.size()); i++) {
                    String a = i < vInit.size() ? vInit.get(i) : "-", b = i < sInit.size() ? sInit.get(i) : "-";
                    if (!a.equals(b) && initDiff.size() < 20) initDiff.add("vanilla=" + a + " shim=" + b);
                }
                System.out.println("[block-state-oracle] state init fields: " + vInit.size() + " differ=" + initDiff.size());
                assertTrue(vInit.size() > 20_000 && vInit.stream().noneMatch(l -> l.contains("THREW")), "vanilla state init fields coverage");
                assertTrue(vInit.stream().anyMatch(l -> l.contains("true")), "some state has a true init field");
                assertEquals(List.of(), initDiff, "block state init fields that differ between vanilla and shim");
                // 엔티티 종류 고정 값(NmsEntityTypeFields 리다이렉트 위로 복사된 Paper 몸통 + 손 설명·전리품 표): 종류마다 같아야 한다
                String vType = v.call("entityTypes"), sType = s.call("entityTypes");
                System.out.println("[block-state-oracle] entity types: " + vType.split("\n").length + " same=" + vType.equals(sType));
                assertTrue(vType.split("\n").length >= 130 && !vType.contains("THREW"), "vanilla entity type coverage: " + vType.lines().filter(l -> l.contains("THREW")).limit(3).toList());
                List<String> typeDiff = new ArrayList<>();
                List<String> vT = List.of(vType.split("\n")), sT = List.of(sType.split("\n"));
                for (int i = 0; i < Math.max(vT.size(), sT.size()); i++) {
                    String a = i < vT.size() ? vT.get(i) : "-", b = i < sT.size() ? sT.get(i) : "-";
                    if (!a.equals(b) && typeDiff.size() < 20) typeDiff.add("vanilla=" + a + " shim=" + b);
                }
                assertEquals(List.of(), typeDiff, "entity type values");
                // 블록 코덱(손 Block(Properties) 생성자 위로 복사된 하위 블록 생성자·정적 CODEC): 블록마다 codec() 필드 이름이 같아야 한다
                // 아직 복사되지 않은 코덱(shim 쪽 THREW — 정적 CODEC 이 손 shim 에 없는 필드 등에 막힘)은 세기만 하고, 나온 코덱은 모두 같아야 한다
                List<String> vCodec = List.of(v.call("codecKeys").split("\n")), sCodec = List.of(s.call("codecKeys").split("\n"));
                assertTrue(vCodec.size() > 1000 && vCodec.stream().noneMatch(l -> l.contains("THREW") || l.contains("NO-CODEC")), "vanilla codec coverage: " + vCodec.stream().filter(l -> l.contains("THREW") || l.contains("NO-CODEC")).limit(3).toList());
                assertEquals(vCodec.size(), sCodec.size(), "codec rows");
                List<String> codecDiff = new ArrayList<>();
                int codecSame = 0, codecMissing = 0;
                for (int i = 0; i < vCodec.size(); i++) {
                    if (sCodec.get(i).contains("\tTHREW:")) codecMissing++;
                    else if (vCodec.get(i).equals(sCodec.get(i))) codecSame++;
                    else codecDiff.add(vCodec.get(i) + " <> " + sCodec.get(i));
                }
                System.out.println("[block-state-oracle] block codecs: " + vCodec.size() + " same=" + codecSame + " not copied yet=" + codecMissing + " differ=" + codecDiff.size());
                assertEquals(List.of(), codecDiff, "block codec field names that differ");
                assertTrue(codecSame >= 850, "block codecs copied: " + codecSame);
                // 통계 계층(Stat 손 조각 + 껍데기 StatType·Stats): 맞춤 통계 이름·값·표시 형식·통계 종류 레지스트리가 두 쪽 같아야 한다
                String vStats = v.call("stats"), sStats = s.call("stats");
                System.out.println("[block-state-oracle] stats: fields=" + vStats.split("\n").length + " same=" + vStats.equals(sStats));
                assertEquals(vStats, sStats, "Stats fields (custom stat names, formats, stat type registries)");
                assertTrue(vStats.split("\n").length > 80 && !vStats.contains("THREW") && vStats.contains("minecraft.custom:minecraft.jump"), "stat coverage: " + vStats);
                // 블록 태그: 바닐라 쪽은 바닐라 팩 태그를 묶었고 shim 쪽은 시험 서버의 태그다 — 태그마다 드는 블록이 같아야 태그 읽는 몸통을 견줄 수 있다
                List<String> vTags = List.of(v.call("blockTags").split("\n")), sTags = List.of(s.call("blockTags").split("\n"));
                assertTrue(vTags.size() >= 150, "vanilla block tags: " + vTags.size());
                assertTrue(vTags.stream().filter(l -> l.startsWith("BAMBOO_PLANTABLE_ON\t")).allMatch(l -> l.contains("minecraft:dirt")), "vanilla tags not bound");
                List<String> tagDiff = new ArrayList<>();
                for (int i = 0; i < Math.max(vTags.size(), sTags.size()); i++) {
                    String a = i < vTags.size() ? vTags.get(i) : "", b = i < sTags.size() ? sTags.get(i) : "";
                    if (!a.equals(b)) tagDiff.add(a.isEmpty() ? b.split("\t")[0] : a.split("\t")[0]);
                }
                assertEquals(List.of(), tagDiff, "block tags whose members differ between vanilla and shim");
                for (Member m0 : members) {
                    Class<?> vc = Class.forName(m0.owner(), false, van);
                    String name = m0.name();
                    if (name.startsWith("#")) {
                        name = EntityOracleTest.resolve(vc, name, m0.desc());
                        if (name == null) {
                            privateUnresolved++;
                            continue;
                        }
                    }
                    String label = m0.owner() + "." + name + m0.desc();
                    String recv = v.call("receivers", m0.owner(), name, m0.desc());
                    if (recv.isEmpty()) {
                        noReceiver++;
                        table.append("| ").append(label).append(" | - | no block reaches this declaration |\n");
                        continue;
                    }
                    Set<String> vanillaValues = new HashSet<>();
                    boolean anyOpaque = false, anyUnsupported = false, anyUnmodeled = false;
                    String wrong = null;
                    List<String> receivers = recv.equals("-") ? List.of("-") : List.of(recv.split(","));
                    for (String r : receivers) {
                        // 태그 읽기 줄의 인스턴스 멤버는 받는 쪽 상태에 모든 블록의 기본 상태를 더한다(받는 쪽 상태만으로는 태그 답이 늘 같다)
                        String stateBlocks = r.equals("-") ? allBlocks : TAG_IDIOMS.contains(idiomName(m0.idiom())) ? r + "," + allDefaults : r;
                        Map<String, String> vr = parse(v.call("run", m0.owner(), name, m0.desc(), r, stateBlocks));
                        Map<String, String> sr = parse(s.call("run", m0.owner(), name, m0.desc(), r, stateBlocks));
                        inputs += vr.size();
                        if (!vr.keySet().equals(sr.keySet())) {
                            wrong = label + " receiver=" + r + ": the input states differ (vanilla " + vr.size() + ", shim " + sr.size() + ")";
                            break;
                        }
                        for (Map.Entry<String, String> e : vr.entrySet()) {
                            String a = e.getValue(), b = sr.get(e.getKey());
                            if (a.startsWith(UNMODELED) || b.startsWith(UNMODELED)) {   // 중립 지도 밖을 읽음 — 견주지 않고 증명 없음
                                anyUnmodeled = true;
                                continue;
                            }
                            if (!a.startsWith("THREW")) vanillaValues.add(a);
                            if (a.contains(OPAQUE)) anyOpaque = true;
                            if (a.equals(b)) continue;
                            if (b.startsWith(UNSUPPORTED)) {
                                anyUnsupported = true;
                                continue;
                            }
                            if (wrong == null) wrong = label + " receiver=" + r + " input=" + e.getKey() + ": vanilla=" + a + " shim=" + b;
                        }
                        if (wrong != null) break;
                    }
                    String where = receivers.get(0).equals("-") ? "static" : receivers.size() + " blocks";
                    if (wrong != null) {
                        failures.add(wrong);
                        table.append("| ").append(label).append(" | ").append(where).append(" | DIFFERS |\n");
                    } else if (anyUnmodeled) {
                        unmodeled++;
                        table.append("| ").append(label).append(" | ").append(where).append(" | reads outside the neutral map (no proof) |\n");
                    } else if (anyUnsupported) {
                        unsupported++;
                        table.append("| ").append(label).append(" | ").append(where).append(" | shim unsupported |\n");
                    } else if (anyOpaque) {
                        opaque++;
                        table.append("| ").append(label).append(" | ").append(where).append(" | same, but holds a value the oracle cannot compare |\n");
                    } else if (CONSTANTS.containsKey(idiomName(m0.idiom()))) {
                        // 상수 관용구: 모든 입력에서 두 쪽 답이 그 상수 객체 하나뿐이어야 증명(상태로 갈리지 않는 것이 바닐라 몸통의 뜻이다)
                        String want = CONSTANTS.get(idiomName(m0.idiom()));
                        if (vanillaValues.equals(Set.of(want))) {
                            proved++;
                            constants++;
                            provedList.add(new Proved(m0, name, receivers.get(0)));
                            table.append("| ").append(label).append(" | ").append(where).append(" | proved (constant ").append(want).append(") |\n");
                        } else {
                            failures.add(label + ": constant idiom answered " + vanillaValues + " in vanilla, expected only " + want);
                            table.append("| ").append(label).append(" | ").append(where).append(" | DIFFERS from the constant |\n");
                        }
                    } else if (vanillaValues.size() < 2) {
                        undiscriminating++;
                        table.append("| ").append(label).append(" | ").append(where).append(" | same, undiscriminating |\n");
                    } else {
                        proved++;
                        provedList.add(new Proved(m0, name, receivers.get(0)));
                        table.append("| ").append(label).append(" | ").append(where).append(" | proved (").append(vanillaValues.size()).append(" distinct) |\n");
                    }
                }
                // 돌연변이 카나리: 같은 서술자의 증명된 인스턴스 멤버 A·B — 바닐라 A(A 의 블록·상태) 와 shim B(B 의 블록, A 의 상태)는 바닐라 A·B 가 갈리면 달라야 한다
                Map<String, List<Proved>> groups = new TreeMap<>();
                for (Proved p : provedList) if (!p.receiver().equals("-")) groups.computeIfAbsent(p.m().desc(), k -> new ArrayList<>()).add(p);
                for (List<Proved> g : groups.values()) {
                    for (int i = 0; i + 1 < g.size(); i++) {
                        Proved a = g.get(i), b = g.get(i + 1);
                        Map<String, String> va = parse(v.call("run", a.m().owner(), a.name(), a.m().desc(), a.receiver(), a.receiver()));
                        Map<String, String> vb = parse(v.call("run", b.m().owner(), b.name(), b.m().desc(), b.receiver(), a.receiver()));
                        if (va.equals(vb)) continue;
                        Map<String, String> sb = parse(s.call("run", b.m().owner(), b.name(), b.m().desc(), b.receiver(), a.receiver()));
                        if (!sb.equals(va)) canaryCaught++;
                        else {
                            canaryMissed++;
                            failures.add("mutation canary missed: " + a.m().owner() + "." + a.name() + " linked to " + b.m().owner() + "." + b.name());
                        }
                    }
                }
            } finally {
                Thread.currentThread().setContextClassLoader(shim);
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        Path report = Path.of(System.getProperty("furnace.o2.report", "build/reports/block-state-oracle/report.md"));
        Files.createDirectories(report.getParent());
        Files.writeString(report, table.toString(), StandardCharsets.UTF_8);
        System.out.println("[block-state-oracle] members=" + members.size() + " proved=" + proved + " (constant " + constants + ")" + " undiscriminating=" + undiscriminating + " opaque=" + opaque + " unmodeled=" + unmodeled
                + " noReceiver=" + noReceiver + " shimUnsupported=" + unsupported + " privateUnresolved=" + privateUnresolved + " inputs=" + inputs
                + " mutation canary caught=" + canaryCaught + " missed=" + canaryMissed);
        assertEquals(List.of(), failures, "linked block state members must match vanilla on every state");
        // 채택된 줄은 모두 증명되어야 한다(2026-12-04 측정: 상태 42 + 모양 표 찾기 18 + 상수 모양 18 + 이웃 읽기 13 + 태그 10 = 101줄 모두 증명) — 하나라도 증명에서 빠지면 실패
        // 1.21.3: 모양이 바뀐 6줄(상수 모양 3)은 Paper 몸통을 그대로 써서 95줄
        assertTrue(members.size() >= 95, "block state idiom lines: " + members.size());
        assertTrue(constants >= 15, "constant shape lines proved: " + constants);
        assertEquals(members.size(), proved, "every adopted block state line must be proved by the oracle");
        assertEquals(0, canaryMissed, "mutation canary: a wrongly linked member must not compare equal");
        assertTrue(canaryCaught >= 60, "mutation canaries that could be told apart: " + canaryCaught);
    }

    /** 다른 로더의 탐침 정적 메서드(문자열만 주고받는다). 부르는 동안 문맥 로더를 그 로더로. */
    record Probe(Class<?> cls, ClassLoader loader) {
        String call(String method, String... args) throws Exception {
            Class<?>[] ts = new Class<?>[args.length];
            java.util.Arrays.fill(ts, String.class);
            Method m = cls.getMethod(method, ts);
            Thread.currentThread().setContextClassLoader(loader);
            return (String) m.invoke(null, (Object[]) args);
        }
    }

    static Map<String, String> parse(String out) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String line : out.split("\n")) {
            if (line.isEmpty()) continue;
            int t = line.indexOf('\t');
            if (t < 0) throw new IllegalStateException("probe answered: " + line);
            m.put(line.substring(0, t), line.substring(t + 1));
        }
        return m;
    }

    /** 연결 파일 전부에서 블록 상태·모양 표 찾기 관용구 줄의 (소유 클래스, 멤버). 상태 정의 짓기(block-state-define)는 StateDefinitionOracleTest 가 맡는다. */
    static List<Member> members(Path dir) throws Exception {
        return members(dir, idiom -> (idiom.startsWith("block-state-") || idiom.startsWith("block-shape-") || idiom.startsWith("block-neighbor-") || idiom.startsWith("block-back-"))
                && !idiomName(idiom).equals("block-state-define"));
    }

    /** 관용구 글(@idiom( 뒤)의 이름 — 첫 쉼표나 닫는 괄호 앞. */
    static String idiomName(String idiom) {
        int end = idiom.length();
        for (char c : new char[] {',', ')'}) if (idiom.indexOf(c) >= 0) end = Math.min(end, idiom.indexOf(c));
        return idiom.substring(0, end).trim();
    }

    /** 연결 파일 전부에서 관용구 이름·인자(@idiom( 뒤)가 want 에 맞는 줄의 (소유 클래스, 멤버). */
    static List<Member> members(Path dir, java.util.function.Predicate<String> want) throws Exception {
        List<Member> out = new ArrayList<>();
        List<Path> files;
        try (var s = Files.list(dir)) {
            files = s.filter(p -> p.getFileName().toString().endsWith(".links")).sorted().toList();
        }
        for (Path f : files) {
            String owner = null;
            for (String raw : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                // 주석: "# " 로 시작하는 줄·줄 끝 " # …"(연결 파일 규칙). 지문(#ab12…)은 # 뒤에 빈칸이 없어 주석이 아니다
                String line = raw.contains(" # ") ? raw.substring(0, raw.indexOf(" # ")) : raw;
                if (line.trim().equals("#") || line.trim().startsWith("# ") || line.startsWith("#furnace-links") || line.isBlank()) continue;
                if (line.startsWith("class ")) {
                    owner = line.substring(6).trim();
                    continue;
                }
                String t = line.trim();
                int arrow = t.indexOf(" -> ");
                if (owner == null || arrow < 0 || !t.substring(arrow + 4).startsWith("@idiom(") || !want.test(t.substring(arrow + 4 + 7))) continue;
                String sig = t.substring(0, arrow);
                int paren = sig.indexOf('(');
                String target = t.substring(arrow + 4 + 7);
                int close = target.lastIndexOf(')');
                out.add(new Member(owner, sig.substring(0, paren), sig.substring(paren), close < 0 ? target : target.substring(0, close)));
            }
        }
        return out;
    }
}
