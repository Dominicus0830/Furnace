package org.domi.furnace.server.world.waypoint;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.TrackedWaypointPacket;
import org.domi.furnace.server.world.ChunkTrackingView;

/**
 * 한 월드의 위치 표시 막대(바닐라 ServerWaypointManager·WaypointTransmitter). 보내는 쪽과 받는 쪽이 서로 다른 region 일 수 있어, 각 주인 스레드가 자기
 * 상태를 사진({@link Source}·{@link Viewer})으로 알리고 여기서는 사진만 견준다. 사진이 그대로면 아무것도 하지 않는다(바닐라도 움직일 때만 갱신한다).
 * 패킷은 잠금 안에서 보내 한 플레이어에게 차례가 섞이지 않는다.
 */
@VanillaPort({"net.minecraft.server.waypoints.ServerWaypointManager", "net.minecraft.world.waypoints.WaypointTransmitter"})
public final class Waypoints {

    /** 이보다 멀면 방향만 알린다. */
    private static final float REALLY_FAR = 332.0F;
    private static final float AZIMUTH_STEP = 0.008726646F;

    /**
     * 보내는 쪽 사진.
     *
     * @param range      waypoint_transmit_range(0 보다 커야 보낸다)
     * @param icon       팀 색까지 푼 표시
     * @param own        팀 색을 풀기 전의 표시(/waypoint modify 로 바뀌면 끊고 새로 잇는다)
     * @param team       플레이어의 팀 이름과 색(팀이 바뀌면 연결을 새로 한다). 플레이어가 아니면 null
     * @param passengers 위에 탄 플레이어(승객의 승객까지) — 자기를 태운 이의 점은 보이지 않는다
     */
    public record Source(UUID id, double x, double y, double z, boolean spectator, double range, WaypointIcon icon, WaypointIcon own, String team,
                         Set<UUID> passengers) {}

    /** 받는 쪽 사진. 시선은 움직임 판정에만 쓴다(바닐라는 이동 패킷마다 다시 본다). */
    public record Viewer(UUID id, double x, double y, double z, float yaw, float pitch, boolean spectator, double range, int viewDistance) {}

    public interface Sender {
        void send(Packet packet);
    }

    private static final class Link {
        final int type;
        final WaypointIcon icon;
        int x, y, z;
        float angle;

        Link(int type, WaypointIcon icon) {
            this.type = type;
            this.icon = icon;
        }
    }

    private static final class Watcher {
        final Sender sender;
        volatile Viewer at;
        final Map<UUID, Link> links = new HashMap<>();

        Watcher(Sender sender, Viewer at) {
            this.sender = sender;
            this.at = at;
        }
    }

    private final Map<UUID, Source> sources = new ConcurrentHashMap<>();
    private final Map<UUID, Watcher> viewers = new ConcurrentHashMap<>();
    private final BooleanSupplier enabled;

    public Waypoints(BooleanSupplier enabled) {
        this.enabled = enabled;
    }

    /**
     * 보내는 쪽의 지금 상태. 바닐라처럼 첫 틱(firstTick)에는 연결하지 않고, 그 뒤 처음 움직일 때 나타난다.
     */
    public void source(Source s, boolean firstTick) {
        if (!(s.range > 0.0)) {
            if (sources.containsKey(s.id)) untrack(s.id);
            return;
        }
        Source old = sources.get(s.id);
        if (s.equals(old)) return;
        synchronized (this) {
            old = sources.put(s.id, s);
            if (old == null || old.range != s.range) {
                if (!firstTick) for (Watcher w : viewers.values()) connect(w, s);
                return;
            }
            if (!s.own.equals(old.own)) {   // /waypoint modify: 바닐라 untrack → track
                for (Watcher w : viewers.values()) {
                    if (w.links.remove(s.id) != null) w.sender.send(untrackPacket(s.id));
                    connect(w, s);
                }
                return;
            }
            if (s.team != null && !s.team.equals(old.team)) {   // 점수판: 팀에 들고 나거나 색이 바뀌면 다시 잇는다
                for (Watcher w : viewers.values()) connect(w, s);
            }
            if (s.x != old.x || s.y != old.y || s.z != old.z) for (Watcher w : viewers.values()) update(w, s);
        }
    }

    /** 받는 쪽의 지금 상태. */
    public void viewer(Viewer v, Sender sender) {
        Watcher w = viewers.get(v.id);
        if (!(v.range > 0.0)) {
            if (w != null) removeViewer(v.id);
            return;
        }
        if (w != null && w.sender == sender && v.equals(w.at)) return;
        synchronized (this) {
            w = viewers.get(v.id);
            if (w == null || w.sender != sender || w.at.range != v.range) {
                if (w == null || w.sender != sender) {
                    w = new Watcher(sender, v);
                    viewers.put(v.id, w);
                }
                w.at = v;
                for (Source s : sources.values()) connect(w, s);
                return;
            }
            w.at = v;
            for (Source s : sources.values()) update(w, s);
        }
    }

    /** 이 월드를 떠났다(나감·차원 이동·죽어 사라짐·지워짐·언로드). */
    public void remove(UUID id) {
        if (viewers.containsKey(id)) removeViewer(id);
        if (sources.containsKey(id)) untrack(id);
    }

    private synchronized void removeViewer(UUID id) {
        Watcher w = viewers.remove(id);
        if (w == null) return;
        for (UUID source : w.links.keySet()) w.sender.send(untrackPacket(source));
    }

