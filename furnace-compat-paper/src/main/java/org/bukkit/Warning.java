package org.bukkit;

import com.google.common.collect.ImmutableMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Locale;
import java.util.Map;

/** Bukkit API: 지울 예정인 API 를 쓸 때 경고를 낼지(bukkit.yml settings.deprecated-verbose). Paper 1.21.1 과 같다(표만 Guava 없이). */
@Target({ElementType.CONSTRUCTOR, ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Warning {

    public enum WarningState {
        ON,
        OFF,
        DEFAULT;

        private static final Map<String, WarningState> values = Map.ofEntries(
                Map.entry("off", OFF), Map.entry("false", OFF), Map.entry("f", OFF), Map.entry("no", OFF), Map.entry("n", OFF),
                Map.entry("on", ON), Map.entry("true", ON), Map.entry("t", ON), Map.entry("yes", ON), Map.entry("y", ON),
                Map.entry("", DEFAULT), Map.entry("d", DEFAULT), Map.entry("default", DEFAULT));

        public boolean printFor(Warning warning) {
            if (Boolean.getBoolean("paper.alwaysPrintWarningState")) return true; // Paper
            if (this == DEFAULT) {
                return warning == null || warning.value();
            }
            return this == ON;
        }

        /**
         * This method returns the corresponding warning state for the given
         * string value.
         *
         * @param value The string value to check
         * @return {@link #DEFAULT} if not found, or the respective
         *     WarningState
         */
        @NotNull
        public static WarningState value(@Nullable final String value) {
            if (value == null) {
                return DEFAULT;
            }
            WarningState state = values.get(value.toLowerCase());
            if (state == null) {
                return DEFAULT;
            }
            return state;
        }
    }

    boolean value() default false;

    String reason() default "";
}
