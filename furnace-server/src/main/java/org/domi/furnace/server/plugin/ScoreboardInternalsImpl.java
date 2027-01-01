// 점수판 다리 구현: 서버 주 점수판(ServerScoreboard)을 이름 값으로 감싼다. 서버 점수판이 잠금으로 지켜지므로 어느 스레드에서도 부를 수 있다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.scores.ChatFormatting;
import org.domi.furnace.server.scores.DisplaySlot;
import org.domi.furnace.server.scores.NumberFormat;
import org.domi.furnace.server.scores.Objective;
import org.domi.furnace.server.scores.ObjectiveCriteria;
import org.domi.furnace.server.scores.PlayerTeam;
import org.domi.furnace.server.scores.Score;
import org.domi.furnace.server.scores.ScoreAccess;
import org.domi.furnace.server.scores.ScoreHolder;
import org.domi.furnace.server.scores.Scoreboard;
import org.domi.furnace.server.scores.ServerScoreboard;

// ScoreboardInternals 를 직접 구현하지 않는다 — 그 안의 같은 이름 형식(Objective·NumberFormat·ScoreAccess)이 서버 형식을 가린다.
final class ScoreboardInternalsImpl {

    private final PluginHost host;

    ScoreboardInternalsImpl(PluginHost host) { this.host = host; }

    private final ScoreboardInternals bridge = new ScoreboardInternals() {
        @Override public Board main() { return ScoreboardInternalsImpl.this.main(); }

        @Override public Board newBoard() { return wrap(host.core().scoreboards().newBoard()); }

        @Override
        public java.util.List<Board> all() {
            java.util.List<Board> out = new java.util.ArrayList<>();
            for (ServerScoreboard b : host.core().scoreboards().all()) out.add(wrap(b));
            return out;
        }

        @Override
        public Board playerBoard(java.util.UUID player) { return wrap(host.core().scoreboards().boardOf(player)); }

        @Override
        public void setPlayerBoard(java.util.UUID player, Board board) {
            java.util.Objects.requireNonNull(board, "board");
            var p = host.core().playerByUuid(player);
            if (p == null) throw new IllegalStateException("Cannot set scoreboard yet (invalid player connection)");
            if (p.isDisconnected()) return;   // 끊기는 중(Paper 도 이 경합은 조용히 넘긴다 — 퇴장 정리 뒤 남는 칸을 막는다)
            host.core().scoreboards().setBoard(p, ((MainBoard) board).board);
        }

        @Override
        public void forgetPlayerBoard(java.util.UUID player) { host.core().scoreboards().playerLeft(player); }

        @Override
        public Criteria criteria(String name) {
            if (name == null) return null;
            return ObjectiveCriteria.byName(name).map(ScoreboardInternalsImpl::criteriaOf).orElse(null);
        }

        @Override
        public List<Criteria> defaultCriteria() {
            return ObjectiveCriteria.defaults().stream().map(ScoreboardInternalsImpl::criteriaOf).toList();
        }
    };

    private static ScoreboardInternals.Criteria criteriaOf(ObjectiveCriteria c) {
        return new ScoreboardInternals.Criteria(c.name(), c.isReadOnly(), c.defaultRenderType().id());
    }

    ScoreboardInternals bridge() { return bridge; }

    ScoreboardInternals.Board main() { return wrap(host.core().scoreboard()); }

    /** 서버 점수판마다 손잡이 하나(점수판에 붙여 두어 함께 사라진다). */
    private static MainBoard wrap(ServerScoreboard sb) {
        synchronized (sb) {
            if (sb.apiHandle() instanceof MainBoard m) return m;
            MainBoard m = new MainBoard(sb);
            sb.apiHandle(m);
            return m;
        }
    }

    // ------------------------------------------------------------------ 값 바꾸기

    static ScoreboardInternals.NumberFormat toApi(NumberFormat f) {
        if (f == null) return null;
        return switch (f) {
            case NumberFormat.Blank b -> ScoreboardInternals.NumberFormat.BLANK;
            case NumberFormat.Styled s -> ScoreboardInternals.NumberFormat.styled(s.style());
            case NumberFormat.Fixed x -> ScoreboardInternals.NumberFormat.fixed(x.value());
        };
    }

