// furnace.yml 의 글자를 다룬다: 처음 만들기, 새 버전의 키 넣기, Furnace 가 단 주석을 서버 언어로 바꾸기, 한 줄 값 고치기.
// 사람이 쓴 값·주석(#)·순서·빈 줄은 건드리지 않는다. Furnace 가 단 주석은 "##" 로 시작해 구분한다.
// 읽기(값 풀기)는 furnace-api 의 YAML 파서가 하고, 여기는 줄 번호와 자리만 본다 — 고친 글은 늘 다시 읽어 다른 값이 바뀌지 않았는지 확인하고 쓴다.
package org.domi.furnace.server.config.game;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.config.ConfigFormat;
import org.domi.furnace.api.config.ConfigSection;
import org.domi.furnace.server.i18n.Lang;

public final class GameFile {

    private GameFile() {}

    public static final String VERSION = "version", WORLDS = "worlds";
    static final int CURRENT_VERSION = 1;
    /** "안 적은 것과 같다" 는 값. */
    public static final String DEFAULT = "default";
    private static final String MARK = "##";

    // ------------------------------------------------------------------ 줄 구조

    /** 키 한 줄. end = 이 키가 차지하는 마지막 내용 줄 다음(뒤의 빈 줄·주석은 빼고). */
    static final class Node {
        final String key;
        final int line, indent, valueAt;
        final Map<String, Node> children = new LinkedHashMap<>();
        int end;

        Node(String key, int line, int indent, int valueAt) {
            this.key = key;
            this.line = line;
            this.indent = indent;
            this.valueAt = valueAt;
            this.end = line + 1;
        }
    }

