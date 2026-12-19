package net.minecraft.world.entity.monster;

import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.compat.nms.NmsEntityOwner;

/** 슬라임 크기 설정(FancyNpcs 가 월드 밖 슬라임에 부른다). 서버 슬라임이 하고 월드 밖은 기록·재생. */
class Slime {

    /** 바닐라 setSize(size, updateHealth): 1~127 로 잘라 크기·속성을 바꾸고 체력 다시 채우기는 updateHealth 일 때. */
    public void setSize(int size, boolean updateHealth) {
        NmsEntityOwner.write(this, "Slime#setSize");
        var op = new EntityEdit.MobCall("slimeSize", size, updateHealth, false);
        if (furnaceNotInWorld()) furnaceDetachedOp("Slime#setSize", op);
        else furnaceEditOf("Slime#setSize", op);
    }
}
