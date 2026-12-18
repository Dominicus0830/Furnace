package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.papermc.paper.inventory.tooltip.TooltipContext;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper ItemStack#computeTooltipLines(UnsafeValues → 바닐라 ItemStack.getTooltipLines): 고급·창작 표시와 보는 플레이어. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ComputeTooltipLinesApiTest {

    FurnaceTestServer server;
    TestPlayer tp;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Tip");
        server.tick(2);
    }

    @AfterAll
    void stop() { server.close(); }

    private static String key(Component c) { return ((TranslatableComponent) c).key(); }

    @Test
    void swordLines() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        var plain = sword.computeTooltipLines(TooltipContext.create(), null);
        assertEquals(5, plain.size(), plain.toString());
        assertEquals("item.modifiers.mainhand", key(plain.get(2)));
        assertEquals("attribute.modifier.plus.0", key(plain.get(3)));
        // 보는 플레이어가 있으면 기본 공격력(1)·공격 속도(4)를 더해 "= 7"·"= 1.6"
        var withPlayer = sword.computeTooltipLines(TooltipContext.create(), Compat.player(tp.player()));
        Component dmg = withPlayer.get(3).children().get(0);
        assertEquals("attribute.modifier.equals.0", key(dmg));
        assertEquals("7", ((TextComponent) ((TranslatableComponent) dmg).arguments().get(0).asComponent()).content());
        var advanced = sword.computeTooltipLines(TooltipContext.create(true, false), null);
        assertEquals("minecraft:diamond_sword", ((TextComponent) advanced.get(advanced.size() - 2)).content());
        assertThrows(IllegalArgumentException.class, () -> Bukkit.getUnsafe().computeTooltipLines(sword, null, null));
    }
}
