// 정밀도를 줄인 벡터의 바이트: 기대값은 1.21.10 바닐라 서버 jar 를 직접 돌려 얻었다.
package org.domi.furnace.server.net.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class LpVec3Test {

    private static void check(String hex, double x, double y, double z, double... read) {
        ByteBuf b = Unpooled.buffer();
        LpVec3.write(b, x, y, z);
        assertEquals(hex, ByteBufUtil.hexDump(b));
        assertArrayEquals(read, LpVec3.read(b));
        assertEquals(0, b.readableBytes());
        b.release();
    }

    @Test
    void bytesMatchVanilla() {
        check("00", 0, 0, 0, 0, 0, 0);
        check("00", 3.0E-5, 0, 0, 0, 0, 0);
        check("2933b330bffe", 0.1, -0.25, 0.4, 0.09998168833546961, -0.2500152597204419, 0.39998779222364655);
        check("f1ff0000ffff", 1, 0, -1, 1, 0, -1);
        check("f9ff7ffeebed", 0, -0.0784000015258789, 0, 0, -0.0783739241897089, 0);
        check("f3ffaaa9aaa7", 3, 2, 1, 3, 2, 0.9999999999999998);
        check("24f38280066b01", 3.9, -3.9, 0.0784, 3.8998962339009946, -3.899896233900995, 0.07837392418970879);
        check("fc3f2dc3fffa19", 12.5, 100, -64.25, 12.500762986022096, 100, -64.2495269486663);
        check("f7ff7ffeffffffffffff0f", 2e10, 1, Double.NaN, 1.7179869183E10, 0, 0);
    }
}
