package org.domi.furnace.compat.nms;

import ca.spottedleaf.moonrise.common.util.SimpleThreadUnsafeRandom;
import net.minecraft.server.level.ServerLevel;

/**
 * 필드 리다이렉트 {@code ServerLevel.simpleRandom}(Paper 가 무작위 틱·천둥·눈 쌓기에 쓰는 빠른 난수). 동기화하지 않는 난수라 Paper 처럼 레벨마다 두면 여러
 * region 스레드가 함께 쓰게 된다 — 스레드마다 하나를 준다. 씨앗은 Paper 도 매번 다른 값이라 관측되는 차이는 없다.
 */
public final class NmsLevelRandoms {

    private NmsLevelRandoms() {}

    private static final ThreadLocal<SimpleThreadUnsafeRandom> SIMPLE =
            ThreadLocal.withInitial(() -> new SimpleThreadUnsafeRandom(java.util.concurrent.ThreadLocalRandom.current().nextLong()));

    public static SimpleThreadUnsafeRandom simple(ServerLevel level) { return SIMPLE.get(); }
}
