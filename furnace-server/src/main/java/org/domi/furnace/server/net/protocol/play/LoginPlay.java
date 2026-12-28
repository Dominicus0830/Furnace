// S→C play 진입 패킷 — 바닐라 PlayerList.placeNewPlayer 가 채우는 값들.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtWriter;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

/**
 * @param levels        서버의 모든 차원 이름(바닐라 levelKeys: overworld, the_nether, the_end)
 * @param registryCodec 동기화 레지스트리 전부(RegistrySet.networkCodec)
 * @param dimensionType 차원 타입 이름(레지스트리 id)
 * @param viewDistance  서버 view-distance(클라 렌더 거리 상한)
 * @param hashedSeed    BiomeManager.obfuscateSeed(시드) — 클라 바이옴 블렌딩용
 */
@VanillaPort("net.minecraft.network.protocol.game.ClientboundLoginPacket")
public record LoginPlay(int entityId, boolean hardcore, int gameMode, int previousGameMode, List<String> levels, NbtCompound registryCodec,
                        String dimensionType, String dimensionName, long hashedSeed, int maxPlayers, int viewDistance,
                        int simulationDistance, boolean reducedDebugInfo, boolean showDeathScreen,
                        boolean debug, boolean flat, String lastDeathDimension, int[] lastDeath, int portalCooldown) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_LOGIN;

    /** 예전 호출부(테스트)용: 기본값으로 채운다. */
    public LoginPlay(int entityId, String dimensionName, String dimensionType, NbtCompound registryCodec, int viewDistance) {
        this(entityId, false, 1, -1, List.of(dimensionName), registryCodec, dimensionType, dimensionName, 0L,
                20, viewDistance, viewDistance, false, true, false, false, null, null, 0);
    }

    /** BiomeManager.obfuscateSeed: SHA-256(시드, little-endian long) 앞 8바이트를 little-endian long 으로. */
    public static long obfuscateSeed(long seed) {
        return org.domi.furnace.server.world.BiomeZoom.obfuscateSeed(seed);
    }

    @Override
    public int id() {
        return ID;
    }

    private record CodecBytes(NbtCompound codec, byte[] bytes) {}

    /** 마지막으로 쓴 레지스트리 NBT 의 바이트. 접속하는 모두에게 같은 객체를 보내므로(RegistrySet.networkCodec, 만든 뒤 바뀌지 않는다) 한 번만 만든다. */
    private static volatile CodecBytes lastCodec;

    private static byte[] codecBytes(NbtCompound codec) {
        CodecBytes last = lastCodec;
        if (last != null && last.codec == codec) return last.bytes;
        ByteBuf out = io.netty.buffer.Unpooled.buffer(64 * 1024);
        new NbtWriter(out).writeCompound(codec);
        byte[] bytes = new byte[out.readableBytes()];
        out.readBytes(bytes);
        lastCodec = new CodecBytes(codec, bytes);
        return bytes;
    }

    @Override
    public void write(ByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeBoolean(hardcore);
        buf.writeByte(gameMode);
        buf.writeByte(previousGameMode);
        Types.writeVarInt(buf, levels.size());
        for (String l : levels) Types.writeString(buf, l);
        buf.writeBytes(codecBytes(registryCodec));
        Types.writeString(buf, dimensionType);
        Types.writeString(buf, dimensionName);
        buf.writeLong(hashedSeed);
        Types.writeVarInt(buf, maxPlayers);
        Types.writeVarInt(buf, viewDistance);
        Types.writeVarInt(buf, simulationDistance);
        buf.writeBoolean(reducedDebugInfo);
        buf.writeBoolean(showDeathScreen);
        buf.writeBoolean(debug);         // is debug (월드 생성기가 minecraft:debug)
        buf.writeBoolean(flat);
        buf.writeBoolean(lastDeath != null);   // 마지막 사망 위치(나침반 recovery_compass)
        if (lastDeath != null) {
            Types.writeString(buf, lastDeathDimension);
            buf.writeLong(Respawn.packBlockPos(lastDeath[0], lastDeath[1], lastDeath[2]));
        }
        Types.writeVarInt(buf, portalCooldown);
    }
}
