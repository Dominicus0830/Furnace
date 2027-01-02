// 이식 명세(.ports) 읽기와 검사 — 설계 docs/roadmap/port-bridge-2026-11-27.md 5장. 세 모듈의 생성(PortGen)이 이것 하나를 쓴다.
// 이 소스셋은 api jar 에 실리지 않는다(명세를 읽는 코드라 net.minecraft 글자를 가진다 — 어댑터 경계 ② 검사 대상이 아니다).
package org.domi.furnace.portgen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 한 영역 파일(<번호>-<이름>.ports)의 내용과 검사 문제. */
public final class PortSpec {

    public static final String MAGIC = "#furnace-ports";
    public static final int FORMAT = 1;

    /**
     * 인자·반환의 kind(설계 3.2). 다루는 것: PRIM·STRING·STATE·BLOCK(종류 객체 — 기본 상태 번호)·POS·LEVEL·RANDOM·ENTITY_ARG(월드에 있는 엔티티·플레이어 인자·반환 — check=pos·entity 줄에서만, K5), 값 kind(설계 port-kinds-batch-2026-12-05):
     * DIR(Direction ↔ int 서수)·ENUM(선언한 열거형 ↔ 상수 이름)·VEC3(Vec3 ↔ api Vector3d)·NBT(CompoundTag ↔ api NbtCompound 깊은 사본, 써 넣는 줄은 inout)·
     * ITEM(ItemStack ↔ api ItemStack 값 복사)·TEXT(Component ↔ api Text)·SOUND(SoundEvent ↔ 소리 이름). 반환은 VOID·PRIM·STRING·UUID·VALUE·DIR·ENUM·VEC3·STATE·POS·NBT·ITEM(copy)·TEXT·SOUND·ENTITY_ARG.
     * 나머지는 알아보기만 하고 거절한다.
     */
    /** {@code null=<n>} 표지: n 번째(0부터) 엔티티 인자가 null 을 받는다(바닐라가 null 을 받는 멤버). */
    static boolean nullable(Member m, int i) { return m.flags().contains("null=" + i); }

    public enum Kind { VOID, PRIM, STRING, STATE, BLOCK, POS, LEVEL, RANDOM, ENTITY_ARG, ITEM, VALUE, UUID, DIR, ENUM, VEC3, NBT, TEXT, SOUND, SLOT, CONTAINER, ORIENTATION, OTHER }

    /** 스레드 소유가 없는 값 kind — 어느 검사 줄에서도 인자로 받는다(값 레코드 VALUE 는 따로, 지금 pure 줄만). */
    static final Set<Kind> PLAIN_VALUE_KINDS = Set.of(Kind.PRIM, Kind.STRING, Kind.UUID, Kind.DIR, Kind.ENUM, Kind.VEC3, Kind.NBT, Kind.ITEM, Kind.TEXT, Kind.SOUND);

    /** 반환으로 받는 kind. */
    static final Set<Kind> RETURN_KINDS = Set.of(Kind.VOID, Kind.PRIM, Kind.STRING, Kind.UUID, Kind.VALUE, Kind.DIR, Kind.ENUM, Kind.VEC3, Kind.STATE, Kind.POS, Kind.NBT, Kind.ITEM, Kind.TEXT, Kind.SOUND, Kind.RANDOM, Kind.ENTITY_ARG);

    /**
     * 인스턴스 줄의 받는 쪽(머리줄 kind=)과 그 받는 쪽이 받는 검사. 중립 형식으로 건너는 self 칸과 서버 쪽 찾기는 PortGen 이 이 표로 만든다.
     * <ul>
     *   <li>block — 블록 종류 객체(기본 상태 번호 하나). 검사 pure·pos.</li>
     *   <li>entity — 월드에 있는 엔티티(api Entity 핸들). 검사 entity.</li>
     *   <li>child — 몹에 딸린 객체(내비게이션·이동/시선 제어 등). 껍데기가 쥔 몹의 서버 엔티티에서 머리줄 {@code via=<서버 몹 클래스>#<접근자>} 로 서버 객체를 찾는다.
     *       껍데기는 몹 껍데기가 그 접근자로 돌려준(묶인) 것만 받는다. 검사 entity(몹을 따라간다).</li>
     *   <li>level — 레벨 자신(api World). pos: 첫 BlockPos 칸의 주인 region 레벨이 받는다. any: 서버 월드·월드 서비스의 스레드 안전 값만(서버 클래스
     *       {@code world.World}·{@code block.LevelServices}).</li>
     *   <li>blockentity — 월드에 있는 블록 엔티티(짝 + 월드 + 제 자리). 검사 pos: 제 자리 칸의 주인 region 에서 서버 블록 엔티티를 받는다.</li>
     *   <li>chunk — 월드에 로드된 청크 보기(ChunkAccess·LevelChunk, api 월드 + 청크 좌표). 검사 pos: 그 청크의 주인 region 에서 서버 청크 칼럼을 받는다.</li>
     *   <li>value:v2 — 숨은 상태를 서버 객체 하나가 들고 스스로 잠그는 값 객체(설계 4.2 V2, 첫 줄은 월드 경계). shim 이 짝 열쇠(서버 객체, 또는 그 객체를
     *       가진 api 월드)를 내고 서버가 그 객체를 찾는다. 검사 any 만(서버 클래스는 {@link #VALUE_SERVER}, 부르는 서버 메서드는 {@code @PortAnyThread}).</li>
     *   <li>menu — 서버가 연 창의 보기(shim 이 플레이어 핸들 + 창 번호를 낸다). 서버가 그 플레이어의 창을 찾아 줄의 서버 클래스인지 확인한다. 검사 menu(첫 판은
     *       원시형·String 인자만 — 아이템·플레이어·컨테이너 kind 는 다음 PR).</li>
     * </ul>
     */
    public enum Recv {
        BLOCK("block", Set.of(Check.PURE, Check.POS)),
        ENTITY("entity", Set.of(Check.ENTITY)),
        CHILD("child", Set.of(Check.ENTITY)),
        LEVEL("level", Set.of(Check.POS, Check.ANY)),
        BLOCKENTITY("blockentity", Set.of(Check.POS)),
        /** 월드에 로드된 청크 보기(api 월드 + 청크 좌표). 검사 pos: 그 청크의 주인 region 에서 서버 청크 칼럼(world.ChunkColumn)이 받는다. 레벨 인자는 받지 않는다. */
        CHUNK("chunk", Set.of(Check.POS)),
        /**
         * 플레이어(api Player 핸들 → 서버 {@code entity.Player}). 검사 entity: 플레이어 주인 region 스레드에서(엔티티와 같은 규칙, 끊긴 플레이어는 남은 객체로 바로).
         * 줄 표지 menulock: 주인 스레드로 먼저 넘긴 뒤 그 플레이어 메뉴 잠금을 쥐고 부른다(설계 6.1 R1 — 잠근 채 다른 스레드를 기다리지 않는다).
         */
        PLAYER("player", Set.of(Check.ENTITY)),
        VALUE("value:v2", Set.of(Check.ANY)),
        /** 값 레코드(V1) 자신 — 중립 레코드로 복사해 넘기고 서버가 서버 레코드로 바꿔 부른다. 검사 pure(복사 값이라 스레드 소유가 없다). */
        RECORD("value", Set.of(Check.PURE)),
        MENU("menu", Set.of(Check.MENU)),
        /**
         * NMS ItemStack 자신(설계 kinds/item.md) — 그 순간 값(종류·개수·컴포넌트)을 api ItemStack 으로 복사해 넘기고 서버는 정적 메서드
         * {@code 서버클래스.메서드(서버 ItemStack, 인자…)} 를 부른다. 검사 pure(복사 값이라 스레드 소유가 없다). 줄 표지 write: 서버가 돌려준 새 서버
         * ItemStack 을 그 NMS 스택에 되쓴다(바닐라가 제 스택을 고치는 void 멤버).
         */
        ITEM("item", Set.of(Check.PURE)),
        /**
         * 서버가 연 창의 컨테이너 거울(설계 8.1, kinds/container.md) — shim 이 (주인 플레이어, 창 번호, 그 컨테이너를 쓰는 창 칸 하나)를 내고 서버가 그 칸의
         * 컨테이너를 찾는다. 검사 menu(창과 같은 잠금·스레드 규칙). NMS Container 는 인터페이스라 연결 줄을 만들지 않는다 — 손 거울(NmsMenus)이 스텁을 부른다.
         */
        CONTAINER("container", Set.of(Check.MENU));

