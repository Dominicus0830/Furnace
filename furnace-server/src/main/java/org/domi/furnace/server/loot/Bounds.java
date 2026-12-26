// 바닐라 1.20.1 MinMaxBounds — 수 하나 또는 {min?, max?}. 정수 범위(Ints)는 소수를 버리고, 실수 범위(Doubles)는 그대로 읽는다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.advancements.critereon.MinMaxBounds")
public record Bounds(Double min, Double max) {

    public static final Bounds ANY = new Bounds(null, null);

    /** MinMaxBounds.Ints.fromJson. */
    public static Bounds ints(JsonElement e) { return parse(e, true); }

    /** MinMaxBounds.Doubles.fromJson. */
    public static Bounds doubles(JsonElement e) { return parse(e, false); }

    private static Bounds parse(JsonElement e, boolean ints) {
        if (LootJson.absent(e)) return ANY;
        if (isNumber(e)) {
            double v = number(e, "value", ints);
            return new Bounds(v, v);
        }
        JsonObject o = LootJson.object(e, "value");
        return new Bounds(o.has("min") ? number(o.get("min"), "min", ints) : null, o.has("max") ? number(o.get("max"), "max", ints) : null);
    }

    private static boolean isNumber(JsonElement e) { return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber(); }

    private static Double number(JsonElement e, String what, boolean ints) {
        if (!isNumber(e)) throw new LootParseException("Expected " + what + " to be " + (ints ? "a Int" : "a Double") + ", was " + e);
        return ints ? (double) e.getAsInt() : e.getAsDouble();
    }

    public boolean isAny() { return min == null && max == null; }

    public boolean matches(double v) { return !(min != null && min > v) && !(max != null && max < v); }

    /** matchesSqr: 경계를 제곱해 견준다. */
    public boolean matchesSqr(double sq) { return !(min != null && min * min > sq) && !(max != null && max * max < sq); }
}
