package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** custom_data 를 getUnsafe 로 제자리에서 고치면 아이템이 바뀐다(바닐라 — FastNbt·ItemsAdder 가 이 길로 쓴다, 2026-12-21). */
final class NmsCustomDataLiveTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void up() throws Exception { server = FurnaceTestServer.start(); }

    @AfterAll
    static void down() { if (server != null) server.close(); }

    @Test
    void inPlaceEditThroughGetUnsafeReachesTheItem() {
        ItemStack s = new ItemStack(net.minecraft.world.item.Items.PAPER);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(new CompoundTag()));
        CustomData live = s.get(DataComponents.CUSTOM_DATA);
        assertSame(live, s.get(DataComponents.CUSTOM_DATA), "같은 값이면 같은 객체");
        CompoundTag inner = new CompoundTag();
        inner.putString("id", "ruby");
        live.getUnsafe().put("itemsadder", inner);
        assertEquals("ruby", s.get(DataComponents.CUSTOM_DATA).copyTag().getCompound("itemsadder").getString("id"));
        assertTrue(s.copy().get(DataComponents.CUSTOM_DATA).contains("itemsadder"), "복사본에도 이어진다");
        assertTrue(s.furnaceValue().components().get("minecraft:custom_data").contains("itemsadder"), "Furnace 값에도 이어진다");
    }
}
