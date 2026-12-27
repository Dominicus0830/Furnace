// furnace.yml 서비스: 읽기·다시 읽기·한 값 바꾸기·어디서 온 값인지 설명. 서버 하나에 한 벌({@link #current()}).
// 월드는 자기 이름의 칸(Holder)만 들고 있고, 값이 바뀌면 칸 안의 GameValues 를 통째로 갈아 끼운다. 쓰기는 이 객체의 잠금 안에서만 한다.
package org.domi.furnace.server.config.game;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.domi.furnace.api.config.ConfigFormat;
import org.domi.furnace.api.config.ConfigParseException;
import org.domi.furnace.server.i18n.Lang;

public final class GameSettings {

    /** 월드 하나의 지금 값. */
    public static final class Holder {
        private volatile GameValues values;

        Holder(GameValues v) { values = v; }

        public GameValues get() { return values; }
    }

    /** 파일 없이 기본값만 가진 칸(월드에 아직 이름이 없을 때). */
    public static final Holder NONE = new Holder(GameValues.DEFAULT);

    /** 바뀐 월드와 키. */
    public record Change(String world, Set<GameKey> keys) {}

    /** 다시 읽기 결과: 바로 바뀐 키, 다시 켜야 적용되는 키, 틀려서 옛 값을 지킨 자리(이유 포함), 경고. */
    public record Reload(boolean ok, Set<String> applied, Set<String> needRestart, List<String> problems, List<String> warnings) {}

    /** 값 하나의 설명. where 는 이긴 자리, 기본값이면 null. off = 묶음 스위치가 꺼져 적힌 값을 쓰지 않는다. */
    public record Explained(Object value, String slot, String where, boolean off) {}

    private static volatile GameSettings current = new GameSettings(null);

    public static GameSettings current() { return current; }

    public static void install(GameSettings s) { current = s == null ? new GameSettings(null) : s; }

    private final Path file;
    private final Map<String, Holder> holders = new TreeMap<>();
    private final List<Consumer<Change>> listeners = new CopyOnWriteArrayList<>();
    private GameLayer fileLayer = new GameLayer(), properties = new GameLayer();
    private final GameLayer plugin = new GameLayer();
    /** 플러그인이 정한 값: 자리 → 정한 순서대로 (주인, 값). 마지막이 이기고, 주인이 꺼지면 그 앞의 것이 되살아난다. */
    private final Map<GameLayer.Slot, LinkedHashMap<Object, Object>> pluginValues = new LinkedHashMap<>();
    /** 켤 때의 파일 값 — 다시 켜야 적용되는 키는 이것으로 푼다. */
    private GameLayer bootFile = fileLayer;

    private GameSettings(Path file) { this.file = file; }

    // ------------------------------------------------------------------ 읽기

    /**
     * 켤 때: 파일이 없으면 만들고, 있으면 새 키와 서버 언어의 설명을 맞춘 뒤 읽는다. 값이 틀리면 어느 줄이 왜 틀렸는지 모두 담은 IllegalArgumentException
     * (furnace.properties 와 같은 규칙 — 조용히 기본값으로 켜지 않는다).
     */
    public static GameSettings load(Path file, Properties props, Consumer<String> info, Consumer<String> warn) {
        GameSettings s = new GameSettings(file);
        try {
            GameFile.Result r = GameFile.ensure(file, Lang.language());
            if (r == GameFile.Result.CREATED) info.accept(Lang.t("game.boot.created", file));
            else if (r == GameFile.Result.UPDATED) info.accept(Lang.t("game.boot.updated", file));
        } catch (ConfigParseException e) {
            throw new IllegalArgumentException(syntax(file, e), e);
        } catch (IOException e) {
            warn.accept(Lang.t("game.boot.write-failed", file, e.getMessage()));
        }
        List<GameLayer.Problem> problems = new ArrayList<>();
        s.properties = GameLayer.properties(props, problems, warn);
        if (Files.exists(file)) {
            try {
                s.fileLayer = parse(GameFile.read(file), problems, warn);
            } catch (ConfigParseException e) {
                throw new IllegalArgumentException(syntax(file, e), e);
            } catch (IOException e) {
                throw new IllegalArgumentException(e.getMessage(), e);
            }
        }
        if (!problems.isEmpty()) {
            StringBuilder sb = new StringBuilder(Lang.t("game.boot.bad-values", file, problems.size()));
            for (GameLayer.Problem p : problems) sb.append("\n  ").append(p.message());
            throw new IllegalArgumentException(sb.toString());
        }
        s.bootFile = s.fileLayer;
        for (GameLayer.Entry e : s.fileLayer.entries.values()) {   // 같은 자리가 양쪽에 있으면 furnace.yml 이 이긴다고 알린다
            GameLayer.Entry old = s.properties.entries.get(e.slot());
            if (old != null && !old.value().equals(e.value())) info.accept(Lang.t("game.boot.both", e.slot(), GameKey.show(e.value()), old.where(), GameKey.show(old.value())));
        }
        return s;
    }

