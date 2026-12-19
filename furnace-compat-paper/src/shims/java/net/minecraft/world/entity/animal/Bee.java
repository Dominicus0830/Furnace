package net.minecraft.world.entity.animal;

import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.compat.nms.NmsEntityOwner;

/** 벌 구르기 표시(FancyNpcs 가 월드 밖 벌에 부른다). 서버 벌이 하고 월드 밖은 기록·재생. */
class Bee {

    /** Paper setRolling(rolling): 구르기 깃발(고정 값이 있으면 그 값). */
    public void setRolling(boolean rolling) {
        NmsEntityOwner.write(this, "Bee#setRolling");
        var op = new EntityEdit.MobCall("beeRolling", 0, rolling, false);
        if (furnaceNotInWorld()) furnaceDetachedOp("Bee#setRolling", op);
        else furnaceEditOf("Bee#setRolling", op);
    }
}
