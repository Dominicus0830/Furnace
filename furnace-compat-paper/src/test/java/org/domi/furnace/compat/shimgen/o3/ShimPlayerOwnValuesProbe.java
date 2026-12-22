package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.get;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.set;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent.Cause;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 플레이어의 게임 모드·블록 캐기 상태·자체 값·워든 경고·점수판 기준(2026-12-22) — 전체 껍데기 쪽({@link PlayerOwnValuesShellTest}). */
public final class ShimPlayerOwnValuesProbe {

    private ShimPlayerOwnValuesProbe() {}

    private interface Part {
        void run() throws Exception;
    }

    private static void part(List<String> out, String name, Part p) {
        try {
            p.run();
        } catch (Throwable t) {
            Throwable c = t;
            while (c.getCause() != null) c = c.getCause();
            out.add(name + ": " + c + " at " + (c.getStackTrace().length > 0 ? List.of(c.getStackTrace()).subList(0, Math.min(6, c.getStackTrace().length)) : "?"));
        }
    }

    private static ServerPlayer player;
    private static org.domi.furnace.server.entity.Player server;
    private static Consumer<PlayerGameModeChangeEvent> onChange = e -> {};

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        try (FurnaceTestServer s = FurnaceTestServer.builder().plugin(CompatTestPlugin.class).failFast(false).exposeCompatToNative(true).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            s.join("OwnValues");
            s.awaitPlayersTicking();
            player = ((CraftPlayer) Bukkit.getPlayerExact("OwnValues")).getHandle();
            server = s.internals().playerByName("OwnValues");
            // 어댑터(Mappings)가 하는 것과 같은 길: 서버 이벤트 → Bukkit 이벤트 → 취소 여부를 되돌려 적기
            s.api().events().subscribe(s.plugin(CompatTestPlugin.class), org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.class, f -> {
                var b = org.domi.furnace.compat.nms.NmsGameModes.event(player.getBukkitEntity(), org.bukkit.GameMode.valueOf(f.newGameMode().name()), Cause.valueOf(f.cause().name()), null);
                onChange.accept(b);
                f.setCancelled(b.isCancelled());
            });
            // 시험 서버는 데이터 팩을 읽지 않는다: 시작 자리(발전 과제가 든다)를 볼 빈 발전 과제
            var dir = java.nio.file.Files.createTempDirectory("own-values");
            var host = (org.domi.furnace.server.advancement.PlayerAdvancements.Host) java.lang.reflect.Proxy.newProxyInstance(ShimPlayerOwnValuesProbe.class.getClassLoader(),
                    new Class<?>[] {org.domi.furnace.server.advancement.PlayerAdvancements.Host.class}, (o, m, a) -> m.getReturnType() == boolean.class ? false : null);
            server.advancements(new org.domi.furnace.server.advancement.PlayerAdvancements(dir, server.uuid(),
                    org.domi.furnace.server.advancement.AdvancementManager.load(new org.domi.furnace.server.data.ResourceManager(List.of(), List.of()), null, null), host));
            part(out, "game mode", () -> gameMode(out));   // 아무 스레드에서
            s.await(s.internals().world().submitAtChunk(server.chunkPos(), region -> {
                part(out, "breaking", () -> breaking(out));
                part(out, "experience", () -> experience(out));
                part(out, "positions", () -> positions(out));
                part(out, "impulse", () -> impulse(out));
                part(out, "warden", () -> warden(out));
                part(out, "scores", () -> scores(out));
                part(out, "bed", () -> bed(out));
                return null;
            }));
        }
        return out;
    }

    private static void gameMode(List<String> out) {
        List<PlayerGameModeChangeEvent> seen = new ArrayList<>();
        onChange = seen::add;
        check(out, "same mode", null, player.setGameMode(player.gameMode.getGameModeForPlayer(), Cause.PLUGIN, null));
        var e = player.setGameMode(GameType.CREATIVE, Cause.HARDCORE_DEATH, Component.text("no"));
        check(out, "listener saw it", 1, seen.size());
        check(out, "returns the event the listeners saw", true, e != null && e == seen.get(0));
        check(out, "cause", Cause.HARDCORE_DEATH, seen.get(0).getCause());
        check(out, "message", Component.text("no"), seen.get(0).cancelMessage());
        check(out, "server mode", "CREATIVE", server.vitals().gameMode().name());
        check(out, "previous", player.gameMode.getPreviousGameModeForPlayer(), get(player.gameMode, "ServerPlayerGameMode$previousGameModeForPlayer"));
        onChange = x -> x.setCancelled(true);
        check(out, "cancelled: ServerPlayer gives null", null, player.setGameMode(GameType.SURVIVAL, Cause.PLUGIN, null));
        var c = player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL, Cause.PLUGIN, null);
        check(out, "cancelled: changeGameModeForPlayer gives the event", true, c != null && c.isCancelled());
        check(out, "Paper boolean form is true when cancelled", true, call(player.gameMode, "changeGameModeForPlayer", GameType.SURVIVAL));
        check(out, "still creative", "CREATIVE", server.vitals().gameMode().name());
        onChange = x -> {};
        check(out, "unknown cause form", true, player.setGameMode(GameType.SURVIVAL));
        check(out, "survival", "SURVIVAL", server.vitals().gameMode().name());
    }

    private static void breaking(List<String> out) {
        var mode = player.gameMode;
        int ticks = server.breaking().gameTicks();
        check(out, "gameTicks", ticks, get(mode, "ServerPlayerGameMode$gameTicks"));
        set(mode, "ServerPlayerGameMode$destroyPos", new BlockPos(3, -61, 4));
        check(out, "destroyPos", new BlockPos(3, -61, 4), get(mode, "ServerPlayerGameMode$destroyPos"));
        set(mode, "ServerPlayerGameMode$isDestroyingBlock", true);
        check(out, "isDestroyingBlock", true, server.breaking().isDestroyingBlock());
        set(mode, "ServerPlayerGameMode$isDestroyingBlock", false);
        set(mode, "ServerPlayerGameMode$gameTicks", ticks + 5);
        check(out, "server gameTicks", ticks + 5, server.breaking().gameTicks());
        call(mode, "setGameModeForPlayer", GameType.ADVENTURE, GameType.CREATIVE);
        check(out, "raw mode", "ADVENTURE", server.vitals().gameMode().name());
        check(out, "raw previous", "CREATIVE", server.vitals().previousGameMode().name());
        call(mode, "setGameModeForPlayer", GameType.SURVIVAL, GameType.ADVENTURE);
    }

    private static void experience(List<String> out) {
        set(player, "ServerPlayer$newExp", 12);
        check(out, "newExp", 12, get(player, "ServerPlayer$newExp"));
        set(player, "ServerPlayer$newExp", 0);
        set(player, "ServerPlayer$keepLevel", true);
        check(out, "keepLevel", true, get(player, "ServerPlayer$keepLevel"));
        set(player, "ServerPlayer$keepLevel", false);
        int before = (Integer) get(player, "ServerPlayer$containerCounter");
        check(out, "nextContainerCounter", before % 100 + 1, call(player, "nextContainerCounter"));
        check(out, "containerCounter", before % 100 + 1, get(player, "ServerPlayer$containerCounter"));
        server.setPlayerTime(500L, true);
        check(out, "getPlayerTime", server.playerTime(server.currentLevel.dayTime()), call(player, "getPlayerTime"));
        server.setPlayerTime(0L, true);
        call(player, "setReducedDebugInfo", true);
        check(out, "reducedDebugInfo", true, call(player, "isReducedDebugInfo"));
        call(player, "setReducedDebugInfo", false);
        var view = call(player, "getChunkTrackingView");
        check(out, "chunkTrackingView is EMPTY", true, view != null && view == call(player, "getChunkTrackingView"));
    }

    private static void positions(List<String> out) {
        call(player, "setKnownMovement", new Vec3(0.25, 0, -0.5));
        check(out, "known movement", new Vec3(0.25, 0, -0.5), player.getKnownMovement());
        check(out, "server known movement", 0.25, server.knownMovement()[0]);
        check(out, "no fall start", null, get(player, "ServerPlayer$startingToFallPosition"));
        server.vitals().setFallDistance(3.0F);
        call(player, "trackStartFallingPosition");
        check(out, "fall start", player.position(), get(player, "ServerPlayer$startingToFallPosition"));
        call(player, "resetFallDistance");
        check(out, "fall start cleared", null, get(player, "ServerPlayer$startingToFallPosition"));
        check(out, "fall distance", 0.0F, server.vitals().fallDistance());
        set(player, "ServerPlayer$levitationStartPos", new Vec3(1, 2, 3));
        check(out, "levitation start", new Vec3(1, 2, 3), get(player, "ServerPlayer$levitationStartPos"));
        set(player, "ServerPlayer$levitationStartPos", null);
        check(out, "eyes in water", false, call(player, "updateIsUnderwater"));
    }

    private static void impulse(List<String> out) {
        call(player, "onExplosionHit", new Object[] {null});
        check(out, "impulse position", player.position(), get(player, "Player$currentImpulseImpactPos"));
        check(out, "impulse cause", null, get(player, "Player$currentExplosionCause"));
        check(out, "server impulse", true, server.vitals().currentImpulsePos() != null);
        call(player, "resetCurrentImpulseContext");
        check(out, "impulse cleared", null, server.vitals().currentImpulsePos());
        check(out, "flying fall damage", net.kyori.adventure.util.TriState.NOT_SET, get(player, "Player$flyingFallDamage"));
        set(player, "Player$flyingFallDamage", net.kyori.adventure.util.TriState.TRUE);
        check(out, "server flying fall damage", Boolean.TRUE, server.vitals().flyingFallDamage());
        set(player, "Player$flyingFallDamage", net.kyori.adventure.util.TriState.NOT_SET);
        check(out, "server flying fall damage unset", null, server.vitals().flyingFallDamage());
    }

    private static void warden(List<String> out) {
        var tracker = ((java.util.Optional<?>) call(player, "getWardenSpawnTracker")).orElseThrow();
        check(out, "same tracker", true, tracker == ((java.util.Optional<?>) call(player, "getWardenSpawnTracker")).orElseThrow());
        call(tracker, "increaseWarningLevel");
        check(out, "warning level", 1, server.wardenSpawnTracker().getWarningLevel());
        check(out, "cooldown", 200, server.wardenSpawnTracker().cooldownTicks());
        call(tracker, "tick");
        check(out, "ticked cooldown", 199, server.wardenSpawnTracker().cooldownTicks());
        server.wardenSpawnTracker().setWarningLevel(3);
        check(out, "reads the server", 3, call(tracker, "getWarningLevel"));
        call(tracker, "reset");
        check(out, "reset", 0, server.wardenSpawnTracker().getWarningLevel());
        var own = new net.minecraft.world.entity.monster.warden.WardenSpawnTracker(5, 2, 7);
        check(out, "a plugin's own tracker", 2, call(own, "getWarningLevel"));
    }

    private static void scores(List<String> out) {
        var manager = Bukkit.getScoreboardManager();
        var main = manager.getMainScoreboard().registerNewObjective("jumps", "minecraft.custom:minecraft.jump", Component.text("jumps"));
        var other = manager.getNewScoreboard().registerNewObjective("jumps", "minecraft.custom:minecraft.jump", Component.text("jumps"));
        int stat = Bukkit.getPlayerExact("OwnValues").getStatistic(org.bukkit.Statistic.JUMP);
        Object jump = org.domi.furnace.compat.nms.NmsStatsMap.statOf("minecraft:custom", "minecraft:jump");
        call(player, "awardStat", jump, 4);
        check(out, "main board", 4, main.getScore("OwnValues").getScore());
        check(out, "plugin board", 4, other.getScore("OwnValues").getScore());
        check(out, "statistic", stat + 4, Bukkit.getPlayerExact("OwnValues").getStatistic(org.bukkit.Statistic.JUMP));
        call(player, "resetStat", jump);
        check(out, "reset score", 0, main.getScore("OwnValues").getScore());
        check(out, "reset statistic", 0, Bukkit.getPlayerExact("OwnValues").getStatistic(org.bukkit.Statistic.JUMP));
    }

    private static void bed(List<String> out) {
        // 침대가 아닌 자리: 바닐라 판정(블록에 FACING 없음) 앞에서 예외가 나므로 이벤트 공장만 본다
        var far = com.mojang.datafixers.util.Either.<Player.BedSleepingProblem, net.minecraft.util.Unit>left(Player.BedSleepingProblem.TOO_FAR_AWAY);
        check(out, "bed problem kept", far, org.bukkit.craftbukkit.event.CraftEventFactory.callPlayerBedEnterEvent(player, player.blockPosition(), far));
        check(out, "problem message", true, String.valueOf(Player.BedSleepingProblem.TOO_FAR_AWAY.getMessage()).contains("block.minecraft.bed.too_far_away"));
        var flags = com.google.common.collect.ImmutableSet.<org.bukkit.event.player.PlayerRespawnEvent.RespawnFlag>builder();
        var respawn = new org.bukkit.event.player.PlayerRespawnEvent(player.getBukkitEntity(), player.getBukkitEntity().getLocation(), true, false,
                org.bukkit.event.player.PlayerRespawnEvent.RespawnReason.DEATH, flags);
        check(out, "respawn flags", java.util.Set.of(org.bukkit.event.player.PlayerRespawnEvent.RespawnFlag.BED_SPAWN), respawn.getRespawnFlags());
    }
}
