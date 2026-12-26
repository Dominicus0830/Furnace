package net.minecraft.network.syncher;

import java.util.Optional;
import net.minecraft.core.IdMap;
import net.minecraft.network.FriendlyByteBuf;

/** 엔티티 메타데이터 값 종류 하나(Mojang 이름 shim). 패킷 라이브러리가 값의 Java 형식을 제네릭 인자로 읽는다. */
interface EntityDataSerializer {

    void write(FriendlyByteBuf buf, T value);

    T read(FriendlyByteBuf buf);

    default EntityDataAccessor<T> createAccessor(int id) { return new EntityDataAccessor<>(id, this); }

    T copy(T value);

    static <T> EntityDataSerializer<T> simple(FriendlyByteBuf.Writer<T> writer, FriendlyByteBuf.Reader<T> reader) {
        return new ForValueType<>() {
            @Override
            public void write(FriendlyByteBuf buf, T value) { writer.accept(buf, value); }

            @Override
            public T read(FriendlyByteBuf buf) { return reader.apply(buf); }
        };
    }

    static <T> EntityDataSerializer<Optional<T>> optional(FriendlyByteBuf.Writer<T> writer, FriendlyByteBuf.Reader<T> reader) {
        return simple(writer.asOptional(), reader.asOptional());
    }

    static <T extends Enum<T>> EntityDataSerializer<T> simpleEnum(Class<T> enumClass) {
        return simple(FriendlyByteBuf::writeEnum, buf -> buf.readEnum(enumClass));
    }

    static <T> EntityDataSerializer<T> simpleId(IdMap<T> registry) {
        return simple((buf, value) -> buf.writeId(registry, value), buf -> buf.readById(registry));
    }

    /** 바닐라: 복사할 것이 없는(바뀌지 않는) 값. */
    interface ForValueType<T> extends EntityDataSerializer<T> {
        @Override
        default T copy(T value) { return value; }
    }
}
