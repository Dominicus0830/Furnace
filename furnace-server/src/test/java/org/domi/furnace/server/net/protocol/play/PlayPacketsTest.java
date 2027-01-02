// play 진입 패킷들이 예외 없이 직렬화되고 올바른 id를 갖는지 스모크 검증
package org.domi.furnace.server.net.protocol.play;

import static org.junit.jupiter.api.Assertions.*;
import org.domi.furnace.server.net.io.Types;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class PlayPacketsTest {

    @Test
    void loginPlay_writesWithoutError() {
        LoginPlay p = new LoginPlay(1, "minecraft:overworld", 0, 8);
        assertEquals(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_LOGIN, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertTrue(buf.readableBytes() > 0);
        buf.release();
    }

    @Test
    void syncPlayerPosition_writes_yawPitchAndTeleportId() {
        SyncPlayerPosition p = new SyncPlayerPosition(0, 64, 0, 90f, 10f, 42);
        assertEquals(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_PLAYER_POSITION, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(42, Types.readVarInt(buf));
        buf.skipBytes(Double.BYTES * 6); // 위치·속도
        assertEquals(90f, buf.readFloat());
        assertEquals(10f, buf.readFloat());
        buf.release();
    }

    @Test
    void setDefaultSpawn_writes() {
        SetDefaultSpawnPosition p = new SetDefaultSpawnPosition("minecraft:overworld", 1, 64, -3, 90f, 10f);
        assertEquals(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_SET_DEFAULT_SPAWN_POSITION, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals("minecraft:overworld", org.domi.furnace.server.net.io.Types.readString(buf, 32767));
        assertArrayEquals(new int[] {1, 64, -3}, org.domi.furnace.server.net.io.Types.readBlockPos(buf));
        assertEquals(90f, buf.readFloat());
        assertEquals(10f, buf.readFloat());
        assertEquals(0, buf.readableBytes());
        buf.release();
    }
}
