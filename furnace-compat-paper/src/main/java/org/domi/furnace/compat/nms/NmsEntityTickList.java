package org.domi.furnace.compat.nms;

import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTickList;

/**
 * 그 레벨에서 틱을 받는 엔티티 목록({@code ServerLevel.entityTickList}) — 서버가 불러온 엔티티의 보기(2026-12-27). 서버는 레벨에 든 엔티티를 스스로 틱하고
 * 레벨에서 나가면 멈추므로 목록만 따로 바꿀 수 없다: 이미 있는 것을 넣거나 없는 것을 빼는 일은 Paper 처럼 아무것도 바꾸지 않고, 그 밖은 거절한다.
 */
public final class NmsEntityTickList extends EntityTickList {

    private final ServerLevel level;

    public NmsEntityTickList(ServerLevel level) { this.level = level; }

    /** {@code ServerLevel.entityTickList}: 레벨마다 하나. */
    public static EntityTickList of(ServerLevel level) { return level.furnaceEntityTickList(); }

    @Override
    public boolean contains(Entity entity) { return entity != null && !entity.isRemoved() && level.getEntity(entity.getUUID()) == entity; }

    @Override
    public void forEach(Consumer<Entity> action) {
        io.papermc.paper.util.TickThread.ensureTickThread("Asynchronous entity ticklist iteration");
        for (Entity entity : level.getEntities().getAll()) if (!entity.isRemoved()) action.accept(entity);
    }

    @Override
    public void add(Entity entity) {
        if (!contains(entity)) throw new UnsupportedNmsCall("EntityTickList#add", "Furnace ticks the entities of the level; add the entity to the level (addFreshEntity) instead");
    }

    @Override
    public void remove(Entity entity) {
        if (contains(entity)) throw new UnsupportedNmsCall("EntityTickList#remove", "Furnace ticks every entity of the level; remove the entity from the level (discard) instead");
    }
}
