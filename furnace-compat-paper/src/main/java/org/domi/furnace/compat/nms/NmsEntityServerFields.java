package org.domi.furnace.compat.nms;

/**
 * 서버 칸으로 잇는 엔티티 필드 가운데 필드 짝 증명기(tools/runner/proof/FieldProof.java)가 스스로 증명하지 못하는 것(2026-12-22).
 * 증명기는 원시형·UUID·열거형이고 두 쪽의 쓰는 메서드·쓰는 값 모양이 똑같은 칸만 증명한다. 여기 있는 칸은 형이 바뀌는 값(위치·벡터·방향·엔티티·몹 목표·피해 원인)이거나,
 * 서버가 같은 일을 다른 모양으로 적은 칸이라 Paper 바이트코드와 서버 소스를 사람이 견줘 이었다. 칸마다의 까닭:
 * docs/feature-parity/context-notes/2026-12-22-unproven-field-pairs.md. 새 줄은 먼저 증명기를 돌려 보고 못 하는 것만, 까닭을 적고 넣는다.
 * 열쇠가 서버 칸으로 풀리는지는 NmsEntityNamedFieldTest 가 본다.
 */
public final class NmsEntityServerFields {

    private NmsEntityServerFields() {}

    // Guardian
    public static net.minecraft.world.entity.ai.goal.RandomStrollGoal guardianRandomStrollGoal(net.minecraft.world.entity.monster.Guardian self) { return NmsEntityFields.namedGoal(self, "Guardian#randomStrollGoal", net.minecraft.world.entity.ai.goal.RandomStrollGoal.class); }

    public static void guardianRandomStrollGoal(net.minecraft.world.entity.monster.Guardian self, net.minecraft.world.entity.ai.goal.RandomStrollGoal value) { NmsEntityFields.setNamedGoal(self, "Guardian#randomStrollGoal", value); }

    // WanderingTrader
    public static net.minecraft.core.BlockPos wanderingTraderWanderTarget(net.minecraft.world.entity.npc.WanderingTrader self) { return NmsEntityFields.namedBlockPos(self, "WanderingTrader#wanderTarget"); }

