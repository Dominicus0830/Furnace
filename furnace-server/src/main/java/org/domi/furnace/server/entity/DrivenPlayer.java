// 플러그인이 만든 플레이어(docs/compat/plugin-made-player-2026-12-23.md 4장).
package org.domi.furnace.server.entity;

import java.util.UUID;
import org.domi.furnace.server.entity.damage.DamageSource;

/**
 * 플러그인이 NMS 로 만든 플레이어의 서버 쪽 객체 — 월드 밖일 때부터 이 클래스다({@link Player#detached}). 서버가 바깥에서 부르는 입구를
 * 가로채 플러그인 객체의 재정의로 보내는 자리다. 접속자가 되면 틱은 {@link #body 플러그인 객체의 tick()} 이 정한다. 진짜 접속자는 이 클래스가 아니다.
 */
public final class DrivenPlayer extends Player {

    DrivenPlayer(int entityId, UUID uuid, String name) {
        super(entityId, uuid, name, null);
    }

    /** 접속자로 넣는다(placeNewPlayer): 통로를 달고 월드 밖 표시를 뗀다. */
    public void attach(io.netty.channel.Channel channel) { bindChannel(channel); }

    private volatile Runnable body;
    private volatile boolean bodyFailed;

    /** 접속자가 된 뒤 region 틱마다 부를 객체의 {@code tick()}(Paper 처럼 {@code doTick} 은 서버가 부르지 않는다). 접속시키기 전에 건다. */
    public void body(Runnable tick) { body = tick; }

    public Runnable body() { return body; }

    /** 틱이 처음 던졌을 때만 참(콘솔에 한 번만 알린다). */
    public boolean firstBodyFailure() {
        if (bodyFailed) return false;
        bodyFailed = true;
        return true;
    }

    /** 플러그인 객체가 {@code hurt} 를 재정의했을 때 서버 피해가 먼저 가는 곳(Paper 의 가상 호출). */
    public interface HurtHook {
        boolean hurt(org.domi.furnace.server.entity.damage.DamageType type, float amount, Rider causing, Rider direct, double[] position, Object replay);
    }

    private volatile HurtHook hurtHook;

    public void hurtHook(HurtHook hook) { hurtHook = hook; }

    HurtHook hurtHook() { return hurtHook; }

    /** 객체가 {@code knockback} 을 재정의했을 때 서버 넉백이 가는 곳. 재정의 안의 {@code super.knockback} 은 객체 위에서 Paper 몸통이 돈다(여기로 안 돌아온다). */
    public interface KnockbackHook {
        void knockback(double strength, double dx, double dz, Rider attacker, String cause);
    }

    private volatile KnockbackHook knockbackHook;

    public void knockbackHook(KnockbackHook hook) { knockbackHook = hook; }

    @Override
    public void knockback(double strength, double dx, double dz, Rider attacker, String cause) {
        var hook = knockbackHook;
        if (hook == null) super.knockback(strength, dx, dz, attacker, cause);
        else runOnOwnerOrNow(() -> hook.knockback(strength, dx, dz, attacker, cause));
    }

    private volatile java.util.function.Consumer<DamageSource> dieHook;
    private volatile java.util.function.BooleanSupplier pushableHook;

    public void dieHook(java.util.function.Consumer<DamageSource> hook) { dieHook = hook; }

    java.util.function.Consumer<DamageSource> dieHook() { return dieHook; }

    public void pushableHook(java.util.function.BooleanSupplier hook) { pushableHook = hook; }

    private volatile java.util.function.BooleanSupplier enemyHook, anyoneHook;
    private volatile java.util.function.Predicate<DamageSource> invulnerableHook;

    public void seenHooks(java.util.function.BooleanSupplier asEnemy, java.util.function.BooleanSupplier byAnyone) {
        enemyHook = asEnemy;
        anyoneHook = byAnyone;
    }

    public void invulnerableHook(java.util.function.Predicate<DamageSource> hook) { invulnerableHook = hook; }

    java.util.function.Predicate<DamageSource> invulnerableHook() { return invulnerableHook; }

    /** 판정 재정의를 부르는 중인 것(비트): 안의 {@code super} 가 서버 판정으로 돌아와도 다시 재정의로 가지 않는다. */
    private final ThreadLocal<int[]> asking = ThreadLocal.withInitial(() -> new int[1]);

    private boolean ask(java.util.function.BooleanSupplier hook, int bit, java.util.function.BooleanSupplier body) {
        if (hook == null) return body.getAsBoolean();
        int[] held = asking.get();
        if ((held[0] & bit) != 0) return body.getAsBoolean();
        held[0] |= bit;
        try {
            return hook.getAsBoolean();
        } finally {
            held[0] &= ~bit;
        }
    }

    @Override
    public boolean isPushableByEntities() { return ask(pushableHook, 1, () -> super.isPushableByEntities()); }

    @Override
    public boolean canBeSeenAsEnemy() { return ask(enemyHook, 2, () -> super.canBeSeenAsEnemy()); }

    @Override
    public boolean canBeSeenByAnyone() { return ask(anyoneHook, 4, () -> super.canBeSeenByAnyone()); }

    /** 재정의 안의 {@code super.hurt}: 가로채지 않고 서버 피해를 돈다. replay 는 {@link HurtHook} 이 받은 것(같은 종류면 원래 값 그대로), 아니면 null. */
    public boolean hurtDefault(Object replay, java.util.function.Supplier<org.domi.furnace.server.entity.damage.DamageSource> source, float amount) {
        return ((DrivenVitals) vitals()).hurtDefault(replay, source, amount);
    }

    @Override
    PlayerVitals newVitals() { return new DrivenVitals(this); }
}
