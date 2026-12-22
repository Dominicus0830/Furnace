package org.bukkit;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** {@code Material.data}(플러그인이 직접 읽는 공개 필드) 값. 표는 material-data.txt. */
final class MaterialDataClasses {
    private static final Map<String, Class<?>> TABLE = load();

    private MaterialDataClasses() {}

    static Class<?> of(String name) { return TABLE.getOrDefault(name, org.bukkit.material.MaterialData.class); }

    private static Map<String, Class<?>> load() {
        Map<String, Class<?>> out = new HashMap<>();
        Map<String, Class<?>> types = new HashMap<>();
        try (InputStream in = MaterialDataClasses.class.getResourceAsStream("material-data.txt");
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                int sp = line.indexOf(' ');
                out.put(line.substring(0, sp), types.computeIfAbsent(line.substring(sp + 1), MaterialDataClasses::type));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    private static Class<?> type(String simple) {
        try {
            return Class.forName("org.bukkit.block.data." + simple, false, MaterialDataClasses.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
