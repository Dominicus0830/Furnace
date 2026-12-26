// 바닐라 1.20.1 RecordItem: 음반 아이템마다 코드에 박힌 비교기 출력과 길이(초). 데이터 팩으로 더할 수 없다.
package org.domi.furnace.server.item;

import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.item.RecordItem")
public final class RecordItems {

    private RecordItems() {}

    /** getAnalogOutput · getLengthInTicks(초 × 20). */
    public record Disc(int analogOutput, int lengthInTicks) {}

    private static final Map<String, Disc> DISCS = new HashMap<>();

    static {
        disc("13", 1, 178);
        disc("cat", 2, 185);
        disc("blocks", 3, 345);
        disc("chirp", 4, 185);
        disc("far", 5, 174);
        disc("mall", 6, 197);
        disc("mellohi", 7, 96);
        disc("stal", 8, 150);
        disc("strad", 9, 188);
        disc("ward", 10, 251);
        disc("11", 11, 71);
        disc("wait", 12, 238);
        disc("otherside", 14, 195);
        disc("relic", 14, 218);
        disc("5", 15, 178);
        disc("pigstep", 13, 149);
    }

    private static void disc(String name, int analogOutput, int seconds) { DISCS.put("minecraft:music_disc_" + name, new Disc(analogOutput, seconds * 20)); }

    /** 이름으로(음반이 아니면 null). */
    public static Disc of(String item) { return DISCS.get(item); }

    /** 이 아이템이 음반이면 그 값, 아니면 null. */
    public static Disc of(ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : of(ItemContext.name("minecraft:item", stack.itemId()));
    }
}
