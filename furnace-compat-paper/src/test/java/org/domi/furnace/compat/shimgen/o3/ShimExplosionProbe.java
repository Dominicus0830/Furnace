package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EntityType;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 플러그인이 직접 만들어 돌리는 폭발(explode·finalizeExplosion)과 청크 패킷 자료 — shim 쪽. {@link ExplosionShellTest} 가 따로 된 로더에서 부른다. */
public final class ShimExplosionProbe {
    private ShimExplosionProbe() {}

    private static final List<String> OUT = new ArrayList<>();

    static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    interface Body { void run() throws Exception; }

    private static void part(String name, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add(name + " threw: " + sw);
        }
    }

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            var world = (CraftWorld) Bukkit.getWorlds().get(0);
            var done = new CompletableFuture<Void>();
            world.furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(8, 64, 8)).execute(() -> {
                int y = world.getHighestBlockYAt(8, 8) + 20;
                part("explosion", () -> explosion(world, y));
                part("chunk packet", () -> chunkPacket(world));
                done.complete(null);
            });
            done.get(60, TimeUnit.SECONDS);
        } catch (Throwable t) {
            part("setup", () -> { throw t instanceof Exception x ? x : new RuntimeException(t); });
        } finally {
            if (server != null) server.close();
        }
        return List.copyOf(OUT);
    }

    private static void explosion(CraftWorld world, int y) throws Exception {
        for (int x = 5; x <= 11; x++) for (int z = 5; z <= 11; z++) world.getBlockAt(x, y, z).setType(Material.DIRT, false);
        world.getBlockAt(8, y, 8).setType(Material.OBSIDIAN, false);
        var cow = (Cow) world.spawnEntity(new Location(world, 10.5, y + 1, 8.5), EntityType.COW);
        double health = cow.getHealth();
        var at = cow.getLocation();
        check("distanceToSqr", at.distanceSquared(new Location(world, 1, 2, 3)), net.minecraft.world.entity.Entity.class.getMethod("distanceToSqr", double.class, double.class, double.class)
                .invoke(((org.bukkit.craftbukkit.entity.CraftEntity) cow).getHandle(), 1.0, 2.0, 3.0));
        ServerLevel level = world.getHandle();
        var constructor = Explosion.class.getConstructor(net.minecraft.world.level.Level.class, net.minecraft.world.entity.Entity.class, double.class, double.class, double.class,
                float.class, boolean.class, Explosion.BlockInteraction.class);
        Explosion e = constructor.newInstance(level, null, 8.5, y + 1.5, 8.5, 3.0F, false, Explosion.BlockInteraction.DESTROY);
        Explosion.class.getMethod("explode").invoke(e);
        check("dirt near the centre is to be blown", true, e.getToBlow().contains(new net.minecraft.core.BlockPos(7, y, 8)));
        check("obsidian is not", false, e.getToBlow().contains(new net.minecraft.core.BlockPos(8, y, 8)));
        check("nothing is broken before finalize", Material.DIRT, world.getBlockAt(7, y, 8).getType());
        check("the cow is hurt", true, cow.getHealth() < health || cow.isDead());
        Explosion.class.getMethod("finalizeExplosion", boolean.class).invoke(e, false);
        check("dirt is broken", Material.AIR, world.getBlockAt(7, y, 8).getType());
        check("obsidian stands", Material.OBSIDIAN, world.getBlockAt(8, y, 8).getType());
    }

    /** Paper 생성자로 만든 청크 자료를 다시 읽으면 같은 블록이다. */
    private static void chunkPacket(CraftWorld world) throws Exception {
        LevelChunk chunk = world.getHandle().getChunk(0, 0);
        Class<?> data = Class.forName("net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData");
        Object made = data.getConstructor(LevelChunk.class).newInstance(chunk);
        var buffer = (FriendlyByteBuf) data.getMethod("getReadBuffer").invoke(made);
        for (var section : chunk.getSections()) {
            check("block count", section.hasOnlyAir(), buffer.readShort() == 0);
            var states = section.getStates().copy();
            states.read(buffer);
            for (int i = 0; i < 4096; i += 97) check("state " + i, section.getBlockState(i & 15, i >> 8, i >> 4 & 15), states.get(i & 15, i >> 8, i >> 4 & 15));
            section.getBiomes().recreate().read(buffer);
        }
        check("nothing is left over", 0, buffer.readableBytes());
    }
}
