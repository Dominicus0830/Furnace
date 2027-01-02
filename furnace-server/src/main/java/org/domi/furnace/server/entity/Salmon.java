// 바닐라 Salmon: 떼 물고기, 무리 크기 상한 5.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Salmon")
public class Salmon extends AbstractSchoolingFish implements ImplicitComponents {
    public static final int DATA_TYPE = EntityDataIds.Salmon_DATA_TYPE;

    public Salmon(ChunkLevel level, int id) { super(EntityType.SALMON, level, id); }

    private static final String[] VARIANTS = {"small", "medium", "large"};

    /** 크기 변종의 저장 이름. 1.21.4 부터 메타데이터는 번호(범위 밖은 끝값)이고 저장은 이름 그대로다. */
    public String variant() { return VARIANTS[Math.max(0, Math.min((Integer) entityData.get(DATA_TYPE), VARIANTS.length - 1))]; }

    public void setVariant(String name) {
        entityData.set(DATA_TYPE, name.equals("small") ? 0 : name.equals("large") ? 2 : 1);
    }

    public float getSalmonScale() {
        return switch (variant()) {
            case "small" -> 0.5F;
            case "large" -> 1.5F;
            default -> 1.0F;
        };
    }

    @Override
    public Object componentValue(String id) {
        return switch (id) {
            case "minecraft:salmon/size" -> variant();
            default -> null;
        };
    }

    @Override
    public void applyImplicitComponents(java.util.function.Function<String, Object> components) {
        if (components.apply("minecraft:salmon/size") instanceof String s) setVariant(s);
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
        return org.domi.furnace.server.item.ItemTools.with(Bucketable.saveDefaultDataToBucketTag(this, bucket), "minecraft:salmon/size", variant());
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_TYPE, SetEntityData.SERIALIZER_INT, 1);
    }

    @Override public int getMaxSchoolSize() { return 5; }

    @Override public String getAmbientSound() { return "entity.salmon.ambient"; }

    @Override protected String getDeathSound() { return "entity.salmon.death"; }

    @Override protected String getHurtSound(Damage source) { return "entity.salmon.hurt"; }

    @Override protected String getFlopSound() { return "entity.salmon.flop"; }

    @Override public ItemStack getBucketItemStack() { return stackOf("salmon_bucket"); }
}