    /** 시험·도구: 글자에서 바로. */
    static GameSettings ofText(String text, Properties props) {
        GameSettings s = new GameSettings(null);
        List<GameLayer.Problem> problems = new ArrayList<>();
        s.properties = GameLayer.properties(props, problems, w -> {});
        s.fileLayer = parse(text, problems, w -> {});
        if (!problems.isEmpty()) throw new IllegalArgumentException(problems.toString());
        s.bootFile = s.fileLayer;
        return s;
    }

    private static GameLayer parse(String text, List<GameLayer.Problem> problems, Consumer<String> warn) {
        return GameLayer.file(ConfigFormat.YAML.parse(text), GameFile.outline(List.of(text.split("\n", -1))), problems, warn);
    }

    private static String syntax(Path file, ConfigParseException e) { return Lang.t("game.bad.syntax", file, e.line(), e.column(), e.detail()); }

    /** 그 월드의 값 칸(이름마다 하나 — 월드를 내렸다 다시 올려도 같다). */
    public synchronized Holder holder(String world) {
        return holders.computeIfAbsent(world, w -> new Holder(resolver().resolve(w)));
    }

    /** 값이 바뀐 뒤 부를 것(설정을 다른 곳에 옮겨 담는 기능용). 바꾼 스레드에서 부른다. */
    public void onChange(Consumer<Change> l) { listeners.add(l); }

    private GameResolver resolver() { return new GameResolver(plugin, fileLayer, properties); }

    /** 모든 칸을 다시 풀고 바뀐 키를 모은다. */
    private Set<GameKey> refresh() {
        GameResolver now = resolver();
        GameResolver boot = bootFile == fileLayer ? now : new GameResolver(plugin, bootFile, properties);
        Set<GameKey> all = new java.util.LinkedHashSet<>();
        List<Change> changes = new ArrayList<>();
        holders.forEach((w, h) -> {
            GameValues next = now.resolve(w);
            if (boot != now) next = next.keepingRestartKeys(boot.resolve(w));
            Set<GameKey> keys = new java.util.LinkedHashSet<>();
            for (GameKey k : GameKeys.all()) if (!next.same(k, h.values)) keys.add(k);
            if (keys.isEmpty()) return;
            h.values = next;
            all.addAll(keys);
            changes.add(new Change(w, keys));
        });
        for (Change c : changes) for (Consumer<Change> l : listeners) l.accept(c);
        return all;
    }

    // ------------------------------------------------------------------ 다시 읽기·바꾸기

