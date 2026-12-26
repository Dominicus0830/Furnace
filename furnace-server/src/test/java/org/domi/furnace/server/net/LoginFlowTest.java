// 로그인 파이프라인 검증: 순서 위반·잘못된 이름·버전 불일치는 사유와 함께 거부, 같은 이름 재접속은 기존 세션을 킥
package org.domi.furnace.server.net;

import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LoginFlowTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private World world;

    private ByteBuf frame(int id, Consumer<ByteBuf> body) {
        ByteBuf b = Unpooled.buffer();
        Types.writeVarInt(b, id);
        if (body != null) body.accept(b);
        return b;
    }

    private EmbeddedChannel newConn() {
        if (sched == null) {
            sched = new FurnaceSchedulerImpl(50_000_000L, 1);
            BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
            world = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, 1, 16, 2, 2,
                    reg.directBits(), 7, org.domi.furnace.server.TestServers.ioPool());
            world.worldDir(tmp);
        }
        return new ConcurrentEmbeddedChannel(new ConnectionHandler("t", -1, sched, world, new EntityIdAllocator()));
    }

    private void handshake(EmbeddedChannel ch, int protocol, int next) {
        ch.writeInbound(frame(PacketIds.HANDSHAKE_SERVERBOUND_INTENTION, b -> { Types.writeVarInt(b, protocol); Types.writeString(b, "localhost");
            b.writeShort(25565); Types.writeVarInt(b, next); }));
    }

    private void loginStart(EmbeddedChannel ch, String name) {
        ch.writeInbound(frame(PacketIds.LOGIN_SERVERBOUND_HELLO, b -> { Types.writeString(b, name); b.writeBoolean(true); Types.writeUuid(b, new UUID(0, 0)); }));
    }

    private List<ByteBuf> drain(EmbeddedChannel ch) {
        ch.runPendingTasks();
        List<ByteBuf> out = new ArrayList<>();
        Object o;
        while ((o = ch.readOutbound()) != null) out.add((ByteBuf) o);
        return out;
    }

    @AfterEach
    void close() {
        if (sched != null) sched.close();
    }

    @Test
    void invalidName_isKickedWithReason() {
        EmbeddedChannel ch = newConn();
        handshake(ch, org.domi.furnace.api.GameVersion.PROTOCOL, 2);
        loginStart(ch, "Bad Name");
        List<ByteBuf> out = drain(ch);
        assertFalse(ch.isActive());
        assertFalse(out.isEmpty());
        ByteBuf b = out.get(0);
        assertEquals(PacketIds.LOGIN_CLIENTBOUND_LOGIN_DISCONNECT, Types.readVarInt(b), "Login Disconnect");
        String json = Types.readString(b, 262144);
        assertTrue(json.contains("username"), json);
    }

    @Test
    void wrongProtocolVersion_isKickedWithReason() {
        EmbeddedChannel ch = newConn();
        handshake(ch, 760, 2);
        List<ByteBuf> out = drain(ch);
        assertFalse(ch.isActive());
        ByteBuf b = out.get(0);
        assertEquals(PacketIds.LOGIN_CLIENTBOUND_LOGIN_DISCONNECT, Types.readVarInt(b));
        assertTrue(Types.readString(b, 262144).contains(org.domi.furnace.api.GameVersion.MINECRAFT));
    }

    @Test
    void statusPing_withOtherProtocolVersion_stillWorks() {
        EmbeddedChannel ch = newConn();
        handshake(ch, 760, 1);
        ch.writeInbound(frame(PacketIds.STATUS_SERVERBOUND_STATUS_REQUEST, null));
        assertTrue(ch.isActive());
        assertFalse(drain(ch).isEmpty());
    }

    @Test
    void statusMotd_withControlCharacters_producesValidJson() {
        String json = org.domi.furnace.server.net.protocol.status.StatusResponse.of("a\nb\t\u0001\"").json();
        assertFalse(json.chars().anyMatch(c -> c < 0x20), "제어문자가 JSON 문자열에 그대로 들어갔다: " + json);
    }

    private static int packetId(ByteBuf b) { return Types.readVarInt(b); }

    /** 이 판에는 설정 단계가 없다: 로그인 성공 바로 다음이 게임 시작(login)이고, 바닐라 placeNewPlayer 순서로 이어진다. */
    @Test
    void loginSuccessIsFollowedByPlayPacketsInVanillaOrder() {
        EmbeddedChannel ch = newConn();
        handshake(ch, org.domi.furnace.api.GameVersion.PROTOCOL, 2);
        loginStart(ch, "Tester");
        List<Integer> ids = new ArrayList<>();
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!ids.contains(PacketIds.PLAY_CLIENTBOUND_UPDATE_TAGS) && System.nanoTime() < deadline) for (ByteBuf b : drain(ch)) ids.add(packetId(b));
        assertEquals(PacketIds.LOGIN_CLIENTBOUND_GAME_PROFILE, ids.get(0));
        assertEquals(PacketIds.PLAY_CLIENTBOUND_LOGIN, ids.get(1));
        assertEquals(List.of(PacketIds.PLAY_CLIENTBOUND_UPDATE_ENABLED_FEATURES, PacketIds.PLAY_CLIENTBOUND_CUSTOM_PAYLOAD, PacketIds.PLAY_CLIENTBOUND_CHANGE_DIFFICULTY,
                PacketIds.PLAY_CLIENTBOUND_PLAYER_ABILITIES, PacketIds.PLAY_CLIENTBOUND_SET_CARRIED_ITEM, PacketIds.PLAY_CLIENTBOUND_UPDATE_TAGS), ids.subList(2, 8));
    }

    @Test
    void packetBeforeLoginStart_isRejected() {
        EmbeddedChannel ch = newConn();
        handshake(ch, org.domi.furnace.api.GameVersion.PROTOCOL, 2);
        ch.writeInbound(frame(PacketIds.LOGIN_SERVERBOUND_KEY, b -> { Types.writeVarInt(b, 0); Types.writeVarInt(b, 0); }));
        assertFalse(ch.isActive(), "로그인 시작 없이 열쇠를 보내면 연결을 닫아야 한다");
        assertEquals(0, world.onlinePlayers().size());
    }
}
