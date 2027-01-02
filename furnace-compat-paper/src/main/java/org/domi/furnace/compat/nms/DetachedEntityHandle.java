// 아직 월드에 없는 NMS 엔티티(EntityType#create)의 api.entity.Entity 구현 — Bukkit 엔티티(getBukkitEntity)가 감싸는 핸들이다
// (설계 furnace/designs/detached-bukkit-entity-design-2026-11-27.md, 검토 필수 6개).
//
// 월드 밖 상태는 서버의 "빈 레벨" 세션(ChunkInternals.DetachedEntityData)이 정답이다. 이 핸들의 상태 손잡이(stateNow)는 세션 위의 기록 프록시다:
//  - 읽기는 세션에서 읽는다(기록 안 함).
//  - 쓰기는 EntityOp.StateCall 로 세션에 재생하고 월드 밖 조작 목록(ops)에 붙인다 — 넣을 때 서버가 같은 호출을 새 엔티티에 재생한다.
//  - 속성 객체(AttributeInstance)를 거친 쓰기는 호출 경로(Call 목록)로 남긴다.
//  - 다른 엔티티가 끼는 쓰기(탑승)는 서버에 대응 조작이 없어 UnsupportedFeature 로 던진다(조용히 잃지 않는다).
// 넣는 순간(Backing#target 이 정해진 뒤)과 넣은 뒤에는 그 서버 엔티티로 넘긴다 — 플러그인이 쥐고 있던 속성 객체나 옛 핸들의 쓰기도 사라지지 않는다.
package org.domi.furnace.compat.nms;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.entity.ArmorStandState;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.EntityScheduler;
import org.domi.furnace.api.entity.EntityState;
import org.domi.furnace.api.entity.LivingEntityState;
import org.domi.furnace.api.entity.attribute.AttributeInstance;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.internal.ChunkInternals.Call;
import org.domi.furnace.api.internal.ChunkInternals.DetachedEntityData;
import org.domi.furnace.api.internal.ChunkInternals.EntityOp;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.persistence.PersistentDataView;
import org.domi.furnace.api.sched.TaskScheduler;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.compat.paper.UnsupportedFeature;

public class DetachedEntityHandle implements Entity, ChunkInternals.DetachedPortReceiver {

    private static final System.Logger LOG = System.getLogger("FurnaceCompat");

    /** 월드 밖 엔티티를 쥔 쪽(엔티티 shim 의 Detached). 모든 메서드는 별말 없으면 {@link #lock()} 안에서 부른다. */
    public interface Backing {
        /** 조작 목록·세션을 지키는 모니터(beginAdd·endAdd 와 같은 것). */
        Object lock();

        /** 이 엔티티의 UUID(setUUID 로 정했으면 그것, 아니면 세션의 서버 엔티티가 고른 것 — 넣은 엔티티와 같다). */
        UUID uuid();

        /** 종류 키(minecraft:cow). */
        String kind();

        /** 만들 때 받은 엔티티 번호(바닐라 생성자의 번호 — 넣은 뒤에도 같다). */
        int entityId();

        /** 지금 월드 밖 자리(만들 때 준 레벨의 차원 키·좌표·방향). */
        Location location();

        /** 이 엔티티의 서버 재생 세션(처음이면 연다). */
        DetachedEntityData session();

        /**
         * 조작 하나를 세션에 재생하고(실패하면 던지고 기록하지 않는다) 성공하면 조작 목록에 붙인다. 돌려줌: 그 호출의 결과({@link DetachedEntityData#lastResult}).
         */
        Object recordForResult(EntityOp op);

        /** 넣는 중이거나 넣은 뒤의 서버 엔티티 핸들(스폰 이벤트 전에 정해진다). 아직 아니면 null. 잠금 없이 읽는다. */
        Entity target();

        /** 넣기가 시작됐는가(조작 목록을 가져간 뒤 결과까지) — 잠금 안에서. */
        boolean adding();

        boolean removed();

        void markRemoved();

        /** 이미 세션에 재생한 조작을 조작 목록에만 붙인다(영속 데이터 편집처럼 세션이 먼저 받는 것). 잠금 안에서. */
        void recordApplied(EntityOp op);

        /** 탈것·승객이 달려 있는가(월드 밖에서 서로 태운 것). */
        boolean hasLinks();

        /** 넣기 전에 쌓은 스케줄러 예약(넣으면 서버 엔티티로 넘기고, 넣지 않고 지우면 retired 콜백을 부른다). */
        DeferredEntityTasks deferredTasks();

        /** 지웠다고 표시한 뒤 불린다 — 쌓인 스케줄러 예약의 retired 콜백을 부른다(잠금 밖에서). */
        void retireTasks();

        /** 이 엔티티의 Bukkit 엔티티(월드 밖에서 만든 그 객체). */
        Object bukkitEntity();

        /** 월드 밖에서 이 엔티티에 탄 승객(탄 순서)의 상태 손잡이. 호출하는 쪽은 {@link #lock} 을 잡지 않는다. */
        List<Entity> linkedPassengers();

        /** 이 엔티티가 월드 밖에서 탄 탈것의 손잡이(없으면 null). */
        Entity linkedVehicle();

        /** Paper startRiding(vehicle, true): 탔으면 참(같은 탈것·사슬 순환이면 거짓, 타 있으면 먼저 내린다). */
        boolean linkRide(Backing vehicle, boolean force);

