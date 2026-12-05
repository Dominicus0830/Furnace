package org.domi.furnace.compat.nms;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 손 shim 메서드가 Paper 의 "필드 읽고 곧바로 그 값의 메서드 하나 부르기"와 같은 값을 준다는 표시. 값은 {@code "필드:서술자|이름서술자"}
 * (예: {@code components:Lnet/minecraft/core/component/PatchedDataComponentMap;|asPatch()Lnet/minecraft/core/component/DataComponentPatch;}).
 * 몸통 복사({@code BodyCopies})는 손 shim 에 없는 그 필드를 읽고 바로 그 메서드를 부르는 Paper 몸통에서 두 명령을 이 메서드 부름 하나로 바꾼다
 * (필드를 다른 데 쓰는 몸통은 여전히 막는다). 인자 없는 메서드만, 돌려주는 형식이 같아야 한다. 클래스 파일에서만 읽는다(ASM).
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface NmsFieldChain {
    String value();
}
