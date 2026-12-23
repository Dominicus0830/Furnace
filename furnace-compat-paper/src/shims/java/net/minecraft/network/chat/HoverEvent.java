package net.minecraft.network.chat;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * 글에 마우스를 올렸을 때 보여 주는 것(Mojang 이름 shim, 불변). 글(SHOW_TEXT)·아이템(SHOW_ITEM)·엔티티(SHOW_ENTITY)를 Furnace 호버 이벤트로 옮긴다.
 * CODEC 과 옛 꼴 읽기는 Paper 몸통이 종류마다의 코덱({@link Action#codec}·{@link Action#legacyCodec}, {@link NmsHoverCodecs})으로 돈다.
 */
class HoverEvent {

    private final TypedHoverEvent<?> event;

    public <T> HoverEvent(Action<T> action, T value) {
        this(new TypedHoverEvent<>(Objects.requireNonNull(action, "action"), Objects.requireNonNull(value, "value")));
    }

    private HoverEvent(TypedHoverEvent<?> event) { this.event = event; }

    public Action<?> getAction() { return event.action; }

    /** 그 종류의 이벤트면 값, 다르면 null(바닐라와 같다). */
    @SuppressWarnings("unchecked")
    public <T> T getValue(Action<T> other) { return event.action == other ? (T) event.value : null; }

    /** 호환 모듈 전용. */
    org.domi.furnace.api.text.HoverEvent furnace() { return event.action.toFurnace(event.value); }

    /** 호환 모듈 전용. */
    static HoverEvent fromFurnace(org.domi.furnace.api.text.HoverEvent e) {
        if (e == null) return null;
        return switch (e) {
            case org.domi.furnace.api.text.HoverEvent.ShowText t -> new HoverEvent(Action.SHOW_TEXT, Component.fromFurnace(t.text()));
            case org.domi.furnace.api.text.HoverEvent.ShowItem i -> new HoverEvent(Action.SHOW_ITEM, new ItemStackInfo(i));
            case org.domi.furnace.api.text.HoverEvent.ShowEntity en -> new HoverEvent(Action.SHOW_ENTITY, new EntityTooltipInfo(en));
        };
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof HoverEvent h && event.equals(h.event);
    }

    @Override
    public String toString() { return "HoverEvent{action=" + event.action + ", value='" + event.value + "'}"; }

    @Override
    public int hashCode() { return event.hashCode(); }

    /** 종류와 그 값 한 쌍. */
    record TypedHoverEvent<T>(Action<T> action, T value) {}

    /** 이벤트 종류(바닐라 1.21.1: 세 개). */
    public static class Action<T> implements net.minecraft.util.StringRepresentable {
        public static final Action<Component> SHOW_TEXT = new Action<>("show_text", true);
        public static final Action<ItemStackInfo> SHOW_ITEM = new Action<>("show_item", true);
        public static final Action<EntityTooltipInfo> SHOW_ENTITY = new Action<>("show_entity", true);

        private final String name;
        private final boolean allowFromServer;
        /** 바닐라 칸: 이 종류의 값을 "contents" 로 읽고 쓰는 코덱, 옛 "value" 를 읽는 코덱. */
        final com.mojang.serialization.MapCodec<TypedHoverEvent<T>> codec;
        final com.mojang.serialization.MapCodec<TypedHoverEvent<T>> legacyCodec;

        private Action(String name, boolean allowFromServer) {
            this.name = name;
            this.allowFromServer = allowFromServer;
            this.codec = NmsHoverCodecs.contents(this);
            this.legacyCodec = NmsHoverCodecs.legacy(this);
        }

        public boolean isAllowedFromServer() { return allowFromServer; }

        public String getSerializedName() { return name; }

        @Override
        public String toString() { return "<action " + name + ">"; }

        private org.domi.furnace.api.text.HoverEvent toFurnace(Object value) {
            if (this == SHOW_TEXT) return org.domi.furnace.api.text.HoverEvent.showText(Component.furnace((Component) value));
            if (this == SHOW_ITEM) return ((ItemStackInfo) value).furnace();
            return ((EntityTooltipInfo) value).furnace();
        }
    }

    /** SHOW_ITEM 의 값: 보여 줄 아이템의 종류·개수·바뀐 컴포넌트(바닐라 칸 그대로). */
    public static class ItemStackInfo {
        public final net.minecraft.core.Holder<net.minecraft.world.item.Item> item;
        public final int count;
        public final net.minecraft.core.component.DataComponentPatch components;
        private net.minecraft.world.item.ItemStack itemStack;

        ItemStackInfo(net.minecraft.core.Holder<net.minecraft.world.item.Item> item, int count, net.minecraft.core.component.DataComponentPatch components) {
            this.item = item;
            this.count = count;
            this.components = components;
        }

        public ItemStackInfo(net.minecraft.world.item.ItemStack stack) { this(stack.getItemHolder(), stack.getCount(), stack.getComponentsPatch()); }

        /** Furnace 글에 든 아이템: 저장 꼴(id·count·components)을 서버가 읽은 스택으로. */
        ItemStackInfo(org.domi.furnace.api.text.HoverEvent.ShowItem source) { this(stackOf(source)); }

        private static net.minecraft.world.item.ItemStack stackOf(org.domi.furnace.api.text.HoverEvent.ShowItem i) {
            var value = org.domi.furnace.api.item.ItemStack.of(i.item());
            if (i.components() != null) {
                var tag = new org.domi.furnace.api.nbt.NbtCompound().putString("id", i.item()).putInt("count", 1)
                        .put("components", org.domi.furnace.api.nbt.Snbt.parse(i.components()));
                value = org.domi.furnace.api.item.ItemStack.fromNbt(tag);
            }
            return net.minecraft.world.item.ItemStack.fromFurnace(value, i.count());
        }

        public net.minecraft.world.item.ItemStack getItemStack() {
            if (itemStack == null) itemStack = new net.minecraft.world.item.ItemStack(item, count, components);
            return itemStack;
        }

        org.domi.furnace.api.text.HoverEvent furnace() {
            var v = getItemStack().furnaceValue();
            var components = v.toNbt().get("components");
            return new org.domi.furnace.api.text.HoverEvent.ShowItem(v.type(), count, components == null ? null : org.domi.furnace.api.nbt.Snbt.write(components));
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            return o != null && getClass() == o.getClass() && o instanceof ItemStackInfo i && count == i.count && item.equals(i.item) && components.equals(i.components);
        }

        @Override
        public int hashCode() { return 31 * (31 * item.hashCode() + count) + components.hashCode(); }
    }

    /** SHOW_ENTITY 의 값: 엔티티 종류·UUID·이름. */
    public static class EntityTooltipInfo {
        public final net.minecraft.world.entity.EntityType<?> type;
        public final UUID id;
        public final Optional<Component> name;
        /** 바닐라 getTooltipLines(Paper 몸통)가 처음 부를 때 채운다. */
        private java.util.List<Component> linesCache;

        public EntityTooltipInfo(net.minecraft.world.entity.EntityType<?> type, UUID id, Optional<Component> name) {
            this.type = type;
            this.id = id;
            this.name = name;
        }

        public EntityTooltipInfo(net.minecraft.world.entity.EntityType<?> type, UUID id, Component name) { this(type, id, Optional.ofNullable(name)); }

        EntityTooltipInfo(org.domi.furnace.api.text.HoverEvent.ShowEntity e) {
            this(net.minecraft.world.entity.EntityType.of(net.minecraft.resources.ResourceLocation.parse(e.type())), e.id(),
                    Optional.ofNullable(e.name() == null ? null : Component.fromFurnace(e.name())));
        }

        org.domi.furnace.api.text.HoverEvent furnace() {
            return new org.domi.furnace.api.text.HoverEvent.ShowEntity(type.furnaceKey().toString(), id, name.map(Component::furnace).orElse(null));
        }

        @Override
        public boolean equals(Object o) { return this == o || o instanceof EntityTooltipInfo e && type.equals(e.type) && id.equals(e.id) && name.equals(e.name); }

        @Override
        public int hashCode() {
            int i = type.hashCode();
            i = 31 * i + id.hashCode();
            return 31 * i + name.hashCode();
        }
    }
}
