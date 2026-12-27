// Paper API 1.21.1 BigDripleaf (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

public interface BigDripleaf extends Dripleaf {

    enum Tilt { NONE, UNSTABLE, PARTIAL, FULL }

    default BigDripleaf.Tilt getTilt() {
        return BigDripleaf.Tilt.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("tilt").toUpperCase(java.util.Locale.ROOT));
    }

    default void setTilt(BigDripleaf.Tilt value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("tilt", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
