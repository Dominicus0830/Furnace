package org.domi.furnace.compat.nms;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 버퍼 생성자나 {@code write} 가 Paper 몸통이 아니라 서버 코덱 다리({@link NmsPacketBody})인 패킷 shim. 패킷 shim 생성기만 단다. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface BridgedBody {}
