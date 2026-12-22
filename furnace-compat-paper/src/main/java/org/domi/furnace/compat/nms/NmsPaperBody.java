package org.domi.furnace.compat.nms;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 손 shim 이 서버 객체의 보기일 때와 플러그인이 직접 만든 객체일 때 다른 길로 가야 하는 메서드의 두 번째 몸통(2026-12-22). 손 메서드는 서버 객체의 길을 직접 쓰고,
 * 플러그인이 만든 객체면 이 표지를 단 자기 메서드를 부른다. 전체 껍데기를 만들 때 몸통 복사({@code BodyCopies})가 표지를 단 메서드의 몸통을 같은 클래스의 Paper 메서드
 * ({@link #value} 이름, 같은 서술자) 몸통으로 바꾼다. 옮길 수 없으면 손으로 적은 몸통(보통 {@link UnsupportedNmsCall})이 남는다. 클래스 파일에서만 읽는다(ASM).
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface NmsPaperBody {
    /** Paper 메서드 이름. */
    String value();
}
