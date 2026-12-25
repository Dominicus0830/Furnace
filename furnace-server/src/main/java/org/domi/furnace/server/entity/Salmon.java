// 바닐라 Salmon: 떼 물고기, 무리 크기 상한 5.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Salmon")
public class Salmon extends AbstractSchoolingFish {
    public static final int DATA_TYPE = EntityDataIds.Salmon_DATA_TYPE;

    public Salmon(ChunkLevel level, int id) { super(EntityType.SALMON, level, id); }

    /** 크기 변종의 저장 이름(small·medium·large). 모르는 이름은 medium. */
    public String variant() { return (String) entityData.get(DATA_TYPE); }

    public void setVariant(String name) {
        entityData.set(DATA_TYPE, name.equals("small") || name.equals("large") ? name : "medium");
    }

    public float getSalmonScale() {
        return switch (variant()) {
            case "small" -> 0.5F;
            case "large" -> 1.5F;
            default -> 1.0F;
        };
    }

    @Override
    protected void onSyncedDataUpdated(int index) {
        super.onSyncedDataUpdated(index);
        if (index == DATA_TYPE) refreshDimensions();
    }

    @Override
    protected void refreshDimensions() {
        float s = getSalmonScale();
        setDimensions(EntityType.SALMON.width() * s, EntityType.SALMON.height() * s, EntityType.SALMON.eyeHeight() * s);
    }

    /** Salmon.finalizeSpawn: 크기를 30:50:15 로 먼저 뽑는다(몹 자신의 난수). */
    @Override
    public SchoolSpawnGroupData finalizeSpawn(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty, SchoolSpawnGroupData data) {
        int roll = random.nextInt(30 + 50 + 15);
        setVariant(roll < 30 ? "small" : roll < 80 ? "medium" : "large");
        return super.finalizeSpawn(r, difficulty, data);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("type", variant());
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.tags().get("type") instanceof String s ? s : "medium");
    }

    @Override
    public ItemStack saveToBucketTag(ItemStack bucket) {
        ItemStack s = Bucketable.saveDefaultDataToBucketTag(this, bucket);
        NbtCompound tag = Bucketable.bucketTag(s);
        tag.putString("type", variant());
        return Bucketable.withBucketTag(s, tag);
    }

    @Override
    public void loadFromBucketTag(NbtCompound tag) {
        Bucketable.loadDefaultDataFromBucketTag(this, tag);
        setVariant(tag.tags().get("type") instanceof String s ? s : "medium");
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_TYPE, SetEntityData.SERIALIZER_STRING, "medium");
    }

    /** 크기 변종 이름(small·medium·large). 전리품 조건이 읽는다. */
    String variantName() { return (String) entityData.get(DATA_TYPE); }

    @Override public int getMaxSchoolSize() { return 5; }

    @Override public String getAmbientSound() { return "entity.salmon.ambient"; }

    @Override protected String getDeathSound() { return "entity.salmon.death"; }

    @Override protected String getHurtSound(Damage source) { return "entity.salmon.hurt"; }

    @Override protected String getFlopSound() { return "entity.salmon.flop"; }

    @Override public ItemStack getBucketItemStack() { return stackOf("salmon_bucket"); }
}
