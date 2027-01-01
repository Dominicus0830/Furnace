package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.FixedFormat;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Team;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.CompatInternals;

/**
 * NMS {@code MinecraftServer#getScoreboard}: 서버 주 점수판(바닐라 ServerScoreboard 이식)에 잇는 손 하위 클래스. 목표·점수·팀·표시 칸은 전부 서버 값이고,
 * 바뀌면 서버가 바닐라처럼 접속자에게 패킷을 보내고 저장 표시를 한다. 목표({@link LinkedObjective})·팀({@link LinkedTeam})도 서버 객체에 잇는 하위 클래스라
 * 플러그인이 {@code team.setPlayerPrefix(…)} 처럼 바꾸면 곧바로 서버 팀이 바뀐다. 같은 서버 목표·팀은 늘 같은 NMS 객체다.
 *
 * <p>변경 알림(on…Changed 등)은 서버가 바뀔 때마다 스스로 보내므로 여기서는 아무것도 안 한다. 서버 점수판은 잠금으로 지켜져 어느 스레드에서도 부를 수 있다
 * (바닐라는 주 스레드 전용 — 더 너그럽다). {@code forAllObjectives}(바닐라 final)는 {@code objectivesByCriteria} 가
 * 서버 목표를 비추어 돈다.
 */
public final class NmsLinkedScoreboard extends ServerScoreboard {

    /** 서버 주 점수판(같은 서버 점수판이면 같은 객체). */
    public static NmsLinkedScoreboard main() { return of(CompatInternals.get().scoreboards().main()); }

    /** 서버 점수판 하나에 잇는 NMS 점수판(Paper CraftScoreboard#getHandle — 같은 점수판이면 같은 객체). */
    public static NmsLinkedScoreboard of(ScoreboardInternals.Board b) {
        return (NmsLinkedScoreboard) b.attachments().computeIfAbsent(NmsLinkedScoreboard.class, k -> new NmsLinkedScoreboard(b));
    }

    final ScoreboardInternals.Board board;

    /** Paper CraftScoreboardManager.setPlayerBoard 의 화면 바꾸기: 예전 표시 칸의 목표와 팀을 지우고 새 점수판 전부를 보낸다. */
    public static void swapView(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.scores.Scoreboard from, net.minecraft.world.scores.Scoreboard to) {
        java.util.Set<Objective> removed = new java.util.HashSet<>();
        for (net.minecraft.world.scores.DisplaySlot slot : net.minecraft.world.scores.DisplaySlot.values()) {
            Objective o = from.getDisplayObjective(slot);
            if (o != null && removed.add(o)) player.connection.send(NmsShellCalls.construct(
                    net.minecraft.network.protocol.game.ClientboundSetObjectivePacket.class, java.lang.invoke.MethodType.methodType(void.class, Objective.class, int.class), o, 1));
        }
        for (PlayerTeam team : from.getPlayerTeams()) {
            var packet = net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket.class;
            player.connection.send((net.minecraft.network.protocol.Packet<?>) NmsShellCalls.invokeStatic(packet, "createRemovePacket", java.lang.invoke.MethodType.methodType(packet, PlayerTeam.class), team));
        }
        NmsShellCalls.invoke(net.minecraft.server.players.PlayerList.class, "updateEntireScoreboard",
                java.lang.invoke.MethodType.methodType(void.class, ServerScoreboard.class, net.minecraft.server.level.ServerPlayer.class),
                MinecraftServer.getServer().getPlayerList(), to, player);
    }

    /** 서버 점수판에 이어진 NMS 객체의 서버 손잡이. 플러그인이 따로 만든 객체는 서버에 없으니 거절한다. */
    public static ScoreboardInternals.Board handleOf(net.minecraft.world.scores.Scoreboard scoreboard) {
        if (scoreboard instanceof NmsLinkedScoreboard x) return x.board;
        throw new UnsupportedNmsCall("CraftScoreboard#<init>", "only a scoreboard taken from the server can be wrapped");
    }

