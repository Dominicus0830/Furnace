package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** FOX 의 감싸개(Paper CraftFox 이름·상위). */
public class CraftFox extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Fox {

    public CraftFox(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftFox(server, entity)}. */
    public CraftFox(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Fox entity) { super(server, entity); }

    @Override
    public boolean isSitting() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::sitting, false, "Fox#isSitting"); }

    @Override
    public void setSitting(boolean sitting) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setSitting(sitting), "Fox#setSitting");
    }

    private static final Class<MobState> M = MobState.class;

    @Override public Type getFoxType() { return Type.values()[EntityStates.read(furnaceHandle(), M, MobState::foxType, 0, "Fox#getFoxType")]; }

    @Override
    public void setFoxType(Type type) {
        Preconditions.checkArgument(type != null, "type");
        EntityStates.write(furnaceHandle(), M, s -> s.setFoxType(type.ordinal()), "Fox#setFoxType");
    }

    @Override public boolean isCrouching() { return EntityStates.read(furnaceHandle(), M, MobState::foxCrouching, false, "Fox#isCrouching"); }

    @Override public void setCrouching(boolean crouching) { EntityStates.write(furnaceHandle(), M, s -> s.setFoxCrouching(crouching), "Fox#setCrouching"); }

    @Override public void setSleeping(boolean sleeping) { EntityStates.write(furnaceHandle(), M, s -> s.setFoxSleeping(sleeping), "Fox#setSleeping"); }

    private org.bukkit.entity.AnimalTamer trusted(int slot, String what) {
        java.util.UUID id = EntityStates.read(furnaceHandle(), M, s -> s.foxTrusted(slot), null, what);
        if (id == null) return null;
        org.bukkit.entity.AnimalTamer player = org.bukkit.Bukkit.getPlayer(id);
        return player != null ? player : org.bukkit.Bukkit.getOfflinePlayer(id);
    }

    private java.util.UUID trustedId(int slot, String what) { return EntityStates.read(furnaceHandle(), M, s -> s.foxTrusted(slot), null, what); }

    @Override public org.bukkit.entity.AnimalTamer getFirstTrustedPlayer() { return trusted(0, "Fox#getFirstTrustedPlayer"); }

    @Override
    public void setFirstTrustedPlayer(org.bukkit.entity.AnimalTamer player) {
        if (player == null) Preconditions.checkState(trustedId(1, "Fox#setFirstTrustedPlayer") == null, "Must remove second trusted player first");
        java.util.UUID id = player == null ? null : player.getUniqueId();
        EntityStates.write(furnaceHandle(), M, s -> s.setFoxTrusted(0, id), "Fox#setFirstTrustedPlayer");
    }

    @Override public org.bukkit.entity.AnimalTamer getSecondTrustedPlayer() { return trusted(1, "Fox#getSecondTrustedPlayer"); }

    @Override
    public void setSecondTrustedPlayer(org.bukkit.entity.AnimalTamer player) {
        if (player != null) Preconditions.checkState(trustedId(0, "Fox#setSecondTrustedPlayer") != null, "Must add first trusted player first");
        java.util.UUID id = player == null ? null : player.getUniqueId();
        EntityStates.write(furnaceHandle(), M, s -> s.setFoxTrusted(1, id), "Fox#setSecondTrustedPlayer");
    }

    @Override public boolean isFaceplanted() { return EntityStates.read(furnaceHandle(), M, MobState::foxFaceplanted, false, "Fox#isFaceplanted"); }

    @Override public void setFaceplanted(boolean faceplanted) { EntityStates.write(furnaceHandle(), M, s -> s.setFoxFaceplanted(faceplanted), "Fox#setFaceplanted"); }

    @Override public boolean isInterested() { return EntityStates.read(furnaceHandle(), M, MobState::foxInterested, false, "Fox#isInterested"); }

    @Override public void setInterested(boolean interested) { EntityStates.write(furnaceHandle(), M, s -> s.setFoxInterested(interested), "Fox#setInterested"); }

    @Override public boolean isLeaping() { return EntityStates.read(furnaceHandle(), M, MobState::foxLeaping, false, "Fox#isLeaping"); }

    @Override public void setLeaping(boolean leaping) { EntityStates.write(furnaceHandle(), M, s -> s.setFoxLeaping(leaping), "Fox#setLeaping"); }

    @Override public boolean isDefending() { return EntityStates.read(furnaceHandle(), M, MobState::foxDefending, false, "Fox#isDefending"); }

    @Override public void setDefending(boolean defending) { EntityStates.write(furnaceHandle(), M, s -> s.setFoxDefending(defending), "Fox#setDefending"); }
}
