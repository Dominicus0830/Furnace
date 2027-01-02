package net.minecraft.world.level.levelgen;

import java.util.List;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.domi.furnace.compat.nms.NmsShellRef;

/**
 * 바닐라 Beardifier(구조물 둘레 지형 맞춤 밀도)의 손 참조 틀. 실행 때는 전체 껍데기(Paper 생성자·몸통 복사)가 이 클래스를 가린다.
 * 호환 계층의 {@link org.domi.furnace.compat.nms.NmsBeardifier} 가 이 클래스를 이어 서버의 구조물 맞춤 값을 준다 — 플러그인이 부르는
 * {@code Beardifier.forStructuresInChunk} 는 연결 줄로 그것을 돌려준다(Terra 생성기 바꿔 끼우기). 껍데기와 같은 이름·서술자의 멤버만 둔다
 * (하위 클래스가 부르거나 덮는 것 — 껍데기 참조 검사가 살아 있는지 본다).
 */
@NmsShellRef
public class Beardifier implements DensityFunctions.BeardifierOrMarker {

    public Beardifier(List<?> pieces, List<?> junctions, BoundingBox affectedBox) {
    }

    public double compute(DensityFunction.FunctionContext pos) {
        throw new UnsupportedOperationException("shell ref");
    }

    public double minValue() { return Double.NEGATIVE_INFINITY; }

    public double maxValue() { return Double.POSITIVE_INFINITY; }
}
