// 서버 관리 프로토콜(바닐라 ManagementServer): 웹소켓 위의 JSON-RPC 2.0. management-server-enabled 일 때만 켜진다.
// 네트워크 스레드는 서버 상태를 직접 만지지 않는다 — ManagementApi 가 전역 스레드에 넘긴다. 알림은 일어난 스레드에서 보내기만 한다.
package org.domi.furnace.server.management;

import java.net.InetSocketAddress;
import java.nio.CharBuffer;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.MessageToMessageDecoder;
import io.netty.handler.codec.MessageToMessageEncoder;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import io.netty.handler.ssl.SslContext;
import io.netty.util.concurrent.DefaultThreadFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.players.IpBanListEntry;
import org.domi.furnace.server.players.ServerOpListEntry;
import org.domi.furnace.server.players.UserBanListEntry;

@VanillaPort({"net.minecraft.server.jsonrpc.ManagementServer", "net.minecraft.server.jsonrpc.JsonRpcNotificationService",
        "net.minecraft.server.jsonrpc.websocket.WebSocketToJsonCodec", "net.minecraft.server.jsonrpc.websocket.JsonToWebSocketEncoder"})
public final class ManagementServer implements ServerNotifications, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ManagementServer.class);
    /** 바닐라 HttpObjectAggregator 크기. 웹소켓 프레임도 netty 기본값 65536 까지다. */
    private static final int MAX_HTTP_CONTENT = 65536;

    private final ServerCore core;
    private final ManagementApi api;
    private final RpcMethods methods;
    private final EventLoopGroup group;
    private final Channel listener;
    private final Set<Channel> connections = ConcurrentHashMap.newKeySet();
    private final AtomicInteger connectionIds = new AtomicInteger();
    private long lastHeartbeat;

    private ManagementServer(ServerCore core, ManagementConfig config, SslContext ssl) {
        this.core = core;
        this.api = new ManagementApi(core);
        this.methods = new RpcMethods(api);
        this.group = new NioEventLoopGroup(0, new DefaultThreadFactory("Management server IO", true));
        var auth = new BearerAuthHandler(config.secret());
        try {
            this.listener = new ServerBootstrap()
                    .handler(new LoggingHandler(LogLevel.DEBUG))
                    .channel(NioServerSocketChannel.class)
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel ch) {
                            ch.config().setOption(ChannelOption.TCP_NODELAY, true);
                            ChannelPipeline p = ch.pipeline();
                            if (ssl != null) p.addLast(ssl.newHandler(ch.alloc()));
                            p.addLast(new HttpServerCodec())
                                    .addLast(new HttpObjectAggregator(MAX_HTTP_CONTENT))
                                    .addLast(auth)
                                    .addLast(new WebSocketServerProtocolHandler("/"))
                                    .addLast(new FrameToJson())
                                    .addLast(new JsonToFrame())
                                    .addLast(new RpcConnection(ManagementServer.this, connectionIds.incrementAndGet()));
                        }
                    })
                    .group(group)
                    .localAddress(config.host(), config.port())
                    .bind()
                    .syncUninterruptibly()
                    .channel();
        } catch (RuntimeException e) {
            group.shutdownGracefully(0, 0, TimeUnit.SECONDS);
            throw e;
        }
        log.info("Json-RPC Management connection listening on {}:{}", config.host(), port());
        group.next().scheduleAtFixedRate(this::statusHeartbeat, 50, 50, TimeUnit.MILLISECONDS);
    }

    /**
     * 바닐라 DedicatedServer.initServer 의 관리 서버 부분. 비밀 값이 형식에 안 맞거나 TLS 를 준비하지 못하면 IllegalStateException
     * (서버가 켜지지 않는다).
     */
    public static ManagementServer start(ServerCore core, ManagementConfig config) {
        if (!ManagementConfig.isValidSecret(config.secret())) {
            throw new IllegalStateException("Invalid management server secret, must be 40 alphanumeric characters");
        }
        String host = config.host().indexOf(':') >= 0 ? "[" + config.host() + "]" : config.host();
        log.info("Starting json RPC server on {}", host + ":" + config.port());
        SslContext ssl = null;
        if (config.tls()) {
            try {
                ssl = ManagementTls.create(config.keystore(), config.keystorePassword());
            } catch (Exception e) {
                ManagementTls.printInstructions();
                throw new IllegalStateException("Failed to configure TLS for the server management protocol", e);
            }
        }
        return new ManagementServer(core, config, ssl);
    }

    public int port() { return ((InetSocketAddress) listener.localAddress()).getPort(); }

    RpcMethods methods() { return methods; }

    /** 서버가 접속을 받기 시작했다 — 기다리던 요청을 처리하고 server/started 를 알린다. */
    @Override
    public void serverStarted() {
        api.ready();
        notify("server/started", null);
    }

    void joined(Channel channel) { connections.add(channel); }

    void left(Channel channel) { connections.remove(channel); }

    private void notify(String name, JsonElement param) {
        if (connections.isEmpty()) return;
        var message = methods.notificationMessage(name, param);
        for (Channel c : connections) c.writeAndFlush(message);
    }

    /** status-heartbeat-interval(초)마다 상태를 보낸다(0 이하면 끔). 네트워크 스레드에서 불린다. */
    @Override
    public void statusHeartbeat() {
        int seconds = core.settings().get().statusHeartbeatInterval;
        if (seconds <= 0 || !api.isReady()) return;
        long now = System.nanoTime() / 1_000_000L;
        if (now - lastHeartbeat < seconds * 1000L) return;
        lastHeartbeat = now;
        if (!connections.isEmpty()) core.scheduler().global().execute(() -> notify("server/status", api.stateNow()));
    }

    @Override
    public void playerJoined(Player player) { notify("players/joined", Dtos.Player.of(ServerCore.profileOf(player)).json()); }

    @Override
    public void playerLeft(Player player) { notify("players/left", Dtos.Player.of(ServerCore.profileOf(player)).json()); }

    @Override
    public void serverShuttingDown() { notify("server/stopping", null); }

    @Override
    public void serverSaveStarted() { notify("server/saving", null); }

    @Override
    public void serverSaveCompleted() { notify("server/saved", null); }

    @Override
    public void playerOped(ServerOpListEntry entry) { notify("operators/added", Dtos.Operator.of(entry).json()); }

    @Override
    public void playerDeoped(ServerOpListEntry entry) { notify("operators/removed", Dtos.Operator.of(entry).json()); }

    @Override
    public void playerAddedToAllowlist(GameProfile player) { notify("allowlist/added", Dtos.Player.of(player).json()); }

    @Override
    public void playerRemovedFromAllowlist(GameProfile player) { notify("allowlist/removed", Dtos.Player.of(player).json()); }

    @Override
    public void ipBanned(IpBanListEntry entry) { notify("ip_bans/added", Dtos.IpBan.of(entry).json()); }

    @Override
    public void ipUnbanned(String ip) { notify("ip_bans/removed", new com.google.gson.JsonPrimitive(ip)); }

    @Override
    public void playerBanned(UserBanListEntry entry) { notify("bans/added", Dtos.UserBan.of(entry).json()); }

    @Override
    public void playerUnbanned(GameProfile player) { notify("bans/removed", Dtos.Player.of(player).json()); }

    @Override
    public void onGameRuleChanged(String key, String value, boolean isBoolean) {
        notify("gamerules/updated", new Dtos.Rule(key, value, isBoolean ? "boolean" : "integer").json());
    }

    /** 접속을 모두 닫고 네트워크 스레드를 멈춘다. */
    @Override
    public void close() {
        api.close();
        // 요청을 처리 중인 스레드가 접속을 받는 채널도 돌릴 수 있어 끝없이 기다리지 않는다
        listener.close().awaitUninterruptibly(5, TimeUnit.SECONDS);
        connections.clear();
        group.shutdownGracefully(0, 5, TimeUnit.SECONDS).awaitUninterruptibly(10, TimeUnit.SECONDS);
    }

    private static final class FrameToJson extends MessageToMessageDecoder<TextWebSocketFrame> {
        @Override
        protected void decode(ChannelHandlerContext ctx, TextWebSocketFrame frame, List<Object> out) {
            out.add(JsonParser.parseString(frame.text()));
        }
    }

    private static final class JsonToFrame extends MessageToMessageEncoder<JsonElement> {
        @Override
        protected void encode(ChannelHandlerContext ctx, JsonElement json, List<Object> out) {
            out.add(new TextWebSocketFrame(io.netty.buffer.ByteBufUtil.encodeString(ctx.alloc(), CharBuffer.wrap(json.toString()),
                    java.nio.charset.StandardCharsets.UTF_8)));
        }
    }
}
