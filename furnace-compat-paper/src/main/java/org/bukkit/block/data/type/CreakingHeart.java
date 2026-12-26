// Paper API 1.21.4 CreakingHeart: 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Orientable;
import org.domi.furnace.compat.paper.CompatBlockData;

public interface CreakingHeart extends Orientable {

    default boolean isActive() { return Boolean.parseBoolean(((CompatBlockData) this).rawProp("active")); }

    default void setActive(boolean active) { ((CompatBlockData) this).setRawProp("active", Boolean.toString(active)); }

    default boolean isNatural() { return Boolean.parseBoolean(((CompatBlockData) this).rawProp("natural")); }

    default void setNatural(boolean natural) { ((CompatBlockData) this).setRawProp("natural", Boolean.toString(natural)); }
}
