package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.SerializableMeta;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.KnowledgeBookMeta;
import org.bukkit.inventory.meta.WritableBookMeta;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** BookMeta·WritableBookMeta·KnowledgeBookMeta — Paper 1.21.1 CraftMetaBook·CraftMetaBookSigned·CraftMetaKnowledgeBook 바이트코드 기준. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitBookMetaTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    // ------------------------------------------------------------------ 책과 깃펜

    @Test
    void writableBookPages() {
        ItemStack stack = new ItemStack(Material.WRITABLE_BOOK);
        BookMeta meta = (BookMeta) stack.getItemMeta();
        assertInstanceOf(WritableBookMeta.class, meta);
        assertEquals("org.bukkit.craftbukkit.inventory.CraftMetaBook", meta.getClass().getName());
        assertFalse(meta.hasPages());
        assertEquals(0, meta.getPageCount());
        assertTrue(meta.getPages().isEmpty());
        assertFalse(meta.hasTitle() || meta.hasAuthor() || meta.hasGeneration());
        assertFalse(meta.setTitle("x"), "책과 깃펜은 제목이 없다");
        assertNull(meta.getTitle());

        meta.addPage("one", "two§c!", null);
        assertEquals(List.of("one", "two§c!", ""), meta.getPages());
        assertEquals(3, meta.getPageCount());
        assertEquals("two§c!", meta.getPage(2));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> meta.getPage(4));
        assertEquals("Invalid page number (4)", e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> meta.setPage(0, "x"));
        assertEquals("Invalid page number (0/3)", e.getMessage());
        meta.setPage(1, "x".repeat(1100));
        assertEquals(1024, meta.getPage(1).length(), "쪽은 1024자로 자른다");
        assertEquals(Component.text("two").append(Component.text("!").color(net.kyori.adventure.text.format.NamedTextColor.RED)), meta.page(2));

        assertTrue(stack.setItemMeta(meta));
        BookMeta back = (BookMeta) stack.getItemMeta();
        assertEquals(meta.getPages(), back.getPages());
        assertEquals(meta, back);
        assertEquals("BOOK", back.serialize().get("meta-type"));
        assertEquals(meta.getPages(), back.serialize().get("pages"));
    }

    @Test
    void writableBookLimitsAndClearing() {
        BookMeta meta = (BookMeta) new ItemStack(Material.WRITABLE_BOOK).getItemMeta();
        String[] many = new String[120];
        java.util.Arrays.fill(many, "p");
        meta.setPages(many);
        assertEquals(100, meta.getPageCount(), "최대 100쪽");
        meta.setPages(List.of());
        assertFalse(meta.hasPages());
        assertEquals(0, meta.getPageCount());
        meta.pages(Component.text("a"), Component.text("b"));
        assertEquals(List.of("a", "b"), meta.getPages());
        meta.pages(List.of(Component.text("c")));
        assertEquals(List.of("c"), meta.getPages());
    }

    @Test
    void writableBookSpigotPages() {
        BookMeta meta = (BookMeta) new ItemStack(Material.WRITABLE_BOOK).getItemMeta();
        meta.spigot().addPage(net.md_5.bungee.api.chat.TextComponent.fromLegacyText("§aHello"), net.md_5.bungee.api.chat.TextComponent.fromLegacyText("World"));
        assertEquals(List.of("§aHello", "World"), meta.getPages());
        assertEquals(2, meta.spigot().getPages().size());
        assertEquals("Hello", net.md_5.bungee.api.chat.TextComponent.toPlainText(meta.spigot().getPage(1)));
        meta.spigot().setPage(2, new net.md_5.bungee.api.chat.TextComponent("Z"));
        assertEquals("Z", meta.getPage(2));
        assertThrows(IllegalArgumentException.class, () -> meta.spigot().setPage(3, new net.md_5.bungee.api.chat.TextComponent("n")));
        meta.spigot().setPages(List.of());
        assertFalse(meta.hasPages());
    }

    @Test
    void writableBookRoundTripsThroughSerialization() throws Throwable {
        BookMeta meta = (BookMeta) new ItemStack(Material.WRITABLE_BOOK).getItemMeta();
        meta.addPage("a", "b");
        Map<String, Object> map = new LinkedHashMap<>(meta.serialize());
        ItemMeta back = SerializableMeta.deserialize(map);
        assertInstanceOf(WritableBookMeta.class, back);
        assertEquals(List.of("a", "b"), ((WritableBookMeta) back).getPages());
        assertEquals(meta, back);
    }

    // ------------------------------------------------------------------ 서명한 책

    @Test
    void writtenBookCover() {
        ItemStack stack = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) stack.getItemMeta();
        assertEquals("org.bukkit.craftbukkit.inventory.CraftMetaBookSigned", meta.getClass().getName());
        assertFalse(meta.hasTitle() || meta.hasAuthor() || meta.hasPages() || meta.hasGeneration());
        assertNull(meta.getTitle());
        assertNull(meta.getAuthor());
        assertEquals(BookMeta.Generation.ORIGINAL, meta.getGeneration());
        assertFalse(meta.setTitle("x".repeat(33)), "제목은 32자까지");
        assertFalse(meta.hasTitle());
        assertTrue(meta.setTitle("x".repeat(32)));
        assertTrue(meta.setTitle("Title"));
        meta.setAuthor("Me");
        meta.setGeneration(BookMeta.Generation.COPY_OF_COPY);
        assertTrue(meta.hasTitle() && meta.hasAuthor() && meta.hasGeneration());
        assertEquals("Title", meta.getTitle());
        assertEquals("Me", meta.getAuthor());
        assertEquals(BookMeta.Generation.COPY_OF_COPY, meta.getGeneration());
        assertEquals(Component.text("Title"), meta.title());
        assertEquals(Component.text("Me"), meta.author());
        meta.setGeneration(null);
        assertFalse(meta.hasGeneration());
        assertEquals(BookMeta.Generation.ORIGINAL, meta.getGeneration());

        meta.setGeneration(BookMeta.Generation.TATTERED);
        meta.addPages(Component.text("page one"), Component.text("two").color(net.kyori.adventure.text.format.NamedTextColor.GOLD));
        assertEquals(2, meta.getPageCount());
        assertEquals(List.of("page one", "§6two"), meta.getPages());
        assertEquals("§6two", meta.getPage(2));
        assertEquals(Component.text("page one"), meta.page(1));
        meta.page(1, Component.text("changed"));
        assertEquals("changed", meta.getPage(1));
        meta.setPage(2, "plain");
        assertEquals(List.of("changed", "plain"), meta.getPages());
        assertEquals("Invalid page number (5/2)", assertThrows(IllegalArgumentException.class, () -> meta.page(5)).getMessage());

        assertTrue(stack.setItemMeta(meta));
        // 스택에는 바닐라 코덱이 요구하는 칸이 다 있다
        String raw = stack.asFurnace().components().get("minecraft:written_book_content");
        assertNotNull(raw);
        assertTrue(raw.contains("title") && raw.contains("author") && raw.contains("pages") && raw.contains("generation"), raw);
        BookMeta back = (BookMeta) stack.getItemMeta();
        assertEquals("Title", back.getTitle());
        assertEquals("Me", back.getAuthor());
        assertEquals(BookMeta.Generation.TATTERED, back.getGeneration());
        assertEquals(meta.getPages(), back.getPages());
        assertEquals(meta, back);
    }

    @Test
    void writtenBookAppliesDefaultsForUnsetCover() {
        ItemStack stack = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) stack.getItemMeta();
        meta.setAuthor("Only Author");
        assertTrue(stack.setItemMeta(meta));
        BookMeta back = (BookMeta) stack.getItemMeta();
        assertEquals("Only Author", back.getAuthor());
        assertTrue(back.hasTitle(), "Paper: 적용할 때 제목을 빈 글로 채우므로 되읽으면 제목이 있다");
        assertEquals("", back.getTitle());
        assertTrue(back.getPages().isEmpty());
        assertEquals(0, back.getPageCount());
    }

    @Test
    void writtenBookSpigotPagesAndSerialization() throws Throwable {
        BookMeta meta = (BookMeta) new ItemStack(Material.WRITTEN_BOOK).getItemMeta();
        meta.setTitle("T");
        meta.setAuthor("A");
        meta.spigot().addPage(net.md_5.bungee.api.chat.TextComponent.fromLegacyText("§bblue"));
        meta.setGeneration(BookMeta.Generation.COPY_OF_ORIGINAL);
        assertEquals(1, meta.getPageCount());
        assertEquals("blue", net.md_5.bungee.api.chat.TextComponent.toPlainText(meta.spigot().getPage(1)));
        Map<String, Object> map = new LinkedHashMap<>(meta.serialize());
        assertEquals("BOOK_SIGNED", map.get("meta-type"));
        assertEquals("T", map.get("title"));
        assertEquals("A", map.get("author"));
        assertEquals(1, map.get("generation"));
        assertInstanceOf(List.class, map.get("pages"));
        ItemMeta back = SerializableMeta.deserialize(map);
        assertInstanceOf(BookMeta.class, back);
        BookMeta bm = (BookMeta) back;
        assertEquals("T", bm.getTitle());
        assertEquals("A", bm.getAuthor());
        assertEquals(BookMeta.Generation.COPY_OF_ORIGINAL, bm.getGeneration());
        assertEquals(meta.getPages(), bm.getPages());
        assertEquals(meta, bm);
    }

    @Test
    void bookBuilders() {
        BookMeta signed = Bukkit.getItemFactory().getItemMeta(Material.WRITTEN_BOOK) instanceof BookMeta b
                ? b.toBuilder().title(Component.text("Built")).author(Component.text("Bob")).addPage(Component.text("p1")).pages(Component.text("p2")).build()
                : null;
        assertNotNull(signed);
        assertEquals("Built", signed.getTitle());
        assertEquals("Bob", signed.getAuthor());
        assertEquals(List.of("p1", "p2"), signed.getPages());
        assertEquals(2, signed.pages().size());

        BookMeta writable = ((BookMeta) new ItemStack(Material.WRITABLE_BOOK).getItemMeta()).toBuilder().addPage(Component.text("w")).build();
        assertEquals(List.of("w"), writable.getPages());
        assertFalse(writable.hasTitle());
    }

    @Test
    void booksOnlyApplyToTheirItems() {
        BookMeta writable = (BookMeta) new ItemStack(Material.WRITABLE_BOOK).getItemMeta();
        writable.addPage("x");
        assertFalse(new ItemStack(Material.WRITTEN_BOOK).setItemMeta(writable), "깃펜 메타는 서명한 책에 붙지 않는다");
        assertFalse(new ItemStack(Material.STONE).setItemMeta(writable));
        assertTrue(new ItemStack(Material.WRITABLE_BOOK).setItemMeta(writable));
    }

    // ------------------------------------------------------------------ 지식 책

    @Test
    void knowledgeBook() throws Throwable {
        ItemStack stack = new ItemStack(Material.KNOWLEDGE_BOOK);
        KnowledgeBookMeta meta = (KnowledgeBookMeta) stack.getItemMeta();
        assertFalse(meta.hasRecipes());
        NamespacedKey a = NamespacedKey.minecraft("crafting_table");
        NamespacedKey b = new NamespacedKey("test", "thing");
        meta.addRecipe(a, null, b);
        assertTrue(meta.hasRecipes());
        assertEquals(List.of(a, b), meta.getRecipes());
        assertThrows(UnsupportedOperationException.class, () -> meta.getRecipes().add(a));
        assertTrue(stack.setItemMeta(meta));
        KnowledgeBookMeta back = (KnowledgeBookMeta) stack.getItemMeta();
        assertEquals(List.of(a, b), back.getRecipes());
        assertEquals(meta, back);
        Map<String, Object> map = new LinkedHashMap<>(back.serialize());
        assertEquals("KNOWLEDGE_BOOK", map.get("meta-type"));
        assertEquals(List.of("minecraft:crafting_table", "test:thing"), map.get("Recipes"));
        KnowledgeBookMeta again = (KnowledgeBookMeta) SerializableMeta.deserialize(map);
        assertEquals(back.getRecipes(), again.getRecipes());
        meta.setRecipes(List.of());
        assertFalse(meta.hasRecipes());
    }
}
