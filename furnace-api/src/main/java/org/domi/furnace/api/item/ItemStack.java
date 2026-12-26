// 아이템 스택. 불변 값 객체이며, 종류는 레지스트리 키, 나머지 데이터는 NBT 태그(ItemTag)다.
package org.domi.furnace.api.item;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.persistence.PersistentDataView;

public record ItemStack(String type, int amount, ItemTag tag) {

    public static final ItemStack EMPTY = new ItemStack("minecraft:air", 0, ItemTag.NONE);

    public ItemStack {
        Objects.requireNonNull(type, "type");
        if (type.indexOf(':') < 0) type = "minecraft:" + type;
        if (amount < 0) throw new IllegalArgumentException("amount must be at least 0: " + amount);
        if (tag == null) tag = ItemTag.NONE;
    }

    public ItemStack(String type, int amount) { this(type, amount, ItemTag.NONE); }

    public static ItemStack of(String type) { return new ItemStack(type, 1); }

    public boolean isEmpty() { return amount <= 0 || type.equals("minecraft:air"); }

    public ItemStack withAmount(int n) { return n <= 0 ? EMPTY : new ItemStack(type, n, tag); }

    /** 태그를 통째로 바꾼 새 스택(null 이면 태그 없음). */
    public ItemStack withTag(ItemTag tag) { return new ItemStack(type, amount, tag); }

    /** 태그를 SNBT({@code {CustomModelData:3}})로 통째로 바꾼 새 스택. */
    public ItemStack withTag(String snbt) { return withTag(ItemTag.parse(snbt)); }

    /** 태그 사본을 고친 새 스택(이 스택은 그대로). 고친 뒤 비면 태그가 없어진다. */
    public ItemStack editTag(Consumer<NbtCompound> edit) {
        NbtCompound c = tag.nbt();
        edit.accept(c);
        return withTag(c.isEmpty() ? ItemTag.NONE : ItemTag.of(c));
    }

    /** 종류와 태그가 같은가(개수 무시). 바닐라 isSameItemSameTags. */
    public boolean isSimilar(ItemStack o) { return type.equals(o.type) && tag.equals(o.tag); }

    /** 닳은 내구도(태그의 Damage). 없으면 0. */
    public int damage() { return tag.present() ? tag.nbt().getInt("Damage") : 0; }

    // ------------------------------------------------------------------ 타입 있는 값·영속 데이터(서버 안에서만)

    /** 아이템의 실제 값(태그에 적힌 것, 없으면 아이템 기본값). 없으면 null. 이 판에 없는 것이면 IllegalArgumentException. */
    public <T> T get(ItemComponent<T> component) { return ItemSupport.get().get(this, component); }

    public <T> T getOrDefault(ItemComponent<T> component, T fallback) {
        T v = get(component);
        return v != null ? v : fallback;
    }

    /** 값이 실제로 있는가(기본값 포함). */
    public boolean has(ItemComponent<?> component) { return get(component) != null; }

    /** 값을 넣은 새 스택. 값이 null 이면 IllegalArgumentException(지우려면 without). */
    public <T> ItemStack with(ItemComponent<T> component, T value) {
        if (value == null) throw new IllegalArgumentException("the value is null - use without to remove it");
        return ItemSupport.get().set(this, component, value);
    }

    /** 값 없는 표시(hide_additional_tooltip 등)를 붙인 새 스택. */
    public ItemStack with(ItemComponent<Marker> marker) { return with(marker, Marker.PRESENT); }

    /** 값을 없앤 새 스택. */
    public ItemStack without(ItemComponent<?> component) { return ItemSupport.get().remove(this, component); }

    /**
     * 플러그인 영속 데이터(태그의 PublicBukkitValues. Paper 와 같은 자리)의 읽기 전용 사본.
     * 아이템은 불변이라 어느 스레드에서 읽어도 된다.
     */
    public PersistentDataView persistentData() { return ItemSupport.get().persistentData(this); }

    /**
     * 영속 데이터를 콜백 안에서 고친 새 스택(이 스택은 그대로). 콜백 밖으로 컨테이너를 들고 나가 쓰지 않는다.
     * 바뀐 것이 없으면 이 스택 그대로를 돌려준다. 태그의 다른 값은 건드리지 않는다.
     */
    public ItemStack withPersistentData(Consumer<PersistentDataContainer> edit) { return ItemSupport.get().editPersistentData(this, edit); }

    // ------------------------------------------------------------------ 저장 꼴(아무 스레드)

    /** 저장용 NBT({@code {id, Count, tag, DataVersion}}). 판이 올라가도 {@link #fromNbt} 가 데이터 픽서로 고쳐 읽는다. 빈 스택이면 IllegalArgumentException. */
    public NbtCompound toNbt() { return ItemSupport.get().toNbt(this); }

    /** {@link #toNbt} 의 반대. 더 새 판이거나 읽을 수 없으면 IllegalArgumentException. */
    public static ItemStack fromNbt(NbtCompound tag) { return ItemSupport.get().fromNbt(tag); }

    /** 압축 바이트(Paper {@code serializeAsBytes} 와 같은 꼴 — Paper 서버와 주고받아도 된다). DB 칸·파일에 넣기 좋다. */
    public byte[] toBytes() { return ItemSupport.get().toBytes(this); }

    /** {@link #toBytes} 의 반대. */
    public static ItemStack fromBytes(byte[] bytes) { return ItemSupport.get().fromBytes(bytes); }

    /** JSON 으로 옮길 값({@code id}·{@code count}·{@code tag}(SNBT)·{@code DataVersion}). Gson·Jackson 으로 그대로 쓸 수 있다. */
    public Map<String, Object> toJson() { return ItemSupport.get().toJson(this); }

    /** {@link #toJson} 의 반대. */
    public static ItemStack fromJson(Map<String, Object> json) { return ItemSupport.get().fromJson(json); }
}
