package org.bukkit.block.data;

/** 나이 속성이 있는 블록(작물 등). */
public interface Ageable extends BlockData {
    default int getAge() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("age"); }
    default void setAge(int age) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("age", age); }
    default int getMaximumAge() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("age"); }
}
