package org.domi.furnace.api.internal;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** furnace.yml {@code seeds.features} 읽기. 서버 생성기와 플러그인이 직접 돌리는 땅 만들기가 같은 값을 보게 한 곳에 둔다. */
public final class FeatureSeeds {
    private FeatureSeeds() {}

    /**
     * "이름=숫자,…" → configured feature 이름(이름 공간 포함)과 씨앗. -1 은 Paper 처럼 정하지 않은 것이다.
     *
     * @param invalid 읽지 못해 건너뛴 토막을 받는다
     */
    public static Map<String, Long> parse(String text, Consumer<String> invalid) {
        Map<String, Long> out = new HashMap<>();
        for (String part : text.split(",")) {
            if (part.isBlank()) continue;
            int eq = part.lastIndexOf('=');
            try {
                String name = part.substring(0, Math.max(eq, 0)).strip();
                if (name.isEmpty()) throw new NumberFormatException();
                long seed = Long.parseLong(part.substring(eq + 1).strip());
                if (seed != -1L) out.put(name.indexOf(':') < 0 ? "minecraft:" + name : name, seed);
            } catch (NumberFormatException bad) {
                invalid.accept(part.strip());
            }
        }
        return Map.copyOf(out);
    }
}
