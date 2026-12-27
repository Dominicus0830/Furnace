package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** AXOLOTL 의 감싸개(Paper CraftAxolotl 이름·상위). */
public class CraftAxolotl extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Axolotl, io.papermc.paper.entity.PaperBucketable {

    public CraftAxolotl(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftAxolotl(server, entity)}. */
    public CraftAxolotl(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.axolotl.Axolotl entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public boolean isPlayingDead() { return EntityStates.read(furnaceHandle(), M, MobState::axolotlPlayingDead, false, "Axolotl#isPlayingDead"); }

    @Override public void setPlayingDead(boolean playingDead) { EntityStates.write(furnaceHandle(), M, s -> s.setAxolotlPlayingDead(playingDead), "Axolotl#setPlayingDead"); }

    @Override public Variant getVariant() { return Variant.values()[EntityStates.read(furnaceHandle(), M, MobState::axolotlVariant, 0, "Axolotl#getVariant")]; }

    @Override
    public void setVariant(Variant variant) {
        com.google.common.base.Preconditions.checkArgument(variant != null, "variant");
        int id = variant.ordinal();
        EntityStates.write(furnaceHandle(), M, s -> s.setAxolotlVariant(id), "Axolotl#setVariant");
    }
}
