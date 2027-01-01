package org.bukkit.block.data;

/** 나이 속성이 있는 블록(작물 등). */
public interface Ageable extends BlockData {
    default int getAge() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("age"); }
    default void setAge(int age) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("age", age); }
    default int getMaximumAge() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("age"); }
}
