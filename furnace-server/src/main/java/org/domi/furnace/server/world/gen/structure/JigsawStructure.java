// 바닐라 JigsawStructure + JigsawPlacement 이식 — 템플릿 풀을 직소 블록으로 이어 붙여 마을·전초기지·고대 도시 등을 조립한다.
package org.domi.furnace.server.world.gen.structure;

import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.domi.furnace.server.world.gen.carver.HeightProvider;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;
import org.domi.furnace.server.world.gen.structure.JigsawPools.Element;
import org.domi.furnace.server.world.gen.structure.JigsawPools.Jig;
import org.domi.furnace.server.world.gen.structure.JigsawPools.Pool;
import org.domi.furnace.server.world.gen.structure.template.BlockStateTable;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.structure.structures.JigsawStructure")
public final class JigsawStructure extends StructureType {

    private final com.google.gson.JsonElement startPool;   // 풀 이름 또는 바로 적은 풀
    private final String startJigsawName;   // null = 없음
    private final int maxDepth;
    private final HeightProvider startHeight;
    private final boolean useExpansionHack;
    private final Integer projectHeightmap;   // null = 투영 없음
    private final int maxDistanceFromCenter;

    public JigsawStructure(StructureRegistry.Def def) {
        JsonObject j = def.json();
        startPool = j.get("start_pool");
        if (startPool == null) throw new IllegalArgumentException("no key start_pool");
        startJigsawName = j.has("start_jigsaw_name") ? j.get("start_jigsaw_name").getAsString() : null;
        maxDepth = StructureRegistry.range(j, "size", 0, 7, null);
        startHeight = HeightProvider.fromJson(j.getAsJsonObject("start_height"));
        useExpansionHack = j.get("use_expansion_hack").getAsBoolean();
        projectHeightmap = j.has("project_start_to_heightmap")
            ? heightmap(j.get("project_start_to_heightmap").getAsString())
            : null;
        maxDistanceFromCenter = StructureRegistry.range(j, "max_distance_from_center", 1, 128, 80);
        // 바닐라 JigsawStructure.verifyRange: 지형 맞춤이 있으면 12칸을 더 쓴다
        if (maxDistanceFromCenter + ("none".equals(def.terrainAdaptation()) ? 0 : 12) > 128) {
            throw new IllegalArgumentException("Structure size including terrain adaptation must not exceed 128");
        }
    }

    /**
     * Heightmap.Types → 이 서버의 두 높이표. 생성 전 바탕 기둥(돌·물·용암·공기뿐)에서는 바닥 두 종류(OCEAN_FLOOR·OCEAN_FLOOR_WG)가 같고,
     * 나머지(WORLD_SURFACE·MOTION_BLOCKING…)도 물을 세는 점이 같아 서로 같다.
     */
    private static int heightmap(String type) {
        return switch (type) {
            case "OCEAN_FLOOR_WG", "OCEAN_FLOOR" -> TerrainAccess.HM_OCEAN_FLOOR_WG;
            case "WORLD_SURFACE_WG", "WORLD_SURFACE", "MOTION_BLOCKING", "MOTION_BLOCKING_NO_LEAVES" -> TerrainAccess.HM_WORLD_SURFACE_WG;
            default -> throw new IllegalArgumentException("unknown heightmap " + type);
        };
    }

    @Override
    public Optional<Stub> findGenerationPoint(GenContext c) {
        LegacyRandom random = c.random;
        int y0 = startHeight.sample(random, c.terrain.contextMinY(), c.terrain.contextDepth());
        int px = c.minBlockX(), pz = c.minBlockZ();
        return addPieces(c, c.engine.pools().ref(startPool), startJigsawName, maxDepth, px, y0, pz, useExpansionHack, projectHeightmap, maxDistanceFromCenter);
    }

