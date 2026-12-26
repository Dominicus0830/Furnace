package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 점수판 연결(2026-12-05) — shim 쪽. {@link ScoreboardShimTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다. NMS 점수판·목표·점수·팀·표시 칸 쓰기가
 * 서버 주 점수판에 닿고, 서버 값을 같은 NMS 객체로 읽는지 본다.
 */
public final class ShimScoreboardProbe {

    /** 바닐라 1.20.1 {@code Scoreboard.DISPLAY_SLOT_SIDEBAR}·{@code DISPLAY_SLOT_TEAMS_SIDEBAR_START}. */
    static final int SIDEBAR = 1, TEAMS_SIDEBAR_START = 3;

    private ShimScoreboardProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static void throwsA(List<String> out, String what, Class<? extends Throwable> type, Runnable r) {
        try {
            r.run();
            out.add(what + ": did not throw");
        } catch (Throwable t) {
            if (!type.isInstance(t)) out.add(what + ": threw " + t);
        }
    }

    /** {@code Score#add} — 축소 껍데기에는 없어 반사로 부르고, 던진 것은 그대로 올린다. */
    static void add(net.minecraft.world.scores.Score score, int amount) {
        try {
            ShimBlockComponentsProbe.call(score, "add", amount);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static List<String> run() {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("ScoreProbe");
            server.tick(2);
            ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            ScoreboardInternals.Board real = Internals.get().scoreboards().main();

            ServerScoreboard sb = MinecraftServer.getServer().getScoreboard();
            check(out, "same scoreboard", true, sb == MinecraftServer.getServer().getScoreboard());
            check(out, "level scoreboard", true, sb == level.getScoreboard());
            check(out, "level scoreboard through Level", true, sb == java.lang.invoke.MethodHandles.publicLookup().findVirtual(net.minecraft.world.level.Level.class, "getScoreboard",
                    java.lang.invoke.MethodType.methodType(net.minecraft.world.scores.Scoreboard.class)).invoke(level));

            // 기준
            check(out, "criteria dummy", ObjectiveCriteria.DUMMY, ObjectiveCriteria.byName("dummy").orElse(null));
            check(out, "criteria health read-only", true, ObjectiveCriteria.HEALTH.isReadOnly());
            check(out, "criteria stat", "minecraft.custom:minecraft.jump",
                    ObjectiveCriteria.byName("minecraft.custom:minecraft.jump").map(ObjectiveCriteria::getName).orElse(null));
            check(out, "criteria unknown", false, ObjectiveCriteria.byName("nope:nothing").isPresent());
            check(out, "display slot id", SIDEBAR, Scoreboard.class.getField("DISPLAY_SLOT_SIDEBAR").getInt(null));
            check(out, "display slot name", "sidebar.team.red", Scoreboard.class.getMethod("getDisplaySlotName", int.class).invoke(null, TEAMS_SIDEBAR_START + ChatFormatting.RED.getId()));

            // 목표
            Objective o = sb.addObjective("probe", ObjectiveCriteria.DUMMY, Component.literal("Probe"), ObjectiveCriteria.RenderType.INTEGER);
            check(out, "server objective", "Probe", real.objective("probe") == null ? null : real.objective("probe").displayName().plainText());
            check(out, "same objective", true, o == sb.getObjective("probe"));
            check(out, "objective scoreboard", true, o.getScoreboard() == sb);
            throwsA(out, "duplicate objective", IllegalArgumentException.class,
                    () -> sb.addObjective("probe", ObjectiveCriteria.DUMMY, Component.literal("x"), ObjectiveCriteria.RenderType.INTEGER));
            o.setDisplayName(Component.literal("Renamed"));
            check(out, "renamed on the server", "Renamed", real.objective("probe").displayName().plainText());
            o.setRenderType(ObjectiveCriteria.RenderType.HEARTS);
            check(out, "render type", "hearts", real.objective("probe").renderType());
            sb.setDisplayObjective(SIDEBAR, o);
            check(out, "display objective", true, sb.getDisplayObjective(SIDEBAR) == o);
            check(out, "server sidebar", "probe", real.displayObjective(1) == null ? null : real.displayObjective(1).name());
            check(out, "display slot count", 1, sb.getObjectiveDisplaySlotCount(o));

            // 점수
            String alice = "alice";
            sb.getOrCreatePlayerScore(alice, o).setScore(7);
            check(out, "score info", 7, sb.getOrCreatePlayerScore(alice, o).getScore());
            check(out, "server score", 7, real.scoreInfo("alice", real.objective("probe")).value());
            ShimBlockComponentsProbe.call(sb.getOrCreatePlayerScore(alice, o), "add", 3);
            check(out, "add", 10, sb.getOrCreatePlayerScore(alice, o).getScore());
            check(out, "listed", 1, sb.getPlayerScores(o).size());
            check(out, "tracked", true, sb.getTrackedPlayers().size() >= 1);
            check(out, "by holder", 10, sb.getPlayerScores(alice).get(o).getScore());
            Objective hp = sb.addObjective("hp", ObjectiveCriteria.HEALTH, Component.literal("HP"), ObjectiveCriteria.RenderType.HEARTS);
            throwsA(out, "read-only score", IllegalStateException.class, () -> add(sb.getOrCreatePlayerScore(alice, hp), 1));
            sb.resetPlayerScore(alice, o);
            check(out, "reset", false, sb.hasPlayerScore(alice, o));

            // 팀
            PlayerTeam t = sb.addPlayerTeam("red");
            check(out, "same team", true, t == sb.getPlayerTeam("red"));
            t.setPlayerPrefix(Component.literal("[R] "));
            t.setColor(ChatFormatting.RED);
            t.setNameTagVisibility(Team.Visibility.NEVER);
            t.setAllowFriendlyFire(false);
            check(out, "server prefix", "[R] ", real.team("red").prefix().plainText());
            check(out, "server color", "red", real.team("red").color());
            check(out, "server name tag", "never", real.team("red").nameTagVisibility());
            check(out, "name tag", Team.Visibility.NEVER, t.getNameTagVisibility());
            check(out, "pack options (see invisibles stays on)", 2, t.packOptions());
            check(out, "join", true, sb.addPlayerToTeam("alice", t));
            check(out, "players team", true, sb.getPlayersTeam("alice") == t);
            check(out, "server members", List.of("alice"), real.team("red").players());
            check(out, "formatted name", "[R] alice", t.getFormattedName(Component.literal("alice")).getString());
            throwsA(out, "leave the wrong team", IllegalStateException.class, () -> sb.removePlayerFromTeam("alice", sb.addPlayerTeam("blue")));
            check(out, "leave", true, sb.removePlayerFromTeam("alice"));
            check(out, "bulk join", true, sb.addPlayersToTeam(List.of("x", "y"), t));
            check(out, "server bulk members", List.of("x", "y"), real.team("red").players().stream().sorted().toList());
            sb.removePlayersFromTeam(List.of("x", "y"), t);
            check(out, "bulk leave", null, sb.getPlayersTeam("x"));
            sb.removePlayerTeam(t);
            check(out, "team removed", null, sb.getPlayerTeam("red"));

            // Bukkit 점수판의 NMS 손잡이(Paper CraftScoreboard#getHandle)
            var manager = org.bukkit.craftbukkit.scoreboard.CraftScoreboardManager.get();
            check(out, "bukkit main handle", true, manager.getMainScoreboard().getHandle() == sb);

            // 같은 기준의 목표마다 부르기(Paper getScoreboardScores): 한 점수판(NMS), 모든 점수판(CraftScoreboardManager — 플러그인이 만든 것도)
            var second = server.onGlobal(manager::getNewScoreboard);
            var kills = ObjectiveCriteria.byName("playerKillCount").orElseThrow();
            sb.addObjective("kills", kills, Component.literal("Kills"), ObjectiveCriteria.RenderType.INTEGER);
            var plugin = second.getHandle();
            plugin.addObjective("other", kills, Component.literal("Other"), ObjectiveCriteria.RenderType.INTEGER);
            java.util.function.Consumer<net.minecraft.world.scores.Score> two = a -> add(a, 2);
            ShimBlockComponentsProbe.call(sb, "forAllObjectives", kills, alice, two);
            check(out, "one scoreboard", 2, sb.getOrCreatePlayerScore(alice, sb.getObjective("kills")).getScore());
            check(out, "other scoreboard untouched", false, plugin.hasPlayerScore(alice, plugin.getObjective("other")));
            ShimBlockComponentsProbe.call(manager, "getScoreboardScores", kills, alice, two);
            check(out, "every scoreboard, main", 4, sb.getOrCreatePlayerScore(alice, sb.getObjective("kills")).getScore());
            check(out, "every scoreboard, plugin", 2, plugin.getOrCreatePlayerScore(alice, plugin.getObjective("other")).getScore());
            sb.removeObjective(sb.getObjective("kills"));

            sb.removeObjective(o);
            sb.removeObjective(hp);
            check(out, "objective removed", null, sb.getObjective("probe"));
            check(out, "server objective removed", null, real.objective("probe"));
            check(out, "sidebar cleared", null, sb.getDisplayObjective(SIDEBAR));
        } catch (Throwable t) {
            var w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            out.add("threw: " + w);
        } finally {
            server.close();
        }
        return out;
    }
}
