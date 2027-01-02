// 이식 다리 생성기 — 같은 .ports 명세에서 세 모듈의 생성물을 만든다(설계 docs/roadmap/port-bridge-2026-11-27.md 2·5장).
//   api    → org.domi.furnace.api.internal.port.<Area>Port        중립 형식만 쓰는 인터페이스
//   server → org.domi.furnace.server.port.gen.<Area>PortImpl      첫 호출 PortGuards → kind 바꾸기 → 서버 메서드 + META-INF/services 줄
//   compat → org.domi.furnace.compat.nms.port.gen.<Area>Ports     @LinkTarget(check="port") 정적 스텁 + <영역>.ports.links(FullShells 가 읽는 연결 줄)
// 생성기는 서버 서술자를 모른다(설계 [검토 8]): 서버 메서드를 이름으로 부르기만 하고 겹치기 고르기·서술자 검사는 javac 가 한다.
package org.domi.furnace.portgen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.portgen.PortSpec.Cls;
import org.domi.furnace.portgen.PortSpec.Comp;
import org.domi.furnace.portgen.PortSpec.Kind;
import org.domi.furnace.portgen.PortSpec.ValueDef;
import org.domi.furnace.portgen.PortSpec.Member;
import org.domi.furnace.portgen.PortSpec.Recv;

public final class PortGen {

    static final String API_PKG = "org.domi.furnace.api.internal.port";
    static final String SERVER_PKG = "org.domi.furnace.server.port.gen";
    static final String COMPAT_PKG = "org.domi.furnace.compat.nms.port.gen";
    static final String WORLD = "org.domi.furnace.api.world.World";
    static final String RANDOM = API_PKG + ".PortRandom";
    static final String LEVEL_TYPE = "org.domi.furnace.server.block.BlockLevel";
    static final String VEC3 = "org.domi.furnace.api.math.Vector3d";
    static final String API_POS = "org.domi.furnace.api.world.BlockPos";
    static final String API_NBT = "org.domi.furnace.api.nbt.NbtCompound";
    static final String API_TEXT = "org.domi.furnace.api.text.Text";
    static final String API_ITEM = "org.domi.furnace.api.item.ItemStack";

    private PortGen() {}

    /** 인자: <api|server|compat> <명세 폴더> <소스 출력> [server: 리소스 출력 | compat: 연결 줄 출력]. */
    public static void main(String[] args) throws IOException {
        if (args.length < 3) throw new IllegalArgumentException("usage: PortGen <api|server|compat> <spec dir> <source out> [resource/links out]");
        List<PortSpec> specs = PortSpec.readDir(Path.of(args[1]));
        Map<String, String> files = generate(args[0], specs);
        Path src = Path.of(args[2]);
        Path extra = args.length > 3 ? Path.of(args[3]) : null;
        clean(src);
        if (extra != null) clean(extra);
        for (Map.Entry<String, String> e : files.entrySet()) {
            String k = e.getKey();
            Path out = k.startsWith("res:") || k.startsWith("links:") ? extra.resolve(k.substring(k.indexOf(':') + 1)) : src.resolve(k);
            Files.createDirectories(out.getParent());
            Files.writeString(out, e.getValue(), StandardCharsets.UTF_8);
        }
        System.out.println("[portgen] " + args[0] + ": " + specs.size() + " area file(s), " + count(specs) + " line(s)");
    }

    static int count(List<PortSpec> specs) {
        int n = 0;
        for (PortSpec s : specs) for (Cls c : s.classes) n += c.members().size();
        return n;
    }

