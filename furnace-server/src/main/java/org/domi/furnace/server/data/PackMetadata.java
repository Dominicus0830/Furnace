// pack.mcmeta(바닐라 PackMetadataSection·FeatureFlagsMetadataSection·ResourceFilterSection·OverlayMetadataSection).
package org.domi.furnace.server.data;

import com.google.gson.JsonArray;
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

public record PackMetadata(Text description, FormatRange formats, Set<String> features, List<FilterBlock> filter, List<Overlay> overlays) {

    /** 작은 번호가 생기기 전 마지막 데이터 팩 형식(바닐라 PackFormat.lastPreMinorVersion). */
    private static final int LAST_PRE_MINOR = 81;

    /** 팩 형식 번호 "큰.작은"(바닐라 PackFormat). */
    public record Format(int major, int minor) implements Comparable<Format> {
        /** 정수 하나 또는 [큰] · [큰, 작은]. 작은 번호가 없으면 {@code defaultMinor}. */
        static Format parse(JsonElement e, int defaultMinor) {
            if (e.isJsonPrimitive()) return new Format(nonNegative(e), defaultMinor);
            JsonArray a = e.getAsJsonArray();
            if (a.isEmpty() || a.size() > 256) throw new IllegalArgumentException("a pack format list must have 1 to 256 values");
            for (JsonElement v : a) nonNegative(v);
            return new Format(a.get(0).getAsInt(), a.size() > 1 ? a.get(1).getAsInt() : defaultMinor);
        }

        private static int nonNegative(JsonElement e) {
            int v = e.getAsInt();
            if (v < 0) throw new IllegalArgumentException("Value must be non-negative: " + v);
            return v;
        }

        @Override public int compareTo(Format o) {
            int c = Integer.compare(major, o.major);
            return c != 0 ? c : Integer.compare(minor, o.minor);
        }

        @Override public String toString() { return minor == Integer.MAX_VALUE ? major + ".*" : major + "." + minor; }
    }

    /** 포함 범위 [min, max]. */
    public record FormatRange(Format min, Format max) {
        /** 형식 정보를 읽지 못한 팩(바닐라 PackMetadataSection.FALLBACK_TYPE). */
        static final FormatRange UNKNOWN = ofMajor(Integer.MAX_VALUE, Integer.MAX_VALUE);

        public boolean contains(Format v) { return v.compareTo(min) >= 0 && v.compareTo(max) <= 0; }

        /** 바닐라 PackFormat.of(major).minorRange — 작은 번호 전부. */
        static FormatRange ofMajor(int min, int max) { return new FormatRange(new Format(min, 0), new Format(max, 0)); }

        @Override public String toString() { return "[" + min + ", " + max + "]"; }
    }

    /** 옛 범위 표기(정수 둘). */
    private record IntRange(int min, int max) {
        /** 정수 · [min, max] · {min_inclusive, max_inclusive}. */
        static IntRange parse(JsonElement e) {
            if (e.isJsonPrimitive()) { int v = e.getAsInt(); return new IntRange(v, v); }
            if (e.isJsonArray()) {
                JsonArray a = e.getAsJsonArray();
                if (a.size() != 2) throw new IllegalArgumentException("a format range array must have exactly two values");
                return of(a.get(0).getAsInt(), a.get(1).getAsInt());
            }
            JsonObject o = e.getAsJsonObject();
            return of(o.get("min_inclusive").getAsInt(), o.get("max_inclusive").getAsInt());
        }

        static IntRange of(int min, int max) {
            if (min > max) throw new IllegalArgumentException("min_inclusive must be less than or equal to max_inclusive");
            return new IntRange(min, max);
        }

        @Override public String toString() { return "[" + min + ", " + max + "]"; }
    }

    /**
     * 팩·오버레이에 적힌 형식 정보 그대로(바닐라 PackFormat.IntermediaryFormat). 새 표기 min_format·max_format 과
     * 옛 표기 pack_format·supported_formats(오버레이는 formats)를 함께 읽어 서로 맞는지 본다.
     */
    private record Declared(Format min, Format max, Integer format, IntRange supported) {
        static Declared pack(JsonObject o) {
            return new Declared(min(o), max(o), o.has("pack_format") ? Integer.valueOf(o.get("pack_format").getAsInt()) : null,
                o.has("supported_formats") ? IntRange.parse(o.get("supported_formats")) : null);
        }

