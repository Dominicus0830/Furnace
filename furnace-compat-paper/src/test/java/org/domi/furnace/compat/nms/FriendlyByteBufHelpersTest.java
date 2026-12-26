package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.packet.PacketTypes;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * 1번 묶음: 플러그인 메시지 코덱(Axiom·VeinMiner·headpat·squaremap)이 쓰는 FriendlyByteBuf 도우미·플러그인 메시지 본문.
 * 기대 바이트·예외 문구는 Paper 1.20.1 동작이다.
 */
class FriendlyByteBufHelpersTest {

    private static FriendlyByteBuf buf() { return new FriendlyByteBuf(Unpooled.buffer()); }

    private static byte[] bytes(ByteBuf b) {
        byte[] out = new byte[b.readableBytes()];
        b.getBytes(b.readerIndex(), out);
        return out;
    }

    @Test
    void collectionsMapsAndNullablesUseAVarIntCountLikeVanilla() {
        FriendlyByteBuf b = buf();
        b.writeCollection(List.of("a", "bc"), FriendlyByteBuf::writeUtf);
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("x", 1);
        m.put("y", 300);
        b.writeMap(m, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeVarInt);
        b.writeNullable((String) null, FriendlyByteBuf::writeUtf);
        b.writeNullable("n", FriendlyByteBuf::writeUtf);
        // 개수 2, "a", "bc", 개수 2, "x" 1, "y" 300(0xac 0x02), 없음 0, 있음 1 "n"
        assertArrayEquals(new byte[] {2, 1, 'a', 2, 'b', 'c', 2, 1, 'x', 1, 1, 'y', (byte) 0xac, 0x02, 0, 1, 1, 'n'}, bytes(b));

        List<String> list = b.readList(x -> x.readUtf());
        assertEquals(List.of("a", "bc"), list);
        assertTrue(list instanceof ArrayList, "바닐라 Lists.newArrayListWithCapacity");
        assertEquals(m, b.readMap(x -> x.readUtf(), x -> x.readVarInt()));
        assertNull(b.readNullable(x -> x.readUtf()));
        assertEquals("n", b.readNullable(x -> x.readUtf()));
        assertEquals(0, b.readableBytes());

        FriendlyByteBuf c = buf();
        c.writeCollection(Set.of("q"), FriendlyByteBuf::writeUtf);
        Set<String> got = c.readCollection(LinkedHashSet::new, x -> x.readUtf());
        assertEquals(Set.of("q"), got);
        assertTrue(got instanceof LinkedHashSet);
    }

    @Test
    void limitValueRefusesTooLargeCounts() {
        FriendlyByteBuf b = buf();
        b.writeVarInt(9);
        java.util.function.IntFunction<ArrayList<Integer>> limited = FriendlyByteBuf.limitValue(ArrayList::new, 8);
        DecoderException e = assertThrows(DecoderException.class, () -> b.readCollection(limited, x -> x.readVarInt()));
        assertEquals("Value 9 is larger than limit 8", e.getMessage());
        assertEquals(3, FriendlyByteBuf.limitValue(i -> i, 8).apply(3));
    }

    @Test
    void nbtIsTheNamedRootFormat() {
        CompoundTag root = new CompoundTag();
        root.putInt("a", 5);
        FriendlyByteBuf b = buf();
        assertSame(b, b.writeNbt(root));
        // compound(10) 이름 "" , int(3) "a" 5, END (1.20.1: 뿌리 이름이 있다)
        assertArrayEquals(new byte[] {10, 0, 0, 3, 0, 1, 'a', 0, 0, 0, 5, 0}, bytes(b));
        CompoundTag back = b.readNbt();
        assertEquals(5, back.getInt("a"));

        // null 은 END 한 바이트, 읽으면 null
        FriendlyByteBuf e = buf();
        e.writeNbt((CompoundTag) null);
        assertArrayEquals(new byte[] {0}, bytes(e));
        assertNull(e.readNbt());
    }

