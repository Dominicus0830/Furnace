package io.papermc.paper.configuration.type;

import io.papermc.paper.configuration.type.number.IntOr;

/**
 * Paper 몹 사라짐 거리(Paper 1.21.1 {@code DespawnRange} 몸통 그대로). 잘못된 한계(0 이하)는 Paper 가 설정 읽기 오류(configurate
 * {@code SerializationException})로 알리지만 Furnace 에는 configurate 가 없어 같은 문장의 IllegalStateException 으로 알린다 — Furnace 는
 * Paper 설정 파일을 읽지 않으므로 기본값(바닐라 거리)에서는 일어나지 않는다.
 */
public final class DespawnRange {
    private final IntOr.Default horizontalLimit;
    private final IntOr.Default verticalLimit;
    private final boolean wasDefinedViaLongSyntax;
    private double preComputedHorizontalLimitSquared;
    private double preComputedHorizontalLimitSquaredOverVerticalLimitSquared;
    private int preComputedVanillaDefaultLimit;

    public DespawnRange(IntOr.Default generalLimit) { this(generalLimit, generalLimit, false); }

    public DespawnRange(IntOr.Default horizontalLimit, IntOr.Default verticalLimit, boolean wasDefinedViaLongSyntax) {
        this.horizontalLimit = horizontalLimit;
        this.verticalLimit = verticalLimit;
        this.wasDefinedViaLongSyntax = wasDefinedViaLongSyntax;
    }

    public void preComputed(int defaultDistanceLimit, String identifier) {
        if (verticalLimit.or(defaultDistanceLimit) <= 0) throw new IllegalStateException("Vertical limit must be greater than 0 for " + identifier);
        if (horizontalLimit.or(defaultDistanceLimit) <= 0) throw new IllegalStateException("Horizontal limit must be greater than 0 for " + identifier);
        this.preComputedVanillaDefaultLimit = defaultDistanceLimit;
        this.preComputedHorizontalLimitSquared = Math.pow(horizontalLimit.or(defaultDistanceLimit), 2.0);
        if (!horizontalLimit.isDefined() && !verticalLimit.isDefined()) {
            this.preComputedHorizontalLimitSquaredOverVerticalLimitSquared = 1.0;
        } else {
            this.preComputedHorizontalLimitSquaredOverVerticalLimitSquared =
                    preComputedHorizontalLimitSquared / Math.pow(verticalLimit.or(defaultDistanceLimit), 2.0);
        }
    }

    public boolean shouldDespawn(Shape shape, double dxSqr, double dySqr, double dzSqr, double dy) {
        if (shape == Shape.ELLIPSOID) {
            return dxSqr + dzSqr + dySqr * preComputedHorizontalLimitSquaredOverVerticalLimitSquared > preComputedHorizontalLimitSquared;
        }
        return dxSqr + dzSqr > preComputedHorizontalLimitSquared || dy > verticalLimit.or(preComputedVanillaDefaultLimit);
    }

    public boolean wasDefinedViaLongSyntax() { return wasDefinedViaLongSyntax; }

    public enum Shape {
        CYLINDER, ELLIPSOID
    }
}
