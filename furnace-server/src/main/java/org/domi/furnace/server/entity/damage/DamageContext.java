// Paper 1.21.1 DamageSource 가 바닐라 위에 덧붙인 것: 직접 블록(directBlock), 블록 상태 스냅샷(directBlockState), 이벤트용 때린 엔티티
// (customEventDamager), 휩쓸기·치명타·독·녹음 표시. 플러그인 피해 이벤트의 종류(EntityDamageByBlockEvent 등)·DamageCause 만 이것을 본다.
// 피해를 부르는 쪽이 hurt 를 run 으로 감싸고, 처음 만들어지는 피해 이벤트가 take 로 가져간다(같은 region 스레드 안에서만 산다).
package org.domi.furnace.server.entity.damage;

import java.util.function.BooleanSupplier;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Rider;

public final class DamageContext {
    private DamageContext() {}

    /** Paper DamageSource.sweep()(휩쓸기 공격). */
    public static final int SWEEP = 1;
    /** Paper DamageSource.critical()(치명타 근접·치명타 화살). */
    public static final int CRITICAL = 2;
    /** Paper DamageSources.poison()(독 효과 피해). */
    public static final int POISON = 4;
    /** Paper DamageSources.melting()(눈 골렘이 녹는 피해). */
    public static final int MELTING = 8;

    /**
     * block: 직접 블록 칸(선인장·마그마 등, 맞은 엔티티와 같은 레벨), statePos·state: 블록 상태 스냅샷(침대·정박기 폭발 — 블록은 없고 상태만, state 0 이면 없음),
     * customDamager: Paper customEventDamager(번개, 주인 없는 위더 해골·소환사 송곳니, 엔더 진주 낙하),
     * direct: 바닐라 DamageSource 의 직접 엔티티(플레이어 포함)인데 피해 경로가 따로 넘기지 못한 것(플레이어를 맞힌 투사체 — 넉백·막기 계산은 그대로 두고 이벤트에만), flags: 위 표시.
     * shared: 한 DamageSource 를 여럿이 받는다(석순 낙하는 승객에게 먼저 같은 피해가 간다) — 가져가도 지우지 않는다.
     */
    public record Extras(Pos block, Pos statePos, int state, Entity customDamager, Rider direct, int flags, boolean shared, double[] location) {
        public static Extras block(Pos p) { return new Extras(p, null, 0, null, null, 0, false, null); }

        /** 승객에게도 같은 피해가 가는 블록 피해(석순 낙하). */
        public static Extras sharedBlock(Pos p) { return new Extras(p, null, 0, null, null, 0, true, null); }

        public static Extras blockState(Pos p, int state) { return new Extras(null, p, state, null, null, 0, false, null); }

        public static Extras damager(Entity e) { return new Extras(null, null, 0, e, null, 0, false, null); }

        public static Extras direct(Rider e) { return new Extras(null, null, 0, null, e, 0, false, null); }

        public static Extras flags(int f) { return new Extras(null, null, 0, null, null, f, false, null); }

        public Extras withFlags(int f) { return new Extras(block, statePos, state, customDamager, direct, flags | f, shared, location); }

        /** 바닐라 DamageSource 의 명시 위치(damageSourcePosition — 침대·정박기 폭발 중심, /damage … at) — Bukkit DamageSource.getDamageLocation. */
        public Extras at(double[] xyz) { return new Extras(block, statePos, state, customDamager, direct, flags, shared, xyz); }

        public boolean has(int flag) { return (flags & flag) != 0; }
    }

    private static final ThreadLocal<Extras> CURRENT = new ThreadLocal<>();
    /** 이 run 안에서 피해 이벤트가 가져간 것 — 그 피해로 죽으면 사망 이벤트가 명시 위치·직접 엔티티를 읽는다({@link #killing}). */
    private static final ThreadLocal<Extras> TAKEN = new ThreadLocal<>();

    /** call(피해 하나)이 도는 동안 extras 를 건다. 끝나면(가져가지 않았어도) 앞 상태로 되돌린다. */
    public static boolean run(Extras extras, BooleanSupplier call) {
        Extras prev = CURRENT.get(), prevTaken = TAKEN.get();
        CURRENT.set(extras);
        TAKEN.set(null);
        try {
            return call.getAsBoolean();
        } finally {
            CURRENT.set(prev);
            TAKEN.set(prevTaken);
        }
    }

    /**
     * 피해 이벤트를 만들 때 가져간다. 한 사람 몫이면 지워 그 피해 처리 중에 난 다른 피해(가시 반격 등)에는 붙지 않는다. 없으면 null.
     * 이벤트 처리기를 부르는 동안은 {@link #run}(null, …)으로 비워 처리기가 일으킨 피해에도 붙지 않게 한다.
     */
    public static Extras take() {
        Extras e = CURRENT.get();
        if (e != null && !e.shared()) {
            CURRENT.set(null);
            TAKEN.set(e);
        }
        return e;
    }

    /** 지금 처리 중인 피해의 덧붙임(피해 이벤트가 이미 가져갔어도) — 그 피해로 죽을 때 사망 이벤트가 본다. 없으면 null. 가져가지 않는다. */
    public static Extras killing() {
        Extras e = CURRENT.get();
        return e != null ? e : TAKEN.get();
    }
}