    static NumberFormat fromApi(ScoreboardInternals.NumberFormat f) {
        if (f == null) return null;
        return switch (f.type()) {
            case 0 -> NumberFormat.BLANK;
            case 1 -> new NumberFormat.Styled(need(f.style(), "styled number format without a style"));
            case 2 -> new NumberFormat.Fixed(need(f.fixed(), "fixed number format without a text"));
            default -> throw new IllegalArgumentException("unknown number format type " + f.type());
        };
    }

    private static <T> T need(T v, String why) {
        if (v == null) throw new IllegalArgumentException(why);
        return v;
    }

    static ObjectiveCriteria.RenderType renderType(String s) {
        for (ObjectiveCriteria.RenderType r : ObjectiveCriteria.RenderType.values()) if (r.id().equals(s)) return r;
        throw new IllegalArgumentException("unknown render type " + s);
    }

    static DisplaySlot slot(int id) {
        for (DisplaySlot d : DisplaySlot.values()) if (d.id() == id) return d;
        throw new IllegalArgumentException("unknown display slot " + id);
    }

    static PlayerTeam.Visibility visibility(String s) {
        PlayerTeam.Visibility v = PlayerTeam.Visibility.byName(s);
        if (v == null) throw new IllegalArgumentException("unknown team visibility " + s);
        return v;
    }

    static PlayerTeam.CollisionRule collision(String s) {
        PlayerTeam.CollisionRule v = PlayerTeam.CollisionRule.byName(s);
        if (v == null) throw new IllegalArgumentException("unknown team collision rule " + s);
        return v;
    }

    static ChatFormatting formatting(String s) {
        for (ChatFormatting f : ChatFormatting.values()) if (f.key().equals(s)) return f;
        throw new IllegalArgumentException("unknown chat formatting " + s);
    }

    private static ScoreHolder holder(String name, Text display) {
        if (display == null) return ScoreHolder.forNameOnly(name);
        return new ScoreHolder() {
            @Override public String scoreboardName() { return name; }

            @Override public Text displayName() { return display; }
        };
    }

    // ------------------------------------------------------------------ 점수판

    private static final class MainBoard implements ScoreboardInternals.Board {
        final ServerScoreboard board;
        private final java.util.concurrent.ConcurrentMap<Object, Object> attachments = new java.util.concurrent.ConcurrentHashMap<>();

        MainBoard(ServerScoreboard board) { this.board = board; }

        @Override public java.util.concurrent.ConcurrentMap<Object, Object> attachments() { return attachments; }

        Obj wrap(Objective o) {
            return o == null ? null : (Obj) o.apiHandle(() -> new Obj(o));
        }

        Tm wrap(PlayerTeam t) {
            return t == null ? null : (Tm) t.apiHandle(() -> new Tm(t));
        }

        private Objective unwrap(ScoreboardInternals.Objective o) {
            if (o == null) return null;
            if (!(o instanceof Obj x)) throw new IllegalArgumentException("not a server objective handle: " + o);
            return x.o;
        }

        private PlayerTeam unwrap(ScoreboardInternals.Team t) {
            if (!(t instanceof Tm x)) throw new IllegalArgumentException("not a server team handle: " + t);
            return x.t;
        }

        @Override public ScoreboardInternals.Objective objective(String name) { return wrap(board.getObjective(name)); }

        @Override
        public ScoreboardInternals.Objective addObjective(String name, String criteria, Text displayName, String renderType, boolean displayAutoUpdate,
                                                          ScoreboardInternals.NumberFormat numberFormat) {
            ObjectiveCriteria c = ObjectiveCriteria.byName(criteria).orElseThrow(() -> new IllegalArgumentException("unknown criteria " + criteria));
            return wrap(board.addObjective(name, c, displayName, renderType(renderType), displayAutoUpdate, fromApi(numberFormat)));
        }

        @Override
        public List<ScoreboardInternals.Objective> objectives() {
            List<ScoreboardInternals.Objective> out = new ArrayList<>();
            for (Objective o : board.getObjectives()) out.add(wrap(o));
            return out;
        }

        @Override public void removeObjective(ScoreboardInternals.Objective objective) { board.removeObjective(unwrap(objective)); }

        @Override public ScoreboardInternals.Objective displayObjective(int slot) { return wrap(board.getDisplayObjective(slot(slot))); }