        public final String kind;
        public final Set<Check> checks;

        Recv(String kind, Set<Check> checks) {
            this.kind = kind;
            this.checks = checks;
        }

        /** 머리줄 kind 의 받는 쪽(인스턴스 줄을 아직 받지 않는 kind 면 null). */
        public static Recv of(String kind) {
            for (Recv r : values()) if (r.kind.equals(kind)) return r;
            return null;
        }
    }

    /** 엔티티 인자로 받는 NMS 형식(플레이어는 아직 아님 — 서버 핸들이 달라 PortGuards 가 거절한다). */
    // K5: 플레이어 형식도 같은 kind(api 핸들 하나 — 서버 쪽은 받는 형식에 맞는지 PortGuards.entityArg 가 본다)
    static final Set<String> ENTITY_ARG_TYPES = Set.of("net/minecraft/world/entity/Entity", "net/minecraft/world/entity/LivingEntity", "net/minecraft/world/entity/Mob",
            "net/minecraft/world/entity/player/Player", "net/minecraft/server/level/ServerPlayer");

    /** check=any 를 받는 level 줄의 서버 클래스(모든 스레드에서 읽어도 되는 월드 값을 든 것). */
    static final Set<String> LEVEL_ANY_SERVER = Set.of("world.World", "block.LevelServices");

    /** kind=value:v2 의 서버 클래스 — 서버가 짝 열쇠에서 찾을 줄 아는 것(PortKinds.value). 늘릴 때는 그 찾기와 함께. */
    static final Set<String> VALUE_SERVER = Set.of("world.WorldBorder", "world.DimensionType");

    /** kind=player 의 서버 클래스 — 플레이어 핸들이 감싼 서버 플레이어(PortGuards.onPlayer 가 넘기는 것). */
    static final String PLAYER_SERVER = "entity.Player";

    /** 검사 종류(설계 6장). 만드는 것: pure·pos(P1), entity(받는 쪽 kind=entity), any(받는 쪽 kind=level 의 스레드 안전 월드 값). */
    public enum Check {
        PURE("pure"), POS("pos"), ANY("any"), MENU("menu"), ENTITY("entity"), DETACHED("detached");

        public final String text;

        Check(String text) { this.text = text; }

        static Check of(String s) {
            for (Check c : values()) if (c.text.equals(s)) return c;
            return null;
        }
    }

    /** 레벨 kind 로 보는 NMS 형식(내부 이름). 레벨+자리를 받는 블록 동작의 레벨 자리다. */
    static final Set<String> LEVEL_TYPES = Set.of(
            "net/minecraft/world/level/Level", "net/minecraft/server/level/ServerLevel", "net/minecraft/world/level/LevelAccessor",
            "net/minecraft/world/level/LevelReader", "net/minecraft/world/level/BlockGetter", "net/minecraft/world/level/WorldGenLevel",
            "net/minecraft/world/level/ServerLevelAccessor", "net/minecraft/world/level/CommonLevelAccessor", "net/minecraft/world/level/LevelWriter",
            "net/minecraft/world/level/SignalGetter", "net/minecraft/world/level/LevelSimulatedReader");
    static final String STATE_TYPE = "net/minecraft/world/level/block/state/BlockState";
    static final String POS_TYPE = "net/minecraft/core/BlockPos";
    static final String RANDOM_TYPE = "net/minecraft/util/RandomSource";
    static final String ITEM_TYPE = "net/minecraft/world/item/ItemStack";
    /** 창 줄의 칸·컨테이너 인자(받는 창의 칸 번호로 건넌다 — kinds/container.md). */
    static final String SLOT_TYPE = "net/minecraft/world/inventory/Slot";
    static final String CONTAINER_TYPE = "net/minecraft/world/Container";
    static final String BLOCK_TYPE = "net/minecraft/world/level/block/Block";
    static final String DIR_TYPE = "net/minecraft/core/Direction";
    static final String ORIENTATION_TYPE = "net/minecraft/world/level/redstone/Orientation";
    static final String VEC3_TYPE = "net/minecraft/world/phys/Vec3";
    static final String NBT_TYPE = "net/minecraft/nbt/CompoundTag";
    /** 글(api Text 로 건넌다). MutableComponent 반환도 같은 kind(Component.fromFurnace 가 MutableComponent). */
    static final Set<String> TEXT_TYPES = Set.of("net/minecraft/network/chat/Component", "net/minecraft/network/chat/MutableComponent");
    static final String SOUND_TYPE = "net/minecraft/sounds/SoundEvent";

