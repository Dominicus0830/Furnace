package net.minecraft.network.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.util.FormattedCharSequence;

/**
 * 채팅 글(Mojang 이름 shim, H7b, 등급 B). 값은 Furnace {@link org.domi.furnace.api.text.Text} 와 같은 모양(내용·스타일·자식)이고,
 * 만들기({@code literal}·{@code translatable}·{@code empty}·{@code keybind})·{@code getString}(서버 언어 en_us 로 번역한 평문)·JSON
 * 직렬화({@link Serializer})를 바닐라 이름으로 준다. 바닐라처럼 brigadier {@code Message}·{@link FormattedText}·{@code Iterable<Component>} 를 구현한다
 * ({@code Message} 는 호환 jar 에 늘 실린다 — brigadier 를 안 붙인 서버에서도 올라간다, user-todo component-brigadier-message B).
 * 내용({@link #getContents})·방문(visit)·평탄화(toFlatList·stream·iterator)는 바닐라(Paper 1.21.1) 바이트코드의 규칙을 따른다.
 */
public interface Component extends com.mojang.brigadier.Message, FormattedText, Iterable<Component> {

    Style getStyle();

    ComponentContents getContents();

    List<Component> getSiblings();

    FormattedCharSequence getVisualOrderText();

    /** 서버 언어(en_us)로 번역한 평문(바닐라 getString). */
    @Override
    default String getString() { return FormattedText.super.getString(); }

    /** 처음 n 글자(바닐라 getString(int)). */
    default String getString(int maxLength) {
        StringBuilder sb = new StringBuilder();
        visit(s -> {
            int remaining = maxLength - sb.length();
            if (remaining <= 0) return STOP_ITERATION;
            sb.append(s.length() <= remaining ? s : s.substring(0, remaining));
            return Optional.empty();
        });
        return sb.toString();
    }

    /** 내용이 글자 그대로이고 자식·스타일이 없으면 그 글자, 아니면 null. */
    default String tryCollapseToString() {
        if (getContents() instanceof net.minecraft.network.chat.contents.LiteralContents p && getSiblings().isEmpty() && getStyle().isEmpty()) return p.text();
        return null;
    }

    /** 내용만(스타일·자식 없이) 사본. */
    default MutableComponent plainCopy() { return MutableComponent.create(getContents()); }

    /** 같은 내용·스타일·자식 사본(자식은 같은 객체를 공유 — 바닐라와 같다). */
    default MutableComponent copy() { return new MutableComponent(getContents(), new ArrayList<>(getSiblings()), getStyle()); }

