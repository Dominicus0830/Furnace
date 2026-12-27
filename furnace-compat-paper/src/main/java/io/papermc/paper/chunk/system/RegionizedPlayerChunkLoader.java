package io.papermc.paper.chunk.system;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.entity.Player;

/**
 * Paper 의 플레이어 청크 불러오기를 레벨마다 하나씩 보는 것(2026-12-27). 플레이어 둘레의 청크를 올리고 보내는 일은 서버가 스스로 매 틱 하므로 Paper 가 틱마다
 * 부르는 {@link #tick}·{@link #updatePlayer} 는 할 일이 없다. 거리와 "보냈는가"는 서버 값으로 답한다.
 *
 * <p>불러오기에서 플레이어를 빼거나 넣는 일({@code addPlayer}·{@code removePlayer})은 플러그인이 만든 플레이어(인형)만 받는다 — 서버가 나갈 때 스스로
 * 놓으므로 할 일이 없다. 사람 플레이어에는, 또 그 속 상태({@code PlayerChunkLoaderData})는 서버에 대응하는 것이 없다.
 */
public class RegionizedPlayerChunkLoader {

    public static final net.minecraft.server.level.TicketType<Long> REGION_PLAYER_TICKET = net.minecraft.server.level.TicketType.create("region_player_ticket", Long::compareTo);
    public static final int MIN_VIEW_DISTANCE = 2;
    public static final int MAX_VIEW_DISTANCE = 32;
    public static final int TICK_TICKET_LEVEL = 31;
    /** 33 + ChunkStatus.getDistance(FULL) = 33, 33 + getDistance(EMPTY) = 44(바닐라 단계별 거리 표의 값). */
    public static final int GENERATED_TICKET_LEVEL = 33;
    public static final int LOADED_TICKET_LEVEL = 44;

    private final ServerLevel world;

    public RegionizedPlayerChunkLoader(ServerLevel world) { this.world = world; }

    /** Paper: 레벨·플레이어의 거리 세 개(정하지 않은 것은 -1). 불러오기 거리는 보는 거리 + 1 이다. */
    public record ViewDistances(int tickViewDistance, int loadViewDistance, int sendViewDistance) {
        public ViewDistances setTickViewDistance(int distance) { return new ViewDistances(distance, loadViewDistance, sendViewDistance); }

        public ViewDistances setLoadViewDistance(int distance) { return new ViewDistances(tickViewDistance, distance, sendViewDistance); }

        public ViewDistances setSendViewDistance(int distance) { return new ViewDistances(tickViewDistance, loadViewDistance, distance); }
    }

    // ------------------------------------------------------------------ 거리(실제로 쓰이는 값 — Bukkit 의 같은 이름 메서드와 같다)

    public static int getAPITickViewDistance(Player player) { return player.getSimulationDistance(); }

    public static int getAPITickViewDistance(ServerPlayer player) { return player.getBukkitEntity().getSimulationDistance(); }

    public static int getAPIViewDistance(Player player) { return player.getViewDistance(); }

    public static int getAPIViewDistance(ServerPlayer player) { return player.getBukkitEntity().getViewDistance(); }

    public static int getLoadViewDistance(ServerPlayer player) { return getAPIViewDistance(player); }

    public static int getAPISendViewDistance(Player player) { return player.getSendViewDistance(); }

    public static int getAPISendViewDistance(ServerPlayer player) { return player.getBukkitEntity().getSendViewDistance(); }

    public int getAPITickDistance() { return world.getWorld().getSimulationDistance(); }

    public int getAPIViewDistance() { return world.getWorld().getViewDistance(); }

    public int getAPISendViewDistance() { return world.getWorld().getSendViewDistance(); }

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

    // ------------------------------------------------------------------ 넣기·빼기(플러그인이 만든 플레이어만)

    public void addPlayer(ServerPlayer player) { furnacePluginMadeOnly(player, "addPlayer"); }

    public void removePlayer(ServerPlayer player) { furnacePluginMadeOnly(player, "removePlayer"); }

    private static void furnacePluginMadeOnly(ServerPlayer player, String method) {
        if (!player.furnacePluginMade()) {
            throw org.domi.furnace.compat.nms.NmsShell.unsupported("io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader#" + method
                    + "(Lnet/minecraft/server/level/ServerPlayer;)V");
        }
    }

    // ------------------------------------------------------------------ 서버가 매 틱 스스로 하는 일

    /** 서버가 거리·자리 변화를 매 틱 스스로 반영한다. */
    public void updatePlayer(ServerPlayer player) {}

    /** 서버가 플레이어 둘레의 청크를 매 틱 스스로 올리고 보낸다. */
    public void tick() { io.papermc.paper.util.TickThread.ensureTickThread("Cannot tick player chunk loader async"); }
}
