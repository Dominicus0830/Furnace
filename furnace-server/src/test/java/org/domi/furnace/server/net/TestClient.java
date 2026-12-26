// 테스트용 최소 클라이언트: 오프라인 로그인 → 플레이 진입, 프레임 읽기/쓰기, 특정 패킷 기다리기.
package org.domi.furnace.server.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.DataInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;

public final class TestClient implements AutoCloseable {

    private final Socket socket;
    private final OutputStream out;
    private final DataInputStream in;
    public UUID uuid;

    private TestClient(Socket socket) throws Exception {
        this.socket = socket;
        this.out = socket.getOutputStream();
        this.in = new DataInputStream(socket.getInputStream());
    }

    /** 연결만 연다(핸드셰이크부터 시험이 직접 보낸다). */
    public static TestClient open(int port) throws Exception {
        Socket s = new Socket();
        s.connect(new InetSocketAddress("127.0.0.1", port), 2000);
        s.setSoTimeout(15000);
        return new TestClient(s);
    }

    /** 접속해 플레이 단계까지 들어간다(LoginPlay 를 받을 때까지 읽는다). */
    public static TestClient join(int port, String name) throws Exception {
        Socket s = new Socket();
        s.connect(new InetSocketAddress("127.0.0.1", port), 2000);
        s.setSoTimeout(15000);
        TestClient c = new TestClient(s);
        c.write(PacketIds.HANDSHAKE_SERVERBOUND_INTENTION, b -> { Types.writeVarInt(b, org.domi.furnace.api.GameVersion.PROTOCOL); Types.writeString(b, "localhost"); b.writeShort(25565); Types.writeVarInt(b, 2); });
        c.write(PacketIds.LOGIN_SERVERBOUND_HELLO, b -> { Types.writeString(b, name); b.writeBoolean(true); Types.writeUuid(b, new UUID(0, 0)); });
        ByteBuf success = c.await(PacketIds.LOGIN_CLIENTBOUND_GAME_PROFILE);
        c.uuid = Types.readUuid(success);
        c.await(PacketIds.PLAY_CLIENTBOUND_LOGIN);
        return c;
    }

    /** chat_command 본문(1.20.1): 명령, 시각, 소금, 서명한 인자(없음), 마지막으로 본 메시지(없음). */
    public static void writeCommand(ByteBuf b, String command) { writeCommand(b, command, System.currentTimeMillis()); }

    public static void writeCommand(ByteBuf b, String command, long time) {
        Types.writeString(b, command);
        b.writeLong(time);
        b.writeLong(0L);
        Types.writeVarInt(b, 0);
        Types.writeVarInt(b, 0);
        b.writeBytes(new byte[3]);
    }

    /**
     * 되돌아오는 것이 있는 요청(자동완성)을 보낸다 — 답은 {@link #awaitEcho}. 이 판의 게임 단계에는 핑이 없다. 답을 자동완성 스레드에서 바로 만들게
     * {@link #answerEchoes} 를 먼저 부른다(전역 스레드가 막혀 있어도 온다).
     */
    public void echo(int id) throws Exception {
        write(PacketIds.PLAY_SERVERBOUND_COMMAND_SUGGESTION, b -> { Types.writeVarInt(b, id); Types.writeString(b, "/"); });
    }

    public int awaitEcho() throws Exception {
        return Types.readVarInt(await(PacketIds.PLAY_CLIENTBOUND_COMMAND_SUGGESTIONS));
    }

    public static void answerEchoes(org.domi.furnace.server.ServerCore core, org.domi.furnace.api.plugin.FurnacePlugin plugin) {
        core.plugins().eventsImpl().subscribe(plugin, org.domi.furnace.api.event.server.AsyncTabCompleteEvent.class,
                e -> e.completions().add(new org.domi.furnace.api.event.server.AsyncTabCompleteEvent.Completion("x")));
    }

    /** 읽기 대기 한도(밀리초)를 바꾼다. 일부러 아무것도 안 오는 것을 확인할 때 짧게. */
    public void socketTimeout(int millis) throws Exception { socket.setSoTimeout(millis == 0 ? 15000 : millis); }

    public void write(int id, Consumer<ByteBuf> body) throws Exception {
        ByteBuf b = Unpooled.buffer();
        Types.writeVarInt(b, id);
        if (body != null) body.accept(b);
        ByteBuf f = Unpooled.buffer();
        Types.writeVarInt(f, b.readableBytes());
        f.writeBytes(b);
        byte[] bytes = new byte[f.readableBytes()];
        f.readBytes(bytes);
        synchronized (out) {
            out.write(bytes);
            out.flush();
        }
    }

    /** 다음 프레임(패킷 id 포함). */
    public ByteBuf read() throws Exception {
        int len = 0, shift = 0, b;
        do {
            b = in.readUnsignedByte();
            len |= (b & 0x7F) << shift;
            shift += 7;
        } while ((b & 0x80) != 0);
        byte[] data = new byte[len];
        in.readFully(data);
        return Unpooled.wrappedBuffer(data);
    }

    /**
     * millis 안에 프레임이 시작되지 않으면 null. 기다림은 첫 바이트에만 걸어 프레임 중간에서 끊겨 스트림이 어긋나는 일이 없다
     * (일단 시작한 프레임은 평소 한도로 끝까지 읽는다).
     */
    public ByteBuf poll(int millis) throws Exception {
        int first;
        socket.setSoTimeout(millis);
        try {
            first = in.readUnsignedByte();
        } catch (java.net.SocketTimeoutException e) {
            return null;
        } finally {
            socket.setSoTimeout(15000);
        }
        int len = first & 0x7F, shift = 7, b = first;
        while ((b & 0x80) != 0) {
            b = in.readUnsignedByte();
            len |= (b & 0x7F) << shift;
            shift += 7;
        }
        byte[] data = new byte[len];
        in.readFully(data);
        return Unpooled.wrappedBuffer(data);
    }

    /** id 인 패킷을 받을 때까지 읽고, id 를 읽은 뒤의 본문을 돌려준다. */
    public ByteBuf await(int id) throws Exception { return await(id, b -> true); }

    public ByteBuf await(int id, Predicate<ByteBuf> match) throws Exception {
        while (true) {
            ByteBuf f = read();
            if (Types.readVarInt(f) != id) continue;
            ByteBuf view = f.slice();
            if (match.test(view.duplicate())) return view;
        }
    }

    @Override
    public void close() throws Exception { socket.close(); }
}
