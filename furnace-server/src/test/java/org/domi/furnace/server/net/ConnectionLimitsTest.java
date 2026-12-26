// 접속 방어 설정 파싱(기본값 = 지금까지 동작), CIDR, 바닐라 rate-limit 평균, 아이템 글자 수 상한
package org.domi.furnace.server.net;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.CodecException;
import org.domi.furnace.server.net.protocol.ConnectionState;
import org.junit.jupiter.api.Test;

class ConnectionLimitsTest {

    private static Properties props(String... kv) {
        Properties p = new Properties();
        for (int i = 0; i < kv.length; i += 2) p.setProperty(kv[i], kv[i + 1]);
        return p;
    }

    @Test
    void defaults_keepExistingBehaviour() {
        ConnectionLimits d = ConnectionLimits.DEFAULT;
        for (ConnectionState s : ConnectionState.values()) {
            assertEquals(200, d.of(s).packetsPerSecond(), s + " 초당");
            assertEquals(400, d.of(s).packetsBurst(), s + " 버스트");
        }
        assertEquals(ConnectionHandler.HANDSHAKE_FRAME_MAX, d.of(ConnectionState.HANDSHAKE).maxFrameBytes());
        assertEquals(ConnectionHandler.STATUS_FRAME_MAX, d.of(ConnectionState.STATUS).maxFrameBytes());
        assertEquals(ConnectionLimits.HARD_FRAME_MAX, d.of(ConnectionState.PLAY).maxFrameBytes());
        assertEquals(30, d.of(ConnectionState.LOGIN).timeoutSeconds(), "바닐라 slow_login 30초");
        assertEquals(0, d.of(ConnectionState.HANDSHAKE).timeoutSeconds());
        assertEquals(0, d.of(ConnectionState.STATUS).timeoutSeconds());
        assertEquals(30, d.readTimeoutSeconds(), "바닐라 ReadTimeoutHandler(30)");
        assertEquals(256, d.chatLength());
        assertEquals(256, d.commandLength());
        assertFalse(d.itemValidationEnabled(), "아이템 상한은 기본 꺼짐");
        assertFalse(d.proxyProtocol(), "PROXY 프로토콜은 기본 꺼짐");
        assertEquals(0, d.vanillaRateLimit());
        // 빈 파일 = 기본값과 같다
        ConnectionLimits parsed = ConnectionLimits.fromProperties(new Properties(), m -> fail(m));
        for (ConnectionState s : ConnectionState.values()) assertEquals(d.of(s), parsed.of(s));
    }

    @Test
    void defaultFrameLimits_coverLargestVanillaPackets() {
        // 로그인: 질의 응답 페이로드 1 MiB + id·질의 번호.
        assertTrue(ConnectionLimits.DEFAULT.of(ConnectionState.LOGIN).maxFrameBytes() >= 1 + 5 + 1_048_576);
    }

    @Test
    void parsesPerStateKeys() {
        ConnectionLimits l = ConnectionLimits.fromProperties(props(
                "connection.login.packets-per-second", "5", "connection.login.packets-burst", "8",
                "connection.status.max-frame-bytes", "4096", "connection.status.timeout-seconds", "20",
                "connection.handshake.timeout-seconds", "7", "connection.play.packets-per-second", "0",
                "connection.read-timeout-seconds", "10"), m -> fail(m));
        assertEquals(new ConnectionLimits.StateLimits(5, 8, ConnectionLimits.LOGIN_FRAME_DEFAULT, 30), l.of(ConnectionState.LOGIN));
        assertEquals(4096, l.of(ConnectionState.STATUS).maxFrameBytes());
        assertEquals(20, l.of(ConnectionState.STATUS).timeoutSeconds());
        assertEquals(7, l.of(ConnectionState.HANDSHAKE).timeoutSeconds());
        assertEquals(0, l.of(ConnectionState.PLAY).packetsPerSecond(), "0 = 제한 없음");
        assertEquals(10, l.readTimeoutSeconds());
    }

    @Test
    void frameBytesAboveProtocolMaxAreClamped() {
        List<String> warns = new ArrayList<>();
        ConnectionLimits l = ConnectionLimits.fromProperties(props("connection.play.max-frame-bytes", "999999999"), warns::add);
        assertEquals(ConnectionLimits.HARD_FRAME_MAX, l.of(ConnectionState.PLAY).maxFrameBytes());
        assertEquals(1, warns.size());
    }

