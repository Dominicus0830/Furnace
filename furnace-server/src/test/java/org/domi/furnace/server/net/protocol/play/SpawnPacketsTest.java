// 스폰/디스폰 패킷 id·와이어 검증
package org.domi.furnace.server.net.protocol.play;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.junit.jupiter.api.Test;

class SpawnPacketsTest {

    @Test
    void playerInfoUpdate_addPlayer() {
        UUID id = UUID.randomUUID();
        PlayerInfoUpdate p = new PlayerInfoUpdate(id, "Dom");
        assertEquals(PacketIds.PLAY_CLIENTBOUND_PLAYER_INFO_UPDATE, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        // 바닐라 createPlayerInitializing: add_player|initialize_chat|update_game_mode|update_listed|update_latency|update_display_name
        assertEquals(0b111111, buf.readByte());
        assertEquals(1, Types.readVarInt(buf));     // count
        assertEquals(id, Types.readUuid(buf));
        assertEquals("Dom", Types.readString(buf, 16));
        assertEquals(0, Types.readVarInt(buf));     // props
        assertEquals(0, buf.readByte());            // 채팅 세션 없음
        assertEquals(PlayerInfoUpdate.DEFAULT_GAME_MODE, Types.readVarInt(buf));
        assertEquals(1, buf.readByte());            // listed = true
        assertEquals(0, Types.readVarInt(buf));     // latency
        assertEquals(0, buf.readByte());            // display name 없음
        assertEquals(0, buf.readableBytes());
        buf.release();
    }

    @Test
    void playerInfoUpdate_batchesMultipleEntries() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        PlayerInfoUpdate p = new PlayerInfoUpdate(java.util.List.of(
                new PlayerInfoUpdate.Entry(a, "A", 1, 5), new PlayerInfoUpdate.Entry(b, "B", 1, 7)));
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        buf.readByte();
        assertEquals(2, Types.readVarInt(buf));
        buf.release();
    }

    @Test
    void playerInfoLatency_onlyLatencyAction() {
        UUID a = UUID.randomUUID();
        PlayerInfoLatency p = new PlayerInfoLatency(java.util.List.of(new PlayerInfoLatency.Entry(a, 42)));
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(1 << 4, buf.readByte());
        assertEquals(1, Types.readVarInt(buf));
        assertEquals(a, Types.readUuid(buf));
        assertEquals(42, Types.readVarInt(buf));
        buf.release();
    }

    @Test
    void addPlayer_layout() {
        UUID id = UUID.randomUUID();
        AddPlayer p = new AddPlayer(5, id, 1.0, -60.0, 2.0, 90f, 45f);
        assertEquals(PacketIds.PLAY_CLIENTBOUND_ADD_PLAYER, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(5, Types.readVarInt(buf));     // entityId
        assertEquals(id, Types.readUuid(buf));
        assertEquals(1.0, buf.readDouble());
        assertEquals(-60.0, buf.readDouble());
        assertEquals(2.0, buf.readDouble());
        assertEquals(64, buf.readByte(), "yaw 90도 = 64/256");
        assertEquals(32, buf.readByte(), "pitch 45도 = 32/256");
        assertFalse(buf.isReadable());
        buf.release();
    }

    @Test
    void removeEntities_writesIds() {
        RemoveEntities p = new RemoveEntities(java.util.List.of(5, 9));
        assertEquals(PacketIds.PLAY_CLIENTBOUND_REMOVE_ENTITIES, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(2, Types.readVarInt(buf));
        assertEquals(5, Types.readVarInt(buf));
        assertEquals(9, Types.readVarInt(buf));
        buf.release();
    }

    @Test
    void playerInfoRemove_listsUuids() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        PlayerInfoRemove p = new PlayerInfoRemove(java.util.List.of(a, b));
        assertEquals(PacketIds.PLAY_CLIENTBOUND_PLAYER_INFO_REMOVE, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(2, Types.readVarInt(buf));    // count
        assertEquals(a, Types.readUuid(buf));
        assertEquals(b, Types.readUuid(buf));
        assertFalse(buf.isReadable());
        buf.release();
    }
}