        static Declared overlay(JsonObject o) {
            IntRange formats = o.has("formats") ? IntRange.parse(o.get("formats")) : null;
            return new Declared(min(o), max(o), formats == null ? null : formats.min(), formats);
        }

        private static Format min(JsonObject o) { return o.has("min_format") ? Format.parse(o.get("min_format"), 0) : null; }

        private static Format max(JsonObject o) { return o.has("max_format") ? Format.parse(o.get("max_format"), Integer.MAX_VALUE) : null; }

        boolean empty() { return min == null && max == null && supported == null; }

        int effectiveMinMajor() {
            if (min != null) return supported == null ? min.major() : Math.min(min.major(), supported.min());
            return supported == null ? Integer.MAX_VALUE : supported.min();
        }

        FormatRange validate(boolean pack, boolean oldGamesToo, String what, String oldKey) {
            if ((min == null) != (max == null)) throw error(what + " missing field, must declare both min_format and max_format");
            if (oldGamesToo && supported == null) {
                throw error(what + " missing required field " + oldKey + ", must be present in all overlays for any overlays to work across game versions");
            }
            if (min != null) return validateNew(pack, oldGamesToo, what, oldKey);
            if (supported != null) return validateOld(pack, what, oldKey);
            if (pack && format != null) {
                if (format > LAST_PRE_MINOR) throw missingNew(what);
                return FormatRange.ofMajor(format, format);
            }
            throw error(what + " could not be parsed, missing format version information");
        }

        private FormatRange validateNew(boolean pack, boolean oldGamesToo, String what, String oldKey) {
            int lo = min.major(), hi = max.major();
            if (min.compareTo(max) > 0) throw error(what + " min_format (" + min + ") is greater than max_format (" + max + ")");
            if (lo > LAST_PRE_MINOR && !oldGamesToo) {
                if (supported != null) {
                    throw error(what + " key " + oldKey + " is deprecated starting from pack format " + (LAST_PRE_MINOR + 1)
                        + ". Remove " + oldKey + " from your pack.mcmeta.");
                }
                if (pack && format != null) checkMain(lo, hi);
            } else {
                if (supported == null) {
                    throw error(what + " declares support for format " + lo + ", but game versions supporting formats 17 to " + LAST_PRE_MINOR
                        + " require a " + oldKey + " field. Add \"" + oldKey + "\": [" + lo + ", " + LAST_PRE_MINOR
                        + "] or require a version greater or equal to " + (LAST_PRE_MINOR + 1) + ".0.");
                }
                if (supported.min() != lo) {
                    throw error(what + " version declaration mismatch between " + oldKey + " (from " + supported.min() + ") and min_format (" + min + ")");
                }
                if (supported.max() != hi && supported.max() != LAST_PRE_MINOR) {
                    throw error(what + " version declaration mismatch between " + oldKey + " (up to " + supported.max() + ") and max_format (" + max + ")");
                }
                if (pack) requireMain(what, lo, hi);
            }
            return new FormatRange(min, max);
        }

        private FormatRange validateOld(boolean pack, String what, String oldKey) {
            if (supported.max() > LAST_PRE_MINOR) throw missingNew(what);
            if (pack) requireMain(what, supported.min(), supported.max());
            return FormatRange.ofMajor(supported.min(), supported.max());
        }

        private void requireMain(String what, int lo, int hi) {
            if (format == null) {
                throw error(what + " declares support for formats up to " + LAST_PRE_MINOR + ", but game versions supporting formats 17 to "
                    + LAST_PRE_MINOR + " require a pack_format field. Add \"pack_format\": " + lo + " or require a version greater or equal to "
                    + (LAST_PRE_MINOR + 1) + ".0.");
            }
            checkMain(lo, hi);
        }

        private void checkMain(int lo, int hi) {
            if (format < lo || format > hi) {
                throw error("Pack declared support for versions " + lo + " to " + hi + " but declared main format is " + format);
            }
            if (format < 15) {
                throw error("Multi-version packs cannot support minimum version of less than 15, since this will leave versions in range unable to load pack.");
            }
        }

