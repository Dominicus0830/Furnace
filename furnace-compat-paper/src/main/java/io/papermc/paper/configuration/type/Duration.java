package io.papermc.paper.configuration.type;

import java.util.Objects;
import java.util.regex.Pattern;

/** Paper 설정의 기간 값("10s"·"12h"·"2d" — Paper 1.21.1 {@code Duration} 몸통 그대로, 설정 직렬화기 없음). */
public final class Duration {
    private static final Pattern SPACE = Pattern.compile(" ");
    private static final Pattern NOT_NUMERIC = Pattern.compile("[^-\\d.]");

    private final long seconds;
    private final String value;

    private Duration(String value) {
        this.value = value;
        this.seconds = getSeconds(value);
    }

    public long seconds() { return seconds; }

    public long ticks() { return seconds * 20L; }

    public String value() { return value; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Duration d = (Duration) o;
        return seconds == d.seconds && value.equals(d.value);
    }

    @Override
    public int hashCode() { return Objects.hash(seconds, value); }

    @Override
    public String toString() { return "Duration{seconds=" + seconds + ", value='" + value + "'}"; }

    public static Duration of(String value) { return new Duration(value); }

    private static int getSeconds(String str) {
        str = SPACE.matcher(str).replaceAll("");
        char unit = str.charAt(str.length() - 1);
        str = NOT_NUMERIC.matcher(str).replaceAll("");
        double num;
        try {
            num = Double.parseDouble(str);
        } catch (Exception e) {
            num = 0.0;
        }
        switch (unit) {
            case 'd': num *= 86400.0; break;
            case 'h': num *= 3600.0; break;
            case 'm': num *= 60.0; break;
            default: break;   // 's' 와 그 밖: 초
        }
        return (int) num;
    }
}
