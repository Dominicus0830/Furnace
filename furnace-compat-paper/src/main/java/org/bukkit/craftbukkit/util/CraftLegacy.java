// Paper CraftLegacy 의 옛 재료 → 현대 재료 정적 메서드(변환 표는 compat.paper.LegacyMaterials).
package org.bukkit.craftbukkit.util;

import org.bukkit.Material;
import org.bukkit.material.MaterialData;
import org.domi.furnace.compat.paper.LegacyMaterials;

public final class CraftLegacy {

    private CraftLegacy() {}

    /** 옛 상수(데이터 0)의 현대 상수. 현대 상수면 그대로. */
    public static Material fromLegacy(Material material) { return LegacyMaterials.fromLegacy(material); }

    /** 옛 종류·데이터 값의 현대 상수. */
    public static Material fromLegacy(MaterialData material) { return LegacyMaterials.fromLegacy(material, false); }
}
