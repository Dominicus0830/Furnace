// 입자 옵션 → NBT(바닐라 ParticleTypes.CODEC 의 저장 모양): {type, ...옵션 필드}. 읽기는 ParticleArgument.decodeNbt.
package org.domi.furnace.server.net.protocol.play;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.core.particles.ParticleTypes")
public final class ParticleNbt {

    private ParticleNbt() {}

    public static NbtCompound encode(ParticleOptions p) {
        NbtCompound t = new NbtCompound();
        t.putString("type", p.type());
        switch (p) {
            case ParticleOptions.Block b -> t.putCompound("block_state", org.domi.furnace.server.block.entity.PistonMovingBlockEntity.writeBlockState(b.blockState()));
            case ParticleOptions.Dust d -> {
                t.putInt("color", d.color());
                t.putFloat("scale", d.scale());
            }
            case ParticleOptions.DustTransition d -> {
                t.putInt("from_color", d.fromColor());
                t.putInt("to_color", d.toColor());
                t.putFloat("scale", d.scale());
            }
            case ParticleOptions.Trail tr -> {
                NbtList target = new NbtList(NbtIo.TAG_DOUBLE);
                target.add(tr.targetX()); target.add(tr.targetY()); target.add(tr.targetZ());
                t.putList("target", target);
                t.putInt("color", tr.color());
                t.putInt("duration", tr.duration());
            }
            case ParticleOptions.Color c -> t.putInt("color", c.argb());
            case ParticleOptions.Spell s -> {   // 기본값(-1, 1.0)이면 안 적는다(optionalFieldOf)
                if (s.color() != -1) t.putInt("color", s.color());
                if (s.power() != 1.0F) t.putFloat("power", s.power());
            }
            case ParticleOptions.Power w -> {
                if (w.power() != 1.0F) t.putFloat("power", w.power());
            }
            case ParticleOptions.Item i -> {
                NbtCompound item = new NbtCompound();
                item.putString("id", org.domi.furnace.server.item.ItemContext.name("minecraft:item", i.stack().itemId()));
                t.putCompound("item", item);
            }
            case ParticleOptions.SculkCharge s -> t.putFloat("roll", s.roll());
            case ParticleOptions.Shriek s -> t.putInt("delay", s.delay());
            case ParticleOptions.Vibration v -> {
                if (!v.entitySource()) {
                    NbtCompound dest = new NbtCompound();
                    dest.putString("type", "minecraft:block");
                    dest.putIntArray("pos", new int[] {v.x(), v.y(), v.z()});
                    t.putCompound("destination", dest);
                    t.putInt("arrival_in_ticks", v.arrivalTicks());
                }
            }
            case ParticleOptions.Simple s -> {}
        }
        return t;
    }
}
