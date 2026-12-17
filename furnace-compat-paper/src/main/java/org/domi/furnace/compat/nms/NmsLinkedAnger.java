package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.AngerManagement;

/**
 * 바닐라 {@code Warden.angerManagement}(2026-12-17): 생성자는 껍데기의 Paper 몸통이고, 분노 표는 서버 워든이 들고 있어 공개 메서드는 월드에 있는 워든이면
 * 서버 분노 관리의 같은 이름 메서드로 간다(Paper 의 {@code increaseAngerAt}·{@code getEntityAngryAt} 등 워든 몸통이 이 보기로 서버 값을 읽고 쓴다).
 * 아직 월드에 없는 워든은 껍데기 자신의 표로 돈다(식히는 tick 만 서버 레벨이 필요해 건너뛴다) — 넣을 때 그 표를 옮기지는 않는다.
 */
public final class NmsLinkedAnger extends AngerManagement {

    private final Mob warden;

    public NmsLinkedAnger(Mob warden) {
        super(e -> true, List.of());
        this.warden = warden;
    }

    private boolean linked() { return warden != null && warden.furnaceHandleOrNull() != null; }

    private Object edit(String what, String op, Entity target, int amount) {
        return warden.furnaceAngerEdit(what, op, target == null ? null : target.getUUID(), amount);
    }

    @Override
    public void tick(ServerLevel level, Predicate<Entity> stillValid) {
        if (!linked()) return; // 월드 밖 워든은 식힐 시간이 없다(Paper 의 tick 은 서버 레벨 몸통이라 껍데기에서 던진다)
        edit("AngerManagement#tick", "tick", null, 0);
    }

    @Override
    public int increaseAnger(Entity entity, int amount) {
        if (!linked()) return super.increaseAnger(entity, amount);
        return (Integer) edit("AngerManagement#increaseAnger", "increase", entity, amount);
    }

    @Override
    public void clearAnger(Entity entity) {
        if (!linked()) { super.clearAnger(entity); return; }
        edit("AngerManagement#clearAnger", "clear", entity, 0);
    }

    @Override
    public int getActiveAnger(Entity entity) {
        if (!linked()) return super.getActiveAnger(entity);
        return (Integer) edit("AngerManagement#getActiveAnger", "active", entity, 0);
    }

    @Override
    public Optional<LivingEntity> getActiveEntity() {
        if (!linked()) return super.getActiveEntity();
        UUID id = (UUID) edit("AngerManagement#getActiveEntity", "activeEntity", null, 0);
        if (id == null) return Optional.empty();
        return warden.level() instanceof ServerLevel l && l.getEntity(id) instanceof LivingEntity le ? Optional.of(le) : Optional.empty();
    }
}
