package net.minecraft.world.entity;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.world.level.entity.UUIDLookup;
import net.minecraft.world.level.entity.UniquelyIdentifyable;

/**
 * 엔티티를 UUID 나 객체로 쥐는 손잡이(1.21.5+, Mojang 이름 shim). 서버 칸과 오가는 것은 {@link org.domi.furnace.compat.nms.NmsEntityReferences}.
 * 객체를 쥔 참조는 그 객체가 지워지면 UUID 만 쥐고, UUID 만 쥔 참조는 조회해서 찾으면 객체를 쥔다.
 */
public final class EntityReference<StoredEntityType extends UniquelyIdentifyable> {

    private UUID id;
    private StoredEntityType held;

    public EntityReference(StoredEntityType entity) { this.held = Objects.requireNonNull(entity); }

    public EntityReference(UUID id) { this.id = Objects.requireNonNull(id); }

    public UUID getUUID() { return held != null ? held.getUUID() : id; }

    public StoredEntityType getEntity(UUIDLookup<? super StoredEntityType> lookup, Class<StoredEntityType> type) {
        if (held != null) {
            if (!held.isRemoved()) return held;
            id = held.getUUID();
            held = null;
        }
        UniquelyIdentifyable found = lookup.getEntity(id);
        if (found != null && type.isInstance(found) && !found.isRemoved()) {
            held = type.cast(found);
            return held;
        }
        return null;
    }

    public static <T extends UniquelyIdentifyable> T get(EntityReference<T> reference, UUIDLookup<? super T> lookup, Class<T> type) {
        return reference != null ? reference.getEntity(lookup, type) : null;
    }

    public boolean matches(StoredEntityType entity) { return getUUID().equals(entity.getUUID()); }

    @Override
    public boolean equals(Object other) {
        return other == this || other instanceof EntityReference<?> reference && getUUID().equals(reference.getUUID());
    }

    @Override
    public int hashCode() { return getUUID().hashCode(); }
}
