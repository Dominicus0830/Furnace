package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.EndTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * T-191(NbtOps)·T-200(아이템 구성 요소 코덱). 기대값은 바닐라 1.21.1 {@code NbtOps}·{@code DataComponentPatch.CODEC} 을 바이트코드와 대조해 정했다.
 * DataFixerUpper 라이브러리는 시험 클래스패스에서 대역(src/dfu)이거나 진짜(-PdfuJar)다 — 두 쪽에서 같은 결과여야 해서 대역에 없는 멤버는 쓰지 않는다.
 */
class NmsComponentCodecTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void start() { server = FurnaceTestServer.builder().start(); }

    @AfterAll
    static void stop() { server.close(); }

    private static <R> R ok(DataResult<R> r) { return r.getOrThrow(false, msg -> {}); }

    private static String error(DataResult<?> r) {
        try {
            r.getOrThrow(false, msg -> {});
        } catch (IllegalStateException e) {
            return e.getMessage();
        }
        throw new AssertionError("성공했다: " + r);
    }

    private static CompoundTag compound(Object... kv) {
        CompoundTag c = new CompoundTag();
        for (int i = 0; i < kv.length; i += 2) c.put((String) kv[i], (Tag) kv[i + 1]);
        return c;
    }

    // ------------------------------------------------------------------ NbtOps

    @Test
    void nbtOpsIsADynamicOpsForTags() {
        assertTrue(NbtOps.INSTANCE instanceof com.mojang.serialization.DynamicOps<?>);
        assertSame(EndTag.INSTANCE, NbtOps.INSTANCE.empty());
        assertEquals("NBT", NbtOps.INSTANCE.toString());
    }

    @Test
    void primitivesFollowVanilla() {
        var ops = NbtOps.INSTANCE;
        assertEquals(ByteTag.valueOf((byte) 1), ops.createBoolean(true));
        assertEquals(IntTag.valueOf(7), ops.createInt(7));
        // 수 하나를 일반 수로 만들면 double 이다(바닐라 createNumeric)
        assertEquals(net.minecraft.nbt.DoubleTag.valueOf(2.0), ops.createNumeric(2));
        assertEquals(7, ok(ops.getNumberValue(IntTag.valueOf(7))).intValue());
        assertEquals("Not a number", error(ops.getNumberValue(StringTag.valueOf("x"))));
        assertEquals("hi", ok(ops.getStringValue(StringTag.valueOf("hi"))));
        assertEquals("Not a string", error(ops.getStringValue(IntTag.valueOf(1))));
        assertTrue(ok(ops.getBooleanValue(ByteTag.valueOf((byte) 2))));
    }

    @Test
    void createListPicksArrayTagsForUniformNumbers() {
        var ops = NbtOps.INSTANCE;
        assertEquals(new ListTag(), ops.createList(Stream.empty()));
        assertInstanceOf(ByteArrayTag.class, ops.createList(Stream.of(ByteTag.valueOf((byte) 1), ByteTag.valueOf((byte) 2))));
        assertArrayEquals(new int[] {1, 2, 3}, ((IntArrayTag) ops.createList(Stream.of(IntTag.valueOf(1), IntTag.valueOf(2), IntTag.valueOf(3)))).getAsIntArray());
        assertArrayEquals(new long[] {5L}, ((LongArrayTag) ops.createList(Stream.of(LongTag.valueOf(5)))).getAsLongArray());
        // 다른 종류가 섞이면 감싼 묶음 리스트: [1b, "x"] -> [{"":1b}, {"":"x"}]
        Tag mixed = ops.createList(Stream.of(ByteTag.valueOf((byte) 1), StringTag.valueOf("x")));
        ListTag l = assertInstanceOf(ListTag.class, mixed);
        assertEquals(compound("", ByteTag.valueOf((byte) 1)), l.get(0));
        assertEquals(compound("", StringTag.valueOf("x")), l.get(1));
        // 읽을 때는 벗겨 준다
        assertEquals(List.of(ByteTag.valueOf((byte) 1), StringTag.valueOf("x")), ok(ops.getStream(mixed)).toList());
        // 문자열만 모으면 보통 리스트
        ListTag strings = assertInstanceOf(ListTag.class, ops.createList(Stream.of(StringTag.valueOf("a"), StringTag.valueOf("b"))));
        assertEquals(2, strings.size());
        assertEquals(Tag.TAG_STRING, strings.getElementType());
    }

    @Test
    void mergeToListAndMapFollowVanilla() {
        var ops = NbtOps.INSTANCE;
        Tag list = ok(ops.mergeToList(ops.empty(), StringTag.valueOf("a")));
        list = ok(ops.mergeToList(list, StringTag.valueOf("b")));
        assertEquals(2, ((ListTag) list).size());
        assertTrue(error(ops.mergeToList(IntTag.valueOf(1), StringTag.valueOf("a"))).startsWith("mergeToList called with not a list"));

        Tag map = ok(ops.mergeToMap(ops.empty(), StringTag.valueOf("k"), IntTag.valueOf(1)));
        assertEquals(compound("k", IntTag.valueOf(1)), map);
        // 원본은 바뀌지 않는다(shallowCopy)
        Tag map2 = ok(ops.mergeToMap(map, StringTag.valueOf("j"), IntTag.valueOf(2)));
        assertEquals(1, ((CompoundTag) map).size());
        assertEquals(2, ((CompoundTag) map2).size());
        assertTrue(error(ops.mergeToMap(ops.empty(), IntTag.valueOf(1), IntTag.valueOf(2))).startsWith("key is not a string"));
        assertTrue(error(ops.mergeToMap(IntTag.valueOf(1), StringTag.valueOf("k"), IntTag.valueOf(2))).startsWith("mergeToMap called with not a map"));
    }

    @Test
    void mapReadingAndRemove() {
        var ops = NbtOps.INSTANCE;
        CompoundTag c = compound("a", IntTag.valueOf(1), "b", StringTag.valueOf("x"));
        var map = ok(ops.getMap(c));
        assertEquals(IntTag.valueOf(1), map.get("a"));
        assertNull(map.get("zzz"));
        assertEquals(2, map.entries().count());
        assertEquals(2, ok(ops.getMapValues(c)).count());
        assertEquals("Not a map: 1", error(ops.getMap(IntTag.valueOf(1))));
        CompoundTag rebuilt = (CompoundTag) ops.createMap(ok(ops.getMapValues(c)));
        assertEquals(c, rebuilt);
        CompoundTag removed = (CompoundTag) ops.remove(c, "a");
        assertFalse(removed.contains("a"));
        assertTrue(c.contains("a"), "원본은 그대로");
    }

    @Test
    void arrayHelpers() {
        var ops = NbtOps.INSTANCE;
        ByteArrayTag bytes = (ByteArrayTag) ops.createByteList(java.nio.ByteBuffer.wrap(new byte[] {1, 2, 3}));
        assertEquals(3, bytes.getAsByteArray().length);
        assertEquals(3, ok(ops.getByteBuffer(bytes)).capacity());
        assertEquals(6, ok(ops.getIntStream(new IntArrayTag(new int[] {1, 2, 3}))).sum());
        assertEquals(6L, ok(ops.getLongStream(new LongArrayTag(new long[] {1, 2, 3}))).sum());
        assertEquals(new IntArrayTag(new int[] {4, 5}), ops.createIntList(java.util.stream.IntStream.of(4, 5)));
    }

    @Test
    void convertToTheSameOpsRebuildsTheTag() {
        CompoundTag inner = compound("n", IntTag.valueOf(3), "s", StringTag.valueOf("t"));
        ListTag list = new ListTag();
        list.add(inner.copy());
        list.add(inner.copy());
        CompoundTag tag = compound("list", list, "ints", new IntArrayTag(new int[] {1, 2}), "bytes", new ByteArrayTag(new byte[] {9}), "c", inner,
                "d", net.minecraft.nbt.DoubleTag.valueOf(1.5), "f", net.minecraft.nbt.FloatTag.valueOf(2.5F), "l", LongTag.valueOf(7));
        Tag copy = NbtOps.INSTANCE.convertTo(NbtOps.INSTANCE, tag);
        assertEquals(tag, copy);
        // 감싸는 연산(RegistryOps)도 안쪽 NbtOps 로 같은 결과
        var wrapped = RegistryOps.create(NbtOps.INSTANCE, RegistryAccess.SERVER);
        assertEquals(tag, NbtOps.INSTANCE.convertTo(wrapped, tag));
        assertEquals(tag, wrapped.convertTo(NbtOps.INSTANCE, tag));
    }

    private static void assertArrayEquals(int[] a, int[] b) { org.junit.jupiter.api.Assertions.assertArrayEquals(a, b); }

    private static void assertArrayEquals(long[] a, long[] b) { org.junit.jupiter.api.Assertions.assertArrayEquals(a, b); }

    // ------------------------------------------------------------------ RegistryOps · 직렬화 맥락

    // ------------------------------------------------------------------ DataComponentPatch.CODEC

    private static ItemStack stack(org.domi.furnace.api.item.ItemStack value) { return ItemStack.fromFurnace(value, value.amount()); }

    // ------------------------------------------------------------------ ItemStack#getComponentsPatch · applyComponents
}
