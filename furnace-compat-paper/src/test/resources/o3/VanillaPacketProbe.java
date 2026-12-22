package furnaceo3;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.ResourceKey;

/**
 * 패킷 바이트 정답기의 바닐라 쪽: 진짜 바닐라 1.21.1 게임 단계 코덱. 표본은 무작위 조각을 바닐라가 읽어 낸 것만 고르고, 바닐라가 다시 쓴 바이트(정본)를 돌려준다.
 * 그래서 모든 종류의 표본이 "바닐라가 실제로 만드는 바이트"다. PacketCodecShellTest 가 바닐라 jar 로 컴파일해 격리 로더에서 부른다.
 */
public final class VanillaPacketProbe {
    static StreamCodec<ByteBuf, Object> clientbound, serverbound;
    static final Map<String, Integer> CB = new HashMap<>(), SB = new HashMap<>();

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void init() {
        RegistryAccess access = registryAccess();
        clientbound = (StreamCodec) GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(access)).codec();
        serverbound = (StreamCodec) GameProtocols.SERVERBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(access)).codec();
        GameProtocols.CLIENTBOUND_TEMPLATE.listPackets((t, id) -> CB.put(t.id().getPath(), id));
        GameProtocols.SERVERBOUND_TEMPLATE.listPackets((t, id) -> SB.put(t.id().getPath(), id));
    }

    /** 종류 이름 → 와이어 번호. */
    public static Map<String, Integer> kinds(boolean cb) { return cb ? CB : SB; }

    private static final String[] NAMES = {"minecraft:stone", "minecraft:overworld", "a:b", "minecraft:generic.armor", "minecraft:crafting_shapeless", "minecraft:pig",
        "aligned", "rollable", "minecraft:recipe/x", "hi", "", "0123456789abcdef"};

    /** 무작위 조각 줄: 작은 수·한 바이트·이름·글 컴포넌트·빈 복합 태그. 코덱이 필요한 만큼만 읽는다. */
    private static ByteBuf noise(Random r, int id) {
        ByteBuf b = Unpooled.buffer();
        net.minecraft.network.VarInt.write(b, id);
        int mode = r.nextInt(4);   // 종류마다 잘 읽히는 섞임이 달라 네 가지로
        for (int i = 0; i < 160; i++) {
            int k = r.nextInt(mode == 0 ? 3 : mode == 1 ? 6 : 10);
            switch (k) {
                case 0 -> b.writeByte(0);
                case 1 -> b.writeByte(1);
                case 2 -> b.writeByte(r.nextInt(8));
                case 3 -> b.writeByte(r.nextInt(128));
                case 4 -> b.writeByte(r.nextInt(256));
                case 5 -> b.writeShort(r.nextInt(4) * 0x4000 + r.nextInt(300));
                case 6, 7 -> net.minecraft.network.Utf8String.write(b, NAMES[r.nextInt(NAMES.length)], 256);
                case 8 -> { b.writeByte(8); b.writeShort(2); b.writeByte('h'); b.writeByte('a' + r.nextInt(26)); }
                default -> { b.writeByte(10); b.writeByte(0); }
            }
        }
        return b;
    }

    /** 바닐라가 읽어 다시 쓴 바이트(번호 포함). 못 읽거나 두 번째에 달라지면 null. */
    public static byte[] canon(boolean cb, byte[] frame) {
        StreamCodec<ByteBuf, Object> c = cb ? clientbound : serverbound;
        try {
            ByteBuf out = Unpooled.buffer();
            c.encode(out, c.decode(Unpooled.wrappedBuffer(frame)));
            return ByteBufUtil.getBytes(out);
        } catch (Throwable t) {
            return null;
        }
    }

    public static List<byte[]> samples(boolean cb, int id, int want, int tries, long seed) {
        Random r = new Random(seed);
        Set<String> seen = new LinkedHashSet<>();
        List<byte[]> out = new ArrayList<>();
        long end = System.nanoTime() + 250_000_000L;
        for (int i = 0; i < tries && out.size() < want && System.nanoTime() < end; i++) {
            byte[] a = canon(cb, ByteBufUtil.getBytes(noise(r, id)));
            if (a == null || !seen.add(ByteBufUtil.hexDump(a))) continue;
            byte[] again = canon(cb, a);
            if (again == null || !java.util.Arrays.equals(a, again)) continue;
            out.add(a);
        }
        return out;
    }

    /** VanillaEntityProbe 와 같다: 코드에 박힌 레지스트리 + 데이터 팩 레지스트리(바닐라 데이터 생성 값). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static RegistryAccess registryAccess() {
        var lookup = VanillaRegistries.createLookup();
        Map<ResourceKey<?>, Registry<?>> data = new HashMap<>();
        lookup.listRegistries().forEach(k -> {
            ResourceKey key = k;
            if (BuiltInRegistries.REGISTRY.containsKey(key.location())) return;
            net.minecraft.core.HolderLookup.RegistryLookup rl = lookup.lookupOrThrow(key);
            MappedRegistry r = new MappedRegistry(key, com.mojang.serialization.Lifecycle.stable());
            // 실제 서버는 데이터 팩에서 이름 순으로 올린다 — 번호가 그 순서다
            rl.listElements().sorted(java.util.Comparator.comparing((Object ref) -> ((Holder.Reference<?>) ref).key().location()))
                    .forEach(ref -> Registry.register(r, ((Holder.Reference) ref).key(), ((Holder.Reference) ref).value()));
            data.put(key, r.freeze());
        });
        List<Registry<?>> all = new ArrayList<>(data.values());
        for (Registry<?> r : BuiltInRegistries.REGISTRY) if (!data.containsKey(r.key())) all.add(r);
        return new RegistryAccess.ImmutableRegistryAccess(all).freeze();
    }
}
