package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityInLevelCallback;

/**
 * 월드에 있는 엔티티의 {@code Entity.levelCallback}: 서버가 자리·지움을 스스로 따라가는 그 연결의 보기. 월드 밖 엔티티는 제 칸(처음 NULL, 플러그인이 바꿀 수 있다)이다.
 */
public record NmsLevelCallback(Entity entity) implements EntityInLevelCallback {

    /** 바닐라 {@code EntityInLevelCallback.NULL}(껍데기에만 있는 값이라 이름으로 읽는다). */
    public static EntityInLevelCallback none() {
        try {
            return (EntityInLevelCallback) EntityInLevelCallback.class.getField("NULL").get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 필드 리다이렉트({@code Entity.levelCallback} 읽기). */
    public static EntityInLevelCallback of(Entity self) { return self.furnaceLevelCallback(); }

    /** 서버는 자리가 바뀔 때 이미 칸을 옮겼다. */
    @Override
    public void onMove() {}

    /** Paper: 레벨에서 뺀다. */
    @Override
    public void onRemove(Entity.RemovalReason reason) { entity.setRemoved(reason); }
}
