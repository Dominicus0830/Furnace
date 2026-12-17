package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.potion.PotionMix;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionBrewer;
import org.bukkit.potion.PotionType;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper PotionBrewer: 플러그인 양조 레시피 더하기·빼기·되돌리기와 getEffects 검사. 기대값은 Paper 1.21.1 jar(javap)의 동작. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PotionBrewerApiTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void addDuplicateRemoveReset() {
        PotionBrewer brewer = Bukkit.getPotionBrewer();
        NamespacedKey key = new NamespacedKey("test", "mix");
        PotionMix mix = new PotionMix(key, new ItemStack(Material.STONE), new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.DIRT),
                PotionMix.createPredicateChoice(s -> s.getType() == Material.COBBLESTONE));
        brewer.addPotionMix(mix);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> brewer.addPotionMix(mix));
        assertEquals("Duplicate recipe ignored with ID test:mix", e.getMessage());
        brewer.removePotionMix(key);
        brewer.addPotionMix(mix);   // 지운 뒤에는 다시 더할 수 있다
        brewer.resetPotionMixes();
        brewer.addPotionMix(mix);   // 되돌린 뒤에도
        brewer.resetPotionMixes();
    }

    @Test
    void getEffectsRejectsStrongAndLongTypes() {
        PotionBrewer brewer = Bukkit.getPotionBrewer();
        assertThrows(IllegalArgumentException.class, () -> brewer.getEffects(PotionType.STRONG_HEALING, false, false));
        assertThrows(IllegalArgumentException.class, () -> brewer.getEffects(PotionType.LONG_SWIFTNESS, false, false));
        assertFalse(brewer.getEffects(PotionType.SWIFTNESS, false, false).isEmpty());
        assertTrue(brewer.getEffects(PotionType.SWIFTNESS, true, false).size() >= 1);
    }
}
