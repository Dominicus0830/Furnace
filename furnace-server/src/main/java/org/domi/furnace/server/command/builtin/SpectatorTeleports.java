// 관전자의 teleport_to_entity 패킷(바닐라 handleTeleportToEntityPacket): 대상 엔티티의 레벨·위치·회전으로 옮긴다.
// Paper 처럼 자기 시점으로 돌린 뒤 플러그인 텔레포트와 같은 길(CraftPlayer.teleport, 원인 SPECTATE)로 간다 — 같은 차원이든 다른 차원이든.
package org.domi.furnace.server.command.builtin;

import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.network.ServerGamePacketListenerImpl")
public final class SpectatorTeleports {
    private SpectatorTeleports() { }

    public static void toPlayer(ServerCore core, Player spectator, Player target) {
        CommandSource source = CommandSource.player(core, spectator);
        String dimension = target.dimension();
        double x = target.x(), y = target.y(), z = target.z();
        float yaw = target.yaw(), pitch = target.pitch();
        org.domi.furnace.server.command.EntityOps.runOnPlayerOwner(source, spectator, region -> {
            region.setCamera(spectator, null);
            var world = core.world(dimension);
            if (dimension.equals(spectator.dimension())) spectator.pluginTeleport(x, y, z, yaw, pitch, "SPECTATE", 0, core::world);
            else if (world != null) spectator.pluginTeleportToWorld(world, x, y, z, yaw, pitch, "SPECTATE", 0, ok -> { }, core::world);
        }, () -> { });   // 그새 나갔으면 아무 일 없음
    }
}