    /** 받는 쪽 kind(머리줄 kind=). 인스턴스 줄을 받는 것은 {@link Recv} 의 것뿐. */
    static final Set<String> CLASS_KINDS = Set.of("block", "state", "menu", "slot", "container", "data", "blockentity", "chunk", "entity", "child", "level", "player", "item", "value");

    /** 머리줄 하나. nms·server 는 점 이름(server 는 org.domi.furnace.server. 뒤). */
    public record Cls(String where, String nms, String server, String kind, Set<String> flags, List<Member> members, String via, ValueDef value) {
        public String nmsSimple() { return nms.substring(nms.lastIndexOf('.') + 1); }

        public String serverSimple() { return server.substring(server.lastIndexOf('.') + 1); }

        public String serverFqcn() { return "org.domi.furnace.server." + server; }

        /** kind=child 의 via=<서버 몹 클래스>#<접근자> 중 몹 클래스(전체 이름). */
        public String viaOwnerFqcn() { return "org.domi.furnace.server." + via.substring(0, via.indexOf('#')); }

        public String viaAccessor() { return via.substring(via.indexOf('#') + 1); }
    }

    /**
     * 값 레코드(설계 4.2 V1) 선언. 성분 형식: 원시형(boolean·int·long …), String, UUID, Instant, bytes(byte[], 복사). 성분 이름은 NMS·서버 레코드가 같다
     * (접근자 이름 = 성분 이름 — 서버 레코드의 표준 생성자·접근자를 그대로 쓴다). neutral 은 api 중립 레코드의 전체 이름.
     */
    public record ValueDef(String where, String nms, String server, List<Comp> comps, String neutral) {
        public String nmsSimple() { return nms.substring(nms.lastIndexOf('.') + 1); }

        public String serverFqcn() { return "org.domi.furnace.server." + server; }

        public String neutralSimple() { return neutral.substring(neutral.lastIndexOf('.') + 1); }
    }

    /**
     * 열거형 선언(설계 port-kinds-batch C2): 줄 `enum <NMS 열거형> = <서버 열거형>`. 경계는 상수 이름(String)으로 건너고 양쪽이 {@code valueOf} 로 바꾼다.
     * NMS 열거형은 호환 계층이 컴파일 때 아는 손 shim 이어야 한다. 양쪽 상수 이름·순서는 시험(PortEnumNamesTest)이 본다.
     */
    public record EnumDef(String where, String nms, String server) {
        /** 서버 열거형의 소스 이름(안쪽 클래스는 점으로). */
        public String serverFqcn() { return "org.domi.furnace.server." + server.replace('$', '.'); }
    }

    /** 값 레코드 성분 하나(java 형식 이름 그대로: int, String, java.util.UUID, java.time.Instant, byte[]). */
    public record Comp(String name, String type) {}

    static final Map<String, String> COMP_TYPES = Map.ofEntries(
            Map.entry("boolean", "boolean"), Map.entry("byte", "byte"), Map.entry("short", "short"), Map.entry("int", "int"), Map.entry("long", "long"),
            Map.entry("float", "float"), Map.entry("double", "double"), Map.entry("char", "char"), Map.entry("String", "String"),
            Map.entry("UUID", "java.util.UUID"), Map.entry("Instant", "java.time.Instant"), Map.entry("bytes", "byte[]"));

    /** 멤버 줄 하나. name 은 평문 이름 또는 #지문, desc 는 NMS 서술자. */
    public record Member(String where, boolean isStatic, String name, String desc, String serverName, Check check, Set<String> flags,
            List<String> params, String ret, List<ValueDef> pvals, ValueDef rval, List<EnumDef> penums, EnumDef renum) {
        /** 인자 i 의 kind(값 레코드면 VALUE, 선언한 열거형이면 ENUM). */
        public Kind pk(int i) { return pvals.get(i) != null ? Kind.VALUE : penums.get(i) != null ? Kind.ENUM : kindOf(params.get(i)); }

        /** 반환 kind(값 레코드면 VALUE, 선언한 열거형이면 ENUM). */
        public Kind rk() { return rval != null ? Kind.VALUE : renum != null ? Kind.ENUM : kindOf(ret); }

        public String text() { return (isStatic ? "static " : "") + name + desc; }

        /** 월드 밖 엔티티도 받는 줄인가({@code detached=read}·{@code detached=write}). */
        public boolean detached() { return flags.contains("detached=read") || flags.contains("detached=write"); }
    }

    public final String file;
    public final int area;
    public final String areaName;
    public final String version;
    public final List<Cls> classes = new ArrayList<>();
    /** 값 레코드 선언(NMS 점 이름 → 정의). 줄 `value <NMS 클래스> = <서버 클래스> 성분:형식 …`. */
    public final Map<String, ValueDef> values = new java.util.LinkedHashMap<>();
    /** 열거형 선언(NMS 점 이름 → 정의). 줄 `enum <NMS 열거형> = <서버 열거형>`. */
    public final Map<String, EnumDef> enums = new java.util.LinkedHashMap<>();
    public final List<String> problems = new ArrayList<>();

    private PortSpec(String file, int area, String areaName, String version) {
        this.file = file;
        this.area = area;
        this.areaName = areaName;
        this.version = version;
    }

    /** 영역 이름에서 만든 형식 이름 조각: item-inventory → ItemInventory. */
    public String camel() {
        StringBuilder b = new StringBuilder();
        for (String p : areaName.split("-")) if (!p.isEmpty()) b.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        return b.toString();
    }

    /** 폴더의 *.ports 를 이름 순으로. 폴더가 없으면 빈 목록. */
    public static List<PortSpec> readDir(Path dir) throws IOException {
        List<PortSpec> out = new ArrayList<>();
        if (dir == null || !Files.isDirectory(dir)) return out;
        try (var s = Files.list(dir)) {
            for (Path p : s.filter(x -> x.toString().endsWith(".ports")).sorted().toList()) {
                out.add(parse(p.getFileName().toString(), Files.readAllLines(p, StandardCharsets.UTF_8)));
            }
        }
        return out;
    }

    private static final Pattern FILE = Pattern.compile("(\\d+)-([a-z][a-z0-9-]*)\\.ports");
    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern FINGERPRINT = Pattern.compile("#[0-9a-f]{10}");

