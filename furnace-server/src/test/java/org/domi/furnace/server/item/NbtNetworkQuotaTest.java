// 네트워크 NBT 할당 한도(바닐라 NbtAccounter 2 MiB)가 길이가 음수인 리스트·배열로 풀리지 않는지(A02-01 회귀 시험).
// 바닐라 ListTag.load 는 Lists.newArrayListWithCapacity(음수), 배열은 new T[음수] 에서 할당 없이 실패한다 — 같은 바이트에서 디코드 실패여야 한다.
package org.domi.furnace.server.item;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NbtNetworkQuotaTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    private static void utf(ByteBuf b, String s) {
        byte[] x = s.getBytes(StandardCharsets.UTF_8);
        b.writeShort(x.length);
        b.writeBytes(x);
    }

    /** 루트 compound { a: [](길이 Integer.MIN_VALUE), b: 배열(claim) } — 본문 없이 30바이트 남짓. */
    private static ByteBuf payload(boolean negativeList, byte arrayType, int claim) {
        ByteBuf b = Unpooled.buffer();
        b.writeByte(NbtIo.TAG_COMPOUND);
        utf(b, "");
        if (negativeList) {
            b.writeByte(NbtIo.TAG_LIST); utf(b, "a");
            b.writeByte(NbtIo.TAG_END);
            b.writeInt(Integer.MIN_VALUE);   // 예전: account(q, 4L*n) = -8 GiB → 한도 +8 GiB
        }
        b.writeByte(arrayType); utf(b, "b");
        b.writeInt(claim);                    // 주장하는 원소 수 — 본문은 보내지 않는다
        b.writeByte(NbtIo.TAG_END);
        return b;
    }

    private static void assertRejectedWithoutAllocation(ByteBuf p) {
        com.sun.management.ThreadMXBean mx = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        long a0 = mx.getThreadAllocatedBytes(tid);
        CodecException e = assertThrows(CodecException.class, () -> NbtVals.readNetwork(p));
        long mib = (mx.getThreadAllocatedBytes(tid) - a0) >> 20;
        assertTrue(mib < 4, "거절 전에 " + mib + " MiB 를 할당했다: " + e.getMessage());
    }

    @Test
    void quotaRejectsHugeArrayBeforeAllocation() {
        CodecException e = assertThrows(CodecException.class, () -> NbtVals.readNetwork(payload(false, NbtIo.TAG_INT_ARRAY, 1_000_000)));
        assertTrue(e.getMessage().contains("too big"), e.getMessage());
    }

    @Test
    void negativeListLengthIsRejected() {
        CodecException e = assertThrows(CodecException.class, () -> NbtVals.readNetwork(payload(true, NbtIo.TAG_INT_ARRAY, 1_000_000)));
        assertTrue(e.getMessage().contains("negative length"), e.getMessage());
    }

    @Test
    void negativeListThenGigabyteLongArrayDoesNotAllocate() {
        assertRejectedWithoutAllocation(payload(true, NbtIo.TAG_LONG_ARRAY, 134_217_728));   // long[134M] = 1 GiB 주장
    }

    @Test
    void negativeListWithElementTypeIsRejected() {
        ByteBuf b = Unpooled.buffer();
        b.writeByte(NbtIo.TAG_LIST);
        utf(b, "");
        b.writeByte(NbtIo.TAG_INT);
        b.writeInt(-1);
        assertThrows(CodecException.class, () -> NbtVals.readNetwork(b));
    }

    @Test
    void negativeArrayLengthsAreRejected() {
        for (byte t : new byte[] {NbtIo.TAG_BYTE_ARRAY, NbtIo.TAG_INT_ARRAY, NbtIo.TAG_LONG_ARRAY}) {
            ByteBuf b = Unpooled.buffer();
            b.writeByte(t);
            utf(b, "");
            b.writeInt(-5);
            CodecException e = assertThrows(CodecException.class, () -> NbtVals.readNetwork(b), "type " + t);
            assertTrue(e.getMessage().contains("negative length"), e.getMessage());
        }
    }

    @Test
    void emptyListsAndArraysStillDecode() {
        NbtCompound c = new NbtCompound();
        c.tags().put("l", new NbtList(NbtIo.TAG_END));
        c.tags().put("i", new int[0]);
        c.tags().put("x", new long[] {1, 2});
        ByteBuf b = Unpooled.buffer();
        NbtVals.writeNetwork(b, c);
        NbtCompound back = (NbtCompound) NbtVals.readNetwork(b);
        assertEquals(0, ((NbtList) back.tags().get("l")).size());
        assertEquals(0, ((int[]) back.tags().get("i")).length);
        assertArrayEquals(new long[] {1, 2}, (long[]) back.tags().get("x"));
    }

    @Test
    void rejectedFromClientItemSlot() {
        // 컨테이너 클릭·창작 칸의 아이템: 있음(boolean) + 아이템 번호 + 개수(byte) + 태그(이름 있는 뿌리)
        int stone = ItemContext.id("minecraft:item", "minecraft:stone");
        ByteBuf b = Unpooled.buffer();
        b.writeBoolean(true);
        Types.writeVarInt(b, stone);
        b.writeByte(1);
        b.writeBytes(payload(true, NbtIo.TAG_INT_ARRAY, 1_000_000));
        Throwable t = assertThrows(Throwable.class, () -> ItemStackCodecs.readStack(b));
        assertInstanceOf(CodecException.class, t, "아이템 칸 디코드에서 한도가 풀렸다: " + t);
    }

    @Test
    void concurrentClaimsDoNotExhaustHeap() throws Exception {
        int threads = 4;
        java.util.concurrent.CyclicBarrier go = new java.util.concurrent.CyclicBarrier(threads);
        java.util.List<String> results = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
        java.util.List<Thread> ts = new java.util.ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Thread t = new Thread(() -> {
                try {
                    go.await();
                    NbtVals.readNetwork(payload(true, NbtIo.TAG_LONG_ARRAY, 134_217_728));
                    results.add("ok");
                } catch (Throwable e) {
                    results.add(e.getClass().getSimpleName());
                }
            });
            ts.add(t);
            t.start();
        }
        for (Thread t : ts) t.join();
        assertEquals(java.util.List.of("CodecException", "CodecException", "CodecException", "CodecException"), results);
    }

    /** 클라이언트가 보낸 아이템은 저장 한도(512)보다 얕아야 한다 — 상자·인벤토리에 담겨 저장돼도 다시 읽힌다. */
    @Test
    void clientItemsMustStayShallowerThanTheSaveLimit() {
        assertNotNull(NbtVals.readNetwork(nested(NbtVals.CLIENT_ITEM_DEPTH), NbtVals.CLIENT_ITEM_DEPTH));
        CodecException e = assertThrows(CodecException.class, () -> NbtVals.readNetwork(nested(NbtVals.CLIENT_ITEM_DEPTH + 1), NbtVals.CLIENT_ITEM_DEPTH));
        assertTrue(e.getMessage().contains("too high complexity"), e.getMessage());
        assertNotNull(NbtVals.readNetwork(nested(NbtVals.CLIENT_ITEM_DEPTH + 1)), "서버 쪽 읽기는 바닐라 한도 그대로");
        assertNotNull(NbtVals.readNetwork(nested(512)));
        assertThrows(CodecException.class, () -> NbtVals.readNetwork(nested(513)));
    }

    /**
     * 보통 플레이에서 나오는 가장 무거운 아이템: 한글로 가득 쓴 책(100쪽, 쪽마다 12글자 14줄) 27권이 든 상자. 바닐라 한도 안에서 읽히고,
     * 그런 상자 둘을 맞바꾸는 창 클릭(바뀐 칸 하나와 든 아이템)이 압축 해제 상한 안에 든다.
     */
    @Test
    void shulkerFullOfWrittenBooksFitsTheLimits() {
        NbtList items = new NbtList(NbtIo.TAG_COMPOUND);
        for (int i = 0; i < 27; i++) {
            NbtList pages = new NbtList(NbtIo.TAG_STRING);
            for (int p = 0; p < 100; p++) pages.add("{\"text\":\"" + "가".repeat(12 * 14) + "\"}");
            NbtCompound tag = new NbtCompound();
            tag.tags().put("pages", pages);
            tag.tags().put("title", "책");
            tag.tags().put("author", "A");
            NbtCompound item = new NbtCompound();
            item.tags().put("Slot", (byte) i);
            item.tags().put("id", "minecraft:written_book");
            item.tags().put("Count", (byte) 1);
            item.tags().put("tag", tag);
            items.add(item);
        }
        NbtCompound be = new NbtCompound();
        be.tags().put("Items", items);
        NbtCompound root = new NbtCompound();
        root.tags().put("BlockEntityTag", be);
        ByteBuf b = Unpooled.buffer();
        NbtVals.writeNetwork(b, root);
        int size = b.readableBytes();
        assertNotNull(NbtVals.readNetwork(b, NbtVals.CLIENT_ITEM_DEPTH));
        assertTrue(size > 1024 * 1024 && 2 * size > 2 * 1024 * 1024, "두 개면 2 MiB 를 넘는다: " + size);
        assertTrue(2 * size + 64 < org.domi.furnace.server.net.io.CompressionDecoder.MAX, "크기 " + size);
    }

    /** 루트 아래로 compound 를 {@code depth} 번 더 겹친 태그. */
    private static ByteBuf nested(int depth) {
        ByteBuf b = Unpooled.buffer();
        b.writeByte(NbtIo.TAG_COMPOUND);
        utf(b, "");
        for (int i = 0; i < depth; i++) {
            b.writeByte(NbtIo.TAG_COMPOUND);
            utf(b, "a");
        }
        for (int i = 0; i <= depth; i++) b.writeByte(NbtIo.TAG_END);
        return b;
    }
}
