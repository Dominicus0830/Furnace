// 바닐라 TraceRandom — java.util.Random 과 같은 48비트 LCG(스레드 하나에서만 쓴다).
package org.domi.furnace.server.block;

public final class TraceRandom implements RandomSource {
    private static final long MULT = 0x5DEECE66DL, ADD = 0xBL, MASK = (1L << 48) - 1;

    public long seed;
    private double nextNextGaussian;
    private boolean haveNextNextGaussian;

    public TraceRandom(long seed) {
        setSeed(seed);
    }

    /**
     * 바닐라 WorldgenRandom.seedSlimeChunk(정적): 슬라임 청크 난수 — RandomSource.create(씨앗 식 ^ salt) = 옛 LCG.
     */
    public static TraceRandom seedSlimeChunk(int chunkX, int chunkZ, long seed, long salt) {
        return new TraceRandom(
                seed
                                + (long) (chunkX * chunkX * 4987142)
                                + (long) (chunkX * 5947611)
                                + (long) (chunkZ * chunkZ) * 4392871L
                                + (long) (chunkZ * 389711)
                        ^ salt);
    }

    public void setSeed(long s) {
        seed = (s ^ MULT) & MASK;
        haveNextNextGaussian = false;
    }

    /** 내부 48비트 상태와 가우스 보관값(지형 생성 난수와 상태를 주고받을 때). */
    public long rawState() {
        return seed;
    }

    public boolean gaussianPending() {
        return haveNextNextGaussian;
    }

    public double pendingGaussian() {
        return nextNextGaussian;
    }

    public void restoreState(long rawSeed, boolean haveGaussian, double gaussian) {
        seed = rawSeed & MASK;
        haveNextNextGaussian = haveGaussian;
        nextNextGaussian = gaussian;
    }

    private int next(int bits) {
        log();
        seed = seed * MULT + ADD & MASK;
        return (int) (seed >> 48 - bits);
    }

    public int nextInt() {
        return next(32);
    }

    public int nextInt(int bound) {
        if (bound <= 0) throw new IllegalArgumentException("Bound must be positive");
        if ((bound & -bound) == bound) return (int) ((long) bound * next(31) >> 31);
        int bits, val;
        do {
            bits = next(31);
            val = bits % bound;
        } while (bits - val + (bound - 1) < 0);
        return val;
    }

    public long nextLong() {
        return ((long) next(32) << 32) + next(32);
    }

    public float nextFloat() {
        return next(24) * 5.9604645E-8F;
    }

    /**
     * 바닐라 BitRandomSource.nextDouble — 상수는 double(1.1102230246251565E-16, 2^-53)이어야 한다. float 상수면
     * 곱이 float 로 돌아 24비트로 깎이고 1.0 이 나온다.
     */
    public double nextDouble() {
        return (double) (((long) next(26) << 27) + next(27)) * 1.1102230246251565E-16;
    }

    public boolean nextBoolean() {
        return next(1) != 0;
    }

    public double nextGaussian() {
        if (haveNextNextGaussian) {
            haveNextNextGaussian = false;
            return nextNextGaussian;
        }
        double v1, v2, s;
        do {
            v1 = 2 * nextDouble() - 1;
            v2 = 2 * nextDouble() - 1;
            s = v1 * v1 + v2 * v2;
        } while (s >= 1 || s == 0);
        double m = Math.sqrt(-2.0 * Math.log(s) / s); // 바닐라 MarsagliaPolarGaussian
        nextNextGaussian = v2 * m;
        haveNextNextGaussian = true;
        return v1 * m;
    }

    public static boolean on;
    public String tag;

    void log() {
        if (!on) return;
        StringBuilder s = new StringBuilder("TR " + tag);
        int n = 0;
        for (StackTraceElement e : new Throwable().getStackTrace()) {
            String c = e.getClassName();
            c = c.substring(c.lastIndexOf('.') + 1);
            if (c.contains("TraceRandom") || c.contains("RandomSource")) continue;
            s.append(' ')
                    .append(c)
                    .append('.')
                    .append(e.getMethodName())
                    .append(':')
                    .append(e.getLineNumber());
            if (++n >= 7) break;
        }
        System.out.println(s);
    }
}
