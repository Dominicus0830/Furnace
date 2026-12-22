// S→C 서버가 아는 데이터팩 목록. minecraft:core/1.21.1 하나를 선언해 무데이터 레지스트리 전송을 가능케 함.
package org.domi.furnace.server.net.protocol.configuration;

import org.domi.furnace.api.GameVersion;
import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.configuration.ClientboundSelectKnownPacks")
public record KnownPacksClientbound() implements Packet {

    public static final int ID = PacketIds.CONFIGURATION_CLIENTBOUND_SELECT_KNOWN_PACKS;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, 1);                 // pack count
        Types.writeString(buf, "minecraft");       // namespace
        Types.writeString(buf, "core");            // id
        Types.writeString(buf, GameVersion.MINECRAFT);          // version
    }

    /**
     * 클라이언트의 답(Serverbound Select Known Packs 본문)이 여기서 보낸 목록과 똑같은가 — 바닐라 SynchronizeRegistriesTask.handleResponse 는
     * 목록이 같을 때만 "아는 팩"으로 치고, 아니면 아무 팩도 모른다고 본다. 64개를 넘으면 바닐라 코덱처럼 디코드 오류다.
     */
    public static boolean matches(ByteBuf answer) {
        int n = Types.readVarInt(answer);
        if (n < 0 || n > MAX_ANSWER) throw new io.netty.handler.codec.DecoderException(n + " elements exceeded max size of: " + MAX_ANSWER);
        boolean same = n == 1;
        for (int i = 0; i < n; i++) {
            String namespace = Types.readString(answer, 32767), id = Types.readString(answer, 32767), version = Types.readString(answer, 32767);
            same &= namespace.equals("minecraft") && id.equals("core") && version.equals(GameVersion.MINECRAFT);
        }
        return same;
    }

    private static final int MAX_ANSWER = 64;
}
