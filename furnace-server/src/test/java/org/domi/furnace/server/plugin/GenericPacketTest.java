// E4a 범용 패킷: 어떤 종류를 읽는지, 바닐라 jar 로 확인한 와이어(고정 바이트), 쓰기 검사, 리스너에서 바꾸기.
// 서버가 실제로 보내는 종류의 바이트 왕복은 furnace-test GenericPacketRoundTripTest.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.PacketField;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.PacketTypes.Clientbound;
import org.domi.furnace.api.packet.PacketTypes.Serverbound;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.plugin.packet.ProtocolTable;
import org.domi.furnace.server.plugin.packet.ProtocolCodec;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GenericPacketTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private ProtocolCodec codec;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();
    private final Map<Player, EmbeddedChannel> channels = new java.util.HashMap<>();

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        codec = host.packetsImpl().codec();
    }

    @AfterEach
    void tearDown() throws Exception {
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private Player online(String name) {
        EmbeddedChannel ch = new EmbeddedChannel();
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), name, ch);
        channels.put(p, ch);
        core.world().playerOnline(p);
        host.packetsImpl().attach(p);
        return p;
    }

    private List<byte[]> sent(Player p) {
        EmbeddedChannel ch = channels.get(p);
        ch.runPendingTasks();
        List<byte[]> out = new ArrayList<>();
        Object o;
        while ((o = ch.readOutbound()) != null) {
            ByteBuf bb = (ByteBuf) o;
            out.add(ByteBufUtil.getBytes(bb));
            bb.release();
        }
        return out;
    }

    private byte[] body(org.domi.furnace.api.packet.Packet p) {
        ByteBuf b = Unpooled.buffer();
        codec.encode(p, b);
        return ByteBufUtil.getBytes(b);
    }

    private GenericPacket decode(PacketType<?> t, byte[] body) {
        return (GenericPacket) codec.decode(t, codec.ids(t)[0], Unpooled.wrappedBuffer(body));
    }

    private static byte[] bytes(int... v) {
        byte[] a = new byte[v.length];
        for (int i = 0; i < v.length; i++) a[i] = (byte) v[i];
        return a;
    }

    // ------------------------------------------------------------------ 표

    @Test
    void everyGenericKindIsReadableOrSaysWhy() {
        var proto = (ProtocolTable) codec;
        int readable = 0;
        for (PacketDirection d : PacketDirection.values()) {
            for (PacketType<?> t : PacketTypes.all(d)) {
                if (t.typed()) {
                    if (!host.packets().isSupported(t)) continue;   // 지금 판에 없는 패킷(recipe 등)
                    assertTrue(codec.readable(t), t + " 타입 레코드는 늘 읽힌다");
                    // 필드 기반 타입 레코드는 범용 코덱의 필드 나열도 그대로 보인다
                    if (t.fieldBacked()) readable++;   // 범용 코덱이 와이어를 맡는 종류도 센다
                    else assertEquals(List.of(), host.packets().fields(t));
                } else if (codec.readable(t)) {
                    readable++;
                    assertNull(proto.whyUnreadable(t));
                    assertTrue(host.packets().isReadable(t));
                } else {
                    assertNotNull(proto.whyUnreadable(t), t + " 못 읽는 까닭");
                    assertFalse(host.packets().isReadable(t));
                    assertEquals(List.of(), host.packets().fields(t));
                }
            }
        }
        assertEquals(156, readable, "범용 코덱이 읽는 종류 수(1.21.3 의 154 에서 pick_item 이 둘로 나뉘고 player_loaded 가 더해짐)");
        assertTrue(codec.readable(Clientbound.BUNDLE_DELIMITER), "E5: 빈 본문");
    }

    @Test
    void fieldNamesAreSnakeCaseInVanillaOrder() {
        assertEquals(List.of(PacketField.of("camera_id", Integer.class)), host.packets().fields(Clientbound.SET_CAMERA));
        assertEquals(List.of("id", "x", "y", "z", "value"),
                host.packets().fields(Clientbound.ADD_EXPERIENCE_ORB).stream().map(PacketField::name).toList());
        assertEquals(List.of(PacketField.of("entity_id", Integer.class), PacketField.of("event_id", Byte.class)),
                host.packets().fields(Clientbound.ENTITY_EVENT));
        assertEquals(PacketField.of("is_front_text", Boolean.class), host.packets().fields(Clientbound.OPEN_SIGN_EDITOR).get(1));
    }

    // ------------------------------------------------------------------ 바닐라 jar 로 확인한 와이어

    @Test
    void simpleKindsWriteVanillaBytes() {
        assertArrayEquals(bytes(0xAC, 0x02), body(GenericPacket.of(Clientbound.SET_CAMERA).with("camera_id", 300)));
        // horse_screen_open: varint containerId, varint 열 수, i32 엔티티(바닐라 vw.k·vw.c·vw.p)
        assertArrayEquals(bytes(0xFF, 0x01, 0x05, 0, 0, 0x01, 0x00), body(new org.domi.furnace.api.packet.clientbound.ClientboundHorseScreenOpenPacket(255, 5, 256)));
        // container_set_data: u8, i16, i16
        assertArrayEquals(bytes(0x02, 0xFF, 0xFF, 0x00, 0x07), body(new org.domi.furnace.api.packet.clientbound.ClientboundContainerSetDataPacket(2, -1, 7)));
        assertEquals(GenericPacket.of(Clientbound.SET_CAMERA).with("camera_id", 300), decode(Clientbound.SET_CAMERA, bytes(0xAC, 0x02)));
    }

    @Test
    void nullableTagIsEndTagNotBoolHeader() {
        // 바닐라 ClientboundTagQueryPacket 은 writeNbt(tag) — 없으면 END(0) 한 바이트, 있으면 이름 없는 compound(bool 머리 없음)
        var empty = new org.domi.furnace.api.packet.clientbound.ClientboundTagQueryPacket(5, Optional.empty());
        assertArrayEquals(bytes(0x05, 0x00), body(empty));
        assertEquals(empty, codec.decode(Clientbound.TAG_QUERY, codec.ids(Clientbound.TAG_QUERY)[0], Unpooled.wrappedBuffer(bytes(0x05, 0x00))));
        var some = (org.domi.furnace.api.packet.clientbound.ClientboundTagQueryPacket) codec.decode(Clientbound.TAG_QUERY, codec.ids(Clientbound.TAG_QUERY)[0], Unpooled.wrappedBuffer(bytes(0x05, 0x0A, 0x00)));   // 빈 compound
        assertEquals(Optional.of(new NbtCompound()), some.tag());
        assertArrayEquals(bytes(0x05, 0x0A, 0x00), body(some));
    }

    /** 필드 기반 종류의 날 필드(틀린 모양도 넣어 코덱의 거절을 시험한다). */
    private record Raw(PacketType<?> type, PacketStruct fields) implements org.domi.furnace.api.packet.FieldBacked, org.domi.furnace.api.packet.ClientboundPacket {}

    /** SOUND_ENTITY 날 필드 — sound 값(String 또는 직접 정의 PacketStruct)만 바꿔 가며 쓴다. */
    private static Raw entitySound(Object sound, String source, int id, long seed) {
        var m = new LinkedHashMap<String, Object>();
        m.put("sound", sound);
        m.put("source", source);
        m.put("id", id);
        m.put("volume", 1f);
        m.put("pitch", 1f);
        m.put("seed", seed);
        return new Raw(Clientbound.SOUND_ENTITY, PacketStruct.of(m));
    }

    private org.domi.furnace.api.packet.FieldBacked roundTripped(Raw p) {
        var back = (org.domi.furnace.api.packet.FieldBacked) codec.decode(p.type(), codec.ids(p.type())[0], Unpooled.wrappedBuffer(body(p)));
        assertEquals(p.fields(), back.fields(), "다시 쓰면 같은 바이트가 되는 값으로 읽는다");
        return back;
    }

    @Test
    void soundHolderIsIdPlusOneOrDirectName() {
        int pig = ItemContext.id("minecraft:sound_event", "minecraft:entity.pig.ambient");
        var p = entitySound("minecraft:entity.pig.ambient", "MASTER", 9, 0L);
        ByteBuf b = Unpooled.wrappedBuffer(body(p));
        assertEquals(pig + 1, Types.readVarInt(b), "등록된 소리 = 번호 + 1(바닐라 holder(SOUND_EVENT, 직접 코덱))");
        assertEquals(0, Types.readVarInt(b), "SoundSource.MASTER 서수");
        roundTripped(p);

        var custom = entitySound("myplugin:boom", "MASTER", 9, 0L);
        ByteBuf c = Unpooled.wrappedBuffer(body(custom));
        assertEquals(0, Types.readVarInt(c), "등록 안 된 소리는 직접 정의");
        assertEquals("myplugin:boom", Types.readString(c, 100));
        assertFalse(c.readBoolean(), "고정 범위 없음");
        roundTripped(custom);

        // 직접 정의 값(PacketStruct{sound_id, range}): 이름이 등록돼 있어도 바닐라 Holder.direct 처럼 0 + 이름 + 고정 범위 Optional
        java.util.function.BiFunction<String, Optional<?>, PacketStruct> directSound = (id, range) -> {   // 바닐라 코덱 필드 순서 sound_id, range
            var m = new LinkedHashMap<String, Object>();
            m.put("sound_id", id);
            m.put("range", range);
            return PacketStruct.of(m);
        };
        var direct = entitySound(directSound.apply("minecraft:entity.pig.ambient", Optional.of(24.5f)), "MASTER", 9, 0L);
        ByteBuf d = Unpooled.wrappedBuffer(body(direct));
        assertEquals(0, Types.readVarInt(d), "직접 정의");
        assertEquals("minecraft:entity.pig.ambient", Types.readString(d, 100));
        assertTrue(d.readBoolean(), "고정 범위 있음");
        assertEquals(24.5f, d.readFloat());
        roundTripped(direct);
        var registeredDirect = entitySound(directSound.apply("minecraft:entity.pig.ambient", Optional.empty()), "MASTER", 9, 0L);
        assertEquals(0, Unpooled.wrappedBuffer(body(registeredDirect)).getByte(0), "등록된 이름이라도 직접 정의");
        roundTripped(registeredDirect);
        assertThrows(IllegalArgumentException.class, () -> body(entitySound(directSound.apply("a:b", Optional.of(1.0)), "MASTER", 9, 0L)),
                "범위는 Float");
    }

    @Test
    void respawnSpawnInfoStructAndNullableGameType() {
        var info = new org.domi.furnace.api.packet.clientbound.PlayerSpawnInfo("minecraft:overworld", "minecraft:overworld", 7L,
                org.domi.furnace.api.entity.GameMode.CREATIVE, null, false, true, null, 0, 63);
        var p = new org.domi.furnace.api.packet.clientbound.ClientboundRespawnPacket(info, (byte) 3);
        byte[] b = body(p);
        // dimension_type 번호(holderRegistry, 0) · "minecraft:overworld"(1+19) · seed 8 · game_type u8 · previous i8
        assertEquals(0, b[0]);
        assertEquals(1, b[29], "CREATIVE = 1");
        assertEquals(-1, b[30], "이전 게임 모드 없음 = -1(바닐라 GameType.getNullableId)");
        assertEquals(p, codec.decode(Clientbound.RESPAWN, codec.ids(Clientbound.RESPAWN)[0], Unpooled.wrappedBuffer(b)));
        var withInfo = new org.domi.furnace.api.packet.clientbound.PlayerSpawnInfo("minecraft:overworld", "minecraft:overworld", 7L,
                org.domi.furnace.api.entity.GameMode.CREATIVE, org.domi.furnace.api.entity.GameMode.SURVIVAL, false, true,
                new org.domi.furnace.api.world.GlobalPos("minecraft:the_nether", new BlockPos(1, 2, 3)), 5, 63);
        var withPrev = new org.domi.furnace.api.packet.clientbound.ClientboundRespawnPacket(withInfo, (byte) 3);
        assertEquals(0, body(withPrev)[30]);
        assertEquals(withPrev, codec.decode(Clientbound.RESPAWN, codec.ids(Clientbound.RESPAWN)[0], Unpooled.wrappedBuffer(body(withPrev))));

        // login 의 levels 는 바닐라 Set — 같은 이름 두 번은 거부(검토 R5)
        java.util.function.Function<List<String>, org.domi.furnace.api.packet.clientbound.ClientboundLoginPacket> login = lv ->
                new org.domi.furnace.api.packet.clientbound.ClientboundLoginPacket(1, false, lv, 20, 8, 8, false, true, false, info, false);
        var ok = login.apply(List.of("minecraft:overworld", "minecraft:the_end"));
        assertEquals(ok, codec.decode(Clientbound.LOGIN, codec.ids(Clientbound.LOGIN)[0], Unpooled.wrappedBuffer(body(ok))));
        assertThrows(IllegalArgumentException.class, () -> body(login.apply(List.of("minecraft:overworld", "minecraft:overworld"))));
    }

    @Test
    void stringEnumAndServerboundKinds() {
        var jig = GenericPacket.of(Serverbound.SET_JIGSAW_BLOCK).with("pos", new BlockPos(1, 2, 3)).with("name", "minecraft:a").with("target", "minecraft:b")
                .with("pool", "minecraft:c").with("final_state", "minecraft:air").with("joint", "ROLLABLE").with("selection_priority", 0).with("placement_priority", 0);
        byte[] b = body(jig);
        assertTrue(new String(b, StandardCharsets.ISO_8859_1).contains("rollable"), "바닐라 getSerializedName(소문자)");
        assertEquals(jig, decode(Serverbound.SET_JIGSAW_BLOCK, b));
        var book = GenericPacket.of(Serverbound.EDIT_BOOK).with("slot", 3).with("pages", List.of("a", "b")).with("title", Optional.of("t"));
        assertEquals(book, decode(Serverbound.EDIT_BOOK, body(book)));
    }

    // ------------------------------------------------------------------ 쓰기 검사

    @Test
    void encodingChecksFieldsKindsAndRanges() {
        var e = assertThrows(IllegalArgumentException.class, () -> body(GenericPacket.of(Clientbound.SET_CAMERA)));
        assertTrue(e.getMessage().contains("missing fields [camera_id]"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> body(GenericPacket.of(Clientbound.SET_CAMERA).with("camera_id", 1).with("cameraId", 1)));
        assertTrue(e.getMessage().contains("unknown fields [cameraId]"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> body(GenericPacket.of(Clientbound.SET_CAMERA).with("camera_id", 1L)));
        assertTrue(e.getMessage().contains("Integer"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> body(new org.domi.furnace.api.packet.clientbound.ClientboundContainerSetDataPacket(1, 0, 40000)));
        assertTrue(e.getMessage().contains("i16"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> body(entitySound("minecraft:entity.pig.ambient", "LOUD", 1, 0L)), "모르는 enum 이름");
        assertThrows(IllegalArgumentException.class, () -> body(GenericPacket.unreadable(Clientbound.SET_CAMERA)));
        assertEquals(0, body(GenericPacket.of(Clientbound.BUNDLE_DELIMITER)).length, "번들 구분자 본문은 비었다(혼자 보내기는 PacketService 가 막는다)");
        assertThrows(IllegalArgumentException.class, () -> decode(Clientbound.SET_CAMERA, bytes(0x01, 0x02)), "본문이 남으면 실패");
    }

    @Test
    void namesAndStringsVanillaClientsRejectAreNotSent() {
        // 검토 R1: 바닐라 클라이언트가 디코드에 실패해 끊기는 값은 쓰지 않는다(바닐라 ResourceLocation 문법·writeUtf 상한)
        java.util.function.Function<String, org.domi.furnace.api.packet.clientbound.ClientboundSelectAdvancementsTabPacket> tab =
                t -> new org.domi.furnace.api.packet.clientbound.ClientboundSelectAdvancementsTabPacket(Optional.of(t));
        assertArrayEquals(body(tab.apply("minecraft:story/root")), body(tab.apply("story/root")), "이름공간 없으면 minecraft:");
        assertThrows(IllegalArgumentException.class, () -> body(tab.apply("minecraft:Bad Name")));
        assertThrows(IllegalArgumentException.class, () -> body(tab.apply("My:tab")));
        var sound = entitySound("myplugin:Bad Sound", "MASTER", 1, 0L);
        assertThrows(IllegalArgumentException.class, () -> body(sound));
        var slot = org.domi.furnace.api.packet.clientbound.ClientboundSetDisplayObjectivePacket.Slot.SIDEBAR;
        assertThrows(IllegalArgumentException.class, () -> body(new org.domi.furnace.api.packet.clientbound.ClientboundSetDisplayObjectivePacket(slot, "x".repeat(32768))));
        body(new org.domi.furnace.api.packet.clientbound.ClientboundSetDisplayObjectivePacket(slot, "x".repeat(32767)));
    }

    @Test
    void setPacketRejectsUnwritablePacketsAtOnce() {
        // 검토 R2: 오타 필드를 넣으면 나중에 조용히 원본이 나가지 않고 리스너에서 바로 예외
        Player p = online("P");
        List<Throwable> thrown = new ArrayList<>();
        host.packets().listen(plugin, Clientbound.SET_CAMERA, e -> {
            try {
                e.setPacket(e.packet().with("cameraId", 99));
            } catch (IllegalArgumentException x) {
                thrown.add(x);
            }
        });
        host.packets().send(host.player(p), GenericPacket.of(Clientbound.SET_CAMERA).with("camera_id", 4));
        ByteBuf b = Unpooled.wrappedBuffer(sent(p).get(0));   // 리스너는 이벤트 루프에서(여기서 돈다)
        assertEquals(1, thrown.size());
        assertTrue(thrown.get(0).getMessage().contains("cameraId"), thrown.get(0).getMessage());
        Types.readVarInt(b);
        assertEquals(4, Types.readVarInt(b), "바뀌지 않은 원래 값");
    }

    // ------------------------------------------------------------------ 보내기·리스너

    @Test
    void listenerReadsAndChangesGenericPacketsAndUnreadableOnesAreObservable() {
        Player p = online("P");
        var api = host.player(p);
        List<org.domi.furnace.api.packet.clientbound.ClientboundGameEventPacket> seen = new ArrayList<>();   // 필드 기반 타입 레코드도 같은 길
        host.packets().listen(plugin, Clientbound.GAME_EVENT, e -> {
            seen.add(e.packet());
            if (e.packet().event() == 1) e.setPacket(new org.domi.furnace.api.packet.clientbound.ClientboundGameEventPacket(1, 0.5f));
        });
        host.packets().listen(plugin, Clientbound.SET_CAMERA, EventPriority.NORMAL, e -> e.setCancelled(true));
        List<GenericPacket> offers = new ArrayList<>();
        host.packets().listen(plugin, Clientbound.CONTAINER_CLOSE, e -> {   // 본문이 깨져 못 읽는 패킷: 내용 없이 관찰·취소만
            offers.add(e.packet());
            assertThrows(UnsupportedOperationException.class, () -> e.setPacket(GenericPacket.of(Clientbound.CONTAINER_CLOSE)));
            e.setCancelled(true);
        });
        // 서버 자신의 패킷(바이트로 나간 것)도 리스너가 이름 붙은 필드로 본다
        p.send(new org.domi.furnace.server.net.protocol.play.GameEvent(1, 0f));
        host.packets().send(api, GenericPacket.of(Clientbound.SET_CAMERA).with("camera_id", 4));
        p.send(new org.domi.furnace.server.net.protocol.RawPacket(codec.ids(Clientbound.CONTAINER_CLOSE)[0], new byte[0], null, false));
        List<byte[]> out = sent(p);
        assertEquals(1, out.size(), "set_camera·거래 목록은 취소됐다");
        ByteBuf b = Unpooled.wrappedBuffer(out.get(0));
        assertEquals(codec.ids(Clientbound.GAME_EVENT)[0], Types.readVarInt(b));
        assertEquals(1, b.readUnsignedByte());
        assertEquals(0.5f, b.readFloat(), "리스너가 바꾼 값");
        assertEquals(List.of(new org.domi.furnace.api.packet.clientbound.ClientboundGameEventPacket(1, 0f)), seen);
        assertEquals(List.of(GenericPacket.unreadable(Clientbound.CONTAINER_CLOSE)), offers);
    }
}
