package org.bukkit.block.data;

/** 단계 속성이 있는 블록(물·용암·솥·퇴비통 등). */
public interface Levelled extends BlockData {
    default int getLevel() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("level"); }
    default void setLevel(int level) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("level", level); }
    default int getMinimumLevel() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).minProp("level"); }

    default int getMaximumLevel() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("level"); }
}
