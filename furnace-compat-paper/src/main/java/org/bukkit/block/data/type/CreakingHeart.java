// Paper API 1.21.3 CreakingHeart: 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Orientable;

public interface CreakingHeart extends Orientable {

    enum Creaking { DISABLED, DORMANT, ACTIVE }

    default CreakingHeart.Creaking getCreaking() {
        return CreakingHeart.Creaking.valueOf(((org.domi.furnace.compat.paper.CompatBlockData) this).rawProp("creaking").toUpperCase(java.util.Locale.ROOT));
    }

    default void setCreaking(CreakingHeart.Creaking value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setRawProp("creaking", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
