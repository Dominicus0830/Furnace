package net.minecraft.world.entity.animal;

import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.compat.nms.NmsEntityOwner;

/** 고양이 길들임(FancyNpcs 가 월드 밖 고양이에 부른다). 서버 고양이가 하고(길들인 목표 다시 매김 포함) 월드 밖은 기록·재생. */
class Cat {

    /** Paper setTame(tame, applyTamingSideEffects). */
    public void setTame(boolean tame, boolean applyTamingSideEffects) {
        NmsEntityOwner.write(this, "Cat#setTame");
        var op = new EntityEdit.MobCall("tame", 0, tame, applyTamingSideEffects);
        if (furnaceNotInWorld()) furnaceDetachedOp("Cat#setTame", op);
        else furnaceEditOf("Cat#setTame", op);
    }
}
