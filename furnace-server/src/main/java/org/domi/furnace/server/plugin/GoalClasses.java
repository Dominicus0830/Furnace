// 서버 목표 클래스 → 가장 가까운 바닐라 목표 클래스 이름(몹 목표 설계 M1). 호환 계층이 그 이름의 NMS 모양 객체를 만든다
// (instanceof TemptGoal 이 바닐라와 같게). 몹 안쪽 목표(여우 딸기 먹기 등)는 이식한 부모(MoveToBlockGoal…)로 올라간다.
package org.domi.furnace.server.plugin;

import java.util.Map;
import org.domi.furnace.server.entity.ai.goal.*;

final class GoalClasses {

    private GoalClasses() {}

    private static final String P = "net.minecraft.world.entity.ai.goal.";
    private static final String T = P + "target.";

    /** 이식한 목표 클래스(서버 ai.goal 패키지) → 바닐라 이름. 서버 이름이 다른 것(LookAtMobGoal·SitWhenOrderedToDoGoal)도 여기서 맞춘다. */
    private static final Map<Class<?>, String> PORTED = Map.ofEntries(
            Map.entry(AvoidEntityGoal.class, P + "AvoidEntityGoal"),
            Map.entry(BegGoal.class, P + "BegGoal"),
            Map.entry(BreakDoorGoal.class, P + "BreakDoorGoal"),
            Map.entry(BreathAirGoal.class, P + "BreathAirGoal"),
            Map.entry(BreedGoal.class, P + "BreedGoal"),
            Map.entry(ClimbOnTopOfPowderSnowGoal.class, P + "ClimbOnTopOfPowderSnowGoal"),
            Map.entry(DoorInteractGoal.class, P + "DoorInteractGoal"),
            Map.entry(EatBlockGoal.class, P + "EatBlockGoal"),
            Map.entry(FleeSunGoal.class, P + "FleeSunGoal"),
            Map.entry(FloatGoal.class, P + "FloatGoal"),
            Map.entry(FollowFlockLeaderGoal.class, P + "FollowFlockLeaderGoal"),
            Map.entry(FollowMobGoal.class, P + "FollowMobGoal"),
            Map.entry(FollowOwnerGoal.class, P + "FollowOwnerGoal"),
            Map.entry(FollowParentGoal.class, P + "FollowParentGoal"),
            Map.entry(HurtByTargetGoal.class, T + "HurtByTargetGoal"),
            Map.entry(InteractGoal.class, P + "InteractGoal"),
            Map.entry(LeapAtTargetGoal.class, P + "LeapAtTargetGoal"),
            Map.entry(LlamaFollowCaravanGoal.class, P + "LlamaFollowCaravanGoal"),
            Map.entry(LookAtMobGoal.class, P + "LookAtPlayerGoal"),
            Map.entry(LookAtPlayerGoal.class, P + "LookAtPlayerGoal"),
            Map.entry(LookAtTradingPlayerGoal.class, P + "LookAtTradingPlayerGoal"),
            Map.entry(MeleeAttackGoal.class, P + "MeleeAttackGoal"),
            Map.entry(MoveThroughVillageGoal.class, P + "MoveThroughVillageGoal"),
            Map.entry(MoveToBlockGoal.class, P + "MoveToBlockGoal"),
            Map.entry(MoveTowardsRestrictionGoal.class, P + "MoveTowardsRestrictionGoal"),
            Map.entry(MoveTowardsTargetGoal.class, P + "MoveTowardsTargetGoal"),
            Map.entry(NearestAttackableTargetGoal.class, T + "NearestAttackableTargetGoal"),
            Map.entry(NonTameRandomTargetGoal.class, T + "NonTameRandomTargetGoal"),
            Map.entry(OcelotAttackGoal.class, P + "OcelotAttackGoal"),
            Map.entry(OpenDoorGoal.class, P + "OpenDoorGoal"),
            Map.entry(OwnerHurtByTargetGoal.class, T + "OwnerHurtByTargetGoal"),
            Map.entry(OwnerHurtTargetGoal.class, T + "OwnerHurtTargetGoal"),
            Map.entry(PanicGoal.class, P + "PanicGoal"),
            Map.entry(RandomLookAroundGoal.class, P + "RandomLookAroundGoal"),
            Map.entry(RandomStandGoal.class, P + "RandomStandGoal"),
            Map.entry(RandomStrollGoal.class, P + "RandomStrollGoal"),
            Map.entry(RandomSwimmingGoal.class, P + "RandomSwimmingGoal"),
            Map.entry(RangedAttackGoal.class, P + "RangedAttackGoal"),
            Map.entry(RangedBowAttackGoal.class, P + "RangedBowAttackGoal"),
            Map.entry(RangedCrossbowAttackGoal.class, P + "RangedCrossbowAttackGoal"),
            Map.entry(RemoveBlockGoal.class, P + "RemoveBlockGoal"),
            Map.entry(ResetUniversalAngerTargetGoal.class, T + "ResetUniversalAngerTargetGoal"),
            Map.entry(RestrictSunGoal.class, P + "RestrictSunGoal"),
            Map.entry(RunAroundLikeCrazyGoal.class, P + "RunAroundLikeCrazyGoal"),
            Map.entry(SitWhenOrderedToDoGoal.class, P + "SitWhenOrderedToGoal"),
            Map.entry(StrollThroughVillageGoal.class, P + "StrollThroughVillageGoal"),
            Map.entry(SwellGoal.class, P + "SwellGoal"),
            Map.entry(TargetGoal.class, T + "TargetGoal"),
            Map.entry(TemptGoal.class, P + "TemptGoal"),
            Map.entry(TradeWithPlayerGoal.class, P + "TradeWithPlayerGoal"),
            Map.entry(TryFindWaterGoal.class, P + "TryFindWaterGoal"),
            Map.entry(UseItemGoal.class, P + "UseItemGoal"),
            Map.entry(WaterAvoidingRandomFlyingGoal.class, P + "WaterAvoidingRandomFlyingGoal"),
            Map.entry(WaterAvoidingRandomStrollGoal.class, P + "WaterAvoidingRandomStrollGoal"),
            Map.entry(ZombieAttackGoal.class, P + "ZombieAttackGoal"));

