package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** SALMON 의 감싸개(Paper CraftSalmon 이름·상위). */
public class CraftSalmon extends io.papermc.paper.entity.PaperSchoolableFish implements org.bukkit.entity.Salmon {

    public CraftSalmon(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    private static final Class<MobState> M = MobState.class;

    @Override
    public Variant getVariant() {
        String name = EntityStates.read(furnaceHandle(), M, MobState::salmonVariant, "medium", "Salmon#getVariant");
        return Variant.valueOf(name.toUpperCase(java.util.Locale.ROOT));
    }

    @Override
    public void setVariant(Variant variant) {
        com.google.common.base.Preconditions.checkArgument(variant != null, "variant");
        String name = variant.name().toLowerCase(java.util.Locale.ROOT);
        EntityStates.write(furnaceHandle(), M, s -> s.setSalmonVariant(name), "Salmon#setVariant");
    }

    /** Paper {@code CraftSalmon(server, entity)}. */
    public CraftSalmon(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Salmon entity) { super(server, entity); }
}
