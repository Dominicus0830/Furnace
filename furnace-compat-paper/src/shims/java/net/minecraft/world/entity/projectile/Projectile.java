package net.minecraft.world.entity.projectile;

import net.minecraft.world.entity.Entity;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;
import org.domi.furnace.compat.nms.NmsEntityOwner;

/** 발사체 주인 정하기(바닐라 Projectile#setOwner). 서버 발사체가 하고 월드 밖은 기록·재생. */
class Projectile {

    /**
     * Paper {@code owner} 참조가 쥔 객체 몫: setOwner 로 받은 주인 엔티티 객체. Paper getOwner 는 참조가 쥔 객체가 지워지지 않았으면 그것을 주므로
     * 아직 월드에 없는 주인(레벨에서 UUID 로 못 찾는다)도 같은 객체를 돌려주려고 둔다. 주인 UUID 가 바뀌었으면 쓰지 않는다({@code NmsEntityReferences#projectileOwner}).
     */
    private volatile Entity furnaceOwnerObject;

    /** 호환 모듈 전용: setOwner 로 받은 주인 객체(없으면 null). */
    public Entity furnaceOwnerObject() { return furnaceOwnerObject; }

    public void furnaceOwnerObject(Entity value) { furnaceOwnerObject = value; }

    /** 바닐라 setOwner: null 이면 아무것도 안 하고, 아니면 주인 UUID 와 캐시를 바꾼다. */
    public void setOwner(Entity entity) {
        if (entity == null) return;
        NmsEntityOwner.write(this, "Projectile#setOwner");
        var op = new EntityEdit.OwnerCall(entity.getUUID(), false, false);
        if (furnaceNotInWorld()) furnaceDetachedOp("Projectile#setOwner", op);
        else furnaceEditOf("Projectile#setOwner", op);
        furnaceOwnerObject = entity;
    }

    /** 바닐라 1.21.3: 주인을 UUID 로 바꾸고 레벨에서 찾아 둔다(서버 발사체가 찾는다). */
    protected void setOwnerThroughUUID(java.util.UUID uuid) {
        NmsEntityOwner.write(this, "Projectile#setOwnerThroughUUID");
        var op = new EntityEdit.OwnerCall(uuid, false, false);
        if (furnaceNotInWorld()) furnaceDetachedOp("Projectile#setOwnerThroughUUID", op);
        else furnaceEditOf("Projectile#setOwnerThroughUUID", op);
        furnaceOwnerObject = null;
    }

    /** Paper restoreFrom: 주인 UUID 는 저장 데이터가 옮기고, 아직 월드에 없는 주인도 찾도록 주인 객체를 함께 옮긴다. */
    @Override
    public void restoreFrom(Entity original) {
        super.restoreFrom(original);
        if (original instanceof Projectile p) furnaceOwnerObject = p.furnaceOwnerObject;
    }
}
