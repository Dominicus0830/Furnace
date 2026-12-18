package org.domi.furnace.compat.nms;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 손 shim 조각 클래스 표지: 생성기가 붙이는 {@code C(ShimCtor)} 생성자는 컴파일 전용 틀(ref·생성 하위 클래스)이 부르려고 있을 뿐, 실행 때 객체는 늘
 * 바닐라 생성자로 만든다(감싸개가 아니다). 몸통 복사({@code BodyCopies})는 이 클래스의 인스턴스 필드를 감싸개 필드로 막지 않는다.
 * 예: {@code BossEvent} — {@code CustomBossEvent} ref 틀이 상위 사슬로 생성자를 요구하지만 보스바 객체는 Paper 생성자로 만든다.
 * 클래스 파일에서만 읽는다(ASM).
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface NmsFrameCtorOnly {}