    public static ScoreboardInternals.Objective handleOf(Objective objective) {
        if (objective instanceof LinkedObjective x) return x.handle;
        throw new UnsupportedNmsCall("CraftObjective#<init>", "only an objective taken from the server can be wrapped");
    }

    public static ScoreboardInternals.Team handleOf(PlayerTeam team) {
        if (team instanceof LinkedTeam x) return x.handle;
        throw new UnsupportedNmsCall("CraftTeam#<init>", "only a team taken from the server can be wrapped");
    }

    private NmsLinkedScoreboard(ScoreboardInternals.Board board) {
        super(MinecraftServer.getServer());
        this.board = board;
        try {   // 일반 shim 에는 없는 필드(전체 껍데기에만) — Paper 몸통 forAllObjectives 가 읽는다
            java.lang.reflect.Field f = net.minecraft.world.scores.Scoreboard.class.getDeclaredField("objectivesByCriteria");
            f.setAccessible(true);
            f.set(this, new ByCriteria());
        } catch (NoSuchFieldException thinShim) {
            return;
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 바닐라 objectivesByCriteria(기준 → 목표들): 서버 목표를 그때그때 비춘다. 넣고 빼는 것은 addObjective·removeObjective 가 한다. */
    private final class ByCriteria extends it.unimi.dsi.fastutil.objects.AbstractReference2ObjectMap<ObjectiveCriteria, List<Objective>> {
        @Override
        public List<Objective> get(Object criteria) {
            List<Objective> out = new ArrayList<>();
            for (Objective o : getObjectives()) if (o.getCriteria() == criteria) out.add(o);
            return out.isEmpty() ? null : out;
        }

        @Override
        public boolean containsKey(Object criteria) { return get(criteria) != null; }

        @Override
        public int size() { return reference2ObjectEntrySet().size(); }

        @Override
        public it.unimi.dsi.fastutil.objects.ObjectSet<it.unimi.dsi.fastutil.objects.Reference2ObjectMap.Entry<ObjectiveCriteria, List<Objective>>> reference2ObjectEntrySet() {
            var all = new it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap<ObjectiveCriteria, List<Objective>>();
            for (Objective o : getObjectives()) all.computeIfAbsent(o.getCriteria(), k -> new ArrayList<>()).add(o);
            return it.unimi.dsi.fastutil.objects.ObjectSets.unmodifiable(all.reference2ObjectEntrySet());
        }
    }

    /** 이 점수판에서 그 기준의 목표마다 주인의 점수 칸(없으면 만들고, 잠겨 있어도 쓸 수 있다). */
    public void forEachScore(ObjectiveCriteria criteria, ScoreHolder holder, java.util.function.Consumer<ScoreAccess> consumer) {
        for (ScoreboardInternals.ScoreAccess a : board.forAllObjectives(criteria.getName(), name(holder), display(holder))) consumer.accept(new LinkedScore(a));
    }

    // ------------------------------------------------------------------ 값 바꾸기

    static Text text(Component c) { return c == null ? null : Component.furnace(c); }

    static MutableComponent component(Text t) { return t == null ? null : Component.fromFurnace(t); }

    static ScoreboardInternals.NumberFormat format(NumberFormat f) {
        if (f == null) return null;
        if (f instanceof BlankFormat) return ScoreboardInternals.NumberFormat.BLANK;
        if (f instanceof StyledFormat s) return ScoreboardInternals.NumberFormat.styled(text(s.format(0)).style());
        if (f instanceof FixedFormat x) return ScoreboardInternals.NumberFormat.fixed(text(x.format(0)));
        throw new IllegalArgumentException("number format of an unknown type: " + f.getClass().getName());
    }

    static NumberFormat format(ScoreboardInternals.NumberFormat f) {
        if (f == null) return null;
        return switch (f.type()) {
            case 0 -> BlankFormat.INSTANCE;
            case 1 -> new StyledFormat(style(f.style()));
            default -> new FixedFormat(component(f.fixed()));
        };
    }

    static Style style(org.domi.furnace.api.text.Style s) { return Component.fromFurnace(Text.empty().style(s)).getStyle(); }

    private static final String[] VISIBILITY = {"always", "never", "hideForOtherTeams", "hideForOwnTeam"};
    private static final String[] COLLISION = {"always", "never", "pushOtherTeams", "pushOwnTeam"};

    static Team.Visibility visibility(String s) { return Team.Visibility.values()[index(VISIBILITY, s)]; }

    static Team.CollisionRule collision(String s) { return Team.CollisionRule.values()[index(COLLISION, s)]; }

    private static int index(String[] names, String s) {
        for (int i = 0; i < names.length; i++) if (names[i].equals(s)) return i;
        throw new IllegalStateException("unknown team option from the server: " + s);
    }

    static ObjectiveCriteria criteria(String name) {
        return ObjectiveCriteria.byName(name).orElseThrow(() -> new IllegalStateException("criteria of the server objective is unknown here: " + name));
    }

    private static final MethodHandle HOLDER_NAME;
    private static final MethodHandle HOLDER_DISPLAY;
    private static final MethodHandle FOR_NAME_ONLY;

    static {
        // ScoreHolder 는 일반 shim 에서 빈 인터페이스(멤버는 전체 껍데기에만) — 실행 때 찾는다
        MethodHandles.Lookup l = MethodHandles.publicLookup();
        try {
            HOLDER_NAME = l.findVirtual(ScoreHolder.class, "getScoreboardName", MethodType.methodType(String.class));
            HOLDER_DISPLAY = l.findVirtual(ScoreHolder.class, "getDisplayName", MethodType.methodType(Component.class));
            FOR_NAME_ONLY = l.findStatic(ScoreHolder.class, "forNameOnly", MethodType.methodType(ScoreHolder.class, String.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static String name(ScoreHolder h) {
        try {
            return (String) HOLDER_NAME.invoke(h);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    static Text display(ScoreHolder h) {
        try {
            return text((Component) HOLDER_DISPLAY.invoke(h));
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    public static ScoreHolder holder(String name) {
        try {
            return (ScoreHolder) FOR_NAME_ONLY.invoke(name);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    // ------------------------------------------------------------------ 서버 손잡이 ↔ NMS 객체

    /** 서버 목표의 NMS 목표(같은 목표면 같은 객체). */
    public LinkedObjective wrap(ScoreboardInternals.Objective o) {
        return o == null ? null : o.view(LinkedObjective.class, () -> new LinkedObjective(this, o));
    }

    LinkedTeam wrap(ScoreboardInternals.Team t) {
        return t == null ? null : t.view(LinkedTeam.class, () -> new LinkedTeam(this, t));
    }

    private ScoreboardInternals.Objective unwrap(Objective o) {
        if (o == null) return null;
        if (o instanceof LinkedObjective x && x.board == this) return x.handle;
        throw new IllegalArgumentException("objective " + o.getName() + " is not on this scoreboard");
    }

    private ScoreboardInternals.Team unwrap(PlayerTeam t) {
        if (t instanceof LinkedTeam x && x.board == this) return x.handle;
        throw new IllegalArgumentException("team " + (t == null ? null : t.getName()) + " is not on this scoreboard");
    }

    // ------------------------------------------------------------------ 목표

    @Override
    public Objective getObjective(String name) { return name == null ? null : wrap(board.objective(name)); }

    @Override
    public Objective addObjective(String name, ObjectiveCriteria criteria, Component displayName, ObjectiveCriteria.RenderType renderType, boolean displayAutoUpdate,
                                  NumberFormat numberFormat) {
        return wrap(board.addObjective(name, criteria.getName(), text(displayName), renderType.getId(), displayAutoUpdate, format(numberFormat)));
    }

    @Override
    public Collection<Objective> getObjectives() {
        List<Objective> out = new ArrayList<>();
        for (ScoreboardInternals.Objective o : board.objectives()) out.add(wrap(o));
        return out;
    }

    @Override
    public Collection<String> getObjectiveNames() {
        List<String> out = new ArrayList<>();
        for (ScoreboardInternals.Objective o : board.objectives()) out.add(o.name());
        return out;
    }

    @Override
    public void removeObjective(Objective objective) { board.removeObjective(unwrap(objective)); }

    @Override
    public Objective getDisplayObjective(DisplaySlot slot) { return wrap(board.displayObjective(slot.ordinal())); }

    @Override
    public void setDisplayObjective(DisplaySlot slot, Objective objective) { board.setDisplayObjective(slot.ordinal(), unwrap(objective)); }

    @Override
    public int getObjectiveDisplaySlotCount(Objective objective) { return board.objectiveDisplaySlotCount(unwrap(objective)); }

    // ------------------------------------------------------------------ 점수

    @Override
    public ScoreAccess getOrCreatePlayerScore(ScoreHolder holder, Objective objective) { return getOrCreatePlayerScore(holder, objective, false); }

    @Override
    public ScoreAccess getOrCreatePlayerScore(ScoreHolder holder, Objective objective, boolean forceWritable) {
        return new LinkedScore(board.score(name(holder), display(holder), unwrap(objective), forceWritable));
    }

    @Override
    public ReadOnlyScoreInfo getPlayerScoreInfo(ScoreHolder holder, Objective objective) {
        ScoreboardInternals.ScoreInfo i = board.scoreInfo(name(holder), unwrap(objective));
        if (i == null) return null;
        Score s = new Score();   // 바닐라도 Score 를 돌려준다(읽기 사진 — 서버 점수는 바뀌지 않는다)
        s.value(i.value());
        s.setLocked(i.locked());
        s.display(component(i.display()));
        s.numberFormat(format(i.numberFormat()));
        return s;
    }

    @Override
    public Collection<PlayerScoreEntry> listPlayerScores(Objective objective) {
        List<PlayerScoreEntry> out = new ArrayList<>();
        for (ScoreboardInternals.ScoreEntry e : board.listScores(unwrap(objective))) {
            out.add(new PlayerScoreEntry(e.owner(), e.value(), component(e.display()), format(e.numberFormat())));
        }
        return out;
    }

    @Override
    public Object2IntMap<Objective> listPlayerScores(ScoreHolder holder) {
        Object2IntMap<Objective> out = new Object2IntLinkedOpenHashMap<>();
        board.listScores(name(holder)).forEach((o, v) -> out.put(wrap(o), (int) v));
        return out;
    }

    @Override
    public Collection<ScoreHolder> getTrackedPlayers() {
        List<ScoreHolder> out = new ArrayList<>();
        for (String n : board.trackedPlayers()) out.add(holder(n));
        return out;
    }

    @Override
    public void resetAllPlayerScores(ScoreHolder holder) { board.resetAllScores(name(holder)); }

    @Override
    public void resetSinglePlayerScore(ScoreHolder holder, Objective objective) { board.resetScore(name(holder), unwrap(objective)); }

    // ------------------------------------------------------------------ 팀

    @Override
    public PlayerTeam getPlayerTeam(String name) { return wrap(board.team(name)); }

    @Override
    public PlayerTeam addPlayerTeam(String name) { return wrap(board.addTeam(name)); }

    @Override
    public void removePlayerTeam(PlayerTeam team) { board.removeTeam(unwrap(team)); }

    @Override
    public boolean addPlayerToTeam(String player, PlayerTeam team) { return board.addPlayerToTeam(player, unwrap(team)); }

    /** Paper 가 더한 묶음판(패킷 하나 — 서버도 Paper 와 같다). */
    @Override
    public boolean addPlayersToTeam(Collection<String> players, PlayerTeam team) { return board.addPlayersToTeam(players, unwrap(team)); }

    @Override
    public boolean removePlayerFromTeam(String player) { return board.removePlayerFromTeam(player); }

    @Override
    public void removePlayerFromTeam(String player, PlayerTeam team) { board.removePlayerFromTeam(player, unwrap(team)); }

    @Override
    public void removePlayersFromTeam(Collection<String> players, PlayerTeam team) { board.removePlayersFromTeam(players, unwrap(team)); }

    @Override
    public Collection<String> getTeamNames() {
        List<String> out = new ArrayList<>();
        for (ScoreboardInternals.Team t : board.teams()) out.add(t.name());
        return out;
    }

    @Override
    public Collection<PlayerTeam> getPlayerTeams() {
        List<PlayerTeam> out = new ArrayList<>();
        for (ScoreboardInternals.Team t : board.teams()) out.add(wrap(t));
        return out;
    }

    @Override
    public PlayerTeam getPlayersTeam(String player) { return wrap(board.playersTeam(player)); }

    // ------------------------------------------------------------------ 변경 알림: 서버가 바뀔 때마다 스스로 보낸다

    @Override public void onObjectiveAdded(Objective objective) { }

    @Override public void onObjectiveChanged(Objective objective) { }

    @Override public void onObjectiveRemoved(Objective objective) { }

    @Override public void onPlayerRemoved(ScoreHolder holder) { }

    @Override public void onPlayerScoreRemoved(ScoreHolder holder, Objective objective) { }

    @Override protected void onScoreChanged(ScoreHolder holder, Objective objective, Score score) { }

    @Override protected void onScoreLockChanged(ScoreHolder holder, Objective objective) { }

    @Override public void onTeamAdded(PlayerTeam team) { }

    @Override public void onTeamChanged(PlayerTeam team) { }

    @Override public void onTeamRemoved(PlayerTeam team) { }

    // ------------------------------------------------------------------ 연결 객체

    /** 서버 점수 손잡이(바닐라 getOrCreatePlayerScore 의 ScoreAccess). */
    private record LinkedScore(ScoreboardInternals.ScoreAccess s) implements ScoreAccess {
        @Override public int get() { return s.get(); }

        @Override public void set(int value) { s.set(value); }

        @Override public int add(int amount) {
            int v = s.get() + amount;
            s.set(v);
            return v;
        }

        @Override public int increment() { return add(1); }

        @Override public void reset() { s.set(0); }

        @Override public boolean locked() { return s.locked(); }

        @Override public void unlock() { s.unlock(); }

        @Override public void lock() { s.lock(); }

        @Override public Component display() { return component(s.display()); }

        @Override public void display(Component display) { s.display(text(display)); }

        @Override public void numberFormatOverride(NumberFormat format) { s.numberFormatOverride(format(format)); }
    }

    /** 서버 목표에 잇는 바닐라 Objective. */
    public static final class LinkedObjective extends Objective {
        final NmsLinkedScoreboard board;
        final ScoreboardInternals.Objective handle;

        LinkedObjective(NmsLinkedScoreboard board, ScoreboardInternals.Objective h) {
            super(board, h.name(), criteria(h.criteria()), component(h.displayName()), ObjectiveCriteria.RenderType.byId(h.renderType()), h.displayAutoUpdate(),
                    format(h.numberFormat()));
            this.board = board;
            this.handle = h;
        }

        @Override public Component getDisplayName() { return component(handle.displayName()); }

        @Override public Component getFormattedDisplayName() { return component(handle.formattedDisplayName()); }

        @Override public void setDisplayName(Component name) { handle.displayName(text(name)); }

        @Override public ObjectiveCriteria.RenderType getRenderType() { return ObjectiveCriteria.RenderType.byId(handle.renderType()); }

        @Override public void setRenderType(ObjectiveCriteria.RenderType type) { handle.renderType(type.getId()); }

        @Override public boolean displayAutoUpdate() { return handle.displayAutoUpdate(); }

        @Override public void setDisplayAutoUpdate(boolean value) { handle.displayAutoUpdate(value); }

        @Override public NumberFormat numberFormat() { return format(handle.numberFormat()); }

        @Override public NumberFormat numberFormatOrDefault(NumberFormat fallback) {
            NumberFormat f = numberFormat();
            return f != null ? f : fallback;
        }

        @Override public void setNumberFormat(NumberFormat format) { handle.numberFormat(format(format)); }
    }

    /** 서버 팀에 잇는 바닐라 PlayerTeam. */
    public static final class LinkedTeam extends PlayerTeam {
        final NmsLinkedScoreboard board;
        final ScoreboardInternals.Team handle;

        LinkedTeam(NmsLinkedScoreboard board, ScoreboardInternals.Team h) {
            super(board, h.name());
            this.board = board;
            this.handle = h;
        }

        @Override public Component getDisplayName() { return component(handle.displayName()); }

        @Override public void setDisplayName(Component name) { handle.displayName(text(name)); }

        @Override public MutableComponent getFormattedDisplayName() { return component(handle.formattedDisplayName()); }

        @Override public MutableComponent getFormattedName(Component name) { return component(handle.formatName(text(name))); }

        @Override public Component getPlayerPrefix() { return component(handle.prefix()); }

        @Override public void setPlayerPrefix(Component prefix) { handle.prefix(text(prefix == null ? Component.empty() : prefix)); }

        @Override public Component getPlayerSuffix() { return component(handle.suffix()); }

        @Override public void setPlayerSuffix(Component suffix) { handle.suffix(text(suffix == null ? Component.empty() : suffix)); }

        /** 바닐라는 살아 있는 집합 — 서버 팀의 이름 사진(바꿔도 팀은 그대로, 넣고 빼기는 점수판 메서드로). */
        @Override public Collection<String> getPlayers() { return new HashSet<>(handle.players()); }

        @Override public boolean isAllowFriendlyFire() { return handle.allowFriendlyFire(); }

        @Override public void setAllowFriendlyFire(boolean value) { handle.allowFriendlyFire(value); }

        @Override public boolean canSeeFriendlyInvisibles() { return handle.seeFriendlyInvisibles(); }

        @Override public void setSeeFriendlyInvisibles(boolean value) { handle.seeFriendlyInvisibles(value); }

        @Override public Team.Visibility getNameTagVisibility() { return visibility(handle.nameTagVisibility()); }

        @Override public void setNameTagVisibility(Team.Visibility v) { handle.nameTagVisibility(VISIBILITY[v.ordinal()]); }

        @Override public Team.Visibility getDeathMessageVisibility() { return visibility(handle.deathMessageVisibility()); }

        @Override public void setDeathMessageVisibility(Team.Visibility v) { handle.deathMessageVisibility(VISIBILITY[v.ordinal()]); }

        @Override public Team.CollisionRule getCollisionRule() { return collision(handle.collisionRule()); }

        @Override public void setCollisionRule(Team.CollisionRule r) { handle.collisionRule(COLLISION[r.ordinal()]); }

        @Override public ChatFormatting getColor() { return ChatFormatting.getByName(handle.color()); }

        @Override public void setColor(ChatFormatting color) { handle.color(color.getName()); }

        /** 바닐라 packOptions: 1 = 같은 팀 공격, 2 = 투명한 팀원 보기. */
        @Override public int packOptions() { return (isAllowFriendlyFire() ? 1 : 0) | (canSeeFriendlyInvisibles() ? 2 : 0); }

        @Override public void unpackOptions(int options) {
            setAllowFriendlyFire((options & 1) > 0);
            setSeeFriendlyInvisibles((options & 2) > 0);
        }
    }
}
