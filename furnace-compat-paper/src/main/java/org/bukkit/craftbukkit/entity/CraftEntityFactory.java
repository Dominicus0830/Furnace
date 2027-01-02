package org.bukkit.craftbukkit.entity;

import net.minecraft.nbt.CompoundTag;
import org.bukkit.entity.EntityFactory;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;

/** Paper CraftEntityFactory: SNBT 문자열에서 엔티티 스냅샷을 만든다. */
public class CraftEntityFactory implements EntityFactory {

    private static final CraftEntityFactory instance = new CraftEntityFactory();

    private CraftEntityFactory() {}

    @Override
    public EntitySnapshot createEntitySnapshot(String input) throws IllegalArgumentException {
        com.google.common.base.Preconditions.checkArgument(input != null, "Input string cannot be null");
        CompoundTag tag;
        try {
            tag = CompoundTag.fromFurnace(org.domi.furnace.api.nbt.NbtCompound.parse(input));
        } catch (org.domi.furnace.api.nbt.SnbtParseException e) {
            throw new IllegalArgumentException("Could not parse Entity: " + input, e);
        }
        net.minecraft.world.entity.EntityType<?> internal = net.minecraft.world.entity.EntityType.furnaceBy(tag).orElse(null);
        if (internal == null) throw new IllegalArgumentException("Could not parse Entity: " + input);
        EntityType type = EntityType.fromKey(net.minecraft.world.entity.EntityType.getKey(internal).toString());
        return CraftEntitySnapshot.create(tag, type);
    }

    public static CraftEntityFactory instance() { return instance; }
}
