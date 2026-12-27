package net.minecraft.network.chat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 글에 마우스를 올렸을 때 보여 주는 것(Mojang 이름 shim, 불변). 글(SHOW_TEXT)·아이템(SHOW_ITEM)·엔티티(SHOW_ENTITY)를 Furnace 호버 이벤트로 옮긴다.
 */
class HoverEvent {

    static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(HoverEvent.class);
    private final Action<?> action;
    private final Object value;

    public <T> HoverEvent(Action<T> action, T value) {
        this.action = Objects.requireNonNull(action, "action");
        this.value = Objects.requireNonNull(value, "value");
    }

    public Action<?> getAction() { return action; }

    /** 종류가 다르면 null(바닐라). */
    @SuppressWarnings("unchecked")
    public <T> T getValue(Action<T> other) { return action == other ? (T) value : null; }

    /** 서버 글의 호버로. */
    org.domi.furnace.api.text.HoverEvent furnace() { return action.toFurnace(value); }

    /** 서버 글의 호버에서. */
    static HoverEvent fromFurnace(org.domi.furnace.api.text.HoverEvent e) {
        if (e == null) return null;
        return switch (e) {
            case org.domi.furnace.api.text.HoverEvent.ShowText t -> new HoverEvent(Action.SHOW_TEXT, Component.fromFurnace(t.text()));
            case org.domi.furnace.api.text.HoverEvent.ShowItem i -> new HoverEvent(Action.SHOW_ITEM, new ItemStackInfo(i));
            case org.domi.furnace.api.text.HoverEvent.ShowEntity en -> new HoverEvent(Action.SHOW_ENTITY, new EntityTooltipInfo(en));
        };
    }

    /** 바닐라 JSON 꼴({@code action} 과 새 {@code contents}, 없으면 옛 {@code value}). */
    public static HoverEvent deserialize(JsonObject json) {
        JsonElement name = json.get("action");
        if (name == null) return null;
        Action<?> action = Action.getByName(name.getAsString());
        if (action == null) return null;
        JsonElement contents = json.get("contents");
        if (contents != null) return action.deserialize(contents);
        Component legacy = Component.Serializer.fromJson(json.get("value"));
        return legacy == null ? null : action.deserializeFromLegacy(legacy);
    }

