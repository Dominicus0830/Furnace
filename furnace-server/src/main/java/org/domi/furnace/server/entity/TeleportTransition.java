// 바닐라 TeleportTransition: 순간이동·차원 이동의 목적지(레벨·위치·속도·회전·상대 축)와 도착 뒤 처리(PLAY_PORTAL_SOUND · PLACE_PORTAL_TICKET).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;

/**
 * 값은 바닐라처럼 "보낸 그대로" 다 — relatives 의 축은 옮겨질 것의 지금 값에 더한다. 닿을 값이 필요하면 {@link #absoluteFrom} 으로 셈한다.
 *
 * @param relatives           상대 축({@link Relative} 비트, 0 이면 모두 절대값)
 * @param portalSound         도착 뒤 플레이어에게 level_event 1032(지옥문 소리)
 * @param ticketPos           도착 뒤 포털 티켓을 둘 칸(없으면 null) — PLACE_PORTAL_TICKET 은 도착 위치, 찾은 지옥문이면 그 칸
 * @param missingRespawnBlock 리스폰 블록이 없어 월드 스폰으로 간다(no_respawn_block_available)
 * @param ticketAtArrival     티켓이 바닐라 PLACE_PORTAL_TICKET(도착한 엔티티의 칸)이다 — 도착 위치가 바뀌면 티켓도 따라간다
 */
@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.portal.TeleportTransition")
public record TeleportTransition(ChunkLevel newLevel, double x, double y, double z, double vx, double vy, double vz,
                                 float yRot, float xRot, int relatives, boolean portalSound, Pos ticketPos, boolean missingRespawnBlock,
                                 boolean ticketAtArrival) {

    /** 상대 축이 없고, 티켓이 없거나 도착 칸과 무관한 칸인 판. */
    public TeleportTransition(ChunkLevel newLevel, double x, double y, double z, double vx, double vy, double vz,
                              float yRot, float xRot, boolean portalSound, Pos ticketPos, boolean missingRespawnBlock) {
        this(newLevel, x, y, z, vx, vy, vz, yRot, xRot, 0, portalSound, ticketPos, missingRespawnBlock, false);
    }

    /** 도착 뒤 처리 없음(DO_NOTHING), 상대 축 없음. */
    public TeleportTransition(ChunkLevel newLevel, double x, double y, double z, double vx, double vy, double vz, float yRot, float xRot) {
        this(newLevel, x, y, z, vx, vy, vz, yRot, xRot, false, null, false);
    }

    /** 도착 뒤 처리 없음(DO_NOTHING), 속도 0 과 상대 축. */
    public TeleportTransition(ChunkLevel newLevel, double x, double y, double z, float yRot, float xRot, int relatives) {
        this(newLevel, x, y, z, 0.0, 0.0, 0.0, yRot, xRot, relatives, false, null, false, false);
    }

    /** PositionMoveRotation.of(transition). */
    public PositionMoveRotation change() { return new PositionMoveRotation(x, y, z, vx, vy, vz, yRot, xRot); }

    /** 이 값이 지금 from 인 것을 데려다 놓을 자리. */
    public PositionMoveRotation absoluteFrom(PositionMoveRotation from) { return PositionMoveRotation.calculateAbsolute(from, change(), relatives); }

    /**
     * Paper Entity#teleport 가 플러그인 이벤트로 바뀐 도착 위치로 새로 만드는 전이(new TeleportTransition(to 월드, to 위치, 속도, to.yaw,
     * to.pitch, missingRespawnBlock, asPassenger, 상대 축 없음, postTeleportTransition 그대로)). 티켓이 도착 칸 기준이면 새 도착 칸으로 옮긴다.
     */
    public TeleportTransition redirected(ChunkLevel level, double nx, double ny, double nz, double nvx, double nvy, double nvz, float nyRot, float nxRot) {
        Pos ticket = ticketAtArrival ? floor(nx, ny, nz) : ticketPos;
        return new TeleportTransition(level, nx, ny, nz, nvx, nvy, nvz, nyRot, nxRot, 0, portalSound, ticket, missingRespawnBlock, ticketAtArrival);
    }

    /**
     * Entity.calculatePassengerTransition: 탈것과 같은 전이를 승객에게 — 절대 축은 승객과 탈것의 차이를 더해 자리와 시선의 어긋남을 지킨다.
     * 도착 뒤 처리는 승객마다 부르므로 도착 칸 티켓도 승객의 칸이 된다.
     */
    public TeleportTransition forPassenger(double vehicleX, double vehicleY, double vehicleZ, float vehicleYRot, float vehicleXRot,
                                           double px, double py, double pz, float pyRot, float pxRot) {
        double nx = x + ((relatives & Relative.X) != 0 ? 0.0 : px - vehicleX);
        double ny = y + ((relatives & Relative.Y) != 0 ? 0.0 : py - vehicleY);
        double nz = z + ((relatives & Relative.Z) != 0 ? 0.0 : pz - vehicleZ);
        float yr = yRot + ((relatives & Relative.Y_ROT) != 0 ? 0.0F : pyRot - vehicleYRot);
        float xr = xRot + ((relatives & Relative.X_ROT) != 0 ? 0.0F : pxRot - vehicleXRot);
        return new TeleportTransition(newLevel, nx, ny, nz, vx, vy, vz, yr, xr, relatives, portalSound,
                ticketAtArrival ? floor(nx, ny, nz) : ticketPos, missingRespawnBlock, ticketAtArrival);
    }

    /** PLAY_PORTAL_SOUND.then(PLACE_PORTAL_TICKET): 소리 + 도착 칸 티켓(Entity.placePortalTicket(blockPosition)). 속도 0. */
    public static TeleportTransition portal(ChunkLevel newLevel, double x, double y, double z, float yRot, float xRot, int relatives) {
        return new TeleportTransition(newLevel, x, y, z, 0.0, 0.0, 0.0, yRot, xRot, relatives, true, floor(x, y, z), false, true);
    }

    private static Pos floor(double x, double y, double z) { return new Pos(Entity.floor(x), Entity.floor(y), Entity.floor(z)); }
}
