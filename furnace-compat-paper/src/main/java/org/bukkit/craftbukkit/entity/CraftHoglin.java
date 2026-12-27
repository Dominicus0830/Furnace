package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** HOGLIN 의 감싸개(Paper CraftHoglin 이름·상위). */
public class CraftHoglin extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Hoglin, org.bukkit.craftbukkit.entity.CraftEnemy {

    public CraftHoglin(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftHoglin(server, entity)}. */
    public CraftHoglin(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.hoglin.Hoglin entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public boolean isImmuneToZombification() { return EntityStates.read(furnaceHandle(), M, MobState::hoglinImmune, false, "Hoglin#isImmuneToZombification"); }

    @Override public void setImmuneToZombification(boolean flag) { EntityStates.write(furnaceHandle(), M, s -> s.setHoglinImmune(flag), "Hoglin#setImmuneToZombification"); }

    /** Paper 는 cannotBeHunted 필드를 그대로 돌려준다(이름과 뜻이 반대 — 그대로 맞춘다). */
    @Override public boolean isAbleToBeHunted() { return EntityStates.read(furnaceHandle(), M, MobState::hoglinCannotBeHunted, false, "Hoglin#isAbleToBeHunted"); }

    @Override public void setIsAbleToBeHunted(boolean flag) { EntityStates.write(furnaceHandle(), M, s -> s.setHoglinCannotBeHunted(flag), "Hoglin#setIsAbleToBeHunted"); }

    @Override
    public int getConversionTime() {
        com.google.common.base.Preconditions.checkState(isConverting(), "Entity not converting");
        return EntityStates.read(furnaceHandle(), M, MobState::hoglinConversionTime, 0, "Hoglin#getConversionTime");
    }

    @Override public void setConversionTime(int time) { EntityStates.write(furnaceHandle(), M, s -> s.setHoglinConversionTime(time), "Hoglin#setConversionTime"); }

    @Override public boolean isConverting() { return EntityStates.read(furnaceHandle(), M, MobState::hoglinConverting, false, "Hoglin#isConverting"); }
}
