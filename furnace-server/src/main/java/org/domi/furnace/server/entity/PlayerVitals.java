// 플레이어 생존 상태 — 게임 모드·능력·체력·흡수·허기·경험치·공기·낙하 거리·무적 틱·사망/리스폰.
// 바닐라 ServerPlayer/Player/LivingEntity 의 해당 부분을 옮겼다. 모든 메서드는 이 객체로 동기화돼
// region 스레드(틱·낙하), 명령 스레드(/gamemode·/kill·/xp), netty 스레드(저장·리스폰)에서 안전하게 부를 수 있다.
// 블록을 봐야 하는 판정(물·사다리·착지 블록)은 소유 region 이 계산해 인자로 넘긴다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.config.game.GameKey;
import org.domi.furnace.server.config.game.GameKeys;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause;
import org.domi.furnace.server.entity.damage.CombatRules;
import org.domi.furnace.server.entity.damage.CombatTracker;
import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.net.protocol.play.DamageEvent;
import org.domi.furnace.server.net.protocol.play.EntityEvent;
import org.domi.furnace.server.net.protocol.play.GameEvent;
import org.domi.furnace.server.net.protocol.play.PlayerCombatKill;
import org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.net.protocol.play.SetExperience;
import org.domi.furnace.server.net.protocol.play.SetHealth;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;

public class PlayerVitals {

    public static final float MAX_HEALTH = 20.0f;
    public static final int MAX_AIR = 300;
    private static final int CLIENT_LOAD_TIMEOUT_TICKS = 60;

    /** 생존 상태가 서버에 묻거나 시키는 것. 스레드 안전해야 한다. */
    public interface Env {
        Difficulty difficulty();

        /** 그 차원 월드의 난이도(Paper: 플레이어가 있는 레벨의 level.dat). */
        default Difficulty difficulty(String dimension) { return difficulty(); }

        boolean gameRule(String name);

        /** 그 차원 월드의 게임 규칙(월드마다 — Paper ServerLevel.getGameRules). */
        default boolean gameRule(String dimension, String name) { return gameRule(name); }

        /** 그 차원 월드의 furnace.yml 값. */
        default GameValues game(String dimension) { return GameValues.DEFAULT; }

        /** 서버 설정 pvp(전용 서버에서 스폰 무적이 낙하 피해를 막지 않는 조건). */
        boolean pvp();

        /** 그 차원 월드의 pvp(플러그인이 월드별로 바꿀 수 있다, Paper Level.pvpMode). */
        default boolean pvp(String dimension) { return pvp(); }

        /** 그 차원 월드의 플러그인 켬·끔 값(허공 피해). */
        /** 천장 있는 월드에서 그 높이가 허공 피해를 받는 곳인가(furnace.yml nether-roof). */
        default boolean inNetherRoof(String dimension, double y) { return false; }

        default org.domi.furnace.server.world.WorldToggles toggles(String dimension) { return org.domi.furnace.server.world.WorldToggles.NONE; }

        /** 접속자 전원에게 시스템 메시지(콘솔 기록 포함) — 바닐라 PlayerList.broadcastSystemMessage. */
        void broadcastSystemMessage(Text message);

        /** 바닐라 ServerPlayer.die 의 사망 메시지 전달(팀 deathMessageVisibility 반영). 기본은 전원. */
        default void broadcastDeathMessage(Player player, Text message) { broadcastSystemMessage(message); }

        /** 접속자 전원에게 패킷. */
        void broadcastAll(Packet packet);

        /** 이 엔티티를 추적(화면에 보고) 중인 다른 플레이어에게 패킷. */
        void broadcastToTrackers(int entityId, Packet packet);

        /**
         * 사망 직전(플러그인 PlayerDeathEvent) — 메시지(null = 알리지 않음)·떨어뜨릴 아이템·경험치·인벤토리/경험치 유지를 바꿀 수 있다.
         * drops 는 죽는 순간 인벤토리에서 모은 목록(소멸 저주 제외), droppedExp 는 바닐라 기본 경험치량, maxHealth 는 취소 때 되살릴 체력의 기본값, killing 은 죽인 피해, sound 는 낼 소리다.
         * 결과가 cancelled 면 죽지 않는다.
         */
        default DeathOutcome death(Player player, Text message, boolean keepInventory, List<ItemStack> drops, int droppedExp, float maxHealth,
                                   org.domi.furnace.server.entity.damage.DeathSource killing, org.domi.furnace.api.event.entity.DeathSound sound) {
            return DeathOutcome.unchanged(message, keepInventory, drops, droppedExp, sound);
        }

        /** 플러그인 이벤트 입구(피해·텔레포트). 기본은 아무것도 안 한다. */
        default org.domi.furnace.server.plugin.GameEvents gameEvents() { return org.domi.furnace.server.plugin.GameEvents.NONE; }

        /** 게임 모드가 바뀌기 직전(플러그인 PlayerGameModeChangeEvent) — false 면 바꾸지 않는다. onCancel(null 가능)은 취소 글이 있으면 받는다. */
        default boolean allowGameModeChange(Player player, GameMode mode, org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause cause,
                                            java.util.function.Consumer<Text> onCancel) {
            return true;
        }

        /** 월드 보더 밖 피해량(0 = 없음). */
        default float borderDamage(double x, double y, double z) { return 0f; }

        /** 그 플레이어 기준 보더 밖 피해 — 플러그인이 enforce 한 개인 보더가 있으면 그것으로(PlayerViews). */
        default float borderDamage(Player player, double x, double y, double z) { return borderDamage(x, y, z); }

        Env DEFAULT = new Env() {
            public Difficulty difficulty() { return Difficulty.EASY; }
            public boolean gameRule(String name) { return !name.equals("keepInventory") && !name.equals("doImmediateRespawn"); }
            public boolean pvp() { return true; }
            public void broadcastSystemMessage(Text message) {}
            public void broadcastAll(Packet packet) {}
            public void broadcastToTrackers(int entityId, Packet packet) {}
        };
    }

    /**
     * 사망 처리 결과. drops 는 이 목록대로 던지고(keepInventory 와 무관), keepInventory 가 false 면 인벤토리를 비우되 itemsToKeep 와 같은 칸은 남긴다.
     * newExp·newLevel·newTotalExp 는 keepLevel 이 false 일 때 리스폰 경험치(바닐라 기본은 전부 0). dropExperience 가 false 면 구슬이 없다.
     * cancelled 면 죽지 않는다(체력이 0 이하면 reviveHealth 로) — 나머지 값은 보지 않는다.
     */
    public record DeathOutcome(Text message, boolean keepInventory, boolean keepLevel, List<ItemStack> drops, int droppedExp,
                               int newExp, int newLevel, int newTotalExp, List<ItemStack> itemsToKeep, boolean dropExperience,
                               boolean cancelled, float reviveHealth, org.domi.furnace.api.event.entity.DeathSound sound) {
        public DeathOutcome {
            if (itemsToKeep == null) itemsToKeep = List.of();
        }

        /** 플러그인이 아무것도 바꾸지 않은 기본 결과: keepLevel 은 keepInventory 와 같다. */
        public static DeathOutcome unchanged(Text message, boolean keepInventory, List<ItemStack> drops, int droppedExp,
                                             org.domi.furnace.api.event.entity.DeathSound sound) {
            return new DeathOutcome(message, keepInventory, keepInventory, drops, droppedExp, 0, 0, 0, List.of(), true, false, 0f, sound);
        }
    }

    /** 죽을 때 소유 연결이 할 일(드롭 던지기·인벤토리 비우기 등). netty 이벤트 루프로 넘겨 실행된다. */
    public interface DeathListener {
        /**
         * @param drops     이벤트가 정한 떨어뜨릴 목록
         * @param originals 죽는 순간 인벤토리에서 뜬 스택(소멸 저주 제외) — 목록의 원래 스택은 이 객체 그대로다. 목록을 뜬 뒤 이벤트 루프가 처리한
         *                  패킷(버리기·창 클릭)이 인벤토리에서 꺼낸 아이템이 두 번 나오지 않게, 연결 쪽이 지금 인벤토리와 신원으로 맞춰 본다.
         * @param itemsToKeep keepInventory 가 false 일 때 비우지 않고 남길 아이템(Paper getItemsToKeep — 값으로 칸과 맞춘다, 남으면 새로 넣는다)
         */
        void onDeath(boolean keepInventory, List<ItemStack> drops, List<ItemStack> originals, List<ItemStack> itemsToKeep);
    }

    /**
     * 틱마다 region 이 블록을 보고 계산해 넘기는 주변 상태. inWall 은 Entity.isInWall(눈 높이 질식 블록), inPowderSnow 는 이번 틱 서버 move 의
     * checkInsideBlocks 가 가루눈에 들었는가(Entity.isInPowderSnow), groundNotAir 는 getBlockStateOnLegacy(0.2 아래 칸)가 공기가 아닌가(tryAddFrost).
     */
    public record Surroundings(boolean chunkLoaded, boolean inWater, boolean eyeInWater, boolean eyeInBubbleColumn,
                               String climbable, boolean stuckInBlock, int minBuildHeight, boolean inWall, boolean inPowderSnow, boolean groundNotAir) {
        public static final Surroundings NONE = new Surroundings(false, false, false, false, null, false, -64);

        public Surroundings(boolean chunkLoaded, boolean inWater, boolean eyeInWater, boolean eyeInBubbleColumn,
                            String climbable, boolean stuckInBlock, int minBuildHeight) {
            this(chunkLoaded, inWater, eyeInWater, eyeInBubbleColumn, climbable, stuckInBlock, minBuildHeight, false, false, false);
        }
    }

    private final Player player;
    private volatile Env env = Env.DEFAULT;
    private volatile DeathListener deathListener;

    private volatile GameMode gameMode = GameMode.SURVIVAL;
    private GameMode previousGameMode;
    private final Abilities abilities = new Abilities();

    private volatile float health = MAX_HEALTH;
    private float absorption;
    private final java.util.Map<MobEffect, MobEffectInstance> effects = new java.util.LinkedHashMap<>();
    private final java.util.List<Object[]> pendingEffectHurts = new java.util.ArrayList<>();
    private final java.util.List<Packet> pendingEffectPackets = new java.util.ArrayList<>();
    private float lastDataAbsorption;
    private FoodData food = new FoodData();

    /** 허기 객체 그대로(NMS FoodData 필드 보기용, region 스레드). */
    public synchronized FoodData foodData() { return food; }
    private int xpLevel, xpTotal, xpSeed, score;
    private float xpProgress;
    private int air = MAX_AIR;
    private float fallDistance;
    // 현재 충격(폭발·철퇴) 맥락: 같은 충격 아래로 떨어질 때 낙하 피해를 면제한다(바닐라 Player.ignoreFallDamageFromCurrentImpulse 등)
    private boolean ignoreFallFromImpulse;
    private int impulseGrace;
    private double[] impulsePos;
    /** 지금 처리 중인 이동 표본의 y(위치 패킷이 쌓여 있어도 그 시점 높이로 비교). NaN 이면 플레이어 현재 y. */
    private double moveY = Double.NaN;
    private int invulnerableTime, hurtTime, hurtDuration, deathTime, tickCount;

    /** 틱마다 올라가는 시계(같은 틱 안의 밀침을 쌓는 기준). */
    public synchronized int tickCount() { return tickCount; }

    /** 바닐라 LivingEntity.hurtTime(플러그인 필드 리다이렉트 — 어느 스레드에서든, 이 잠금으로). */
    public synchronized int deathTime() { return deathTime; }

    public synchronized int hurtTime() { return hurtTime; }

    public synchronized void hurtTime(int v) { hurtTime = v; }

    /** 바닐라 LivingEntity.hurtDuration: 맞을 때 10(저장하지 않는다). */
    public synchronized int hurtDuration() { return hurtDuration; }

    public synchronized void hurtDuration(int v) { hurtDuration = v; }
    private volatile boolean clientLoaded = true;   // 접속 처리기가 플레이어를 만들 때 거짓으로 바꾸고, 클라이언트의 player_loaded 가 참으로 되돌린다
    private volatile int clientLoadedTimeoutTimer;
    private float lastHurt;
    private boolean invulnerableFlag;          // 엔티티 NBT "Invulnerable"
    private CombatTracker combat = newCombat();

    /** 전투 진입/종료를 클라이언트에 알리는 추적기(바닐라 ServerPlayer.onEnterCombat/onLeaveCombat). */
    private CombatTracker newCombat() {
        CombatTracker c = new CombatTracker();
        c.hooks(new CombatTracker.Hooks() {
            public void enterCombat() { player.send(new org.domi.furnace.server.net.protocol.play.PlayerCombatEnter()); }
            public void leaveCombat(int duration) { player.send(new org.domi.furnace.server.net.protocol.play.PlayerCombatEnd(duration)); }
        });
        return c;
    }

    /** 호환 계층(바닐라 CombatTracker.recordDamage — 피해 없이 기록만). */
    public synchronized void recordCombat(DamageSource s, float amount) {
        combat.recordDamage(s.type(), amount, fallLocation(), fallDistance, tickCount, health > 0, DamageSource.nameOf(s.causing()), DamageSource.nameOf(s.direct()),
                DamageSource.mainHandOf(s.causing()));
    }

    /** 바닐라 CombatTracker.getDeathMessage. */
    public Text combatDeathMessage() {
        Text name = player.displayName();
        synchronized (this) {
            Targetable credit = player.getKillCredit();
            return combat.getDeathMessage(name, credit == null ? null : credit.displayName());
        }
    }

    /** 바닐라 CombatTracker.getCombatDuration. */
    public synchronized int combatDuration() { return combat.combatDuration(tickCount); }

    /** 바닐라 CombatTracker.recheckStatus. */
    public synchronized void recheckCombat() { combat.recheckStatus(tickCount, health > 0); }

    private boolean inWater;
    private String lastClimbable;              // 매달린 순간의 FallLocation 이름(칸을 다시 볼 수 없을 때만 쓴다)
    private org.domi.furnace.server.block.Pos lastClimbablePos;   // 바닐라 lastClimbablePos: 마지막으로 매달린 칸
    private boolean removedAfterDeath;

    private float lastSentHealth = -1.0e8f;
    private int lastSentFood = -99999999;
    private boolean lastFoodSaturationZero = true;
    private int lastSentExp = -99999999;
    /** 플러그인 레벨 변화 이벤트의 기준 레벨(-1 = 아직 없음). */
    private int levelEventLast = -1;
    // 바닐라 ServerPlayer.lastRecorded*: 점수판 읽기 전용 기준(health·food·air·armor·xp·level) 갱신용
    private float lastRecordedHealthAndAbsorption = Float.MIN_VALUE;
    private int lastRecordedFoodLevel = Integer.MIN_VALUE, lastRecordedAirLevel = Integer.MIN_VALUE, lastRecordedArmor = Integer.MIN_VALUE,
            lastRecordedLevel = Integer.MIN_VALUE, lastRecordedExperience = Integer.MIN_VALUE;
    // 클라이언트가 아는 엔티티 데이터 — 새 엔티티는 바닐라 정의 기본값(체력 1.0, 공기 300)에서 시작한다.
    private float lastDataHealth = 1.0f;
    private int lastDataAir = MAX_AIR;
    /** Entity.ticksFrozen(DATA_TICKS_FROZEN): 가루눈 속에서 오르고 140 이면 완전히 언다. Player.syncLivingFlags 가 동기화한다. */
    private int ticksFrozen;
    /** tryAddFrost 가 이동 속도에 다는 얼음 수정자(없으면 null) — Player.syncAttributes 가 속성 맵에 맞춘다. */
    private volatile org.domi.furnace.server.attribute.AttributeModifier frostModifier;

    private int[] respawnPos;
    private float respawnAngle, respawnPitch;
    private boolean respawnForced;
    private String respawnDimension = "minecraft:overworld";
    private String lastDeathDimension;
    private int[] lastDeathPos;
    /** ServerPlayer.raidOmenPosition(저장 키 raid_omen_position, BlockPos 코덱 = 정수 배열 [x, y, z]). */
    private org.domi.furnace.server.block.Pos raidOmenPosition;

    public synchronized org.domi.furnace.server.block.Pos raidOmenPosition() { return raidOmenPosition; }

    public synchronized void raidOmenPosition(org.domi.furnace.server.block.Pos p) { raidOmenPosition = p; }

    public PlayerVitals(Player player) {
        this.player = player;
    }

    public void env(Env env) { this.env = env; }

    public Env env() { return env; }

    public void deathListener(DeathListener l) { this.deathListener = l; }

    // ------------------------------------------------------------------ 저장

    /** 바닐라 LivingEntity/Player/ServerPlayer.readAdditionalSaveData 중 이 객체가 다루는 키. 게임 모드는 {@link #loadGameTypes}. */
    private WardenSpawnTracker wardenSpawnTracker = new WardenSpawnTracker();

    public WardenSpawnTracker wardenSpawnTracker() { return wardenSpawnTracker; }

    public synchronized void load(NbtCompound tag) {
        if (tag.tags().get("warden_spawn_tracker") instanceof NbtCompound w) wardenSpawnTracker = WardenSpawnTracker.load(w);
        if (tag.containsNumber("Health")) health = Math.clamp(tag.getFloat("Health"), 0f, MAX_HEALTH + 4.0f * 255);
        absorption = Math.max(0f, tag.getFloat("AbsorptionAmount"));
        effects.clear();
        if (tag.contains("active_effects")) {
            for (Object o : tag.getList("active_effects").items()) {
                if (o instanceof NbtCompound c) {
                    MobEffectInstance e = MobEffectInstance.load(c);
                    if (e != null) effects.put(e.effect(), e);
                }
            }
        }
        health = Math.min(health, maxHealthLocked());
        absorption = Math.min(absorption, maxAbsorptionLocked());
        hurtTime = tag.getShort("HurtTime");
        deathTime = tag.getShort("DeathTime");
        if (tag.containsNumber("Air")) air = tag.getShort("Air");
        ticksFrozen = tag.getIntOr0("TicksFrozen");
        fallDistance = tag.getFloat("FallDistance");
        visualFire = tag.getBoolean("HasVisualFire");
        persist = !tag.contains("Bukkit.persist") || tag.getBoolean("Bukkit.persist");
        if (tag.contains("Bukkit.invisible")) persistentInvisibility = tag.getBoolean("Bukkit.invisible");
        if (tag.contains("Paper.FreezeLock")) freezeLocked = tag.getBoolean("Paper.FreezeLock");
        if (tag.tags().get("Paper.Origin") instanceof org.domi.furnace.server.net.io.nbt.NbtList o && o.size() == 3 && o.get(0) instanceof Double && o.get(1) instanceof Double && o.get(2) instanceof Double) {
            spawnOrigin = new double[] {(Double) o.get(0), (Double) o.get(1), (Double) o.get(2)};
            spawnOriginWorld = OriginWorld.read(tag);
        }
        if (tag.contains("Paper.FrictionState")) {
            frictionState = java.util.Arrays.asList(LivingEntity.FRICTION_NAMES).indexOf(tag.getString("Paper.FrictionState"));
            if (frictionState < 0) frictionState = 0;
        }
        if (tag.contains("Bukkit.MaxAirSupply")) maxAir = tag.getIntOr0("Bukkit.MaxAirSupply");
        ignoreFallFromImpulse = tag.getBoolean("ignore_fall_damage_from_current_explosion");
        impulseGrace = tag.getIntOr0("current_impulse_context_reset_grace_time");
        spawnExtraParticlesOnFall = tag.getBoolean("spawn_extra_particles_on_fall");
        impulsePos = null;
        var ipos = tag.contains("current_explosion_impact_pos") ? tag.getList("current_explosion_impact_pos") : null;
        if (ipos != null && ipos.size() >= 3) {
            impulsePos = new double[3];
            for (int i = 0; i < 3; i++) impulsePos[i] = ipos.get(i) instanceof Number n ? n.doubleValue() : 0.0;
        }
        if (tag.getBoolean("FallFlying")) {   // LivingEntity.readAdditionalSaveData
            player.setFallFlying(true);
        }
        invulnerableFlag = tag.getBoolean("Invulnerable");
        silent = tag.getBoolean("Silent");
        noGravity = tag.getBoolean("NoGravity");
        customNameVisible = tag.getBoolean("CustomNameVisible");
        player.setGlowingTag(tag.getBoolean("Glowing"));
        xpProgress = tag.getFloat("XpP");
        xpLevel = tag.getIntOr0("XpLevel");
        xpTotal = tag.getIntOr0("XpTotal");
        xpSeed = tag.getIntOr0("XpSeed");
        if (xpSeed == 0) xpSeed = java.util.concurrent.ThreadLocalRandom.current().nextInt();
        score = tag.getIntOr0("Score");
        food.load(tag);
        abilities.load(tag);
        var saved = savedRespawn(tag);
        if (saved != null) {
            respawnDimension = saved.dimension();
            respawnPos = new int[]{saved.x(), saved.y(), saved.z()};
            respawnAngle = saved.yaw();
            respawnPitch = saved.pitch();
            respawnForced = saved.forced();
        }
        if (tag.tags().get("LastDeathLocation") instanceof NbtCompound ld
                && ld.tags().get("dimension") instanceof String dim && ld.tags().get("pos") instanceof int[] pos && pos.length == 3) {
            lastDeathDimension = dim;
            lastDeathPos = pos.clone();
        }
        raidOmenPosition = tag.tags().get("raid_omen_position") instanceof int[] ro && ro.length == 3
                ? new org.domi.furnace.server.block.Pos(ro[0], ro[1], ro[2]) : null;
    }