    public static PortSpec parse(String file, List<String> text) {
        Matcher fm = FILE.matcher(file);
        PortSpec spec;
        if (!fm.matches()) {
            spec = new PortSpec(file, -1, "invalid", "?");
            spec.problems.add(file + ": file name must be <area number>-<area name>.ports (see fill-areas.txt)");
            return spec;
        }
        String version = "?";
        String first = text.isEmpty() ? "" : text.get(0).strip();
        String[] h = first.split("\\s+");
        spec = new PortSpec(file, Integer.parseInt(fm.group(1)), fm.group(2), h.length > 2 ? h[2] : version);
        if (h.length < 4 || !h[0].equals(MAGIC) || !h[1].equals(String.valueOf(FORMAT)) || !h[3].equals("area=" + spec.area)) {
            spec.problems.add(file + ":1: first line must be '" + MAGIC + " " + FORMAT + " <version> area=" + spec.area + "'");
            return spec;
        }
        // 값 레코드 선언을 먼저 읽는다(줄의 인자·반환 형식이 어디서든 그 선언을 쓴다)
        for (int i = 1; i < text.size(); i++) {
            String s = text.get(i).replace("\r", "").strip();
            if (s.startsWith("value ")) spec.parseValue(file + ":" + (i + 1), s.substring(6).strip());
            if (s.startsWith("enum ")) spec.parseEnum(file + ":" + (i + 1), s.substring(5).strip());
        }
        for (ValueDef v : spec.values.values()) {
            for (Comp c : v.comps()) {
                String ref = c.type().startsWith("value:") ? c.type().substring(6) : c.type().startsWith("list:") ? c.type().substring(5) : null;
                if (ref != null && !spec.values.containsKey(ref)) spec.problems.add(v.where() + ": component " + c.name() + " refers to value record " + ref + " that has no 'value' line in this file");
            }
        }
        Cls cls = null;
        for (int i = 1; i < text.size(); i++) {
            String where = file + ":" + (i + 1);
            String s = text.get(i).replace("\r", "").strip();
            if (s.equals("#") || s.startsWith("# ")) continue;
            int hash = s.indexOf(" # ");
            if (hash >= 0) s = s.substring(0, hash).strip();
            if (s.isEmpty()) continue;
            if (s.startsWith("value ") || s.startsWith("enum ")) {
                cls = null;
                continue;
            }
            if (s.startsWith("class ")) {
                cls = spec.parseClass(where, s.substring(6).strip());
                if (cls != null) spec.classes.add(cls);
                continue;
            }
            if (cls == null) {
                spec.problems.add(where + ": member line before any (valid) class line");
                continue;
            }
            Member m = spec.parseMember(where, cls, s);
            if (m != null) cls.members.add(m);
        }
        spec.checkNames();
        return spec;
    }

    private void parseValue(String where, String s) {
        int eq = s.indexOf('=');
        String[] rest = eq <= 0 ? new String[0] : s.substring(eq + 1).strip().split("\\s+");
        if (eq <= 0 || rest.length < 2) {
            problems.add(where + ": value line must be 'value <NMS record> = <server record> <component>:<type> ...' (types: " + String.join(", ", new java.util.TreeSet<>(COMP_TYPES.keySet())) + ")");
            return;
        }
        String nms = s.substring(0, eq).strip(), server = rest[0];
        if (!nms.matches("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*\\.[A-Z][A-Za-z0-9]*") || !server.matches("[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*\\.[A-Z][A-Za-z0-9]*")) {
            problems.add(where + ": bad record names (NMS dotted name, server name written after org.domi.furnace.server.): " + s);
            return;
        }
        List<Comp> comps = new ArrayList<>();
        for (int k = 1; k < rest.length; k++) {
            int c = rest[k].indexOf(':');
            String raw = c < 0 ? "" : rest[k].substring(c + 1);
            // value:<NMS 레코드>·list:<NMS 레코드> — 다른 값 레코드를 성분으로(그 선언이 이 영역 파일에 있어야 한다 — parse 가 뒤에 확인)
            String t = raw.startsWith("value:") || raw.startsWith("list:") ? raw : c < 0 ? null : COMP_TYPES.get(raw);
            if (c <= 0 || t == null || !IDENT.matcher(rest[k].substring(0, c)).matches()) {
                problems.add(where + ": bad component '" + rest[k] + "' (name:type, types: " + String.join(", ", new java.util.TreeSet<>(COMP_TYPES.keySet())) + ")");
                return;
            }
            comps.add(new Comp(rest[k].substring(0, c), t));
        }
        if (values.containsKey(nms)) {
            problems.add(where + ": duplicate value record " + nms);
            return;
        }
        String simple = nms.substring(nms.lastIndexOf('.') + 1);
        values.put(nms, new ValueDef(where, nms, server, List.copyOf(comps), "org.domi.furnace.api.internal.port." + camel() + "Port." + simple));
    }

    private void parseEnum(String where, String s) {
        int eq = s.indexOf('=');
        String nms = eq <= 0 ? "" : s.substring(0, eq).strip(), server = eq <= 0 ? "" : s.substring(eq + 1).strip();
        if (!nms.matches("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*\\.[A-Z][A-Za-z0-9]*(\\$[A-Z][A-Za-z0-9]*)*")
                || !server.matches("[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*\\.[A-Z][A-Za-z0-9]*(\\$[A-Z][A-Za-z0-9]*)*")) {
            problems.add(where + ": enum line must be 'enum <NMS enum> = <server enum, written after org.domi.furnace.server.>': " + s);
            return;
        }
        if (nms.replace('.', '/').equals(DIR_TYPE)) {
            problems.add(where + ": Direction has its own kind (dir, server int numbering) - do not declare it as an enum");
            return;
        }
        if (enums.containsKey(nms) || values.containsKey(nms)) {
            problems.add(where + ": duplicate enum/value declaration " + nms);
            return;
        }
        enums.put(nms, new EnumDef(where, nms, server));
    }

    /** 서술자 한 칸이 선언된 열거형이면 그 정의, 아니면 null. */
    private EnumDef enumOf(String t) {
        if (t.length() < 3 || !t.startsWith("L") || !t.endsWith(";")) return null;
        return enums.get(t.substring(1, t.length() - 1).replace('/', '.'));
    }

