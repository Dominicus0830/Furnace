package org.domi.furnace.compat.shimgen.o3;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.EventLoop;
import io.papermc.paper.network.ChannelInitializeListenerHolder;
import java.io.DataInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketDecoder;
import net.minecraft.network.PacketEncoder;
import net.minecraft.network.VarInt;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.WirePackets;
import org.domi.furnace.test.FurnaceTestServer;

/** {@link LoginStageShellTest} 의 shim 쪽. ProtocolLib 이 하는 그대로(새 접속 통로에 처리기를 달고 {@code Connection.channel} 을 프록시로 바꾼다) 하는 흉내로 본다. */
public final class LoginStageProbe {

    private LoginStageProbe() {}

    private static final List<String> FAILURES = new ArrayList<>();

    private static void same(Object want, Object got, String what) {
        if (!want.equals(got)) FAILURES.add(what + ": expected " + want + " but got " + got);
    }

    /** 패킷 하나를 보고 넘길 것을 돌려준다(null 이면 버린다). */
    private static final class Library {
        /** "단계 방향 클래스". */
        final List<String> seen = new CopyOnWriteArrayList<>();
        volatile BiFunction<Connection, Packet<?>, Packet<?>> hook = (c, p) -> p;
        volatile Connection last;

        void onNewChannel(Channel ch) {
            ch.pipeline().addLast("lib_inject", new ChannelInboundHandlerAdapter() {
                @Override
                public void channelActive(ChannelHandlerContext ctx) {
                    ctx.pipeline().remove(this);
                    try {
                        inject(ctx.channel());
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                    ctx.fireChannelActive();
                }
            });
        }

        private void inject(Channel ch) throws ReflectiveOperationException {
            Connection c = (Connection) ch.pipeline().get("packet_handler");
            last = c;
            EventLoop real = ch.eventLoop();
            EventLoop loop = (EventLoop) Proxy.newProxyInstance(EventLoop.class.getClassLoader(), new Class<?>[] {EventLoop.class}, (p, m, a) -> {
                if (m.getName().equals("execute") && a.length == 1) {
                    Field f = packetField(a[0].getClass());
                    if (f != null) {
                        Packet<?> was = (Packet<?>) f.get(a[0]), now = see(c, "S>C", was);
                        if (now == null) return null;
                        f.set(a[0], now);
                    }
                }
                return m.invoke(real, a);
            });
            c.channel = (Channel) Proxy.newProxyInstance(Channel.class.getClassLoader(), new Class<?>[] {Channel.class},
                    (p, m, a) -> m.getName().equals("eventLoop") ? loop : m.invoke(ch, a));
            ch.pipeline().addAfter("decoder", "lib_in", new ChannelInboundHandlerAdapter() {
                @Override
                public void channelRead(ChannelHandlerContext ctx, Object msg) {
                    Object out = msg instanceof Packet<?> p ? see(c, "C>S", p) : msg;
                    if (out != null) ctx.fireChannelRead(out);
                }
            });
        }

        private static Field packetField(Class<?> action) {
            for (Field f : action.getDeclaredFields()) {
                if (!Packet.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                return f;
            }
            return null;
        }

        private Packet<?> see(Connection c, String way, Packet<?> p) {
            if (p == null) return null;
            var pipe = c.compatVirtual().pipeline();
            var info = way.equals("S>C") ? ((PacketEncoder<?>) pipe.get("encoder")).protocolInfoForCompat() : ((PacketDecoder<?>) pipe.get("decoder")).protocolInfoForCompat();
            seen.add(info.id() + " " + way + " " + p.getClass().getSimpleName());
            return hook.apply(c, p);
        }
    }

    /** 바닐라 클라이언트가 하는 만큼만 하는 소켓. 압축을 안다. */
    private static final class Client implements AutoCloseable {
        final Socket socket;
        final DataInputStream in;
        boolean compressed;
        final List<byte[]> got = new ArrayList<>();

        Client(int port, int intent) throws IOException {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(10_000);
            in = new DataInputStream(socket.getInputStream());
            send(0, b -> {
                VarInt.write(b, org.domi.furnace.api.GameVersion.PROTOCOL);
                utf(b, "localhost");
                b.writeShort(25565);
                VarInt.write(b, intent);
            });
        }

        void send(int id, Consumer<ByteBuf> body) throws IOException {
            ByteBuf b = Unpooled.buffer(), f = Unpooled.buffer();
            if (compressed) VarInt.write(b, 0);
            VarInt.write(b, id);
            body.accept(b);
            VarInt.write(f, b.readableBytes());
            f.writeBytes(b);
            socket.getOutputStream().write(ByteBufUtil.getBytes(f));
        }

        void hello(String name) throws IOException {
            send(0, b -> {
                utf(b, name);
                b.writeLong(0).writeLong(0);
            });
        }

        private int varInt() throws IOException {
            int v = 0;
            for (int i = 0; ; i += 7) {
                byte b = in.readByte();
                v |= (b & 0x7F) << i;
                if (b >= 0) return v;
            }
        }

        /** 다음 패킷([번호][본문]). 끊겼으면 null. */
        byte[] next() throws IOException {
            byte[] f;
            try {
                f = new byte[varInt()];
                in.readFully(f);
            } catch (java.io.EOFException | java.net.SocketException closed) {
                return null;
            }
            if (compressed) {
                ByteBuf b = Unpooled.wrappedBuffer(f);
                int size = VarInt.read(b);
                f = ByteBufUtil.getBytes(b);
                if (size > 0) f = new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(f)).readAllBytes();
            }
            got.add(f);
            return f;
        }

        /** 로그인 성공까지. 그 앞에 끊기면 null. */
        byte[] success() throws IOException {
            for (byte[] f; (f = next()) != null; ) {
                if (f[0] == 3) compressed = true;
                else return f;
            }
            return null;
        }

        /** 로그인 확인 → 설정 단계 → 첫 play 패킷(login)까지. */
        void enter() throws IOException {
            send(3, b -> { });
            send(7, b -> VarInt.write(b, 0));
            for (byte[] f; ; ) {
                f = next();
                if (f == null) throw new IOException("closed while configuring");
                if (f[0] == 3) break;
            }
            send(3, b -> { });
            next();
        }

        @Override
        public void close() throws IOException { socket.close(); }
    }

