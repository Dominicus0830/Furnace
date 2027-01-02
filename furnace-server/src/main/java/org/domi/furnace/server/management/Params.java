// 요청 인자 해석 — 바닐라가 쓰는 DataFixerUpper 코덱의 결과와 오류 문구를 그대로 낸다("Not a string: 5", "No key name in MapLike[…]" …).
// 오류가 여러 개면 DFU 처럼 뒤 필드·뒤 원소의 것부터 "; " 로 잇는다.
package org.domi.furnace.server.management;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

final class Params {

    /** 해석 실패. errors 는 응답에 적는 순서대로다. */
    static final class Bad extends RuntimeException {
        final List<String> errors;

        Bad(List<String> errors) {
            super(String.join("; ", errors), null, false, false);
            this.errors = errors;
        }

        Bad(String error) { this(List.of(error)); }
    }

    private Params() {}

    static String string(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) return e.getAsString();
        throw new Bad("Not a string: " + e);
    }

    static boolean bool(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) return e.getAsBoolean();
        throw new Bad("Not a boolean: " + e);
    }

    static int integer(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            try {
                return e.getAsNumber().intValue();
            } catch (NumberFormatException x) {
                throw new Bad("Not a number: " + e);
            }
        }
        throw new Bad("Not a number: " + e);
    }

    static UUID uuid(JsonElement e) {
        String s = string(e);
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException x) {
            throw new Bad("Invalid UUID " + s + ": " + x.getMessage());
        }
    }

    static Instant instant(JsonElement e) {
        String s = string(e);
        try {
            return Instant.from(DateTimeFormatter.ISO_INSTANT.parse(s));
        } catch (DateTimeParseException x) {
            throw new Bad(x.getMessage());
        }
    }

    /** 이름으로 고르는 값(난이도·게임 모드). */
    static <T> T named(JsonElement e, T[] values, Function<T, String> name) {
        String s = string(e);
        for (T v : values) if (name.apply(v).equals(s)) return v;
        throw new Bad("Unknown element name:" + s);
    }

    static <T> Function<JsonElement, List<T>> list(Function<JsonElement, T> element) {
        return e -> {
            if (!e.isJsonArray()) throw new Bad("Not a json array: " + e);
            JsonArray array = e.getAsJsonArray();
            List<T> out = new ArrayList<>(array.size());
            List<List<String>> errors = new ArrayList<>();
            for (JsonElement x : array) {
                try {
                    out.add(element.apply(x));
                } catch (Bad bad) {
                    errors.add(bad.errors);
                }
            }
            if (!errors.isEmpty()) throw new Bad(reversed(errors));
            return out;
        };
    }

    private static List<String> reversed(List<List<String>> groups) {
        List<String> out = new ArrayList<>();
        for (int i = groups.size() - 1; i >= 0; i--) out.addAll(groups.get(i));
        return out;
    }

    /** 객체의 필드들을 코덱에 적힌 순서로 읽고 {@link #check} 로 오류를 모아 던진다. */
    static final class Fields {
        private final JsonObject object;
        private final List<List<String>> errors = new ArrayList<>();

        Fields(JsonElement e) {
            if (!e.isJsonObject()) throw new Bad("Not a JSON object: " + e);
            this.object = e.getAsJsonObject();
        }

        private <T> T read(JsonElement value, Function<JsonElement, T> decoder) {
            try {
                return decoder.apply(value);
            } catch (Bad bad) {
                errors.add(bad.errors);
                return null;
            }
        }

        <T> T required(String name, Function<JsonElement, T> decoder) {
            JsonElement value = object.get(name);
            if (value == null) {
                errors.add(List.of("No key " + name + " in MapLike[" + object + "]"));
                return null;
            }
            return read(value, decoder);
        }

        <T> Optional<T> optional(String name, Function<JsonElement, T> decoder) {
            JsonElement value = object.get(name);
            return value == null ? Optional.empty() : Optional.ofNullable(read(value, decoder));
        }

        /** 틀려도 없는 것으로 치는 필드(lenientOptionalFieldOf). */
        <T> Optional<T> lenient(String name, Function<JsonElement, T> decoder) {
            JsonElement value = object.get(name);
            if (value == null) return Optional.empty();
            try {
                return Optional.of(decoder.apply(value));
            } catch (Bad ignored) {
                return Optional.empty();
            }
        }

        void check() {
            if (!errors.isEmpty()) throw new Bad(reversed(errors));
        }
    }
}
