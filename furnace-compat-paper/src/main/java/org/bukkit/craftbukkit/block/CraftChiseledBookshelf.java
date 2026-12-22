// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 chiseled_bookshelf 의 블록 상태(Paper CraftChiseledBookshelf 이름). */
public class CraftChiseledBookshelf extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.ChiseledBookshelf {

    public CraftChiseledBookshelf(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public int getSlot(org.bukkit.util.Vector p) {   // Paper CraftChiseledBookshelf.getSlot + ChiseledBookShelfBlock.getSection
        double u = switch (((org.bukkit.block.data.Directional) getBlockData()).getFacing().name()) {
            case "NORTH" -> 1.0 - p.getX();
            case "SOUTH" -> p.getX();
            case "WEST" -> p.getZ();
            case "EAST" -> 1.0 - p.getZ();
            default -> Double.NaN;
        };
        if (Double.isNaN(u)) return -1;
        float x = (float) u;
        int column = x < 0.375F ? 0 : x < 0.6875F ? 1 : 2;
        return column + ((float) p.getY() >= 0.5F ? 0 : 3);
    }
}