    private static void utf(ByteBuf b, String s) {
        byte[] u = s.getBytes(StandardCharsets.UTF_8);
        VarInt.write(b, u.length);
        b.writeBytes(u);
    }

    private static boolean has(byte[] f, String text) { return f != null && new String(f, StandardCharsets.UTF_8).contains(text); }

    private static void scenario(String name, Callable<Void> body) {
        try {
            body.call();
        } catch (Throwable t) {
            StackTraceElement[] at = t.getStackTrace();
            FAILURES.add(name + ": " + t + " @" + Arrays.stream(at).filter(e -> e.getClassName().contains("LoginStageProbe")).findFirst().orElse(null));
        }
    }

    private static List<Class<?>> everyClass() throws ClassNotFoundException {
        List<Class<?>> out = new ArrayList<>();
        for (var d : PacketSchema.current().packets()) out.add(Class.forName(d.binaryName(), false, LoginStageProbe.class.getClassLoader()));
        return out;
    }

    /** 실패 글 목록. 비었으면 통과. */
    public static List<String> run() throws Exception {
        var jar = org.domi.furnace.compat.paper.fixtures.Jars.bukkit(java.nio.file.Files.createTempDirectory("login-stage").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, org.domi.furnace.compat.paper.fixtures.OrderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).pluginJar(jar).start()) {
            org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            server.tick(1);
            // 시험 서버의 문은 압축을 쓰지 않는다 — 같은 월드에 압축을 쓰는 문을 하나 더 연다(운영 서버 기본값)
            var core = server.internals();
            var login = new org.domi.furnace.server.net.ServerLoginContext(false, false, false, true, false, false, false, 20, "Furnace test",
                    null, null, core.lists(), null, null).core(core);
            var world = (org.domi.furnace.server.world.World) field(server, "world");
            var network = new org.domi.furnace.server.net.NetworkServer(0, 256, login, (org.domi.furnace.server.sched.FurnaceSchedulerImpl) field(server, "scheduler"),
                    world, world.entityIds()).bindHost("127.0.0.1");
            int port = network.start();
            try {
                scenarios(server, port);
            } finally {
                network.stop();
            }
        }
        return FAILURES;
    }

