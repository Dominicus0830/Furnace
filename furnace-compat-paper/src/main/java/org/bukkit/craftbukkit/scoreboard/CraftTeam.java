package org.bukkit.craftbukkit.scoreboard;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableSet;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.minecraft.ChatFormatting;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;
import org.bukkit.scoreboard.NameTagVisibility;
import org.bukkit.scoreboard.Team;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.api.text.Text;

/** Paper CraftTeam 와 같은 동작. 지워진 팀은 "Unregistered scoreboard component"(IllegalStateException). */
final class CraftTeam extends CraftScoreboardComponent implements Team {

    /** 바닐라 Team.Visibility·CollisionRule 직렬화 이름(서수 = Bukkit OptionStatus·NameTagVisibility 서수). */
    private static final String[] VISIBILITY = {"always", "never", "hideForOtherTeams", "hideForOwnTeam"};
    private static final String[] COLLISION = {"always", "never", "pushOtherTeams", "pushOwnTeam"};

    private final ScoreboardInternals.Team team;

    public static net.minecraft.world.scores.Team.Visibility bukkitToNotch(NameTagVisibility visibility) {
        return net.minecraft.world.scores.Team.Visibility.values()[visibility.ordinal()];
    }

    public static NameTagVisibility notchToBukkit(net.minecraft.world.scores.Team.Visibility visibility) { return NameTagVisibility.values()[visibility.ordinal()]; }

    CraftTeam(CraftScoreboard scoreboard, net.minecraft.world.scores.PlayerTeam team) {
        this(scoreboard, org.domi.furnace.compat.nms.NmsLinkedScoreboard.handleOf(team));
    }

    CraftTeam(CraftScoreboard scoreboard, ScoreboardInternals.Team team) {
        super(scoreboard);
        this.team = team;
    }

    @Override
    CraftScoreboard checkState() {
        Preconditions.checkState(getScoreboard().board.team(team.name()) != null, "Unregistered scoreboard component");
        return getScoreboard();
    }

    @Override
    public String getName() {
        checkState();
        return team.name();
    }

    // ------------------------------------------------------------------ 글

    @Override
    public Component displayName() {
        checkState();
        return CraftScoreboard.adventure(team.displayName());
    }

    @Override
    public void displayName(Component displayName) {
        checkState();
        team.displayName(displayName == null ? Text.empty() : CraftScoreboard.text(displayName));
    }

    @Override
    public Component prefix() {
        checkState();
        return CraftScoreboard.adventure(team.prefix());
    }

    @Override
    public void prefix(Component prefix) {
        checkState();
        team.prefix(prefix == null ? Text.empty() : CraftScoreboard.text(prefix));
    }

    @Override
    public Component suffix() {
        checkState();
        return CraftScoreboard.adventure(team.suffix());
    }

    @Override
    public void suffix(Component suffix) {
        checkState();
        team.suffix(suffix == null ? Text.empty() : CraftScoreboard.text(suffix));
    }

    @Override
    public String getDisplayName() {
        checkState();
        return CraftScoreboard.legacy(team.displayName());
    }

    @Override
    public void setDisplayName(String displayName) {
        Preconditions.checkArgument(displayName != null, "Display name cannot be null");
        checkState();
        team.displayName(CraftScoreboard.legacyFirstLine(displayName));
    }

    @Override
    public String getPrefix() {
        checkState();
        return CraftScoreboard.legacy(team.prefix());
    }

    @Override
    public void setPrefix(String prefix) {
        Preconditions.checkArgument(prefix != null, "Prefix cannot be null");
        checkState();
        team.prefix(orEmpty(prefix));
    }

    @Override
    public String getSuffix() {
        checkState();
        return CraftScoreboard.legacy(team.suffix());
    }

    @Override
    public void setSuffix(String suffix) {
        Preconditions.checkArgument(suffix != null, "Suffix cannot be null");
        checkState();
        team.suffix(orEmpty(suffix));
    }

