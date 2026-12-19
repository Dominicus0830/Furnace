package org.domi.furnace.server.entity.damage;

/**
 * 서버가 피해 이벤트에 붙이는 이벤트 시점 바닐라 단계 식(몹·플레이어 구현이 따로 있다).
 * 이벤트가 끝나면 {@link org.domi.furnace.server.plugin.GameEvents} 구현이 호환 계층이 정한 단계 값을 {@link #override} 에 적는다 —
 * 있으면 피해를 Paper 규칙(최종 피해 = 단계 합)으로 끝낸다.
 */
public abstract class ServerDamagePreview implements org.domi.furnace.api.event.entity.DamagePreview {

    /** 처리기가 단계를 직접 바꿨을 때 단계 값 8칸(DamagePreview 순서), 아니면 null. BASE 칸은 이벤트의 최종 피해 값이다. */
    public double[] override;

    /** Paper getFinalDamage: 단계 순서대로 double 합. */
    public static double finalDamage(double[] m) {
        double d = 0.0;
        for (double v : m) d += v;
        return d;
    }

    /** Paper computeAmountFromEntityDamageEvent: BASE + BLOCKING + FREEZING + HARD_HAT(각각 float 로). lastHurt 에 들어가는 값. */
    public static float preArmorAmount(double[] m) {
        float a = 0.0F;
        a += (float) m[BASE];
        a += (float) m[BLOCKING];
        a += (float) m[FREEZING];
        return a + (float) m[HARD_HAT];
    }
}
