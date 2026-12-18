package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 잠 상태·플레이어 지도(ServerLevel.sleepStatus·ChunkMap.playerMap, 2026-12-18) — shim 쪽. {@link SleepPlayersShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * 플러그인의 GETFIELD 는 링커가 같은 {@link FieldRedirects} 접근자로 바꾸므로 여기서 접근자를 바로 부른다.
 */
public final class ShimSleepPlayersProbe {
    private ShimSleepPlayersProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer a = server.join("SleepA"), b = server.join("SleepB");
            server.tick(3);
            CraftPlayer pa = (CraftPlayer) Bukkit.getPlayer(a.uuid()), pb = (CraftPlayer) Bukkit.getPlayer(b.uuid());
            ServerLevel level = ((CraftWorld) pa.getWorld()).getHandle();

            // 잠 상태: 서버 잠 상태 그대로(잠 무시 플레이어는 자는 사람으로 센다 — Paper)
            var sleep = FieldRedirects.get$ServerLevel$sleepStatus(level);
            check(out, "same view", sleep, FieldRedirects.get$ServerLevel$sleepStatus(level));
            sleep.update(level.players());
            check(out, "nobody sleeping", 0, sleep.amountSleeping());
            check(out, "needed all", 2, sleep.sleepersNeeded(100));
            check(out, "needed half", 1, sleep.sleepersNeeded(50));
            pa.setSleepingIgnored(true);
            sleep.update(level.players());
            check(out, "ignored counts", 1, sleep.amountSleeping());
            check(out, "enough at half", true, sleep.areEnoughSleeping(50));
            check(out, "not enough at all", false, sleep.areEnoughSleeping(100));
            check(out, "deep needs a real sleeper", false, sleep.areEnoughDeepSleeping(50, level.players()));
            sleep.removeAllSleepers();
            check(out, "removed", 0, sleep.amountSleeping());
            level.updateSleepingPlayerList();
            check(out, "recounted", 1, sleep.amountSleeping());

            // 플레이어 지도: 그 레벨 접속자, 관전자는 spectatorsGenerateChunks 가 거짓이면 무시
            var chunkMap = level.getChunkSource().chunkMap;
            var map = FieldRedirects.get$ChunkMap$playerMap(chunkMap);
            check(out, "map players", java.util.Set.of(pa.getHandle(), pb.getHandle()), map.getAllPlayers());
            check(out, "survival not ignored", false, map.ignored(pb.getHandle()));
            pb.setGameMode(GameMode.SPECTATOR);
            level.getWorld().setGameRule(org.bukkit.GameRule.SPECTATORS_GENERATE_CHUNKS, false);
            server.tick(1);
            check(out, "spectator ignored", true, FieldRedirects.get$ChunkMap$playerMap(chunkMap).ignored(pb.getHandle()));
            // Paper ChunkMap#getPlayersCloseForSpawning(ChunkPos) 몸통이 이 지도로 산다(관전자는 빠짐)
            var close = chunkMap.getClass().getMethod("getPlayersCloseForSpawning", net.minecraft.world.level.ChunkPos.class)
                    .invoke(chunkMap, new net.minecraft.world.level.ChunkPos(pa.getLocation().getBlockX() >> 4, pa.getLocation().getBlockZ() >> 4));
            check(out, "close for spawning", List.of(pa.getHandle()), close);
            a.close();
            b.close();
        } finally {
            server.close();
        }
        return out;
    }
}