        private static IllegalArgumentException missingNew(String what) {
            return error(what + " declares support for version newer than " + LAST_PRE_MINOR
                + ", but is missing mandatory fields min_format and max_format");
        }

        private static IllegalArgumentException error(String message) { return new IllegalArgumentException(message); }
    }

    /** filter.block 한 줄 — namespace·path 정규식(없으면 모두). 바닐라처럼 find(부분 일치)로 본다. */
    public record FilterBlock(Predicate<String> namespace, Predicate<String> path) {}

    public record Overlay(FormatRange formats, String directory) {}

    private static final Pattern OVERLAY_DIR = Pattern.compile("[-_a-zA-Z0-9.]+");

    /** 메타데이터 없음(pack 섹션 없음)이면 null. */
    public static PackMetadata read(String id, PackResources.IoSupplier<InputStream> in, org.slf4j.Logger log) throws IOException {
        if (in == null) return null;
        JsonObject root;
        try (InputStream s = in.get()) {
            root = JsonParser.parseReader(new InputStreamReader(s, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        return parse(id, root, log);
    }

    public static PackMetadata parse(String id, JsonObject root, org.slf4j.Logger log) {
        if (!root.has("pack")) return null;
        JsonObject pack = root.getAsJsonObject("pack");
        Text description = JsonTextSerializer.json().deserialize(pack.get("description").toString());
        FormatRange formats;
        try {
            formats = Declared.pack(pack).validate(true, false, "Pack", "supported_formats");
        } catch (RuntimeException e) {
            // 바닐라: 형식 정보가 틀리면 알리고 설명만 읽는다(호환 여부는 "모름")
            log.error("Couldn't load {} {} metadata: {}", id, "pack", e.getMessage());
            formats = FormatRange.UNKNOWN;
        }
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
        List<Overlay> overlays = List.of();
        if (root.has("overlays")) {
            try {
                overlays = overlays(root.getAsJsonObject("overlays").getAsJsonArray("entries"), log);
            } catch (RuntimeException e) {
                log.error("Couldn't load {} {} metadata: {}", id, "overlays", e.getMessage());
            }
        }
        return new PackMetadata(description, formats, features, List.copyOf(filter), overlays);
    }

    /** 바닐라 PackFormat.validateHolderList — 형식을 하나도 안 적은 줄은 건너뛰고, 하나라도 틀리면 오버레이 전체를 버린다. */
    private static List<Overlay> overlays(JsonArray entries, org.slf4j.Logger log) {
        List<Declared> declared = new ArrayList<>();
        List<String> dirs = new ArrayList<>();
        int lowest = Integer.MAX_VALUE;
        for (JsonElement e : entries) {
            JsonObject o = e.getAsJsonObject();
            String dir = o.get("directory").getAsString();
            if (!OVERLAY_DIR.matcher(dir).matches()) throw new IllegalArgumentException(dir + " is not accepted directory name");
            Declared d = Declared.overlay(o);
            lowest = Math.min(lowest, d.effectiveMinMajor());
            declared.add(d);
            dirs.add(dir);
        }
        List<Overlay> out = new ArrayList<>();
        for (int i = 0; i < declared.size(); i++) {
            Declared d = declared.get(i);
            if (d.empty()) {
                log.warn("Unknown or broken overlay entry {}", dirs.get(i));
                continue;
            }
            out.add(new Overlay(d.validate(false, lowest <= LAST_PRE_MINOR, "Overlay \"" + dirs.get(i) + "\"", "formats"), dirs.get(i)));
        }
        return List.copyOf(out);
    }

    private static Predicate<String> pattern(JsonObject o, String key) {
        return o.has(key) ? Pattern.compile(o.get(key).getAsString()).asPredicate() : s -> true;
    }

    /** 현재 형식에 맞는 오버레이 디렉터리(적힌 순서). */
    public List<String> activeOverlays(Format currentFormat) {
        List<String> out = new ArrayList<>();
        for (Overlay o : overlays) if (o.formats().contains(currentFormat)) out.add(o.directory());
        return out;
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