    /** CraftChatMessage.fromStringOrNull → 바닐라 setPlayerPrefix(null) 은 빈 글. */
    private static Text orEmpty(String s) {
        net.minecraft.network.chat.Component c = org.bukkit.craftbukkit.util.CraftChatMessage.fromStringOrNull(s);
        return c == null ? Text.empty() : net.minecraft.network.chat.Component.furnace(c);
    }

    // ------------------------------------------------------------------ 색

    private ChatFormatting formatting() { return ChatFormatting.getByName(team.color()); }

    @Override
    public boolean hasColor() {
        checkState();
        return formatting().getColor() != null;
    }

    @Override
    public TextColor color() {
        checkState();
        Integer rgb = formatting().getColor();
        if (rgb == null) throw new IllegalStateException("Team colors must have hex values");
        TextColor c = TextColor.color(rgb);
        if (!(c instanceof NamedTextColor)) throw new IllegalStateException("Team doesn't have a NamedTextColor");
        return c;
    }

    @Override
    public void color(NamedTextColor color) {
        checkState();
        team.color(color == null ? ChatFormatting.RESET.getName() : color.toString());   // PaperAdventure.asVanilla: 이름으로
    }

    @Override
    public ChatColor getColor() {
        checkState();
        return org.bukkit.craftbukkit.util.CraftChatMessage.getColor(formatting());
    }

    @Override
    public void setColor(ChatColor color) {
        Preconditions.checkArgument(color != null, "Color cannot be null");
        checkState();
        team.color(org.bukkit.craftbukkit.util.CraftChatMessage.getColor(color).getName());
    }

    // ------------------------------------------------------------------ 선택 사항

    @Override
    public boolean allowFriendlyFire() {
        checkState();
        return team.allowFriendlyFire();
    }

    @Override
    public void setAllowFriendlyFire(boolean enabled) {
        checkState();
        team.allowFriendlyFire(enabled);
    }

    @Override
    public boolean canSeeFriendlyInvisibles() {
        checkState();
        return team.seeFriendlyInvisibles();
    }

    @Override
    public void setCanSeeFriendlyInvisibles(boolean enabled) {
        checkState();
        team.seeFriendlyInvisibles(enabled);
    }

    @Override
    public NameTagVisibility getNameTagVisibility() {
        checkState();
        return NameTagVisibility.values()[index(VISIBILITY, team.nameTagVisibility())];
    }

    @Override
    public void setNameTagVisibility(NameTagVisibility visibility) {
        checkState();
        team.nameTagVisibility(VISIBILITY[visibility.ordinal()]);
    }

    @Override
    public OptionStatus getOption(Option option) {
        checkState();
        return switch (option) {
            case NAME_TAG_VISIBILITY -> OptionStatus.values()[index(VISIBILITY, team.nameTagVisibility())];
            case DEATH_MESSAGE_VISIBILITY -> OptionStatus.values()[index(VISIBILITY, team.deathMessageVisibility())];
            case COLLISION_RULE -> OptionStatus.values()[index(COLLISION, team.collisionRule())];
        };
    }

    @Override
    public void setOption(Option option, OptionStatus status) {
        checkState();
        switch (option) {
            case NAME_TAG_VISIBILITY -> team.nameTagVisibility(VISIBILITY[status.ordinal()]);
            case DEATH_MESSAGE_VISIBILITY -> team.deathMessageVisibility(VISIBILITY[status.ordinal()]);
            case COLLISION_RULE -> team.collisionRule(COLLISION[status.ordinal()]);
        }
    }

    private static int index(String[] names, String s) {
        for (int i = 0; i < names.length; i++) if (names[i].equals(s)) return i;
        throw new IllegalArgumentException("Unrecognised option " + s);
    }

    // ------------------------------------------------------------------ 구성원

    @Override
    public Set<OfflinePlayer> getPlayers() {
        checkState();
        ImmutableSet.Builder<OfflinePlayer> out = ImmutableSet.builder();
        for (String name : team.players()) out.add(org.bukkit.Bukkit.getOfflinePlayer(name));
        return out.build();
    }

