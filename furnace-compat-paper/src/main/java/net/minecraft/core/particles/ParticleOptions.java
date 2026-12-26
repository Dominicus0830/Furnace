package net.minecraft.core.particles;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.network.FriendlyByteBuf;

/** 입자 한 개(종류 + 종류별 옵션, Mojang 이름 shim). Furnace 값과는 {@link org.domi.furnace.compat.nms.NmsParticles} 가 바꾼다. */
public interface ParticleOptions {

    ParticleType<?> getType();

    /** 종류 번호 뒤에 붙는 옵션을 쓴다. */
    void writeToNetwork(FriendlyByteBuf buf);

    /** 명령 글(종류 이름과 옵션). */
    String writeToString();

    /** 바닐라: 종류별 옵션을 명령 글·네트워크에서 읽는다. */
    @Deprecated
    interface Deserializer<T extends ParticleOptions> {

        T fromCommand(ParticleType<T> type, StringReader reader) throws CommandSyntaxException;

        T fromNetwork(ParticleType<T> type, FriendlyByteBuf buf);
    }
}
