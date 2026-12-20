package net.minecraft.world.entity.vehicle;

import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnSpawner;
import org.domi.furnace.compat.nms.NmsEntityOwner;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/** 스포너 수레의 스포너(바닐라 {@code getSpawner}): 수레마다 같은 보기 객체, 서버 수레의 BaseSpawner 에 묶인다. */
class MinecartSpawner {

    /** 스포너 보기(한 번 만든다 — 바닐라 {@code spawner} 필드처럼 같은 객체). */
    private volatile net.minecraft.world.level.BaseSpawner furnaceSpawner;

    /** Paper getSpawner(): 서버 수레의 스포너에 묶인 보기(월드 밖 수레는 칸 값·기록으로 돈다). */
    public net.minecraft.world.level.BaseSpawner getSpawner() {
        NmsEntityOwner.read(this, "MinecartSpawner#getSpawner");
        var s = furnaceSpawner;
        if (s == null) {
            synchronized (this) {
                s = furnaceSpawner;
                if (s == null) furnaceSpawner = s = org.domi.furnace.compat.nms.NmsLinkedSpawner.of(this::furnaceSpawnerDetached, this::furnaceSpawnerEdit);
            }
        }
        return s;
    }

    /** 호환 모듈 전용({@link org.domi.furnace.compat.nms.NmsLinkedSpawner}): 아직 월드에 없는 수레인가. */
    public boolean furnaceSpawnerDetached() { return furnaceNotInWorld(); }

    /**
     * 호환 모듈 전용: 수레 스포너의 조작 하나(op 는 EntityEdit.OnSpawner). 월드에 있으면 서버가 하고, 월드 밖이면 값을 바꾸는 조작({@code setInt}·{@code setEntityId}·
     * {@code delay}·{@code load}·{@code setNext}·{@code setPotentials})은 기록해 넣을 때 재생하고 나머지는 UnsupportedNmsCall.
     */
    public Object furnaceSpawnerEdit(String what, OnSpawner op) {
        if (!furnaceNotInWorld()) return furnaceEditOf(what, op);
        switch (op.op()) {
            case "setInt", "setEntityId", "delay", "load", "setNext", "setPotentials" -> {
                furnaceDetachedOp(what, op);
                return null;
            }
            default -> throw new UnsupportedNmsCall(what, "the spawner of a minecart that is not in a world cannot " + op.op());
        }
    }
}