    /** 서술자 한 칸(Lnet/minecraft/…/X;)이 선언된 값 레코드면 그 정의, 아니면 null. */
    private ValueDef valueOf(String t) {
        if (t.length() < 3 || !t.startsWith("L") || !t.endsWith(";")) return null;
        return values.get(t.substring(1, t.length() - 1).replace('/', '.'));
    }

    private Cls parseClass(String where, String s) {
        int eq = s.indexOf('=');
        if (eq <= 0) {
            problems.add(where + ": class line must be 'class <NMS class> = <server class> kind=<kind> [flags]'");
            return null;
        }
        String nms = s.substring(0, eq).strip();
        String[] rest = s.substring(eq + 1).strip().split("\\s+");
        String server = rest[0];
        if (server.startsWith("org.domi.") || !server.matches("[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*\\.[A-Z][A-Za-z0-9]*(\\$[A-Z][A-Za-z0-9]*)*")) {
            problems.add(where + ": server class must be written after org.domi.furnace.server. (e.g. block.types.CropBlock): " + server);
            return null;
        }
        String kind = null;
        Set<String> flags = new LinkedHashSet<>();
        String via = null;
        for (int k = 1; k < rest.length; k++) {
            if (rest[k].startsWith("kind=")) kind = rest[k].substring(5);
            else if (rest[k].startsWith("via=")) via = rest[k].substring(4);
            else if (rest[k].equals("hook") || rest[k].equals("value")) flags.add(rest[k]);
            else {
                problems.add(where + ": unknown class word " + rest[k]);
                return null;
            }
        }
        if (kind == null || !CLASS_KINDS.contains(kind.startsWith("value") ? "value" : kind)) {
            problems.add(where + ": class line needs kind=<" + String.join("|", new java.util.TreeSet<>(CLASS_KINDS)) + ">: " + s);
            return null;
        }
        if (!flags.isEmpty()) {
            problems.add(where + ": '" + String.join(" ", flags) + "' (hooked subclasses, value records) is not available yet - port bridge P2/P4");
            return null;
        }
        boolean child = kind.equals("child");
        if (child && (via == null || !via.matches("[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*\\.[A-Z][A-Za-z0-9]*#[a-z][A-Za-z0-9]*"))) {
            problems.add(where + ": kind=child needs via=<server owner class>#<accessor> (e.g. via=entity.Mob#getNavigation): " + s);
            return null;
        }
        if (!child && via != null) {
            problems.add(where + ": via= is only for kind=child");
            return null;
        }
        ValueDef self = values.get(nms);
        if (kind.equals("value") && self != null && !self.server().equals(server)) {
            problems.add(where + ": class " + nms + " is declared as a value record of " + self.server() + ", not " + server);
            return null;
        }
        return new Cls(where, nms, server, kind, flags, new ArrayList<>(), via, self);
    }

    private Member parseMember(String where, Cls cls, String s) {
        int arrow = s.indexOf("->");
        if (arrow < 0) {
            problems.add(where + ": member line needs '->'");
            return null;
        }
        String left = s.substring(0, arrow).strip();
        boolean isStatic = left.startsWith("static ");
        if (isStatic) left = left.substring(7).strip();
        int p = left.indexOf('(');
        if (p <= 0) {
            problems.add(where + ": member needs a full descriptor: " + left);
            return null;
        }
        String name = left.substring(0, p), desc = left.substring(p);
        if (!IDENT.matcher(name).matches() && !FINGERPRINT.matcher(name).matches() && !name.equals("<init>")) {
            problems.add(where + ": member name must be a plain name or a #fingerprint: " + name);
            return null;
        }
        List<String> params = new ArrayList<>();
        String ret = parseDesc(desc, params);
        if (ret == null) {
            problems.add(where + ": bad descriptor " + desc);
            return null;
        }
        String[] right = s.substring(arrow + 2).strip().split("\\s+");
        String serverName = right[0];
        if (name.equals("<init>") || serverName.startsWith("new(")) {
            problems.add(where + ": constructor lines (new(...)) are not available yet - port bridge P2");
            return null;
        }
        if (!IDENT.matcher(serverName).matches()) {
            problems.add(where + ": server method must be a plain name: " + serverName);
            return null;
        }
        Check check = null;
        Set<String> flags = new LinkedHashSet<>();
        for (int k = 1; k < right.length; k++) {
            String w = right[k];
            if (w.startsWith("check=")) {
                check = Check.of(w.substring(6));
                if (check == null) {
                    problems.add(where + ": unknown check " + w.substring(6) + " (pure, pos, any, menu, entity, detached)");
                    return null;
                }
            } else if (w.equals("live") || w.equals("copy") || w.equals("same") || w.equals("menulock") || w.equals("write") || w.equals("hand") || w.equals("players") || w.startsWith("live=") || w.startsWith("inout=") || w.startsWith("null=") || w.startsWith("outside=")
                    || w.equals("detached=read") || w.equals("detached=write")) flags.add(w);
            else {
                problems.add(where + ": unknown word " + w);
                return null;
            }
        }
        if (check == null) {
            problems.add(where + ": member line needs check=<pure|pos|any|menu|entity|detached>");
            return null;
        }
        List<ValueDef> pvals = new ArrayList<>();
        List<EnumDef> penums = new ArrayList<>();
        for (String t : params) {
            pvals.add(valueOf(t));
            penums.add(enumOf(t));
        }
        Member m = new Member(where, isStatic, name, desc, serverName, check, flags, List.copyOf(params), ret, pvals, valueOf(ret), penums, enumOf(ret));
        return validate(cls, m) ? m : null;
    }

