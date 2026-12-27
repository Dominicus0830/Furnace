package io.papermc.paper.chunk.system;

import io.papermc.paper.configuration.GlobalConfiguration;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

/**
 * Paper 의 플레이어 청크 불러오기를 레벨마다 하나씩 보는 것(2026-12-27). 플레이어 둘레의 청크를 올리고 보내는 일은 서버가 스스로 매 틱 하므로 Paper 가 틱마다
 * 부르는 {@link #tick}·{@link #updatePlayer} 는 할 일이 없다. 거리와 "보냈는가"는 서버 값으로 답하고, 거리 계산은 Paper 식 그대로다.
 *
 * <p>불러오기에서 플레이어를 빼거나 넣는 일({@code addPlayer}·{@code removePlayer})과 그 속 상태({@code PlayerChunkLoaderData})는 서버에 대응하는 것이 없다.
 */
public class RegionizedPlayerChunkLoader {

    private final ServerLevel world;

    public RegionizedPlayerChunkLoader(ServerLevel world) { this.world = world; }

    /** Paper: 레벨·플레이어의 거리 세 개(정하지 않은 것은 -1). 불러오기 거리는 보는 거리 + 1 이다. */
    public record ViewDistances(int tickViewDistance, int loadViewDistance, int sendViewDistance) {
        public ViewDistances setTickViewDistance(int distance) { return new ViewDistances(distance, loadViewDistance, sendViewDistance); }

        public ViewDistances setLoadViewDistance(int distance) { return new ViewDistances(tickViewDistance, distance, sendViewDistance); }

        public ViewDistances setSendViewDistance(int distance) { return new ViewDistances(tickViewDistance, loadViewDistance, distance); }
    }

    // ------------------------------------------------------------------ 거리(Paper PlayerChunkLoaderData 의 식)

    private static int tickDistance(int player, int level) { return player < 0 ? level : player; }

    private static int loadDistance(int tick, int player, int level) { return Math.max(tick + 1, player < 0 ? level : player); }

    private static int sendDistance(int load, int client, int player, int level) {
        int wanted;
        if (player >= 0) wanted = player;
        else if (GlobalConfiguration.get().chunkLoadingAdvanced.autoConfigSendDistance && client >= 0) wanted = client + 1;
        else wanted = level < 0 ? load - 1 : level;
        return Math.min(load - 1, wanted);
    }

    /** 그 플레이어에게 실제로 쓰이는 {틱, 불러오기, 보내기} 거리. */
    private static int[] distances(ServerPlayer player) {
        ViewDistances mine = player.getViewDistances(), level = ((ServerLevel) player.level()).getViewDistances();
        int tick = tickDistance(mine.tickViewDistance(), level.tickViewDistance());
        int load = loadDistance(tick, mine.loadViewDistance(), level.loadViewDistance());
        return new int[] {tick, load, sendDistance(load, Math.max(0, player.getBukkitEntity().getClientViewDistance()), mine.sendViewDistance(), level.sendViewDistance())};
    }

    public static int getAPITickViewDistance(Player player) { return getAPITickViewDistance(((CraftPlayer) player).getHandle()); }

    public static int getAPITickViewDistance(ServerPlayer player) { return distances(player)[0]; }

    public static int getAPIViewDistance(Player player) { return getAPIViewDistance(((CraftPlayer) player).getHandle()); }

    public static int getAPIViewDistance(ServerPlayer player) { return distances(player)[1] - 1; }

    public static int getLoadViewDistance(ServerPlayer player) { return distances(player)[1] - 1; }

    public static int getAPISendViewDistance(Player player) { return getAPISendViewDistance(((CraftPlayer) player).getHandle()); }

    public static int getAPISendViewDistance(ServerPlayer player) { return distances(player)[2]; }

    public int getAPITickDistance() { return world.getViewDistances().tickViewDistance(); }

    public int getAPIViewDistance() { return loadDistance(getAPITickDistance(), -1, world.getViewDistances().loadViewDistance()) - 1; }

    public int getAPISendViewDistance() { return sendDistance(getAPIViewDistance() + 1, -1, -1, world.getViewDistances().sendViewDistance()); }

    // ------------------------------------------------------------------ 보낸 청크

    /** Paper: 그 청크를 그 플레이어에게 보냈는가. borderOnly 면 보낸 청크 가운데 가장자리(둘레 여덟 칸 중 안 보낸 것이 있는 곳)인가. */
    public boolean isChunkSent(ServerPlayer player, int chunkX, int chunkZ, boolean borderOnly) {
        return borderOnly ? isChunkSentBorderOnly(player, chunkX, chunkZ) : isChunkSent(player, chunkX, chunkZ);
    }

    public boolean isChunkSent(ServerPlayer player, int chunkX, int chunkZ) { return player.getBukkitEntity().furnaceHandle().hasSentChunk(chunkX, chunkZ); }

    /** Paper 와 같이 가운데 청크를 따로 보지 않는다: 3×3 가운데 하나라도 안 보냈으면 참. */
    public boolean isChunkSentBorderOnly(ServerPlayer player, int chunkX, int chunkZ) {
        var handle = player.getBukkitEntity().furnaceHandle();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) if (!handle.hasSentChunk(chunkX + dx, chunkZ + dz)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 서버가 매 틱 스스로 하는 일

    /** 서버가 거리·자리 변화를 매 틱 스스로 반영한다. */
    public void updatePlayer(ServerPlayer player) {}

    /** 서버가 플레이어 둘레의 청크를 매 틱 스스로 올리고 보낸다. */
    public void tick() { io.papermc.paper.util.TickThread.ensureTickThread("Cannot tick player chunk loader async"); }
}
