package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.domi.furnace.api.internal.GeneratorInternals;

/**
 * 바닐라 Beardifier 자리: 서버가 그 청크에 대해 계산한 구조물 지형 맞춤 밀도({@link GeneratorInternals#beardifier})를 준다. 바닐라 생성자에는 빈 조각·이음 목록을
 * 넘긴다(바닐라 계산은 서버가 한다). 최솟값·최댓값은 바닐라 그대로(무한).
 */
public final class NmsBeardifier extends Beardifier {

    private final GeneratorInternals.Beard beard;

    NmsBeardifier(GeneratorInternals.Beard beard) {
        super(new ObjectArrayList<>().iterator(), new ObjectArrayList<>().iterator());
        this.beard = beard;
    }

    @Override
    public double compute(DensityFunction.FunctionContext pos) { return beard.compute(pos.blockX(), pos.blockY(), pos.blockZ()); }
}