    /** 파일을 다시 읽는다. 문법이 틀리면 아무것도 바꾸지 않고, 값 몇 개가 틀리면 그 값만 옛 값으로 둔다. */
    public synchronized Reload reload() {
        List<String> warnings = new ArrayList<>(), messages = new ArrayList<>();
        if (file == null) return new Reload(true, Set.of(), Set.of(), List.of(), List.of());   // 파일 없이 켠 서버(시험·도구)
        if (!Files.exists(file)) return new Reload(false, Set.of(), Set.of(), List.of(Lang.t("game.reload.no-file", file)), List.of());
        List<GameLayer.Problem> problems = new ArrayList<>();
        GameLayer next;
        try {
            next = parse(GameFile.read(file), problems, warnings::add);
        } catch (ConfigParseException e) {
            return new Reload(false, Set.of(), Set.of(), List.of(syntax(file, e)), List.of());
        } catch (IOException e) {
            return new Reload(false, Set.of(), Set.of(), List.of(e.getMessage()), List.of());
        }
        for (GameLayer.Problem p : problems) {
            GameLayer.Entry old = fileLayer.entries.get(p.slot());
            if (old != null) next.entries.put(p.slot(), old);
            messages.add(p.message());
        }
        GameLayer before = fileLayer;
        fileLayer = next;
        refresh();
        Set<String> applied = new java.util.TreeSet<>(), restart = new java.util.TreeSet<>();
        for (GameLayer.Slot s : changedSlots(before, next)) if (s.key() == null || s.key().live) applied.add(s.toString());
        // 다시 켜야 하는 키는 켤 때 값과 견준다 — 되돌려 놓았으면 알릴 것이 없다
        for (GameLayer.Slot s : changedSlots(bootFile, next)) if (waitsForRestart(s)) restart.add(s.toString());
        return new Reload(true, applied, restart, messages, warnings);
    }

    private static boolean waitsForRestart(GameLayer.Slot s) {
        if (s.key() != null) return !s.key().live;
        return s.group().keys.stream().anyMatch(k -> !k.live);
    }

    private static List<GameLayer.Slot> changedSlots(GameLayer a, GameLayer b) {
        Set<GameLayer.Slot> all = new java.util.LinkedHashSet<>(a.entries.keySet());
        all.addAll(b.entries.keySet());
        List<GameLayer.Slot> out = new ArrayList<>();
        for (GameLayer.Slot s : all) {
            GameLayer.Entry x = a.entries.get(s), y = b.entries.get(s);
            if (x == null || y == null || !x.value().equals(y.value())) out.add(s);
        }
        return out;
    }

    /** 고칠 자리: 키 또는 묶음 스위치("묶음.enabled"), 월드(없으면 null), 종류(없으면 null). 모르는 이름이면 이유를 담은 IllegalArgumentException. */
    private static GameLayer.Slot slot(String path, String world, String type) {
        GameKey k = GameKeys.byPath(path);
        if (k == null) {
            int dot = path.lastIndexOf('.');
            GameGroup g = dot > 0 && path.substring(dot + 1).equals(GameGroup.SWITCH) ? GameKeys.group((CharSequence) path.substring(0, dot)) : null;
            if (g == null) throw new IllegalArgumentException(Lang.t("game.edit.unknown-key", path));
            if (type != null) throw new IllegalArgumentException(Lang.t("game.edit.no-types", path));
            return new GameLayer.Slot(world, g, null, null);
        }
        if (type == null && k.typedOnly) throw new IllegalArgumentException(Lang.t("game.edit.needs-type", path, k.scope.section()));
        if (type != null) {
            if (k.scope == null) throw new IllegalArgumentException(Lang.t("game.edit.no-types", path));
            if ((k.scope != TypeScope.ITEM || org.domi.furnace.server.item.ItemContext.installed()) && Selector.type(k.scope, type).ids(k.scope).isEmpty()) throw new IllegalArgumentException(Lang.t("game.edit.unknown-type", type));
        }
        return new GameLayer.Slot(world, k.group, k, type);
    }

    /** 파일에 적고 바로 적용한다. 틀린 값·없는 이름이면 아무것도 바꾸지 않고 IllegalArgumentException, 파일을 못 고치면 IOException. */
    public synchronized Reload set(String path, String world, String type, String value) throws IOException {
        GameLayer.Slot s = slot(path, world, type);
        Object v = value.strip().equals(GameFile.DEFAULT) ? null : s.key() == null ? GameLayer.switchValue(value) : s.key().parse(value);
        return edit(t -> GameFile.set(t, existing(t, s), v == null ? GameFile.DEFAULT : GameFile.quoteValue(v)));
    }

    /** 적은 값을 지운다(전체 값은 default 로, 월드별·종류별 줄은 없앤다). */
    public synchronized Reload reset(String path, String world, String type) throws IOException {
        GameLayer.Slot s = slot(path, world, type);
        return edit(t -> {
            List<String> p = existing(t, s);
            return world == null && type == null ? GameFile.set(t, p, s.key() == null ? "true" : GameFile.DEFAULT) : GameFile.remove(t, p);
        });
    }

