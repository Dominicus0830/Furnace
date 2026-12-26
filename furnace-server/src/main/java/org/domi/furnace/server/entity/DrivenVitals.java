// 플러그인이 만든 플레이어의 생존 상태(docs/compat/plugin-made-player-2026-12-23.md 4장).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.entity.damage.DamageType;

/** {@link DrivenPlayer} 의 생존 상태. 피해 입구를 플러그인 객체로 보낸다. 진짜 접속자는 이 클래스가 아니다. */
final class DrivenVitals extends PlayerVitals {

    /** 서버가 만든 피해의 원래 값: 재정의가 {@code super.hurt} 로 같은 출처를 돌려주면 그대로 쓴다. */
    private record Replay(DamageType type, Targetable attacker, Shields.Source shield, Rider causing, Rider direct, double[] pos) {}

    private final DrivenPlayer driven;
    /** 기본 몸통을 도는 중(재정의 안의 {@code super.hurt}) — 입구가 걸개로 되돌아가지 않게. 주인 region 스레드. */
    private int defaultDepth;

    /** 죽음 재정의를 부르는 중 — 안의 {@code super.die} 가 다시 재정의로 가지 않게. */
    private boolean dying;

    DrivenVitals(DrivenPlayer player) {
        super(player);
        this.driven = player;
    }

    @Override
    boolean hurt(DamageType type, float amount, Targetable attacker, Shields.Source shield, Rider causing, Rider direct, double[] pos) {
        var hook = driven.hurtHook();
        if (hook == null || defaultDepth > 0) return super.hurt(type, amount, attacker, shield, causing, direct, pos);
        return hook.hurt(type, amount, causing, direct, pos, new Replay(type, attacker, shield, causing, direct, pos));
    }

    @Override
    void die(DamageType type, Rider causing, Rider direct, org.domi.furnace.server.entity.damage.DeathSource killing, boolean silentDeath) {
        var hook = driven.dieHook();
        if (hook == null || dying) {
            super.die(type, causing, direct, killing, silentDeath);
            return;
        }
        dying = true;
        try {
            hook.accept(new DamageSource(type, causing, direct, null));
        } finally {
            dying = false;
        }
    }

    /** 무적 판정 재정의를 부르는 중. 주인 region 스레드. */
    private boolean askingInvulnerable;

    @Override
    boolean isInvulnerableTo(DamageType type, Rider causing) {
        var hook = driven.invulnerableHook();
        if (hook == null || askingInvulnerable) return super.isInvulnerableTo(type, causing);
        askingInvulnerable = true;
        try {
            return hook.test(new DamageSource(type, causing, causing, null));
        } finally {
            askingInvulnerable = false;
        }
    }

    boolean hurtDefault(Object replay, java.util.function.Supplier<DamageSource> source, float amount) {
        defaultDepth++;
        try {
            // 같은 출처면 서버가 하려던 그대로, 아니면 재정의가 새로 만든 출처로
            if (replay instanceof Replay r) return super.hurt(r.type(), amount, r.attacker(), r.shield(), r.causing(), r.direct(), r.pos());
            return hurt(source.get(), amount);
        } finally {
            defaultDepth--;
        }
    }
}
