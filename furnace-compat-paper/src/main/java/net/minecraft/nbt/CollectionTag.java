package net.minecraft.nbt;

import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/** 리스트·배열 태그의 공통 모양. 종류가 맞지 않는 원소는 setTag/addTag 가 false 를 돌려준다(배열). */
public sealed interface CollectionTag extends Iterable<Tag>, Tag permits ListTag, ByteArrayTag, IntArrayTag, LongArrayTag {
    void clear();

    boolean setTag(int i, Tag tag);

    boolean addTag(int i, Tag tag);

    Tag remove(int i);

    Tag get(int i);

    int size();

    default boolean isEmpty() { return size() == 0; }

    @Override
    default Iterator<Tag> iterator() {
        return new Iterator<>() {
            private int index;

            @Override
            public boolean hasNext() { return index < CollectionTag.this.size(); }

            @Override
            public Tag next() {
                if (!hasNext()) throw new NoSuchElementException();
                return CollectionTag.this.get(index++);
            }
        };
    }

    default Stream<Tag> stream() { return StreamSupport.stream(spliterator(), false); }
}
