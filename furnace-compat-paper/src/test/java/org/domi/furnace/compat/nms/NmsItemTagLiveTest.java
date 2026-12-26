package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 1.20.1: 아이템 태그를 제자리에서 고치면 아이템이 바뀌고(FastNbt·ItemsAdder 가 이 길로 쓴다), 와이어 왕복에도 남는다. */
final class NmsItemTagLiveTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void up() throws Exception { server = FurnaceTestServer.start(); }

    @AfterAll
    static void down() { if (server != null) server.close(); }

    private static String snbt(ItemStack s) { return s.furnaceValue().tag().snbt(); }

    @Test
    void inPlaceEditsOfTheTagReachTheItem() {
        ItemStack s = new ItemStack(net.minecraft.world.item.Items.PAPER);
        CompoundTag live = s.getOrCreateTag();
        assertSame(live, s.getTag(), "같은 객체");
        CompoundTag inner = new CompoundTag();
        inner.putString("id", "ruby");
        live.put("itemsadder", inner);
        assertTrue(snbt(s).contains("ruby"), "Furnace 값에도 이어진다: " + snbt(s));
        assertTrue(s.copy().getTag().contains("itemsadder"), "복사본에도 이어진다");
        inner.putString("id", "opal");
        assertTrue(snbt(s).contains("opal"), "안쪽 묶음을 고쳐도 보인다: " + snbt(s));
    }

    /** 1.20.1 아이템 와이어 형식: 있음 여부, (있으면) 번호·개수·NBT. */
    @Test
    void itemWireFormatRoundTrips() {
        FriendlyByteBuf empty = new FriendlyByteBuf(Unpooled.buffer());
        empty.writeItem(ItemStack.EMPTY);
        assertArrayEquals(new byte[] {0}, ByteBufUtil.getBytes(empty));
        assertSame(ItemStack.EMPTY, empty.readItem());

        ItemStack s = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3);
        s.getOrCreateTag().putInt("a", 5);
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        b.writeItem(s);
        ItemStack back = b.readItem();
        assertEquals(0, b.readableBytes());
        assertSame(s.getItem(), back.getItem());
        assertEquals(3, back.getCount());
        assertEquals(5, back.getTag().getInt("a"));
    }
}