    /** 블록 모양으로 적힌 키들의 나무(파일이 YAML 로 옳다고 이미 확인한 글에만 쓴다). */
    static Node outline(List<String> lines) {
        Node root = new Node("", -1, -1, -1);
        root.end = 0;
        List<Node> stack = new ArrayList<>(List.of(root));
        int skipDeeper = Integer.MAX_VALUE;   // 값이 있는 키 아래 더 깊은 줄은 그 값의 이어짐
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i);
            int ind = indent(l);
            if (ind == l.length() || l.charAt(ind) == '#') continue;
            if (ind > skipDeeper) {
                for (Node n : stack) n.end = i + 1;
                continue;
            }
            skipDeeper = Integer.MAX_VALUE;
            int colon = keyEnd(l, ind);
            if (colon < 0) {
                for (Node n : stack) if (n.indent <= ind) n.end = i + 1;
                continue;
            }
            while (stack.get(stack.size() - 1).indent >= ind) stack.remove(stack.size() - 1);
            int v = colon + 1;
            while (v < l.length() && l.charAt(v) == ' ') v++;
            boolean value = v < l.length() && l.charAt(v) != '#';
            Node n = new Node(unquote(l.substring(ind, colon).strip()), i, ind, value ? v : -1);
            stack.get(stack.size() - 1).children.put(n.key, n);
            stack.add(n);
            for (Node s : stack) s.end = i + 1;
            if (value) skipDeeper = ind;
        }
        return root;
    }

    private static int indent(String l) {
        int i = 0;
        while (i < l.length() && l.charAt(i) == ' ') i++;
        return i;
    }

    /** 키 뒤 ':' 의 자리, 키 줄이 아니면 -1. */
    private static int keyEnd(String l, int from) {
        char c = l.charAt(from);
        int i = from;
        if (c == '"' || c == '\'') {
            i++;
            while (i < l.length() && l.charAt(i) != c) i += c == '"' && l.charAt(i) == '\\' ? 2 : 1;
            i++;
            while (i < l.length() && l.charAt(i) == ' ') i++;
            return i < l.length() && l.charAt(i) == ':' && (i + 1 == l.length() || l.charAt(i + 1) == ' ') ? i : -1;
        }
        if (c == '-' && (from + 1 == l.length() || l.charAt(from + 1) == ' ') || "{}[],".indexOf(c) >= 0) return -1;
        for (; i < l.length(); i++) {
            if (l.charAt(i) == ':' && (i + 1 == l.length() || l.charAt(i + 1) == ' ')) return i;
            if (l.charAt(i) == '#' && l.charAt(i - 1) == ' ') return -1;
        }
        return -1;
    }

    private static String unquote(String s) {
        if (s.length() < 2) return s;
        if (s.charAt(0) == '\'') return s.substring(1, s.length() - 1).replace("''", "'");
        if (s.charAt(0) == '"') return s.substring(1, s.length() - 1).replace("\\\"", "\"").replace("\\\\", "\\");
        return s;
    }

    /** 키를 적는 꼴(특별한 글자가 있으면 따옴표). */
    static String quoteKey(String k) {
        boolean plain = !k.isEmpty();
        for (int i = 0; i < k.length() && plain; i++) {
            char c = k.charAt(i);
            plain = Character.isLetterOrDigit(c) || c == '_' || i > 0 && (c == '-' || c == '.' || c == '/' || c == ':' && i + 1 < k.length());
        }
        return plain ? k : '"' + k.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    /** 값을 적는 꼴. */
    static String quoteValue(Object v) {
        if (v instanceof List<?> l) {
            StringBuilder sb = new StringBuilder("[");
            for (Object o : l) sb.append(sb.length() > 1 ? ", " : "").append(quoteText(String.valueOf(o)));
            return sb.append(']').toString();
        }
        return v instanceof String s ? quoteText(s) : GameKey.show(v);
    }

    private static String quoteText(String s) {
        boolean plain = !s.isEmpty() && !s.endsWith(":") && !s.equalsIgnoreCase("null");
        for (int i = 0; i < s.length() && plain; i++) {
            char c = s.charAt(i);
            plain = Character.isLetterOrDigit(c) || c == '_' || i > 0 && (c == '-' || c == '.' || c == '/' || c == ':');
        }
        return plain ? s : '"' + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + '"';
    }

    // ------------------------------------------------------------------ 설명 주석

    private static void doc(List<String> out, int indent, String text) {
        for (String l : text.split("\n")) out.add(" ".repeat(indent) + MARK + (l.isEmpty() ? "" : " " + l));
    }

    private static List<String> headerDoc(String lang) {
        List<String> out = new ArrayList<>();
        doc(out, 0, Lang.in(lang, "game.file.header"));
        return out;
    }

    private static List<String> groupDoc(String lang, GameGroup g) {
        List<String> out = new ArrayList<>();
        doc(out, 0, "===== " + Lang.in(lang, g.helpKey()) + " =====");
        return out;
    }

    private static List<String> switchDoc(String lang) {
        List<String> out = new ArrayList<>();
        doc(out, 2, Lang.in(lang, "game.file.switch"));
        return out;
    }

    /** 키 설명 + 기본값·범위·종류별·다시 켜기 한 줄. */
    static List<String> keyDoc(String lang, GameKey k, int indent) {
        List<String> out = new ArrayList<>();
        doc(out, indent, Lang.in(lang, k.helpKey()));
        doc(out, indent, facts(lang, k));
        return out;
    }

    /** 기본값·범위·종류별·다시 켜기 한 줄. */
    public static String facts(String lang, GameKey k) {
        StringBuilder sb = new StringBuilder();
        sb.append(k.typeDefault != null ? Lang.in(lang, "game.fact.default-by-type")
                : Lang.in(lang, "game.fact.default", k.def.equals("") ? "\"\"" : GameKey.show(k.def)));
        String r = k.range(lang);
        if (!r.isEmpty()) sb.append(" · ").append(Lang.in(lang, "game.fact.range", r));
        if (k.scope != null && !k.typedOnly) sb.append(" · ").append(Lang.in(lang, "game.fact.typed", k.scope.section()));
        if (!k.live) sb.append(" · ").append(Lang.in(lang, "game.fact.restart"));
        return sb.toString();
    }

    /** 종류별 칸의 설명: 쓰는 법과 예시, 그 칸에만 적는 키들. */
    private static List<String> scopeDoc(String lang, GameGroup g, TypeScope scope) {
        List<String> out = new ArrayList<>();
        doc(out, 2, Lang.in(lang, "game.scope." + scope.section()));
        for (GameKey k : g.keys) {
            if (k.scope != scope || !k.typedOnly) continue;
            doc(out, 2, "  " + k.name + ": " + Lang.in(lang, k.helpKey()).replace("\n", " ") + " (" + facts(lang, k) + ")");
        }
        return out;
    }

    private static List<String> worldsDoc(String lang) {
        List<String> out = new ArrayList<>();
        doc(out, 0, Lang.in(lang, "game.file.worlds"));
        return out;
    }

    // ------------------------------------------------------------------ 만들기·맞추기

    /** 새 파일 전체. */
    static String create(String lang) {
        List<String> out = new ArrayList<>(headerDoc(lang));
        out.add("");
        out.add(VERSION + ": " + CURRENT_VERSION);
        for (GameGroup g : GameKeys.groups()) {
            out.add("");
            out.addAll(group(lang, g));
        }
        out.add("");
        out.addAll(worldsDoc(lang));
        out.add(WORLDS + ":");
        return String.join("\n", out) + "\n";
    }

    private static List<String> group(String lang, GameGroup g) {
        List<String> out = new ArrayList<>(groupDoc(lang, g));
        out.add(g.name() + ":");
        if (!g.feature()) out.addAll(switchLines(lang));
        for (GameKey k : g.keys) if (!k.typedOnly) out.addAll(keyLines(lang, k));
        for (TypeScope s : g.scopes()) out.addAll(scopeLines(lang, g, s));
        return out;
    }

    private static List<String> switchLines(String lang) {
        List<String> out = switchDoc(lang);
        out.add("  " + GameGroup.SWITCH + ": true");
        return out;
    }

    private static List<String> keyLines(String lang, GameKey k) {
        List<String> out = keyDoc(lang, k, 2);
        out.add("  " + k.name + ": " + DEFAULT);
        return out;
    }

    private static List<String> scopeLines(String lang, GameGroup g, TypeScope s) {
        List<String> out = scopeDoc(lang, g, s);
        out.add("  " + s.section() + ":");
        return out;
    }

    /** 빠진 묶음·키를 넣고 "##" 주석을 그 언어로 맞춘 글. 바꿀 것이 없으면 같은 글이다. */
    static String sync(String text, String lang) {
        List<String> lines = new ArrayList<>(List.of(text.split("\n", -1)));
        for (GameGroup g : GameKeys.groups()) {
            Node root = outline(lines), n = root.children.get(g.name());
            if (n == null) {
                Node w = root.children.get(WORLDS);
                int at = w == null ? trimEnd(lines, lines.size()) : blockStart(lines, w.line);
                List<String> add = new ArrayList<>(group(lang, g));
                if (at > 0 && !lines.get(at - 1).isBlank()) add.add(0, "");
                if (at < lines.size() && !lines.get(at).isBlank()) add.add("");
                lines.addAll(at, add);
                continue;
            }
            if (n.valueAt >= 0 || !n.children.isEmpty() && n.children.values().iterator().next().indent != 2) continue;   // 한 줄 꼴이거나 다른 들여쓰기: 사람이 정한 모양 그대로 둔다
            int at = n.line + 1;
            List<String> add = new ArrayList<>();
            if (!g.feature()) {
                if (n.children.containsKey(GameGroup.SWITCH)) at = n.children.get(GameGroup.SWITCH).end;
                else add.addAll(switchLines(lang));
            }
            // 빠진 키는 표에서 바로 앞 키의 뒤에 — 앞에서부터 넣어 가며 자리를 다시 찾는다
            if (!add.isEmpty()) {
                lines.addAll(at, add);
                at += add.size();
            }
            for (GameKey k : g.keys) {
                if (k.typedOnly) continue;
                Node here = outline(lines).children.get(g.name()).children.get(k.name);
                if (here != null) {
                    at = Math.max(at, here.end);
                    continue;
                }
                List<String> kl = keyLines(lang, k);
                lines.addAll(at, kl);
                at += kl.size();
            }
            for (TypeScope s : g.scopes()) {
                Node here = outline(lines).children.get(g.name());
                if (here.children.containsKey(s.section())) continue;
                lines.addAll(here.end, scopeLines(lang, g, s));
            }
        }
        if (!outline(lines).children.containsKey(WORLDS)) {
            int at = trimEnd(lines, lines.size());
            List<String> add = new ArrayList<>();
            add.add("");
            add.addAll(worldsDoc(lang));
            add.add(WORLDS + ":");
            lines.addAll(at, add);
        }
        localize(lines, lang);
        String out = String.join("\n", lines);
        return out.endsWith("\n") ? out : out + "\n";
    }

    private static int trimEnd(List<String> lines, int at) {
        while (at > 0 && lines.get(at - 1).isBlank()) at--;
        return at;
    }

    /** 그 줄 바로 위에 붙은 주석 덩어리(사람 것 포함)의 첫 줄. */
    private static int blockStart(List<String> lines, int line) {
        while (line > 0 && lines.get(line - 1).stripLeading().startsWith("#")) line--;
        return line;
    }

    private static void localize(List<String> lines, String lang) {
        Map<Integer, List<String>> want = new java.util.TreeMap<>(java.util.Comparator.reverseOrder());   // 아래에서 위로 바꾼다(위의 줄 번호가 그대로 남게)
        Node root = outline(lines);
        for (GameGroup g : GameKeys.groups()) {
            Node n = root.children.get(g.name());
            if (n == null) continue;
            want.put(n.line, groupDoc(lang, g));
            Node sw = n.children.get(GameGroup.SWITCH);
            if (sw != null && !g.feature()) want.put(sw.line, indented(switchDoc(lang), sw.indent));
            for (GameKey k : g.keys) {
                Node kn = n.children.get(k.name);
                if (kn != null && !k.typedOnly) want.put(kn.line, keyDoc(lang, k, kn.indent));
            }
            for (TypeScope s : g.scopes()) {
                Node sn = n.children.get(s.section());
                if (sn != null) want.put(sn.line, indented(scopeDoc(lang, g, s), sn.indent));
            }
        }
        Node w = root.children.get(WORLDS);
        if (w != null) want.put(w.line, worldsDoc(lang));
        want.forEach((line, doc) -> {
            // 키 바로 위 주석 덩어리 안의 "##" 줄들만 바꾼다. 사람이 다 지웠으면(하나도 없으면) 다시 달지 않는다.
            int from = blockStart(lines, line), first = -1;
            for (int i = line - 1; i >= from; i--) {
                if (!lines.get(i).stripLeading().startsWith(MARK)) continue;
                lines.remove(i);
                first = i;
            }
            if (first >= 0) lines.addAll(first, doc);
        });
        int end = 0;
        while (end < lines.size() && lines.get(end).startsWith(MARK)) end++;
        if (end > 0 && end < lines.size() && lines.get(end).isBlank()) {
            lines.subList(0, end).clear();
            lines.addAll(0, headerDoc(lang));
        }
    }

    private static List<String> indented(List<String> docs, int indent) {
        if (indent == 2) return docs;
        return docs.stream().map(l -> " ".repeat(indent) + l.substring(2)).toList();
    }

    // ------------------------------------------------------------------ 한 값 고치기

    /** path(묶음부터, 또는 worlds·월드 이름부터)의 값을 바꾼 글. 한 줄 꼴({...})로 적힌 곳 안이면 IllegalStateException. */
    static String set(String text, List<String> path, String value) {
        List<String> lines = new ArrayList<>(List.of(text.split("\n", -1)));
        Node cur = outline(lines);
        int depth = 0;
        for (; depth < path.size(); depth++) {
            Node next = cur.children.get(path.get(depth));
            if (next == null) break;
            cur = next;
        }
        if (depth == path.size()) {
            if (!cur.children.isEmpty()) throw new IllegalStateException(Lang.t("game.edit.section", String.join(".", path)));
            String l = lines.get(cur.line);
            String head = l.substring(0, keyEnd(l, cur.indent) + 1) + " " + value;
            String comment = "";
            if (cur.valueAt >= 0) {
                if (cur.end > cur.line + 1) lines.subList(cur.line + 1, cur.end).clear();   // 여러 줄 값
                int c = commentAt(l, cur.valueAt);
                if (c >= 0) comment = l.substring(c);
            } else {
                int c = l.indexOf('#', keyEnd(l, cur.indent));
                if (c >= 0) comment = " " + l.substring(c);
            }
            lines.set(cur.line, head + comment);
            return String.join("\n", lines);
        }
        if (cur.valueAt >= 0) {
            String v = lines.get(cur.line).substring(cur.valueAt).strip();
            if (!v.equals("{}")) throw new IllegalStateException(Lang.t("game.edit.inline", String.join(".", path.subList(0, depth)), cur.line + 1));
            lines.set(cur.line, lines.get(cur.line).substring(0, cur.valueAt).stripTrailing());
        }
        int indent = cur.line < 0 ? 0 : cur.children.isEmpty() ? cur.indent + 2 : cur.children.values().iterator().next().indent;
        List<String> add = new ArrayList<>();
        for (int i = depth; i < path.size(); i++) {
            add.add(" ".repeat(indent) + quoteKey(path.get(i)) + ":" + (i == path.size() - 1 ? " " + value : ""));
            indent += 2;
        }
        lines.addAll(cur.line < 0 ? trimEnd(lines, lines.size()) : cur.end, add);
        return String.join("\n", lines);
    }

    /** 값 뒤 " #" 주석의 자리(앞 공백 포함), 없으면 -1. 따옴표 안의 # 은 아니다. */
    private static int commentAt(String l, int from) {
        char q = 0;
        for (int i = from; i < l.length(); i++) {
            char c = l.charAt(i);
            if (q != 0) {
                if (c == '\\' && q == '"') i++;
                else if (c == q) q = 0;
            } else if (c == '"' || c == '\'') {
                q = c;
            } else if (c == '#' && l.charAt(i - 1) == ' ') {
                int s = i;
                while (s > from && l.charAt(s - 1) == ' ') s--;
                return s;
            }
        }
        return -1;
    }

    /** 그 줄을 없앤 글(비게 된 위 칸도 함께, 묶음·worlds 칸은 남긴다). 없으면 그대로. */
    static String remove(String text, List<String> path) {
        List<String> lines = new ArrayList<>(List.of(text.split("\n", -1)));
        List<Node> chain = new ArrayList<>();
        Node cur = outline(lines);
        for (String p : path) {
            cur = cur.children.get(p);
            if (cur == null) return text;
            chain.add(cur);
        }
        int i = chain.size() - 1;
        while (i > 1 && chain.get(i - 1).children.size() == 1 && !hasOwnComment(lines, chain.get(i - 1))
                && TypeScope.bySection(chain.get(i - 1).key) == null) i--;
        lines.subList(chain.get(i).line, chain.get(i).end).clear();
        return String.join("\n", lines);
    }

    private static boolean hasOwnComment(List<String> lines, Node n) {
        for (int i = n.line; i < n.end; i++) if (lines.get(i).indexOf('#') >= 0) return true;
        return false;
    }

    // ------------------------------------------------------------------ 디스크

    /** 파일 글(줄 끝은 \n 으로). 잘못된 글자 모음이면 고치는 법을 담은 IOException. */
    static String read(Path file) throws IOException {
        byte[] b = Files.readAllBytes(file);
        String t;
        try {
            t = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString();
        } catch (CharacterCodingException e) {
            throw new IOException(Lang.t("game.file.not-utf8", file));
        }
        if (!t.isEmpty() && t.charAt(0) == '\uFEFF') t = t.substring(1);
        return t.replace("\r\n", "\n");
    }

    /** 다른 값이 바뀌지 않았을 때만 갈아 끼운다(임시 파일에 다 쓴 뒤 바꾸므로 중간에 꺼져도 반쪽 파일이 남지 않는다). 원래 줄 끝 모양을 지킨다. */
    static void write(Path file, String text) throws IOException {
        boolean crlf = Files.exists(file) && new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains("\r\n");
        Path real = Files.exists(file) ? file.toRealPath() : file.toAbsolutePath();
        Path tmp = real.resolveSibling(real.getFileName() + ".tmp");
        Files.writeString(tmp, crlf ? text.replace("\n", "\r\n") : text, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, real, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(tmp, real, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public enum Result { CREATED, UPDATED, UNCHANGED }

    /** 없으면 만들고, 있으면 {@link #sync}. 파일이 YAML 로 틀렸으면 손대지 않고 ConfigParseException. */
    static Result ensure(Path file, String lang) throws IOException {
        if (!Files.exists(file)) {
            write(file, create(lang));
            return Result.CREATED;
        }
        String before = read(file), after;
        ConfigSection old = ConfigFormat.YAML.parse(before);
        after = sync(before, lang);
        if (after.equals(before)) return Result.UNCHANGED;
        if (!sameValues(old, ConfigFormat.YAML.parse(after))) throw new IOException(Lang.t("game.file.sync-unsafe", file));
        write(file, after);
        return Result.UPDATED;
    }

    /** old 에 적힌 값이 모두 그대로이고, 새로 생긴 값은 default·빈 칸·켜진 스위치뿐인가. */
    private static boolean sameValues(ConfigSection old, ConfigSection now) {
        return same(old.toMap(), now.toMap());
    }

    private static boolean same(Map<?, ?> a, Map<?, ?> b) {
        for (var e : a.entrySet()) {
            Object x = e.getValue(), y = b.get(e.getKey());
            if (!b.containsKey(e.getKey())) return false;
            if (x == null && y instanceof Map<?, ?> m) {
                if (!same(Map.of(), m)) return false;
            } else if (x instanceof Map<?, ?> mx && y instanceof Map<?, ?> my) {
                if (!same(mx, my)) return false;
            } else if (!java.util.Objects.equals(x, y)) {
                return false;
            }
        }
        for (var e : b.entrySet()) {
            if (a.containsKey(e.getKey())) continue;
            Object y = e.getValue();
            if (y instanceof Map<?, ?> m ? !same(Map.of(), m)
                    : !(y == null || DEFAULT.equals(y) || GameGroup.SWITCH.equals(e.getKey()) && Boolean.TRUE.equals(y))) return false;
        }
        return true;
    }
}
