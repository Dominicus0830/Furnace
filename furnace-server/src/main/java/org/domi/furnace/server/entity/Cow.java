// 바닐라 Cow: 기후 변종(cow_variant)을 가진 소.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Cow")
public class Cow extends AbstractCow implements ImplicitComponents {
    public static final int DATA_VARIANT_ID = EntityDataIds.Cow_DATA_VARIANT_ID;

    public Cow(ChunkLevel level, int id) { super(EntityType.COW, level, id); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VARIANT_ID, SetEntityData.SERIALIZER_COW_VARIANT, SpawnVariants.defaultIndex(SpawnVariants.COW, "minecraft:temperate"));
    }

    public int variant() { return (Integer) entityData.get(DATA_VARIANT_ID); }

    public void setVariant(int v) { entityData.set(DATA_VARIANT_ID, v); }

    @Override
    public GroupData finalizeSpawn(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty, GroupData data) {
        int v = SpawnVariants.select(level, SpawnVariants.COW, blockPosition(), r);
        if (v >= 0) setVariant(v);
        return super.finalizeSpawn(r, difficulty, data);
    }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) {
        Cow child = new Cow(level, level.nextEntityId());
        if (partner instanceof Cow p) child.setVariant(random.nextBoolean() ? variant() : p.variant());
        return child;
    }

    @Override
    public Object componentValue(String id) {
        return switch (id) {
            case "minecraft:cow/variant" -> SpawnVariants.idAt(SpawnVariants.COW, variant(), "minecraft:temperate");
            default -> null;
        };
    }

    @Override
    public void applyImplicitComponents(java.util.function.Function<String, Object> components) {
        int v = SpawnVariants.componentIndex(SpawnVariants.COW, components.apply("minecraft:cow/variant"));
        if (v >= 0) setVariant(v);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("variant", SpawnVariants.idAt(SpawnVariants.COW, variant(), "minecraft:temperate"));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.tags().get("variant") instanceof String s) {
            int i = SpawnVariants.indexOf(SpawnVariants.COW, s);
            if (i >= 0) setVariant(i);
        }
    }
}
