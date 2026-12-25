// 바닐라 Salmon: 떼 물고기, 무리 크기 상한 5.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Salmon")
public class Salmon extends AbstractSchoolingFish {
    public static final int DATA_TYPE = EntityDataIds.Salmon_DATA_TYPE;

    public Salmon(ChunkLevel level, int id) { super(EntityType.SALMON, level, id); }

    // TODO(1.21.3 엔티티 묶음): 크기 변종(small·medium·large) — 뽑기, 몸 크기, 저장, 양동이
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
