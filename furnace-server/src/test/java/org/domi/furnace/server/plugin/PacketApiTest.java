// 패킷 API: 1.21.1 id 표가 서버 패킷 클래스와 맞는지, 타입 래퍼 왕복, 보내기·가로채기(바꾸기·취소·관찰)·받은 것처럼 넣기·등록 해제.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.event.EventSubscription;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.Packet;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.ServerboundPacket;
import org.domi.furnace.api.packet.clientbound.*;
import org.domi.furnace.api.packet.serverbound.*;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.SoundCategory;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.PacketTap;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.BlockUpdate;
import org.domi.furnace.server.net.protocol.play.GameEvent;
import org.domi.furnace.server.net.protocol.play.SystemChat;
import org.domi.furnace.server.plugin.packet.ProtocolCodec;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PacketApiTest {

    private static final org.domi.furnace.server.world.BlockRegistry BLOCKS = org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private ProtocolCodec codec;
    private final TestPlugins.Gamma a = new TestPlugins.Gamma();
    private final TestPlugins.Gamma b = new TestPlugins.Gamma();
    private final java.util.Map<Player, EmbeddedChannel> channels = new java.util.HashMap<>();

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

    /** 보낸 프레임들([VarInt id][본문]) 바이트. */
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

    private static byte[] frame(org.domi.furnace.server.net.protocol.Packet p) {
        ByteBuf b = Unpooled.buffer();
        Types.writeVarInt(b, p.id());
        p.write(b);
        return ByteBufUtil.getBytes(b);
    }

    // ------------------------------------------------------------------ 표·왕복

    @Test
    void idTableMatchesServerPacketClasses() {
        assertEquals(132, PacketTypes.all(PacketDirection.CLIENTBOUND).size(), "1.21.4 서버→클라이언트 play 패킷 132종");
        assertEquals(59, PacketTypes.all(PacketDirection.SERVERBOUND).size(), "클라이언트→서버 62종(이동 넷을 하나로)");
        assertEquals(SystemChat.ID, codec.ids(PacketTypes.Clientbound.SYSTEM_CHAT)[0]);
        assertEquals(BlockUpdate.ID, codec.ids(PacketTypes.Clientbound.BLOCK_UPDATE)[0]);
        assertEquals(org.domi.furnace.server.net.protocol.play.AddEntity.ID, codec.ids(PacketTypes.Clientbound.ADD_ENTITY)[0]);
        assertEquals(org.domi.furnace.server.net.protocol.play.TeleportEntity.ID, codec.ids(PacketTypes.Clientbound.TELEPORT_ENTITY)[0]);
        assertEquals(org.domi.furnace.server.net.protocol.play.SoundPacket.ID, codec.ids(PacketTypes.Clientbound.SOUND)[0]);
        assertEquals(org.domi.furnace.server.net.protocol.play.CustomPayloadPacket.ID_PLAY, codec.ids(PacketTypes.Clientbound.CUSTOM_PAYLOAD)[0]);
        assertEquals(org.domi.furnace.server.net.protocol.play.UpdateTagsPlay.ID, codec.ids(PacketTypes.Clientbound.UPDATE_TAGS)[0]);
        assertEquals(0x82, codec.ids(PacketTypes.Clientbound.SERVER_LINKS)[0]);
        assertArrayEquals(new int[]{0x1C, 0x1D, 0x1E, 0x1F}, codec.ids(PacketTypes.Serverbound.MOVE_PLAYER));
        assertEquals(0x3D, codec.ids(PacketTypes.Serverbound.USE_ITEM)[0]);
        assertEquals(0x18, codec.ids(PacketTypes.Serverbound.INTERACT)[0]);
        for (PacketDirection d : PacketDirection.values()) {
            // 1.21.3 에서 없어진 것은 recipe 하나(레시피 책 패킷 셋으로 갈림)
            for (PacketType<?> t : PacketTypes.all(d)) assertTrue(t == PacketTypes.Clientbound.RECIPE || host.packets().isSupported(t), "1.21.3 에 모두 있다: " + t);
        }
        assertSame(PacketTypes.Clientbound.SYSTEM_CHAT, PacketTypes.byName(PacketDirection.CLIENTBOUND, "system_chat"));
        assertNull(PacketTypes.byName(PacketDirection.SERVERBOUND, "system_chat"));
        assertEquals(org.domi.furnace.api.GameVersion.PROTOCOL, host.packets().protocolVersion());
    }

    private static org.domi.furnace.api.packet.PacketStruct emptySlot() { return org.domi.furnace.api.packet.PacketStruct.of().with("type", "minecraft:empty"); }

    private void roundTrip(Packet p) {
        ByteBuf b1 = Unpooled.buffer();
        int id = codec.encode(p, b1);
        PacketType<?> t = p.type().direction() == PacketDirection.CLIENTBOUND ? codec.clientboundType(id) : codec.serverboundType(id);
        assertSame(p.type(), t, "id → 종류");
        byte[] bytes = ByteBufUtil.getBytes(b1);
        ByteBuf in = Unpooled.wrappedBuffer(bytes);
        Packet back = codec.decode(t, id, in);
        assertEquals(0, in.readableBytes(), "본문을 남김없이 읽는다: " + p);
        ByteBuf b2 = Unpooled.buffer();
        assertEquals(id, codec.encode(back, b2));
        assertArrayEquals(bytes, ByteBufUtil.getBytes(b2), "왕복 뒤 같은 바이트: " + p);
    }

    @Test
    void everyTypedPacketRoundTrips() {
        UUID u = UUID.randomUUID();
        List<Packet> all = List.of(
                new ClientboundSystemChatPacket(Text.text("hi", NamedTextColor.RED).append(Text.translatable("chat.type.text", "a", Text.text("b"))), true),
                new ClientboundSetActionBarTextPacket(Text.text("bar")),
                new ClientboundSetTitleTextPacket(Text.text("T")),
                new ClientboundSetSubtitleTextPacket(Text.text("S")),
                new ClientboundDisconnectPacket(Text.text("bye")),
                new ClientboundSetTitlesAnimationPacket(10, 70, 20),
                new ClientboundClearTitlesPacket(true),
                new ClientboundSetTimePacket(1234L, -6000L),
                new ClientboundBlockUpdatePacket(new BlockPos(-5, -60, 300), BlockData.parse("minecraft:oak_stairs[facing=east,half=top]")),
                new ClientboundAddEntityPacket(1000, u, "minecraft:zombie", 1.5, 64, -2.25, 45f, 90f, 90f, 0, 0.5, 0.0, -0.25),
                ClientboundRemoveEntitiesPacket.of(1, 2, 300000),
                new ClientboundTeleportEntityPacket(7, 1, 2, 3, -90f, 22.5f, true),
                new ClientboundSetEntityMotionPacket(7, 0.125, -1, 3.0),
                new ClientboundRotateHeadPacket(7, 180f),
                new ClientboundAnimatePacket(7, ClientboundAnimatePacket.Animation.CRITICAL_HIT),
                new ClientboundSoundPacket("minecraft:entity.experience_orb.pickup", null, SoundCategory.PLAYERS, 1, 2, 3, 0.5f, 1.2f, 99L),
                new ClientboundSoundPacket("mypack:custom.boom", 32f, SoundCategory.AMBIENT, 1, 2, 3, 1f, 1f, 5L),
                new ClientboundCustomPayloadPacket("x:y", new byte[]{1, 2, 3}),
                new ClientboundEntityEventPacket(7, (byte) 3), new ClientboundGameEventPacket(7, 0.5f), new ClientboundHurtAnimationPacket(7, 45f),
                new ClientboundBlockDestructionPacket(7, new BlockPos(1, 2, 3), 4), new ClientboundSetHealthPacket(20f, 20, 5f),
                new ClientboundTabListPacket(Text.text("h"), Text.text("f")),
                new ClientboundUpdateMobEffectPacket(7, "minecraft:speed", 1, 200, (byte) 14), new ClientboundRemoveMobEffectPacket(7, "minecraft:speed"),
                new ClientboundTakeItemEntityPacket(8, 7, 3), new ClientboundSetPassengersPacket(9, new int[]{7, 8}),
                new ClientboundOpenSignEditorPacket(new BlockPos(1, 2, 3), false), new ClientboundBlockEventPacket(new BlockPos(1, 2, 3), 1, 2, "minecraft:chest"),
                new ClientboundLevelEventPacket(2001, new BlockPos(1, 2, 3), 5, false),
                new ClientboundSetDefaultSpawnPositionPacket("minecraft:overworld", new BlockPos(1, 2, 3), 90f, 10f), new ClientboundSetExperiencePacket(0.5f, 30, 1395),
                new ClientboundSetEquipmentPacket(7, List.of(new ClientboundSetEquipmentPacket.Entry(ClientboundSetEquipmentPacket.Slot.HEAD,
                        new org.domi.furnace.api.item.ItemStack("minecraft:diamond_helmet", 1)))),
                new ClientboundUpdateAttributesPacket(7, List.of(new ClientboundUpdateAttributesPacket.Attribute("minecraft:max_health", 20.0,
                        List.of(new ClientboundUpdateAttributesPacket.Modifier("minecraft:test", -4.0, ClientboundUpdateAttributesPacket.Operation.ADD_VALUE))))),
                new ClientboundSetBorderSizePacket(100.5), new ClientboundSetBorderCenterPacket(1.5, -2.5), new ClientboundSetBorderLerpSizePacket(10, 20, 5000L),
                new ClientboundSetBorderWarningDistancePacket(7), new ClientboundSetBorderWarningDelayPacket(15),
                new ClientboundInitializeBorderPacket(0, 0, 100, 200, 1000L, 29999984, 5, 15),
                new ClientboundSetScorePacket("Steve", "obj", 7, java.util.Optional.of(Text.text("S")), java.util.Optional.of(org.domi.furnace.api.scoreboard.NumberFormat.blank())),
                new ClientboundResetScorePacket("Steve", java.util.Optional.empty()),
                new ClientboundSetDisplayObjectivePacket(ClientboundSetDisplayObjectivePacket.Slot.BELOW_NAME, "obj"),
                ClientboundSetObjectivePacket.add("obj", new ClientboundSetObjectivePacket.Parameters(Text.text("O"), ClientboundSetObjectivePacket.RenderType.HEARTS)),
                ClientboundSetPlayerTeamPacket.join("team", List.of("Steve")),
                new ClientboundBossEventPacket(u, new ClientboundBossEventPacket.Add(Text.text("B"), 0.75f, org.domi.furnace.api.bossbar.BossBar.Color.BLUE,
                        org.domi.furnace.api.bossbar.BossBar.Overlay.NOTCHED_10, false, true, false)),
                new ClientboundLevelParticlesPacket(org.domi.furnace.api.particle.Particle.dust(0xFF8000, 1.5f), 1, 2, 3, 4),
                new ClientboundMoveEntityPosPacket(7, (short) 4096, (short) 0, (short) -4096, true),
                new ClientboundMoveEntityPosRotPacket(7, (short) 1, (short) 2, (short) 3, (byte) 64, (byte) -32, false),
                new ClientboundMoveEntityRotPacket(7, (byte) 64, (byte) -32, true),
                new ClientboundSetEntityLinkPacket(7, 8), new ClientboundProjectilePowerPacket(7, 0.1),
                new ClientboundSetChunkCacheCenterPacket(1, -1), new ClientboundSetChunkCacheRadiusPacket(10),
                new ClientboundSetSimulationDistancePacket(8), new ClientboundCooldownPacket("minecraft:shield", 100),
                new ClientboundTickingStatePacket(20f, false), new ClientboundTickingStepPacket(1),
                new ClientboundHorseScreenOpenPacket(1, 3, 7), new ClientboundContainerSetDataPacket(1, 0, 200),
                new ClientboundChunkBatchStartPacket(), new ClientboundChunkBatchFinishedPacket(9), new ClientboundPlayerCombatEnterPacket(),
                new ClientboundPlayerCombatEndPacket(20), new ClientboundPlayerCombatKillPacket(7, Text.text("dead")), new ClientboundMoveVehiclePacket(1, 2, 3, 4f, 5f),
                new ClientboundBlockChangedAckPacket(42), new ClientboundKeepAlivePacket(123456789L), new ClientboundPingPacket(-5),
                new ClientboundForgetLevelChunkPacket(-3, 100), new ClientboundOpenBookPacket(Hand.OFF_HAND),
                new ClientboundAwardStatsPacket(java.util.List.of(new ClientboundAwardStatsPacket.Stat("minecraft:custom", "minecraft:jump", 3))),
                new ClientboundDeleteChatPacket(MessageSignaturePacked.cached(5)),
                new ClientboundPlayerChatPacket(java.util.UUID.nameUUIDFromBytes(new byte[] {1}), 2, java.util.Optional.empty(), new ClientboundPlayerChatPacket.Body("hi", 5L, 6L, java.util.List.of()),
                        java.util.Optional.empty(), ChatFilterMask.PASS_THROUGH, new ChatTypeBound("minecraft:chat", Text.text("n"))), new ClientboundDisguisedChatPacket(Text.text("x"), new ChatTypeBound("minecraft:chat", Text.text("n"))),
                new ClientboundCustomChatCompletionsPacket(ClientboundCustomChatCompletionsPacket.Action.ADD, java.util.List.of("a")),
                new ClientboundChangeDifficultyPacket(org.domi.furnace.api.world.Difficulty.HARD, true),
                new ClientboundPlayerPositionPacket(1.5, 64, -2.5, 90f, -10f, java.util.Set.of(ClientboundPlayerPositionPacket.Relative.X, ClientboundPlayerPositionPacket.Relative.X_ROT), 5),
                new ClientboundDamageEventPacket(7, "minecraft:arrow", 3, 4, new double[]{1, 2, 3}),
                new ClientboundPlayerAbilitiesPacket(true, false, true, true, 0.05f, 0.1f),
                new ClientboundStopSoundPacket(Optional.of(org.domi.furnace.api.world.SoundCategory.VOICE), Optional.empty()),
                new ClientboundPongResponsePacket(42L), new ClientboundDebugSamplePacket(new long[]{1, 2}, ClientboundDebugSamplePacket.Type.TICK_TIME),
                new ClientboundResourcePackPopPacket(Optional.empty()), new ClientboundSelectAdvancementsTabPacket(Optional.of("minecraft:story/root")),
                new ClientboundTransferPacket("play.example.com", 25566), new ClientboundStartConfigurationPacket(), new ClientboundCookieRequestPacket("a:b"),
                new ClientboundStoreCookiePacket("a:b", new byte[]{1, 2}), new ClientboundTagQueryPacket(5, Optional.empty()),
                new org.domi.furnace.api.packet.clientbound.ClientboundChunksBiomesPacket(List.of(new org.domi.furnace.api.packet.clientbound.ClientboundChunksBiomesPacket.ChunkBiomeData(5L, new byte[]{1, 2}))),
                new org.domi.furnace.api.packet.clientbound.ClientboundLightUpdatePacket(1, -2, org.domi.furnace.api.packet.PacketStruct.of().with("sky_y_mask", new long[0]).with("block_y_mask", new long[0]).with("empty_sky_y_mask", new long[0]).with("empty_block_y_mask", new long[0]).with("sky_updates", List.of()).with("block_updates", List.of())),
                new org.domi.furnace.api.packet.clientbound.ClientboundLevelChunkWithLightPacket(1, -2, org.domi.furnace.api.packet.PacketStruct.of().with("heightmaps", new org.domi.furnace.api.nbt.NbtCompound()).with("buffer", new byte[0]).with("block_entities_data", List.of()), org.domi.furnace.api.packet.PacketStruct.of().with("sky_y_mask", new long[0]).with("block_y_mask", new long[0]).with("empty_sky_y_mask", new long[0]).with("empty_block_y_mask", new long[0]).with("sky_updates", List.of()).with("block_updates", List.of())),
                new org.domi.furnace.api.packet.clientbound.ClientboundMapItemDataPacket(3, (byte) 1, false, Optional.empty(), Optional.of(new org.domi.furnace.api.packet.clientbound.ClientboundMapItemDataPacket.ColorPatch(2, 1, 0, 0, new byte[]{1, 2}))),
                new org.domi.furnace.api.packet.clientbound.ClientboundMerchantOffersPacket(1, List.of(new org.domi.furnace.api.packet.clientbound.ClientboundMerchantOffersPacket.Offer(new org.domi.furnace.api.item.ItemStack("minecraft:emerald", 3), new org.domi.furnace.api.item.ItemStack("minecraft:bread", 2), Optional.empty(), false, 0, 8, 1, 0, 0.05f, 0)), 2, 10, true, false),
                new org.domi.furnace.api.packet.clientbound.ClientboundUpdateTagsPacket(List.of(new org.domi.furnace.api.packet.clientbound.ClientboundUpdateTagsPacket.RegistryTags("minecraft:block", List.of(new org.domi.furnace.api.packet.clientbound.ClientboundUpdateTagsPacket.Tag("minecraft:logs", List.of(1, 2, 300)))))),
                new org.domi.furnace.api.packet.clientbound.ClientboundUpdateAdvancementsPacket(true, List.of(), List.of("x:a"), List.of(new org.domi.furnace.api.packet.clientbound.ClientboundUpdateAdvancementsPacket.Progress("x:b", List.of(new org.domi.furnace.api.packet.clientbound.ClientboundUpdateAdvancementsPacket.Criterion("c", Optional.of(5L)))))),
                new org.domi.furnace.api.packet.clientbound.ClientboundUpdateRecipesPacket(List.of(), List.of()),
                new org.domi.furnace.api.packet.clientbound.ClientboundCommandsPacket(List.of(new org.domi.furnace.api.packet.clientbound.ClientboundCommandsPacket.Node(org.domi.furnace.api.packet.clientbound.ClientboundCommandsPacket.NodeType.ROOT, false, List.of(1), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
                        new org.domi.furnace.api.packet.clientbound.ClientboundCommandsPacket.Node(org.domi.furnace.api.packet.clientbound.ClientboundCommandsPacket.NodeType.LITERAL, true, List.of(), Optional.empty(), Optional.of("hi"), Optional.empty(), Optional.empty())), 0),
                new org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket(3, 1, 2, List.of(new org.domi.furnace.api.packet.clientbound.ClientboundCommandSuggestionsPacket.Suggestion("a", Optional.of(Text.text("t"))))),
                new ClientboundBlockEntityDataPacket(new org.domi.furnace.api.world.BlockPos(1, 2, 3), "minecraft:sign", new org.domi.furnace.api.nbt.NbtCompound()),
                ClientboundPlayerLookAtPacket.atPoint(ClientboundPlayerLookAtPacket.Anchor.EYES, 1, 2, 3),
                new ClientboundServerDataPacket(Text.text("m"), null),
                new ClientboundContainerSetContentPacket(2, 7, List.of(new org.domi.furnace.api.item.ItemStack("minecraft:diamond", 3), org.domi.furnace.api.item.ItemStack.EMPTY), org.domi.furnace.api.item.ItemStack.EMPTY),
                new ClientboundCustomReportDetailsPacket(java.util.Map.of("plugin", "x")),
                new ClientboundServerLinksPacket(List.of(new ClientboundServerLinksPacket.Link(ClientboundServerLinksPacket.Known.NEWS, null, "https://a"),
                        new ClientboundServerLinksPacket.Link(null, Text.text("Hi"), "https://b"))),
                new ClientboundResourcePackPushPacket(java.util.UUID.fromString("00000000-0000-0000-0000-000000000001"), "https://x", "a".repeat(40), true, Optional.of(Text.text("p"))),
                new ClientboundPlaceGhostRecipePacket(3, org.domi.furnace.api.packet.PacketStruct.of().with("type", "minecraft:stonecutter")
                        .with("input", emptySlot()).with("result", emptySlot()).with("crafting_station", emptySlot())),
                new ClientboundRespawnPacket(new PlayerSpawnInfo("minecraft:overworld", "minecraft:the_nether", 7L, org.domi.furnace.api.entity.GameMode.SURVIVAL,
                        org.domi.furnace.api.entity.GameMode.CREATIVE, false, true, new org.domi.furnace.api.world.GlobalPos("minecraft:overworld", new org.domi.furnace.api.world.BlockPos(1, 2, 3)), 5, 63), (byte) 1),
                new ClientboundLoginPacket(1, false, List.of("minecraft:overworld", "minecraft:the_end"), 20, 8, 8, false, true, false,
                        new PlayerSpawnInfo("minecraft:overworld", "minecraft:overworld", 7L, org.domi.furnace.api.entity.GameMode.CREATIVE, null, false, false, null, 0, 63), false),
                new ClientboundSectionBlocksUpdatePacket(0x123456789L, List.of((short) 0, (short) 4095), List.of(org.domi.furnace.api.world.BlockData.of("minecraft:stone"), org.domi.furnace.api.world.BlockData.AIR)),
                new ClientboundExplodePacket(-10.5, 64, 3.99, 4f, 37, new ClientboundExplodePacket.Knockback(0.1, 0.2, -0.3),
                        org.domi.furnace.api.particle.Particle.of("minecraft:explosion_emitter"), "minecraft:entity.generic.explode", false, null,
                        ClientboundExplodePacket.DEFAULT_BLOCK_PARTICLES),
                new org.domi.furnace.api.packet.clientbound.ClientboundSetHeldSlotPacket(4),
                new ClientboundSoundEntityPacket("minecraft:entity.pig.ambient", org.domi.furnace.api.world.SoundCategory.NEUTRAL, 9, 1f, 0.5f, 99L),
                new ClientboundOpenScreenPacket(3, "minecraft:generic_9x3", Text.text("Shop")),
                new ClientboundContainerSetSlotPacket(0, 5, 36, new org.domi.furnace.api.item.ItemStack("minecraft:diamond", 3)),
                ClientboundSetEntityDataPacket.of(7,
                        ClientboundSetEntityDataPacket.entry(0, ClientboundSetEntityDataPacket.Value.ofByte(0x22)),
                        ClientboundSetEntityDataPacket.entry(2, ClientboundSetEntityDataPacket.Value.ofOptionalText(Text.text("npc", NamedTextColor.GOLD))),
                        ClientboundSetEntityDataPacket.entry(3, ClientboundSetEntityDataPacket.Value.ofBoolean(true)),
                        ClientboundSetEntityDataPacket.entry(6, ClientboundSetEntityDataPacket.Value.ofPose(5)),
                        ClientboundSetEntityDataPacket.entry(8, ClientboundSetEntityDataPacket.Value.ofFloat(1.5f)),
                        ClientboundSetEntityDataPacket.entry(9, ClientboundSetEntityDataPacket.Value.ofInt(300)),
                        ClientboundSetEntityDataPacket.entry(10, ClientboundSetEntityDataPacket.Value.ofLong(1L << 40)),
                        ClientboundSetEntityDataPacket.entry(11, ClientboundSetEntityDataPacket.Value.ofString("s")),
                        ClientboundSetEntityDataPacket.entry(12, ClientboundSetEntityDataPacket.Value.ofText(Text.text("t"))),
                        ClientboundSetEntityDataPacket.entry(13, ClientboundSetEntityDataPacket.Value.ofOptionalText(null))),
                ClientboundPlayerInfoUpdatePacket.add(u, "Npc", List.of(org.domi.furnace.api.entity.ProfileProperty.textures("dGV4", "sig"), new org.domi.furnace.api.entity.ProfileProperty("x", "y", null)),
                        org.domi.furnace.api.entity.GameMode.CREATIVE, true, 12, Text.text("표시")),
                ClientboundPlayerInfoUpdatePacket.latency(u, 80),
                ClientboundPlayerInfoUpdatePacket.listed(u, false),
                new ClientboundPlayerInfoUpdatePacket(java.util.EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.INITIALIZE_CHAT,
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LATENCY), List.of(
                        new ClientboundPlayerInfoUpdatePacket.Entry(u, null, null, null, false, 5, null, new ClientboundPlayerInfoUpdatePacket.ChatSession(
                                UUID.randomUUID(), java.time.Instant.ofEpochMilli(1_800_000_000_000L), rsaKey(), new byte[] {1, 2, 3})),
                        new ClientboundPlayerInfoUpdatePacket.Entry(UUID.randomUUID(), null, null, null, false, 6, null))),
                ClientboundPlayerInfoRemovePacket.of(u, UUID.randomUUID()),
                new ServerboundChatPacket("hello", java.time.Instant.ofEpochMilli(5000), 42L, new byte[256], 3, 0b101),
                new ServerboundChatCommandPacket("gamemode creative"),
                new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN),
                new ServerboundClientInformationPacket("ko_kr", 12, ServerboundClientInformationPacket.ChatVisibility.SYSTEM, true, 0x7F,
                        ServerboundClientInformationPacket.MainArm.LEFT, false, true),
                new ServerboundCustomPayloadPacket("x:y", new byte[]{9}),
                ServerboundInteractPacket.attack(55, true),
                ServerboundInteractPacket.interact(55, Hand.OFF_HAND, false),
                new ServerboundInteractPacket(55, ServerboundInteractPacket.Action.INTERACT_AT, Hand.MAIN_HAND, 0.1f, 1.5f, -0.2f, false),
                ServerboundMovePlayerPacket.position(1, 2, 3, true),
                ServerboundMovePlayerPacket.positionRotation(1, 2, 3, 10f, 20f, false),
                ServerboundMovePlayerPacket.rotation(10f, 20f, true),
                ServerboundMovePlayerPacket.statusOnly(false),
                new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, new BlockPos(1, -2, 3), BlockFace.WEST, 17),
                new ServerboundPlayerCommandPacket(9, ServerboundPlayerCommandPacket.Action.START_RIDING_JUMP, 80),
                new ServerboundSetCarriedItemPacket(4),
                new ServerboundSignUpdatePacket(new BlockPos(0, 70, 0), false, List.of("a", "b", "", "d")),
                new ServerboundSwingPacket(Hand.OFF_HAND),
                new ServerboundUseItemPacket(Hand.MAIN_HAND, 3, 90f, -45f),
                new ServerboundUseItemOnPacket(Hand.MAIN_HAND, new BlockPos(1, 2, 3), BlockFace.UP, 0.5f, 1f, 0.25f, false, 8));
        java.util.Set<PacketType<?>> covered = new java.util.HashSet<>();
        for (Packet p : all) {
            roundTrip(p);
            covered.add(p.type());
        }
        for (PacketDirection d : PacketDirection.values()) {
            // 지금 판에 없는 패킷(recipe 등)의 타입은 남아 있지만 보낼 수 없다
            for (PacketType<?> t : PacketTypes.all(d)) if (t.typed() && host.packets().isSupported(t)) assertTrue(covered.contains(t), "왕복 시험이 빠진 타입 래퍼: " + t);
        }
    }

    @Test
    void decodesServerWrittenEntityDataAndPlayerInfo() {
        UUID u = UUID.randomUUID();
        ByteBuf body = Unpooled.buffer();
        new org.domi.furnace.server.net.protocol.play.SetEntityData(9, List.of(
                new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(0, 0, (byte) 0x20),
                new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(9, 3, 4.5f),
                new org.domi.furnace.server.net.protocol.play.SetEntityData.Item(7, 7, org.domi.furnace.server.entity.ItemStack.EMPTY))).write(body);
        var d = (ClientboundSetEntityDataPacket) codec.decode(PacketTypes.Clientbound.SET_ENTITY_DATA, org.domi.furnace.server.net.protocol.play.SetEntityData.ID, body);
        assertEquals(9, d.entityId());
        assertEquals(new ClientboundSetEntityDataPacket.ByteValue((byte) 0x20), d.entries().get(0).value());
        assertEquals(new ClientboundSetEntityDataPacket.FloatValue(4.5f), d.entries().get(1).value());
        assertEquals(org.domi.furnace.api.item.ItemStack.EMPTY, d.entries().get(2).value().asObject(), "아이템 값도 읽는다(E1)");
        assertFalse(d.hasUnsupported());

        // 이 버전이 모르는 직렬화 번호는 길이를 알 수 없어 거기서 멈춘다 — 다시 보낼 수 없다
        ByteBuf unknown = Unpooled.buffer();
        Types.writeVarInt(unknown, 9);
        unknown.writeByte(0);
        Types.writeVarInt(unknown, 0);
        unknown.writeByte(0x20);
        unknown.writeByte(5);
        Types.writeVarInt(unknown, 99);
        unknown.writeBytes(new byte[] {1, 2, 3});
        var un = (ClientboundSetEntityDataPacket) codec.decode(PacketTypes.Clientbound.SET_ENTITY_DATA, org.domi.furnace.server.net.protocol.play.SetEntityData.ID, unknown);
        assertEquals(new ClientboundSetEntityDataPacket.Unsupported(99), un.entries().get(1).value(), "모르는 종류는 거기서 멈춘다");
        assertTrue(un.hasUnsupported());
        assertThrows(IllegalArgumentException.class, () -> codec.encode(un, Unpooled.buffer()), "읽지 못한 값이 있으면 다시 보낼 수 없다");

        ByteBuf info = Unpooled.buffer();
        new org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate(List.of(new org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate.Entry(u, "Bob",
                List.of(new org.domi.furnace.server.players.GameProfile.Property("textures", "v", "sg")), null, 1, 33, null))).write(info);
        // 서버 쪽 add 는 채팅 세션 초기화 비트를 늘 켠다(없으면 빈 옵션) — 래퍼는 세션 없음(null)으로 읽는다
        var read = (ClientboundPlayerInfoUpdatePacket) codec.decode(PacketTypes.Clientbound.PLAYER_INFO_UPDATE,
                org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate.ID, info);
        assertEquals(java.util.EnumSet.allOf(ClientboundPlayerInfoUpdatePacket.Action.class), read.actions());
        assertEquals(new ClientboundPlayerInfoUpdatePacket.Entry(u, "Bob", List.of(new org.domi.furnace.api.entity.ProfileProperty("textures", "v", "sg")),
                org.domi.furnace.api.entity.GameMode.CREATIVE, true, 33, null, null), read.entries().get(0));
        assertEquals(0, info.readableBytes(), "끝까지 읽었다");
        // 채팅 세션 공개 키가 RSA 가 아니면 보낼 수 없다(바닐라 클라이언트는 읽다 끊는다)
        var bad = new ClientboundPlayerInfoUpdatePacket(java.util.EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.INITIALIZE_CHAT), List.of(
                new ClientboundPlayerInfoUpdatePacket.Entry(u, null, null, null, false, 0, null, new ClientboundPlayerInfoUpdatePacket.ChatSession(
                        UUID.randomUUID(), java.time.Instant.EPOCH, new byte[] {1, 2}, new byte[0]))));
        var e = assertThrows(IllegalArgumentException.class, () -> codec.encode(bad, Unpooled.buffer()));
        assertTrue(e.getMessage().contains("RSA"), e.getMessage());
        // 바닐라 RemoteChatSession.Data 읽기 상한: 공개 키 512, 키 서명 4096 바이트(넘으면 읽기 거절, PR #390 검토 S5)
        for (int[] len : new int[][] {{513, 0, 512}, {512, 4097, 4096}}) {
            ByteBuf over = Unpooled.buffer();
            over.writeByte(1 << ClientboundPlayerInfoUpdatePacket.Action.INITIALIZE_CHAT.ordinal());
            Types.writeVarInt(over, 1);
            Types.writeUuid(over, u);
            over.writeBoolean(true);
            Types.writeUuid(over, UUID.randomUUID());
            over.writeLong(1_800_000_000_000L);
            Types.writeVarInt(over, len[0]);
            over.writeBytes(new byte[len[0]]);
            Types.writeVarInt(over, len[1]);
            over.writeBytes(new byte[len[1]]);
            var ex = assertThrows(IllegalArgumentException.class, () -> codec.decode(PacketTypes.Clientbound.PLAYER_INFO_UPDATE,
                    org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate.ID, over));
            assertTrue(ex.getMessage().contains("max " + len[2]), ex.getMessage());
        }
        assertThrows(IllegalArgumentException.class, () -> new ClientboundPlayerInfoUpdatePacket.ChatSession(UUID.randomUUID(), java.time.Instant.EPOCH,
                new byte[513], new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> new ClientboundPlayerInfoUpdatePacket.ChatSession(UUID.randomUUID(), java.time.Instant.EPOCH,
                new byte[512], new byte[4097]));
    }

    @Test
    void decodesServerPacketsIntoNamedValues() {
        int stone = org.domi.furnace.server.plugin.ApiConvert.stateId(BlockData.of("minecraft:stone"), BLOCKS);
        ByteBuf body = Unpooled.buffer();
        new BlockUpdate(1, 2, 3, stone).write(body);
        var v = (ClientboundBlockUpdatePacket) codec.decode(PacketTypes.Clientbound.BLOCK_UPDATE, BlockUpdate.ID, body);
        assertEquals(new BlockPos(1, 2, 3), v.pos());
        assertEquals(BlockData.of("minecraft:stone"), v.block());
        assertThrows(IllegalArgumentException.class, () -> codec.encode(new ClientboundBlockUpdatePacket(new BlockPos(0, 0, 0), BlockData.of("nope:block")), Unpooled.buffer()));
        assertThrows(IllegalArgumentException.class, () -> codec.encode(GenericPacket.unreadable(PacketTypes.Clientbound.SET_CAMERA), Unpooled.buffer()));
    }

    // ------------------------------------------------------------------ 보내기

    @Test
    void sendPacketWritesSameBytesAsServer() {
        Player p = online("P");
        int stone = org.domi.furnace.server.plugin.ApiConvert.stateId(BlockData.of("minecraft:stone"), BLOCKS);
        host.player(p).sendPacket(new ClientboundBlockUpdatePacket(new BlockPos(4, 5, 6), BlockData.of("stone")));
        host.packets().broadcast(new ClientboundSystemChatPacket(Text.text("all"), false));
        List<byte[]> out = sent(p);
        assertEquals(2, out.size());
        assertArrayEquals(frame(new BlockUpdate(4, 5, 6, stone)), out.get(0));
        assertArrayEquals(frame(new SystemChat(Text.text("all"), false)), out.get(1));
        assertThrows(IllegalArgumentException.class, () -> host.player(p).sendPacket(GenericPacket.of(PacketTypes.Clientbound.SET_CAMERA)));
    }

    // ------------------------------------------------------------------ 가로채기

    @Test
    void outboundListenerCanModifyCancelAndObserve() {
        Player p = online("P");
        List<String> seen = new ArrayList<>();
        host.packets().listen(a, PacketTypes.Clientbound.SYSTEM_CHAT, e -> {
            seen.add("normal:" + e.packet().message().getString());
            if (e.packet().message().getString().equals("secret")) e.setCancelled(true);
            else e.setPacket(e.packet().withMessage(Text.text("[!] " + e.packet().message().getString())));
        });
        host.packets().listen(b, PacketTypes.Clientbound.SYSTEM_CHAT, EventPriority.MONITOR, e -> {
            seen.add("monitor:" + e.packet().message().getString() + (e.isCancelled() ? "(x)" : ""));
            assertThrows(IllegalStateException.class, () -> e.setCancelled(false));
        });
        host.packets().listen(b, PacketTypes.Clientbound.SYSTEM_CHAT, EventPriority.LOWEST, e -> seen.add("lowest"));
        p.send(new SystemChat(Text.text("hello"), false));
        p.send(new SystemChat(Text.text("secret"), false));
        p.send(new org.domi.furnace.server.net.protocol.play.SetTime(1, 2, true));   // 구독 없음 — 그대로
        List<byte[]> out = sent(p);
        assertEquals(List.of("lowest", "normal:hello", "monitor:[!] hello", "lowest", "normal:secret", "monitor:secret(x)"), seen);
        assertEquals(2, out.size());
        assertArrayEquals(frame(new SystemChat(Text.text("[!] hello"), false)), out.get(0));
        assertArrayEquals(frame(new org.domi.furnace.server.net.protocol.play.SetTime(1, 2, true)), out.get(1));
    }

    @Test
    void unreadablePacketsCanBeObservedAndCancelledButNotChanged() {
        Player p = online("P");
        AtomicInteger n = new AtomicInteger();
        host.packets().listen(a, PacketTypes.Clientbound.CONTAINER_CLOSE, e -> {   // 본문이 깨져 범용 코덱이 못 읽는 패킷
            n.incrementAndGet();
            assertFalse(e.packet().readable());
            assertThrows(UnsupportedOperationException.class, () -> e.setPacket(e.packet()));
            e.setCancelled(true);
        });
        p.send(new org.domi.furnace.server.net.protocol.RawPacket(codec.ids(PacketTypes.Clientbound.CONTAINER_CLOSE)[0], new byte[0], null, false));
        assertEquals(List.of(), sent(p));
        assertEquals(1, n.get());
    }

    @Test
    void pluginSentPacketsAreSeenUnlessSilent() {
        Player p = online("P");
        List<Boolean> plugin = new ArrayList<>();
        host.packets().listen(a, PacketTypes.Clientbound.SET_TITLE_TEXT, e -> plugin.add(e.isPluginPacket()));
        host.packets().send(host.player(p), new ClientboundSetTitleTextPacket(Text.text("t")));
        host.packets().sendSilently(host.player(p), new ClientboundSetTitleTextPacket(Text.text("t")));
        assertEquals(2, sent(p).size());
        assertEquals(List.of(true), plugin);
    }

    @Test
    void listenerErrorsDoNotBreakTheConnection() {
        Player p = online("P");
        host.packets().listen(a, PacketTypes.Clientbound.SYSTEM_CHAT, e -> { throw new RuntimeException("시험 예외"); });
        host.packets().listen(b, PacketTypes.Clientbound.SYSTEM_CHAT, e -> e.setPacket(e.packet().withMessage(Text.text("b"))));
        assertThrows(IllegalArgumentException.class, () -> host.packets().listen(a, EventPriority.NORMAL, e -> { }));
        p.send(new SystemChat(Text.text("a"), false));
        assertArrayEquals(frame(new SystemChat(Text.text("b"), false)), sent(p).get(0));
    }

    @Test
    void unsubscribeAndPluginDisableRemoveListeners() {
        Player p = online("P");
        AtomicInteger n = new AtomicInteger();
        EventSubscription s = host.packets().listen(a, PacketTypes.Clientbound.SYSTEM_CHAT, e -> n.incrementAndGet());
        host.packets().listen(b, EventPriority.NORMAL, e -> n.addAndGet(100), PacketTypes.Clientbound.SYSTEM_CHAT, PacketTypes.Clientbound.SET_TIME);
        p.send(new SystemChat(Text.text("1"), false));
        p.send(new org.domi.furnace.server.net.protocol.play.SetTime(1, 2, true));
        sent(p);
        assertEquals(201, n.get());
        s.unsubscribe();
        host.packetsImpl().unregisterAll(b);
        p.send(new SystemChat(Text.text("2"), false));
        assertEquals(1, sent(p).size());
        assertEquals(201, n.get());
    }

    /**
     * 청크 패킷의 write 는 본문을 놓는다 — 리스너가 듣는 탭은 본문을 놓지 않고 읽어, 손대지 않으면 원래 패킷(공유 압축 프레임 길)을, 취소면 한 번만 놓고,
     * 바꾸면 바꾼 것을 보내며 원래 본문을 놓는다(PR #399 검토 R2·S3: 예전엔 취소 때 두 번 놓아 IllegalReferenceCountException).
     */
    @Test
    void chunkListenersKeepCancelAndChangeWithoutReleasingTwice() {
        Player p = online("P");
        ByteBuf raw = Unpooled.buffer();
        raw.writeInt(2);
        raw.writeInt(3);
        raw.writeByte(10);   // 하이트맵: 빈 compound
        raw.writeByte(0);
        for (int i = 0; i < 8; i++) Types.writeVarInt(raw, 0);   // buffer·블록 엔티티·마스크 넷·빛 목록 둘
        byte[] body = ByteBufUtil.getBytes(raw);
        raw.release();
        java.util.concurrent.atomic.AtomicReference<String> mode = new java.util.concurrent.atomic.AtomicReference<>("keep");
        AtomicInteger seen = new AtomicInteger();
        host.packets().listen(a, PacketTypes.Clientbound.LEVEL_CHUNK_WITH_LIGHT, e -> {
            seen.incrementAndGet();
            assertEquals(2, e.packet().x());
            switch (mode.get()) {
                case "cancel" -> e.setCancelled(true);
                case "move" -> e.setPacket(new org.domi.furnace.api.packet.clientbound.ClientboundLevelChunkWithLightPacket(9, e.packet().z(), e.packet().chunkData(), e.packet().lightData()));
                default -> { }
            }
        });
        PacketTap tap = p.channel().attr(PacketTap.KEY).get();
        var keep = org.domi.furnace.server.net.protocol.play.LevelChunkWithLight.ofShared(body);
        assertSame(keep, tap.outbound(keep), "손대지 않으면 원래 패킷 그대로");
        assertEquals(1, keep.body().refCnt(), "본문을 놓지 않았다");
        keep.discard();

        mode.set("cancel");
        var cancelled = new org.domi.furnace.server.net.protocol.play.LevelChunkWithLight(Unpooled.wrappedBuffer(body.clone()));
        assertNull(org.domi.furnace.server.net.io.SharedChunkFrames.encode(p.channel(), cancelled));
        assertEquals(0, cancelled.body().refCnt(), "취소: 한 번만 놓인다");

        mode.set("move");
        var moved = new org.domi.furnace.server.net.protocol.play.LevelChunkWithLight(Unpooled.wrappedBuffer(body.clone()));
        ByteBuf out = (ByteBuf) org.domi.furnace.server.net.io.SharedChunkFrames.encode(p.channel(), moved);
        assertEquals(0, moved.body().refCnt(), "바꿈: 원래 본문을 놓는다");
        assertEquals(org.domi.furnace.server.net.protocol.play.LevelChunkWithLight.ID, Types.readVarInt(out));
        assertEquals(9, out.readInt());
        out.release();
        assertEquals(3, seen.get());
    }

    @Test
    void inboundTapModifiesAndCancels() {
        Player p = online("P");
        PacketTap tap = p.channel().attr(PacketTap.KEY).get();
        host.packets().listen(a, PacketTypes.Serverbound.MOVE_PLAYER, e -> {
            if (!e.packet().hasPosition()) e.setCancelled(true);
            else e.setPacket(ServerboundMovePlayerPacket.position(e.packet().x(), e.packet().y() + 1, e.packet().z(), e.packet().onGround()));
        });
        ByteBuf rot = Unpooled.buffer();
        int rotId = codec.encode(ServerboundMovePlayerPacket.rotation(1, 2, true), rot);
        assertNull(tap.inbound(rotId, rot, false), "취소");
        ByteBuf pos = Unpooled.buffer();
        int posId = codec.encode(ServerboundMovePlayerPacket.position(1, 2, 3, false), pos);
        ByteBuf repl = tap.inbound(posId, pos, false);
        assertNotSame(pos, repl);
        int id = Types.readVarInt(repl);
        assertEquals(posId, id);
        var v = (ServerboundMovePlayerPacket) codec.decode(PacketTypes.Serverbound.MOVE_PLAYER, id, repl);
        assertEquals(3.0, v.y());
        repl.release();
        ByteBuf swing = Unpooled.buffer();
        int swingId = codec.encode(new ServerboundSwingPacket(Hand.MAIN_HAND), swing);
        assertSame(swing, tap.inbound(swingId, swing, false), "구독 없는 종류는 그대로");
        ByteBuf bad = Unpooled.wrappedBuffer(new byte[]{1});
        assertSame(bad, tap.inbound(posId, bad, false), "읽을 수 없는 패킷은 서버 본래 처리에 맡긴다");
    }

    @Test
    void sendRejectsWrongDirectionAndOpaque() {
        Player p = online("P");
        var api = host.player(p);
        assertThrows(IllegalArgumentException.class, () -> host.packets().send(api, GenericPacket.of(PacketTypes.Serverbound.PONG)), "방향이 다르다");
        assertThrows(IllegalArgumentException.class, () -> host.packets().receive(api, GenericPacket.unreadable(PacketTypes.Serverbound.PONG)), "내용 없는 패킷");
        assertThrows(IllegalArgumentException.class, () -> host.packets().receive(api, GenericPacket.of(PacketTypes.Clientbound.SET_CAMERA)), "방향이 다르다");
    }

    // ------------------------------------------------------------------ 번들 (E2)

    private static final byte[] DELIMITER = {0x00};

    @Test
    void sendBundleWrapsPacketsInDelimitersAndListenersSeeEachOne() {
        Player p = online("P");
        List<String> seen = new ArrayList<>();
        host.packets().listen(a, PacketTypes.Clientbound.SET_TITLE_TEXT, e -> {
            seen.add(e.packet().text().getString());
            if (e.packet().text().getString().equals("x")) e.setCancelled(true);   // 안의 하나만 빠진다
        });
        var api = host.player(p);
        host.packets().sendBundle(api, List.of(new ClientboundSetTitleTextPacket(Text.text("a")), new ClientboundSetTitleTextPacket(Text.text("x")),
                new ClientboundSetTitleTextPacket(Text.text("b"))));
        List<byte[]> out = sent(p);
        assertEquals(List.of("a", "x", "b"), seen);
        assertEquals(4, out.size());
        assertArrayEquals(DELIMITER, out.get(0));
        assertArrayEquals(DELIMITER, out.get(3));
        assertArrayEquals(frame(host.packetsImpl().encode(new ClientboundSetTitleTextPacket(Text.text("a")))), out.get(1));
        assertArrayEquals(frame(host.packetsImpl().encode(new ClientboundSetTitleTextPacket(Text.text("b")))), out.get(2));
        host.packets().sendBundle(api, List.of(new ClientboundSetTitleTextPacket(Text.text("c"))));
        assertEquals(3, sent(p).size());
        host.packets().sendBundleSilently(api, List.of(new ClientboundSetTitleTextPacket(Text.text("x"))));
        assertEquals(3, sent(p).size(), "리스너를 거치지 않으면 취소도 없다");
        assertEquals(List.of("a", "x", "b", "c"), seen);
    }

    @Test
    void sendBundleIsAllOrNothingAndChecked() {
        Player p = online("P");
        var api = host.player(p);
        // 둘째가 인코딩되지 않으면(없는 고양이 종류) 첫째도 보내지 않는다
        assertThrows(IllegalArgumentException.class, () -> host.packets().sendBundle(api, List.of(new ClientboundSetTitleTextPacket(Text.text("a")),
                ClientboundSetEntityDataPacket.of(1, ClientboundSetEntityDataPacket.entry(19,
                        ClientboundSetEntityDataPacket.Value.of(org.domi.furnace.api.entity.data.EntityDataType.CAT_VARIANT, "minecraft:nope"))))));
        var delim = assertThrows(IllegalArgumentException.class, () -> host.packets().sendBundle(api, List.of(GenericPacket.of(PacketTypes.Clientbound.BUNDLE_DELIMITER))));
        assertTrue(delim.getMessage().contains("delimiter"), delim.getMessage());
        var many = java.util.Collections.nCopies(org.domi.furnace.api.packet.PacketService.BUNDLE_MAX + 1, (org.domi.furnace.api.packet.ClientboundPacket) new ClientboundSetTitleTextPacket(Text.text("a")));
        assertThrows(IllegalArgumentException.class, () -> host.packets().sendBundle(api, many), "바닐라 클라이언트 상한");
        host.packets().sendBundle(api, List.of());   // 빈 번들은 아무것도 보내지 않는다
        assertEquals(List.of(), sent(p));
    }

    /** 서버 Player.sendBundle: 변장 등으로 상한 가까이 늘면 묶음을 나눈다 — 한 번들이 바닐라 상한을 넘지 않는다. */
    @Test
    void serverBundleSplitsBeforeVanillaLimit() {
        Player p = online("P");
        int n = org.domi.furnace.server.entity.Player.BUNDLE_MAX + 10;
        List<org.domi.furnace.server.net.protocol.Packet> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) list.add(new org.domi.furnace.server.net.protocol.play.SetTime(i, i, true));
        p.sendBundle(list);
        List<byte[]> out = sent(p);
        int inBundle = 0, bundles = 0, max = 0;
        boolean open = false;
        for (byte[] f : out) {
            if (java.util.Arrays.equals(f, DELIMITER)) {
                if (open) { bundles++; max = Math.max(max, inBundle); }
                open = !open;
                inBundle = 0;
            } else {
                assertTrue(open, "번들 밖 패킷이 없다");
                inBundle++;
            }
        }
        assertFalse(open);
        assertEquals(2, bundles);
        assertTrue(max <= org.domi.furnace.server.entity.Player.BUNDLE_MAX, "번들 하나 " + max);
        assertEquals(n + 4, out.size());
    }

    private static String shape(List<byte[]> out) {
        StringBuilder sb = new StringBuilder();
        for (byte[] f : out) sb.append(java.util.Arrays.equals(f, DELIMITER) ? "D" : "p");
        return sb.toString();
    }

    /** 구분자는 리스너를 거치지 않는다 — 구분자 리스너가 취소해도 짝이 맞고, silent 번들은 어떤 리스너도 부르지 않는다(검토 R1). */
    @Test
    void bundleDelimitersBypassListeners() {
        Player p = online("P");
        AtomicInteger seen = new AtomicInteger();
        host.packets().listen(a, PacketTypes.Clientbound.BUNDLE_DELIMITER, e -> {
            seen.incrementAndGet();
            e.setCancelled(true);
        });
        var api = host.player(p);
        // EmbeddedChannel 은 쓰기 도중 대기 작업을 돌려 버리므로(실제 이벤트 루프는 아니다) 번들마다 읽는다
        host.packets().sendBundleSilently(api, List.of(new ClientboundSetTitleTextPacket(Text.text("a")), new ClientboundSetTitleTextPacket(Text.text("b"))));
        assertEquals("DppD", shape(sent(p)));
        host.packets().sendBundle(api, List.of(new ClientboundSetTitleTextPacket(Text.text("c"))));
        assertEquals("DpD", shape(sent(p)));
        assertEquals(0, seen.get());
    }

    /** 번들 도중 쓰기가 예외를 내면 아무것도 쓰지 않는다 — 구분자가 열린 채 남지 않는다(검토 R2). */
    @Test
    void bundleWriteFailureWritesNothing() {
        Player p = online("P");
        org.domi.furnace.server.net.protocol.Packet bad = new org.domi.furnace.server.net.protocol.Packet() {
            @Override public int id() { return 0x68; }
            @Override public void write(ByteBuf buf) { throw new IllegalStateException("쓰기 실패"); }
        };
        p.sendBundle(List.of(new org.domi.furnace.server.net.protocol.play.SetTime(1, 1, true), bad, new org.domi.furnace.server.net.protocol.play.SetTime(2, 2, true)));
        String s;
        try {
            s = shape(sent(p));
        } catch (IllegalStateException e) {   // EmbeddedChannel 은 작업 예외를 runPendingTasks 에서 다시 던진다
            s = shape(sent(p));
        }
        assertEquals("", s);
        p.send(new org.domi.furnace.server.net.protocol.play.SetTime(3, 3, true));
        assertEquals("p", shape(sent(p)), "연결은 계속 쓸 수 있다");
    }

    /** API 상한(4096)인 번들은 쪼개지 않고, 모두 취소된 번들은 보내지 않는다(검토 R3·R4). */
    @Test
    void fullBundleIsNotSplitAndEmptyBundleIsNotSent() {
        Player p = online("P");
        var api = host.player(p);
        var many = java.util.Collections.nCopies(org.domi.furnace.api.packet.PacketService.BUNDLE_MAX, (org.domi.furnace.api.packet.ClientboundPacket) new ClientboundSetTitleTextPacket(Text.text("a")));
        host.packets().sendBundle(api, many);
        String s = shape(sent(p));
        assertEquals(2, s.chars().filter(c -> c == 'D').count(), "상한 이하 번들은 한 번들");
        assertEquals(org.domi.furnace.api.packet.PacketService.BUNDLE_MAX + 2, s.length());
        host.packets().listen(a, PacketTypes.Clientbound.SET_TITLE_TEXT, e -> e.setCancelled(true));
        host.packets().sendBundle(api, List.of(new ClientboundSetTitleTextPacket(Text.text("x"))));
        assertEquals("", shape(sent(p)), "모두 취소되면 빈 번들도 보내지 않는다");
    }

    private static byte[] rsaKey() {
        try {
            var g = java.security.KeyPairGenerator.getInstance("RSA");
            g.initialize(1024);
            return g.generateKeyPair().getPublic().getEncoded();
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
