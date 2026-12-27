// Paper API 1.21.1 Switch (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.FaceAttachable;
import org.bukkit.block.data.Powerable;

public interface Switch extends Directional, FaceAttachable, Powerable {

    enum Face { FLOOR, WALL, CEILING }

    default Switch.Face getFace() {
        return Switch.Face.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("face").toUpperCase(java.util.Locale.ROOT));
    }

    default void setFace(Switch.Face value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("face", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
