package org.bukkit.craftbukkit.damage;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.damage.DamageEffect;

/** Paper CraftDamageEffect: 맞을 때 나는 소리(바닐라 DamageEffects 6종). */
public class CraftDamageEffect implements DamageEffect {

    private static final String[][] EFFECTS = {
            {"hurt", "entity.player.hurt"}, {"thorns", "enchant.thorns.hit"}, {"drowning", "entity.player.hurt_drown"},
            {"burning", "entity.player.hurt_on_fire"}, {"poking", "entity.player.hurt_sweet_berry_bush"}, {"freezing", "entity.player.hurt_freeze"}};

    private final String name;
    private final String sound;

    private CraftDamageEffect(String name, String sound) {
        this.name = name;
        this.sound = sound;
    }

    @Override public Sound getSound() { return Registry.SOUNDS.get(NamespacedKey.minecraft(sound)); }

    public String getSerializedName() { return name; }

    /** 직렬화 이름(hurt·thorns·drowning·burning·poking·freezing, 대소문자 무시)으로 찾는다. 없으면 null. */
    public static DamageEffect getById(String id) {
        for (String[] e : EFFECTS) if (e[0].equalsIgnoreCase(id)) return new CraftDamageEffect(e[0], e[1]);
        return null;
    }

    @Override public boolean equals(Object o) { return o instanceof CraftDamageEffect c && c.name.equals(name); }

    @Override public int hashCode() { return name.hashCode(); }
}
