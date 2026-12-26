// 바닐라 정답표(SNBT 아이템 목록)와 전리품 스택을 같은 글로 바꿔 견주는 도우미 — NBT 종류까지 구분한다.
package org.domi.furnace.server.loot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;

final class LootAnswers {
    private LootAnswers() {}

    record Item(int slot, String id, String text) {}

    static List<Item> parse(String snbtList) throws CommandSyntaxException {
        NbtList list = (NbtList) TagParser.parseTag("{l:" + snbtList + "}").tags().get("l");
        List<Item> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            NbtCompound c = list.getCompound(i).copy();
            int slot = c.getByte("Slot");
            c.remove("Slot");
            out.add(new Item(slot, c.getString("id"), canon(c)));
        }
        return out;
    }

    static String describe(LootStack s) {
        NbtCompound c = new NbtCompound();
        c.putString("id", s.item());
        c.putByte("Count", (byte) s.count());
        if (s.tag() != null) c.putCompound("tag", s.tag());
        return canon(c);
    }

    static String canon(Object v) {
        if (v instanceof NbtCompound c) {
            TreeMap<String, String> sorted = new TreeMap<>();
            c.tags().forEach((k, x) -> sorted.put(k, canon(x)));
            return sorted.toString();
        }
        if (v instanceof NbtList l) {
            List<String> out = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) out.add(canon(l.get(i)));
            return out.toString();
        }
        if (v instanceof int[] a) return "I" + Arrays.toString(a);
        if (v instanceof byte[] a) return "B" + Arrays.toString(a);
        if (v instanceof long[] a) return "L" + Arrays.toString(a);
        return v.getClass().getSimpleName() + ":" + v;
    }
}
