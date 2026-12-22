package org.domi.furnace.compat.nms;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 엔티티 shim 이 값을 직접 드는 Paper 필드(명세 {@code => client}, 설계 docs/compat/entity-kind-fields-2026-12-22.md). Paper 서버에서도 플러그인이 직접 쓰기 전까지
 * 처음 값 그대로인 필드(클라이언트에서만 바뀌는 보간·애니메이션 칸)만 이 표지를 받는다. 몸통 복사({@code BodyCopies})는 이 필드를 읽고 쓰는 Paper 몸통을 그대로 옮긴다.
 * 클래스 파일에서만 읽는다(ASM).
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.FIELD)
public @interface NmsClientField {}