        /** 탈것에서 내린다(타고 있었으면 참). */
        boolean linkDismount();

        /** 승객을 모두 내린다(있었으면 참). */
        boolean linkEject();
    }

    /** 이 엔티티가 서버에서 살아 있는 몹인가·생물인가에 맞는 핸들을 만든다(Compat 가 Paper 와 같은 Craft 종류를 고르는 재료). */
    public static DetachedEntityHandle create(Backing src) {
        DetachedEntityData s;
        List<Class<?>> types;
        boolean mob;
        synchronized (src.lock()) {
            s = src.session();
            types = s.stateTypes();
            mob = s.mobGoals() != null;
        }
        if (mob) return new Mob(src, types);
        if (types.contains(LivingEntityState.class)) return new Living(src, types);
        return new DetachedEntityHandle(src, types);
    }

    final Backing src;
    private final EntityState state;

    DetachedEntityHandle(Backing src, List<Class<?>> types) {
        this.src = src;
        this.state = proxy(types.toArray(new Class<?>[0]), List.of());
    }

    @Override public boolean equals(Object o) { return this == o; }

    @Override public int hashCode() { return System.identityHashCode(this); }

    @Override
    public String toString() { return "DetachedEntity[" + src.kind() + "]"; }

    // ------------------------------------------------------------------ 이식 줄

    @Override
    @SuppressWarnings("unchecked")
    public <T> T portCall(String what, boolean record, Function<Object, T> call) {
        synchronized (src.lock()) {
            if (src.adding() || src.target() != null) {
                throw new org.domi.furnace.api.internal.port.PortRefused(what, "the entity was added to a world while this call was on its way");
            }
            return record ? (T) src.recordForResult(new EntityOp.PortCall(what, call)) : src.session().portRead(call);
        }
    }

    // ------------------------------------------------------------------ Entity

    /** 아직 월드에 없는가(넣는 중이 아니고 서버 엔티티도 없다) — 이 동안 Bukkit 호출은 shim 의 기록 길로 간다. */
    public boolean stillDetached() { return src.target() == null; }

    /** 월드 밖에서 서로 태운 탈것·승객이 달려 있는가(Paper {@code isVehicle()||isPassenger()} 의 월드 밖 판). 잠금 안에서 읽는다. */
    public boolean hasRidingLinks() { return src.hasLinks(); }

    /** 넣기 전 스케줄러 예약(Paper EntityScheduler 는 엔티티 틱이 있어야 돈다 — 월드 밖은 넣은 뒤부터). */
    public DeferredEntityTasks deferredTasks() { return src.deferredTasks(); }

    /** 월드 밖에서 만든 Bukkit 엔티티(같은 엔티티는 늘 같은 객체 — Paper 의 getBukkitEntity). */
    public Object bukkitEntity() { return src.bukkitEntity(); }

    /** 월드 밖에서 누가 탔는가(Paper {@code isVehicle()}). */
    public boolean isVehicle() { return !src.linkedPassengers().isEmpty(); }

    /** 월드 밖에서 탄 탈것에서 내린다(teleport 의 stopRiding). */
    public boolean dismount() { return src.linkDismount(); }

    @Override public UUID uniqueId() { synchronized (src.lock()) { return src.uuid(); } }

    @Override
    public int entityId() {
        Entity t = src.target();
        return t != null ? t.entityId() : src.entityId();
    }

    @Override public String type() { return src.kind(); }

    @Override
    public Location location() {
        Entity t = src.target();
        return t != null ? t.location() : src.location();
    }

    @Override
    public Text customName() { return (Text) read(List.of(step(CUSTOM_NAME))); }

    @Override
    public boolean isValid() {
        Entity t = src.target();
        return t != null && !src.adding() && t.isValid();
    }

    @Override public TaskScheduler scheduler() { throw unsupported("Entity#getScheduler"); }

    @Override public EntityScheduler entityScheduler() { throw unsupported("Entity#getScheduler"); }


    /** 영속 데이터: 넣는 중·넣은 뒤는 서버 엔티티, 아직 월드에 없으면 서버 빈 레벨 세션의 엔티티(그 안의 값이 넣을 때 재생된다). */
    @Override
    public PersistentDataView persistentData() {
        Entity t = src.target();
        if (t != null) return t.persistentData();
        synchronized (src.lock()) { return src.session().persistentData(); }
    }

    @Override
    public boolean editPersistentDataNow(Consumer<PersistentDataContainer> edit) {
        Entity t = src.target();
        if (t != null) return t.editPersistentDataNow(edit);
        synchronized (src.lock()) {
            if (src.target() != null) return src.target().editPersistentDataNow(edit);   // 그 사이 넣었다
            if (src.removed()) return false;
            if (src.adding()) throw new UnsupportedFeature("Entity#getPersistentDataContainer while the entity is being added",
                    "the new entity is not known yet - edit it from the spawn event handler or after adding");
            // 세션에 먼저 사본으로 돌려 보고(콜백이 던지면 아무것도 바뀌지 않는다) 성공하면 고친 전체를 기록한다
            src.recordApplied(new EntityOp.SetPersistentData(src.session().editPersistentData(edit)));
            return true;
        }
    }

