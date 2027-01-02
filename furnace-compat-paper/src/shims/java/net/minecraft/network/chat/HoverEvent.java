package net.minecraft.network.chat;

import java.util.Optional;
import java.util.UUID;

/**
 * 글에 마우스를 올렸을 때 보여 주는 것(Mojang 이름 shim, 불변). 1.21.5 부터 글(SHOW_TEXT)·아이템(SHOW_ITEM)·엔티티(SHOW_ENTITY)마다 제 레코드다.
 * Furnace 호버 이벤트와는 {@link NmsTextEvents} 가 오간다. CODEC 상수는 여기 없다(Paper 몸통 몫).
 */
interface HoverEvent {

    Action action();

    /** 이벤트 종류(바닐라: 세 개). */
    public enum Action implements net.minecraft.util.StringRepresentable {
        SHOW_TEXT("show_text", true),
        SHOW_ITEM("show_item", true),
        SHOW_ENTITY("show_entity", true);

        private final String name;
        private final boolean allowFromServer;

        Action(String name, boolean allowFromServer) {
            this.name = name;
            this.allowFromServer = allowFromServer;
        }

        public boolean isAllowedFromServer() { return allowFromServer; }

        public String getSerializedName() { return name; }

        @Override
        public String toString() { return "<action " + name + ">"; }
    }

    public record ShowText(Component value) implements HoverEvent {
        public Action action() { return Action.SHOW_TEXT; }
    }

    /** 보여 줄 아이템 — 바닐라처럼 만들 때 베낀다. */
    public record ShowItem(net.minecraft.world.item.ItemStack item) implements HoverEvent {
        public ShowItem { item = item.copy(); }

        public Action action() { return Action.SHOW_ITEM; }

        @Override
        public boolean equals(Object o) { return o instanceof ShowItem i && net.minecraft.world.item.ItemStack.matches(item, i.item); }

        @Override
        public int hashCode() { return net.minecraft.world.item.ItemStack.hashItemAndComponents(item); }
    }

    public record ShowEntity(EntityTooltipInfo entity) implements HoverEvent {
        public Action action() { return Action.SHOW_ENTITY; }
    }

    /** SHOW_ENTITY 의 값: 엔티티 종류·UUID·이름. */
    public static class EntityTooltipInfo {
        public final net.minecraft.world.entity.EntityType<?> type;
        public final UUID uuid;
        public final Optional<Component> name;
        /** 바닐라 getTooltipLines(Paper 몸통)가 처음 부를 때 채운다. */
        private java.util.List<Component> linesCache;

        public EntityTooltipInfo(net.minecraft.world.entity.EntityType<?> type, UUID uuid, Optional<Component> name) {
            this.type = type;
            this.uuid = uuid;
            this.name = name;
        }

        public EntityTooltipInfo(net.minecraft.world.entity.EntityType<?> type, UUID uuid, Component name) { this(type, uuid, Optional.ofNullable(name)); }

        @Override
        public boolean equals(Object o) { return this == o || o instanceof EntityTooltipInfo e && type.equals(e.type) && uuid.equals(e.uuid) && name.equals(e.name); }

        @Override
        public int hashCode() {
            int i = type.hashCode();
            i = 31 * i + uuid.hashCode();
            return 31 * i + name.hashCode();
        }
    }
}
