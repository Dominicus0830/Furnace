package org.domi.furnace.server.plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.domi.furnace.server.advancement.PlayerAdvancements;
import org.domi.furnace.server.block.BlockBreaking;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerVitals;
import org.domi.furnace.server.world.GameMode;

/**
 * 접속한 플레이어의 이름 필드({@code EntityEdit.GetNamedField}·{@code SetNamedField}). 서버 플레이어는 서버 {@code LivingEntity} 의 하위가 아니고 값이
 * {@code PlayerVitals} 등에 나뉘어 있어, 바닐라 필드 이름 → 서버 값의 읽기·쓰기를 여기 하나하나 적는다. 쓰기는 바닐라 필드 대입처럼 값만 바꾸고,
 * 서버가 스스로 정하는 값(방향·땅 닿음 …)의 쓰기는 IllegalArgumentException.
 * 값의 형: 원시형·String, 자리는 {@code double[]}, {@code GlobalPos} 는 API 의 {@code GlobalPos}(없으면 null).
 */
public final class PlayerNamedFields {

    @SuppressWarnings("unchecked")
    private static java.util.List<java.util.UUID> uuids(Object v) { return (java.util.List<java.util.UUID>) v; }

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
        put("Entity#fallDistance", p -> (float) p.vitals().fallDistance(), (p, v) -> p.vitals().setFallDistance((Float) v));
        put("Entity#tickCount", p -> p.vitals().tickCount(), (p, v) -> p.vitals().setTickCount((Integer) v));
        put("Entity#boardingCooldown", Player::boardingCooldown, (p, v) -> p.setBoardingCooldown((Integer) v));
        put("Entity#portalCooldown", p -> p.portalCooldown, (p, v) -> p.portalCooldown = (Integer) v);
        put("Entity#hasGlowingTag", Player::hasGlowingTag, (p, v) -> p.setGlowingTag((Boolean) v));
        put("Entity#invulnerable", p -> p.vitals().invulnerableFlag(), (p, v) -> p.vitals().setInvulnerableFlag((Boolean) v));
        put("Entity#onGround", Player::onGround, (p, v) -> p.applyRotation(p.yaw(), p.pitch(), (Boolean) v));   // setOnGroundWithMovement
        put("Entity#yRot", Player::yaw, null);
        // 틱 시작 때의 자리·방향(바닐라 xo·xRotO)
        put("Entity#xOld", p -> p.motion().oldX(), (p, v) -> p.motion().setOldX((Double) v));
        put("Entity#yOld", p -> p.motion().oldY(), (p, v) -> p.motion().setOldY((Double) v));
        put("Entity#zOld", p -> p.motion().oldZ(), (p, v) -> p.motion().setOldZ((Double) v));
        put("Entity#yRotO", p -> p.motion().oldYaw(), (p, v) -> p.motion().setOldYaw((Float) v));
        put("Entity#xRotO", p -> p.motion().oldPitch(), (p, v) -> p.motion().setOldPitch((Float) v));
        // 플레이어는 xo 와 xOld 를 따로 두지 않는다(틱 시작 자리 하나)
        put("Entity#xo", p -> p.motion().oldX(), (p, v) -> p.motion().setOldX((Double) v));
        put("Entity#yo", p -> p.motion().oldY(), (p, v) -> p.motion().setOldY((Double) v));
        put("Entity#zo", p -> p.motion().oldZ(), (p, v) -> p.motion().setOldZ((Double) v));
        put("Entity#firstTick", p -> p.vitals().tickCount() == 0, null);
        put("Entity#hasImpulse", p -> p.motion().hasImpulse(), (p, v) -> p.motion().setHasImpulse((Boolean) v));
        put("Entity#onGroundNoBlocks", p -> p.motion().onGroundNoBlocks(), (p, v) -> p.motion().setOnGroundNoBlocks((Boolean) v));
        put("LivingEntity#jumping", Player::inputJumping, (p, v) -> p.setJumping((Boolean) v));
        put("LivingEntity#speed", p -> Float.isNaN(p.nmsSpeed())
                ? (float) org.domi.furnace.server.entity.PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.MOVEMENT_SPEED) : p.nmsSpeed(),
                (p, v) -> p.nmsSpeed((Float) v));
        put("LivingEntity#collides", p -> p.collides, (p, v) -> p.collides = (Boolean) v);
        put("LivingEntity#discardFriction", p -> p.discardFriction, (p, v) -> p.discardFriction = (Boolean) v);
        put("LivingEntity#lastHurtByMob", p -> BrainValues.uuidOf(p.getLastHurtByMob()), null);
        put("LivingEntity#yHeadRot", Player::headYaw, (p, v) -> p.setHeadYaw((Float) v));
        put("LivingEntity#yHeadRotO", Player::headYawO, (p, v) -> p.setHeadYawO((Float) v));
        put("LivingEntity#yBodyRot", Player::yBodyRot, (p, v) -> p.setYBodyRot((Float) v));
        put("LivingEntity#yBodyRotO", Player::yBodyRotO, (p, v) -> p.setYBodyRotO((Float) v));
        put("LivingEntity#attackAnim", Player::attackAnim, (p, v) -> p.setAttackAnim((Float) v));
        put("LivingEntity#oAttackAnim", Player::oAttackAnim, (p, v) -> p.setOAttackAnim((Float) v));
        put("Entity#removalReason", p -> !p.isRemoved() ? null : p.vitals().isDeadOrDying() ? "KILLED" : "CHANGED_DIMENSION", (p, v) -> {
            if (v != null) throw new IllegalArgumentException("a connected player is not removed by writing removalReason");
        });
        // 서버 travel·move 가 마지막으로 낸 충돌
        put("Entity#horizontalCollision", p -> p.motion().horizontalCollision(),
                (p, v) -> p.motion().setCollision((Boolean) v, p.motion().verticalCollision(), p.motion().verticalCollisionBelow()));
        put("Entity#verticalCollision", p -> p.motion().verticalCollision(),
                (p, v) -> p.motion().setCollision(p.motion().horizontalCollision(), (Boolean) v, p.motion().verticalCollisionBelow()));
        put("Entity#verticalCollisionBelow", p -> p.motion().verticalCollisionBelow(),
                (p, v) -> p.motion().setCollision(p.motion().horizontalCollision(), p.motion().verticalCollision(), (Boolean) v));
        put("Entity#wasOnFire", Player::isOnFire, null);
        put("Entity#noPhysics", Player::isSpectator, null);   // Player.tick: noPhysics = isSpectator()
        for (var slot : org.domi.furnace.server.entity.EquipmentSlot.values()) {
            put("LivingEntity#lastEquipment/" + slot.name(), p -> ApiConvert.item(p.lastEquipment(slot)),
                    (p, v) -> p.lastEquipment(slot, ApiConvert.item((org.domi.furnace.api.item.ItemStack) v)));
        }
        put("LivingEntity#absorptionAmount", p -> p.vitals().absorption(), (p, v) -> p.vitals().setAbsorption((Float) v));
        put("Entity#lastDamageCancelled", p -> p.lastDamageCancelled, (p, v) -> p.lastDamageCancelled = (Boolean) v);
        put("Entity#preserveMotion", p -> false, null);   // 접속할 때 이미 한 번 자리를 잡았다
        put("Entity#pluginRemoved", p -> false, null);   // Paper 도 플레이어는 remove 로 못 지운다
        put("LivingEntity#attributesToSync", p -> CommonNamedFields.names(p.attributes().pendingSync()), (p, v) -> p.attributes().pendingSync(CommonNamedFields.attributes(v)));
        put("LivingEntity#attributesToUpdate", p -> CommonNamedFields.names(p.attributes().pendingUpdate()), (p, v) -> p.attributes().pendingUpdate(CommonNamedFields.attributes(v)));
        put("LivingEntity#dirtyAttribute", p -> null, (p, v) -> CommonNamedFields.attributes(v).forEach(p.attributes()::markDirty));
        put("LivingEntity#activeLocationEffects", p -> CommonNamedFields.join(org.domi.furnace.server.entity.PlayerLocationEffects.describe(p)), null);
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
        put("LivingEntity#health", p -> p.vitals().health(), (p, v) -> p.vitals().setHealthValue((Float) v));
        put("LivingEntity#effectsDirty", p -> false, (p, v) -> java.util.Objects.requireNonNull((Boolean) v));   // 플레이어의 투명·발광은 물을 때마다 효과에서 계산한다 — 늦게 맞출 것이 없다
        put("LivingEntity#fallFlyTicks", p -> p.fallFlyTicks, (p, v) -> p.fallFlyTicks = (Integer) v);
        put("LivingEntity#swimAmount", p -> p.swimAmount, (p, v) -> p.swimAmount = (Float) v);
        put("LivingEntity#swimAmountO", p -> p.swimAmountO, (p, v) -> p.swimAmountO = (Float) v);
        put("LivingEntity#eatStartTime", p -> p.eatStartTime, (p, v) -> p.eatStartTime = (Long) v);
        put("LivingEntity#totalEatTimeTicks", p -> p.totalEatTimeTicks, (p, v) -> p.totalEatTimeTicks = (Integer) v);
        put("LivingEntity#autoSpinAttackTicks", p -> p.autoSpinAttackTicks, (p, v) -> p.autoSpinAttackTicks = (Integer) v);
        put("LivingEntity#autoSpinAttackDmg", p -> p.autoSpinAttackDmg, (p, v) -> p.autoSpinAttackDmg = (Float) v);
        put("LivingEntity#autoSpinAttackItemStack", p -> p.autoSpinAttackItem == null ? null : ApiConvert.item(p.autoSpinAttackItem),
                (p, v) -> p.autoSpinAttackItem = v == null ? null : ApiConvert.item((org.domi.furnace.api.item.ItemStack) v));
        put("ServerPlayer#isChangingDimension", p -> p.changingDimension, (p, v) -> p.changingDimension = (Boolean) v);
        // 던져 둔 낚시찌: 쓰기는 이 플레이어의 레벨이 보는 낚시찌만
        put("Player#fishing", p -> p.fishing == null ? null : p.fishing.uuid(), (p, v) -> {
            Object hook = v == null || p.currentLevel == null ? null : p.currentLevel.entities().get((java.util.UUID) v);
            if (v != null && !(hook instanceof org.domi.furnace.server.entity.FishingHook)) throw new IllegalArgumentException("Player#fishing: no fishing hook " + v + " in this region");
            p.fishing = (org.domi.furnace.server.entity.FishingHook) hook;
        });
        put("ServerPlayer#clientBrandName", Player::clientBrand, (p, v) -> p.clientBrand((String) v));
        put("ServerPlayer#lastClientInput", Player::clientInput, (p, v) -> p.setClientInput((Integer) v));
        put("ServerPlayer#enderPearls", p -> p.enderPearls().stream().map(org.domi.furnace.server.entity.Entity::uuid).toList(), (p, v) -> p.setEnderPearls(uuids(v)));
        put("ServerPlayer#wonGame", p -> p.wonGame, (p, v) -> p.wonGame = (Boolean) v);
        put("ServerPlayer#enteredNetherPosition", p -> p.enteredNetherPosition == null ? null : p.enteredNetherPosition.clone(),
                (p, v) -> p.enteredNetherPosition = v == null ? null : ((double[]) v).clone());
        // 마지막으로 클라이언트에 보낸 값(다른 값을 쓰면 다음 틱에 다시 보낸다)·되살아날 때 줄 경험치
        for (String n : new String[] {"lastSentHealth", "lastSentFood", "lastSentExp", "newExp", "newLevel", "newTotalExp"}) {
            own("ServerPlayer#" + n, Player::vitals, PlayerVitals.class, n);
        }
        own("ServerPlayer#keepLevel", Player::vitals, PlayerVitals.class, "keepLevelOnRespawn");
        put("ServerPlayer#spawnExtraParticlesOnFall", p -> p.vitals().spawnExtraParticlesOnFall(), (p, v) -> p.vitals().setSpawnExtraParticlesOnFall((Boolean) v));
        own("Player#wasUnderwater", Player::vitals, PlayerVitals.class, "wasUnderwater");
        own("Player#reducedDebugInfo", Player::vitals, PlayerVitals.class, "reducedDebugInfo");
        put("Player#flyingFallDamage", p -> p.vitals().flyingFallDamage(), (p, v) -> p.vitals().setFlyingFallDamage((Boolean) v));   // null 은 NOT_SET
        put("Player#currentImpulseImpactPos", p -> p.vitals().currentImpulsePos(), (p, v) -> p.vitals().setCurrentImpulsePos((double[]) v));
        put("Player#currentExplosionCause", p -> p.vitals().currentImpulseCauseId(),   // 이 region 이 못 보는 엔티티는 비움(낚싯바늘의 hookedIn 과 같다)
                (p, v) -> p.vitals().setCurrentImpulseCause(v != null && p.currentLevel.getTargetableByUuid((java.util.UUID) v)
                        instanceof org.domi.furnace.server.entity.Entity e ? e : null));
        own("ServerPlayer#containerCounter", p -> p, Player.class, "containerCounter");
        own("ServerPlayer#timeOffset", p -> p, Player.class, "timeOffset");
        own("ServerPlayer#relativeTime", p -> p, Player.class, "relativeTime");
        own("ServerPlayer#pluginRainPosition", p -> p, Player.class, "pluginRainPosition");
        own("ServerPlayer#pluginRainPositionPrevious", p -> p, Player.class, "pluginRainPositionPrevious");
        put("ServerPlayer#lastKnownClientMovement", Player::knownMovement, (p, v) -> p.setKnownMovement((double[]) v));
        // 발전 과제의 시작 자리들(없으면 null)
        own("ServerPlayer#levitationStartPos", Player::advancements, PlayerAdvancements.class, "levitationStart");
        own("ServerPlayer#levitationStartTime", Player::advancements, PlayerAdvancements.class, "levitationStartTick");
        own("ServerPlayer#startingToFallPosition", Player::advancements, PlayerAdvancements.class, "fallStart");
        own("ServerPlayer#enteredLavaOnVehiclePosition", Player::advancements, PlayerAdvancements.class, "lavaStart");
        // ServerPlayer#restoreFrom 이 옮기는 점수와 스킨 부위(바뀌면 다음 틱에 보는 사람에게 간다)
        // 속성 기본값을 바꾼 바로 뒤에 체력을 넣을 때: 최대 체력 입력을 다음 틱을 기다리지 않고 지금 맞춘다
        put("Player#syncAttributes", p -> null, (p, v) -> p.syncAttributes());
        put("Player#score", p -> p.vitals().score(), (p, v) -> p.vitals().setScore((Integer) v));
        put("Player#skinParts", Player::skinPartsBits, (p, v) -> p.clientOptions((Integer) v, p.mainArm()));
        // 워든 경고 추적
        put("WardenSpawnTracker#ticksSinceLastWarning", p -> p.wardenSpawnTracker().ticksSinceLastWarning(), (p, v) -> p.wardenSpawnTracker().ticksSinceLastWarning((Integer) v));
        put("WardenSpawnTracker#warningLevel", p -> p.wardenSpawnTracker().getWarningLevel(), (p, v) -> p.wardenSpawnTracker().setWarningLevel((Integer) v));
        put("WardenSpawnTracker#cooldownTicks", p -> p.wardenSpawnTracker().cooldownTicks(), (p, v) -> p.wardenSpawnTracker().cooldownTicks((Integer) v));
        // 허기(FoodData): 바닐라 필드에 바로 넣는 것과 같다(자르지 않는다)
        for (String n : new String[] {"foodLevel", "saturationLevel", "exhaustionLevel", "tickTimer", "lastFoodLevel", "saturatedRegenRate", "unsaturatedRegenRate", "starvationRate"}) {
            own("FoodData#" + n, p -> p.vitals().foodData(), org.domi.furnace.server.entity.FoodData.class, n);
        }
        // 게임 모드·블록 캐기(ServerPlayerGameMode)
        put("ServerPlayerGameMode#gameModeForPlayer", p -> p.vitals().gameMode().name(), (p, v) -> p.vitals().setGameModeRaw(GameMode.valueOf((String) v)));
        put("ServerPlayerGameMode#previousGameModeForPlayer", p -> p.vitals().previousGameMode() == null ? null : p.vitals().previousGameMode().name(),
                (p, v) -> p.vitals().setPreviousGameModeRaw(v == null ? null : GameMode.valueOf((String) v)));
        for (String n : new String[] {"gameTicks", "isDestroyingBlock", "destroyProgressStart", "destroyPos", "hasDelayedDestroy", "delayedDestroyPos", "delayedTickStart",
                "lastSentState"}) {
            own("ServerPlayerGameMode#" + n, Player::breaking, BlockBreaking.class, n);
        }
    }

    /** 서버 객체(플레이어의 상태·발전 과제·블록 캐기)의 필드 하나를 그대로 읽고 쓴다. 자리 배열은 사본, 블록 자리는 API 의 {@code BlockPos}. */
    private static <T> void own(String key, Function<Player, T> holder, Class<T> type, String field) {
        java.lang.invoke.VarHandle h;
        try {
            var f = type.getDeclaredField(field);
            h = java.lang.invoke.MethodHandles.privateLookupIn(type, java.lang.invoke.MethodHandles.lookup()).unreflectVarHandle(f);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
        boolean pos = h.varType() == Pos.class;
        put(key, p -> {
            T o = holder.apply(p);
            if (o == null) return h.varType() == int.class ? (Object) 0 : null;   // 발전 과제를 안 읽은 서버(시험): 시작 자리 없음
            Object v;
            synchronized (o) { v = h.get(o); }
            return v instanceof double[] d ? d.clone() : v instanceof Pos b ? new org.domi.furnace.api.world.BlockPos(b.x(), b.y(), b.z()) : v;
        }, (p, v) -> {
            Object raw = v instanceof double[] d ? d.clone() : pos ? pos((org.domi.furnace.api.world.BlockPos) v) : v;
            T o = holder.apply(p);
            if (o == null && raw == null) return;
            if (o == null) throw new IllegalArgumentException(key + ": this server has no advancements");
            synchronized (o) { h.set(o, raw); }
        });
    }

    private static Pos pos(org.domi.furnace.api.world.BlockPos b) { return new Pos(b.x(), b.y(), b.z()); }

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
