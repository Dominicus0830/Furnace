// Clientbound Known Packs 패킷이 minecraft:core/1.21.1 팩 1개를 정확히 직렬화하는지 검증
package org.domi.furnace.server.net.protocol.configuration;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.domi.furnace.server.net.io.Types;
import org.junit.jupiter.api.Test;

class KnownPacksClientboundTest {

    @Test
    void writes_singleCorePack() {
        KnownPacksClientbound p = new KnownPacksClientbound();
        assertEquals(0x0E, p.id());

        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(1, Types.readVarInt(buf));            // pack count
        assertEquals("minecraft", Types.readString(buf, 256)); // namespace
        assertEquals("core", Types.readString(buf, 256));      // id
        assertEquals(org.domi.furnace.api.GameVersion.MINECRAFT, Types.readString(buf, 256));    // version
        assertFalse(buf.isReadable());
        buf.release();
    }

    private static boolean matches(String... parts) {
        ByteBuf buf = Unpooled.buffer();
        Types.writeVarInt(buf, parts.length / 3);
        for (String s : parts) Types.writeString(buf, s);
        return KnownPacksClientbound.matches(buf);
    }

    /** 바닐라 SynchronizeRegistriesTask.handleResponse: 보낸 목록과 똑같은 답만 "안다"로 친다. */
    @Test
    void onlyTheSameListCounts() {
        assertTrue(matches("minecraft", "core", org.domi.furnace.api.GameVersion.MINECRAFT));
        assertFalse(matches());
        assertFalse(matches("minecraft", "core", "1.21.1"));
        assertFalse(matches("minecraft", "core", org.domi.furnace.api.GameVersion.MINECRAFT, "x", "y", "1"));
        ByteBuf many = Unpooled.buffer();
        Types.writeVarInt(many, 65);
        assertThrows(io.netty.handler.codec.DecoderException.class, () -> KnownPacksClientbound.matches(many));
    }
}
