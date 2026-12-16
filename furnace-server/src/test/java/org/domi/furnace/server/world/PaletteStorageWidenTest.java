// 직접 저장 비트 수보다 큰 값(시작 뒤 늦게 붙은 바이옴 번호)이 들어오면 비트를 늘려 값을 지킨다
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PaletteStorageWidenTest {

    @Test
    void set_widensDirectStorage() {
        PaletteStorage s = new PaletteStorage(64, 1, 3, 6, 0);
        for (int i = 0; i < 64; i++) s.set(i, i % 40);       // 직접 저장(6비트)으로
        s.set(5, 200);                                         // 8비트가 필요하다
        s.set(6, 63);
        assertEquals(200, s.get(5));
        assertEquals(63, s.get(6));
        for (int i = 7; i < 64; i++) assertEquals(i % 40, s.get(i));
    }

    @Test
    void growFromPalette_toDirect_keepsWideValues() {
        PaletteStorage s = new PaletteStorage(64, 1, 3, 6, 0);
        for (int i = 0; i < 64; i++) s.set(i, 100 + (i % 12));  // 팔레트 8 넘음 → 직접, 값은 6비트 밖
        for (int i = 0; i < 64; i++) assertEquals(100 + (i % 12), s.get(i));
    }

    @Test
    void load_directWithWideValues() {
        PaletteStorage s = new PaletteStorage(64, 1, 3, 6, 0);
        int[] src = new int[64];
        for (int i = 0; i < 64; i++) src[i] = 64 + i;
        s.load(src, 0);
        for (int i = 0; i < 64; i++) assertEquals(64 + i, s.get(i));
    }
}