    /** 설계 5·6장 규칙. 어기면 문제를 적고 false. */
    private boolean validate(Cls cls, Member m) {
        int before = problems.size();
        String w = m.where();
        // [검토 5] ItemStack 을 돌려주면 live(바닐라가 든 객체) 또는 copy(새 객체)를 반드시 적는다
        boolean retItem = m.rk() == Kind.ITEM;
        String setter = liveSetter(m);
        boolean live = m.flags().contains("live") || setter != null, copy = m.flags().contains("copy");
        if (retItem && !live && !copy) problems.add(w + ": a line returning ItemStack must say live (vanilla returns the object it holds) or copy (a new object)");
        if (live && copy) problems.add(w + ": live and copy together");
        if ((live || copy) && !retItem) problems.add(w + ": live/copy only go on lines returning ItemStack");
        for (String f : m.flags()) {
            if (!f.startsWith("outside=")) continue;
            // 월드 가로 ±3천만 밖 칸은 바닐라가 지역 검사 없이 정해진 값을 돌려주는 줄(LevelReader.getMaxLocalRawBrightness 의 15)
            if (m.check() != Check.POS || !"I".equals(m.ret())) problems.add(w + ": outside=<int> only goes on check=pos lines returning int");
            try { Integer.parseInt(f.substring(8)); } catch (NumberFormatException e) { problems.add(w + ": outside= needs an int"); }
        }
        // [설계 port-kinds K2] live(바닐라가 든 객체를 돌려줌)는 메뉴 거울(P2b)과 함께 — 지금은 copy 만
        Recv lrecv = m.isStatic() ? null : Recv.of(cls.kind());
        if (setter != null) {
            // live=<서버 설정자>: 창이 든 칸 하나(커서 칸 getCarried 등) — 돌려준 스택을 고치면 그 값이 아직 expect 일 때 설정자로 되쓴다
            if (m.flags().contains("live")) problems.add(w + ": live and live=<setter> together");
            if (!(lrecv == Recv.MENU && m.params().isEmpty() && m.check() == Check.MENU) || !retItem)
                problems.add(w + ": live=<setter> only goes on kind=menu check=menu lines taking no arguments and returning ItemStack (the window's own held stack, like getCarried)");
            if (setter.isEmpty() || !Character.isJavaIdentifierStart(setter.charAt(0)) || !setter.chars().allMatch(Character::isJavaIdentifierPart))
                problems.add(w + ": live=<setter> needs a server method name");
        } else if (live && retItem && !(lrecv == Recv.CONTAINER && m.params().equals(List.of("I")))) {
            problems.add(w + ": 'live' item returns are only available on kind=container lines taking the slot number (I) - the stack writes back to that container slot;"
                    + " use copy only if vanilla returns a new stack");
        }
        Set<Integer> inouts = new java.util.HashSet<>();
        for (String f : m.flags()) {
            if (f.equals("same")) problems.add(w + ": '" + f + "' is not available yet - port bridge P2/P4");
            if (!f.startsWith("inout=")) continue;
            int i;
            try { i = Integer.parseInt(f.substring(6)); } catch (NumberFormatException e) { i = -1; }
            // V3 되쓰기는 NBT 인자만(바닐라가 넘겨받은 묶음 태그에 써 넣는 멤버 — addAdditionalSaveData 류)
            if (i < 0 || i >= m.params().size() || m.pk(i) != Kind.NBT) problems.add(w + ": inout=<n> needs the number of a CompoundTag argument (0-based): " + f);
            else if (!inouts.add(i)) problems.add(w + ": duplicate " + f);
        }
        Set<Integer> nulls = new java.util.HashSet<>();
        for (String f : m.flags()) {
            if (!f.startsWith("null=")) continue;
            int i;
            try { i = Integer.parseInt(f.substring(5)); } catch (NumberFormatException e) { i = -1; }
            // null 허용(2026-12-06): 바닐라가 null 을 받는 엔티티 인자 — 호환·서버 양쪽에서 null 을 그대로 넘긴다(없으면 NullPointerException)
            if (i < 0 || i >= m.params().size() || m.pk(i) != Kind.ENTITY_ARG) problems.add(w + ": null=<n> needs the number of an entity argument (0-based): " + f);
            else if (!nulls.add(i)) problems.add(w + ": duplicate " + f);
        }
        Recv recv = m.isStatic() ? null : Recv.of(cls.kind());
        if (!m.isStatic() && recv == null) problems.add(w + ": instance lines on kind=" + cls.kind() + " are not available yet - port bridge P2/P4");
        if (recv != null && !recv.checks.contains(m.check())) {
            problems.add(w + ": instance lines on kind=" + cls.kind() + " use check=" + String.join("|", recv.checks.stream().map(c -> c.text).sorted().toList()));
        }
        if (m.check() == Check.MENU && recv != Recv.MENU && recv != Recv.CONTAINER) problems.add(w + ": check=menu needs an instance line on a kind=menu or kind=container class");
        if (m.check() == Check.ENTITY && recv != Recv.ENTITY && recv != Recv.CHILD && recv != Recv.PLAYER) {
            problems.add(w + ": check=entity needs an instance line on a kind=entity, kind=child or kind=player class");
        }
        if (m.flags().contains("players") && (recv != Recv.ENTITY || m.check() != Check.ENTITY || m.isStatic())) {
            problems.add(w + ": players only goes on instance check=entity lines of a kind=entity class");
        }
        if (m.detached()) {
            if (recv != Recv.ENTITY || m.check() != Check.ENTITY || m.isStatic()) problems.add(w + ": detached=read|write only goes on instance check=entity lines of a kind=entity class");
            if (m.flags().contains("detached=read") && m.flags().contains("detached=write")) problems.add(w + ": detached=read and detached=write exclude each other");
            if (m.flags().contains("detached=read") && m.ret().equals("V")) problems.add(w + ": detached=read needs a return value (a void method changes something: detached=write)");
            for (int i = 0; i < m.params().size(); i++) {
                if (m.pk(i) == Kind.ENTITY_ARG) problems.add(w + ": detached=read|write takes no entity arguments (they belong to a world)");
            }
        }
        if (recv == Recv.PLAYER && !PLAYER_SERVER.equals(cls.server())) problems.add(w + ": kind=player needs server class " + PLAYER_SERVER + ", not " + cls.server());
        // kind=item 되쓰기: 서버 정적 메서드가 새 서버 ItemStack 을 돌려주고 호환이 그 NMS 스택에 되쓴다 — 바닐라 반환이 없는(void) 멤버만
        if (m.flags().contains("write") && recv != Recv.ITEM) problems.add(w + ": write only goes on kind=item instance lines (the new server stack is written back to the NMS stack)");
        if (m.flags().contains("write") && !"V".equals(m.ret())) problems.add(w + ": write lines must return void in vanilla (the server method returns the new stack instead)");
        if (m.flags().contains("menulock") && recv != Recv.PLAYER) problems.add(w + ": menulock only goes on kind=player lines (the player's menu lock is held on its owning thread)");
        if (recv == Recv.RECORD && cls.value() == null) {
            problems.add(w + ": instance lines on kind=value need a 'value " + cls.nms() + " = ...' declaration (the neutral record the bridge copies it into)");
        }
        if (m.check() == Check.ANY && recv != Recv.LEVEL && recv != Recv.VALUE) {
            problems.add(w + ": check=any is only for instance lines on kind=level (thread-safe world values) or kind=value:v2 (self-locking value objects)");
        }
        if (recv == Recv.VALUE && !VALUE_SERVER.contains(cls.server())) {
            problems.add(w + ": kind=value:v2 needs a server class the bridge can find from a peer key (" + String.join(", ", new java.util.TreeSet<>(VALUE_SERVER))
                    + "), not " + cls.server());
        }
        // kind 들
        int levels = 0, poses = 0;
        for (int i = 0; i < m.params().size(); i++) {
            Kind k = m.pk(i);
            if (k == Kind.LEVEL) levels++;
            if (k == Kind.POS) poses++;
            // K5: 엔티티 인자는 region 스레드에서 도는 줄(pos·entity)에서만 — 다른 region 의 엔티티는 빌린다(RegionBorrow)
            if (k == Kind.ENTITY_ARG && m.check() != Check.POS && m.check() != Check.ENTITY && m.check() != Check.MENU) problems.add(w + ": an entity argument needs check=pos, check=entity or check=menu (the line must run on an owner thread or under the menu lock)");
            if (k == Kind.OTHER) problems.add(w + ": no port kind for argument type " + m.params().get(i) + " yet");
            // 칸·컨테이너 인자는 받는 창의 칸 번호로 건넌다 — 창 줄에서만(같은 창의 것만, 다른 창이면 호환이 거절)
            if ((k == Kind.SLOT || k == Kind.CONTAINER) && recv != Recv.MENU) problems.add(w + ": Slot and Container arguments need an instance line on a kind=menu class (they are found in that window)");
        }
        Kind rk = m.rk();
        if (!RETURN_KINDS.contains(rk)) problems.add(w + ": no port kind for return type " + m.ret() + " yet");
        if (rk == Kind.ENTITY_ARG && m.check() != Check.POS && m.check() != Check.ENTITY) problems.add(w + ": an entity return needs check=pos or check=entity (the handle is made on a region thread)");
        // 값 레코드는 복사 값이라 스레드 소유가 없다 — pure 줄에서만(소유가 필요한 줄에 섞이면 그 kind 를 처음 쓰는 PR 에서)
        boolean usesValue = rk == Kind.VALUE;
        for (int i = 0; i < m.params().size(); i++) usesValue |= m.pk(i) == Kind.VALUE;
        if (usesValue && m.check() != Check.PURE) problems.add(w + ": value records are only passed on check=pure lines for now");
        switch (m.check()) {
            case PURE -> { if (levels > 0) problems.add(w + ": check=pure cannot take a level argument (it is not pure)"); }
            case POS -> {
                if (recv == Recv.LEVEL) {
                    // 받는 쪽이 레벨이다 — 첫 BlockPos 칸의 주인 region 레벨이 받는다
                    if (poses == 0 || levels != 0) problems.add(w + ": check=pos on kind=level needs a BlockPos and no other level argument (the receiver is the level)");
                } else if (recv == Recv.CHUNK) {
                    if (levels != 0) problems.add(w + ": check=pos on kind=chunk takes no level argument (the chunk's own level and position are used)");
                } else if (recv == Recv.BLOCKENTITY) {
                    // 받는 쪽 제 자리가 칸이다 — 다른 레벨을 받는 줄은 그 레벨이 받는 쪽 레벨과 같다는 보장이 없어 아직 받지 않는다
                    if (levels != 0) problems.add(w + ": check=pos on kind=blockentity takes no level argument (the block entity's own level and position are used)");
                } else if (poses == 0 || levels != 1) {
                    problems.add(w + ": check=pos needs exactly one level argument and a BlockPos (the level is taken at the first BlockPos)");
                }
            }
            case ANY -> {
                if (recv == Recv.LEVEL && !LEVEL_ANY_SERVER.contains(cls.server())) {
                    problems.add(w + ": check=any on kind=level needs server class " + String.join(" or ", new java.util.TreeSet<>(LEVEL_ANY_SERVER))
                            + " (values every thread may read), not " + cls.server());
                }
                for (int i = 0; i < m.params().size(); i++) {
                    if (!PLAIN_VALUE_KINDS.contains(m.pk(i)) && m.pk(i) != Kind.POS) problems.add(w + ": check=any takes only primitive and String arguments, value kinds (UUID, dir, enum, vec3, nbt, item, text, sound) and pos (data only), not " + m.params().get(i));
                }
            }
            case ENTITY -> {
                // 인자는 값뿐(다른 엔티티·레벨을 받는 줄은 그 kind 를 처음 쓰는 PR 에서). 레벨 없는 BlockPos 는 좌표 값이라 받는다(서버 block.Pos)
                for (int i = 0; i < m.params().size(); i++) {
                    if (!PLAIN_VALUE_KINDS.contains(m.pk(i)) && m.pk(i) != Kind.POS && m.pk(i) != Kind.ENTITY_ARG && !ownLevel(m, i)) {
                        problems.add(w + ": check=" + m.check().text + " takes only primitive and String arguments, value kinds (UUID, dir, enum, vec3, nbt, item, text, sound, BlockPos) and entities for now, not " + m.params().get(i));
                    }
                }
            }
            case MENU -> {
                // 값 kind·레벨 없는 BlockPos·엔티티(플레이어 — 서버 MenuPlayer 면 연결의 것, 다른 플레이어는 그 메뉴 잠금도 쥔다, PortGuards.menuPlayerArg)
                for (int i = 0; i < m.params().size(); i++) {
                    Kind k = m.pk(i);
                    if (!PLAIN_VALUE_KINDS.contains(k) && k != Kind.POS && k != Kind.ENTITY_ARG && k != Kind.SLOT && k != Kind.CONTAINER) {
                        problems.add(w + ": check=menu takes only primitive and String arguments, value kinds, BlockPos, players/entities and Slot/Container of the window for now, not " + m.params().get(i));
                    }
                }
            }
            default -> problems.add(w + ": check=" + m.check().text + " is not available yet - port bridge P2");
        }
        if (levels > 0 && m.check() != Check.POS && (levels > 1 || m.check() != Check.ENTITY)) problems.add(w + ": a level argument needs check=pos (check=entity takes one ServerLevel, the entity's own)");
        return problems.size() == before;
    }

