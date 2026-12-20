package net.minecraft.world.entity.projectile;

import net.minecraft.world.entity.Entity;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.compat.nms.NmsEntityOwner;

/** 발사체 주인 정하기(바닐라 Projectile#setOwner). 서버 발사체가 하고 월드 밖은 기록·재생. */
class Projectile {

    /** 바닐라 setOwner: null 이면 아무것도 안 하고, 아니면 주인 UUID 와 캐시를 바꾼다. */
    public void setOwner(Entity entity) {
        if (entity == null) return;
        NmsEntityOwner.write(this, "Projectile#setOwner");
        var op = new EntityEdit.OwnerCall(entity.getUUID(), false, false);
        if (furnaceNotInWorld()) furnaceDetachedOp("Projectile#setOwner", op);
        else furnaceEditOf("Projectile#setOwner", op);
    }
}
