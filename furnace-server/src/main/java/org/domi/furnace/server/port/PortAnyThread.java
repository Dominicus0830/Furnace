// 이식 다리 check=any 표지(PR #694 검토 필수 1): 아무 스레드에서 불러도 되는 서버 메서드에만 붙인다.
package org.domi.furnace.server.port;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 이 메서드는 아무 스레드에서 불러도 된다(volatile·불변 값 읽기, 또는 객체 스스로 잠금). {@code .ports} 의 {@code check=any} 줄이 부르는 서버 메서드는
 * 모두 이 표지가 있어야 한다 — 생성 구현의 any 몸통이 부르는 서버 인스턴스 메서드를 {@code PortImplOwnerFirstTest} 가 바이트코드로 본다.
 * 붙일 때 근거(어떤 필드를 어떻게 읽는지)를 그 메서드 주석에 한 줄 적는다.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface PortAnyThread {}
