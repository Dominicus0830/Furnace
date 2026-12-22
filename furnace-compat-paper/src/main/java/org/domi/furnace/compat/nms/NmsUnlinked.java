package org.domi.furnace.compat.nms;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * shim 생성기 전용 표지(2026-12-22): 명세에 잇지 않은 상위 추상 메서드라 컴파일되게만 붙인 던지는 몸통. 껍데기 합치기(ShellMerge)는 이 몸통을
 * "없는 메서드"로 보고 떼어, Paper 가 그 메서드를 가진 자리(이 클래스나 상위)의 몸통이 대신하게 한다. 실행 중에는 아무도 읽지 않는다.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface NmsUnlinked {}
