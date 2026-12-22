package org.domi.furnace.server.plugin;

import org.domi.furnace.server.entity.Entity.Damage;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Targetable;
import org.domi.furnace.server.entity.damage.DamageType;

/** 플러그인 API 피해(Paper CraftLivingEntity.damage)의 피해 출처: player_attack 은 때린 플레이어의 창조 모드까지, 그 밖은 종류 그대로. */
final class ApiDamage {

    private ApiDamage() {}

    /** Paper DamageSource(type, direct, causing, position) — 엔티티는 uuid 로 그 레벨에서 찾는다(못 찾으면 없는 것). */
    static org.domi.furnace.server.entity.damage.DamageSource source(org.domi.furnace.server.block.ChunkLevel level, String type, java.util.UUID causing, java.util.UUID direct, double[] position) {
        var c = causing == null ? null : level.getTargetableByUuid(causing);
        var d = direct == null ? null : level.getTargetableByUuid(direct);
        return new org.domi.furnace.server.entity.damage.DamageSource(DamageType.byKey(type),
                c instanceof org.domi.furnace.server.entity.Rider r ? r : null, d instanceof org.domi.furnace.server.entity.Rider r ? r : null, position);
    }

    static Damage of(String type, Targetable attacker) {
        if ("player_attack".equals(type)) return Damage.playerAttack(attacker instanceof Player p ? p : null);
        return Damage.of(DamageType.byKey(type));
    }

    /** 직접 때린 쪽의 무기(바닐라 Entity.getWeaponItem): 삼지창은 자신, 화살은 쏜 무기, 생물·플레이어는 주 손. 없으면 null. */
    static org.domi.furnace.server.entity.ItemStack weapon(org.domi.furnace.server.entity.Rider direct) {
        if (direct instanceof org.domi.furnace.server.entity.ThrownTrident t) return t.pickupItemStack();
        if (direct instanceof org.domi.furnace.server.entity.AbstractArrow a) return a.getWeaponItem();
        return org.domi.furnace.server.entity.EnchantEffects.weaponOf(direct);
    }
}
