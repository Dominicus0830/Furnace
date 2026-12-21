package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.junit.jupiter.api.Test;

/** BookMeta: 깃펜 책의 쪽, 서명한 책의 제목·저자·세대·쪽(글 그대로). */
class BookMetaTest {

    @Test
    void writableBookPagesRoundTrip() {
        ItemStack s = new ItemStack(Material.WRITABLE_BOOK);
        BookMeta m = (BookMeta) s.getItemMeta();
        assertFalse(m.hasPages());
        m.setPages("one", "two");
        m.addPage("three");
        s.setItemMeta(m);
        BookMeta back = (BookMeta) s.getItemMeta();
        assertEquals(3, back.getPageCount());
        assertEquals("two", back.getPage(2));
        back.setPage(2, "TWO");
        assertEquals(java.util.List.of("one", "TWO", "three"), back.getPages());
        assertFalse(back.hasTitle());
    }

    @Test
    void signedBookKeepsTitleAuthorGenerationAndComponentPages() {
        ItemStack s = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta m = (BookMeta) s.getItemMeta();
        assertTrue(m.setTitle("Title"));
        assertFalse(m.setTitle("x".repeat(33)));
        m.setAuthor("Dana");
        m.setGeneration(BookMeta.Generation.COPY_OF_ORIGINAL);
        m.addPages(Component.text("hello"));
        s.setItemMeta(m);
        BookMeta back = (BookMeta) s.getItemMeta();
        assertEquals("Title", back.getTitle());
        assertEquals("Dana", back.getAuthor());
        assertEquals(BookMeta.Generation.COPY_OF_ORIGINAL, back.getGeneration());
        assertEquals("hello", back.getPage(1));
        assertEquals(Component.text("hello"), back.page(1));
        assertNull(((BookMeta) new ItemStack(Material.WRITTEN_BOOK).getItemMeta()).getTitle());
    }

    @Test
    void invalidPageNumberThrows() {
        BookMeta m = (BookMeta) new ItemStack(Material.WRITABLE_BOOK).getItemMeta();
        m.addPage("a");
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> m.getPage(2));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> m.getPage(0));
    }
}
