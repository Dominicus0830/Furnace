package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsWorldgen;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 청크의 구조물 보기(2026-12-17) — shim 쪽. {@link StructureViewShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * 노이즈 오버월드에서 묻힌 보물 하나를 찾아 그 시작 청크의 ChunkAccess 구조물 읽기(시작점·참조)가 서버 값(World#structureStartsNow)과 같은지,
 * Paper StructureManager 몸통(getStructureAt·getStructureWithPieceAt·hasAnyStructureAt·startsForStructure)이 그 값으로 도는지, 쓰기·다시 놓기는 거절하는지 본다.
 */
public final class ShimStructureProbe {
    static final long SEED = 0L;

    private ShimStructureProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 손 shim 컴파일 틀에 없는 Paper 몸통(껍데기에만 있다)을 서술자로 부른다. */
    static Object call(Object self, String name, Class<?> ret, Class<?>[] types, Object... args) {
        try {
            var h = java.lang.invoke.MethodHandles.publicLookup().findVirtual(self.getClass(), name, java.lang.invoke.MethodType.methodType(ret, types));
            Object[] all = new Object[args.length + 1];
            all[0] = self;
            System.arraycopy(args, 0, all, 1, args.length);
            return h.invokeWithArguments(all);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    static String box(org.bukkit.util.BoundingBox b) {
        return (int) b.getMinX() + "," + (int) b.getMinY() + "," + (int) b.getMinZ() + ".." + (int) b.getMaxX() + "," + (int) b.getMaxY() + "," + (int) b.getMaxZ();
    }

    static String box(net.minecraft.world.level.levelgen.structure.BoundingBox b) {
        return b.minX() + "," + b.minY() + "," + b.minZ() + ".." + b.maxX() + "," + b.maxY() + "," + b.maxZ();
    }

    static void expectRefusal(List<String> out, String what, Runnable r) {
        try {
            r.run();
            out.add(what + ": expected UnsupportedNmsCall");
        } catch (UnsupportedNmsCall expected) {
            // 거절
        }
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = null;
        CraftWorld created = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            // 운영 서버와 같은 길로 만든 월드(구조물 생성 켜짐) — BukkitWorldStructuresTest 와 같은 준비
            CraftWorld w = (CraftWorld) Bukkit.createWorld(new org.bukkit.WorldCreator("structs").seed(SEED));
            created = w;
            ServerLevel level = w.getHandle();
            var found = w.locateNearestStructure(new Location(w, 0, 64, 0), org.bukkit.generator.structure.Structure.BURIED_TREASURE, 100, false);
            if (found == null) { out.add("no buried treasure found"); return out; }
            int cx = found.getLocation().getBlockX() >> 4, cz = found.getLocation().getBlockZ() >> 4;
            w.getChunkAt(cx, cz);   // 불러 온다(시작점·참조까지 만든 FULL 청크)
            // 기대값: Bukkit World#getStructures(서버 시작점의 관측 사본 — BukkitWorldStructuresTest 가 Paper 와 견준 값)
            var structuresHere = w.getStructures(cx, cz);
            int bx = found.getLocation().getBlockX(), bz = found.getLocation().getBlockZ();
            var treasureGs = structuresHere.stream().filter(g -> g.getStructure() == org.bukkit.generator.structure.Structure.BURIED_TREASURE
                    && g.getBoundingBox().getMinX() <= bx && bx <= g.getBoundingBox().getMaxX()
                    && g.getBoundingBox().getMinZ() <= bz && bz <= g.getBoundingBox().getMaxZ()).findFirst().orElse(null);
            Structure treasure = NmsWorldgen.structures().getValue(ResourceLocation.parse("minecraft:buried_treasure"));
            Structure endCity = NmsWorldgen.structures().getValue(ResourceLocation.parse("minecraft:end_city"));
            List<String> owner = w.furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(cx << 4, 64, cz << 4)).submit(() -> {
                List<String> o = new ArrayList<>();
                if (treasureGs == null) {
                    o.add("no treasure start in chunk " + cx + "," + cz + " (found at " + found.getLocation() + "): " + structuresHere);
                    return o;
                }
                ChunkAccess chunk = level.getChunk(cx, cz);
                StructureStart start = chunk.getStartForStructure(treasure);
                check(o, "start present", true, start != null && start.isValid());
                if (start == null) return o;
                check(o, "start chunk", new ChunkPos(cx, cz), start.getChunkPos());
                check(o, "start structure", treasure, start.getStructure());
                check(o, "start box", box(treasureGs.getBoundingBox()), box(start.getBoundingBox()));
                check(o, "no end city start", null, chunk.getStartForStructure(endCity));
                check(o, "all starts has the treasure", true, chunk.getAllStarts().containsKey(treasure));
                check(o, "references to itself", true, chunk.getReferencesForStructure(treasure).contains(ChunkPos.asLong(cx, cz)));
                check(o, "no end city references", true, chunk.getReferencesForStructure(endCity).isEmpty());
                check(o, "all references", chunk.getReferencesForStructure(treasure), chunk.getAllReferences().get(treasure));
                check(o, "has references", true, chunk.hasAnyStructureReferences());

                StructureManager sm = level.structureManager();
                var p = treasureGs.getPieces().iterator().next().getBoundingBox();
                BlockPos inside = new BlockPos((int) p.getMinX(), (int) p.getMinY(), (int) p.getMinZ());
                BlockPos outside = new BlockPos((int) p.getMinX(), (int) p.getMinY() + 300, (int) p.getMinZ());
                Class<?>[] posStructure = {BlockPos.class, Structure.class};
                var withPiece = (StructureStart) call(sm, "getStructureWithPieceAt", StructureStart.class, posStructure, inside, treasure);
                check(o, "getStructureWithPieceAt inside", true, withPiece.isValid());
                check(o, "getStructureWithPieceAt same start box", box(treasureGs.getBoundingBox()), box(withPiece.getBoundingBox()));
                check(o, "getStructureWithPieceAt above", false,
                        ((StructureStart) call(sm, "getStructureWithPieceAt", StructureStart.class, posStructure, outside, treasure)).isValid());
                check(o, "getStructureWithPieceAt other structure", false,
                        ((StructureStart) call(sm, "getStructureWithPieceAt", StructureStart.class, posStructure, inside, endCity)).isValid());
                // 바닐라 getStructureAt 은 시작점 상자(처음 잰 뒤 고정)를 본다 — 묻힌 보물은 놓을 때 조각만 땅속으로 내려가 시작점 상자(y=90)와 조각 상자가 다르다
                var sb = start.getBoundingBox();
                BlockPos inStartBox = new BlockPos(sb.minX(), sb.minY(), sb.minZ());
                check(o, "getStructureAt in the start box", true, ((StructureStart) call(sm, "getStructureAt", StructureStart.class, posStructure, inStartBox, treasure)).isValid());
                check(o, "getStructureAt in the piece only (vanilla: start box)", sb.isInside(inside),
                        ((StructureStart) call(sm, "getStructureAt", StructureStart.class, posStructure, inside, treasure)).isValid());
                check(o, "hasAnyStructureAt", true, call(sm, "hasAnyStructureAt", boolean.class, new Class<?>[]{BlockPos.class}, inside));
                Predicate<Structure> all = s -> true;
                @SuppressWarnings("unchecked")
                List<StructureStart> starts = (List<StructureStart>) call(sm, "startsForStructure", List.class, new Class<?>[]{ChunkPos.class, Predicate.class},
                        new ChunkPos(cx, cz), all);
                check(o, "startsForStructure size", structuresHere.size(), starts.size());

                expectRefusal(o, "setStartForStructure", () -> chunk.setStartForStructure(treasure, start));
                expectRefusal(o, "addReferenceForStructure", () -> chunk.addReferenceForStructure(treasure, 0L));
                expectRefusal(o, "placeInChunk of a stored start", () -> start.placeInChunk(level, sm, level.getChunkSource().getGenerator(),
                        net.minecraft.util.RandomSource.create(1L), start.getBoundingBox(), new ChunkPos(cx, cz)));
                return o;
            }).get(60, java.util.concurrent.TimeUnit.SECONDS);
            out.addAll(owner);
            // 다른 스레드(이 시험 스레드)는 주인에게 넘겨 읽는다
            check(out, "off-thread read", true, level.getChunk(cx, cz).getAllStarts().containsKey(treasure));
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add("threw: " + sw);
        } finally {
            // 추가 월드를 먼저 내린다(청크·구조물을 들고 있는 채로 남으면 한 JVM 에서 다음 시험까지 힙을 차지한다)
            if (server != null && created != null) {
                try {
                    if (!server.api().unloadWorld(created.furnaceHandle(), false).get(60, java.util.concurrent.TimeUnit.SECONDS)) out.add("structs world did not unload");
                } catch (Throwable t) {
                    out.add("unload threw: " + t);
                }
            }
            if (server != null) server.close();
        }
        return out;
    }
}
