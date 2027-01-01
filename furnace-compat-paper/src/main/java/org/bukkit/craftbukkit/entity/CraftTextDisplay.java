package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.DisplayState;
import org.domi.furnace.compat.paper.EntityStates;

/** TEXT_DISPLAY 의 감싸개(Paper CraftTextDisplay). */
public class CraftTextDisplay extends org.bukkit.craftbukkit.entity.CraftDisplay implements org.bukkit.entity.TextDisplay {

    private static final int SHADOW = 1, SEE_THROUGH = 2, DEFAULT_BACKGROUND = 4, LEFT = 8, RIGHT = 16;

    public CraftTextDisplay(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftTextDisplay(server, entity)}. */
    public CraftTextDisplay(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Display.TextDisplay entity) { super(server, entity); }

    @Override
    public String toString() { return "CraftTextDisplay"; }

    private org.domi.furnace.api.text.Text rawText() {
        return EntityStates.read(furnaceHandle(), S, DisplayState::textDisplayText, org.domi.furnace.api.text.Text.empty(), "TextDisplay#getText");
    }

    @Override
    public String getText() { return org.domi.furnace.compat.paper.Compat.legacy(rawText()); }

    @Override
    public void setText(String text) {
        org.domi.furnace.api.text.Text t = text == null ? org.domi.furnace.api.text.Text.empty() : org.domi.furnace.compat.paper.Compat.text(text);
        EntityStates.write(furnaceHandle(), S, s -> s.setTextDisplayText(t), "TextDisplay#setText");
    }

    @Override
    public net.kyori.adventure.text.Component text() { return org.domi.furnace.compat.paper.AdventureBridge.component(rawText()); }

    @Override
    public void text(net.kyori.adventure.text.Component text) {
        org.domi.furnace.api.text.Text t = text == null ? org.domi.furnace.api.text.Text.empty() : org.domi.furnace.compat.paper.AdventureBridge.text(text);
        EntityStates.write(furnaceHandle(), S, s -> s.setTextDisplayText(t), "TextDisplay#text");
    }

    @Override public int getLineWidth() { return EntityStates.read(furnaceHandle(), S, DisplayState::textDisplayLineWidth, 200, "TextDisplay#getLineWidth"); }

    @Override public void setLineWidth(int width) { EntityStates.write(furnaceHandle(), S, s -> s.setTextDisplayLineWidth(width), "TextDisplay#setLineWidth"); }

    @Override
    public org.bukkit.Color getBackgroundColor() {
        int argb = EntityStates.read(furnaceHandle(), S, DisplayState::textDisplayBackground, 0x40000000, "TextDisplay#getBackgroundColor");
        return argb == -1 ? null : org.bukkit.Color.fromARGB(argb);
    }

    @Override
    public void setBackgroundColor(org.bukkit.Color color) {
        int argb = color == null ? -1 : color.asARGB();
        EntityStates.write(furnaceHandle(), S, s -> s.setTextDisplayBackground(argb), "TextDisplay#setBackgroundColor");
    }

    @Override public byte getTextOpacity() { return EntityStates.read(furnaceHandle(), S, DisplayState::textDisplayOpacity, (byte) -1, "TextDisplay#getTextOpacity"); }

    @Override public void setTextOpacity(byte opacity) { EntityStates.write(furnaceHandle(), S, s -> s.setTextDisplayOpacity(opacity), "TextDisplay#setTextOpacity"); }

    private byte flags() { return EntityStates.read(furnaceHandle(), S, DisplayState::textDisplayFlags, (byte) 0, "TextDisplay#flags"); }

    private boolean flag(int bit) { return (flags() & bit) != 0; }

    private void setFlag(int bit, boolean on) {
        EntityStates.write(furnaceHandle(), S, s -> s.setTextDisplayFlags((byte) (on ? s.textDisplayFlags() | bit : s.textDisplayFlags() & ~bit)), "TextDisplay#setFlag");
    }

    @Override public boolean isShadowed() { return flag(SHADOW); }

    @Override public void setShadowed(boolean shadow) { setFlag(SHADOW, shadow); }

    @Override public boolean isSeeThrough() { return flag(SEE_THROUGH); }

    @Override public void setSeeThrough(boolean seeThrough) { setFlag(SEE_THROUGH, seeThrough); }

    @Override public boolean isDefaultBackground() { return flag(DEFAULT_BACKGROUND); }

    @Override public void setDefaultBackground(boolean defaultBackground) { setFlag(DEFAULT_BACKGROUND, defaultBackground); }

    @Override
    public org.bukkit.entity.TextDisplay.TextAlignment getAlignment() {
        byte f = flags();
        if ((f & LEFT) != 0) return org.bukkit.entity.TextDisplay.TextAlignment.LEFT;
        return (f & RIGHT) != 0 ? org.bukkit.entity.TextDisplay.TextAlignment.RIGHT : org.bukkit.entity.TextDisplay.TextAlignment.CENTER;
    }

    @Override
    public void setAlignment(org.bukkit.entity.TextDisplay.TextAlignment alignment) {
        Preconditions.checkArgument(alignment != null, "Alignment cannot be null");
        int add = switch (alignment) {
            case LEFT -> LEFT;
            case RIGHT -> RIGHT;
            case CENTER -> 0;
        };
        EntityStates.write(furnaceHandle(), S, s -> s.setTextDisplayFlags((byte) (s.textDisplayFlags() & ~(LEFT | RIGHT) | add)), "TextDisplay#setAlignment");
    }
}
