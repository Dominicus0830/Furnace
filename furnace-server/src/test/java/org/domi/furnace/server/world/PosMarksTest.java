package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PosMarksTest {

    /** 겹치지 않고 넣은 순서로 — LinkedHashSet 과 같다(음수 높이 포함, 사이사이 줄여도). 복사본은 따로 논다. */
    @Test
    void matchesLinkedHashSet() {
        var rnd = new Random(7);
        var want = new LinkedHashSet<List<Integer>>();
        var marks = new PosMarks();
        for (int i = 0; i < 20_000; i++) {
            int x = rnd.nextInt(16), y = rnd.nextInt(-64, 320) / 4, z = rnd.nextInt(16);
            want.add(List.of(x, y, z));
            marks.add(x, y, z);
            if (rnd.nextInt(500) == 0) marks.compact();   // 압축해 두었다가 이어서 넣어도 같다
        }
        marks.compact();
        var copy = new PosMarks(marks);
        marks.add(1, 2031, 2);
        assertEquals(new ArrayList<>(want), all(copy));
        want.add(List.of(1, 2031, 2));
        assertEquals(new ArrayList<>(want), all(marks));
    }

    private static List<List<Integer>> all(PosMarks m) {
        var out = new ArrayList<List<Integer>>();
        for (int i = 0; i < m.size(); i++) {
            int[] c = m.get(i);
            out.add(List.of(c[0], c[1], c[2]));
        }
        return out;
    }
}
