package org.bukkit.entity;

import org.bukkit.Color;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
/** Paper 1.21.1 TextDisplay 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface TextDisplay extends Display {

    /** Gets the text of this display (legacy format). */
    @Nullable
    String getText();

    void setText(@Nullable String text);

    /** Gets the text of this display as a component. */
    net.kyori.adventure.text.@NotNull Component text();

    void text(net.kyori.adventure.text.@Nullable Component text);

    /** Gets the maximum line width before wrapping. */
    int getLineWidth();

    void setLineWidth(int width);

    /** Gets the background color, or null when unset. */
    @Nullable
    Color getBackgroundColor();

    void setBackgroundColor(@Nullable Color color);

    /** Gets the text opacity (-1 to 127 as a byte). */
    byte getTextOpacity();

    void setTextOpacity(byte opacity);

    boolean isShadowed();

    void setShadowed(boolean shadow);

    boolean isSeeThrough();

    void setSeeThrough(boolean seeThrough);

    boolean isDefaultBackground();

    void setDefaultBackground(boolean defaultBackground);

    @NotNull
    TextAlignment getAlignment();

    void setAlignment(@NotNull TextAlignment alignment);

    /**
     * Represents possible text alignments for this display.
     */
    public enum TextAlignment {

        /**
         * Center aligned text (default).
         */
        CENTER,
        /**
         * Left aligned text.
         */
        LEFT,
        /**
         * Right aligned text.
         */
        RIGHT;
    }
}
