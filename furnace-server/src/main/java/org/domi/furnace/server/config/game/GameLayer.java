// 한 출처(furnace.yml · furnace.properties · 플러그인)에 적힌 값들. 풀 때 이기는 순서는 GameResolver 가 정한다.
package org.domi.furnace.server.config.game;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;
import org.domi.furnace.api.config.ConfigSection;
import org.domi.furnace.server.config.Config;
import org.domi.furnace.server.config.OptionKeys;
import org.domi.furnace.server.i18n.Lang;

final class GameLayer {

    /** 적힌 자리 하나. world·type 은 고르기 글자(없으면 null), key 가 null 이면 묶음 스위치. */
    record Slot(String world, GameGroup group, GameKey key, String type) {
        Slot {
            if (type != null) type = Selector.type(key.scope, type).shown();   // stone · minecraft:stone · Stone 은 같은 자리다
        }

        List<String> path() {
            List<String> p = new ArrayList<>();
            if (world != null) {
                p.add(GameFile.WORLDS);
                p.add(world);
            }
            p.add(group.name());
            if (type != null) {
                p.add(key.scope.section());
                p.add(type);
            }
            p.add(key == null ? GameGroup.SWITCH : key.name);
            return p;
        }

        @Override public String toString() { return String.join(".", path()); }
    }

    /** where: 사람에게 보일 출처(파일과 줄, 플러그인 이름). */
    record Entry(Slot slot, Selector world, Selector type, Object value, String where) {}

    final Map<Slot, Entry> entries = new LinkedHashMap<>();

    void put(Slot s, Object value, String where) {
        entries.put(s, new Entry(s, s.world == null ? null : Selector.world(s.world), s.type == null ? null : Selector.type(s.key.scope, s.type), value, where));
    }

    // ------------------------------------------------------------------ furnace.yml

    /** 틀린 값 하나: 자리와 이유. */
    record Problem(Slot slot, String message) {}

    /** 파일 읽기. 틀린 값은 problems 에, 모르는 키·이름은 warn 에. */
    static GameLayer file(ConfigSection root, GameFile.Node outline, List<Problem> problems, Consumer<String> warn) {
        GameLayer out = new GameLayer();
        for (String name : root.keys(false)) {
            Object v = root.getAt(List.of(name));
            GameFile.Node n = outline.children.get(name);
            if (name.equals(GameFile.VERSION)) continue;
            if (name.equals(GameFile.WORLDS)) {
                if (v == null) continue;
                if (!(v instanceof ConfigSection ws)) {
                    warn.accept(Lang.t("game.warn.not-section", name + at(n)));
                    continue;
                }
                for (String w : ws.keys(false)) {
                    Object wv = ws.getAt(List.of(w));
                    GameFile.Node wn = child(n, w);
                    if (wv == null) continue;
                    if (!(wv instanceof ConfigSection gs)) {
                        warn.accept(Lang.t("game.warn.not-section", GameFile.WORLDS + "." + w + at(wn)));
                        continue;
                    }
                    for (String g : gs.keys(false)) out.readGroup(w, g, gs.getAt(List.of(g)), child(wn, g), problems, warn);
                }
                continue;
            }
            out.readGroup(null, name, v, n, problems, warn);
        }
        return out;
    }

    private static GameFile.Node child(GameFile.Node n, String key) { return n == null ? null : n.children.get(key); }

    private static String at(GameFile.Node n) { return n == null ? "" : " " + Lang.t("game.at-line", n.line + 1); }

    private void readGroup(String world, String name, Object v, GameFile.Node n, List<Problem> problems, Consumer<String> warn) {
        String shown = (world == null ? "" : GameFile.WORLDS + "." + world + ".") + name;
        GameGroup g = GameKeys.group((CharSequence) name);
        if (g == null) {
            List<String> pool = new ArrayList<>();
            GameKeys.groups().forEach(x -> pool.add(x.name()));
            unknown(shown + at(n), OptionKeys.closest(name, pool), warn);
            return;
        }
        if (v == null) return;
        if (!(v instanceof ConfigSection s)) {
            warn.accept(Lang.t("game.warn.not-section", shown + at(n)));
            return;
        }
        for (String k : s.keys(false)) {
            Object kv = s.getAt(List.of(k));
            GameFile.Node kn = child(n, k);
            TypeScope scope = g.scope(k);
            if (scope != null) {
                if (kv == null) continue;
                if (kv instanceof ConfigSection types) readTypes(world, g, scope, shown + "." + k, types, kn, problems, warn);
                else warn.accept(Lang.t("game.warn.not-section", shown + "." + k + at(kn)));
                continue;
            }
            if (k.equals(GameGroup.SWITCH) && !g.feature()) {
                read(new Slot(world, g, null, null), kv, kn, problems);
                continue;
            }
            GameKey key = GameKeys.byPath(name + "." + k);
            if (key == null || key.typedOnly) {
                List<String> pool = new ArrayList<>(List.of(GameGroup.SWITCH));
                for (GameKey x : g.keys) if (!x.typedOnly) pool.add(x.name);
                for (TypeScope x : g.scopes()) pool.add(x.section());
                if (key != null) warn.accept(Lang.t("game.warn.typed-only", shown + "." + k + at(kn), key.scope.section()));
                else unknown(shown + "." + k + at(kn), OptionKeys.closest(k, pool), warn);
                continue;
            }
            read(new Slot(world, g, key, null), kv, kn, problems);
        }
    }

