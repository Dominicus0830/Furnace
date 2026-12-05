package org.domi.furnace.compat.nms;

import com.mojang.serialization.Codec;
import java.util.function.Function;

/**
 * 데이터 컴포넌트 값 ↔ 저장 꼴 SNBT. Paper 몸통(DataComponents 정적 초기화)이 만든 종류는 그 종류의 DFU 코덱을 서버 레지스트리 문맥
 * ({@code RegistryOps} + 서버 레지스트리)의 NBT 로 돌리고, 코덱이 없는 shim 종류는 SNBT 변환으로 코덱을 만든다.
 * DFU 를 만지는 몸통은 {@link Lib} 에만 둔다(DFU 없는 서버에서도 이 클래스가 링크되게 — CompatLinkTest).
 */
public final class NmsComponentCodecs {

    private NmsComponentCodecs() {}

    /** 값 → 저장 꼴 SNBT. 코덱이 없는 종류(바닐라 transient — 저장하지 않는 종류)는 저장 꼴이 없다. */
    public static <T> String encode(Codec<T> codec, String key, T value) {
        if (codec == null) throw transientKind(key);
        return Lib.encode(codec, key, value);
    }

    /** 저장 꼴 SNBT → 값. */
    public static <T> T decode(Codec<T> codec, String key, String snbt) {
        if (codec == null) throw transientKind(key);
        return Lib.decode(codec, key, snbt);
    }

    /** 저장 꼴 SNBT 변환으로 만든 코덱(어떤 ops 든 NBT 로 옮겨 읽고, NBT 에서 옮겨 쓴다). */
    public static <T> Codec<T> snbt(Function<T, String> toSnbt, Function<String, T> fromSnbt) { return Lib.snbt(toSnbt, fromSnbt); }

    private static UnsupportedNmsCall transientKind(String key) {
        return new UnsupportedNmsCall("DataComponentType " + key, "this component kind is not saved (vanilla transient kind) so it has no saved form");
    }

    /** DFU 를 만지는 몸통 — DFU 가 붙은 뒤에만 링크된다. */
    static final class Lib {

        private Lib() {}

        private static com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops() {
            return net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, net.minecraft.core.RegistryAccess.SERVER);
        }

        private static net.minecraft.nbt.Tag tag(String snbt) {
            return net.minecraft.nbt.NbtBridge.fromFurnace(org.domi.furnace.api.nbt.Snbt.parse(snbt));
        }

        static <T> String encode(Codec<T> codec, String key, T value) {
            net.minecraft.nbt.Tag t = codec.encodeStart(ops(), value).getOrThrow(e -> new IllegalStateException("Failed to encode component " + key + ": " + e));
            return t.toString();
        }

        static <T> T decode(Codec<T> codec, String key, String snbt) {
            return codec.parse(ops(), tag(snbt)).getOrThrow(e -> new IllegalStateException("Failed to decode component " + key + ": " + e));
        }

        static <T> Codec<T> snbt(Function<T, String> toSnbt, Function<String, T> fromSnbt) {
            return new Codec<>() {
                @Override
                public <U> com.mojang.serialization.DataResult<U> encode(T input, com.mojang.serialization.DynamicOps<U> ops, U prefix) {
                    try {
                        return com.mojang.serialization.DataResult.success(net.minecraft.nbt.NbtOps.INSTANCE.convertTo(ops, tag(toSnbt.apply(input))));
                    } catch (RuntimeException e) {
                        return com.mojang.serialization.DataResult.error(e::getMessage);
                    }
                }

                @Override
                public <U> com.mojang.serialization.DataResult<com.mojang.datafixers.util.Pair<T, U>> decode(com.mojang.serialization.DynamicOps<U> ops, U input) {
                    try {
                        net.minecraft.nbt.Tag t = ops.convertTo(net.minecraft.nbt.NbtOps.INSTANCE, input);
                        return com.mojang.serialization.DataResult.success(com.mojang.datafixers.util.Pair.of(fromSnbt.apply(t.toString()), ops.empty()));
                    } catch (RuntimeException e) {
                        return com.mojang.serialization.DataResult.error(e::getMessage);
                    }
                }
            };
        }
    }
}
