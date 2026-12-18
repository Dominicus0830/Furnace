// Bukkit Structure#place 의 몸통(Paper CraftStructure#place 의 뒤쪽) — Paper 클래스 안에 람다를 새로 넣지 않으려고 따로 둔다.
package org.domi.furnace.compat.paper;

import java.util.Collection;
import java.util.Random;
import org.bukkit.RegionAccessor;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.util.BlockTransformer;
import org.bukkit.util.BlockVector;
import org.bukkit.util.EntityTransformer;
import org.domi.furnace.api.structure.PlaceOptions;
import org.domi.furnace.api.structure.StructureMirror;
import org.domi.furnace.api.structure.Template;

public final class CompatStructures {

    private CompatStructures() {}

    /** Paper 생성자는 NMS 저장소·레지스트리를 받는다 — Furnace 는 서버 API 로 닿으므로 패키지 안 생성자를 반사로 부른다(CraftServer 의 필드). */
    public static org.bukkit.structure.StructureManager newManager() {
        try {
            var c = org.bukkit.craftbukkit.structure.CraftStructureManager.class.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Paper: StructurePlaceSettings(대칭·회전·엔티티·BlockRotProcessor(integrity)·플러그인 난수, 팔레트 번호) 로 placeInWorld(flag 2).
     * 음수 팔레트는 난수로 고른다(Paper 의 palette &gt;= 0 검사).
     */
    public static void place(Template template, RegionAccessor regionAccessor, BlockVector location, boolean includeEntities, StructureRotation structureRotation,
                             Mirror mirror, int palette, float integrity, Random random, Collection<BlockTransformer> blockTransformers,
                             Collection<EntityTransformer> entityTransformers) {
        if (!blockTransformers.isEmpty() || !entityTransformers.isEmpty()) {
            throw new UnsupportedFeature("Structure#place(BlockTransformer/EntityTransformer)", "structure transformers are not wired yet");
        }
        PlaceOptions options = new PlaceOptions(org.domi.furnace.api.structure.StructureRotation.valueOf(structureRotation.name()), StructureMirror.valueOf(mirror.name()),
                includeEntities, integrity, 0L, Math.max(-1, palette));
        var pos = new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        if (regionAccessor instanceof org.bukkit.craftbukkit.CraftWorld world) {
            Compat.furnace().structures().placeTemplateNow(template, world.furnaceHandle(), pos, options, random);
            return;
        }
        // Paper 는 CraftRegionAccessor 로 캐스트한다(생성 중 영역 LimitedRegion 도 받는다)
        org.bukkit.craftbukkit.CraftRegionAccessor accessor = (org.bukkit.craftbukkit.CraftRegionAccessor) regionAccessor;
        throw new UnsupportedFeature("Structure#place(" + accessor.getClass().getSimpleName() + ")", "placing a structure into a region being generated is not wired yet");
    }
}
