// Paper API 1.21.1 Bell (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Powerable;

public interface Bell extends Directional, Powerable {

    enum Attachment { FLOOR, CEILING, SINGLE_WALL, DOUBLE_WALL }

    default Bell.Attachment getAttachment() {
        return Bell.Attachment.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("attachment").toUpperCase(java.util.Locale.ROOT));
    }

    default void setAttachment(Bell.Attachment value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("attachment", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
