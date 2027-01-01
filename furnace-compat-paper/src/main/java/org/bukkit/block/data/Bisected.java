package org.bukkit.block.data;

/** 위·아래 반쪽(half)이 있는 블록(계단·긴 식물 등). 긴 식물의 upper·lower 는 TOP·BOTTOM 으로 본다. */
public interface Bisected extends BlockData {
    enum Half { TOP, BOTTOM }
    default Half getHalf() {
        String v = ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("half");
        return (v.equals("top") || v.equals("upper")) ? Half.TOP : Half.BOTTOM;
    }
    default void setHalf(Half half) {
        java.util.Objects.requireNonNull(half, "half");
        java.util.List<String> allowed = ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).propValues("half");
        String want = half == Half.TOP ? "top" : "bottom";
        if (!allowed.contains(want)) want = half == Half.TOP ? "upper" : "lower";
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("half", want);
    }
}
