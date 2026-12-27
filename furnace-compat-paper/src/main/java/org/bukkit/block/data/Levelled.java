package org.bukkit.block.data;

/** 단계 속성이 있는 블록(물·용암·솥·퇴비통 등). */
public interface Levelled extends BlockData {
    default int getLevel() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("level"); }
    default void setLevel(int level) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("level", level); }
    default int getMinimumLevel() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).minProp("level"); }

    default int getMaximumLevel() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("level"); }
}