    @Test
    void resourceKeysHitResultsAndVectors() {
        FriendlyByteBuf b = buf();
        ResourceKey<net.minecraft.world.item.Item> key = ResourceKey.create(Registries.ITEM, new ResourceLocation("minecraft:stone"));
        b.writeResourceKey(key);
        BlockPos pos = new BlockPos(10, 64, -3);
        b.writeBlockHitResult(new BlockHitResult(new Vec3(10.25, 64.5, -2.75), Direction.UP, pos, true));
        b.writeVector3f(new Vector3f(1.5f, -2f, 0.25f));
        b.writeQuaternion(new Quaternionf(0.1f, 0.2f, 0.3f, 0.9f));

        ResourceKey<net.minecraft.world.item.Item> k = b.readResourceKey(Registries.ITEM);
        assertEquals(key.location(), k.location());
        assertEquals(key.registry(), k.registry());
        BlockHitResult hit = b.readBlockHitResult();
        assertEquals(pos.getX(), hit.getBlockPos().getX());
        assertEquals(pos.getZ(), hit.getBlockPos().getZ());
        assertEquals(Direction.UP, hit.getDirection());
        assertTrue(hit.isInside());
        assertEquals(10.25, hit.getLocation().x, 1e-6);
        assertEquals(64.5, hit.getLocation().y, 1e-6);
        assertEquals(-2.75, hit.getLocation().z, 1e-6);
        assertEquals(new Vector3f(1.5f, -2f, 0.25f), b.readVector3f());
        assertEquals(new Quaternionf(0.1f, 0.2f, 0.3f, 0.9f), b.readQuaternion());
        assertEquals(0, b.readableBytes());
    }

    /** Paper 와 같이 쓰기·위치 옮기기는 FriendlyByteBuf(공변)를 돌려주고, readBytes(int)·copy 등은 새 ByteBuf 다. */
    @Test
    void delegatedMethodsHaveThePaperReturnTypes() throws Exception {
        for (String[] m : new String[][] {{"writeInt", "int"}, {"skipBytes", "int"}, {"readerIndex", "int"}, {"clear"}, {"writeBoolean", "boolean"}}) {
            Class<?>[] params = new Class<?>[m.length - 1];
            for (int i = 1; i < m.length; i++) params[i - 1] = m[i].equals("int") ? int.class : boolean.class;
            Method x = FriendlyByteBuf.class.getDeclaredMethod(m[0], params);
            assertEquals(FriendlyByteBuf.class, x.getReturnType(), m[0]);
        }
        for (String name : new String[] {"copy", "slice", "duplicate", "unwrap", "asReadOnly"}) {
            assertEquals(ByteBuf.class, FriendlyByteBuf.class.getDeclaredMethod(name).getReturnType(), name);
        }
        FriendlyByteBuf b = buf();
        b.writeBytes(new byte[] {1, 2, 3, 4});
        ByteBuf two = b.readBytes(2);
        assertFalse(two instanceof FriendlyByteBuf);
        assertArrayEquals(new byte[] {1, 2}, bytes(two), "readBytes(int) 는 읽은 바이트를 담은 새 버퍼");
        assertEquals(2, b.readerIndex());
        assertEquals(ByteBuf.class, FriendlyByteBuf.class.getDeclaredMethod("readBytes", int.class).getReturnType());
    }

    /** 플러그인이 connection.send 로 보내는 플러그인 메시지 → Furnace 패킷(채널·바이트), 그리고 반대. */
    @Test
    void customPayloadPacketConvertsBothWays() {
        ByteBuf data = Unpooled.wrappedBuffer(new byte[] {1, 2, 3});
        var shim = new ClientboundCustomPayloadPacket(new ResourceLocation("veinminer:sync"), new FriendlyByteBuf(data));
        var api = (org.domi.furnace.api.packet.clientbound.ClientboundCustomPayloadPacket) PacketDelivery.convert(shim);
        assertEquals("veinminer:sync", api.channel());
        assertArrayEquals(new byte[] {1, 2, 3}, api.data());
        assertEquals(3, data.readableBytes(), "1.20.1 바닐라 인코더는 본문 버퍼의 사본을 쓴다");

        assertTrue(PacketDelivery.reversible(PacketTypes.Clientbound.CUSTOM_PAYLOAD));
        assertTrue(PacketDelivery.losslessRoundTrip(PacketTypes.Clientbound.CUSTOM_PAYLOAD));
        var back = (ClientboundCustomPayloadPacket) PacketDelivery.fromFurnace(api);
        assertEquals(new ResourceLocation("veinminer:sync"), back.getIdentifier());
        assertArrayEquals(new byte[] {1, 2, 3}, bytes(back.getData()));
        assertEquals(api, PacketDelivery.convert(back));
    }
}
