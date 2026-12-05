package org.domi.furnace.compat.nms;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 감싸개 손 shim(ShimCtor 생성자가 있는 클래스)의 인스턴스 필드 가운데, 감싸개를 만들 때 서버 객체를 보는 연결 객체를 넣고 그 뒤로 바꾸지 않는 필드
 * (예: {@code Mob.goalSelector} — 서버 몹의 목표 선택기를 보는 shim). 몸통 복사({@code BodyCopies})는 이 필드를 읽는 Paper 몸통을 복사해도 된다
 * (쓰는 몸통은 여전히 막는다 — 필드를 새 객체로 바꿔 끼우는 것은 서버에 닿지 않는다). 클래스 파일에서만 읽는다(ASM).
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.FIELD)
public @interface NmsLinkedField {}
