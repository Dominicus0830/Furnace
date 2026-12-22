// 바닐라 노이즈 라우터가 그 칸에서 내는 값. {@link World#noiseSample}.
package org.domi.furnace.api.world;

/**
 * 기후 6값은 바이옴 판정과 같은 4칸 격자에서, finalDensity 는 그 칸에서 계산한다. finalDensity 가 0 보다 크면 대략 지형이다
 * (실제 생성은 칸 묶음 사이를 보간하고 동굴·대수층·표면 규칙을 더하므로 지표 근처에서는 다를 수 있다).
 */
public record NoiseSample(double temperature, double humidity, double continentalness, double erosion, double depth, double weirdness,
                          double finalDensity) {}
