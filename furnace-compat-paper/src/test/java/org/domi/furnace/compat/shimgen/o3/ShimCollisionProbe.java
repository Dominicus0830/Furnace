package org.domi.furnace.compat.shimgen.o3;

import ca.spottedleaf.moonrise.patches.collisions.CollisionUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * moonrise CollisionUtil(2026-12-16) — shim 쪽. {@link CollisionUtilShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * 여러 모양 블록(계단·반 블록·울타리·담·모루·호퍼·대나무·눈 층)과 보트를 놓고, 무작위 상자·이동마다
 * getCollisions + performCollisions 결과가 서버 Entity.collideBoundingBox(바닐라 collideBoundingBox, 문맥 없음)와 비트까지 같은지,
 * CHECK_ONLY 가 서버 noCollision 의 반대인지 본다.
 */
public final class ShimCollisionProbe {
    static FurnaceTestServer server;
    static BlockPos at;

    private ShimCollisionProbe() {}

    /** 몸통이 전체 껍데기에만 있어(Paper 몸통 복사) 실행 때 찾아 부른다. */
    static Vec3 performCollisions(Vec3 move, AABB box, List<VoxelShape> voxels, List<AABB> aabbs) {
        try {
            return (Vec3) CollisionUtil.class.getMethod("performCollisions", Vec3.class, AABB.class, List.class, List.class).invoke(null, move, box, voxels, aabbs);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("performCollisions", e);
        }
    }

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static final Material[] PALETTE = {
        Material.STONE, Material.OAK_SLAB, Material.OAK_STAIRS, Material.OAK_FENCE, Material.COBBLESTONE_WALL, Material.ANVIL,
        Material.HOPPER, Material.BAMBOO, Material.SNOW, Material.LANTERN, Material.CHAIN, Material.GLASS_PANE, Material.SOUL_SAND,
        Material.POINTED_DRIPSTONE, Material.AIR, Material.AIR, Material.AIR, Material.AIR
    };

    public static List<String> run() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("CollisionProbe");
            server.tick(3);
            var loc = tp.player().location();
            at = new BlockPos((int) Math.floor(loc.x()) + 4, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 4);
            org.bukkit.World bw = Compat.player(tp.player()).getWorld();
            ServerLevel level = ((CraftWorld) bw).getHandle();
            Random rnd = new Random(1216);
            on(() -> {
                for (int dx = 0; dx < 8; dx++) {
                    for (int dy = 0; dy < 4; dy++) {
                        for (int dz = 0; dz < 8; dz++) {
                            bw.getBlockAt(at.x() + dx, at.y() + dy, at.z() + dz).setType(PALETTE[rnd.nextInt(PALETTE.length)]);
                        }
                    }
                }
                Entity boat = EntityType.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
                boat.moveTo(at.x() + 4.5, at.y() + 2, at.z() + 4.5, 0.0F, 0.0F);
                if (!level.addFreshEntity(boat, SpawnReason.CUSTOM)) out.add("boat not added");
                return null;
            });
            server.tick(2);
            on(() -> {
                ChunkLevel lv = server.internals().world().regionizer().ownerOf(at.x() >> 4, at.z() >> 4).level();
                int clipped = 0, hits = 0, mismatches = 0;
                for (int i = 0; i < 4000; i++) {
                    double w = new double[] {0.6, 0.98, 0.3125, 1.375}[rnd.nextInt(4)], h = new double[] {0.7, 1.8, 0.25, 0.5625}[rnd.nextInt(4)];
                    double x = at.x() - 1 + rnd.nextDouble() * 10, y = at.y() - 1 + rnd.nextDouble() * 6, z = at.z() - 1 + rnd.nextDouble() * 10;
                    if (rnd.nextInt(4) == 0) y = Math.floor(y) + new double[] {0.0, 0.5, 0.9375, 0.1875}[rnd.nextInt(4)];   // 윗면에 딱 붙은 높이
                    AABB box = new AABB(x - w / 2, y, z - w / 2, x + w / 2, y + h, z + w / 2);
                    double mx = move(rnd), my = move(rnd), mz = move(rnd);
                    AABB swept = new AABB(box.minX + Math.min(mx, 0), box.minY + Math.min(my, 0), box.minZ + Math.min(mz, 0),
                            box.maxX + Math.max(mx, 0), box.maxY + Math.max(my, 0), box.maxZ + Math.max(mz, 0));
                    List<VoxelShape> voxels = new ArrayList<>();
                    List<AABB> aabbs = new ArrayList<>();
                    CollisionUtil.getCollisions(level, null, swept, voxels, aabbs, 0, null, null);
                    Vec3 v = performCollisions(new Vec3(mx, my, mz), box, voxels, aabbs);
                    double[] s = org.domi.furnace.server.entity.Entity.collideBoundingBox(lv, null,
                            new org.domi.furnace.server.entity.AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ), mx, my, mz);
                    boolean serverHit = !lv.noCollision(new org.domi.furnace.server.entity.AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
                    // 처음부터 겹친 상자는 바닐라(격자 칸 경계에서 막음)와 Paper(한 상자 모양은 상자 수학 — 겹친 상자는 막지 않음)가 일부러 다르다: 견주지 않는다
                    if (!serverHit && (v.x != s[0] || v.y != s[1] || v.z != s[2])) {
                        if (++mismatches <= 5) {
                            out.add("move #" + i + " box " + box + " by (" + mx + ", " + my + ", " + mz + "): paper (" + v.x + ", " + v.y + ", " + v.z
                                    + ") server (" + s[0] + ", " + s[1] + ", " + s[2] + ")");
                        }
                    }
                    if (!serverHit && (s[0] != mx || s[1] != my || s[2] != mz)) clipped++;
                    boolean paperHit = CollisionUtil.getCollisions(level, null, box, null, null, CollisionUtil.COLLISION_FLAG_CHECK_ONLY, null, null);
                    if (paperHit != serverHit && ++mismatches <= 5) out.add("check-only #" + i + " box " + box + ": paper " + paperHit + " server " + serverHit);
                    if (serverHit) hits++;
                }
                if (mismatches > 5) out.add(mismatches + " mismatches in total");
                if (clipped < 200) out.add("too few clipped moves: " + clipped);
                if (hits < 200) out.add("too few overlapping boxes: " + hits);
                // 보트 하나만 겹치는 상자: 엔티티 충돌 상자가 보트의 것
                List<AABB> ents = new ArrayList<>();
                AABB aroundBoat = new AABB(at.x() + 3.5, at.y() + 2.2, at.z() + 3.5, at.x() + 5.5, at.y() + 2.4, at.z() + 5.5);
                CollisionUtil.getEntityHardCollisions(level, null, aroundBoat, ents, 0, null);
                if (ents.size() != 1) out.add("boat colliders: " + ents);
                List<AABB> none = new ArrayList<>();
                CollisionUtil.getEntityHardCollisions(level, null, aroundBoat, none, 0, e -> false);
                if (!none.isEmpty()) out.add("predicate ignored: " + none);
                // 보더: 안쪽 상자는 안 부딪히고, 보더를 넘는 상자는 부딪히며, 보더 모양은 바닐라 격자(빈 모양 아님)
                var border = level.getWorldBorder();
                if (CollisionUtil.isCollidingWithBorder(border, new AABB(0, 0, 0, 1, 1, 1))) out.add("inside box collides with the border");
                if (!CollisionUtil.isCollidingWithBorder(border, new AABB(border.getMaxX() - 0.5, 0, 0, border.getMaxX() + 0.5, 1, 1))) out.add("box over the border does not collide");
                var bs = border.getCollisionShape();
                if (bs.shape == null || bs.isEmpty()) out.add("border shape: " + bs);
                return null;
            });
        } catch (Throwable t) {
            var w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            out.add("threw: " + w);
        } finally {
            server.close();
        }
        return out;
    }

    /** 0(4분의 1), 작은 값, 큰 값 섞어서. */
    static double move(Random rnd) {
        return switch (rnd.nextInt(4)) {
            case 0 -> 0.0;
            case 1 -> (rnd.nextDouble() - 0.5) * 0.2;
            default -> (rnd.nextDouble() - 0.5) * 5.0;
        };
    }
}