    @Override
    default <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style parent) {
        Style style = getStyle().applyTo(parent);
        Optional<T> r = getContents().visit(consumer, style);
        if (r.isPresent()) return r;
        for (Component sibling : getSiblings()) {
            r = sibling.visit(consumer, style);
            if (r.isPresent()) return r;
        }
        return Optional.empty();
    }

    @Override
    default <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) {
        Optional<T> r = getContents().visit(consumer);
        if (r.isPresent()) return r;
        for (Component sibling : getSiblings()) {
            r = sibling.visit(consumer);
            if (r.isPresent()) return r;
        }
        return Optional.empty();
    }

    default List<Component> toFlatList() { return toFlatList(Style.EMPTY); }

    default List<Component> toFlatList(Style rootStyle) {
        List<Component> out = new ArrayList<>();
        visit((style, text) -> {
            if (!text.isEmpty()) out.add(literal(text).withStyle(style));
            return Optional.empty();
        }, rootStyle);
        return out;
    }

    /** 이 글이 other 를 (스타일까지 같게) 품고 있는가. */
    default boolean contains(Component other) {
        if (equals(other)) return true;
        List<Component> mine = toFlatList();
        List<Component> theirs = other.toFlatList(getStyle());
        return Collections.indexOfSubList(mine, theirs) != -1;
    }

    default Stream<Component> stream() {
        return Stream.concat(Stream.of(this), getSiblings().stream().flatMap(Component::stream));
    }

    @Override
    default Iterator<Component> iterator() { return stream().iterator(); }

    static MutableComponent literal(String text) { return MutableComponent.create(new org.domi.furnace.api.text.Content.Literal(text)); }

    static MutableComponent empty() { return literal(""); }

    static Component nullToEmpty(String s) { return s != null ? literal(s) : CommonComponents.EMPTY; }

    static MutableComponent translatable(String key) { return translatable(key, new Object[0]); }

    static MutableComponent translatable(String key, Object... args) { return MutableComponent.translatable(key, null, args); }

    /** 바닐라: 수·참거짓·글·문자 덩어리가 아닌 인자는 글자로 바꿔 넣는다(인자 배열을 그 자리에서 고친다). */
    static MutableComponent translatableEscape(String key, Object... args) {
        for (int i = 0; i < args.length; i++) {
            Object o = args[i];
            if (!(o instanceof Number || o instanceof Boolean || o instanceof String || o instanceof Component)) args[i] = String.valueOf(o);
        }
        return translatable(key, args);
    }

    static MutableComponent translatableWithFallback(String key, String fallback) { return MutableComponent.translatable(key, fallback, new Object[0]); }

    static MutableComponent translatableWithFallback(String key, String fallback, Object... args) { return MutableComponent.translatable(key, fallback, args); }

    static MutableComponent keybind(String key) { return MutableComponent.create(new org.domi.furnace.api.text.Content.Keybind(key)); }

    /** 호환 모듈 전용: Furnace 글의 사본. */
    static MutableComponent fromFurnace(org.domi.furnace.api.text.Text t) { return MutableComponent.fromFurnace(t); }

    /** 호환 모듈 전용: 이 글의 Furnace 값. */
    static org.domi.furnace.api.text.Text furnace(Component c) { return MutableComponent.toFurnace(c); }

    /**
     * JSON 직렬화(바닐라 Component.Serializer, 1.21 서명 — 레지스트리 인자는 받기만 한다). 글 규칙은 Furnace
     * {@link org.domi.furnace.api.text.TextJson}(바닐라 ComponentSerialization 과 같은 모양).
     */
    class Serializer {

        public Serializer() {}

        public static String toJson(Component c) { return furnace(c).toJson(); }

        /** 바닐라 toStableJson: 키를 차례로 늘어놓은 JSON. */
        public static String toStableJson(Component c) { return net.minecraft.util.GsonHelper.toStableString(toJsonTree(c)); }

        public static com.google.gson.JsonElement toJsonTree(Component c) { return com.google.gson.JsonParser.parseString(toJson(c)); }

        /**
         * 1.20.1 은 엄격하게 읽는다: 따옴표 없는 낱말("plain")은 틀린 JSON 이고, 수·참거짓은 그 글자의 글이 된다. 첫 값 뒤에 남은 글자는 보지 않는다.
         * 빈 글·null·빈 배열은 null, 틀린 JSON 은 JsonParseException 계열이다.
         */
        public static MutableComponent fromJson(String json) { return read(json, false); }

        private static MutableComponent read(String json, boolean lenient) {
            if (json == null || json.isBlank()) return null;
            com.google.gson.stream.JsonReader reader = new com.google.gson.stream.JsonReader(new java.io.StringReader(json));
            reader.setLenient(lenient);
            return fromJson(com.google.gson.internal.Streams.parse(reader));
        }

        public static MutableComponent fromJsonLenient(String json) { return read(json, true); }

        public static MutableComponent fromJson(com.google.gson.JsonElement json) {
            if (json == null || json.isJsonNull() || json.isJsonArray() && json.getAsJsonArray().isEmpty()) return null;
            if (json.isJsonPrimitive()) return literal(json.getAsString());
            try {
                return fromFurnace(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json.toString()));
            } catch (IllegalArgumentException e) {   // 플러그인이 잡는 형(Gson)으로
                String message = String.valueOf(e.getMessage());
                throw message.startsWith("Expected ") || message.startsWith("Missing ") || message.startsWith("Invalid ") ? new com.google.gson.JsonSyntaxException(message) : new com.google.gson.JsonParseException(message);
            }
        }
    }
}
