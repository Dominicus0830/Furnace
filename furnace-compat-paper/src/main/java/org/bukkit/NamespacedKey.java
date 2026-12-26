package org.bukkit;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.google.common.base.Preconditions;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.plugin.Plugin;

/** 네임스페이스:키 한 쌍(Paper 1.21.1 NamespacedKey — Adventure Key 이며, 같은 검사·메시지·fromString 규칙). */
public final class NamespacedKey implements net.kyori.adventure.key.Key, com.destroystokyo.paper.Namespaced {

    public static final String MINECRAFT = "minecraft";
    public static final String BUKKIT = "bukkit";

    private final String namespace;
    private final String key;

    private static boolean isValidNamespaceChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '-';
    }

    private static boolean isValidKeyChar(char c) { return isValidNamespaceChar(c) || c == '/'; }

    private static boolean isValidNamespace(String namespace) {
        int len = namespace.length();
        if (len == 0) return false;
        for (int i = 0; i < len; i++) if (!isValidNamespaceChar(namespace.charAt(i))) return false;
        return true;
    }

    private static boolean isValidKey(String key) {
        int len = key.length();
        if (len == 0) return false;
        for (int i = 0; i < len; i++) if (!isValidKeyChar(key.charAt(i))) return false;
        return true;
    }

    /**
     * Create a key in a specific namespace.
     * <p>
     * For most plugin related code, you should prefer using the
     * {@link NamespacedKey#NamespacedKey(Plugin, String)} constructor.
     *
     * @param namespace namespace
     * @param key key
     * @see #NamespacedKey(Plugin, String)
     */
    public NamespacedKey(@NotNull String namespace, @NotNull String key) {
        Preconditions.checkArgument(namespace != null && isValidNamespace(namespace), "Invalid namespace. Must be [a-z0-9._-]: %s", namespace);
        Preconditions.checkArgument(key != null && isValidKey(key), "Invalid key. Must be [a-z0-9/._-]: %s", key);

        this.namespace = namespace;
        this.key = key;

        String string = toString();
        Preconditions.checkArgument(string.length() < 256, "NamespacedKey must be less than 256 characters", string);
    }

    /**
     * Create a key in the plugin's namespace.
     * <p>
     * Namespaces may only contain lowercase alphanumeric characters, periods,
     * underscores, and hyphens.
     * <p>
     * Keys may only contain lowercase alphanumeric characters, periods,
     * underscores, hyphens, and forward slashes.
     *
     * @param plugin the plugin to use for the namespace
     * @param key the key to create
     */
    public NamespacedKey(@NotNull Plugin plugin, @NotNull String key) {
        Preconditions.checkArgument(plugin != null, "Plugin cannot be null");
        Preconditions.checkArgument(key != null, "Key cannot be null");

        this.namespace = plugin.getName().toLowerCase(Locale.ROOT);
        this.key = key.toLowerCase(Locale.ROOT);

        // Check validity after normalization
        Preconditions.checkArgument(isValidNamespace(this.namespace), "Invalid namespace. Must be [a-z0-9._-]: %s", this.namespace);
        Preconditions.checkArgument(isValidKey(this.key), "Invalid key. Must be [a-z0-9/._-]: %s", this.key);

        String string = toString();
        Preconditions.checkArgument(string.length() < 256, "NamespacedKey must be less than 256 characters (%s)", string);
    }

    public String getNamespace() { return namespace; }

    public String getKey() { return key; }

    @Override
    public int hashCode() {
        int result = namespace.hashCode();
        result = 31 * result + key.hashCode();
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) return false;
        if (!(obj instanceof net.kyori.adventure.key.Key other)) return false;
        return namespace.equals(other.namespace()) && key.equals(other.value());
    }

    @Override
    public String toString() { return namespace + ":" + key; }

    /** "bukkit" 네임스페이스의 무작위 UUID 키. */
    public static NamespacedKey randomKey() { return new NamespacedKey(BUKKIT, UUID.randomUUID().toString()); }

    public static NamespacedKey minecraft(String key) { return new NamespacedKey(MINECRAFT, key); }

    /** Paper fromString: "ns:key" 또는 "key"(기본 네임스페이스 = 플러그인 또는 minecraft). 대소문자는 그대로 검사하고, 잘못되면 null. */
    public static NamespacedKey fromString(String string, Plugin defaultNamespace) {
        Preconditions.checkArgument(string != null, "Input string must not be null");
        if (string.isEmpty() || string.length() > Short.MAX_VALUE) return null;
        String[] components = string.split(":", 3);
        if (components.length > 2) return null;
        String key = components.length == 2 ? components[1] : "";
        if (components.length == 1) {
            String value = components[0];
            if (value.isEmpty() || !isValidKey(value)) return null;
            return defaultNamespace != null ? new NamespacedKey(defaultNamespace, value) : minecraft(value);
        } else if (components.length == 2 && !isValidKey(key)) {
            return null;
        }
        String namespace = components[0];
        if (namespace.isEmpty()) return defaultNamespace != null ? new NamespacedKey(defaultNamespace, key) : minecraft(key);
        if (!isValidNamespace(namespace)) return null;
        return new NamespacedKey(namespace, key);
    }

    public static NamespacedKey fromString(String key) { return fromString(key, null); }

    @Override
    public String namespace() { return getNamespace(); }

    @Override
    public String value() { return getKey(); }

    @Override
    public String asString() { return namespace + ':' + key; }
}
