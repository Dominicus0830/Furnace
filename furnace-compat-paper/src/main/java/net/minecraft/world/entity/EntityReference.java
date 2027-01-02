package net.minecraft.world.entity;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.UUIDLookup;
import net.minecraft.world.level.entity.UniquelyIdentifyable;

/**
 * 엔티티를 UUID 나 객체로 쥐는 손잡이(1.21.5+, Mojang 이름 shim). 서버 칸과 오가는 것은 {@link org.domi.furnace.compat.nms.NmsEntityReferences}.
 * 객체를 쥔 참조는 그 객체가 지워지면 UUID 만 쥐고, UUID 만 쥔 참조는 조회해서 찾으면 객체를 쥔다. 1.21.9 부터 만들기는 {@code of} 로만 하고 월드로 찾으면 모든 차원을 본다.
 */
public final class EntityReference<StoredEntityType extends UniquelyIdentifyable> {

    private UUID id;
    private StoredEntityType held;

    private EntityReference(StoredEntityType entity) { this.held = Objects.requireNonNull(entity); }

    private EntityReference(UUID id) { this.id = Objects.requireNonNull(id); }

    /** 없으면 null(바닐라와 같다). */
    public static <T extends UniquelyIdentifyable> EntityReference<T> of(T entity) { return entity != null ? new EntityReference<>(entity) : null; }

    public static <T extends UniquelyIdentifyable> EntityReference<T> of(UUID id) { return new EntityReference<>(id); }

    public UUID getUUID() { return held != null ? held.getUUID() : id; }

    public StoredEntityType getEntity(UUIDLookup<? extends UniquelyIdentifyable> lookup, Class<StoredEntityType> type) {
        if (held != null) {
            if (!held.isRemoved()) return held;
            id = held.getUUID();
            held = null;
        }
        UniquelyIdentifyable found = lookup.lookup(id);
        if (found != null && type.isInstance(found) && !found.isRemoved()) {
            held = type.cast(found);
            return held;
        }
        return null;
    }

    public StoredEntityType getEntity(Level level, Class<StoredEntityType> type) {
        Objects.requireNonNull(level);
        return Player.class.isAssignableFrom(type) ? getEntity((UUID u) -> player(level, u), type) : getEntity((UUID u) -> entity(level, u), type);
    }

    /** ServerLevel#getPlayerInAnyDimension. */
    private static Player player(Level level, UUID id) { return ((ServerLevel) level).getServer().getPlayerList().getPlayer(id); }

    /** ServerLevel#getEntityInAnyDimension: 이 월드 먼저, 없으면 나머지 월드. */
    private static Entity entity(Level level, UUID id) {
        ServerLevel here = (ServerLevel) level;
        Entity found = here.getEntity(id);
        if (found != null) return found;
        for (ServerLevel other : here.getServer().getAllLevels()) {
            if (other != here && (found = other.getEntity(id)) != null) return found;
        }
        return null;
    }

    public static <T extends UniquelyIdentifyable> T get(EntityReference<T> reference, Level level, Class<T> type) {
        return reference != null ? reference.getEntity(level, type) : null;
    }

    public static <T extends UniquelyIdentifyable> T getEntity(EntityReference<T> reference, UUIDLookup<? extends UniquelyIdentifyable> lookup, Class<T> type) {
        return reference != null ? reference.getEntity(lookup, type) : null;
    }

    public static Entity getEntity(EntityReference<Entity> reference, Level level) { return get(reference, level, Entity.class); }

    public static LivingEntity getLivingEntity(EntityReference<LivingEntity> reference, Level level) { return get(reference, level, LivingEntity.class); }

    public static Player getPlayer(EntityReference<Player> reference, Level level) { return get(reference, level, Player.class); }

    public boolean matches(StoredEntityType entity) { return getUUID().equals(entity.getUUID()); }

    @Override
    public boolean equals(Object other) {
        return other == this || other instanceof EntityReference<?> reference && getUUID().equals(reference.getUUID());
    }

    @Override
    public int hashCode() { return getUUID().hashCode(); }
}
