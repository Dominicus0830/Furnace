package org.bukkit.craftbukkit.entity;

/** TROPICAL_FISH 의 감싸개(Paper CraftTropicalFish). 변종은 정수 하나(무늬 하위 16비트·몸 색 16~23·무늬 색 24~31). */
public class CraftTropicalFish extends io.papermc.paper.entity.PaperSchoolableFish implements org.bukkit.entity.TropicalFish {

    public CraftTropicalFish(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftTropicalFish(server, entity)}. */
    public CraftTropicalFish(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.TropicalFish entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    /** Paper CraftPattern 의 데이터 값(Bukkit Pattern 순서 그대로). */
    private static final int[] DATA = {0, 256, 512, 768, 1024, 1280, 1, 257, 513, 769, 1025, 1281};

    private int variant() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::tropicalFishVariant, 0, "TropicalFish#getPackedVariant"); }

    private void setVariant(int v) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setTropicalFishVariant(v), "TropicalFish#setPackedVariant"); }

    // Paper 와 같은 정적 변환(열대어 양동이 메타가 함께 쓴다)
    public static org.bukkit.DyeColor getPatternColor(int data) { return org.bukkit.DyeColor.getByWoolData((byte) (data >> 24 & 255)); }

    public static org.bukkit.DyeColor getBodyColor(int data) { return org.bukkit.DyeColor.getByWoolData((byte) (data >> 16 & 255)); }

    public static org.bukkit.entity.TropicalFish.Pattern getPattern(int data) { return patternOf(data & 65535); }

    public static int getData(org.bukkit.DyeColor patternColor, org.bukkit.DyeColor bodyColor, org.bukkit.entity.TropicalFish.Pattern pattern) {
        return pack(bodyColor, patternColor, pattern);
    }

    private static int pack(org.bukkit.DyeColor body, org.bukkit.DyeColor patternColor, org.bukkit.entity.TropicalFish.Pattern pattern) {
        return DATA[pattern.ordinal()] | body.getWoolData() << 16 | patternColor.getWoolData() << 24;
    }

    @Override
    public org.bukkit.DyeColor getPatternColor() { return org.bukkit.DyeColor.getByWoolData((byte) (variant() >> 24 & 255)); }

    @Override
    public void setPatternColor(org.bukkit.DyeColor color) { setVariant(pack(getBodyColor(), color, getPattern())); }

    @Override
    public org.bukkit.DyeColor getBodyColor() { return org.bukkit.DyeColor.getByWoolData((byte) (variant() >> 16 & 255)); }

    @Override
    public void setBodyColor(org.bukkit.DyeColor color) { setVariant(pack(color, getPatternColor(), getPattern())); }

    @Override
    public org.bukkit.entity.TropicalFish.Pattern getPattern() { return patternOf(variant() & 65535); }

    @Override
    public void setPattern(org.bukkit.entity.TropicalFish.Pattern pattern) { setVariant(pack(getBodyColor(), getPatternColor(), pattern)); }

    private static org.bukkit.entity.TropicalFish.Pattern patternOf(int data) {
        var all = org.bukkit.entity.TropicalFish.Pattern.values();
        for (int i = 0; i < DATA.length; i++) if (DATA[i] == data) return all[i];
        return all[0];
    }
}
