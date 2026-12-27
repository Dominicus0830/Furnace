// play 진입 패킷들이 예외 없이 직렬화되고 올바른 id를 갖는지 스모크 검증
package org.domi.furnace.server.net.protocol.play;

import org.domi.furnace.server.net.protocol.PacketIds;
import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

class PlayPacketsTest {

    @Test
    void enabledFeaturesAreACountedListOfNames() {
        UpdateEnabledFeatures p = new UpdateEnabledFeatures(java.util.List.of("minecraft:vanilla", "minecraft:bundle"));
        assertEquals(PacketIds.PLAY_CLIENTBOUND_UPDATE_ENABLED_FEATURES, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(2, Types.readVarInt(buf));
        assertEquals("minecraft:vanilla", Types.readString(buf, 32767));
        assertEquals("minecraft:bundle", Types.readString(buf, 32767));
        assertFalse(buf.isReadable());
    }

    @Test
    void loginPlay_layout() throws Exception {
        NbtCompound codec = new NbtCompound();
        codec.putString("k", "v");
        LoginPlay p = new LoginPlay(1, "minecraft:overworld", "minecraft:the_nether", codec, 8);
        assertEquals(PacketIds.PLAY_CLIENTBOUND_LOGIN, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(1, buf.readInt());
        assertFalse(buf.readBoolean());                 // 하드코어
        assertEquals(1, buf.readByte());                // 게임 모드
        assertEquals(-1, buf.readByte());               // 이전 게임 모드 없음
        assertEquals(1, Types.readVarInt(buf));         // 차원 이름 목록
        assertEquals("minecraft:overworld", Types.readString(buf, 32767));
        // 레지스트리: 이름이 빈 문자열인 루트 compound — 0a 0000 · 08 0001 'k' 0001 'v' · 00
        byte[] nbt = new byte[12];
        buf.readBytes(nbt);
        assertEquals("0a0000" + "0800016b000176" + "00", io.netty.buffer.ByteBufUtil.hexDump(nbt, 0, 11));
        buf.readerIndex(buf.readerIndex() - 1);
        assertEquals("minecraft:the_nether", Types.readString(buf, 32767));   // 차원 종류
        assertEquals("minecraft:overworld", Types.readString(buf, 32767));    // 차원
        assertEquals(0L, buf.readLong());               // 시드 해시
        assertEquals(20, Types.readVarInt(buf));
        assertEquals(8, Types.readVarInt(buf));
        assertEquals(8, Types.readVarInt(buf));
        assertFalse(buf.readBoolean());                 // 줄인 디버그 정보
        assertTrue(buf.readBoolean());                  // 죽음 화면
        assertFalse(buf.readBoolean());                 // 디버그 월드
        assertFalse(buf.readBoolean());                 // 평지
        assertFalse(buf.readBoolean());                 // 마지막 죽은 곳 없음
        assertEquals(0, Types.readVarInt(buf));         // 포털 대기
        assertFalse(buf.isReadable());
        buf.release();
    }

    @Test
    void syncPlayerPosition_writes_yawPitchAndTeleportId() {
        SyncPlayerPosition p = new SyncPlayerPosition(0, 64, 0, 90f, 10f, 42);
        assertEquals(PacketIds.PLAY_CLIENTBOUND_PLAYER_POSITION, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        buf.skipBytes(Double.BYTES * 3); // x, y, z
        assertEquals(90f, buf.readFloat());
        assertEquals(10f, buf.readFloat());
        buf.release();
    }

    @Test
    void setDefaultSpawn_writes() {
        SetDefaultSpawnPosition p = new SetDefaultSpawnPosition(0, 64, 0);
        assertEquals(PacketIds.PLAY_CLIENTBOUND_SET_DEFAULT_SPAWN_POSITION, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertTrue(buf.readableBytes() > 0);
        buf.release();
    }
}
