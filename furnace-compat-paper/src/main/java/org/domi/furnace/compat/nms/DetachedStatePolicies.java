package org.domi.furnace.compat.nms;

import java.util.Map;
import org.domi.furnace.compat.nms.DetachedEntityHandle.Policy;

/**
 * {@link DetachedEntityHandle#POLICY} 의 생물이 아닌 종류 몫(2026-12-23, {@code World#createEntity} 가 투사체·표시 엔티티·탈것도 월드 밖에서 만든다).
 * 이름 규칙으로 추측하지 않고 하나씩 적는다. WORLD 는 월드에 일을 벌이거나(폭발·튀김) 월드의 다른 엔티티를 찾아야 하는 것이다.
 */
final class DetachedStatePolicies {

    private DetachedStatePolicies() {}

    private static void put(Map<String, Policy> out, String type, Policy policy, String names) {
        for (String n : names.trim().split("\\s+")) out.put(type + "#" + n, policy);
    }

    static void fill(Map<String, Policy> out) {
        put(out, "AreaEffectCloudState", Policy.READ, """
                basePotion color customColor customEffects duration durationOnUse ownerId particleType radius radiusOnUse radiusPerTick
                reapplicationDelay waitTime""");
        put(out, "AreaEffectCloudState", Policy.WRITE, """
                setBasePotion setCustomColor setCustomEffects setDuration setDurationOnUse setOwnerId setParticle setRadius setRadiusOnUse
                setRadiusPerTick setReapplicationDelay setWaitTime""");
        put(out, "DisplayState", Policy.READ, """
                blockDisplayBlock displayBillboard displayBrightness displayGlow displayHeight displayInterpolationDelay displayInterpolationDuration
                displayShadowRadius displayShadowStrength displayTeleportDuration displayTransformation displayViewRange displayWidth
                interactionHeight interactionLastAttackPlayer interactionLastAttackTime interactionLastInteractionPlayer
                interactionLastInteractionTime interactionResponsive interactionWidth itemDisplayItem itemDisplayTransform textDisplayBackground
                textDisplayFlags textDisplayLineWidth textDisplayOpacity textDisplayText""");
        put(out, "DisplayState", Policy.WRITE, """
                setBlockDisplayBlock setDisplayBillboard setDisplayBrightness setDisplayGlow setDisplayHeight setDisplayInterpolationDelay
                setDisplayInterpolationDuration setDisplayShadowRadius setDisplayShadowStrength setDisplayTeleportDuration setDisplayTransformation
                setDisplayTransformationMatrix setDisplayViewRange setDisplayWidth setInteractionHeight setInteractionResponsive setInteractionWidth
                setItemDisplayItem setItemDisplayTransform setTextDisplayBackground setTextDisplayFlags setTextDisplayLineWidth setTextDisplayOpacity
                setTextDisplayText""");
        put(out, "EvokerFangsState", Policy.READ, """
                attackDelay ownerUuid""");
        put(out, "EvokerFangsState", Policy.WRITE, """
                setAttackDelay setOwnerUuid""");
        put(out, "ExperienceOrbState", Policy.READ, """
                count sourceEntityId spawnReason triggerEntityId value""");
        put(out, "ExperienceOrbState", Policy.WRITE, """
                setCount setValue""");
        put(out, "LeashableState", Policy.READ, """
                leashHolder""");
        put(out, "LeashableState", Policy.WRITE, """
                leashTo unleash""");
        put(out, "LightningState", Policy.READ, """
                causingPlayer effect flashes life""");
        put(out, "LightningState", Policy.WRITE, """
                setCausingPlayer setFlashes setLife""");
        put(out, "MobState", Policy.READ, """
                fishMaxSchoolSize fishSchoolLeader fishSchoolSize""");
        put(out, "MobState", Policy.WRITE, """
                startFollowingFish stopFollowingFish""");
        put(out, "ObjectState", Policy.READ, """
                crystalBeamTarget crystalShowBottom eyeDespawnTimer eyeDropItem eyeItem eyeSignalTo eyeTarget fallingAutoExpire fallingBlock
                fallingCancelDrop fallingDamagePerBlock fallingDropItem fallingHurtEntities fallingMaxDamage fallingTileData frameDropChance
                frameFixed frameItem frameRotation hangingDirection itemCanMobPickup itemFrictionState itemHealth itemOwner itemPickupDelay itemStack
                itemThrower itemUnlimitedLifetime ominousItem ominousSpawnItemAfterTicks paintingVariant tntBlock tntFuse tntSource""");
        put(out, "ObjectState", Policy.WRITE, """
                replaceItemStack setCrystalBeamTarget setCrystalShowBottom setEyeDespawnTimer setEyeDropItem setEyeItem setFallingAutoExpire
                setFallingBlock setFallingCancelDrop setFallingDamagePerBlock setFallingDropItem setFallingHurtEntities setFallingMaxDamage
                setFallingTileData setFrameDropChance setFrameFixed setFrameItem setFrameRotation setHangingDirection setItemAge setItemCanMobPickup
                setItemFrictionState setItemHealth setItemOwner setItemPickupDelay setItemStack setItemThrower setItemUnlimitedLifetime setOminousItem
                setOminousSpawnItemAfterTicks setPaintingVariant setTntBlock setTntFuse setTntSource""");
        put(out, "ProjectileState", Policy.READ, """
                arrowBaseDamage arrowBasePotion arrowColor arrowCritical arrowCustomColor arrowCustomEffects arrowHitSound arrowInBlock arrowLife
                arrowKnockback arrowNoPhysics
                arrowPickup arrowPickupItem arrowPierceLevel arrowShotFromCrossbow canHitEntity fireballDisplayItem fireballPower fireworkAttachedTo
                fireworkItem fireworkLife fireworkLifetime fireworkShotAtAngle fireworkSpawningEntity hookApplyLure hookBiteChance hookHookedEntity
                hookInOpenWater hookMaxLureAngle hookMaxLureTime hookMaxWaitTime hookMinLureAngle hookMinLureTime hookMinWaitTime hookRainInfluenced
                hookSkyInfluenced hookState hookTimeUntilBite hookWaitTime projectileDispenser projectileHasBeenShot projectileLeftOwner
                projectileOwner shulkerBulletDirection shulkerBulletFlightSteps shulkerBulletTarget shulkerBulletTargetDelta spectralArrowGlowingTicks
                throwableItem thrownPotionEffects tridentDealtDamage tridentFoil tridentLoyalty witherSkullCharged""");
        put(out, "ProjectileState", Policy.WRITE, """
                hookResetFishingState setArrowBaseDamage setArrowBasePotion setArrowCritical
                setArrowCustomColor setArrowCustomEffects setArrowHitSound setArrowLife setArrowOwner setArrowKnockback setArrowPickup
                setArrowPierceLevel setArrowShotFromCrossbow setFireballDirection setFireballDisplayItem setFireworkItem setFireworkLife setFireworkLifetime setFireworkShotAtAngle
                setHookApplyLure setHookBiteChance setHookMaxLureAngle setHookMaxLureTime setHookMaxWaitTime setHookMinLureAngle setHookMinLureTime
                setHookMinWaitTime setHookRainInfluenced setHookSkyInfluenced setHookTimeUntilBite setHookWaitTime setProjectileDispenser
                setProjectileHasBeenShot setProjectileLeftOwner setProjectileOwner setShulkerBulletDirection setShulkerBulletFlightSteps
                setShulkerBulletTarget setShulkerBulletTargetDelta setSpectralArrowGlowingTicks setThrowableItem setTridentDealtDamage setTridentFoil setTridentItem
                setTridentLoyalty setWitherSkullCharged""");
        put(out, "ProjectileState", Policy.WORLD, """
                hookPullHookedEntity setFireworkAttachedTo setHookHookedEntity thrownPotionSplash""");
        put(out, "VehicleState", Policy.READ, """
                boatDropItem boatMaxSpeed boatOccupiedDeceleration boatStatus boatType boatUnoccupiedDeceleration boatWorkOnLand lootLastFill
                lootLastLooted lootNextRefill lootSeed lootTable minecartCommand minecartCommandName minecartDamage minecartDerailedMod
                minecartDisplayBlock minecartDisplayOffset minecartFlyingMod minecartFuel minecartFuse minecartHopperEnabled minecartItem
                minecartLastOutput minecartMaxSpeed minecartPrimed minecartPush minecartSlowWhenEmpty minecartSpawnedType minecartSpawnerActivated
                minecartSpawnerInt minecartSpawnerNbt minecartSuccessCount""");
        put(out, "VehicleState", Policy.WRITE, """
                primeMinecart resetMinecartSpawnerTimer setBoatMaxSpeed setBoatOccupiedDeceleration setBoatType setBoatUnoccupiedDeceleration
                setBoatWorkOnLand setLootLooted setLootNextRefill setLootSeed setLootTable setMinecartCommand setMinecartCommandName setMinecartDamage
                setMinecartDerailedMod setMinecartDisplayBlock setMinecartDisplayOffset setMinecartFlyingMod setMinecartFuel setMinecartFuse
                setMinecartHopperEnabled setMinecartLastOutput setMinecartMaxSpeed setMinecartPush setMinecartSlowWhenEmpty setMinecartSpawnedEntity
                setMinecartSpawnedType setMinecartSpawnerInt setMinecartSpawnerNbt setMinecartSuccessCount""");
        put(out, "VehicleState", Policy.WORLD, """
                explodeMinecart""");
    }
}
