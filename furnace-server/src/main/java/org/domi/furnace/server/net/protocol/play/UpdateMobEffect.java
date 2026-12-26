// 효과 걸림/갱신(clientbound update_mob_effect 0x76): 엔티티, 효과 번호, 증폭, 지속시간, 플래그(1 환경 2 입자 4 아이콘), 어둠 효과의 진행 값(FactorData NBT, 없으면 null).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtWriter;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

/** @param factorData 어둠 효과의 진행 값(MobEffectInstance.FactorData), 없으면 null */
@VanillaPort("net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket")
public record UpdateMobEffect(int entityId, int effectId, int amplifier, int duration, byte flags, NbtCompound factorData) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_UPDATE_MOB_EFFECT;

    public static UpdateMobEffect of(int entityId, MobEffectInstance e) {
        int f = (e.ambient() ? 1 : 0) | (e.visible() ? 2 : 0) | (e.showIcon() ? 4 : 0);
        return new UpdateMobEffect(entityId, e.effect().registryId(), e.amplifier(), e.duration(), (byte) f, null);
    }

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, entityId);
        Types.writeVarInt(buf, effectId);
        buf.writeByte(amplifier);
        Types.writeVarInt(buf, duration);
        buf.writeByte(flags);
        buf.writeBoolean(factorData != null);
        if (factorData != null) new NbtWriter(buf).writeCompound(factorData);
    }
}
