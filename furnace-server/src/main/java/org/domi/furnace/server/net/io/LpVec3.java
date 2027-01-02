// 정밀도를 줄인 벡터(1.21.9 부터 속도에 쓴다): 가장 큰 성분을 올림한 배율과, 배율로 나눈 성분 셋(15비트씩).
// 성분이 모두 아주 작으면 0 한 바이트, 아니면 48비트(배율 아래 2비트·이어짐 1비트·성분 45비트) + 배율 나머지 VarInt.
package org.domi.furnace.server.net.io;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.network.LpVec3")
public final class LpVec3 {

    private static final double MAX_QUANTIZED = 32766.0;
    private static final double ABS_MAX = 1.7179869183E10;
    private static final double ABS_MIN = 3.051944088384301E-5;

    private LpVec3() {}

    public static void write(ByteBuf buf, double vx, double vy, double vz) {
        double x = sanitize(vx), y = sanitize(vy), z = sanitize(vz);
        double max = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
        if (max < ABS_MIN) {
            buf.writeByte(0);
            return;
        }
        long scale = (long) Math.ceil(max);
        boolean more = (scale & 3L) != scale;
        long packed = (more ? scale & 3L | 4L : scale) | pack(x / scale) << 3 | pack(y / scale) << 18 | pack(z / scale) << 33;
        buf.writeByte((byte) packed);
        buf.writeByte((byte) (packed >> 8));
        buf.writeInt((int) (packed >> 16));
        if (more) Types.writeVarInt(buf, (int) (scale >> 2));
    }

    /** {x, y, z}. */
    public static double[] read(ByteBuf buf) {
        int first = buf.readUnsignedByte();
        if (first == 0) return new double[3];
        int second = buf.readUnsignedByte();
        long packed = buf.readUnsignedInt() << 16 | (long) (second << 8) | first;
        long scale = first & 3;
        if ((first & 4) != 0) scale |= (Types.readVarInt(buf) & 0xFFFFFFFFL) << 2;
        return new double[] {unpack(packed >> 3) * scale, unpack(packed >> 18) * scale, unpack(packed >> 33) * scale};
    }

    private static double sanitize(double v) { return Double.isNaN(v) ? 0.0 : Math.clamp(v, -ABS_MAX, ABS_MAX); }

    private static long pack(double v) { return Math.round((v * 0.5 + 0.5) * MAX_QUANTIZED); }

    private static double unpack(long v) { return Math.min((double) (v & 32767L), MAX_QUANTIZED) * 2.0 / MAX_QUANTIZED - 1.0; }
}
