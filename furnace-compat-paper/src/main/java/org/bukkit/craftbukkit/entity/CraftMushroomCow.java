package org.bukkit.craftbukkit.entity;

/** MOOSHROOM 의 감싸개(Paper CraftMushroomCow 이름·상위). */
public class CraftMushroomCow extends org.bukkit.craftbukkit.entity.CraftAbstractCow implements org.bukkit.entity.MushroomCow, io.papermc.paper.entity.PaperShearable {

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

    @Override public boolean hasEffectsForNextStew() { var s = stew(); return s != null && !s.isEmpty(); }

    @Override
    public java.util.List<org.bukkit.potion.PotionEffect> getEffectsForNextStew() {
        var s = stew();
        if (s == null) return java.util.List.of();
        java.util.List<org.bukkit.potion.PotionEffect> out = new java.util.ArrayList<>();
        for (var e : s) out.add(new org.bukkit.potion.PotionEffect(effectType(e.getKey()), e.getValue(), 0, false, true, true));
        return java.util.List.copyOf(out);
    }

    private static org.bukkit.potion.PotionEffectType effectType(String key) {
        org.bukkit.potion.PotionEffectType t = org.bukkit.potion.PotionEffectType.fromKey(key);
        if (t == null) throw new org.domi.furnace.compat.paper.UnsupportedFeature("PotionEffectType " + key, "kind is not in the Bukkit effect list (data pack or plugin effect)");
        return t;
    }

    @Override
    public boolean addEffectToNextStew(org.bukkit.potion.PotionEffect effect, boolean overwrite) {
        com.google.common.base.Preconditions.checkArgument(effect != null, "PotionEffect cannot be null");
        return addEffectToNextStew(io.papermc.paper.potion.SuspiciousEffectEntry.create(effect.getType(), effect.getDuration()), overwrite);
    }

    @Override
    public boolean addEffectToNextStew(io.papermc.paper.potion.SuspiciousEffectEntry entry, boolean overwrite) {
        com.google.common.base.Preconditions.checkArgument(entry != null, "SuspiciousEffectEntry cannot be null");
        if (!overwrite && hasEffectForNextStew(entry.effect())) return false;
        var cur = stew();
        java.util.List<java.util.Map.Entry<String, Integer>> next = cur == null ? new java.util.ArrayList<>() : new java.util.ArrayList<>(cur);
        String key = entry.effect().getKey().toString();
        next.removeIf(e -> e.getKey().equals(key));
        next.add(java.util.Map.entry(key, entry.duration()));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setMushroomCowStew(next), "MushroomCow#addEffectToNextStew");
        return true;
    }

    @Override
    public boolean removeEffectFromNextStew(org.bukkit.potion.PotionEffectType type) {
        com.google.common.base.Preconditions.checkArgument(type != null, "potionEffectType cannot be null");
        if (!hasEffectForNextStew(type)) return false;
        String key = type.getKey().toString();
        java.util.List<java.util.Map.Entry<String, Integer>> next = new java.util.ArrayList<>(stew());
        next.removeIf(e -> e.getKey().equals(key));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setMushroomCowStew(next), "MushroomCow#removeEffectFromNextStew");
        return true;
    }

    @Override
    public boolean hasEffectForNextStew(org.bukkit.potion.PotionEffectType type) {
        com.google.common.base.Preconditions.checkArgument(type != null, "potionEffectType cannot be null");
        var s = stew();
        if (s == null) return false;
        String key = type.getKey().toString();
        for (var e : s) if (e.getKey().equals(key)) return true;
        return false;
    }

    @Override public void clearEffectsForNextStew() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setMushroomCowStew(null), "MushroomCow#clearEffectsForNextStew"); }

    @Override
    public java.util.List<io.papermc.paper.potion.SuspiciousEffectEntry> getStewEffects() {
        var s = stew();
        if (s == null) return java.util.List.of();
        java.util.List<io.papermc.paper.potion.SuspiciousEffectEntry> out = new java.util.ArrayList<>();
        for (var e : s) out.add(io.papermc.paper.potion.SuspiciousEffectEntry.create(effectType(e.getKey()), e.getValue()));
        return java.util.Collections.unmodifiableList(out);
    }

    @Override
    public void setStewEffects(java.util.List<io.papermc.paper.potion.SuspiciousEffectEntry> effects) {
        java.util.List<java.util.Map.Entry<String, Integer>> next = null;
        if (!effects.isEmpty()) {
            next = new java.util.ArrayList<>();
            for (var e : effects) next.add(java.util.Map.entry(e.effect().getKey().toString(), e.duration()));
        }
        var fin = next;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setMushroomCowStew(fin), "MushroomCow#setStewEffects");
    }
}
