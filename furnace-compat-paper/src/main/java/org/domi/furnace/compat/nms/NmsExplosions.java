package org.domi.furnace.compat.nms;

import org.domi.furnace.compat.nms.link.LinkTarget;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.compat.paper.Compat;

/**
 * 폭발 결과 다리(NMS {@code Level#explode}, 2026-12-20). Paper 의 {@code Level#explode} 몸통처럼 폭발 객체(Paper 생성자)를 만든 뒤,
 * 폭발 계산·블록 부수기·이벤트·패킷은 서버 폭발({@link ChunkInternals#explodeNow})이 하고 그 결과(터진 칸 목록·맞은 플레이어와 밀림·취소)를 폭발 객체에 채운다.
 * <p>플러그인이 넘긴 계산기는 덮어쓴 메서드만 서버가 되부르고(폭발이 도는 그 스레드), 나머지는 서버가 바닐라 기본 계산기대로 한다 —
 * 계산기를 넘기지 않으면 바닐라처럼 원인 엔티티 기준 계산기(EntityBasedExplosionDamageCalculator)를 서버가 쓴다.
 * <p>피해 출처: 바닐라가 폭발에 만드는 꼴(explosion·player_explosion·bad_respawn_point)은 서버 폭발이 스스로 만들고, 다른 꼴(다른 종류·직접 엔티티·명시 위치·
 * Paper 직접 블록·블록 상태·이벤트용 때린 엔티티·표시)은 그대로 넘겨 모든 대상이 그것으로 맞는다(바닐라 entity.hurt(this.damageSource, …)).
 */
public final class NmsExplosions {

    private NmsExplosions() {}

