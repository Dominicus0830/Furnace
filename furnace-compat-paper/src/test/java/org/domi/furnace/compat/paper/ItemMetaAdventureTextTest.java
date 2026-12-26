package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** ItemMeta 의 Adventure·BungeeCord 이름·설명 판(Paper 1.20.1 CraftMetaItem — 문자열 판과 같은 칸, 빈 목록 규칙). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItemMetaAdventureTextTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void adventureNameAndLoreShareTheStringSlots() {
        ItemStack stack = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = stack.getItemMeta();
        assertNull(meta.displayName());
        assertNull(meta.lore());

        Component name = Component.text("칼", NamedTextColor.RED);
        meta.displayName(name);
        assertEquals(name, meta.displayName());
        assertEquals("§c칼", meta.getDisplayName(), "문자열 판과 같은 칸");
        meta.lore(List.of(Component.text("하나"), Component.text("둘")));
        assertEquals(List.of("하나", "둘"), meta.getLore());
        stack.setItemMeta(meta);

        ItemMeta again = stack.getItemMeta();
        assertEquals(name, again.displayName());
        assertEquals(List.of(Component.text("하나"), Component.text("둘")), again.lore());

        again.lore(List.of());
        assertFalse(again.hasLore(), "빈 설명");
        assertEquals(List.of(), again.lore(), "Paper: 빈 목록은 빈 설명 칸으로 남는다");
        again.lore(null);
        assertNull(again.lore());
        again.displayName(null);
        assertFalse(again.hasDisplayName());

        again.lore(new ArrayList<>(Collections.nCopies(257, Component.text("x"))));
        assertEquals(257, again.lore().size(), "1.20.1 에는 줄 수 한도가 없다");
    }

    @Test
    void bungeeNameAndLore() {
        ItemMeta meta = new ItemStack(Material.STONE).getItemMeta();
        assertEquals(0, meta.getDisplayNameComponent().length, "이름이 없으면 빈 배열");
        assertNull(meta.getLoreComponents());
        meta.setDisplayNameComponent(new BaseComponent[] {new TextComponent("돌")});
        assertEquals("돌", meta.getDisplayName());
        assertEquals("돌", BaseComponent.toPlainText(meta.getDisplayNameComponent()));
        List<BaseComponent[]> lore = new ArrayList<>();
        lore.add(new BaseComponent[] {new TextComponent("줄")});
        lore.add(null);
        meta.setLoreComponents(lore);
        assertEquals(List.of("줄", ""), meta.getLore(), "null 줄은 빈 글");
        assertEquals("줄", BaseComponent.toPlainText(meta.getLoreComponents().get(0)));
        meta.setLoreComponents(null);
        assertFalse(meta.hasLore());
    }
}
