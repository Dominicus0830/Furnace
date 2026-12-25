// 입자 값 ↔ 필드 묶음 변환({type, 종류별 필드}, 범용 코덱 particle 과 같은 꼴). 입자를 싣는 패킷(level_particles, 나중에 explode)이 같이 쓴다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.particle.Particle;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

final class ParticleFields {

    private ParticleFields() {}

    static PacketStruct toStruct(Particle p) {
        PacketStruct s = PacketStruct.of().with("type", p.type());
        return switch (p) {
            case Particle.Simple x -> s;
            case Particle.Block b -> s.with("state", b.block());
            case Particle.Dust d -> s.with("color", vec(d.red(), d.green(), d.blue())).with("scale", d.scale());
            case Particle.DustTransition d -> s.with("from_color", vec(d.fromRed(), d.fromGreen(), d.fromBlue()))
                    .with("to_color", vec(d.toRed(), d.toGreen(), d.toBlue())).with("scale", d.scale());
            case Particle.Color c -> s.with("color", c.argb());
            case Particle.Item i -> s.with("item_stack", i.item());
            case Particle.Trail t -> s.with("target", PacketStruct.of().with("x", t.targetX()).with("y", t.targetY()).with("z", t.targetZ()))
                    .with("color", t.color());
            case Particle.SculkCharge c -> s.with("roll", c.roll());
            case Particle.Shriek x -> s.with("delay", x.delay());
            case Particle.Vibration v -> s.with("destination", switch (v.destination()) {
                case Particle.Vibration.BlockDestination b -> PacketStruct.of().with("type", "minecraft:block").with("pos", b.pos());
                case Particle.Vibration.EntityDestination e -> PacketStruct.of().with("type", "minecraft:entity").with("entity_id", e.entityId()).with("y_offset", e.yOffset());
            }).with("arrival_in_ticks", v.arrivalTicks());
        };
    }

    static Particle of(PacketStruct s) {
        String type = (String) s.get("type");
        if (Particle.BLOCK_TYPES.contains(type)) return Particle.block(type, (BlockData) s.get("state"));
        return switch (type) {
            case "minecraft:dust" -> {
                PacketStruct c = (PacketStruct) s.get("color");
                yield new Particle.Dust(f(c, "x"), f(c, "y"), f(c, "z"), (Float) s.get("scale"));
            }
            case "minecraft:dust_color_transition" -> {
                PacketStruct a = (PacketStruct) s.get("from_color"), b = (PacketStruct) s.get("to_color");
                yield new Particle.DustTransition(f(a, "x"), f(a, "y"), f(a, "z"), f(b, "x"), f(b, "y"), f(b, "z"), (Float) s.get("scale"));
            }
            case "minecraft:entity_effect" -> new Particle.Color(type, (Integer) s.get("color"));
            case "minecraft:item" -> Particle.item((ItemStack) s.get("item_stack"));
            case "minecraft:trail" -> {
                PacketStruct t = (PacketStruct) s.get("target");
                yield new Particle.Trail((Double) t.get("x"), (Double) t.get("y"), (Double) t.get("z"), (Integer) s.get("color"));
            }
            case "minecraft:sculk_charge" -> new Particle.SculkCharge((Float) s.get("roll"));
            case "minecraft:shriek" -> new Particle.Shriek((Integer) s.get("delay"));
            case "minecraft:vibration" -> {
                PacketStruct d = (PacketStruct) s.get("destination");
                int ticks = (Integer) s.get("arrival_in_ticks");
                yield "minecraft:block".equals(d.get("type")) ? Particle.Vibration.toBlock((BlockPos) d.get("pos"), ticks)
                        : Particle.Vibration.toEntity((Integer) d.get("entity_id"), (Float) d.get("y_offset"), ticks);
            }
            default -> Particle.of(type);
        };
    }

    private static PacketStruct vec(float x, float y, float z) { return PacketStruct.of().with("x", x).with("y", y).with("z", z); }

    private static float f(PacketStruct s, String name) { return (Float) s.get(name); }
}
