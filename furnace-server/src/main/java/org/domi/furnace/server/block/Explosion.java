// 바닐라 ServerExplosion: 16×16×16 껍질의 광선으로 부서질 칸을 정하고(광선마다 세기 = 반경 × (0.7 + 레벨 난수 × 0.6), 0.3 칸씩 0.225 감쇠),
// 반경 2배 안 엔티티에 거리·시야 비율로 피해·밀림을 주고, 칸을 부수며(전리품 폭발 감쇠) 소리·입자·패킷을 보낸다.
// 차례는 게임 이벤트 → 광선 → 엔티티 → 블록 → 불 → 패킷(ServerLevel.explode)이다.
// 블록 엔티티 내용물 전리품 문맥은 문맥 파라미터에 폭발 반경만 넘긴다.
package org.domi.furnace.server.block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PrimedTnt;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.net.protocol.play.ExplodePacket;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;

@VanillaPort({"net.minecraft.world.level.Explosion", "net.minecraft.world.level.ServerExplosion"})
public final class Explosion {
    public enum BlockInteraction {
        KEEP(false), DESTROY(true), DESTROY_WITH_DECAY(true), TRIGGER_BLOCK(false);

        private final boolean shouldAffectBlocklikeEntities;

        BlockInteraction(boolean affect) { shouldAffectBlocklikeEntities = affect; }

        public boolean shouldAffectBlocklikeEntities() { return shouldAffectBlocklikeEntities; }
    }

    /** 바닐라 ExplosionDamageCalculator: 폭발 저항 덮어쓰기·피해 여부·밀림 배수. */
    public interface Calculator {
        /** null 이면 기본 저항(감쇠 없음 = Optional.empty 와 같은 뜻은 아님: 기본 계산기는 호출하지 않는다). */
        default Float blockResistance(int state) { return null; }
        default boolean shouldDamageEntity(Entity e) { return true; }
        default float knockbackMultiplier(Object e) { return 1.0F; }

        /**
         * 바닐라 계산기 몸통을 그대로 따르는가(플러그인이 넘긴 ExplosionDamageCalculator — NMS 폭발 다리). 참이면 저항·터짐·피해 판정·피해량을 아래
         * 메서드로 정하고, 원인 엔티티 기준 저항(EntityBasedExplosionDamageCalculator)은 쓰지 않는다. 플레이어도 shouldDamageTarget 으로 판정한다.
         */
        default boolean full() { return false; }
        /** full 일 때: 그 칸의 저항(NaN = Optional.empty). */
        default float resistanceAt(Pos pos, int state, int fluid) { return baseResistance(state, fluid); }
        /** full 일 때: 그 칸이 터지는가(바닐라 기본 계산기는 늘 참). */
        default boolean shouldBlockExplode(Pos pos, int state, float power) { return true; }
        /** full 일 때: 그 대상(엔티티·플레이어, 드래곤 부위면 드래곤)이 피해를 받는가. */
        default boolean shouldDamageTarget(Object target) { return true; }
        /** full 일 때: 피해량. vanilla 는 바닐라 기본 계산기 값, part 는 드래곤 부위 번호(아니면 -1). */
        default float damageAmount(Object target, int part, float seen, float vanilla) { return vanilla; }
    }

    /** 바닐라 ExplosionDamageCalculator#getBlockExplosionResistance 기본: 공기이고 유체 없으면 empty(NaN), 아니면 블록·유체 저항 중 큰 것. */
    public static float baseResistance(int state, int fluid) {
        if (BlockInfo.get().isAir(state) && Fluids.isEmpty(fluid)) return Float.NaN;
        float block = BlockInfo.get().explosionResistance(Blocks.get().blockOf(state));
        return Math.max(block, Fluids.isEmpty(fluid) ? 0.0F : 100.0F);   // 물·용암 폭발 저항 100
    }

    /** 윈드 차지 계산기: 피해 없음, 막는 블록만 저항을 가지고 나머지는 광선이 감쇠하지 않는다. */
    public static final class WindCalculator implements Calculator {
        private final Float knockback;
        public WindCalculator(Float knockback) { this.knockback = knockback; }
        @Override public Float blockResistance(int state) { return B.isTag(state, "minecraft:blocks_wind_charge_explosions") ? 3600000.0F : -2.0F; }
        @Override public boolean shouldDamageEntity(Entity e) { return false; }
        /** 날고 있는 플레이어는 밀지 않는다. */
        @Override public float knockbackMultiplier(Object e) {
            return e instanceof Player p && p.vitals().isFlying() ? 0.0F : knockback == null ? 1.0F : knockback;
        }
    }

    private Calculator calculator;
    /** 피해 종류(기본 explosion, 리스폰 지점 폭발이면 bad_respawn_point). */
    private DamageType damageType = DamageType.EXPLOSION;
    /** 이 칸의 폭발 저항을 덮어쓴다(리스폰 정박기 옆 물 — RespawnAnchorBlock.explode 의 계산기). */
    private Pos resistancePos;
    private float resistanceOverride;

    /** 리스폰 지점 폭발(DamageSources.badRespawnPointExplosion): 피해 종류, 그리고 저항을 덮어쓸 칸(없으면 null). */
    public Explosion badRespawnPoint(Pos overridePos, float resistance) {
        damageType = DamageType.BAD_RESPAWN_POINT;
        resistancePos = overridePos;
        resistanceOverride = resistance;
        return this;
    }
    private ParticleOptions smallParticle = new ParticleOptions.Simple("minecraft:explosion"), largeParticle = new ParticleOptions.Simple("minecraft:explosion_emitter");
    private String soundName = "minecraft:entity.generic.explode";
    /** 소리가 직접 정의 홀더(Holder.direct)면 참 — 레지스트리 번호 대신 이름(과 고정 범위)을 싣는다. */
    private boolean soundDirect;
    private Float soundFixedRange;

    /** 입자는 옵션 없는 종류 이름. */
    public Explosion withCalculator(Calculator c, String small, String large, String sound) {
        return withCalculator(c, ParticleOptions.simple(small), ParticleOptions.simple(large), sound, false, null);
    }

    /** 입자(옵션 포함)와 소리 홀더(direct 면 직접 정의: 이름 + 고정 범위, null 이면 가변 범위). */
    public Explosion withCalculator(Calculator c, ParticleOptions small, ParticleOptions large, String sound, boolean direct, Float fixedRange) {
        calculator = c;
        smallParticle = small;
        largeParticle = large;
        soundName = sound;
        soundDirect = direct;
        soundFixedRange = fixedRange;
        return this;
    }

    /** 바닐라 폭발 꼴이 아닌 피해 출처(플러그인 DamageSource 그대로) — 모든 대상이 이것으로 맞는다. extras 는 Paper 덧붙임(피해 이벤트용). */
    private org.domi.furnace.server.entity.damage.DamageSource customDamage;
    private org.domi.furnace.server.entity.damage.DamageContext.Extras customExtras;

    public Explosion withDamageSource(org.domi.furnace.server.entity.damage.DamageSource src, org.domi.furnace.server.entity.damage.DamageContext.Extras extras) {
        customDamage = src;
        customExtras = extras;
        return this;
    }

    /** 부순 칸에서 나는 입자(클라이언트가 blockCount 만큼 뿌린다). 윈드 차지 갈래는 비운다. */
    private List<ExplodePacket.BlockParticle> blockParticles = ExplodePacket.DEFAULT_BLOCK_PARTICLES;
    /** ServerExplosion.explode 의 반환값: 광선이 닿은 칸 수. */
    private int blockCount;

    public Explosion blockParticles(List<ExplodePacket.BlockParticle> particles) {
        blockParticles = particles;
        return this;
    }