    /** 바닐라 JigsawPlacement.addPieces — 시작 위치(startPos)에서 풀의 조각을 이어 붙이는 stub. */
    static Optional<Stub> addPieces(GenContext c, String startPool, String startJigsawName, int maxDepth, int px, int y0, int pz,
                                    boolean useExpansionHack, Integer projectHeightmap, int maxDistanceFromCenter) {
        LegacyRandom random = c.random;
        StructureEngine e = c.engine;
        BlockStateTable table = e.table();

        int rotation = random.nextInt(4);   // Rotation.getRandom
        Pool pool = e.pools().pool(startPool);
        if (pool == null) return Optional.empty();
        Element start = pool.randomTemplate(random);
        if (start == JigsawPools.EMPTY) return Optional.empty();

        int ax = px, ay = y0, az = pz;
        if (startJigsawName != null) {
            Jig found = null;
            for (Jig j : start.shuffledJigsaws(e, px, y0, pz, rotation, random)) {
                if (j.name() != null && JigsawPools.rl(startJigsawName).equals(JigsawPools.rl(j.name()))) { found = j; break; }   // ResourceLocation 비교
            }
            if (found == null) return Optional.empty();
            ax = found.x(); ay = found.y(); az = found.z();
        }
        int offX = ax - px, offY = ay - y0, offZ = az - pz;
        int sx = px - offX, sy = y0 - offY, sz = pz - offZ;
        JigsawPiece startPiece = new JigsawPiece(start, sx, sy, sz, start.groundLevelDelta(), rotation,
            start.boundingBox(e, sx, sy, sz, rotation));
        BoundingBox bb = startPiece.boundingBox();
        int cx = (bb.maxX() + bb.minX()) / 2;
        int cz = (bb.maxZ() + bb.minZ()) / 2;
        int y = projectHeightmap != null ? y0 + c.terrain.firstFreeHeight(projectHeightmap, cx, cz) : sy;
        int bottom = bb.minY() + startPiece.groundLevelDelta;
        startPiece.move(0, y - bottom, 0);
        int stubY = y + offY;

        return Optional.of(new Stub(cx, stubY, cz, builder -> {
            List<JigsawPiece> pieces = new ArrayList<>();
            pieces.add(startPiece);
            if (maxDepth > 0) {
                // 1.20.1 은 위아래를 차원 높이로 자르지 않는다(1.20.5 의 dimension_padding 부터 자른다)
                int[] outer = {cx - maxDistanceFromCenter, stubY - maxDistanceFromCenter, cz - maxDistanceFromCenter,
                    cx + maxDistanceFromCenter + 1, stubY + maxDistanceFromCenter + 1, cz + maxDistanceFromCenter + 1};
                FreeSpace free = new FreeSpace(outer);
                free.subtract(startPiece.boundingBox());
                Placer placer = new Placer(e, table, c.terrain, maxDepth, pieces, random).withExpansionHack(useExpansionHack);
                placer.tryPlacingChildren(startPiece, new FreeRef(free), 0);
                Placer.Item item;
                while ((item = placer.queue.pollFirst()) != null) {
                    placer.tryPlacingChildren(item.piece, item.free, item.depth);
                }
            }
            for (JigsawPiece p : pieces) builder.addPiece(p);
        }));
    }

    /**
     * 바닐라 JigsawPlacement.generateJigsaw 의 조각 생성 부분(/place jigsaw): 시작 높이 = pos.y, 확장 핵·투영 없음,
     * 최대 거리 128. 실패하면 null. 조각은 PiecesBuilder 순서.
     */
    public static List<JigsawPiece> generateForCommand(StructureEngine engine, TerrainAccess terrain, String pool, String target, int maxDepth,
                                                      int x, int y, int z) {
        StructureRegistry.Def dummy = new StructureRegistry.Def("minecraft:jigsaw_command", "minecraft:jigsaw", 0, "none", java.util.Set.of(), new JsonObject());
        GenContext ctx = new GenContext(engine, dummy, engine.seed(), Math.floorDiv(x, 16), Math.floorDiv(z, 16), terrain);
        Optional<Stub> stub = addPieces(ctx, pool, target, maxDepth, x, y, z, false, null, 128);
        if (stub.isEmpty()) return null;
        PiecesBuilder b = new PiecesBuilder();
        stub.get().generator().accept(b);
        List<JigsawPiece> out = new ArrayList<>();
        for (StructurePiece p : b.pieces()) if (p instanceof JigsawPiece jp) out.add(jp);
        return out;
    }

    // ------------------------------------------------------------------ 빈 공간(VoxelShape 대체)

