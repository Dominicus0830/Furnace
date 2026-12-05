// 바닐라 Mth 의 값 계산 몇 개(createInsecureUUID, lerp3)를 이식 줄이 부르는 자리 — createInsecureUUID 는 공용 난수로 만든 (보안 아닌) 버전 4 꼴 UUID.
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

    /** 바닐라 Mth.lerp3: lerp(d3, lerp2(d1,d2,첫 네 모서리), lerp2(d1,d2,나머지 네 모서리)) — 지형 쪽 MathHelper 와 같은 식. */
    public static double lerp3(double d1, double d2, double d3, double s1, double e1, double s2, double e2,
                               double s3, double e3, double s4, double e4) {
        return org.domi.furnace.server.world.gen.MathHelper.lerp3(d1, d2, d3, s1, e1, s2, e2, s3, e3, s4, e4);
    }
}
