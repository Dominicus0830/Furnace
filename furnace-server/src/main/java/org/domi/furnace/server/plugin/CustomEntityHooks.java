// 사용자 엔티티 하나의 서버 걸개(EntityHooks)이자 공개 손잡이(CustomEntity). 모든 입구는 그 엔티티의 주인 region 스레드.
package org.domi.furnace.server.plugin;

import java.util.List;
import org.domi.furnace.api.entity.custom.CustomEntity;
import org.domi.furnace.api.entity.custom.CustomEntityBehavior;
import org.domi.furnace.api.entity.custom.CustomEntityDamage;
import org.domi.furnace.api.entity.custom.CustomEntityType;
import org.domi.furnace.api.entity.custom.MoverType;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.server.entity.EntityHooks;
import org.domi.furnace.server.entity.Targetable;
import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.port.PortKinds;

final class CustomEntityHooks extends EntityHooks implements CustomEntity {
    private final CustomEntitiesImpl owner;
    private final CustomEntitiesImpl.Reg reg;
    private final org.domi.furnace.server.entity.Entity e;
    private final CustomEntityBehavior behavior;
    private boolean detached;

    static CustomEntityHooks create(CustomEntitiesImpl owner, CustomEntitiesImpl.Reg reg, org.domi.furnace.server.entity.Entity e) {
        CustomEntityBehavior behavior = reg.type.behavior().get();
        if (behavior == null) throw new NullPointerException("behavior factory of " + reg.type.key() + " returned null");
        return new CustomEntityHooks(owner, reg, e, behavior, mask(behavior.getClass()));
    }

    private CustomEntityHooks(CustomEntitiesImpl owner, CustomEntitiesImpl.Reg reg, org.domi.furnace.server.entity.Entity e,
                              CustomEntityBehavior behavior, int mask) {
        super(mask);
        this.owner = owner;
        this.reg = reg;
        this.e = e;
        this.behavior = behavior;
    }

    /** tick·hurt 는 늘 건다(다시 등록·저장 입구). 나머지는 동작 클래스가 재정의했을 때만 — 아니면 서버가 바닐라 길로 곧바로 간다. */
    private static int mask(Class<?> behavior) {
        int mask = TICK | HURT;
        if (overrides(behavior, "rideTick", CustomEntity.class)) mask |= RIDE_TICK;
        if (overrides(behavior, "move", CustomEntity.class, MoverType.class, double.class, double.class, double.class)) mask |= MOVE;
        if (overrides(behavior, "handlePortal", CustomEntity.class)) mask |= HANDLE_PORTAL;
        if (overrides(behavior, "affectedByFluids", CustomEntity.class)) mask |= AFFECTED_BY_FLUIDS;
        if (overrides(behavior, "dismountsUnderwater", CustomEntity.class)) mask |= DISMOUNTS_UNDERWATER;
        return mask;
    }

    private static boolean overrides(Class<?> behavior, String name, Class<?>... args) {
        try {
            return behavior.getMethod(name, args).getDeclaringClass() != CustomEntityBehavior.class;
        } catch (NoSuchMethodException ex) {
            throw new AssertionError(ex);
        }
    }

    /**
     * 지금 쓸 걸개: 등록이 살아 있으면 자기. 지워졌으면(플러그인 꺼짐·다시 읽기) 떼어 내고, 같은 키가 다시 등록돼 있으면 새 동작을 마지막 저장 데이터로 단다.
     * 꺼진 플러그인의 코드는 부르지 않는다. 떼어졌으면 null — 바탕 종류 그대로 돈다.
     */
    CustomEntityHooks current() {
        if (reg.live) return this;
        if (e.overrides == this) {
            e.overrides = null;
            owner.added(e);
        }
        return e.overrides instanceof CustomEntityHooks h && h.reg.live ? h : null;
    }

    void attach(NbtCompound data) { call("attach", () -> behavior.attach(this, data)); }

