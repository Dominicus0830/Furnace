package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.DisplayState;
import org.domi.furnace.compat.paper.EntityStates;

/** Paper CraftDisplay: 표시 엔티티의 공통 값. */
public class CraftDisplay extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.Display {

    static final Class<DisplayState> S = DisplayState.class;

    public CraftDisplay(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftDisplay(server, entity)}. */
    public CraftDisplay(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Display entity) { super(server, entity); }

    @Override
    public String toString() { return "CraftDisplay"; }

    @Override
    public org.bukkit.util.Transformation getTransformation() {
        float[] v = EntityStates.read(furnaceHandle(), S, DisplayState::displayTransformation, new float[] {0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 0, 0, 0, 1}, "Display#getTransformation");
        return new org.bukkit.util.Transformation(new org.joml.Vector3f(v[0], v[1], v[2]), new org.joml.Quaternionf(v[3], v[4], v[5], v[6]),
                new org.joml.Vector3f(v[7], v[8], v[9]), new org.joml.Quaternionf(v[10], v[11], v[12], v[13]));
    }

    @Override
    public void setTransformation(org.bukkit.util.Transformation t) {
        Preconditions.checkArgument(t != null, "Transformation cannot be null");
        org.joml.Vector3f tr = t.getTranslation(), sc = t.getScale();
        org.joml.Quaternionf l = t.getLeftRotation(), r = t.getRightRotation();
        float[] v = {tr.x, tr.y, tr.z, l.x, l.y, l.z, l.w, sc.x, sc.y, sc.z, r.x, r.y, r.z, r.w};
        EntityStates.write(furnaceHandle(), S, s -> s.setDisplayTransformation(v), "Display#setTransformation");
    }

    @Override
    public void setTransformationMatrix(org.joml.Matrix4f matrix) {
        Preconditions.checkArgument(matrix != null, "Transformation matrix cannot be null");
        float[] m = new float[16];
        for (int i = 0; i < 16; i++) m[i] = matrix.getRowColumn(i >> 2, i & 3);
        EntityStates.write(furnaceHandle(), S, s -> s.setDisplayTransformationMatrix(m), "Display#setTransformationMatrix");
    }

    @Override public int getInterpolationDuration() { return EntityStates.read(furnaceHandle(), S, DisplayState::displayInterpolationDuration, 0, "Display#getInterpolationDuration"); }

    @Override public void setInterpolationDuration(int duration) { EntityStates.write(furnaceHandle(), S, s -> s.setDisplayInterpolationDuration(duration), "Display#setInterpolationDuration"); }

    @Override public int getTeleportDuration() { return EntityStates.read(furnaceHandle(), S, DisplayState::displayTeleportDuration, 0, "Display#getTeleportDuration"); }

    @Override
    public void setTeleportDuration(int duration) {
        Preconditions.checkArgument(duration >= 0 && duration <= 59, "duration (%s) cannot be lower than 0 or higher than 59", duration);
        EntityStates.write(furnaceHandle(), S, s -> s.setDisplayTeleportDuration(duration), "Display#setTeleportDuration");
    }

    @Override public float getViewRange() { return EntityStates.read(furnaceHandle(), S, DisplayState::displayViewRange, 1.0F, "Display#getViewRange"); }

    @Override public void setViewRange(float range) { EntityStates.write(furnaceHandle(), S, s -> s.setDisplayViewRange(range), "Display#setViewRange"); }

    @Override public float getShadowRadius() { return EntityStates.read(furnaceHandle(), S, DisplayState::displayShadowRadius, 0.0F, "Display#getShadowRadius"); }

    @Override public void setShadowRadius(float radius) { EntityStates.write(furnaceHandle(), S, s -> s.setDisplayShadowRadius(radius), "Display#setShadowRadius"); }

    @Override public float getShadowStrength() { return EntityStates.read(furnaceHandle(), S, DisplayState::displayShadowStrength, 1.0F, "Display#getShadowStrength"); }

    @Override public void setShadowStrength(float strength) { EntityStates.write(furnaceHandle(), S, s -> s.setDisplayShadowStrength(strength), "Display#setShadowStrength"); }

    @Override public float getDisplayWidth() { return EntityStates.read(furnaceHandle(), S, DisplayState::displayWidth, 0.0F, "Display#getDisplayWidth"); }

    @Override public void setDisplayWidth(float width) { EntityStates.write(furnaceHandle(), S, s -> s.setDisplayWidth(width), "Display#setDisplayWidth"); }

    @Override public float getDisplayHeight() { return EntityStates.read(furnaceHandle(), S, DisplayState::displayHeight, 0.0F, "Display#getDisplayHeight"); }

    @Override public void setDisplayHeight(float height) { EntityStates.write(furnaceHandle(), S, s -> s.setDisplayHeight(height), "Display#setDisplayHeight"); }

    @Override public int getInterpolationDelay() { return EntityStates.read(furnaceHandle(), S, DisplayState::displayInterpolationDelay, 0, "Display#getInterpolationDelay"); }

    @Override public void setInterpolationDelay(int ticks) { EntityStates.write(furnaceHandle(), S, s -> s.setDisplayInterpolationDelay(ticks), "Display#setInterpolationDelay"); }

    @Override
    public org.bukkit.entity.Display.Billboard getBillboard() {
        return org.bukkit.entity.Display.Billboard.values()[EntityStates.read(furnaceHandle(), S, DisplayState::displayBillboard, 0, "Display#getBillboard")];
    }

    @Override
    public void setBillboard(org.bukkit.entity.Display.Billboard billboard) {
        Preconditions.checkArgument(billboard != null, "Billboard cannot be null");
        int b = billboard.ordinal();
        EntityStates.write(furnaceHandle(), S, s -> s.setDisplayBillboard(b), "Display#setBillboard");
    }

    @Override
    public org.bukkit.Color getGlowColorOverride() {
        int argb = EntityStates.read(furnaceHandle(), S, DisplayState::displayGlow, -1, "Display#getGlowColorOverride");
        return org.bukkit.Color.fromARGB(argb);
    }

    @Override
    public void setGlowColorOverride(org.bukkit.Color color) {
        int argb = color == null ? -1 : color.asARGB();
        EntityStates.write(furnaceHandle(), S, s -> s.setDisplayGlow(argb), "Display#setGlowColorOverride");
    }

    @Override
    public org.bukkit.entity.Display.Brightness getBrightness() {
        int p = EntityStates.read(furnaceHandle(), S, DisplayState::displayBrightness, -1, "Display#getBrightness");
        return p == -1 ? null : new org.bukkit.entity.Display.Brightness(p >> 4 & 15, p >> 20 & 15);
    }

    @Override
    public void setBrightness(org.bukkit.entity.Display.Brightness brightness) {
        int p = brightness == null ? -1 : brightness.getBlockLight() << 4 | brightness.getSkyLight() << 20;
        EntityStates.write(furnaceHandle(), S, s -> s.setDisplayBrightness(p), "Display#setBrightness");
    }
}
