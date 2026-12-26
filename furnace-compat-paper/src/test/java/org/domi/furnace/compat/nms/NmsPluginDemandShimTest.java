package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.bukkit.craftbukkit.enchantments.CraftEnchantment;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 플러그인 100개가 실제로 부르는데 던지던 블록·아이템·서버 멤버(2026-12-22). */
class NmsPluginDemandShimTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void start() { server = FurnaceTestServer.builder().start(); }

    @AfterAll
    static void stop() { server.close(); }

    @Test
    void blockEntityTypeCreatesItsClass() {
        var type = BlockEntityType.furnaceOf("minecraft:chest");
        assertInstanceOf(ChestBlockEntity.class, type.create(BlockPos.ZERO, Blocks.CHEST.defaultBlockState()));
    }

    @Test
    void enchantmentConvertsBothWays() {
        var sharpness = org.bukkit.enchantments.Enchantment.DAMAGE_ALL;
        var holder = CraftEnchantment.bukkitToMinecraft(sharpness);
        assertEquals(sharpness, CraftEnchantment.minecraftToBukkit(holder), "Bukkit 상수는 이름만 든 껍데기라 열쇠로 같다");
    }

    @Test
    void recentTpsIsOneLiveArray() {
        double[] tps = NmsServerState.recentTps(null);
        assertEquals(3, tps.length);
        assertSame(tps, NmsServerState.recentTps(null));
    }

    @Test
    void titleChangeChecksArguments() {
        assertThrows(IllegalArgumentException.class, () -> org.bukkit.craftbukkit.inventory.CraftInventoryView.sendInventoryTitleChange(null, "x"));
    }
}
