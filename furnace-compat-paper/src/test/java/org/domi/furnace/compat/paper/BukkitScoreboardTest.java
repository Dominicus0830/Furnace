package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.RenderType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Bukkit 점수판 API: Paper 1.21.1 과 같은 값·예외, 플레이어별 점수판의 패킷은 그 점수판을 보는 플레이어에게만. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitScoreboardTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    private static int count(TestPlayer tp, org.domi.furnace.api.packet.PacketType<?> type) { return tp.received(type).size(); }

    /** 지운 목표·팀은 거둬진다 — 점수판을 갈아 끼우듯 다시 그리는 플러그인이 주 점수판에 지운 목표를 끝없이 쌓았다. */
    @Test
    void unregisteredObjectivesAndTeamsAreCollected() throws Exception {
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        List<java.lang.ref.WeakReference<Object>> gone = new java.util.ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Objective o = main.registerNewObjective("gone" + i, Criteria.DUMMY, "x");
            Team t = main.registerNewTeam("gone" + i);
            assertSame(nms(o), nms(main.getObjective("gone" + i)), "살아 있는 동안은 같은 객체");
            gone.add(new java.lang.ref.WeakReference<>(nms(o)));
            gone.add(new java.lang.ref.WeakReference<>(nms(t)));
            o.unregister();
            t.unregister();
        }
        for (int i = 0; i < 100 && gone.stream().anyMatch(r -> r.get() != null); i++) {
            System.gc();
            Thread.sleep(30);
        }
        assertEquals(0, gone.stream().filter(r -> r.get() != null).count(), "지운 목표·팀을 아직 붙들고 있다");
    }

    /** Bukkit 객체가 감싼 것(CraftObjective.objective·CraftTeam.team). */
    private static Object nms(Object craft) throws Exception {
        java.lang.reflect.Field f = craft.getClass().getDeclaredField(craft instanceof Team ? "team" : "objective");
        f.setAccessible(true);
        return f.get(craft);
    }

    @Test
    void criteriaAreNamedLikePaper() {
        assertEquals("dummy", Criteria.DUMMY.getName());
        assertFalse(Criteria.DUMMY.isReadOnly());
        assertTrue(Criteria.HEALTH.isReadOnly());
        assertEquals(RenderType.HEARTS, Criteria.HEALTH.getDefaultRenderType());
        assertEquals("teamkill.dark_red", Criteria.TEAM_KILL_DARK_RED.getName());
        assertSame(Criteria.TRIGGER, Bukkit.getScoreboardCriteria("trigger"), "아는 기준은 늘 같은 객체(Paper 가 == 로 견준다)");
        Criteria unknown = Criteria.create("nope:nope");
        assertEquals("nope:nope", unknown.getName(), "모르는 이름은 그 이름 그대로(dummy 로 동작)");
        assertFalse(unknown.isReadOnly());
    }

    /** 플러그인(SkBee)은 기준 목록을 CraftCriteria.DEFAULTS 에서 리플렉션으로 읽는다 — 이름 있는 기준과 사용자 통계만 있다. */
    @Test
    void defaultCriteriaMapHoldsNamedAndCustomStatistics() throws Exception {
        java.lang.reflect.Field f = Criteria.DUMMY.getClass().getDeclaredField("DEFAULTS");
        f.setAccessible(true);
        java.util.Map<?, ?> defaults = (java.util.Map<?, ?>) f.get(null);
        assertSame(Criteria.DUMMY, defaults.get("dummy"));
        assertSame(Criteria.HEALTH, defaults.get("health"));
        assertTrue(defaults.containsKey("killedByTeam.white"));
        assertTrue(defaults.containsKey("minecraft.custom:minecraft.jump"));
        assertFalse(defaults.containsKey("minecraft.mined:minecraft.stone"), "블록·아이템 통계는 처음 쓸 때 생긴다");
    }

    @Test
    void statisticCriteriaFollowPaperNames() {
        // 더 받는 것 없는 통계: 바닐라 사용자 통계 이름(Bukkit 이름과 다를 수 있다)
        assertEquals("minecraft.custom:minecraft.jump", Criteria.statistic(org.bukkit.Statistic.JUMP).getName());
        assertEquals("minecraft.custom:minecraft.play_time", Criteria.statistic(org.bukkit.Statistic.PLAY_ONE_MINUTE).getName());
        assertEquals("minecraft.custom:minecraft.eat_cake_slice", Criteria.statistic(org.bukkit.Statistic.CAKE_SLICES_EATEN).getName());
        assertSame(Criteria.statistic(org.bukkit.Statistic.JUMP), Criteria.statistic(org.bukkit.Statistic.JUMP), "아는 기준은 같은 객체");
        assertFalse(Criteria.statistic(org.bukkit.Statistic.JUMP).isReadOnly());
        // 블록·아이템·엔티티
        assertEquals("minecraft.mined:minecraft.stone", Criteria.statistic(org.bukkit.Statistic.MINE_BLOCK, org.bukkit.Material.STONE).getName());
        assertEquals("minecraft.picked_up:minecraft.diamond", Criteria.statistic(org.bukkit.Statistic.PICKUP, org.bukkit.Material.DIAMOND).getName());
        assertEquals("minecraft.killed_by:minecraft.zombie",
                Criteria.statistic(org.bukkit.Statistic.ENTITY_KILLED_BY, org.bukkit.entity.EntityType.ZOMBIE).getName());
        // Paper 그대로: 짝 없는 블록·아이템 통계로 하나 인자 판을 부르면 "minecraft.custom:minecraft.<Bukkit 키>"
        assertEquals("minecraft.custom:minecraft.mine_block", Criteria.statistic(org.bukkit.Statistic.MINE_BLOCK).getName());
        var e = assertThrows(IllegalArgumentException.class, () -> Criteria.statistic(org.bukkit.Statistic.JUMP, org.bukkit.Material.STONE));
        assertEquals("statistic type must be either BLOCK or ITEM, given UNTYPED", e.getMessage());
        var e2 = assertThrows(IllegalArgumentException.class, () -> Criteria.statistic(org.bukkit.Statistic.MINE_BLOCK, org.bukkit.Material.DIAMOND));
        assertEquals("statistic type is BLOCK but got non-block Material, DIAMOND", e2.getMessage());
        assertEquals(org.bukkit.NamespacedKey.minecraft("play_one_minute"), org.bukkit.Statistic.PLAY_ONE_MINUTE.getKey(), "Paper 키는 상수 이름 소문자");
    }

    @Test
    void objectivesTeamsAndErrorsMatchPaper() {
        ScoreboardManager m = Bukkit.getScoreboardManager();
        Scoreboard b = server.onGlobal(m::getNewScoreboard);   // Paper: 주 스레드 전용
        assertNotSame(m.getMainScoreboard(), b);
        assertSame(m.getMainScoreboard(), m.getMainScoreboard());
        var async = assertThrows(IllegalStateException.class, m::getNewScoreboard);
        assertEquals("Asynchronous scoreboard creation!", async.getMessage());

        Objective o = b.registerNewObjective("side", Criteria.DUMMY, gson("\"Title\""));
        assertEquals("side", o.getName());
        assertEquals("Title", o.getDisplayName());
        assertEquals("dummy", o.getCriteria());
        assertTrue(o.isModifiable());
        assertTrue(o.willAutoUpdateDisplay(), "Paper 는 자동 갱신 켬으로 만든다");
        var ex = assertThrows(IllegalArgumentException.class, () -> b.registerNewObjective("side", Criteria.DUMMY, gson("\"x\"")));
        assertEquals("An objective of name 'side' already exists", ex.getMessage());

        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        assertEquals(DisplaySlot.SIDEBAR, o.getDisplaySlot());
        assertEquals(o, b.getObjective(DisplaySlot.SIDEBAR));
        o.setDisplaySlot(DisplaySlot.PLAYER_LIST);   // 예전 칸은 비운다
        assertNull(b.getObjective(DisplaySlot.SIDEBAR));
        assertEquals(DisplaySlot.PLAYER_LIST, o.getDisplaySlot());

        o.getScore("line").setScore(5);
        assertEquals(5, o.getScore("line").getScore());
        assertTrue(o.getScore("line").isScoreSet());
        assertFalse(o.getScore("other").isScoreSet());
        assertEquals(Set.of("line"), b.getEntries());

        // 숫자 모양(Paper numbers API)
        assertNull(o.numberFormat(), "정하지 않았으면 null");
        o.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.blank());
        assertEquals(io.papermc.paper.scoreboard.numbers.NumberFormat.blank(), o.numberFormat());
        var red = gson("{\"text\":\"\",\"color\":\"red\"}").style();
        o.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.styled(red));
        assertEquals(io.papermc.paper.scoreboard.numbers.NumberFormat.styled(red), o.numberFormat());
        var score = o.getScore("line");
        assertNull(score.numberFormat());
        score.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.fixed(gson("\"★\"")));
        var fixed = (io.papermc.paper.scoreboard.numbers.FixedFormat) score.numberFormat();
        assertEquals(gson("\"★\""), fixed.component());
        score.numberFormat(null);
        assertNull(score.numberFormat());
        o.numberFormat(null);
        assertNull(o.numberFormat());

        Objective hp = b.registerNewObjective("hp", Criteria.HEALTH, gson("\"HP\""), RenderType.HEARTS);
        assertFalse(hp.isModifiable());
        assertThrows(IllegalStateException.class, () -> hp.getScore("line").setScore(1), "읽기 전용 기준은 바닐라처럼 못 쓴다");
        assertEquals(Set.of(hp), b.getObjectivesByCriteria(Criteria.HEALTH));

        Team t = b.registerNewTeam("red");
        t.setPrefix("§c[R] ");
        assertEquals("§c[R] ", t.getPrefix());
        t.setColor(ChatColor.RED);
        assertEquals(ChatColor.RED, t.getColor());
        assertTrue(t.hasColor());
        t.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.FOR_OWN_TEAM);
        assertEquals(Team.OptionStatus.FOR_OWN_TEAM, t.getOption(Team.Option.COLLISION_RULE));
        t.addEntries(List.of("a", "b"));
        assertEquals(Set.of("a", "b"), t.getEntries());
        assertEquals(t, b.getEntryTeam("a"));
        assertFalse(t.removeEntries(List.of("a", "zzz")), "하나라도 없으면 아무것도 안 뺀다(Paper)");
        assertEquals(2, t.getSize());
        assertTrue(t.removeEntry("a"));
        assertFalse(t.removeEntry("a"));
        var dup = assertThrows(IllegalArgumentException.class, () -> b.registerNewTeam("red"));
        assertEquals("Team name 'red' is already in use", dup.getMessage());

        t.unregister();
        var gone = assertThrows(IllegalStateException.class, t::getName);
        assertEquals("Unregistered scoreboard component", gone.getMessage());
        o.unregister();
        assertThrows(IllegalStateException.class, o::getDisplaySlot);
        assertNull(b.getObjective("side"));
    }

    @Test
    void playerBoardsAreSentOnlyToTheirViewers() throws Exception {
        TestPlayer ta = server.join("Ann");
        TestPlayer tb = server.join("Ben");
        try {
            Player a = Compat.player(ta.player());
            Player bp = Compat.player(tb.player());
            ScoreboardManager m = Bukkit.getScoreboardManager();
            assertSame(m.getMainScoreboard(), a.getScoreboard());

            Scoreboard board = server.onGlobal(m::getNewScoreboard);
            Objective side = board.registerNewObjective("side", Criteria.DUMMY, gson("\"Side\""));
            side.setDisplaySlot(DisplaySlot.SIDEBAR);
            side.getScore("line").setScore(3);
            ta.clearReceived();
            tb.clearReceived();

            a.setScoreboard(board);
            assertSame(board, a.getScoreboard());
            assertSame(m.getMainScoreboard(), bp.getScoreboard());
            assertEquals(1, count(ta, PacketTypes.Clientbound.SET_OBJECTIVE), "새 점수판 전부(목표 하나)");
            assertEquals(1, count(ta, PacketTypes.Clientbound.SET_DISPLAY_OBJECTIVE));
            assertEquals(1, count(ta, PacketTypes.Clientbound.SET_SCORE));
            assertEquals(0, count(tb, PacketTypes.Clientbound.SET_OBJECTIVE));

            ta.clearReceived();
            side.getScore("line").setScore(4);
            assertEquals(1, count(ta, PacketTypes.Clientbound.SET_SCORE), "보는 사람에게만");
            assertEquals(0, count(tb, PacketTypes.Clientbound.SET_SCORE));

            ta.clearReceived();
            tb.clearReceived();
            Team mainTeam = m.getMainScoreboard().registerNewTeam("bukkit_main_t");
            try {
                assertEquals(0, count(ta, PacketTypes.Clientbound.SET_PLAYER_TEAM), "다른 점수판을 단 플레이어는 주 점수판 패킷을 안 받는다");
                assertEquals(1, count(tb, PacketTypes.Clientbound.SET_PLAYER_TEAM));

                ta.clearReceived();
                a.setScoreboard(m.getMainScoreboard());
                assertEquals(1, count(ta, PacketTypes.Clientbound.SET_OBJECTIVE), "예전 점수판의 사이드바 목표를 지운다");
                assertTrue(count(ta, PacketTypes.Clientbound.SET_PLAYER_TEAM) >= 1, "주 점수판 팀을 다시 받는다");
            } finally {
                mainTeam.unregister();
            }

            a.setScoreboard(board);
            ta.close();
            TestPlayer again = server.join("Ann");
            try {
                assertSame(m.getMainScoreboard(), Compat.player(again.player()).getScoreboard(), "퇴장하면 주 점수판으로(Paper removePlayer)");
            } finally {
                again.close();
            }
            var bad = assertThrows(IllegalArgumentException.class, () -> bp.setScoreboard(new FakeBoard()));
            assertEquals("Cannot set player scoreboard to an unregistered Scoreboard", bad.getMessage());
        } finally {
            ta.close();
            tb.close();
        }
    }

    private static net.kyori.adventure.text.Component gson(String json) {
        return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(json);
    }

    /** 서버 점수판이 아닌 점수판(Paper 처럼 거절). */
    private static final class FakeBoard implements Scoreboard {
        private static <T> T no() { throw new UnsupportedOperationException(); }

        @Override public Objective registerNewObjective(String n, String c) { return no(); }
        @Override public Objective registerNewObjective(String n, String c, String d) { return no(); }
        @Override public Objective registerNewObjective(String n, String c, String d, RenderType r) { return no(); }
        @Override public Objective registerNewObjective(String n, String c, net.kyori.adventure.text.Component d) { return no(); }
        @Override public Objective registerNewObjective(String n, String c, net.kyori.adventure.text.Component d, RenderType r) { return no(); }
        @Override public Objective registerNewObjective(String n, Criteria c, String d) { return no(); }
        @Override public Objective registerNewObjective(String n, Criteria c, String d, RenderType r) { return no(); }
        @Override public Objective registerNewObjective(String n, Criteria c, net.kyori.adventure.text.Component d) { return no(); }
        @Override public Objective registerNewObjective(String n, Criteria c, net.kyori.adventure.text.Component d, RenderType r) { return no(); }
        @Override public Objective getObjective(String n) { return no(); }
        @Override public Set<Objective> getObjectivesByCriteria(String c) { return no(); }
        @Override public Set<Objective> getObjectivesByCriteria(Criteria c) { return no(); }
        @Override public Set<Objective> getObjectives() { return no(); }
        @Override public Objective getObjective(DisplaySlot s) { return no(); }
        @Override public Set<org.bukkit.scoreboard.Score> getScores(org.bukkit.OfflinePlayer p) { return no(); }
        @Override public Set<org.bukkit.scoreboard.Score> getScores(String e) { return no(); }
        @Override public void resetScores(org.bukkit.OfflinePlayer p) { no(); }
        @Override public void resetScores(String e) { no(); }
        @Override public Team getPlayerTeam(org.bukkit.OfflinePlayer p) { return no(); }
        @Override public Team getEntryTeam(String e) { return no(); }
        @Override public Team getTeam(String n) { return no(); }
        @Override public Set<Team> getTeams() { return no(); }
        @Override public Team registerNewTeam(String n) { return no(); }
        @Override public Set<org.bukkit.OfflinePlayer> getPlayers() { return no(); }
        @Override public Set<String> getEntries() { return no(); }
        @Override public void clearSlot(DisplaySlot s) { no(); }
        @Override public Set<org.bukkit.scoreboard.Score> getScoresFor(org.bukkit.entity.Entity e) { return no(); }
        @Override public void resetScoresFor(org.bukkit.entity.Entity e) { no(); }
        @Override public Team getEntityTeam(org.bukkit.entity.Entity e) { return no(); }
    }
}