    /**
     * Paper loadData(살아 있는 플레이어에 파일 다시 입히기): {@link #load} 와 같되 바닐라 readAdditionalSaveData 처럼 파일에 없는 지금 효과는
     * 남긴다(activeEffects 를 비우지 않는다). 읽은 효과는 클라이언트에 알리고, 체력·허기·경험치는 다음 틱에 다시 보낸다.
     */
    public synchronized void reload(NbtCompound tag) {
        var before = new java.util.LinkedHashMap<>(effects);
        load(tag);
        for (MobEffectInstance e : effects.values()) {
            pendingEffectPackets.add(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(player.entityId(), e, false));
        }
        before.forEach(effects::putIfAbsent);
        lastSentHealth = -1.0e8f;
        lastSentFood = -99999999;
        lastSentExp = -1;
    }

    /**
     * 바닐라 ServerPlayer.loadGameTypes + calculateGameModeForNewPlayer: force-gamemode 면 서버 기본값, 아니면 저장값,
     * 저장값이 없으면 서버 기본값. 이전 모드는 저장값 그대로.
     */
    public synchronized void loadGameTypes(NbtCompound tag, GameMode defaultMode, boolean forceGameMode) {
        GameMode saved = tag != null && tag.containsNumber("playerGameType") ? readMode(tag.getIntOr0("playerGameType")) : null;
        GameMode prev = tag != null && tag.containsNumber("previousPlayerGameType") ? readMode(tag.getIntOr0("previousPlayerGameType")) : null;
        GameMode mode = forceGameMode ? defaultMode : saved != null ? saved : defaultMode;
        previousGameMode = prev;
        gameMode = mode;
        abilities.applyGameMode(mode);
    }

    private static GameMode readMode(int id) { return id == -1 ? null : GameMode.byId(id); }