    /** 정수 상자들로 이뤄진 VoxelShape: base 상자(반열림 [min,max)) 에서 subtract 된 상자들을 뺀 영역. */
    static final class FreeSpace {
        final int[] base;   // minX,minY,minZ,maxX,maxY,maxZ (max 배타)
        final List<int[]> holes = new ArrayList<>();

        FreeSpace(int[] base) { this.base = base; }

        static FreeSpace of(BoundingBox b) {
            return new FreeSpace(new int[]{b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1});
        }

        /** Shapes.joinIsNotEmpty(free, box.deflate(0.25), ONLY_SECOND) 의 부정: 상자 칸 전체가 빈 공간 안. */
        boolean contains(BoundingBox b) {
            int x0 = b.minX(), y0 = b.minY(), z0 = b.minZ(), x1 = b.maxX() + 1, y1 = b.maxY() + 1, z1 = b.maxZ() + 1;
            if (x0 < base[0] || y0 < base[1] || z0 < base[2] || x1 > base[3] || y1 > base[4] || z1 > base[5]) return false;
            for (int[] h : holes) {
                if (x0 < h[3] && x1 > h[0] && y0 < h[4] && y1 > h[1] && z0 < h[5] && z1 > h[2]) return false;
            }
            return true;
        }

        void subtract(BoundingBox b) {
            holes.add(new int[]{b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1});
        }
    }

    /** MutableObject<VoxelShape> */
    static final class FreeRef {
        FreeSpace value;

        FreeRef(FreeSpace v) { value = v; }
    }

    // ------------------------------------------------------------------ 배치기

    static final class Placer {
        record Item(JigsawPiece piece, FreeRef free, int depth) {}

        final StructureEngine e;
        final BlockStateTable table;
        final TerrainAccess terrain;
        final int maxDepth;
        final List<JigsawPiece> pieces;
        final LegacyRandom random;
        final ArrayDeque<Item> queue = new ArrayDeque<>();   // 1.20.1 은 넣은 차례대로(우선순위 없음)

        Placer(StructureEngine e, BlockStateTable table, TerrainAccess terrain, int maxDepth, List<JigsawPiece> pieces,
               LegacyRandom random) {
            this.e = e;
            this.table = table;
            this.terrain = terrain;
            this.maxDepth = maxDepth;
            this.pieces = pieces;
            this.random = random;
        }

        private static final int[] STEP_X = {0, 0, 0, 0, -1, 1}, STEP_Y = {-1, 1, 0, 0, 0, 0}, STEP_Z = {0, 0, -1, 1, 0, 0};