    void call(String what, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException ex) {
            CustomEntitiesImpl.failed(reg.type, what, ex);
        }
    }

    // ------------------------------------------------------------------ 서버 걸개

    @Override
    public void tick() {
        var h = current();
        if (h != null) h.behavior.tick(h);
        else e.tick();
    }

    @Override
    public boolean hurt(org.domi.furnace.server.entity.Entity.Damage source, float amount, Targetable attacker,
                        org.domi.furnace.server.entity.Entity direct, DamageSource positioned) {
        var h = current();
        if (h == null) return e.hurtDefault(source, amount, attacker, direct, positioned);
        return h.behavior.hurt(h, new Damage(h, source, amount, attacker, direct, positioned));
    }

    @Override
    public void beforeSave(org.domi.furnace.server.entity.Entity entity) {
        var h = current();
        if (h != this) {   // 꺼진 플러그인이면 지난 데이터를 그대로 둔다, 다시 등록됐으면 새 동작이 쓴다
            if (h != null) h.beforeSave(entity);
            return;
        }
        var data = new NbtCompound();
        call("save", () -> behavior.save(this, data));
        var pdc = e.persistentData(true);
        pdc.putString(org.domi.furnace.server.entity.Entity.CUSTOM_TYPE, reg.type.key());
        if (data.isEmpty()) pdc.tags().remove(org.domi.furnace.server.entity.Entity.CUSTOM_DATA);
        else pdc.putCompound(org.domi.furnace.server.entity.Entity.CUSTOM_DATA, PortKinds.nbt(data));
    }

    @Override
    public boolean interact(org.domi.furnace.server.entity.Player p, int hand) {
        var h = current();
        if (h == null) return false;
        var player = owner.host().player(p);
        var apiHand = hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND;
        return player != null && h.behavior.interact(h, player, apiHand);
    }

    /** 등록이 지워진 걸개인가(같은 키가 다시 등록되면 {@link #current} 가 바꿔 단다). */
    boolean retired() { return !reg.live; }

    String key() { return reg.type.key(); }

    @Override
    public void removed(org.domi.furnace.server.entity.Entity entity) {
        if (detached || !reg.live) return;   // 꺼진 플러그인의 코드는 부르지 않는다
        detached = true;
        call("detach", () -> behavior.detach(this));
    }

    @Override
    public void rideTick() {
        var h = current();
        if (h != null) h.behavior.rideTick(h);
        else e.rideTick();
    }

    @Override
    public void move(int mover, double dx, double dy, double dz) {
        var h = current();
        if (h != null) h.behavior.move(h, MoverType.values()[mover], dx, dy, dz);
        else e.defaultCall(MOVE, List.of(mover, dx, dy, dz));
    }

    @Override
    public void handlePortal() {
        var h = current();
        if (h != null) h.behavior.handlePortal(h);
        else e.defaultCall(HANDLE_PORTAL, List.of());
    }

    @Override
    public boolean isAffectedByFluids() {
        var h = current();
        return h != null ? h.behavior.affectedByFluids(h) : affectedByFluidsDefault();
    }

    @Override
    public boolean dismountsUnderwater() {
        var h = current();
        return h != null ? h.behavior.dismountsUnderwater(h) : dismountsUnderwaterDefault();
    }

    @Override
    public boolean canChangeDimensions() { return (Boolean) e.defaultCall(CAN_CHANGE_DIMENSIONS, List.of()); }   // 사용자 엔티티 종류는 걸지 않는다(mask)

    // ------------------------------------------------------------------ 공개 손잡이

    @Override public CustomEntityType type() { return reg.type; }
    @Override public org.domi.furnace.api.entity.Entity entity() { return EntityHandle.of(owner.host(), e); }
    @Override public CustomEntityBehavior behavior() { return behavior; }
    @Override public void tickDefault() { e.tick(); }
    @Override public void rideTickDefault() { e.rideTick(); }
    @Override public void moveDefault(MoverType mover, double dx, double dy, double dz) { e.defaultCall(MOVE, List.of(mover.ordinal(), dx, dy, dz)); }
    @Override public void handlePortalDefault() { e.defaultCall(HANDLE_PORTAL, List.of()); }
    @Override public boolean affectedByFluidsDefault() { return (Boolean) e.defaultCall(AFFECTED_BY_FLUIDS, List.of()); }
    @Override public boolean dismountsUnderwaterDefault() { return (Boolean) e.defaultCall(DISMOUNTS_UNDERWATER, List.of()); }

    @Override
    public boolean hurtDefault(CustomEntityDamage damage, float amount) {
        if (!(damage instanceof Damage d) || d.hooks.e != e) throw new IllegalArgumentException("damage given to another entity: " + damage);
        return e.hurtDefault(d.source, amount, d.attacker, d.directEntity, d.positioned);
    }

    /** 서버 피해 입구 값 그대로(같은 값으로 hurtDefault 하면 원래 출처를 쓴다). 원인·직접 엔티티 꼴은 NMS 재정의 다리와 같다. */
    private record Damage(CustomEntityHooks hooks, org.domi.furnace.server.entity.Entity.Damage source, float amount, Targetable attacker,
                          org.domi.furnace.server.entity.Entity directEntity, DamageSource positioned) implements CustomEntityDamage {
        @Override public String type() { String t = source.type(); return t.indexOf(':') < 0 ? "minecraft:" + t : t; }
        @Override public org.domi.furnace.api.entity.Entity causing() { return api(positioned != null ? positioned.causing() : attacker); }
        @Override public org.domi.furnace.api.entity.Entity direct() {
            if (positioned != null) return api(positioned.direct());
            return directEntity != null ? api(directEntity) : api(attacker);
        }
        @Override public double[] position() { return positioned == null || positioned.position() == null ? null : positioned.position().clone(); }

        private org.domi.furnace.api.entity.Entity api(Object t) {
            var host = hooks.owner.host();
            return t instanceof org.domi.furnace.server.entity.Player p ? host.player(p)
                    : t instanceof org.domi.furnace.server.entity.Entity en ? EntityHandle.of(host, en) : null;
        }
    }
}
