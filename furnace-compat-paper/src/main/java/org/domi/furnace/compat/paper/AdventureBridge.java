package org.domi.furnace.compat.paper;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.domi.furnace.api.audience.Sound;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;

/**
 * Adventure 값 ↔ Furnace 값(Paper PaperAdventure 자리). 글은 JSON 을 거쳐 옮긴다 — 둘 다 바닐라 글 JSON 을 그대로 읽고 쓰므로 서식·클릭·번역 키가 그대로다.
 * 이 클래스는 Adventure 를 닿으므로 Adventure 묶음이 있을 때만 올라간다(Bukkit 플러그인이 있으면 서버가 늘 준비한다 — compatCore).
 */
public final class AdventureBridge {

    private AdventureBridge() {}

    /** PaperAdventure.asVanilla: null 이면 null. */
    public static Text text(Component c) {
        return c == null ? null : JsonTextSerializer.json().deserialize(GsonComponentSerializer.gson().serialize(c));
    }

    /** PaperAdventure.asVanillaNullToEmpty. */
    public static Text textOrEmpty(Component c) { return c == null ? Text.empty() : text(c); }

    /** PaperAdventure.asAdventure: null 이면 null. */
    public static Component component(Text t) {
        return t == null ? null : GsonComponentSerializer.gson().deserialize(t.toJson());
    }

    /** Adventure 소리 → Furnace 소리(이름·분류·크기·높낮이). 씨앗은 부르는 쪽이 따로 넘긴다. */
    public static Sound sound(net.kyori.adventure.sound.Sound s) {
        return Sound.sound(s.name().asString(), source(s.source()), s.volume(), s.pitch());
    }

    /** Furnace 소리 → Adventure 소리. null 이면 null. */
    public static net.kyori.adventure.sound.Sound sound(Sound s) {
        return s == null ? null : net.kyori.adventure.sound.Sound.sound(net.kyori.adventure.key.Key.key(s.key()),
                net.kyori.adventure.sound.Sound.Source.valueOf(s.source().name()), s.volume(), s.pitch());
    }

    /** Adventure 소리 분류 → Furnace 분류(이름이 같다 — 둘 다 바닐라 SoundSource). null 이면 null. */
    public static Sound.Source source(net.kyori.adventure.sound.Sound.Source s) {
        return s == null ? null : Sound.Source.valueOf(s.name());
    }

    /** Paper CraftPlayer.ticks: 밀리초를 50 으로 나눈 틱, null 이면 -1. */
    public static int ticks(java.time.Duration d) { return d == null ? -1 : (int) (d.toMillis() / 50L); }

    /**
     * PaperAdventure.asAdventure(DataComponentPatch): 붙은 컴포넌트는 값(JSON — NbtOps → JsonOps 변환처럼 수는 수, 묶음은 객체),
     * 지운 컴포넌트는 DataComponentValue.removed(). show_item 호버의 dataComponents 로 쓴다.
     */
    public static java.util.Map<net.kyori.adventure.key.Key, net.kyori.adventure.text.event.DataComponentValue> dataComponents(
            org.domi.furnace.api.item.ItemStack stack) {
        java.util.Map<net.kyori.adventure.key.Key, net.kyori.adventure.text.event.DataComponentValue> out = new java.util.LinkedHashMap<>();
        for (var e : stack.components().entrySet()) {
            out.put(net.kyori.adventure.key.Key.key(e.getKey()), net.kyori.adventure.text.serializer.gson.GsonDataComponentValue.gsonDataComponentValue(
                    json(org.domi.furnace.api.nbt.Snbt.parse(e.getValue()))));
        }
        for (String r : stack.removedComponents()) out.put(net.kyori.adventure.key.Key.key(r), net.kyori.adventure.text.event.DataComponentValue.removed());
        return out;
    }

    /** API NBT 값 → Gson 값. */
    static com.google.gson.JsonElement json(Object v) {
        return switch (v) {
            case org.domi.furnace.api.nbt.NbtCompound c -> {
                var o = new com.google.gson.JsonObject();
                for (var e : c.entries()) o.add(e.getKey(), json(e.getValue()));
                yield o;
            }
            case org.domi.furnace.api.nbt.NbtList l -> {
                var a = new com.google.gson.JsonArray();
                for (Object x : l.values()) a.add(json(x));
                yield a;
            }
            case byte[] b -> {
                var a = new com.google.gson.JsonArray();
                for (byte x : b) a.add(x);
                yield a;
            }
            case int[] b -> {
                var a = new com.google.gson.JsonArray();
                for (int x : b) a.add(x);
                yield a;
            }
            case long[] b -> {
                var a = new com.google.gson.JsonArray();
                for (long x : b) a.add(x);
                yield a;
            }
            case String str -> new com.google.gson.JsonPrimitive(str);
            case Number n -> new com.google.gson.JsonPrimitive(n);
            default -> throw new IllegalArgumentException("not an NBT value: " + v);
        };
    }
}
