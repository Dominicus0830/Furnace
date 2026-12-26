package org.domi.furnace.compat.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** World#createExplosion — 블록 부수기 여부와 취소 결과가 Paper CraftWorld 와 같다. */
class WorldExplosionTest {

    @Test
    void breakBlocksFlagAndReturnValue() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            server.join("Dana");
            server.tick(2);
            var w = Bukkit.getWorlds().get(0);
            var pos = new BlockPos(5, 64, 5);
            server.execute("setblock 5 64 5 minecraft:stone");
            server.tick(2);
            var at = new Location(w, 5.5, 64.5, 5.5);
            // 블록을 안 부수면 그대로
            assertTrue(server.onRegion(pos, () -> w.createExplosion(at, 2f, false, false)));
            assertEquals(Material.STONE, server.onRegion(pos, () -> w.getBlockAt(5, 64, 5).getType()));
            // 부수면 사라진다(원인 없음 = STANDARD)
            assertTrue(server.onRegion(pos, () -> w.createExplosion(at, 4f, false, true)));
            assertFalse(server.onRegion(pos, () -> w.getBlockAt(5, 64, 5).getType()) == Material.STONE);
        }
    }

    /** Paper Explosion.explode: 플레이어 밀림도 폭발 보호 단계마다 15% 씩 줄인다(ProtectionEnchantment.getExplosionKnockbackAfterDampener) — 폭발 패킷의 밀림 벡터로 본다. */
    @Test
    void playerKnockbackIsDampenedByBlastProtection() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var tp = server.join("Dana");
            server.tick(2);
            var w = Bukkit.getWorlds().get(0);
            var loc = tp.player().location();
            var pos = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            var at = new Location(w, loc.x() + 1.5, loc.y() + 0.5, loc.z());
            tp.clearReceived();
            assertTrue(server.onRegion(pos, () -> w.createExplosion(at, 2f, false, false)));
            var first = tp.awaitPacket(org.domi.furnace.api.packet.PacketTypes.Clientbound.EXPLODE, p -> true);
            assertTrue(first.knockbackX() < 0f, "pushed away from the center: " + first);

            assertTrue(server.execute("item replace entity Dana armor.chest with minecraft:diamond_chestplate{Enchantments:[{id:\"minecraft:blast_protection\",lvl:7s}]}").success());
            server.tick(2);
            tp.clearReceived();
            assertTrue(server.onRegion(pos, () -> w.createExplosion(at, 2f, false, false)));
            var resisted = tp.awaitPacket(org.domi.furnace.api.packet.PacketTypes.Clientbound.EXPLODE, p -> true);
            assertEquals(0f, resisted.knockbackX(), 0f);
            assertEquals(0f, resisted.knockbackY(), 0f);
            assertEquals(0f, resisted.knockbackZ(), 0f);
        }
    }
}
