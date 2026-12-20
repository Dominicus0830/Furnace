package net.minecraft.world.entity.projectile;

import net.minecraft.world.entity.Entity;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.compat.nms.NmsEntityOwner;

/** 화살 주인 정하기(Paper AbstractArrow#setOwner). 서버 화살이 하고 월드 밖은 기록·재생. */
class AbstractArrow {

    /** Paper setOwner(entity) = setOwner(entity, true). */
    public void setOwner(Entity entity) { setOwner(entity, true); }

    /** Paper setOwner(entity, resetPickup): 주인을 정하고, resetPickup 이면 주인이 플레이어일 때 줍기 금지를 허용으로 바꾼다. */
    public void setOwner(Entity entity, boolean resetPickup) {
        if (entity == null) return;   // 바닐라 Projectile.setOwner(null) 은 아무것도 안 하고, 줍기 바꾸기는 플레이어 주인에게만
        NmsEntityOwner.write(this, "AbstractArrow#setOwner");
        var op = new EntityEdit.OwnerCall(entity.getUUID(), true, resetPickup);
        if (furnaceNotInWorld()) furnaceDetachedOp("AbstractArrow#setOwner", op);
        else furnaceEditOf("AbstractArrow#setOwner", op);
    }
}
