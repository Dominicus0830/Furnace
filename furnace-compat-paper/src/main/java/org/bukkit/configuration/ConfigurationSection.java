package org.bukkit.configuration;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.serialization.ConfigurationSerializable;

/** 설정 트리의 한 구역. 경로는 '.' 로 이어 쓴다. */
public interface ConfigurationSection {

    Set<String> getKeys(boolean deep);

    Map<String, Object> getValues(boolean deep);

    boolean contains(String path);

    boolean contains(String path, boolean ignoreDefault);

    boolean isSet(String path);

    String getCurrentPath();

    String getName();

    Configuration getRoot();

    ConfigurationSection getParent();

    Object get(String path);

    Object get(String path, Object def);

    void set(String path, Object value);

    ConfigurationSection createSection(String path);

    ConfigurationSection createSection(String path, Map<?, ?> map);

    String getString(String path);

    String getString(String path, String def);

    boolean isString(String path);

    int getInt(String path);

    int getInt(String path, int def);

    boolean isInt(String path);

    boolean getBoolean(String path);

    boolean getBoolean(String path, boolean def);

    boolean isBoolean(String path);

    double getDouble(String path);

    double getDouble(String path, double def);

    boolean isDouble(String path);

    long getLong(String path);

    long getLong(String path, long def);

    boolean isLong(String path);

    List<?> getList(String path);

    List<?> getList(String path, List<?> def);

    boolean isList(String path);

    List<String> getStringList(String path);

    List<Integer> getIntegerList(String path);

    List<Byte> getByteList(String path);

    List<Short> getShortList(String path);

    List<Float> getFloatList(String path);

    List<Character> getCharacterList(String path);

    List<Boolean> getBooleanList(String path);

    List<Double> getDoubleList(String path);

    List<Long> getLongList(String path);

    List<Map<?, ?>> getMapList(String path);

    <T> T getObject(String path, Class<T> clazz);

    <T> T getObject(String path, Class<T> clazz, T def);

    /** 값을 ConfigurationSerializable 로 읽는다(저장된 {@code ==} 맵을 되읽은 것). 종류가 다르거나 없으면 null. */
    <T extends ConfigurationSerializable> T getSerializable(String path, Class<T> clazz);

    <T extends ConfigurationSerializable> T getSerializable(String path, Class<T> clazz, T def);

    org.bukkit.inventory.ItemStack getItemStack(String path);

    org.bukkit.inventory.ItemStack getItemStack(String path, org.bukkit.inventory.ItemStack def);

    boolean isItemStack(String path);

    org.bukkit.Location getLocation(String path);

    org.bukkit.Location getLocation(String path, org.bukkit.Location def);

    boolean isLocation(String path);

    org.bukkit.util.Vector getVector(String path);

    org.bukkit.util.Vector getVector(String path, org.bukkit.util.Vector def);

    boolean isVector(String path);

    org.bukkit.OfflinePlayer getOfflinePlayer(String path);

    org.bukkit.OfflinePlayer getOfflinePlayer(String path, org.bukkit.OfflinePlayer def);

    boolean isOfflinePlayer(String path);

    org.bukkit.Color getColor(String path);

    org.bukkit.Color getColor(String path, org.bukkit.Color def);

    boolean isColor(String path);

    /** ConfigurationSerializable 로 저장된 값은 구역이 아니라 객체다 — 그 경로는 null. */
    ConfigurationSection getConfigurationSection(String path);

    boolean isConfigurationSection(String path);

    ConfigurationSection getDefaultSection();

    void addDefault(String path, Object value);

    List<String> getComments(String path);

    List<String> getInlineComments(String path);

    void setComments(String path, List<String> comments);

    void setInlineComments(String path, List<String> comments);

    // Paper start - add rich message component support to configuration
    /**
     * Gets the requested MiniMessage formatted String as Component by path.
     * <p>
     * If the Component does not exist but a default value has been specified,
     * this will return the default value. If the Component does not exist and no
     * default value was specified, this will return null.
     *
     * @param path Path of the Component to get.
     * @return Requested Component.
     */
    default net.kyori.adventure.text.@Nullable Component getRichMessage(final @NotNull String path) {
        return this.getRichMessage(path, null);
    }

    /**
     * Gets the requested MiniMessage formatted String as Component by path.
     * <p>
     * If the Component does not exist but a default value has been specified,
     * this will return the default value. If the Component does not exist and no
     * default value was specified, this will return null.
     *
     * @param path Path of the Component to get.
     * @param fallback component that will be used as fallback
     * @return Requested Component.
     */
    @Contract("_, !null -> !null")
    default net.kyori.adventure.text.@Nullable Component getRichMessage(final @NotNull String path, final net.kyori.adventure.text.@Nullable Component fallback) {
        return this.getComponent(path, net.kyori.adventure.text.minimessage.MiniMessage.miniMessage(), fallback);
    }

    /**
     * Sets the specified path to the given value.
     * <p>
     * If value is null, the entry will be removed. Any existing entry will be
     * replaced, regardless of what the new value is.
     *
     * @param path Path of the object to set.
     * @param value New value to set the path to.
     */
    default void setRichMessage(final @NotNull String path, final net.kyori.adventure.text.@Nullable Component value) {
        this.setComponent(path, net.kyori.adventure.text.minimessage.MiniMessage.miniMessage(), value);
    }

    /**
     * Gets the requested formatted String as Component by path deserialized by the ComponentDecoder.
     * <p>
     * If the Component does not exist but a default value has been specified,
     * this will return the default value. If the Component does not exist and no
     * default value was specified, this will return null.
     *
     * @param path Path of the Component to get.
     * @param decoder ComponentDecoder instance used for deserialization
     * @return Requested Component.
     */
    default <C extends net.kyori.adventure.text.Component> @Nullable C getComponent(final @NotNull String path, final net.kyori.adventure.text.serializer.@NotNull ComponentDecoder<? super String, C> decoder) {
        return this.getComponent(path, decoder, null);
    }

    /**
     * Gets the requested formatted String as Component by path deserialized by the ComponentDecoder.
     * <p>
     * If the Component does not exist but a default value has been specified,
     * this will return the default value. If the Component does not exist and no
     * default value was specified, this will return null.
     *
     * @param path Path of the Component to get.
     * @param decoder ComponentDecoder instance used for deserialization
     * @param fallback component that will be used as fallback
     * @return Requested Component.
     */
    @Contract("_, _, !null -> !null")
    default <C extends net.kyori.adventure.text.Component> @Nullable C getComponent(final @NotNull String path, final net.kyori.adventure.text.serializer.@NotNull ComponentDecoder<? super String, C> decoder, final @Nullable C fallback) {
        java.util.Objects.requireNonNull(decoder, "decoder");
        final String value = this.getString(path);
        return decoder.deserializeOr(value, fallback);
    }

    /**
     * Sets the specified path to the given value.
     * <p>
     * If value is null, the entry will be removed. Any existing entry will be
     * replaced, regardless of what the new value is.
     *
     * @param path Path of the object to set.
     * @param encoder the encoder used to transform the value
     * @param value New value to set the path to.
     */
    default <C extends net.kyori.adventure.text.Component> void setComponent(final @NotNull String path, final net.kyori.adventure.text.serializer.@NotNull ComponentEncoder<C, String> encoder, final @Nullable C value) {
        java.util.Objects.requireNonNull(encoder, "encoder");
        this.set(path, encoder.serializeOrNull(value));
    }
}
