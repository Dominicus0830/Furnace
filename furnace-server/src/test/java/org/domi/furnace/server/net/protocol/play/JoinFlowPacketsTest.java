// 접속 흐름 패킷(GameEvent) id·와이어 검증
package org.domi.furnace.server.net.protocol.play;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.junit.jupiter.api.Test;

class JoinFlowPacketsTest {

    @Test
    void gameEvent_writesByteAndFloat() {
        GameEvent p = new GameEvent(GameEvent.RAIN_LEVEL_CHANGE, 0.5f);
        assertEquals(PacketIds.PLAY_CLIENTBOUND_GAME_EVENT, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(7, buf.readByte());
        assertEquals(0.5f, buf.readFloat());
        assertFalse(buf.isReadable());
        buf.release();
    }

}
