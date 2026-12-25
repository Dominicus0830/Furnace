// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// fluid 레지스트리 1.21.3 의 5 종.
package org.bukkit;

public interface Fluid extends org.bukkit.util.OldEnum<Fluid>, org.bukkit.Keyed {

    Fluid EMPTY = org.bukkit.craftbukkit.CraftFluid.create("empty");
    Fluid WATER = org.bukkit.craftbukkit.CraftFluid.create("water");
    Fluid FLOWING_WATER = org.bukkit.craftbukkit.CraftFluid.create("flowing_water");
    Fluid LAVA = org.bukkit.craftbukkit.CraftFluid.create("lava");
    Fluid FLOWING_LAVA = org.bukkit.craftbukkit.CraftFluid.create("flowing_lava");

    /** 이름(상수 이름)으로 찾는다. 없으면 IllegalArgumentException, null 은 NullPointerException(열거형과 같다). */
    static Fluid valueOf(String name) { return org.bukkit.craftbukkit.CraftFluid.valueOf(name); }

    /** 선언 순서의 새 배열. */
    static Fluid[] values() { return org.bukkit.craftbukkit.CraftFluid.values(); }
}
