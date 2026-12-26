import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.*;

import java.io.*;
import java.util.*;

/** 바닐라 쪽: 난수 지형에서 길 찾기 결과를 적는다(PathIdentityTest 와 같은 땅). */
public class Nav {
    static final String[] BLOCKS = {
        "stone",
        "stone",
        "stone",
        "dirt",
        "oak_fence",
        "water",
        "lava",
        "oak_door",
        "rail",
        "honey_block",
        "cactus",
        "powder_snow",
        "oak_slab",
        "oak_leaves",
        "oak_trapdoor",
        "cobblestone_wall",
        "magma_block",
        "soul_sand"
    };
    static final String[] MOBS = {
        "villager",
        "frog",
        "goat",
        "spider",
        "bee",
        "dolphin",
        "drowned",
        "iron_golem",
        "chicken",
        "wolf"
    };

    static String text(Path p) {
        if (p == null) return "-";
        StringBuilder s = new StringBuilder().append(p.canReach()).append(p.getDistToTarget());
        for (int i = 0; i < p.getNodeCount(); i++) {
            Node n = p.getNode(i);
            s.append('|')
                    .append(n.x)
                    .append(',')
                    .append(n.y)
                    .append(',')
                    .append(n.z)
                    .append(n.type)
                    .append(n.costMalus)
                    .append(',')
                    .append(n.g);
        }
        return s.toString();
    }

    static void flat(ServerLevel l) {
        for (int x = -16; x <= 16; x++)
            for (int z = -16; z <= 16; z++)
                for (int y = -61; y <= -50; y++)
                    l.setBlock(
                            new BlockPos(x, y, z),
                            (y == -61 ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState(),
                            2 | 16 | 32);
    }

    public static void main(String[] a) throws Exception {
        MinecraftServer s = Boot.start();
        s.submit(
                        () -> {
                            try (PrintWriter w =
                                            new PrintWriter(
                                                    System.getenv("MOB_DIFF_OUT") + "/v-nav.txt");
                                    PrintWriter tw =
                                            new PrintWriter(
                                                    System.getenv("MOB_DIFF_OUT")
                                                            + "/v-nav-terrain.txt")) {
                                ServerLevel l = s.overworld();
                                for (int x = -4; x <= 4; x++)
                                    for (int z = -4; z <= 4; z++) l.setChunkForced(x, z, true);
                                for (int x = -4; x <= 4; x++)
                                    for (int z = -4; z <= 4; z++) l.getChunk(x, z);
                                for (int seed = 0; seed < Integer.parseInt(a[0]); seed++) {
                                    flat(l);
                                    SplittableRandom r = new SplittableRandom(seed);
                                    for (int i = 0; i < 420; i++) {
                                        BlockPos p =
                                                new BlockPos(
                                                        r.nextInt(-14, 15),
                                                        r.nextInt(-61, -55),
                                                        r.nextInt(-14, 15));
                                        l.setBlock(
                                                p,
                                                BuiltInRegistries.BLOCK
                                                        .get(
                                                                new ResourceLocation(
                                                                        BLOCKS[
                                                                                r.nextInt(
                                                                                        BLOCKS.length)]))
                                                        .defaultBlockState(),
                                                2);
                                    }
                                    for (int y = -61; y <= -54; y++)
                                        for (int x = -15; x <= 15; x++)
                                            for (int z = -15; z <= 15; z++) {
                                                BlockState b =
                                                        l.getBlockState(new BlockPos(x, y, z));
                                                if (!b.isAir())
                                                    tw.println(
                                                            seed
                                                                    + " "
                                                                    + x
                                                                    + " "
                                                                    + y
                                                                    + " "
                                                                    + z
                                                                    + " "
                                                                    + Block.getId(b));
                                            }
                                    for (String t : MOBS) {
                                        Mob m =
                                                (Mob)
                                                        BuiltInRegistries.ENTITY_TYPE
                                                                .get(new ResourceLocation(t))
                                                                .create(l);
                                        m.moveTo(
                                                r.nextInt(-6, 7) + 0.5,
                                                -60 + r.nextInt(3),
                                                r.nextInt(-6, 7) + 0.5,
                                                0,
                                                0);
                                        m.setOnGround(true);
                                        m.getRandom().setSeed(r.nextLong());
                                        for (int k = 0; k < 6; k++) {
                                            BlockPos to =
                                                    new BlockPos(
                                                            r.nextInt(-14, 15),
                                                            r.nextInt(-61, -55),
                                                            r.nextInt(-14, 15));
                                            Path p = m.getNavigation().createPath(to, r.nextInt(2));
                                            w.println(
                                                    seed
                                                            + " "
                                                            + t
                                                            + " "
                                                            + m.position()
                                                            + " "
                                                            + to.toShortString()
                                                            + " "
                                                            + text(p));
                                        }
                                    }
                                }
                            } catch (Throwable e) {
                                e.printStackTrace();
                            }
                        })
                .join();
        Runtime.getRuntime().halt(0);
    }
}
