package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.ai.goal.Goal;

/**
 * 필드 리다이렉트 {@code => goal} 의 대상(2026-12-16): 플러그인·복사 몸통의 {@code avoid.maxDist} 같은 바닐라 몹 목표 원시형 필드 읽기·쓰기를
 * 그 목표 shim 이 보는 서버 목표의 같은 이름 필드로 잇는다. key 는 {@code "바닐라단순클래스이름#필드"}. 스레드 규칙은 목표 호출과 같다 —
 * 서버 몹의 주인 스레드는 바로, 다른 스레드는 {@link NmsGoals} 의 몹 왕복 규칙. 월드에 넣기 전 몹의 목표는 읽기만(샌드박스), 쓰기는 UnsupportedNmsCall.
 */
public final class NmsGoalFields {

    private NmsGoalFields() {}

    public static Object named(Goal self, String key) {
        return NmsGoals.namedField(self, key);
    }

    public static void setNamed(Goal self, String key, Object value) {
        NmsGoals.setNamedField(self, key, value);
    }
}
