// 청크 안 칸의 모음: 겹치지 않고 넣은 순서로 훑는다. 생성 중인 청크마다 칸이 수천 개라 객체 대신 정수로 담는다.
package org.domi.furnace.server.world;

import java.util.Arrays;

final class PosMarks {

    private int[] cells = new int[16];
    private int size;
    /** 열린 주소 표: cells 의 번호 + 1, 0 이면 빈자리. 길이는 cells 의 두 배(2의 거듭제곱). */
    private int[] table = new int[32];

    PosMarks() { }

    PosMarks(PosMarks o) {
        cells = o.cells.clone();
        size = o.size;
        table = o.table.clone();
    }

    /** lx·lz 는 0..15, y 는 부호 있는 24비트 안. */
    void add(int lx, int y, int lz) {
        int c = y << 8 | lz << 4 | lx;
        int i = find(c);
        if (table[i] != 0) return;
        if (size == cells.length) {
            cells = Arrays.copyOf(cells, size * 2);
            table = new int[size * 4];
            for (int k = 0; k < size; k++) table[find(cells[k])] = k + 1;
            i = find(c);
        }
        cells[size++] = c;
        table[i] = size;
    }

    private int find(int c) {
        int h = c * 0x9E3779B9, m = table.length - 1;
        int i = (h ^ h >>> 16) & m;
        while (table[i] != 0 && cells[table[i] - 1] != c) i = i + 1 & m;
        return i;
    }

    int size() { return size; }

    /** i 번째로 넣은 칸 {lx, y, lz}. */
    int[] get(int i) {
        int c = cells[i];
        return new int[] {c & 15, c >> 8, c >> 4 & 15};
    }
}
