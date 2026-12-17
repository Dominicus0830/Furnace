package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 월드 저장 손잡이(2026-12-17) — shim 쪽. {@link LevelStorageShellTest} 가 따로 된 로더에서 부른다. 경로 읽기 몸통(getLevelPath·getDimensionPath·
 * hasWorldData·getLevelDirectory)은 Paper 것이라 반사로 부른다.
 */
public final class ShimLevelStorageProbe {
    private ShimLevelStorageProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static Object call(Object self, String name, Class<?> ret, Class<?>[] types, Object... args) throws Throwable {
        return MethodHandles.publicLookup().findVirtual(self.getClass(), name, MethodType.methodType(ret, types)).invokeWithArguments(prepend(self, args));
    }

    private static Object[] prepend(Object self, Object[] args) {
        Object[] all = new Object[args.length + 1];
        all[0] = self;
        System.arraycopy(args, 0, all, 1, args.length);
        return all;
    }

    static Path levelPath(LevelStorageSource.LevelStorageAccess a, LevelResource r) throws Throwable {
        return (Path) call(a, "getLevelPath", Path.class, new Class<?>[] {LevelResource.class}, r);
    }

    static Path dimensionPath(LevelStorageSource.LevelStorageAccess a, net.minecraft.resources.ResourceKey<Level> key) throws Throwable {
        return (Path) call(a, "getDimensionPath", Path.class, new Class<?>[] {net.minecraft.resources.ResourceKey.class}, key);
    }

    static String refusal(String what, ThrowingRunnable r) {
        try {
            r.run();
            return what + ": not refused";
        } catch (Throwable t) {
            return t.getClass().getSimpleName().startsWith("Unsupported") ? null : what + ": threw " + t;
        }
    }

    static String id(LevelStorageSource.LevelStorageAccess a) throws Throwable { return (String) call(a, "getLevelId", String.class, new Class<?>[0]); }

    static Object parent(LevelStorageSource.LevelStorageAccess a) throws Throwable { return call(a, "parent", LevelStorageSource.class, new Class<?>[0]); }

    interface ThrowingRunnable { void run() throws Throwable; }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            CraftWorld w = (CraftWorld) Compat.world(server.overworld());
            ServerLevel level = w.getHandle();
            Path folder = server.overworld().levelFolder().toAbsolutePath().normalize();
            var a = level.convertable;
            check(out, "overworld has a storage access", true, a != null);
            check(out, "level id", folder.getFileName().toString(), id(a));
            check(out, "stem key", LevelStem.OVERWORLD, a.dimensionType);
            Path dir = (Path) call(a.levelDirectory, "path", Path.class, new Class<?>[0]);
            check(out, "level directory", folder, dir);
            check(out, "container", folder.getParent(), call(parent(a), "getBaseDir", Path.class, new Class<?>[0]));
            check(out, "backups", folder.getParent().resolve("../backups"), call(parent(a), "getBackupPath", Path.class, new Class<?>[0]));
            check(out, "level.dat path", folder.resolve("level.dat"), levelPath(a, LevelResource.LEVEL_DATA_FILE));
            check(out, "root path is the Bukkit world folder", w.getWorldFolder().toPath().toAbsolutePath().normalize(), levelPath(a, LevelResource.ROOT).normalize());
            check(out, "overworld chunks", folder, dimensionPath(a, Level.OVERWORLD));
            // CraftBukkit getDimensionPath 는 인자를 보지 않고 이 손잡이의 차원 줄기 키로 고른다
            check(out, "argument ignored like CraftBukkit", folder, dimensionPath(a, Level.NETHER));
            check(out, "has world data", Files.exists(folder.resolve("level.dat")) || Files.exists(folder.resolve("level.dat_old")),
                    call(a, "hasWorldData", boolean.class, new Class<?>[0]));
            check(out, "icon", java.util.Optional.of(folder.resolve("icon.png")), a.getIconFile());
            check(out, "server storage source level", id(a), id(((CraftServer) Bukkit.getServer()).getServer().storageSource));

            // 서버가 쥔 level.dat·잠금은 건드리지 않는다
            String r;
            if ((r = refusal("restoreLevelDataFromOld", a::restoreLevelDataFromOld)) != null) out.add(r);
            if ((r = refusal("createPlayerStorage", () -> call(a, "createPlayerStorage", Class.forName("net.minecraft.world.level.storage.PlayerDataStorage",
                    false, ShimLevelStorageProbe.class.getClassLoader()), new Class<?>[0]))) != null) out.add(r);
            if ((r = refusal("deleteLevel", () -> call(a, "deleteLevel", void.class, new Class<?>[0]))) != null) out.add(r);
            if ((r = refusal("renameLevel", () -> call(a, "renameLevel", void.class, new Class<?>[] {String.class}, "x"))) != null) out.add(r);
            check(out, "folder kept", true, Files.isDirectory(folder));
            a.close();

            // 네더 환경 추가 월드: 자기 폴더 아래 DIM-1
            CraftWorld en = (CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("extra_nether").environment(World.Environment.NETHER));
            var ena = en.getHandle().convertable;
            check(out, "extra nether stem key", LevelStem.NETHER, ena.dimensionType);
            check(out, "extra nether level id", "extra_nether", id(ena));
            check(out, "extra nether chunks", en.furnaceHandle().folder().toAbsolutePath().normalize(), dimensionPath(ena, Level.NETHER).normalize());

            // 추가 월드: 자기 폴더
            CraftWorld extra = (CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("extra_storage"));
            var ea = extra.getHandle().convertable;
            check(out, "extra level id", "extra_storage", id(ea));
            check(out, "extra chunks", extra.furnaceHandle().folder().toAbsolutePath().normalize(), dimensionPath(ea, Level.OVERWORLD).normalize());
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
