// PR #221 검토 재현: 바닐라 LecternBlockEntity.resolveBook(drk.b(cuq,cmx))은 stack.is(Items.WRITTEN_BOOK)(cut.ua) 일 때만 푼다.
// Furnace 는 written_book_content 컴포넌트만 보고 풀어서, 다른 아이템(/data·block_entity_data 로 넣은 것)도 풀린다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.domi.furnace.server.block.entity.LecternBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.config.PaperSettingsFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class Pr221LecternItemTest {
    // 선택자 풀기는 Paper 설정(기본 꺼짐)이라 켜고 본다
    @BeforeEach
    void resolveSelectors() { PaperSettingsFixtures.install("item-validation.resolve-selectors-in-books", "true"); }

    @AfterEach
    void restoreSettings() { org.domi.furnace.server.config.PaperSettings.install(null); }

    @Test
    void anyItemWithWrittenBookContentIsResolved() {
        var level = new LecternBookResolveTest.Lvl();
        Pos pos = new Pos(0, -60, 0);
        level.setBlock(pos, B.prop("facing").with(B.defaultState(B.id("minecraft:lectern")), "east"), 3);
        var be = (LecternBlockEntity) level.getBlockEntity(pos);
        ItemStack writable = ItemTools.with(new ItemStack(ItemContext.id("minecraft:item", "writable_book"), 1), "minecraft:written_book_content",
                Map.of("title", "T", "author", "A", "generation", 0, "pages", List.of("{\"selector\":\"@p\"}"), "resolved", false));
        be.setBook(writable, level);
        // 1.21.2~: 아이템 종류가 아니라 written_book_content 컴포넌트가 있으면 푼다
        assertNotSame(writable, be.book());
    }
}
