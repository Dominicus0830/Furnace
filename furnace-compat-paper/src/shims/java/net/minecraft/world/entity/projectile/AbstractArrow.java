package net.minecraft.world.entity.projectile;

import net.minecraft.world.entity.Entity;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.compat.nms.NmsEntityOwner;

/** 화살 주인 정하기(Paper AbstractArrow#setOwner). 서버 화살이 하고 월드 밖은 기록·재생. */
class AbstractArrow {

    /** Paper setOwner: 주인을 정하고, 주인이 플레이어면 줍기도 바꾼다(크리에이티브면 크리에이티브만, 아니면 누구나). */
    @Override
    public void setOwner(Entity entity) {
        if (entity == null) return;   // 바닐라 Projectile.setOwner(null) 은 아무것도 안 하고, 줍기 바꾸기는 플레이어 주인에게만
        NmsEntityOwner.write(this, "AbstractArrow#setOwner");
        var op = new EntityEdit.OwnerCall(entity.getUUID());
        if (furnaceNotInWorld()) furnaceDetachedOp("AbstractArrow#setOwner", op);
        else furnaceEditOf("AbstractArrow#setOwner", op);
    }
}