    @Test
    void invalidValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ConnectionLimits.fromProperties(props("connection.login.packets-burst", "0"), m -> {}));
        assertThrows(IllegalArgumentException.class, () -> ConnectionLimits.fromProperties(props("connection.status.packets-per-second", "abc"), m -> {}));
        assertThrows(IllegalArgumentException.class, () -> ConnectionLimits.fromProperties(props("connection.login.timeout-seconds", "-1"), m -> {}));
        assertThrows(IllegalArgumentException.class, () -> ConnectionLimits.fromProperties(props("limits.chat-length", "257"), m -> {}),
                "채팅·명령은 바닐라 256 을 넘길 수 없다(조일 수만 있다)");
        assertThrows(IllegalArgumentException.class, () -> ConnectionLimits.fromProperties(props("limits.command-length", "0"), m -> {}));
        assertThrows(IllegalArgumentException.class, () -> ConnectionLimits.fromProperties(props("proxy-protocol", "yes"), m -> {}));
        assertThrows(IllegalArgumentException.class, () -> ConnectionLimits.fromProperties(props("proxy-protocol", "true", "proxy-protocol.trusted", "example.com"), m -> {}),
                "이름 조회는 하지 않는다");
    }

    @Test
    void knownKeysListEveryParsedKey() {
        var keys = ConnectionLimits.knownKeys();
        assertTrue(keys.contains("connection.login.packets-per-second"));
        assertTrue(keys.contains("connection.status.timeout-seconds"));
        assertTrue(keys.stream().noneMatch(k -> k.startsWith("connection.configuration.")), "이 판에는 설정 단계가 없다");
        assertFalse(keys.contains("connection.play.timeout-seconds"), "플레이 단계에는 시간 제한 키가 없다");
        assertTrue(keys.contains("proxy-protocol.trusted"));
        assertTrue(keys.contains("limits.item.lore-line"));
    }

    @Test
    void cidr_matchesV4AndMappedAndV6() throws Exception {
        var c = ConnectionLimits.Cidr.parse("10.1.0.0/16");
        assertTrue(c.contains(InetAddress.getByName("10.1.200.3")));
        assertFalse(c.contains(InetAddress.getByName("10.2.0.1")));
        assertTrue(c.contains(InetAddress.getByName("::ffff:10.1.0.9")), "IPv4-mapped IPv6 로 와도 같은 대역");
        assertTrue(ConnectionLimits.Cidr.parse("127.0.0.1").contains(InetAddress.getByName("127.0.0.1")));
        assertFalse(ConnectionLimits.Cidr.parse("127.0.0.1").contains(InetAddress.getByName("127.0.0.2")));
        var v6 = ConnectionLimits.Cidr.parse("2001:db8::/32");
        assertTrue(v6.contains(InetAddress.getByName("2001:db8:ffff::1")));
        assertFalse(v6.contains(InetAddress.getByName("2001:db9::1")));
        assertFalse(v6.contains(InetAddress.getByName("10.1.0.1")));
        assertTrue(ConnectionLimits.Cidr.parse("0.0.0.0/0").contains(InetAddress.getByName("203.0.113.5")));
        assertThrows(IllegalArgumentException.class, () -> ConnectionLimits.Cidr.parse("10.0.0.0/33"));
    }

    @Test
    void proxyTrust_emptyListTrustsAll_listRestricts() throws Exception {
        assertTrue(ConnectionLimits.DEFAULT.proxyTrusts(InetAddress.getByName("203.0.113.5")));
        ConnectionLimits l = ConnectionLimits.fromProperties(props("proxy-protocol", "true", "proxy-protocol.trusted", "10.0.0.0/8, 192.168.1.5"), m -> {});
        assertTrue(l.proxyProtocol());
        assertTrue(l.proxyTrusts(InetAddress.getByName("10.9.9.9")));
        assertTrue(l.proxyTrusts(InetAddress.getByName("192.168.1.5")));
        assertFalse(l.proxyTrusts(InetAddress.getByName("203.0.113.5")));
        assertFalse(l.proxyTrusts(null));
    }

    @Test
    void receiveRateWatch_exactNumbers() {
        ReceiveRateWatch w = new ReceiveRateWatch(10);
        for (int i = 0; i < 20; i++) w.onPacket();
        w.tickSecond();
        assertEquals(5.0f, w.average(), 1e-6, "20 + 0.75 × (0 - 20) = 5");
        for (int i = 0; i < 4; i++) w.onPacket();
        w.tickSecond();
        assertEquals(4 + 0.75f * (5 - 4), w.average(), 1e-6);
    }

    @Test
    void receiveRateWatch_kicksOnlyWhenAverageExceedsLimit() {
        ReceiveRateWatch w = new ReceiveRateWatch(10);
        for (int sec = 0; sec < 5; sec++) {
            for (int i = 0; i < 10; i++) w.onPacket();
            assertFalse(w.tickSecond(), "초당 10개 = 상한은 초과가 아니다");
        }
        for (int i = 0; i < 100; i++) w.onPacket();
        assertTrue(w.tickSecond(), "한 번에 크게 넘치면 평균이 상한을 넘는다");
    }

    // ------------------------------------------------------------------ 아이템 글자 수 상한

    private static ItemStack stack(String snbt) {
        try {
            return new ItemStack(1, 1).withTag(org.domi.furnace.server.command.arguments.TagParser.parseTag(snbt));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new AssertionError(snbt, e);
        }
    }

    private static ConnectionLimits itemLimits(String... kv) {
        return ConnectionLimits.fromProperties(props(kv), m -> {});
    }

    @Test
    void itemValidation_offByDefault() {
        ItemValidation.check(stack("{display:{Name:'" + "x".repeat(100_000) + "'}}"), ConnectionLimits.DEFAULT);   // 던지지 않는다
    }

    @Test
    void itemValidation_namesAndLore() {
        ConnectionLimits l = itemLimits("limits.item.display-name", "10", "limits.item.item-name", "20", "limits.item.lore-line", "5");
        ItemValidation.check(stack("{display:{Name:'0123456789',LocName:'" + "x".repeat(20) + "',Lore:['abcde','ab']}}"), l);
        for (String bad : List.of("{display:{Name:'" + "x".repeat(11) + "'}}", "{display:{LocName:'" + "x".repeat(21) + "'}}", "{display:{Lore:['ok','toolong']}}")) {
            CodecException e = assertThrows(CodecException.class, () -> ItemValidation.check(stack(bad), l));
            assertTrue(e.getMessage().startsWith("item-validation"), e.getMessage());
        }
    }

    @Test
    void itemValidation_books() {
        ConnectionLimits l = itemLimits("limits.item.book-page", "8", "limits.item.book-author", "4");
        ItemValidation.check(stack("{title:'t',author:'abcd',pages:['12345678']}"), l);
        assertThrows(CodecException.class, () -> ItemValidation.check(stack("{title:'t',author:'abcd',pages:['ok','123456789']}"), l));
        assertThrows(CodecException.class, () -> ItemValidation.check(stack("{title:'t',author:'abcde',pages:['12345678']}"), l));
        assertThrows(CodecException.class, () -> ItemValidation.check(stack("{pages:['ok'],filtered_pages:{'0':'123456789'}}"), l), "걸러진 쪽도 본다");
    }

    @Test
    void itemValidation_looksInsideContainers() {
        ConnectionLimits l = itemLimits("limits.item.display-name", "5");
        assertThrows(CodecException.class, () -> ItemValidation.check(
                stack("{BlockEntityTag:{Items:[{Slot:0b,id:'minecraft:stick',Count:1b,tag:{display:{Name:'xxxxxx'}}}]}}"), l), "상자 안에 숨긴 긴 이름도 막는다");
        assertThrows(CodecException.class, () -> ItemValidation.check(
                stack("{Items:[{id:'minecraft:stick',Count:1b,tag:{display:{Name:'xxxxxx'}}}]}"), l), "꾸러미 안도 본다");
    }

    @Test
    void itemValidation_rejectsAbsurdNesting() {
        ConnectionLimits l = itemLimits("limits.item.display-name", "5");
        String v = "{display:{Name:'x'}}";
        for (int i = 0; i < 40; i++) v = "{Items:[{tag:" + v + "}]}";
        ItemStack deep = stack(v);
        assertThrows(CodecException.class, () -> ItemValidation.check(deep, l));
    }

    /** 읽을 수 없는 이름(잘린 JSON, 잘못된 UUID 의 show_entity hover)도 바닐라처럼 아이템은 받고, 이름을 쓸 때 다른 예외로 번지지 않는다. */
    @Test
    void malformedNames_neverEscapeAsExceptions() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        for (String bad : List.of("{\"text\":", "{\"text\":\"a\",\"extra\":[[[[1]]]]}",
                "{\"text\":\"a\",\"hoverEvent\":{\"action\":\"show_entity\",\"contents\":{\"type\":\"minecraft:pig\",\"id\":\"not-a-uuid\"}}}",
                "{\"translate\":5}")) {
            io.netty.buffer.ByteBuf b = io.netty.buffer.Unpooled.buffer();
            org.domi.furnace.server.item.ItemStackCodecs.writeStack(b, org.domi.furnace.server.item.ItemTools.withCustomName(new ItemStack(1, 1), bad));
            ItemStack read = org.domi.furnace.server.item.ItemStackCodecs.readStack(b);
            assertFalse(read.isEmpty(), bad);
            org.domi.furnace.server.item.ItemNames.hoverName(read);   // 던지지 않는다
        }
    }
}
