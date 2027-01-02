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
        assertEquals("ruby", s.get(DataComponents.CUSTOM_DATA).copyTag().getCompoundOrEmpty("itemsadder").getStringOr("id", ""));
        assertTrue(s.copy().get(DataComponents.CUSTOM_DATA).contains("itemsadder"), "복사본에도 이어진다");
        assertTrue(s.furnaceValue().components().get("minecraft:custom_data").contains("itemsadder"), "Furnace 값에도 이어진다");
    }

    /** 바뀌었는지는 내용으로 본다 — 수 하나, 배열 칸 하나, 리스트 안 묶음, 되돌리기까지. */
    @Test
    void everyInPlaceEditIsSeen() {
        ItemStack s = new ItemStack(net.minecraft.world.item.Items.PAPER);
        CompoundTag t = new CompoundTag();
        t.putDouble("d", 0.0);
        t.putIntArray("i", new int[] {1, 2});
        var list = new net.minecraft.nbt.ListTag();
        list.add(new CompoundTag());
        t.put("l", list);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        String first = s.furnaceValue().components().get("minecraft:custom_data");
        CompoundTag live = s.get(DataComponents.CUSTOM_DATA).getUnsafe();
        live.putDouble("d", 2.5);
        assertTrue(s.furnaceValue().components().get("minecraft:custom_data").contains("2.5"));
        live.putDouble("d", 0.0);
        assertEquals(first, s.furnaceValue().components().get("minecraft:custom_data"), "되돌리면 처음 값");
        ((net.minecraft.nbt.IntArrayTag) live.get("i")).getAsIntArray()[1] = 9;
        assertTrue(s.furnaceValue().components().get("minecraft:custom_data").contains("9"));
        ((CompoundTag) ((net.minecraft.nbt.ListTag) live.get("l")).get(0)).putString("k", "v");
        assertTrue(s.furnaceValue().components().get("minecraft:custom_data").contains("k"));
    }
}
