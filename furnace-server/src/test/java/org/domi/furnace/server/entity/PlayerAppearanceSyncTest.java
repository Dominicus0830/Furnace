// 다른 플레이어에게 보이는 외형: 든 아이템·방어구(set_equipment)와 스킨 부위·주 손(엔티티 데이터 17·18)의 실제 패킷 바이트.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.net.protocol.play.SetEquipment;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerAppearanceSyncTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static byte[] bytes(Packet p) {
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        byte[] out = new byte[buf.readableBytes()];
        buf.readBytes(out);
        buf.release();
        return out;
    }

    private static int item(String name) { return ItemContext.id("minecraft:item", name); }

    @Test
    void setEquipmentWireLayout() {
        int sword = item("minecraft:diamond_sword"), helmet = item("minecraft:iron_helmet");
        var pkt = new SetEquipment(300, List.of(
                new SetEquipment.Entry(EquipmentSlot.MAINHAND, new ItemStack(sword, 1)),
                new SetEquipment.Entry(EquipmentSlot.HEAD, new ItemStack(helmet, 1)),
                new SetEquipment.Entry(EquipmentSlot.OFFHAND, ItemStack.EMPTY)));
        assertEquals(PacketIds.PLAY_CLIENTBOUND_SET_EQUIPMENT, pkt.id());
        ByteBuf exp = Unpooled.buffer();
        Types.writeVarInt(exp, 300);
        exp.writeByte(0x80);          // 주 손(0)|다음 있음
        damageable(exp, sword);
        exp.writeByte(0x85);          // 머리(5)|다음 있음
        damageable(exp, helmet);
        exp.writeByte(1).writeBoolean(false);   // 보조 손(1, 마지막), 빈 스택
        byte[] want = new byte[exp.readableBytes()];
        exp.readBytes(want);
        assertArrayEquals(want, bytes(pkt));
    }

    /** 있음, 번호, 개수 1, 태그 {Damage:0} — 바닐라 ItemStack 생성자는 닳는 아이템에 Damage 0 을 적는다. */
    private static void damageable(ByteBuf b, int item) {
        b.writeBoolean(true);
        Types.writeVarInt(b, item);
        b.writeByte(1);
        b.writeByte(10).writeShort(0);
        b.writeByte(3).writeShort(6);
        b.writeCharSequence("Damage", java.nio.charset.StandardCharsets.UTF_8);
        b.writeInt(0).writeByte(0);
    }

    /** 보는 사람에게 간 set_equipment 만(방어 속성 update_attributes 는 PlayerArmorAttributeTest 가 본다). */
    private static List<SetEquipment> equipmentPackets(PlayerVitalsTest.TestEnv env) {
        return env.trackerPackets.stream().filter(SetEquipment.class::isInstance).map(SetEquipment.class::cast).toList();
    }

    @Test
    void heldItemAndArmorAreBroadcastToTrackersOnlyWhenChanged() {
        var env = new PlayerVitalsTest.TestEnv();
        var p = new Player(9, UUID.randomUUID(), "P9", new ConcurrentEmbeddedChannel());
        p.vitals().env(env);
        assertNull(p.pairingEquipment());
        p.syncEquipment();
        assertTrue(equipmentPackets(env).isEmpty(), "빈 장비는 보내지 않는다");

        p.inventory().set(p.inventory().heldWindowSlot(), new ItemStack(item("minecraft:diamond_sword"), 1));
        p.inventory().set(5, new ItemStack(item("minecraft:iron_helmet"), 1));
        p.syncEquipment();
        assertEquals(1, equipmentPackets(env).size());
        var eq = equipmentPackets(env).get(0);
        assertEquals(List.of(EquipmentSlot.MAINHAND, EquipmentSlot.HEAD), eq.slots().stream().map(SetEquipment.Entry::slot).toList());

        p.syncEquipment();
        assertEquals(1, equipmentPackets(env).size(), "안 바뀌면 다시 보내지 않는다");

        p.inventory().setSelected(1);   // 빈 핫바 칸으로 바꿔 들기 → 주 손이 빈 스택
        p.syncEquipment();
        var eq2 = equipmentPackets(env).get(1);
        assertEquals(1, eq2.slots().size());
        assertEquals(EquipmentSlot.MAINHAND, eq2.slots().get(0).slot());
        assertTrue(eq2.slots().get(0).stack().isEmpty());

        var pair = p.pairingEquipment();
        assertNotNull(pair);
        assertEquals(List.of(EquipmentSlot.HEAD), pair.slots().stream().map(SetEquipment.Entry::slot).toList());
    }

    @Test
    void skinPartsAndMainHandGoToEntityData17And18() {
        var env = new PlayerVitalsTest.TestEnv();
        var ch = new ConcurrentEmbeddedChannel();
        var p = new Player(5, UUID.randomUUID(), "P5", ch);
        p.vitals().env(env);
        p.vitals().joinPackets();   // 접속 때 보낸 체력은 다시 싣지 않는다
        p.syncLivingFlags();
        assertNull(p.pairingData(), "기본값(스킨 0·오른손)은 보내지 않는다");

        p.clientOptions(0x7F, 0);   // 모든 부위, 왼손
        p.syncLivingFlags();
        var d = (SetEntityData) env.trackerPackets.get(env.trackerPackets.size() - 1);
        // 엔티티 5, [17, byte 직렬화기 0, 0x7F], [18, 0, 0(왼손)], 끝 0xFF
        byte[] exp = {5, 17, 0, 0x7F, 18, 0, 0, (byte) 0xFF};
        assertArrayEquals(exp, bytes(d));
        assertArrayEquals(exp, bytes(p.pairingData()));

        assertSingle(exp, selfEntityData(ch), "본인에게도 17·18 이 간다");

        int n = env.trackerPackets.size();
        p.syncLivingFlags();
        assertEquals(n, env.trackerPackets.size(), "안 바뀌면 다시 보내지 않는다");

        // 죽은 뒤 리스폰: 클라는 기본값 엔티티를 새로 만든다 — 같은 값이라도 다시 보낸다
        p.markEntityDataResend();
        p.syncLivingFlags();
        assertEquals(n + 1, env.trackerPackets.size());
        assertArrayEquals(exp, bytes(env.trackerPackets.get(n)));
        assertSingle(exp, selfEntityData(ch), "리스폰 뒤 본인에게 17·18 을 다시 보낸다");
        assertArrayEquals(exp, bytes(p.pairingData()));
    }

    @Test
    void respawnWithAllDefaultsClearsPairingSnapshot() {
        var env = new PlayerVitalsTest.TestEnv();
        var p = new Player(6, UUID.randomUUID(), "P6", new ConcurrentEmbeddedChannel());
        p.vitals().env(env);
        p.sneaking(true);
        p.syncLivingFlags();
        assertNotNull(p.pairingData());
        p.sneaking(false);
        p.markEntityDataResend();
        p.syncLivingFlags();
        assertNull(p.pairingData(), "전부 기본값이면 페어링 데이터도 없다");
    }

    private static void assertSingle(byte[] exp, List<byte[]> got, String msg) {
        assertEquals(1, got.size(), msg);
        assertArrayEquals(exp, got.get(0), msg);
    }

    /** 본인 채널로 나간 set_entity_data(0x58) 들의 본문 바이트. */
    private static List<byte[]> selfEntityData(EmbeddedChannel ch) {
        ch.runPendingTasks();
        List<byte[]> out = new java.util.ArrayList<>();
        Object o;
        while ((o = ch.readOutbound()) != null) {
            ByteBuf b = (ByteBuf) o;
            if (org.domi.furnace.server.net.io.Types.readVarInt(b) == SetEntityData.ID) {
                byte[] body = new byte[b.readableBytes()];
                b.readBytes(body);
                out.add(body);
            }
            b.release();
        }
        return out;
    }
}
