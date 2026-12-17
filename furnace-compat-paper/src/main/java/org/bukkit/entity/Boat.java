// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.entity;

import org.bukkit.Material;
import org.bukkit.TreeSpecies;
import org.jetbrains.annotations.NotNull;
/** Paper 1.21.1 Boat 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface Boat extends Vehicle, io.papermc.paper.entity.Leashable {

    @Deprecated
    @NotNull
    TreeSpecies getWoodType();

    @Deprecated
    void setWoodType(@NotNull TreeSpecies species);

    @NotNull
    Type getBoatType();

    void setBoatType(@NotNull Type type);

    @Deprecated
    public double getMaxSpeed();

    @Deprecated
    public void setMaxSpeed(double speed);

    @Deprecated
    public double getOccupiedDeceleration();

    @Deprecated
    public void setOccupiedDeceleration(double rate);

    @Deprecated
    public double getUnoccupiedDeceleration();

    @Deprecated
    public void setUnoccupiedDeceleration(double rate);

    @Deprecated
    public boolean getWorkOnLand();

    @Deprecated
    public void setWorkOnLand(boolean workOnLand);

    @NotNull
    public Status getStatus();

    @NotNull
    public Material getBoatMaterial();

    /**
     * Represents the status of the boat.
     */
    public enum Status {

        NOT_IN_WORLD, // Paper
        IN_WATER,
        UNDER_WATER,
        UNDER_FLOWING_WATER,
        ON_LAND,
        IN_AIR;
    }

    /**
     * Represents the type of boats.
     */
    public enum Type {
        OAK(Material.OAK_PLANKS),
        SPRUCE(Material.SPRUCE_PLANKS),
        BIRCH(Material.BIRCH_PLANKS),
        JUNGLE(Material.JUNGLE_PLANKS),
        ACACIA(Material.ACACIA_PLANKS),
        CHERRY(Material.CHERRY_PLANKS),
        DARK_OAK(Material.DARK_OAK_PLANKS),
        MANGROVE(Material.MANGROVE_PLANKS),
        BAMBOO(Material.BAMBOO_PLANKS),
        ;

        private final Material materialBlock;

        private Type(Material materialBlock) {
            this.materialBlock = materialBlock;
        }

        /**
         * Gets the material of the boat type.
         *
         * @return a material
         */
        @NotNull
        public Material getMaterial() {
            return this.materialBlock;
        }
    }
}
