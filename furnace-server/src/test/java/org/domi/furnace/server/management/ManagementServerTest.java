// 서버 관리 프로토콜: 인증, 요청·알림 모양, 켤 때 거절. 기대 문구는 바닐라 1.21.10 서버에 같은 요청을 보내 받은 것이다.
package org.domi.furnace.server.management;

import static org.junit.jupiter.api.Assertions.*;

import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;

class ManagementServerTest {

    private static final String SECRET = "abcdefghijABCDEFGHIJ0123456789abcdefghij";

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private ManagementServer server;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched, 1);
        core.world().startTicking();
        server = ManagementServer.start(core, new ManagementConfig("127.0.0.1", 0, SECRET, false, "", ""));
        core.notifications(server);
        server.serverStarted();
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    private static final class Client implements WebSocket.Listener {
        private final LinkedBlockingQueue<String> messages = new LinkedBlockingQueue<>();
        private final StringBuilder part = new StringBuilder();
        private WebSocket socket;

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            part.append(data);
            if (last) {
                messages.add(part.toString());
                part.setLength(0);
            }
            ws.request(1);
            return null;
        }

        void send(String text) { socket.sendText(text, true).join(); }

        JsonObject next() throws InterruptedException {
            String m = messages.poll(10, TimeUnit.SECONDS);
            assertNotNull(m, "답이 없다");
            return JsonParser.parseString(m).getAsJsonObject();
        }

        /** id 에 대한 답과, 그 뒤에 오는 알림 하나. */
        JsonObject[] replyAndNotification() throws InterruptedException {
            JsonObject a = next(), b = next();
            return a.has("id") ? new JsonObject[] {a, b} : new JsonObject[] {b, a};
        }
    }

    private Client connect(String secret) {
        Client client = new Client();
        var builder = HttpClient.newBuilder().proxy(ProxySelector.of(null)).build().newWebSocketBuilder();
        if (secret != null) builder.header("Authorization", "Bearer " + secret);
        client.socket = builder.buildAsync(URI.create("ws://127.0.0.1:" + server.port() + "/"), client).join();
        return client;
    }

    private static String request(String method, String params) {
        return "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"minecraft:" + method + "\"" + (params == null ? "" : ",\"params\":" + params) + "}";
    }

    @Test
    void rejectsMissingAndWrongSecret() {
        for (String secret : new String[] {null, "x".repeat(40), SECRET.substring(1)}) {
            var e = assertThrows(CompletionException.class, () -> connect(secret));
            var cause = assertInstanceOf(WebSocketHandshakeException.class, e.getCause());
            assertEquals(401, cause.getResponse().statusCode());
        }
    }

    @Test
    void errorsMatchVanilla() throws Exception {
        Client c = connect(SECRET);
        c.send("5");
        assertEquals("{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32600,\"message\":\"Invalid Request\"}}",
                c.messages.poll(10, TimeUnit.SECONDS));
        c.send("{bad");
        assertEquals(-32700, c.next().getAsJsonObject("error").get("code").getAsInt());
        c.send(request("nothing", null));
        assertEquals(-32601, c.next().getAsJsonObject("error").get("code").getAsInt());
        c.send(request("serversettings/difficulty/set", "[\"nope\"]"));
        assertEquals(-32602, c.next().getAsJsonObject("error").get("code").getAsInt());
    }

    @Test
    void settingsReachServerAndPropertiesFile() throws Exception {
        Client c = connect(SECRET);
        c.send(request("serversettings/allow_flight/set", "[true]"));
        assertTrue(c.next().get("result").getAsBoolean());
        assertTrue(core.settings().get().allowFlight);
        assertTrue(Files.readString(tmp.resolve("server.properties")).contains("allow-flight=true"));
    }

    @Test
    void gameRuleAndListChangesNotify() throws Exception {
        Client c = connect(SECRET);
        c.send(request("gamerules/update", "[{\"key\":\"doFireTick\",\"value\":\"false\"}]"));
        JsonObject[] rule = c.replyAndNotification();
        assertEquals("{\"key\":\"doFireTick\",\"value\":\"false\",\"type\":\"boolean\"}", rule[0].get("result").toString());
        assertEquals("minecraft:notification/gamerules/updated", rule[1].get("method").getAsString());

        c.send(request("ip_bans/add", "[[{\"ip\":\"10.0.0.1\",\"reason\":\"r\"}]]"));
        JsonObject[] ban = c.replyAndNotification();
        assertEquals("[{\"ip\":\"10.0.0.1\",\"reason\":\"r\",\"source\":\"Management server\"}]", ban[0].get("result").toString());
        assertEquals("minecraft:notification/ip_bans/added", ban[1].get("method").getAsString());
        assertTrue(Files.readString(tmp.resolve("banned-ips.json")).contains("10.0.0.1"));
    }

    @Test
    void discoverListsEveryMethod() throws Exception {
        Client c = connect(SECRET);
        c.send("{\"id\":1,\"method\":\"rpc.discover\"}");
        assertEquals(84, c.next().getAsJsonObject("result").getAsJsonArray("methods").size());
    }

    @Test
    void refusesToStartWithBadSecretOrMissingKeystore() {
        var bad = assertThrows(IllegalStateException.class,
                () -> ManagementServer.start(core, new ManagementConfig("127.0.0.1", 0, "short", false, "", "")));
        assertEquals("Invalid management server secret, must be 40 alphanumeric characters", bad.getMessage());
        var tls = assertThrows(IllegalStateException.class,
                () -> ManagementServer.start(core, new ManagementConfig("127.0.0.1", 0, SECRET, true, "", "")));
        assertEquals("Failed to configure TLS for the server management protocol", tls.getMessage());
    }

    @Test
    void offByDefaultWithTlsAndLocalhost() {
        var props = core.settings().get();
        assertFalse(props.managementServerEnabled);
        assertEquals("localhost", props.managementServerHost);
        assertEquals(0, props.managementServerPort);
        assertTrue(props.managementServerTlsEnabled);
        assertTrue(ManagementConfig.isValidSecret(props.managementServerSecret));
    }
}
