// 공개 API ExplosionRules → 서버 폭발 계산기(full: 바닐라 기본 계산기 몸통 위에 덮어쓰기). 다리 NMS 폭발 계산기와 같은 자리.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.ExplosionRules;
import org.domi.furnace.server.block.Explosion;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.block.Pos;

final class ExplosionRulesCalculator {
    private ExplosionRulesCalculator() {}

    static Explosion.Calculator of(PluginHost host, ExplosionRules rules) {
        return new Explosion.Calculator() {
            @Override public boolean full() { return true; }

            @Override
            public float resistanceAt(Pos pos, int state, int fluid) {
                return rules.blockResistance(new BlockPos(pos.x(), pos.y(), pos.z()), Explosion.baseResistance(state, fluid));
            }

            @Override
            public boolean shouldBlockExplode(Pos pos, int state, float power) { return rules.blockExplodes(new BlockPos(pos.x(), pos.y(), pos.z()), power); }

            @Override
            public boolean shouldDamageTarget(Object target) { return rules.affectsEntity(api(target)); }

            @Override
            public float knockbackMultiplier(Object target) { return rules.knockbackMultiplier(api(target)); }

            @Override
            public float damageAmount(Object target, int part, float seen, float vanilla) { return rules.damage(api(target), vanilla); }

            private org.domi.furnace.api.entity.Entity api(Object target) {
                return target instanceof Player p ? host.player(p) : EntityHandle.of(host, (org.domi.furnace.server.entity.Entity) target);
            }
        };
    }
}