    /** 같은 클래스 줄 겹침, 다리 이름 겹침. */
    private void checkNames() {
        Map<String, String> bridge = new HashMap<>();
        Map<String, String> serverOwner = new HashMap<>();
        for (Cls c : classes) {
            String prevOwner = serverOwner.putIfAbsent(c.serverSimple(), c.server());
            if (prevOwner != null && !prevOwner.equals(c.server())) problems.add(c.where() + ": two server classes named " + c.serverSimple() + " in one area - bridge names would clash");
            Set<String> seen = new java.util.HashSet<>();
            for (Member m : c.members()) {
                if (!seen.add(m.name() + m.desc())) problems.add(m.where() + ": duplicate line for " + c.nms() + "#" + m.name() + m.desc());
                String key = bridgeName(c, m) + neutralDesc(c, m);
                String prev = bridge.put(key, m.where());
                if (prev != null) problems.add(m.where() + ": bridge method " + bridgeName(c, m) + " clashes with " + prev + " (same server name and neutral arguments)");
            }
        }
    }

    /** api 인터페이스 메서드 이름: 서버 클래스 이름(첫 글자 소문자) + $ + 서버 메서드 이름. */
    /** 표지 live=<서버 설정자> 의 설정자 이름(없으면 null). */
    public static String liveSetter(Member m) {
        for (String f : m.flags()) if (f.startsWith("live=")) return f.substring(5);
        return null;
    }

