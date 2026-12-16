package org.domi.furnace.compat.nms;

/**
 * 서버 객체에 묶인 NMS 보기(2026-12-16, 설계 docs/compat/bound-mob-ai-views-2026-12-16.md): 몹의 길찾기·제어처럼 몹이 돌려주는 객체. 필드 리다이렉트
 * {@code => bound} 줄의 접근자({@link NmsBoundFields})가 이 보기면 서버 객체의 같은 이름 필드로, 아니면(플러그인이 new 로 만든 것) 껍데기 필드 자신으로 간다.
 */
public interface NmsBoundView {

    /**
     * 묶였는가. 보기 생성자가 상위(Paper 몸통) 생성자를 다 부른 뒤에야 참이어야 한다 — 상위 생성자가 필드를 쓰고 읽는 동안은 자기 필드로 간다
     * (보기 클래스의 final 필드는 상위 생성자 동안 아직 null 이다).
     */
    boolean furnaceBound();

    /** 서버 객체의 필드 하나(key {@code 단순클래스이름#필드}). 상자 값. 스레드 규칙은 보기의 서버 통로(몹 주인 스레드)가 지킨다. */
    Object furnaceBoundField(String key);

    /** {@link #furnaceBoundField} 의 쓰기(값은 필드 형식의 상자 꼴). */
    void furnaceSetBoundField(String key, Object value);

    /**
     * 명세 {@code -> @bound} 메서드(껍데기 몸통 앞 머리, {@link NmsBoundCalls}): 서버 객체가 그 메서드를 돌린다. key {@code 단순클래스이름#메서드}, 인자는 상자 꼴,
     * 돌려줌도 상자 꼴(void 면 null). 그런 메서드가 없는 보기는 부를 일이 없다.
     */
    default Object furnaceBoundCall(String key, Object[] args) { throw new UnsupportedOperationException(key); }
}
