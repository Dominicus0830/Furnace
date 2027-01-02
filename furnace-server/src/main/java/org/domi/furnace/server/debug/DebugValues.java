// 디버그 구독이 싣는 값(바닐라 util/debug 의 레코드)과 그 직렬화. 알림 하나는 [레지스트리 번호][값 있음][값](Update), 사건은 [번호][값](Event).
package org.domi.furnace.server.debug;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Vec3;
import org.domi.furnace.server.entity.ai.navigation.Node;
import org.domi.furnace.server.net.io.Types;

public final class DebugValues {
    private DebugValues() {}

    /** 값 하나를 자기 모양대로 쓴다. */
    public interface Value {
        void write(ByteBuf buf);
    }

    @VanillaPort("net.minecraft.util.debug.DebugBeeInfo")
    public record Bee(Pos hive, Pos flower, int travelTicks, List<Pos> blacklisted) implements Value {
        public void write(ByteBuf b) {
            optionalPos(b, hive);
            optionalPos(b, flower);
            Types.writeVarInt(b, travelTicks);
            positions(b, blacklisted);
        }
    }

    @VanillaPort("net.minecraft.util.debug.DebugBrainDump")
    public record Brain(String name, String profession, int xp, float health, float maxHealth, String inventory, boolean wantsGolem, int angerLevel,
                        List<String> activities, List<String> behaviors, List<String> memories, List<String> gossips, Set<Pos> pois,
                        Set<Pos> potentialPois) implements Value {
        public void write(ByteBuf b) {
            Types.writeString(b, name);
            Types.writeString(b, profession);
            b.writeInt(xp);
            b.writeFloat(health);
            b.writeFloat(maxHealth);
            Types.writeString(b, inventory);
            b.writeBoolean(wantsGolem);
            b.writeInt(angerLevel);
            strings(b, activities);
            strings(b, behaviors);
            strings(b, memories);
            strings(b, gossips);
            positions(b, pois);
            positions(b, potentialPois);
        }
    }

    @VanillaPort("net.minecraft.util.debug.DebugBreezeInfo")
    public record Breeze(Integer attackTarget, Pos jumpTarget) implements Value {
        public void write(ByteBuf b) {
            b.writeBoolean(attackTarget != null);
            if (attackTarget != null) Types.writeVarInt(b, attackTarget);
            optionalPos(b, jumpTarget);
        }
    }

    @VanillaPort("net.minecraft.util.debug.DebugGoalInfo$DebugGoal")
    public record Goal(int priority, boolean running, String name) {}

    @VanillaPort("net.minecraft.util.debug.DebugGoalInfo")
    public record Goals(List<Goal> goals) implements Value {
        public void write(ByteBuf b) {
            Types.writeVarInt(b, goals.size());
            for (Goal g : goals) {
                Types.writeVarInt(b, g.priority());
                b.writeBoolean(g.running());
                Types.writeString(b, g.name().length() > 255 ? g.name().substring(0, 255) : g.name());
            }
        }
    }

    /** DebugPathInfo + Path.writeToStream. 길찾기가 탐색 자료(debug)를 잡아 둔 경로만 만든다. */
    @VanillaPort("net.minecraft.util.debug.DebugPathInfo")
    public record PathValue(boolean reached, int nextNode, Pos target, List<Node> nodes, org.domi.furnace.server.entity.ai.navigation.Path.DebugData debug,
                            float maxNodeDistance) implements Value {
        public void write(ByteBuf b) {
            b.writeBoolean(reached);
            b.writeInt(nextNode);
            pos(b, target);
            Types.writeVarInt(b, nodes.size());
            for (Node n : nodes) node(b, n);
            Types.writeVarInt(b, debug.targets().size());
            for (Node n : debug.targets()) node(b, n);
            Types.writeVarInt(b, debug.openSet().length);
            for (Node n : debug.openSet()) node(b, n);
            Types.writeVarInt(b, debug.closedSet().length);
            for (Node n : debug.closedSet()) node(b, n);
            b.writeFloat(maxNodeDistance);
        }

        private static void node(ByteBuf b, Node n) {
            b.writeInt(n.x);
            b.writeInt(n.y);
            b.writeInt(n.z);
            b.writeFloat(n.walkedDistance);
            b.writeFloat(n.costMalus);
            b.writeBoolean(n.closed);
            Types.writeVarInt(b, n.type.ordinal());
            b.writeFloat(n.f);
        }
    }

