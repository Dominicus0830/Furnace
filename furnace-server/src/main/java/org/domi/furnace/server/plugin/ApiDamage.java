package org.domi.furnace.server.plugin;

import org.domi.furnace.server.entity.Entity.Damage;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Targetable;
import org.domi.furnace.server.entity.damage.DamageType;

/** 플러그인 API 피해(Paper CraftLivingEntity.damage)의 피해 출처: player_attack 은 때린 플레이어의 창조 모드까지, 그 밖은 종류 그대로. */
final class ApiDamage {

    private ApiDamage() {}

    static Damage of(String type, Targetable attacker) {
        if ("player_attack".equals(type)) return Damage.playerAttack(attacker instanceof Player p ? p : null);
        return Damage.of(DamageType.byKey(type));
    }
}
