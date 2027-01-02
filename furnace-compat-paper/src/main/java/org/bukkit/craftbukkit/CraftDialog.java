package org.bukkit.craftbukkit;

import io.papermc.paper.dialog.Dialog;
import org.bukkit.NamespacedKey;

/** 바닐라에 있는 대화 창(레지스트리 {@code minecraft:dialog}). */
public final class CraftDialog implements Dialog {
    private final NamespacedKey key;

    public CraftDialog(NamespacedKey key) { this.key = key; }

    @SuppressWarnings("removal")
    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public String toString() { return "Dialog{" + key + '}'; }
}
