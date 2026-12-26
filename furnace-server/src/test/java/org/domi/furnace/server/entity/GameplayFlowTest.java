// 실제 소켓 접속: 서바이벌로 들어와 /gamemode 로 바뀌고, /xp 가 SetExperience 로, /kill 이 사망 화면·사망 메시지로,
// client_command(리스폰)가 Respawn·체력 회복·경험치 초기화로 이어진다(바닐라 PlayerList.respawn 순서).
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.net.NetworkServer;
import org.domi.furnace.server.net.ServerLoginContext;
import org.domi.furnace.server.net.TestClient;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameplayFlowTest {

    /** 블록 동작 표(가마솥 상호작용)가 아이템 레지스트리를 쓴다 — 단독 실행에서도 설치돼 있어야 한다. */
    @BeforeAll
    static void installItems() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @TempDir Path tmp;

    private static String text(ByteBuf b) {
        byte[] rest = new byte[b.readableBytes()];
        b.readBytes(rest);
        return new String(rest, StandardCharsets.ISO_8859_1);
    }

    @Test
    void gameModeExperienceDeathAndRespawn() throws Exception {
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        NetworkServer server = null;
        try {
            ServerCore core = TestServers.core(tmp, sched);
            core.world().startTicking();
            ServerLoginContext ctx = ServerLoginContext.offline("t").core(core);
            server = new NetworkServer(0, -1, ctx, sched, core.world(), new EntityIdAllocator());
            int port = server.start();
            try (TestClient c = TestClient.join(port, "Tester")) {
                ByteBuf abilities = c.await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_PLAYER_ABILITIES);
                assertEquals(0, abilities.readByte(), "level.dat 기본 서바이벌: 능력 플래그 없음");
                c.write(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PLAYER_LOADED, b -> { });   // 1.21.4: 다 불러오기 전에는 /kill 도 안 먹는다

                for (int i = 0; i < 500 && core.playerByName("Tester") == null; i++) Thread.sleep(20);   // 접속 처리 완료 대기(부하 시 최대 10초)
                assertNotNull(core.playerByName("Tester"), "접속 처리가 10초 안에 끝났다");
                CommandSource console = CommandSource.console(core);
                core.commands().performPrefixedCommandAsync(console, "gamemode creative Tester").join();
                ByteBuf ev = c.await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_GAME_EVENT, b -> b.readByte() == 3);
                ev.readByte();
                assertEquals(1.0f, ev.readFloat(), "CHANGE_GAME_MODE → creative(1)");
                assertNotNull(c.await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_SYSTEM_CHAT, b -> text(b).contains("gameMode.changed")), "대상에게 알림");   // 접속 알림 등 다른 채팅이 먼저 올 수 있어 내용으로 고른다
                Player p = core.playerByName("Tester");
                assertEquals(GameMode.CREATIVE, p.gameMode());
                assertEquals(GameMode.SURVIVAL, p.vitals().previousGameMode());

                core.commands().performPrefixedCommandAsync(console, "xp add Tester 5 levels").join();
                ByteBuf xp = c.await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_SET_EXPERIENCE, b -> { b.readFloat(); return Types.readVarInt(b) == 5; });
                assertNotNull(xp, "다음 틱에 SetExperience(레벨 5)");

                core.commands().performPrefixedCommandAsync(console, "kill Tester").join();
                ByteBuf kill = c.await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_PLAYER_COMBAT_KILL);
                assertEquals(p.entityId(), Types.readVarInt(kill));
                assertTrue(text(kill).contains("death.attack.genericKill"), "사망 화면 메시지");
                assertTrue(p.vitals().isDeadOrDying());

                // 죽은 자리에 경험치 구슬(레벨 5 → 35)이 떨어진다(M2). 같은 자리로 리스폰하면 되주워 경험치가 0 이 아니므로 치운 뒤 리스폰한다.
                boolean orbsRemoved = false;
                for (int i = 0; i < 400 && !orbsRemoved; i++) {   // 부하 러너에서도 20초까지 기다린다
                    orbsRemoved = core.commands().performPrefixedCommandAsync(console, "kill @e[type=minecraft:experience_orb]").join().success();
                    if (!orbsRemoved) Thread.sleep(50);
                }
                assertTrue(orbsRemoved, "플레이어가 죽으면 경험치 구슬이 떨어진다");

                c.write(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CLIENT_COMMAND, b -> Types.writeVarInt(b, 0));   // client_command: 리스폰
                ByteBuf respawn = c.await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_RESPAWN);
                Types.readVarInt(respawn);                              // 차원 종류
                assertEquals("minecraft:overworld", Types.readString(respawn, 32767));
                respawn.readLong();
                assertEquals(1, respawn.readByte(), "게임 모드 유지");
                ByteBuf xpAfter = c.await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_SET_EXPERIENCE);
                xpAfter.readFloat();
                assertEquals(0, Types.readVarInt(xpAfter), "keepInventory 꺼짐 → 경험치 잃음");
                ByteBuf health = c.await(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_SET_HEALTH);
                assertEquals(20.0f, health.readFloat(), "리스폰 후 체력 회복");
                assertFalse(p.vitals().isDeadOrDying());
            }
        } finally {
            if (server != null) server.stop();
            sched.close();
        }
    }
}
