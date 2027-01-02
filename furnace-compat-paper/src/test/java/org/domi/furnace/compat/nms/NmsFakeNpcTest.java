package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.ImmutableList;
import com.mojang.authlib.GameProfile;
import io.papermc.paper.adventure.PaperAdventure;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * NPC 플러그인(FancyNpcs 모양)이 쓰는 길: 월드에 넣지 않은 가짜 플레이어·엔티티를 만들어 값을 바꾼 뒤 그 값으로 패킷을 짓는다.
 * 바닐라는 객체의 값만 바뀌고 예외가 없다 — 예외가 나면 NPC 전용 스레드가 삼켜 NPC 가 조용히 안 보인다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsFakeNpcTest {

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Builder");
        server.tick(3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    private ServerPlayer npc() {
        return new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "Npc"), ClientInformation.createDefault());
    }

    @Test
    void aFakePlayerTakesPositionAndRotationLikeAPlainObject() {
        ServerPlayer npc = npc();
        npc.setPos(3.5, 70, -8.5);
        npc.setRot(90.0F, 10.0F);
        npc.setYHeadRot(45.0F);
        assertEquals(3.5, npc.getX());
        assertEquals(70.0, npc.getY());
        assertEquals(-8.5, npc.getZ());
        assertEquals(90.0F, npc.getYRot());
        assertEquals(10.0F, npc.getXRot());
        assertEquals(45.0F, npc.getYHeadRot());
        npc.setPosRaw(4.5, 71, -7.5);
        assertEquals(4.5, npc.getBukkitEntity().getLocation().getX());
        assertEquals(1, server.api().onlinePlayers().size());   // 가짜는 접속자 목록에 들어가지 않는다
    }

    @Test
    void aFakePlayerKeepsItsOwnDataForMetadataPackets() {
        ServerPlayer npc = npc();
        var data = npc.getEntityData();
        assertSame(data, npc.getEntityData());
        data.set(net.minecraft.world.entity.player.Player.DATA_PLAYER_MODE_CUSTOMISATION, (byte) 127);
        assertEquals((byte) 127, data.get(net.minecraft.world.entity.player.Player.DATA_PLAYER_MODE_CUSTOMISATION).byteValue());
        npc.setGlowingTag(true);
        npc.setPose(Pose.CROUCHING);
        npc.setCustomNameVisible(true);
        var values = data.getNonDefaultValues();
        assertNotNull(values);
        List<Integer> ids = values.stream().map(v -> v.id()).toList();
        assertTrue(ids.containsAll(List.of(0, 3, 6, 16)), ids.toString());   // 피부 겹은 1.21.9 부터 Avatar 의 16번
        // 접속한 플레이어의 자리는 여전히 이 길로 바꾸지 않는다
        ServerPlayer online = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
        assertThrows(UnsupportedNmsCall.class, () -> online.setPos(0, 80, 0));
    }

    @Test
    void entityTypeFactoryMakesTheEntityForReflectingPlugins() throws Exception {
        var field = EntityType.class.getDeclaredField("factory");   // 플러그인이 같은 이름으로 읽는다
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var factory = (EntityType.EntityFactory<net.minecraft.world.entity.Entity>) field.get(EntityType.VILLAGER);
        @SuppressWarnings("unchecked")
        var type = (EntityType<net.minecraft.world.entity.Entity>) (EntityType<?>) EntityType.VILLAGER;
        var villager = factory.create(type, level);
        assertInstanceOf(net.minecraft.world.entity.npc.Villager.class, villager);

        assertFalse(villager.onGround());
        assertEquals(0.0F, villager.getYHeadRot());
        villager.setYHeadRot(30.0F);
        assertEquals(30.0F, villager.getYHeadRot());
        villager.setPosRaw(1.5, 65, 2.5);
        assertEquals(1.5, villager.getX());
        assertEquals(2.5, villager.getZ());
        villager.setOnGround(true);
        assertTrue(villager.onGround());
    }

    @Test
    void aVehicleThatIsNeverAddedCanBeGivenAPassengerForThePacket() {
        Display.TextDisplay seat = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
        ServerPlayer npc = npc();
        seat.setPos(1, 2, 3);
        assertEquals(0.0F, seat.getYHeadRot());   // 살아 있지 않은 엔티티
        assertFalse(seat.onGround());
        NmsEntityFields.passengers(seat, ImmutableList.of(npc));   // 플러그인의 필드 쓰기가 이어지는 곳
        assertEquals(List.of(npc), NmsEntityFields.passengers(seat));
    }

    @Test
    void textFormattingTypesUsedByComponentCodecsMatchPaper() {
        assertEquals(ChatFormatting.RED, PaperAdventure.asVanilla(NamedTextColor.RED));
        assertEquals(ChatFormatting.DARK_AQUA, ChatFormatting.getByHexValue(NamedTextColor.DARK_AQUA.value()));
        for (Object o : List.of(ChatFormatting.RED, Difficulty.HARD, ClickEvent.Action.RUN_COMMAND, HoverEvent.Action.SHOW_TEXT)) {
            assertInstanceOf(StringRepresentable.class, o);
        }
        assertEquals("hard", ((StringRepresentable) Difficulty.HARD).getSerializedName());
    }
}