    /**
     * Paper Level#explode(… particles) 와 ServerLevel#explode.
     * serverLevel 이 참이면 ServerLevel 판(64칸 안 플레이어에게 폭발 패킷, 블록을 건드리지 않는 폭발이면 끝난 뒤 목록 비우기).
     */
    public static Explosion explode(Level level, Entity source, DamageSource damageSource, ExplosionDamageCalculator calculator, double x, double y, double z,
                                    float power, boolean fire, Level.ExplosionInteraction interaction, boolean serverLevel) {
        var bridge = NmsChunks.bridge();
        var world = level.getWorld().furnaceHandle();
        Explosion.BlockInteraction blockInteraction = Explosion.BlockInteraction.valueOf(bridge.explosionBlockInteraction(world, interaction.name()));
        Explosion explosion = new Explosion(level, source, damageSource, calculator, x, y, z, power, fire, blockInteraction);
        // 바닐라 생성자와 같은 피해 출처(null 이면 그 폭발의 직접·간접 원인)
        DamageSource ds = damageSource != null ? damageSource : level.damageSources().explosion(explosion);
        String damageType = vanillaDamageType(ds, source);
        ChunkInternals.ExplosionDamage damage = damageType == null ? damage(ds) : null;
        Entity causing = damageType == null || damageType.equals("minecraft:bad_respawn_point") ? null : ds.getEntity();
        var request = new ChunkInternals.ExplosionRequest(api(source), damageType != null, api(causing), x, y, z, power, fire, blockInteraction.name(),
                damageType, damage, false, null, null, null, serverLevel,
                calculator == null ? null : Calculator.of(calculator, explosion, level));
        ChunkInternals.ExplosionResult result = bridge.explodeNow(world, request);
        explosion.wasCanceled = result.canceled();
        List<BlockPos> toBlow = explosion.getToBlow();
        toBlow.clear();
        for (var p : result.toBlow()) toBlow.add(new BlockPos(p.x(), p.y(), p.z()));
        Map<Player, Vec3> hit = explosion.getHitPlayers();
        hit.clear();
        result.hitPlayers().forEach((p, v) -> hit.put(((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(p)).getHandle(), new Vec3(v[0], v[1], v[2])));
        return explosion;
    }

    /** 1.20.1 {@code ProtectionEnchantment.getExplosionKnockbackAfterDampener}: 방어구의 폭발 보호 최고 단계마다 밀림 15% 감소. */
    @LinkTarget(check = "read=any")
    public static double knockbackAfterDampener(net.minecraft.world.entity.LivingEntity entity, double knockback) {
        int level = armorLevel(entity, org.bukkit.enchantments.Enchantment.PROTECTION_EXPLOSIONS);
        return level > 0 ? knockback * Math.max(0.0, Math.min(1.0, 1.0 - level * 0.15)) : knockback;
    }

    /** 1.20.1 {@code ProtectionEnchantment.getFireAfterDampener}: 화염 보호 최고 단계마다 불타는 틱 15% 감소(내림). */
    @LinkTarget(check = "read=any")
    public static int fireAfterDampener(net.minecraft.world.entity.LivingEntity entity, int ticks) {
        int level = armorLevel(entity, org.bukkit.enchantments.Enchantment.PROTECTION_FIRE);
        return level > 0 ? ticks - net.minecraft.util.Mth.floor(ticks * (level * 0.15F)) : ticks;
    }

    private static int armorLevel(net.minecraft.world.entity.LivingEntity entity, org.bukkit.enchantments.Enchantment enchantment) {
        var equipment = ((org.bukkit.entity.LivingEntity) entity.getBukkitEntity()).getEquipment();
        int max = 0;
        if (equipment != null) {
            for (var item : equipment.getArmorContents()) {
                if (item != null) max = Math.max(max, item.getEnchantmentLevel(enchantment));
            }
        }
        return max;
    }

    /**
     * 바닐라가 폭발에 만드는 꼴(서버 폭발이 스스로 만드는 출처와 같다)이면 그 종류 이름, 아니면 null(플러그인 출처를 그대로 넘긴다):
     * explosion·player_explosion 은 직접 원인 = 폭발 엔티티이고 원인 엔티티가 있을 때만 player_explosion, bad_respawn_point 는 원인 없음 — 셋 다 Paper 덧붙임 없음.
     */
    private static String vanillaDamageType(DamageSource ds, Entity source) {
        if (ds.furnaceDirectBlock() != null || ds.explodedBlockState != null || ds.furnaceEventDamager() != ds.getDirectEntity()
                || ds.isSweep() || ds.isCritical() || ds.isPoison() || ds.isMelting() || ds.sourcePositionRaw() != null) {
            return null;
        }
        if (ds.is(DamageTypes.BAD_RESPAWN_POINT)) {
            return ds.getDirectEntity() == null && ds.getEntity() == null ? "minecraft:bad_respawn_point" : null;
        }
        boolean player = ds.is(DamageTypes.PLAYER_EXPLOSION);
        if (!player && !ds.is(DamageTypes.EXPLOSION)) return null;
        if (ds.getDirectEntity() != source || player != (source != null && ds.getEntity() != null)) return null;
        return player ? "minecraft:player_explosion" : "minecraft:explosion";
    }

    /** 플러그인 피해 출처 그대로(종류·원인·직접·명시 위치 + Paper 직접 블록·블록 상태·이벤트용 때린 엔티티·표시). */
    private static ChunkInternals.ExplosionDamage damage(DamageSource ds) {
        String type = ds.typeHolder().unwrapKey().map(k -> k.location().toString())
                .orElseThrow(() -> new IllegalArgumentException("Level#explode: damage type " + ds.type().msgId() + " is not registered"));
        Vec3 pos = ds.sourcePositionRaw();
        var block = ds.furnaceDirectBlock();
        var state = ds.explodedBlockState;
        Entity damager = ds.furnaceEventDamager() != ds.getDirectEntity() ? ds.furnaceEventDamager() : null;
        int flags = (ds.isSweep() ? 1 : 0) | (ds.isCritical() ? 2 : 0) | (ds.isPoison() ? 4 : 0) | (ds.isMelting() ? 8 : 0);
        return new ChunkInternals.ExplosionDamage(type, api(ds.getEntity()), api(ds.getDirectEntity()), pos == null ? null : new double[] {pos.x, pos.y, pos.z},
                block == null ? null : new org.domi.furnace.api.world.BlockPos(block.getX(), block.getY(), block.getZ()),
                state == null ? null : new org.domi.furnace.api.world.BlockPos(state.getX(), state.getY(), state.getZ()),
                state == null ? null : org.domi.furnace.api.world.BlockData.parse(state.getBlockData().getAsString()),
                api(damager), flags);
    }

    private static org.domi.furnace.api.entity.Entity api(Entity e) {
        return e == null ? null : e.getBukkitEntity().furnaceHandle();
    }

    /** 플러그인 계산기 되부르기: 덮어쓴 메서드만(바닐라 기본 계산기 몸통이 아닌 것) 서버가 부른다. */
    static final class Calculator implements ChunkInternals.ExplosionCalculator {

        /** 계산기 클래스마다 덮어쓴 메서드 비트(클래스 상속 사슬로 정해진다). */
        private static final ClassValue<Integer> OVERRIDES = new ClassValue<>() {
            @Override
            protected Integer computeValue(Class<?> type) {
                int o = 0;
                if (overrides(type, "getBlockExplosionResistance", Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, FluidState.class)) o |= RESISTANCE;
                if (overrides(type, "shouldBlockExplode", Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, float.class)) o |= BLOCK_EXPLODE;
                return o;
            }
        };

        private static boolean overrides(Class<?> type, String name, Class<?>... params) {
            try {
                return type.getMethod(name, params).getDeclaringClass() != ExplosionDamageCalculator.class;
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException("ExplosionDamageCalculator#" + name + " is missing", e);
            }
        }

        private final ExplosionDamageCalculator calculator;
        private final Explosion explosion;
        private final Level level;
        private final int overrides;

        private Calculator(ExplosionDamageCalculator calculator, Explosion explosion, Level level) {
            this.calculator = calculator;
            this.explosion = explosion;
            this.level = level;
            this.overrides = OVERRIDES.get(calculator.getClass());
        }

        /**
         * 덮어쓴 것이 없어도(바닐라 기본 계산기 그대로) 만든다: 계산기를 넘긴 폭발은 원인 엔티티 기준 저항을 쓰지 않고 플레이어도 같은 피해 판정을 받는다
         * (계산기를 넘기지 않은 폭발과 다르다).
         */
        static Calculator of(ExplosionDamageCalculator calculator, Explosion explosion, Level level) {
            return new Calculator(calculator, explosion, level);
        }

        @Override public int overrides() { return overrides; }

        @Override
        public Float blockResistance(int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            Optional<Float> r = calculator.getBlockExplosionResistance(explosion, level, pos, level.getBlockState(pos), level.getFluidState(pos));
            return r.orElse(null);
        }

        @Override
        public boolean shouldBlockExplode(int x, int y, int z, float power) {
            BlockPos pos = new BlockPos(x, y, z);
            return calculator.shouldBlockExplode(explosion, level, pos, level.getBlockState(pos), power);
        }

        // 아래 셋은 1.20.1 계산기에 없다 — overrides 에 안 넣으므로 서버가 부르지 않는다
        @Override public boolean shouldDamageEntity(org.domi.furnace.api.entity.Entity target) { return true; }

        @Override public float knockbackMultiplier(org.domi.furnace.api.entity.Entity target) { return 1.0F; }

        @Override public float entityDamageAmount(org.domi.furnace.api.entity.Entity target, int part) { throw new IllegalStateException("not overridden"); }
    }
}
