// 공개 API Scoreboards·Scoreboard·Team: 다리(ScoreboardInternalsImpl)와 같은 서버 점수판(ServerScoreboard·PlayerTeam)을 감싼다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.scoreboard.Scoreboard;
import org.domi.furnace.api.scoreboard.Scoreboards;
import org.domi.furnace.api.scoreboard.Team;
import org.domi.furnace.api.scoreboard.TeamOption;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.server.scores.ChatFormatting;
import org.domi.furnace.server.scores.PlayerTeam;
import org.domi.furnace.server.scores.ServerScoreboard;

final class ScoreboardsImpl implements Scoreboards {
    private final PluginHost host;

    ScoreboardsImpl(PluginHost host) { this.host = host; }

    @Override public Scoreboard main() { return new Board(host.core().scoreboard()); }

    @Override public Scoreboard create() { return new Board(host.core().scoreboards().newBoard()); }

    @Override public Scoreboard viewedBy(Player player) { return new Board(host.core().scoreboards().boardOf(player.uniqueId())); }

    @Override
    public void show(Player player, Scoreboard board) {
        if (!(board instanceof Board b)) throw new IllegalArgumentException("not a server scoreboard: " + board);
        var p = host.core().playerByUuid(player.uniqueId());
        if (p == null) throw new IllegalStateException("the player is not online: " + player.name());
        if (p.isDisconnected()) return;
        host.core().scoreboards().setBoard(p, b.sb);
    }

    private record Board(ServerScoreboard sb) implements Scoreboard {
        @Override public Team team(String name) { return wrap(sb.getPlayerTeam(name)); }

        @Override
        public Team createTeam(String name) {
            Objects.requireNonNull(name, "name");
            if (sb.getPlayerTeam(name) != null) throw new IllegalArgumentException("a team named " + name + " already exists");
            return wrap(sb.addPlayerTeam(name));
        }

        @Override public void removeTeam(Team team) { sb.removePlayerTeam(unwrap(team)); }

        @Override
        public List<Team> teams() {
            List<Team> out = new ArrayList<>();
            for (PlayerTeam t : sb.getPlayerTeams()) out.add(wrap(t));
            return out;
        }

        @Override public Team teamOf(String entry) { return wrap(sb.getPlayersTeam(entry)); }

        private Team wrap(PlayerTeam t) { return t == null ? null : new TeamImpl(sb, t); }

        private PlayerTeam unwrap(Team t) {
            if (!(t instanceof TeamImpl x) || x.sb != sb) throw new IllegalArgumentException("not a team of this scoreboard: " + t);
            return x.t;
        }

        @Override public boolean equals(Object o) { return o instanceof Board b && b.sb == sb; }
        @Override public int hashCode() { return System.identityHashCode(sb); }
    }

    private record TeamImpl(ServerScoreboard sb, PlayerTeam t) implements Team {
        @Override public String name() { return t.name(); }
        @Override public Text displayName() { return t.displayName(); }
        @Override public void displayName(Text name) { t.displayName(Objects.requireNonNull(name, "name")); }
        @Override public Text prefix() { return t.playerPrefix(); }
        @Override public void prefix(Text prefix) { t.playerPrefix(Objects.requireNonNull(prefix, "prefix")); }
        @Override public Text suffix() { return t.playerSuffix(); }
        @Override public void suffix(Text suffix) { t.playerSuffix(Objects.requireNonNull(suffix, "suffix")); }

        @Override public TextColor color() { return t.color() == ChatFormatting.RESET ? null : NamedTextColor.byName(t.color().key()); }

        @Override
        public void color(TextColor color) {
            if (color == null) {
                t.color(ChatFormatting.RESET);
                return;
            }
            if (color.name() == null || NamedTextColor.byName(color.name()) == null) throw new IllegalArgumentException("teams take one of the 16 named colors: " + color);
            t.color(ScoreboardInternalsImpl.formatting(color.name()));
        }

        @Override public boolean friendlyFire() { return t.isAllowFriendlyFire(); }
        @Override public void friendlyFire(boolean allow) { t.allowFriendlyFire(allow); }
        @Override public boolean seeFriendlyInvisibles() { return t.canSeeFriendlyInvisibles(); }
        @Override public void seeFriendlyInvisibles(boolean see) { t.seeFriendlyInvisibles(see); }
        @Override public TeamOption nameTagVisibility() { return TeamOption.values()[t.nameTagVisibility().ordinal()]; }
        @Override public void nameTagVisibility(TeamOption o) { t.nameTagVisibility(PlayerTeam.Visibility.values()[o.ordinal()]); }
        @Override public TeamOption deathMessageVisibility() { return TeamOption.values()[t.deathMessageVisibility().ordinal()]; }
        @Override public void deathMessageVisibility(TeamOption o) { t.deathMessageVisibility(PlayerTeam.Visibility.values()[o.ordinal()]); }
        @Override public TeamOption collisionRule() { return TeamOption.values()[t.collisionRule().ordinal()]; }
        @Override public void collisionRule(TeamOption o) { t.collisionRule(PlayerTeam.CollisionRule.values()[o.ordinal()]); }
        @Override public List<String> entries() { return t.playersCopy(); }

        @Override
        public boolean addEntry(String entry) {
            if (sb.getPlayersTeam(entry) == t) return false;
            return sb.addPlayerToTeam(entry, t);
        }

        @Override
        public boolean removeEntry(String entry) {
            if (sb.getPlayersTeam(entry) != t) return false;
            sb.removePlayerFromTeam(entry, t);
            return true;
        }

        @Override public boolean equals(Object o) { return o instanceof TeamImpl x && x.t == t; }
        @Override public int hashCode() { return System.identityHashCode(t); }
    }
}
