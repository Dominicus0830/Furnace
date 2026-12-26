// pack.mcmeta(바닐라 1.20.1 PackMetadataSection·FeatureFlagsMetadataSection·ResourceFilterSection).
package org.domi.furnace.server.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;

public record PackMetadata(Text description, int packFormat, Set<String> features, List<FilterBlock> filter) {

    /** filter.block 한 줄 — namespace·path 정규식(없으면 모두). 바닐라처럼 find(부분 일치)로 본다. */
    public record FilterBlock(Predicate<String> namespace, Predicate<String> path) {}

    /** 메타데이터 없음(pack 섹션 없음)이면 null. */
    public static PackMetadata read(PackResources.IoSupplier<InputStream> in) throws IOException {
        if (in == null) return null;
        JsonObject root;
        try (InputStream s = in.get()) {
            root = JsonParser.parseReader(new InputStreamReader(s, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        return parse(root);
    }

    public static PackMetadata parse(JsonObject root) {
        if (!root.has("pack")) return null;
        JsonObject pack = root.getAsJsonObject("pack");
        Text description = JsonTextSerializer.json().deserialize(pack.get("description").toString());
        int format = pack.get("pack_format").getAsInt();
        Set<String> features = new LinkedHashSet<>();
        if (root.has("features")) {
            for (JsonElement f : root.getAsJsonObject("features").getAsJsonArray("enabled")) features.add(ResourceId.parse(f.getAsString()).toString());
        }
        List<FilterBlock> filter = new ArrayList<>();
        if (root.has("filter")) {
            for (JsonElement b : root.getAsJsonObject("filter").getAsJsonArray("block")) {
                JsonObject o = b.getAsJsonObject();
                filter.add(new FilterBlock(pattern(o, "namespace"), pattern(o, "path")));
            }
        }
        return new PackMetadata(description, format, features, List.copyOf(filter));
    }

    private static Predicate<String> pattern(JsonObject o, String key) {
        return o.has(key) ? Pattern.compile(o.get(key).getAsString()).asPredicate() : s -> true;
    }

    /** filter 의 namespace 규칙 중 하나라도 맞는가. */
    public boolean filtersNamespace(String ns) {
        for (FilterBlock b : filter) if (b.namespace().test(ns)) return true;
        return false;
    }

    /** filter 의 path 규칙 중 하나라도 맞는가. */
    public boolean filtersPath(String path) {
        for (FilterBlock b : filter) if (b.path().test(path)) return true;
        return false;
    }
}
