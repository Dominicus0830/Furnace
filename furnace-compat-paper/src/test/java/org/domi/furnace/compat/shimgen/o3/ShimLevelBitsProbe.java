package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 레벨 작은 것(2026-12-20) — shim 쪽. {@link LevelBitsShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다. */
public final class ShimLevelBitsProbe {
    private ShimLevelBitsProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            CraftWorld w = (CraftWorld) Compat.world(server.overworld());
            ServerLevel level = w.getHandle();
            long first = level.nextSubTickCount();
            check(out, "subTickCount counts up", first + 1, level.nextSubTickCount());
            for (int i = 0; i < 50; i++) {
                BlockPos p = level.getBlockRandomPos(100, 20, -40, 15);
                if (p.getX() < 100 || p.getX() > 115 || p.getY() < 20 || p.getY() > 35 || p.getZ() < -40 || p.getZ() > -25) out.add("random pos out of box: " + p);
            }
            check(out, "unloaded chunk has no entities", 0, level.getChunkEntities(900000, 900000).length);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(8, 64, 8), () -> level.getChunkEntities(0, 0));
            net.minecraft.world.level.GameType t = net.minecraft.world.level.GameType.CREATIVE;
            check(out, "long name", "gameMode.creative", ((net.minecraft.network.chat.contents.TranslatableContents) t.getLongDisplayName().getContents()).getKey());
            check(out, "short name", "selectWorld.gameMode.creative", ((net.minecraft.network.chat.contents.TranslatableContents) t.getShortDisplayName().getContents()).getKey());
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add("threw: " + sw);
        } finally {
            if (server != null) server.close();
        }
        return out;
    }
}
