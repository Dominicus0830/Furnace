package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts;
import org.junit.jupiter.api.Test;

/**
 * 영역 5 이식 줄(5-level-chunk-storage.ports): 스텁(연결 몸통이 부르는 것)으로 부른 순수 정적 계산이 바닐라 바이트코드와 같은 식의 값과 같은가.
 * 바닐라 식은 Paper 1.21.1 jar 의 바이트코드를 읽어 옮겼다(Node.createHash, VibrationSystem.getRedstoneStrengthForDistance).
 */
class PortBridgeLevelChunkStorageTest {

    private static int vanillaHash(int x, int y, int z) {
        return y & 255 | (x & 32767) << 8 | (z & 32767) << 24 | (x < 0 ? Integer.MIN_VALUE : 0) | (z < 0 ? 32768 : 0);
    }

    @Test
    void nodeCreateHashMatchesVanilla() {
        int[] xs = {0, 1, -1, 5, -5, 32767, -32768, 32768, 100000, -100000, Integer.MAX_VALUE, Integer.MIN_VALUE};
        int[] ys = {0, 1, -64, 255, 256, 319, -1, 70};
        for (int x : xs) for (int y : ys) for (int z : xs) {
            assertEquals(vanillaHash(x, y, z), LevelChunkStoragePorts.Node$createHash(x, y, z), x + "," + y + "," + z);
        }
    }

    @Test
    void redstoneStrengthForDistanceMatchesVanilla() {
        for (int radius = 1; radius <= 24; radius++) {
            for (float d = 0f; d <= 40f; d += 0.25f) {
                double d0 = 15.0 / radius;
                int expected = Math.max(1, 15 - net.minecraft.util.Mth.floor(d0 * d));
                assertEquals(expected, LevelChunkStoragePorts.VibrationSystem$getRedstoneStrengthForDistance(d, radius), radius + "," + d);
            }
        }
    }
}