    private static Object field(Object of, String name) throws ReflectiveOperationException {
        Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(of);
    }

    @SuppressWarnings("unchecked")
    private static void scenarios(FurnaceTestServer server, int port) throws Exception {
        // 끼어든 것이 없을 때 클라이언트가 받는 것 — 아래에서 라이브러리가 모든 종류를 볼 때와 한 바이트도 다르지 않아야 한다
        List<byte[]> plain;
        try (Client c = new Client(port, 2)) {
            c.hello("Same");
            c.success();
            c.enter();
            plain = c.got;
        }
        server.tick(5);
        Library lib = new Library();
        // 라이브러리처럼 서버의 접속 받는 자리에서 채널을 찾고, 그 이벤트 루프에 일을 올려 처리기를 단다
        Object acceptor = net.minecraft.server.MinecraftServer.getServer().getConnection();
        Channel listening = ((List<io.netty.channel.ChannelFuture>) field(acceptor, "channels")).get(0).channel();
        Connection.compatCoverHandlersOf(LoginStageProbe.class.getClassLoader());
        WirePackets.listen(everyClass());
        listening.eventLoop().execute(() -> listening.pipeline().addFirst("lib", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) {
                lib.onNewChannel((Channel) msg);
                ctx.fireChannelRead(msg);
            }
        }));
        try {
            scenario("status", () -> { status(port, lib); return null; });
            scenario("join", () -> { join(port, lib, plain); return null; });
            server.tick(5);
            scenario("change, cancel, inject", () -> { login(port, lib); return null; });
            scenario("brand", () -> { brand(port, lib); return null; });
            scenario("bad packets", () -> { bad(port, lib); return null; });
        } finally {
            listening.pipeline().remove("lib");
            WirePackets.listen(List.of());
            Connection.compatCoverHandlersOf(null);
        }
        scenario("netty handler", () -> { nettyHandler(port); return null; });
        // packetevents 처럼 PlayerLoginEvent 에서 접속의 채널을 찾는다 — 열릴 때 끼어든 플러그인이 없는 접속과 있는 접속
        scenario("login event", () -> { loginEvent(server, port, "Plain"); return null; });
        var key = net.kyori.adventure.key.Key.key("test", "login_event");
        ChannelInitializeListenerHolder.addListener(key, ch -> ch.pipeline().addBefore("packet_handler", "early", new ChannelDuplexHandler()));
        try {
            scenario("login event of an intercepted connection", () -> { loginEvent(server, port, "Hooked"); return null; });
        } finally {
            ChannelInitializeListenerHolder.removeListener(key);
        }
    }

    private static void reset(Library lib) {
        lib.seen.clear();
        lib.hook = (c, p) -> p;
    }

    private static void status(int port, Library lib) throws Exception {
        reset(lib);
        lib.hook = (c, p) -> {
            if (!(p instanceof ClientboundStatusResponsePacket r)) return p;
            var s = r.status();
            return new ClientboundStatusResponsePacket(new net.minecraft.network.protocol.status.ServerStatus(Component.literal("changed by a listener"), s.players(), s.version(),
                    s.favicon(), s.enforcesSecureChat()));
        };
        try (Client c = new Client(port, 1)) {
            c.send(0, b -> { });
            same(true, has(c.next(), "changed by a listener"), "status response changed by a listener");
            c.send(1, b -> b.writeLong(42));
            byte[] pong = c.next();
            same(42L, Unpooled.wrappedBuffer(pong, 1, 8).readLong(), "pong");
            same(true, c.next() == null, "closed after the pong");
        }
        same(List.of("HANDSHAKING C>S ClientIntentionPacket", "STATUS C>S ServerboundStatusRequestPacket", "STATUS S>C ClientboundStatusResponsePacket",
                "STATUS C>S ServerboundPingRequestPacket", "STATUS S>C ClientboundPongResponsePacket"), List.copyOf(lib.seen), "status stage");
    }

    private static void join(int port, Library lib, List<byte[]> plain) throws Exception {
        reset(lib);
        try (Client c = new Client(port, 2)) {
            c.hello("Same");
            c.success();
            c.enter();
            same(plain.size(), c.got.size(), "packets the client got");
            for (int i = 0; i < Math.min(plain.size(), c.got.size()) - 1; i++) {   // 마지막(play login)에는 엔티티 번호가 있다
                if (!Arrays.equals(plain.get(i), c.got.get(i))) FAILURES.add("packet " + i + " (id " + plain.get(i)[0] + ") differs although nobody changed it");
            }
        }
        List<String> seen = lib.seen.stream().distinct().filter(s -> !s.startsWith("PLAY")).toList();
        same(List.of("HANDSHAKING C>S ClientIntentionPacket", "LOGIN C>S ServerboundHelloPacket", "LOGIN S>C ClientboundLoginCompressionPacket",
                "LOGIN S>C ClientboundLoginFinishedPacket", "LOGIN C>S ServerboundLoginAcknowledgedPacket"), seen.subList(0, Math.min(5, seen.size())), "login stage");
        same(java.util.Set.of("CONFIGURATION S>C ClientboundCustomPayloadPacket", "CONFIGURATION S>C ClientboundUpdateEnabledFeaturesPacket",
                "CONFIGURATION S>C ClientboundSelectKnownPacks", "CONFIGURATION C>S ServerboundSelectKnownPacks", "CONFIGURATION S>C ClientboundRegistryDataPacket",
                "CONFIGURATION S>C ClientboundUpdateTagsPacket", "CONFIGURATION S>C ClientboundFinishConfigurationPacket",
                "CONFIGURATION C>S ServerboundFinishConfigurationPacket"), java.util.Set.copyOf(seen.subList(Math.min(5, seen.size()), seen.size())), "configuration stage");
    }

    private static void login(int port, Library lib) throws Exception {
        reset(lib);
        lib.hook = (c, p) -> p instanceof ServerboundHelloPacket h ? new ServerboundHelloPacket("Renamed", h.profileId()) : p;
        try (Client c = new Client(port, 2)) {
            c.hello("Original");
            same(true, has(c.success(), "Renamed"), "login name changed by a listener");
        }
        // 리스너가 로그인 시작을 붙잡아 두었다가 나중에 다른 스레드에서 넣는다(계정 확인 플러그인의 방법)
        reset(lib);
        var held = new java.util.concurrent.atomic.AtomicReference<Packet<?>>();
        lib.hook = (c, p) -> {
            if (!(p instanceof ServerboundHelloPacket) || held.get() != null) return p;
            held.set(p);
            return null;
        };
        try (Client c = new Client(port, 2)) {
            c.hello("Held");
            c.socket.setSoTimeout(300);
            try {
                c.next();
                FAILURES.add("a cancelled login start was answered");
            } catch (java.net.SocketTimeoutException expected) {
                // 버려졌다
            }
            c.socket.setSoTimeout(10_000);
            lib.last.read(null, held.get());
            same(true, has(c.success(), "Held"), "login start fed in later");
        }
        // 압축 알림을 버리면 압축하지 않는다(바닐라는 그 패킷이 나간 뒤에 켠다)
        reset(lib);
        lib.hook = (c, p) -> p instanceof net.minecraft.network.protocol.login.ClientboundLoginCompressionPacket ? null : p;
        try (Client c = new Client(port, 2)) {
            c.hello("NoZip");
            same(true, has(c.success(), "NoZip"), "login success without compression");
            same(false, c.compressed, "compression was announced");
        }
        // 플러그인이 로그인 단계에 끊기 글을 보내고 끊는다
        reset(lib);
        lib.hook = (c, p) -> {
            if (!(p instanceof ServerboundHelloPacket)) return p;
            c.send(new ClientboundLoginDisconnectPacket(Component.literal("not on the list")));
            c.disconnect(Component.literal("not on the list"));
            return null;
        };
        try (Client c = new Client(port, 2)) {
            c.hello("Kicked");
            same(true, has(c.next(), "not on the list"), "login disconnect sent by a plugin");
            same(true, c.next() == null, "closed");
        }
        // 리스너가 던지면 원래 패킷으로 이어 간다(게임 중과 같다)
        reset(lib);
        lib.hook = (c, p) -> {
            if (p instanceof ServerboundHelloPacket || p instanceof net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket) throw new IllegalStateException("listener bug");
            return p;
        };
        try (Client c = new Client(port, 2)) {
            c.hello("Thrower");
            same(true, has(c.success(), "Thrower"), "login goes on after a listener error");
        }
    }

    /** 설정 단계: 서버 이름표는 바닐라처럼 값(BrandPayload)으로 보이고 바꿀 수 있다. */
    private static void brand(int port, Library lib) throws Exception {
        reset(lib);
        List<String> was = new CopyOnWriteArrayList<>();
        // BrandPayload 는 전체 껍데기에만 있다
        var make = Class.forName("net.minecraft.network.protocol.common.custom.BrandPayload").getConstructor(String.class);
        var changed = (net.minecraft.network.protocol.common.custom.CustomPacketPayload) make.newInstance("changed brand");
        lib.hook = (c, p) -> {
            if (!(p instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket m) || m.payload().getClass() != make.getDeclaringClass()) return p;
            was.add(String.valueOf(m.payload()));
            return new net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket(changed);
        };
        try (Client c = new Client(port, 2)) {
            c.hello("Brand");
            c.success();
            c.enter();
            same(1, was.size(), "brand payloads seen while configuring");
            same(true, c.got.stream().anyMatch(f -> has(f, "changed brand")), "brand changed by a listener");
        }
    }

    private static void bad(int port, Library lib) throws Exception {
        // 뒤에 남는 바이트 — 리스너를 건너뛰어 서버에 닿지 않고 끊긴다
        reset(lib);
        try (Client c = new Client(port, 2)) {
            c.send(0, b -> {
                utf(b, "Extra");
                b.writeLong(0).writeLong(0).writeLong(7);
            });
            byte[] f = c.next();
            same(true, f != null && f[0] == 0 && has(f, "Internal Exception"), "a login start with extra bytes ends the connection");
            same(true, c.next() == null, "closed");
        }
        same(List.of("HANDSHAKING C>S ClientIntentionPacket"), lib.seen.stream().filter(s -> s.contains("C>S")).toList(), "a bad packet is not shown");
        // 쏟아지는 패킷은 속도 제한이 리스너보다 먼저 막는다
        reset(lib);
        lib.hook = (c, p) -> p instanceof ServerboundHelloPacket ? null : p;
        try (Client c = new Client(port, 2)) {
            try {
                for (int i = 0; i < 3000; i++) c.hello("Flood");
            } catch (IOException closed) {
                // 보내는 도중 끊겼다
            }
            try {
                while (c.next() != null) { }
            } catch (IOException closed) {
                // 끊겼다
            }
        }
        long shown = lib.seen.stream().filter(s -> s.contains("ServerboundHelloPacket")).count();
        if (shown < 300 || shown > 800) FAILURES.add("listeners saw " + shown + " of 3000 flooded packets (the limit is 400 at once, 200 a second)");
    }

    /** 라이브러리 없이 netty 처리기를 직접 단 플러그인은 모든 종류를 본다. */
    private static void nettyHandler(int port) throws Exception {
        List<String> seen = new CopyOnWriteArrayList<>();
        var key = net.kyori.adventure.key.Key.key("test", "login_stage");
        ChannelInitializeListenerHolder.addListener(key, ch -> ch.pipeline().addBefore("packet_handler", "objects", new ChannelDuplexHandler() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                seen.add(msg.getClass().getSimpleName());
                super.write(ctx, msg, promise);
            }

            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
                seen.add(msg.getClass().getSimpleName());
                super.channelRead(ctx, msg);
            }
        }));
        try (Client c = new Client(port, 1)) {
            c.send(0, b -> { });
            same(true, c.next() != null, "status answer");
        } finally {
            ChannelInitializeListenerHolder.removeListener(key);
        }
        same(List.of("ClientIntentionPacket", "ServerboundStatusRequestPacket", "ClientboundStatusResponsePacket"), List.copyOf(seen), "a plain netty handler");
    }

    /** 로그인 이벤트 때의 플레이어: 게임 연결은 아직 없고 {@code transferCookieConnection} 이 로그인 처리기이며, 거기서 찾은 채널이 게임 중에도 같다. */
    private static void loginEvent(FurnaceTestServer server, int port, String name) throws Exception {
        var listener = new org.bukkit.event.Listener() {};
        var joining = new java.util.concurrent.atomic.AtomicReference<net.minecraft.server.level.ServerPlayer>();
        var link = new java.util.concurrent.atomic.AtomicReference<Connection>();
        List<String> sent = new CopyOnWriteArrayList<>();
        org.bukkit.Bukkit.getPluginManager().registerEvent(org.bukkit.event.player.PlayerLoginEvent.class, listener, org.bukkit.event.EventPriority.NORMAL, (l, e) -> {
            var player = ((org.bukkit.craftbukkit.entity.CraftPlayer) ((org.bukkit.event.player.PlayerLoginEvent) e).getPlayer()).getHandle();
            same(true, player.connection == null, name + ": no game connection yet");
            if (player.transferCookieConnection == null || player.transferCookieConnection.getClass() != net.minecraft.server.network.ServerLoginPacketListenerImpl.class) {
                FAILURES.add(name + ": the login listener was " + player.transferCookieConnection);
                return;
            }
            var login = (net.minecraft.server.network.ServerLoginPacketListenerImpl) player.transferCookieConnection;
            same(net.minecraft.network.ConnectionProtocol.LOGIN, login.getProtocol(), name + ": protocol");
            same(false, login.isTransferred(), name + ": transferred");
            same(player.getGameProfile(), login.authenticatedProfile, name + ": profile");
            same(true, login.connection.isConnected() && login.connection.channel.isActive(), name + ": connected");
            same(true, login.connection.getPacketListener() == login, name + ": packet listener");
            if (player.getBukkitEntity().getName().endsWith("Out")) {
                login.kickPlayer(Component.literal("kicked at login"), org.bukkit.event.player.PlayerKickEvent.Cause.PLUGIN);
                return;
            }
            joining.set(player);
            link.set(login.connection);
            login.connection.channel.pipeline().addBefore("packet_handler", "from_login", new ChannelDuplexHandler() {
                @Override
                public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                    sent.add(msg.getClass().getSimpleName());
                    super.write(ctx, msg, promise);
                }
            });
        }, org.bukkit.Bukkit.getPluginManager().getPlugin("Order"));
        try {
            whileTicking(server, () -> {
                try (Client c = new Client(port, 2)) {
                    c.hello(name);
                    same(true, has(c.success(), name), name + ": login success");
                    c.enter();
                    var player = joining.get();
                    same(true, player != null && player.connection != null && player.connection.connection == link.get(), name + ": the same connection in the game");
                    same(true, player != null && player.transferCookieConnection == player.connection, name + ": the game listener takes over");
                    same(true, sent.contains("ClientboundLoginFinishedPacket") && sent.contains("ClientboundLoginPacket"), name + ": a handler added at login sees " + sent);
                }
                return null;
            });
            whileTicking(server, () -> {
                try (Client c = new Client(port, 2)) {
                    c.hello(name + "Out");
                    same(true, has(c.next(), "kicked at login"), name + ": disconnect text at login");
                    same(true, c.next() == null, name + ": closed");
                }
                return null;
            });
        } finally {
            org.bukkit.event.HandlerList.unregisterAll(listener);
        }
    }

    /** 전역 스레드가 도는 동안 클라이언트 쪽을 다른 스레드에서 한다. */
    private static void whileTicking(FurnaceTestServer server, Callable<Void> client) throws Exception {
        var done = new java.util.concurrent.FutureTask<>(client);
        Thread.ofPlatform().daemon().start(done);
        for (int i = 0; i < 600 && !done.isDone(); i++) {
            server.tick(1);
            Thread.sleep(10);
        }
        done.get(10, java.util.concurrent.TimeUnit.SECONDS);
    }
}
