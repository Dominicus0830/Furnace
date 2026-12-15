package org.bukkit.craftbukkit.generator.structure;

import org.bukkit.generator.structure.StructurePiece;
import org.bukkit.util.BoundingBox;
import org.domi.furnace.api.world.StructureStartInfo;

/** Paper CraftStructurePiece(NMS StructurePiece 를 감쌈) — Furnace 는 그 조각의 상자를 쥔다. */
public class CraftStructurePiece implements StructurePiece {

    private final StructureStartInfo.Box box;

    public CraftStructurePiece(StructureStartInfo.Box box) { this.box = box; }

    @Override
    public BoundingBox getBoundingBox() { return new BoundingBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()); }
}
