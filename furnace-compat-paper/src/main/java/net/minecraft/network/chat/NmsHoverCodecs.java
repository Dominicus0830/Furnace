package net.minecraft.network.chat;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.resources.RegistryOps;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 마우스 올림 종류({@link HoverEvent.Action})의 두 코덱(2026-12-23, 호환 모듈 전용 — Mojang 이름이 아니다). 바닐라는 종류를 만들 때 값 코덱을 생성자로 받지만, 손 shim 의
 * 세 종류는 전체 껍데기가 없는 곳에서도 만들어진다. 그래서 값 코덱(아이템·엔티티는 Paper 몸통)은 처음 읽고 쓸 때 찾는다.
 */
final class NmsHoverCodecs {

    private NmsHoverCodecs() {}

    /** 바닐라 {@code codec}: 값을 "contents" 칸으로. DataFixerUpper 가 없는 서버에서는 null(코덱을 쓸 사람도 없다). */
    static <T> MapCodec<HoverEvent.TypedHoverEvent<T>> contents(HoverEvent.Action<T> action) {
        try {
            return Lib.contents(action);
        } catch (LinkageError | UnsupportedOperationException e) {
            return null;
        }
    }

    /** 바닐라 {@code legacyCodec}: 1.16 앞의 "value" 칸(글 하나)을 이 종류의 값으로. 쓰기는 바닐라처럼 오류. */
    static <T> MapCodec<HoverEvent.TypedHoverEvent<T>> legacy(HoverEvent.Action<T> action) {
        try {
            return Lib.legacy(action);
        } catch (LinkageError | UnsupportedOperationException e) {
            return null;
        }
    }

    /** DataFixerUpper 를 읽는 몸(이름 {@code $Lib} — CompatLinkTest 규칙). */
    private static final class Lib {

        static <T> MapCodec<HoverEvent.TypedHoverEvent<T>> contents(HoverEvent.Action<T> action) { return new Contents<>(action).fieldOf("contents"); }

        static <T> MapCodec<HoverEvent.TypedHoverEvent<T>> legacy(HoverEvent.Action<T> action) { return new Legacy<>(action).fieldOf("value"); }

        /** 이 종류의 값 코덱: 글은 {@link ComponentSerialization#CODEC}, 나머지는 값 클래스의 공개 상수 CODEC. */
        @SuppressWarnings("unchecked")
        static <T> Codec<T> value(HoverEvent.Action<T> action) {
            if (action == HoverEvent.Action.SHOW_TEXT) return (Codec<T>) ComponentSerialization.CODEC;
            Class<?> type = action == HoverEvent.Action.SHOW_ITEM ? HoverEvent.ItemStackInfo.class : HoverEvent.EntityTooltipInfo.class;
            try {
                return (Codec<T>) type.getField("CODEC").get(null);
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("HoverEvent.Action#codec", "this build has no Paper bodies for " + type.getSimpleName());
            }
        }

        /** 이 종류의 옛 꼴 읽기(바닐라 LegacyConverter): 글은 그대로, 나머지는 값 클래스의 legacyCreate(Paper 몸통). */
        @SuppressWarnings("unchecked")
        static <T> DataResult<T> legacy(HoverEvent.Action<T> action, Component text, RegistryOps<?> ops) {
            if (action == HoverEvent.Action.SHOW_TEXT) return DataResult.success((T) text);
            Class<?> type = action == HoverEvent.Action.SHOW_ITEM ? HoverEvent.ItemStackInfo.class : HoverEvent.EntityTooltipInfo.class;
            try {
                MethodHandle h = MethodHandles.privateLookupIn(type, MethodHandles.lookup())
                        .findStatic(type, "legacyCreate", MethodType.methodType(DataResult.class, Component.class, RegistryOps.class));
                return (DataResult<T>) h.invoke(text, ops);
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("HoverEvent.Action#legacyCodec", "this build has no Paper bodies for " + type.getSimpleName());
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private record Contents<T>(HoverEvent.Action<T> action) implements Codec<HoverEvent.TypedHoverEvent<T>> {
        @Override
        public <D> DataResult<Pair<HoverEvent.TypedHoverEvent<T>, D>> decode(DynamicOps<D> ops, D input) {
            return Lib.value(action).decode(ops, input).map(p -> Pair.of(new HoverEvent.TypedHoverEvent<>(action, p.getFirst()), p.getSecond()));
        }

        @Override
        public <D> DataResult<D> encode(HoverEvent.TypedHoverEvent<T> input, DynamicOps<D> ops, D prefix) { return Lib.value(action).encode(input.value(), ops, prefix); }
    }

    private record Legacy<T>(HoverEvent.Action<T> action) implements Codec<HoverEvent.TypedHoverEvent<T>> {
        @Override
        public <D> DataResult<Pair<HoverEvent.TypedHoverEvent<T>, D>> decode(DynamicOps<D> ops, D input) {
            return ComponentSerialization.CODEC.decode(ops, input).flatMap(p -> Lib.legacy(action, p.getFirst(), ops instanceof RegistryOps<D> r ? r : null)
                    .map(v -> Pair.of(new HoverEvent.TypedHoverEvent<>(action, v), p.getSecond())));
        }

        @Override
        public <D> DataResult<D> encode(HoverEvent.TypedHoverEvent<T> input, DynamicOps<D> ops, D prefix) { return DataResult.error(() -> "Can't encode in legacy format"); }
    }
}
