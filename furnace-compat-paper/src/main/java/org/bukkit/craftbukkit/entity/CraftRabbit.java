package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** RABBIT 의 감싸개(Paper CraftRabbit 이름·상위). */
public class CraftRabbit extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Rabbit {

    public CraftRabbit(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftRabbit(server, entity)}. */
    public CraftRabbit(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Rabbit entity) { super(server, entity); }

    /** 바닐라 Rabbit.Variant 순서(BROWN~SALT 는 번호 0~5, EVIL 은 99 → THE_KILLER_BUNNY). */
    @Override
    public Type getRabbitType() {
        int id = EntityStates.read(furnaceHandle(), MobState.class, MobState::rabbitVariant, 0, "Rabbit#getRabbitType");
        return Type.values()[id == 99 ? Type.THE_KILLER_BUNNY.ordinal() : id];
    }

    @Override
    public void setRabbitType(Type type) {
        if (type == null) throw new NullPointerException("type");
        int id = type == Type.THE_KILLER_BUNNY ? 99 : type.ordinal();
        EntityStates.write(furnaceHandle(), MobState.class, s -> s.setRabbitVariant(id), "Rabbit#setRabbitType");
    }

    @Override public int getMoreCarrotTicks() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::rabbitMoreCarrotTicks, 0, "Rabbit#getMoreCarrotTicks"); }

    @Override public void setMoreCarrotTicks(int ticks) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setRabbitMoreCarrotTicks(ticks), "Rabbit#setMoreCarrotTicks"); }
}
