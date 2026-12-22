// LootGenerateEvent 자리(review 콜백): 굴린 뒤·쪼개기 전에 불리고, 받은 목록이 쪼개져 칸에 들어가며, null(취소)이면 컨테이너를 건드리지 않는다.
package org.domi.furnace.server.loot;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

public class LootGenerateReviewTest {

    private static LootParams params() { return new LootParams().with(LootParams.ORIGIN, new double[]{0.5, 100.5, 0.5}); }

    @Test
    void cancelLeavesTheContainerUntouched() throws Exception {
        LootData data = VanillaChestLootTest.vanillaLoot();
        LootStack[] chest = new LootStack[27];
        data.table("minecraft:chests/simple_dungeon").fill(chest, data, VanillaChestLootTest.NO_WORLD, params(), 42L, items -> null);
        for (LootStack s : chest) assertTrue(s == null || s.isEmpty());
    }

    @Test
    void reviewSeesTheRolledListAndItsAnswerIsSplitLikeVanillaLoot() throws Exception {
        LootData data = VanillaChestLootTest.vanillaLoot();
        LootStack[] plain = new LootStack[27];
        data.table("minecraft:chests/simple_dungeon").fill(plain, data, VanillaChestLootTest.NO_WORLD, params(), 42L);
        int plainCount = 0;
        for (LootStack s : plain) if (s != null && !s.isEmpty()) plainCount++;
        LootTable table = data.table("minecraft:chests/simple_dungeon");
        List<Integer> rolled = table.getRandomItems(table.context(data, VanillaChestLootTest.NO_WORLD, params(), 42L)).stream().map(LootStack::count).toList();
        List<Integer> seen = new ArrayList<>();
        LootStack[] chest = new LootStack[27];
        data.table("minecraft:chests/simple_dungeon").fill(chest, data, VanillaChestLootTest.NO_WORLD, params(), 42L, items -> {
            for (LootStack s : items) seen.add(s.count());
            return new ArrayList<>(items);   // 그대로 돌려주면 처리기가 없을 때와 칸이 같다
        });
        assertEquals(rolled, seen, "이벤트가 보는 목록은 굴린 그대로(쪼개기 전)");
        assertTrue(plainCount > rolled.size(), "이 시드에서는 쪼개기가 묶음 수를 늘린다");
        for (int i = 0; i < 27; i++) {
            boolean a = plain[i] == null || plain[i].isEmpty(), b = chest[i] == null || chest[i].isEmpty();
            assertEquals(a, b, "칸 " + i);
            if (!a) assertEquals(plain[i].count(), chest[i].count(), "칸 " + i);
        }
    }
}