    private void readTypes(String world, GameGroup g, TypeScope scope, String shown, ConfigSection types, GameFile.Node n, List<Problem> problems, Consumer<String> warn) {
        for (String t : types.keys(false)) {
            Object tv = types.getAt(List.of(t));
            GameFile.Node tn = child(n, t);
            if (tv == null) continue;
            Selector sel = Selector.type(scope, t);
            if (sel.ids(scope).isEmpty()) {
                List<String> pool = new ArrayList<>();
                if (sel.mode() == Selector.Mode.GROUP) scope.groups().forEach(x -> pool.add("#" + x));
                else for (String x : scope.names()) pool.add(x.startsWith("minecraft:") ? x.substring(10) : x);
                String near = sel.mode() == Selector.Mode.WILDCARD ? null : OptionKeys.closest(sel.shown(), pool);
                warn.accept(Lang.t("game.warn.unknown-type", shown + "." + t + at(tn)) + (near == null ? "" : " " + Lang.t("cfg.unknown-key-suggest", near)));
            }
            if (!(tv instanceof ConfigSection s)) {
                warn.accept(Lang.t("game.warn.not-section", shown + "." + t + at(tn)));
                continue;
            }
            for (String k : s.keys(false)) {
                GameFile.Node kn = child(tn, k);
                GameKey key = GameKeys.byPath(g.name() + "." + k);
                if (key == null || key.scope != scope) {
                    List<String> pool = new ArrayList<>();
                    for (GameKey x : g.keys) if (x.scope == scope) pool.add(x.name);
                    unknown(shown + "." + t + "." + k + at(kn), OptionKeys.closest(k, pool), warn);
                    continue;
                }
                read(new Slot(world, g, key, t), s.getAt(List.of(k)), kn, problems);
            }
        }
    }

    private static void unknown(String what, String near, Consumer<String> warn) {
        warn.accept(Lang.t("game.warn.unknown", what) + (near == null ? "" : " " + Lang.t("cfg.unknown-key-suggest", near)));
    }

    private void read(Slot slot, Object raw, GameFile.Node n, List<Problem> problems) {
        if (raw == null || GameFile.DEFAULT.equals(raw)) return;   // 안 적은 것과 같다
        try {
            if (raw instanceof String s) raw = org.domi.furnace.server.config.FurnaceProps.expandEnv(slot.toString(), s);
            put(slot, slot.key == null ? switchValue(raw) : slot.key.parse(raw), Lang.t("game.where.file", n == null ? "?" : n.line + 1));
        } catch (IllegalArgumentException e) {
            problems.add(new Problem(slot, slot + at(n) + ": " + e.getMessage()));
        }
    }

    static Boolean switchValue(Object raw) {
        String s = String.valueOf(raw).strip();
        if (s.equalsIgnoreCase("true")) return true;
        if (s.equalsIgnoreCase("false")) return false;
        throw new IllegalArgumentException(Lang.t("game.bad.bool", s));
    }

    // ------------------------------------------------------------------ furnace.properties

    static GameLayer properties(Properties p, List<Problem> problems, Consumer<String> warn) {
        GameLayer out = new GameLayer();
        for (GameKey k : GameKeys.all()) {
            if (k.legacy != null) out.property(p, k.legacy, new Slot(null, k.group, k, null), problems);
            if (k.legacyWorlds != null) {
                for (String name : new java.util.TreeSet<>(p.stringPropertyNames())) {
                    if (!name.startsWith(k.legacyWorlds) || name.length() == k.legacyWorlds.length() || p.getProperty(name).isBlank()) continue;
                    String w = name.substring(k.legacyWorlds.length());
                    out.distance(name, p.getProperty(name).strip(), new Slot(w.equals("default") ? "*" : w, k.group, k, null), warn);
                }
            }
            if (k.legacyTyped != null) {
                for (String type : k.scope.names()) out.property(p, k.legacyTyped + type, new Slot(null, k.group, k, type), problems);
            }
        }
        return out;
    }

    /** 월드별 거리(view-distance.<월드>): 숫자가 아니면 버리고 2~32 밖이면 자른다 — 서버를 못 켜게 하지 않고 알리기만 한다. */
    private void distance(String name, String v, Slot slot, Consumer<String> warn) {
        int n;
        try {
            n = Integer.parseInt(v);
        } catch (NumberFormatException e) {
            warn.accept(Lang.t("world.distance-not-number", name, v));
            return;
        }
        int clamped = Math.clamp(n, Config.MIN_VIEW_DISTANCE, Config.MAX_VIEW_DISTANCE);
        if (clamped != n) warn.accept(Lang.t("world.distance-clamped", name, n, clamped));
        put(slot, clamped, Lang.t("game.where.properties", name));
    }

    private void property(Properties p, String name, Slot slot, List<Problem> problems) {
        String v = p.getProperty(name);
        if (v == null || v.isBlank()) return;
        try {
            put(slot, slot.key.parse(v), Lang.t("game.where.properties", name));
        } catch (IllegalArgumentException e) {
            problems.add(new Problem(slot, "furnace.properties " + name + ": " + e.getMessage()));
        }
    }
}
