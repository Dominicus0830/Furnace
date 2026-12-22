// 청크 하나의 "바뀐 빛 섹션" 표시(바닐라 ChunkHolder 의 하늘빛·블록빛 BitSet 두 개). long 배열 하나에 앞 절반이 하늘빛, 뒤 절반이 블록빛이다.
// 번호 0 = 그 차원의 맨 아래 빛 섹션. 오버월드(빛 섹션 26개)는 늘 {하늘빛, 블록빛} 두 칸이고, 높이가 992 를 넘는 데이터 팩 차원만 더 길다.
package org.domi.furnace.server.light;

public final class LightMarks {
    private LightMarks() {}

    /** 섹션 count 개의 표시 하나에 드는 long 수. */
    public static int words(int count) { return (count + 63) >> 6; }

    public static long[] create(int count) { return new long[words(count) * 2]; }

    /** 섹션 count 개를 모두 표시한 것(sky 가 false 면 블록빛만). */
    public static long[] all(int count, boolean sky) {
        long[] m = create(count);
        for (int i = 0; i < count; i++) {
            if (sky) set(m, i, true);
            set(m, i, false);
        }
        return m;
    }

    public static void set(long[] marks, int section, boolean sky) { marks[(sky ? 0 : marks.length >> 1) + (section >> 6)] |= 1L << section; }

    public static boolean has(long[] marks, int section, boolean sky) {
        return (marks[(sky ? 0 : marks.length >> 1) + (section >> 6)] & 1L << section) != 0;
    }

    /** into 에 add 를 더한다(같은 차원의 것끼리). into 를 돌려준다. */
    public static long[] or(long[] into, long[] add) {
        for (int i = 0; i < into.length; i++) into[i] |= add[i];
        return into;
    }
}
