package org.bukkit.craftbukkit.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.bukkit.util.BoundingBox;

/** Paper CraftVoxelShape: 상자 목록(minX,minY,minZ,maxX,maxY,maxZ 반복)을 든 모양. Paper 생성자는 NMS 모양을 받아 서명이 달라 정적 of 로 만든다. */
public final class CraftVoxelShape implements org.bukkit.util.VoxelShape {

    private final double[] boxes;

    private CraftVoxelShape(double[] boxes) { this.boxes = boxes; }

    /** Paper CraftVoxelShape(NMS 모양). */
    public CraftVoxelShape(net.minecraft.world.phys.shapes.VoxelShape shape) {
        boxes = org.domi.furnace.compat.nms.NmsShapes.boxes(shape);
    }

    public static CraftVoxelShape of(double[] boxes) { return new CraftVoxelShape(boxes.clone()); }

    @Override
    public Collection<BoundingBox> getBoundingBoxes() {
        List<BoundingBox> out = new ArrayList<>(boxes.length / 6);
        for (int i = 0; i + 5 < boxes.length; i += 6) out.add(new BoundingBox(boxes[i], boxes[i + 1], boxes[i + 2], boxes[i + 3], boxes[i + 4], boxes[i + 5]));
        return out;
    }

    @Override
    public boolean overlaps(BoundingBox other) {
        if (other == null) throw new IllegalArgumentException("Other cannot be null");
        for (BoundingBox b : getBoundingBoxes()) if (b.overlaps(other)) return true;
        return false;
    }
}
