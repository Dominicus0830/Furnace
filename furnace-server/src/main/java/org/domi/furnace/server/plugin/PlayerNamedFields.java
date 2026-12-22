package org.domi.furnace.server.plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.domi.furnace.server.entity.Player;

/**
 * 접속한 플레이어의 이름 필드({@code EntityEdit.GetNamedField}·{@code SetNamedField}). 서버 플레이어는 서버 {@code LivingEntity} 의 하위가 아니고 값이
 * {@code PlayerVitals} 등에 나뉘어 있어, 바닐라 필드 이름 → 서버 값의 읽기·쓰기를 여기 하나하나 적는다. 쓰기는 바닐라 필드 대입처럼 값만 바꾸고,
 * 서버가 스스로 정하는 값(방향·땅 닿음 …)의 쓰기는 IllegalArgumentException.
 * 값의 형: 원시형·String, 자리는 {@code double[]}, {@code GlobalPos} 는 API 의 {@code GlobalPos}(없으면 null).
 */
public final class PlayerNamedFields {

    private record Op(Function<Player, Object> read, BiConsumer<Player, Object> write) {}

    private static final Map<String, Op> OPS = new HashMap<>();

    static {
        put("Player#lastLevelUpTime", p -> p.vitals().lastLevelUpTime(), (p, v) -> p.vitals().setLastLevelUpTime((Integer) v));
        put("Player#enchantmentSeed", p -> p.vitals().enchantmentSeed(), (p, v) -> p.vitals().setEnchantmentSeed((Integer) v));
        put("Player#timeEntitySatOnShoulder", Player::timeEntitySatOnShoulder, (p, v) -> p.timeEntitySatOnShoulder((Long) v));
        put("Player#hurtDir", p -> p.vitals().hurtDir(), (p, v) -> p.vitals().setHurtDir((Float) v));
        put("Player#fauxSleeping", Player::sleepingIgnored, (p, v) -> p.sleepingIgnored((Boolean) v));
        put("Player#takeXpDelay", p -> p.takeXpDelay, (p, v) -> p.takeXpDelay = (Integer) v);
        put("Player#ignoreFallDamageFromCurrentImpulse", p -> p.vitals().isIgnoringFallDamageFromCurrentImpulse(), (p, v) -> p.vitals().setIgnoreFallFromImpulseRaw((Boolean) v));
        put("Player#currentImpulseContextResetGraceTime", p -> p.vitals().impulseGrace(), (p, v) -> p.vitals().setImpulseGraceRaw((Integer) v));
        put("Player#lastDeathLocation", PlayerNamedFields::lastDeath, (p, v) -> {
            var at = (org.domi.furnace.api.world.GlobalPos) v;
            p.vitals().setLastDeath(at == null ? null : at.dimension(), at == null ? null : new int[] {at.pos().x(), at.pos().y(), at.pos().z()});
        });
        put("Entity#fallDistance", p -> p.vitals().fallDistance(), (p, v) -> p.vitals().setFallDistance((Float) v));
        put("Entity#tickCount", p -> p.vitals().tickCount(), (p, v) -> p.vitals().setTickCount((Integer) v));
        put("Entity#boardingCooldown", Player::boardingCooldown, (p, v) -> p.setBoardingCooldown((Integer) v));
        put("Entity#portalCooldown", p -> p.portalCooldown, (p, v) -> p.portalCooldown = (Integer) v);
        put("Entity#hasGlowingTag", Player::hasGlowingTag, (p, v) -> p.setGlowingTag((Boolean) v));
        put("Entity#invulnerable", p -> p.vitals().invulnerableFlag(), (p, v) -> p.vitals().setInvulnerableFlag((Boolean) v));
        put("Entity#onGround", Player::onGround, null);
        put("Entity#yRot", Player::yaw, null);
        put("LivingEntity#yHeadRot", Player::yaw, null);   // 서버 플레이어의 머리 각도는 보는 각도와 같다
        put("LivingEntity#absorptionAmount", p -> p.vitals().absorption(), (p, v) -> p.vitals().setAbsorption((Float) v));
        put("LivingEntity#deathTime", p -> p.vitals().deathTime(), null);
        put("LivingEntity#lastDamageSource", p -> p.vitals().lastDamage().source(),
                (p, v) -> p.vitals().setLastDamage(new org.domi.furnace.server.entity.PlayerVitals.LastDamage((org.domi.furnace.server.entity.damage.DamageSource) v, p.vitals().lastDamage().stamp())));
        put("LivingEntity#lastDamageStamp", p -> p.vitals().lastDamage().stamp(),
                (p, v) -> p.vitals().setLastDamage(new org.domi.furnace.server.entity.PlayerVitals.LastDamage(p.vitals().lastDamage().source(), (Long) v)));
        put("LivingEntity#swinging", Player::isSwinging, (p, v) -> p.swingState((Boolean) v, p.swingTime()));
        put("LivingEntity#swingTime", Player::swingTime, (p, v) -> p.swingState(p.isSwinging(), (Integer) v));
        put("LivingEntity#lastHurtByMobTimestamp", Player::getLastHurtByMobTimestamp, null);
        put("LivingEntity#lastHurtMobTimestamp", Player::getLastHurtMobTimestamp, null);
        put("LivingEntity#attackStrengthTicker", p -> p.attackStrengthTicker, (p, v) -> p.attackStrengthTicker = (Integer) v);
        put("LivingEntity#effectsDirty", p -> false, (p, v) -> java.util.Objects.requireNonNull((Boolean) v));   // 플레이어의 투명·발광은 물을 때마다 효과에서 계산한다 — 늦게 맞출 것이 없다
        put("LivingEntity#fallFlyTicks", p -> p.fallFlyTicks, (p, v) -> p.fallFlyTicks = (Integer) v);
        put("LivingEntity#swimAmount", p -> p.swimAmount, (p, v) -> p.swimAmount = (Float) v);
        put("LivingEntity#swimAmountO", p -> p.swimAmountO, (p, v) -> p.swimAmountO = (Float) v);
        put("LivingEntity#autoSpinAttackTicks", p -> p.autoSpinAttackTicks, (p, v) -> p.autoSpinAttackTicks = (Integer) v);
        put("LivingEntity#autoSpinAttackDmg", p -> p.autoSpinAttackDmg, (p, v) -> p.autoSpinAttackDmg = (Float) v);
        put("LivingEntity#autoSpinAttackItemStack", p -> p.autoSpinAttackItem == null ? null : ApiConvert.item(p.autoSpinAttackItem),
                (p, v) -> p.autoSpinAttackItem = v == null ? null : ApiConvert.item((org.domi.furnace.api.item.ItemStack) v));
        put("ServerPlayer#isChangingDimension", p -> p.changingDimension, (p, v) -> p.changingDimension = (Boolean) v);
        put("ServerPlayer#wonGame", p -> p.wonGame, (p, v) -> p.wonGame = (Boolean) v);
        put("ServerPlayer#enteredNetherPosition", p -> p.enteredNetherPosition == null ? null : p.enteredNetherPosition.clone(),
                (p, v) -> p.enteredNetherPosition = v == null ? null : ((double[]) v).clone());
    }

    private PlayerNamedFields() {}

    private static void put(String key, Function<Player, Object> read, BiConsumer<Player, Object> write) { OPS.put(key, new Op(read, write)); }

    private static Object lastDeath(Player p) {
        String dim = p.vitals().lastDeathDimension();
        int[] pos = p.vitals().lastDeathPos();
        return dim == null || pos == null ? null : new org.domi.furnace.api.world.GlobalPos(dim, new org.domi.furnace.api.world.BlockPos(pos[0], pos[1], pos[2]));
    }

    /** 이 이름이 플레이어에게 이어져 있는가(명세 줄 검사 시험도 쓴다). */
    public static boolean has(String key) { return OPS.containsKey(key); }

    static Object read(Player p, String key) { return op(key).read.apply(p); }

    static void write(Player p, String key, Object value) {
        Op o = op(key);
        if (o.write == null) throw new IllegalArgumentException("writing field " + key + " of a connected player is not supported");
        o.write.accept(p, value);
    }

    private static Op op(String key) {
        Op o = OPS.get(key);
        if (o == null) throw new IllegalArgumentException("field " + key + " of a connected player is not linked yet");
        return o;
    }
}