    @Override
    public Set<String> getEntries() {
        checkState();
        return ImmutableSet.copyOf(team.players());
    }

    /** Paper ForwardingAudience: 이 팀 항목 중 지금 접속한 플레이어(이름이 정확히 같은 사람)에게 보낸다 — 부를 때의 목록. */
    @Override
    public Iterable<? extends net.kyori.adventure.audience.Audience> audiences() {
        checkState();
        java.util.List<net.kyori.adventure.audience.Audience> out = new java.util.ArrayList<>();
        for (String entry : team.players()) {
            org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayerExact(entry);
            if (p != null) out.add(p);
        }
        return out;
    }

    @Override
    public int getSize() {
        checkState();
        return team.players().size();
    }

    @Override
    public void addPlayer(OfflinePlayer player) {
        Preconditions.checkArgument(player != null, "OfflinePlayer cannot be null");
        addEntry(player.getName());
    }

    @Override
    public void addEntry(String entry) {
        Preconditions.checkArgument(entry != null, "Entry cannot be null");
        CraftScoreboard sb = checkState();
        sb.board.addPlayerToTeam(entry, team);
    }

    @Override
    public void addEntities(Collection<Entity> entities) {
        addEntries(entities.stream().map(CraftScoreboard::holder).toList());
    }

    @Override
    public void addEntries(Collection<String> entries) {
        Preconditions.checkArgument(entries != null, "Entries cannot be null");
        CraftScoreboard sb = checkState();
        sb.board.addPlayersToTeam(entries, team);
    }

    @Override
    public boolean removePlayer(OfflinePlayer player) {
        Preconditions.checkArgument(player != null, "OfflinePlayer cannot be null");
        return removeEntry(player.getName());
    }

    @Override
    public boolean removeEntry(String entry) {
        Preconditions.checkArgument(entry != null, "Entry cannot be null");
        CraftScoreboard sb = checkState();
        if (!team.players().contains(entry)) return false;
        sb.board.removePlayerFromTeam(entry, team);
        return true;
    }

    @Override
    public boolean removeEntities(Collection<Entity> entities) {
        return removeEntries(entities.stream().map(CraftScoreboard::holder).toList());
    }

    @Override
    public boolean removeEntries(Collection<String> entries) {
        Preconditions.checkArgument(entries != null, "Entry cannot be null");
        CraftScoreboard sb = checkState();
        List<String> members = team.players();
        for (String entry : entries) if (!members.contains(entry)) return false;
        sb.board.removePlayersFromTeam(entries, team);
        return true;
    }

    @Override
    public boolean hasPlayer(OfflinePlayer player) {
        Preconditions.checkArgument(player != null, "OfflinePlayer cannot be null");
        return hasEntry(player.getName());
    }

    @Override
    public boolean hasEntry(String entry) {
        Preconditions.checkArgument(entry != null, "Entry cannot be null");
        checkState();
        return team.players().contains(entry);
    }

    @Override
    public void addEntity(Entity entity) {
        Preconditions.checkArgument(entity != null, "Entity cannot be null");
        addEntry(CraftScoreboard.holder(entity));
    }

    @Override
    public boolean removeEntity(Entity entity) {
        Preconditions.checkArgument(entity != null, "Entity cannot be null");
        return removeEntry(CraftScoreboard.holder(entity));
    }

    @Override
    public boolean hasEntity(Entity entity) {
        Preconditions.checkArgument(entity != null, "Entity cannot be null");
        return hasEntry(CraftScoreboard.holder(entity));
    }

    @Override
    public void unregister() {
        CraftScoreboard sb = checkState();
        sb.board.removeTeam(team);
    }

    @Override
    public int hashCode() { return 43 * 7 + team.hashCode(); }

    @Override
    public boolean equals(Object obj) {
        if (obj == null || getClass() != obj.getClass()) return false;
        return team == ((CraftTeam) obj).team;
    }
}
