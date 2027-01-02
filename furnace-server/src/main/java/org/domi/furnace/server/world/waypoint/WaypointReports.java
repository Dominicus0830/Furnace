package org.domi.furnace.server.world.waypoint;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.scores.PlayerTeam;

/** 엔티티·플레이어의 상태를 {@link Waypoints} 의 사진으로 옮긴다. 그 엔티티의 주인 region 스레드에서 부른다. */
public final class WaypointReports {

    private WaypointReports() {}

    /** 검은 팀 색은 클라이언트에서 안 보여 어두운 회색으로 바꾼다. */
    private static final int BLACK_REPLACEMENT = -13619152;

    public static void living(Waypoints w, LivingEntity e) {
        boolean first = e.waypoints != w;
        double range = e.attributes().value(Attribute.WAYPOINT_TRANSMIT_RANGE);
        if (first) {
            if (e.waypoints != null) e.waypoints.remove(e.uuid());
            e.waypoints = w;
        }
        if (!(range > 0.0)) {
            if (!first) w.source(new Waypoints.Source(e.uuid(), 0, 0, 0, false, range, WaypointIcon.DEFAULT, WaypointIcon.DEFAULT, null, Set.of()));
            return;
        }
        w.source(new Waypoints.Source(e.uuid(), e.x(), e.y(), e.z(), false, range, resolve(e.waypointIcon(), e.getTeam()), e.waypointIcon(), null,
                playersAbove(e)));
    }

    public static void player(Waypoints w, Player p) {
        boolean first = p.waypoints != w;
        if (first) {
            if (p.waypoints != null) p.waypoints.remove(p.uuid());
            p.waypoints = w;
        }
        var attributes = p.attributes();
        PlayerTeam team = p.team();
        boolean spectator = p.isSpectator();
        w.viewer(new Waypoints.Viewer(p.uuid(), p.x(), p.y(), p.z(), p.yaw(), p.pitch(), spectator,
                attributes.value(Attribute.WAYPOINT_RECEIVE_RANGE), p.viewDistance()), p.waypointSender);
        w.source(new Waypoints.Source(p.uuid(), p.x(), p.y(), p.z(), spectator, attributes.value(Attribute.WAYPOINT_TRANSMIT_RANGE),
                resolve(p.waypointIcon(), team), p.waypointIcon(), team == null ? "" : team.name() + ' ' + team.color(), playersAbove(p)));
    }

    private static WaypointIcon resolve(WaypointIcon icon, PlayerTeam team) {
        if (icon.color() != null || team == null) return icon;
        var color = team.color().textColor();
        if (color == null) return icon;
        int rgb = color.value();
        return new WaypointIcon(icon.style(), rgb == 0 ? BLACK_REPLACEMENT : rgb);
    }

    private static Set<UUID> playersAbove(Rider r) {
        if (!r.isVehicle()) return Set.of();
        List<Rider> all = new ArrayList<>();
        r.collectIndirectPassengers(all);
        Set<UUID> out = new HashSet<>();
        for (Rider x : all) if (x instanceof Player p) out.add(p.uuid());
        return out;
    }
}
