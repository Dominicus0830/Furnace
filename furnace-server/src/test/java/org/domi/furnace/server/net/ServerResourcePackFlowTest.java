// server.properties 의 리소스 팩: 게임에 들어가면서 한 번 보낸다. 필수 팩 거절은 킥.
package org.domi.furnace.server.net;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.domi.furnace.server.config.ServerProperties;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerResourcePackFlowTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private World world;

    private static ByteBuf frame(int id, Consumer<ByteBuf> body) {
        ByteBuf b = Unpooled.buffer();
        Types.writeVarInt(b, id);
        if (body != null) body.accept(b);
        return b;
    }

    private EmbeddedChannel connect(ServerProperties.ResourcePackInfo pack) {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        world = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, 1, 16, 2, 2,
                reg.directBits(), 7, org.domi.furnace.server.TestServers.ioPool());
        world.worldDir(tmp);
        var login = ServerLoginContext.offline("t").resourcePack(pack);
        EmbeddedChannel ch = new ConcurrentEmbeddedChannel(new ConnectionHandler(login, -1, sched, world, new EntityIdAllocator()));
        ch.writeInbound(frame(PacketIds.HANDSHAKE_SERVERBOUND_INTENTION, b -> { Types.writeVarInt(b, org.domi.furnace.api.GameVersion.PROTOCOL); Types.writeString(b, "localhost"); b.writeShort(25565); Types.writeVarInt(b, 2); }));
        ch.writeInbound(frame(PacketIds.LOGIN_SERVERBOUND_HELLO, b -> { Types.writeString(b, "Tester"); b.writeBoolean(true); Types.writeUuid(b, new UUID(0, 0)); }));
        return ch;
    }

    /** 게임에 들어갈 때까지(명령 트리·위치 뒤의 PLAY_CLIENTBOUND_SERVER_DATA) 받은 패킷. */
    private static List<ByteBuf> join(EmbeddedChannel ch) {
        List<ByteBuf> out = new ArrayList<>();
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (System.nanoTime() < deadline) {
            for (ByteBuf b : drain(ch)) out.add(b);
            if (ids(out).contains(PacketIds.PLAY_CLIENTBOUND_INITIALIZE_BORDER)) return out;
        }
        return fail("게임에 들어가지 못했다: " + ids(out));
    }

    private static List<Integer> ids(List<ByteBuf> l) {
        return l.stream().map(b -> Types.readVarInt(b.duplicate())).toList();
    }

    private static List<ByteBuf> drain(EmbeddedChannel ch) {
        ch.runPendingTasks();
        List<ByteBuf> out = new ArrayList<>();
        Object o;
        while ((o = ch.readOutbound()) != null) out.add((ByteBuf) o);
        return out;
    }

    private static ServerProperties.ResourcePackInfo pack(boolean required) {
        return new ServerProperties.ResourcePackInfo(new UUID(1, 2), "https://example.invalid/p.zip", "", required, null);
    }

    private static void respond(EmbeddedChannel ch, int action) {
        ch.writeInbound(frame(PacketIds.PLAY_SERVERBOUND_RESOURCE_PACK, b -> Types.writeVarInt(b, action)));
    }

    @AfterEach
    void close() {
        if (sched != null) sched.close();
    }

    @Test
    void noPack_sendsNothing() {
        assertFalse(ids(join(connect(null))).contains(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK));
    }

    @Test
    void pack_isSentOnceOnJoin() {
        EmbeddedChannel ch = connect(pack(false));
        List<ByteBuf> out = join(ch);
        List<Integer> ids = ids(out);
        int at = ids.indexOf(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK);
        assertTrue(at > 0, "팩을 보낸다: " + ids);
        assertEquals(at, ids.lastIndexOf(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK));
        ByteBuf b = out.get(at);
        Types.readVarInt(b);
        assertEquals("https://example.invalid/p.zip", Types.readString(b, 32767));
        respond(ch, 3);
        respond(ch, 0);
        assertTrue(ch.isActive());
    }

    @Test
    void declinedRequiredPack_kicks() {
        EmbeddedChannel ch = connect(pack(true));
        join(ch);
        respond(ch, 1);   // DECLINED
        assertTrue(ids(drain(ch)).contains(PacketIds.PLAY_CLIENTBOUND_DISCONNECT));
        assertFalse(ch.isActive());
    }

    @Test
    void declinedOptionalPack_continues() {
        EmbeddedChannel ch = connect(pack(false));
        join(ch);
        respond(ch, 1);
        assertFalse(ids(drain(ch)).contains(PacketIds.PLAY_CLIENTBOUND_DISCONNECT));
        assertTrue(ch.isActive());
    }

    @Test
    void outOfRangeStatus_closesConnection() {
        EmbeddedChannel ch = connect(pack(false));
        join(ch);
        respond(ch, 99);
        assertFalse(ch.isActive());
    }
}
