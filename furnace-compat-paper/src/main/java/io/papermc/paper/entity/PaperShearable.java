package io.papermc.paper.entity;

/** Paper PaperShearable: Craft 엔티티가 깎기를 상태 손잡이로 넘기는 공통 몸통. */
public interface PaperShearable extends Shearable {

    @Override
    default boolean readyToBeSheared() {
        return org.domi.furnace.compat.paper.EntityStates.read(((org.bukkit.craftbukkit.entity.CraftEntity) this).furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::shearReady, false, "Shearable#readyToBeSheared");
    }

    @Override
    default void shear(net.kyori.adventure.sound.Sound.Source source) {
        String name = source.name().toLowerCase(java.util.Locale.ROOT);
        org.domi.furnace.compat.paper.EntityStates.write(((org.bukkit.craftbukkit.entity.CraftEntity) this).furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.shearMob(name), "Shearable#shear");
    }
}
