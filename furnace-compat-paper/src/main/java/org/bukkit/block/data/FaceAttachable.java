// Paper API 1.21.1 FaceAttachable (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data;

public interface FaceAttachable extends BlockData {

    enum AttachedFace { FLOOR, WALL, CEILING }

    default FaceAttachable.AttachedFace getAttachedFace() {
        return FaceAttachable.AttachedFace.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("face").toUpperCase(java.util.Locale.ROOT));
    }

    default void setAttachedFace(FaceAttachable.AttachedFace value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("face", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