    public synchronized void save(NbtCompound tag) {
        tag.putFloat("Health", health);
        tag.putShort("HurtTime", (short) hurtTime);
        tag.putInt("HurtByTimestamp", 0);
        tag.putShort("DeathTime", (short) deathTime);
        tag.putFloat("AbsorptionAmount", absorption);
        if (!effects.isEmpty()) {
            org.domi.furnace.server.net.io.nbt.NbtList list = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
            for (MobEffectInstance e : effects.values()) list.add(e.save());
            tag.putList("active_effects", list);
        } else {
            tag.tags().remove("active_effects");
        }
        tag.putShort("Air", (short) air);
        if (ticksFrozen > 0) tag.putInt("TicksFrozen", ticksFrozen);
        else tag.tags().remove("TicksFrozen");
        tag.putFloat("FallDistance", fallDistance);
        flag(tag, "HasVisualFire", visualFire);
        if (!persist) tag.putBoolean("Bukkit.persist", false);
        else tag.tags().remove("Bukkit.persist");
        flag(tag, "Bukkit.invisible", persistentInvisibility);
        flag(tag, "Paper.FreezeLock", freezeLocked);
        if (spawnOrigin != null) {   // Paper Entity#getOrigin (엔티티와 같은 키)
            var o = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_DOUBLE);
            for (double d : spawnOrigin) o.add(d);
            tag.putList("Paper.Origin", o);
            OriginWorld.write(tag, spawnOriginWorld);
        }
        if (frictionState != 0) tag.putString("Paper.FrictionState", LivingEntity.FRICTION_NAMES[frictionState]);
        else tag.tags().remove("Paper.FrictionState");
        if (maxAir != MAX_AIR) tag.putInt("Bukkit.MaxAirSupply", maxAir);
        else tag.tags().remove("Bukkit.MaxAirSupply");
        tag.putBoolean("ignore_fall_damage_from_current_explosion", ignoreFallFromImpulse);
        tag.putInt("current_impulse_context_reset_grace_time", impulseGrace);
        tag.putBoolean("spawn_extra_particles_on_fall", spawnExtraParticlesOnFall);
        if (impulsePos != null) {
            var ip = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_DOUBLE);
            for (double d : impulsePos) ip.add(d);
            tag.putList("current_explosion_impact_pos", ip);
        } else {
            tag.tags().remove("current_explosion_impact_pos");
        }
        tag.putBoolean("FallFlying", player.isFallFlying());
        tag.putBoolean("Invulnerable", invulnerableFlag);
        if (silent) tag.putBoolean("Silent", true);   // Entity.saveWithoutId: 참일 때만
        if (noGravity) tag.putBoolean("NoGravity", true);
        if (customNameVisible) tag.putBoolean("CustomNameVisible", true);
        if (player.hasGlowingTag()) tag.putBoolean("Glowing", true);   // 바닐라는 켜졌을 때만 쓴다
        else tag.tags().remove("Glowing");
        tag.putFloat("XpP", xpProgress);
        tag.putInt("XpLevel", xpLevel);
        tag.putInt("XpTotal", xpTotal);
        tag.putInt("XpSeed", xpSeed);
        tag.putInt("Score", score);
        food.save(tag);
        abilities.save(tag);
        tag.putInt("playerGameType", gameMode.id());
        if (previousGameMode != null) tag.putInt("previousPlayerGameType", previousGameMode.id());
        else tag.tags().remove("previousPlayerGameType");
        if (respawnPos != null) {
            NbtCompound respawn = new NbtCompound();   // ServerPlayer.RespawnConfig.CODEC
            respawn.putString("dimension", respawnDimension);
            respawn.putIntArray("pos", respawnPos.clone());
            respawn.putFloat("yaw", respawnAngle);
            respawn.putFloat("pitch", respawnPitch);
            if (respawnForced) respawn.putBoolean("forced", true);   // optionalFieldOf("forced", false): 거짓이면 적지 않는다
            tag.putCompound("respawn", respawn);
            for (String k : new String[]{"SpawnX", "SpawnY", "SpawnZ", "SpawnForced", "SpawnAngle", "SpawnDimension"}) tag.tags().remove(k);
        } else {
            tag.tags().remove("respawn");
        }
        if (lastDeathPos != null) {
            NbtCompound ld = new NbtCompound();
            ld.putString("dimension", lastDeathDimension);
            ld.putIntArray("pos", lastDeathPos.clone());
            tag.putCompound("LastDeathLocation", ld);
        } else {
            tag.tags().remove("LastDeathLocation");
        }
        if (raidOmenPosition != null) {
            tag.putIntArray("raid_omen_position", new int[] {raidOmenPosition.x(), raidOmenPosition.y(), raidOmenPosition.z()});
        } else {
            tag.tags().remove("raid_omen_position");
        }
    }

    // ------------------------------------------------------------------ 게임 모드

    public GameMode gameMode() { return gameMode; }

    public synchronized GameMode previousGameMode() { return previousGameMode; }

    /** ServerPlayerGameMode.gameModeForPlayer·previousGameModeForPlayer 대입: 능력·패킷·이벤트 없이 값만. */
    public synchronized void setGameModeRaw(GameMode v) { gameMode = java.util.Objects.requireNonNull(v); }

    public synchronized void setPreviousGameModeRaw(GameMode v) { previousGameMode = v; }

    public synchronized boolean isSpectator() { return gameMode == GameMode.SPECTATOR; }

    /** 마지막 환경 조사에서 몸이 물속이었나(Entity.isInWater). */
    public synchronized boolean isInWater() { return inWater; }

    /** 피해를 받지 않는 능력(크리에이티브·관전이거나 플러그인이 켠 것). */
    public synchronized boolean abilityInvulnerable() { return abilities.invulnerable; }

    public synchronized boolean isFlying() { return abilities.flying; }
    /** Paper 이동 검사에 쓰는 속도: 날면 비행 속도×20, 아니면 걷기 속도×10(기본 1). */
    public synchronized double moveCheckSpeed() { return abilities.flying ? abilities.flyingSpeed * 20.0F : abilities.walkingSpeed * 10.0F; }

    /** Abilities.mayfly. */
    public synchronized boolean mayfly() { return abilities.mayfly; }

    public synchronized boolean isCreative() { return gameMode == GameMode.CREATIVE; }

    public synchronized boolean mayBuild() { return abilities.mayBuild; }

    public synchronized boolean instabuild() { return abilities.instabuild; }

    public synchronized org.domi.furnace.server.net.protocol.play.PlayerAbilities abilitiesPacket() { return abilities.packet(); }

    /** 능력의 사본(NMS shim 의 getAbilities). 아무 스레드. */
    public synchronized Abilities abilitiesCopy() {
        Abilities a = new Abilities();
        a.copyFrom(abilities);
        return a;
    }

    /** 능력을 통째로 바꾼다(NMS shim — 바닐라는 같은 객체의 필드를 고친다). send 면 바닐라 onUpdateAbilities 처럼 능력 패킷을 보낸다. 아무 스레드. */
    public void setAbilities(Abilities values, boolean send) {
        Packet pkt;
        synchronized (this) {
            abilities.copyFrom(values);
            pkt = abilities.packet();
        }
        if (send) player.send(pkt);
    }

    /** 플러그인이 바꾸는 게임 모드(까닭 PLUGIN). */
    public boolean setGameMode(GameMode mode) { return setGameMode(mode, org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause.PLUGIN, null); }

    /**
     * 바닐라 ServerPlayer.setGameMode: 같으면 false. 바꾸면 능력 → 탭 목록(전원) → 게임 이벤트 3 → 능력 순으로 알린다. 어깨의 몹·탈것·카메라는
     * 플레이어 소유 스레드에서 맞춘다. cause 는 플러그인 이벤트에 실린다. onCancel 이 있으면(명령) 이벤트가 취소될 때 취소 글을 받는다.
     */
    public boolean setGameMode(GameMode mode, org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause cause, java.util.function.Consumer<Text> onCancel) {
        return Boolean.TRUE.equals(changeGameMode(mode, cause, onCancel, true));
    }

    /** 이벤트를 거쳐 바꾼다: 바꿨으면 true, 취소됐으면 false, 이미 그 모드면 null. whole 은 {@link #applyGameMode} 의 것. */
    public Boolean changeGameMode(GameMode mode, org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause cause, java.util.function.Consumer<Text> onCancel, boolean whole) {
        synchronized (this) {
            if (mode == gameMode) return null;
        }
        if (!env.allowGameModeChange(player, mode, cause, onCancel)) return false;
        return applyGameMode(mode, whole) ? true : null;
    }

    /**
     * 이벤트 없이 게임 모드를 바꾼다. whole 이 거짓이면 ServerPlayerGameMode.changeGameModeForPlayer 의 몫(능력·탭 목록)까지만, 참이면
     * ServerPlayer.setGameMode 의 나머지(게임 이벤트 3·탈것·카메라·능력)도.
     */
    public boolean applyGameMode(GameMode mode, boolean whole) {
        Packet abilitiesPkt;
        synchronized (this) {
            if (mode == gameMode) return false;
            previousGameMode = gameMode;   // Paper 와 같다(바닐라 1.21.1 은 이전 모드를 바꾸지 않는다 — 플러그인 getPreviousGameMode 때문에 Paper 를 따름)
            gameMode = mode;
            abilities.applyGameMode(mode);
            abilitiesPkt = abilities.packet();
        }
        if (whole && mode == GameMode.SPECTATOR) player.removeEntitiesOnShoulder();   // ServerPlayer.setGameMode: 관전자가 되면 어깨의 몹을 내려놓는다
        player.send(abilitiesPkt);
        env.broadcastAll(PlayerInfoUpdate.updateGameMode(player.uuid(), mode.id()));
        if (mode == GameMode.CREATIVE) resetCurrentImpulseContext();
        if (!whole) return true;
        player.send(new GameEvent(GameEvent.CHANGE_GAME_MODE, mode.id()));
        if (mode == GameMode.SPECTATOR) player.runOnOwnerOrNow(player::stopRiding);
        else if (player.cameraOrSelf() != player) player.runOnOwner(player::resetCamera);   // setCamera(this)
        player.send(abilitiesPkt);
        return true;
    }

    /** 클라이언트가 비행 시작/끝을 알릴 때(serverbound player_abilities): 비행 가능할 때만 반영. */
    public synchronized void setFlying(boolean flying) {
        abilities.flying = flying && abilities.mayfly;
    }

    /**
     * 플러그인이 비행 상태를 바꾼다(Paper CraftPlayer.setFlying): 날 수 없는데 true 면 IllegalArgumentException,
     * 값이 실제로 바뀔 때만 능력 패킷을 보낸다.
     */
    public void setFlyingByPlugin(boolean value) {
        Packet pkt;
        synchronized (this) {
            if (!abilities.mayfly && value) throw new IllegalArgumentException("Player is not allowed to fly (check #getAllowFlight())");
            if (abilities.flying == value) return;
            abilities.flying = value;
            pkt = abilities.packet();
        }
        player.send(pkt);
    }

    /** 플러그인이 비행 허가를 바꾼다(Paper CraftPlayer.setAllowFlight): 허가를 끄면 비행도 끝낸다. 값이 같아도 능력 패킷을 보낸다. */
    public void setMayfly(boolean value) {
        Packet pkt;
        synchronized (this) {
            if (abilities.flying && !value) abilities.flying = false;
            abilities.mayfly = value;
            pkt = abilities.packet();
        }
        player.send(pkt);
    }

    // ------------------------------------------------------------------ 체력·피해

    public synchronized float health() { return health; }

    /** 지금 체력·허기·포화를 그대로 담은 SetHealth(Paper CraftPlayer.sendHealthUpdate — 마지막 보낸 값 기록은 건드리지 않는다). */
    public synchronized SetHealth currentHealthPacket() { return new SetHealth(health, food.foodLevel(), food.saturationLevel()); }

    public boolean isDeadOrDying() { return health <= 0.0f; }

    public synchronized boolean removedAfterDeath() { return removedAfterDeath; }

    public synchronized int foodLevel() { return food.foodLevel(); }

    public synchronized float saturation() { return food.saturationLevel(); }

    public synchronized float exhaustion() { return food.exhaustionLevel(); }

    /** Paper Player.flyingFallDamage(TriState — null 은 NOT_SET, 저장 안 함). */
    private Boolean flyingFallDamage;

    public synchronized Boolean flyingFallDamage() { return flyingFallDamage; }

    public synchronized void setFlyingFallDamage(Boolean v) { flyingFallDamage = v; }

    /** Paper setSaturation·setExhaustion·회복 주기: FoodData 필드 그대로(범위 검사 없음 — Paper 와 같다). */
    public synchronized void setSaturation(float v) { food.saturationLevel(v); }

    public synchronized void setExhaustion(float v) { food.exhaustionLevel(v); }

    public synchronized int saturatedRegenRate() { return food.saturatedRegenRate(); }

    public synchronized void setSaturatedRegenRate(int v) { food.saturatedRegenRate(v); }

    public synchronized int unsaturatedRegenRate() { return food.unsaturatedRegenRate(); }

    public synchronized void setUnsaturatedRegenRate(int v) { food.unsaturatedRegenRate(v); }

    public synchronized int starvationRate() { return food.starvationRate(); }

    public synchronized void setStarvationRate(int v) { food.starvationRate(v); }

    public synchronized int air() { return air; }

    public synchronized float fallDistance() { return fallDistance; }

    // ------------------------------------------------------------------ 현재 충격 맥락(Player.setIgnoreFallDamageFromCurrentImpulse 등)

    /** setIgnoreFallDamageFromCurrentImpulse: 켜면 유예 40틱, 끄면 0. */
    public synchronized void setIgnoreFallDamageFromCurrentImpulse(boolean v) {
        ignoreFallFromImpulse = v;
        impulseGrace = v ? 40 : 0;
    }

    /** 철퇴가 땅 위의 대상을 때리면 켜지는 착지 먼지 기둥 입자 표시(바닐라 ServerPlayer.spawnExtraParticlesOnFall). 착지 때 한 번 쓰고 꺼진다. */
    public synchronized void setSpawnExtraParticlesOnFall(boolean v) { spawnExtraParticlesOnFall = v; }

    public synchronized boolean spawnExtraParticlesOnFall() { return spawnExtraParticlesOnFall; }

    private boolean spawnExtraParticlesOnFall;

    /** 이동 표본 처리 직전에 그 표본의 y 를 알린다(Region.processMoves). */
    public synchronized void currentMoveY(double y) { moveY = y; }

    /** 이번 이동의 착지 블록이 위를 향한 점적석 끝(석순 tip)인가 — 이름만으로는 모르므로 Region 이 상태를 보고 알려 준다. */
    public synchronized void landingStalagmite(boolean v) { landingStalagmite(v ? new org.domi.furnace.server.block.Pos(0, 0, 0) : null); }

    /** 같은 알림에 석순 칸까지(Paper stalagmite().directBlock — 플러그인 EntityDamageByBlockEvent 의 블록). 아니면 null. */
    public synchronized void landingStalagmite(org.domi.furnace.server.block.Pos pos) {
        landingStalagmite = pos != null;
        landingStalagmitePos = pos;
    }

    private org.domi.furnace.server.block.Pos landingStalagmitePos;

    /** 지난 onMove 에서 블록 fallOn 이 불렸나(땅에 닿았고 낙하 거리가 0 보다 컸다) — Region 이 블록 쪽 fallOn(거북 알)을 부른다. */
    public synchronized boolean landedOnLastMove() { return landed; }

    private boolean landingStalagmite, landed;
    private DamageType fallDamageType = DamageType.FALL;

    private double impulseY() { return Double.isNaN(moveY) ? player.y() : moveY; }

    /** 테스트·플러그인용: 낙하 거리를 직접 정한다(Entity.fallDistance 는 공개 필드). */
    public synchronized void setFallDistance(float d) { fallDistance = d; }

    public synchronized boolean isIgnoringFallDamageFromCurrentImpulse() { return ignoreFallFromImpulse; }

    /** 현재 충격(폭발)을 일으킨 쪽의 값(fall_after_explosion 의 cause). 없으면 null. */
    public synchronized org.domi.furnace.server.loot.LootEntity currentImpulseCause() { return impulseCause; }

    /** Player.wasUnderwater: 지난 틱에 눈이 물속이었는가. */
    private boolean wasUnderwater;
    /** Player.reducedDebugInfo: 들어올 때의 게임 규칙 값(바닐라도 규칙이 바뀔 때는 클라이언트에만 알린다). */
    private boolean reducedDebugInfo;

    public synchronized void setReducedDebugInfo(boolean v) { reducedDebugInfo = v; }

    private org.domi.furnace.server.loot.LootEntity impulseCause;
    /** 그 원인 엔티티의 UUID(Player.currentExplosionCause 를 다시 찾을 때). */
    private java.util.UUID impulseCauseId;

    public synchronized java.util.UUID currentImpulseCauseId() { return impulseCauseId; }

    /** Player.currentExplosionCause 대입(엔티티가 아니면 비움). */
    public synchronized void setCurrentImpulseCause(Entity source) {
        impulseCause = source == null ? null : KillCredit.lootOf(source);
        impulseCauseId = source == null ? null : source.uuid();
    }

    public synchronized double[] currentImpulsePos() { return impulsePos == null ? null : impulsePos.clone(); }

    public synchronized void setCurrentImpulsePos(double[] p) { impulsePos = p == null ? null : p.clone(); }

    /** resetCurrentImpulseContext. */
    public synchronized void resetCurrentImpulseContext() {
        setCurrentImpulseCause(null);
        impulseGrace = 0;
        impulsePos = null;
        ignoreFallFromImpulse = false;
    }

    /** tryResetCurrentImpulseContext: 유예가 끝났을 때만 초기화. */
    public synchronized void tryResetCurrentImpulseContext() {
        if (impulseGrace == 0) resetCurrentImpulseContext();
    }

    /** Entity.onExplosionHit(source) 의 ServerPlayer 쪽: 맞은 자리를 기억하고, 원인이 윈드 차지일 때만 낙하 피해를 면제한다. */
    public synchronized void onExplosionHit(Entity source) {
        impulsePos = new double[] {player.x(), player.y(), player.z()};
        setCurrentImpulseCause(source);
        setIgnoreFallDamageFromCurrentImpulse(source instanceof WindCharge);
    }

    public synchronized void resetFallDistance() { fallDistance = 0.0f; }

    /** Entity.checkSlowFallDistance: y 속도가 -0.5 보다 크면 낙하 거리를 1 로 줄인다(겉날개 비행). */
    public synchronized void checkSlowFallDistance(double vy) {
        if (vy > -0.5 && fallDistance > 1.0f) fallDistance = 1.0f;
    }

    private void setHealthRaw(float h) { health = Math.clamp(h, 0.0f, maxHealthLocked()); }

    // 최대 체력 속성의 입력: 기본값과 효과 밖 수정자(장비·/attribute)는 Player.syncAttributes 가 넘기고, 효과 수정자는 지금 효과에서 바로 합성한다
    // (바닐라는 효과를 걸자마자 수정자를 단다 — 체력 강화로 최대 체력이 곧바로 오른다).
    private volatile double maxHealthBase = MAX_HEALTH;
    private volatile java.util.List<org.domi.furnace.server.attribute.AttributeModifier> maxHealthExtra = java.util.List.of();
    private volatile double oxygenBonus;

    /** 속성 맵에서 넘어온 입력(소유 region 스레드). 최대 체력이 줄었으면 체력을 자른다(LivingEntity.onAttributeUpdated). */
    public synchronized void attributeInputs(double maxHealthBase, java.util.List<org.domi.furnace.server.attribute.AttributeModifier> extra, double oxygenBonus) {
        this.maxHealthBase = maxHealthBase;
        this.maxHealthExtra = java.util.List.copyOf(extra);
        this.oxygenBonus = oxygenBonus;
        if (health > maxHealthLocked()) health = maxHealthLocked();
    }

    private double safeFallBase = 3.0, fallMultiplierBase = 1.0;
    private java.util.List<org.domi.furnace.server.attribute.AttributeModifier> safeFallExtra = java.util.List.of(), fallMultiplierExtra = java.util.List.of();

    /** 속성 맵에서 넘어온 낙하 입력(소유 region 스레드): 기본값과 효과 밖 수정자. 효과 수정자(점프 강화 +1×(단계+1))는 지금 효과로 더한다. */
    public synchronized void fallInputs(double safeBase, java.util.List<org.domi.furnace.server.attribute.AttributeModifier> safeExtra,
            double multBase, java.util.List<org.domi.furnace.server.attribute.AttributeModifier> multExtra) {
        this.safeFallBase = safeBase;
        this.safeFallExtra = java.util.List.copyOf(safeExtra);
        this.fallMultiplierBase = multBase;
        this.fallMultiplierExtra = java.util.List.copyOf(multExtra);
    }

    private double fallAttribute(org.domi.furnace.server.attribute.Attribute attr, double base, java.util.List<org.domi.furnace.server.attribute.AttributeModifier> extra) {
        if (effects.isEmpty() && extra.isEmpty()) return attr.sanitize(base);
        java.util.Map<String, org.domi.furnace.server.attribute.AttributeModifier> mods = PlayerAttributes.effectModifiers(attr, new java.util.ArrayList<>(effects.values()));
        for (var m : extra) mods.put(m.id(), m);
        return PlayerAttributes.compute(attr, base, mods.values());
    }

    /** 최대 체력 = 속성 generic.max_health 값(기본 20 + 체력 강화 4 × (단계+1) + 그 밖의 수정자), float 로 줄인다. */
    private float maxHealthLocked() {
        if (effects.isEmpty() && maxHealthExtra.isEmpty()) return (float) org.domi.furnace.server.attribute.Attribute.MAX_HEALTH.sanitize(maxHealthBase);
        java.util.Map<String, org.domi.furnace.server.attribute.AttributeModifier> mods =
                PlayerAttributes.effectModifiers(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH, new java.util.ArrayList<>(effects.values()));
        for (var m : maxHealthExtra) mods.put(m.id(), m);
        return (float) PlayerAttributes.compute(org.domi.furnace.server.attribute.Attribute.MAX_HEALTH, maxHealthBase, mods.values());
    }

    public synchronized float maxHealth() { return maxHealthLocked(); }

    /**
     * LivingEntity.decreaseAirSupply: 산소 보너스 b 가 0 보다 크면 난수(nextDouble)가 1/(b+1) 이상일 때 공기를 안 깎는다.
     * b 가 0 이하면 난수를 쓰지 않고 1 깎는다(단락 평가 그대로). 난수는 플레이어 난수.
     */
    private int decreaseAirSupply(int current) {
        player.attributes().get(org.domi.furnace.server.attribute.Attribute.OXYGEN_BONUS).materialize();   // 바닐라 getAttribute
        double b = oxygenBonus;
        return b > 0.0 && player.random().nextDouble() >= 1.0 / (b + 1.0) ? current : current - 1;
    }

    // 최대 흡수 속성의 입력: 기본값과 효과 밖 수정자(장비·/attribute·플러그인)는 Player 가 넘기고, 효과 수정자(흡수 4 × (단계+1))는 지금 효과로 더한다
    private volatile double absorptionBase;
    private volatile java.util.List<org.domi.furnace.server.attribute.AttributeModifier> absorptionExtra = java.util.List.of();

    /** 최대 흡수 속성 입력(소유 region 스레드). 최대가 줄었으면 흡수량을 자른다(LivingEntity.onAttributeUpdated). */
    public synchronized void absorptionInputs(double base, java.util.List<org.domi.furnace.server.attribute.AttributeModifier> extra) {
        this.absorptionBase = base;
        this.absorptionExtra = java.util.List.copyOf(extra);
        if (absorption > maxAbsorptionLocked()) absorption = maxAbsorptionLocked();
    }

    /** getMaxAbsorption: generic.max_absorption 값. */
    private float maxAbsorptionLocked() {
        var attr = org.domi.furnace.server.attribute.Attribute.MAX_ABSORPTION;
        if (effects.isEmpty() && absorptionExtra.isEmpty()) return (float) attr.sanitize(absorptionBase);
        java.util.Map<String, org.domi.furnace.server.attribute.AttributeModifier> mods = PlayerAttributes.effectModifiers(attr, new java.util.ArrayList<>(effects.values()));
        for (var m : absorptionExtra) mods.put(m.id(), m);
        return (float) PlayerAttributes.compute(attr, absorptionBase, mods.values());
    }

    /** setAbsorptionAmount: NaN 이면 0, 0 ~ 최대 흡수로 자른다. */
    public synchronized void setAbsorption(float amount) { setAbsorptionLocked(Float.isNaN(amount) ? 0.0f : amount); }

    private void setAbsorptionLocked(float a) { absorption = Math.clamp(a, 0.0f, maxAbsorptionLocked()); }

    public synchronized float absorption() { return absorption; }

    /** 바닐라 LivingEntity.heal: 살아 있을 때만. */
    public synchronized void heal(float amount) { heal(amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.CUSTOM, false); }

    /** Paper heal(amount, reason, fast): EntityRegainHealthEvent(접속 중 플레이어), 취소 아니면 지금 체력 + 정한 양. */
    public synchronized void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason, boolean fastRegen) {
        if (health <= 0.0f) return;
        double a = player.isDetached() ? amount : env.gameEvents().regainHealth(player, amount, reason, fastRegen);
        if (!Double.isNaN(a)) setHealthRaw(health + (float) a);
    }

    /** 바닐라 Player.canEat(ignoreHunger): 무적 능력이거나 배고픔 무시거나 배고플 때. */
    public synchronized boolean canEat(boolean ignoreHunger) { return abilities.invulnerable || ignoreHunger || food.foodLevel() < 20; }

    /** 바닐라 FoodData.eat(nutrition, saturationModifier). */
    /** 1.21 FoodProperties: saturation 은 이미 최종 포화량. */
    public synchronized void eatFood(int nutrition, float saturation) { food.add(nutrition, saturation); }

    /** Paper FoodData.eat: FoodLevelChangeEvent(허기 + 영양)를 먼저 부르고, 취소가 아니면 이벤트의 수치와 지금 수치의 차이만큼 더한다. */
    public synchronized void eatFood(int nutrition, float saturation, ItemStack stack) {
        int old = food.foodLevel();
        float[] sat = {saturation};
        int lvl = env.gameEvents().foodLevelChange(player, nutrition + old, stack, sat);
        if (lvl != Integer.MIN_VALUE) food.add(lvl - old, sat[0]);
    }

    /** CraftBukkit(케이크·포화 효과): FoodLevelChangeEvent(허기 + 영양, 아이템 없음)를 부르고, 취소가 아니면 이벤트의 수치와 지금 수치의 차이로 FoodData.eat. */
    public synchronized void eat(int nutrition, float saturationModifier) {
        int old = food.foodLevel();
        int lvl = env.gameEvents().foodLevelChange(player, old + nutrition, null);
        if (lvl != Integer.MIN_VALUE) food.eat(lvl - old, saturationModifier);
    }

    /** 바닐라 Player.causeFoodExhaustion: 무적 능력이면 무시. */
    public synchronized void causeFoodExhaustion(float amount) { causeFoodExhaustion(amount, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.UNKNOWN); }

    /** Paper Player.causeFoodExhaustion(amount, reason): EntityExhaustionEvent 가 정한 양을 더한다(취소면 더하지 않는다). */
    public synchronized void causeFoodExhaustion(float amount, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason reason) {
        if (abilities.invulnerable) return;
        float a = player.isDetached() ? amount : env.gameEvents().exhaustion(player, reason, amount);
        if (!Float.isNaN(a)) food.addExhaustion(a);
    }

    /** 바닐라 Player.isInvulnerableTo(+ Entity): 무적 플래그(원인이 창조 모드 플레이어면 뚫린다)·게임룰(익사·낙하·불·동결 피해). */
    boolean isInvulnerableTo(DamageType type, Rider causing) {
        if (player.changingDimension && !type.key().equals("minecraft:ender_pearl")) return true;   // ServerPlayer.isInvulnerableTo: 차원을 옮기는 중(진주 피해만 받는다)
        if (!hasClientLoaded()) return true;   // 접속·부활 뒤 클라이언트가 지형을 다 그릴 때까지
        if (invulnerableFlag && !type.bypassesInvulnerability() && !(causing instanceof Player c && c.vitals().instabuild())) return true;
        if (effects.containsKey(MobEffect.FIRE_RESISTANCE) && type.isFire()) return true;   // LivingEntity.hurt: 화염 저항
        if (EnchantEffects.immuneToDamage(player.equipment(EquipmentSlot.FEET), type.key())) return true;   // LivingEntity.isInvulnerableTo: 차가운 걸음
        if (type.isDrowning()) return !env.gameRule(player.dimension(), "drowningDamage");
        if (type.isFall()) return !env.gameRule(player.dimension(), "fallDamage");
        if (type.isFire()) return !env.gameRule(player.dimension(), "fireDamage");
        if (type.isFreezing()) return !env.gameRule(player.dimension(), "freezeDamage");
        return false;
    }

    /** /kill — 바닐라 LivingEntity.kill: generic_kill 로 Float.MAX_VALUE 피해. */
    public boolean kill() {
        return hurt(DamageType.GENERIC_KILL, Float.MAX_VALUE);
    }

    /** 마지막 hurt 가 무적 시간 밖의 새 피해였나(LivingEntity.hurt 의 넉백 조건) — 플레이어 근접 공격이 읽는다. */
    public volatile boolean lastHurtFresh;
    /** 방패로 막은 피해였는가(막았으면 hurt_animation 이 가지 않는다). */
    private volatile boolean lastHurtBlocked;

    /** 바닐라 ServerPlayer.hurt → Player.hurt → LivingEntity.hurt(원인 엔티티 없는 피해). */
    public boolean hurt(DamageType type, float amount) { return hurt(type, amount, null); }

    /** 몹이 때린 피해(원인 엔티티 있음): 난이도 배율·방어구 경감·damage_event 의 원인 id. */
    public boolean hurt(DamageType type, float amount, Targetable attacker) {
        return hurt(type, amount, attacker, player.shieldSource(type.key(), attacker, null));
    }

    /** 방패 막기(LivingEntity.hurt 의 isDamageSourceBlocked 분기)까지 보는 피해. shield 는 원인 종류·위치. */
    public boolean hurt(DamageType type, float amount, Targetable attacker, Shields.Source shield) {
        Rider a = attacker instanceof Rider r ? r : null;
        return hurt(type, amount, attacker, shield, a, a, null);
    }

    /**
     * hurt(type, amount, attacker, shield) 와 같되 플러그인 EntityDamageEvent 의 원인 사슬에만 쓰는 직접 엔티티(폭발한 TNT)를 준다.
     * 피해 계산·패킷·사망 메시지는 그대로(attacker 기준).
     */
    public boolean hurtVia(DamageType type, float amount, Targetable attacker, Shields.Source shield, Entity eventDirect) {
        Rider a = attacker instanceof Rider r ? r : null;
        return hurt(type, amount, attacker, shield, a, a, null, eventDirect);
    }

    /**
     * 원인·직접 엔티티와 위치를 다 가진 피해(바닐라 DamageSource 그대로, /damage 가 쓴다). 방패 막기 위치는 명시 위치,
     * 없으면 직접 엔티티(플레이어가 직접 때렸으면 그 플레이어).
     */
    public boolean hurt(DamageSource source, float amount) {
        DamageType type = source.type();
        Targetable attacker = source.attacker();
        Shields.Source shield;
        if (source.position() != null) {
            double[] p = source.position();
            shield = new Shields.Source(type.key(), true, p[0], p[2], attacker, false, false, null);
        } else {
            Targetable shieldAttacker = source.direct() instanceof Player dp ? dp : attacker;
            shield = player.shieldSource(type.key(), shieldAttacker, source.directEntity());
        }
        boolean r = hurt(type, amount, attacker, shield, source.causing(), source.direct(), source.position());
        // LivingEntity.hurt: 새 피해이고 no_knockback 이 아니면 원인 위치 쪽에서 0.4 민다(위치가 없으면 (0, 0)).
        // 직접 엔티티가 투사체면 -calculateHorizontalHurtKnockbackDirection.
        if (lastHurtFresh && !type.noKnockback()) {
            Rider by = LivingEntity.knockbackAttacker(attacker, source.directEntity());
            String cause = by == null ? "DAMAGE" : "ENTITY_ATTACK";
            if (source.directEntity() instanceof Projectile pr) {
                double[] d = pr.hurtKnockbackDirection(player);
                player.knockback(0.4F, -d[0], -d[1], by, cause);
                indicateDamage(-d[0], -d[1]);
            } else {
                double[] p = source.sourcePosition();
                double dx = p == null ? 0.0 : LivingEntity.hideFar(p[0] - player.x()), dz = p == null ? 0.0 : LivingEntity.hideFar(p[2] - player.z());
                player.knockback(0.4F, dx, dz, by, cause);
                indicateDamage(dx, dz);
            }
        }
        return r;
    }

    /**
     * 몹·투사체가 때린 피해 + 바닐라 LivingEntity.hurt 의 기본 넉백 0.4(새 피해이고 no_knockback 이 아닐 때).
     * 방향: 직접 엔티티가 투사체면 -hurtKnockbackDirection, 아니면 (직접 엔티티 또는 원인) 위치 − 자기 위치, 둘 다 없으면 (0, 0).
     */
    public boolean hurtWithBaseKnockback(DamageType type, float amount, Targetable attacker, Shields.Source shield, Entity direct) {
        // 직접 엔티티(투사체)는 플러그인 피해 이벤트의 직접 엔티티(Paper damager)로도 넘긴다
        boolean r = direct != null ? hurtVia(type, amount, attacker, shield, direct) : hurt(type, amount, attacker, shield);
        if (lastHurtFresh && !type.noKnockback()) {
            Rider by = LivingEntity.knockbackAttacker(attacker, direct);
            String cause = by == null ? "DAMAGE" : "ENTITY_ATTACK";
            if (direct instanceof Projectile pr) {
                double[] d = pr.hurtKnockbackDirection(player);
                player.knockback(0.4F, -d[0], -d[1], by, cause);
                indicateDamage(-d[0], -d[1]);
            } else {
                // getSourcePosition: 직접 엔티티 위치, 없으면 원인 위치(직접 때린 몹)
                double sx = direct != null ? direct.x() : attacker != null ? attacker.x() : Double.NaN;
                double sz = direct != null ? direct.z() : attacker != null ? attacker.z() : Double.NaN;
                double dx = Double.isNaN(sx) ? 0.0 : LivingEntity.hideFar(sx - player.x()), dz = Double.isNaN(sz) ? 0.0 : LivingEntity.hideFar(sz - player.z());
                player.knockback(0.4F, dx, dz, by, cause);
                indicateDamage(dx, dz);
            }
        }
        return r;
    }

    /** 바닐라 ServerPlayer.indicateDamage: 방패로 막지 않았으면 피격 방향(도)을 hurt_animation 으로 보낸다(화면 기울임). */
    private void indicateDamage(double dx, double dz) {
        if (lastHurtBlocked) return;
        hurtDir = (float) (Math.atan2(dz, dx) * (double) (180.0F / (float) Math.PI) - player.yaw());
        player.send(new org.domi.furnace.server.net.protocol.play.HurtAnimation(player.entityId(), hurtDir));
    }

    private boolean hurt(DamageType type, float amount, Targetable attacker, Shields.Source shield, Rider causing, Rider direct, double[] pos) {
        return hurt(type, amount, attacker, shield, causing, direct, pos, null);
    }

    /** Player.hurt: 난이도 배율(scaling)과 난이도 프로필. */
    private float scaleForDifficulty(DamageType type, Rider causing, float amount) {
        if (type.scalesWithDifficulty(causing instanceof LivingEntity)) {
            Difficulty d = env.difficulty(player.dimension());
            if (d == Difficulty.PEACEFUL) amount = 0.0f;
            if (d == Difficulty.EASY) amount = Math.min(amount / 2.0f + 1.0f, amount);
            if (d == Difficulty.HARD) amount = amount * 3.0f / 2.0f;
            float mul = org.domi.furnace.server.world.DifficultyModifiers.playerDamage();   // 난이도 프로필(기본 1 = 바닐라)
            if (mul != 1.0f) amount *= mul;
        }
        return amount;
    }

    /** 피해 이벤트 앞의 순수 확인(상태를 바꾸지 않는다): 본문의 early return 과 같은 조건 + 쿨다운(Paper handleEntityDamage 앞). synchronized(this) 안에서. */
    private Gate passesEventGates(DamageType type, float amount, Targetable attacker, Rider causing) {
        if (player.isDisconnected()) return null;   // 바닐라는 끊기는 즉시 월드에서 빠져 맞지 않는다(여기서는 region 이 다음 틱에 뺀다)
        if (isInvulnerableTo(type, causing)) return null;
        if (attacker instanceof Player ap && !player.canHarmPlayer(ap, env.pvp(player.dimension()))) return null;
        if (abilities.invulnerable && !type.bypassesInvulnerability()) return null;
        if (health <= 0.0f) return null;
        // Paper Player.hurt: 평화로움이면 scalesWithDifficulty 피해는 false(scaleForDifficulty 가 0). 바닐라의 "피해 0 이면 false" 는 Paper 에 없다 —
        // 0 피해도 이벤트까지 가고, 끝에서 BASE 와 처리 뒤 값이 둘 다 0 이면 false 다.
        if (type.scalesWithDifficulty(causing instanceof LivingEntity) && env.difficulty(player.dimension()) == Difficulty.PEACEFUL) return null;
        float scaled = scaleForDifficulty(type, causing, amount);   // 난이도 배율은 한 번만(이벤트가 받는 값)
        boolean cooldown = invulnerableTime > invulnerableDuration / 2.0F;
        float received = Math.max(scaled, 0.0f);   // 발전 과제에 넘기는 값
        scaled = Float.isFinite(received) ? received : Float.MAX_VALUE;
        if (cooldown && scaled <= lastHurt) return null;
        return new Gate(scaled, received, cooldown ? lastHurt : 0.0f, cooldown);
    }

    /** 문을 통과한 피해: 이벤트에 줄 값(난이도 배율 뒤), 받은 값, 쿨다운 갈래면 앞서 받은 피해, 쿨다운 갈래 여부. */
    private record Gate(float base, float received, float windowDamage, boolean cooldown) {}

    /**
     * eventDirect: 원인 사슬에만 쓰는 직접 엔티티(null 이면 direct).
     * Paper 1.21.3 ServerPlayer.hurtServer → Player.hurtServer → LivingEntity.hurtServer: 방패 여부·무적 창 검사는 이벤트 앞 받은 값(난이도 배율 뒤)으로 하고,
     * 단계 값(Paper DamageModifier)을 Paper 식으로 정해 이벤트에 붙인다. 쿨다운이면 앞 피해를 방어 앞에서 뺀다. 체력에서는 단계 합을 빼고 lastHurt 는 BASE+BLOCKING+FREEZING+HARD_HAT.
     */
    /** 바닐라 lastDamageSource·lastDamageStamp(마지막으로 막지 못한 피해와 그 게임 시간). 새 몸으로 부활하면 없다. */
    public record LastDamage(DamageSource source, long stamp) {}

    private volatile LastDamage lastDamage = new LastDamage(null, 0L);

    public LastDamage lastDamage() { return lastDamage; }

    public void setLastDamage(LastDamage v) { lastDamage = v; }

    /** 모든 피해 입구가 모이는 곳({@link DrivenVitals} 가 가로챈다). */
    boolean hurt(DamageType type, float amount, Targetable attacker, Shields.Source shield, Rider causing, Rider direct, double[] pos, Entity eventDirect) {
        lastHurtFresh = false;
        // Paper: 플러그인 EntityDamageEvent 는 무적·사망·화염 저항·피해 쿨다운(invulnerableTime > 10 이고 amount <= lastHurt) 확인 뒤에 낸다.
        // 틱마다 두 번 도는 서버 move 의 불·모닥불이 무적 중에도 이벤트를 두 번 내지 않게(순서 점검 — 이벤트는 잠금 밖).
        Gate gate;
        synchronized (this) {
            gate = passesEventGates(type, amount, attacker, causing);
            // LivingEntity.hurt: 자고 있으면 깬다(Player.stopSleeping = stopSleepInBed(true, true)) — 무적 창 검사 앞
            if (gate != null && player.isSleeping()) PlayerSleeping.stopSleepInBed(player, player.currentLevel, true, true);
        }
        if (gate == null) return false;
        var events = env.gameEvents();
        PlayerDamagePreview preview = new PlayerDamagePreview(type, shield, direct, gate.windowDamage());
        // Paper LivingEntity.hurt: 방패로 막는지(반환값·damage_event 갈림)는 이벤트 앞 받은 값으로
        boolean blocked = gate.received() > 0.0f && preview.blocked();
        double[] m = preview.initial(gate.base());
        if (!events.playerDamage(player, type.key(), causing, eventDirect != null ? eventDirect : direct, preview, m)) {   // 플러그인 EntityDamageEvent(취소)
            player.lastDamageCancelled = true;
            return false;
        }
        float before = org.domi.furnace.server.entity.damage.ServerDamagePreview.beforeArmor(m);
        if (before > 0.0f && events.wantsDamageCalc()) {   // Furnace EntityDamageCalculateEvent: 기본값은 지금 단계 값
            var calc = events.playerDamageCalc(player, type.key(), causing, direct, before, absorption, preview.rules(m));
            org.domi.furnace.server.entity.damage.ServerDamagePreview.applyCalc(calc, m, before);
        }
        // Paper actuallyHurt 머리: 원인이 플레이어면 PlayerAttackEntityCooldownResetEvent → 그 플레이어의 공격 쿨다운 초기화(처리기는 잠금 밖에서)
        if (causing instanceof Player ap && !isInvulnerableTo(type, causing)) ap.resetAttackCooldownByDamage(events, player);
        boolean died;
        boolean newHurt;
        float amountAfter;
        float shieldBase = -1.0f, shieldF = 0.0f;   // Paper actuallyHurt: 사람이 방패로 다 막았으면(f ≤ 0) 발전 과제를 (BASE, f, true) 로 한 번 더
        synchronized (this) {
            if (player.isDisconnected() || isInvulnerableTo(type, causing)) return false;
                // ServerPlayer.hurt: 때린 쪽(화살이면 주인)이 플레이어인데 canHarmPlayer 가 거짓(pvp 꺼짐·같은 팀이고 아군 피해 꺼짐)이면 무시
            if (attacker instanceof Player ap && !player.canHarmPlayer(ap, env.pvp(player.dimension()))) return false;
            if (abilities.invulnerable && !type.bypassesInvulnerability()) return false;
            if (health <= 0.0f) return false;
            float computed = org.domi.furnace.server.entity.damage.ServerDamagePreview.preArmorAmount(m);
            float f = (float) org.domi.furnace.server.entity.damage.ServerDamagePreview.finalDamage(m);
            if (actuallyHurt(type, f, m, causing, direct, shield) && m[org.domi.furnace.api.event.entity.DamagePreview.BLOCKING] < 0.0) {
                shieldBase = (float) m[org.domi.furnace.api.event.entity.DamagePreview.BASE];
                shieldF = f;
            }
            // Paper: 이벤트 값과 받은 값이 둘 다 0 이면 맞지 않은 것으로 끝낸다(무적 시간도 그대로)
            if (m[org.domi.furnace.api.event.entity.DamagePreview.BASE] == 0.0 && gate.received() == 0.0f) {
                flushStats();
                fireShieldAdvancements(type, causing, direct, shieldBase, shieldF);
                return false;
            }
            lastHurt = computed;
            if (gate.cooldown()) {
                newHurt = false;
            } else {
                invulnerableTime = invulnerableDuration;
                hurtDuration = 10;   // LivingEntity.hurt: hurtDuration = 10; hurtTime = hurtDuration (저장하지 않는다)
                hurtTime = hurtDuration;
                newHurt = true;
            }
            if (attacker != null) player.setLastHurtByMob(attacker);
            if (causing instanceof Player cp) player.markHurtByPlayer(cp);
            amountAfter = computed;
            died = health <= 0.0f;
        }
        flushStats();
        fireShieldAdvancements(type, causing, direct, shieldBase, shieldF);
        lastHurtFresh = newHurt;
        lastHurtBlocked = blocked;
        if (newHurt && !type.noImpact() && !blocked) player.markHurt();   // 막으면 markHurt 없음 → 속도 패킷 0건
        if (newHurt) {   // 막았으면 damage_event 대신 엔티티 이벤트 29(방패 소리)
            Packet ev = blocked ? new EntityEvent(player.entityId(), (byte) 29)
                    : causing == null && direct == null && pos == null ? DamageEvent.environmental(player.entityId(), type.registryId())
                    : new DamageEvent(player.entityId(), type.registryId(), DamageSource.idOf(causing), DamageSource.idOf(direct), pos);
            player.send(ev);
            env.broadcastToTrackers(player.entityId(), ev);
        }
        if (died && !checkTotemDeathProtection(type)) {
            die(type, causing, direct, org.domi.furnace.server.entity.damage.DeathSource.of(type.key(), causing, eventDirect != null ? eventDirect : direct, pos), !newHurt);
        } else if (!died && newHurt) {   // LivingEntity.hurt → playHurtSound: 막았어도 낸다. 무적 창 안 피해·토템 부활은 소리 없음
            playOwnSound(type.playerHurtSound(), voicePitch());
        }
        if (!blocked) {   // Paper LivingEntity.hurt 끝: 막지 않았으면 효과마다 onMobHurt(벌레 들끓음)
            var lv = player.currentLevel;
            lastDamage = new LastDamage(new DamageSource(type, causing, eventDirect != null ? eventDirect : direct, pos), lv == null ? 0L : lv.gameTime());
            if (lv != null && hasAnyEffect()) {
                var t = org.domi.furnace.server.effect.MobEffectTriggers.Target.of(lv, player);
                for (MobEffectInstance e : activeEffects()) org.domi.furnace.server.effect.MobEffectTriggers.onMobHurt(t, e.effect(), e.amplifier());
            }
        }
        // Paper LivingEntity.hurt 끝: entity_hurt_player(받은 값, lastHurt 값, 막음), 원인이 플레이어면 player_hurt_entity 도 같은 값으로
        fireHurtAdvancements(type, causing, direct, gate.received(), amountAfter, blocked);
        if (!blocked) player.removeEntitiesOnShoulder();   // Paper Player.hurt: 맞았으면(true) 어깨의 몹을 내려놓는다
        return !blocked;
    }

    /** Paper actuallyHurt 의 방패 갈래(사람, f ≤ 0, BLOCKING < 0): entity_hurt_player·player_hurt_entity 를 (BASE, f, true) 로. base < 0 이면 없음. */
    private void fireShieldAdvancements(DamageType type, Rider causing, Rider direct, float base, float f) {
        if (base < 0.0f) return;
        fireHurtAdvancements(type, causing, direct, base, f, true);
    }

    /** entity_hurt_player(맞은 플레이어)·player_hurt_entity(원인이 플레이어) — 듣는 조건이 있을 때만 값을 뜬다. */
    private void fireHurtAdvancements(DamageType type, Rider causing, Rider direct, float dealt, float taken, boolean blocked) {
        var padv = player.advancements();
        var dmg = padv != null && (padv.hasListeners("minecraft:entity_hurt_player")
                || causing instanceof Player cp0 && cp0.advancements() != null && cp0.advancements().hasListeners("minecraft:player_hurt_entity"))
                ? KillCredit.source(type.key(), causing, direct) : null;
        if (dmg != null && padv != null) player.triggerAdvancement(a -> a.triggerEntityHurtPlayer(dmg, dealt, taken, blocked));
        if (dmg != null && causing instanceof Player ap) {
            var victim = KillCredit.lootOf(player);
            ap.triggerAdvancement(a -> a.triggerHurtEntity(victim, dmg, dealt, taken, blocked));
        }
    }

    /**
     * Paper LivingEntity.actuallyHurt(source, f, event)의 사람 갈래. f 는 체력에서 뺄 값(단계 합). 저항 통계 → 투구(f 로) →
     * 방어구 내구도(BASE+BLOCKING+HARD_HAT) → 방패(-BLOCKING 만큼 내구도, 밀치기) → 흡수 체력에서 -ABSORPTION → f 가 0 이하면 체력 그대로
     * (방패로 막았으면 막은 통계를 BASE 로 — 돌려주는 값이 참이면 부르는 쪽이 발전 과제를 낸다), 아니면 허기·통계·전투 기록·체력 - f·ENTITY_DAMAGE.
     * synchronized(this) 안에서. 방패 갈래에 들어갔으면 true.
     */
    private boolean actuallyHurt(DamageType type, float f, double[] m, Rider causing, Rider direct, Shields.Source shield) {
        if (player.isDisconnected() || isInvulnerableTo(type, causing)) return false;
        float resisted = (float) -m[org.domi.furnace.api.event.entity.DamagePreview.RESISTANCE];
        if (m[org.domi.furnace.api.event.entity.DamagePreview.RESISTANCE] < 0.0) queueDamageStat("minecraft:damage_resisted", resisted);
        if (type.isInTag("damages_helmet") && !player.inventory().get(5).isEmpty()) player.hurtHelmet(type.key(), f, causing);
        if (!type.bypassesArmor()) {
            player.hurtArmor(type.key(), (float) (m[org.domi.furnace.api.event.entity.DamagePreview.BASE] + m[org.domi.furnace.api.event.entity.DamagePreview.BLOCKING]
                    + m[org.domi.furnace.api.event.entity.DamagePreview.HARD_HAT]), causing);
        }
        double blocking = m[org.domi.furnace.api.event.entity.DamagePreview.BLOCKING];
        if (blocking < 0.0 && shield != null) {
            Shields.hurtCurrentlyUsedShield(player, (float) -blocking, shield.level(), causing);
            if (shield.directLiving() && shield.attacker() != null && distanceSqr(shield.attacker()) <= 40000.0) Shields.blockUsingShield(player, shield.attacker());
        }
        float absorbed = (float) -m[org.domi.furnace.api.event.entity.DamagePreview.ABSORPTION];
        setAbsorptionLocked(Math.max(absorption - absorbed, 0.0f));
        queueDamageStat("minecraft:damage_absorbed", absorbed);
        if (!(f > 0.0f)) {
            if (!(blocking < 0.0)) return false;
            float base = (float) m[org.domi.furnace.api.event.entity.DamagePreview.BASE];
            if ((float) -blocking > 0.0f && (float) -blocking < 3.4028235E37F) queueStat("minecraft:damage_blocked_by_shield", Math.round(base * 10.0f));
            return true;
        }
        causeFoodExhaustion(type.exhaustion(), org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.DAMAGED);
        if (f < 3.4028235E37F) queueStat("minecraft:damage_taken", Math.round(f * 10.0f));
        combat.recordDamage(type, f, fallLocation(), fallDistance, tickCount, health > 0, DamageSource.nameOf(causing), DamageSource.nameOf(direct),
                DamageSource.mainHandOf(causing));
        setHealthRaw(health - f);
        var lv = player.currentLevel;   // Paper actuallyHurt 끝의 gameEvent(ENTITY_DAMAGE)
        if (lv != null) lv.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DAMAGE,
                new Vec3(player.x(), player.y(), player.z()), org.domi.furnace.server.world.gameevent.GameEventContext.of(player));
        return false;
    }

    private double distanceSqr(Targetable t) {
        double dx = player.x() - t.x(), dy = player.y() - t.y(), dz = player.z() - t.z();
        return dx * dx + dy * dy + dz * dz;
    }

    /** 피해 시점 단계 식(Paper handleEntityDamage 의 식, 플레이어). 부를 때의 상태를 읽고 통계·내구도를 건드리지 않는다. */
    private final class PlayerDamagePreview extends org.domi.furnace.server.entity.damage.ServerDamagePreview {
        private final DamageType type;
        private final Shields.Source shield;
        private final ItemStack weapon;

        private final float windowDamage;

        PlayerDamagePreview(DamageType type, Shields.Source shield, Rider direct, float windowDamage) {
            this.windowDamage = windowDamage;
            this.type = type;
            this.shield = shield;
            this.weapon = EnchantEffects.weaponOf(direct);
        }

        @Override public float windowDamage() { return windowDamage; }
        @Override public boolean freezeType() { return type.isInTag("is_freezing"); }
        @Override public boolean helmetType() { return type.isInTag("damages_helmet"); }
        @Override public boolean human() { return true; }
        @Override public boolean freezeExtra() { return false; }   // 플레이어는 #freeze_hurts_extra_types 가 아니다
        @Override public boolean wearsHelmet() { return !player.inventory().get(5).isEmpty(); }

        @Override
        public boolean blocked() {
            return shield != null && Shields.isDamageSourceBlocked(player.isBlocking(), player.yaw(), player.x(), player.z(), shield);
        }

        @Override
        public float afterArmor(float amount) {
            return type.bypassesArmor() ? amount : CombatRules.getDamageAfterAbsorb(amount, player.armorValue(), player.armorToughness(), weapon);
        }

        @Override
        public boolean resistanceApplies() { return effects.get(MobEffect.RESISTANCE) != null && !type.bypassesEffects() && !type.bypassesResistance(); }

        @Override
        public int resistanceAmplifier() {
            MobEffectInstance r = effects.get(MobEffect.RESISTANCE);
            return r == null ? -1 : r.amplifier();
        }

        @Override public boolean armorApplies() { return !type.bypassesArmor(); }

        @Override
        public boolean enchantmentsApply() { return !type.bypassesEffects() && !type.bypassesEnchantments() && protection() > 0.0f; }

        @Override
        public float afterEnchantments(float amount) {
            if (type.bypassesEffects()) return amount;
            if (amount <= 0.0f) return 0.0f;
            if (type.bypassesEnchantments()) return amount;
            float prot = protection();
            return prot > 0.0f ? CombatRules.getDamageAfterMagicAbsorb(amount, prot) : amount;
        }

        @Override
        public float armorFormula(float amount) { return CombatRules.getDamageAfterAbsorb(amount, player.armorValue(), player.armorToughness(), weapon); }

        @Override
        public float enchantmentFormula(float amount) {
            float prot = protection();
            return prot > 0.0f ? CombatRules.getDamageAfterMagicAbsorb(amount, prot) : amount;
        }

        private float protection() {
            PlayerInventory inv = player.inventory();
            return CombatRules.damageProtection(type.key(), inv.get(5), inv.get(6), inv.get(7), inv.get(8));
        }

        @Override public float absorption() { return absorption; }
    }

    /**
     * LivingEntity.checkTotemDeathProtection(ServerPlayer 분기 포함): bypasses_invulnerability 가 아니면 주 손 → 보조 손에서 death_protection 을 가진
     * 아이템을 하나 줄이고, 사용 통계·used_totem 발전과제·item_interact_finish 게임 이벤트, 체력 1, 그 컴포넌트의 효과,
     * 엔티티 이벤트 35(입자·item.totem.use 소리는 클라이언트).
     */
    boolean checkTotemDeathProtection(DamageType type) {
        if (type.bypassesInvulnerability()) return false;
        PlayerInventory inv = player.inventory();
        ItemStack used = null;
        int usedWs = -1;
        for (int ws : new int[] {inv.heldWindowSlot(), 45}) {
            ItemStack s = inv.get(ws);
            if (Consumables.protectsFromDeath(s)) {
                used = s;   // 바닐라: 줄이기 전 스택 복사(개수 그대로)
                usedWs = ws;
                break;
            }
        }
        var lvl = player.currentLevel;
        // Paper EntityResurrectEvent: 토템이 없으면 처음부터 취소된 채 불린다. 토템은 이벤트 뒤에 줄인다
        boolean proceed = lvl != null ? lvl.gameEvents().playerResurrect(player, used == null ? -1 : usedWs == 45 ? 1 : 0) : used != null;
        if (!proceed) return false;
        if (used != null) {   // 토템 없이 되살아났으면(처리기가 취소를 풀었다) 통계·발전과제·게임 이벤트가 없다
            inv.update(usedWs, used, used.withCount(used.count() - 1));
            player.awardStat("minecraft:used:" + org.domi.furnace.server.item.ItemTools.itemName(used), 1);
            var adv = player.advancements();
            if (adv != null) adv.trigger("minecraft:used_totem", org.domi.furnace.server.ServerCore.lootStackOf(used));
            if (lvl != null) lvl.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ITEM_INTERACT_FINISH,
                    new Vec3(player.x(), player.y(), player.z()), org.domi.furnace.server.world.gameevent.GameEventContext.of(player));
        }
        synchronized (this) { setHealthRaw(1.0f); }
        Consumables.applyDeathEffects(ItemUser.of(player), used);
        Packet ev = new EntityEvent(player.entityId(), (byte) 35);
        player.send(ev);
        env.broadcastToTrackers(player.entityId(), ev);
        return true;
    }

    /** 이 플레이어를 보는 사람 모두에게(본인 제외) 패킷. */
    public void broadcastToTrackers(Packet p) { env.broadcastToTrackers(player.entityId(), p); }

    /** 블록은 주인 region 스레드에서만 읽는다(아니면 -1). */
    private int ownerBlockAt(int x, int y, int z) {
        var r = player.ownerRegion;
        return r != null && r.ownsPlayer(player) ? r.getBlock(x, y, z) : -1;
    }
    private volatile org.domi.furnace.server.world.PlayerProbe.Blocks blockLookup = this::ownerBlockAt;

    /** 낙하 위치 이름을 정할 때 매달렸던 칸의 블록을 읽는 곳(시험용). null 이면 주인 region. */
    void setBlockLookup(org.domi.furnace.server.world.PlayerProbe.Blocks lookup) { blockLookup = lookup == null ? this::ownerBlockAt : lookup; }

    /** 바닐라 FallLocation.getCurrentFallLocation: 마지막으로 매달린 블록, 없고 물속이면 water. */
    private String fallLocation() {
        if (lastClimbablePos != null) {
            // 바닐라처럼 그 칸의 지금 블록으로 이름을 정한다(사다리가 부서졌으면 other_climbable). 못 읽으면 매달린 순간의 이름.
            var p = lastClimbablePos;
            int st = blockLookup.stateAt(p.x(), p.y(), p.z());
            return st >= 0 ? LivingEntity.fallLocationOf(st) : lastClimbable;
        }
        return inWater ? "water" : null;
    }

    /**
     * 바닐라 ServerPlayer.die: 사망 메시지·사망 화면, 인벤토리 처리, 엔티티 이벤트 3, 마지막 사망 위치.
     * Paper 처럼 PlayerDeathEvent 를 맨 앞(바닐라 첫 줄 gameEvent(ENTITY_DIE) 보다 먼저)에 묻고, 취소되면 아무것도 하지 않고 되살린다.
     */
    /** LivingEntity.getVoicePitch(플레이어는 아기가 아니다): 플레이어 난수 두 번. */
    private float voicePitch() {
        var r = player.random();
        return (r.nextFloat() - r.nextFloat()) * 0.2F + 1.0F;
    }

    /** Player.playSound: 본인을 뺀 둘레에 낸다(본인은 damage_event·entity_event 로 클라이언트가 낸다). 크기 1. */
    private void playOwnSound(String sound, float pitch) {
        onOwnerThread(() -> {
            var level = player.currentLevel;
            if (level != null) Shields.playSoundExceptSelf(player, level, sound, 1.0F, pitch);
        });
    }

    /** silentDeath: 무적 창 안의 피해로 죽었으면 죽는 소리를 내지 않는다(Paper LivingEntity.silentDeath). */
    void die(DamageType type, Rider causing, Rider direct, org.domi.furnace.server.entity.damage.DeathSource killing, boolean silentDeath) {
        player.settleOwnerTasks();   // 죽기 전에 부른 칸 쓰기부터 — 떨어뜨릴 목록은 그 뒤의 칸으로 뜬다
        // 주인 스레드가 아니면 밀린 작업(entity_die·구슬)이 다음 주인 틱에 돌므로, 죽은 순간의 위치·레벨·경험치량·피해 정보는 지금 떠서 넘긴다(그 사이 리스폰해도 안전).
        final Death death = new Death(type.key(), causing, direct, baseExperienceReward(), player.currentLevel, player.x(), player.y(), player.z());
        boolean showMessages = env.gameRule(player.dimension(), "showDeathMessages");
        Text name = player.displayName();
        Text message;
        boolean spectator;
        float maxHealth;
        synchronized (this) {
            Targetable credit = player.getKillCredit();
            message = showMessages ? combat.getDeathMessage(name, credit == null ? null : credit.displayName()) : null;
            spectator = gameMode == GameMode.SPECTATOR;
            maxHealth = maxHealthLocked();
        }
        // CraftBukkit/Paper ServerPlayer.die: keepInventory 는 게임룰 또는 관전자. 그렇지 않으면 인벤토리 전체가 떨어뜨릴 목록으로 들어간다.
        boolean keepInventory = env.gameRule(player.dimension(), "keepInventory") || spectator;
        List<ItemStack> loot = keepInventory ? new ArrayList<>() : collectInventoryLoot();
        float deathPitch = voicePitch();   // Paper populateFields: 음 높이는 사망 이벤트 앞에서 뽑는다
        DeathOutcome outcome = env.death(player, message, keepInventory, loot, death.experience, maxHealth, killing,
                new org.domi.furnace.api.event.entity.DeathSound(!silentDeath, "minecraft:entity.player.death", "players", 1.0F, deathPitch));
        if (outcome.cancelled()) {
            // Paper: 처리기가 이미 체력을 올렸으면 그대로, 아니면 reviveHealth. 사망 메시지·사망 화면·드롭·통계·entity_die 모두 없다.
            // 체력 패킷은 틱 끝에 한 번 나가므로 클라이언트는 0 을 보지 않는다(Paper 가 체력 패킷을 미뤄 두는 것과 같은 결과).
            synchronized (this) {
                if (health <= 0.0f) setHealthRaw(outcome.reviveHealth());
            }
            return;
        }
        if (skipDropExperience) death.skipDropExperience();
        this.death = death;
        var ds = outcome.sound();
        if (ds.audible()) onOwnerThread(() -> {   // Paper playDeathSound: 이벤트가 취소되지 않았을 때, 본인을 빼고
            if (death.level != null) Shields.playSoundExceptSelf(player, death.level, ds.sound(), ds.category(), ds.volume(), ds.pitch());
        });
        // 바닐라 ServerPlayer.die 첫 줄: gameEvent(ENTITY_DIE) — Paper 는 취소 검사 뒤로 옮겼다. 스컬크 촉매가 듣고 경험치를 가져갈 수 있다.
        onOwnerThread(() -> {
            if (death.level != null) death.level.gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.ENTITY_DIE,
                    new Vec3(death.x, death.y, death.z), org.domi.furnace.server.world.gameevent.GameEventContext.of(player));
        });
        // ServerPlayer.die: clearFire + 불 플래그 끔. 죽은 뒤 첫 이동에서 안 타는 값(-20)이 된다
        onOwnerThread(() -> player.setRemainingFireTicks(-20));
        death.experience = outcome.dropExperience() ? outcome.droppedExp() : 0;   // 플러그인이 바꾼 경험치량(바닐라 expToDrop), shouldDropExperience=false 면 없음
        synchronized (this) {
            ticksFrozen = 0;   // ServerPlayer.die: setTicksFrozen(0)
            combat.recheckStatus(tickCount, false);
            clientLoaded(false);   // ServerPlayer.die 끝
            lastDeathDimension = player.dimension();
            lastDeathPos = new int[]{(int) Math.floor(player.x()), (int) Math.floor(player.y()), (int) Math.floor(player.z())};
            keepLevelOnRespawn = outcome.keepLevel();
            newExp = outcome.newExp();
            newLevel = outcome.newLevel();
            newTotalExp = outcome.newTotalExp();
            // Paper: expToDrop = getDroppedExp, shouldDropExperience 면 dropExperience 가 구슬로 내고 0 — 남은 값은 저장 "bukkit".expToDrop
            expToDrop = outcome.dropExperience() ? 0 : outcome.droppedExp();
        }
        if (outcome.message() != null) {
            player.send(new PlayerCombatKill(player.entityId(), player.localize(outcome.message())));
            env.broadcastDeathMessage(player, outcome.message());
        } else {
            player.send(new PlayerCombatKill(player.entityId(), Text.empty()));
        }
        player.removeEntitiesOnShoulder();   // ServerPlayer.die: 어깨의 몹을 내려놓는다
        if (env.gameRule(player.dimension(), "forgiveDeadPlayers")) onOwnerThread(() -> tellNeutralMobsThatIDied(player, death));
        DeathListener l = deathListener;
        if (l != null) l.onDeath(outcome.keepInventory(), outcome.drops(), loot, outcome.itemsToKeep());
        onOwnerThread(() -> dropDeathExperience(death, player.uuid()));   // dropAllDeathLoot 의 dropExperience(전리품 다음). 관전자는 기본 0 이라 구슬이 없다.
        var board = player.scoreboard();   // 바닐라 ServerPlayer.die: deathCount 기준 +1
        if (board != null) board.incrementCriteria(player, org.domi.furnace.server.scores.ObjectiveCriteria.DEATH_COUNT);
        Targetable killer = player.getKillCredit();
        if (killer instanceof Rider kr) {   // killed_by:<종류> 통계 → killer.awardKillScore(this, deathScore, source)
            player.awardStat("minecraft:killed_by:" + kr.typeName(), 1);
            KillCredit.award(killer, player, KillCredit.source(type.key(), causing, direct));
        }
        // awardStat(DEATHS), resetStat(TIME_SINCE_DEATH), resetStat(TIME_SINCE_REST)
        player.awardStat("minecraft:deaths", 1);
        player.resetStat("minecraft:time_since_death");
        player.resetStat("minecraft:time_since_rest");
        Packet ev = new EntityEvent(player.entityId(), (byte) 3);
        player.send(ev);
        env.broadcastToTrackers(player.entityId(), ev);
    }

    private boolean keepLevelOnRespawn;
    private int newExp, newLevel, newTotalExp;
    /** Paper LivingEntity.expToDrop(플레이어): 죽을 때 내지 않은 경험치. 다음 죽음이 덮어쓴다. */
    private int expToDrop;

    /**
     * Paper CraftPlayer.setExtraData 의 경험치 부분 — 죽은 뒤 되살아나기 전 상태도 저장해 다시 들어와 되살아날 때 같다.
     * 키 순서도 Paper 와 같다(newExp, newTotalExp, newLevel, expToDrop, keepLevel).
     */
    public synchronized void saveDeathExperience(NbtCompound bukkit) {
        bukkit.putInt("newExp", newExp);
        bukkit.putInt("newTotalExp", newTotalExp);
        bukkit.putInt("newLevel", newLevel);
        bukkit.putInt("expToDrop", expToDrop);
        bukkit.putBoolean("keepLevel", keepLevelOnRespawn);
    }

    /** Paper CraftPlayer.readExtraData: "bukkit" 에 newExp 가 있으면 다섯 값을 읽는다. */
    public synchronized void loadDeathExperience(NbtCompound bukkit) {
        if (!bukkit.contains("newExp")) return;
        newExp = bukkit.getInt("newExp");
        newTotalExp = bukkit.getInt("newTotalExp");
        newLevel = bukkit.getInt("newLevel");
        expToDrop = bukkit.getInt("expToDrop");
        keepLevelOnRespawn = bukkit.getBoolean("keepLevel");
    }

    /**
     * Inventory.getContents 순서(주 인벤토리 → 갑옷 발·다리·가슴·머리 → 왼손)의 비어 있지 않은 칸 — 소멸 저주 아이템(PREVENT_EQUIPMENT_DROP)은 뺀다.
     * 인벤토리를 건드리지는 않는다(비우는 건 이벤트 뒤 keepInventory 가 false 일 때 소유 연결이 한다).
     */
    private List<ItemStack> collectInventoryLoot() {
        List<ItemStack> loot = new ArrayList<>();
        PlayerInventory inv = player.inventory();
        if (inv == null) return loot;
        ItemStack[] snap = inv.snapshot();   // 한 번에 뜬다 — 칸마다 읽으면 그 사이 옮겨진 아이템이 두 번 잡힐 수 있다
        for (int i = 0; i <= 40; i++) {
            ItemStack s = snap[PlayerInventory.windowSlot(i)];
            if (s == null || s.isEmpty()) continue;
            if (org.domi.furnace.server.item.ItemTools.enchantmentLevel(s, "minecraft:vanishing_curse") > 0) continue;
            loot.add(s);
        }
        return loot;
    }

    // ------------------------------------------------------------------ 사망 경험치(바닐라 Player.getBaseExperienceReward·dropExperience)

    /** 한 번의 사망: 죽은 순간의 값(피해 종류·원인, 경험치량, 자리)과 촉매가 경험치를 가져갔는지. 다음 사망이 새로 덮는다. */
    public static final class Death {
        private final String type;
        private final Rider causing, direct;
        private volatile int experience;
        private final org.domi.furnace.server.block.ChunkLevel level;
        private final double x, y, z;
        private volatile boolean consumed;

        Death(String type, Rider causing, Rider direct, int experience, org.domi.furnace.server.block.ChunkLevel level, double x, double y, double z) {
            this.type = type;
            this.causing = causing;
            this.direct = direct;
            this.experience = experience;
            this.level = level;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        /** getLastDamageSource 의 종류(DamageType 키). */
        public String type() { return type; }

        public Rider causing() { return causing; }

        public Rider direct() { return direct; }

        /** getExperienceReward — 죽은 순간의 값. */
        public int experience() { return experience; }

        /** skipDropExperience: 스컬크 촉매가 경험치를 가져갔다. */
        public void skipDropExperience() { consumed = true; }

        public boolean wasExperienceConsumed() { return consumed; }
    }

    private volatile Death death;

    /** 지금 죽어 있는 사망 기록(없으면 null). */
    public Death death() { return death; }

    /** 바닐라 LivingEntity.skipDropExperience: 다음 리스폰까지 죽어도 경험치 구슬을 내지 않는다. */
    private volatile boolean skipDropExperience;

    public void skipDropExperience() {
        skipDropExperience = true;
        var d = death;
        if (d != null) d.consumed = true;
    }

    public boolean wasExperienceConsumed() {
        var d = death;
        return skipDropExperience || d != null && d.consumed;
    }

    /**
     * Player.getBaseExperienceReward: keepInventory 게임룰이 켜졌거나 관전자면 0, 아니면 레벨×7(최대 100).
     * 바닐라처럼 int 곱셈(아주 큰 레벨은 넘쳐 음수가 될 수 있다 — 그때도 같다). EnchantmentHelper.processMobExperience 는
     * 1.21.1 데이터에서 쓰는 인챈트가 없어 원래 값 그대로다(데이터 팩 mob_experience 효과는 가정: 반영 안 함).
     */
    public int baseExperienceReward() {
        if (env.gameRule(player.dimension(), "keepInventory")) return 0;
        synchronized (this) {
            if (gameMode == GameMode.SPECTATOR) return 0;
            int i = xpLevel * 7;
            return i > 100 ? 100 : i;
        }
    }

    /** LivingEntity.dropExperience(isAlwaysExperienceDropper = true): 이미 촉매가 가져가지 않았으면 죽은 자리에 구슬로 낸다. */
    private static void dropDeathExperience(Death d, java.util.UUID self) {
        if (d.consumed || d.level == null || d.experience <= 0) return;
        ExperienceOrb.award(d.level, d.x, d.y, d.z, d.experience, ExperienceOrb.PLAYER_DEATH, ExperienceOrb.uuidOf(d.causing), self);
    }

    /** 플레이어 소유 스레드에서 실행(region 에 붙은 적 없는 시험 플레이어는 바로). 순서는 보존된다. */
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = EquipmentSlot.values();

    /** 바닐라 Player.turtleHelmetTick: 거북 등딱지를 제 칸(equippable 의 칸)에 두고 눈이 물 밖이면 물속 호흡 200틱(입자 없음·아이콘 있음)을 계속 다시 건다. */
    private void turtleHelmetTick(boolean eyeInWater) {
        if (eyeInWater || player.inventory() == null) return;
        for (EquipmentSlot slot : EQUIPMENT_SLOTS) {
            ItemStack s = player.equipment(slot);
            if (s.isEmpty() || !"minecraft:turtle_helmet".equals(org.domi.furnace.server.item.ItemTools.itemName(s)) || org.domi.furnace.server.item.Equippable.slotOf(s) != slot) continue;
            addEffect(new MobEffectInstance(MobEffect.WATER_BREATHING, 200, 0, false, false, true), Cause.TURTLE_HELMET);
            return;
        }
    }

    /** 바닐라 ServerPlayer.tellNeutralMobsThatIDied: 죽은 칸에서 가로 32·세로 10칸 안의 중립 몹에게 알린다(화낸 상대면 푼다). */
    private static void tellNeutralMobsThatIDied(Player dead, Death death) {
        if (death.level == null) return;
        int x = (int) Math.floor(death.x), y = (int) Math.floor(death.y), z = (int) Math.floor(death.z);
        var box = new AABB(x - 32, y - 10, z - 32, x + 33, y + 11, z + 33);
        for (Mob m : death.level.getEntitiesOfClass(Mob.class, box, e -> e instanceof NeutralMob)) ((NeutralMob) m).playerDied(dead);
    }

    private void onOwnerThread(Runnable task) {
        if (player.ownerRegion == null) task.run();
        else player.runOnOwner(task);
    }

    /** 플러그인 API setHealth(CraftBukkit 과 같다): 0 이하로 내려 살아 있던 플레이어는 일반 사망 처리. */
    public void setHealth(float h) {
        boolean kill;
        synchronized (this) {
            boolean alive = health > 0.0f;
            setHealthRaw(h);
            kill = alive && health <= 0.0f;
        }
        if (kill) die(DamageType.GENERIC, null, null, org.domi.furnace.server.entity.damage.DeathSource.GENERIC, false);
    }

    /** 바닐라 {@code LivingEntity#setHealth}(NMS): 값만 바꾼다 — 0 이어도 사망 이벤트·떨구기는 없다(그 일은 die 가 한다). */
    public synchronized void setHealthValue(float h) { setHealthRaw(h); }

    /** 바닐라 {@code ServerPlayer#die(DamageSource)} 를 밖에서 직접 부른 것(NMS): 체력은 그대로 두고 죽음 처리만 한다(Paper 와 같다). 주인 스레드. */
    public void dieFrom(org.domi.furnace.server.entity.damage.DamageSource src) {
        org.domi.furnace.server.entity.damage.DamageContext.run(null, () -> {
            die(src.type(), src.causing(), src.direct(),
                    org.domi.furnace.server.entity.damage.DeathSource.of(src.type().key(), src.causing(), src.direct(), src.position()), false);
            return true;
        });
    }

    public synchronized void setFoodLevel(int food) { this.food.foodLevel(Math.clamp(food, 0, 20)); }

    /** NMS FoodData 의 setter 하나(field 0 허기 0..20, 1 포화, 2 소모) — 나머지 값은 건드리지 않아 그 사이 틱이 바꾼 값이 남는다. */
    public synchronized void setFoodField(int field, float value) {
        switch (field) {
            case 0 -> food.foodLevel(Math.clamp((int) value, 0, 20));
            case 1 -> food.saturationLevel(value);
            case 2 -> food.exhaustionLevel(value);
            default -> throw new IllegalArgumentException("food field " + field);
        }
    }

    /** 바닐라 FoodData.addExhaustion(무적 확인 없음, 최대 40). */
    public synchronized void addExhaustion(float amount) { food.addExhaustion(amount); }

    // ------------------------------------------------------------------ 이동(낙하·소모)

    /**
     * 수락된 위치 패킷 하나마다 — 바닐라 handleMovePlayer 순서: 점프 소모 → move(경로에 물이 있으면 낙하 초기화)
     * → doCheckFallDamage → 위로 움직였으면 낙하 초기화 → 이동 거리 소모.
     *
     * @param wasOnGround  이 이동 전 서버가 알던 onGround
     * @param landingBlock 발밑 블록 이름(getOnPosLegacy), 청크가 없으면 null(낙하 판정 건너뜀)
     * @param inWaterNow   이동 후 몸이 물에 닿아 있는가
     * @param waterOnPath  이동 경로(이전 → 새 위치)에 물이 있는가(Entity.move 의 낙하 중 물 레이캐스트)
     */
    public void onMove(double dx, double dy, double dz, boolean wasOnGround, boolean onGround, boolean sprinting, boolean sneaking,
                       boolean inWaterNow, boolean eyeInWater, String climbable, String landingBlock, boolean waterOnPath) {
        float fallDamage = 0;
        DamageType fallType;
        org.domi.furnace.server.block.Pos stalagmite;
        synchronized (this) {
            landedFallDistance = 0.0f;
            fallDamageType = DamageType.FALL;
            landed = false;
            if (wasOnGround && !onGround && dy > 0.0) {   // jumpFromGround: jump 통계 → 허기 소모
                jumped(sprinting);
            }
            if (waterOnPath && fallDistance != 0.0f && dx * dx + dy * dy + dz * dz >= 1.0) fallDistance = 0.0f;
            if (landingBlock != null) fallDamage = checkFallDamage(dy, onGround, inWaterNow, landingBlock, sneaking);
            fallType = fallDamageType;
            stalagmite = landingStalagmitePos;
        }
        // 바닐라 fallOn → causeFallDamage → hurt 는 낙하 거리를 초기화하기 전에 일어난다(전투 기록이 낙하 거리를 본다).
        flushStats();   // jump·fall_one_cm 은 피해(damage_taken)보다 먼저
        if (fallDamage > 0) {
            final float fd = fallDamage;
            if (fallType != DamageType.FALL && stalagmite != null) org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.sharedBlock(stalagmite), () -> hurt(fallType, fd));
            else hurt(fallType, fallDamage);
        }
        synchronized (this) {
            if (landingBlock != null && onGround) {
                fallDistance = 0.0f;
                lastClimbable = null;
                lastClimbablePos = null;
            }
            if (dy > 0.0) fallDistance = 0.0f;
            checkMovementStatistics(dx, dy, dz, onGround, sprinting, sneaking, inWaterNow, eyeInWater, climbable);
        }
        flushStats();
    }

    /**
     * ServerPlayer.travel 끝의 checkMovementStatistics: 서버 travel 이 옮긴 만큼(그림자 변위)으로 이동 통계·허기 소모를 낸다.
     * 클라이언트 move({@link #onMove})와 따로 한 번 더 일어난다(바닐라는 handleMovePlayer 와 travel 이 각각 부른다).
     */
    public void onServerTravel(double dx, double dy, double dz, boolean onGround, boolean sprinting, boolean sneaking,
                               boolean inWaterNow, boolean eyeInWater, String climbable) {
        synchronized (this) {
            checkMovementStatistics(dx, dy, dz, onGround, sprinting, sneaking, inWaterNow, eyeInWater, climbable);
        }
        flushStats();
    }

    // ------------------------------------------------------------------ 통계(잠금 안에서 모았다가 밖에서 올린다)

    private final java.util.ArrayList<Object[]> pendingStats = new java.util.ArrayList<>(2);

    /** 잠금 안에서 올릴 통계를 모은다(awardStat 은 점수판까지 건드리므로 잠금 밖에서 올린다). */
    /** furnace.yml hunger.* (그 플레이어가 있는 월드). */
    private float exhaustion(GameKey key) { return (float) env.game(player.dimension()).d(key); }

    /** 공격 한 번의 허기 소모. */
    public synchronized void combatExhaustion() {
        causeFoodExhaustion(exhaustion(GameKeys.COMBAT_EXHAUSTION), org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.ATTACK);
    }

    /** 플러그인이 부른 Player.jumpFromGround 의 뒷부분: jump 통계 → 허기 소모. */
    public synchronized void jumped(boolean sprinting) {
        queueStat("minecraft:jump", 1);
        causeFoodExhaustion(exhaustion(sprinting ? GameKeys.SPRINT_JUMP_EXHAUSTION : GameKeys.JUMP_EXHAUSTION), sprinting ? org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.JUMP_SPRINT : org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.JUMP);
    }

    private void queueStat(String stat, int amount) { pendingStats.add(new Object[] {stat, amount}); }

    /** 모은 통계를 순서대로 올린다(잠금 밖). */
    private void flushStats() {
        Object[][] out;
        synchronized (this) {
            if (pendingStats.isEmpty()) return;
            out = pendingStats.toArray(new Object[0][]);
            pendingStats.clear();
        }
        for (Object[] o : out) player.awardStat((String) o[0], (Integer) o[1]);
    }

    /** 바닐라의 "0 보다 크고 3.4028235E37 보다 작을 때만 올리는" 피해 통계: Math.round(값 * 10). */
    private void queueDamageStat(String stat, float amount) {
        if (amount > 0.0f && amount < 3.4028235E37F) queueStat(stat, Math.round(amount * 10.0f));
    }

    /**
     * 바닐라 ServerPlayer.checkMovementStatistics(aqv.b): 탈것을 타고 있으면 아무것도 안 하고, 아니면 한 분기만 탄다 —
     * 헤엄 → 눈이 물속 → 물 안 → 오르는 중 → 땅 위 → 겉날개 → 그 밖(공중). 분기마다 통계와 허기 소모를 함께 낸다.
     * 거리는 3차원이면 sqrt(dx²+dy²+dz²), 수평이면 sqrt(dx²+dz²) 를 float 으로 곱한 뒤 Math.round(float).
     */
    private void checkMovementStatistics(double dx, double dy, double dz, boolean onGround, boolean sprinting, boolean sneaking,
                                         boolean inWaterNow, boolean eyeInWater, String climbable) {
        if (player.vehicle() != null) return;
        if (dx == 0.0 && dy == 0.0 && dz == 0.0) return;
        if (gameMode == GameMode.SPECTATOR || abilities.flying) climbable = null;   // Player.onClimbable: 관전자·나는 중은 항상 false
        int cm3 = Math.round((float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 100.0f);
        int cmH = Math.round((float) Math.sqrt(dx * dx + dz * dz) * 100.0f);
        if (player.swimming) {
            if (cm3 > 0) {
                queueStat("minecraft:swim_one_cm", cm3);
                causeFoodExhaustion(exhaustion(GameKeys.SWIM_EXHAUSTION) * cm3 * 0.01f, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.SWIM);
            }
        } else if (eyeInWater) {
            if (cm3 > 0) {
                queueStat("minecraft:walk_under_water_one_cm", cm3);
                causeFoodExhaustion(exhaustion(GameKeys.SWIM_EXHAUSTION) * cm3 * 0.01f, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.WALK_UNDERWATER);
            }
        } else if (inWaterNow) {
            if (cmH > 0) {
                queueStat("minecraft:walk_on_water_one_cm", cmH);
                causeFoodExhaustion(exhaustion(GameKeys.SWIM_EXHAUSTION) * cmH * 0.01f, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.WALK_ON_WATER);
            }
        } else if (climbable != null) {
            if (dy > 0.0) queueStat("minecraft:climb_one_cm", (int) Math.round(dy * 100.0));   // 오르기: 위로만, 소모 없음
        } else if (onGround) {
            if (cmH > 0) {
                if (sprinting) {
                    queueStat("minecraft:sprint_one_cm", cmH);
                    causeFoodExhaustion(exhaustion(GameKeys.SPRINT_EXHAUSTION) * cmH * 0.01f, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.SPRINT);
                } else if (isCrouching(sneaking)) {
                    queueStat("minecraft:crouch_one_cm", cmH);
                    causeFoodExhaustion(exhaustion(GameKeys.WALK_EXHAUSTION) * cmH * 0.01f, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.CROUCH);
                } else {
                    queueStat("minecraft:walk_one_cm", cmH);
                    causeFoodExhaustion(exhaustion(GameKeys.WALK_EXHAUSTION) * cmH * 0.01f, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.WALK);
                }
            }
        } else if (player.isFallFlying()) {
            queueStat("minecraft:aviate_one_cm", cm3);
        } else if (cmH > 25) {
            queueStat("minecraft:fly_one_cm", cmH);
        }
    }

    /** Entity.isCrouching = 자세가 웅크림: 날고 있거나 겉날개·수영·기어가기 자세가 아닌 웅크림(서 있을 틈이 없어 눌린 경우 포함). */
    private boolean isCrouching(boolean sneaking) {
        if (player.isFallFlying() || player.isSwimPose()) return false;
        return sneaking && !abilities.flying || player.forcedCrouch;
    }

    /**
     * 바닐라 ServerPlayer.rideTick → checkRidingStatistics(aqv.q): 탈것을 타고 있으면 한 틱 사이 내 위치 변화(3차원)를
     * 탈것 종류의 통계로 올린다(수레·배·돼지·말류·스트라이더). 소유 region 스레드가 rideTick 전후 위치로 부른다.
     */
    public void checkRidingStatistics(double dx, double dy, double dz) {
        Rider v = player.vehicle();
        if (v == null || dx == 0.0 && dy == 0.0 && dz == 0.0) return;
        int cm = Math.round((float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 100.0f);
        String stat = v instanceof AbstractMinecart ? "minecraft:minecart_one_cm"
                : v instanceof Boat ? "minecraft:boat_one_cm"
                : v instanceof Pig ? "minecraft:pig_one_cm"
                : v instanceof AbstractHorse ? "minecraft:horse_one_cm"
                : v instanceof Strider ? "minecraft:strider_one_cm" : null;
        if (stat != null) player.awardStat(stat, cm);
    }

    /**
     * 바닐라 LivingEntity/Entity.checkFallDamage: 물에 닿으면 낙하 거리 초기화, 착지하면 블록별 fallOn 으로 피해 후 초기화,
     * 떨어지는 중이면 누적. 반환값은 줄 낙하 피해(없으면 0).
     */
    private float checkFallDamage(double dy, boolean onGround, boolean inWaterNow, String landingBlock, boolean sneaking) {
        if (inWaterNow) {
            inWater = true;
            fallDistance = 0.0f;
        }
        float damage = 0;
        if (onGround) {
            if (fallDistance > 0.0f) {
                landedFallDistance = fallDistance;   // 블록별 fallOn(경작지 밟기) 용 — 비행 가능해도 부른다
                landed = true;
                damage = fallOn(landingBlock, fallDistance, sneaking);
            }
            // 초기화는 피해를 준 뒤(onMove)
        } else if (dy < 0.0) {
            fallDistance -= (float) dy;
        }
        return damage;
    }

    private float landedFallDistance;

    /** 마지막 onMove 에서 내려앉으며 Block.fallOn 에 넘긴 낙하 거리(내려앉지 않았으면 0). */
    public synchronized float landedFallDistance() { return landedFallDistance; }

    /** 블록별 Block.fallOn → Player/LivingEntity.causeFallDamage. 비행 가능하면 피해 없음. */
    private float fallOn(String block, float distance, boolean sneaking) {
        float multiplier = fallMultiplier(block, sneaking);
        if (block != null && block.endsWith("_bed")) {   // BedBlock.fallOn: super.fallOn(거리 * 0.5F) — 배수가 아니라 거리를 반으로
            distance *= 0.5F;
            multiplier = 1.0F;
        }
        if (landingStalagmite && "minecraft:pointed_dripstone".equals(block)) {   // PointedDripstoneBlock.fallOn: 석순 끝은 거리 + 2, 배수 2
            distance += 2.0F;
            multiplier = 2.0F;
            fallDamageType = DamageType.byKey("stalagmite");
        }
        if (multiplier < 0) return 0;
        return fallDamage(distance, multiplier);
    }

    /** Player/ServerPlayer.causeFallDamage + LivingEntity.calculateFallDamage: 비행 가능이면 0, 충격 높이 규칙, 점프 강화로 안전 거리가 는다. */
    private float fallDamage(float distance, float multiplier) {
        if (abilities.mayfly && !Boolean.TRUE.equals(flyingFallDamage)) return 0;   // Paper: flyingFallDamage 가 참이면 비행 가능이어도 피해
        // Player.causeFallDamage: 충격 높이 규칙보다 먼저, 잘리지 않은 낙하 거리로(비행 가능이면 안 오른다)
        if (distance >= 2.0f) queueStat("minecraft:fall_one_cm", (int) Math.round((double) distance * 100.0));
        if (ignoreFallFromImpulse && impulsePos != null) {   // 충격 높이까지만 센다 — 그보다 위에 내려앉으면 충격 맥락을 곧바로 지운다
            distance = Math.min(distance, (float) (impulsePos[1] - impulseY()));
            if (distance <= 0.0F) resetCurrentImpulseContext();
            else tryResetCurrentImpulseContext();
        }
        if (!(distance > 0.0F)) return 0;
        // LivingEntity.calculateFallDamage: ceil((거리 − safe_fall_distance) × 배율 × fall_damage_multiplier) — 점프 강화는 safe_fall_distance 수정자
        double safe = fallAttribute(org.domi.furnace.server.attribute.Attribute.SAFE_FALL_DISTANCE, safeFallBase, safeFallExtra);
        double attrMult = fallAttribute(org.domi.furnace.server.attribute.Attribute.FALL_DAMAGE_MULTIPLIER, fallMultiplierBase, fallMultiplierExtra);
        float over = distance - (float) safe;   // 바닐라: float f = (float) safe_fall_distance; (distance − f) × …
        float dmg = (float) Math.ceil((double) (over * multiplier) * attrMult);
        if (dmg > 0) resetCurrentImpulseContext();
        return dmg;
    }

    /**
     * 탈것이 내려앉으며 승객인 플레이어에게 넘기는 낙하(Entity.causeFallDamage → ServerPlayer/Player/LivingEntity.causeFallDamage).
     * 피해를 주었으면 그 양, 아니면 0(소유 region 스레드).
     */
    public float causePassengerFallDamage(float distance, float multiplier, String damageKey) {
        float dmg;
        synchronized (this) { dmg = fallDamage(distance, multiplier); }
        flushStats();
        if (dmg > 0) hurt(DamageType.byKey(damageKey), dmg);
        return Math.max(dmg, 0);
    }

    /** -1 = causeFallDamage 를 부르지 않음(가루눈, 웅크리고 떨어진 슬라임 블록). */
    static float fallMultiplier(String block, boolean sneaking) {
        if (block == null) return 1.0f;
        if (block.equals("minecraft:hay_block") || block.equals("minecraft:honey_block")) return 0.2f;
        if (block.equals("minecraft:slime_block")) return sneaking ? -1 : 0.0f;
        if (block.equals("minecraft:powder_snow")) return -1;
        return 1.0f;
    }

    // ------------------------------------------------------------------ 틱

    /**
     * 매 틱(소유 region): 무적 틱 감소 → 물·사다리 상태 → 공허·보더·익사 → 사망 틱 → 평화 회복 → 허기 → 변경 전송.
     * 순서는 바닐라 ServerPlayer.tick + doTick(Player.tick → LivingEntity.baseTick → aiStep → FoodData.tick).
     */
    public void tick(Surroundings s) { tick(s, TickParts.FULL); }

    /**
     * 틱에서 돌 부분. 서버 틱은 {@link #FULL}, 플러그인이 틱 메서드를 직접 부른 덤 틱은 Paper 처럼 그 메서드의 몫만 돈다 —
     * {@code baseTick}(숨·허공·효과·죽음), {@code aiStep}(얼기·평화 회복), {@code doTick} 의 나머지(허기). tickCount 와 무적 시간은 덤 틱에서 줄지 않는다(Paper 의 doTick 도 안 줄인다).
     */
    public record TickParts(boolean clock, boolean base, boolean ai, boolean food) {
        public static final TickParts FULL = new TickParts(true, true, true, true);
        public static final TickParts BASE = new TickParts(false, true, false, false);
        public static final TickParts AI_STEP = new TickParts(false, false, true, false);
        public static final TickParts FOOD = new TickParts(false, false, false, true);
    }

    /** 바닐라 Player.hasClientLoaded: player_loaded 가 왔거나 60틱이 지났다. 거짓이면 이동·행동 패킷을 버리고 피해를 받지 않는다. */
    public boolean hasClientLoaded() { return clientLoaded || clientLoadedTimeoutTimer <= 0; }

    /** 바닐라 Player.setClientLoaded: 거짓이면 기다리는 시간도 다시 60틱. */
    public void clientLoaded(boolean loaded) {
        clientLoaded = loaded;
        if (!loaded) clientLoadedTimeoutTimer = CLIENT_LOAD_TIMEOUT_TICKS;
    }

    /** 바닐라 Player.tickClientLoadTimeout. */
    public synchronized boolean tickClientLoadTimeout() {
        if (clientLoaded || --clientLoadedTimeoutTimer > 0) return false;
        clientLoaded = true;
        return true;   // 시간 초과로 방금 켜졌다(PlayerClientLoadedWorldEvent)
    }

    /** 바닐라 broadcastAll(UPDATE_HAT). */
    public void broadcastHat() { env.broadcastAll(PlayerInfoUpdate.updateHat(player.uuid(), player.showsHat())); }

    /** Paper {@code ServerPlayer#tick} 머리의 두 시계(접속 완료 기다림·피격 무적). */
    public void tickTimers() {
        boolean timedOut;
        synchronized (this) {
            if (invulnerableTime > 0) invulnerableTime--;
            timedOut = tickClientLoadTimeout();
        }
        if (timedOut) env.gameEvents().clientLoadedWorld(player, true);
    }

    public void tick(Surroundings s, TickParts parts) {
        if (parts.clock()) player.combatTick();
        java.util.List<Runnable> after = new java.util.ArrayList<>(2);
        final boolean alive;
        boolean freezeHurt;
        java.util.List<MobEffectInstance> expiring = null;
        java.util.List<Packet> toSelf = new java.util.ArrayList<>(3);
        java.util.List<Packet> toTrackers = new java.util.ArrayList<>(2);
        // 인벤토리는 이 잠금 밖에서 읽는다(PlayerInventory.get 은 자체 잠금, ItemStack 은 불변). 가루눈 밖이어도 TicksFrozen 이 140 을 넘게
        // 읽혀 왔으면(바닐라 load 는 자르지 않는다) 40틱 피해 판정이 canFreeze 를 보므로 늘 검사한다.
        boolean freezeImmuneWear = wearsFreezeImmune();
        synchronized (this) {
            if (parts.clock()) {
                tickCount++;
                if (impulseGrace > 0) impulseGrace--;
                if (invulnerableTime > 0) invulnerableTime--;
                if (tickClientLoadTimeout()) after.add(() -> env.gameEvents().clientLoadedWorld(player, true));
            }
            alive = health > 0.0f;
            if (parts.base()) {
                wasUnderwater = s.chunkLoaded() && s.eyeInWater();
                if (s.chunkLoaded()) {
                    inWater = s.inWater() && gameMode != GameMode.SPECTATOR;
                    if (inWater) fallDistance = 0.0f;
                    if (s.climbable() != null && gameMode != GameMode.SPECTATOR && !abilities.flying) {
                        lastClimbable = s.climbable();
                        lastClimbablePos = new org.domi.furnace.server.block.Pos(
                                (int) Math.floor(player.x()), (int) Math.floor(player.y()), (int) Math.floor(player.z()));
                        fallDistance = 0.0f;   // travel → handleOnClimbable → resetFallDistance
                    }
                    if (s.stuckInBlock()) fallDistance = 0.0f;   // 거미줄·가루눈·달콤한 열매 덤불: makeStuckInBlock
                }
                if (abilities.flying && player.vehicle() == null) fallDistance = 0.0f;   // Player.aiStep 머리
                var voidRules = env.toggles(player.dimension());   // Paper Entity.checkBelowWorld: 켜져 있고 최소 높이 + 오프셋 아래면 LivingEntity.onBelowWorld(허공 피해량)
                if (voidRules.voidEnabled() && player.y() < s.minBuildHeight() + voidRules.voidOffset()
                        || !abilities.invulnerable && env.inNetherRoof(player.dimension(), player.y())) after.add(() -> hurt(DamageType.OUT_OF_WORLD, voidRules.voidAmount()));
                if (alive) {
                    // btn.aw: 질식 블록 속이면 in_wall 1, 아니면(플레이어만) 월드 보더 밖 피해 — 둘은 같은 틱에 겹치지 않는다
                    if (s.inWall() && gameMode != GameMode.SPECTATOR) {
                        after.add(() -> hurt(DamageType.IN_WALL, 1.0f));
                    } else {
                        float border = env.borderDamage(player, player.x(), player.y(), player.z());
                        if (border > 0) after.add(() -> hurt(DamageType.OUTSIDE_BORDER, border));
                    }
                    // 숨: MobEffectUtil.hasWaterBreathing(물숨쉬기·전도체의 힘) 이나 무적 능력이면 줄지 않고, 1.21.4 부터는 물속에서도 차오른다
                    if (s.chunkLoaded() && s.eyeInWater() && !s.eyeInBubbleColumn()) {
                        if (!abilities.invulnerable && !effects.containsKey(MobEffect.WATER_BREATHING) && !effects.containsKey(MobEffect.CONDUIT_POWER)) {
                            if (env.gameEvents().listensAirChange()) {   // 이벤트는 값 잠금 밖에서
                                int next = decreaseAirSupply(air);
                                after.add(() -> {
                                    changeAir(next);
                                    if (air() == -20) {
                                        changeAir(0);
                                        hurt(DamageType.DROWN, 2.0f);
                                    }
                                });
                            } else {
                                air = decreaseAirSupply(air);
                                if (air == -20) {
                                    air = 0;
                                    after.add(() -> hurt(DamageType.DROWN, 2.0f));
                                }
                            }
                        } else if (air < maxAir) {
                            refillAir(after);
                        }
                        // 바닐라 LivingEntity.baseTick(btn.aw 487~512): 눈이 물에 잠긴 승객은 탈것이 dismounts_underwater 면 내린다(숨 피해 뒤)
                        after.add(() -> {
                            Entity v = player.vehicleEntity();
                            if (v != null && v.dismountsUnderwaterEntry()) Entity.dismount(player, org.domi.furnace.api.event.entity.DismountReason.UNDERWATER);
                        });
                    } else if (air < maxAir) {
                        refillAir(after);
                    }
                }
            }
        }
        // 바닐라 순서: baseTick 의 피해(허공·질식·보더·익사) → 효과 → aiStep(평화 회복·냉각) → 허기. 피해를 회복 뒤로 미루면
        // 회복과 피해가 같은 틱에 겹쳐 체력이 그대로인 것처럼 보인다. 피해는 값 잠금 밖에서 준다.
        for (Runnable r : after) r.run();
        if (parts.base()) {
            synchronized (this) {
                if (hurtTime > 0) hurtTime--;
                if (alive) expiring = tickEffectsLocked(toSelf);
            }
            if (expiring != null) expireEffects(expiring, toSelf);   // 끝난 효과의 EntityPotionEffectEvent 는 잠금 밖에서
        }
        if (effectsExpired) {   // 끝난 효과마다 바닐라는 onEffectRemoved 에서 effects_changed — 잠금 밖에서 한 번
            effectsExpired = false;
            notifyEffectsChanged();
        }
        runPendingEffectHurts();
        synchronized (this) { freezeHurt = tickAiLocked(s, parts, freezeImmuneWear, toSelf, toTrackers); }
        if (freezeHurt) hurt(DamageType.byKey("freeze"), 1.0f);
        if (parts.food()) {
            synchronized (this) { if (health > 0.0f) food.tick(foodOwner); }
            applyPendingStarve();
        }
        if (parts.food() && s.chunkLoaded()) turtleHelmetTick(s.eyeInWater());   // Player.tick: 허기 틱 뒤
        final int epoch;
        int levelFrom = -1, levelTo = -1;
        synchronized (this) {
            collectChanges(toSelf, toTrackers);
            epoch = respawnEpoch;
            // 플러그인 PlayerLevelChangeEvent: CraftBukkit 처럼 틱마다 지난번 레벨과 비교(처음 틱은 기준만 잡는다)
            if (levelEventLast == -1) levelEventLast = xpLevel;
            if (levelEventLast != xpLevel) {
                levelFrom = levelEventLast;
                levelTo = xpLevel;
                levelEventLast = xpLevel;
            }
        }
        if (levelFrom != levelTo) env.gameEvents().playerLevelChange(player, levelFrom, levelTo);
        // 모은 뒤 리스폰이 끼면(연결 스레드) 낡은 체력 0 등이 Respawn 패킷 뒤에 가서 클라가 죽은 채로 남는다 — 쓰는 순간 세대를 비교해 버린다
        for (Packet p : toSelf) player.send(p, () -> respawnEpoch == epoch);
        for (Packet p : toTrackers) env.broadcastToTrackers(player.entityId(), p);
    }

    /**
     * LivingEntity.aiStep 의 "freezing" 구간(btn.m_ 오프셋 678~807): 죽어 가지 않으면 가루눈 속이고 얼 수 있을 때 +1(최대 140), 아니면 −2(최소 0).
     * 얼음 속도 수정자(removeFrost → tryAddFrost)는 발밑(0.2 아래)이 공기가 아니고 얼음 틱이 있을 때 −0.05 × 언 비율. 40틱마다 완전히 얼었으면 freeze 1.
     */
    /** 냉각 피해(freeze 1)를 줄 틱이면 참 — 호출자가 효과 피해 뒤에 입힌다. */
    private boolean tickFreezingLocked(Surroundings s, boolean freezeImmuneWear) {
        boolean canFreeze = gameMode != GameMode.SPECTATOR && !freezeImmuneWear;   // LivingEntity.canFreeze(플레이어 종류는 면역 태그에 없다)
        if (health > 0.0f && !freezeLocked) {   // Paper: 잠근 언 틱
            if (s.inPowderSnow() && canFreeze) ticksFrozen = Math.min(Entity.TICKS_REQUIRED_TO_FREEZE, ticksFrozen + 1);
            else ticksFrozen = Math.max(0, ticksFrozen - 2);
        }
        if (s.groundNotAir() && ticksFrozen > 0) {
            float f = -0.05F * ((float) Math.min(ticksFrozen, Entity.TICKS_REQUIRED_TO_FREEZE) / (float) Entity.TICKS_REQUIRED_TO_FREEZE);
            frostModifier = new org.domi.furnace.server.attribute.AttributeModifier(LivingEntity.POWDER_SNOW_SPEED_MODIFIER, f,
                    org.domi.furnace.server.attribute.AttributeModifier.ADD_VALUE);
        } else {
            frostModifier = null;
        }
        return tickCount % 40 == 0 && ticksFrozen >= Entity.TICKS_REQUIRED_TO_FREEZE && canFreeze;
    }

    /** LivingEntity.canFreeze 의 방어구 항: 머리·몸통·다리·발에 #freeze_immune_wearables(가죽)를 하나라도 입었다. */
    private boolean wearsFreezeImmune() {
        for (EquipmentSlot slot : LivingEntity.FREEZE_ARMOR_SLOTS) {
            if (org.domi.furnace.server.item.ItemTags.is(player.equipment(slot), "minecraft:freeze_immune_wearables")) return true;
        }
        return false;
    }

    /** 얼음 틱(DATA_TICKS_FROZEN). */
    public synchronized int ticksFrozen() { return ticksFrozen; }

    /** 바닐라 setTicksFrozen(플러그인). */
    public synchronized void setTicksFrozen(int ticks) { ticksFrozen = ticks; }

    /** 바닐라 tickCount 를 그대로 넣는다(플러그인 setTicksLived). */
    public synchronized void setTickCount(int ticks) { tickCount = ticks; }

    // Paper 가 엔티티에 더한 값(NBT Paper.FreezeLock·Bukkit.invisible·Bukkit.persist)과 바닐라 HasVisualFire — 플레이어 쪽
    private boolean freezeLocked, visualFire, persistentInvisibility, persist = true;

    /** Paper Entity#getOrigin: 월드에 처음 들어간 자리(접속 때, 이미 있으면 그대로. 부활하면 새 자리). */
    private double[] spawnOrigin;
    private java.util.UUID spawnOriginWorld;

    public synchronized double[] spawnOrigin() { return spawnOrigin == null ? null : spawnOrigin.clone(); }

    public synchronized java.util.UUID spawnOriginWorld() { return spawnOriginWorld; }

    public synchronized void markSpawnOrigin(double x, double y, double z, String dimension) {
        if (spawnOrigin == null) setSpawnOrigin(x, y, z, dimension);
    }

    public synchronized void setSpawnOrigin(double x, double y, double z, String dimension) {
        spawnOrigin = new double[] {x, y, z};
        spawnOriginWorld = OriginWorld.uid(dimension);
    }

    // Paper LivingEntity 값(플레이어): 최대 공기(Bukkit.MaxAirSupply)·무적 시간·방패 지연·줍기 깃발(ServerPlayer 는 true)
    private int maxAir = MAX_AIR, invulnerableDuration = 20, shieldBlockingDelay = -1;
    private boolean pickUpLoot = true;
    private int frictionState;   // Paper.FrictionState(0 NOT_SET, 1 FALSE, 2 TRUE)

    public synchronized int frictionState() { return frictionState; }

    public synchronized void setFrictionState(int v) { frictionState = v; }

    public synchronized int maxAir() { return maxAir; }

    public synchronized void setMaxAir(int v) { maxAir = v; }

    public synchronized void setAir(int v) { air = v; }

    /** increaseAirSupply(+4). 이벤트를 듣는 쪽이 있으면 값 잠금 밖({@code after})에서 바꾼다. */
    private void refillAir(java.util.List<Runnable> after) {
        int next = Math.min(air + 4, maxAir);
        if (env.gameEvents().listensAirChange()) after.add(() -> changeAir(next));
        else air = next;
    }

    /** Paper Entity.setAirSupply: EntityAirChangeEvent 를 거쳐 바꾼다(주인 스레드, 값 잠금 밖). 취소면 지금 값을 다시 보낸다. */
    public void changeAir(int v) {
        int amount = player == null || player.isDetached() ? v : env().gameEvents().entityAirChange(player, v);
        synchronized (this) {
            if (amount != org.domi.furnace.server.plugin.GameEvents.AIR_CANCELLED) air = amount;
            else if (air != v) lastDataAir = Integer.MIN_VALUE;
        }
    }

    /** 엔티티 NBT "Invulnerable"(바닐라 Entity.invulnerable) — 플러그인 setInvulnerable. */

    public synchronized boolean invulnerableFlag() { return invulnerableFlag; }

    private volatile boolean silent, noGravity, customNameVisible;

    public boolean silent() { return silent; }

    public void setSilent(boolean v) { silent = v; }

    public boolean noGravity() { return noGravity; }

    public void setNoGravity(boolean v) { noGravity = v; }

    public boolean customNameVisible() { return customNameVisible; }

    public void setCustomNameVisible(boolean v) { customNameVisible = v; }

    public synchronized void setScore(int v) { score = v; }

    public synchronized void setInvulnerableFlag(boolean v) { invulnerableFlag = v; }

    public synchronized int invulnerableTime() { return invulnerableTime; }

    public synchronized void setInvulnerableTime(int v) { invulnerableTime = v; }

    public synchronized int invulnerableDuration() { return invulnerableDuration; }

    public synchronized void setInvulnerableDuration(int v) { invulnerableDuration = v; }

    public synchronized float lastHurt() { return lastHurt; }

    public synchronized void setLastHurt(float v) { lastHurt = v; }

    public synchronized int shieldBlockingDelay() {   // 플러그인이 정하지 않았으면 그 월드의 misc.shield-blocking-delay
        return shieldBlockingDelay >= 0 ? shieldBlockingDelay : env.game(player.dimension()).i(GameKeys.SHIELD_BLOCKING_DELAY);
    }

    public synchronized void setShieldBlockingDelay(int v) { shieldBlockingDelay = v; }

    public synchronized boolean pickUpLoot() { return pickUpLoot; }

    public synchronized void setPickUpLoot(boolean v) { pickUpLoot = v; }

    public synchronized boolean freezeLocked() { return freezeLocked; }

    public synchronized void setFreezeLocked(boolean v) { freezeLocked = v; }

    public synchronized boolean visualFire() { return visualFire; }

    public synchronized void setVisualFire(boolean v) { visualFire = v; }

    public synchronized boolean persistentInvisibility() { return persistentInvisibility; }

    public synchronized void setPersistentInvisibility(boolean v) { persistentInvisibility = v; }

    public synchronized boolean persist() { return persist; }

    public synchronized void setPersist(boolean v) { persist = v; }

    /** 지금 이동 속도에 달아야 할 얼음 수정자(없으면 null). */
    public org.domi.furnace.server.attribute.AttributeModifier frostModifier() { return frostModifier; }

    /** Entity.baseTick: 불이 붙어 있는 동안 얼음 틱이 있으면 0 으로 녹인다. 녹였으면 참(호출자가 레벨 이벤트 1009 를 낸다). */
    public synchronized boolean thawByFire() {
        if (ticksFrozen <= 0 || freezeLocked) return false;
        ticksFrozen = 0;
        return true;
    }

    /** 엔티티 데이터(체력·공기) 동기화, 그다음 바닐라 doTick 끝: 체력·허기·포화 0 여부가 바뀌면 SetHealth, 총 경험치가 바뀌면 SetExperience. */
    private void collectChanges(java.util.List<Packet> toSelf, java.util.List<Packet> toTrackers) {
        // 바닐라 틱 순서: 엔티티 데이터(레벨 틱의 엔티티 추적) → 체력·경험치(플레이어 doTick)
        java.util.List<SetEntityData.Item> data = new java.util.ArrayList<>(2);
        if (air != lastDataAir) {
            lastDataAir = air;
            data.add(new SetEntityData.Item(SetEntityData.AIR_SUPPLY, SetEntityData.SERIALIZER_INT, air));
        }
        if (health != lastDataHealth) {
            lastDataHealth = health;
            data.add(new SetEntityData.Item(SetEntityData.HEALTH, SetEntityData.SERIALIZER_FLOAT, health));
        }
        if (absorption != lastDataAbsorption) {
            lastDataAbsorption = absorption;
            data.add(new SetEntityData.Item(SetEntityData.PLAYER_ABSORPTION, SetEntityData.SERIALIZER_FLOAT, absorption));
        }
        if (!data.isEmpty()) {
            SetEntityData pkt = new SetEntityData(player.entityId(), java.util.List.copyOf(data));
            toSelf.add(pkt);
            toTrackers.add(pkt);
        }
        boolean saturationZero = food.saturationLevel() == 0.0f;
        if (health != lastSentHealth || lastSentFood != food.foodLevel() || saturationZero != lastFoodSaturationZero) {
            toSelf.add(new SetHealth(health, food.foodLevel(), food.saturationLevel()));
            lastSentHealth = health;
            lastSentFood = food.foodLevel();
            lastFoodSaturationZero = saturationZero;
        }
        var board = player.scoreboard();
        if (board != null) {
            if (health + absorption != lastRecordedHealthAndAbsorption) {
                lastRecordedHealthAndAbsorption = health + absorption;
                board.updateForCriteria(player, org.domi.furnace.server.scores.ObjectiveCriteria.HEALTH, (int) Math.ceil(lastRecordedHealthAndAbsorption));
            }
            if (food.foodLevel() != lastRecordedFoodLevel) {
                lastRecordedFoodLevel = food.foodLevel();
                board.updateForCriteria(player, org.domi.furnace.server.scores.ObjectiveCriteria.FOOD, lastRecordedFoodLevel);
            }
            if (air != lastRecordedAirLevel) {
                lastRecordedAirLevel = air;
                board.updateForCriteria(player, org.domi.furnace.server.scores.ObjectiveCriteria.AIR, air);
            }
            int armor = (int) player.armorValue();   // 바닐라 getArmorValue = Mth.floor(속성값)
            if (armor != lastRecordedArmor) {
                lastRecordedArmor = armor;
                board.updateForCriteria(player, org.domi.furnace.server.scores.ObjectiveCriteria.ARMOR, armor);
            }
            if (xpTotal != lastRecordedExperience) {
                lastRecordedExperience = xpTotal;
                board.updateForCriteria(player, org.domi.furnace.server.scores.ObjectiveCriteria.EXPERIENCE, xpTotal);
            }
            if (xpLevel != lastRecordedLevel) {
                lastRecordedLevel = xpLevel;
                board.updateForCriteria(player, org.domi.furnace.server.scores.ObjectiveCriteria.LEVEL, xpLevel);
            }
        }
        if (xpTotal != lastSentExp) {
            lastSentExp = xpTotal;
            toSelf.add(new SetExperience(xpProgress, xpLevel, xpTotal));
        }
    }

    private final FoodData.Owner foodOwner = new FoodData.Owner() {
        public Difficulty difficulty() { return env.difficulty(player.dimension()); }
        public boolean naturalRegeneration() { return env.gameRule(player.dimension(), "naturalRegeneration"); }
        public boolean isHurt() { return health > 0.0f && health < maxHealthLocked(); }
        public float health() { return health; }
        public void heal(float amount) { PlayerVitals.this.heal(amount); }
        public void heal(float amount, boolean fastRegen) { PlayerVitals.this.heal(amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.SATIATED, fastRegen); }
        // 틱 잠금 밖에서 피해를 줘야 사망 처리(패킷·메시지)가 잠금을 오래 쥐지 않는다 — 그래도 순서는 같은 틱 안이다.
        public void starve() { pendingStarve = true; }
        public int foodLevelChange(int newLevel) { return env.gameEvents().foodLevelChange(player, newLevel, null); }
        public void exhaustRegen(float amount) { causeFoodExhaustion(amount, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.REGEN); }
        public float regenExhaustion() { return exhaustion(GameKeys.REGEN_EXHAUSTION); }
    };
    private boolean pendingStarve;

    /** 굶주림 피해는 FoodData.tick 안에서 정해지고 잠금 밖에서 적용된다. */
    private void applyPendingStarve() {
        boolean s;
        synchronized (this) {
            s = pendingStarve;
            pendingStarve = false;
        }
        if (s) hurt(DamageType.STARVE, 1.0f);
    }

    // ------------------------------------------------------------------ 경험치

    public synchronized int xpLevel() { return xpLevel; }

    public synchronized int xpTotal() { return xpTotal; }

    public synchronized float xpProgress() { return xpProgress; }

    public synchronized int score() { return score; }

    /** 플러그인의 NMS 필드 대입({@code Player.experienceLevel}·{@code totalExperience}·{@code experienceProgress}): 필드만 바꾼다(바닐라 필드 대입과 같다 — 총량이 달라지면 다음 틱에 알린다). */
    public synchronized void setXpLevelRaw(int v) { xpLevel = v; }

    public synchronized void setXpTotalRaw(int v) { xpTotal = v; }

    public synchronized void setXpProgressRaw(float v) { xpProgress = v; }

    /** 바닐라 Player.getXpNeededForNextLevel. */
    public synchronized int xpNeededForNextLevel() { return xpNeeded(xpLevel); }

    static int xpNeeded(int level) {
        if (level >= 30) return 112 + (level - 30) * 9;
        return level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
    }

    /** 바닐라 Player.lastLevelUpTime: 마지막 레벨업 소리의 tickCount. */
    private int lastLevelUpTime;
    /** 잠금 밖에서 낼 레벨업 소리의 크기(없으면 0). */
    private float pendingLevelUpVolume;

    public synchronized int lastLevelUpTime() { return lastLevelUpTime; }

    public synchronized void setLastLevelUpTime(int v) { lastLevelUpTime = v; }

    /** 바닐라 Player.giveExperiencePoints. */
    public void giveExperiencePoints(int amount) {
        giveExperiencePointsLocked(amount);
        playPendingLevelUp();
    }

    private synchronized void giveExperiencePointsLocked(int amount) {
        score += amount;
        xpProgress += (float) amount / (float) xpNeeded(xpLevel);
        xpTotal = Math.clamp((long) xpTotal + amount, 0, Integer.MAX_VALUE);
        while (xpProgress < 0.0f) {
            float f = xpProgress * (float) xpNeeded(xpLevel);
            if (xpLevel > 0) {
                giveLevelsLocked(-1);
                xpProgress = 1.0f + f / (float) xpNeeded(xpLevel);
            } else {
                giveLevelsLocked(-1);
                xpProgress = 0.0f;
            }
        }
        while (xpProgress >= 1.0f) {
            xpProgress = (xpProgress - 1.0f) * (float) xpNeeded(xpLevel);
            giveLevelsLocked(1);
            xpProgress = xpProgress / (float) xpNeeded(xpLevel);
        }
        lastSentExp = -1;   // 바닐라 ServerPlayer.giveExperiencePoints: Player 몸통 뒤 lastSentExp = -1
    }

    /** Paper setExp: 진행도만 바꾸고 다음 틱에 경험치 패킷을 다시 보낸다(lastSentExp = -1). */
    public synchronized void setXpProgress(float progress) {
        xpProgress = progress;
        lastSentExp = -1;
    }

    /** Paper setTotalExperience: 총 경험치 필드만(레벨·진행도는 그대로). */
    public synchronized void setXpTotal(int total) { xpTotal = total; }

    /** Paper setExperienceLevelAndProgress: 레벨과 진행도를 함께, 다시 보낸다. */
    public synchronized void setXpLevelAndProgress(int level, float progressPoints) {
        xpLevel = level;
        xpProgress = progressPoints / (float) xpNeeded(xpLevel);
        lastSentExp = -1;
    }

    /** 바닐라 ServerPlayer.giveExperienceLevels(Player.giveExperienceLevels + lastSentExp = -1). */
    public void giveExperienceLevels(int levels) {
        synchronized (this) {
            giveLevelsLocked(levels);
            lastSentExp = -1;
        }
        playPendingLevelUp();
    }

    /** 바닐라 Player.hurtDir: 마지막 피격 방향(도). 바깥 읽기·쓰기는 필드 대입과 같다. */
    private volatile float hurtDir;

    public float hurtDir() { return hurtDir; }

    public void setHurtDir(float v) { hurtDir = v; }

    /** 바닐라 Player.ignoreFallDamageFromCurrentImpulse·currentImpulseContextResetGraceTime 의 필드 대입(값만). */
    public synchronized void setIgnoreFallFromImpulseRaw(boolean v) { ignoreFallFromImpulse = v; }

    public synchronized int impulseGrace() { return impulseGrace; }

    public synchronized void setImpulseGraceRaw(int v) { impulseGrace = v; }

    private void giveLevelsLocked(int levels) {
        xpLevel = Math.clamp((long) xpLevel + levels, Integer.MIN_VALUE, Integer.MAX_VALUE);   // IntMath.saturatedAdd
        if (xpLevel < 0) {
            xpLevel = 0;
            xpProgress = 0.0f;
            xpTotal = 0;
        }
        if (levels > 0 && xpLevel % 5 == 0 && (float) lastLevelUpTime < (float) tickCount - 100.0F) {
            pendingLevelUpVolume = (xpLevel > 30 ? 1.0F : (float) xpLevel / 30.0F) * 0.75F;
            lastLevelUpTime = tickCount;
        }
    }

    /** 레벨업 소리(바닐라 {@code level.playSound(null, 자리, PLAYER_LEVELUP, PLAYERS, f * 0.75, 1)} — 본인도 듣는다). 패킷은 잠금 밖에서 낸다. */
    private void playPendingLevelUp() {
        float volume;
        synchronized (this) {
            volume = pendingLevelUpVolume;
            pendingLevelUpVolume = 0.0F;
        }
        if (volume <= 0.0F) return;
        player.runOnOwnerOrNow(() -> {
            var level = player.currentLevel;
            if (level != null) level.playSound(null, player.x(), player.y(), player.z(), "entity.player.levelup", "players", volume, 1.0F);
        });
    }

    public synchronized int enchantmentSeed() { return xpSeed; }

    /** Paper setEnchantmentSeed: 필드만(다음 마법 부여대 열 때 쓰인다). */
    public synchronized void setEnchantmentSeed(int seed) { xpSeed = seed; }

    /** 바닐라 Player.onEnchantmentPerformed: 레벨을 깎고(0 미만이면 0) 새 마법 부여 시드. */
    public synchronized void onEnchantmentPerformed(int levels) {
        xpLevel -= levels;
        if (xpLevel < 0) {
            xpLevel = 0;
            xpProgress = 0.0f;
            xpTotal = 0;
        }
        xpSeed = java.util.concurrent.ThreadLocalRandom.current().nextInt();
        lastSentExp = -1;
    }

    /** 바닐라 ServerPlayer.resetSentInfo: lastSentHealth = -1.0E8f, lastSentExp = -1 (다음 틱에 체력·경험치 패킷을 다시 보낸다). */
    public synchronized void resetSentInfoVanilla() {
        lastSentHealth = -1.0e8f;
        lastSentExp = -1;
    }

    /** 바닐라 ServerPlayer.setExperienceLevels. */
    public synchronized void setExperienceLevels(int level) {
        xpLevel = level;
        lastSentExp = -1;
    }

    /** 바닐라 ServerPlayer.setExperiencePoints 그대로(거부 없음): 진행도 = clamp(points/필요량, 0, (필요량-1)/필요량), lastSentExp = -1. */
    public synchronized void setExperiencePointsClamped(int points) {
        float needed = (float) xpNeeded(xpLevel);
        float max = (needed - 1.0f) / needed;
        xpProgress = Math.clamp((float) points / needed, 0.0f, max);
        lastSentExp = -1;
    }

    /** 바닐라 ServerPlayer.setExperiencePoints(진행도만): 다음 레벨 필요량 이상이면 false(명령이 거부). */
    public synchronized boolean setExperiencePoints(int points) {
        float needed = (float) xpNeeded(xpLevel);
        if (points >= needed) return false;
        float max = (needed - 1.0f) / needed;
        xpProgress = Math.clamp((float) points / needed, 0.0f, max);
        lastSentExp = -1;
        return true;
    }

    // ------------------------------------------------------------------ 스폰·리스폰

    /** 저장된 리스폰 지점. */
    public record SavedRespawn(String dimension, int x, int y, int z, float yaw, float pitch, boolean forced) {}

    /**
     * 플레이어 NBT 의 respawn(1.21.9: dimension·pos·yaw·pitch·forced). 없으면 옛 키 SpawnX…(Furnace 1.21.8 빌드가 옛 키로 쓴 파일은
     * 변환을 지나 남아 있다). 둘 다 없으면 null.
     */
    public static SavedRespawn savedRespawn(NbtCompound tag) {
        if (tag.tags().get("respawn") instanceof NbtCompound r && r.tags().get("pos") instanceof int[] pos && pos.length == 3) {
            String dimension = r.tags().get("dimension") instanceof String d ? d : "minecraft:overworld";
            return new SavedRespawn(dimension, pos[0], pos[1], pos[2], r.getFloat("yaw"), r.getFloat("pitch"), r.getBoolean("forced"));
        }
        if (!(tag.containsNumber("SpawnX") && tag.containsNumber("SpawnY") && tag.containsNumber("SpawnZ"))) return null;
        String dimension = tag.tags().get("SpawnDimension") instanceof String d ? d : "minecraft:overworld";
        return new SavedRespawn(dimension, tag.getIntOr0("SpawnX"), tag.getIntOr0("SpawnY"), tag.getIntOr0("SpawnZ"),
                tag.getFloat("SpawnAngle"), 0.0f, tag.getBoolean("SpawnForced"));
    }

    /** 리스폰 지점을 이벤트 없이 바로 쓴다(저장 불러오기·이벤트 결과 적용). pos 가 null 이면 지운다. */
    public synchronized void setRespawnPosition(String dimension, int[] pos, float angle, boolean forced) {
        setRespawnPosition(dimension, pos, angle, 0.0f, forced);
    }

    public synchronized void setRespawnPosition(String dimension, int[] pos, float angle, float pitch, boolean forced) {
        if (pos == null) {
            respawnPitch = 0f;
            respawnPos = null;
            respawnDimension = "minecraft:overworld";
            respawnAngle = 0f;
            respawnForced = false;
            return;
        }
        respawnPos = pos.clone();
        respawnDimension = dimension;
        respawnAngle = angle;
        respawnPitch = pitch;
        respawnForced = forced;
    }

    /**
     * Paper ServerPlayer.setRespawnPosition(dim, pos, angle, forced, sendMessage, cause): 같은 차원·같은 칸이 아니고 sendMessage 면 알림
     * ("block.minecraft.set_spawn"). 플러그인 PlayerSpawnChangeEvent → PlayerSetSpawnEvent 가 값을 바꾸거나 취소할 수 있다(취소면 false).
     * pos 가 null 이면 지운다(오버월드·0·강제 아님). 알림은 값을 바꾸기 전에 보낸다(Paper 순서).
     */
    public boolean setRespawnPosition(String dimension, int[] pos, float angle, boolean forced, boolean sendMessage,
                                      org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause cause) {
        return setRespawnPosition(dimension, pos, angle, 0.0f, forced, sendMessage, cause);
    }

    /** 위와 같되 pitch 까지(침대·/spawnpoint). 플러그인 이벤트는 yaw 만 바꿀 수 있고 pitch 는 요청한 값이 남는다. */
    public boolean setRespawnPosition(String dimension, int[] pos, float angle, float pitch, boolean forced, boolean sendMessage,
                                      org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause cause) {
        boolean notify;
        synchronized (this) {
            notify = pos != null && sendMessage && !(java.util.Arrays.equals(pos, respawnPos) && dimension.equals(respawnDimension));
        }
        var in = new org.domi.furnace.server.plugin.GameEvents.SpawnChange(pos == null ? null : dimension, pos, angle, forced, notify,
                notify ? Text.translatable("block.minecraft.set_spawn") : null);
        var out = player == null ? in : env().gameEvents().playerSetSpawn(player, cause, in);
        if (out == null) return false;
        if (out.pos() != null && out.notifyPlayer() && out.notification() != null && player != null) player.sendSystemMessage(out.notification(), false);
        setRespawnPosition(out.dimension(), out.pos(), out.angle(), pitch, out.forced());
        return true;
    }

    public synchronized int[] respawnPos() { return respawnPos == null ? null : respawnPos.clone(); }

    public synchronized float respawnAngle() { return respawnAngle; }

    public synchronized float respawnPitch() { return respawnPitch; }

    public synchronized boolean respawnForced() { return respawnForced; }

    /** 리스폰 지점의 차원(SpawnDimension). */
    public synchronized String respawnDimension() { return respawnDimension; }

    /** 능력의 무적(크리에이티브·관전) — 지옥문 대기 시간이 creative delay 가 된다. */
    public synchronized boolean invulnerableAbility() { return abilities.invulnerable; }

    /** ServerPlayer.changeDimension 끝: lastSentExp = -1, lastSentHealth = -1, lastSentFood = -1 — 다음 틱에 체력·경험치를 다시 보낸다. */
    public synchronized void resetSentInfo() {
        lastSentExp = -1;
        lastSentHealth = -1.0F;
        lastSentFood = -1;
    }

    public synchronized String lastDeathDimension() { return lastDeathDimension; }

    public synchronized int[] lastDeathPos() { return lastDeathPos == null ? null : lastDeathPos.clone(); }

    /** Paper setLastDeathLocation: dimension 이 null 이면 지운다. */
    public synchronized void setLastDeath(String dimension, int[] pos) {
        lastDeathDimension = dimension == null ? null : dimension;
        lastDeathPos = dimension == null ? null : pos.clone();
    }

    /**
     * Paper ServerPlayer.reset 이 이 객체에서 바꾸는 것: 체력·허기·공기·낙하·전투 기록과 경험치. 효과·불·쓰던 아이템·화살·속도는 {@link Player#resetForPlugin}.
     * 경험치를 그대로 두었으면(keepLevel) 참.
     */
    public synchronized boolean resetState() {
        skipDropExperience = false;
        boolean keepXp = keepLevelOnRespawn;   // Paper 는 keepLevel 만 본다(관전자는 죽을 때 keepLevel=true 로 미리 채워진다)
        keepLevelOnRespawn = false;
        health = maxHealthLocked();
        food = new FoodData();
        air = maxAir;
        fallDistance = 0;
        deathTime = 0;
        combat = newCombat();
        lastSentExp = -1;
        if (keepXp) {
            // keepLevel 이면 지금 레벨·총량을 new* 에 옮겨 둔다(다음 저장 "bukkit" 값도 같다). new* 는 지우지 않는다.
            newTotalExp = xpTotal;
            newLevel = xpLevel;
            return true;
        }
        // 레벨·총량은 PlayerDeathEvent 의 newLevel·newTotalExp(기본 0), 진행도 0, 그 뒤 newExp 만큼 더한다.
        xpLevel = Math.max(0, newLevel);
        xpTotal = Math.max(0, newTotalExp);
        xpProgress = 0;
        if (newExp != 0) giveExperiencePoints(newExp);
        return false;
    }

    /**
     * 바닐라 PlayerList.respawn 의 새 ServerPlayer + copyFrom(keepEverything=false): 체력·허기·공기·낙하·전투 기록 초기화,
     * 사망 때 정한 경험치 유지(keepInventory 게임룰 또는 PlayerDeathEvent.keepLevel)이거나 관전자였으면 경험치·점수 유지,
     * 게임 모드·스폰 지점·마지막 사망 위치·경험치 씨앗은 유지.
     */
    public synchronized void respawn() {
        respawnEpoch++;
        if (!resetState()) score = 0;
        // death 기록은 지우지 않는다: 주인 스레드로 밀린 entity_die·구슬 작업이 리스폰 뒤에 돌 수 있다. 다음 사망이 새 기록으로 덮는다.
        // 효과는 부르는 쪽이 먼저 removeAllEffects(DEATH) 로 지운다(Paper reset — 플러그인이 취소한 효과는 남는다)
        health = (float) org.domi.furnace.server.attribute.Attribute.MAX_HEALTH.sanitize(maxHealthBase);   // Paper reset: 최대 체력(기본값)까지
        absorption = 0;
        ticksFrozen = 0;
        frostModifier = null;
        invulnerableTime = 0;
        hurtTime = 0;
        hurtDuration = 0;
        lastHurt = 0;
        lastDamage = new LastDamage(null, 0L);
        clientLoaded(false);
        player.clearHurtRecords();
        player.runOnOwner(player::clearUserModifiersForRespawn);   // 바닐라 restoreFrom: 기본값만 옮기고 수정자는 사라진다
        inWater = false;
        lastClimbable = null;
        lastClimbablePos = null;
        removedAfterDeath = false;
        abilities.flying = false;
        abilities.flyingSpeed = 0.05f;
        abilities.walkingSpeed = 0.1f;
        abilities.applyGameMode(gameMode);
        lastSentHealth = -1.0e8f;
        lastSentFood = -99999999;
        lastFoodSaturationZero = true;
        lastDataHealth = 1.0f;
        lastDataAir = MAX_AIR;
        lastDataAbsorption = 0.0f;
    }

    /** 리스폰 세대: respawn() 마다 올라간다. tick 이 모은 패킷이 리스폰을 넘어 낡은 채로 나가는 걸 막는 데 쓴다. */
    private volatile int respawnEpoch;

    /** 접속 때 바로 보낼 체력·허기·경험치·엔티티 데이터(바닐라는 첫 doTick 에서 같은 값을 보낸다 — 이후 틱은 바뀔 때만). */
    public synchronized java.util.List<Packet> joinPackets() {
        java.util.List<Packet> out = new java.util.ArrayList<>(3);
        collectChanges(out, new java.util.ArrayList<>());
        return out;
    }

    /** 저장용 NBT(이 객체가 다루는 키만). 스냅샷 시점의 값이라 IO 풀에서 써도 안전하다. */
    public synchronized NbtCompound saveData() {
        NbtCompound tag = new NbtCompound();
        save(tag);
        tag.putCompound("warden_spawn_tracker", wardenSpawnTracker.save());
        return tag;
    }

    /** 리스폰·접속 직후 클라이언트에 맞출 경험치 패킷. */
    public synchronized SetExperience experiencePacket() { return new SetExperience(xpProgress, xpLevel, xpTotal); }

    // ------------------------------------------------------------------ 상태 효과(LivingEntity.activeEffects)

    private final MobEffect.Host effectHost = new MobEffect.Host() {
        @Override public boolean effectTickAllowed(MobEffect effect, int amplifier) { return env.gameEvents().effectTick(player, effect.name(), amplifier); }

        public float health() { return health; }

        public float maxHealth() { return maxHealthLocked(); }

        public void heal(float amount) { PlayerVitals.this.heal(amount); }

        public void heal(float amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason) { PlayerVitals.this.heal(amount, reason, false); }

        public boolean hurtBy(String key, float amount) {
            pendingEffectHurts.add(new Object[]{key, amount});   // 잠금 안에서는 피해 처리(사망 패킷)를 미룬다
            return true;
        }

        public boolean isPlayer() { return true; }

        public void causeFoodExhaustion(float amount) { PlayerVitals.this.causeFoodExhaustion(amount, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.HUNGER_EFFECT); }

        public void eat(int nutrition, float saturationModifier) { PlayerVitals.this.eat(nutrition, saturationModifier); }

        public float absorption() { return absorption; }

        public void setAbsorption(float amount) { setAbsorptionLocked(amount); }
    };

    /** 효과 대상(마시기·비콘 등이 즉시 효과를 쓸 때). */
    public MobEffect.Host effectHost() { return effectHost; }

    public synchronized boolean hasEffect(MobEffect e) { return effects.containsKey(e); }

    public synchronized boolean hasAnyEffect() { return !effects.isEmpty(); }

    public synchronized MobEffectInstance getEffect(MobEffect e) {
        MobEffectInstance i = effects.get(e);
        return i == null ? null : i.deepCopy();
    }

    public synchronized java.util.List<MobEffectInstance> activeEffects() {
        java.util.List<MobEffectInstance> out = new java.util.ArrayList<>();
        for (MobEffectInstance e : effects.values()) out.add(e.deepCopy());
        return out;
    }

    /** 접속 직후 자기 효과를 클라이언트에 맞추는 패킷(PlayerList.placeNewPlayer). */
    public synchronized java.util.List<Packet> effectPackets() {
        java.util.List<Packet> out = new java.util.ArrayList<>();
        for (MobEffectInstance e : effects.values()) out.add(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(player.entityId(), e, false));
        return out;
    }

    /** 바닐라 updateSynchronizedMobEffectParticles 의 입자 목록(효과가 없으면 빈 목록). */
    public synchronized java.util.List<org.domi.furnace.server.net.protocol.play.ParticleOptions> effectParticles() {
        return MobEffectInstance.visibleParticles(effects.values());
    }

    /** 모든 효과가 환경 효과인가. 효과가 없으면 null — 바닐라 removeEffectParticles 는 환경 표시를 그대로 둔다. */
    public synchronized Boolean effectsAmbient() { return effects.isEmpty() ? null : MobEffectInstance.allAmbient(effects.values()); }

    /** 바닐라 addEffect: 새로 걸면 패킷 + 시작 효과, 이미 있으면 update(더 센 쪽). 바뀌었으면 true. 원인 UNKNOWN(Paper). */
    public boolean addEffect(MobEffectInstance incoming) { return addEffect(incoming, null, Cause.UNKNOWN); }

    public boolean addEffect(MobEffectInstance incoming, Cause cause) { return addEffect(incoming, null, cause); }

    /** 바닐라 addEffect(effect, source): source(효과를 준 엔티티, 이미 떠 둔 사본)를 effects_changed 트리거에 넘긴다. */
    public boolean addEffect(MobEffectInstance incoming, org.domi.furnace.server.loot.LootEntity source) { return addEffect(incoming, source, Cause.UNKNOWN); }

    /**
     * Paper addEffect(효과, 준 엔티티, 원인): 효과를 돌리는 중이면 큐에 넣고 true. 같은 종류가 있으면 복사본 update 로 덮을지 정하고
     * EntityPotionEffectEvent(잠금 밖)가 취소하면 false, override 를 바꿀 수 있다. 덮지 않을 때도 바닐라처럼 update 로 숨은 효과를 남긴다.
     */
    public boolean addEffect(MobEffectInstance incoming, org.domi.furnace.server.loot.LootEntity source, Cause cause) {
        if (tickingEffects) {
            effectsToProcess.add(new Object[] {incoming, cause});
            return true;
        }
        MobEffectInstance existing;
        boolean computed;
        synchronized (this) {
            if (health <= 0.0f) return false;
            existing = effects.get(incoming.effect());
            computed = existing != null && new MobEffectInstance(existing).update(incoming);
        }
        boolean override = computed;
        var ge = env.gameEvents();
        if (ge.wantsPotionEffect()) {
            int r = ge.potionEffect(player, existing, incoming, cause,
                    existing == null ? org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action.ADDED
                            : org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action.CHANGED, computed);
            if (r == org.domi.furnace.server.plugin.GameEvents.POTION_CANCEL) return false;
            override = r == 1;
        }
        boolean changed;
        synchronized (this) {
            if (existing == null) {
                effects.put(incoming.effect(), incoming);
                pendingEffectPackets.add(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(player.entityId(), incoming, true));
                changed = true;
            } else if (override) {
                existing.update(incoming);
                pendingEffectPackets.add(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(player.entityId(), existing, false));   // onEffectUpdated: 섞기 없음
                changed = true;
            } else {
                if (!computed) existing.update(incoming);   // 바뀐 것은 없고 숨은 효과만 남을 수 있다(바닐라)
                changed = false;
            }
            incoming.effect().onEffectStarted(effectHost, incoming.amplifier());
        }
        String sound = existing == null ? incoming.effect().soundOnAdded() : null;
        if (sound != null && player.currentLevel != null) player.currentLevel.playSound(null, player.x(), player.y(), player.z(), sound, "players", 1.0F, 1.0F);
        flushEffectPackets();
        runPendingEffectHurts();
        if (changed) notifyEffectsChanged(source);
        return changed;
    }

    /** Paper isTickingEffects·effectsToProcess: 효과 틱 동안 들어온 걸기({효과, 원인})·지우기({종류, 원인}). 소유 스레드만 만진다. */
    private boolean tickingEffects;
    private final java.util.List<Object[]> effectsToProcess = new java.util.ArrayList<>();

    /** 효과를 없애는 변경의 EntityPotionEffectEvent(override 는 Paper 처럼 참). 잠금 밖에서 부른다. 취소면 true. */
    private boolean potionCancelled(MobEffectInstance old, Cause cause, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action action) {
        var ge = env.gameEvents();
        return ge.wantsPotionEffect() && ge.potionEffect(player, old, null, cause, action, true) == org.domi.furnace.server.plugin.GameEvents.POTION_CANCEL;
    }

    /** 바닐라 onEffectAdded/Updated/Removed → EFFECTS_CHANGED.trigger(player, source). source 는 효과를 준 엔티티(addEffect(효과, 주인)만), 아니면 null. */
    private void notifyEffectsChanged() { notifyEffectsChanged(null); }

    private void notifyEffectsChanged(org.domi.furnace.server.loot.LootEntity source) { player.triggerAdvancement(a -> a.triggerEffectsChanged(source)); }

    private volatile boolean effectsExpired;

    /** 마시기 같은 즉시 효과(근접도 1.0). */
    /** 즉시 효과가 이 플레이어를 때릴 양(피해가 아니면 -1) — 때리는 쪽이 원인(물약·주인)을 붙여 때린다. */
    public int instantHarmAmount(MobEffect effect, int amplifier, double proximity) { return effect.instantHarmAmount(effectHost, amplifier, proximity); }

    /** 효과가 일하기 전에 플러그인이 막을 수 있는지(EntityEffectTickEvent). */
    boolean effectTickAllowed(MobEffect effect, int amplifier) { return effectHost.effectTickAllowed(effect, amplifier); }

    public void applyInstantaneousEffect(MobEffect effect, int amplifier, double proximity) {
        synchronized (this) { effect.applyInstantenousEffect(effectHost, amplifier, proximity); }
        runPendingEffectHurts();
    }

    /** 바닐라 removeEffect: 있으면 지우고 패킷. 지웠으면 true. 원인 UNKNOWN(Paper). */
    public boolean removeEffect(MobEffect effect) { return removeEffect(effect, Cause.UNKNOWN); }

    /** Paper removeEffect(종류, 원인): 효과를 돌리는 중이면 큐에 넣고 false. 있으면 EntityPotionEffectEvent(REMOVED)가 취소하지 않을 때 지운다. */
    public boolean removeEffect(MobEffect effect, Cause cause) {
        if (tickingEffects) {
            effectsToProcess.add(new Object[] {effect, cause});
            return false;
        }
        MobEffectInstance e;
        synchronized (this) { e = effects.get(effect); }
        if (e == null) return false;
        if (potionCancelled(e, cause, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action.REMOVED)) return false;
        boolean removed;
        synchronized (this) {
            removed = effects.remove(effect) != null;
            if (removed) onEffectRemovedLocked(e);
        }
        flushEffectPackets();
        if (removed) notifyEffectsChanged();
        return removed;
    }

    /** 바닐라 removeAllEffects(우유·/effect clear): 원인 UNKNOWN(Paper). */
    public int removeAllEffects() { return removeAllEffects(Cause.UNKNOWN); }

    /**
     * Paper removeAllEffects(원인): 효과마다 EntityPotionEffectEvent(CLEARED)를 내고 취소되지 않은 것만 지운다.
     * 돌려줌: 지운 효과 수.
     */
    public int removeAllEffects(Cause cause) {
        java.util.List<MobEffectInstance> all;
        synchronized (this) { all = new java.util.ArrayList<>(effects.values()); }
        int removed = 0;
        for (MobEffectInstance e : all) {
            synchronized (this) { if (effects.get(e.effect()) != e) continue; }
            if (potionCancelled(e, cause, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action.CLEARED)) continue;
            synchronized (this) {
                if (effects.get(e.effect()) != e) continue;
                effects.remove(e.effect());
                onEffectRemovedLocked(e);
                removed++;
            }
        }
        flushEffectPackets();
        if (removed > 0) notifyEffectsChanged();
        return removed;
    }

    private void onEffectRemovedLocked(MobEffectInstance e) {
        pendingEffectPackets.add(new org.domi.furnace.server.net.protocol.play.RemoveMobEffect(player.entityId(), e.effect().registryId()));
        if (e.effect() == MobEffect.HEALTH_BOOST && health > maxHealthLocked()) health = maxHealthLocked();
        if (e.effect() == MobEffect.ABSORPTION) setAbsorptionLocked(absorption);
    }

    /** 효과 틱 뒤 허기 앞(느린 낙하·공중 부양 낙하 초기화, 냉각, 죽음 시간, 평화로움 회복). 잠금 안에서. 돌려줌: 냉각 피해를 줄지. */
    private boolean tickAiLocked(Surroundings s, TickParts parts, boolean freezeImmuneWear, java.util.List<Packet> toSelf, java.util.List<Packet> toTrackers) {
        if (effects.containsKey(MobEffect.SLOW_FALLING) || effects.containsKey(MobEffect.LEVITATION)) fallDistance = 0.0f;
        boolean freezeHurt = parts.ai() && tickFreezingLocked(s, freezeImmuneWear);   // aiStep: travel 바로 뒤
        if (health <= 0.0f) {
            if (parts.base() && ++deathTime >= 20 && !removedAfterDeath) {
                removedAfterDeath = true;
                toSelf.add(new EntityEvent(player.entityId(), (byte) 60));
                toTrackers.add(new EntityEvent(player.entityId(), (byte) 60));
            }
        } else {
            Difficulty difficulty = env.difficulty(player.dimension());
            if (parts.ai() && difficulty == Difficulty.PEACEFUL && env.gameRule(player.dimension(), "naturalRegeneration")) {
                if (health < maxHealthLocked() && tickCount % 20 == 0) heal(1.0f, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.REGEN, false);
                if (food.saturationLevel() < 20.0f && tickCount % 20 == 0) food.saturationLevel(food.saturationLevel() + 1.0f);
                if (food.needsFood() && tickCount % 10 == 0) food.foodLevel(food.foodLevel() + 1);
            }
            if (parts.clock()) combat.recheckStatus(tickCount, true);
        }
        return freezeHurt;
    }

    /**
     * 바닐라 tickEffects: 효과마다 적용·감소, 끝난 것은 지운다(600틱마다 갱신 패킷). EntityPotionEffectEvent 구독이 있으면 끝난 효과를
     * 지우지 않고 돌려준다(null 이 아니면 부르는 쪽이 잠금 밖에서 {@link #expireEffects} 로 이벤트를 내고 지운다).
     */
    private java.util.List<MobEffectInstance> tickEffectsLocked(java.util.List<Packet> toSelf) {
        boolean events = env.gameEvents().wantsPotionEffect();
        java.util.List<MobEffectInstance> expiring = null;
        tickingEffects = true;
        try {
            for (MobEffectInstance e : new java.util.ArrayList<>(effects.values())) {
                boolean alive = e.tick(effectHost, tickCount, () -> pendingEffectPackets.add(
                        org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(player.entityId(), e, false)), () -> { });
                if (!alive) {
                    if (events) {
                        if (expiring == null) expiring = new java.util.ArrayList<>(2);
                        expiring.add(e);
                    } else {
                        effects.remove(e.effect());
                        onEffectRemovedLocked(e);
                        effectsExpired = true;
                    }
                } else if (e.duration() % 600 == 0) {
                    pendingEffectPackets.add(org.domi.furnace.server.net.protocol.play.UpdateMobEffect.of(player.entityId(), e, false));
                }
            }
        } finally {
            tickingEffects = false;   // 예외로 빠져도 깃발을 남기지 않는다 — 잠금 밖 단계는 expireEffects 가 다시 세운다
        }
        if (expiring == null) {
            drainEffectPacketsLocked(toSelf);
            if (effectsToProcess.isEmpty()) return null;
            expiring = java.util.List.of();   // 큐 처리는 잠금 밖에서
        }
        return expiring;
    }

    /** 잠금 밖: 끝난 효과마다 EntityPotionEffectEvent(EXPIRATION, REMOVED)를 내고 취소되지 않았으면 지운 뒤, 틱 동안 모인 걸기·지우기를 처리한다. */
    private void expireEffects(java.util.List<MobEffectInstance> expiring, java.util.List<Packet> toSelf) {
        tickingEffects = true;   // Paper: 끝남 이벤트까지가 효과 틱이다(그 안의 걸기·지우기는 큐로)
        try {
            for (MobEffectInstance e : expiring) {
                if (potionCancelled(e, Cause.EXPIRATION, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action.REMOVED)) continue;
                synchronized (this) {
                    if (effects.get(e.effect()) != e) continue;
                    effects.remove(e.effect());
                    onEffectRemovedLocked(e);
                    effectsExpired = true;
                }
            }
        } finally {
            tickingEffects = false;
        }
        synchronized (this) {
            drainEffectPacketsLocked(toSelf);
        }
        if (effectsToProcess.isEmpty()) return;
        var queued = new java.util.ArrayList<>(effectsToProcess);
        effectsToProcess.clear();
        for (Object[] q : queued) {
            if (q[0] instanceof MobEffectInstance i) addEffect(i, (Cause) q[1]);
            else removeEffect((MobEffect) q[0], (Cause) q[1]);
        }
    }

    /**
     * 모인 효과 패킷을 out 으로 옮긴다. 이 플레이어 위에 탄 플레이어에게도 보낸다 — 바닐라 LivingEntity.sendEffectToPassengers·onEffectRemoved
     * (승객 쪽은 섞기 표시 없이).
     */
    private void drainEffectPacketsLocked(java.util.List<Packet> out) {
        if (pendingEffectPackets.isEmpty()) return;
        out.addAll(pendingEffectPackets);
        for (Rider r : player.passengers()) {
            if (!(r instanceof Player rp)) continue;
            for (Packet p : pendingEffectPackets) rp.send(p instanceof org.domi.furnace.server.net.protocol.play.UpdateMobEffect u ? u.withoutBlend() : p);
        }
        pendingEffectPackets.clear();
    }

    private void flushEffectPackets() {
        java.util.List<Packet> out;
        synchronized (this) {
            if (pendingEffectPackets.isEmpty()) return;
            out = new java.util.ArrayList<>(pendingEffectPackets.size());
            drainEffectPacketsLocked(out);
        }
        for (Packet p : out) player.send(p);
    }

    private void runPendingEffectHurts() {
        java.util.List<Object[]> hurts;
        synchronized (this) {
            if (pendingEffectHurts.isEmpty()) return;
            hurts = new java.util.ArrayList<>(pendingEffectHurts);
            pendingEffectHurts.clear();
        }
        for (Object[] h : hurts) hurt(DamageType.byKey((String) h[0]), (Float) h[1]);
    }

    /** 참일 때만 적고 아니면 지운다(바닐라·Paper 의 "켜졌을 때만 저장" 키). */
    private static void flag(org.domi.furnace.server.net.io.nbt.NbtCompound tag, String key, boolean v) {
        if (v) tag.putBoolean(key, true);
        else tag.tags().remove(key);
    }
}