    private static void clean(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) return;
        try (var w = Files.walk(dir)) {
            for (Path p : w.sorted(java.util.Comparator.reverseOrder()).toList()) if (!p.equals(dir)) Files.delete(p);
        }
    }

    /**
     * 모드의 생성물: 상대 경로 → 내용. 리소스는 "res:" 앞붙이, 연결 줄은 "links:" 앞붙이.
     * 명세에 문제가 있으면 전부 모아 IllegalStateException(빌드 멈춤).
     */
    public static Map<String, String> generate(String mode, List<PortSpec> specs) {
        List<String> problems = new ArrayList<>();
        for (PortSpec s : specs) problems.addAll(s.problems);
        if (!problems.isEmpty()) throw new IllegalStateException("port spec problems:\n  " + String.join("\n  ", problems));
        Map<String, String> out = new LinkedHashMap<>();
        for (PortSpec s : specs) {
            if (count(List.of(s)) == 0) continue;
            switch (mode) {
                case "api" -> out.put(API_PKG.replace('.', '/') + "/" + s.camel() + "Port.java", api(s));
                case "server" -> {
                    out.put(SERVER_PKG.replace('.', '/') + "/" + s.camel() + "PortImpl.java", server(s));
                    out.put("res:META-INF/services/" + API_PKG + "." + s.camel() + "Port", SERVER_PKG + "." + s.camel() + "PortImpl\n");
                }
                case "compat" -> {
                    out.put(COMPAT_PKG.replace('.', '/') + "/" + s.camel() + "Ports.java", compat(s));
                    out.put("links:" + s.area + "-" + s.areaName + ".ports.links", links(s));
                }
                default -> throw new IllegalArgumentException("mode must be api, server or compat: " + mode);
            }
        }
        return out;
    }

    // ───────────────────────── 중립 인자 ─────────────────────────

    /** 중립 인자 하나(이름·형식). pos 는 세 칸으로 펼친다. */
    record Arg(String type, String name) {}

    static final String ENTITY = "org.domi.furnace.api.entity.Entity";
    static final String PLAYER = "org.domi.furnace.api.entity.Player";
    static final String SERVER_PLAYER = "org.domi.furnace.server.entity.Player";

    static List<Arg> neutralArgs(Cls c, Member m) {
        List<Arg> a = new ArrayList<>();
        if (!m.isStatic()) a.addAll(selfArgs(c));
        for (int i = 0; i < m.params().size(); i++) {
            String t = m.params().get(i);
            switch (m.pk(i)) {
                case VALUE -> a.add(new Arg(m.pvals().get(i).neutral(), "a" + i));
                case PRIM -> a.add(new Arg(PortSpec.primName(t), "a" + i));
                case STRING -> a.add(new Arg("String", "a" + i));
                case UUID -> a.add(new Arg("java.util.UUID", "a" + i));
                case STATE, BLOCK, DIR, ORIENTATION -> a.add(new Arg("int", "a" + i));
                case ENUM -> a.add(new Arg("String", "a" + i));
                case VEC3 -> a.add(new Arg(VEC3, "a" + i));
                case NBT -> a.add(new Arg(API_NBT, "a" + i));
                case ITEM -> a.add(new Arg(API_ITEM, "a" + i));
                case TEXT -> a.add(new Arg(API_TEXT, "a" + i));
                case SOUND -> a.add(new Arg("String", "a" + i));   // 소리 이름(서버 소리 문자열과 같은 꼴)
                case POS -> {
                    a.add(new Arg("int", "a" + i + "x"));
                    a.add(new Arg("int", "a" + i + "y"));
                    a.add(new Arg("int", "a" + i + "z"));
                }
                case LEVEL -> { if (!PortSpec.ownLevel(m, i)) a.add(new Arg(WORLD, "a" + i)); }
                case RANDOM -> a.add(new Arg(RANDOM, "a" + i));
                case ENTITY_ARG -> a.add(new Arg(ENTITY, "a" + i));
                case SLOT, CONTAINER -> a.add(new Arg("int", "a" + i));   // 받는 창의 칸 번호(컨테이너는 그것을 쓰는 칸 하나)
                default -> throw new IllegalStateException(m.where() + ": kind not handled " + t);
            }
        }
        return a;
    }

    /** 받는 쪽의 중립 칸(설계 3.2): block 기본 상태 번호, entity 핸들, level 월드, blockentity 짝 + 월드 + 제 자리, value:v2 짝 열쇠. */
    static List<Arg> selfArgs(Cls c) {
        return switch (Recv.of(c.kind())) {
            case BLOCK -> List.of(new Arg("int", "self"));
            case ENTITY, CHILD -> List.of(new Arg(ENTITY, "self"));   // child: 몹 핸들(껍데기가 쥔 몹)
            case PLAYER -> List.of(new Arg(PLAYER, "self"));
            case LEVEL -> List.of(new Arg(WORLD, "self"));
            case BLOCKENTITY -> List.of(new Arg("Object", "self"), new Arg(WORLD, "selfW"), new Arg("int", "selfX"), new Arg("int", "selfY"), new Arg("int", "selfZ"));
            case CHUNK -> List.of(new Arg(WORLD, "selfW"), new Arg("int", "selfX"), new Arg("int", "selfZ"));   // 월드 + 청크 첫 칸의 블록 x·z
            case VALUE -> List.of(new Arg("Object", "self"));   // 짝 열쇠(서버 객체 또는 그것을 가진 api 월드)
            case RECORD -> List.of(new Arg(c.value().neutral(), "self"));   // 값 레코드 복사본
            case MENU -> List.of(new Arg(PLAYER, "selfP"), new Arg("int", "selfId"));   // 창의 주인 플레이어 핸들 + 창 번호
            case ITEM -> List.of(new Arg(API_ITEM, "self"));   // 그 순간 값의 복사본
            case CONTAINER -> List.of(new Arg(PLAYER, "selfP"), new Arg("int", "selfId"), new Arg("int", "selfSlot"));   // 창의 주인 + 창 번호 + 그 컨테이너를 쓰는 칸
        };
    }

    static String retType(Member m) {
        if (m.flags().contains("write")) return API_ITEM;   // kind=item 되쓰기: 서버가 돌려준 새 스택(호환이 NMS 스택에 되쓴다)
        return switch (m.rk()) {
            case VALUE -> m.rval().neutral();
            case VOID, PRIM -> PortSpec.primName(m.ret());
            case RANDOM -> "long";   // 바닐라 옛 LCG 난수의 48비트 내부 상태(호환 쪽이 같은 상태의 shim LegacyRandomSource 로 만든다)
            case STATE -> "int";   // 상태 번호(호환 쪽이 Block.stateById 로 shim BlockState 로 바꾼다)
            case STRING -> "String";
            case UUID -> "java.util.UUID";
            case DIR -> "int";
            case ENUM -> "String";
            case VEC3 -> VEC3;
            case POS -> API_POS;
            case NBT -> API_NBT;
            case ITEM -> API_ITEM;
            case TEXT -> API_TEXT;
            case SOUND -> "String";
            case ENTITY_ARG -> ENTITY;   // K5: api 핸들(플레이어면 api Player)
            default -> throw new IllegalStateException(m.where() + ": return kind not handled " + m.ret());
        };
    }

    static String params(List<Arg> args) {
        StringBuilder b = new StringBuilder();
        for (Arg a : args) b.append(b.isEmpty() ? "" : ", ").append(a.type()).append(' ').append(a.name());
        return b.toString();
    }

    static String names(List<Arg> args) {
        StringBuilder b = new StringBuilder();
        for (Arg a : args) b.append(b.isEmpty() ? "" : ", ").append(a.name());
        return b.toString();
    }

    /** 오류 문구에 쓰는 이름: NMS 클래스 단순 이름#멤버. */
    static String what(Cls c, Member m) { return c.nmsSimple() + "#" + m.name(); }

    static String header(PortSpec s) {
        return "// 자동 생성 — " + s.file + " (portgen, docs/roadmap/port-bridge-2026-11-27.md). 손으로 고치지 않는다.\n";
    }

    // ───────────────────────── api ─────────────────────────

    static String api(PortSpec s) {
        StringBuilder b = new StringBuilder(header(s));
        b.append("package ").append(API_PKG).append(";\n\n");
        b.append("/** 이식 줄 영역 ").append(s.area).append("(").append(s.areaName).append(")의 다리. 서버 구현은 {@link PortBridges#get} 으로 찾는다. */\n");
        b.append("public interface ").append(s.camel()).append("Port {\n");
        for (ValueDef v : s.values.values()) {
            // 값 레코드의 중립 복사본(설계 4.2 V1): 성분은 중립 형식뿐. byte[] 는 복사해서 넘긴다
            b.append("\n    /** ").append(v.nms()).append(" 의 복사본 — 서버 ").append(v.server()).append(" 와 같은 성분. */\n");
            b.append("    record ").append(v.neutralSimple()).append('(');
            for (int i = 0; i < v.comps().size(); i++) b.append(i > 0 ? ", " : "").append(javaType(s, v.comps().get(i))).append(' ').append(v.comps().get(i).name());
            b.append(") {}\n");
        }
        for (Cls c : s.classes) {
            for (Member m : c.members()) {
                b.append("\n    /** ").append(c.server()).append('#').append(m.serverName()).append(" — check=").append(m.check().text).append(" */\n");
                b.append("    ").append(retType(m)).append(' ').append(PortSpec.bridgeName(c, m)).append('(').append(params(neutralArgs(c, m))).append(");\n");
                if (PortSpec.liveSetter(m) != null) {
                    b.append("\n    /** live 짝: 창이 든 그 칸이 아직 expect 면 next 로(아니면 false). */\n");
                    b.append("    boolean ").append(PortSpec.bridgeName(c, m)).append("$replace(").append(PLAYER).append(" selfP, int selfId, ").append(API_ITEM)
                            .append(" expect, ").append(API_ITEM).append(" next);\n");
                }
                if (m.flags().contains("live")) {
                    b.append("\n    /** live 짝: 그 칸이 아직 expect 면 next 로(아니면 false). */\n");
                    b.append("    boolean ").append(PortSpec.bridgeName(c, m)).append("$replace(").append(PLAYER).append(" selfP, int selfId, int selfSlot, int a0, ").append(API_ITEM)
                            .append(" expect, ").append(API_ITEM).append(" next);\n");
                }
            }
        }
        return b.append("}\n").toString();
    }

    // ───────────────────────── server ─────────────────────────

    static String server(PortSpec s) {
        StringBuilder b = new StringBuilder(header(s));
        b.append("package ").append(SERVER_PKG).append(";\n\n");
        b.append("import org.domi.furnace.server.port.PortGuards;\n");
        b.append("import org.domi.furnace.server.port.PortKinds;\n\n");
        b.append("/** ").append(s.file).append(" 의 서버 쪽 구현 — 모든 공개 메서드의 첫 호출은 PortGuards(PortImplOwnerFirstTest 가 바이트코드로 본다). */\n");
        b.append("@").append(API_PKG).append(".PortGenerated(\"").append(s.file).append("\")\n");
        b.append("public final class ").append(s.camel()).append("PortImpl implements ").append(API_PKG).append('.').append(s.camel()).append("Port {\n");
        int n = 0;
        StringBuilder consts = new StringBuilder();
        StringBuilder body = new StringBuilder();
        for (Cls c : s.classes) {
            for (Member m : c.members()) {
                String w = "W" + n++;
                consts.append("    private static final String ").append(w).append(" = \"").append(what(c, m)).append("\";\n");
                serverMember(body, c, m, w);
                if (m.flags().contains("live")) liveReplaceServer(body, c, m, w);
                if (PortSpec.liveSetter(m) != null) liveSetterServer(body, c, m, w);
            }
        }
        b.append(consts).append(body);
        for (ValueDef v : s.values.values()) valueHelpersServer(b, s, v);
        return b.append("}\n").toString();
    }

    /**
     * live 줄(kind=container 의 getItem(I)): 호환이 돌려준 스택을 고치면 그 칸이 아직 expect 일 때만 next 로 바꾸는 짝 메서드(같은 창 검사·잠금 안에서 한 번에).
     */
    private static void liveReplaceServer(StringBuilder b, Cls c, Member m, String w) {
        String bn = PortSpec.bridgeName(c, m) + "$replace";
        b.append("\n    @Override\n    public boolean ").append(bn).append('(').append(PLAYER).append(" selfP, int selfId, int selfSlot, int a0, ").append(API_ITEM).append(" expect, ")
                .append(API_ITEM).append(" next) {\n");
        b.append("        return PortGuards.onMenu(selfP, selfId, ").append(w).append(", mn -> PortKinds.replaceIn(PortKinds.container(mn, selfSlot, ").append(c.serverFqcn())
                .append(".class, ").append(w).append("), a0, expect, next, ").append(w).append("));\n    }\n");
    }

    /** live=<설정자> 줄(창의 getCarried 등): 창이 든 그 칸이 아직 expect 일 때만 next 를 설정자로 둔다(같은 창 검사·잠금 안에서 한 번에). */
    private static void liveSetterServer(StringBuilder b, Cls c, Member m, String w) {
        String bn = PortSpec.bridgeName(c, m) + "$replace";
        b.append("\n    @Override\n    public boolean ").append(bn).append('(').append(PLAYER).append(" selfP, int selfId, ").append(API_ITEM).append(" expect, ")
                .append(API_ITEM).append(" next) {\n");
        b.append("        return PortGuards.onMenu(selfP, selfId, ").append(w).append(", mn -> {\n");
        b.append("            var t$ = PortKinds.menu(mn, ").append(c.serverFqcn()).append(".class, ").append(w).append(");\n");
        b.append("            return PortKinds.replaceVia(t$.").append(m.serverName()).append("(), t$::").append(PortSpec.liveSetter(m)).append(", expect, next, ").append(w).append(");\n");
        b.append("        });\n    }\n");
    }

    /** 중립 레코드 ↔ 서버 레코드 변환(null 은 null). byte[] 는 복사. */
    private static void valueHelpersServer(StringBuilder b, PortSpec s, ValueDef v) {
        String n = v.neutral(), sv = v.serverFqcn(), simple = v.neutralSimple();
        b.append("\n    private static ").append(sv).append(" toServer$").append(simple).append('(').append(n).append(" n) {\n        if (n == null) return null;\n        return new ").append(sv).append('(');
        for (int i = 0; i < v.comps().size(); i++) b.append(i > 0 ? ", " : "").append(conv(s, "n." + v.comps().get(i).name() + "()", v.comps().get(i), "toServer$"));
        b.append(");\n    }\n");
        b.append("\n    private static ").append(n).append(" fromServer$").append(simple).append('(').append(sv).append(" v) {\n        if (v == null) return null;\n        return new ").append(n).append('(');
        for (int i = 0; i < v.comps().size(); i++) b.append(i > 0 ? ", " : "").append(conv(s, "v." + v.comps().get(i).name() + "()", v.comps().get(i), "fromServer$"));
        b.append(");\n    }\n");
    }

    /** 성분의 중립 자바 형식(value:/list: 는 그 레코드의 중립 복사본). */
    static String javaType(PortSpec s, Comp c) {
        if (c.type().startsWith("value:")) return s.values.get(c.type().substring(6)).neutral();
        if (c.type().startsWith("list:")) return "java.util.List<" + s.values.get(c.type().substring(5)).neutral() + ">";
        return c.type();
    }

    /** 성분 바꾸기 식: 배열은 복사, 값 레코드·목록은 변환 함수(prefix + 중립 이름)로. prefix 는 변환 방향의 함수 앞붙이. */
    private static String conv(PortSpec s, String expr, Comp c, String prefix) {
        if (c.type().equals("byte[]")) return "(" + expr + " == null ? null : " + expr + ".clone())";
        if (c.type().startsWith("value:")) return prefix + s.values.get(c.type().substring(6)).neutralSimple() + "(" + expr + ")";
        if (c.type().startsWith("list:")) return "(" + expr + " == null ? null : " + expr + ".stream().map(e -> " + prefix + s.values.get(c.type().substring(5)).neutralSimple() + "(e)).toList())";
        return expr;
    }

    private static void serverMember(StringBuilder b, Cls c, Member m, String w) {
        List<Arg> args = neutralArgs(c, m);
        String bn = PortSpec.bridgeName(c, m);
        String ret = retType(m);
        boolean isVoid = ret.equals("void");
        Recv recv = m.isStatic() ? null : Recv.of(c.kind());
        boolean pos = m.check() == PortSpec.Check.POS;
        String run = "run$" + bn;
        b.append("\n    @Override\n    public ").append(ret).append(' ').append(bn).append('(').append(params(args)).append(") {\n");
        switch (m.check()) {
            case PURE -> {
                b.append("        PortGuards.pure();\n");
                b.append("        ").append(isVoid ? "" : "return ").append(run).append('(').append(names(args)).append(");\n");
            }
            case ANY -> {
                // 받는 쪽 객체가 스스로 스레드 안전(설계 6장 any) — 검사 없이 바로. 첫 호출은 표지(PortGuards.any)
                b.append("        PortGuards.any();\n");
                b.append("        ").append(isVoid ? "" : "return ").append(run).append('(').append(names(args)).append(");\n");
            }
            case ENTITY -> {
                // 주인 스레드면 바로, 틱 스레드가 아니면 주인에게 넘겨 기다림, 다른 region 틱 스레드는 거절(PortGuards.onEntity·onPlayer) — 몸통은 서버 엔티티(플레이어)를 받아 부른다.
                // menulock 줄: 주인 스레드에 온 뒤 몸통이 그 플레이어 메뉴 잠금을 쥔다(잠근 채 기다리지 않는다 — 설계 6.1 R1)
                String call = run + "(e, " + names(args.subList(1, args.size())) + ")";
                if (args.size() == 1) call = run + "(e)";
                String guard = recv == Recv.PLAYER ? "PortGuards.onPlayer" : m.detached() ? "PortGuards.onEntityOrDetached" : "PortGuards.onEntity";
                String record = m.detached() ? ", " + m.flags().contains("detached=write") : "";
                if (m.flags().contains("players")) {
                    // 플레이어 받는 쪽: 서버 플레이어는 Entity 하위가 아니라 port.PlayerLines 의 같은 이름 메서드가 바닐라 동작을 한다
                    String playerCall = run + "$player(e" + (args.size() > 1 ? ", " + names(args.subList(1, args.size())) : "") + ")";
                    b.append("        if (self instanceof org.domi.furnace.server.plugin.PlayerHandle ph) {\n            ").append(isVoid ? "" : "return ")
                            .append("PortGuards.onPlayer(ph, ").append(w).append(", e -> ").append(isVoid ? "{ " + playerCall + "; return null; }" : playerCall)
                            .append(");\n").append(isVoid ? "            return;\n" : "").append("        }\n");
                }
                b.append("        ").append(isVoid ? "" : "return ").append(guard).append("(self, ").append(w).append(record).append(", e -> ")
                        .append(isVoid ? "{ " + call + "; return null; }" : call).append(");\n");
            }
            case MENU -> {
                // 그 플레이어의 창을 찾아 PortGuards.onMenu 가 메뉴 잠금 규칙(블록 매인 창은 그 칸 region)으로 돌린다 — 몸통은 서버 창을 받아 부른다
                String call = run + "(mn" + (args.size() > 2 ? ", " + names(args.subList(2, args.size())) : "") + ")";
                b.append("        ").append(isVoid ? "" : "return ").append("PortGuards.onMenu(selfP, selfId, ").append(w).append(", mn -> ")
                        .append(isVoid ? "{ " + call + "; return null; }" : call).append(");\n");
            }
            case POS -> {
                // 칸: 받는 쪽이 블록 엔티티면 제 자리, 레벨이면 받는 쪽 레벨 + 첫 BlockPos, 아니면 레벨 인자 + 첫 BlockPos
                String level, x, y, z;
                if (recv == Recv.BLOCKENTITY) {
                    level = "selfW";
                    x = "selfX";
                    y = "selfY";
                    z = "selfZ";
                } else if (recv == Recv.CHUNK) {
                    level = "selfW";
                    x = "selfX";
                    y = "0";
                    z = "selfZ";
                } else {
                    int ps = indexOf(m, Kind.POS);
                    level = recv == Recv.LEVEL ? "self" : "a" + indexOf(m, Kind.LEVEL);
                    x = "a" + ps + "x";
                    y = "a" + ps + "y";
                    z = "a" + ps + "z";
                }
                for (String f : m.flags()) {
                    if (f.startsWith("outside=")) {
                        // 월드 밖(가로 ±3천만) 칸은 바닐라처럼 지역 검사 없이 그 값을 돌려준다. 첫 호출은 PortGuards(받는 쪽 월드 손잡이 확인)
                        b.append("        if (PortGuards.outsideWorld(").append(level).append(", ").append(w).append(", ").append(x).append(", ").append(z).append(")) return ").append(f.substring(8)).append(";\n");
                    }
                }
                // 주인 스레드면 region 을 한 번 찾아 그 레벨로 바로(할당 없음), 아니면 PortGuards.atPos 가 넘겨 기다리거나 거절한다 — 넘긴 쪽에서 레벨을 다시 찾는다
                b.append("        " + LEVEL_TYPE + " lv = PortGuards.ownedLevel(").append(level).append(", ").append(x).append(", ").append(z).append(");\n");
                String call = run + "(lv, " + names(args) + ")";
                b.append("        if (lv != null) ").append(isVoid ? "{\n            " + call + ";\n            return;\n        }\n" : "return " + call + ";\n");
                String late = run + "(l, " + names(args) + ")";
                b.append("        ").append(isVoid ? "" : "return ").append("PortGuards.atPos(").append(level).append(", ").append(x).append(", ").append(y).append(", ").append(z)
                        .append(", ").append(w).append(", l -> ").append(isVoid ? "{ " + late + "; return null; }" : late).append(");\n");
            }
            default -> throw new IllegalStateException(m.where() + ": check not handled " + m.check());
        }
        b.append("    }\n");
        // 몸통: kind 바꾸기 → 서버 메서드
        boolean entity = m.check() == PortSpec.Check.ENTITY;
        boolean menuLock = m.flags().contains("menulock");   // kind=player: 주인 스레드에 온 뒤 그 플레이어 메뉴 잠금
        // entity: 받는 쪽은 서버 엔티티(self 칸을 e 로 바꿔 받는다 — 주인 스레드에서만 불린다)
        boolean menu = m.check() == PortSpec.Check.MENU;
        List<Arg> runArgs = entity ? new ArrayList<>(args.subList(1, args.size())) : menu ? new ArrayList<>(args.subList(2, args.size())) : args;
        b.append("\n    private static ").append(ret).append(' ').append(run).append('(').append(pos ? LEVEL_TYPE + " lv, " : "")
                .append(entity ? (recv == Recv.PLAYER ? SERVER_PLAYER : "org.domi.furnace.server.entity.Entity") + " e" + (runArgs.isEmpty() ? "" : ", ")
                        : menu ? "org.domi.furnace.server.menu.AbstractContainerMenu mn" + (runArgs.isEmpty() ? "" : ", ") : "").append(params(runArgs)).append(") {\n        ");
        // 반환 바꾸기(서버 형식 → 중립): 값 레코드, 열거형 이름, 벡터·자리·NBT·아이템(겹친 PortKinds — 서버 형식이 여럿이어도 javac 가 고른다). dir·state 는 서버도 int
        String retOpen = m.flags().contains("write") ? "PortKinds.itemOut(" : switch (m.rk()) {
            case VALUE -> "fromServer$" + m.rval().neutralSimple() + "(";
            case ENUM -> "PortKinds.enumName(";
            case VEC3 -> "PortKinds.vec3Out(";
            case POS -> "PortKinds.posOut(";
            case NBT -> "PortKinds.nbtOut(";
            case ITEM -> "PortKinds.itemOut(";
            case RANDOM -> "PortKinds.randomOut(" + w + ", ";   // 서버 옛 LCG 난수 → 48비트 상태(호환이 같은 상태의 shim 난수로)
            case ENTITY_ARG -> "PortKinds.entityOut(";   // 서버 엔티티·플레이어 → api 핸들(다른 region 이면 빌린다)
            default -> "";
        };
        StringBuilder call = new StringBuilder(retOpen);
        String srv = c.serverFqcn() + ".class";
        // kind=item: 서버 ItemStack 은 행동 없는 불변 레코드 — 서버 클래스의 정적 메서드가 첫 인자로 받는다
        boolean itemRecv = recv == Recv.ITEM;
        if (m.isStatic() || itemRecv) call.append(c.serverFqcn());
        else call.append(switch (recv) {
            case RECORD -> "toServer$" + c.value().neutralSimple() + "(self)";
            case ENTITY -> "PortKinds.entity(e, " + srv + ", " + w + ")";
            case PLAYER -> "e";   // 서버 클래스는 늘 entity.Player(PortSpec)
            // child: 몹의 서버 엔티티 → via 접근자 → 서버 딸린 객체(그 클래스인지 확인)
            case CHILD -> "PortKinds.child(((" + c.viaOwnerFqcn() + ") PortKinds.entity(e, " + c.viaOwnerFqcn() + ".class, " + w + "))." + c.viaAccessor() + "(), " + srv + ", " + w + ")";
            case BLOCK -> "PortKinds.behavior(self, " + srv + ", " + w + ")";
            // pos: 그 칸의 주인 region 레벨 자신이 받는다 / any: 서버 월드(또는 그 월드 서비스) — 모든 스레드에서 읽어도 되는 값
            case LEVEL -> pos ? "PortKinds.level(lv, " + srv + ", " + w + ")"
                    : c.server().equals("block.LevelServices") ? "PortKinds.serverWorld(self, " + w + ").levelServices()" : "PortKinds.serverWorld(self, " + w + ")";
            case BLOCKENTITY -> "PortKinds.blockEntity(lv, self, selfX, selfY, selfZ, " + srv + ", " + w + ")";
            case CHUNK -> "PortKinds.chunk(lv, selfX, selfZ, " + srv + ", " + w + ")";
            case VALUE -> "PortKinds.value(self, " + srv + ", " + w + ")";   // 스스로 잠그는 값 객체(any)
            case MENU -> "PortKinds.menu(mn, " + srv + ", " + w + ")";   // 메뉴 잠금 안에서 찾은 서버 창이 그 줄의 서버 클래스인가
            case ITEM -> throw new IllegalStateException(m.where());
            case CONTAINER -> "PortKinds.container(mn, selfSlot, " + srv + ", " + w + ")";   // 메뉴 잠금 안에서 그 칸의 컨테이너가 줄의 서버 클래스인가
        });
        call.append('.').append(m.serverName()).append('(');
        if (itemRecv) call.append("PortKinds.item(self, ").append(w).append(')').append(m.params().isEmpty() ? "" : ", ");
        List<Integer> inout = inoutArgs(m);
        StringBuilder pre = new StringBuilder(), post = new StringBuilder();
        int passed = 0;
        for (int i = 0; i < m.params().size(); i++) {
            if (PortSpec.ownLevel(m, i)) continue;   // 서버 메서드는 엔티티 제 레벨을 쓴다
            if (passed++ > 0) call.append(", ");
            String a = "a" + i;
            if (inout.contains(i)) {
                // inout(V3, NBT): 서버 태그를 한 번 만들어 넘기고, 부른 뒤 그 태그를 중립 사본에 되쓴다(호환 스텁이 NMS 태그로 다시 되쓴다)
                pre.append("        org.domi.furnace.server.net.io.nbt.NbtCompound t").append(i).append(" = PortKinds.nbt(").append(a).append(");\n");
                post.append("        PortKinds.nbtBack(t").append(i).append(", ").append(a).append(");\n");
                call.append('t').append(i);
                continue;
            }
            call.append(switch (m.pk(i)) {
                case VALUE -> "toServer$" + m.pvals().get(i).neutralSimple() + "(" + a + ")";
                case PRIM, STRING, STATE, UUID, DIR -> a;   // dir: 서버 Dir 번호 = 바닐라 서수
                case ORIENTATION -> "PortKinds.orientation(" + a + ")";   // 0 = 없음(실험 기능이 꺼져 있으면 늘 없음), 아니면 번호 + 1
                case ENUM -> "PortKinds.enumValue(" + m.penums().get(i).serverFqcn() + ".class, " + a + ", " + w + ")";
                case VEC3 -> "PortKinds.vec3(" + a + ")";   // 서버는 새 double[3](바닐라 Vec3 는 불변 — 서버가 고쳐도 플러그인 객체는 그대로)
                case NBT -> "PortKinds.nbt(" + a + ")";   // 깊은 사본(바닐라가 읽기만 하는 줄 — 써 넣는 줄은 inout)
                case ITEM -> "PortKinds.item(" + a + ", " + w + ")";   // 값 복사(서버 ItemStack 은 불변)
                case TEXT, SOUND -> a;   // 서버도 api Text·소리 이름 문자열
                case BLOCK -> "PortKinds.block(" + a + ", " + w + ")";   // 종류 객체 → 서버 블록 번호
                case POS -> "new org.domi.furnace.server.block.Pos(" + a + "x, " + a + "y, " + a + "z)";
                case LEVEL -> "lv";   // check=pos 가 찾은 첫 자리 칸의 주인 region 레벨
                case RANDOM -> "PortKinds.random(" + a + ")";
                case ENTITY_ARG -> (PortSpec.nullable(m, i) ? "PortGuards.entityArgOrNull(" : "PortGuards.entityArg(") + a + ", " + w + ")";
                case SLOT -> "PortKinds.slot(mn, " + a + ", " + w + ")";   // 받는 창의 그 번호 칸
                case CONTAINER -> "PortKinds.container(mn, " + a + ", org.domi.furnace.server.menu.Container.class, " + w + ")";   // 그 칸의 컨테이너   // region 스레드로 옮긴 뒤: 서버 엔티티·플레이어(다른 region 이면 빌림), 서버 메서드가 받는 형식으로 추론
                default -> throw new IllegalStateException(m.where());
            });
        }
        call.append(')').append(retOpen.isEmpty() ? "" : m.rk() == Kind.ENTITY_ARG ? ", " + w + ")" : ")");
        String playerMethod = "";
        if (m.flags().contains("players")) {
            // 같은 인자·반환 바꾸기, 받는 쪽만 port.PlayerLines 의 정적 메서드(첫 인자 = 서버 플레이어)
            String tail = retOpen.isEmpty() ? ")" : m.rk() == Kind.ENTITY_ARG ? "), " + w + ")" : "))";
            int from = call.indexOf("." + m.serverName() + "(") + m.serverName().length() + 2;
            String playerArgs = call.substring(from, call.length() - tail.length());
            playerMethod = "\n    private static " + ret + " " + run + "$player(" + SERVER_PLAYER + " e" + (runArgs.isEmpty() ? "" : ", ") + params(runArgs) + ") {\n        "
                    + (isVoid ? "" : "return ") + retOpen + "org.domi.furnace.server.port.PlayerLines." + m.serverName() + "(e" + (playerArgs.isEmpty() ? "" : ", " + playerArgs) + tail + ";\n    }\n";
        }
        b.setLength(b.length() - 8);   // 머리 뒤 들여쓰기("        ")를 되돌리고 줄마다 쓴다
        StringBuilder body = new StringBuilder();
        if (inout.isEmpty()) {
            body.append(isVoid ? "" : "return ").append(call).append(";\n");
        } else {
            body.append(pre.toString().replace("        ", "")).append(isVoid ? "" : ret + " r = ").append(call).append(";\n").append(post.toString().replace("        ", ""));
            if (!isVoid) body.append("return r;\n");
        }
        String ind = "        ";
        if (menuLock) {
            // 메뉴 잠금은 MenuLock 도우미 하나로만(맨 synchronized 금지 — MenuLockStaticTest). 주인 스레드에 온 뒤에 잡는다
            b.append(ind).append("try (var held$ = e.menuLock().hold()) {\n");
            ind += "    ";
        }
        // 엔티티 인자: 인자 바꾸기가 잡은 다른 플레이어 메뉴 잠금(창 줄의 MenuPlayer)을 줄 끝에 푼다 — 바꾸기가 이 구간 안에서 일어나게 몸통 전체를 감싼다
        boolean argScope = false;
        for (int i = 0; i < m.params().size(); i++) argScope |= m.pk(i) == Kind.ENTITY_ARG;
        if (argScope) {
            b.append(ind).append("try (var args$ = PortGuards.argScope()) {\n");
            ind += "    ";
        }
        for (String line : body.toString().split("\n")) b.append(ind).append(line).append('\n');
        if (argScope) b.append(ind, 0, ind.length() - 4).append("}\n");
        if (menuLock) b.append("        }\n");
        b.append("    }\n");
        b.append(playerMethod);
    }

    /** inout=<번호> 단 인자 번호들(NBT 인자만 — PortSpec 이 확인). */
    static List<Integer> inoutArgs(Member m) {
        List<Integer> out = new ArrayList<>();
        for (String f : m.flags()) if (f.startsWith("inout=")) out.add(Integer.parseInt(f.substring(6)));
        return out;
    }

    static int indexOf(Member m, Kind k) {
        for (int i = 0; i < m.params().size(); i++) if (m.pk(i) == k) return i;
        return -1;
    }

    // ───────────────────────── compat ─────────────────────────

    /** 호환 스텁 이름: NMS 단순 이름 + $ + 멤버(지문이면 f_<지문>). 같은 클래스의 겹친 이름은 $2, $3 … */
    static Map<Member, String> stubNames(Cls c) {
        Map<Member, String> out = new LinkedHashMap<>();
        Map<String, Integer> seen = new LinkedHashMap<>();
        for (Member m : c.members()) {
            String base = c.nmsSimple() + "$" + (m.name().startsWith("#") ? "f_" + m.name().substring(1) : m.name());
            int k = seen.merge(base, 1, Integer::sum);
            out.put(m, k == 1 ? base : base + "$" + k);
        }
        return out;
    }

    static String compat(PortSpec s) {
        String port = API_PKG + "." + s.camel() + "Port";
        StringBuilder b = new StringBuilder(header(s));
        b.append("package ").append(COMPAT_PKG).append(";\n\n");
        b.append("import org.domi.furnace.api.internal.port.PortRefused;\n");
        b.append("import org.domi.furnace.compat.nms.link.LinkTarget;\n");
        b.append("import org.domi.furnace.compat.nms.port.Peers;\n\n");
        b.append("/** ").append(s.file).append(" 의 호환 쪽 스텁 — 연결 줄(").append(s.area).append('-').append(s.areaName)
                .append(".ports.links)이 껍데기 멤버를 여기로 잇는다. 짝 찾기 → 다리 → 반환. */\n");
        b.append("public final class ").append(s.camel()).append("Ports {\n");
        b.append("    private ").append(s.camel()).append("Ports() {}\n\n");
        // 다리는 처음 쓸 때 찾는다(서버 없이 올린 호환 계층이면 부를 때마다 IllegalStateException — 클래스 초기화 오류로 굳지 않게).
        // 서버 구현은 상태 없는 싱글턴이라 두 스레드가 함께 채워도 같은 객체다.
        b.append("    private static ").append(port).append(" bridge;\n\n");
        b.append("    private static ").append(port).append(" b() {\n");
        b.append("        ").append(port).append(" x = bridge;\n");
        b.append("        if (x == null) bridge = x = org.domi.furnace.api.internal.port.PortBridges.get(").append(port).append(".class);\n");
        b.append("        return x;\n    }\n");
        int n = 0;
        StringBuilder consts = new StringBuilder();
        StringBuilder body = new StringBuilder();
        for (Cls c : s.classes) {
            Map<Member, String> names = stubNames(c);
            for (Member m : c.members()) {
                String w = "W" + n++;
                consts.append("    private static final String ").append(w).append(" = \"").append(what(c, m)).append("\";\n");
                compatMember(body, c, m, names.get(m), w);
            }
        }
        for (ValueDef v : s.values.values()) valueHelpersCompat(body, s, v);
        b.append('\n').append(consts).append(body);
        return b.append("}\n").toString();
    }

    /** NMS 레코드 ↔ 중립 레코드(null 은 null). NMS 레코드는 호환 계층이 컴파일 때 아는 껍데기(records.spec)여야 한다. 다른 형식이 오면 거절. */
    private static void valueHelpersCompat(StringBuilder b, PortSpec s, ValueDef v) {
        String n = v.neutral(), nms = v.nms(), simple = v.neutralSimple();
        b.append("\n    private static ").append(n).append(" neutral$").append(simple).append("(Object o, String w) {\n");
        b.append("        if (o == null) return null;\n");
        b.append("        if (!(o instanceof ").append(nms).append(" r)) throw new PortRefused(w, \"expected ").append(nms).append(" but got \" + o.getClass().getName());\n");
        b.append("        return fromNms$").append(simple).append("(r);\n    }\n");
        b.append("\n    private static ").append(n).append(" fromNms$").append(simple).append('(').append(nms).append(" r) {\n        if (r == null) return null;\n");
        b.append("        return new ").append(n).append('(');
        for (int i = 0; i < v.comps().size(); i++) b.append(i > 0 ? ", " : "").append(conv(s, "r." + v.comps().get(i).name() + "()", v.comps().get(i), "fromNms$"));
        b.append(");\n    }\n");
        b.append("\n    private static ").append(nms).append(" nms$").append(simple).append('(').append(n).append(" n) {\n        if (n == null) return null;\n        return new ").append(nms).append('(');
        for (int i = 0; i < v.comps().size(); i++) b.append(i > 0 ? ", " : "").append(conv(s, "n." + v.comps().get(i).name() + "()", v.comps().get(i), "nms$"));
        b.append(");\n    }\n");
    }

    private static void compatMember(StringBuilder b, Cls c, Member m, String stub, String w) {
        List<Integer> inout = inoutArgs(m);
        List<String> ps = new ArrayList<>();
        Recv recv = m.isStatic() ? null : Recv.of(c.kind());
        if (!m.isStatic()) ps.add("Object self");
        for (int i = 0; i < m.params().size(); i++) {
            String t = m.params().get(i);
            ps.add(switch (m.pk(i)) {
                case PRIM -> PortSpec.primName(t) + " a" + i;
                case STRING -> "String a" + i;
                case UUID -> "java.util.UUID a" + i;
                default -> "Object a" + i;   // 받는 쪽·NMS 형식은 Object — 껍데기에만 있는 형식을 이름으로 쓰지 않는다(Peers 가 바꾼다)
            });
        }
        String ret = m.flags().contains("write") ? "void" : switch (m.rk()) {
            case VALUE -> m.rval().nms();
            case DIR, ENUM, VEC3, STATE, POS, NBT, ITEM, TEXT, SOUND, RANDOM, ENTITY_ARG -> srcName(m.ret());   // NMS 형식 그대로(손 shim — 컴파일 때 보인다)
            default -> retType(m);
        };
        b.append("\n    @LinkTarget(check = \"port\")\n    public static ").append(ret).append(' ').append(stub).append('(').append(String.join(", ", ps)).append(") {\n");
        if (recv == Recv.ENTITY && ret.equals("void") && m.name().startsWith("set") && inout.isEmpty() && !m.flags().contains("write") && !m.detached()) {
            // 월드 밖 엔티티(T-212)의 설정자: 바닐라는 그 객체 값을 바꾼다 — 기록했다가 넣을 때(스폰 이벤트 전, 주인 스레드) 같은 호출로 재생한다
            List<String> args = new ArrayList<>(List.of("self"));
            for (int i = 0; i < m.params().size(); i++) args.add("a" + i);
            b.append("        if (Peers.deferDetached(self, ").append(w).append(", () -> ").append(stub).append('(').append(String.join(", ", args)).append("))) return;\n");
        }
        b.append("        try {\n");
        List<String> call = new ArrayList<>();
        if (recv != null) switch (recv) {
            case BLOCK -> call.add("Peers.block(self, " + w + ")");
            case ENTITY -> call.add((m.detached() ? "Peers.entityOrDetached(self, " : "Peers.entity(self, ") + w + ")");
            case PLAYER -> call.add("Peers.player(self, " + w + ")");
            case CHILD -> call.add("Peers.child(self, " + w + ")");
            case LEVEL -> call.add("Peers.world(self, " + w + ")");
            case BLOCKENTITY -> {
                // 짝 + 월드 + 제 자리(그 순간 값) — 서버가 제 자리 칸의 주인 region 에서 서버 블록 엔티티를 받는다(짝이 없을 때만 그 자리에 있는 것을 찾음)
                b.append("            Peers.BlockEntityRef self$ = Peers.blockEntity(self, ").append(w).append(");\n");
                call.add("self$.handle()");
                call.add("self$.world()");
                call.add("self$.x()");
                call.add("self$.y()");
                call.add("self$.z()");
            }
            case CHUNK -> {
                // 월드 + 청크 첫 칸의 블록 좌표(그 순간 값) — 서버가 그 청크의 주인 region 에서 청크 칼럼을 받는다
                b.append("            Peers.ChunkRef self$ = Peers.chunk(self, ").append(w).append(");\n");
                call.add("self$.world()");
                call.add("self$.x()");
                call.add("self$.z()");
            }
            case VALUE -> call.add("Peers.value(self, " + w + ")");
            case RECORD -> call.add("neutral$" + c.value().neutralSimple() + "(self, " + w + ")");
            case MENU -> {
                // 서버가 연 창의 보기: 주인 플레이어 핸들 + 창 번호(그 순간 값) — 서버가 그 플레이어의 창을 찾는다
                b.append("            Peers.MenuRef self$ = Peers.menu(self, ").append(w).append(");\n");
                call.add("self$.player()");
                call.add("self$.containerId()");
            }
            case ITEM -> call.add("Peers.itemSelf(self, " + w + ")");
            case CONTAINER -> {
                // 서버가 연 창의 컨테이너 거울: 주인 플레이어 + 창 번호 + 그 컨테이너를 쓰는 칸(그 순간 값)
                b.append("            Peers.ContainerRef self$ = Peers.container(self, ").append(w).append(");\n");
                call.add("self$.player()");
                call.add("self$.containerId()");
                call.add("self$.menuSlot()");
            }
        }
        for (int i = 0; i < m.params().size(); i++) {
            String a = "a" + i;
            switch (m.pk(i)) {
                case VALUE -> call.add("neutral$" + m.pvals().get(i).neutralSimple() + "(" + a + ", " + w + ")");
                case PRIM, STRING, UUID -> call.add(a);
                case STATE -> call.add("Peers.state(" + a + ", " + w + ")");
                case BLOCK -> call.add("Peers.block(" + a + ", " + w + ")");
                case POS -> {
                    // 그 순간 값(가변 자리라도) — 바닐라와 같은 결과
                    b.append("            net.minecraft.core.BlockPos p").append(i).append(" = Peers.pos(").append(a).append(", ").append(w).append(");\n");
                    call.add("p" + i + ".getX()");
                    call.add("p" + i + ".getY()");
                    call.add("p" + i + ".getZ()");
                }
                case LEVEL -> {
                    if (PortSpec.ownLevel(m, i)) b.append("            Peers.ownLevel(self, ").append(a).append(", ").append(w).append(");\n");
                    else call.add("Peers.world(" + a + ", " + w + ")");
                }
                case RANDOM -> call.add("Peers.random(" + a + ", " + w + ")");
                case DIR -> call.add("Peers.dir(" + a + ", " + w + ")");
                case ORIENTATION -> call.add("Peers.orientation(" + a + ", " + w + ")");
                case ENUM -> call.add("Peers.enumName(" + a + ", " + srcName(m.params().get(i)) + ".class, " + w + ")");
                case VEC3 -> call.add("Peers.vec3(" + a + ", " + w + ")");
                case NBT -> {
                    if (inout.contains(i)) {
                        // inout: 사본을 넘기고 서버가 되쓴 사본을 NMS 태그에 되쓴다
                        b.append("            ").append(API_NBT).append(" n").append(i).append(" = Peers.nbt(").append(a).append(", ").append(w).append(");\n");
                        call.add("n" + i);
                    } else call.add("Peers.nbt(" + a + ", " + w + ")");
                }
                case ITEM -> call.add("Peers.item(" + a + ", " + w + ")");
                case TEXT -> call.add("Peers.text(" + a + ", " + w + ")");
                case SOUND -> call.add("Peers.soundName(" + a + ", " + w + ")");
                case ENTITY_ARG -> call.add((PortSpec.nullable(m, i) ? "Peers.entityOrNull(" : "Peers.entity(") + a + ", " + w + ")");
                case SLOT -> call.add("Peers.menuSlot(self, " + a + ", " + w + ")");   // 받는 창(self)의 칸 번호 — 다른 창의 칸이면 거절
                case CONTAINER -> call.add("Peers.menuContainer(self, " + a + ", " + w + ")");   // 받는 창에서 그 컨테이너를 쓰는 칸 번호
                default -> throw new IllegalStateException(m.where());
            }
        }
        String inner = "b()." + PortSpec.bridgeName(c, m) + "(" + String.join(", ", call) + ")";
        inner = switch (m.rk()) {
            case VALUE -> "nms$" + m.rval().neutralSimple() + "(" + inner + ")";
            case DIR -> "Peers.dirOf(" + inner + ")";
            case ENUM -> "Peers.enumOf(" + ret + ".class, " + inner + ", " + w + ")";
            case VEC3 -> "Peers.vec3Of(" + inner + ")";
            case STATE -> "Peers.stateOf(" + inner + ", " + w + ")";
            case POS -> "Peers.posOf(" + inner + ")";
            case NBT -> "Peers.nbtOf(" + inner + ")";
            case ITEM -> PortSpec.liveSetter(m) != null
                    // live=<설정자>: 창이 든 칸(커서 칸)에 묶인 스택 — 고치면 그 값이 아직 같을 때 되쓴다
                    ? "Peers.liveItem(" + inner + ", (e$, n$) -> " + stub + "$replace(self, e$, n$))"
                    : m.flags().contains("live")
                    // live: 칸에 묶인 스택 — 고치면 그 칸이 아직 같은 값일 때 되쓴다(바닐라 Container#getItem 은 칸이 든 객체)
                    ? "Peers.liveItem(" + inner + ", (e$, n$) -> " + stub + "$replace(self, a0, e$, n$))"
                    : "Peers.itemOf(" + inner + ")";
            case TEXT -> "Peers.textOf(" + inner + ")";
            case SOUND -> "Peers.soundOf(" + inner + ", " + w + ")";
            case RANDOM -> "Peers.legacyRandom(" + inner + ")";
            case ENTITY_ARG -> "Peers.entityOf(" + ret + ".class, " + inner + ", " + w + ")";   // api 핸들 → 그 엔티티의 NMS 껍데기
            default -> inner;
        };
        if (m.flags().contains("write")) inner = "Peers.itemBack(self, " + inner + ")";   // 새 값을 그 NMS 스택에 되쓴다(void)
        if (inout.isEmpty()) b.append("            ").append(ret.equals("void") ? "" : "return ").append(inner).append(";\n");
        else {
            b.append("            ").append(ret.equals("void") ? "" : ret + " r = ").append(inner).append(";\n");
            for (int i : inout) b.append("            Peers.nbtBack(n").append(i).append(", a").append(i).append(");\n");
            if (!ret.equals("void")) b.append("            return r;\n");
        }
        b.append("        } catch (PortRefused e) {\n            throw Peers.refused(e);\n        }\n    }\n");
        if (PortSpec.liveSetter(m) != null) {
            b.append("\n    /** live 짝: 창이 든 그 칸이 아직 expect 면 next 로 바꾼다(아니면 false — 스택이 칸에서 떨어진다). */\n");
            b.append("    public static boolean ").append(stub).append("$replace(Object self, ").append(API_ITEM).append(" expect, ").append(API_ITEM).append(" next) {\n");
            b.append("        try {\n            Peers.MenuRef self$ = Peers.menu(self, ").append(w).append(");\n");
            b.append("            return b().").append(PortSpec.bridgeName(c, m)).append("$replace(self$.player(), self$.containerId(), expect, next);\n");
            b.append("        } catch (PortRefused e) {\n            throw Peers.refused(e);\n        }\n    }\n");
        }
        if (m.flags().contains("live")) {
            // 짝 되쓰기(손 거울이 setItem 뒤 넘긴 스택을 칸에 묶을 때도 쓴다)
            b.append("\n    /** live 짝: 그 칸이 아직 expect 면 next 로 바꾼다(아니면 false — 스택이 칸에서 떨어진다). */\n");
            b.append("    public static boolean ").append(stub).append("$replace(Object self, int a0, ").append(API_ITEM).append(" expect, ").append(API_ITEM).append(" next) {\n");
            b.append("        try {\n            Peers.ContainerRef self$ = Peers.container(self, ").append(w).append(");\n");
            b.append("            return b().").append(PortSpec.bridgeName(c, m)).append("$replace(self$.player(), self$.containerId(), self$.menuSlot(), a0, expect, next);\n");
            b.append("        } catch (PortRefused e) {\n            throw Peers.refused(e);\n        }\n    }\n");
        }
    }

    /** 서술자 한 칸(Lnet/…/A$B;)의 소스 이름(net.….A.B). */
    static String srcName(String t) { return t.substring(1, t.length() - 1).replace('/', '.').replace('$', '.'); }

    // ───────────────────────── 연결 줄 ─────────────────────────

    static String links(PortSpec s) {
        StringBuilder b = new StringBuilder("#furnace-links 1 " + s.version + " area=" + s.area + "\n");
        b.append("# 자동 생성 — ").append(s.file).append(" (portgen). 손으로 고치지 않는다. 이식 줄은 대상이 서버 쪽에서 스스로 소유 검사를 한다(check=port).\n");
        for (Cls c : s.classes) {
            if (c.members().isEmpty()) continue;
            if (PortSpec.Recv.of(c.kind()) == PortSpec.Recv.CONTAINER) continue;   // NMS Container 는 인터페이스 — 손 거울(NmsMenus)이 스텁을 부른다
            if (c.members().stream().allMatch(m -> m.flags().contains("hand"))) continue;
            b.append("class ").append(c.nms()).append('\n');
            Map<Member, String> names = stubNames(c);
            for (Member m : c.members()) {
                if (m.flags().contains("hand")) continue;   // 표지 hand: 손 shim 멤버가 이 스텁을 부른다(연결 줄 없음)
                b.append("  ").append(m.name()).append(m.desc()).append(" -> ").append(COMPAT_PKG).append('.').append(s.camel()).append("Ports.")
                        .append(names.get(m)).append(" port\n");
            }
        }
        return b.toString();
    }
}
