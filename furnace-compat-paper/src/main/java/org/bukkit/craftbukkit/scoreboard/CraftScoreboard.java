package org.bukkit.craftbukkit.scoreboard;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableSet;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.RenderType;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.LegacyTextSerializer;

/**
 * Paper CraftScoreboard 와 같은 동작(메시지·검사 순서)으로 서버 점수판({@link ScoreboardInternals.Board})을 읽고 쓴다. 서버 점수판 하나에 늘 같은 객체다.
 * {@link #getHandle()} 은 같은 서버 점수판에 잇는 NMS 점수판.
 */
public final class CraftScoreboard implements Scoreboard {

    final ScoreboardInternals.Board board;

    private CraftScoreboard(ScoreboardInternals.Board board) { this.board = board; }

    /** Paper CraftScoreboard(NMS 점수판): 서버에서 얻은 점수판만. */
    CraftScoreboard(net.minecraft.world.scores.Scoreboard board) { this(org.domi.furnace.compat.nms.NmsLinkedScoreboard.handleOf(board)); }

    /** 서버 점수판의 Bukkit 점수판(같은 점수판이면 같은 객체). */
    static CraftScoreboard of(ScoreboardInternals.Board board) {
        return (CraftScoreboard) board.attachments().computeIfAbsent(CraftScoreboard.class, k -> new CraftScoreboard(board));
    }

    // ------------------------------------------------------------------ 글 바꾸기(Paper PaperAdventure·CraftChatMessage 자리)

    static Text text(Component c) {
        return org.domi.furnace.compat.paper.AdventureBridge.text(c);
    }

    static Component adventure(Text t) {
        return t == null ? null : net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(t.toJson());
    }

    /** CraftChatMessage.fromString(s)[0](§ 서식·링크, 첫 줄). */
    static Text legacyFirstLine(String s) { return net.minecraft.network.chat.Component.furnace(org.bukkit.craftbukkit.util.CraftChatMessage.fromString(s)[0]); }

    /** CraftChatMessage.fromComponent. */
    static String legacy(Text t) { return t == null ? "" : LegacyTextSerializer.section().serialize(t); }

    /** Adventure 모양 → 서버 모양(빈 글에 입혀 JSON 으로 옮긴다). */
    static org.domi.furnace.api.text.Style style(net.kyori.adventure.text.format.Style s) { return text(Component.empty().style(s)).style(); }

    static net.kyori.adventure.text.format.Style style(org.domi.furnace.api.text.Style s) { return adventure(Text.empty().style(s)).style(); }

    /** Paper PaperScoreboardFormat.asVanilla. */
    static ScoreboardInternals.NumberFormat toServer(io.papermc.paper.scoreboard.numbers.NumberFormat f) {
        if (f instanceof io.papermc.paper.scoreboard.numbers.StyledFormat s) return ScoreboardInternals.NumberFormat.styled(style(s.style()));
        if (f instanceof io.papermc.paper.scoreboard.numbers.FixedFormat x) return ScoreboardInternals.NumberFormat.fixed(text(x.component()));
        if (io.papermc.paper.scoreboard.numbers.NumberFormat.blank().equals(f)) return ScoreboardInternals.NumberFormat.BLANK;
        throw new IllegalArgumentException("Unknown format type " + f.getClass());
    }

    /** Paper PaperScoreboardFormat.asPaper. */
    static io.papermc.paper.scoreboard.numbers.NumberFormat toPaper(ScoreboardInternals.NumberFormat f) {
        return switch (f.type()) {
            case 1 -> io.papermc.paper.scoreboard.numbers.NumberFormat.styled(style(f.style()));
            case 2 -> io.papermc.paper.scoreboard.numbers.NumberFormat.fixed(adventure(f.fixed()));
            case 0 -> io.papermc.paper.scoreboard.numbers.NumberFormat.blank();
            default -> throw new IllegalArgumentException("Unknown format type " + f.type());
        };
    }

    // ------------------------------------------------------------------ 표시 칸·주인 이름

    /** Paper CraftScoreboardTranslations.fromBukkitSlot: 바닐라 칸 번호(0 목록·1 사이드바·2 이름 아래·3~18 팀 색). */
    static int slot(DisplaySlot slot) {
        return switch (slot) {
            case PLAYER_LIST -> 0;
            case SIDEBAR -> 1;
            case BELOW_NAME -> 2;
            default -> 3 + slot.ordinal() - DisplaySlot.SIDEBAR_TEAM_BLACK.ordinal();
        };
    }

    static DisplaySlot slot(int id) {
        return switch (id) {
            case 0 -> DisplaySlot.PLAYER_LIST;
            case 1 -> DisplaySlot.SIDEBAR;
            case 2 -> DisplaySlot.BELOW_NAME;
            default -> DisplaySlot.values()[DisplaySlot.SIDEBAR_TEAM_BLACK.ordinal() + id - 3];
        };
    }

