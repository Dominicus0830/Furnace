// 플레이어의 이동 패킷이 서버 검사(너무 빠름·충돌로 어긋남·벽 속으로 들어감)에 걸렸을 때 불린다(Paper PlayerFailMoveEvent).
// 처리기가 setAllowed(true)로 두면 그 검사를 통과한 것으로 친다. logWarning 은 콘솔 경고를 낼지다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerFailMoveEvent extends PlayerEvent {

    public enum Reason { MOVED_INTO_UNLOADED_CHUNK, MOVED_TOO_QUICKLY, MOVED_WRONGLY, CLIPPED_INTO_BLOCK }

    private final Reason reason;
    private final double fromX, fromY, fromZ, toX, toY, toZ;
    private final float fromYaw, fromPitch, toYaw, toPitch;
    private boolean allowed;
    private boolean logWarning;

    public PlayerFailMoveEvent(Player player, Reason reason, double fromX, double fromY, double fromZ, float fromYaw, float fromPitch,
                               double toX, double toY, double toZ, float toYaw, float toPitch, boolean logWarning) {
        super(player);
        this.reason = reason;
        this.fromX = fromX; this.fromY = fromY; this.fromZ = fromZ; this.fromYaw = fromYaw; this.fromPitch = fromPitch;
        this.toX = toX; this.toY = toY; this.toZ = toZ; this.toYaw = toYaw; this.toPitch = toPitch;
        this.logWarning = logWarning;
    }

    public Reason reason() { return reason; }

    public double fromX() { return fromX; }
    public double fromY() { return fromY; }
    public double fromZ() { return fromZ; }
    public float fromYaw() { return fromYaw; }
    public float fromPitch() { return fromPitch; }
    public double toX() { return toX; }
    public double toY() { return toY; }
    public double toZ() { return toZ; }
    public float toYaw() { return toYaw; }
    public float toPitch() { return toPitch; }

    /** true 면 서버가 이 검사를 건너뛴다. 기본은 false. */
    public boolean allowed() { return allowed; }

    public void setAllowed(boolean allowed) { this.allowed = allowed; }

    public boolean logWarning() { return logWarning; }

    public void setLogWarning(boolean logWarning) { this.logWarning = logWarning; }
}
