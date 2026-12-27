package org.bukkit.craftbukkit.entity;

/** MOOSHROOM 의 감싸개(Paper CraftMushroomCow 이름·상위). */
public class CraftMushroomCow extends org.bukkit.craftbukkit.entity.CraftCow implements org.bukkit.entity.MushroomCow, io.papermc.paper.entity.PaperShearable {

    public CraftMushroomCow(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftMushroomCow(server, entity)}. */
    public CraftMushroomCow(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.MushroomCow entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override
    public org.bukkit.entity.MushroomCow.Variant getVariant() {
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::mushroomCowBrown, false, "MushroomCow#getVariant")
                ? org.bukkit.entity.MushroomCow.Variant.BROWN : org.bukkit.entity.MushroomCow.Variant.RED;
    }

    @Override
    public void setVariant(org.bukkit.entity.MushroomCow.Variant variant) {
        com.google.common.base.Preconditions.checkArgument(variant != null, "Variant cannot be null");
        boolean brown = variant == org.bukkit.entity.MushroomCow.Variant.BROWN;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setMushroomCowBrown(brown), "MushroomCow#setVariant");
    }

    private java.util.List<java.util.Map.Entry<String, Integer>> stew() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::mushroomCowStew, null, "MushroomCow#stew"); }

    /** 1.20.1: 다음 스튜의 효과는 하나다(서버 값의 첫 항목). */
    private java.util.Map.Entry<String, Integer> first() {
        var s = stew();
        return s == null || s.isEmpty() ? null : s.get(0);
    }

    private void storeStew(java.util.List<java.util.Map.Entry<String, Integer>> next) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setMushroomCowStew(next), "MushroomCow#setStewEffect");
    }

    @Override
    public int getStewEffectDuration() {
        var e = first();
        return e == null ? 0 : e.getValue();
    }

    @Override
    public void setStewEffectDuration(int duration) {
        var e = first();
        if (e != null) storeStew(java.util.List.of(java.util.Map.entry(e.getKey(), duration)));
    }

    @Override
    public org.bukkit.potion.PotionEffectType getStewEffectType() {
        var e = first();
        return e == null ? null : org.bukkit.potion.PotionEffectType.fromKey(e.getKey());
    }

    @Override
    public void setStewEffect(org.bukkit.potion.PotionEffectType type) {
        storeStew(type == null ? null : java.util.List.of(java.util.Map.entry(type.getKey().toString(), getStewEffectDuration())));
    }
}
