package org.bukkit.craftbukkit.generator.structure;

import com.google.common.collect.ImmutableList;
import java.util.Collection;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.Structure;
import org.bukkit.generator.structure.StructurePiece;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.util.BoundingBox;
import org.domi.furnace.api.world.StructureStartInfo;
import org.domi.furnace.compat.paper.PdcViews;
import org.domi.furnace.compat.paper.StructurePdc;

/**
 * Paper CraftGeneratedStructure(NMS StructureStart 를 감쌈): 구조물 시작점의 관측 사본. 영속 데이터만 살아 있다 —
 * 시작 청크 소유 스레드에서 읽고(아니면 ThreadOwnershipException), 쓰기는 예약한다.
 */
public class CraftGeneratedStructure implements GeneratedStructure {

    private final String dimension;
    private final StructureStartInfo info;
    private List<StructurePiece> pieces;
    private PersistentDataContainer pdc;

    public CraftGeneratedStructure(String dimension, StructureStartInfo info) {
        this.dimension = dimension;
        this.info = info;
    }

    @Override
    public BoundingBox getBoundingBox() {
        var b = info.box();
        return new BoundingBox(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    @Override
    public Structure getStructure() { return Registry.STRUCTURE.getOrThrow(NamespacedKey.fromString(info.structure())); }

    @Override
    public Collection<StructurePiece> getPieces() {
        if (pieces == null) {
            ImmutableList.Builder<StructurePiece> b = ImmutableList.builder();
            for (var box : info.pieces()) b.add(new CraftStructurePiece(box));
            pieces = b.build();
        }
        return pieces;
    }

    @Override
    public PersistentDataContainer getPersistentDataContainer() {
        if (pdc == null) pdc = PdcViews.craft(new StructurePdc(dimension, info.chunkX(), info.chunkZ(), info.structure()));
        return pdc;
    }
}