    private final ChunkLevel level;
    private final Entity source;
    private final double x, y, z;
    private final float radius;
    private final boolean fire;
    private final BlockInteraction interaction;
    private final List<Pos> toBlow = new ArrayList<>();
    private final Map<Player, double[]> hitPlayers = new LinkedHashMap<>();
    private final boolean playerSource;
    /** 원인이 플레이어일 때(Player 는 Entity 가 아니다): 게임 이벤트의 원인, 밀림·피해 대상에서 뺀다(Level.getEntities(source, …)). */
    private Player sourcePlayer;
    /** Paper Explosion.excludeSourceFromDamage(기본 true): false 면 원인 엔티티도 피해·밀림을 받는다(CraftWorld.createExplosion 의 마지막 인자). */
    private boolean excludeSourceFromDamage = true;
    /** Paper Explosion.wasCanceled: 플러그인이 EntityExplodeEvent/BlockExplodeEvent 를 취소했다. */
    private boolean wasCanceled;

    public Explosion excludeSourceFromDamage(boolean exclude) { excludeSourceFromDamage = exclude; return this; }
    public boolean wasCanceled() { return wasCanceled; }

    /** 폭발 피해의 원인 엔티티를 직접 정한다(explosion(source, causing): 불화살을 쏜 쪽이 터뜨린 TNT 수레). */
    private org.domi.furnace.server.entity.Targetable causingOverride;

    public Explosion withCausing(org.domi.furnace.server.entity.Targetable c) {
        causingOverride = c;
        return this;
    }

    /** 피해 원인을 그대로 정한다(null 도 값 — 플러그인이 넘긴 DamageSource 의 getEntity). */
    private boolean causingExact;

    public Explosion withCausingExact(org.domi.furnace.server.entity.Targetable c) {
        causingOverride = c;
        causingExact = true;
        return this;
    }

    /**
     * 참(기본)이면 바닐라 ServerLevel#explode: 폭발이 끝난 뒤 64칸 안 플레이어에게 폭발 패킷을 보낸다.
     * 거짓이면 ServerExplosion#explode 만(패킷 없음).
     */
    private boolean serverLevelExplode = true;

    public Explosion levelExplodeOnly() {
        serverLevelExplode = false;
        return this;
    }

    /** 바닐라 Explosion.getHitPlayers: 맞은 플레이어와 밀림 벡터(explode 뒤). */
    public Map<Player, double[]> hitPlayers() { return hitPlayers; }

    public Explosion withSourcePlayer(Player p) {
        sourcePlayer = p;
        return this;
    }

    /** 엔티티 없이 블록이 터졌을 때 그 블록 상태(침대·정박기 — 플러그인 BlockExplodeEvent 의 종류). 0 이면 중심 칸을 읽는다. */
    private int explodedState;

    public Explosion explodedBlock(int state) {
        explodedState = state;
        return this;
    }

    /** 원인 사슬(B4): 엔티티 없이 터진 블록을 일으킨 쪽(침대를 쓴 플레이어). 피해·게임 이벤트에는 쓰지 않는다. null 이면 모름. */
    private org.domi.furnace.api.event.cause.CauseChain causedBy;
    /** cause() 가 만든 사슬(한 번만 만든다 — 휘말린 TNT 들이 나눠 쓴다). */
    private org.domi.furnace.api.event.cause.CauseChain cause;

    public Explosion causedBy(org.domi.furnace.api.event.cause.CauseChain c) {
        causedBy = c;
        return this;
    }

    public org.domi.furnace.api.event.cause.CauseChain causedBy() { return causedBy; }

