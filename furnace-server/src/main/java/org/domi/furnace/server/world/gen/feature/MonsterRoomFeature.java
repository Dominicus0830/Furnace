// monster_room — 바닐라 MonsterRoomFeature(던전) 포팅. RNG 소비 순서까지 1:1.
// 방 모양·벽(이끼 조약돌/조약돌)·상자 2개·스포너를 놓고, 상자의 전리품 표(시드 nextLong)와 스포너의 몹(nextInt(4))을 블록 엔티티로 남긴다.
package org.domi.furnace.server.world.gen.feature;

import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.world.BlockAttrs;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.MonsterRoomFeature")
public final class MonsterRoomFeature implements ConfiguredFeature {

    // Direction.Plane.HORIZONTAL 순서(NORTH, EAST, SOUTH, WEST)와 이름
    private static final int[][] HORIZONTAL = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
    private static final String[] HORIZONTAL_NAME = {"north", "east", "south", "west"};
    private static final int NORTH = 0;

    private final BlockAttrs attrs = BlockAttrs.get();
    private final BlockRegistry registry;
    private final int caveAir;
    private final int cobblestone;
    private final int mossyCobblestone;
    private final int spawner;
    private final int[] chestByFacing = new int[4];
    private final Set<Integer> cannotReplaceBlocks;
    private final int chestBlock;
    private final int spawnerBlock;

    public MonsterRoomFeature(BlockRegistry registry) {
        this.registry = registry;
        this.caveAir = registry.defaultStateId("minecraft:cave_air");
        this.cobblestone = registry.defaultStateId("minecraft:cobblestone");
        this.mossyCobblestone = registry.defaultStateId("minecraft:mossy_cobblestone");
        this.spawner = registry.defaultStateId("minecraft:spawner");
        for (int i = 0; i < 4; i++) {
            chestByFacing[i] = registry.stateIdOrAir("minecraft:chest",
                Map.of("facing", HORIZONTAL_NAME[i], "type", "single", "waterlogged", "false"));
        }
        java.util.HashSet<Integer> blocks = new java.util.HashSet<>();
        for (String b : BlockTags.get().blocksOf("minecraft:features_cannot_replace")) {
            for (int s : registry.stateIdsForBlock(b)) blocks.add(attrs.blockIndex(s));
        }
        this.cannotReplaceBlocks = Set.copyOf(blocks);
        this.chestBlock = attrs.blockIndex(chestByFacing[NORTH]);
        this.spawnerBlock = attrs.blockIndex(spawner);
    }

