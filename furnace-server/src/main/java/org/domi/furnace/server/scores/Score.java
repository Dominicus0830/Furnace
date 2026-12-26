// 바닐라 Score — 한 주인·한 목표의 점수. 새 점수는 잠겨(locked = true) 있다(trigger 가 enable 로 연다).
// 저장: {Score:int, Locked:byte}.
package org.domi.furnace.server.scores;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.scores.Score")
public final class Score {

    int value;
    boolean locked = true;
    Text display;
    NumberFormat numberFormat;

    public int value() { return value; }

    public boolean isLocked() { return locked; }

    public Text display() { return display; }

    public NumberFormat numberFormat() { return numberFormat; }

    /** 바닐라 ReadOnlyScoreInfo.formatValue. */
    public Text formatValue(NumberFormat fallback) {
        NumberFormat f = numberFormat != null ? numberFormat : fallback;
        return f.format(value);
    }

    NbtCompound write() {
        NbtCompound t = new NbtCompound();
        t.putInt("Score", value);
        t.putBoolean("Locked", locked);
        return t;
    }

    static Score read(NbtCompound t) {
        Score s = new Score();
        s.value = t.getIntOr0("Score");
        s.locked = t.getBoolean("Locked");
        return s;
    }
}
