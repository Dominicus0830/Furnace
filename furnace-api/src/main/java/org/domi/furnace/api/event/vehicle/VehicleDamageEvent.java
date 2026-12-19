// 보트·광산 수레가 피해를 받을 때(피해량이 쌓이기 전) 그 엔티티를 가진 region 스레드에서 불린다. 취소하면 피해가 없다. 피해량을 바꿀 수 있다(Paper VehicleDamageEvent).
package org.domi.furnace.api.event.vehicle;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class VehicleDamageEvent extends VehicleEvent implements Cancellable {

    private final Entity attacker;
    private double damage;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** @param attacker 때린 엔티티(없으면 null) */
    public VehicleDamageEvent(Entity vehicle, Entity attacker, double damage) {
        super(vehicle);
        this.attacker = attacker;
        this.damage = damage;
    }

    public Entity attacker() { return attacker; }

    public double damage() { return damage; }

    public void setDamage(double damage) { this.damage = damage; }
}
