package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper UnsafeValues#resolveWithContext(PaperAdventure.resolveWithContext → ComponentUtils.updateForEntity): 보내는 쪽 소스로 선택자·NBT 를 푼다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResolveWithContextApiTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftWorld world;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Ctx");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 3);
        world = (CraftWorld) Compat.player(tp.player()).getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    private static String plain(Component c) { return PlainTextComponentSerializer.plainText().serialize(c); }

    private static Component resolve(Component c, org.bukkit.command.CommandSender ctx, boolean bypass) {
        try {
            return Bukkit.getUnsafe().resolveWithContext(c, ctx, null, bypass);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    void resolvesSelectorsAndEntityNbtOnServerAndOtherThreads() {
        org.bukkit.entity.Entity pig = server.onRegion(at, () -> {
            var p = world.spawnEntity(new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.PIG);
            p.customName(Component.text("Bob"));
            return p;
        });
        Component sel = Component.text("hi ").append(Component.selector("@e[type=pig]"));
        Component nbt = Component.entityNBT().nbtPath("Health").selector("@e[type=pig,limit=1]").build();
        var console = Bukkit.getConsoleSender();
        // 전역 스레드(빌려서 바로), region 스레드, 시험 스레드(주인 스레드 결과를 기다림)
        assertEquals("hi Bob", server.onGlobal(() -> plain(resolve(sel, console, false))));
        assertEquals("hi Bob", server.onRegion(at, () -> plain(resolve(sel, console, false))));
        assertEquals("hi Bob", plain(resolve(sel, console, false)));
        assertEquals("10.0f", server.onGlobal(() -> plain(resolve(nbt, console, false))));
        assertEquals("10.0f", plain(resolve(nbt, console, false)));
        // 소스가 없으면 바닐라처럼 선택자는 빈 글
        assertEquals("hi ", plain(resolve(sel, null, false)));
        // op 가 아닌 플레이어: 선택자 권한이 없어 명령 오류(IOException), bypassPermissions 면 풀린다
        org.bukkit.entity.Player player = Compat.player(tp.player());
        assertThrows(java.io.UncheckedIOException.class, () -> server.onGlobal(() -> resolve(sel, player, false)));
        assertEquals("hi Bob", server.onGlobal(() -> plain(resolve(sel, player, true))));
        server.onRegion(at, () -> { pig.remove(); return null; });
    }
}