    @Override
    public CompletableFuture<Boolean> editPersistentData(Consumer<PersistentDataContainer> edit) {
        try {
            return CompletableFuture.completedFuture(editPersistentDataNow(edit));
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public CompletableFuture<Optional<org.domi.furnace.api.inventory.Inventory>> container() {
        return CompletableFuture.failedFuture(unsupported("Entity inventory"));
    }

    @Override
    public CompletableFuture<? extends Entity> refresh() { return CompletableFuture.failedFuture(unsupported("Entity#refresh")); }

    @Override
    public CompletableFuture<Boolean> teleport(Location to) { return CompletableFuture.failedFuture(unsupported("Entity#teleport")); }

    @Override
    public CompletableFuture<Boolean> remove() {
        try {
            state.remove();
            return CompletableFuture.completedFuture(true);
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override public CompletableFuture<NbtCompound> readNbt() { return CompletableFuture.failedFuture(unsupported("Entity#save")); }

    @Override
    public CompletableFuture<Boolean> editNbt(Consumer<NbtCompound> edit) { return CompletableFuture.failedFuture(unsupported("Entity#load")); }

    @Override
    public Optional<EntityState> stateNow() { return Optional.of(state); }

    /** 월드 밖 엔티티는 만든 쪽 것이다(Paper 도 아무 스레드에서 만진다). 넣은 뒤에는 서버 엔티티의 주인 규칙을 따른다. */
    @Override
    public boolean isOwnedByCurrentThread() {
        Entity t = src.target();
        return t == null || t.isOwnedByCurrentThread();
    }

    @Override
    public <T> CompletableFuture<T> editState(Function<? super EntityState, ? extends T> action) {
        Entity t = src.target();
        if (t != null) return t.editState(action);
        try {
            return CompletableFuture.completedFuture(action.apply(state));
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public float headYaw() { return state.headYaw(); }

    @Override
    public org.domi.furnace.api.world.Aabb boundingBox() { return state.boundingBox(); }

    @Override
    public boolean noPhysics() { return state.noPhysics(); }

    private static UnsupportedFeature unsupported(String what) {
        return new UnsupportedFeature(what + " of an entity that is not in a world", "the entity was made with EntityType#create and is not added to a world yet");
    }

    // ------------------------------------------------------------------ 생물·몹

    /** 서버에서 생물인 종류. */
    public static class Living extends DetachedEntityHandle implements org.domi.furnace.api.entity.LivingEntity {
        Living(Backing src, List<Class<?>> types) { super(src, types); }

        @Override public float health() { return ((LivingEntityState) stateNow().orElseThrow()).health(); }

        @Override public float maxHealth() { return ((LivingEntityState) stateNow().orElseThrow()).maxHealth(); }

        @Override
        public CompletableFuture<Void> updateHealth(float health) {
            try {
                ((LivingEntityState) stateNow().orElseThrow()).setHealth(health);
                return CompletableFuture.completedFuture(null);
            } catch (RuntimeException e) {
                return CompletableFuture.failedFuture(e);
            }
        }
    }

    /** 서버에서 AI 가 있는 몹인 종류. */
    public static final class Mob extends Living implements org.domi.furnace.api.entity.Mob {
        Mob(Backing src, List<Class<?>> types) { super(src, types); }

        @Override
        public <T> CompletableFuture<T> editAi(Function<? super org.domi.furnace.api.entity.ai.MobAi, ? extends T> action) {
            return CompletableFuture.failedFuture(unsupported("Mob AI (use the NMS goal selectors before adding)"));
        }

        @Override
        public Optional<org.domi.furnace.api.entity.ai.MobAi> aiNow() { throw unsupported("Mob AI"); }
    }

    // ------------------------------------------------------------------ 상태 손잡이(기록 프록시)

    /** 호출마다 하는 일. 모든 메서드는 정확히 하나로 분류되어야 한다({@code DetachedEntityHandleTest}). */
    enum Policy {
        /** 세션에서 읽는다(기록 안 함). */
        READ,
        /** 월드 밖 엔티티끼리의 탑승 연결(세션이 아니라 shim 의 연결 표에 쓴다 — 넣을 때 서버가 묶음째 태운다). */
        RIDE,
        /** 세션에 재생하고 기록한다. */
        WRITE,
        /** 이 클래스가 직접 답한다. */
        OVERRIDE,
        /** 월드에 일을 벌이거나 월드의 다른 엔티티를 찾아야 해서 월드 밖에서는 못 한다(넣은 뒤에는 서버 엔티티로 간다). */
        WORLD,
        /** 탈것·승객: 월드 밖에서 서로 태운 연결을 읽는다(넣은 뒤에는 서버에서). */
        LINKS
    }

    /**
     * 메서드별 분류표("인터페이스#이름") — 이름 규칙으로 추측하지 않고 하나씩 명시한다. 값을 돌려주는 쓰기(addEffect·removeEffect·clearEffects 등)는 WRITE 로 결과를
     * 세션에서 받는다. Paper 가 월드 밖에도 내는 이벤트 칸은 docs/feature-parity/context-notes/2026-11-27-detached-bukkit-entity.md 의 표.
     */
    static final Map<String, Policy> POLICY = new HashMap<>();

    static {
        String es = "EntityState#", ev = "EntityValues#", ls = "LivingEntityState#", as = "ArmorStandState#", ai = "AttributeInstance#";
        for (String n : new String[] {"uniqueId", "type", "isValid", "isSpawning", "remove", "location"}) POLICY.put(es + n, Policy.OVERRIDE);
        for (String n : new String[] {"headYaw", "customName", "isCustomNameVisible", "isSilent", "isNoGravity", "isInvulnerable", "hasGlowingTag", "isInvisible", "boundingBox",
                "noPhysics", "alwaysTickActive", "trackingRange", "trackingInterval", "pose", "fixedPose", "fireTicks", "tags"}) POLICY.put(es + n, Policy.READ);
        for (String n : new String[] {"setCustomName", "setCustomNameVisible", "setSilent", "setNoGravity", "setInvulnerable", "setGlowingTag", "setNoPhysics", "setAlwaysTickActive", "setTrackingRange", "setTrackingInterval", "setPose", "setFireTicks", "addTag", "removeTag"}) {
            POLICY.put(es + n, Policy.WRITE);
        }
        for (String n : new String[] {"onGround", "inWater", "inRain", "inBubbleColumn", "inLava", "underWater", "inPowderSnow", "ticksLived", "fallDistance", "portalCooldown",
                "ticksFrozen", "entitySpawnReason", "spawnOrigin", "spawnOriginWorld", "freezeLocked", "fireImmuneTicks", "visualFire", "persistent", "bbWidth", "bbHeight", "motionDirection", "sneaking", "ignoresPistonPush", "isInvisible"}) POLICY.put(ev + n, Policy.READ);
        for (String n : new String[] {"setTicksLived", "setFallDistance", "setPortalCooldown", "setTicksFrozen", "setFreezeLocked", "setVisualFire", "setInvisible", "setPersistent",
                "setRotation", "setSneaking", "playEntityEvent", "playTakenBy"}) POLICY.put(ev + n, Policy.WRITE);
        for (String n : new String[] {"swimSound", "swimSplashSound", "swimHighSpeedSplashSound", "teamDisplayName"}) POLICY.put(ev + n, Policy.READ);
        for (String n : new String[] {"collidesAt", "collidesIn"}) POLICY.put(ev + n, Policy.OVERRIDE);
        String lvk = "LivingValues#";
        for (String n : new String[] {"air", "maxAir", "noDamageTicks", "maxNoDamageTicks", "lastDamage", "killer", "gliding", "swimming", "sleeping", "climbing", "jumping",
                "canPickupItems", "canBreatheUnderwater", "shieldBlockingDelay", "frictionState", "usingItem", "blocking",
                "arrowCount", "removeArrowTime", "stingerCount", "removeStingerTime",
                "noActionTime", "bodyYaw", "forwardsMovement", "sidewaysMovement", "upwardsMovement", "riptiding", "usingHand", "useItemRemaining", "useItemDuration"}) POLICY.put(lvk + n, Policy.READ);
        for (String n : new String[] {"setAir", "knockback", "setMaxAir", "setNoDamageTicks", "setMaxNoDamageTicks", "setLastDamage", "setKiller", "setGliding", "setSwimming", "setJumping",
                "setCanPickupItems", "setShieldBlockingDelay", "setFrictionState", "hurtSource", "setArrowCount", "changeArrowCount", "setRemoveArrowTime", "setStingerCount", "setRemoveStingerTime",
                "setNoActionTime", "setBodyYaw", "setRiptiding", "setUseItemRemaining", "startUsingItem", "stopUsingItem", "completeUsingItem", "damageEquipment", "damageItemStack"}) POLICY.put(lvk + n, Policy.WRITE);
        for (String n : new String[] {"passengers", "vehicle"}) POLICY.put(es + n, Policy.LINKS);
        for (String n : new String[] {"addPassenger", "removePassenger", "ejectPassengers", "leaveVehicle"}) POLICY.put(es + n, Policy.RIDE);
        for (String n : new String[] {"health", "maxHealth", "tamed", "effects", "effect", "isCollidable", "attribute", "attributes", "removeWhenFarAway",
                "equipment", "equipmentDropChance", "canUseSlot", "hurtSound", "deathSound", "fallSound"}) POLICY.put(ls + n, Policy.READ);
        for (String n : new String[] {"setHealth", "addEffect", "removeEffect", "clearEffects", "setCollidable", "registerAttribute", "setRemoveWhenFarAway",
                "setEquipment", "setEquipmentDropChance"}) POLICY.put(ls + n, Policy.WRITE);
        for (String n : new String[] {"isSmall", "isMarker", "hasArms", "hasBasePlate", "pose", "disabledSlots", "canMove", "canTick"}) POLICY.put(as + n, Policy.READ);
        for (String n : new String[] {"setSmall", "setMarker", "setArms", "setBasePlate", "setInvisible", "setPose", "setDisabledSlots", "setCanMove", "setCanTick"}) {
            POLICY.put(as + n, Policy.WRITE);
        }
        for (String n : new String[] {"absorption", "collisionExemptions", "hurtDirection"}) POLICY.put(lvk + n, Policy.READ);
        POLICY.put(lvk + "setCollisionExempt", Policy.WRITE);
        for (String n : new String[] {"hurt", "heal", "setAbsorption", "swing", "playHurtAnimation", "attack"}) POLICY.put(lvk + n, Policy.WRITE);
        String ms = "MobState#";
        for (String n : new String[] {"creakingActive", "creakingHome", "aware", "aggressive", "leftHanded", "sunBurnTick", "headRotSpeed", "maxHeadXRot", "experienceReward", "ageable", "age",
                "ageLocked", "baby", "loveTicks", "loveCause", "breedItem", "ownerUuid", "creeperPowered", "creeperMaxFuse", "creeperFuse",
                "creeperExplosionRadius", "creeperIgniter", "creeperIgnited", "zombieCanBreakDoors", "zombieSupportsBreakingDoors", "zombieDrowning",
                "zombieConversionTime", "zombieBurnsInDay", "villagerCureConverting", "villagerCureTime", "villagerCurePlayer", "angerTime", "villagerProfession", "villagerType",
                "villagerLevel", "villagerXp", "villagerRestocksToday", "villagerIncreaseLevel", "villagerAddTrades", "villagerSleep", "villagerZombify", "villagerReputations", "merchantRecipes", "merchantTrader", "collarColor", "catVariant", "catLying", "catHeadUp", "wolfVariant", "wolfWet", "wolfTailAngle",
                "wolfInterested", "sitting",
                "chickenEggLayTime", "chickenJockey", "endermiteLifetime", "ghastExplosionPower", "ghastCharging", "ocelotTrusting", "rabbitMoreCarrotTicks", "rabbitVariant", "parrotVariant", "parrotDancing", "dragonPartBoxes",
                "slimeSize", "slimeCanWander", "tadpoleAge", "tadpoleAgeLocked", "axolotlPlayingDead", "axolotlVariant", "salmonVariant", "batAwake", "batTarget", "skeletonShouldBurnInDay", "skeletonConverting", "skeletonConversionTime", "skeletonInPowderedSnowTime", "shulkerColor", "shulkerPeek", "shulkerAttachFace", "vexSummoner", "vexBound", "vexCharging", "vexHasLimitedLife", "vexLimitedLifeTicks", "vexLifeTicks", "ravagerAttackTicks", "ravagerRoarTicks", "ravagerStunnedTicks", "goatLeftHorn", "goatRightHorn", "goatScreaming", "hoglinImmune", "hoglinCannotBeHunted", "hoglinConversionTime", "hoglinConverting", "piglinImmune", "piglinConversionTime", "piglinConverting", "piglinBaby", "witchDrinking", "witchPotionUseTime", "witchDrinkingPotion", "phantomSize", "phantomSpawningEntity", "phantomShouldBurnInDay", "phantomAnchor", "turtleHasEgg", "turtleLayingEgg", "turtleGoingHome", "turtleHome", "dolphinMoistness", "dolphinHasFish", "dolphinTreasure", "horseTemper", "horseMaxTemper", "horseMouthOpen", "horseEating", "horseRearing", "horseJumpStrength", "horseColor", "horseStyle", "skeletonHorseTrap", "skeletonHorseTrapTime", "chestedHorseChest", "llamaStrength", "llamaColor", "llamaInCaravan", "llamaHasCaravanTail", "llamaCaravanHead", "llamaCaravanTail", "wanderingTraderCanDrinkMilk", "wanderingTraderCanDrinkPotion", "wanderingTraderDespawnDelay", "wanderingTraderWanderTarget", "witherInvulnerableTicks", "witherBossBar", "witherCharged", "witherHeadTargetUuid", "witherCanTravelThroughPortals", "witherHeadTarget0", "witherHeadTarget1", "witherHeadTarget2", "witherEnterInvulnerability", "tropicalFishVariant", "mobAmbientSound", "leashHolder", "lootTable", "lootSeed", "bucketFromBucket", "bucketItem", "bucketPickupSound", "steerSaddle", "steerBoostTicks", "steerCurrentBoostTicks", "shearSheared", "shearReady", "sheepColor", "snifferState", "snifferCanDig", "snifferExplored", "snifferDigLocation", "dragonPhase", "dragonDeathTicks", "dragonHasFight", "currentPath", "findPath", "findPathTo", "pathOption", "dragonPodium", "mushroomCowBrown", "mushroomCowStew", "frogVariant", "frogTongueTarget", "raiderWave", "raiderCanJoinRaid", "raiderPatrolLeader", "raiderPatrolTarget", "raiderCelebrating", "raiderTicksOutsideRaid", "raiderRaidId", "raiderCelebrateSound", "ironGolemPlayerCreated", "glowSquidDarkTicks", "camelDashing", "polarBearStanding", "pufferfishPuffState", "snowGolemDerp", "striderShivering", "vindicatorJohnny", "zoglinBaby", "guardianLaserDuration", "guardianLaserTicks", "guardianHasLaser", "guardianMoving", "guardianActiveTarget", "wardenAnger", "wardenTargetAnger", "wardenHighestAnger", "wardenAngerLevel", "wardenAngryAt", "allayCanDuplicate", "allayDuplicationCooldown", "allayJukebox", "allayDancing", "piglinChargingCrossbow", "piglinDancing", "piglinAbleToHunt", "piglinBarterItems", "piglinInterestItems",
                "spellcasterSpell", "evokerWololoTarget", "pandaMainGene", "pandaHiddenGene", "pandaCombinedGene", "pandaSneezeTicks", "pandaEatTicks", "pandaUnhappyTicks", "pandaRolling", "pandaSneezing",
                "pandaOnBack", "pandaEating", "pandaScared", "beeHive", "beeFlower", "beeNectar", "beeStung", "beeHiveCooldown", "beeRollingOverride", "beeRolling",
                "beeCropsGrown", "beeTicksSincePollination", "foxType", "foxCrouching", "foxSleeping", "foxTrusted", "foxFaceplanted", "foxInterested", "foxLeaping",
                "foxDefending", "endermanCarried", "endermanScreaming", "endermanStaredAt"}) POLICY.put(ms + n, Policy.READ);
        String xs = "ExplosiveState#";
        for (String n : new String[] {"yield", "incendiary"}) POLICY.put(xs + n, Policy.READ);
        for (String n : new String[] {"setYield", "setIncendiary"}) POLICY.put(xs + n, Policy.WRITE);
        for (String n : new String[] {"creakingActivate", "creakingDeactivate", "setAware", "setAggressive", "setLeftHanded", "lookAt", "lookAtEntity", "setAge", "setAgeLocked", "setBaby", "setLoveTicks",
                "setLoveCause", "setOwnerUuid", "setTamed", "setCreeperPowered", "setCreeperMaxFuse", "setCreeperFuse", "setCreeperExplosionRadius",
                "creeperExplode", "creeperIgnite", "setCreeperIgnited", "setZombieCanBreakDoors", "startZombieDrowning", "stopZombieDrowning",
                "setZombieBurnsInDay", "setVillagerCureTime", "setVillagerCurePlayer", "setAngerTime", "setAngry", "setVillagerProfession",
                "setVillagerType", "setVillagerRestocksToday", "setVillagerReputation", "clearVillagerReputations", "villagerWakeup", "villagerShakeHead", "setMerchantRecipes", "resetMerchantOffers", "setVillagerLevel", "setVillagerXp", "setCollarColor", "setCatVariant", "setCatLying", "setCatHeadUp", "setWolfVariant",
                "setWolfInterested", "setSitting", "followPath", "stopPathfinding", "setPathOption",
                "setChickenEggLayTime", "setChickenJockey", "setEndermiteLifetime", "setGhastExplosionPower", "setGhastCharging", "setOcelotTrusting", "setRabbitMoreCarrotTicks", "setRabbitVariant", "setParrotVariant",
                "setSlimeSize", "setSlimeCanWander", "setTadpoleAge", "setTadpoleAgeLocked", "setAxolotlPlayingDead", "setAxolotlVariant", "setSalmonVariant", "setBatAwake", "setBatTarget", "setSkeletonShouldBurnInDay", "setSkeletonConversionTime", "setShulkerColor", "setShulkerPeek", "setShulkerAttachFace", "setVexSummoner", "setVexBound", "setVexCharging", "setVexHasLimitedLife", "setVexLimitedLifeTicks", "setVexLifeTicks", "setRavagerAttackTicks", "setRavagerRoarTicks", "setRavagerStunnedTicks", "setGoatLeftHorn", "setGoatRightHorn", "setGoatScreaming", "setHoglinImmune", "setHoglinCannotBeHunted", "setHoglinConversionTime", "setPiglinImmune", "setPiglinConversionTime", "setPiglinBaby", "setWitchPotionUseTime", "setWitchDrinkingPotion", "setPhantomSize", "setPhantomShouldBurnInDay", "setPhantomAnchor", "setTurtleHasEgg", "setTurtleHome", "setDolphinMoistness", "setDolphinHasFish", "setDolphinTreasure", "setHorseTemper", "setHorseMaxTemper", "setHorseMouthOpen", "setHorseEating", "setHorseRearing", "setHorseJumpStrength", "setHorseColor", "setHorseStyle", "setSkeletonHorseTrap", "setSkeletonHorseTrapTime", "setChestedHorseChest", "setLlamaStrength", "setLlamaColor", "setLlamaCaravanHead", "setWanderingTraderCanDrinkMilk", "setWanderingTraderCanDrinkPotion", "setWanderingTraderDespawnDelay", "setWanderingTraderWanderTarget", "setWitherInvulnerableTicks", "setWitherCanTravelThroughPortals", "setWitherHeadTarget0", "setWitherHeadTarget1", "setWitherHeadTarget2", "setWitherEnterInvulnerability", "setTropicalFishVariant", "setBucketFromBucket", "setSteerSaddle", "setSteerBoostTicks", "setSteerCurrentBoostTicks", "setShearSheared", "shearMob", "setSheepColor", "setSnifferState", "snifferAddExplored", "snifferRemoveExplored", "setDragonPhase", "setDragonPodium", "setMushroomCowBrown", "setMushroomCowStew", "setFrogVariant", "setFrogTongueTarget", "setRaiderWave", "setRaiderCanJoinRaid", "setRaiderPatrolLeader", "setRaiderPatrolTarget", "setRaiderCelebrating", "setRaiderTicksOutsideRaid", "setRaiderRaidId", "setIronGolemPlayerCreated", "setGlowSquidDarkTicks", "setCamelDashing", "setPolarBearStanding", "setPufferfishPuffState", "setSnowGolemDerp", "setStriderShivering", "setVindicatorJohnny", "setZoglinBaby", "goatRam", "setGuardianLaserTicks", "setGuardianActiveTarget", "wardenClearAnger", "wardenIncreaseAnger", "wardenSetAnger", "wardenDisturbance", "setAllayCanDuplicate", "setAllayDuplicationCooldown", "allayResetDuplicationCooldown", "allayDuplicate", "allayStartDancing", "allayStartDancingAt", "allayStopDancing", "setPiglinChargingCrossbow", "setPiglinAbleToHunt", "piglinAddBarterItem", "piglinRemoveBarterItem", "piglinAddInterestItem", "piglinRemoveInterestItem", "piglinDance", "piglinDanceFor",
                "setSpellcasterSpell", "setEvokerWololoTarget", "setPandaMainGene", "setPandaHiddenGene", "setPandaSneezeTicks", "setPandaEatTicks", "setPandaUnhappyTicks", "setPandaRolling", "setPandaSneezing",
                "setPandaOnBack", "setPandaEating", "setBeeHive", "setBeeFlower", "setBeeNectar", "setBeeStung", "setBeeHiveCooldown", "setBeeRollingOverride",
                "setBeeCropsGrown", "setBeeTicksSincePollination", "setFoxType", "setFoxCrouching", "setFoxSleeping", "setFoxTrusted", "setFoxFaceplanted",
                "setFoxInterested", "setFoxLeaping", "setFoxDefending", "setEndermanCarried", "setEndermanScreaming", "setEndermanStaredAt", "endermanTeleport",
                "endermanTeleportTowards", "rangedAttack", "leashTo", "unleash", "setLootTable", "setLootSeed"}) {
            POLICY.put(ms + n, Policy.WRITE);
        }
        for (String n : new String[] {"attribute", "defaultValue", "baseValue", "value", "modifiers", "modifier", "hasModifier", "isPermanent"}) POLICY.put(ai + n, Policy.READ);
        for (String n : new String[] {"setBaseValue", "addModifier", "addTransientModifier", "setModifier", "removeModifier", "clearModifiers"}) POLICY.put(ai + n, Policy.WRITE);
        DetachedStatePolicies.fill(POLICY);
    }

    static String key(Method m) { return m.getDeclaringClass().getSimpleName() + "#" + m.getName(); }

    private static final Method CUSTOM_NAME;

    static {
        try {
            CUSTOM_NAME = EntityState.class.getMethod("customName");
        } catch (NoSuchMethodException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static Call step(Method m, Object... args) { return new Call(m, Arrays.asList(args)); }

    private EntityState proxy(Class<?>[] types, List<Call> prefix) {
        return (EntityState) Proxy.newProxyInstance(DetachedEntityHandle.class.getClassLoader(), types, new StateHandler(prefix));
    }

    private AttributeInstance attributeProxy(List<Call> path) {
        return (AttributeInstance) Proxy.newProxyInstance(DetachedEntityHandle.class.getClassLoader(), new Class<?>[] {AttributeInstance.class}, new StateHandler(path));
    }

    private final class StateHandler implements InvocationHandler {
        /** 이 객체가 가리키는 값까지의 호출 경로(손잡이 자신이면 빈 목록). */
        private final List<Call> prefix;

        StateHandler(List<Call> prefix) { this.prefix = prefix; }

        @Override
        public Object invoke(Object proxy, Method m, Object[] a) {
            Object[] args = a == null ? new Object[0] : a;
            if (m.getDeclaringClass() == Object.class) {
                return switch (m.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "DetachedEntityState[" + src.kind() + "]";
                };
            }
            Policy p = POLICY.get(key(m));
            if (p == null) throw new IllegalStateException("unclassified state method " + m + " - add it to DetachedEntityHandle.POLICY");
            List<Call> path = new ArrayList<>(prefix.size() + 1);
            path.addAll(prefix);
            path.add(step(m, args));
            switch (p) {
                case OVERRIDE:
                    return override(m, path);
                case RIDE:
                    return ride(m, args);
                case LINKS:
                    if (src.target() != null) return wrap(call(path, false), path);
                    return m.getName().equals("passengers") ? src.linkedPassengers() : Optional.ofNullable(src.linkedVehicle());
                case WORLD:
                    if (src.target() == null) {
                        throw new UnsupportedFeature(key(m) + " of an entity that is not in a world", "it acts on the world or on another entity there - add the entity first");
                    }
                    return call(path, true);
                case READ:
                    return wrap(call(path, false), path);
                case WRITE:
                    if (m.getName().equals("setHealth") && (float) args[0] <= 0f) {
                        throw new UnsupportedFeature("LivingEntity#setHealth(0) of an entity that is not in a world", "killing runs the death logic of a world - add the entity first");
                    }
                    return call(path, true);
                default:
                    throw new AssertionError(p);
            }
        }

        /** 월드 밖 엔티티끼리의 탑승(Paper 는 valid 가 아니면 탑승 이벤트를 안 낸다). 넣는 중이거나 한쪽이 월드 엔티티면 아직 못 한다. */
        private Object ride(Method m, Object[] args) {
            if (src.target() != null) throw rideUnsupported(m, "the entity is being added to a world");
            switch (m.getName()) {
                case "addPassenger": {
                    if (!(args[0] instanceof DetachedEntityHandle p) || p.src.target() != null) {
                        throw rideUnsupported(m, "riding between an entity in a world and one that is not is not supported - add both first");
                    }
                    return p.src.linkRide(src, true);   // Bukkit addPassenger 는 늘 startRiding(vehicle, true)
                }
                case "removePassenger":
                    return args[0] instanceof DetachedEntityHandle p && p.src.linkedVehicle() == DetachedEntityHandle.this && p.src.linkDismount();
                case "ejectPassengers":
                    return src.linkEject();
                case "leaveVehicle":
                    return src.linkDismount();
                default:
                    throw new AssertionError(m);
            }
        }

        private UnsupportedFeature rideUnsupported(Method m, String why) {
            return new UnsupportedFeature("EntityState#" + m.getName() + " of an entity that is not in a world", why);
        }

        private Object override(Method m, List<Call> path) {
            switch (m.getName()) {
                case "uniqueId":
                    return uniqueId();
                case "type":
                    return src.kind();
                case "isValid":
                    return DetachedEntityHandle.this.isValid();
                case "isSpawning":   // 월드 밖 객체는 스폰 중이 아니다
                    return false;
                case "location":
                    return DetachedEntityHandle.this.location();
                case "collidesAt", "collidesIn":   // 월드 밖 세션에는 블록이 없어 늘 "안 걸림" 이 된다
                    if (src.target() == null) throw unsupported("Entity collision checks");
                    return onTarget(src.target(), path, false);
                case "remove": {
                    Entity t = src.target();
                    if (t != null) return onTarget(t, path, true);
                    boolean marked = false;
                    synchronized (src.lock()) {
                        if (src.target() == null) {
                            src.markRemoved();
                            marked = true;
                        }
                    }
                    if (marked) {
                        src.retireTasks();   // 잠금 밖에서 — retired 콜백은 플러그인 코드다
                        return null;
                    }
                    return onTarget(src.target(), path, true);
                }
                default:
                    throw new AssertionError(m);
            }
        }
    }

    /** AttributeInstance 가 돌아오면 같은 경로 위의 프록시로(그 객체가 세션의 것이 아니라 경로로 이어지게 — 넣은 뒤에도 쓰기가 새 엔티티로 간다). */
    private Object wrap(Object r, List<Call> path) {
        if (r instanceof AttributeInstance) return attributeProxy(path);
        if (r instanceof Optional<?> o && o.isPresent() && o.get() instanceof AttributeInstance) return Optional.of(attributeProxy(path));
        return r;
    }

    private Object read(List<Call> path) { return wrap(call(path, false), path); }

    /** 호출 경로 하나를 월드 밖 세션에, 넣는 중·넣은 뒤에는 서버 엔티티에 보낸다. */
    private Object call(List<Call> path, boolean write) {
        Entity t = src.target();
        if (t == null) {
            synchronized (src.lock()) {
                t = src.target();
                if (t == null) {
                    if (src.adding()) {
                        // 조작 목록을 가져간 뒤 서버 엔티티가 정해지기 전: 목록에 못 붙이고 새 엔티티에도 아직 못 보낸다 — 조용히 사라지게 두지 않고 던진다
                        throw new UnsupportedFeature("EntityState write while the entity is being added to a world on another thread",
                                "call it after the add finished (or from the spawn event handler)");
                    }
                    DetachedEntityData s = src.session();
                    if (!write) return s.read(path);
                    return src.recordForResult(new EntityOp.StateCall(path));
                }
            }
        }
        Object r = onTarget(t, path, write);
        if (write && src.adding()) {
            // 넣는 중 스폰 이벤트 처리기의 쓰기: 넣기가 취소되면 이 엔티티가 월드 밖으로 남으므로 그 값도 월드 밖 상태에 남긴다
            try {
                synchronized (src.lock()) {
                    src.recordForResult(new EntityOp.StateCall(path));
                }
            } catch (RuntimeException e) {
                LOG.log(System.Logger.Level.WARNING, "could not keep a write made while the entity was being added: " + e);
            }
        }
        return r;
    }

    /** 서버 엔티티의 상태 손잡이에 경로를 보낸다. 주인 스레드면 곧바로, 아니면 쓰기는 주인에게 예약하고 읽기는 ThreadOwnershipException. */
    private Object onTarget(Entity t, List<Call> path, boolean write) {
        Method last = path.get(path.size() - 1).method();
        if (t.isOwnedByCurrentThread()) {
            Optional<EntityState> st = t.stateNow();
            if (st.isEmpty()) {
                if (write) return defaultOf(last.getReturnType());
                throw new IllegalStateException("the entity is gone: " + t.uniqueId());
            }
            return invoke(st.get(), path);
        }
        if (write) {
            t.editState(st -> invoke(st, path)).whenComplete((v, e) -> {
                Throwable c = e instanceof java.util.concurrent.CompletionException ce && ce.getCause() != null ? ce.getCause() : e;
                if (c != null && !(c instanceof IllegalStateException)) LOG.log(System.Logger.Level.WARNING, "a state write on an added entity failed: " + c, c);
            });
            return defaultOf(last.getReturnType());
        }
        throw new ThreadOwnershipException("the entity was added to a world - read its state from the region thread that owns it (current thread: " + Thread.currentThread().getName() + ")");
    }

    private static Object defaultOf(Class<?> t) {
        if (t == boolean.class) return false;
        if (t == int.class) return 0;
        if (t == float.class) return 0f;
        if (t == double.class) return 0d;
        if (t == Optional.class) return Optional.empty();
        if (t == List.class) return List.of();
        return null;
    }

    /** 서버 쪽 {@code StateCalls} 와 같은 규칙으로 경로를 부른다(API 인터페이스 메서드·Optional 만). */
    static Object invoke(Object root, List<Call> path) {
        Object cur = root;
        for (Call c : path) {
            Method m = c.method();
            if (cur instanceof Optional<?> o && m.getDeclaringClass() != Optional.class) {
                cur = o.orElseThrow(() -> new java.util.NoSuchElementException("state call on an empty " + m));
            }
            try {
                cur = m.invoke(cur, c.args().toArray());
            } catch (InvocationTargetException ex) {
                Throwable t = ex.getCause();
                if (t instanceof RuntimeException r) throw r;
                if (t instanceof Error e) throw e;
                throw new IllegalStateException(t);
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException(ex);
            }
        }
        return cur;
    }
}
