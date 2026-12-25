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
            }
            case ParticleOptions.Color c -> t.putInt("color", c.argb());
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
            case ParticleOptions.Trail r -> {
                NbtList target = new NbtList(NbtIo.TAG_DOUBLE);
                target.add(r.x()); target.add(r.y()); target.add(r.z());
                t.putList("target", target);
                t.putInt("color", r.color());
            }
            case ParticleOptions.Simple s -> {}
        }
        return t;
    }
}