    /** 0 = 블록 안, 1 = 유체 안, 2 = 공기. */
    @VanillaPort("net.minecraft.util.debug.DebugEntityBlockIntersection")
    public enum Intersection implements Value {
        IN_BLOCK, IN_FLUID, IN_AIR;

        public void write(ByteBuf b) { Types.writeVarInt(b, ordinal()); }
    }

    /** block·poiType 은 각 레지스트리의 번호. */
    @VanillaPort("net.minecraft.util.debug.DebugHiveInfo")
    public record Hive(int block, int occupants, int honeyLevel, boolean sedated) implements Value {
        public void write(ByteBuf b) {
            Types.writeVarInt(b, block);
            Types.writeVarInt(b, occupants);
            Types.writeVarInt(b, honeyLevel);
            b.writeBoolean(sedated);
        }
    }

    @VanillaPort("net.minecraft.util.debug.DebugPoiInfo")
    public record Poi(Pos pos, int poiType, int freeTickets) implements Value {
        public void write(ByteBuf b) {
            DebugValues.pos(b, pos);
            Types.writeVarInt(b, poiType);
            Types.writeVarInt(b, freeTickets);
        }
    }

    /** 실험 레드스톤의 방향 번호. */
    public record Wire(int orientation) implements Value {
        public void write(ByteBuf b) { Types.writeVarInt(b, orientation); }
    }

    /** village_sections 의 Unit — 몸통이 없다. */
    public enum Unit implements Value {
        INSTANCE;

        public void write(ByteBuf b) {}
    }

    public record Raids(List<Pos> centers) implements Value {
        public void write(ByteBuf b) { positions(b, centers); }
    }

    /** box 는 {minX, minY, minZ, maxX, maxY, maxZ}, pieces 는 6개씩(첫 조각이 시작 조각). */
    public record Structure(List<Integer> box, List<Integer> pieces) {}

    @VanillaPort("net.minecraft.util.debug.DebugStructureInfo")
    public record Structures(List<Structure> structures) implements Value {
        public void write(ByteBuf b) {
            Types.writeVarInt(b, structures.size());
            for (Structure s : structures) {
                box(b, s.box(), 0);
                Types.writeVarInt(b, s.pieces().size() / 6);
                for (int i = 0; i < s.pieces().size(); i += 6) {
                    box(b, s.pieces(), i);
                    b.writeBoolean(i == 0);
                }
            }
        }

        private static void box(ByteBuf b, List<Integer> v, int o) {
            Types.writeBlockPos(b, v.get(o), v.get(o + 1), v.get(o + 2));
            Types.writeBlockPos(b, v.get(o + 3), v.get(o + 4), v.get(o + 5));
        }
    }

    @VanillaPort("net.minecraft.util.debug.DebugGameEventListenerInfo")
    public record Listener(int radius) implements Value {
        public void write(ByteBuf b) { Types.writeVarInt(b, radius); }
    }

    /** neighbor_updates 의 BlockPos. */
    public record Neighbor(Pos pos) implements Value {
        public void write(ByteBuf b) { DebugValues.pos(b, pos); }
    }

    /** event 는 game_event 레지스트리 번호. */
    @VanillaPort("net.minecraft.util.debug.DebugGameEventInfo")
    public record Event(int event, Vec3 pos) implements Value {
        public void write(ByteBuf b) {
            Types.writeVarInt(b, event);
            b.writeDouble(pos.x());
            b.writeDouble(pos.y());
            b.writeDouble(pos.z());
        }
    }

    static void pos(ByteBuf b, Pos p) { Types.writeBlockPos(b, p.x(), p.y(), p.z()); }

    private static void optionalPos(ByteBuf b, Pos p) {
        b.writeBoolean(p != null);
        if (p != null) pos(b, p);
    }

    private static void positions(ByteBuf b, java.util.Collection<Pos> ps) {
        Types.writeVarInt(b, ps.size());
        for (Pos p : ps) pos(b, p);
    }

    private static void strings(ByteBuf b, List<String> l) {
        Types.writeVarInt(b, l.size());
        for (String s : l) Types.writeString(b, s);
    }
}
