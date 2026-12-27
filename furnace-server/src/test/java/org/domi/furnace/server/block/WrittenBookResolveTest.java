// A12-10: 서명된 책을 펼칠 때 쪽의 선택자·점수 글을 풀어 책에 쓴다(WrittenBookItem.resolveBookComponents). 이미 resolved 면 그대로.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.server.item.TagItems;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.config.PaperSettingsFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WrittenBookResolveTest {
    @BeforeEach
    void resolveSelectors() { PaperSettingsFixtures.install("item-validation.resolve-selectors-in-books", "true"); }

    @AfterEach
    void restoreSettings() { org.domi.furnace.server.config.PaperSettings.install(null); }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean fail;
        @Override protected LevelServices services() {
            return new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public CompletableFuture<Text> resolveBookText(Object player, Text text) {
                    if (fail) return CompletableFuture.failedFuture(new IllegalStateException("x"));
                    return CompletableFuture.completedFuture(text.toJson().contains("selector") ? Text.text("Steve") : text);
                }
            };
        }
    }

    private static ItemStack book(boolean resolved, String... pages) {
        ItemStack s = new ItemStack(ItemContext.id("minecraft:item", "written_book"), 1);
        return TagItems.with(s, "{title:'T',author:'A',pages:['" + String.join("','", pages) + "']" + (resolved ? ",resolved:1b}" : "}"));
    }

    @Test
    void selectorPagesAreResolvedAndBookMarkedResolved() {
        Lvl level = new Lvl();
        ItemUseTest.User u = new ItemUseTest.User();
        u.hands[0] = TagItems.with(book(false, "{\"selector\":\"@p\"}", "\"x\""), "{filtered_pages:{'0':'{\"selector\":\"@p\"}'}}");
        ItemUse.useItem(level, u, 0);
        assertEquals("1b", TagItems.at(u.hands[0], "resolved"));
        assertEquals("['{\"text\":\"Steve\"}','{\"text\":\"x\"}']", TagItems.at(u.hands[0], "pages"));
        assertEquals("{0:'{\"text\":\"Steve\"}'}", TagItems.at(u.hands[0], "filtered_pages"));
        assertTrue(u.stats.contains("minecraft:used:minecraft:written_book"));
    }

    @Test
    void alreadyResolvedBookIsUntouched() {
        Lvl level = new Lvl();
        ItemUseTest.User u = new ItemUseTest.User();
        ItemStack b = book(true, "{\"selector\":\"@p\"}");
        u.hands[0] = b;
        ItemUse.useItem(level, u, 0);
        assertSame(b, u.hands[0]);
    }

    @Test
    void byDefaultSelectorsStayUnresolved() {
        org.domi.furnace.server.config.PaperSettings.install(null);
        Lvl level = new Lvl();
        ItemUseTest.User u = new ItemUseTest.User();
        ItemStack b = book(false, "{\"selector\":\"@p\"}");
        u.hands[0] = b;
        ItemUse.useItem(level, u, 0);
        assertSame(b, u.hands[0], "Paper 기본: 풀지도 표시하지도 않는다");
    }

    @Test
    void failingPageKeepsOriginalTextButStillResolves() {
        Lvl level = new Lvl();
        level.fail = true;
        ItemUseTest.User u = new ItemUseTest.User();
        u.hands[0] = book(false, "{\"selector\":\"@p\"}");
        ItemUse.useItem(level, u, 0);
        assertEquals("1b", TagItems.at(u.hands[0], "resolved"));
        assertTrue(TagItems.at(u.hands[0], "pages").contains("selector"), "풀기 예외면 원래 글");
    }
}
