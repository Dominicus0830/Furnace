// 아이템의 타입 있는 값·영속 데이터를 읽고 쓰는 서버 쪽 구현의 입구. ItemStack 의 타입 있는 메서드가 이걸 거친다.
// 저장 꼴은 마인크래프트 버전마다 달라서(1.20.1 은 NBT 태그) 변환은 서버가 하고, API 타입은 버전 중립으로 둔다.
// 서버 구현 전용으로 한 번만 설치한다.
package org.domi.furnace.api.item;

import java.util.Map;
import java.util.function.Consumer;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.persistence.PersistentDataView;

public interface ItemSupport {

    /**
     * 아이템의 실제 값: 태그에 적힌 것, 없으면 그 아이템의 기본값. 둘 다 없으면 null. 이 판의 마인크래프트에 없는 값이거나
     * 규칙에 맞지 않게 저장돼 있으면 IllegalArgumentException.
     */
    <T> T get(ItemStack stack, ItemComponent<T> component);

    /** 값을 태그에 적은 새 스택. 이 판에 없는 값(예: max_stack_size)이거나 규칙에 맞지 않으면 IllegalArgumentException. */
    <T> ItemStack set(ItemStack stack, ItemComponent<T> component, T value);

    /** 값을 태그에서 지운 새 스택. 아이템 기본값은 없앨 수 없다. */
    ItemStack remove(ItemStack stack, ItemComponent<?> component);

    /** 스택에 든 영속 데이터(태그의 PublicBukkitValues)의 읽기 전용 사본. */
    PersistentDataView persistentData(ItemStack stack);

    /** 영속 데이터를 고친 새 스택. 바뀐 것이 없으면 같은 스택. 다 비면 PublicBukkitValues 를, 그래서 태그가 비면 태그도 뗀다. */
    ItemStack editPersistentData(ItemStack stack, Consumer<PersistentDataContainer> edit);

    /** {@link ItemTag#ofServer} 로 만든 태그의 SNBT(키 정렬). */
    String tagSnbt(Object compiled);

    // ------------------------------------------------------------------ 스택 저장 꼴(DB·파일·다른 서버로 옮기기)

    /** 바닐라 {@code ItemStack.save} 꼴 {@code {id, Count, tag}} 에 {@code DataVersion} 을 붙인 NBT. 빈 스택이면 IllegalArgumentException. */
    default NbtCompound toNbt(ItemStack stack) { throw new UnsupportedOperationException("toNbt"); }

    /** {@link #toNbt} 의 반대. {@code DataVersion} 이 옛것이면 데이터 픽서를 거치고, 없으면 지금 판으로 본다. 더 새 판이거나 읽을 수 없으면 IllegalArgumentException. */
    default ItemStack fromNbt(NbtCompound tag) { throw new UnsupportedOperationException("fromNbt"); }

    /** {@link #toNbt} 를 gzip NBT 바이트로 — Paper {@code ItemStack#serializeAsBytes} 와 같은 바이트라 서로 읽힌다. */
    default byte[] toBytes(ItemStack stack) { throw new UnsupportedOperationException("toBytes"); }

    /** {@link #toBytes} 의 반대(Paper {@code deserializeBytes} 가 만든 바이트도 읽는다). 규칙은 {@link #fromNbt} 와 같다. */
    default ItemStack fromBytes(byte[] bytes) { throw new UnsupportedOperationException("fromBytes"); }

    /** JSON 으로 옮길 값 {@code {id, count, tag, DataVersion}}(tag 는 SNBT 글자, 태그가 없으면 빠진다). 빈 스택이면 IllegalArgumentException. */
    default Map<String, Object> toJson(ItemStack stack) { throw new UnsupportedOperationException("toJson"); }

    /** {@link #toJson} 의 반대. {@code DataVersion} 규칙은 {@link #fromNbt} 와 같다. */
    default ItemStack fromJson(Map<String, Object> json) { throw new UnsupportedOperationException("fromJson"); }

    // ------------------------------------------------------------------ 설치

    static ItemSupport get() {
        ItemSupport s = Holder.support;
        if (s == null) throw new IllegalStateException("the server is not ready yet - items can only be used inside the server");
        return s;
    }

    /** 서버 구현 전용. 한 번만 정할 수 있다(같은 객체를 다시 넣는 것은 괜찮다). */
    static void install(ItemSupport support) {
        synchronized (Holder.class) {
            if (Holder.support != null && Holder.support != support) throw new IllegalStateException("ItemSupport can only be set once");
            Holder.support = support;
        }
    }

    final class Holder {
        private static volatile ItemSupport support;

        private Holder() {}
    }
}
