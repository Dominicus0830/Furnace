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
import org.domi.furnace.server.scores.DisplaySlot;
import org.domi.furnace.server.scores.Objective;
import org.domi.furnace.server.scores.ObjectiveCriteria;
import org.domi.furnace.server.scores.Score;
import org.domi.furnace.server.scores.ScoreHolder;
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

        @Override public org.domi.furnace.api.scoreboard.Objective objective(String name) { return wrap(sb.getObjective(name)); }

        @Override
        public org.domi.furnace.api.scoreboard.Objective createObjective(String name, String criteria, Text displayName) {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(displayName, "displayName");
            ObjectiveCriteria c = ObjectiveCriteria.byName(criteria).orElseThrow(() -> new IllegalArgumentException("unknown criteria " + criteria));
            return wrap(sb.addObjective(name, c, displayName, c.defaultRenderType(), false, null));
        }

        @Override public void removeObjective(org.domi.furnace.api.scoreboard.Objective objective) { sb.removeObjective(unwrap(objective)); }

        @Override
        public List<org.domi.furnace.api.scoreboard.Objective> objectives() {
            List<org.domi.furnace.api.scoreboard.Objective> out = new ArrayList<>();
            for (Objective o : sb.getObjectives()) out.add(wrap(o));
            return out;
        }

        @Override
        public void display(String slot, org.domi.furnace.api.scoreboard.Objective objective) {
            DisplaySlot d = DisplaySlot.byName(slot);
            if (d == null) throw new IllegalArgumentException("unknown display slot " + slot);
            sb.setDisplayObjective(d, objective == null ? null : unwrap(objective));
        }

        @Override
        public org.domi.furnace.api.scoreboard.Objective displayed(org.domi.furnace.api.scoreboard.DisplaySlot slot) {
            return wrap(sb.getDisplayObjective(DisplaySlot.byName(slot.key())));
        }

        private ObjectiveImpl wrap(Objective o) { return o == null ? null : new ObjectiveImpl(sb, o); }

        private Objective unwrap(org.domi.furnace.api.scoreboard.Objective o) {
            if (!(o instanceof ObjectiveImpl x) || x.sb != sb) throw new IllegalArgumentException("not an objective of this scoreboard: " + o);
            return x.o;
        }

        private Team wrap(PlayerTeam t) { return t == null ? null : new TeamImpl(sb, t); }

        private PlayerTeam unwrap(Team t) {
            if (!(t instanceof TeamImpl x) || x.sb != sb) throw new IllegalArgumentException("not a team of this scoreboard: " + t);
            return x.t;
        }

        @Override public boolean equals(Object o) { return o instanceof Board b && b.sb == sb; }
        @Override public int hashCode() { return System.identityHashCode(sb); }
    }

    private record ObjectiveImpl(ServerScoreboard sb, Objective o) implements org.domi.furnace.api.scoreboard.Objective {
        @Override public String name() { return o.name(); }
        @Override public String criteria() { return o.criteria().name(); }
        @Override public Text displayName() { return o.displayName(); }
        @Override public void displayName(Text name) { o.displayName(Objects.requireNonNull(name, "name")); }

        @Override
        public java.util.OptionalInt score(String entry) {
            synchronized (sb) {
                Score s = sb.getPlayerScoreInfo(ScoreHolder.forNameOnly(entry), o);
                return s == null ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(s.value());
            }
        }

        @Override public void setScore(String entry, int value) { sb.getOrCreatePlayerScore(ScoreHolder.forNameOnly(entry), o).set(value); }

        @Override public int addScore(String entry, int amount) { return sb.getOrCreatePlayerScore(ScoreHolder.forNameOnly(entry), o).add(amount); }

        @Override public void resetScore(String entry) { sb.resetSinglePlayerScore(ScoreHolder.forNameOnly(entry), o); }

        @Override
        public java.util.Map<String, Integer> scores() {
            var out = new java.util.LinkedHashMap<String, Integer>();
            for (var e : sb.listPlayerScores(o)) out.put(e.owner(), e.value());
            return out;
        }

        @Override public boolean equals(Object other) { return other instanceof ObjectiveImpl x && x.o == o; }
        @Override public int hashCode() { return System.identityHashCode(o); }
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
