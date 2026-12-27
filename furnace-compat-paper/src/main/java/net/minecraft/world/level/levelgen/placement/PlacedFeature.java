package net.minecraft.world.level.levelgen.placement;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/**
 * 배치된 지형지물(Mojang 이름 shim, N2b-6). 바닐라와 같은 레코드: 가리키는 설정된 지형지물 손잡이({@link #feature()})와 배치 조건({@link #placement()}).
 * 레지스트리 항목의 배치 조건은 서버 내장 JSON 을 Paper 객체로 옮긴 것이다({@code NmsWorldgenJson} — 처음 읽을 때 만든다).
 * {@link #place} 는 레지스트리 항목과 서버 데이터에 바로 적힌 것(하위 지형지물)을 서버의 지형 생성 코드로 놓고(T-211), 플러그인이 만든 것과 쓸 수 있는 칸을 스스로 정하는
 * 레벨은 Paper 몸통으로 놓는다({@link ConfiguredFeature#place} 와 같다). 나머지 멤버(코덱·placeWithBiomeCheck)는 Paper 몸통이다.
 */
public record PlacedFeature(Holder<ConfiguredFeature<?, ?>> feature, List<PlacementModifier> placement) {

    /**
     * 바닐라 PlacedFeature#place(level, generator, random, origin): top feature 없이 배치 조건을 거쳐 놓는다 — 바이옴 거르기가 들어 있으면 바닐라처럼
     * IllegalStateException.
     */
    public boolean place(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.chunk.ChunkGenerator generator,
                         net.minecraft.util.RandomSource random, net.minecraft.core.BlockPos origin) {
        var key = org.domi.furnace.compat.nms.NmsWorldgen.placedFeatures().getKey(this);
        String id = key != null ? key.toString() : org.domi.furnace.compat.nms.NmsWorldgen.inlineJson(this);
        if (org.domi.furnace.compat.nms.NmsFeatures.paperPath(id, level)) return paperPlace(level, generator, random, origin);
        return org.domi.furnace.compat.nms.NmsFeatures.place(true, id, "PlacedFeature#place", level, generator, random, origin);
    }

    @org.domi.furnace.compat.nms.NmsPaperBody("place")
    private boolean paperPlace(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.chunk.ChunkGenerator generator,
                               net.minecraft.util.RandomSource random, net.minecraft.core.BlockPos origin) {
        throw org.domi.furnace.compat.nms.NmsFeatures.noPaperBody("PlacedFeature#place");
    }

    /** 바닐라: 가리키는 설정된 지형지물의 {@link ConfiguredFeature#getFeatures()}. */
    public java.util.stream.Stream<ConfiguredFeature<?, ?>> getFeatures() { return feature.value().getFeatures(); }

    @Override
    public String toString() { return "Placed " + feature; }
}