        void tryPlacingChildren(JigsawPiece piece, FreeRef freeRef, int depth) {
            Element element = piece.element;
            boolean rigid = element.rigid();
            FreeRef inner = new FreeRef(null);
            BoundingBox bb = piece.boundingBox();
            int minY = bb.minY();

            outer:
            for (Jig jig : element.shuffledJigsaws(e, piece.px, piece.py, piece.pz, piece.rotation, random)) {
                int facing = JigsawPools.frontFacing(table, jig.state());
                int tx = jig.x() + STEP_X[facing], ty = jig.y() + STEP_Y[facing], tz = jig.z() + STEP_Z[facing];
                int relY = jig.y() - minY;
                int surfaceY = -1;
                String poolKey = JigsawPools.rl(jig.pool());
                Pool pool = e.pools().pool(poolKey);
                if (pool == null) continue;
                if (pool.size() == 0 && !poolKey.equals(JigsawPools.EMPTY_POOL)) continue;
                Pool fallback = e.pools().pool(pool.fallback);
                if (fallback == null) continue;
                if (fallback.size() == 0 && !pool.fallback.equals(JigsawPools.EMPTY_POOL)) continue;

                boolean inside = bb.isInside(tx, ty, tz);
                FreeRef free;
                if (inside) {
                    free = inner;
                    if (inner.value == null) inner.value = FreeSpace.of(bb);
                } else {
                    free = freeRef;
                }
                List<Element> candidates = new ArrayList<>();
                if (depth != maxDepth) candidates.addAll(pool.shuffledTemplates(random));
                candidates.addAll(fallback.shuffledTemplates(random));

                for (Element cand : candidates) {
                    if (cand == JigsawPools.EMPTY) break;
                    for (int rot2 : shuffledRotations(random)) {
                        List<Jig> candJigs = cand.shuffledJigsaws(e, 0, 0, 0, rot2, random);
                        BoundingBox candBox0 = cand.boundingBox(e, 0, 0, 0, rot2);
                        int expansion = 0;
                        if (useExpansionHack && candBox0.maxY() - candBox0.minY() + 1 <= 16) {
                            for (Jig cj : candJigs) {
                                int f = JigsawPools.frontFacing(table, cj.state());
                                int v;
                                if (!candBox0.isInside(cj.x() + STEP_X[f], cj.y() + STEP_Y[f], cj.z() + STEP_Z[f])) {
                                    v = 0;
                                } else {
                                    Pool p = e.pools().pool(JigsawPools.rl(cj.pool()));
                                    int a = p == null ? 0 : p.maxSize(e);
                                    Pool fb = p == null ? null : e.pools().pool(p.fallback);
                                    int b = fb == null ? 0 : fb.maxSize(e);
                                    v = Math.max(a, b);
                                }
                                expansion = Math.max(expansion, v);
                            }
                        }
                        for (Jig cj : candJigs) {
                            if (!JigsawPools.canAttach(table, jig, cj)) continue;
                            int dx = tx - cj.x(), dy0 = ty - cj.y(), dz = tz - cj.z();
                            BoundingBox candBox = cand.boundingBox(e, dx, dy0, dz, rot2);
                            int candMinY = candBox.minY();
                            boolean candRigid = cand.rigid();
                            int cjY = cj.y();
                            int dy = relY - cjY + STEP_Y[facing];
                            int targetY;
                            if (rigid && candRigid) {
                                targetY = minY + dy;
                            } else {
                                if (surfaceY == -1) surfaceY = terrain.firstFreeHeight(TerrainAccess.HM_WORLD_SURFACE_WG, jig.x(), jig.z());
                                targetY = surfaceY - cjY;
                            }
                            int shift = targetY - candMinY;
                            BoundingBox box2 = new BoundingBox(candBox.minX(), candBox.minY() + shift, candBox.minZ(),
                                candBox.maxX(), candBox.maxY() + shift, candBox.maxZ());
                            int nx = dx, ny = dy0 + shift, nz = dz;
                            if (expansion > 0) {
                                int h = Math.max(expansion + 1, box2.maxY() - box2.minY());
                                box2.encapsulate(box2.minX(), box2.minY() + h, box2.minZ(), box2.minX(), box2.minY() + h, box2.minZ());
                            }
                            if (!free.value.contains(box2)) continue;
                            free.value.subtract(box2);
                            int pieceGround = piece.groundLevelDelta;
                            int g2 = candRigid ? pieceGround - dy : cand.groundLevelDelta();
                            JigsawPiece np = new JigsawPiece(cand, nx, ny, nz, g2, rot2, box2);
                            int junctionY;
                            if (rigid) {
                                junctionY = minY + relY;
                            } else if (candRigid) {
                                junctionY = targetY + cjY;
                            } else {
                                if (surfaceY == -1) surfaceY = terrain.firstFreeHeight(TerrainAccess.HM_WORLD_SURFACE_WG, jig.x(), jig.z());
                                junctionY = surfaceY + dy / 2;
                            }
                            piece.junctions.add(new JigsawPiece.Junction(tx, junctionY - relY + pieceGround, tz, dy, cand.rigid()));
                            np.junctions.add(new JigsawPiece.Junction(jig.x(), junctionY - cjY + g2, jig.z(), -dy, element.rigid()));
                            pieces.add(np);
                            if (depth + 1 <= maxDepth) queue.addLast(new Item(np, free, depth + 1));
                            continue outer;
                        }
                    }
                }
            }
        }

        boolean useExpansionHack;

        Placer withExpansionHack(boolean v) { useExpansionHack = v; return this; }

        /** Rotation.getShuffled(random) */
        private static int[] shuffledRotations(LegacyRandom random) {
            List<Integer> l = new ArrayList<>(List.of(0, 1, 2, 3));
            JigsawPools.shuffle(l, random);
            return new int[]{l.get(0), l.get(1), l.get(2), l.get(3)};
        }
    }
}
