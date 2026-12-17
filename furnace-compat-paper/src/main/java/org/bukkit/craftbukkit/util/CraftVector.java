package org.bukkit.craftbukkit.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.bukkit.util.Vector;

/** Paper CraftVector: NMS 벡터 ↔ Bukkit 벡터. */
public final class CraftVector {

    private CraftVector() {}

    public static Vector toBukkit(Vec3 nms) {
        return new Vector(nms.x, nms.y, nms.z);
    }

    public static Vec3 toNMS(Vector bukkit) {
        return new Vec3(bukkit.getX(), bukkit.getY(), bukkit.getZ());
    }

    public static Vector toBukkit(BlockPos nms) {
        return new Vector(nms.getX(), nms.getY(), nms.getZ());
    }

    public static BlockPos toBlockPos(Vector bukkit) {
        return new BlockPos(bukkit.getBlockX(), bukkit.getBlockY(), bukkit.getBlockZ());
    }
}
