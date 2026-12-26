package org.domi.furnace.server.entity.ai;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.*;
import org.domi.furnace.server.entity.*;
import org.domi.furnace.server.entity.ai.navigation.Path;

import java.io.*;
import java.util.*;

/** Furnace 쪽 길 찾기. */
public class FNav {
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
            var n = p.getNode(i);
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

    public static void main(String[] a) throws Exception {
        org.domi.furnace.server.item.ItemContext.install(
                new org.domi.furnace.server.data.TagRegistries(
                        org.domi.furnace.server.net.registry.RegistrySet.load(
                                "registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        try (PrintWriter w = new PrintWriter(System.getenv("MOB_DIFF_OUT") + "/f-nav.txt");
                PrintWriter tw =
                        new PrintWriter(System.getenv("MOB_DIFF_OUT") + "/f-nav-terrain.txt")) {
            for (int seed = 0; seed < Integer.parseInt(a[0]); seed++) {
                var l = new VLevel();
                SplittableRandom r = new SplittableRandom(seed);
                for (int i = 0; i < 420; i++) {
                    Pos p = new Pos(r.nextInt(-14, 15), r.nextInt(-61, -55), r.nextInt(-14, 15));
                    l.setBlock(p, B.defaultState(BLOCKS[r.nextInt(BLOCKS.length)]), 2);
                }
                for (int y = -61; y <= -54; y++)
                    for (int x = -15; x <= 15; x++)
                        for (int z = -15; z <= 15; z++) {
                            int b = l.getBlockState(new Pos(x, y, z));
                            if (!B.isAir(b))
                                tw.println(seed + " " + x + " " + y + " " + z + " " + b);
                        }
                for (String t : MOBS) {
                    Mob m = (Mob) Entities.create(l, "minecraft:" + t);
                    m.moveTo(
                            r.nextInt(-6, 7) + 0.5,
                            -60 + r.nextInt(3),
                            r.nextInt(-6, 7) + 0.5,
                            0,
                            0);
                    m.setOnGround(true);
                    ((LegacyRandomSource) m.random()).setSeed(r.nextLong());
                    for (int k = 0; k < 6; k++) {
                        Pos to =
                                new Pos(
                                        r.nextInt(-14, 15),
                                        r.nextInt(-61, -55),
                                        r.nextInt(-14, 15));
                        Path p = m.getNavigation().createPath(to, r.nextInt(2));
                        w.println(
                                seed + " " + t + " (" + m.x() + ", " + m.y() + ", " + m.z() + ") "
                                        + to.x() + ", " + to.y() + ", " + to.z() + " " + text(p));
                    }
                }
            }
        }
        System.exit(0);
    }
}