    /**
     * 이 폭발의 원인 사슬: 엔티티가 터졌으면 [그 엔티티 explode] ← 그 엔티티의 origin, 블록이 터졌으면 [그 블록 explode] ← causedBy.
     * 필요할 때만(이벤트 구독자·원인 추적) 만든다.
     */
    public org.domi.furnace.api.event.cause.CauseChain cause() {
        if (cause == null) {
            var E = org.domi.furnace.api.event.cause.CauseEntry.EXPLODE;
            if (source != null) cause = org.domi.furnace.server.plugin.Causes.of(source, E);
            else if (sourcePlayer != null) cause = org.domi.furnace.server.plugin.Causes.of(sourcePlayer, E);
            else if (explodedState != 0) {
                cause = org.domi.furnace.server.plugin.Causes.block(level.dimension(), new Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)),
                        explodedState, E, causedBy);
            } else cause = causedBy != null ? causedBy : org.domi.furnace.api.event.cause.CauseChain.NONE;
        }
        return cause;
    }

    /**
     * 바닐라 Explosion.getIndirectSourceEntity: TNT 면 그 주인, 생물이면 그 생물, 투사체면 생물인 주인. 플레이어가 원인이면 플레이어.
     * 휘말린 TNT 의 주인이 된다(TntBlock.wasExploded).
     */
    public org.domi.furnace.server.entity.Targetable indirectSourceEntity() {
        // 바닐라 getIndirectSourceEntity 는 폭발 엔티티만 본다(피해 원인 causing 은 쓰지 않는다).
        if (source == null) return sourcePlayer;
        if (source instanceof PrimedTnt tnt) return tnt.getOwner();
        if (source instanceof LivingEntity le) return le;
        if (source instanceof org.domi.furnace.server.entity.Projectile pr) {
            var o = pr.getOwner();
            return o instanceof LivingEntity || o instanceof Player ? o : null;
        }
        return null;
    }

    /** 바닐라 getDirectSourceEntity: 터뜨린 엔티티(없으면 null). */
    public Entity directSource() { return source; }

    public Explosion(ChunkLevel level, Entity source, double x, double y, double z, float radius, boolean fire, BlockInteraction interaction) {
        this.level = level;
        this.source = source;
        this.x = x;
        this.y = y;
        this.z = z;
        this.radius = Math.max(radius, 0.0F);   // Paper: 음수 반경은 0
        this.fire = fire;
        this.interaction = interaction;
        // Paper Explosion 생성자: 감쇠 폭발이면 1/반지름, 아니면 1
        this.yield = interaction == BlockInteraction.DESTROY_WITH_DECAY ? 1.0F / this.radius : 1.0F;
        this.playerSource = false;
    }

    public float radius() { return radius; }

    /** Paper Explosion.yield: 블록 드롭 비율. 1 아래면 드롭 전리품에 폭발 반경 1/yield 를 싣는다(폭발 이벤트가 바꿀 수 있다). */
    private float yield;

    public float yield() { return yield; }

    public void setYield(float yield) { this.yield = yield; }

    /** 블록 처리 방식 이름(KEEP·DESTROY·DESTROY_WITH_DECAY·TRIGGER_BLOCK) — 플러그인 BlockExplodeEvent 가 읽는다. */
    public String interactionName() { return interaction.name(); }

    public ChunkLevel level() { return level; }

    /** interactsWithBlocks: KEEP 이 아니면 블록을 건드린다(윈드 차지의 TRIGGER_BLOCK 포함). */
    private boolean interactsWithBlocks() { return interaction != BlockInteraction.KEEP; }

    /** canTriggerBlocks: 윈드 차지가 버튼·문을 움직이는가. 브리즈의 것은 mobGriefing 이 켜져 있어야 한다. */
    public boolean canTriggerBlocks() {
        if (interaction != BlockInteraction.TRIGGER_BLOCK) return false;
        return !(source instanceof org.domi.furnace.server.entity.BreezeWindCharge) || level.gameRule("mobGriefing");
    }

    public BlockInteraction interaction() { return interaction; }

    /** 바닐라 ServerExplosion.getDamageSource: 이 폭발의 피해 출처(원인·직접 엔티티까지). */
    public org.domi.furnace.server.entity.damage.DamageSource damageSource() {
        if (customDamage != null) return customDamage;
        org.domi.furnace.server.entity.Targetable attacker = causingExact || causingOverride != null ? causingOverride : indirectSourceEntity();
        org.domi.furnace.server.entity.Rider direct = source != null ? source : sourcePlayer;
        return org.domi.furnace.server.entity.damage.DamageSource.by(effectiveDamageType(attacker), direct,
                attacker instanceof org.domi.furnace.server.entity.Rider r ? r : null);
    }

    /** explosion(direct, causing): 둘 다 있으면 player_explosion(죽음 문구 death.attack.explosion.player). */
    private DamageType effectiveDamageType(org.domi.furnace.server.entity.Targetable attacker) {
        return damageType == DamageType.EXPLOSION && (source != null || sourcePlayer != null) && attacker != null ? DamageType.PLAYER_EXPLOSION : damageType;
    }

    /** shouldAffectBlocklikeEntities 의 답(0 = 아직 모름, 1 = 참, -1 = 거짓): 폭발 하나가 엔티티 수만큼 묻는다. */
    private int affectsBlocklike;

    /** 떨어진 아이템·액자·갑옷 거치대처럼 블록 같은 엔티티도 다치게 하는가: 윈드 차지면 아니다. */
    public boolean shouldAffectBlocklikeEntities() {
        if (affectsBlocklike == 0) {
            boolean affects = (level.gameRule("mobGriefing") || interaction.shouldAffectBlocklikeEntities())
                    && !(source instanceof org.domi.furnace.server.entity.AbstractWindCharge);
            affectsBlocklike = affects ? 1 : -1;
        }
        return affectsBlocklike > 0;
    }

    /** isSmall: 작은 쪽 입자를 쓰는가. */
    public boolean isSmall() { return radius < 2.0F || !interactsWithBlocks(); }

    public List<Pos> toBlow() {
        if (airCells >= 0) replayAirRays();
        return toBlow;
    }

    /** Explosion.getSeenPercent(center, entity): 상자 안 격자점에서 폭발 중심이 보이는 비율. 광선은 맞는 엔티티의 문맥(ctx)으로 본다. */
    public static float getSeenPercent(ChunkLevel level, double cx, double cy, double cz, AABB bb, CollisionContext ctx) {
        return getSeenPercent(level, cx, cy, cz, bb, ctx, null, null);
    }

    /** ctx 가 null 이면 광선을 쏠 때 e 의 문맥을 만든다. g(null 이면 없음)는 폭발 둘레 비트판: 상자와 중심 사이가 모두 공기면 광선을 쏘지 않고 1(모든 광선이 빗나가 i / j = 1.0F). */
    private static float getSeenPercent(ChunkLevel level, double cx, double cy, double cz, AABB bb, CollisionContext ctx, Entity e, ExplosionGrid g) {
        double d0 = 1.0 / ((bb.maxX() - bb.minX()) * 2.0 + 1.0);
        double d1 = 1.0 / ((bb.maxY() - bb.minY()) * 2.0 + 1.0);
        double d2 = 1.0 / ((bb.maxZ() - bb.minZ()) * 2.0 + 1.0);
        double d3 = (1.0 - Math.floor(1.0 / d0) * d0) / 2.0;
        double d4 = (1.0 - Math.floor(1.0 / d2) * d2) / 2.0;
        if (d0 < 0.0 || d1 < 0.0 || d2 < 0.0) return 0.0F;
        if (g != null) {
            double x0 = Math.min(cx, bb.minX()), y0 = Math.min(cy, bb.minY()), z0 = Math.min(cz, bb.minZ());
            double x1 = Math.max(cx, bb.maxX() + d3), y1 = Math.max(cy, bb.maxY()), z1 = Math.max(cz, bb.maxZ() + d4);
            if (!g.covers(x0, y0, z0, x1, y1, z1)) g = null;
            else if (g.airBox(x0, y0, z0, x1, y1, z1)) return 1.0F;
        }
        if (ctx == null) ctx = CollisionContext.of(e);
        int i = 0, j = 0;
        for (double f = 0.0; f <= 1.0; f += d0) {
            for (double f1 = 0.0; f1 <= 1.0; f1 += d1) {
                for (double f2 = 0.0; f2 <= 1.0; f2 += d2) {
                    double px = lerp(f, bb.minX(), bb.maxX()) + d3, py = lerp(f1, bb.minY(), bb.maxY()), pz = lerp(f2, bb.minZ(), bb.maxZ()) + d4;
                    if (g != null ? Clip.colliderMiss(level, ctx, px, py, pz, cx, cy, cz, g) : Clip.clipCollider(level, ctx, px, py, pz, cx, cy, cz).miss()) i++;
                    j++;
                }
            }
        }
        return (float) i / j;
    }

    private static double lerp(double t, double a, double b) { return a + t * (b - a); }

    /** 그 칸의 폭발 저항. NaN 이면 바닐라 Optional.empty(광선이 줄지 않는다). */
    private float blockResistance(Pos pos, int state, int fluid) {
        if (resistancePos != null && resistancePos.equals(pos)) return resistanceOverride;
        if (calculator != null && calculator.full()) return calculator.resistanceAt(pos, state, fluid);
        if (BlockInfo.get().isAir(state) && Fluids.isEmpty(fluid)) return Float.NaN;
        if (calculator != null) {
            Float r = calculator.blockResistance(state);
            if (r != null) return r < -1.0F ? Float.NaN : r;   // 윈드: 저항 없는 블록은 감쇠하지 않는다
        }
        float r = baseResistance(state, fluid);
        // EntityBasedExplosionDamageCalculator: 원인 엔티티가 있으면 그 엔티티가 저항을 고친다(TNT 수레의 레일)
        return source != null ? source.blockExplosionResistance(level, pos, state, r) : r;
    }

    /** Paper 만의 폭발 규칙(explosion.paper-rules, vanilla 프리셋은 끔): 0.1 미만 폭발, 머리 없는 피스톤 막기, 드래곤 피해. */
    private final boolean paperRules = org.domi.furnace.server.config.OperatorOptions.current().paperExplosionRules();

    /** ServerLevel.explode 의 뒤쪽: 폭발하고, 취소되지 않았으면 패킷을 보낸다. */
    public void explode() {
        if (!(paperRules && radius < 0.1F)) {   // Paper: 아주 작은 폭발은 패킷만
            hurtPhase();
            blockCount = airCells >= 0 ? airCells : toBlow.size();
            blockPhase();
        }
        if (serverLevelExplode && !wasCanceled) sendPackets();
    }

    private void sendPackets() {
        int sound = soundDirect ? -1 : org.domi.furnace.server.item.ItemContext.id("minecraft:sound_event", soundName);
        ParticleOptions particle = isSmall() ? smallParticle : largeParticle;
        level.forEachPlayer(p -> {
            double dx = p.x() - x, dy = p.y() - y, dz = p.z() - z;
            if (dx * dx + dy * dy + dz * dz < 4096.0) p.send(new ExplodePacket(x, y, z, radius, blockCount, hitPlayers.get(p), particle, sound, soundName, soundFixedRange, blockParticles));
        });
    }

    /** 앞쪽: 부서질 칸과 엔티티 피해·밀림(시험이 두 쪽 사이의 목록을 본다). */
    void hurtPhase() {
        ExplosionGrid g = null;
        if (radius >= 0.0F && radius <= MAX_GRID_RADIUS && Math.abs(x) < 2.9E7 && Math.abs(z) < 2.9E7 && Math.abs(y) < 1.0E6 && level.readsChunkBlocks()) {
            g = level.takeExplosionGrid(radius > SMALL_GRID_RADIUS);
        }
        try {
            hurtPhase(g);
        } finally {
            if (g != null) level.giveBackExplosionGrid(g);
        }
    }

    /** 작은 비트판(반폭 15칸)에 광선이 다 드는 가장 큰 반경: 1.3 × 8 / 0.225 걸음 × 0.3 칸 < 14. TNT 4, 엔드 수정 6, 위더 7. */
    private static final float SMALL_GRID_RADIUS = 8.0F;
    /** 큰 비트판(반폭 31칸)까지 쓰는 가장 큰 반경: 1.3 × 12 / 0.225 걸음 × 0.3 칸 < 21, 휘말리는 둘레 2 × 12 + 2 < 31. 빠른 TNT 수레가 11.5 까지 간다. */
    private static final float MAX_GRID_RADIUS = 12.0F;

    private void hurtPhase(ExplosionGrid g) {
        level.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.EXPLODE, new org.domi.furnace.server.entity.Vec3(x, y, z), org.domi.furnace.server.world.gameevent.GameEventContext.of(source != null ? source : sourcePlayer));   // dco:128 계산 전에 원인 엔티티로
        if (g != null) g.load(level, ExplosionGrid.floor(x), ExplosionGrid.floor(y), ExplosionGrid.floor(z), (int) Math.ceil(radius * 2.0F) + 2);
        if (g != null && calculator == null) castRays(g, source != null && !source.plainBlockExplosion());
        else castRays();
        final float f2 = radius * 2.0F;
        int k1 = (int) Math.floor(x - f2 - 1.0), l1 = (int) Math.floor(x + f2 + 1.0);
        int i2 = (int) Math.floor(y - f2 - 1.0), i1 = (int) Math.floor(y + f2 + 1.0);
        int j2 = (int) Math.floor(z - f2 - 1.0), j1 = (int) Math.floor(z + f2 + 1.0);
        AABB box = new AABB(k1, i2, j2, l1, i1, j1);
        boolean pushOnly = g != null && calculator == null;
        Entity[] targets = level.entities().collectBlast(excludeSourceFromDamage ? source : null, box, x, y, z, f2, g != null ? g.targets : new Entity[16], pushOnly ? t -> pushTnt(t, f2, g) : null);
        if (g != null) g.targets = targets;
        for (int i = 0; targets[i] != null; i++) {
            Entity e = targets[i];
            targets[i] = null;
            if (pushOnly && e instanceof PrimedTnt t && t.onlyPushedByBlast()) {
                pushTnt(t, f2, g);
                continue;
            }
            affectEntity(e, f2, g);
            if (g != null) g.refresh(level);
        }
        // 바닐라 Level.getEntities: 엔티티를 다 훑은 뒤 상자에 걸친 드래곤 파트들. 파트마다 자기 위치·상자·눈높이로 피해, 밀림은 효과가 없어 생략
        // (Paper 규칙에서는 파트를 따로 세지 않는다 — hurtBody)
        if (!paperRules) level.entities().forEachDragonPart(box, excludeSourceFromDamage ? source : null, part -> {
            affect(part.x(), part.y(), part.eyeY(), part.z(), part.boundingBox(), f2, part, g);
            if (g != null) g.refresh(level);
        });
        List<Player> players = new ArrayList<>();
        level.forEachPlayerIn(box, players::add);
        for (Player p : players) {
            if (excludeSourceFromDamage && p == sourcePlayer || p.vitals().isSpectator()) continue;
            double[] kb = affect(p.x(), p.y(), p.eyeY(), p.z(), p.boundingBox(), f2, p, g);
            if (g != null) g.refresh(level);
            if (kb == null) continue;
            // Paper: (세기 × 계산기 배수) × (1 − 폭발 밀림 저항) — 플레이어도 LivingEntity 라 저항이 곱해진다(마법 부여 폭발 보호 등)
            double pm = kb[3] * (calculator != null ? calculator.knockbackMultiplier(p) : 1.0F);
            pm *= 1.0 - org.domi.furnace.server.entity.PlayerAttributes.value(p, Attribute.EXPLOSION_KNOCKBACK_RESISTANCE);
            pm *= knockbackScale("minecraft:player");
            double[] vec = {kb[0] * pm, kb[1] * pm, kb[2] * pm};
            // Paper: 생물 밀림마다 EntityKnockbackEvent(EXPLOSION) — 취소면 0, 바꾸면 그 벡터를 더하고 맞은 플레이어 목록(패킷)에도 그 벡터
            vec = knockbackEvent(p, pm, p.motion().velocity(), vec);
            p.addDeltaMovement(vec[0], vec[1], vec[2]);   // 바닐라 Entity.push: 대상의 deltaMovement 에 더한다(패킷과 같은 벡터)
            if (!p.vitals().isCreative() || !p.vitals().isFlying()) hitPlayers.put(p, vec);
            p.vitals().onExplosionHit(source);
        }
        if (airCells >= 0 && g.refresh(level)) toBlow();   // 휘말린 쪽이 블록을 바꿨다 — 목록을 만들어 원래 길로
    }

    /**
     * 부술 블록이 하나도 없을 때 광선이 들른 칸(모두 공기) 수, 아니면 -1. blockPhase 는 이 수만큼 섞기 난수만 쓴다 —
     * 누가 목록을 보면({@link #toBlow()}) 그때 광선 세기와 들른 칸 표시로 같은 순서의 목록을 만든다.
     */
    private int airCells = -1;
    private float[] airPower;
    private long[] airVisited;
    private int airX, airY, airZ, airShift;

    /** 점화된 TNT 하나를 민다: affectEntity 에서 피해(점화된 TNT 는 받지 않는다)·생물 몫을 뺀 같은 식. */
    private void pushTnt(PrimedTnt t, float f2, ExplosionGrid g) {
        double dx = t.x() - x, dy = t.y() - y, dz = t.z() - z;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz), dist = len / f2;
        if (dist > 1.0 || len == 0.0) return;
        float seen = g.nearAir() && f2 <= g.center - 4 ? 1.0F : getSeenPercent(level, x, y, z, t.boundingBox(), null, t, g);
        double m = (1.0 - dist) * seen * knockbackScale("minecraft:tnt");
        t.push(dx / len * m, dy / len * m, dz / len * m);
    }

    /** 광선 방향 1352개(껍질 순서 j → k → l)의 한 걸음(단위 방향 × 0.3F). */
    private static final double[] STEP_X = new double[1352], STEP_Y = new double[1352], STEP_Z = new double[1352];
    static {
        int n = 0;
        for (int j = 0; j < 16; j++) for (int k = 0; k < 16; k++) for (int l = 0; l < 16; l++) {
            if (j != 0 && j != 15 && k != 0 && k != 15 && l != 0 && l != 15) continue;
            double d0 = j / 15.0F * 2.0F - 1.0F, d1 = k / 15.0F * 2.0F - 1.0F, d2 = l / 15.0F * 2.0F - 1.0F;
            double d3 = Math.sqrt(d0 * d0 + d1 * d1 + d2 * d2);
            STEP_X[n] = d0 / d3 * 0.3F;
            STEP_Y[n] = d1 / d3 * 0.3F;
            STEP_Z[n++] = d2 / d3 * 0.3F;
        }
    }

    /** 광선이 공기만 지날 때 k 번째 칸(0 부터)까지 밟는 가장 작은 세기 — 세기에서 0.225 를 거듭 빼는 float 계산 그대로 찾은 값(세기가 크면 걸음이 줄지 않는다). */
    private static final float[] STEP_POWER = new float[72];
    static {
        STEP_POWER[0] = Float.MIN_VALUE;
        for (int k = 1; k < STEP_POWER.length; k++) {
            int lo = Float.floatToIntBits(STEP_POWER[k - 1]), hi = Float.floatToIntBits(k * 0.25F);
            while (lo < hi) {
                int mid = lo + hi >>> 1;
                if (airSteps(Float.intBitsToFloat(mid)) > k) hi = mid;
                else lo = mid + 1;
            }
            STEP_POWER[k] = Float.intBitsToFloat(lo);
        }
    }

    private static int airSteps(float f) {
        int n = 0;
        for (; f > 0.0F; f -= 0.22500001F) n++;
        return n;
    }

    /**
     * {@link #castRays()} 와 같은 결과를 비트판으로: 난수 1352개를 같은 차례로 쓰고, 같은 걸음을 밟아, 공기가 아닌 칸만 저항을 읽는다(칸마다 한 번 —
     * 광선을 쏘는 동안 블록은 바뀌지 않는다). 부술 블록이 하나도 없으면(대부분) blockPhase 가 쓰는 것은 칸 수뿐이라 칸 수만 센다.
     * spare(점화된 TNT 수레)면 칸이나 그 윗칸이 공기가 아닌 곳에서만 원인 엔티티에게 부술지 묻는다({@link Entity#plainBlockExplosion}).
     */
    private void castRays(ExplosionGrid g, boolean spare) {
        RandomSource random = level.random();
        float[] power = g.floats;
        for (int i = 0; i < power.length; i++) power[i] = radius * (0.7F + random.nextFloat() * 0.6F);
        int minY = level.minBuildHeight() - g.oy, maxY = level.maxBuildHeight() - g.oy;
        java.util.Arrays.fill(g.visited, 0L);
        if (g.nearAir() && minY <= 0 && maxY >= g.size) {
            markAir(g, power);
        } else {
            java.util.Arrays.fill(g.known, 0L);
            if (markMixed(g, power, minY, maxY, spare)) {
                orderedRays(g, power, minY, maxY, spare);
                return;
            }
        }
        int count = 0;
        for (long row : g.visited) count += Long.bitCount(row);
        airCells = count;
        airPower = power.clone();
        airVisited = g.visited.clone();
        airX = g.ox;
        airY = g.oy;
        airZ = g.oz;
        airShift = g.shift;
    }

    /** 모든 광선이 적어도 이만큼은 걷는 것이 보장될 때만 안쪽을 한꺼번에 표시한다. */
    private static final int INNER_STEPS = 9;
    /**
     * 가운데가 폭발 중심에서 이 거리 안인 칸은 앞쪽 13걸음(3.6칸) 안에서 반드시 들르고, 거꾸로 앞 INNER_STEPS 걸음(2.4칸)은 이 칸들만 밟는다
     * (걸음 끝에서 그 칸 가운데까지는 √3/2 이하라 2.4 + 0.867 < 3.3). ExplosionRaysTest 가 옛 길과 견준다.
     */
    private static final double INNER_RADIUS = 3.3;

    /** 둘레가 모두 공기: 들른 칸만 표시한다. 걸음마다의 자리는 같은 덧셈을 거듭한 값이라 반올림까지 같다. */
    private void markAir(ExplosionGrid g, float[] power) {
        long[] visited = g.visited;
        int shift = g.shift;
        int n = power.length, ox = g.ox, oy = g.oy, oz = g.oz, from = 0;
        double[] px = g.px, py = g.py, pz = g.pz;
        java.util.Arrays.fill(px, x);
        java.util.Arrays.fill(py, y);
        java.util.Arrays.fill(pz, z);
        if (radius * 0.7F >= STEP_POWER[12]) {   // 가장 약한 광선도 13걸음
            g.markBall(x, y, z, INNER_RADIUS);
            from = INNER_STEPS;
            for (int k = 0; k < INNER_STEPS; k++) {
                for (int i = 0; i < n; i++) px[i] += STEP_X[i];
                for (int i = 0; i < n; i++) py[i] += STEP_Y[i];
                for (int i = 0; i < n; i++) pz[i] += STEP_Z[i];
            }
        }
        for (int i = 0; i < n; i++) {
            float f = power[i];
            int steps = (int) (f * 4.4444447F);
            while (steps < STEP_POWER.length && f >= STEP_POWER[steps]) steps++;
            while (steps > 0 && f < STEP_POWER[steps - 1]) steps--;
            double ax = px[i], ay = py[i], az = pz[i], sx = STEP_X[i], sy = STEP_Y[i], sz = STEP_Z[i];
            for (int k = from; k < steps; k++) {
                visited[ExplosionGrid.floor(ay) - oy << shift | ExplosionGrid.floor(az) - oz] |= 1L << ExplosionGrid.floor(ax) - ox;
                ax += sx;
                ay += sy;
                az += sz;
            }
        }
    }

    /** 원인 엔티티가 남기는 칸인가(부술 목록에 넣지 않는다). row 는 격자 줄 — 광선은 격자 끝까지 가지 않아 윗줄도 격자 안이다. */
    private boolean spared(ExplosionGrid g, int row, int cx) {
        if (((g.rows[row] | g.rows[row + g.size]) & 1L << cx) == 0) return false;
        Pos pos = g.pos(row, cx);
        return !source.shouldBlockExplode(level, pos, level.getBlockState(pos), 0.0F);
    }

    /** 블록이 섞인 둘레: 들른 칸을 표시하고, 부술 블록(공기가 아닌 칸)이나 남기는 칸을 하나라도 들르면 바로 참을 돌려준다. */
    private boolean markMixed(ExplosionGrid g, float[] power, int minY, int maxY, boolean spare) {
        long[] rows = g.rows, visited = g.visited;
        int shift = g.shift;
        int ox = g.ox, oy = g.oy, oz = g.oz;
        for (int i = 0; i < power.length; i++) {
            double sx = STEP_X[i], sy = STEP_Y[i], sz = STEP_Z[i];
            double px = x, py = y, pz = z;
            for (float f = power[i]; f > 0.0F; f -= 0.22500001F) {
                int cy = ExplosionGrid.floor(py) - oy;
                if (cy < minY || cy >= maxY) break;
                int cx = ExplosionGrid.floor(px) - ox;
                int row = cy << shift | ExplosionGrid.floor(pz) - oz;
                long bit = 1L << cx;
                if ((rows[row] & bit) != 0) {
                    float res = resistance(g, row, cx);
                    if (!Float.isNaN(res)) f -= (res + 0.3F) * 0.3F;
                    if (f > 0.0F) return true;
                    break;
                }
                if (spare && spared(g, row, cx)) return true;
                visited[row] |= bit;
                px += sx;
                py += sy;
                pz += sz;
            }
        }
        return false;
    }

    /** 부술 블록이 있는 폭발: 칸을 처음 들른 순서로 HashSet 에 넣는다(반복 순서가 바닐라와 같아진다). */
    private void orderedRays(ExplosionGrid g, float[] power, int minY, int maxY, boolean spare) {
        long[] rows = g.rows, visited = g.visited;
        int shift = g.shift;
        java.util.Arrays.fill(visited, 0L);
        int ox = g.ox, oy = g.oy, oz = g.oz;
        Set<VanillaPos> set = new HashSet<>();
        for (int i = 0; i < power.length; i++) {
            double sx = STEP_X[i], sy = STEP_Y[i], sz = STEP_Z[i];
            double px = x, py = y, pz = z;
            for (float f = power[i]; f > 0.0F; f -= 0.22500001F) {
                int cy = ExplosionGrid.floor(py) - oy;
                if (cy < minY || cy >= maxY) break;
                int cx = ExplosionGrid.floor(px) - ox, cz = ExplosionGrid.floor(pz) - oz;
                int row = cy << shift | cz;
                long bit = 1L << cx;
                if ((rows[row] & bit) != 0) {
                    float res = resistance(g, row, cx);
                    if (!Float.isNaN(res)) f -= (res + 0.3F) * 0.3F;
                    if (!(f > 0.0F)) break;
                }
                if ((visited[row] & bit) == 0) {
                    visited[row] |= bit;
                    if (!spare || !spared(g, row, cx)) {
                        Pos pos = new Pos(cx + ox, cy + oy, cz + oz);
                        set.add(new VanillaPos(pos));
                        if ((rows[row] & bit) != 0) addPistonBase(set, pos, level.getBlockState(pos));
                    }
                }
                px += sx;
                py += sy;
                pz += sz;
            }
        }
        for (VanillaPos v : set) toBlow.add(v.pos);
    }

    /** airCells 의 목록: 광선은 들른 칸 표시를 벗어나는 곳(막은 블록·세계 높이 밖 — 둘 다 표시되지 않는다)에서 멈춘 것이다. 지금의 블록은 보지 않는다. */
    private void replayAirRays() {
        airCells = -1;
        long[] left = airVisited.clone();
        Set<VanillaPos> set = new HashSet<>();
        for (int i = 0; i < airPower.length; i++) {
            double px = x, py = y, pz = z;
            for (float f = airPower[i]; f > 0.0F; f -= 0.22500001F) {
                int cx = ExplosionGrid.floor(px) - airX, cy = ExplosionGrid.floor(py) - airY, cz = ExplosionGrid.floor(pz) - airZ;
                int row = cy << airShift | cz;
                long bit = 1L << cx;
                if ((airVisited[row] & bit) == 0) break;
                if ((left[row] & bit) != 0) {
                    left[row] &= ~bit;
                    set.add(new VanillaPos(new Pos(cx + airX, cy + airY, cz + airZ)));
                }
                px += STEP_X[i];
                py += STEP_Y[i];
                pz += STEP_Z[i];
            }
        }
        airPower = null;
        airVisited = null;
        for (VanillaPos v : set) toBlow.add(v.pos);
    }

    private float resistance(ExplosionGrid g, int row, int cx) {
        int cell = row << g.shift | cx;
        long bit = 1L << cx;
        if ((g.known[row] & bit) != 0) return g.resistance[cell];
        Pos pos = g.pos(row, cx);
        g.known[row] |= bit;
        return g.resistance[cell] = blockResistance(pos, level.getBlockState(pos), level.getFluidState(pos));
    }

    /** Paper(allow-headless-pistons=false): 움직이는 피스톤 머리가 터지면 받침도 함께 터진다(머리 없는 피스톤 방지). */
    private void addPistonBase(Set<VanillaPos> set, Pos pos, int state) {
        if (!paperRules || !(BlockBehaviors.of(state) instanceof org.domi.furnace.server.block.types.MovingPistonBlock)) return;
        if (level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.PistonMovingBlockEntity be && be.isSourcePiston()) {
            set.add(new VanillaPos(pos.relative(Dir.opposite(be.getDirection()))));
        }
    }

    /** 바닐라 그대로 칸마다 묻는 광선(계산기·큰 폭발). */
    private void castRays() {
        // 바닐라는 Sets.newHashSet() 에 BlockPos 를 모은 뒤 그 반복 순서대로 toBlow 에 넣는다 — 섞기(Util.shuffle) 전 순서가 곧
        // 부수기·드롭 순서를 정하므로, BlockPos(Vec3i) 해시를 쓰는 HashSet 으로 같은 반복 순서를 만든다(Pos 레코드 해시는 다르다).
        Set<VanillaPos> set = new HashSet<>();
        for (int j = 0; j < 16; j++) {
            for (int k = 0; k < 16; k++) {
                for (int l = 0; l < 16; l++) {
                    if (j == 0 || j == 15 || k == 0 || k == 15 || l == 0 || l == 15) {
                        double d0 = j / 15.0F * 2.0F - 1.0F;
                        double d1 = k / 15.0F * 2.0F - 1.0F;
                        double d2 = l / 15.0F * 2.0F - 1.0F;
                        double d3 = Math.sqrt(d0 * d0 + d1 * d1 + d2 * d2);
                        d0 /= d3;
                        d1 /= d3;
                        d2 /= d3;
                        float f = radius * (0.7F + level.random().nextFloat() * 0.6F);
                        double px = x, py = y, pz = z;
                        for (; f > 0.0F; f -= 0.22500001F) {
                            Pos pos = new Pos((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz));
                            if (!level.isInWorldBounds(pos)) break;
                            int state = level.getBlockState(pos);
                            int fluid = level.getFluidState(pos);
                            float res = blockResistance(pos, state, fluid);
                            if (!Float.isNaN(res)) f -= (res + 0.3F) * 0.3F;
                            if (f > 0.0F && shouldBlockExplode(pos, state, f)) {
                                set.add(new VanillaPos(pos));
                                addPistonBase(set, pos, state);
                            }
                            px += d0 * 0.3F;
                            py += d1 * 0.3F;
                            pz += d2 * 0.3F;
                        }
                    }
                }
            }
        }
        for (VanillaPos v : set) toBlow.add(v.pos);
    }

    /** furnace.yml explosions.knockback-percent 의 배율(기본 1). */
    private double knockbackScale(String victim) {
        var game = level.game();
        var key = org.domi.furnace.server.config.game.GameKeys.EXPLOSION_KNOCKBACK;
        return (game.typed(key) ? game.d(key, org.domi.furnace.server.entity.EntityType.registryId(victim)) : game.d(key)) / 100;
    }

    private void affectEntity(Entity e, float f2, ExplosionGrid g) {
        if (e.ignoreExplosion(this)) return;
        double[] kb = affect(e.x(), e.y(), e.eyeYForExplosion(), e.z(), e.boundingBox(), f2, e, g);
        if (kb == null) return;
        double m = kb[3];
        if (calculator != null) m *= calculator.knockbackMultiplier(e);
        m *= knockbackScale(e.type().name());
        double[] vec = {kb[0] * m, kb[1] * m, kb[2] * m};
        if (e instanceof LivingEntity le) {
            m *= 1.0 - le.attributeValue(Attribute.EXPLOSION_KNOCKBACK_RESISTANCE);
            vec = new double[] {kb[0] * m, kb[1] * m, kb[2] * m};
            // Paper: 생물 밀림마다 EntityKnockbackEvent(EXPLOSION) — 취소면 0, 바꾸면 그 벡터
            vec = knockbackEvent(le, m, new double[] {e.vx(), e.vy(), e.vz()}, vec);
        }
        e.push(vec[0], vec[1], vec[2]);
    }

    /**
     * Paper CraftEventFactory.callEntityKnockbackEvent(…, EXPLOSION, force, vec): Bukkit 이벤트가 최종 속도(지금 + vec)를 들고, 그 뒤 더할 벡터를 (최종 − 지금)으로
     * 다시 구한다 — 구독자가 없어도 늘 거치는 그 덧셈·뺄셈을 그대로 한다(비트까지 같게). 취소면 0 벡터.
     */
    private double[] knockbackEvent(org.domi.furnace.server.entity.Rider target, double force, double[] velocity, double[] vec) {
        double[] round = {(velocity[0] + vec[0]) - velocity[0], (velocity[1] + vec[1]) - velocity[1], (velocity[2] + vec[2]) - velocity[2]};
        return level.gameEvents().entityKnockback(target, knockbackSource(), knockbackDamager(), "EXPLOSION", force, velocity, round);
    }

    /** Paper 밀림 이벤트의 Bukkit 쪽 원인(EntityKnockbackByEntityEvent#getSourceEntity): 폭발한 엔티티. */
    private org.domi.furnace.server.entity.Rider knockbackSource() { return source != null ? source : sourcePlayer; }

    /** Paper 밀림 이벤트의 Paper 쪽 원인(getHitBy): 피해 출처의 원인 엔티티, 없으면 폭발한 엔티티. */
    private org.domi.furnace.server.entity.Rider knockbackDamager() {
        org.domi.furnace.server.entity.Rider causing;
        if (customDamage != null) {
            causing = customDamage.causing();
        } else if (damageType == DamageType.BAD_RESPAWN_POINT) {
            causing = null;
        } else {
            var t = causingExact || causingOverride != null ? causingOverride : indirectSourceEntity();
            causing = t instanceof org.domi.furnace.server.entity.Rider r ? r : null;
        }
        return causing != null ? causing : knockbackSource();
    }

    /** 대상 하나에 피해를 주고 [방향 x, y, z, 밀림 세기(계산기 배수까지)]를 돌려준다(범위 밖이면 null). */
    private double[] affect(double tx, double ty, double teye, double tz, AABB bb, float f2, Object target, ExplosionGrid g) {
        double ddx = tx - x, ddy = ty - y, ddz = tz - z;
        double dist = Math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz) / f2;
        if (dist > 1.0) return null;
        double dx = tx - x, dy = teye - y, dz = tz - z;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len == 0.0) return null;
        dx /= len;
        dy /= len;
        dz /= len;
        Object dmgTarget = target instanceof org.domi.furnace.server.entity.EnderDragonPart part ? part.parent : target;   // 파트는 부모 종류로 판정
        boolean full = calculator != null && calculator.full();
        // 플러그인 계산기(full)는 플레이어도 같은 판정, 윈드 차지 계산기는 아무도 다치게 하지 않는다
        boolean hurts = calculator == null || (full ? calculator.shouldDamageTarget(dmgTarget) : dmgTarget instanceof Entity te && calculator.shouldDamageEntity(te));
        float multiplier = calculator == null ? 1.0F : calculator.knockbackMultiplier(target);
        float seen = 0.0F;
        if (hurts || multiplier != 0.0F) {   // 다치지도 밀리지도 않으면 시야 광선을 쏘지 않는다
            // ClipContext(…, entity): 맞는 엔티티(엔더 드래곤 부위면 부위 — 생물이 아니라 발 높이만 문맥)
            CollisionContext ctx = target instanceof org.domi.furnace.server.entity.Rider r ? CollisionContext.of(r)
                    : target instanceof org.domi.furnace.server.entity.EnderDragonPart part ? CollisionContext.atBottom(part.y()) : CollisionContext.EMPTY;
            seen = getSeenPercent(level, x, y, z, bb, ctx, null, g);
        }
        double d10 = (1.0 - dist) * seen;
        // Paper: 피해 이벤트가 취소된 대상은 밀지도 않는다(Entity.lastDamageCancelled — 피해를 주기 전에 지우고 준 뒤에 본다)
        if (dmgTarget instanceof Player p) p.lastDamageCancelled = false;
        else if (dmgTarget instanceof Entity e) e.lastDamageCancelled = false;
        if (hurts) {
            float damage = (float) ((d10 * d10 + d10) / 2.0 * 7.0 * f2 + 1.0);
            if (full) {   // 피해량도 플러그인 계산기가 정한다
                int part = target instanceof org.domi.furnace.server.entity.EnderDragonPart p ? p.id() - p.parent.id() - 1 : -1;
                damage = calculator.damageAmount(dmgTarget, part, seen, damage);
            }
            hurtBody(target, damage);
        }
        if (dmgTarget instanceof Player p ? p.lastDamageCancelled : dmgTarget instanceof Entity e && e.lastDamageCancelled) return null;
        return new double[] {dx, dy, dz, d10 * multiplier};
    }

    protected boolean shouldBlockExplode(Pos pos, int state, float power) {
        if (calculator != null && calculator.full()) return calculator.shouldBlockExplode(pos, state, power);
        return calculator != null || source == null || source.shouldBlockExplode(level, pos, state, power);
    }

    /** Paper: 엔더 드래곤은 본체 기준으로 센 피해를 파트마다 주고 본체에는 따로 주지 않는다. */
    private void hurtBody(Object t, float damage) {
        if (paperRules && t instanceof org.domi.furnace.server.entity.EnderDragon dragon) {
            for (var part : dragon.subEntities) hurtTarget(part, damage);
        } else {
            hurtTarget(t, damage);
        }
    }

    private void hurtTarget(Object t, float damage) {
        if (damageType == DamageType.BAD_RESPAWN_POINT && explodedState != 0) {
            // Paper badRespawnPointExplosion(center, 터지기 전 블록 상태): 블록은 없고 상태 스냅샷만(EntityDamageByBlockEvent.getDamagerBlockState), 피해 위치는 폭발 중심
            var extras = org.domi.furnace.server.entity.damage.DamageContext.Extras.blockState(
                    new Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)), explodedState).at(new double[] {x, y, z});
            org.domi.furnace.server.entity.damage.DamageContext.run(extras, () -> { hurtTargetNow(t, damage); return true; });
        } else {
            hurtTargetNow(t, damage);
        }
    }

    private void hurtTargetNow(Object t, float damage) {
        if (customDamage != null) {
            hurtCustom(t, damage);
            return;
        }
        // 바닐라 DamageSources.explosion(this) = explosion(직접 원인, getIndirectSourceEntity): 원인을 따로 주지 않았으면 간접 원인(TNT 주인·생물·투사체의 생물 주인)
        org.domi.furnace.server.entity.Targetable attacker = causingExact || causingOverride != null ? causingOverride : indirectSourceEntity();
        DamageType type = effectiveDamageType(attacker);
        Entity.Damage dmg = type == DamageType.BAD_RESPAWN_POINT ? BAD_RESPAWN_POINT_DAMAGE : type == DamageType.PLAYER_EXPLOSION ? PLAYER_EXPLOSION_DAMAGE : Entity.Damage.EXPLOSION;
        if (t instanceof org.domi.furnace.server.entity.EnderDragonPart part) {
            part.hurtVia(dmg, damage, attacker, source);
        } else if (t instanceof LivingEntity le) {
            le.hurtByVia(dmg, damage, attacker, source);
        } else if (t instanceof Player p) {
            p.vitals().hurtVia(type, damage, attacker, p.shieldSource(type.key(), attacker, source), source);   // 원인 위치 = 폭발 원인 엔티티
        } else if (t instanceof Entity e) {
            e.hurt(dmg, damage);
        }
    }

    /** 바닐라 entity.hurt(this.damageSource, …) 그대로: 대상 종류마다 서버 피해 입구(DamageCommand.hurt 와 같은 꼴), Paper 덧붙임은 피해 이벤트에만. */
    private void hurtCustom(Object t, float damage) {
        var src = customDamage;
        org.domi.furnace.server.entity.damage.DamageContext.run(customExtras, () -> {
            if (t instanceof org.domi.furnace.server.entity.EnderDragonPart part) return part.hurtVia(Entity.Damage.of(src.type()), damage, src.attacker(), src.directEntity());
            if (t instanceof Player p) return p.vitals().hurt(src, damage);
            if (t instanceof LivingEntity le) return le.hurtBySource(src, damage);
            return t instanceof Entity e && e.hurtBy(Entity.Damage.of(src.type()), damage, src.attacker());
        });
    }

    private static final Entity.Damage BAD_RESPAWN_POINT_DAMAGE = new Entity.Damage("bad_respawn_point", false, true, false);
    private static final Entity.Damage PLAYER_EXPLOSION_DAMAGE = new Entity.Damage("player_explosion", false, true, false);

    /** 뒤쪽: 블록 건드리기(interactWithBlocks)와 불(createFire). */
    void blockPhase() {
        if (interactsWithBlocks()) interactWithBlocks();
        if (fire && !wasCanceled) createFire();
        if (!interactsWithBlocks()) {   // 부순 칸이 없다
            airCells = -1;
            toBlow.clear();
        }
    }

    private void interactWithBlocks() {
        if (airCells >= 0) {   // 부술 칸이 없다: 섞기가 쓸 난수만 같은 차례로 쓴다
            RandomSource random = level.random();
            for (int i = airCells; i > 1; i--) random.nextInt(i);
            airCells = -1;
            airPower = null;
            airVisited = null;
        } else {
            shuffle(toBlow, level.random());
            // Paper(CraftBukkit): 섞은 목록을 뒤에서부터 훑어 공기가 아닌 칸만 모은 목록을 폭발 이벤트에 주고, 구독자가 없어도 이벤트 뒤
            // 목록을 그것으로 바꾼다 — 부수기·드롭·불은 이 목록으로 한다(공기였던 칸에는 불이 붙지 않는다)
            List<Pos> paper = new ArrayList<>(toBlow.size());
            for (int i = toBlow.size() - 1; i >= 0; i--) {
                Pos p = toBlow.get(i);
                if (!BlockInfo.get().isAir(level.getBlockState(p))) paper.add(p);
            }
            toBlow.clear();
            toBlow.addAll(paper);
        }
        // 플러그인 EntityExplodeEvent/BlockExplodeEvent(CraftBukkit 처럼 섞은 뒤): 목록을 고치거나, 취소하면 블록·불·패킷 모두 없음
        if (!level.gameEvents().explode(level.dimension(), source, sourcePlayer, x, y, z,
                explodedState != 0 ? explodedState : level.getBlockState(new Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z))), toBlow, this)) {
            wasCanceled = true;   // Paper: 취소돼도 목록은 이벤트의 블록 목록으로 바꾼 뒤 멈춘다
            return;
        }
        List<Drop> drops = new ArrayList<>();
        boolean byPlayer = !toBlow.isEmpty() && indirectSourceEntity() instanceof Player;
        for (Pos pos : toBlow) {
            int state = level.getBlockState(pos);
            BlockBehavior b = BlockBehaviors.at(level, pos, state);
            if (interaction != BlockInteraction.TRIGGER_BLOCK) {
                if (BlockInfo.get().isAir(state)) continue;
                if (b instanceof org.domi.furnace.server.block.types.TntBlock && !org.domi.furnace.server.block.types.TntBlock.allow(level, pos, "EXPLOSION", source, null)) {
                    level.sendBlockUpdated(pos);
                    continue;
                }
                b.beforeExplosionHit(state, level, pos, this);
                destroyBlock(b, state, pos, byPlayer, drops);
            }
            b.onExplosionHit(state, level, pos, this);
        }
        for (Drop d : drops) level.popResource(d.pos, d.stack);
    }

    /** BlockBehaviour.onExplosionHit: 떨굴 것을 모으고 칸을 비운다. */
    private void destroyBlock(BlockBehavior b, int state, Pos pos, boolean byPlayer, List<Drop> drops) {
        if (b.dropFromExplosion()) {
            Object be = level.getBlockEntity(pos);
            Float rad = yield < 1.0F ? 1.0F / yield : null;   // Paper: yield < 1 일 때만 EXPLOSION_RADIUS = 1/yield
            b.spawnAfterBreak(state, level, pos, ItemStack.EMPTY, byPlayer);   // 숨은 좀벌레, 플레이어가 일으켰으면 경험치
            org.domi.furnace.server.block.types.BeehiveBlock.onExplodedBy(source, be, state, level);   // 바닐라 BeehiveBlock.getDrops 의 this_entity 검사
            for (ItemStack s : b.getDrops(state, level, pos, be, null, ItemStack.EMPTY, rad)) addOrAppendStack(drops, s, pos);
        }
        level.setBlock(pos, 0, 3, 512);
        b.wasExploded(level, pos, this);
    }

    /** createFire: 칸마다 레벨 난수 1/3 로, 비었고 아래가 꽉 찬 블록이면 불을 놓는다. */
    private void createFire() {
        for (Pos pos : toBlow()) {
            if (level.random().nextInt(3) == 0 && BlockInfo.get().isAir(level.getBlockState(pos)) && isSolidRender(level.getBlockState(pos.below()))
                    && level.gameEvents().blockIgniteByExplosion(level.dimension(), pos, source, sourcePlayer)) {
                level.setBlock(pos, org.domi.furnace.server.block.types.BaseFireBlock.getState(level, pos), 3, 512);
            }
        }
    }

    /** BlockState.isSolidRender: 가리는 블록이고 가림 모양이 꽉 찬 상자. */
    private static boolean isSolidRender(int state) {
        if (!BlockInfo.get().canOcclude(Blocks.get().blockOf(state))) return false;
        double[] b = BlockInfo.get().occlusionShape(state).bounds();
        return b != null && b[0] <= 0.0 && b[1] <= 0.0 && b[2] <= 0.0 && b[3] >= 1.0 && b[4] >= 1.0 && b[5] >= 1.0 && BlockInfo.get().occlusionShape(state).boxCount() == 1;
    }

    /**
     * 바닐라 BlockPos 와 같은 해시(Vec3i.hashCode)를 가진 열쇠 — HashSet 반복 순서를 바닐라와 맞춘다. Comparable 로 만들지 않는다:
     * BlockPos 는 Comparable<Vec3i> 를 물려받아 HashMap 이 "자기 자신과 비교 가능한 키"로 보지 않으므로(comparableClassFor = null),
     * 트리 칸에서도 같은 길(해시 → tieBreakOrder)을 타야 한다. 해시가 같은 두 칸이 트리 칸(한 칸 8개 이상, 표 64 이상)에 들어가면
     * 순서가 identityHashCode 로 갈리는데, 그때는 바닐라 자신도 실행마다 다르다(검토 측정: 반경 48 까지 트리 칸 없음).
     */
    private record VanillaPos(Pos pos) {
        @Override public int hashCode() { return (pos.y() + pos.z() * 31) * 31 + pos.x(); }
        @Override public boolean equals(Object o) { return o instanceof VanillaPos v && v.pos.equals(pos); }
    }

    private static void shuffle(List<Pos> list, org.domi.furnace.server.block.RandomSource r) {
        for (int i = list.size(); i > 1; i--) {   // Util.shuffle: Collections.shuffle 과 같은 방식(뒤에서부터 교환)
            int j = r.nextInt(i);
            Pos tmp = list.get(i - 1);
            list.set(i - 1, list.get(j));
            list.set(j, tmp);
        }
    }

    /** StackCollector: 떨굴 아이템 하나와 놓을 칸(처음 나온 칸). */
    static final class Drop {
        final Pos pos;
        ItemStack stack;

        Drop(Pos pos, ItemStack stack) {
            this.pos = pos;
            this.stack = stack;
        }
    }

    /** addOrAppendStack: 두 스택을 합쳐 한 스택에 들어갈 때만(ItemEntity.areMergable) 16개까지 합치고, 남으면 다음 스택을 본다. */
    static void addOrAppendStack(List<Drop> drops, ItemStack stack, Pos pos) {
        if (stack.isEmpty()) return;   // Paper
        int max = org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(stack);
        for (Drop d : drops) {
            ItemStack s = d.stack;
            if (s.count() + stack.count() > max || !s.sameItemSameComponents(stack)) continue;
            int moved = Math.min(Math.min(max, 16) - s.count(), stack.count());
            d.stack = s.withCount(s.count() + moved);
            stack = stack.withCount(stack.count() - moved);
            if (stack.isEmpty()) return;
        }
        drops.add(new Drop(pos, stack));
    }
}
