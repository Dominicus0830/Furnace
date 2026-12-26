// 어둠 효과의 FactorCalculationData 읽기: 바닐라 1.20.1 코덱은 틀린 칸을 기본값으로 바꾸고, padding_duration 이 틀리면 전체를 버린다.
package org.domi.furnace.server.effect;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

class DarknessFactorDataTest {

    @Test
    void badFieldsFallBackToDefaults() {
        NbtCompound t = new NbtCompound();
        t.putInt("padding_duration", 22);
        t.putInt("ticks_active", -3);
        t.putString("factor_target", "x");
        t.putFloat("factor_current", 0.5F);
        var f = MobEffectInstance.FactorData.load(t);
        assertNotNull(f);
        assertEquals(0, f.ticksActive());
        assertEquals(1.0F, f.factorTarget());
        assertEquals(0.5F, f.factorCurrent());
    }

    @Test
    void badPaddingDropsTheWholeState() {
        NbtCompound t = new NbtCompound();
        t.putInt("padding_duration", -1);
        assertNull(MobEffectInstance.FactorData.load(t));
        assertNull(MobEffectInstance.FactorData.load(new NbtCompound()));
    }
}