    /** 바닐라 표시 칸 수. */
    static final int SLOT_COUNT = 19;

    /** 엔티티 점수 주인 이름(바닐라 getScoreboardName — 플레이어는 이름, 나머지는 UUID). */
    static String holder(Entity entity) {
        return entity instanceof Player p ? p.getName() : entity.getUniqueId().toString();
    }

    static String holder(OfflinePlayer player) {
        Preconditions.checkArgument(player != null, "OfflinePlayer cannot be null");
        return player.getName();
    }

    // ------------------------------------------------------------------ 목표

    @Override
    public CraftObjective registerNewObjective(String name, String criteria) { return registerNewObjective(name, criteria, name); }

    @Override
    public CraftObjective registerNewObjective(String name, String criteria, Component displayName) {
        return registerNewObjective(name, CraftCriteria.getFromBukkit(criteria), displayName, RenderType.INTEGER);
    }

    @Override
    public CraftObjective registerNewObjective(String name, String criteria, Component displayName, RenderType renderType) {
        return registerNewObjective(name, CraftCriteria.getFromBukkit(criteria), displayName, renderType);
    }

    @Override
    public CraftObjective registerNewObjective(String name, Criteria criteria, Component displayName) {
        return registerNewObjective(name, criteria, displayName, RenderType.INTEGER);
    }

    @Override
    public CraftObjective registerNewObjective(String name, Criteria criteria, Component displayName, RenderType renderType) {
        return register(name, criteria, displayName == null ? Text.empty() : text(displayName), renderType);
    }

    @Override
    public CraftObjective registerNewObjective(String name, String criteria, String displayName) {
        return registerNewObjective(name, CraftCriteria.getFromBukkit(criteria), displayName, RenderType.INTEGER);
    }

    @Override
    public CraftObjective registerNewObjective(String name, String criteria, String displayName, RenderType renderType) {
        return registerNewObjective(name, CraftCriteria.getFromBukkit(criteria), displayName, renderType);
    }

    @Override
    public CraftObjective registerNewObjective(String name, Criteria criteria, String displayName) {
        return registerNewObjective(name, criteria, displayName, RenderType.INTEGER);
    }

    @Override
    public CraftObjective registerNewObjective(String name, Criteria criteria, String displayName, RenderType renderType) {
        // Paper: LegacyComponentSerializer.legacySection().deserialize(displayName)
        return register(name, criteria, LegacyTextSerializer.section().deserialize(displayName), renderType);
    }

    private CraftObjective register(String name, Criteria criteria, Text displayName, RenderType renderType) {
        Preconditions.checkArgument(name != null, "Objective name cannot be null");
        Preconditions.checkArgument(criteria != null, "Criteria cannot be null");
        Preconditions.checkArgument(renderType != null, "RenderType cannot be null");
        Preconditions.checkArgument(name.length() <= Short.MAX_VALUE, "The name '%s' is longer than the limit of 32767 characters (%s)", name, name.length());
        Preconditions.checkArgument(board.objective(name) == null, "An objective of name '%s' already exists", name);
        ScoreboardInternals.Objective o = board.addObjective(name, ((CraftCriteria) criteria).criteria.name(), displayName, CraftCriteria.render(renderType), true, null);
        return new CraftObjective(this, o);
    }

    @Override
    public Objective getObjective(String name) {
        Preconditions.checkArgument(name != null, "Objective name cannot be null");
        ScoreboardInternals.Objective o = board.objective(name);
        return o == null ? null : new CraftObjective(this, o);
    }

    @Override
    public ImmutableSet<Objective> getObjectivesByCriteria(String criteria) {
        Preconditions.checkArgument(criteria != null, "Criteria name cannot be null");
        ImmutableSet.Builder<Objective> out = ImmutableSet.builder();
        for (ScoreboardInternals.Objective o : board.objectives()) {
            CraftObjective c = new CraftObjective(this, o);
            if (c.getCriteria().equals(criteria)) out.add(c);
        }
        return out.build();
    }

    @Override
    public ImmutableSet<Objective> getObjectivesByCriteria(Criteria criteria) {
        Preconditions.checkArgument(criteria != null, "Criteria cannot be null");
        ImmutableSet.Builder<Objective> out = ImmutableSet.builder();
        for (ScoreboardInternals.Objective o : board.objectives()) {
            CraftObjective c = new CraftObjective(this, o);
            if (c.getTrackedCriteria().equals(criteria)) out.add(c);
        }
        return out.build();
    }