    public JsonObject serialize() {
        JsonObject o = new JsonObject();
        o.addProperty("action", action.getName());
        o.add("contents", action.serializeArg(value));
        return o;
    }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof HoverEvent h && action.equals(h.action) && value.equals(h.value); }

    @Override
    public String toString() { return "HoverEvent{action=" + action + ", value='" + value + "'}"; }

    @Override
    public int hashCode() { return 31 * action.hashCode() + value.hashCode(); }

    /** 호버 종류: 값을 JSON 으로 읽고 쓰는 함수와 옛 글 꼴을 읽는 함수를 함께 가진다. */
    public static class Action<T> {
        public static final Action<Component> SHOW_TEXT =
                new Action<>("show_text", true, Component.Serializer::fromJson, Component.Serializer::toJsonTree, Function.identity());
        public static final Action<ItemStackInfo> SHOW_ITEM = new Action<>("show_item", true, ItemStackInfo::create, ItemStackInfo::serialize, ItemStackInfo::create);
        public static final Action<EntityTooltipInfo> SHOW_ENTITY =
                new Action<>("show_entity", true, EntityTooltipInfo::create, EntityTooltipInfo::serialize, EntityTooltipInfo::create);

        private final String name;
        private final boolean allowFromServer;
        private final Function<JsonElement, T> argDeserializer;
        private final Function<T, JsonElement> argSerializer;
        private final Function<Component, T> legacyArgDeserializer;

        public Action(String name, boolean allowFromServer, Function<JsonElement, T> argDeserializer, Function<T, JsonElement> argSerializer,
                      Function<Component, T> legacyArgDeserializer) {
            this.name = name;
            this.allowFromServer = allowFromServer;
            this.argDeserializer = argDeserializer;
            this.argSerializer = argSerializer;
            this.legacyArgDeserializer = legacyArgDeserializer;
        }

        public boolean isAllowedFromServer() { return allowFromServer; }

        public String getName() { return name; }

        public static Action<?> getByName(String name) {
            return switch (name) {
                case "show_text" -> SHOW_TEXT;
                case "show_item" -> SHOW_ITEM;
                case "show_entity" -> SHOW_ENTITY;
                default -> null;
            };
        }

        @SuppressWarnings("unchecked")
        T cast(Object o) { return (T) o; }

        public HoverEvent deserialize(JsonElement contents) {
            T v = argDeserializer.apply(contents);
            return v == null ? null : new HoverEvent(this, v);
        }

        public HoverEvent deserializeFromLegacy(Component value) {
            T v = legacyArgDeserializer.apply(value);
            return v == null ? null : new HoverEvent(this, v);
        }

        public JsonElement serializeArg(Object value) { return argSerializer.apply(cast(value)); }

        @Override
        public String toString() { return "<action " + name + ">"; }

        private org.domi.furnace.api.text.HoverEvent toFurnace(Object value) {
            if (this == SHOW_TEXT) return org.domi.furnace.api.text.HoverEvent.showText(Component.furnace((Component) value));
            if (this == SHOW_ITEM) return ((ItemStackInfo) value).furnace();
            if (this == SHOW_ENTITY) return ((EntityTooltipInfo) value).furnace();
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("HoverEvent.Action " + name, "the client only knows show_text, show_item and show_entity");
        }
    }

    /** 보여 줄 아이템(종류·개수·저장 태그). */
    public static class ItemStackInfo {
        private final Item item;
        private final int count;
        private final CompoundTag tag;
        private ItemStack itemStack;

        ItemStackInfo(Item item, int count, CompoundTag tag) {
            this.item = item;
            this.count = count;
            this.tag = tag;
        }

        public ItemStackInfo(ItemStack stack) { this(stack.getItem(), stack.getCount(), stack.getTag() == null ? null : stack.getTag().copy()); }

        ItemStackInfo(org.domi.furnace.api.text.HoverEvent.ShowItem i) { this(itemOf(i.item()), i.count(), i.tag() == null ? null : parse(i.tag())); }

        private static Item itemOf(String id) { return BuiltInRegistries.ITEM.get(new ResourceLocation(id)); }

        private static CompoundTag parse(String snbt) {
            try {
                return TagParser.parseTag(snbt);
            } catch (Exception e) {   // 읽기 오류(CommandSyntaxException). 형 이름을 적으면 Brigadier 없는 서버에서 이 클래스가 안 올라간다
                if (e instanceof RuntimeException r && !(e instanceof org.domi.furnace.compat.nms.UnsupportedNmsCall)) throw r;
                LOGGER.warn("Failed to parse tag: {}", snbt, e);
                return null;
            }
        }

        public ItemStack getItemStack() {
            if (itemStack == null) {
                itemStack = new ItemStack(item, count);
                if (tag != null) itemStack.setTag(tag);
            }
            return itemStack;
        }

        private static ItemStackInfo create(JsonElement json) {
            if (json.isJsonPrimitive()) return new ItemStackInfo(itemOf(json.getAsString()), 1, null);
            JsonObject o = json.getAsJsonObject();
            if (!o.has("id")) throw new com.google.gson.JsonSyntaxException("Missing id, expected to find a string");
            int count = o.has("count") ? o.get("count").getAsInt() : 1;
            return new ItemStackInfo(itemOf(o.get("id").getAsString()), count, o.has("tag") ? parse(o.get("tag").getAsString()) : null);
        }

        private static ItemStackInfo create(Component text) {
            CompoundTag t = parse(text.getString());
            return t == null ? null : new ItemStackInfo(ItemStack.of(t));
        }

        private JsonElement serialize() {
            JsonObject o = new JsonObject();
            o.addProperty("id", BuiltInRegistries.ITEM.getKey(item).toString());
            if (count != 1) o.addProperty("count", count);
            if (tag != null) o.addProperty("tag", tag.toString());
            return o;
        }

        org.domi.furnace.api.text.HoverEvent furnace() {
            return new org.domi.furnace.api.text.HoverEvent.ShowItem(BuiltInRegistries.ITEM.getKey(item).toString(), count, tag == null ? null : tag.toString());
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            return o != null && getClass() == o.getClass() && o instanceof ItemStackInfo i && count == i.count && item.equals(i.item) && Objects.equals(tag, i.tag);
        }

        @Override
        public int hashCode() { return 31 * (31 * item.hashCode() + count) + (tag != null ? tag.hashCode() : 0); }
    }

    /** 보여 줄 엔티티(종류·UUID·이름). */
    public static class EntityTooltipInfo {
        public final EntityType<?> type;
        public final UUID id;
        public final Component name;
        /** 바닐라 getTooltipLines(Paper 몸통)가 처음 부를 때 채운다. */
        private List<Component> linesCache;

        public EntityTooltipInfo(EntityType<?> type, UUID id, Component name) {
            this.type = type;
            this.id = id;
            this.name = name;
        }

        EntityTooltipInfo(org.domi.furnace.api.text.HoverEvent.ShowEntity e) {
            this(EntityType.of(new ResourceLocation(e.type())), e.id(), e.name() == null ? null : Component.fromFurnace(e.name()));
        }

        public static EntityTooltipInfo create(JsonElement json) {
            if (!json.isJsonObject()) return null;
            JsonObject o = json.getAsJsonObject();
            return new EntityTooltipInfo(EntityType.of(new ResourceLocation(o.get("type").getAsString())), UUID.fromString(o.get("id").getAsString()),
                    Component.Serializer.fromJson(o.get("name")));
        }

        public static EntityTooltipInfo create(Component text) {
            CompoundTag t = ItemStackInfo.parse(text.getString());
            if (t == null) return null;
            return new EntityTooltipInfo(EntityType.of(new ResourceLocation(t.getString("type"))), UUID.fromString(t.getString("id")),
                    Component.Serializer.fromJson(t.getString("name")));
        }

        public JsonElement serialize() {
            JsonObject o = new JsonObject();
            o.addProperty("type", type.furnaceKey().toString());
            o.addProperty("id", id.toString());
            if (name != null) o.add("name", Component.Serializer.toJsonTree(name));
            return o;
        }

        org.domi.furnace.api.text.HoverEvent furnace() {
            return new org.domi.furnace.api.text.HoverEvent.ShowEntity(type.furnaceKey().toString(), id, name == null ? null : Component.furnace(name));
        }

        @Override
        public boolean equals(Object o) { return this == o || o instanceof EntityTooltipInfo e && type.equals(e.type) && id.equals(e.id) && Objects.equals(name, e.name); }

        @Override
        public int hashCode() { return 31 * (31 * type.hashCode() + id.hashCode()) + (name != null ? name.hashCode() : 0); }
    }
}
