// Paper API 1.21.1 PistonHead (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

public interface PistonHead extends TechnicalPiston {

    default boolean isShort() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("short");
    }

    default void setShort(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("short", value);
    }
}
