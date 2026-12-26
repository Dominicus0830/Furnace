package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.server.advancement.AdvancementManager;
import org.domi.furnace.server.advancement.VanillaAdvancementsTest;
import org.domi.furnace.server.loot.NetworkComponents;
import org.junit.jupiter.api.Test;

/** 발전 과제 API: 바닐라 데이터 팩 1448개를 읽어 정의·트리·표시 정보를 바닐라와 같게 보여 준다(로컬 바닐라 데이터가 있을 때). */
class AdvancementsApiTest {

    private static Advancements api() throws Exception {
        NetworkComponents[] items = new NetworkComponents[1];
        AdvancementManager m = VanillaAdvancementsTest.vanilla(null, items);
        return new AdvancementsImpl(() -> m, () -> items[0]);
    }

    @Test
    void definitionsAndTree() throws Exception {
        Advancements api = api();
        assertEquals(1481, api.keys().size());
        assertNull(api.get("minecraft:no/such"));
        assertNull(api.get("not a key!"));
        assertNull(api.get(null));

        var mine = api.get("minecraft:story/mine_stone");
        assertEquals("minecraft:story/mine_stone", mine.key());
        assertEquals(List.of("get_stone"), mine.criteria());
        assertEquals("minecraft:story/root", mine.parent());
        assertEquals("minecraft:story/root", api.root("minecraft:story/mine_stone"));
        assertEquals("minecraft:story/root", api.root("minecraft:story/root"));
        assertTrue(api.children("minecraft:story/root").contains("minecraft:story/mine_stone"));
        assertTrue(api.children("minecraft:no/such").isEmpty());
        assertNull(api.root("minecraft:no/such"));

        // 표시 없는 과제(레시피)는 이름이 id 글자
        var recipe = api.get("minecraft:recipes/root");
        assertNull(recipe.display());
        assertNull(recipe.parent());
        assertEquals(org.domi.furnace.api.text.Text.text("minecraft:recipes/root"), recipe.name());

        // 표시 있는 과제: 틀·아이콘·좌표
        var d = mine.display();
        assertEquals(Advancements.Frame.TASK, d.frame());
        assertEquals("minecraft:wooden_pickaxe", d.icon().type());
        assertTrue(d.showToast() && d.announceChat() && !d.hidden());
        assertEquals(1.0f, d.x());
        assertEquals(Advancements.Frame.CHALLENGE, api.get("minecraft:adventure/kill_all_mobs").display().frame());
        assertEquals(Advancements.Frame.GOAL, api.get("minecraft:end/elytra").display().frame());
        assertNull(d.background());
        assertNotNull(api.get("minecraft:story/root").display().background());
    }
}