    public static String bridgeName(Cls c, Member m) {
        String s = c.serverSimple().replace('$', '_');
        return Character.toLowerCase(s.charAt(0)) + s.substring(1) + "$" + m.serverName();
    }

    /** check=entity 줄의 ServerLevel 칸(1.21.2~ 엔티티 메서드 첫 인자): 그 엔티티의 레벨이어야 하고(호환이 확인) 서버로 건너지 않는다 — 서버 메서드는 제 레벨을 쓴다. */
    static boolean ownLevel(Member m, int i) {
        return m.check() == Check.ENTITY && m.params().get(i).equals("Lnet/minecraft/server/level/ServerLevel;");
    }

    /** 중립 인자 꼴(겹침 판정용). */
    static String neutralDesc(Cls c, Member m) {
        StringBuilder b = new StringBuilder("(");
        if (!m.isStatic()) b.append(switch (Recv.of(c.kind())) {
            case ENTITY, CHILD -> "E";
            case PLAYER -> "P";
            case LEVEL -> "W";
            case BLOCKENTITY -> "OWIII";
            case CHUNK -> "WII";
            case VALUE -> "O";
            case RECORD -> "V" + c.value().nms();
            case MENU -> "PI";
            case ITEM -> "ApiItemStack";
            case CONTAINER -> "PII";
            default -> "I";
        });
        for (int i = 0; i < m.params().size(); i++) b.append(switch (m.pk(i)) {
            case VALUE -> "V" + m.pvals().get(i).nms();
            case DIR, ORIENTATION -> "I";
            case ENUM -> "Ljava/lang/String;";
            case VEC3 -> "Vector3d";
            case NBT -> "NbtCompound";
            case ITEM -> "ApiItemStack";
            case TEXT -> "Text";
            case SOUND -> "Ljava/lang/String;";
            case POS -> "III";
            case STATE, BLOCK -> "I";
            case ENTITY_ARG -> "E";
            case LEVEL -> ownLevel(m, i) ? "" : "W";
            case RANDOM -> "R";
            case SLOT -> "Sl";
            case CONTAINER -> "Ct";
            default -> m.params().get(i);
        });
        return b.append(')').toString();
    }

    public static Kind kindOf(String t) {
        if (t.equals("V")) return Kind.VOID;
        if (t.length() == 1) return Kind.PRIM;
        if (t.equals("Ljava/lang/String;")) return Kind.STRING;
        if (t.equals("Ljava/util/UUID;")) return Kind.UUID;
        if (!t.startsWith("L")) return Kind.OTHER;
        String n = t.substring(1, t.length() - 1);
        if (n.equals(STATE_TYPE)) return Kind.STATE;
        if (n.equals(POS_TYPE)) return Kind.POS;
        if (n.equals(RANDOM_TYPE)) return Kind.RANDOM;
        if (n.equals(ITEM_TYPE)) return Kind.ITEM;
        if (n.equals(SLOT_TYPE)) return Kind.SLOT;
        if (n.equals(CONTAINER_TYPE)) return Kind.CONTAINER;
        if (n.equals(BLOCK_TYPE)) return Kind.BLOCK;
        if (n.equals(DIR_TYPE)) return Kind.DIR;
        if (n.equals(ORIENTATION_TYPE)) return Kind.ORIENTATION;
        if (n.equals(VEC3_TYPE)) return Kind.VEC3;
        if (n.equals(NBT_TYPE)) return Kind.NBT;
        if (TEXT_TYPES.contains(n)) return Kind.TEXT;
        if (n.equals(SOUND_TYPE)) return Kind.SOUND;
        if (LEVEL_TYPES.contains(n)) return Kind.LEVEL;
        if (ENTITY_ARG_TYPES.contains(n)) return Kind.ENTITY_ARG;
        return Kind.OTHER;
    }

    /** 서술자를 인자 목록과 반환으로 나눈다. 틀리면 null. */
    static String parseDesc(String desc, List<String> params) {
        if (!desc.startsWith("(")) return null;
        int i = 1;
        while (i < desc.length() && desc.charAt(i) != ')') {
            int end = typeEnd(desc, i);
            if (end < 0) return null;
            params.add(desc.substring(i, end));
            i = end;
        }
        if (i >= desc.length()) return null;
        String ret = desc.substring(i + 1);
        if (ret.equals("V")) return ret;
        return typeEnd(ret, 0) == ret.length() ? ret : null;
    }

    private static int typeEnd(String s, int i) {
        if (i >= s.length()) return -1;
        char c = s.charAt(i);
        if ("ZBCSIJFD".indexOf(c) >= 0) return i + 1;
        if (c == '[') return typeEnd(s, i + 1);
        if (c == 'L') {
            int semi = s.indexOf(';', i);
            return semi < 0 ? -1 : semi + 1;
        }
        return -1;
    }

    /** 원시 서술자 글자 → 자바 형식 이름. */
    static String primName(String t) {
        return switch (t) {
            case "Z" -> "boolean";
            case "B" -> "byte";
            case "C" -> "char";
            case "S" -> "short";
            case "I" -> "int";
            case "J" -> "long";
            case "F" -> "float";
            case "D" -> "double";
            case "V" -> "void";
            default -> throw new IllegalArgumentException(t);
        };
    }
}
