// 바닐라 StructurePlaceSettings — 템플릿 배치 옵션(미러·회전·피벗·쓰기 상자·프로세서 …).
package org.domi.furnace.server.world.gen.structure.template;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings")
public final class PlaceSettings {
    public int mirror = BlockStateTable.NONE;
    public int rotation = BlockStateTable.ROT_NONE;
    public int pivotX, pivotY, pivotZ;
    public boolean ignoreEntities;
    /** 쓰기 허용 상자 {minX,minY,minZ,maxX,maxY,maxZ}, null이면 제한 없음. */
    public int[] boundingBox;
    /** LiquidSettings.APPLY_WATERLOGGING(기본) 이면 true. */
    public boolean keepLiquids = true;
    public boolean knownShape;
    public boolean finalizeEntities;
    /** 설정되면 모든 getRandom(pos)가 이 난수를 돌려준다. */
    public LegacyRandom random;
    /** Paper StructurePlaceSettings.palette: 0 이상이면 그 팔레트(범위 밖이면 IllegalArgumentException), 아니면 바닐라처럼 난수로 고른다. */
    public int palette = -1;
    /** Paper 구조물 변형기(플러그인 Structure#place) — 없으면 null. */
    public PlaceHook hook;
    public final List<Processor> processors = new ArrayList<>();

    public PlaceSettings copy() {
        PlaceSettings c = new PlaceSettings();
        c.mirror = mirror;
        c.rotation = rotation;
        c.pivotX = pivotX; c.pivotY = pivotY; c.pivotZ = pivotZ;
        c.ignoreEntities = ignoreEntities;
        c.boundingBox = boundingBox == null ? null : boundingBox.clone();
        c.keepLiquids = keepLiquids;
        c.knownShape = knownShape;
        c.finalizeEntities = finalizeEntities;
        c.random = random;
        c.palette = palette;
        c.hook = hook;
        c.processors.addAll(processors);
        return c;
    }

    /** 바닐라 getRandom(pos): 고정 난수가 있으면 그것, 없으면 pos 시드의 LegacyRandomSource. */
    public LegacyRandom getRandom(int x, int y, int z) {
        return random != null ? random : new LegacyRandom(getSeed(x, y, z));
    }

    /** Paper getRandomPalette 의 번호 고르기(팔레트가 비지 않았을 때). */
    public int paletteIndex(int size, int x, int y, int z) {
        if (palette >= 0) {
            if (palette >= size) throw new IllegalArgumentException("Palette index out of bounds. Got " + palette + " where there are only " + size + " palettes available.");
            return palette;
        }
        return getRandom(x, y, z).nextInt(size);
    }

    /** 바닐라 Mth.getSeed(x, y, z). */
    public static long getSeed(int x, int y, int z) {
        long l = (long) (x * 3129871) ^ (long) z * 116129781L ^ (long) y;
        l = l * l * 42317861L + l * 11L;
        return l >> 16;
    }

    public boolean inBox(int x, int y, int z) {
        return boundingBox == null || (x >= boundingBox[0] && x <= boundingBox[3] && y >= boundingBox[1] && y <= boundingBox[4]
            && z >= boundingBox[2] && z <= boundingBox[5]);
    }
}
