package org.domi.furnace.compat.nms;

/**
 * 바닐라 목표 클래스의 쌍둥이 생성자 표지(2026-12-22, 설계 docs/compat/plugin-built-goals-2026-12-22.md). {@code new MeleeAttackGoal(…)} 는 서버 목표를 만들지만
 * 하위 클래스가 부르는 상위 생성자는 Paper 몸통으로 자기 필드를 채워야 재정의가 산다 — 그 생성자는 같은 인자 뒤에 이 형의 인자(늘 null)가 하나 더 있다.
 * 부름은 연결기({@link NmsLinker})와 몸통 복사가 바꿔 넣는다. 객체는 만들 일이 없다.
 */
public final class NmsOwnGoal {
    private NmsOwnGoal() {}
}
