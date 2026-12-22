package org.domi.furnace.server.plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.server.entity.Villager;
import org.domi.furnace.server.entity.gossip.GossipContainer;
import org.domi.furnace.server.entity.gossip.GossipContainer.GossipType;

/** {@link EntityEdit.OnGossip}: 서버 주민의 소문 표 조작(호환 모듈 {@code Villager.gossips} NMS 보기). 주민 주인 스레드에서. */
final class VillagerGossipEdits {

    private VillagerGossipEdits() {}

    static Object apply(EntityEdit.OnGossip op, org.domi.furnace.server.entity.Entity e) {
        if (!(e instanceof Villager v)) throw new IllegalArgumentException("only villagers have gossips: " + e);
        GossipContainer g = v.getGossips();
        return switch (op.op()) {
            case "entries" -> {
                Map<UUID, int[]> out = new HashMap<>();
                g.paperReputations().forEach((target, byType) -> {
                    int[] values = new int[GossipType.values().length];
                    byType.forEach((t, n) -> values[t] = n);
                    out.put(target, values);
                });
                yield out;
            }
            case "add" -> {
                g.add(op.target(), type(op.type()), op.value());
                yield null;
            }
            case "removeType" -> {
                if (op.target() == null) g.remove(type(op.type()));
                else g.remove(op.target(), type(op.type()));
                yield null;
            }
            case "decay" -> {
                g.decay();
                yield null;
            }
            case "put" -> {
                g.assignPaperReputation(op.target(), Map.of(op.type(), op.value()));
                yield null;
            }
            case "mergeMax" -> {
                Map<Integer, Integer> cur = g.paperReputations().get(op.target());
                int old = cur == null ? 0 : cur.getOrDefault(op.type(), 0);
                if (op.value() > old) g.assignPaperReputation(op.target(), Map.of(op.type(), op.value()));
                yield null;
            }
            case "clear" -> {
                g.clearAll();
                yield null;
            }
            default -> throw new IllegalArgumentException("unknown gossip op " + op.op());
        };
    }

    private static GossipType type(int ordinal) {
        GossipType[] all = GossipType.values();
        if (ordinal < 0 || ordinal >= all.length) throw new IllegalArgumentException("no gossip type " + ordinal);
        return all[ordinal];
    }
}
