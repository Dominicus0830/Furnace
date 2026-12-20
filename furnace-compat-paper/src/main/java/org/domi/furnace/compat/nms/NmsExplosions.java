package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;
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
 * 폭발 결과 다리(NMS {@code Level#explode}, 2026-12-20). Paper 의 {@code Level#explode} 몸통처럼 폭발 객체(Paper 생성자)를 만들고 설정기를 부른 뒤,
 * 폭발 계산·블록 부수기·이벤트·패킷은 서버 폭발({@link ChunkInternals#explodeNow})이 하고 그 결과(터진 칸 목록·맞은 플레이어와 밀림·취소)를 폭발 객체에 채운다.
 * <p>플러그인이 넘긴 계산기는 덮어쓴 메서드만 서버가 되부르고(폭발이 도는 그 스레드), 나머지는 서버가 바닐라 기본 계산기대로 한다 —
 * 계산기를 넘기지 않으면 바닐라처럼 원인 엔티티 기준 계산기(EntityBasedExplosionDamageCalculator)를 서버가 쓴다.
 * <p>피해 출처는 바닐라가 폭발에 만드는 꼴(explosion·player_explosion: 직접 원인 = 폭발 엔티티, bad_respawn_point: 원인 없음)만 받는다 — 다른 꼴은 서버 폭발이
 * 그대로 낼 수 없어 {@link UnsupportedNmsCall}(아무것도 하기 전에).
 */
public final class NmsExplosions {

    private NmsExplosions() {}

    /**
     * Paper Level#explode(… particles, small, large, sound, configurator) 와 ServerLevel#explode(… small, large, sound, configurator).
     * serverLevel 이 참이면 ServerLevel 판(64칸 안 플레이어에게 폭발 패킷, 블록을 건드리지 않는 폭발이면 끝난 뒤 목록 비우기).
     */
    public static Explosion explode(Level level, Entity source, DamageSource damageSource, ExplosionDamageCalculator calculator, double x, double y, double z,
                                    float power, boolean fire, Level.ExplosionInteraction interaction, ParticleOptions small, ParticleOptions large,
                                    Holder<SoundEvent> sound, Consumer<Explosion> configurator, boolean serverLevel) {
        String at = serverLevel ? "ServerLevel#explode" : "Level#explode";
        var bridge = NmsChunks.bridge();
        var world = level.getWorld().furnaceHandle();
        Explosion.BlockInteraction blockInteraction = Explosion.BlockInteraction.valueOf(bridge.explosionBlockInteraction(world, interaction.name()));
        // 패킷에 실리는 입자·소리는 폭발 전에 확인한다(서버 폭발 패킷은 옵션 없는 입자와 레지스트리 소리만 싣는다)
        String smallName = null, largeName = null, soundName = null;
        if (serverLevel) {
            smallName = particle(small, at);
            largeName = particle(large, at);
            soundName = sound.unwrapKey().map(k -> k.location().toString())
                    .orElseThrow(() -> new UnsupportedNmsCall(at, "a direct (unregistered) explosion sound is not sent by the server explosion packet"));
        }
        Explosion explosion = new Explosion(level, source, damageSource, calculator, x, y, z, power, fire, blockInteraction, small, large, sound);
        if (configurator != null) configurator.accept(explosion);
        // 바닐라 생성자와 같은 피해 출처(null 이면 그 폭발의 직접·간접 원인)
        DamageSource ds = damageSource != null ? damageSource : level.damageSources().explosion(explosion);
        String damageType = damageType(ds, source, at);
        Entity causing = damageType.equals("minecraft:bad_respawn_point") ? null : ds.getEntity();
        var request = new ChunkInternals.ExplosionRequest(api(source), true, api(causing), x, y, z, power, fire, blockInteraction.name(), damageType,
                explosion.excludeSourceFromDamage, smallName, largeName, soundName, serverLevel,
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

    /** 옵션 없는 입자 종류 이름(서버 폭발 패킷이 싣는 꼴). */
    private static String particle(ParticleOptions p, String at) {
        if (!(p instanceof SimpleParticleType s)) {
            throw new UnsupportedNmsCall(at, "explosion particles with options are not sent by the server explosion packet: " + p);
        }
        return NmsParticles.name(s, at);
    }

    /** 바닐라가 폭발에 만드는 피해 출처 꼴인지 보고 그 종류 이름을 돌려준다. */
    private static String damageType(DamageSource ds, Entity source, String at) {
        if (ds.getDirectBlock() != null || ds.getDirectBlockState() != null || ds.getCustomEventDamager() != ds.getDirectEntity()) {
            throw new UnsupportedNmsCall(at, "explosion damage sources with Paper block or custom damager data are not carried to the server explosion");
        }
        if (ds.is(DamageTypes.BAD_RESPAWN_POINT)) {
            if (ds.getDirectEntity() != null || ds.getEntity() != null) throw new UnsupportedNmsCall(at, "bad_respawn_point explosion damage with an entity");
            return "minecraft:bad_respawn_point";
        }
        boolean player = ds.is(DamageTypes.PLAYER_EXPLOSION);
        if (!player && !ds.is(DamageTypes.EXPLOSION)) {
            throw new UnsupportedNmsCall(at, "explosion damage of type " + ds.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("<direct>")
                    + " is not carried to the server explosion");
        }
        // 서버 폭발의 직접 원인은 늘 폭발 엔티티다(바닐라 explosion(source, causing) 꼴)
        if (ds.getDirectEntity() != source || player != (source != null && ds.getEntity() != null)) {
            throw new UnsupportedNmsCall(at, "explosion damage whose direct entity is not the exploding entity is not carried to the server explosion");
        }
        return player ? "minecraft:player_explosion" : "minecraft:explosion";
    }

    private static org.domi.furnace.api.entity.Entity api(Entity e) {
        return e == null ? null : e.getBukkitEntity().furnaceHandle();
    }

    private static Entity nms(org.domi.furnace.api.entity.Entity e) {
        return ((org.bukkit.craftbukkit.entity.CraftEntity) Compat.entity(e)).getHandle();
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
                if (overrides(type, "shouldDamageEntity", Explosion.class, Entity.class)) o |= DAMAGE_ENTITY;
                if (overrides(type, "getKnockbackMultiplier", Entity.class)) o |= KNOCKBACK;
                if (overrides(type, "getEntityDamageAmount", Explosion.class, Entity.class)) o |= DAMAGE_AMOUNT;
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

        @Override
        public boolean shouldDamageEntity(org.domi.furnace.api.entity.Entity target) {
            return calculator.shouldDamageEntity(explosion, nms(target));
        }

        @Override
        public float knockbackMultiplier(org.domi.furnace.api.entity.Entity target) {
            return calculator.getKnockbackMultiplier(nms(target));
        }

        @Override
        public float entityDamageAmount(org.domi.furnace.api.entity.Entity target, int part) {
            if (part >= 0) {
                throw new UnsupportedNmsCall("ExplosionDamageCalculator#getEntityDamageAmount",
                        "an ender dragon part hit by an explosion is not exposed as an NMS entity yet");
            }
            return calculator.getEntityDamageAmount(explosion, nms(target));
        }
    }
}