    private synchronized void untrack(UUID id) {
        sources.remove(id);
        for (Watcher w : viewers.values()) if (w.links.remove(id) != null) w.sender.send(untrackPacket(id));
    }

    /** 게임 규칙 locatorBar 가 바뀌었다. */
    public synchronized void enabledChanged() {
        if (enabled.getAsBoolean()) {
            for (Watcher w : viewers.values()) for (Source s : sources.values()) update(w, s);
        } else {
            for (Watcher w : viewers.values()) {
                for (UUID source : w.links.keySet()) w.sender.send(untrackPacket(source));
                w.links.clear();
            }
        }
    }

    /** createConnection: 지금 상태에 맞는 연결을 새로 하거나, 보일 것이 아니면 끊는다. */
    private void connect(Watcher w, Source s) {
        Viewer v = w.at;
        if (v.id.equals(s.id) || !enabled.getAsBoolean()) return;
        if (ignores(s, v)) {
            if (w.links.remove(s.id) != null) w.sender.send(untrackPacket(s.id));
            return;
        }
        Link link;
        if (reallyFar(s, v)) {
            link = new Link(TrackedWaypointPacket.AZIMUTH, s.icon);
            link.angle = azimuth(s, v);
        } else if (!chunkVisible(floor(s.x) >> 4, floor(s.z) >> 4, v)) {
            link = new Link(TrackedWaypointPacket.CHUNK, s.icon);
            link.x = floor(s.x) >> 4;
            link.z = floor(s.z) >> 4;
        } else {
            link = new Link(TrackedWaypointPacket.POSITION, s.icon);
            link.x = floor(s.x);
            link.y = floor(s.y);
            link.z = floor(s.z);
        }
        w.links.put(s.id, link);
        w.sender.send(packet(TrackedWaypointPacket.TRACK, s.id, link));
    }

    /** updateConnection: 연결이 깨졌으면 새로 하고, 아니면 바뀐 값만 보낸다. 아직 연결이 없으면 만든다. */
    private void update(Watcher w, Source s) {
        Viewer v = w.at;
        if (v.id.equals(s.id) || !enabled.getAsBoolean()) return;
        Link link = w.links.get(s.id);
        if (link == null) {
            connect(w, s);
            return;
        }
        int bx = floor(s.x), by = floor(s.y), bz = floor(s.z), cx = bx >> 4, cz = bz >> 4;
        switch (link.type) {
            case TrackedWaypointPacket.POSITION -> {
                int moved = Math.abs(bx - link.x) + Math.abs(by - link.y) + Math.abs(bz - link.z);
                if (moved > 1 || ignores(s, v)) connect(w, s);
                else if (moved > 0) {
                    link.x = bx;
                    link.y = by;
                    link.z = bz;
                    w.sender.send(packet(TrackedWaypointPacket.UPDATE, s.id, link));
                }
            }
            case TrackedWaypointPacket.CHUNK -> {
                int moved = Math.max(Math.abs(cx - link.x), Math.abs(cz - link.z));
                if (moved > 1 || ignores(s, v) || chunkVisible(link.x, link.z, v)) connect(w, s);
                else if (moved > 0) {
                    link.x = cx;
                    link.z = cz;
                    w.sender.send(packet(TrackedWaypointPacket.UPDATE, s.id, link));
                }
            }
            default -> {
                if (ignores(s, v) || chunkVisible(cx, cz, v) || !reallyFar(s, v)) connect(w, s);
                else {
                    float angle = azimuth(s, v);
                    if (Math.abs(angle - link.angle) > AZIMUTH_STEP) {
                        link.angle = angle;
                        w.sender.send(packet(TrackedWaypointPacket.UPDATE, s.id, link));
                    }
                }
            }
        }
    }

    private static boolean ignores(Source s, Viewer v) {
        if (v.spectator) return false;
        if (s.spectator || s.passengers.contains(v.id)) return true;
        return distance(s, v) >= Math.min(s.range, v.range);
    }

    private static boolean reallyFar(Source s, Viewer v) {
        return distance(s, v) > REALLY_FAR;
    }

    /** Entity.distanceTo: float 로 줄인 차이의 거리. */
    private static float distance(Source s, Viewer v) {
        float dx = (float) (s.x - v.x), dy = (float) (s.y - v.y), dz = (float) (s.z - v.z);
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** 받는 쪽 − 보내는 쪽 벡터를 시계 방향 90도 돌린 각. */
    private static float azimuth(Source s, Viewer v) {
        return (float) Mth.atan2(v.x - s.x, -(v.z - s.z));
    }

    private static boolean chunkVisible(int cx, int cz, Viewer v) {
        return ChunkTrackingView.containsInner(floor(v.x) >> 4, floor(v.z) >> 4, v.viewDistance, cx, cz);
    }

    private static int floor(double d) {
        int i = (int) d;
        return d < i ? i - 1 : i;
    }

    private static Packet packet(int op, UUID id, Link l) {
        return new TrackedWaypointPacket(op, id, l.icon.style(), l.icon.color(), l.type, l.x, l.y, l.z, l.angle);
    }

    private static Packet untrackPacket(UUID id) {
        return new TrackedWaypointPacket(TrackedWaypointPacket.UNTRACK, id, WaypointIcon.DEFAULT_STYLE, null,
                TrackedWaypointPacket.EMPTY, 0, 0, 0, 0.0F);
    }

    /** 지금 보내는 이들의 UUID(/waypoint list). */
    public List<UUID> transmitters() {
        return List.copyOf(sources.keySet());
    }
}