    /** 한꺼번에 적을 값 하나: "묶음.키", 월드(null = 전체), 종류(null = 바탕값), 값. */
    public record Edit(String key, String world, String type, Object value) {}

    /** {@link #importInto} 의 결과. refused 는 적지 못한 값과 까닭. */
    public record Imported(List<Edit> written, List<Edit> kept, Map<Edit, String> refused) {}

    /**
     * 서버가 설정을 읽기 전에(다른 서버 설정 가져오기) 파일에 값 여러 개를 적는다. 파일이 없으면 모든 키와 설명이 든 파일로 만든다.
     * 이미 적혀 있는 자리는 사람이 정한 것이라 그대로 두고 kept 로 알린다. 아이템 이름은 아이템 표를 아직 못 읽는 때라 여기서 확인하지 않는다(읽을 때 모르는 이름을 알린다).
     */
    public static Imported importInto(Path file, List<Edit> edits) throws IOException {
        Imported r = new Imported(new ArrayList<>(), new ArrayList<>(), new LinkedHashMap<>());
        String before = Files.exists(file) ? GameFile.read(file) : "", text = before.isBlank() ? GameFile.create(Lang.language()) : before;
        try {
            for (Edit e : edits) {
                try {
                    GameLayer.Slot s = slot(e.key(), e.world(), e.type());
                    Object v = s.key() == null ? GameLayer.switchValue(e.value()) : s.key().parse(e.value());
                    List<String> path = existing(text, s);
                    Object old = ConfigFormat.YAML.parse(text).getAt(path);
                    if (old != null && !old.equals(GameFile.DEFAULT) && !(s.key() == null && old.equals(true))) {
                        r.kept().add(e);
                        continue;
                    }
                    text = GameFile.set(text, path, GameFile.quoteValue(v));
                    r.written().add(e);
                } catch (IllegalArgumentException | IllegalStateException x) {
                    r.refused().put(e, x.getMessage());
                }
            }
            ConfigFormat.YAML.parse(text);
        } catch (ConfigParseException e) {
            throw new IOException(syntax(file, e), e);
        }
        if (!r.written().isEmpty()) GameFile.write(file, text);
        return r;
    }

    /** 종류 이름을 다르게 적어 둔 같은 줄(zombie · minecraft:zombie)이 있으면 그 줄을 고친다. */
    private static List<String> existing(String text, GameLayer.Slot s) {
        List<String> p = new ArrayList<>(s.path());
        if (s.type() == null) return p;
        GameFile.Node n = GameFile.outline(List.of(text.split("\n", -1)));
        int at = p.size() - 2;
        for (int i = 0; i < at && n != null; i++) n = n.children.get(p.get(i));
        if (n == null) return p;
        Selector want = Selector.type(s.key().scope, s.type());
        for (String c : n.children.keySet()) if (Selector.type(s.key().scope, c).equals(want)) p.set(at, c);
        return p;
    }

    private Reload edit(java.util.function.UnaryOperator<String> change) throws IOException {
        if (file == null) throw new IOException(Lang.t("game.reload.no-file", "furnace.yml"));
        String before = Files.exists(file) ? GameFile.read(file) : GameFile.create(Lang.language());
        String after;
        try {
            ConfigFormat.YAML.parse(before);
            after = change.apply(before);
            ConfigFormat.YAML.parse(after);
        } catch (ConfigParseException e) {
            throw new IOException(syntax(file, e), e);
        } catch (IllegalStateException e) {
            throw new IOException(e.getMessage(), e);
        }
        if (!after.equals(before)) GameFile.write(file, after);
        return reload();
    }

    // ------------------------------------------------------------------ 플러그인

    /** 플러그인이 코드로 정한 값(파일에 적지 않는다). value 가 null 이면 그 주인의 값을 지운다. */
    public synchronized void pluginSet(Object owner, String ownerName, String path, String world, String type, Object value) {
        GameLayer.Slot s = slot(path, world, type);
        Object v = value == null ? null : s.key() == null ? GameLayer.switchValue(value) : s.key().parse(value);
        LinkedHashMap<Object, Object> m = pluginValues.computeIfAbsent(s, k -> new LinkedHashMap<>());
        m.remove(owner);
        if (v != null) m.put(owner, new Object[] {ownerName, v});
        rebuild(s);
        refresh();
    }

