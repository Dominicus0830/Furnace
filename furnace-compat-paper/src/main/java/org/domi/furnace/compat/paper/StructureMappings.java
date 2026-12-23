// 구조물 이벤트 — 찾기 직전(Paper StructuresLocateEvent)과 시작점을 받아들이기 직전(Bukkit AsyncStructureSpawnEvent)을 서버 이벤트와 잇는다.
// 규칙(Paper 1.21.1 ChunkGenerator.findNearestMapStructure·tryGenerateStructure): 찾기를 취소하면 못 찾은 것이고, 답을 정하면 찾지 않고 그 답을 쓴다.
// 시작점을 취소하면 그 구조물이 생기지 않는다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.generator.structure.Structure;
import org.domi.furnace.api.world.StructureFound;

final class StructureMappings {

    private StructureMappings() {}

    static Structure structure(String key) { return Registry.STRUCTURE.getOrThrow(NamespacedKey.fromString(key)); }

    static void register() {
        EventBridge.reg(org.domi.furnace.api.event.world.StructuresLocateEvent.class, io.papermc.paper.event.world.StructuresLocateEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    if (world == null) return null;
                    return new io.papermc.paper.event.world.StructuresLocateEvent(world, new Location(world, f.origin().x(), f.origin().y(), f.origin().z()),
                            structures(f.structures()), f.radius(), f.findUnexplored());
                },
                (f, b) -> {
                    List<String> keys = keys(b.getStructures());
                    if (!keys.equals(f.structures())) f.setStructures(keys);
                    if (b.getRadius() != f.radius()) f.setRadius(b.getRadius());
                    if (b.shouldFindUnexplored() != f.findUnexplored()) f.setFindUnexplored(b.shouldFindUnexplored());
                    StructureFound result = found(b.getResult());
                    if (!java.util.Objects.equals(result, f.result())) f.setResult(result);
                },
                (f, b) -> {
                    if (!keys(b.getStructures()).equals(f.structures())) b.setStructures(structures(f.structures()));
                    if (b.getRadius() != f.radius()) b.setRadius(f.radius());
                    if (b.shouldFindUnexplored() != f.findUnexplored()) b.setFindUnexplored(f.findUnexplored());
                    var r = f.result();
                    if (!java.util.Objects.equals(found(b.getResult()), r)) {
                        b.setResult(r == null ? null : new io.papermc.paper.event.world.StructuresLocateEvent.Result(
                                io.papermc.paper.math.Position.block(r.x(), r.y(), r.z()), structure(r.structure())));
                    }
                });
        EventBridge.reg(org.domi.furnace.api.event.world.StructureStartEvent.class, org.bukkit.event.world.AsyncStructureSpawnEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    if (world == null) return null;
                    var box = f.box();
                    return new org.bukkit.event.world.AsyncStructureSpawnEvent(world, structure(f.structure()),
                            new org.bukkit.util.BoundingBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()), f.chunkX(), f.chunkZ());
                },
                (f, b) -> {});
        // Bukkit 처리기가 단 변형기는 이벤트 하나에 묶음 하나로 더한다. 뒤 처리기가 더하거나 뺄 수 있어 묶음은 처음 쓸 때 이벤트에서 읽는다
        EventBridge.reg(org.domi.furnace.api.event.world.StructureGenerateEvent.class, org.bukkit.event.world.AsyncStructureGenerateEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    if (world == null) return null;
                    var box = f.box();
                    return new org.bukkit.event.world.AsyncStructureGenerateEvent(world, f.isAsync(),
                            org.bukkit.event.world.AsyncStructureGenerateEvent.Cause.valueOf(f.cause().name()), structure(f.structure()),
                            new org.bukkit.util.BoundingBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()), f.chunkX(), f.chunkZ());
                },
                (f, b) -> {
                    if (b.getBlockTransformers().isEmpty() && b.getEntityTransformers().isEmpty()) return;
                    for (var t : f.transforms()) if (t instanceof CompatStructures.EventTransform e && e.event == b) return;
                    f.addTransform(new CompatStructures.EventTransform(b));
                });
    }

    private static List<Structure> structures(List<String> keys) {
        List<Structure> out = new ArrayList<>(keys.size());
        for (String k : keys) out.add(structure(k));
        return out;
    }

    private static List<String> keys(List<Structure> structures) {
        List<String> out = new ArrayList<>(structures.size());
        for (Structure s : structures) out.add(s.getKey().toString());
        return out;
    }

    private static StructureFound found(io.papermc.paper.event.world.StructuresLocateEvent.Result r) {
        return r == null ? null : new StructureFound(r.structure().getKey().toString(), r.pos().blockX(), r.pos().blockY(), r.pos().blockZ());
    }
}
