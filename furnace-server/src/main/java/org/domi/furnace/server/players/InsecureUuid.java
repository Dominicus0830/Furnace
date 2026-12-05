// 바닐라 Mth.createInsecureUUID() — 공용 난수로 만든 (보안 아닌) 버전 4 꼴 UUID.
package org.domi.furnace.server.players;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.util.Mth")
public final class InsecureUuid {

    /** 바닐라 Mth.RANDOM = RandomSource.create() — 서버 전체가 쓰는 공용 난수라 잠그고 쓴다(바닐라는 한 스레드, 여기는 어느 스레드나 부른다). */
    private static final RandomSource RANDOM = RandomSource.create(System.nanoTime() ^ 0x5DEECE66DL * System.identityHashCode(InsecureUuid.class));

    private InsecureUuid() {}

    /** 바닐라 createInsecureUUID(): createInsecureUUID(RANDOM). */
    public static java.util.UUID createInsecureUUID() {
        synchronized (RANDOM) {
            return createInsecureUUID(RANDOM);
        }
    }

    /** 바닐라 createInsecureUUID(random): 첫 nextLong 은 버전 4, 둘째는 변형 2 비트를 맞춘다(호출 순서 그대로). */
    public static java.util.UUID createInsecureUUID(RandomSource r) {
        long msb = r.nextLong() & -61441L | 16384L;
        long lsb = r.nextLong() & 4611686018427387903L | Long.MIN_VALUE;
        return new java.util.UUID(msb, lsb);
    }
}
