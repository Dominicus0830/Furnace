package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 청크 필드(2026-12-19) — shim 쪽. {@link ChunkFieldsShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다. */
public final class ShimChunkFieldsProbe {
    private ShimChunkFieldsProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 껍데기에만 있는 몸통은 컴파일 때 보이지 않으므로 이름으로 부른다. */
    static Object call(Object self, String name, Class<?> ret, Object... args) throws Throwable {
        Class<?>[] types = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) types[i] = args[i] instanceof BlockPos ? BlockPos.class : args[i] instanceof CompoundTag ? CompoundTag.class : args[i].getClass();
        var h = MethodHandles.publicLookup().findVirtual(ChunkAccess.class, name, MethodType.methodType(ret, types));
        return h.bindTo(self).invokeWithArguments(args);
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            CraftWorld w = (CraftWorld) Compat.world(server.overworld());
            ServerLevel level = w.getHandle();
            ChunkAccess chunk = level.getChunk(0, 0);
            check(out, "light correct at start", true, chunk.isLightCorrect());
            chunk.setLightCorrect(false);
            check(out, "light correct after set", false, chunk.isLightCorrect());
            chunk.setLightCorrect(true);
            check(out, "post processing slots", chunk.getSections().length, ((Object[]) call(chunk, "getPostProcessing", it.unimi.dsi.fastutil.shorts.ShortList[].class)).length);
            BlockPos pos = new BlockPos(3, 5, 7);
            check(out, "no pending nbt", null, call(chunk, "getBlockEntityNbt", CompoundTag.class, pos));
            CompoundTag tag = new CompoundTag();
            tag.putInt("x", 3);
            tag.putInt("y", 5);
            tag.putInt("z", 7);
            tag.putString("id", "minecraft:chest");
            call(chunk, "setBlockEntityNbt", void.class, tag);
            check(out, "pending nbt read back", tag, call(chunk, "getBlockEntityNbt", CompoundTag.class, pos));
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