    @Override
    public boolean place(FeatureWorldView view, WorldgenRandom random, int x, int y, int z) {
        int xr = random.nextInt(2) + 2;
        int xMin = -xr - 1;
        int xMax = xr + 1;
        int zr = random.nextInt(2) + 2;
        int zMin = -zr - 1;
        int zMax = zr + 1;
        int openings = 0;

        for (int dx = xMin; dx <= xMax; dx++) {
            for (int dy = -1; dy <= 4; dy++) {
                for (int dz = zMin; dz <= zMax; dz++) {
                    boolean solid = attrs.isSolid(view.getBlock(x + dx, y + dy, z + dz));
                    if (dy == -1 && !solid) return false;
                    if (dy == 4 && !solid) return false;
                    if ((dx == xMin || dx == xMax || dz == zMin || dz == zMax) && dy == 0
                        && attrs.isAir(view.getBlock(x + dx, y + dy, z + dz))
                        && attrs.isAir(view.getBlock(x + dx, y + dy + 1, z + dz))) {
                        openings++;
                    }
                }
            }
        }
        if (openings < 1 || openings > 5) return false;

        for (int dx = xMin; dx <= xMax; dx++) {
            for (int dy = 3; dy >= -1; dy--) {
                for (int dz = zMin; dz <= zMax; dz++) {
                    int px = x + dx, py = y + dy, pz = z + dz;
                    int state = view.getBlock(px, py, pz);
                    if (dx == xMin || dy == -1 || dz == zMin || dx == xMax || dy == 4 || dz == zMax) {
                        if (py >= view.minY() && !attrs.isSolid(view.getBlock(px, py - 1, pz))) {
                            view.setBlock(px, py, pz, caveAir);
                        } else if (attrs.isSolid(state) && attrs.blockIndex(state) != chestBlock) {
                            if (dy == -1 && random.nextInt(4) != 0) {
                                safeSet(view, px, py, pz, mossyCobblestone);
                            } else {
                                safeSet(view, px, py, pz, cobblestone);
                            }
                        }
                    } else if (attrs.blockIndex(state) != chestBlock && attrs.blockIndex(state) != spawnerBlock) {
                        safeSet(view, px, py, pz, caveAir);
                    }
                }
            }
        }

        for (int chest = 0; chest < 2; chest++) {
            for (int attempt = 0; attempt < 3; attempt++) {
                int cx = x + random.nextInt(xr * 2 + 1) - xr;
                int cy = y;
                int cz = z + random.nextInt(zr * 2 + 1) - zr;
                if (!attrs.isAir(view.getBlock(cx, cy, cz))) continue;
                int solidNeighbors = 0;
                for (int[] d : HORIZONTAL) {
                    if (attrs.isSolid(view.getBlock(cx + d[0], cy, cz + d[1]))) solidNeighbors++;
                }
                if (solidNeighbors == 1) {
                    safeSet(view, cx, cy, cz, reorientChest(view, cx, cy, cz));
                    // RandomizableContainer.setBlockEntityLootTable: 그 칸 블록 엔티티가 있을 때만 loot table seed
                    if (view.blockEntityPresent(cx, cy, cz, FeatureSupport.RANDOMIZABLE_CONTAINERS)) {
                        NbtCompound nbt = blockEntity("minecraft:chest", cx, cy, cz);
                        nbt.putString("LootTable", LOOT_TABLE);
                        nbt.putLong("LootTableSeed", random.nextLong());
                        view.putGeneratedBlockEntity(cx, cy, cz, nbt);
                    }
                    break;
                }
            }
        }

        safeSet(view, x, y, z, spawner);
        // getBlockEntity(origin) instanceof SpawnerBlockEntity 일 때만 스포너 몹 종류(Util.getRandom(MOBS)) — 겹친 던전의 상자가 있던 칸이면 스포너가 아니다
        if (view.blockEntityPresent(x, y, z, SPAWNER) && view.getBlock(x, y, z) == spawner) {
            NbtCompound entity = new NbtCompound();
            entity.putString("id", MOBS[random.nextInt(MOBS.length)]);
            NbtCompound spawnData = new NbtCompound();
            spawnData.putCompound("entity", entity);
            NbtCompound nbt = blockEntity("minecraft:mob_spawner", x, y, z);
            // 새 스포너에 몹을 정한 뒤의 저장 꼴(폐광·요새 스포너와 같다) — 빠뜨리면 첫 대기가 0틱이 되고 후보 목록이 생긴다
            nbt.put("Delay", (short) 20);
            nbt.put("MinSpawnDelay", (short) 200);
            nbt.put("MaxSpawnDelay", (short) 800);
            nbt.put("SpawnCount", (short) 4);
            nbt.put("MaxNearbyEntities", (short) 6);
            nbt.put("RequiredPlayerRange", (short) 16);
            nbt.put("SpawnRange", (short) 4);
            nbt.putCompound("SpawnData", spawnData);
            nbt.putList("SpawnPotentials", new NbtList((byte) 10));
            view.putGeneratedBlockEntity(x, y, z, nbt);
        }
        return true;
    }

    private static final String LOOT_TABLE = "minecraft:chests/simple_dungeon";
    /** 바닐라 MOBS(순서·겹침 그대로 — 좀비가 두 번). */
    private static final String[] MOBS = {"minecraft:skeleton", "minecraft:zombie", "minecraft:zombie", "minecraft:spider"};

    private static NbtCompound blockEntity(String id, int x, int y, int z) {
        NbtCompound nbt = new NbtCompound();
        nbt.putString("id", id);
        nbt.putInt("x", x); nbt.putInt("y", y); nbt.putInt("z", z);
        return nbt;
    }

    private static final java.util.Set<String> SPAWNER = java.util.Set.of("minecraft:mob_spawner");

    private void safeSet(FeatureWorldView view, int x, int y, int z, int state) {
        if (!cannotReplaceBlocks.contains(attrs.blockIndex(view.getBlock(x, y, z)))) {
            view.setBlock(x, y, z, state);
        }
    }

    /** 바닐라 StructurePiece.reorient(level, pos, chest 기본 상태). */
    private int reorientChest(FeatureWorldView view, int x, int y, int z) {
        int direction = -1;
        for (int i = 0; i < 4; i++) {
            int nx = x + HORIZONTAL[i][0], nz = z + HORIZONTAL[i][1];
            int ns = view.getBlock(nx, y, nz);
            if (attrs.blockIndex(ns) == chestBlock) return chestByFacing[NORTH];
            if (attrs.isSolidRender(ns)) {
                if (direction != -1) {
                    direction = -1;
                    break;
                }
                direction = i;
            }
        }
        if (direction != -1) return chestByFacing[opposite(direction)];
        int d = NORTH; // 기본 상태의 FACING
        if (solidRender(view, x, y, z, d)) d = opposite(d);
        if (solidRender(view, x, y, z, d)) d = clockwise(d);
        if (solidRender(view, x, y, z, d)) d = opposite(d);
        return chestByFacing[d];
    }

    private boolean solidRender(FeatureWorldView view, int x, int y, int z, int dir) {
        return attrs.isSolidRender(view.getBlock(x + HORIZONTAL[dir][0], y, z + HORIZONTAL[dir][1]));
    }

    private static int opposite(int d) {
        return (d + 2) & 3;
    }

    private static int clockwise(int d) {
        return (d + 1) & 3;
    }
}
