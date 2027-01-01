package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** PANDA 의 감싸개(Paper CraftPanda 이름·상위). */
public class CraftPanda extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Panda {

    public CraftPanda(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPanda(server, entity)}. */
    public CraftPanda(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Panda entity) { super(server, entity); }

    @Override
    public boolean isSitting() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::sitting, false, "Panda#isSitting"); }

    @Override
    public void setSitting(boolean sitting) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setSitting(sitting), "Panda#setSitting");
    }

    private static final Class<MobState> M = MobState.class;

    @Override public Gene getMainGene() { return Gene.values()[EntityStates.read(furnaceHandle(), M, MobState::pandaMainGene, 0, "Panda#getMainGene")]; }

    @Override
    public void setMainGene(Gene gene) {
        Preconditions.checkArgument(gene != null, "Gene may not be null");
        EntityStates.write(furnaceHandle(), M, s -> s.setPandaMainGene(gene.ordinal()), "Panda#setMainGene");
    }

    @Override public Gene getHiddenGene() { return Gene.values()[EntityStates.read(furnaceHandle(), M, MobState::pandaHiddenGene, 0, "Panda#getHiddenGene")]; }

    @Override
    public void setHiddenGene(Gene gene) {
        Preconditions.checkArgument(gene != null, "Gene may not be null");
        EntityStates.write(furnaceHandle(), M, s -> s.setPandaHiddenGene(gene.ordinal()), "Panda#setHiddenGene");
    }

    @Override public Gene getCombinedGene() { return Gene.values()[EntityStates.read(furnaceHandle(), M, MobState::pandaCombinedGene, 0, "Panda#getCombinedGene")]; }

    @Override public void setSneezeTicks(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setPandaSneezeTicks(ticks), "Panda#setSneezeTicks"); }

    @Override public int getSneezeTicks() { return EntityStates.read(furnaceHandle(), M, MobState::pandaSneezeTicks, 0, "Panda#getSneezeTicks"); }

    @Override public void setEatingTicks(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setPandaEatTicks(ticks), "Panda#setEatingTicks"); }

    @Override public int getEatingTicks() { return EntityStates.read(furnaceHandle(), M, MobState::pandaEatTicks, 0, "Panda#getEatingTicks"); }

    @Override public void setUnhappyTicks(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setPandaUnhappyTicks(ticks), "Panda#setUnhappyTicks"); }

    @Override public int getUnhappyTicks() { return EntityStates.read(furnaceHandle(), M, MobState::pandaUnhappyTicks, 0, "Panda#getUnhappyTicks"); }

    @Override public boolean isRolling() { return EntityStates.read(furnaceHandle(), M, MobState::pandaRolling, false, "Panda#isRolling"); }

    @Override public void setRolling(boolean rolling) { EntityStates.write(furnaceHandle(), M, s -> s.setPandaRolling(rolling), "Panda#setRolling"); }

    @Override public boolean isSneezing() { return EntityStates.read(furnaceHandle(), M, MobState::pandaSneezing, false, "Panda#isSneezing"); }

    @Override public void setSneezing(boolean sneezing) { EntityStates.write(furnaceHandle(), M, s -> s.setPandaSneezing(sneezing), "Panda#setSneezing"); }

    @Override public boolean isOnBack() { return EntityStates.read(furnaceHandle(), M, MobState::pandaOnBack, false, "Panda#isOnBack"); }

    @Override public void setOnBack(boolean onBack) { EntityStates.write(furnaceHandle(), M, s -> s.setPandaOnBack(onBack), "Panda#setOnBack"); }

    @Override public boolean isEating() { return EntityStates.read(furnaceHandle(), M, MobState::pandaEating, false, "Panda#isEating"); }

    @Override public void setEating(boolean eating) { EntityStates.write(furnaceHandle(), M, s -> s.setPandaEating(eating), "Panda#setEating"); }

    @Override public boolean isScared() { return EntityStates.read(furnaceHandle(), M, MobState::pandaScared, false, "Panda#isScared"); }
}
