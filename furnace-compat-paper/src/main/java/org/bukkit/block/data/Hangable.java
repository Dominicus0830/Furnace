// Paper API 1.21.1 Hangable (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data;

public interface Hangable extends BlockData {

    default boolean isHanging() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("hanging");
    }

    default void setHanging(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("hanging", value);
    }
}
