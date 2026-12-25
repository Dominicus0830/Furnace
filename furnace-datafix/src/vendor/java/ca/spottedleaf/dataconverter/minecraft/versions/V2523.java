package ca.spottedleaf.dataconverter.minecraft.versions;

import ca.spottedleaf.dataconverter.minecraft.MCVersions;
import ca.spottedleaf.dataconverter.minecraft.converters.attributes.ConverterAbstractOldAttributesRename;
import com.google.common.collect.ImmutableMap;
import java.util.HashMap;
import java.util.Map;

public final class V2523 {

    private static final int VERSION = MCVersions.V20W13B + 2;

    private static final Map<String, String> RENAMES = new HashMap<>(
            ImmutableMap.<String, String>builder()
                    .put("generic.maxHealth", "minecraft:max_health")
                    .put("Max Health", "minecraft:max_health")
                    .put("zombie.spawnReinforcements", "minecraft:spawn_reinforcements")
                    .put("Spawn Reinforcements Chance", "minecraft:spawn_reinforcements")
                    .put("horse.jumpStrength", "minecraft:horse.jump_strength")
                    .put("Jump Strength", "minecraft:horse.jump_strength")
                    .put("generic.followRange", "minecraft:follow_range")
                    .put("Follow Range", "minecraft:follow_range")
                    .put("generic.knockbackResistance", "minecraft:knockback_resistance")
                    .put("Knockback Resistance", "minecraft:knockback_resistance")
                    .put("generic.movementSpeed", "minecraft:movement_speed")
                    .put("Movement Speed", "minecraft:movement_speed")
                    .put("generic.flyingSpeed", "minecraft:flying_speed")
                    .put("Flying Speed", "minecraft:flying_speed")
                    .put("generic.attackDamage", "minecraft:attack_damage")
                    .put("generic.attackKnockback", "minecraft:attack_knockback")
                    .put("generic.attackSpeed", "minecraft:attack_speed")
                    .put("generic.armorToughness", "minecraft:armor_toughness")
                    .build()
    );

    public static void register() {
        ConverterAbstractOldAttributesRename.register(VERSION, RENAMES::get);
    }

    private V2523() {}
}