    /** 플러그인이 꺼질 때: 그 주인이 정한 값을 모두 지운다. */
    public synchronized void pluginRemove(Object owner) {
        boolean any = false;
        for (GameLayer.Slot s : List.copyOf(pluginValues.keySet())) {
            if (pluginValues.get(s).remove(owner) == null) continue;
            rebuild(s);
            any = true;
        }
        if (any) refresh();
    }

    private void rebuild(GameLayer.Slot s) {
        LinkedHashMap<Object, Object> m = pluginValues.get(s);
        if (m.isEmpty()) {
            pluginValues.remove(s);
            plugin.entries.remove(s);
            return;
        }
        Object[] last = (Object[]) m.lastEntry().getValue();
        plugin.put(s, last[1], Lang.t("game.where.plugin", last[0]));
    }

    // ------------------------------------------------------------------ 보기

    /** 이 월드(없으면 전체)·종류(없으면 바탕값)에서 지금 쓰는 값과 그것을 정한 자리. */
    public synchronized Explained explain(String path, String world, String type) {
        GameKey k = GameKeys.byPath(path);
        GameResolver r = resolver();
        if (k == null) {
            GameLayer.Slot s = slot(path, world, type);
            GameLayer.Entry e = r.switchEntry(s.group(), world);
            return new Explained(e == null || (Boolean) e.value(), e == null ? null : e.slot().toString(), e == null ? null : e.where(), false);
        }
        if (type != null) slot(path, world, type);   // 이름 확인
        if (!k.live && bootFile != fileLayer) r = new GameResolver(plugin, bootFile, properties);
        boolean off = !k.group.feature() && !r.on(k.group, world);
        GameLayer.Entry e;
        Object def = k.def;
        if (type == null) {
            e = r.base(k, world);
        } else {
            int id = Selector.type(k.scope, type).ids(k.scope).get(0);
            e = r.typed(k, world, id, k.scope.nameOf(id));
            def = k.defaultFor(id);
        }
        return new Explained(e == null ? def : e.value(), e == null ? null : e.slot().toString(), e == null ? null : e.where(), off);
    }

    /** 이 키에 적힌 모든 자리(파일·옛 파일·플러그인), "자리 = 값 [출처]" 의 세 부분. */
    public synchronized List<String[]> written(GameKey k) {
        List<String[]> out = new ArrayList<>();
        for (GameLayer l : new GameLayer[] {plugin, fileLayer, properties}) {
            for (GameLayer.Entry e : l.entries.values()) {
                if (e.slot().key() == k) out.add(new String[] {e.slot().toString(), GameKey.show(e.value()), e.where()});
            }
        }
        return out;
    }

    /** 기본값과 다르게 적힌 자리가 있는가. furnace.properties 는 처음부터 기본값을 적어 두므로 적혀 있는 것만으로는 바꾼 것이 아니다. */
    public synchronized boolean changed(GameKey k) {
        for (GameLayer l : new GameLayer[] {plugin, fileLayer, properties}) {
            for (GameLayer.Entry e : l.entries.values()) {
                if (e.slot().key() != k) continue;
                if (e.type() == null ? !e.value().equals(k.def) : e.type().ids(k.scope).stream().anyMatch(id -> !e.value().equals(k.defaultFor(id)))) return true;
            }
        }
        return false;
    }

    /** 묶음 스위치가 그 월드(null = 전체)에서 켜져 있는가. */
    public synchronized boolean on(GameGroup g, String world) { return resolver().on(g, world); }

    /** 파일에 이름을 적었지만 loaded 에 없는 월드들(별표 모양은 빼고) — 이름을 잘못 적었는지 알리는 데 쓴다. */
    public synchronized Set<String> unknownWorlds(java.util.Collection<String> loaded) {
        Set<String> out = new java.util.TreeSet<>();
        for (GameLayer.Entry e : fileLayer.entries.values()) {
            if (e.world() != null && e.world().mode() == Selector.Mode.EXACT && !loaded.contains(e.slot().world())) out.add(e.slot().world());
        }
        return out;
    }
}
