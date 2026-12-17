package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.minecart.CommandMinecart;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper CommandBlockHolder(명령·출력·성공 횟수) — 명령 블록 수레는 살아 있는 엔티티, 명령 블록은 상태 사본 → update(). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitCommandBlockHolderTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McCmdCart");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    static String plain(Component c) { return PlainTextComponentSerializer.plainText().serialize(c); }

    @Test
    void commandMinecartMembers() {
        var cart = (CommandMinecart) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.COMMAND_BLOCK_MINECART));
        try {
            owner(() -> {
                assertTrue(cart instanceof io.papermc.paper.commands.PaperCommandBlockHolder);
                assertEquals("", cart.getCommand());
                assertEquals("@", cart.getName(), "엔티티 이름이 아니라 명령 블록 이름");
                cart.setCommand("say hi");
                assertEquals("say hi", cart.getCommand());
                cart.setSuccessCount(3);
                assertEquals(3, cart.getSuccessCount());
                cart.setCommand(null);
                assertEquals("", cart.getCommand(), "null 은 빈 명령");
                assertEquals(0, cart.getSuccessCount(), "명령을 바꾸면 성공 횟수 0(바닐라 setCommand)");
                cart.setName("Bob");
                assertEquals("Bob", cart.getName());
                assertEquals("Bob", plain(cart.name()));
                cart.setName(null);
                assertEquals("@", cart.getName());
                assertEquals("", plain(cart.lastOutput()));
                cart.lastOutput(Component.text("done"));
                assertEquals("done", plain(cart.lastOutput()));
                assertTrue(cart.isOp(), "Paper: 수레는 운영자");
                assertThrows(UnsupportedOperationException.class, () -> cart.setOp(false));
                assertTrue(cart.hasPermission("furnace.test.unregistered"), "설정 없는 권한은 운영자 기본값(OP)");
                return null;
            });
        } finally { owner(() -> { cart.remove(); return null; }); }
    }

    @Test
    void commandBlockStateCarriesMembersThroughUpdate() {
        var pos = new BlockPos(origin.x() + 6, origin.y(), origin.z());
        server.loadChunk(pos.chunkX(), pos.chunkZ());
        var w = server.api().world("minecraft:overworld");
        owner(() -> { w.block(pos).set(new org.domi.furnace.api.world.BlockData("minecraft:command_block", java.util.Map.of())); return null; });
        try {
            owner(() -> {
                var cb = (org.bukkit.block.CommandBlock) Compat.block("minecraft:overworld", pos).getState();
                assertTrue(cb instanceof io.papermc.paper.commands.PaperCommandBlockHolder);
                assertEquals("", cb.getCommand());
                assertEquals("@", cb.getName());
                cb.setCommand("time set day");
                cb.setSuccessCount(7);
                cb.lastOutput(Component.text("ok"));
                cb.name(Component.text("Gate"));
                assertTrue(cb.update(true));
                var nbt = w.blockEntityNbtNow(pos).orElseThrow();
                assertEquals("time set day", nbt.getString("Command"));
                assertEquals(7, nbt.getInt("SuccessCount"));
                var again = (org.bukkit.block.CommandBlock) Compat.block("minecraft:overworld", pos).getState();
                assertEquals("time set day", again.getCommand());
                assertEquals(7, again.getSuccessCount());
                assertEquals("ok", plain(again.lastOutput()));
                assertEquals("Gate", again.getName());
                again.setCommand("say x");
                assertEquals(0, again.getSuccessCount(), "명령을 바꾸면 성공 횟수 0");
                again.name(null);
                assertEquals("@", plain(again.name()), "Paper 1.21.1: null 이면 글자 @");
                return null;
            });
        } finally {
            owner(() -> { w.block(pos).set(new org.domi.furnace.api.world.BlockData("minecraft:air", java.util.Map.of())); return null; });
        }
    }
}
