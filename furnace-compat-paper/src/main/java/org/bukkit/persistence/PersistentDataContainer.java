package org.bukkit.persistence;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import org.bukkit.NamespacedKey;

/** 키-값 영속 데이터. 키는 네임스페이스 키, 값은 {@link PersistentDataType} 이 정한 종류. */
public interface PersistentDataContainer extends io.papermc.paper.persistence.PersistentDataContainerView, PersistentDataAdapterContext {



    <P, C> boolean has(NamespacedKey key, PersistentDataType<P, C> type);

    /** 종류와 상관없이 그 키가 있는가. */
    boolean has(NamespacedKey key);

    /** 없으면 null. 있는데 종류가 다르면 IllegalArgumentException. */
    <P, C> C get(NamespacedKey key, PersistentDataType<P, C> type);

    <P, C> C getOrDefault(NamespacedKey key, PersistentDataType<P, C> type, C defaultValue);

    Set<NamespacedKey> getKeys();

    void remove(NamespacedKey key);

    boolean isEmpty();

    /** 이 컨테이너의 내용을 다른 컨테이너로 복사한다(replace 가 거짓이면 이미 있는 키는 남긴다). */
    void copyTo(PersistentDataContainer other, boolean replace);

    PersistentDataAdapterContext getAdapterContext();

    /** {@link #serializeToBytes()} 로 낸 바이트를 읽어 넣는다. clear 가 참이면 먼저 비운다(기본). 모르는 꼴이면 IOException. */
    void readFromBytes(byte[] bytes, boolean clear) throws java.io.IOException;

    default void readFromBytes(byte[] bytes) throws java.io.IOException { readFromBytes(bytes, true); }

    @Override
    default PersistentDataContainer newPersistentDataContainer() { return getAdapterContext().newPersistentDataContainer(); }

    /**
     * Stores a metadata value on the {@link PersistentDataHolder} instance.
     * <p>
     * This API cannot be used to manipulate minecraft data, as the values will
     * be stored using your namespace. This method will override any existing
     * value the {@link PersistentDataHolder} may have stored under the provided
     * key.
     *
     * @param key the key this value will be stored under
     * @param type the type this tag uses
     * @param value the value stored in the tag
     * @param <T> the generic java type of the tag value
     * @param <Z> the generic type of the object to store
     *
     * @throws NullPointerException if the key is null
     * @throws NullPointerException if the type is null
     * @throws NullPointerException if the value is null. Removing a tag should
     * be done using {@link #remove(NamespacedKey)}
     * @throws IllegalArgumentException if no suitable adapter will be found for
     * the {@link PersistentDataType#getPrimitiveType()}
     */
    <T, Z> void set(@NotNull NamespacedKey key, @NotNull PersistentDataType<T, Z> type, @NotNull Z value);

    /**
     * Returns the metadata value that is stored on the
     * {@link PersistentDataHolder} instance. If the value does not exist in the
     * container, the default value provided is returned.
     *
     * @param key the key to look up in the custom tag map
     * @param type the type the value must have and will be casted to
     * @param defaultValue the default value to return if no value was found for
     * the provided key
     * @param <T> the generic type of the stored primitive
     * @param <Z> the generic type of the eventually created complex object
     *
     * @return the value or the default value if no value was mapped under the
     * given value
     *
     * @throws NullPointerException if the key to look up is null
     * @throws NullPointerException if the type to cast the found object to is
     * null
     * @throws IllegalArgumentException if the value exists under the given key,
     * but cannot be access using the given type
     * @throws IllegalArgumentException if no suitable adapter will be found for
     * the {@link PersistentDataType#getPrimitiveType()}
     */
    @NotNull
    <T, Z> Z getOrDefault(@NotNull NamespacedKey key, @NotNull PersistentDataType<T, Z> type, @NotNull Z defaultValue);

    /**
     * Serialize this {@link PersistentDataContainer} instance to a
     * byte array.
     *
     * @return a binary representation of this container
     * @throws java.io.IOException if we fail to write this container to a byte array
     */
    byte @NotNull [] serializeToBytes() throws java.io.IOException;
}