    /** 몹이 필드로 쥐는 자기만의 목표(서버 안쪽 클래스 이름 → 바닐라 클래스): 플러그인 몸통이 그 형으로 필드를 읽으므로 그 클래스의 shim 으로 보인다. */
    private static final Map<String, String> MOB_OWN = Map.ofEntries(
            java.util.Map.entry("org.domi.furnace.server.entity.SkeletonHorse$TrapGoal", "net.minecraft.world.entity.animal.horse.SkeletonTrapGoal"),
            own("Bee$BeePollinateGoal", "animal.Bee$BeePollinateGoal"),
            own("Bee$BeeGoToHiveGoal", "animal.Bee$BeeGoToHiveGoal"),
            own("Bee$BeeGoToKnownFlowerGoal", "animal.Bee$BeeGoToKnownFlowerGoal"),
            own("Panda$PandaLookAtPlayerGoal", "animal.Panda$PandaLookAtPlayerGoal"),
            own("Ocelot$OcelotTemptGoal", "animal.Ocelot$OcelotTemptGoal"),
            own("Ocelot$OcelotAvoidEntityGoal", "animal.Ocelot$OcelotAvoidEntityGoal"),
            own("Cat$CatAvoidEntityGoal", "animal.Cat$CatAvoidEntityGoal"),
            own("Silverfish$SilverfishWakeUpFriendsGoal", "monster.Silverfish$SilverfishWakeUpFriendsGoal"),
            own("Guardian$GuardianAttackGoal", "monster.Guardian$GuardianAttackGoal"),
            own("Witch$NearestAttackableWitchTargetGoal", "ai.goal.target.NearestAttackableWitchTargetGoal"),
            own("Witch$NearestHealableRaiderTargetGoal", "ai.goal.target.NearestHealableRaiderTargetGoal"));

    /** 서버 몹의 안쪽 목표 → 바닐라 이름(둘 다 엔티티 패키지 아래의 이름). */
    private static Map.Entry<String, String> own(String server, String vanilla) {
        return Map.entry("org.domi.furnace.server.entity." + server, "net.minecraft.world.entity." + vanilla);
    }

    private static final ClassValue<String> BY_CLASS = new ClassValue<>() {
        @Override
        protected String computeValue(Class<?> c) {
            if (org.domi.furnace.server.entity.ai.WrappedGoal.class.isAssignableFrom(c)) return P + "WrappedGoal";
            for (Class<?> k = c; k != null; k = k.getSuperclass()) {
                String n = PORTED.get(k);
                if (n == null) n = MOB_OWN.get(k.getName());
                if (n != null) return n;
            }
            return P + "Goal";   // 이식한 부모가 없는 몹 안쪽 목표 — 호환 계층이 바닐라 Goal 모양으로 보인다
        }
    };

