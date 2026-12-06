// 생물(플레이어 포함)이 체력을 되찾기 직전(Paper LivingEntity.heal 의 EntityRegainHealthEvent)에 그 생물의 region 스레드에서 불린다.
// 취소하면 회복하지 않고, 양을 바꾸면 그만큼 회복한다(지금 체력 + 양, 최대 체력으로 자름). 월드에 들어가기 전 생물은 내지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityRegainHealthEvent extends EntityEvent implements Cancellable {

    private double amount;
    private final RegainReason reason;
    private final boolean fastRegen;
    private boolean cancelled;

    public EntityRegainHealthEvent(Entity entity, double amount, RegainReason reason, boolean fastRegen) {
        super(entity);
        this.amount = amount;
        this.reason = reason;
        this.fastRegen = fastRegen;
    }

    /** 되찾을 양. */
    public double amount() { return amount; }

    public void amount(double amount) { this.amount = amount; }

    /** 되찾는 까닭(Bukkit RegainReason 과 같은 이름). */
    public RegainReason reason() { return reason; }

    /** 포화로 빨리 회복하는 중인가(배고픔 20 + 포화 — FoodData 의 빠른 회복). */
    public boolean fastRegen() { return fastRegen; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** 회복 까닭. */
    public enum RegainReason {
        /** 평화로움 자연 회복, 위더·알레이·말의 저절로 회복. */
        REGEN,
        /** 배고픔이 차서 회복(플레이어). */
        SATIATED,
        /** 먹이를 먹어 회복(말·라마·낙타·늑대·고양이). */
        EATING,
        /** 엔드 수정(엔더 드래곤). */
        ENDER_CRYSTAL,
        /** 즉시 치유(물약·화살·구름). */
        MAGIC,
        /** 재생 효과. */
        MAGIC_REGEN,
        /** 위더가 태어나며 차오름. */
        WITHER_SPAWN,
        /** 위더 해골로 죽인 위더. */
        WITHER,
        /** 그 밖(플러그인·철 골렘 수리 등). */
        CUSTOM
    }
}
