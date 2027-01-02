// 바닐라 SelectableSlotContainer: 앞면을 가로·세로로 나눈 칸 가운데 맞은 칸(조각된 책장 2×3, 선반 1×3).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.SelectableSlotContainer")
final class SelectableSlot {

    private SelectableSlot() {}

    /** getHitSlot: 앞면을 맞혔으면 col + row * cols, 아니면 -1. */
    static int hitSlot(Hit hit, int facing, int rows, int cols) {
        if (hit.face() != facing) return -1;
        Pos rel = hit.pos().relative(facing);
        double x = hit.x() - rel.x(), y = hit.y() - rel.y(), z = hit.z() - rel.z();
        float u, v = (float) y;
        switch (facing) {
            case Dir.NORTH -> u = (float) (1.0 - x);
            case Dir.SOUTH -> u = (float) x;
            case Dir.WEST -> u = (float) z;
            case Dir.EAST -> u = (float) (1.0 - z);
            default -> { return -1; }
        }
        return section(u, cols) + section(1.0F - v, rows) * cols;
    }

    private static int section(float value, int count) {
        float f = value * 16.0F;
        float part = 16.0F / count;
        return Math.clamp((int) Math.floor(f / part), 0, count - 1);
    }
}