        @Override public void setDisplayObjective(int slot, ScoreboardInternals.Objective objective) { board.setDisplayObjective(slot(slot), unwrap(objective)); }

        @Override public int objectiveDisplaySlotCount(ScoreboardInternals.Objective objective) { return board.getObjectiveDisplaySlotCount(unwrap(objective)); }

        @Override
        public ScoreboardInternals.ScoreAccess score(String holder, Text displayName, ScoreboardInternals.Objective objective, boolean forceWritable) {
            return access(board.getOrCreatePlayerScore(holder(holder, displayName), unwrap(objective), forceWritable));
        }

        @Override
        public ScoreboardInternals.ScoreInfo scoreInfo(String holder, ScoreboardInternals.Objective objective) {
            synchronized (board) {
                Score s = board.getPlayerScoreInfo(ScoreHolder.forNameOnly(holder), unwrap(objective));
                return s == null ? null : new ScoreboardInternals.ScoreInfo(s.value(), s.isLocked(), s.display(), toApi(s.numberFormat()));
            }
        }

        @Override
        public List<ScoreboardInternals.ScoreEntry> listScores(ScoreboardInternals.Objective objective) {
            List<ScoreboardInternals.ScoreEntry> out = new ArrayList<>();
            for (Scoreboard.PlayerScoreEntry e : board.listPlayerScores(unwrap(objective))) {
                out.add(new ScoreboardInternals.ScoreEntry(e.owner(), e.value(), e.display(), toApi(e.numberFormatOverride())));
            }
            return out;
        }

        @Override
        public Map<ScoreboardInternals.Objective, Integer> listScores(String holder) {
            Map<ScoreboardInternals.Objective, Integer> out = new LinkedHashMap<>();
            board.listPlayerScores(ScoreHolder.forNameOnly(holder)).forEach((o, v) -> out.put(wrap(o), v));
            return out;
        }

        @Override
        public List<String> trackedPlayers() {
            List<String> out = new ArrayList<>();
            for (ScoreHolder h : board.getTrackedPlayers()) out.add(h.scoreboardName());
            return out;
        }

        @Override public void resetAllScores(String holder) { board.resetAllPlayerScores(ScoreHolder.forNameOnly(holder)); }

        @Override public void resetScore(String holder, ScoreboardInternals.Objective objective) { board.resetSinglePlayerScore(ScoreHolder.forNameOnly(holder), unwrap(objective)); }

        @Override
        public List<ScoreboardInternals.ScoreAccess> forAllObjectives(String criteria, String holder, Text displayName) {
            ObjectiveCriteria c = ObjectiveCriteria.byName(criteria).orElse(null);
            if (c == null) return List.of();
            List<ScoreboardInternals.ScoreAccess> out = new ArrayList<>();
            board.forAllObjectives(c, holder(holder, displayName), a -> out.add(access(a)));
            return out;
        }

        @Override public void entityRemoved(String holder) { board.entityRemoved(holder); }

        @Override public ScoreboardInternals.Team team(String name) { return wrap(board.getPlayerTeam(name)); }

        @Override public ScoreboardInternals.Team addTeam(String name) { return wrap(board.addPlayerTeam(name)); }

        @Override public void removeTeam(ScoreboardInternals.Team team) { board.removePlayerTeam(unwrap(team)); }

        @Override public boolean addPlayerToTeam(String player, ScoreboardInternals.Team team) { return board.addPlayerToTeam(player, unwrap(team)); }

        @Override public boolean removePlayerFromTeam(String player) { return board.removePlayerFromTeam(player); }

        @Override
        public boolean addPlayersToTeam(java.util.Collection<String> players, ScoreboardInternals.Team team) { return board.addPlayersToTeam(players, unwrap(team)); }

        @Override
        public void removePlayersFromTeam(java.util.Collection<String> players, ScoreboardInternals.Team team) { board.removePlayersFromTeam(players, unwrap(team)); }

        @Override public void removePlayerFromTeam(String player, ScoreboardInternals.Team team) { board.removePlayerFromTeam(player, unwrap(team)); }

        @Override
        public List<ScoreboardInternals.Team> teams() {
            List<ScoreboardInternals.Team> out = new ArrayList<>();
            for (PlayerTeam t : board.getPlayerTeams()) out.add(wrap(t));
            return Collections.unmodifiableList(out);
        }

