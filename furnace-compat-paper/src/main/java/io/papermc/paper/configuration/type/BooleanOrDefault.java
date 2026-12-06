package io.papermc.paper.configuration.type;

/** Paper 설정의 "참거짓 또는 기본값" 값(Paper 1.21.1 {@code BooleanOrDefault} 몸통 그대로, 설정 직렬화기 없음). */
public record BooleanOrDefault(Boolean value) {
    private static final String DEFAULT_VALUE = "default";
    public static final BooleanOrDefault USE_DEFAULT = new BooleanOrDefault(null);

    public boolean or(boolean fallback) { return value == null ? fallback : value; }
}
