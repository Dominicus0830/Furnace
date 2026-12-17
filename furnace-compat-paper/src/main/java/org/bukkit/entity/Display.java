package org.bukkit.entity;

import com.google.common.base.Preconditions;
import org.bukkit.Color;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
/** Paper 1.21.1 Display. */
public interface Display extends Entity {

    /** Gets the transformation applied to this display. */
    @NotNull
    Transformation getTransformation();

    /** Sets the transformation applied to this display. */
    void setTransformation(@NotNull Transformation transformation);

    /** Sets the raw transformation matrix applied to this display. */
    void setTransformationMatrix(@NotNull Matrix4f transformationMatrix);

    /** Gets the interpolation duration of this display. */
    int getInterpolationDuration();

    /** Sets the interpolation duration of this display. */
    void setInterpolationDuration(int duration);

    /** Gets the teleport duration of this display. */
    int getTeleportDuration();

    /** Sets the teleport duration of this display (0 to 59). */
    void setTeleportDuration(int duration);

    /** Gets the view distance multiplier of this display. */
    float getViewRange();

    void setViewRange(float range);

    /** Gets the radius of the shadow. */
    float getShadowRadius();

    void setShadowRadius(float radius);

    /** Gets the strength of the shadow. */
    float getShadowStrength();

    void setShadowStrength(float strength);

    /** Gets the width of the display (culling box). */
    float getDisplayWidth();

    void setDisplayWidth(float width);

    /** Gets the height of the display (culling box). */
    float getDisplayHeight();

    void setDisplayHeight(float height);

    /** Gets the delay before the transformation starts interpolating. */
    int getInterpolationDelay();

    void setInterpolationDelay(int ticks);

    /** Gets the billboard setting. */
    @NotNull
    Billboard getBillboard();

    void setBillboard(@NotNull Billboard billboard);

    /** Gets the glow color override, or null. */
    @Nullable
    Color getGlowColorOverride();

    void setGlowColorOverride(@Nullable Color color);

    /** Gets the brightness override, or null. */
    @Nullable
    Brightness getBrightness();

    void setBrightness(@Nullable Brightness brightness);

    /**
     * Describes the axes/points around which the entity can pivot.
     */
    public enum Billboard {

        /**
         * No rotation (default).
         */
        FIXED,
        /**
         * Can pivot around vertical axis.
         */
        VERTICAL,
        /**
         * Can pivot around horizontal axis.
         */
        HORIZONTAL,
        /**
         * Can pivot around center point.
         */
        CENTER;
    }

    /**
     * Represents the brightness rendering parameters of the entity.
     */
    public static class Brightness {

        private final int blockLight;
        private final int skyLight;

        public Brightness(int blockLight, int skyLight) {
            Preconditions.checkArgument(0 <= blockLight && blockLight <= 15, "Block brightness out of range: %s", blockLight);
            Preconditions.checkArgument(0 <= skyLight && skyLight <= 15, "Sky brightness out of range: %s", skyLight);

            this.blockLight = blockLight;
            this.skyLight = skyLight;
        }

        /**
         * Gets the block lighting component of this brightness.
         *
         * @return block light, between 0-15
         */
        public int getBlockLight() {
            return this.blockLight;
        }

        /**
         * Gets the sky lighting component of this brightness.
         *
         * @return sky light, between 0-15
         */
        public int getSkyLight() {
            return this.skyLight;
        }

        @Override
        public int hashCode() {
            int hash = 7;
            hash = 47 * hash + this.blockLight;
            hash = 47 * hash + this.skyLight;
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final Brightness other = (Brightness) obj;
            if (this.blockLight != other.blockLight) {
                return false;
            }
            return this.skyLight == other.skyLight;
        }

        @Override
        public String toString() {
            return "Brightness{" + "blockLight=" + this.blockLight + ", skyLight=" + this.skyLight + '}';
        }
    }
}