        @Override public ScoreboardInternals.Team playersTeam(String player) { return wrap(board.getPlayersTeam(player)); }
    }

    private static ScoreboardInternals.ScoreAccess access(ScoreAccess a) {
        return new ScoreboardInternals.ScoreAccess() {
            @Override public int get() { return a.get(); }

            @Override public void set(int value) { a.set(value); }

            @Override public boolean locked() { return a.locked(); }

            @Override public void lock() { a.lock(); }

            @Override public void unlock() { a.unlock(); }

            @Override public Text display() { return a.display(); }

            @Override public void display(Text text) { a.display(text); }

            @Override public void numberFormatOverride(ScoreboardInternals.NumberFormat format) { a.numberFormatOverride(fromApi(format)); }
        };
    }

    private static final class Obj implements ScoreboardInternals.Objective {
        final Objective o;
        private Object view;

        @Override
        public synchronized <T> T view(Class<T> type, java.util.function.Supplier<T> make) {
            if (!type.isInstance(view)) view = make.get();
            return type.cast(view);
        }

        Obj(Objective o) { this.o = o; }

        @Override public String name() { return o.name(); }

        @Override public String criteria() { return o.criteria().name(); }

        @Override public boolean criteriaReadOnly() { return o.criteria().isReadOnly(); }

        @Override public Text displayName() { return o.displayName(); }

        @Override public void displayName(Text text) { o.displayName(text); }

        @Override public Text formattedDisplayName() { return o.formattedDisplayName(); }

        @Override public String renderType() { return o.renderType().id(); }

        @Override public void renderType(String type) { o.renderType(ScoreboardInternalsImpl.renderType(type)); }

        @Override public boolean displayAutoUpdate() { return o.displayAutoUpdate(); }

        @Override public void displayAutoUpdate(boolean value) { o.displayAutoUpdate(value); }

        @Override public ScoreboardInternals.NumberFormat numberFormat() { return toApi(o.numberFormat()); }

        @Override public void numberFormat(ScoreboardInternals.NumberFormat format) { o.numberFormat(fromApi(format)); }

        // 같은 서버 목표면 같은 손잡이(목표가 든다)라 정체성 비교로 충분하다
    }

    private static final class Tm implements ScoreboardInternals.Team {
        final PlayerTeam t;
        private Object view;

        @Override
        public synchronized <T> T view(Class<T> type, java.util.function.Supplier<T> make) {
            if (!type.isInstance(view)) view = make.get();
            return type.cast(view);
        }

        Tm(PlayerTeam t) { this.t = t; }

        @Override public String name() { return t.name(); }

        @Override public Text displayName() { return t.displayName(); }

        @Override public void displayName(Text text) { t.displayName(text); }

        @Override public Text formattedDisplayName() { return t.formattedDisplayName(); }

        @Override public Text formatName(Text name) { return t.formatName(name); }

        @Override public Text prefix() { return t.playerPrefix(); }

        @Override public void prefix(Text text) { t.playerPrefix(text); }

        @Override public Text suffix() { return t.playerSuffix(); }

        @Override public void suffix(Text text) { t.playerSuffix(text); }

        @Override public String color() { return t.color().key(); }

        @Override public void color(String formatting) { t.color(formatting(formatting)); }

        @Override public boolean allowFriendlyFire() { return t.isAllowFriendlyFire(); }

        @Override public void allowFriendlyFire(boolean value) { t.allowFriendlyFire(value); }

        @Override public boolean seeFriendlyInvisibles() { return t.canSeeFriendlyInvisibles(); }

        @Override public void seeFriendlyInvisibles(boolean value) { t.seeFriendlyInvisibles(value); }

        @Override public String nameTagVisibility() { return t.nameTagVisibility().name; }

        @Override public void nameTagVisibility(String value) { t.nameTagVisibility(visibility(value)); }

        @Override public String deathMessageVisibility() { return t.deathMessageVisibility().name; }

        @Override public void deathMessageVisibility(String value) { t.deathMessageVisibility(visibility(value)); }

        @Override public String collisionRule() { return t.collisionRule().name; }

        @Override public void collisionRule(String value) { t.collisionRule(collision(value)); }

        @Override public List<String> players() { return t.playersCopy(); }
    }
}