    static String vanillaName(Class<?> serverGoalClass) { return BY_CLASS.get(serverGoalClass); }

    /**
     * 바닐라에서 클래스 이름이 다른 서버 목표(서버 클래스 이름 → Mojang 이름, 몹 안쪽은 {@code 바깥$안쪽}). 바닐라에 없는 서버 하위 클래스(바닐라는 그 목표를
     * 그대로 쓴다)는 바닐라 클래스로, 바닐라의 이름 없는 클래스는 그 번호로 적는다.
     */
    private static final Map<String, String> RENAMED = Map.ofEntries(
            renamed("ai.goal.SitWhenOrderedToDoGoal", "SitWhenOrderedToGoal"),
            renamed("ai.goal.LookAtMobGoal", "LookAtPlayerGoal"),
            renamed("Shulker$ShulkerNearestAttackableTargetGoal", "Shulker$ShulkerNearestAttackGoal"),
            renamed("Fox$EatBerriesGoal", "Fox$FoxEatBerriesGoal"),
            renamed("AbstractSkeleton$1", "AbstractSkeleton$1"),
            renamed("Cat$CatNonTameTarget", "NonTameRandomTargetGoal"),
            renamed("Cat$CatLieOnBedGoal", "CatLieOnBedGoal"),
            renamed("Cat$CatSitOnBlockGoal", "CatSitOnBlockGoal"),
            renamed("Dolphin$DolphinJumpGoal", "DolphinJumpGoal"),
            renamed("Dolphin$FollowBoatGoal", "FollowBoatGoal"),
            renamed("Enderman$EndermanLeaveBlockGoal", "EnderMan$EndermanLeaveBlockGoal"),
            renamed("Enderman$EndermanLookForPlayerGoal", "EnderMan$EndermanLookForPlayerGoal"),
            renamed("Enderman$EndermanTakeBlockGoal", "EnderMan$EndermanTakeBlockGoal"),
            renamed("IronGolem$DefendVillageTargetGoal", "DefendVillageTargetGoal"),
            renamed("IronGolem$GolemRandomStrollInVillageGoal", "GolemRandomStrollInVillageGoal"),
            renamed("IronGolem$MoveBackToVillageGoal", "MoveBackToVillageGoal"),
            renamed("IronGolem$OfferFlowerGoal", "OfferFlowerGoal"),
            renamed("Parrot$LandOnOwnersShoulderGoal", "LandOnOwnersShoulderGoal"),
            renamed("Raider$LongDistancePatrolGoal", "PatrollingMonster$LongDistancePatrolGoal"),
            renamed("Raider$PathfindToRaidGoal", "PathfindToRaidGoal"),
            renamed("TraderLlama$DefendWanderingTraderGoal", "TraderLlama$TraderLlamaDefendWanderingTraderGoal"),
            renamed("SkeletonHorse$TrapGoal", "SkeletonTrapGoal"),
            renamed("Witch$NearestAttackableWitchTargetGoal", "NearestAttackableWitchTargetGoal"),
            renamed("Witch$NearestHealableRaiderTargetGoal", "NearestHealableRaiderTargetGoal"));

    private static Map.Entry<String, String> renamed(String server, String vanilla) { return Map.entry("org.domi.furnace.server.entity." + server, vanilla); }

    private static final ClassValue<String> EXACT = new ClassValue<>() {
        @Override
        protected String computeValue(Class<?> c) {
            String r = RENAMED.get(c.getName());
            if (r != null) return r;
            if (c.isAnonymousClass()) return get(c.getSuperclass());   // 바닐라는 부모 클래스를 그대로 쓴다
            Class<?> outer = c.getEnclosingClass();
            return outer == null ? c.getSimpleName() : outer.getSimpleName() + "$" + c.getSimpleName();
        }
    };

    /** 서버 목표 클래스의 바닐라 이름 그대로(패키지 없이 — Paper 목표 이름표 {@code MobGoalHelper#getUsableName} 의 재료). */
    static String exactName(Class<?> serverGoalClass) { return EXACT.get(serverGoalClass); }

    /** 시험용: 이름을 바꾼 서버 클래스 이름들. */
    static java.util.Set<String> renamedClasses() { return RENAMED.keySet(); }

    /** 이식한 목표 클래스 수(시험이 서버 ai.goal 패키지 전부를 덮는지 본다). */
    static int portedCount() { return PORTED.size(); }
}