    @Override
    public ImmutableSet<Objective> getObjectives() {
        ImmutableSet.Builder<Objective> out = ImmutableSet.builder();
        for (ScoreboardInternals.Objective o : board.objectives()) out.add(new CraftObjective(this, o));
        return out.build();
    }

    @Override
    public Objective getObjective(DisplaySlot slot) {
        Preconditions.checkArgument(slot != null, "Display slot cannot be null");
        ScoreboardInternals.Objective o = board.displayObjective(slot(slot));
        return o == null ? null : new CraftObjective(this, o);
    }

    // ------------------------------------------------------------------ 점수

    @Override
    public ImmutableSet<Score> getScores(OfflinePlayer player) { return scores(holder(player)); }

    @Override
    public ImmutableSet<Score> getScores(String entry) {
        Preconditions.checkArgument(entry != null, "Entry cannot be null");
        return scores(entry);
    }

    private ImmutableSet<Score> scores(String holder) {
        Preconditions.checkArgument(holder != null, "Entry cannot be null");
        ImmutableSet.Builder<Score> out = ImmutableSet.builder();
        for (ScoreboardInternals.Objective o : board.objectives()) out.add(new CraftScore(new CraftObjective(this, o), holder));
        return out.build();
    }

    @Override
    public void resetScores(OfflinePlayer player) { resetScoresOf(holder(player)); }

    @Override
    public void resetScores(String entry) {
        Preconditions.checkArgument(entry != null, "Entry cannot be null");
        resetScoresOf(entry);
    }

    private void resetScoresOf(String holder) {
        Preconditions.checkArgument(holder != null, "Entry cannot be null");
        for (ScoreboardInternals.Objective o : board.objectives()) board.resetScore(holder, o);
    }

    @Override
    public ImmutableSet<Score> getScoresFor(Entity entity) {
        Preconditions.checkArgument(entity != null, "Entity cannot be null");
        return scores(holder(entity));
    }

    @Override
    public void resetScoresFor(Entity entity) {
        Preconditions.checkArgument(entity != null, "Entity cannot be null");
        resetScoresOf(holder(entity));
    }

    // ------------------------------------------------------------------ 팀

    @Override
    public Team getPlayerTeam(OfflinePlayer player) {
        Preconditions.checkArgument(player != null, "OfflinePlayer cannot be null");
        ScoreboardInternals.Team t = board.playersTeam(player.getName());
        return t == null ? null : new CraftTeam(this, t);
    }

    @Override
    public Team getEntryTeam(String entry) {
        Preconditions.checkArgument(entry != null, "Entry cannot be null");
        ScoreboardInternals.Team t = board.playersTeam(entry);
        return t == null ? null : new CraftTeam(this, t);
    }

    @Override
    public Team getEntityTeam(Entity entity) {
        Preconditions.checkArgument(entity != null, "Entity cannot be null");
        return getEntryTeam(holder(entity));
    }

    @Override
    public Team getTeam(String teamName) {
        Preconditions.checkArgument(teamName != null, "Team name cannot be null");
        ScoreboardInternals.Team t = board.team(teamName);
        return t == null ? null : new CraftTeam(this, t);
    }

    @Override
    public ImmutableSet<Team> getTeams() {
        ImmutableSet.Builder<Team> out = ImmutableSet.builder();
        for (ScoreboardInternals.Team t : board.teams()) out.add(new CraftTeam(this, t));
        return out.build();
    }

    @Override
    public Team registerNewTeam(String name) {
        Preconditions.checkArgument(name != null, "Team name cannot be null");
        Preconditions.checkArgument(name.length() <= Short.MAX_VALUE, "Team name '%s' is longer than the limit of 32767 characters (%s)", name, name.length());
        Preconditions.checkArgument(board.team(name) == null, "Team name '%s' is already in use", name);
        return new CraftTeam(this, board.addTeam(name));
    }

    // ------------------------------------------------------------------ 그 밖

    @Override
    public ImmutableSet<OfflinePlayer> getPlayers() {
        ImmutableSet.Builder<OfflinePlayer> out = ImmutableSet.builder();
        for (String name : board.trackedPlayers()) out.add(org.bukkit.Bukkit.getOfflinePlayer(name));
        return out.build();
    }

    @Override
    public ImmutableSet<String> getEntries() { return ImmutableSet.copyOf(board.trackedPlayers()); }

    @Override
    public void clearSlot(DisplaySlot slot) {
        Preconditions.checkArgument(slot != null, "Slot cannot be null");
        board.setDisplayObjective(slot(slot), null);
    }

    /** 같은 서버 점수판에 잇는 NMS 점수판(Paper getHandle). */
    public net.minecraft.world.scores.Scoreboard getHandle() { return org.domi.furnace.compat.nms.NmsLinkedScoreboard.of(board); }
}
