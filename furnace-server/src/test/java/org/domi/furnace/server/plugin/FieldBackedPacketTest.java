// 필드 기반 타입 레코드(FieldBacked): 와이어는 범용 코덱 그대로이고 레코드가 그 위에 얹힌다. 왕복·고정 바이트·필드 나열.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketField;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes.Clientbound;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.scoreboard.NumberFormat;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.packet.clientbound.*;
import org.domi.furnace.server.plugin.packet.ProtocolTable;
import org.junit.jupiter.api.Test;

class FieldBackedPacketTest {

    private final ProtocolTable table = new ProtocolTable(() -> null);

    private byte[] body(FieldBacked p) {
        ByteBuf o = Unpooled.buffer();
        table.encode(p, o);
        return ByteBufUtil.getBytes(o);
    }

    private void roundTrip(FieldBacked p) {
        byte[] b = body(p);
        assertEquals(p, table.decode(p.type(), table.ids(p.type())[0], Unpooled.wrappedBuffer(b)));
    }

    @Test
    void roundTripsAndMatchesGenericWire() {
        roundTrip(new ClientboundEntityEventPacket(77, (byte) 9));
        roundTrip(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, 0.25f));
        roundTrip(new ClientboundHurtAnimationPacket(5, 90f));
        roundTrip(new ClientboundBlockDestructionPacket(3, new BlockPos(1, -64, -5), 255));
        roundTrip(new ClientboundSetHealthPacket(6.5f, 14, 2f));
        roundTrip(new ClientboundTabListPacket(Text.text("head"), Text.text("foot")));
        roundTrip(new ClientboundSetPassengersPacket(9, new int[]{7, 8}));
        roundTrip(new ClientboundUpdateMobEffectPacket(7, "minecraft:speed", 1, 200, (byte) 14));
        roundTrip(new ClientboundBlockEventPacket(new BlockPos(1, 2, 3), 1, 2, "minecraft:chest"));
    }

    @Test
    void fixedVanillaBytes() {
        assertEquals("0000004d09", ByteBufUtil.hexDump(body(new ClientboundEntityEventPacket(77, (byte) 9))), "entity_id i32 + event_id byte");
        assertEquals("013f000000", ByteBufUtil.hexDump(body(new ClientboundGameEventPacket(1, 0.5f))), "event u8 + param float");
        assertEquals("09020708", ByteBufUtil.hexDump(body(new ClientboundSetPassengersPacket(9, new int[]{7, 8}))), "vehicle varint + count + ids");
        assertEquals("3f0000001ef30a", ByteBufUtil.hexDump(body(new ClientboundSetExperiencePacket(0.5f, 30, 1395))), "vanilla set_experience frame (GenericHandPacketTest)");
        assertEquals("0542b40000", ByteBufUtil.hexDump(body(new ClientboundHurtAnimationPacket(5, 90f))), "id varint + yaw float");
        assertEquals("40d000000e40000000", ByteBufUtil.hexDump(body(new ClientboundSetHealthPacket(6.5f, 14, 2f))), "health float + food varint + saturation float");
    }

    @Test
    void scoreboardPackets() {
        var fixed = new ClientboundSetScorePacket("Steve", "obj", 7, java.util.Optional.of(Text.text("Hi")), java.util.Optional.of(NumberFormat.fixed(Text.text("Hi"))));
        assertEquals("055374657665036f626a0701080002486901020800024869", ByteBufUtil.hexDump(body(fixed)), "GenericHandPacketTest 의 바닐라 바이트");
        roundTrip(fixed);
        roundTrip(new ClientboundSetScorePacket("a", "o", -3));
        roundTrip(new ClientboundSetScorePacket("a", "o", 1, java.util.Optional.empty(), java.util.Optional.of(NumberFormat.blank())));
        roundTrip(new ClientboundSetScorePacket("a", "o", 1, java.util.Optional.empty(),
                java.util.Optional.of(NumberFormat.styled(new NbtCompound().put("color", "red").put("bold", (byte) 1)))));
        assertEquals("016100", ByteBufUtil.hexDump(body(new ClientboundResetScorePacket("a", java.util.Optional.empty()))), "owner + 없음(모든 목표)");
        roundTrip(new ClientboundResetScorePacket("a", java.util.Optional.of("obj")));
        var shown = new ClientboundSetDisplayObjectivePacket(ClientboundSetDisplayObjectivePacket.Slot.SIDEBAR, "obj");
        assertEquals("01036f626a", ByteBufUtil.hexDump(body(shown)), "DisplaySlot 서수 varint + 이름");
        roundTrip(shown);
        roundTrip(new ClientboundSetDisplayObjectivePacket(ClientboundSetDisplayObjectivePacket.Slot.TEAM_WHITE, ""));
        // 바닐라가 못 읽는 스타일은 레코드로 만들어도 보낼 때 거부된다
        ClientboundPacket bad = new ClientboundSetScorePacket("a", "o", 1, java.util.Optional.empty(),
                java.util.Optional.of(NumberFormat.styled(new NbtCompound().put("color", "notacolor"))));
        assertThrows(IllegalArgumentException.class, () -> table.encode(bad, Unpooled.buffer()));
    }

    @Test
    void objectiveAndTeamPackets() {
        var params = new ClientboundSetObjectivePacket.Parameters(Text.text("Hi"), ClientboundSetObjectivePacket.RenderType.INTEGER,
                java.util.Optional.of(NumberFormat.blank()));
        assertEquals("036f626a020800024869000100", ByteBufUtil.hexDump(body(ClientboundSetObjectivePacket.change("obj", params))), "GenericHandPacketTest 의 바닐라 바이트");
        assertEquals("036f626a01", ByteBufUtil.hexDump(body(ClientboundSetObjectivePacket.remove("obj"))));
        roundTrip(ClientboundSetObjectivePacket.add("o", new ClientboundSetObjectivePacket.Parameters(Text.text("x"), ClientboundSetObjectivePacket.RenderType.HEARTS)));
        roundTrip(ClientboundSetObjectivePacket.change("obj", params));
        roundTrip(ClientboundSetObjectivePacket.remove("obj"));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundSetObjectivePacket("o", ClientboundSetObjectivePacket.Method.REMOVE, java.util.Optional.of(params)));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundSetObjectivePacket("o", ClientboundSetObjectivePacket.Method.ADD, java.util.Optional.empty()));

        Text hi = Text.text("Hi");
        var team = new ClientboundSetPlayerTeamPacket.Parameters(hi, ClientboundSetPlayerTeamPacket.ALLOW_FRIENDLY_FIRE | ClientboundSetPlayerTeamPacket.SEE_FRIENDLY_INVISIBLES,
                "hideForOtherTeams", "never", "RESET", hi, Text.empty());
        assertEquals("047465616d000800024869031168696465466f724f746865725465616d73056e657665721508000248690800000205537465766504416c6578",
                ByteBufUtil.hexDump(body(ClientboundSetPlayerTeamPacket.add("team", team, List.of("Steve", "Alex")))), "GenericHandPacketTest 의 바닐라 바이트");
        assertEquals("047465616d01", ByteBufUtil.hexDump(body(ClientboundSetPlayerTeamPacket.remove("team"))));
        assertEquals("047465616d0401055374657665", ByteBufUtil.hexDump(body(ClientboundSetPlayerTeamPacket.leave("team", List.of("Steve")))));
        roundTrip(ClientboundSetPlayerTeamPacket.add("team", team, List.of()));
        roundTrip(ClientboundSetPlayerTeamPacket.change("team", team));
        roundTrip(ClientboundSetPlayerTeamPacket.join("team", List.of("Steve", "Alex")));
        roundTrip(ClientboundSetPlayerTeamPacket.remove("team"));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundSetPlayerTeamPacket("t", ClientboundSetPlayerTeamPacket.Method.CHANGE, java.util.Optional.of(team), List.of("x")),
                "CHANGE 는 선수 목록을 싣지 않는다");
        assertThrows(IllegalArgumentException.class, () -> new ClientboundSetPlayerTeamPacket("t", ClientboundSetPlayerTeamPacket.Method.JOIN, java.util.Optional.of(team), List.of()));
        ClientboundPacket longRule = ClientboundSetPlayerTeamPacket.change("t", new ClientboundSetPlayerTeamPacket.Parameters(hi, 0, "x".repeat(41), "always", "RED", hi, hi));
        assertThrows(IllegalArgumentException.class, () -> table.encode(longRule, Unpooled.buffer()), "바닐라는 40자까지 읽는다");
    }

    @Test
    void fieldListStaysThePlainSnakeCaseList() {
        assertEquals(List.of("event", "param"), table.fields(Clientbound.GAME_EVENT).stream().map(PacketField::name).toList());
        assertTrue(table.readable(Clientbound.TAB_LIST));
    }

    @Test
    void badFieldShapeIsRejected() {
        ClientboundPacket p = new ClientboundGameEventPacket(300, 0f);   // u8 범위 밖
        assertThrows(IllegalArgumentException.class, () -> table.encode(p, Unpooled.buffer()));
    }
}
