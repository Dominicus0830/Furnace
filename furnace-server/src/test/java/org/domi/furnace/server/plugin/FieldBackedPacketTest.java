// 필드 기반 타입 레코드(FieldBacked): 와이어는 범용 코덱 그대로이고 레코드가 그 위에 얹힌다. 왕복·고정 바이트·필드 나열.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketField;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes.Clientbound;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.particle.Particle;
import org.domi.furnace.api.scoreboard.NumberFormat;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.packet.clientbound.*;
import org.domi.furnace.server.plugin.packet.ProtocolTable;
import org.junit.jupiter.api.Test;

class FieldBackedPacketTest {

    private final ProtocolTable table = new ProtocolTable(() -> null);

    /** 바이트 기대값의 등록 번호는 바닐라 표의 것이다 — 앞서 돈 시험이 데이터 팩(paper:raw 등)을 더한 표를 전역 ItemContext 에 남겨도 바닐라 표로. */
    @org.junit.jupiter.api.BeforeEach
    void vanillaRegistries() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt")));
    }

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
    void bossEventOperations() {
        var id = new java.util.UUID(0x1122334455667788L, 0x99AABBCCDDEEFF00L);
        String hex = "112233445566778899aabbccddeeff00";
        var add = new ClientboundBossEventPacket(id, new ClientboundBossEventPacket.Add(Text.text("Hi"), 0.5f, BossBar.Color.PURPLE, BossBar.Overlay.NOTCHED_20,
                true, false, true));
        assertEquals(hex + "0008000248693f000000050405", ByteBufUtil.hexDump(body(add)), "GenericHandPacketTest 의 바닐라 바이트");
        assertEquals(hex + "01", ByteBufUtil.hexDump(body(new ClientboundBossEventPacket(id, new ClientboundBossEventPacket.Remove()))));
        assertEquals(hex + "040600", ByteBufUtil.hexDump(body(new ClientboundBossEventPacket(id,
                new ClientboundBossEventPacket.UpdateStyle(BossBar.Color.WHITE, BossBar.Overlay.PROGRESS)))));
        assertEquals(hex + "0502", ByteBufUtil.hexDump(body(new ClientboundBossEventPacket(id, new ClientboundBossEventPacket.UpdateProperties(false, true, false)))));
        roundTrip(add);
        for (ClientboundBossEventPacket.Operation op : List.of(new ClientboundBossEventPacket.Remove(), new ClientboundBossEventPacket.UpdateProgress(0.25f),
                new ClientboundBossEventPacket.UpdateName(Text.text("n")), new ClientboundBossEventPacket.UpdateStyle(BossBar.Color.RED, BossBar.Overlay.NOTCHED_6),
                new ClientboundBossEventPacket.UpdateProperties(true, true, false))) {
            roundTrip(new ClientboundBossEventPacket(id, op));
        }
        assertEquals("UPDATE_PROGRESS", ((org.domi.furnace.api.packet.PacketStruct) new ClientboundBossEventPacket(id,
                new ClientboundBossEventPacket.UpdateProgress(1f)).get("operation")).get("type"), "이름으로 읽기도 범용과 같다");
    }

    @Test
    void levelParticlesCarryEveryParticleShape() {
        var dust = new ClientboundLevelParticlesPacket(true, 1.5, -2.25, 1e7, 0.1f, 0.2f, 0.3f, 1f, 12, new Particle.Dust(1f, 0.5f, 0f, 2.5f));
        assertEquals("013ff8000000000000c002000000000000416312d0000000003dcccccd3e4ccccd3e99999a3f8000000000000c0d3f8000003f0000000000000040200000",
                ByteBufUtil.hexDump(body(dust)), "GenericComplexPacketTest 의 바닐라 바이트");
        var toEntity = new ClientboundLevelParticlesPacket(false, 0, 0, 0, 0f, 0f, 0f, 0f, 0, Particle.Vibration.toEntity(42, 1.62f, 5));
        assertEquals("0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000002d012a3fcf5c2905", ByteBufUtil.hexDump(body(toEntity)));
        for (Particle p : List.of(Particle.of("flame"), Particle.block("minecraft:falling_dust", org.domi.furnace.api.world.BlockData.of("minecraft:sand")),
                Particle.dustTransition(0xFF0000, 0x00FF00, 0.5f), Particle.entityEffect(0x80FF00FF), Particle.item(new org.domi.furnace.api.item.ItemStack("minecraft:apple", 1)),
                new Particle.SculkCharge(0.5f), new Particle.Shriek(9), Particle.Vibration.toBlock(new BlockPos(1, 2, 3), 20), Particle.Vibration.toEntity(7, 0.5f, 3))) {
            roundTrip(new ClientboundLevelParticlesPacket(p, 1, 2, 3, 4));
        }
    }

    @Test
    void relativeMovesAndLinks() {
        var posRot = new ClientboundMoveEntityPosRotPacket(300, (short) 1, (short) -2, (short) 3, (byte) -128, (byte) 64, false);
        assertEquals("ac020001fffe0003804000", ByteBufUtil.hexDump(body(posRot)), "GenericHandPacketTest 의 바닐라 바이트");
        roundTrip(posRot);
        assertEquals("ac020001fffe000301", ByteBufUtil.hexDump(body(new ClientboundMoveEntityPosPacket(300, (short) 1, (short) -2, (short) 3, true))));
        assertEquals("05804001", ByteBufUtil.hexDump(body(new ClientboundMoveEntityRotPacket(5, (byte) -128, (byte) 64, true))));
        roundTrip(new ClientboundMoveEntityPosPacket(7, Short.MIN_VALUE, (short) 0, Short.MAX_VALUE, false));
        roundTrip(new ClientboundMoveEntityRotPacket(7, (byte) 1, (byte) -1, false));
        assertEquals("0000000700000000", ByteBufUtil.hexDump(body(new ClientboundSetEntityLinkPacket(7, 0))), "i32 두 개");
        roundTrip(new ClientboundSetEntityLinkPacket(7, 9));
        roundTrip(new ClientboundProjectilePowerPacket(7, 0.1));
    }

    @Test
    void viewAndTickPackets() {
        assertEquals("fc", ByteBufUtil.hexDump(body(new ClientboundSetCarriedItemPacket(-4))), "i8");
        assertEquals("0ff8ffffff0f", ByteBufUtil.hexDump(body(new ClientboundSetChunkCacheCenterPacket(15, -8))), "varint 두 개(음수는 5바이트)");
        assertEquals("0c", ByteBufUtil.hexDump(body(new ClientboundSetChunkCacheRadiusPacket(12))));
        assertEquals("0a", ByteBufUtil.hexDump(body(new ClientboundSetSimulationDistancePacket(10))));
        assertTrue(ByteBufUtil.hexDump(body(new ClientboundCooldownPacket("minecraft:apple", 20))).endsWith("14"), "아이템 레지스트리 번호 + 틱(varint 20)");
        assertEquals("41a0000001", ByteBufUtil.hexDump(body(new ClientboundTickingStatePacket(20f, true))));
        assertEquals("05", ByteBufUtil.hexDump(body(new ClientboundTickingStepPacket(5))));
        roundTrip(new ClientboundSetCarriedItemPacket(8));
        roundTrip(new ClientboundSetChunkCacheCenterPacket(-100, 3));
        roundTrip(new ClientboundSetChunkCacheRadiusPacket(32));
        roundTrip(new ClientboundSetSimulationDistancePacket(5));
        roundTrip(new ClientboundCooldownPacket("minecraft:ender_pearl", 20));
        roundTrip(new ClientboundTickingStatePacket(2.5f, false));
        roundTrip(new ClientboundTickingStepPacket(100));
        ClientboundPacket bad = new ClientboundSetCarriedItemPacket(200);   // i8 범위 밖
        assertThrows(IllegalArgumentException.class, () -> table.encode(bad, Unpooled.buffer()));
    }

    @Test
    void orbsContainersChunkBatchesAndCombat() {
        assertEquals("05" + "4000000000000000" + "0000000000000000" + "c008000000000000" + "000a",
                ByteBufUtil.hexDump(body(new ClientboundAddExperienceOrbPacket(5, 2.0, 0.0, -3.0, 10))), "varint id, f64 셋, i16 값");
        assertEquals("", ByteBufUtil.hexDump(body(new ClientboundChunkBatchStartPacket())), "본문 없음");
        assertEquals("", ByteBufUtil.hexDump(body(new ClientboundPlayerCombatEnterPacket())));
        assertEquals("19", ByteBufUtil.hexDump(body(new ClientboundChunkBatchFinishedPacket(25))));
        roundTrip(new ClientboundAddExperienceOrbPacket(5, 2.0, 0.0, -3.0, 10));
        roundTrip(new ClientboundHorseScreenOpenPacket(255, 5, 256));
        roundTrip(new ClientboundContainerSetDataPacket(2, -1, 7));
        roundTrip(new ClientboundChunkBatchStartPacket());
        roundTrip(new ClientboundChunkBatchFinishedPacket(25));
        roundTrip(new ClientboundPlayerCombatEnterPacket());
        roundTrip(new ClientboundPlayerCombatEndPacket(40));
        roundTrip(new ClientboundPlayerCombatKillPacket(7, Text.text("You died")));
        roundTrip(new ClientboundMoveVehiclePacket(1.5, 64, -2.5, 90f, -10f));
        ClientboundPacket bigOrb = new ClientboundAddExperienceOrbPacket(5, 0, 0, 0, 40000);   // i16 범위 밖
        assertThrows(IllegalArgumentException.class, () -> table.encode(bigOrb, Unpooled.buffer()));
    }

    @Test
    void acksPingsChunksBooksAndDifficulty() {
        assertEquals("ac02", ByteBufUtil.hexDump(body(new ClientboundBlockChangedAckPacket(300))));
        assertEquals("00000000075bcd15", ByteBufUtil.hexDump(body(new ClientboundKeepAlivePacket(123456789L))), "i64");
        assertEquals("fffffffb", ByteBufUtil.hexDump(body(new ClientboundPingPacket(-5))), "i32");
        assertEquals("00000064fffffffd", ByteBufUtil.hexDump(body(new ClientboundForgetLevelChunkPacket(-3, 100))), "ChunkPos.asLong: z 위 32비트, x 아래 32비트");
        assertEquals("01", ByteBufUtil.hexDump(body(new ClientboundOpenBookPacket(org.domi.furnace.api.entity.Hand.OFF_HAND))));
        assertEquals("0301", ByteBufUtil.hexDump(body(new ClientboundChangeDifficultyPacket(org.domi.furnace.api.world.Difficulty.HARD, true))), "u8 + bool");
        roundTrip(new ClientboundForgetLevelChunkPacket(-3, 100));
        roundTrip(new ClientboundForgetLevelChunkPacket(Integer.MIN_VALUE, -1));
        roundTrip(new ClientboundChangeDifficultyPacket(org.domi.furnace.api.world.Difficulty.PEACEFUL, false));
        roundTrip(new ClientboundOpenBookPacket(org.domi.furnace.api.entity.Hand.MAIN_HAND));
    }

    @Test
    void statsChatAndCompletions() {
        assertEquals("01000103", ByteBufUtil.hexDump(body(new ClientboundAwardStatsPacket(List.of(new ClientboundAwardStatsPacket.Stat("minecraft:mined", "minecraft:stone", 3))))));
        roundTrip(new ClientboundAwardStatsPacket(List.of(new ClientboundAwardStatsPacket.Stat("minecraft:custom", "minecraft:jump", 300))));
        assertThrows(IllegalArgumentException.class, () -> table.encode(new ClientboundAwardStatsPacket(List.of(
                new ClientboundAwardStatsPacket.Stat("minecraft:mined", "minecraft:stone", 1), new ClientboundAwardStatsPacket.Stat("mined", "stone", 2))), Unpooled.buffer()), "같은 통계 두 번");
        assertEquals("2a", ByteBufUtil.hexDump(body(new ClientboundDeleteChatPacket(MessageSignaturePacked.cached(41)))));
        roundTrip(new ClientboundDeleteChatPacket(MessageSignaturePacked.full(new byte[256])));
        assertThrows(IllegalArgumentException.class, () -> MessageSignaturePacked.cached(-1), "id -1 은 서명 전체가 있어야 한다");
        assertThrows(IllegalArgumentException.class, () -> table.encode(new ClientboundDeleteChatPacket(MessageSignaturePacked.cached(128)), Unpooled.buffer()), "서명 캐시는 127 까지");
        Text hi = Text.text("Hi");
        assertEquals("0800024869050800024869010800024869", ByteBufUtil.hexDump(body(new ClientboundDisguisedChatPacket(hi, new ChatTypeBound("minecraft:say_command", hi, Optional.of(hi))))));
        roundTrip(new ClientboundDisguisedChatPacket(hi, new ChatTypeBound("minecraft:chat", hi)));
        assertEquals("010201610162", ByteBufUtil.hexDump(body(new ClientboundCustomChatCompletionsPacket(ClientboundCustomChatCompletionsPacket.Action.REMOVE, List.of("a", "b")))));
        roundTrip(new ClientboundCustomChatCompletionsPacket(ClientboundCustomChatCompletionsPacket.Action.SET, List.of()));
    }

    @Test
    void signedPlayerChat() {
        Text hi = Text.text("Hi");
        var chat = new ClientboundPlayerChatPacket(new java.util.UUID(1L, 2L), 5, Optional.empty(),
                new ClientboundPlayerChatPacket.Body("yo", 1000L, 7L, List.of(MessageSignaturePacked.cached(3))), Optional.of(hi),
                ChatFilterMask.partially(new long[] {5L}), new ChatTypeBound("minecraft:chat", hi));
        roundTrip(chat);
        roundTrip(new ClientboundPlayerChatPacket(new java.util.UUID(1L, 2L), 0, Optional.of(new byte[256]),
                new ClientboundPlayerChatPacket.Body("", 0L, 0L, List.of()), Optional.empty(), ChatFilterMask.PASS_THROUGH, new ChatTypeBound("minecraft:chat", hi)));
        assertThrows(IllegalArgumentException.class, () -> new ChatFilterMask(ChatFilterMask.Type.PASS_THROUGH, Optional.of(new long[1])), "mask 는 부분 거름일 때만");
        assertThrows(IllegalArgumentException.class, () -> table.encode(new ClientboundPlayerChatPacket(new java.util.UUID(1L, 2L), 0, Optional.empty(),
                new ClientboundPlayerChatPacket.Body("x".repeat(257), 0L, 0L, List.of()), Optional.empty(), ChatFilterMask.PASS_THROUGH, new ChatTypeBound("minecraft:chat", hi)),
                Unpooled.buffer()), "본문은 256자까지");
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

    @Test
    void positionDamageAndEntitySound() {
        var pos = new ClientboundPlayerPositionPacket(1.5, 64, -2.5, 90f, -10f, java.util.EnumSet.of(ClientboundPlayerPositionPacket.Relative.X, ClientboundPlayerPositionPacket.Relative.Y_ROT), 5);
        roundTrip(pos);
        assertEquals("3ff80000000000004050000000000000c004000000000000" + "42b40000c1200000" + "0905", ByteBufUtil.hexDump(body(pos)), "xyz f64 + 회전 f32 + 상대 비트(X=1, Y_ROT=8) + id varint");
        roundTrip(new ClientboundPlayerPositionPacket(0, 0, 0, 0f, 0f, java.util.Set.of(), 1));
        roundTrip(new ClientboundDamageEventPacket(7, "minecraft:fall", -1, -1, null));
        roundTrip(new ClientboundDamageEventPacket(7, "minecraft:player_attack", 3, 4, new double[]{1, 2, 3}));
        assertEquals("07", ByteBufUtil.hexDump(body(new ClientboundDamageEventPacket(7, "minecraft:in_fire", -1, -1, null))).substring(0, 2));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundDamageEventPacket(1, "minecraft:fall", -2, -1, null));
        var snd = new ClientboundSoundEntityPacket("minecraft:entity.pig.ambient", org.domi.furnace.api.world.SoundCategory.NEUTRAL, 9, 1f, 0.5f, 99L);
        roundTrip(snd);
        roundTrip(new ClientboundSoundEntityPacket("myplugin:boom", org.domi.furnace.api.world.SoundCategory.MASTER, 1, 1f, 1f, 0L));
        roundTrip(new ClientboundSoundEntityPacket("minecraft:entity.pig.ambient", true, null, org.domi.furnace.api.world.SoundCategory.MASTER, 1, 1f, 1f, 0L));
        roundTrip(new ClientboundSoundEntityPacket("minecraft:entity.pig.ambient", false, 24.5f, org.domi.furnace.api.world.SoundCategory.VOICE, 1, 1f, 1f, 0L));
    }

    @Test
    void sectionBlocksAndExplosion() {
        var sec = new ClientboundSectionBlocksUpdatePacket(0x123456789L, List.of((short) 0, (short) 4095), List.of(org.domi.furnace.api.world.BlockData.of("minecraft:stone"), org.domi.furnace.api.world.BlockData.AIR));
        roundTrip(sec);
        roundTrip(new ClientboundSectionBlocksUpdatePacket(0L, List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundSectionBlocksUpdatePacket(0L, List.of((short) 1), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundSectionBlocksUpdatePacket(0L, List.of((short) 4096), List.of(org.domi.furnace.api.world.BlockData.AIR)));
        var ex = new ClientboundExplodePacket(-10.5, 64, 3.99, 4f, List.of(new BlockPos(-11, 64, 3), new BlockPos(-138, 191, -124)), 0.1f, 0.2f, -0.3f,
                ClientboundExplodePacket.BlockInteraction.DESTROY, Particle.of("minecraft:explosion"), Particle.of("minecraft:explosion_emitter"),
                "minecraft:entity.generic.explode", false, null);
        roundTrip(ex);
        roundTrip(new ClientboundExplodePacket(0, 0, 0, 1f, List.of(), 0f, 0f, 0f, ClientboundExplodePacket.BlockInteraction.KEEP, Particle.of("minecraft:explosion"),
                Particle.of("minecraft:explosion"), "myplugin:boom", true, 12.5f));
        assertThrows(IllegalArgumentException.class, () -> body(new ClientboundExplodePacket(0, 0, 0, 1f, List.of(new BlockPos(128, 0, 0)), 0f, 0f, 0f,
                ClientboundExplodePacket.BlockInteraction.KEEP, Particle.of("minecraft:explosion"), Particle.of("minecraft:explosion"), "minecraft:entity.generic.explode", false, null)));
    }

    @Test
    void simpleStatusPackets() {
        roundTrip(new ClientboundPlayerAbilitiesPacket(true, false, true, true, 0.05f, 0.1f));
        assertEquals("0d3d4ccccd3dcccccd", ByteBufUtil.hexDump(body(new ClientboundPlayerAbilitiesPacket(true, false, true, true, 0.05f, 0.1f))), "GenericHandPacketTest 의 바닐라 바이트");
        roundTrip(new ClientboundStopSoundPacket(java.util.Optional.of(org.domi.furnace.api.world.SoundCategory.HOSTILE), java.util.Optional.of("minecraft:entity.pig.ambient")));
        roundTrip(new ClientboundStopSoundPacket(java.util.Optional.empty(), java.util.Optional.empty()));
        assertEquals("00", ByteBufUtil.hexDump(body(new ClientboundStopSoundPacket(java.util.Optional.empty(), java.util.Optional.empty()))));
        roundTrip(new ClientboundPongResponsePacket(123456789L));
        roundTrip(new ClientboundDebugSamplePacket(new long[]{1, 2, 3}, ClientboundDebugSamplePacket.Type.TICK_TIME));
        roundTrip(new ClientboundResourcePackPopPacket(java.util.Optional.empty()));
        roundTrip(new ClientboundResourcePackPopPacket(java.util.Optional.of(java.util.UUID.randomUUID())));
        roundTrip(new ClientboundSelectAdvancementsTabPacket(java.util.Optional.of("minecraft:story/root")));
        roundTrip(new ClientboundTransferPacket("play.example.com", 25566));
        roundTrip(new ClientboundStartConfigurationPacket());
        roundTrip(new ClientboundCookieRequestPacket("myplugin:session"));
        roundTrip(new ClientboundStoreCookiePacket("myplugin:session", new byte[]{1, 2, 3}));
        roundTrip(new ClientboundTagQueryPacket(5, java.util.Optional.of(new NbtCompound().put("a", 1))));
        roundTrip(new ClientboundBlockEntityDataPacket(new BlockPos(1, -5, 9), "minecraft:vault", new NbtCompound()));
        roundTrip(ClientboundPlayerLookAtPacket.atPoint(ClientboundPlayerLookAtPacket.Anchor.EYES, 1, 2, 3));
        roundTrip(new ClientboundPlayerLookAtPacket(ClientboundPlayerLookAtPacket.Anchor.FEET, 0, 0, 0, 77, ClientboundPlayerLookAtPacket.Anchor.EYES));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundPlayerLookAtPacket(ClientboundPlayerLookAtPacket.Anchor.FEET, 0, 0, 0, 77, null));
        roundTrip(new ClientboundServerDataPacket(Text.text("motd"), null));
        roundTrip(new ClientboundServerDataPacket(Text.text("motd"), new byte[]{9, 8}));
    }

    @Test
    void contentLinksAndReportDetails() {
        roundTrip(new ClientboundContainerSetContentPacket(2, 7, List.of(new org.domi.furnace.api.item.ItemStack("minecraft:diamond", 3), org.domi.furnace.api.item.ItemStack.EMPTY), org.domi.furnace.api.item.ItemStack.EMPTY));
        roundTrip(new ClientboundContainerSetContentPacket(0, 0, List.of(), org.domi.furnace.api.item.ItemStack.EMPTY));
        var links = new ClientboundServerLinksPacket(List.of(new ClientboundServerLinksPacket.Link(ClientboundServerLinksPacket.Known.ANNOUNCEMENTS, null, "https://a"),
                new ClientboundServerLinksPacket.Link(null, Text.text("Hi"), "https://b")));
        roundTrip(links);
        assertEquals("0201090968747470733a2f2f610008", ByteBufUtil.hexDump(body(links)).substring(0, 30), "GenericHandPacketTest 의 바닐라 바이트 앞부분");
        assertThrows(IllegalArgumentException.class, () -> new ClientboundServerLinksPacket.Link(ClientboundServerLinksPacket.Known.NEWS, Text.text("x"), "u"));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundServerLinksPacket.Link(null, null, "u"));
        assertEquals("0106706c7567696e0178", ByteBufUtil.hexDump(body(new ClientboundCustomReportDetailsPacket(java.util.Map.of("plugin", "x")))));
        roundTrip(new ClientboundCustomReportDetailsPacket(java.util.Map.of()));
        assertThrows(IllegalArgumentException.class, () -> body(new ClientboundCustomReportDetailsPacket(java.util.Map.of("k".repeat(129), "x"))), "키는 128자까지");
    }

    @Test
    void commandSuggestions() {
        var plain = new org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket(1, 2, 3,
                List.of(new org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket.Suggestion("ab")));
        roundTrip(plain);
        assertEquals("010203010261620" + "0", ByteBufUtil.hexDump(body(plain)), "요청 번호·범위·후보 1개·툴팁 없음");
        roundTrip(new org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket(7, 0, 1, List.of(
                new org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket.Suggestion("x", java.util.Optional.of(Text.text("t"))),
                new org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket.Suggestion("y"))));
    }
}