    public static void wanderingTraderWanderTarget(net.minecraft.world.entity.npc.WanderingTrader self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "WanderingTrader#wanderTarget", value); }

    public static boolean wanderingTraderCanDrinkMilk(net.minecraft.world.entity.npc.WanderingTrader self) { return (Boolean) NmsEntityFields.named(self, "WanderingTrader#canDrinkMilk"); }

    public static void wanderingTraderCanDrinkMilk(net.minecraft.world.entity.npc.WanderingTrader self, boolean value) { NmsEntityFields.setNamed(self, "WanderingTrader#canDrinkMilk", value); }

    public static boolean wanderingTraderCanDrinkPotion(net.minecraft.world.entity.npc.WanderingTrader self) { return (Boolean) NmsEntityFields.named(self, "WanderingTrader#canDrinkPotion"); }

    public static void wanderingTraderCanDrinkPotion(net.minecraft.world.entity.npc.WanderingTrader self, boolean value) { NmsEntityFields.setNamed(self, "WanderingTrader#canDrinkPotion", value); }

    // Projectile
    public static net.minecraft.world.entity.Entity projectileLastDeflectedBy(net.minecraft.world.entity.projectile.Projectile self) { return NmsEntityFields.namedEntity(self, "Projectile#lastDeflectedBy", net.minecraft.world.entity.Entity.class); }

    public static void projectileLastDeflectedBy(net.minecraft.world.entity.projectile.Projectile self, net.minecraft.world.entity.Entity value) { NmsEntityFields.setNamedEntity(self, "Projectile#lastDeflectedBy", value); }

    // Villager
    public static net.minecraft.world.entity.player.Player villagerLastTradedPlayer(net.minecraft.world.entity.npc.Villager self) { return NmsEntityFields.namedEntity(self, "Villager#lastTradedPlayer", net.minecraft.world.entity.player.Player.class); }

    public static void villagerLastTradedPlayer(net.minecraft.world.entity.npc.Villager self, net.minecraft.world.entity.player.Player value) { NmsEntityFields.setNamedEntity(self, "Villager#lastTradedPlayer", value); }

    public static boolean villagerIncreaseProfessionLevelOnUpdate(net.minecraft.world.entity.npc.Villager self) { return (Boolean) NmsEntityFields.named(self, "Villager#increaseProfessionLevelOnUpdate"); }

    public static void villagerIncreaseProfessionLevelOnUpdate(net.minecraft.world.entity.npc.Villager self, boolean value) { NmsEntityFields.setNamed(self, "Villager#increaseProfessionLevelOnUpdate", value); }

    // AbstractSchoolingFish
    public static net.minecraft.world.entity.animal.AbstractSchoolingFish abstractSchoolingFishLeader(net.minecraft.world.entity.animal.AbstractSchoolingFish self) { return NmsEntityFields.namedEntity(self, "AbstractSchoolingFish#leader", net.minecraft.world.entity.animal.AbstractSchoolingFish.class); }

    public static void abstractSchoolingFishLeader(net.minecraft.world.entity.animal.AbstractSchoolingFish self, net.minecraft.world.entity.animal.AbstractSchoolingFish value) { NmsEntityFields.setNamedEntity(self, "AbstractSchoolingFish#leader", value); }

    // Allay
    public static net.minecraft.core.BlockPos allayJukeboxPos(net.minecraft.world.entity.animal.allay.Allay self) { return NmsEntityFields.namedBlockPos(self, "Allay#jukeboxPos"); }

    public static void allayJukeboxPos(net.minecraft.world.entity.animal.allay.Allay self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "Allay#jukeboxPos", value); }

    // Boat
    public static boolean boatIsAboveBubbleColumn(net.minecraft.world.entity.vehicle.AbstractBoat self) { return (Boolean) NmsEntityFields.named(self, "Boat#isAboveBubbleColumn"); }

    public static void boatIsAboveBubbleColumn(net.minecraft.world.entity.vehicle.AbstractBoat self, boolean value) { NmsEntityFields.setNamed(self, "Boat#isAboveBubbleColumn", value); }

    // EvokerFangs
    public static net.minecraft.world.entity.LivingEntity evokerFangsOwner(net.minecraft.world.entity.projectile.EvokerFangs self) { return NmsEntityFields.namedEntity(self, "EvokerFangs#owner", net.minecraft.world.entity.LivingEntity.class); }

    public static void evokerFangsOwner(net.minecraft.world.entity.projectile.EvokerFangs self, net.minecraft.world.entity.LivingEntity value) { NmsEntityFields.setNamedEntity(self, "EvokerFangs#owner", value); }

    public static int evokerFangsLifeTicks(net.minecraft.world.entity.projectile.EvokerFangs self) { return (Integer) NmsEntityFields.named(self, "EvokerFangs#lifeTicks"); }

    public static void evokerFangsLifeTicks(net.minecraft.world.entity.projectile.EvokerFangs self, int value) { NmsEntityFields.setNamed(self, "EvokerFangs#lifeTicks", value); }

    // Panda
    public static float pandaSitAmount(net.minecraft.world.entity.animal.Panda self) { return (Float) NmsEntityFields.named(self, "Panda#sitAmount"); }

    public static void pandaSitAmount(net.minecraft.world.entity.animal.Panda self, float value) { NmsEntityFields.setNamed(self, "Panda#sitAmount", value); }

    // ExperienceOrb
    public static net.minecraft.world.entity.player.Player experienceOrbFollowingPlayer(net.minecraft.world.entity.ExperienceOrb self) { return NmsEntityFields.namedEntity(self, "ExperienceOrb#followingPlayer", net.minecraft.world.entity.player.Player.class); }

    public static void experienceOrbFollowingPlayer(net.minecraft.world.entity.ExperienceOrb self, net.minecraft.world.entity.player.Player value) { NmsEntityFields.setNamedEntity(self, "ExperienceOrb#followingPlayer", value); }

    // EyeOfEnder
    public static int eyeOfEnderLife(net.minecraft.world.entity.projectile.EyeOfEnder self) { return (Integer) NmsEntityFields.named(self, "EyeOfEnder#life"); }

    public static void eyeOfEnderLife(net.minecraft.world.entity.projectile.EyeOfEnder self, int value) { NmsEntityFields.setNamed(self, "EyeOfEnder#life", value); }

    public static boolean eyeOfEnderSurviveAfterDeath(net.minecraft.world.entity.projectile.EyeOfEnder self) { return (Boolean) NmsEntityFields.named(self, "EyeOfEnder#surviveAfterDeath"); }

    public static void eyeOfEnderSurviveAfterDeath(net.minecraft.world.entity.projectile.EyeOfEnder self, boolean value) { NmsEntityFields.setNamed(self, "EyeOfEnder#surviveAfterDeath", value); }

    // ZombifiedPiglin
    public static net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal zombifiedPiglinPathfinderGoalHurtByTarget(net.minecraft.world.entity.monster.ZombifiedPiglin self) { return NmsEntityFields.namedGoal(self, "ZombifiedPiglin#pathfinderGoalHurtByTarget", net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal.class); }

    public static void zombifiedPiglinPathfinderGoalHurtByTarget(net.minecraft.world.entity.monster.ZombifiedPiglin self, net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal value) { NmsEntityFields.setNamedGoal(self, "ZombifiedPiglin#pathfinderGoalHurtByTarget", value); }

    // ShulkerBullet
    public static net.minecraft.world.entity.Entity shulkerBulletFinalTarget(net.minecraft.world.entity.projectile.ShulkerBullet self) { return NmsEntityFields.namedEntity(self, "ShulkerBullet#finalTarget", net.minecraft.world.entity.Entity.class); }

    public static void shulkerBulletFinalTarget(net.minecraft.world.entity.projectile.ShulkerBullet self, net.minecraft.world.entity.Entity value) { NmsEntityFields.setNamedEntity(self, "ShulkerBullet#finalTarget", value); }

    public static double shulkerBulletTargetDeltaX(net.minecraft.world.entity.projectile.ShulkerBullet self) { return (Double) NmsEntityFields.named(self, "ShulkerBullet#targetDeltaX"); }

    public static void shulkerBulletTargetDeltaX(net.minecraft.world.entity.projectile.ShulkerBullet self, double value) { NmsEntityFields.setNamed(self, "ShulkerBullet#targetDeltaX", value); }

    public static double shulkerBulletTargetDeltaY(net.minecraft.world.entity.projectile.ShulkerBullet self) { return (Double) NmsEntityFields.named(self, "ShulkerBullet#targetDeltaY"); }

    public static void shulkerBulletTargetDeltaY(net.minecraft.world.entity.projectile.ShulkerBullet self, double value) { NmsEntityFields.setNamed(self, "ShulkerBullet#targetDeltaY", value); }

    public static double shulkerBulletTargetDeltaZ(net.minecraft.world.entity.projectile.ShulkerBullet self) { return (Double) NmsEntityFields.named(self, "ShulkerBullet#targetDeltaZ"); }

    public static void shulkerBulletTargetDeltaZ(net.minecraft.world.entity.projectile.ShulkerBullet self, double value) { NmsEntityFields.setNamed(self, "ShulkerBullet#targetDeltaZ", value); }

    public static net.minecraft.core.Direction shulkerBulletCurrentMoveDirection(net.minecraft.world.entity.projectile.ShulkerBullet self) { return NmsEntityFields.namedDirection(self, "ShulkerBullet#currentMoveDirection"); }

    public static void shulkerBulletCurrentMoveDirection(net.minecraft.world.entity.projectile.ShulkerBullet self, net.minecraft.core.Direction value) { NmsEntityFields.setNamedDirection(self, "ShulkerBullet#currentMoveDirection", value); }

    // LightningBolt
    public static net.minecraft.server.level.ServerPlayer lightningBoltCause(net.minecraft.world.entity.LightningBolt self) { return NmsEntityFields.namedEntity(self, "LightningBolt#cause", net.minecraft.server.level.ServerPlayer.class); }

    public static void lightningBoltCause(net.minecraft.world.entity.LightningBolt self, net.minecraft.server.level.ServerPlayer value) { NmsEntityFields.setNamedEntity(self, "LightningBolt#cause", value); }

    // Llama
    public static net.minecraft.world.entity.animal.horse.Llama llamaCaravanHead(net.minecraft.world.entity.animal.horse.Llama self) { return NmsEntityFields.namedEntity(self, "Llama#caravanHead", net.minecraft.world.entity.animal.horse.Llama.class); }

    public static void llamaCaravanHead(net.minecraft.world.entity.animal.horse.Llama self, net.minecraft.world.entity.animal.horse.Llama value) { NmsEntityFields.setNamedEntity(self, "Llama#caravanHead", value); }

    public static net.minecraft.world.entity.animal.horse.Llama llamaCaravanTail(net.minecraft.world.entity.animal.horse.Llama self) { return NmsEntityFields.namedEntity(self, "Llama#caravanTail", net.minecraft.world.entity.animal.horse.Llama.class); }

    public static void llamaCaravanTail(net.minecraft.world.entity.animal.horse.Llama self, net.minecraft.world.entity.animal.horse.Llama value) { NmsEntityFields.setNamedEntity(self, "Llama#caravanTail", value); }

    // EnderDragon
    public static net.minecraft.core.BlockPos enderDragonFightOrigin(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return NmsEntityFields.namedBlockPos(self, "EnderDragon#fightOrigin"); }

    public static void enderDragonFightOrigin(net.minecraft.world.entity.boss.enderdragon.EnderDragon self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "EnderDragon#fightOrigin", value); }

    public static net.minecraft.core.BlockPos enderDragonPodium(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return NmsEntityFields.namedBlockPos(self, "EnderDragon#podium"); }

    public static void enderDragonPodium(net.minecraft.world.entity.boss.enderdragon.EnderDragon self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "EnderDragon#podium", value); }

    public static net.minecraft.world.entity.boss.enderdragon.EndCrystal enderDragonNearestCrystal(net.minecraft.world.entity.boss.enderdragon.EnderDragon self) { return NmsEntityFields.namedEntity(self, "EnderDragon#nearestCrystal", net.minecraft.world.entity.boss.enderdragon.EndCrystal.class); }

    public static void enderDragonNearestCrystal(net.minecraft.world.entity.boss.enderdragon.EnderDragon self, net.minecraft.world.entity.boss.enderdragon.EndCrystal value) { NmsEntityFields.setNamedEntity(self, "EnderDragon#nearestCrystal", value); }

    // CreakingTransient
    public static net.minecraft.core.BlockPos creakingHome(net.minecraft.world.entity.monster.creaking.CreakingTransient self) { return NmsEntityFields.namedBlockPos(self, "CreakingTransient#homePos"); }

    public static void creakingHome(net.minecraft.world.entity.monster.creaking.CreakingTransient self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "CreakingTransient#homePos", value); }

    // Vex
    public static net.minecraft.core.BlockPos vexBoundOrigin(net.minecraft.world.entity.monster.Vex self) { return NmsEntityFields.namedBlockPos(self, "Vex#boundOrigin"); }

    public static void vexBoundOrigin(net.minecraft.world.entity.monster.Vex self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "Vex#boundOrigin", value); }

    // Zombie
    public static boolean zombieCanBreakDoors(net.minecraft.world.entity.monster.Zombie self) { return (Boolean) NmsEntityFields.named(self, "Zombie#canBreakDoors"); }

    public static void zombieCanBreakDoors(net.minecraft.world.entity.monster.Zombie self, boolean value) { NmsEntityFields.setNamed(self, "Zombie#canBreakDoors", value); }

    public static net.minecraft.world.entity.ai.goal.BreakDoorGoal zombieBreakDoorGoal(net.minecraft.world.entity.monster.Zombie self) { return NmsEntityFields.namedGoal(self, "Zombie#breakDoorGoal", net.minecraft.world.entity.ai.goal.BreakDoorGoal.class); }

    // ZombieVillager
    public static java.util.UUID zombieVillagerConversionStarter(net.minecraft.world.entity.monster.ZombieVillager self) { return (java.util.UUID) NmsEntityFields.named(self, "ZombieVillager#conversionStarter"); }

    public static void zombieVillagerConversionStarter(net.minecraft.world.entity.monster.ZombieVillager self, java.util.UUID value) { NmsEntityFields.setNamed(self, "ZombieVillager#conversionStarter", value); }

    public static int zombieVillagerVillagerConversionTime(net.minecraft.world.entity.monster.ZombieVillager self) { return (Integer) NmsEntityFields.named(self, "ZombieVillager#villagerConversionTime"); }

    public static void zombieVillagerVillagerConversionTime(net.minecraft.world.entity.monster.ZombieVillager self, int value) { NmsEntityFields.setNamed(self, "ZombieVillager#villagerConversionTime", value); }

    // Strider
    public static net.minecraft.world.entity.ai.goal.TemptGoal striderTemptGoal(net.minecraft.world.entity.monster.Strider self) { return NmsEntityFields.namedGoal(self, "Strider#temptGoal", net.minecraft.world.entity.ai.goal.TemptGoal.class); }

    public static void striderTemptGoal(net.minecraft.world.entity.monster.Strider self, net.minecraft.world.entity.ai.goal.TemptGoal value) { NmsEntityFields.setNamedGoal(self, "Strider#temptGoal", value); }

    // Parrot
    public static net.minecraft.core.BlockPos parrotJukebox(net.minecraft.world.entity.animal.Parrot self) { return NmsEntityFields.namedBlockPos(self, "Parrot#jukebox"); }

    public static void parrotJukebox(net.minecraft.world.entity.animal.Parrot self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "Parrot#jukebox", value); }

    // Phantom
    public static net.minecraft.core.BlockPos phantomAnchorPoint(net.minecraft.world.entity.monster.Phantom self) { return NmsEntityFields.namedBlockPos(self, "Phantom#anchorPoint"); }

    public static void phantomAnchorPoint(net.minecraft.world.entity.monster.Phantom self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "Phantom#anchorPoint", value); }

    public static net.minecraft.world.phys.Vec3 phantomMoveTargetPoint(net.minecraft.world.entity.monster.Phantom self) { return NmsEntityFields.namedVec3(self, "Phantom#moveTargetPoint"); }

    public static void phantomMoveTargetPoint(net.minecraft.world.entity.monster.Phantom self, net.minecraft.world.phys.Vec3 value) { NmsEntityFields.setNamedVec3(self, "Phantom#moveTargetPoint", value); }

    // AbstractSkeleton
    public static net.minecraft.world.entity.ai.goal.RangedBowAttackGoal abstractSkeletonBowGoal(net.minecraft.world.entity.monster.AbstractSkeleton self) { return NmsEntityFields.namedGoal(self, "AbstractSkeleton#bowGoal", net.minecraft.world.entity.ai.goal.RangedBowAttackGoal.class); }

    public static net.minecraft.world.entity.ai.goal.MeleeAttackGoal abstractSkeletonMeleeGoal(net.minecraft.world.entity.monster.AbstractSkeleton self) { return NmsEntityFields.namedGoal(self, "AbstractSkeleton#meleeGoal", net.minecraft.world.entity.ai.goal.MeleeAttackGoal.class); }

    // AbstractPiglin
    public static int abstractPiglinTimeInOverworld(net.minecraft.world.entity.monster.piglin.AbstractPiglin self) { return (Integer) NmsEntityFields.named(self, "AbstractPiglin#timeInOverworld"); }

    public static void abstractPiglinTimeInOverworld(net.minecraft.world.entity.monster.piglin.AbstractPiglin self, int value) { NmsEntityFields.setNamed(self, "AbstractPiglin#timeInOverworld", value); }

    // Sheep
    public static net.minecraft.world.entity.ai.goal.EatBlockGoal sheepEatBlockGoal(net.minecraft.world.entity.animal.Sheep self) { return NmsEntityFields.namedGoal(self, "Sheep#eatBlockGoal", net.minecraft.world.entity.ai.goal.EatBlockGoal.class); }

    public static void sheepEatBlockGoal(net.minecraft.world.entity.animal.Sheep self, net.minecraft.world.entity.ai.goal.EatBlockGoal value) { NmsEntityFields.setNamedGoal(self, "Sheep#eatBlockGoal", value); }

    // Entity
    public static double entityXOld(net.minecraft.world.entity.Entity self) { return (Double) NmsEntityFields.named(self, "Entity#xOld"); }

    public static void entityXOld(net.minecraft.world.entity.Entity self, double value) { NmsEntityFields.setNamed(self, "Entity#xOld", value); }

    public static double entityYOld(net.minecraft.world.entity.Entity self) { return (Double) NmsEntityFields.named(self, "Entity#yOld"); }

    public static void entityYOld(net.minecraft.world.entity.Entity self, double value) { NmsEntityFields.setNamed(self, "Entity#yOld", value); }

    public static double entityZOld(net.minecraft.world.entity.Entity self) { return (Double) NmsEntityFields.named(self, "Entity#zOld"); }

    public static void entityZOld(net.minecraft.world.entity.Entity self, double value) { NmsEntityFields.setNamed(self, "Entity#zOld", value); }

    public static int entityNumCollisions(net.minecraft.world.entity.Entity self) { return (Integer) NmsEntityFields.named(self, "Entity#numCollisions"); }

    public static void entityNumCollisions(net.minecraft.world.entity.Entity self, int value) { NmsEntityFields.setNamed(self, "Entity#numCollisions", value); }

    /** Paper {@code Entity.preserveMotion}: 다음 {@code moveTo} 한 번은 속도를 남긴다. */
    public static boolean entityPreserveMotion(net.minecraft.world.entity.Entity self) { return (Boolean) NmsEntityFields.named(self, "Entity#preserveMotion"); }

    public static void entityPreserveMotion(net.minecraft.world.entity.Entity self, boolean value) { NmsEntityFields.setNamed(self, "Entity#preserveMotion", value); }

    /** Paper {@code ServerPlayer.clientBrandName}: 클라이언트가 알린 이름(vanilla·fabric …), 아직 모르면 null. */
    public static String playerClientBrandName(net.minecraft.server.level.ServerPlayer self) { return self.getBukkitEntity().getClientBrandName(); }

    public static void playerClientBrandName(net.minecraft.server.level.ServerPlayer self, String value) { NmsEntityFields.setNamed(self, "ServerPlayer#clientBrandName", value); }

    /** Paper {@code EndCrystal.generatedByDragonFight}: 드래곤 싸움이 기둥에 놓은 수정인가. */
    public static boolean endCrystalGeneratedByDragonFight(net.minecraft.world.entity.boss.enderdragon.EndCrystal self) {
        return (Boolean) NmsEntityFields.named(self, "EndCrystal#generatedByDragonFight");
    }

    public static void endCrystalGeneratedByDragonFight(net.minecraft.world.entity.boss.enderdragon.EndCrystal self, boolean value) {
        NmsEntityFields.setNamed(self, "EndCrystal#generatedByDragonFight", value);
    }

    /** Paper {@code Entity.lastDamageCancelled}: 마지막 피해 이벤트가 취소됐나. */
    public static boolean entityLastDamageCancelled(net.minecraft.world.entity.Entity self) { return (Boolean) NmsEntityFields.named(self, "Entity#lastDamageCancelled"); }

    public static void entityLastDamageCancelled(net.minecraft.world.entity.Entity self, boolean value) { NmsEntityFields.setNamed(self, "Entity#lastDamageCancelled", value); }

    public static boolean entityPersistentInvisibility(net.minecraft.world.entity.Entity self) { return (Boolean) NmsEntityFields.named(self, "Entity#persistentInvisibility"); }

    public static void entityPersistentInvisibility(net.minecraft.world.entity.Entity self, boolean value) { NmsEntityFields.setNamed(self, "Entity#persistentInvisibility", value); }

    public static boolean entityVerticalCollisionBelow(net.minecraft.world.entity.Entity self) { return (Boolean) NmsEntityFields.named(self, "Entity#verticalCollisionBelow"); }

    public static void entityVerticalCollisionBelow(net.minecraft.world.entity.Entity self, boolean value) { NmsEntityFields.setNamed(self, "Entity#verticalCollisionBelow", value); }

    public static boolean entityWasOnFire(net.minecraft.world.entity.Entity self) { return (Boolean) NmsEntityFields.named(self, "Entity#wasOnFire"); }

    public static void entityWasOnFire(net.minecraft.world.entity.Entity self, boolean value) { NmsEntityFields.setNamed(self, "Entity#wasOnFire", value); }

    public static boolean entityHasVisualFire(net.minecraft.world.entity.Entity self) { return (Boolean) NmsEntityFields.named(self, "Entity#hasVisualFire"); }

    public static void entityHasVisualFire(net.minecraft.world.entity.Entity self, boolean value) { NmsEntityFields.setNamed(self, "Entity#hasVisualFire", value); }

    public static boolean entityFreezeLocked(net.minecraft.world.entity.Entity self) { return (Boolean) NmsEntityFields.named(self, "Entity#freezeLocked"); }

    public static void entityFreezeLocked(net.minecraft.world.entity.Entity self, boolean value) { NmsEntityFields.setNamed(self, "Entity#freezeLocked", value); }

    public static float entityXRot(net.minecraft.world.entity.Entity self) { return (Float) NmsEntityFields.named(self, "Entity#xRot"); }

    public static void entityXRot(net.minecraft.world.entity.Entity self, float value) { NmsEntityFields.setNamed(self, "Entity#xRot", value); }

    // LivingEntity
    public static net.minecraft.world.entity.player.Player livingEntityLastHurtByPlayer(net.minecraft.world.entity.LivingEntity self) { return NmsEntityFields.namedEntity(self, "LivingEntity#lastHurtByPlayer", net.minecraft.world.entity.player.Player.class); }

    public static void livingEntityLastHurtByPlayer(net.minecraft.world.entity.LivingEntity self, net.minecraft.world.entity.player.Player value) { NmsEntityFields.setNamedEntity(self, "LivingEntity#lastHurtByPlayer", value); }

    public static net.minecraft.world.entity.LivingEntity livingEntityLastHurtByMob(net.minecraft.world.entity.LivingEntity self) { return NmsEntityFields.namedEntity(self, "LivingEntity#lastHurtByMob", net.minecraft.world.entity.LivingEntity.class); }

    public static void livingEntityLastHurtByMob(net.minecraft.world.entity.LivingEntity self, net.minecraft.world.entity.LivingEntity value) { NmsEntityFields.setNamedEntity(self, "LivingEntity#lastHurtByMob", value); }

    public static long livingEntityLastDamageStamp(net.minecraft.world.entity.LivingEntity self) { return (Long) NmsEntityFields.named(self, "LivingEntity#lastDamageStamp"); }

    public static void livingEntityLastDamageStamp(net.minecraft.world.entity.LivingEntity self, long value) { NmsEntityFields.setNamed(self, "LivingEntity#lastDamageStamp", value); }

    public static boolean livingEntitySkipDropExperience(net.minecraft.world.entity.LivingEntity self) { return (Boolean) NmsEntityFields.named(self, "LivingEntity#skipDropExperience"); }

    public static void livingEntitySkipDropExperience(net.minecraft.world.entity.LivingEntity self, boolean value) { NmsEntityFields.setNamed(self, "LivingEntity#skipDropExperience", value); }

    public static net.minecraft.world.damagesource.DamageSource livingEntityLastDamageSource(net.minecraft.world.entity.LivingEntity self) { return NmsEntityFields.namedDamageSource(self, "LivingEntity#lastDamageSource"); }

    public static void livingEntityLastDamageSource(net.minecraft.world.entity.LivingEntity self, net.minecraft.world.damagesource.DamageSource value) { NmsEntityFields.setNamedDamageSource(self, "LivingEntity#lastDamageSource", value); }

    // HangingEntity
    public static net.minecraft.core.Direction hangingEntityDirection(net.minecraft.world.entity.decoration.HangingEntity self) { return NmsEntityFields.namedDirection(self, "HangingEntity#direction"); }

    public static void hangingEntityDirection(net.minecraft.world.entity.decoration.HangingEntity self, net.minecraft.core.Direction value) { NmsEntityFields.setNamedDirection(self, "HangingEntity#direction", value); }

    // ArmorStand
    public static boolean armorStandNoTickEquipmentDirty(net.minecraft.world.entity.decoration.ArmorStand self) { return (Boolean) NmsEntityFields.named(self, "ArmorStand#noTickEquipmentDirty"); }

    public static void armorStandNoTickEquipmentDirty(net.minecraft.world.entity.decoration.ArmorStand self, boolean value) { NmsEntityFields.setNamed(self, "ArmorStand#noTickEquipmentDirty", value); }

    // AreaEffectCloud
    public static net.minecraft.world.entity.LivingEntity areaEffectCloudOwner(net.minecraft.world.entity.AreaEffectCloud self) { return NmsEntityFields.namedEntity(self, "AreaEffectCloud#owner", net.minecraft.world.entity.LivingEntity.class); }

    public static void areaEffectCloudOwner(net.minecraft.world.entity.AreaEffectCloud self, net.minecraft.world.entity.LivingEntity value) { NmsEntityFields.setNamedEntity(self, "AreaEffectCloud#owner", value); }

    // Cat
    public static net.minecraft.world.entity.ai.goal.TemptGoal catTemptGoal(net.minecraft.world.entity.animal.Cat self) { return NmsEntityFields.namedGoal(self, "Cat#temptGoal", net.minecraft.world.entity.ai.goal.TemptGoal.class); }

    public static void catTemptGoal(net.minecraft.world.entity.animal.Cat self, net.minecraft.world.entity.ai.goal.TemptGoal value) { NmsEntityFields.setNamedGoal(self, "Cat#temptGoal", value); }

    // Fox
    public static net.minecraft.world.entity.ai.goal.Goal foxLandTargetGoal(net.minecraft.world.entity.animal.Fox self) { return NmsEntityFields.namedGoal(self, "Fox#landTargetGoal", net.minecraft.world.entity.ai.goal.Goal.class); }

    public static void foxLandTargetGoal(net.minecraft.world.entity.animal.Fox self, net.minecraft.world.entity.ai.goal.Goal value) { NmsEntityFields.setNamedGoal(self, "Fox#landTargetGoal", value); }

    public static net.minecraft.world.entity.ai.goal.Goal foxTurtleEggTargetGoal(net.minecraft.world.entity.animal.Fox self) { return NmsEntityFields.namedGoal(self, "Fox#turtleEggTargetGoal", net.minecraft.world.entity.ai.goal.Goal.class); }

    public static void foxTurtleEggTargetGoal(net.minecraft.world.entity.animal.Fox self, net.minecraft.world.entity.ai.goal.Goal value) { NmsEntityFields.setNamedGoal(self, "Fox#turtleEggTargetGoal", value); }

    public static net.minecraft.world.entity.ai.goal.Goal foxFishTargetGoal(net.minecraft.world.entity.animal.Fox self) { return NmsEntityFields.namedGoal(self, "Fox#fishTargetGoal", net.minecraft.world.entity.ai.goal.Goal.class); }

    public static void foxFishTargetGoal(net.minecraft.world.entity.animal.Fox self, net.minecraft.world.entity.ai.goal.Goal value) { NmsEntityFields.setNamedGoal(self, "Fox#fishTargetGoal", value); }

    // Mob
    public static net.minecraft.core.BlockPos mobRestrictCenter(net.minecraft.world.entity.Mob self) { return NmsEntityFields.namedBlockPos(self, "Mob#restrictCenter"); }

    public static void mobRestrictCenter(net.minecraft.world.entity.Mob self, net.minecraft.core.BlockPos value) { NmsEntityFields.setNamedBlockPos(self, "Mob#restrictCenter", value); }

    // SkeletonHorse
    public static net.minecraft.world.entity.animal.horse.SkeletonTrapGoal skeletonHorseSkeletonTrapGoal(net.minecraft.world.entity.animal.horse.SkeletonHorse self) { return NmsEntityFields.namedGoal(self, "SkeletonHorse#skeletonTrapGoal", net.minecraft.world.entity.animal.horse.SkeletonTrapGoal.class); }

    // AbstractMinecartContainer
    public static int abstractMinecartContainerMaxStack(net.minecraft.world.entity.vehicle.AbstractMinecartContainer self) { return (Integer) NmsEntityFields.named(self, "AbstractMinecartContainer#maxStack"); }

    public static void abstractMinecartContainerMaxStack(net.minecraft.world.entity.vehicle.AbstractMinecartContainer self, int value) { NmsEntityFields.setNamed(self, "AbstractMinecartContainer#maxStack", value); }

    // ChestBoat
    public static int chestBoatMaxStack(net.minecraft.world.entity.vehicle.AbstractChestBoat self) { return (Integer) NmsEntityFields.named(self, "ChestBoat#maxStack"); }

    public static void chestBoatMaxStack(net.minecraft.world.entity.vehicle.AbstractChestBoat self, int value) { NmsEntityFields.setNamed(self, "ChestBoat#maxStack", value); }

    // Sheep
    public static int sheepEatAnimationTick(net.minecraft.world.entity.animal.Sheep self) { return (Integer) NmsEntityFields.named(self, "Sheep#eatAnimationTick"); }

    public static void sheepEatAnimationTick(net.minecraft.world.entity.animal.Sheep self, int value) { NmsEntityFields.setNamed(self, "Sheep#eatAnimationTick", value); }

    // LivingEntity
    public static float livingEntitySwimAmount(net.minecraft.world.entity.LivingEntity self) { return (Float) NmsEntityFields.named(self, "LivingEntity#swimAmount"); }

    public static void livingEntitySwimAmount(net.minecraft.world.entity.LivingEntity self, float value) { NmsEntityFields.setNamed(self, "LivingEntity#swimAmount", value); }

    public static int livingEntityFallFlyTicks(net.minecraft.world.entity.LivingEntity self) { return (Integer) NmsEntityFields.named(self, "LivingEntity#fallFlyTicks"); }

    public static void livingEntityFallFlyTicks(net.minecraft.world.entity.LivingEntity self, int value) { NmsEntityFields.setNamed(self, "LivingEntity#fallFlyTicks", value); }

    // Chicken
    public static float chickenFlap(net.minecraft.world.entity.animal.Chicken self) { return (Float) NmsEntityFields.named(self, "Chicken#flap"); }

    public static void chickenFlap(net.minecraft.world.entity.animal.Chicken self, float value) { NmsEntityFields.setNamed(self, "Chicken#flap", value); }

    public static float chickenFlapSpeed(net.minecraft.world.entity.animal.Chicken self) { return (Float) NmsEntityFields.named(self, "Chicken#flapSpeed"); }

    public static void chickenFlapSpeed(net.minecraft.world.entity.animal.Chicken self, float value) { NmsEntityFields.setNamed(self, "Chicken#flapSpeed", value); }

    public static float chickenFlapping(net.minecraft.world.entity.animal.Chicken self) { return (Float) NmsEntityFields.named(self, "Chicken#flapping"); }

    public static void chickenFlapping(net.minecraft.world.entity.animal.Chicken self, float value) { NmsEntityFields.setNamed(self, "Chicken#flapping", value); }

    // Parrot
    public static float parrotFlap(net.minecraft.world.entity.animal.Parrot self) { return (Float) NmsEntityFields.named(self, "Parrot#flap"); }

    public static void parrotFlap(net.minecraft.world.entity.animal.Parrot self, float value) { NmsEntityFields.setNamed(self, "Parrot#flap", value); }

    public static float parrotOFlap(net.minecraft.world.entity.animal.Parrot self) { return (Float) NmsEntityFields.named(self, "Parrot#oFlap"); }

    public static void parrotOFlap(net.minecraft.world.entity.animal.Parrot self, float value) { NmsEntityFields.setNamed(self, "Parrot#oFlap", value); }

    public static float parrotFlapSpeed(net.minecraft.world.entity.animal.Parrot self) { return (Float) NmsEntityFields.named(self, "Parrot#flapSpeed"); }

    public static void parrotFlapSpeed(net.minecraft.world.entity.animal.Parrot self, float value) { NmsEntityFields.setNamed(self, "Parrot#flapSpeed", value); }

    public static float parrotOFlapSpeed(net.minecraft.world.entity.animal.Parrot self) { return (Float) NmsEntityFields.named(self, "Parrot#oFlapSpeed"); }

    public static void parrotOFlapSpeed(net.minecraft.world.entity.animal.Parrot self, float value) { NmsEntityFields.setNamed(self, "Parrot#oFlapSpeed", value); }

    public static float parrotFlapping(net.minecraft.world.entity.animal.Parrot self) { return (Float) NmsEntityFields.named(self, "Parrot#flapping"); }

    public static void parrotFlapping(net.minecraft.world.entity.animal.Parrot self, float value) { NmsEntityFields.setNamed(self, "Parrot#flapping", value); }

    // ServerPlayer
    public static boolean serverPlayerIsChangingDimension(net.minecraft.server.level.ServerPlayer self) { return (Boolean) NmsEntityFields.named(self, "ServerPlayer#isChangingDimension"); }

    public static void serverPlayerIsChangingDimension(net.minecraft.server.level.ServerPlayer self, boolean value) { NmsEntityFields.setNamed(self, "ServerPlayer#isChangingDimension", value); }

    // ServerPlayer
    public static float serverPlayerLastSentHealth(net.minecraft.server.level.ServerPlayer self) { return (Float) NmsEntityFields.named(self, "ServerPlayer#lastSentHealth"); }

    public static void serverPlayerLastSentHealth(net.minecraft.server.level.ServerPlayer self, float value) { NmsEntityFields.setNamed(self, "ServerPlayer#lastSentHealth", value); }

    public static int serverPlayerLastSentFood(net.minecraft.server.level.ServerPlayer self) { return (Integer) NmsEntityFields.named(self, "ServerPlayer#lastSentFood"); }

    public static void serverPlayerLastSentFood(net.minecraft.server.level.ServerPlayer self, int value) { NmsEntityFields.setNamed(self, "ServerPlayer#lastSentFood", value); }

    public static int serverPlayerLastSentExp(net.minecraft.server.level.ServerPlayer self) { return (Integer) NmsEntityFields.named(self, "ServerPlayer#lastSentExp"); }

    public static void serverPlayerLastSentExp(net.minecraft.server.level.ServerPlayer self, int value) { NmsEntityFields.setNamed(self, "ServerPlayer#lastSentExp", value); }

    public static int serverPlayerNewExp(net.minecraft.server.level.ServerPlayer self) { return (Integer) NmsEntityFields.named(self, "ServerPlayer#newExp"); }

    public static void serverPlayerNewExp(net.minecraft.server.level.ServerPlayer self, int value) { NmsEntityFields.setNamed(self, "ServerPlayer#newExp", value); }

    public static int serverPlayerNewLevel(net.minecraft.server.level.ServerPlayer self) { return (Integer) NmsEntityFields.named(self, "ServerPlayer#newLevel"); }

    public static void serverPlayerNewLevel(net.minecraft.server.level.ServerPlayer self, int value) { NmsEntityFields.setNamed(self, "ServerPlayer#newLevel", value); }

    public static int serverPlayerNewTotalExp(net.minecraft.server.level.ServerPlayer self) { return (Integer) NmsEntityFields.named(self, "ServerPlayer#newTotalExp"); }

    public static void serverPlayerNewTotalExp(net.minecraft.server.level.ServerPlayer self, int value) { NmsEntityFields.setNamed(self, "ServerPlayer#newTotalExp", value); }

    public static boolean serverPlayerKeepLevel(net.minecraft.server.level.ServerPlayer self) { return (Boolean) NmsEntityFields.named(self, "ServerPlayer#keepLevel"); }

    public static void serverPlayerKeepLevel(net.minecraft.server.level.ServerPlayer self, boolean value) { NmsEntityFields.setNamed(self, "ServerPlayer#keepLevel", value); }

    public static boolean serverPlayerSpawnExtraParticlesOnFall(net.minecraft.server.level.ServerPlayer self) { return (Boolean) NmsEntityFields.named(self, "ServerPlayer#spawnExtraParticlesOnFall"); }

    public static void serverPlayerSpawnExtraParticlesOnFall(net.minecraft.server.level.ServerPlayer self, boolean value) { NmsEntityFields.setNamed(self, "ServerPlayer#spawnExtraParticlesOnFall", value); }

    public static int serverPlayerContainerCounter(net.minecraft.server.level.ServerPlayer self) { return (Integer) NmsEntityFields.named(self, "ServerPlayer#containerCounter"); }

    public static void serverPlayerContainerCounter(net.minecraft.server.level.ServerPlayer self, int value) { NmsEntityFields.setNamed(self, "ServerPlayer#containerCounter", value); }

    public static long serverPlayerTimeOffset(net.minecraft.server.level.ServerPlayer self) { return (Long) NmsEntityFields.named(self, "ServerPlayer#timeOffset"); }

    public static void serverPlayerTimeOffset(net.minecraft.server.level.ServerPlayer self, long value) { NmsEntityFields.setNamed(self, "ServerPlayer#timeOffset", value); }

    public static boolean serverPlayerRelativeTime(net.minecraft.server.level.ServerPlayer self) { return (Boolean) NmsEntityFields.named(self, "ServerPlayer#relativeTime"); }

    public static void serverPlayerRelativeTime(net.minecraft.server.level.ServerPlayer self, boolean value) { NmsEntityFields.setNamed(self, "ServerPlayer#relativeTime", value); }

    public static int serverPlayerLevitationStartTime(net.minecraft.server.level.ServerPlayer self) { return (Integer) NmsEntityFields.named(self, "ServerPlayer#levitationStartTime"); }

    public static void serverPlayerLevitationStartTime(net.minecraft.server.level.ServerPlayer self, int value) { NmsEntityFields.setNamed(self, "ServerPlayer#levitationStartTime", value); }
}
