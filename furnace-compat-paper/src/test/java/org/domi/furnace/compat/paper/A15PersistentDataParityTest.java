package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * A15-06 마무리: PDC 의 TAG_CONTAINER_ARRAY·serializeToBytes/readFromBytes. 목록 종류(LIST)와 읽기 전용 보기·copyTo 는 1.20.1 에 없다.
 * 기대값은 Paper 1.20.1 PersistentDataType·CraftPersistentDataTypeRegistry·
 * CraftPersistentDataContainer(NbtIo.write/read — 압축 없는 이름 없는 compound) 본문에서 옮겼다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class A15PersistentDataParityTest {

    static final NamespacedKey K = new NamespacedKey("t", "k");
    static final NamespacedKey K2 = new NamespacedKey("t", "k2");

    FurnaceTestServer server;
    TestPlayer tp;
    Player player;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Pdc");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        player = Compat.player(tp.player());
    }

    @AfterAll
    void stop() { server.close(); }

    ItemPdc pdc() { return new ItemPdc(null); }

    @Test
    void containerArrayIsStoredAsAListOfCompounds() throws IOException {
        ItemPdc p = pdc();
        PersistentDataContainer a = p.getAdapterContext().newPersistentDataContainer();
        a.set(K, PersistentDataType.INTEGER, 7);
        PersistentDataContainer b = p.getAdapterContext().newPersistentDataContainer();
        b.set(K2, PersistentDataType.STRING, "x");
        p.set(K, PersistentDataType.TAG_CONTAINER_ARRAY, new PersistentDataContainer[] {a, b});
        assertTrue(p.has(K, PersistentDataType.TAG_CONTAINER_ARRAY));
        assertFalse(p.has(K, PersistentDataType.TAG_CONTAINER));
        // 저장한 뒤 원본을 고쳐도 저장된 값은 그대로(set 때 바로 직렬화한다)
        a.set(K, PersistentDataType.INTEGER, 99);
        PersistentDataContainer[] arr = p.get(K, PersistentDataType.TAG_CONTAINER_ARRAY);
        assertEquals(2, arr.length);
        assertEquals(7, arr[0].get(K, PersistentDataType.INTEGER));
        assertEquals("x", arr[1].get(K2, PersistentDataType.STRING));
        var item = new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE);
        var meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(K, PersistentDataType.TAG_CONTAINER_ARRAY, arr);
        item.setItemMeta(meta);
        assertEquals(org.domi.furnace.api.item.ItemTag.parse("{PublicBukkitValues:{\"t:k\":[{\"t:k\":7},{\"t:k2\":\"x\"}]}}"), item.asFurnace().tag());
    }

    /** API 로는 만들 수 없는 값(안쪽 종류가 섞인 목록의 목록)도 바이트로 넣은 그대로 남고 아이템에 실린다. */
    @Test
    void valuesNoTypeCanReadSurviveBytesAndItems() throws IOException {
        byte[] mixed = {10, 0, 0, 9, 0, 3, 't', ':', 'k', 9, 0, 0, 0, 2,
                8, 0, 0, 0, 1, 0, 1, 'a',
                3, 0, 0, 0, 1, 0, 0, 0, 1,
                0};
        ItemPdc p = pdc();
        p.readFromBytes(mixed, true);
        assertArrayEquals(mixed, p.serializeToBytes());
        assertEquals(p, p);
        var item = new org.bukkit.inventory.ItemStack(org.bukkit.Material.GRASS_BLOCK);
        var meta = item.getItemMeta();
        meta.getPersistentDataContainer().readFromBytes(mixed, true);
        item.setItemMeta(meta);
        assertArrayEquals(mixed, item.getItemMeta().getPersistentDataContainer().serializeToBytes());
        assertEquals(org.domi.furnace.api.item.ItemTag.parse("{PublicBukkitValues:{\"t:k\":[[\"a\"],[1]]}}"), item.asFurnace().tag());
    }

    @Test
    void serializeToBytesMatchesPapersNbtLayout() throws IOException {
        ItemPdc p = pdc();
        p.set(K, PersistentDataType.INTEGER, 5);
        // 종류 10, 빈 이름, [종류 3, "t:k", int 5], 끝 0
        byte[] expected = {10, 0, 0, 3, 0, 3, 't', ':', 'k', 0, 0, 0, 5, 0};
        assertArrayEquals(expected, p.serializeToBytes());
        assertArrayEquals(new byte[] {10, 0, 0, 0}, pdc().serializeToBytes(), "빈 컨테이너");
    }

    /** PR #257 검토 R1: Paper 는 fastutil Object2ObjectOpenHashMap(8, 0.8f) 순서로 쓴다 — 키 2개 이상의 고정 바이트(실제 fastutil 에서 확인한 순서). */
    @Test
    void serializeToBytesKeepsPapersCompoundKeyOrder() throws IOException {
        ItemPdc p = pdc();
        NamespacedKey k1 = new NamespacedKey("plugin", "key_0_1");
        NamespacedKey k0 = new NamespacedKey("plugin", "key_0_0");
        p.set(k1, PersistentDataType.INTEGER, 2);
        p.set(k0, PersistentDataType.INTEGER, 1);
        // Paper 는 key_0_0 → key_0_1 순서로 쓴다(java.util.HashMap 순서는 반대였다)
        java.io.ByteArrayOutputStream expected = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(expected)) {
            out.writeByte(10);
            out.writeUTF("");
            out.writeByte(3);
            out.writeUTF("plugin:key_0_0");
            out.writeInt(1);
            out.writeByte(3);
            out.writeUTF("plugin:key_0_1");
            out.writeInt(2);
            out.writeByte(0);
        }
        assertArrayEquals(expected.toByteArray(), p.serializeToBytes());
    }

    /** PR #257 검토 R2·R4: 콜론 없는 원시 키는 getKeys 에서 빠지지만 남아 있다, clear 는 파싱 전에 한다. */
    @Test
    void rawKeysAndClearBeforeParse() throws IOException {
        ItemPdc src = pdc();
        // 콜론 없는 키 "foo": [종류 3, "foo", 7] — 손으로 만든 바이트
        byte[] bytes = {10, 0, 0, 3, 0, 3, 'f', 'o', 'o', 0, 0, 0, 7, 0};
        src.readFromBytes(bytes);
        assertEquals(java.util.Set.of(), src.getKeys());
        assertArrayEquals(bytes, src.serializeToBytes());

        ItemPdc q = pdc();
        q.set(K, PersistentDataType.INTEGER, 1);
        assertThrows(IOException.class, () -> q.readFromBytes(new byte[] {10, 0, 0, 3, 0}, true));
        assertTrue(q.isEmpty(), "Paper 는 파싱 전에 비운다");
    }

    @Test
    void bytesRoundTripEveryKind() throws IOException {
        ItemPdc p = pdc();
        p.set(new NamespacedKey("t", "byte"), PersistentDataType.BYTE, (byte) 1);
        p.set(new NamespacedKey("t", "short"), PersistentDataType.SHORT, (short) 2);
        p.set(new NamespacedKey("t", "int"), PersistentDataType.INTEGER, 3);
        p.set(new NamespacedKey("t", "long"), PersistentDataType.LONG, 4L);
        p.set(new NamespacedKey("t", "float"), PersistentDataType.FLOAT, 5.5f);
        p.set(new NamespacedKey("t", "double"), PersistentDataType.DOUBLE, 6.5);
        p.set(new NamespacedKey("t", "str"), PersistentDataType.STRING, "가나다");
        p.set(new NamespacedKey("t", "ba"), PersistentDataType.BYTE_ARRAY, new byte[] {1, 2});
        p.set(new NamespacedKey("t", "ia"), PersistentDataType.INTEGER_ARRAY, new int[] {3, 4});
        p.set(new NamespacedKey("t", "la"), PersistentDataType.LONG_ARRAY, new long[] {5, 6});
        PersistentDataContainer inner = p.getAdapterContext().newPersistentDataContainer();
        inner.set(K, PersistentDataType.STRING, "in");
        p.set(new NamespacedKey("t", "box"), PersistentDataType.TAG_CONTAINER, inner);
        p.set(new NamespacedKey("t", "boxes"), PersistentDataType.TAG_CONTAINER_ARRAY, new PersistentDataContainer[] {inner});

        byte[] bytes = p.serializeToBytes();
        ItemPdc q = pdc();
        q.set(new NamespacedKey("t", "old"), PersistentDataType.INTEGER, 1);
        q.readFromBytes(bytes); // clear = true 가 기본
        assertFalse(q.has(new NamespacedKey("t", "old")));
        assertEquals(p, q);
        assertEquals("in", q.get(new NamespacedKey("t", "box"), PersistentDataType.TAG_CONTAINER).get(K, PersistentDataType.STRING));
        assertEquals("가나다", q.get(new NamespacedKey("t", "str"), PersistentDataType.STRING));

        // clear = false 면 이미 있던 키를 남기고 겹치는 키만 덮는다
        ItemPdc r = pdc();
        r.set(new NamespacedKey("t", "old"), PersistentDataType.INTEGER, 1);
        r.set(new NamespacedKey("t", "int"), PersistentDataType.INTEGER, 100);
        r.readFromBytes(bytes, false);
        assertEquals(1, r.get(new NamespacedKey("t", "old"), PersistentDataType.INTEGER));
        assertEquals(3, r.get(new NamespacedKey("t", "int"), PersistentDataType.INTEGER));
    }

    @Test
    void serverNbtReaderAgreesWithOurBytes() throws IOException {
        ItemPdc p = pdc();
        p.set(K, PersistentDataType.INTEGER_ARRAY, new int[] {1, 2});
        p.set(K2, PersistentDataType.STRING, "v");
        byte[] bytes = p.serializeToBytes();
        var root = org.domi.furnace.server.net.io.nbt.NbtIo.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes)));
        assertEquals("v", root.tags().get("t:k2"));
        assertArrayEquals(new int[] {1, 2}, (int[]) root.tags().get("t:k"));
    }

    @Test
    void malformedBytesFailWithIoException() {
        ItemPdc p = pdc();
        assertThrows(IOException.class, () -> p.readFromBytes(new byte[] {9, 0, 0}, true), "루트는 compound 여야 한다");
        assertThrows(IOException.class, () -> p.readFromBytes(new byte[] {10, 0, 0, 7, 0, 1, 'k', 0x7f, 0, 0, 0}, true), "길이가 남은 바이트보다 크다");
        assertThrows(IOException.class, () -> p.readFromBytes(new byte[] {10, 0, 0, 3, 0, 1}, true), "중간에 끝남");
        // 원소가 있는 목록의 종류가 END 면 못 읽는다
        assertThrows(IOException.class, () -> p.readFromBytes(new byte[] {10, 0, 0, 9, 0, 1, 'k', 0, 0, 0, 0, 1, 0}, true));
        // 키 이름 길이가 어긋나 목록 길이가 20억 가까이 읽힌다 — 큰 배열을 잡지 않고 바로 실패해야 한다
        assertThrows(IOException.class, () -> p.readFromBytes(new byte[] {10, 0, 0, 9, 0, 1, 't', ':', 'k', 9, 0, 0, 0, 2, 8, 0, 0, 0, 1, 0, 1, 'a', 0}, true));
    }

    @Test
    void entityContainerSupportsBytes() throws IOException {
        PersistentDataContainer c = player.getPersistentDataContainer();
        server.onRegion(at, () -> {
            c.set(K, PersistentDataType.STRING, "p");
            return null;
        });
        assertEquals("p", server.onRegion(at, () -> c.get(K, PersistentDataType.STRING)));
        byte[] bytes = server.onRegion(at, () -> {
            try {
                return c.serializeToBytes();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
        server.onRegion(at, () -> {
            c.remove(K);
            return null;
        });
        assertFalse(server.onRegion(at, () -> c.has(K)));
        server.onRegion(at, () -> {
            try {
                c.readFromBytes(bytes, false);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            return null;
        });
        assertEquals("p", server.onRegion(at, () -> c.get(K, PersistentDataType.STRING)));
    }

    /** T-264 P2c-4: 플러그인이 받는 묶음은 어디서 오든 Paper 와 같은 CraftPersistentDataContainer(관측표 itemmeta.*.pdc·entity.*.pdc). */
    @Test
    void containersAreCraftPersistentDataContainerLikePaper() {
        String craft = "org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer";
        var meta = new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND_SWORD).getItemMeta();
        PersistentDataContainer m = meta.getPersistentDataContainer();
        assertEquals(craft, m.getClass().getName());
        assertTrue(m == meta.getPersistentDataContainer(), "Paper 처럼 메타마다 같은 객체");
        assertEquals(craft, player.getPersistentDataContainer().getClass().getName());
        assertTrue(player.getPersistentDataContainer() == player.getPersistentDataContainer(), "Paper 처럼 엔티티마다 같은 객체");
        assertEquals("org.bukkit.craftbukkit.persistence.CraftPersistentDataAdapterContext", m.getAdapterContext().getClass().getName());

        // 중첩 묶음: 문맥이 만든 것도, 꺼낸 것도 같은 클래스 — 사용자 데이터 종류는 그 묶음의 문맥을 받는다
        PersistentDataContainer nested = m.getAdapterContext().newPersistentDataContainer();
        assertEquals(craft, nested.getClass().getName());
        nested.set(K2, PersistentDataType.STRING, "x");
        m.set(K, PersistentDataType.TAG_CONTAINER, nested);
        PersistentDataContainer back = m.get(K, PersistentDataType.TAG_CONTAINER);
        assertEquals(craft, back.getClass().getName());
        assertEquals("x", back.get(K2, PersistentDataType.STRING));
        assertEquals(nested, back, "같은 내용이면 같다(Paper: 원시 맵 비교)");
        PersistentDataContainer[] arr = m.getOrDefault(K2, PersistentDataType.TAG_CONTAINER_ARRAY, new PersistentDataContainer[0]);
        assertEquals(0, arr.length);
        m.set(K2, PersistentDataType.TAG_CONTAINER_ARRAY, new PersistentDataContainer[] {nested});
        assertEquals(craft, m.get(K2, PersistentDataType.TAG_CONTAINER_ARRAY)[0].getClass().getName());

        var seen = new java.util.ArrayList<Object>();
        PersistentDataType<String, String> spy = new PersistentDataType<>() {
            @Override public Class<String> getPrimitiveType() { return String.class; }
            @Override public Class<String> getComplexType() { return String.class; }
            @Override public String toPrimitive(String c, org.bukkit.persistence.PersistentDataAdapterContext ctx) { seen.add(ctx); return c; }
            @Override public String fromPrimitive(String p, org.bukkit.persistence.PersistentDataAdapterContext ctx) { seen.add(ctx); return p; }
        };
        m.set(K, spy, "v");
        assertEquals("v", m.get(K, spy));
        assertEquals(List.of(m.getAdapterContext(), m.getAdapterContext()), seen, "toPrimitive·fromPrimitive 는 그 묶음의 문맥을 받는다");
    }
}
