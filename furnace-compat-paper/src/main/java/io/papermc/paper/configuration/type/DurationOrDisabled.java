package io.papermc.paper.configuration.type;

import java.util.Optional;

/** Paper 설정의 "기간 또는 끔" 값(Paper 1.21.1 {@code DurationOrDisabled} 몸통 그대로, 설정 직렬화기 없음). */
public final class DurationOrDisabled {
    private static final String DISABLE_VALUE = "disabled";
    public static final DurationOrDisabled USE_DISABLED = new DurationOrDisabled(Optional.empty());

    private Optional<Duration> value;

    public DurationOrDisabled(Optional<Duration> value) { this.value = value; }

    public Optional<Duration> value() { return value; }

    public void value(Optional<Duration> value) { this.value = value; }

    public Duration or(Duration fallback) { return value.orElse(fallback); }
}
