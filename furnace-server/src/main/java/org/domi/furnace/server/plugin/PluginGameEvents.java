// GameEvents 의 플러그인 구현 — 구독자가 없으면 이벤트·핸들을 만들지 않고 바로 허용한다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.api.event.entity.DamageRules;
import org.domi.furnace.api.event.entity.EntityDamageCalculateEvent;
import org.domi.furnace.api.event.entity.CreatureSpawnEvent;
import org.domi.furnace.api.event.entity.EntityDamageEvent;
import org.domi.furnace.api.event.entity.EntityDismountEvent;
import org.domi.furnace.api.event.entity.EntityMountEvent;
import org.domi.furnace.api.event.vehicle.VehicleEnterEvent;
import org.domi.furnace.api.event.vehicle.VehicleExitEvent;
import org.domi.furnace.api.event.entity.EntityDeathEvent;
import org.domi.furnace.api.event.block.BlockExplodeEvent;
import org.domi.furnace.api.event.entity.EntityBreedEvent;
import org.domi.furnace.api.event.entity.EntityExplodeEvent;
import org.domi.furnace.api.event.entity.EntitySpawnEvent;
import org.domi.furnace.api.event.entity.EntityTameEvent;
import org.domi.furnace.api.event.entity.EntityPoseChangeEvent;
import org.domi.furnace.api.event.entity.EntityToggleSitEvent;
import org.domi.furnace.api.event.entity.EntityTargetEvent;
import org.domi.furnace.api.event.entity.ItemSpawnEvent;
import org.domi.furnace.api.event.entity.ProjectileHitEvent;
import org.domi.furnace.api.event.entity.ProjectileLaunchEvent;
import org.domi.furnace.api.event.entity.EntityPortalEvent;
import org.domi.furnace.api.event.player.PlayerEditBookEvent;
import org.domi.furnace.api.event.player.PlayerFishEvent;
import org.domi.furnace.api.event.player.PlayerPortalEvent;
import org.domi.furnace.api.event.world.PortalCreateEvent;
import org.domi.furnace.api.event.player.PlayerAdvancementDoneEvent;
import org.domi.furnace.api.event.player.PlayerBedEnterEvent;
import org.domi.furnace.api.event.player.PlayerBedLeaveEvent;
import org.domi.furnace.api.event.player.PlayerChangedWorldEvent;
import org.domi.furnace.api.event.player.PlayerExpChangeEvent;
import org.domi.furnace.api.event.player.PlayerExpCooldownChangeEvent;
import org.domi.furnace.api.event.player.PlayerItemConsumeEvent;
import org.domi.furnace.api.event.player.PlayerItemHeldEvent;
import org.domi.furnace.api.event.player.PlayerKickEvent;
import org.domi.furnace.api.event.player.PlayerLevelChangeEvent;
import org.domi.furnace.api.event.player.PlayerSwapHandItemsEvent;
import org.domi.furnace.api.event.player.PlayerToggleFlightEvent;
import org.domi.furnace.api.event.player.PlayerToggleSneakEvent;
import org.domi.furnace.api.event.player.PlayerToggleSprintEvent;
import org.domi.furnace.api.event.server.FunctionCommandEvent;
import org.domi.furnace.api.event.server.FunctionExecuteEvent;
import org.domi.furnace.api.event.server.ServerListPingEvent;
import org.domi.furnace.api.event.block.BlockBurnEvent;
import org.domi.furnace.api.event.block.BlockFromToEvent;
import org.domi.furnace.api.event.block.BlockFadeEvent;
import org.domi.furnace.api.event.block.BlockFormEvent;
import org.domi.furnace.api.event.block.BlockGrowEvent;
import org.domi.furnace.api.event.block.BlockSpreadEvent;
import org.domi.furnace.api.event.block.BlockIgniteEvent;
import org.domi.furnace.api.event.block.BlockPhysicsEvent;
import org.domi.furnace.api.event.block.BlockPistonEvent;
import org.domi.furnace.api.event.block.BlockPistonExtendEvent;
import org.domi.furnace.api.event.block.BlockPistonRetractEvent;
import org.domi.furnace.api.event.block.BlockRedstoneEvent;
import org.domi.furnace.api.event.block.LeavesDecayEvent;
import org.domi.furnace.api.event.inventory.BrewEvent;
import org.domi.furnace.api.event.inventory.BrewingStandFuelEvent;
import org.domi.furnace.api.event.inventory.BrewingStartEvent;
import org.domi.furnace.api.event.block.BeaconActivatedEvent;
import org.domi.furnace.api.event.entity.SheepDyeWoolEvent;
import org.domi.furnace.api.event.block.CompostItemEvent;
import org.domi.furnace.api.event.block.SignChangeEvent;
import org.domi.furnace.api.event.block.EntityCompostItemEvent;
import org.domi.furnace.api.event.player.PlayerDeepSleepEvent;
import org.domi.furnace.api.event.block.BeaconDeactivatedEvent;
import org.domi.furnace.api.event.block.BeaconEffectEvent;
import org.domi.furnace.api.event.inventory.CampfireStartEvent;
import org.domi.furnace.api.event.inventory.FurnaceStartSmeltEvent;
import org.domi.furnace.api.event.inventory.CraftItemEvent;
import org.domi.furnace.api.event.inventory.EnchantItemEvent;
import org.domi.furnace.api.event.inventory.PrepareAnvilEvent;
import org.domi.furnace.api.event.inventory.PrepareItemEnchantEvent;
import org.domi.furnace.api.event.inventory.FurnaceBurnEvent;
import org.domi.furnace.api.event.inventory.FurnaceSmeltEvent;
import org.domi.furnace.api.event.inventory.InventoryClickEvent;
import org.domi.furnace.api.event.inventory.InventoryMoveItemEvent;
import org.domi.furnace.api.event.inventory.PrepareItemCraftEvent;
import org.domi.furnace.api.event.inventory.InventoryCloseEvent;
import org.domi.furnace.api.event.inventory.InventoryOpenEvent;
import org.domi.furnace.api.event.player.PlayerDropItemEvent;
import org.domi.furnace.api.event.player.PlayerInteractEntityEvent;
import org.domi.furnace.api.event.player.PlayerInteractEvent;
import org.domi.furnace.api.event.player.PlayerMoveEvent;
import org.domi.furnace.api.event.player.PlayerPickupItemEvent;
import org.domi.furnace.api.event.player.PlayerTeleportEvent;
import org.domi.furnace.api.event.world.ChunkLoadEvent;
import org.domi.furnace.api.event.world.ChunkUnloadEvent;
import org.domi.furnace.api.world.BlockSnapshot;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.menu.AbstractContainerMenu;
import org.domi.furnace.server.menu.ClickType;

public final class PluginGameEvents implements GameEvents {

    private static final String[] FACES = {"down", "up", "north", "south", "west", "east"};

    private final PluginHost host;

    // 이벤트 종류별 구독 여부 — hasSubscribers 의 맵 조회 대신 등록이 바뀔 때만 갱신되는 필드 하나를 읽는다(T-054)
    private final EventBusImpl.Flag wEntityDamage;
    private final EventBusImpl.Flag wCombust;
    private final EventBusImpl.Flag wEntityDamageCalculate;
    private final EventBusImpl.Flag wEntityDeath;
    private final EventBusImpl.Flag wDeathDrops;
    private final EventBusImpl.Flag wCriticalHit;
    private final EventBusImpl.Flag wProjectileLaunch;
    private final EventBusImpl.Flag wItemSpawn;
    private final EventBusImpl.Flag wCreatureSpawn;
    private final EventBusImpl.Flag wEntitySpawn;
    private final EventBusImpl.Flag wPlayerMove, wPlayerJump, wPlayerVelocity;
    private final EventBusImpl.Flag wPlayerTeleport, wPlayerRespawn, wEntityPortalEnter, wEntityPortalReady;
    private final EventBusImpl.Flag wPlayerInteract;
    private final EventBusImpl.Flag wBlockLockCheck;
    private final EventBusImpl.Flag wPlayerInteractEntity, wPlayerInteractAtEntity, wArmorStandManipulate, wAirChange, wTrack, wUntrack;
    private final EventBusImpl.Flag wEggThrow, wEggHatch, wPickupArrow, wSlotChange, wAcquireTrade, wReplenishTrade, wPreCreatureSpawn, wPreSpawnerSpawn, wPhantomPreSpawn, wEntityMove;
    private final EventBusImpl.Flag wEndermanAttack, wEndermanEscape, wEntityJump, wPathfind, wAddToWorld, wRemoveFromWorld, wOrbMerge, wHorseTrap, wSlimeWander, wSlimeSwim, wSlimeTarget, wSlimeTurn;
    private final EventBusImpl.Flag wSlimeSplit, wInsideBlock, wEntityDropItem, wRegrowWool, wCriterion, wReadyArrow, wFlowerPot, wOpenSign, wPickItem, wPreAttack, wVehicleBlock, wVehicleEntity;
    private final EventBusImpl.Flag wPlayerDropItem;
    private final EventBusImpl.Flag wBlockPlace;
    private final EventBusImpl.Flag wPlayerPickupItem;
    private final EventBusImpl.Flag wPlayerAttemptPickupItem;
    private final EventBusImpl.Flag wEntityPickupItem;
    private final EventBusImpl.Flag wHangingBreak;
    private final EventBusImpl.Flag wItemFrameChange;
    private final EventBusImpl.Flag wFoodLevelChange;
    private final EventBusImpl.Flag wVehicleDamage;
    private final EventBusImpl.Flag wVehicleDestroy;
    private final EventBusImpl.Flag wCraftItem;
    private final EventBusImpl.Flag wSmithItem;
    private final EventBusImpl.Flag wSpongeAbsorb;
    private final EventBusImpl.Flag wHopperSearch;
    private final EventBusImpl.Flag wBreakProgress, wDispenseLoot, wVaultDisplay, wBlockShear, wFluidLevel;
    private final EventBusImpl.Flag wTntPrime;
    private final EventBusImpl.Flag wPrepareResult;
    private final EventBusImpl.Flag wBlockReceive, wSculkBloom;
    private final EventBusImpl.Flag wShearBlock;
    private final EventBusImpl.Flag wCanBuild;
    private final EventBusImpl.Flag wInventoryCreative;
    private final EventBusImpl.Flag wFurnaceExtract;
    private final EventBusImpl.Flag wInventoryClick;
    private final EventBusImpl.Flag wInventoryOpen;
    private final EventBusImpl.Flag wTradeSelect;
    private final EventBusImpl.Flag wInventoryClose;
    private final EventBusImpl.Flag wChunkLoad;
    private final EventBusImpl.Flag wRegionTickStart, wRegionTickEnd;
    private final EventBusImpl.Flag wEntitiesLoad;
    private final EventBusImpl.Flag wChunkPopulate;
    private final EventBusImpl.Flag wPlayerChunkLoad;
    private final EventBusImpl.Flag wPlayerChunkUnload;
    private final EventBusImpl.Flag wStructureStart;
    private final EventBusImpl.Flag wStructureGenerate;
    private final EventBusImpl.Flag wStructuresLocate;
    private final EventBusImpl.Flag wWorldSave;
    private final EventBusImpl.Flag wChunkUnload;
    private final EventBusImpl.Flag wPlayerItemHeld;
    private final EventBusImpl.Flag wPlayerSwapHandItems;
    private final EventBusImpl.Flag wPlayerItemConsume;
    private final EventBusImpl.Flag wPlayerChangedWorld;
    private final EventBusImpl.Flag wPlayerKick;
    private final EventBusImpl.Flag wPlayerExpChange;
    private final EventBusImpl.Flag wPlayerItemMend;
    private final EventBusImpl.Flag wPlayerPickupExperience;
    private final EventBusImpl.Flag wPlayerExpCooldownChange;
    private final EventBusImpl.Flag wPlayerStartSpectating;
    private final EventBusImpl.Flag wPlayerStopSpectating;
    private final EventBusImpl.Flag wPlayerLevelChange;
    private final EventBusImpl.Flag wPlayerAdvancementDone;
    private final EventBusImpl.Flag wPlayerBedEnter;
    private final EventBusImpl.Flag wPlayerSpawnChange, wPlayerSetSpawn;
    private final EventBusImpl.Flag wPlayerBedLeave;
    private final EventBusImpl.Flag wProjectileHit;
    private final EventBusImpl.Flag wEntityTame;
    private final EventBusImpl.Flag wItemDespawn;
    private final EventBusImpl.Flag wEntityShootBow;
    private final EventBusImpl.Flag wEntityTransform;
    private final EventBusImpl.Flag wEntityKnockback;
    private final EventBusImpl.Flag wEntityPushed;
    private final EventBusImpl.Flag wWitchThrowPotion;
    private final EventBusImpl.Flag wPotionSplash, wWaterSplash, wLingeringSplash, wExpBottle, wCloudApply, wProjectileCollide, wSpawnerSpawn, wTrialSpawnerSpawn, wEntityZap, wVillagerCareer;
    private final EventBusImpl.Flag wEnterLove, wSpellCast, wBatSleep, wPiglinBarter, wHorseJump, wStriderTemp, wWitchReady, wFertilizeEgg, wArrowCount;
    private final EventBusImpl.Flag wExhaustion, wRecipeDiscover, wRecipeClick, wRecipeSettings, wHarvest, wBucketEntity, wUnknownEntity, wRaidTrigger, wRaidWave, wRaidFinish, wRaidStop, wInternalError;
    private final EventBusImpl.Flag wEntityDye;
    private final EventBusImpl.Flag wWardenAngerChange;
    private final EventBusImpl.Flag wPufferFishStateChange;
    private final EventBusImpl.Flag wShulkerDuplicate;
    private final EventBusImpl.Flag wTameableDeathMessage;
    private final EventBusImpl.Flag wElderGuardianAppearance;
    private final EventBusImpl.Flag wEntityLoadCrossbow;
    private final EventBusImpl.Flag wEntityEnterBlock;
    private final EventBusImpl.Flag wTurtleGoHome;
    private final EventBusImpl.Flag wEnderDragonFireballHit;
    private final EventBusImpl.Flag wEnderDragonFlame;
    private final EventBusImpl.Flag wEnderDragonShootFireball;
    private final EventBusImpl.Flag wPlayerNameEntity;
    private final EventBusImpl.Flag wPlayerShieldDisable;
    private final EventBusImpl.Flag wPlayerNaturallySpawnCreatures;
    private final EventBusImpl.Flag wItemMerge;
    private final EventBusImpl.Flag wEntityToggleSit;
    private final EventBusImpl.Flag wEntityPoseChange;
    private final EventBusImpl.Flag wDragonChangePhase;
    private final EventBusImpl.Flag wRegainHealth;
    private final EventBusImpl.Flag wExplosionPrime, wCreeperPower, wCreeperIgnite, wPigZombieAnger;
    private final EventBusImpl.Flag wPotionEffect;
    private final EventBusImpl.Flag wEntityRemove;
    private final EventBusImpl.Flag wEntityBreed;
    private final EventBusImpl.Flag wEntityTarget;
    private final EventBusImpl.Flag wFunctionExecute;
    private final EventBusImpl.Flag wFunctionCommand;
    private final EventBusImpl.Flag wGameRuleChange;
    private final EventBusImpl.Flag wServerListPing;
    private final EventBusImpl.Flag wUnknownCommand;
    private final EventBusImpl.Flag wBlockPhysics;
    private final EventBusImpl.Flag wBlockRedstone;
    private final EventBusImpl.Flag wBlockFromTo;
    private final EventBusImpl.Flag wBlockGrow;
    private final EventBusImpl.Flag wBlockBurn;
    private final EventBusImpl.Flag wBlockIgnite;
    private final EventBusImpl.Flag wLeavesDecay;
    private final EventBusImpl.Flag wPrepareItemCraft;
    private final EventBusImpl.Flag wFurnaceBurn;
    private final EventBusImpl.Flag wFurnaceSmelt;
    private final EventBusImpl.Flag wInventoryMoveItem, wInventoryPickupItem;
    private final EventBusImpl.Flag wBlockForm;
    private final EventBusImpl.Flag wBlockSpread;
    private final EventBusImpl.Flag wBlockFade, wBlockMoistureChange, wCauldronLevelChange;
    private final EventBusImpl.Flag wBlockDestroy;
    private final EventBusImpl.Flag wBlockDropItem;
    private final EventBusImpl.Flag wTargetHit;
    private final EventBusImpl.Flag wBellRing, wBellResonate, wBellReveal;
    private final EventBusImpl.Flag wDragonEggForm;
    private final EventBusImpl.Flag wEntitiesUnload;
    private final EventBusImpl.Flag wPrepareItemEnchant;
    private final EventBusImpl.Flag wEnchantItem;
    private final EventBusImpl.Flag wPrepareAnvil;
    private final EventBusImpl.Flag wAnvilDamaged;
    private final EventBusImpl.Flag wBrew;
    private final EventBusImpl.Flag wBrewingStandFuel;
    private final EventBusImpl.Flag wBrewingStart;
    private final EventBusImpl.Flag wBeaconActivated;
    private final EventBusImpl.Flag wSheepDyeWool;
    private final EventBusImpl.Flag wSignChange;
    private final EventBusImpl.Flag wBlockDamage;
    private final EventBusImpl.Flag wBlockDamageAbort;
    private final EventBusImpl.Flag wBlockDispense;
    private final EventBusImpl.Flag wStructureGrow;
    private final EventBusImpl.Flag wFertilize;
    private final EventBusImpl.Flag wBlockDispenseArmor;
    private final EventBusImpl.Flag wBlockPreDispense, wBlockFailedDispense, wBlockBreakBlock;
    private final EventBusImpl.Flag wCompostItem;
    private final EventBusImpl.Flag wEntityCompostItem;
    private final EventBusImpl.Flag wPlayerDeepSleep;
    private final EventBusImpl.Flag wAttackCooldownReset;
    private final EventBusImpl.Flag wPlayerBedFailEnter, wPlayerChangeBeaconEffect, wPlayerStatisticIncrement, wPlayerArmSwing, wPlayerLaunchProjectile, wPlayerElytraBoost, wPlayerLinksSend, wPlayerShearEntity, wEntityResurrect, wHangingPlace, wEntityInteract, wBucketFill, wBucketEmpty, wPlayerItemDamage, wPlayerItemBreak, wVehicleUpdate, wVehicleMove, wPlayerArmorChange, wPlayerTakeLecternBook, wLecternPageChange, wInsertLecternBook, wPlayerTrade, wPlayerPurchase, wPlayerFailMove, wToggleGlide, wToggleSwim, wEntityDamageItem, wStopUsingItem, wRiptide, wFireworkExplode, wEquipmentChanged, wEffectTick, wSmashAttack, wClientTickEnd, wClientLoaded;
    private final EventBusImpl.Flag wVaultState, wTrialSpawnerState, wSnifferState, wCrafterCraft;
    private final EventBusImpl.Flag wItemMoved, wExtinguish, wFireTicks, wEntityPlace, wCollide, wCauldronWash, wOpenBook, wBowNoArrow, wTeleportBlocked;
    private final EventBusImpl.Flag wPlayerTeleportEndGateway, wPlayerPostRespawn, wGenericGameEvent;
    private final EventBusImpl.Flag wWitchConsumePotion, wTurtleStartDigging, wTurtleLayEgg;
    private final EventBusImpl.Flag wBeaconDeactivated;
    private final EventBusImpl.Flag wBeaconEffect;
    private final EventBusImpl.Flag wFurnaceStartSmelt;
    private final EventBusImpl.Flag wCampfireStart;
    private final EventBusImpl.Flag wVehicleEnter;
    private final EventBusImpl.Flag wEntityMount;
    private final EventBusImpl.Flag wEntityUnleash, wPlayerLeashEntity;
    private final EventBusImpl.Flag wVehicleExit;
    private final EventBusImpl.Flag wEntityDismount;
    private final EventBusImpl.Flag wPlayerFish;
    private final EventBusImpl.Flag wPlayerPortal;
    private final EventBusImpl.Flag wEntityPortal;
    private final EventBusImpl.Flag wEntityTeleport;
    private final EventBusImpl.Flag wEntityPortalExit;
    private final EventBusImpl.Flag wPortalCreate;
    private final EventBusImpl.Flag wWeatherChange;
    private final EventBusImpl.Flag wThunderChange;
    private final EventBusImpl.Flag wTimeSkip;
    private final EventBusImpl.Flag wLightningStrike;
    private final EventBusImpl.Flag wLootGenerate;
    private final EventBusImpl.Flag wLootReplenish;
    private final EventBusImpl.Flag wBorderCenter;
    private final EventBusImpl.Flag wBorderBounds;
    private final EventBusImpl.Flag wBorderFinish;
    private final EventBusImpl.Flag wPlayerEditBook;
    private final EventBusImpl.Flag wCustomClick;
    private final EventBusImpl.Flag wEntityChangeBlock;
    private final EventBusImpl.Flag wEntityBreakDoor;

    PluginGameEvents(PluginHost host) {
        this.host = host;
        EventBusImpl b = host.eventsImpl();
        wEntityDamage = b.flag(EntityDamageEvent.class);
        wCombust = b.flag(org.domi.furnace.api.event.entity.EntityCombustEvent.class);
        wEntityDamageCalculate = b.flag(EntityDamageCalculateEvent.class);
        wEntityDeath = b.flag(EntityDeathEvent.class);
        wDeathDrops = b.flag(org.domi.furnace.api.event.entity.DeathDropsSpawnedEvent.class);
        wCriticalHit = b.flag(org.domi.furnace.api.event.player.PlayerCriticalHitEvent.class);
        wProjectileLaunch = b.flag(ProjectileLaunchEvent.class);
        wItemSpawn = b.flag(ItemSpawnEvent.class);
        wCreatureSpawn = b.flag(CreatureSpawnEvent.class);
        wEntitySpawn = b.flag(EntitySpawnEvent.class);
        wPlayerMove = b.flag(PlayerMoveEvent.class);
        wPlayerJump = b.flag(org.domi.furnace.api.event.player.PlayerJumpEvent.class);
        wPlayerVelocity = b.flag(org.domi.furnace.api.event.player.PlayerVelocityEvent.class);
        wPlayerTeleport = b.flag(PlayerTeleportEvent.class);
        wPlayerRespawn = b.flag(org.domi.furnace.api.event.player.PlayerRespawnEvent.class);
        wPlayerInteract = b.flag(PlayerInteractEvent.class);
        wBlockLockCheck = b.flag(org.domi.furnace.api.event.block.BlockLockCheckEvent.class);
        wPlayerInteractEntity = b.flag(PlayerInteractEntityEvent.class);
        wPlayerInteractAtEntity = b.flag(org.domi.furnace.api.event.player.PlayerInteractAtEntityEvent.class);
        wArmorStandManipulate = b.flag(org.domi.furnace.api.event.player.PlayerArmorStandManipulateEvent.class);
        wAirChange = b.flag(org.domi.furnace.api.event.entity.EntityAirChangeEvent.class);
        wEggThrow = b.flag(org.domi.furnace.api.event.player.PlayerEggThrowEvent.class);
        wEggHatch = b.flag(org.domi.furnace.api.event.entity.ThrownEggHatchEvent.class);
        wPickupArrow = b.flag(org.domi.furnace.api.event.player.PlayerPickupArrowEvent.class);
        wSlotChange = b.flag(org.domi.furnace.api.event.player.PlayerInventorySlotChangeEvent.class);
        wAcquireTrade = b.flag(org.domi.furnace.api.event.entity.VillagerAcquireTradeEvent.class);
        wReplenishTrade = b.flag(org.domi.furnace.api.event.entity.VillagerReplenishTradeEvent.class);
        wPreCreatureSpawn = b.flag(org.domi.furnace.api.event.entity.PreCreatureSpawnEvent.class);
        wPreSpawnerSpawn = b.flag(org.domi.furnace.api.event.entity.PreSpawnerSpawnEvent.class);
        wPhantomPreSpawn = b.flag(org.domi.furnace.api.event.entity.PhantomPreSpawnEvent.class);
        wEndermanAttack = b.flag(org.domi.furnace.api.event.entity.EndermanAttackPlayerEvent.class);
        wEndermanEscape = b.flag(org.domi.furnace.api.event.entity.EndermanEscapeEvent.class);
        wEntityJump = b.flag(org.domi.furnace.api.event.entity.EntityJumpEvent.class);
        wPathfind = b.flag(org.domi.furnace.api.event.entity.EntityPathfindEvent.class);
        wAddToWorld = b.flag(org.domi.furnace.api.event.entity.EntityAddToWorldEvent.class);
        wRemoveFromWorld = b.flag(org.domi.furnace.api.event.entity.EntityRemoveFromWorldEvent.class);
        wOrbMerge = b.flag(org.domi.furnace.api.event.entity.ExperienceOrbMergeEvent.class);
        wHorseTrap = b.flag(org.domi.furnace.api.event.entity.SkeletonHorseTrapEvent.class);
        wSlimeWander = b.flag(org.domi.furnace.api.event.entity.SlimeWanderEvent.class);
        wSlimeSwim = b.flag(org.domi.furnace.api.event.entity.SlimeSwimEvent.class);
        wSlimeTarget = b.flag(org.domi.furnace.api.event.entity.SlimeTargetLivingEntityEvent.class);
        wSlimeTurn = b.flag(org.domi.furnace.api.event.entity.SlimeChangeDirectionEvent.class);
        wSlimeSplit = b.flag(org.domi.furnace.api.event.entity.SlimeSplitEvent.class);
        wInsideBlock = b.flag(org.domi.furnace.api.event.entity.EntityInsideBlockEvent.class);
        wEntityDropItem = b.flag(org.domi.furnace.api.event.entity.EntityDropItemEvent.class);
        wRegrowWool = b.flag(org.domi.furnace.api.event.entity.SheepRegrowWoolEvent.class);
        wCriterion = b.flag(org.domi.furnace.api.event.player.PlayerAdvancementCriterionGrantEvent.class);
        wReadyArrow = b.flag(org.domi.furnace.api.event.player.PlayerReadyArrowEvent.class);
        wFlowerPot = b.flag(org.domi.furnace.api.event.player.PlayerFlowerPotManipulateEvent.class);
        wOpenSign = b.flag(org.domi.furnace.api.event.player.PlayerOpenSignEvent.class);
        wPickItem = b.flag(org.domi.furnace.api.event.player.PlayerPickItemEvent.class);
        wPreAttack = b.flag(org.domi.furnace.api.event.player.PrePlayerAttackEntityEvent.class);
        wVehicleBlock = b.flag(org.domi.furnace.api.event.vehicle.VehicleBlockCollisionEvent.class);
        wVehicleEntity = b.flag(org.domi.furnace.api.event.vehicle.VehicleEntityCollisionEvent.class);
        wEntityMove = b.flag(org.domi.furnace.api.event.entity.EntityMoveEvent.class);
        wTrack = b.flag(org.domi.furnace.api.event.player.PlayerTrackEntityEvent.class);
        wUntrack = b.flag(org.domi.furnace.api.event.player.PlayerUntrackEntityEvent.class);
        wPlayerDropItem = b.flag(PlayerDropItemEvent.class);
        wBlockPlace = b.flag(org.domi.furnace.api.event.block.BlockPlaceEvent.class);
        wPlayerPickupItem = b.flag(PlayerPickupItemEvent.class);
        wPlayerAttemptPickupItem = b.flag(org.domi.furnace.api.event.player.PlayerAttemptPickupItemEvent.class);
        wEntityPickupItem = b.flag(org.domi.furnace.api.event.entity.EntityPickupItemEvent.class);
        wHangingBreak = b.flag(org.domi.furnace.api.event.hanging.HangingBreakEvent.class);
        wItemFrameChange = b.flag(org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.class);
        wFoodLevelChange = b.flag(org.domi.furnace.api.event.player.PlayerFoodLevelChangeEvent.class);
        wVehicleDamage = b.flag(org.domi.furnace.api.event.vehicle.VehicleDamageEvent.class);
        wVehicleDestroy = b.flag(org.domi.furnace.api.event.vehicle.VehicleDestroyEvent.class);
        wCraftItem = b.flag(CraftItemEvent.class);
        wSmithItem = b.flag(org.domi.furnace.api.event.inventory.SmithItemEvent.class);
        wInventoryCreative = b.flag(org.domi.furnace.api.event.inventory.InventoryCreativeEvent.class);
        wFurnaceExtract = b.flag(org.domi.furnace.api.event.inventory.FurnaceExtractEvent.class);
        wInventoryClick = b.flag(InventoryClickEvent.class);
        wInventoryOpen = b.flag(InventoryOpenEvent.class);
        wTradeSelect = b.flag(org.domi.furnace.api.event.inventory.TradeSelectEvent.class);
        wInventoryClose = b.flag(InventoryCloseEvent.class);
        wChunkLoad = b.flag(ChunkLoadEvent.class);
        wRegionTickStart = b.flag(org.domi.furnace.api.event.server.RegionTickStartEvent.class);
        wRegionTickEnd = b.flag(org.domi.furnace.api.event.server.RegionTickEndEvent.class);
        wEntitiesLoad = b.flag(org.domi.furnace.api.event.world.EntitiesLoadEvent.class);
        wChunkPopulate = b.flag(org.domi.furnace.api.event.world.ChunkPopulateEvent.class);
        wPlayerChunkLoad = b.flag(org.domi.furnace.api.event.player.PlayerChunkLoadEvent.class);
        wPlayerChunkUnload = b.flag(org.domi.furnace.api.event.player.PlayerChunkUnloadEvent.class);
        wStructureStart = b.flag(org.domi.furnace.api.event.world.StructureStartEvent.class);
        wStructureGenerate = b.flag(org.domi.furnace.api.event.world.StructureGenerateEvent.class);
        wStructuresLocate = b.flag(org.domi.furnace.api.event.world.StructuresLocateEvent.class);
        wWorldSave = b.flag(org.domi.furnace.api.event.world.WorldSaveEvent.class);
        wChunkUnload = b.flag(ChunkUnloadEvent.class);
        wPlayerItemHeld = b.flag(PlayerItemHeldEvent.class);
        wPlayerSwapHandItems = b.flag(PlayerSwapHandItemsEvent.class);
        wPlayerItemConsume = b.flag(PlayerItemConsumeEvent.class);
        wPlayerChangedWorld = b.flag(PlayerChangedWorldEvent.class);
        wPlayerKick = b.flag(PlayerKickEvent.class);
        wPlayerExpChange = b.flag(PlayerExpChangeEvent.class);
        wPlayerPickupExperience = b.flag(org.domi.furnace.api.event.player.PlayerPickupExperienceEvent.class);
        wPlayerItemMend = b.flag(org.domi.furnace.api.event.player.PlayerItemMendEvent.class);
        wPlayerExpCooldownChange = b.flag(PlayerExpCooldownChangeEvent.class);
        wPlayerStartSpectating = b.flag(org.domi.furnace.api.event.player.PlayerStartSpectatingEntityEvent.class);
        wPlayerStopSpectating = b.flag(org.domi.furnace.api.event.player.PlayerStopSpectatingEntityEvent.class);
        wPlayerLevelChange = b.flag(PlayerLevelChangeEvent.class);
        wPlayerAdvancementDone = b.flag(PlayerAdvancementDoneEvent.class);
        wPlayerBedEnter = b.flag(PlayerBedEnterEvent.class);
        wPlayerSpawnChange = b.flag(org.domi.furnace.api.event.player.PlayerSpawnChangeEvent.class);
        wPlayerSetSpawn = b.flag(org.domi.furnace.api.event.player.PlayerSetSpawnEvent.class);
        wPlayerBedLeave = b.flag(PlayerBedLeaveEvent.class);
        wProjectileHit = b.flag(ProjectileHitEvent.class);
        wEntityTame = b.flag(EntityTameEvent.class);
        wEntityTransform = b.flag(org.domi.furnace.api.event.entity.EntityTransformEvent.class);
        wEntityShootBow = b.flag(org.domi.furnace.api.event.entity.EntityShootBowEvent.class);
        wItemDespawn = b.flag(org.domi.furnace.api.event.entity.ItemDespawnEvent.class);
        wEntityKnockback = b.flag(org.domi.furnace.api.event.entity.EntityKnockbackEvent.class);
        wEntityPushed = b.flag(org.domi.furnace.api.event.entity.EntityPushedByAttackEvent.class);
        wWitchThrowPotion = b.flag(org.domi.furnace.api.event.entity.WitchThrowPotionEvent.class);
        wPotionSplash = b.flag(org.domi.furnace.api.event.entity.PotionSplashEvent.class);
        wWaterSplash = b.flag(org.domi.furnace.api.event.entity.WaterBottleSplashEvent.class);
        wLingeringSplash = b.flag(org.domi.furnace.api.event.entity.LingeringPotionSplashEvent.class);
        wExpBottle = b.flag(org.domi.furnace.api.event.entity.ExpBottleEvent.class);
        wCloudApply = b.flag(org.domi.furnace.api.event.entity.AreaEffectCloudApplyEvent.class);
        wProjectileCollide = b.flag(org.domi.furnace.api.event.entity.ProjectileCollideEvent.class);
        wSpawnerSpawn = b.flag(org.domi.furnace.api.event.entity.SpawnerSpawnEvent.class);
        wTrialSpawnerSpawn = b.flag(org.domi.furnace.api.event.entity.TrialSpawnerSpawnEvent.class);
        wEntityZap = b.flag(org.domi.furnace.api.event.entity.EntityZapEvent.class);
        wVillagerCareer = b.flag(org.domi.furnace.api.event.entity.VillagerCareerChangeEvent.class);
        wEnterLove = b.flag(org.domi.furnace.api.event.entity.EntityEnterLoveModeEvent.class);
        wSpellCast = b.flag(org.domi.furnace.api.event.entity.EntitySpellCastEvent.class);
        wBatSleep = b.flag(org.domi.furnace.api.event.entity.BatToggleSleepEvent.class);
        wPiglinBarter = b.flag(org.domi.furnace.api.event.entity.PiglinBarterEvent.class);
        wHorseJump = b.flag(org.domi.furnace.api.event.entity.HorseJumpEvent.class);
        wStriderTemp = b.flag(org.domi.furnace.api.event.entity.StriderTemperatureChangeEvent.class);
        wWitchReady = b.flag(org.domi.furnace.api.event.entity.WitchReadyPotionEvent.class);
        wFertilizeEgg = b.flag(org.domi.furnace.api.event.entity.EntityFertilizeEggEvent.class);
        wArrowCount = b.flag(org.domi.furnace.api.event.entity.ArrowBodyCountChangeEvent.class);
        wExhaustion = b.flag(org.domi.furnace.api.event.player.PlayerExhaustionEvent.class);
        wRecipeDiscover = b.flag(org.domi.furnace.api.event.player.PlayerRecipeDiscoverEvent.class);
        wRecipeClick = b.flag(org.domi.furnace.api.event.player.PlayerRecipeBookClickEvent.class);
        wRecipeSettings = b.flag(org.domi.furnace.api.event.player.PlayerRecipeBookSettingsChangeEvent.class);
        wHarvest = b.flag(org.domi.furnace.api.event.player.PlayerHarvestBlockEvent.class);
        wBucketEntity = b.flag(org.domi.furnace.api.event.player.PlayerBucketEntityEvent.class);
        wUnknownEntity = b.flag(org.domi.furnace.api.event.player.PlayerUseUnknownEntityEvent.class);
        wRaidTrigger = b.flag(org.domi.furnace.api.event.world.RaidTriggerEvent.class);
        wRaidWave = b.flag(org.domi.furnace.api.event.world.RaidSpawnWaveEvent.class);
        wRaidFinish = b.flag(org.domi.furnace.api.event.world.RaidFinishEvent.class);
        wRaidStop = b.flag(org.domi.furnace.api.event.world.RaidStopEvent.class);
        wInternalError = b.flag(org.domi.furnace.api.event.server.ServerInternalErrorEvent.class);
        wEntityDye = b.flag(org.domi.furnace.api.event.entity.EntityDyeEvent.class);
        wWardenAngerChange = b.flag(org.domi.furnace.api.event.entity.WardenAngerChangeEvent.class);
        wPufferFishStateChange = b.flag(org.domi.furnace.api.event.entity.PufferFishStateChangeEvent.class);
        wShulkerDuplicate = b.flag(org.domi.furnace.api.event.entity.ShulkerDuplicateEvent.class);
        wTameableDeathMessage = b.flag(org.domi.furnace.api.event.entity.TameableDeathMessageEvent.class);
        wElderGuardianAppearance = b.flag(org.domi.furnace.api.event.entity.ElderGuardianAppearanceEvent.class);
        wEntityLoadCrossbow = b.flag(org.domi.furnace.api.event.entity.EntityLoadCrossbowEvent.class);
        wEntityEnterBlock = b.flag(org.domi.furnace.api.event.entity.EntityEnterBlockEvent.class);
        wTurtleGoHome = b.flag(org.domi.furnace.api.event.entity.TurtleGoHomeEvent.class);
        wEnderDragonFireballHit = b.flag(org.domi.furnace.api.event.entity.EnderDragonFireballHitEvent.class);
        wEnderDragonFlame = b.flag(org.domi.furnace.api.event.entity.EnderDragonFlameEvent.class);
        wEnderDragonShootFireball = b.flag(org.domi.furnace.api.event.entity.EnderDragonShootFireballEvent.class);
        wPlayerNameEntity = b.flag(org.domi.furnace.api.event.player.PlayerNameEntityEvent.class);
        wPlayerShieldDisable = b.flag(org.domi.furnace.api.event.player.PlayerShieldDisableEvent.class);
        wPlayerNaturallySpawnCreatures = b.flag(org.domi.furnace.api.event.player.PlayerNaturallySpawnCreaturesEvent.class);
        wItemMerge = b.flag(org.domi.furnace.api.event.entity.ItemMergeEvent.class);
        wEntityToggleSit = b.flag(EntityToggleSitEvent.class);
        wEntityPoseChange = b.flag(EntityPoseChangeEvent.class);
        wDragonChangePhase = b.flag(org.domi.furnace.api.event.entity.EnderDragonChangePhaseEvent.class);
        wRegainHealth = b.flag(org.domi.furnace.api.event.entity.EntityRegainHealthEvent.class);
        wExplosionPrime = b.flag(org.domi.furnace.api.event.entity.ExplosionPrimeEvent.class);
        wCreeperPower = b.flag(org.domi.furnace.api.event.entity.CreeperPowerEvent.class);
        wCreeperIgnite = b.flag(org.domi.furnace.api.event.entity.CreeperIgniteEvent.class);
        wPigZombieAnger = b.flag(org.domi.furnace.api.event.entity.PigZombieAngerEvent.class);
        wPotionEffect = b.flag(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.class);
        wEntityRemove = b.flag(org.domi.furnace.api.event.entity.EntityRemoveEvent.class);
        wEntityBreed = b.flag(EntityBreedEvent.class);
        wEntityTarget = b.flag(EntityTargetEvent.class);
        wFunctionExecute = b.flag(FunctionExecuteEvent.class);
        wFunctionCommand = b.flag(FunctionCommandEvent.class);
        wGameRuleChange = b.flag(org.domi.furnace.api.event.world.GameRuleChangeEvent.class);
        wServerListPing = b.flag(ServerListPingEvent.class);
        wUnknownCommand = b.flag(org.domi.furnace.api.event.server.UnknownCommandEvent.class);
        wBlockPhysics = b.flag(BlockPhysicsEvent.class);
        wBlockRedstone = b.flag(BlockRedstoneEvent.class);
        wBlockFromTo = b.flag(BlockFromToEvent.class);
        wBlockGrow = b.flag(BlockGrowEvent.class);
        wBlockBurn = b.flag(BlockBurnEvent.class);
        wBlockIgnite = b.flag(BlockIgniteEvent.class);
        wLeavesDecay = b.flag(LeavesDecayEvent.class);
        wPrepareItemCraft = b.flag(PrepareItemCraftEvent.class);
        wFurnaceBurn = b.flag(FurnaceBurnEvent.class);
        wFurnaceSmelt = b.flag(FurnaceSmeltEvent.class);
        wInventoryMoveItem = b.flag(InventoryMoveItemEvent.class);
        wInventoryPickupItem = b.flag(org.domi.furnace.api.event.inventory.InventoryPickupItemEvent.class);
        wBlockForm = b.flag(BlockFormEvent.class);
        wBlockSpread = b.flag(BlockSpreadEvent.class);
        wBlockFade = b.flag(BlockFadeEvent.class);
        wCauldronLevelChange = b.flag(org.domi.furnace.api.event.block.BlockCauldronLevelChangeEvent.class);
        wBlockMoistureChange = b.flag(org.domi.furnace.api.event.block.BlockMoistureChangeEvent.class);
        wBlockDestroy = b.flag(org.domi.furnace.api.event.block.BlockDestroyEvent.class);
        wEntitiesUnload = b.flag(org.domi.furnace.api.event.world.EntitiesUnloadEvent.class);
        wDragonEggForm = b.flag(org.domi.furnace.api.event.block.DragonEggFormEvent.class);
        wBellRing = b.flag(org.domi.furnace.api.event.block.BellRingEvent.class);
        wBellResonate = b.flag(org.domi.furnace.api.event.block.BellResonateEvent.class);
        wBellReveal = b.flag(org.domi.furnace.api.event.block.BellRevealRaiderEvent.class);
        wTargetHit = b.flag(org.domi.furnace.api.event.block.TargetHitEvent.class);
        wBlockDropItem = b.flag(org.domi.furnace.api.event.block.BlockDropItemEvent.class);
        wPrepareItemEnchant = b.flag(PrepareItemEnchantEvent.class);
        wEnchantItem = b.flag(EnchantItemEvent.class);
        wPrepareAnvil = b.flag(PrepareAnvilEvent.class);
        wAnvilDamaged = b.flag(org.domi.furnace.api.event.inventory.AnvilDamagedEvent.class);
        wBrew = b.flag(BrewEvent.class);
        wBrewingStandFuel = b.flag(BrewingStandFuelEvent.class);
        wBrewingStart = b.flag(BrewingStartEvent.class);
        wBeaconActivated = b.flag(BeaconActivatedEvent.class);
        wSheepDyeWool = b.flag(SheepDyeWoolEvent.class);
        wSignChange = b.flag(SignChangeEvent.class);
        wBlockDamage = b.flag(org.domi.furnace.api.event.block.BlockDamageEvent.class);
        wBlockDamageAbort = b.flag(org.domi.furnace.api.event.block.BlockDamageAbortEvent.class);
        wBlockDispense = b.flag(org.domi.furnace.api.event.block.BlockDispenseEvent.class);
        wStructureGrow = b.flag(org.domi.furnace.api.event.world.StructureGrowEvent.class);
        wSpongeAbsorb = b.flag(org.domi.furnace.api.event.block.SpongeAbsorbEvent.class);
        wCanBuild = b.flag(org.domi.furnace.api.event.block.BlockCanBuildEvent.class);
        wShearBlock = b.flag(org.domi.furnace.api.event.block.PlayerShearBlockEvent.class);
        wBlockReceive = b.flag(org.domi.furnace.api.event.block.BlockReceiveGameEvent.class);
        wSculkBloom = b.flag(org.domi.furnace.api.event.block.SculkBloomEvent.class);
        wPrepareResult = b.flag(org.domi.furnace.api.event.inventory.PrepareResultEvent.class);
        wTntPrime = b.flag(org.domi.furnace.api.event.block.TntPrimeEvent.class);
        wBreakProgress = b.flag(org.domi.furnace.api.event.block.BlockBreakProgressUpdateEvent.class);
        wDispenseLoot = b.flag(org.domi.furnace.api.event.block.BlockDispenseLootEvent.class);
        wVaultDisplay = b.flag(org.domi.furnace.api.event.block.VaultDisplayItemEvent.class);
        wBlockShear = b.flag(org.domi.furnace.api.event.block.BlockShearEntityEvent.class);
        wFluidLevel = b.flag(org.domi.furnace.api.event.block.FluidLevelChangeEvent.class);
        wHopperSearch = b.flag(org.domi.furnace.api.event.inventory.HopperInventorySearchEvent.class);
        wFertilize = b.flag(org.domi.furnace.api.event.block.BlockFertilizeEvent.class);
        wBlockDispenseArmor = b.flag(org.domi.furnace.api.event.block.BlockDispenseArmorEvent.class);
        wBlockPreDispense = b.flag(org.domi.furnace.api.event.block.BlockPreDispenseEvent.class);
        wBlockBreakBlock = b.flag(org.domi.furnace.api.event.block.BlockBreakBlockEvent.class);
        wBlockFailedDispense = b.flag(org.domi.furnace.api.event.block.BlockFailedDispenseEvent.class);
        wCompostItem = b.flag(CompostItemEvent.class);
        wEntityCompostItem = b.flag(EntityCompostItemEvent.class);
        wPlayerDeepSleep = b.flag(PlayerDeepSleepEvent.class);
        wAttackCooldownReset = b.flag(org.domi.furnace.api.event.player.PlayerAttackEntityCooldownResetEvent.class);
        wPlayerBedFailEnter = b.flag(org.domi.furnace.api.event.player.PlayerBedFailEnterEvent.class);
        wPlayerLinksSend = b.flag(org.domi.furnace.api.event.player.PlayerLinksSendEvent.class);
        wPlayerLaunchProjectile = b.flag(org.domi.furnace.api.event.player.PlayerLaunchProjectileEvent.class);
        wPlayerElytraBoost = b.flag(org.domi.furnace.api.event.player.PlayerElytraBoostEvent.class);
        wEntityInteract = b.flag(org.domi.furnace.api.event.entity.EntityInteractEvent.class);
        wHangingPlace = b.flag(org.domi.furnace.api.event.hanging.HangingPlaceEvent.class);
        wBucketFill = b.flag(org.domi.furnace.api.event.player.PlayerBucketFillEvent.class);
        wBucketEmpty = b.flag(org.domi.furnace.api.event.player.PlayerBucketEmptyEvent.class);
        wPlayerItemDamage = b.flag(org.domi.furnace.api.event.player.PlayerItemDamageEvent.class);
        wPlayerItemBreak = b.flag(org.domi.furnace.api.event.player.PlayerItemBreakEvent.class);
        wVehicleUpdate = b.flag(org.domi.furnace.api.event.vehicle.VehicleUpdateEvent.class);
        wVehicleMove = b.flag(org.domi.furnace.api.event.vehicle.VehicleMoveEvent.class);
        wPlayerArmorChange = b.flag(org.domi.furnace.api.event.player.PlayerArmorChangeEvent.class);
        wEquipmentChanged = b.flag(org.domi.furnace.api.event.entity.EntityEquipmentChangedEvent.class);
        wEffectTick = b.flag(org.domi.furnace.api.event.entity.EntityEffectTickEvent.class);
        wSmashAttack = b.flag(org.domi.furnace.api.event.entity.EntityAttemptSmashAttackEvent.class);
        wClientTickEnd = b.flag(org.domi.furnace.api.event.player.PlayerClientTickEndEvent.class);
        wClientLoaded = b.flag(org.domi.furnace.api.event.player.PlayerClientLoadedWorldEvent.class);
        wPlayerTakeLecternBook = b.flag(org.domi.furnace.api.event.player.PlayerTakeLecternBookEvent.class);
        wLecternPageChange = b.flag(org.domi.furnace.api.event.player.PlayerLecternPageChangeEvent.class);
        wFireworkExplode = b.flag(org.domi.furnace.api.event.entity.FireworkExplodeEvent.class);
        wRiptide = b.flag(org.domi.furnace.api.event.player.PlayerRiptideEvent.class);
        wStopUsingItem = b.flag(org.domi.furnace.api.event.player.PlayerStopUsingItemEvent.class);
        wEntityDamageItem = b.flag(org.domi.furnace.api.event.entity.EntityDamageItemEvent.class);
        wToggleGlide = b.flag(org.domi.furnace.api.event.entity.EntityToggleGlideEvent.class);
        wToggleSwim = b.flag(org.domi.furnace.api.event.entity.EntityToggleSwimEvent.class);
        wPlayerFailMove = b.flag(org.domi.furnace.api.event.player.PlayerFailMoveEvent.class);
        wPlayerTrade = b.flag(org.domi.furnace.api.event.player.PlayerTradeEvent.class);
        wPlayerPurchase = b.flag(org.domi.furnace.api.event.player.PlayerPurchaseEvent.class);
        wInsertLecternBook = b.flag(org.domi.furnace.api.event.player.PlayerInsertLecternBookEvent.class);
        wEntityResurrect = b.flag(org.domi.furnace.api.event.entity.EntityResurrectEvent.class);
        wPlayerShearEntity = b.flag(org.domi.furnace.api.event.player.PlayerShearEntityEvent.class);
        wPlayerArmSwing = b.flag(org.domi.furnace.api.event.player.PlayerArmSwingEvent.class);
        wPlayerStatisticIncrement = b.flag(org.domi.furnace.api.event.player.PlayerStatisticIncrementEvent.class);
        wPlayerChangeBeaconEffect = b.flag(org.domi.furnace.api.event.player.PlayerChangeBeaconEffectEvent.class);
        wGenericGameEvent = b.flag(org.domi.furnace.api.event.world.GenericGameEvent.class);
        wPlayerPostRespawn = b.flag(org.domi.furnace.api.event.player.PlayerPostRespawnEvent.class);
        wPlayerTeleportEndGateway = b.flag(org.domi.furnace.api.event.player.PlayerTeleportEndGatewayEvent.class);
        wWitchConsumePotion = b.flag(org.domi.furnace.api.event.entity.WitchConsumePotionEvent.class);
        wTurtleStartDigging = b.flag(org.domi.furnace.api.event.entity.TurtleStartDiggingEvent.class);
        wTurtleLayEgg = b.flag(org.domi.furnace.api.event.entity.TurtleLayEggEvent.class);
        wBeaconDeactivated = b.flag(BeaconDeactivatedEvent.class);
        wBeaconEffect = b.flag(BeaconEffectEvent.class);
        wFurnaceStartSmelt = b.flag(FurnaceStartSmeltEvent.class);
        wCampfireStart = b.flag(CampfireStartEvent.class);
        wVehicleEnter = b.flag(VehicleEnterEvent.class);
        wEntityMount = b.flag(EntityMountEvent.class);
        wEntityUnleash = b.flag(org.domi.furnace.api.event.entity.EntityUnleashEvent.class);
        wPlayerLeashEntity = b.flag(org.domi.furnace.api.event.player.PlayerLeashEntityEvent.class);
        wItemMoved = b.flag(org.domi.furnace.api.event.inventory.InventoryItemMovedEvent.class);
        wExtinguish = b.flag(org.domi.furnace.api.event.block.BlockExtinguishEvent.class);
        wFireTicks = b.flag(org.domi.furnace.api.event.entity.EntityFireTicksChangeEvent.class);
        wEntityPlace = b.flag(org.domi.furnace.api.event.entity.EntityPlaceEvent.class);
        wTeleportBlocked = b.flag(org.domi.furnace.api.event.entity.EntityTeleportBlockedEvent.class);
        wCollide = b.flag(org.domi.furnace.api.event.entity.EntityCollideEvent.class);
        wCauldronWash = b.flag(org.domi.furnace.api.event.player.PlayerCauldronWashEvent.class);
        wOpenBook = b.flag(org.domi.furnace.api.event.player.PlayerOpenBookEvent.class);
        wBowNoArrow = b.flag(org.domi.furnace.api.event.player.PlayerBowWithoutArrowEvent.class);
        wVaultState = b.flag(org.domi.furnace.api.event.block.VaultStateChangeEvent.class);
        wTrialSpawnerState = b.flag(org.domi.furnace.api.event.block.TrialSpawnerStateChangeEvent.class);
        wSnifferState = b.flag(org.domi.furnace.api.event.entity.SnifferStateChangeEvent.class);
        wCrafterCraft = b.flag(org.domi.furnace.api.event.block.CrafterCraftEvent.class);
        wVehicleExit = b.flag(VehicleExitEvent.class);
        wEntityDismount = b.flag(EntityDismountEvent.class);
        wPlayerFish = b.flag(PlayerFishEvent.class);
        wPlayerPortal = b.flag(PlayerPortalEvent.class);
        wEntityPortal = b.flag(EntityPortalEvent.class);
        wEntityTeleport = b.flag(org.domi.furnace.api.event.entity.EntityTeleportEvent.class);
        wEntityPortalEnter = b.flag(org.domi.furnace.api.event.entity.EntityPortalEnterEvent.class);
        wEntityPortalReady = b.flag(org.domi.furnace.api.event.entity.EntityPortalReadyEvent.class);
        wEntityPortalExit = b.flag(org.domi.furnace.api.event.entity.EntityPortalExitEvent.class);
        wPortalCreate = b.flag(PortalCreateEvent.class);
        wWeatherChange = b.flag(org.domi.furnace.api.event.world.WeatherChangeEvent.class);
        wThunderChange = b.flag(org.domi.furnace.api.event.world.ThunderChangeEvent.class);
        wTimeSkip = b.flag(org.domi.furnace.api.event.world.TimeSkipEvent.class);
        wLightningStrike = b.flag(org.domi.furnace.api.event.entity.LightningStrikeEvent.class);
        wLootGenerate = b.flag(org.domi.furnace.api.event.world.LootGenerateEvent.class);
        wLootReplenish = b.flag(org.domi.furnace.api.event.world.LootableReplenishEvent.class);
        wBorderCenter = b.flag(org.domi.furnace.api.event.world.WorldBorderCenterChangeEvent.class);
        wBorderBounds = b.flag(org.domi.furnace.api.event.world.WorldBorderBoundsChangeEvent.class);
        wBorderFinish = b.flag(org.domi.furnace.api.event.world.WorldBorderBoundsChangeFinishEvent.class);
        wPlayerEditBook = b.flag(PlayerEditBookEvent.class);
        wCustomClick = b.flag(org.domi.furnace.api.event.player.PlayerCustomClickEvent.class);
        wEntityChangeBlock = b.flag(org.domi.furnace.api.event.entity.EntityChangeBlockEvent.class);
        wEntityBreakDoor = b.flag(org.domi.furnace.api.event.entity.EntityBreakDoorEvent.class);
    }

    private EventBusImpl bus() { return host.eventsImpl(); }

    private org.domi.furnace.server.world.ItemRegistry items() { return host.core().world().itemRegistry(); }

    @Override
    public float entityDamage(LivingEntity e, String cause, float amount, org.domi.furnace.server.entity.Rider causing,
                              org.domi.furnace.server.entity.Rider direct) {
        if (!wEntityDamage.on()) return amount;
        EntityDamageEvent ev = bus().call(new EntityDamageEvent(EntityHandle.of(host, e), causeKey(cause), amount,
                Causes.damage(causing, direct), riderHandle(direct), riderHandle(causing)).withWeapon(weaponOf(direct)));
        return ev.isCancelled() ? -1f : ev.damage();
    }

    @Override
    public float playerDamage(Player p, String cause, float amount, org.domi.furnace.server.entity.Rider causing,
                              org.domi.furnace.server.entity.Rider direct) {
        if (!wEntityDamage.on()) return amount;
        EntityDamageEvent ev = bus().call(new EntityDamageEvent(host.player(p), causeKey(cause), amount,
                Causes.damage(causing, direct), riderHandle(direct), riderHandle(causing)).withWeapon(weaponOf(direct)));
        return ev.isCancelled() ? -1f : ev.damage();
    }

    @Override
    public boolean wantsEntityDamage() { return wEntityDamage.on(); }

    /** 단계 값 배열 m 을 이벤트에 그대로 붙인다 — 처리기가 바꾼 값이 m 에 남는다. */
    @Override
    public boolean entityDamage(LivingEntity e, String cause, org.domi.furnace.server.entity.Rider causing,
                                org.domi.furnace.server.entity.Rider direct, org.domi.furnace.server.entity.damage.ServerDamagePreview preview, double[] m) {
        if (!wEntityDamage.on()) return true;
        float amount = (float) m[org.domi.furnace.api.event.entity.DamagePreview.BASE];
        var x = org.domi.furnace.server.entity.damage.DamageContext.take();
        if (x != null && x.direct() != null) direct = x.direct();
        var ev = sourced(new EntityDamageEvent(EntityHandle.of(host, e), causeKey(cause), amount,
                Causes.damage(causing, direct), riderHandle(direct), riderHandle(causing)).withWeapon(weaponOf(direct)).withPreview(preview, m), x, e.level().dimension(), cause);
        return org.domi.furnace.server.entity.damage.DamageContext.run(null, () -> !bus().call(ev).isCancelled());
    }

    @Override
    public boolean playerDamage(Player p, String cause, org.domi.furnace.server.entity.Rider causing,
                                org.domi.furnace.server.entity.Rider direct, org.domi.furnace.server.entity.damage.ServerDamagePreview preview, double[] m) {
        if (!wEntityDamage.on()) return true;
        float amount = (float) m[org.domi.furnace.api.event.entity.DamagePreview.BASE];
        var x = org.domi.furnace.server.entity.damage.DamageContext.take();
        if (x != null && x.direct() != null) direct = x.direct();
        var ev = sourced(new EntityDamageEvent(host.player(p), causeKey(cause), amount,
                Causes.damage(causing, direct), riderHandle(direct), riderHandle(causing)).withWeapon(weaponOf(direct)).withPreview(preview, m), x, p.dimension(), cause);
        return org.domi.furnace.server.entity.damage.DamageContext.run(null, () -> !bus().call(ev).isCancelled());
    }

    @Override
    public float nonLivingDamage(org.domi.furnace.server.entity.Entity e, String cause, float amount, org.domi.furnace.server.entity.Rider causing,
                                 org.domi.furnace.server.entity.Rider direct, boolean startCancelled) {
        var x = org.domi.furnace.server.entity.damage.DamageContext.take();
        if (!wEntityDamage.on()) return startCancelled ? Float.NaN : amount;
        if (x != null && x.direct() != null) direct = x.direct();
        // 단계 배열 없이 부르면 호환 계층이 Paper 처럼 BASE 하나(함수 ZERO)로 만든다
        var ev = sourced(new EntityDamageEvent(EntityHandle.of(host, e), causeKey(cause), amount,
                Causes.damage(causing, direct), riderHandle(direct), riderHandle(causing)).withWeapon(weaponOf(direct)), x, e.level().dimension(), cause);
        if (startCancelled) ev.setCancelled(true);
        org.domi.furnace.server.entity.damage.DamageContext.run(null, () -> { bus().call(ev); return true; });
        return ev.isCancelled() ? Float.NaN : ev.damage();
    }

    @Override
    public boolean wantsCombust() { return wCombust.on(); }

    @Override
    public float entityCombust(org.domi.furnace.server.entity.Rider target, float seconds, org.domi.furnace.server.entity.Rider combuster,
                               org.domi.furnace.server.block.Pos block, boolean byBlock) {
        if (!wCombust.on()) return seconds;
        String world = target instanceof Player p ? p.dimension() : ((org.domi.furnace.server.entity.Entity) target).level().dimension();
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityCombustEvent(riderHandle(target), seconds, riderHandle(combuster), byBlock,
                block == null ? null : world, apiPos(block)));
        return ev.isCancelled() ? Float.NaN : ev.duration();
    }

    /** EntityDamageEvent#weapon 의 값(바닐라 DamageSource.getWeaponItem). 스택은 지금 잡고(불변), API 값으로는 물을 때 바꾼다. */
    private java.util.function.Supplier<org.domi.furnace.api.item.ItemStack> weaponOf(org.domi.furnace.server.entity.Rider direct) {
        ItemStack s = ApiDamage.weapon(direct);
        return s == null || s.isEmpty() ? null : () -> ApiConvert.item(s, items());
    }

    /** 부른 쪽이 건 Paper 덧붙임(블록·이벤트용 때린 엔티티·표시)과 #is_explosion 여부를 이벤트에 싣는다. */
    private EntityDamageEvent sourced(EntityDamageEvent ev, org.domi.furnace.server.entity.damage.DamageContext.Extras x, String dimension, String cause) {
        int flags = org.domi.furnace.server.entity.damage.DamageType.keyHasTag(cause, "is_explosion") ? EntityDamageEvent.EXPLOSION : 0;
        if (x == null) return flags == 0 ? ev : ev.withSource(null, null, null, null, null, flags);
        if (x.location() != null) ev.withLocation(new org.domi.furnace.api.world.Location(dimension, x.location()[0], x.location()[1], x.location()[2]));
        return ev.withSource(dimension, apiPos(x.block()), apiPos(x.statePos()), x.state() == 0 ? null : data(x.state()),
                x.customDamager() == null ? null : EntityHandle.of(host, x.customDamager()), flags | x.flags());
    }

    private static org.domi.furnace.api.world.BlockPos apiPos(org.domi.furnace.server.block.Pos p) {
        return p == null ? null : new org.domi.furnace.api.world.BlockPos(p.x(), p.y(), p.z());
    }

    @Override
    public boolean wantsDamageCalc() { return wEntityDamageCalculate.on(); }

    @Override
    public EntityDamageCalculateEvent entityDamageCalc(LivingEntity e, String cause, org.domi.furnace.server.entity.Rider causing,
                                                       org.domi.furnace.server.entity.Rider direct, float base, float absorption, DamageRules rules) {
        return bus().call(new EntityDamageCalculateEvent(EntityHandle.of(host, e), causeKey(cause), riderHandle(causing), riderHandle(direct), base, absorption, rules));
    }

    @Override
    public EntityDamageCalculateEvent playerDamageCalc(Player p, String cause, org.domi.furnace.server.entity.Rider causing,
                                                       org.domi.furnace.server.entity.Rider direct, float base, float absorption, DamageRules rules) {
        return bus().call(new EntityDamageCalculateEvent(host.player(p), causeKey(cause), riderHandle(causing), riderHandle(direct), base, absorption, rules));
    }

    /** 서버의 죽인 피해 → API 값(엔티티는 핸들, 명시 위치는 죽은 쪽 차원). */
    public org.domi.furnace.api.event.entity.KillingDamage killingDamage(org.domi.furnace.server.entity.damage.DeathSource k, String dimension) {
        if (k == null) return org.domi.furnace.api.event.entity.KillingDamage.GENERIC;
        double[] at = k.location();
        return new org.domi.furnace.api.event.entity.KillingDamage(causeKey(k.type()), riderHandle(k.causing()), riderHandle(k.direct()),
                at == null ? null : new org.domi.furnace.api.world.Location(dimension, at[0], at[1], at[2]));
    }

    private static String causeKey(String cause) { return cause.indexOf(':') < 0 ? "minecraft:" + cause : cause; }

    private org.domi.furnace.api.entity.Entity riderHandle(org.domi.furnace.server.entity.Rider r) {
        return r instanceof Player p ? host.player(p) : r instanceof Entity e ? EntityHandle.of(host, e) : null;
    }

    @Override
    public boolean wantsEntityDeath() { return wEntityDeath.on() || wDeathDrops.on(); }   // 떨어진 개체를 모으려면 같은 길을 탄다

    @Override
    public float criticalHit(Player p, org.domi.furnace.server.entity.Targetable target, boolean vanilla) {
        if (!wCriticalHit.on()) return vanilla ? 1.5F : Float.NaN;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerCriticalHitEvent(host.player(p), handleOf(target), vanilla));
        return ev.critical() ? ev.multiplier() : Float.NaN;
    }

    @Override
    public boolean wantsDeathDrops() { return wDeathDrops.on(); }

    @Override
    public void deathDrops(org.domi.furnace.server.entity.Rider victim, java.util.List<org.domi.furnace.server.entity.ItemEntity> items) {
        if (!wDeathDrops.on() || items.isEmpty()) return;
        bus().call(new org.domi.furnace.api.event.entity.DeathDropsSpawnedEvent(riderHandle(victim),
                items.stream().<org.domi.furnace.api.entity.Entity>map(i -> EntityHandle.of(host, i)).toList()));
    }

    @Override
    public EntityDeathOutcome entityDeath(LivingEntity e, java.util.List<ItemStack> drops, int droppedExp,
                                          org.domi.furnace.server.entity.damage.DeathSource killing, org.domi.furnace.api.event.entity.DeathSound sound) {
        var conv = new ApiDrops(drops, items());
        var made = new EntityDeathEvent((org.domi.furnace.api.entity.LivingEntity) EntityHandle.of(host, e), conv.api(), droppedExp, e.maxHealth())
                .withKillingDamage(killingDamage(killing, e.level().dimension()));
        made.deathSound(sound);
        var ev = bus().call(made);
        if (ev.isCancelled()) return new EntityDeathOutcome(true, ev.reviveHealth(), java.util.List.of(), 0, ev.deathSound());
        return new EntityDeathOutcome(false, ev.reviveHealth(), conv.back(ev.drops(), "EntityDeathEvent"), ev.droppedExp(), ev.deathSound());
    }

    @Override
    public boolean entitySpawn(Entity e) {
        // Bukkit 처럼 투사체·떨어진 아이템은 하위 이벤트로(EntitySpawnEvent 구독자도 받는다)
        if (e instanceof org.domi.furnace.server.entity.LightningBolt) {
            // CraftBukkit doEntityAddEventCalling: 번개는 EntitySpawnEvent 대신 LightningStrikeEvent. 명령·API·스포너가 만든 것만 여기서 부르고,
            // 원인을 정해 직접 부른 곳(strikeLightning)에서 들어오는 기본 스폰은 이미 이벤트를 거쳤으므로 다시 부르지 않는다.
            int cause = switch (e.spawnEventReason()) {
                case "COMMAND" -> LIGHTNING_COMMAND;
                case "CUSTOM" -> LIGHTNING_CUSTOM;
                case "SPAWNER" -> LIGHTNING_SPAWNER;
                default -> LIGHTNING_UNKNOWN;
            };
            if (cause == LIGHTNING_UNKNOWN && "DEFAULT".equals(e.spawnEventReason())) return true;
            return lightningStrike(e, cause);
        }
        if (e instanceof org.domi.furnace.server.entity.Projectile) {
            if (!wProjectileLaunch.on()) return true;
            return !bus().call(new ProjectileLaunchEvent(EntityHandle.of(host, e))).isCancelled();
        }
        if (e instanceof org.domi.furnace.server.entity.ItemEntity) {
            if (!wItemSpawn.on()) return true;
            return !bus().call(new ItemSpawnEvent(EntityHandle.of(host, e))).isCancelled();
        }
        if (e instanceof LivingEntity) {   // CraftBukkit 처럼 살아 있는 것은 스폰 이유가 붙은 CreatureSpawnEvent(EntitySpawnEvent 구독자도 받는다)
            if (!wCreatureSpawn.on()) return true;
            CreatureSpawnEvent.SpawnReason reason;
            try {
                reason = CreatureSpawnEvent.SpawnReason.valueOf(e.spawnEventReason());
            } catch (IllegalArgumentException ex) {
                reason = CreatureSpawnEvent.SpawnReason.DEFAULT;
            }
            return !bus().call(new CreatureSpawnEvent(EntityHandle.of(host, e), reason)).isCancelled();
        }
        if (!wEntitySpawn.on()) return true;
        return !bus().call(new EntitySpawnEvent(EntityHandle.of(host, e))).isCancelled();
    }

    @Override
    public void playerShowPlayer(Player viewer, Player shown) {
        if (!bus().hasSubscribers(org.domi.furnace.api.event.player.PlayerShowEntityEvent.class)) return;
        bus().call(new org.domi.furnace.api.event.player.PlayerShowEntityEvent(host.player(viewer), host.player(shown)));
    }

    @Override
    public boolean playerTrackEntity(Player viewer, org.domi.furnace.server.entity.Rider e) {
        return !wTrack.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerTrackEntityEvent(host.player(viewer), riderHandle(e))).isCancelled();
    }

    @Override
    public boolean listensUntrack() { return wUntrack.on(); }

    @Override
    public void playerUntrackEntity(Player viewer, org.domi.furnace.server.entity.Rider e) {
        if (wUntrack.on()) bus().call(new org.domi.furnace.api.event.player.PlayerUntrackEntityEvent(host.player(viewer), riderHandle(e)));
    }

    @Override
    public boolean playerInteractAtEntity(Player p, org.domi.furnace.server.entity.Rider target, int hand, ItemStack inHand, float x, float y, float z) {
        return !wPlayerInteractAtEntity.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerInteractAtEntityEvent(host.player(p), riderHandle(target),
                ApiConvert.item(inHand, items()), hand == 0, new org.domi.furnace.api.math.Vector3d(x, y, z))).isCancelled();
    }

    @Override
    public boolean playerInteractPlayer(Player p, Player target, int hand, ItemStack inHand) {
        return !wPlayerInteractEntity.on() || !bus().call(new PlayerInteractEntityEvent(host.player(p), host.player(target), ApiConvert.item(inHand, items()), hand == 0)).isCancelled();
    }

    @Override
    public boolean armorStandManipulate(Player p, Entity stand, ItemStack inHand, ItemStack onStand, org.domi.furnace.server.entity.EquipmentSlot slot, int hand) {
        return !wArmorStandManipulate.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerArmorStandManipulateEvent(host.player(p), EntityHandle.of(host, stand),
                ApiConvert.item(inHand, items()), ApiConvert.item(onStand, items()), org.domi.furnace.api.entity.EquipmentSlot.valueOf(slot.name()), hand == 0)).isCancelled();
    }

    @Override
    public boolean endermanAttackPlayer(Entity enderman, Player p, boolean vanilla) {
        if (!wEndermanAttack.on()) return vanilla;
        var ev = new org.domi.furnace.api.event.entity.EndermanAttackPlayerEvent(EntityHandle.of(host, enderman), host.player(p));
        ev.setCancelled(!vanilla);
        return !bus().call(ev).isCancelled();
    }

    @Override
    public boolean endermanEscape(Entity enderman, org.domi.furnace.api.event.entity.EndermanEscapeEvent.Reason reason) {
        return !wEndermanEscape.on() || !bus().call(new org.domi.furnace.api.event.entity.EndermanEscapeEvent(EntityHandle.of(host, enderman), reason)).isCancelled();
    }

    @Override
    public boolean entityJump(Entity e) {
        return !wEntityJump.on() || !bus().call(new org.domi.furnace.api.event.entity.EntityJumpEvent(EntityHandle.of(host, e))).isCancelled();
    }

    @Override
    public boolean listensToPathfind() { return wPathfind.on(); }

    @Override
    public boolean entityPathfind(Entity mob, org.domi.furnace.server.block.Pos target, org.domi.furnace.server.entity.Rider follow) {
        return !wPathfind.on() || !bus().call(new org.domi.furnace.api.event.entity.EntityPathfindEvent(EntityHandle.of(host, mob),
                new Location(mob.dimensionKey(), target.x(), target.y(), target.z(), 0.0F, 0.0F), riderHandle(follow))).isCancelled();
    }

    @Override
    public void entityInWorld(org.domi.furnace.server.entity.Rider e, String dimension, boolean added) {
        if (added ? !wAddToWorld.on() : !wRemoveFromWorld.on()) return;
        bus().call(added ? new org.domi.furnace.api.event.entity.EntityAddToWorldEvent(api(e), dimension) : new org.domi.furnace.api.event.entity.EntityRemoveFromWorldEvent(api(e), dimension));
    }

    @Override
    public boolean experienceOrbMerge(Entity target, Entity source) {
        return !wOrbMerge.on() || !bus().call(new org.domi.furnace.api.event.entity.ExperienceOrbMergeEvent(EntityHandle.of(host, target), EntityHandle.of(host, source))).isCancelled();
    }

    @Override
    public boolean skeletonHorseTrap(Entity horse, java.util.List<Player> eligible) {
        return !wHorseTrap.on() || !bus().call(new org.domi.furnace.api.event.entity.SkeletonHorseTrapEvent(EntityHandle.of(host, horse),
                eligible.stream().map(p -> (org.domi.furnace.api.entity.Player) host.player(p)).toList())).isCancelled();
    }

    @Override
    public boolean slimeWander(Entity slime, boolean swim) {
        if (swim) return !wSlimeSwim.on() || !bus().call(new org.domi.furnace.api.event.entity.SlimeSwimEvent(EntityHandle.of(host, slime))).isCancelled();
        return !wSlimeWander.on() || !bus().call(new org.domi.furnace.api.event.entity.SlimeWanderEvent(EntityHandle.of(host, slime))).isCancelled();
    }

    @Override
    public boolean slimeTarget(Entity slime, org.domi.furnace.server.entity.Rider target) {
        return !wSlimeTarget.on() || !bus().call(new org.domi.furnace.api.event.entity.SlimeTargetLivingEntityEvent(EntityHandle.of(host, slime), api(target))).isCancelled();
    }

    @Override
    public float slimeChangeDirection(Entity slime, float yaw) {
        if (!wSlimeTurn.on()) return yaw;
        var ev = bus().call(new org.domi.furnace.api.event.entity.SlimeChangeDirectionEvent(EntityHandle.of(host, slime), yaw));
        return ev.isCancelled() ? Float.NaN : ev.newYaw();
    }

    @Override
    public int slimeSplit(Entity slime, int count) {
        if (!wSlimeSplit.on()) return count;
        var ev = bus().call(new org.domi.furnace.api.event.entity.SlimeSplitEvent(EntityHandle.of(host, slime), count));
        return ev.isCancelled() ? 0 : Math.max(0, ev.count());
    }

    @Override
    public boolean listensInsideBlock() { return wInsideBlock.on(); }

    @Override
    public boolean entityInsideBlock(org.domi.furnace.server.entity.Rider e, org.domi.furnace.server.block.Pos pos) {
        return !wInsideBlock.on() || !bus().call(new org.domi.furnace.api.event.entity.EntityInsideBlockEvent(api(e), bp(pos))).isCancelled();
    }

    @Override
    public boolean entityDropItem(org.domi.furnace.server.entity.Rider e, Entity item) {
        return !wEntityDropItem.on() || !bus().call(new org.domi.furnace.api.event.entity.EntityDropItemEvent(api(e), EntityHandle.of(host, item))).isCancelled();
    }

    @Override
    public boolean sheepRegrowWool(Entity sheep) {
        return !wRegrowWool.on() || !bus().call(new org.domi.furnace.api.event.entity.SheepRegrowWoolEvent(EntityHandle.of(host, sheep))).isCancelled();
    }

    @Override
    public boolean playerCriterionGrant(Player p, String advancement, String criterion) {
        return !wCriterion.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerAdvancementCriterionGrantEvent(host.player(p), advancement, criterion)).isCancelled();
    }

    @Override
    public boolean playerReadyArrow(Player p, ItemStack bow, ItemStack arrow) {
        return !wReadyArrow.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerReadyArrowEvent(host.player(p),
                ApiConvert.item(bow, items()), ApiConvert.item(arrow, items()))).isCancelled();
    }

    @Override
    public boolean playerFlowerPot(Player p, org.domi.furnace.server.block.Pos pot, ItemStack item, boolean placing) {
        return !wFlowerPot.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerFlowerPotManipulateEvent(host.player(p), bp(pot),
                ApiConvert.item(item, items()), placing)).isCancelled();
    }

    @Override
    public boolean playerOpenSign(Player p, org.domi.furnace.server.block.Pos sign, boolean front, org.domi.furnace.api.event.player.PlayerOpenSignEvent.Cause cause) {
        return !wOpenSign.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerOpenSignEvent(host.player(p), bp(sign), front, cause)).isCancelled();
    }

    @Override
    public int[] playerPickItem(Player p, int target, int source, org.domi.furnace.server.block.Pos block,
            org.domi.furnace.server.entity.Entity entity, boolean includeData) {
        if (!wPickItem.on()) return new int[] {target, source};
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerPickItemEvent(host.player(p), target, source,
                block == null ? null : bp(block), entity == null ? null : api(entity), includeData));
        return ev.isCancelled() ? null : new int[] {ev.targetSlot(), ev.sourceSlot()};
    }

    @Override
    public boolean prePlayerAttack(Player p, org.domi.furnace.server.entity.Rider target, boolean willAttack) {
        return !wPreAttack.on() || !bus().call(new org.domi.furnace.api.event.player.PrePlayerAttackEntityEvent(host.player(p), api(target), willAttack)).isCancelled();
    }

    @Override
    public boolean listensVehicleBlockCollision() { return wVehicleBlock.on(); }

    @Override
    public void vehicleBlockCollision(Entity vehicle, org.domi.furnace.server.block.Pos block, double dx, double dy, double dz) {
        if (wVehicleBlock.on()) bus().call(new org.domi.furnace.api.event.vehicle.VehicleBlockCollisionEvent(EntityHandle.of(host, vehicle), bp(block), new org.domi.furnace.api.math.Vector3d(dx, dy, dz)));
    }

    @Override
    public boolean vehicleEntityCollision(Entity vehicle, org.domi.furnace.server.entity.Rider other) {
        return !wVehicleEntity.on() || !bus().call(new org.domi.furnace.api.event.vehicle.VehicleEntityCollisionEvent(EntityHandle.of(host, vehicle), api(other))).isCancelled();
    }

    @Override
    public EggHatch eggHatch(Entity egg, Player thrower, EggHatch v) {
        if (thrower != null && wEggThrow.on()) {
            var ev = bus().call(new org.domi.furnace.api.event.player.PlayerEggThrowEvent(host.player(thrower), EntityHandle.of(host, egg), v.hatching(), v.count(), v.type()));
            v = new EggHatch(ev.hatching(), ev.hatches(), ev.hatchType());
        }
        if (wEggHatch.on()) {
            var ev = bus().call(new org.domi.furnace.api.event.entity.ThrownEggHatchEvent(EntityHandle.of(host, egg), v.hatching(), v.count(), v.type()));
            v = new EggHatch(ev.hatching(), ev.hatches(), ev.hatchType());
        }
        return v;
    }

    @Override
    public boolean listensPickupArrow() { return wPickupArrow.on(); }

    @Override
    public boolean playerPickupArrow(Player p, org.domi.furnace.server.entity.ItemEntity item, Entity arrow) {
        return !wPickupArrow.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerPickupArrowEvent(host.player(p), EntityHandle.of(host, item),
                EntityHandle.of(host, arrow))).isCancelled();
    }

    @Override
    public boolean playerInventorySlotChange(Player p, int rawSlot, int slot, ItemStack before, ItemStack after) {
        return !wSlotChange.on() || bus().call(new org.domi.furnace.api.event.player.PlayerInventorySlotChangeEvent(host.player(p), rawSlot, slot,
                ApiConvert.item(before, items()), ApiConvert.item(after, items()), true)).triggerAdvancements();
    }

    @Override
    public org.domi.furnace.server.trade.MerchantOffer villagerAcquireTrade(Entity merchant, org.domi.furnace.server.trade.MerchantOffer offer) {
        if (!wAcquireTrade.on()) return offer;
        var was = EntityHandle.MerchantHandle.toApi(offer, items());
        var ev = bus().call(new org.domi.furnace.api.event.entity.VillagerAcquireTradeEvent(EntityHandle.of(host, merchant), was));
        if (ev.isCancelled()) return null;
        return ev.recipe() == was ? offer : EntityHandle.MerchantHandle.toServer(ev.recipe(), items());
    }

    @Override
    public boolean villagerReplenishTrade(Entity merchant, org.domi.furnace.server.trade.MerchantOffer offer) {
        return !wReplenishTrade.on() || !bus().call(new org.domi.furnace.api.event.entity.VillagerReplenishTradeEvent(EntityHandle.of(host, merchant),
                EntityHandle.MerchantHandle.toApi(offer, items()))).isCancelled();
    }

    private static PreSpawn outcome(boolean cancelled, boolean abort) { return !cancelled ? PreSpawn.GO : abort ? PreSpawn.ABORT : PreSpawn.SKIP; }

    @Override
    public PreSpawn preCreatureSpawn(String dimension, double x, double y, double z, String type, String reason) {
        if (!wPreCreatureSpawn.on()) return PreSpawn.GO;
        var ev = bus().call(new org.domi.furnace.api.event.entity.PreCreatureSpawnEvent(new Location(dimension, x, y, z, 0.0F, 0.0F), type,
                org.domi.furnace.api.event.entity.CreatureSpawnEvent.SpawnReason.valueOf(reason), false));
        return outcome(ev.isCancelled(), ev.abortSpawn());
    }

    @Override
    public PreSpawn preSpawnerSpawn(String dimension, double x, double y, double z, String type, org.domi.furnace.server.block.Pos spawner) {
        if (!wPreSpawnerSpawn.on()) return PreSpawn.GO;
        var ev = bus().call(new org.domi.furnace.api.event.entity.PreSpawnerSpawnEvent(new Location(dimension, x, y, z, 0.0F, 0.0F), type,
                org.domi.furnace.api.event.entity.CreatureSpawnEvent.SpawnReason.SPAWNER, new Location(dimension, spawner.x(), spawner.y(), spawner.z(), 0.0F, 0.0F), false));
        return outcome(ev.isCancelled(), ev.abortSpawn());
    }

    @Override
    public PreSpawn phantomPreSpawn(String dimension, org.domi.furnace.server.block.Pos at, Player target) {
        if (!wPhantomPreSpawn.on()) return PreSpawn.GO;
        var ev = bus().call(new org.domi.furnace.api.event.entity.PhantomPreSpawnEvent(new Location(dimension, at.x(), at.y(), at.z(), 0.0F, 0.0F), "minecraft:phantom",
                org.domi.furnace.api.event.entity.CreatureSpawnEvent.SpawnReason.NATURAL, host.player(target), false));
        return outcome(ev.isCancelled(), ev.abortSpawn());
    }

    @Override
    public boolean listensEntityMove() { return wEntityMove.on(); }

    @Override
    public TeleportTarget entityMove(Entity e, double fx, double fy, double fz, float fyaw, float fpitch) {
        if (!wEntityMove.on()) return null;
        Location from = new Location(e.dimensionKey(), fx, fy, fz, fyaw, fpitch), to = here(e);
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityMoveEvent(EntityHandle.of(host, e), from, to));
        Location go = ev.isCancelled() || ev.to() == null ? from : ev.to();
        return go.equals(to) ? null : new TeleportTarget(go.world(), go.x(), go.y(), go.z(), go.yaw(), go.pitch());
    }

    @Override
    public boolean listensAirChange() { return wAirChange.on(); }

    @Override
    public int entityAirChange(org.domi.furnace.server.entity.Rider who, int amount) {
        if (!wAirChange.on()) return amount;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityAirChangeEvent(riderHandle(who), amount));
        return ev.isCancelled() ? AIR_CANCELLED : ev.amount();
    }

    @Override
    public boolean playerMove(Player p, double fx, double fy, double fz, float fyaw, float fpitch,
                              double tx, double ty, double tz, float tyaw, float tpitch) {
        if (!wPlayerMove.on()) return true;
        String w = p.dimension();
        return !bus().call(new PlayerMoveEvent(host.player(p), new Location(w, fx, fy, fz, fyaw, fpitch), new Location(w, tx, ty, tz, tyaw, tpitch))).isCancelled();
    }

    @Override
    public MoveResult playerMoveResult(Player p, double fx, double fy, double fz, float fyaw, float fpitch,
                                       double tx, double ty, double tz, float tyaw, float tpitch) {
        if (!wPlayerMove.on()) return new MoveResult(false, null);
        String w = p.dimension();
        var to = new Location(w, tx, ty, tz, tyaw, tpitch);
        var ev = bus().call(new PlayerMoveEvent(host.player(p), new Location(w, fx, fy, fz, fyaw, fpitch), to));
        Location t = ev.to();
        if (ev.isCancelled() || t == null) return new MoveResult(true, null);
        if (t.equals(to)) return new MoveResult(false, null);
        return new MoveResult(false, new TeleportTarget(t.world(), t.x(), t.y(), t.z(), t.yaw(), t.pitch()));
    }

    @Override
    public double[] playerJump(Player p, double fx, double fy, double fz, float fyaw, float fpitch,
                               double tx, double ty, double tz, float tyaw, float tpitch) {
        if (!wPlayerJump.on()) return null;
        String w = p.dimension();
        var e = bus().call(new org.domi.furnace.api.event.player.PlayerJumpEvent(host.player(p), new Location(w, fx, fy, fz, fyaw, fpitch),
                new Location(w, tx, ty, tz, tyaw, tpitch)));
        if (!e.isCancelled()) return null;
        var f = e.from();
        return new double[] {f.x(), f.y(), f.z(), f.yaw(), f.pitch()};
    }

    @Override
    public double[] playerVelocity(Player p, double[] v) {
        if (!wPlayerVelocity.on()) return v;
        var e = bus().call(new org.domi.furnace.api.event.player.PlayerVelocityEvent(host.player(p), v[0], v[1], v[2]));
        return e.isCancelled() ? null : new double[] {e.vx(), e.vy(), e.vz()};
    }

    @Override
    public boolean playerTeleport(Player p, double x, double y, double z) {
        return playerTeleport(p, x, y, z, p.yaw(), p.pitch());
    }

    @Override
    public boolean playerTeleport(Player p, double x, double y, double z, float yaw, float pitch) {
        return playerTeleport(p, x, y, z, yaw, pitch, "UNKNOWN");
    }

    @Override
    public boolean playerTeleport(Player p, double x, double y, double z, float yaw, float pitch, String cause) {
        return playerTeleport(p, x, y, z, yaw, pitch, cause, 0);
    }

    @Override
    public boolean playerTeleport(Player p, double x, double y, double z, float yaw, float pitch, String cause, int relativeFlags) {
        if (!wPlayerTeleport.on()) return true;
        String w = p.dimension();
        return !bus().call(new PlayerTeleportEvent(host.player(p), new Location(w, p.x(), p.y(), p.z(), p.yaw(), p.pitch()),
                new Location(w, x, y, z, yaw, pitch), cause, relativeFlags)).isCancelled();
    }

    @Override
    public boolean playerTeleport(Player p, String dimension, double x, double y, double z, float yaw, float pitch) {
        return playerTeleport(p, dimension, x, y, z, yaw, pitch, "UNKNOWN");
    }

    @Override
    public boolean playerTeleport(Player p, String dimension, double x, double y, double z, float yaw, float pitch, String cause) {
        if (!wPlayerTeleport.on()) return true;
        return !bus().call(new PlayerTeleportEvent(host.player(p), new Location(p.dimension(), p.x(), p.y(), p.z(), p.yaw(), p.pitch()),
                new Location(dimension, x, y, z, yaw, pitch), cause)).isCancelled();
    }

    @Override
    public TeleportTarget playerTeleportTarget(Player p, String dimension, double x, double y, double z, float yaw, float pitch, String cause, int relativeFlags) {
        if (!wPlayerTeleport.on()) return new TeleportTarget(dimension, x, y, z, yaw, pitch);
        var ev = bus().call(new PlayerTeleportEvent(host.player(p), new Location(p.dimension(), p.x(), p.y(), p.z(), p.yaw(), p.pitch()),
                new Location(dimension, x, y, z, yaw, pitch), cause, relativeFlags));
        Location t = ev.to();
        if (ev.isCancelled() || t == null) return null;
        return new TeleportTarget(t.world(), t.x(), t.y(), t.z(), t.yaw(), t.pitch());
    }

    @Override
    public boolean listensPlayerRespawn() { return wPlayerRespawn.on() || wPlayerPostRespawn.on(); }

    /** 되살아나는 중인 플레이어의 자리 종류(PlayerPostRespawnEvent 가 쓴다). */
    private record RespawnInfo(boolean bed, boolean anchor, boolean missing, org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason reason) {}

    private final java.util.Map<java.util.UUID, RespawnInfo> respawnInfo = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public TeleportTarget playerRespawn(Player p, TeleportTarget at, boolean worldSpawn, int kind,
                                        org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason reason, boolean missingRespawnBlock) {
        if (wPlayerPostRespawn.on()) {
            respawnInfo.put(p.uuid(), new RespawnInfo(kind == org.domi.furnace.server.world.RespawnFinder.KIND_BED,
                    kind == org.domi.furnace.server.world.RespawnFinder.KIND_ANCHOR, missingRespawnBlock, reason));
        }
        if (!wPlayerRespawn.on()) return at;
        Location l = bus().call(new org.domi.furnace.api.event.player.PlayerRespawnEvent(host.player(p),
                new Location(at.dimension(), at.x(), at.y(), at.z(), at.yaw(), at.pitch()), worldSpawn,
                kind == org.domi.furnace.server.world.RespawnFinder.KIND_ANCHOR, kind == org.domi.furnace.server.world.RespawnFinder.KIND_BED, reason, missingRespawnBlock)).respawnLocation();
        return new TeleportTarget(l.world(), l.x(), l.y(), l.z(), l.yaw(), l.pitch());
    }

    @Override
    public boolean wantsEquipmentChanged() { return wEquipmentChanged.on(); }

    @Override
    public void equipmentChanged(org.domi.furnace.server.entity.Rider who, java.util.List<org.domi.furnace.server.entity.EquipmentSlot> slots,
                                 java.util.List<org.domi.furnace.server.entity.ItemStack> olds, java.util.List<org.domi.furnace.server.entity.ItemStack> news) {
        if (!wEquipmentChanged.on()) return;
        var handle = riderHandle(who);
        if (handle == null) return;
        var changes = new java.util.ArrayList<org.domi.furnace.api.event.entity.EntityEquipmentChangedEvent.Change>(slots.size());
        for (int i = 0; i < slots.size(); i++) {
            changes.add(new org.domi.furnace.api.event.entity.EntityEquipmentChangedEvent.Change(slots.get(i).slotName(),
                    ApiConvert.item(olds.get(i), items()), ApiConvert.item(news.get(i), items())));
        }
        bus().call(new org.domi.furnace.api.event.entity.EntityEquipmentChangedEvent(handle, changes));
    }

    @Override
    public boolean effectTick(org.domi.furnace.server.entity.Rider who, String effect, int amplifier) {
        if (!wEffectTick.on()) return true;
        var handle = riderHandle(who);
        return handle == null || !bus().call(new org.domi.furnace.api.event.entity.EntityEffectTickEvent(handle, effect, amplifier)).isCancelled();
    }

    @Override
    public boolean smashAttack(org.domi.furnace.server.entity.Rider attacker, org.domi.furnace.server.entity.Rider target,
                               org.domi.furnace.server.entity.ItemStack weapon, boolean original) {
        if (!wSmashAttack.on()) return original;
        var from = riderHandle(attacker);
        var to = target == null ? null : riderHandle(target);
        if (from == null || to == null) return original;
        return bus().call(new org.domi.furnace.api.event.entity.EntityAttemptSmashAttackEvent(from, to, ApiConvert.item(weapon, items()), original)).allowed();
    }

    @Override
    public void clientTickEnd(Player p) {
        if (wClientTickEnd.on()) bus().call(new org.domi.furnace.api.event.player.PlayerClientTickEndEvent(host.player(p)));
    }

    @Override
    public void clientLoadedWorld(Player p, boolean timeout) {
        if (wClientLoaded.on()) bus().call(new org.domi.furnace.api.event.player.PlayerClientLoadedWorldEvent(host.player(p), timeout));
    }

    @Override
    public boolean wantsBlockLockCheck() { return wBlockLockCheck.on(); }

    @Override
    public org.domi.furnace.api.event.block.BlockLockCheckEvent blockLockCheck(Player p, String world, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.item.LockCode lock,
            ItemStack heldKey, org.domi.furnace.api.text.Text lockedMessage, org.domi.furnace.api.audience.Sound lockedSound) {
        if (!wBlockLockCheck.on()) return null;
        return bus().call(new org.domi.furnace.api.event.block.BlockLockCheckEvent(world, new BlockPos(pos.x(), pos.y(), pos.z()), host.player(p), lock != null, lock == null ? null : lock.keyName(),
                ApiConvert.item(heldKey, items()), lockedMessage, lockedSound));
    }

    @Override
    public boolean playerInteract(Player p, int hand, int[] blockPos, int blockState, int face, ItemStack inHand) {
        if (!wPlayerInteract.on()) return true;
        var reg = host.core().world().blockRegistry();
        BlockSnapshot block = blockPos == null ? null : new BlockSnapshot(p.dimension(), new BlockPos(blockPos[0], blockPos[1], blockPos[2]), ApiConvert.block(blockState, reg));
        var action = blockPos == null ? PlayerInteractEvent.Action.RIGHT_CLICK_AIR : PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK;
        String f = blockPos == null || face < 0 || face >= FACES.length ? null : FACES[face];
        return !bus().call(new PlayerInteractEvent(host.player(p), action, ApiConvert.item(inHand, items()), block, f, hand == 0)).isCancelled();
    }

    @Override
    public boolean wantsInteract() { return wPlayerInteract.on(); }

    @Override
    public boolean playerLeftClick(Player p, int[] blockPos, int blockState, int face, ItemStack inHand) {
        if (!wPlayerInteract.on()) return true;
        BlockSnapshot block = blockPos == null ? null
                : new BlockSnapshot(p.dimension(), new BlockPos(blockPos[0], blockPos[1], blockPos[2]), ApiConvert.block(blockState, host.core().world().blockRegistry()));
        var action = blockPos == null ? PlayerInteractEvent.Action.LEFT_CLICK_AIR : PlayerInteractEvent.Action.LEFT_CLICK_BLOCK;
        String f = blockPos == null || face < 0 || face >= FACES.length ? null : FACES[face];
        return !bus().call(new PlayerInteractEvent(host.player(p), action, ApiConvert.item(inHand, items()), block, f, true)).isCancelled();
    }

    @Override
    public boolean playerInteractEntity(Player p, Entity target, int hand, ItemStack inHand) {
        if (!wPlayerInteractEntity.on()) return true;
        return !bus().call(new PlayerInteractEntityEvent(host.player(p), EntityHandle.of(host, target), ApiConvert.item(inHand, items()), hand == 0)).isCancelled();
    }

    @Override
    public boolean playerDrop(Player p, ItemStack stack) {
        if (!wPlayerDropItem.on()) return true;
        return !bus().call(new PlayerDropItemEvent(host.player(p), ApiConvert.item(stack, items()))).isCancelled();
    }

    @Override
    public boolean playerDrop(Player p, ItemStack stack, org.domi.furnace.server.entity.ItemEntity entity) {
        if (!wPlayerDropItem.on()) return true;
        return !bus().call(new PlayerDropItemEvent(host.player(p), ApiConvert.item(stack, items()), EntityHandle.of(host, entity))).isCancelled();
    }

    @Override
    public boolean wantsPlayerDrop() { return wPlayerDropItem.on(); }

    @Override
    public boolean blockPlace(Player p, org.domi.furnace.server.block.Pos pos, int state, int replacedState, org.domi.furnace.server.block.Pos against, ItemStack inHand, boolean mainHand) {
        if (!wBlockPlace.on()) return true;
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockPlaceEvent(p.dimension(), new BlockPos(pos.x(), pos.y(), pos.z()),
                ApiConvert.block(state, host.core().world().blockRegistry()), ApiConvert.block(replacedState, host.core().world().blockRegistry()),
                new BlockPos(against.x(), against.y(), against.z()), host.player(p),
                ApiConvert.item(inHand, items()), mainHand));
        return !ev.isCancelled();
    }

    @Override
    public boolean wantsBlockPlace() { return wBlockPlace.on(); }

    @Override
    public boolean hangingBreak(org.domi.furnace.server.entity.HangingEntity hanging, org.domi.furnace.api.event.hanging.HangingBreakEvent.Cause cause,
                                org.domi.furnace.server.entity.Targetable remover) {
        if (!wHangingBreak.on()) return true;
        org.domi.furnace.api.entity.Entity r = remover instanceof Player p ? host.player(p) : remover instanceof Entity e ? EntityHandle.of(host, e) : null;
        return !bus().call(new org.domi.furnace.api.event.hanging.HangingBreakEvent(EntityHandle.of(host, hanging), cause, r)).isCancelled();
    }

    private org.domi.furnace.api.entity.Entity handleOf(org.domi.furnace.server.entity.Targetable t) {
        return t instanceof Player p ? host.player(p) : t instanceof Entity e ? EntityHandle.of(host, e) : null;
    }

    @Override
    public float vehicleDamage(Entity vehicle, org.domi.furnace.server.entity.Targetable attacker, float amount) {
        if (!wVehicleDamage.on()) return amount;
        var ev = bus().call(new org.domi.furnace.api.event.vehicle.VehicleDamageEvent(EntityHandle.of(host, vehicle), handleOf(attacker), amount));
        return ev.isCancelled() ? Float.NaN : (float) ev.damage();
    }

    @Override
    public boolean vehicleTracked() { return wVehicleUpdate.on() || wVehicleMove.on(); }

    @Override
    public void vehicleUpdate(Entity vehicle) {
        if (!wVehicleUpdate.on()) return;
        bus().call(new org.domi.furnace.api.event.vehicle.VehicleUpdateEvent(EntityHandle.of(host, vehicle)));
    }

    @Override
    public void vehicleMove(Entity vehicle, double fx, double fy, double fz, float fyaw, float fpitch) {
        if (!wVehicleMove.on()) return;
        String w = vehicle.level().dimension();
        bus().call(new org.domi.furnace.api.event.vehicle.VehicleMoveEvent(EntityHandle.of(host, vehicle),
                new org.domi.furnace.api.world.Location(w, fx, fy, fz, fyaw, fpitch),
                new org.domi.furnace.api.world.Location(w, vehicle.x(), vehicle.y(), vehicle.z(), vehicle.yRot(), vehicle.xRot())));
    }

    @Override
    public boolean vehicleDestroy(Entity vehicle, org.domi.furnace.server.entity.Targetable attacker) {
        if (!wVehicleDestroy.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.vehicle.VehicleDestroyEvent(EntityHandle.of(host, vehicle), handleOf(attacker))).isCancelled();
    }

    @Override
    public int foodLevelChange(Player p, int newLevel, ItemStack item) {
        return foodLevelChange(p, newLevel, item, new float[1]);
    }

    @Override
    public int foodLevelChange(Player p, int newLevel, ItemStack item, float[] saturation) {
        if (!wFoodLevelChange.on()) return newLevel;
        var ev = new org.domi.furnace.api.event.player.PlayerFoodLevelChangeEvent(host.player(p), newLevel,
                item == null ? null : ApiConvert.item(item, items()));
        ev.setSaturation(saturation[0]);
        ev = bus().call(ev);
        saturation[0] = ev.saturation();
        return ev.isCancelled() ? FOOD_CANCELLED : ev.foodLevel();
    }

    @Override
    public ItemStack itemFrameChange(Player p, org.domi.furnace.server.entity.ItemFrame frame, ItemStack item,
                                     org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.Action action) {
        if (!wItemFrameChange.on()) return item;
        var given = ApiConvert.item(item, items());
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent(host.player(p), EntityHandle.of(host, frame), given, action));
        return ev.isCancelled() ? null : fromApi(ev.item(), given, item);
    }

    @Override
    public PickupVerdict playerAttemptPickup(Player p, org.domi.furnace.server.entity.ItemEntity item, int remaining) {
        if (!wPlayerAttemptPickupItem.on()) return PickupVerdict.PROCEED;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerAttemptPickupItemEvent(host.player(p), EntityHandle.of(host, item), remaining));
        return new PickupVerdict(ev.isCancelled(), ev.flyAtPlayer());
    }

    @Override
    public PickupVerdict playerPickup(Player p, org.domi.furnace.server.entity.ItemEntity item, ItemStack stack, int remaining, boolean precancelled) {
        if (!wPlayerPickupItem.on()) return new PickupVerdict(precancelled, !precancelled);
        var ev = new PlayerPickupItemEvent(host.player(p), ApiConvert.item(stack, items()), EntityHandle.of(host, item), remaining);
        if (precancelled) ev.setCancelled(true);
        bus().call(ev);
        return new PickupVerdict(ev.isCancelled(), ev.flyAtPlayer());
    }

    @Override
    public boolean entityPickup(Player who, org.domi.furnace.server.entity.ItemEntity item, int remaining, boolean precancelled) {
        return !wEntityPickupItem.on() ? !precancelled : callPickup(host.player(who), item, remaining, precancelled);
    }

    @Override
    public boolean mobPickup(org.domi.furnace.server.entity.Mob who, org.domi.furnace.server.entity.ItemEntity item, int remaining, boolean precancelled) {
        return !wEntityPickupItem.on() ? !precancelled : callPickup(EntityHandle.of(host, who), item, remaining, precancelled);
    }

    private boolean callPickup(org.domi.furnace.api.entity.Entity who, org.domi.furnace.server.entity.ItemEntity item, int remaining, boolean precancelled) {
        var ev = new org.domi.furnace.api.event.entity.EntityPickupItemEvent(who, EntityHandle.of(host, item), remaining);
        if (precancelled) ev.setCancelled(true);
        return !bus().call(ev).isCancelled();
    }

    @Override
    public boolean inventoryClick(Player p, AbstractContainerMenu menu, int slot, int button, ClickType type) {
        if (menu.pluginOwner() instanceof MenuSession ms && !ms.click(menu, slot, button, type)) return false;   // 플러그인 Menu 처리기
        String recipe = craftRecipe(menu, slot, type);
        if (recipe != null) {   // 제작 결과 칸을 꺼내는 클릭은 하위 CraftItemEvent(InventoryClickEvent 구독자도 받는다)
            if (!wCraftItem.on()) return true;
            var cursor = ApiConvert.item(menu.getCarried(), items());
            return !bus().call(new CraftItemEvent(host.player(p), snap(menu), slot, button,
                    type.name().toLowerCase(java.util.Locale.ROOT), cursor, recipe.isEmpty() ? null : recipe)).isCancelled();
        }
        if (slot == 3 && type != ClickType.QUICK_CRAFT && menu instanceof org.domi.furnace.server.menu.SmithingMenu && menu.getSlot(3).hasItem()) {
            if (!wSmithItem.on()) return true;   // 대장장이 결과 꺼내기는 하위 SmithItemEvent
            var carried = ApiConvert.item(menu.getCarried(), items());
            return !bus().call(new org.domi.furnace.api.event.inventory.SmithItemEvent(host.player(p), snap(menu), slot, button,
                    type.name().toLowerCase(java.util.Locale.ROOT), carried)).isCancelled();
        }
        if (!wInventoryClick.on()) return true;
        var cursor = ApiConvert.item(menu.getCarried(), items());
        var event = bus().call(new InventoryClickEvent(host.player(p), snap(menu), slot, button,
                type.name().toLowerCase(java.util.Locale.ROOT), cursor, pluginMenu(menu)));
        cursorAfterClick.remove();
        if (!event.isCancelled() && event.cursorAfter() != null) cursorAfterClick.set(ApiConvert.item(event.cursorAfter(), items()));
        return !event.isCancelled();
    }

    private final ThreadLocal<org.domi.furnace.server.entity.ItemStack> cursorAfterClick = new ThreadLocal<>();

    @Override
    public org.domi.furnace.server.entity.ItemStack takeCursorAfterClick() {
        var after = cursorAfterClick.get();
        if (after != null) cursorAfterClick.remove();
        return after;
    }

    /** 작업대·인벤토리 2×2 결과 칸에서 꺼내는 클릭이면 레시피 id(모르면 ""), 아니면 null. */
    private static String craftRecipe(AbstractContainerMenu menu, int slot, ClickType type) {
        if (slot != 0 || type == ClickType.QUICK_CRAFT || type == ClickType.PICKUP_ALL) return null;
        if (!(menu instanceof org.domi.furnace.server.menu.CraftingMenu) && !(menu instanceof org.domi.furnace.server.menu.InventoryMenu)) return null;
        var s = menu.getSlot(0);
        if (!(s instanceof org.domi.furnace.server.menu.ResultSlot) || !s.hasItem()) return null;
        if (s.container instanceof org.domi.furnace.server.menu.ResultContainer rc && rc.currentRecipe() != null) return rc.currentRecipe().id().toString();
        return "";
    }

    /** 창 스냅샷. 거래 창이면 상대 상인(엔티티 핸들 또는 플러그인 상인)과 지금 거래 번호를 함께 담는다. */
    private org.domi.furnace.api.inventory.InventorySnapshot snap(AbstractContainerMenu menu) {
        var base = ApiConvert.snapshot(menu, items());
        if (!(menu instanceof org.domi.furnace.server.menu.MerchantMenu mm)) return base;
        return new org.domi.furnace.api.inventory.InventorySnapshot(base.type(), base.contents(), PluginMerchantHandle.link(host, mm));
    }

    @Override
    public boolean tradeSelect(Player p, org.domi.furnace.server.menu.MerchantMenu menu, int index) {
        if (!wTradeSelect.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.inventory.TradeSelectEvent(host.player(p), snap(menu), index)).isCancelled();
    }

    @Override
    public org.domi.furnace.api.text.Text inventoryOpen(Player p, AbstractContainerMenu menu, org.domi.furnace.api.text.Text title) {
        if (!wInventoryOpen.on()) return title;
        var event = new InventoryOpenEvent(host.player(p), snap(menu), pluginMenu(menu));
        int top = menu.slots.size() - 36;   // 아래 36칸은 여는 사람의 인벤토리
        if (top > 0 && pluginMenu(menu) == null) event.openingTop(new OpeningTopInventory(menu, top, items()));
        var e = bus().call(event);
        if (e.isCancelled()) return null;
        return e.titleOverride() != null ? e.titleOverride() : title;
    }

    @Override
    public void inventoryClose(Player p, AbstractContainerMenu menu, InventoryCloseEvent.Reason reason) {
        // Paper 처럼 닫는 사람은 이벤트 동안 아직 그 메뉴의 보는 사람이다 — 메뉴 세션은 이벤트 뒤에 끝낸다
        try {
            inventoryCloseEvent(p, menu, reason);
        } finally {
            if (menu.pluginOwner() instanceof MenuSession ms) ms.closed();
        }
    }

    @Override
    public void inventoryCloseEvent(Player p, AbstractContainerMenu menu, InventoryCloseEvent.Reason reason) {
        if (wInventoryClose.on()) bus().call(new InventoryCloseEvent(host.player(p), snap(menu), pluginMenu(menu), reason));
    }

    /** 플러그인 메뉴(Player#openMenu) 창이면 그 메뉴. */
    private static org.domi.furnace.api.menu.Menu pluginMenu(AbstractContainerMenu menu) {
        return menu.pluginOwner() instanceof MenuSession ms ? ms.api() : null;
    }

    @Override
    public void worldSave(String dimension) {
        if (wWorldSave.on()) bus().call(new org.domi.furnace.api.event.world.WorldSaveEvent(dimension));
    }

    @Override
    public void chunkPopulate(String dimension, int cx, int cz) {
        if (wChunkPopulate.on()) bus().call(new org.domi.furnace.api.event.world.ChunkPopulateEvent(dimension, cx, cz));
    }

    @Override
    public boolean wantsPlayerChunkLoad() { return wPlayerChunkLoad.on(); }

    @Override
    public void playerChunkLoad(Player p, String dimension, int cx, int cz) {
        if (wPlayerChunkLoad.on()) bus().call(new org.domi.furnace.api.event.player.PlayerChunkLoadEvent(host.player(p), dimension, cx, cz));
    }

    @Override
    public boolean wantsPlayerChunkUnload() { return wPlayerChunkUnload.on(); }

    @Override
    public void playerChunkUnload(Player p, String dimension, int cx, int cz) {
        if (wPlayerChunkUnload.on()) bus().call(new org.domi.furnace.api.event.player.PlayerChunkUnloadEvent(host.player(p), dimension, cx, cz));
    }

    @Override
    public boolean wantsStructureStart() { return wStructureStart.on(); }

    @Override
    public boolean structureStart(String dimension, org.domi.furnace.server.world.gen.structure.StructureStart start) {
        if (!wStructureStart.on()) return true;
        var b = start.boundingBox();
        return !bus().call(new org.domi.furnace.api.event.world.StructureStartEvent(dimension, start.structureId(),
                new org.domi.furnace.api.world.StructureStartInfo.Box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()),
                start.chunkX(), start.chunkZ())).isCancelled();
    }

    @Override
    public boolean wantsStructureGenerate() { return wStructureGenerate.on(); }

    @Override
    public org.domi.furnace.server.world.gen.structure.template.PlaceHook structureGenerate(String dimension,
            org.domi.furnace.server.world.gen.feature.FeatureWorldView view, org.domi.furnace.server.world.gen.structure.StructureStart start,
            org.domi.furnace.api.event.world.StructureGenerateEvent.Cause cause, org.domi.furnace.server.world.gen.structure.BoundingBox b, int cx, int cz) {
        if (!wStructureGenerate.on()) return null;
        var ev = bus().call(new org.domi.furnace.api.event.world.StructureGenerateEvent(dimension, view.isGenerating(), cause, start.structureId(),
                new org.domi.furnace.api.world.StructureStartInfo.Box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()), cx, cz));
        if (ev.transforms().isEmpty()) return null;
        var blocks = host.core().world().blockRegistry();
        return new TransformHook(java.util.List.copyOf(ev.transforms()), org.domi.furnace.server.world.gen.GenHooks.regionOver(view, cx, cz, dimension, view.worldSeed(),
                blocks, host.core().registries().entries("minecraft:worldgen/biome")), blocks, view.isGenerating());
    }

    @Override
    public org.domi.furnace.server.world.gen.WorldLocate.StructureSearch structuresLocate(String dimension,
                                                                                         org.domi.furnace.server.world.gen.WorldLocate.StructureSearch s) {
        if (!wStructuresLocate.on() || s.structures().isEmpty()) return s;   // Paper: 찾을 것이 없으면 부르지 않는다
        var ev = bus().call(new org.domi.furnace.api.event.world.StructuresLocateEvent(dimension,
                new org.domi.furnace.api.world.BlockPos(s.x(), s.y(), s.z()), s.structures(), s.radius(), s.skipKnown()));
        if (ev.isCancelled()) return s.answered(null);
        var r = ev.result();
        if (r != null) return s.answered(new org.domi.furnace.server.world.gen.structure.StructureLocator.Found(r.x(), r.y(), r.z(), r.structure()));
        return new org.domi.furnace.server.world.gen.WorldLocate.StructureSearch(ev.structures(), s.x(), s.y(), s.z(), ev.radius(), ev.findUnexplored());
    }

    @Override
    public boolean wantsEntitiesLoad() { return wEntitiesLoad.on(); }

    @Override
    public void customEntityAdded(org.domi.furnace.server.entity.Entity e) { host.customEntities().added(e); }

    @Override
    public void entitiesLoad(String dimension, int cx, int cz, java.util.List<org.domi.furnace.server.entity.Entity> loaded) {
        if (!wEntitiesLoad.on()) return;
        var handles = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(loaded.size());
        for (var e : loaded) handles.add(EntityHandle.of(host, e));
        bus().call(new org.domi.furnace.api.event.world.EntitiesLoadEvent(dimension, cx, cz, handles));
    }

    @Override
    public boolean wantsEntitiesUnload() { return wEntitiesUnload.on(); }

    @Override
    public void entitiesUnload(String dimension, int cx, int cz, java.util.List<org.domi.furnace.server.entity.Entity> unloading) {
        if (!wEntitiesUnload.on()) return;
        var handles = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(unloading.size());
        for (var e : unloading) handles.add(EntityHandle.of(host, e));
        bus().call(new org.domi.furnace.api.event.world.EntitiesUnloadEvent(dimension, cx, cz, handles));
    }

    @Override
    public void chunkLoad(String dimension, int cx, int cz) { chunkLoad(dimension, cx, cz, false); }

    @Override
    public boolean wantsRegionTick() { return wRegionTickStart.on() || wRegionTickEnd.on(); }

    @Override
    public org.domi.furnace.api.world.RegionTick regionTickStart(org.domi.furnace.server.world.Region r, boolean worldTicking) {
        RegionTickView view = new RegionTickView(host, r, worldTicking);
        if (wRegionTickStart.on()) bus().call(new org.domi.furnace.api.event.server.RegionTickStartEvent(view));
        return view;
    }

    @Override
    public void regionTickEnd(org.domi.furnace.api.world.RegionTick view, long nanos) {
        try {
            if (wRegionTickEnd.on()) bus().call(new org.domi.furnace.api.event.server.RegionTickEndEvent(view, nanos));
        } finally {
            ((RegionTickView) view).close();
        }
    }

    @Override
    public void chunkLoad(String dimension, int cx, int cz, boolean newChunk) {
        if (!wChunkLoad.on()) return;
        bus().call(new ChunkLoadEvent(dimension, cx, cz, newChunk));
    }

    @Override
    public boolean wantsChunkUnload() { return wChunkUnload.on(); }

    @Override
    public boolean chunkUnload(String dimension, int cx, int cz) {
        if (!wChunkUnload.on()) return true;
        var e = new ChunkUnloadEvent(dimension, cx, cz);
        bus().call(e);
        return e.saveChunk();
    }

    // ------------------------------------------------------------------ 3단계: 플레이어

    @Override
    public boolean has(Class<? extends org.domi.furnace.api.event.Event> type) { return bus().hasSubscribers(type); }

    @Override
    public boolean tracksCause() { return bus().wantsCause(); }

    @Override
    public boolean playerToggle(Player p, int kind, boolean on) {
        var type = switch (kind) {
            case 0 -> PlayerToggleSneakEvent.class;
            case 1 -> PlayerToggleSprintEvent.class;
            default -> PlayerToggleFlightEvent.class;
        };
        if (!bus().hasSubscribers(type)) return true;
        var h = host.player(p);
        org.domi.furnace.api.event.Event ev = switch (kind) {
            case 0 -> new PlayerToggleSneakEvent(h, on);
            case 1 -> new PlayerToggleSprintEvent(h, on);
            default -> new PlayerToggleFlightEvent(h, on);
        };
        return !((org.domi.furnace.api.event.Cancellable) bus().call(ev)).isCancelled();
    }

    @Override
    public void playerInput(Player p, int keys) { bus().call(new org.domi.furnace.api.event.player.PlayerInputEvent(host.player(p), keys)); }

    @Override
    public boolean playerItemHeld(Player p, int previous, int next) {
        if (!wPlayerItemHeld.on()) return true;
        return !bus().call(new PlayerItemHeldEvent(host.player(p), previous, next)).isCancelled();
    }

    @Override
    public ItemStack[] playerSwapHands(Player p, ItemStack newMain, ItemStack newOff) {
        if (!wPlayerSwapHandItems.on()) return new ItemStack[] {newMain, newOff};
        var apiMain = ApiConvert.item(newMain, items());
        var apiOff = ApiConvert.item(newOff, items());
        var ev = bus().call(new PlayerSwapHandItemsEvent(host.player(p), apiMain, apiOff));
        if (ev.isCancelled()) return null;
        // 바꾸지 않은 손은 원래 스택 그대로(부품 정보 손실 없이)
        return new ItemStack[] {fromApi(ev.mainHandItem(), apiMain, newMain), fromApi(ev.offHandItem(), apiOff, newOff)};
    }

    /** 플러그인이 바꾼 아이템을 서버 스택으로(바꾸지 않았으면 원래 스택, null 은 빈 칸, 알 수 없는 아이템이면 원래 스택). */
    private ItemStack fromApi(org.domi.furnace.api.item.ItemStack now, org.domi.furnace.api.item.ItemStack given, ItemStack original) {
        if (now == given) return original;
        if (now == null) return ItemStack.EMPTY;
        try {
            return ApiConvert.item(now, items());
        } catch (IllegalArgumentException e) {
            org.slf4j.LoggerFactory.getLogger(PluginGameEvents.class).warn(Lang.t("plugin.item-unusable", e.getMessage()));
            return original;
        }
    }

    @Override
    public boolean playerConsume(Player p, ItemStack item, int hand) {
        if (!wPlayerItemConsume.on()) return true;
        return !bus().call(new PlayerItemConsumeEvent(host.player(p), ApiConvert.item(item, items()), hand == 0)).isCancelled();
    }

    @Override
    public void playerChangedWorld(Player p, String from) {
        if (!wPlayerChangedWorld.on()) return;
        bus().call(new PlayerChangedWorldEvent(host.player(p), from));
    }

    @Override
    public org.domi.furnace.api.text.Text playerKick(Player p, org.domi.furnace.api.text.Text reason, PlayerKickEvent.Cause cause) {
        if (!wPlayerKick.on()) return reason;
        var ev = bus().call(new PlayerKickEvent(host.player(p), reason, cause));
        if (ev.isCancelled()) return null;
        if (ev.hasLeaveMessage()) p.kickLeaveMessage(ev.leaveMessage());   // 퇴장 처리에서 PlayerQuitEvent 의 처음 메시지로 쓴다
        return ev.reason();
    }

    @Override
    public boolean playerSpectate(Player p, org.domi.furnace.server.entity.Rider old, org.domi.furnace.server.entity.Rider target) {
        if (target == p) {   // Paper: 자기 시점으로 — Stop 이벤트
            if (!wPlayerStopSpectating.on()) return true;
            return !bus().call(new org.domi.furnace.api.event.player.PlayerStopSpectatingEntityEvent(host.player(p), riderHandle(old))).isCancelled();
        }
        if (!wPlayerStartSpectating.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerStartSpectatingEntityEvent(host.player(p), riderHandle(old), riderHandle(target))).isCancelled();
    }

    @Override
    public int playerExpCooldownChange(Player p, int newCooldown, PlayerExpCooldownChangeEvent.Reason reason) {
        if (!wPlayerExpCooldownChange.on()) return newCooldown;
        return bus().call(new PlayerExpCooldownChangeEvent(host.player(p), newCooldown, reason)).newCooldown();
    }

    @Override
    public boolean playerPickupExperience(Player p, org.domi.furnace.server.entity.ExperienceOrb orb) {
        if (!wPlayerPickupExperience.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerPickupExperienceEvent(host.player(p), EntityHandle.of(host, orb))).isCancelled();
    }

    @Override
    public int playerItemMend(Player p, org.domi.furnace.server.entity.ExperienceOrb orb, int slot, ItemStack item, int repair, int consumed) {
        if (!wPlayerItemMend.on()) return repair;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerItemMendEvent(host.player(p), EntityHandle.of(host, orb),
                org.domi.furnace.api.entity.EquipmentSlot.values()[slot], ApiConvert.item(item, items()), repair, consumed));
        return ev.isCancelled() ? -1 : ev.repairAmount();
    }

    @Override
    public int playerExpChange(Player p, int amount) {
        if (!wPlayerExpChange.on()) return amount;
        return bus().call(new PlayerExpChangeEvent(host.player(p), amount)).amount();
    }

    @Override
    public void playerLevelChange(Player p, int oldLevel, int newLevel) {
        if (!wPlayerLevelChange.on()) return;
        bus().call(new PlayerLevelChangeEvent(host.player(p), oldLevel, newLevel));
    }

    @Override
    public org.domi.furnace.api.text.Text playerAdvancementDone(Player p, String advancement, org.domi.furnace.api.text.Text message) {
        if (!wPlayerAdvancementDone.on()) return message;
        return bus().call(new PlayerAdvancementDoneEvent(host.player(p), advancement, message)).message();
    }

    @Override
    public SpawnChange playerSetSpawn(Player p, org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause cause, SpawnChange c) {
        if (!wPlayerSpawnChange.on() && !wPlayerSetSpawn.on()) return c;
        var who = host.player(p);
        var loc = c.pos() == null ? null : new org.domi.furnace.api.world.Location(c.dimension(), c.pos()[0], c.pos()[1], c.pos()[2], c.angle(), 0.0F);
        var first = bus().call(new org.domi.furnace.api.event.player.PlayerSpawnChangeEvent(who, loc, c.forced(),
                cause == org.domi.furnace.api.event.player.PlayerSetSpawnEvent.Cause.PLAYER_RESPAWN
                        ? org.domi.furnace.api.event.player.PlayerSpawnChangeEvent.Cause.RESET
                        : org.domi.furnace.api.event.player.PlayerSpawnChangeEvent.Cause.valueOf(cause.name())));
        var set = new org.domi.furnace.api.event.player.PlayerSetSpawnEvent(who, cause, first.newSpawn(), first.isForced(), c.notifyPlayer(), c.notification());
        set.setCancelled(first.isCancelled());
        bus().call(set);
        if (set.isCancelled()) return null;
        var l = set.location();
        if (l == null) return new SpawnChange(null, null, 0.0F, false, false, null);
        return new SpawnChange(l.world(), new int[] {l.blockX(), l.blockY(), l.blockZ()}, l.yaw(), set.isForced(), set.notifyPlayer(), set.notification());
    }

    @Override
    public int playerBedEnter(Player p, String dimension, int x, int y, int z, int bedState, int result) {
        if (!wPlayerBedEnter.on()) return BED_DEFAULT;
        var bed = new BlockSnapshot(dimension, new BlockPos(x, y, z), ApiConvert.block(bedState, host.core().world().blockRegistry()));
        return bus().call(new PlayerBedEnterEvent(host.player(p), bed, PlayerBedEnterEvent.Result.values()[result])).useBed().ordinal();
    }

    @Override
    public BedFail playerBedFailEnter(Player p, String dimension, org.domi.furnace.server.block.Pos pos, int problem, boolean willExplode, org.domi.furnace.api.text.Text message) {
        if (!wPlayerBedFailEnter.on()) return new BedFail(false, willExplode, message);
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerBedFailEnterEvent(host.player(p),
                org.domi.furnace.api.event.player.PlayerBedFailEnterEvent.FailReason.values()[problem], dimension, new BlockPos(pos.x(), pos.y(), pos.z()), willExplode, message));
        return new BedFail(ev.isCancelled(), ev.willExplode(), ev.message());
    }

    @Override
    public java.util.List<org.domi.furnace.api.net.ServerLinks.Link> playerLinksSend(Player p, java.util.List<org.domi.furnace.api.net.ServerLinks.Link> links) {
        if (!wPlayerLinksSend.on()) return links;
        return bus().call(new org.domi.furnace.api.event.player.PlayerLinksSendEvent(host.player(p), links)).links();
    }

    @Override
    public Launch playerLaunchProjectile(Player p, ItemStack stack, Entity projectile) {
        if (!wPlayerLaunchProjectile.on()) return LAUNCH_DEFAULT;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerLaunchProjectileEvent(host.player(p), ApiConvert.item(stack, items()), EntityHandle.of(host, projectile)));
        return new Launch(ev.isCancelled(), ev.consumeItem());
    }

    @Override
    public boolean playerPhysicalInteract(Player p, org.domi.furnace.server.block.Pos pos, int state) {
        if (!wPlayerInteract.on()) return true;
        var block = new BlockSnapshot(p.dimension(), new BlockPos(pos.x(), pos.y(), pos.z()), ApiConvert.block(state, host.core().world().blockRegistry()));
        return !bus().call(new PlayerInteractEvent(host.player(p), PlayerInteractEvent.Action.PHYSICAL, null, block, null, true)).isCancelled();
    }

    @Override
    public boolean entityInteract(String dimension, Entity e, org.domi.furnace.server.block.Pos pos) {
        if (!wEntityInteract.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityInteractEvent(EntityHandle.of(host, e), dimension, new BlockPos(pos.x(), pos.y(), pos.z()))).isCancelled();
    }

    @Override
    public boolean hangingPlace(Entity hanging, Player player, String dimension, org.domi.furnace.server.block.Pos clicked, int face, int hand, ItemStack item) {
        if (!wHangingPlace.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.hanging.HangingPlaceEvent(EntityHandle.of(host, hanging), player == null ? null : host.player(player), dimension,
                new BlockPos(clicked.x(), clicked.y(), clicked.z()), FACES[face], hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND,
                ApiConvert.item(item, items()))).isCancelled();
    }

    @Override
    public boolean leashKnotPlace(Entity knot, Player player, String dimension, org.domi.furnace.server.block.Pos fence, int hand) {
        if (!wHangingPlace.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.hanging.HangingPlaceEvent(EntityHandle.of(host, knot), host.player(player), dimension,
                new BlockPos(fence.x(), fence.y(), fence.z()), "self", handOf(hand), org.domi.furnace.api.item.ItemStack.EMPTY)).isCancelled();
    }

    @Override
    public Unleash entityUnleash(Entity e, org.domi.furnace.api.event.entity.UnleashReason reason, boolean dropLead, Player player, int hand) {
        if (!wEntityUnleash.on()) return new Unleash(false, dropLead);
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityUnleashEvent(EntityHandle.of(host, e), reason, dropLead,
                player == null ? null : host.player(player), player == null ? null : handOf(hand)));
        return new Unleash(ev.isCancelled(), ev.dropLead());
    }

    @Override
    public boolean playerLeashEntity(Entity e, org.domi.furnace.server.entity.Rider holder, Player player, int hand) {
        if (!wPlayerLeashEntity.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerLeashEntityEvent(host.player(player), EntityHandle.of(host, e), api(holder), handOf(hand))).isCancelled();
    }

    private static org.domi.furnace.api.entity.Hand handOf(int hand) {
        return hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND;
    }

    @Override
    public ItemStack bucketFill(Player p, String dimension, org.domi.furnace.server.block.Pos pos, int face, int hand, ItemStack bucket, ItemStack filled) {
        if (!wBucketFill.on()) return filled;
        var api = ApiConvert.item(filled, items());
        var e = new org.domi.furnace.api.event.player.PlayerBucketFillEvent(host.player(p), dimension, bp(pos), bp(pos), FACES[face], handOf(hand), ApiConvert.item(bucket, items()), api);
        if (bus().call(e).isCancelled()) return null;
        return e.item().equals(api) ? filled : ApiConvert.item(e.item(), items());
    }

    @Override
    public BucketEmpty bucketEmpty(Player p, String dimension, org.domi.furnace.server.block.Pos target, org.domi.furnace.server.block.Pos clicked, int face, int hand, ItemStack bucket) {
        if (!wBucketEmpty.on()) return BUCKET_EMPTY_DEFAULT;
        var plain = org.domi.furnace.api.item.ItemStack.of("minecraft:bucket");
        var e = new org.domi.furnace.api.event.player.PlayerBucketEmptyEvent(host.player(p), dimension, bp(target), bp(clicked), FACES[face], handOf(hand), ApiConvert.item(bucket, items()), plain);
        if (bus().call(e).isCancelled()) return new BucketEmpty(true, false, null);
        var left = e.item();
        if (left != null && left.equals(plain)) return BUCKET_EMPTY_DEFAULT;   // Paper: 기본 빈 양동이 그대로면 바닐라 결과
        return new BucketEmpty(false, true, left == null || left.isEmpty() ? ItemStack.EMPTY : ApiConvert.item(left, items()));
    }

    @Override
    public boolean fireworkExplode(Entity firework) {
        if (!wFireworkExplode.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.FireworkExplodeEvent(EntityHandle.of(host, firework))).isCancelled();
    }

    @Override
    public void playerRiptide(Player p, ItemStack item, float vx, float vy, float vz) {
        if (!wRiptide.on()) return;
        bus().call(new org.domi.furnace.api.event.player.PlayerRiptideEvent(host.player(p), ApiConvert.item(item, items()), vx, vy, vz));
    }

    @Override
    public void playerStopUsingItem(Player p, ItemStack item, int ticksHeldFor) {
        if (!wStopUsingItem.on()) return;
        bus().call(new org.domi.furnace.api.event.player.PlayerStopUsingItemEvent(host.player(p), ApiConvert.item(item, items()), ticksHeldFor));
    }

    @Override
    public int entityDamageItem(Entity e, ItemStack item, int damage, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
        if (!wEntityDamageItem.on()) return damage;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityDamageItemEvent(EntityHandle.of(host, e), ApiConvert.item(item, items()), damage, cause, apiOther(other)));
        return ev.isCancelled() ? -1 : Math.max(0, ev.damage());
    }

    @Override
    public boolean playerToggleGlide(Player p, boolean gliding) {
        if (!wToggleGlide.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityToggleGlideEvent(host.player(p), gliding)).isCancelled();
    }

    @Override
    public boolean entityToggleGlide(Entity e, boolean gliding) {
        if (!wToggleGlide.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityToggleGlideEvent(EntityHandle.of(host, e), gliding)).isCancelled();
    }

    @Override
    public boolean playerToggleSwim(Player p, boolean swimming) {
        if (!wToggleSwim.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityToggleSwimEvent(host.player(p), swimming)).isCancelled();
    }

    @Override
    public boolean entityToggleSwim(Entity e, boolean swimming) {
        if (!wToggleSwim.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityToggleSwimEvent(EntityHandle.of(host, e), swimming)).isCancelled();
    }

    @Override
    public int playerFailMove(Player p, int reason, double fx, double fy, double fz, float fyaw, float fpitch,
                              double tx, double ty, double tz, float tyaw, float tpitch, boolean log) {
        if (!wPlayerFailMove.on()) return log ? FAIL_LOG : 0;
        var kind = reason == FAIL_MOVED_TOO_QUICKLY ? org.domi.furnace.api.event.player.PlayerFailMoveEvent.Reason.MOVED_TOO_QUICKLY
                : reason == FAIL_MOVED_WRONGLY ? org.domi.furnace.api.event.player.PlayerFailMoveEvent.Reason.MOVED_WRONGLY
                : org.domi.furnace.api.event.player.PlayerFailMoveEvent.Reason.CLIPPED_INTO_BLOCK;
        var e = bus().call(new org.domi.furnace.api.event.player.PlayerFailMoveEvent(host.player(p), kind, fx, fy, fz, fyaw, fpitch, tx, ty, tz, tyaw, tpitch, log));
        return (e.allowed() ? FAIL_ALLOWED : 0) | (e.logWarning() ? FAIL_LOG : 0);
    }

    @Override
    public TradeDecision playerTrade(Player p, org.domi.furnace.server.trade.Merchant merchant, org.domi.furnace.server.trade.MerchantOffer offer) {
        if (merchant instanceof Entity ent && (merchant instanceof org.domi.furnace.server.entity.Villager || merchant instanceof org.domi.furnace.server.entity.WanderingTrader)) {
            if (!wPlayerTrade.on()) return null;
            var e = bus().call(new org.domi.furnace.api.event.player.PlayerTradeEvent(host.player(p), EntityHandle.of(host, ent),
                    EntityHandle.MerchantHandle.toApi(offer, items()), true, true));
            return tradeDecision(e.isCancelled(), e.rewardExp(), e.increaseUses(), e.replacedTrade(), e.editedTrade());
        }
        if (merchant instanceof org.domi.furnace.server.trade.PluginMerchant) {
            if (!wPlayerPurchase.on()) return null;
            var e = bus().call(new org.domi.furnace.api.event.player.PlayerPurchaseEvent(host.player(p), EntityHandle.MerchantHandle.toApi(offer, items()), false, true));
            return tradeDecision(e.isCancelled(), e.rewardExp(), e.increaseUses(), e.replacedTrade(), e.editedTrade());
        }
        return null;
    }

    private TradeDecision tradeDecision(boolean cancelled, boolean rewardExp, boolean increaseUses,
                                        org.domi.furnace.api.entity.MerchantRecipe replaced, org.domi.furnace.api.entity.MerchantRecipe edited) {
        return new TradeDecision(cancelled, rewardExp, increaseUses,
                replaced == null ? null : EntityHandle.MerchantHandle.toServer(replaced, items()),
                edited == null ? null : EntityHandle.MerchantHandle.toServer(edited, items()));
    }

    @Override
    public boolean playerTakeLecternBook(Player p, String dimension, org.domi.furnace.server.block.Pos pos) {
        if (!wPlayerTakeLecternBook.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerTakeLecternBookEvent(host.player(p), dimension, bp(pos))).isCancelled();
    }

    @Override
    public int playerLecternPageChange(Player p, String dimension, org.domi.furnace.server.block.Pos pos, ItemStack book, boolean right, int oldPage, int newPage) {
        if (!wLecternPageChange.on()) return newPage;
        var e = bus().call(new org.domi.furnace.api.event.player.PlayerLecternPageChangeEvent(host.player(p), dimension, bp(pos), ApiConvert.item(book, items()),
                right ? org.domi.furnace.api.event.player.PlayerLecternPageChangeEvent.Direction.RIGHT : org.domi.furnace.api.event.player.PlayerLecternPageChangeEvent.Direction.LEFT, oldPage, newPage));
        return e.isCancelled() ? PAGE_CHANGE_CANCELLED : e.newPage();
    }

    @Override
    public ItemStack playerInsertLecternBook(Player p, String dimension, org.domi.furnace.server.block.Pos pos, ItemStack book) {
        if (!wInsertLecternBook.on()) return book;
        var api = ApiConvert.item(book, items());
        var e = bus().call(new org.domi.furnace.api.event.player.PlayerInsertLecternBookEvent(host.player(p), dimension, bp(pos), api));
        if (e.isCancelled()) return null;
        return e.book().equals(api) ? book : ApiConvert.item(e.book(), items());
    }

    @Override
    public void playerArmorChange(Player p, int slot, ItemStack oldItem, ItemStack newItem) {
        if (!wPlayerArmorChange.on()) return;
        bus().call(new org.domi.furnace.api.event.player.PlayerArmorChangeEvent(host.player(p), org.domi.furnace.api.event.player.PlayerArmorChangeEvent.Slot.values()[slot],
                ApiConvert.item(oldItem, items()), ApiConvert.item(newItem, items())));
    }

    private org.domi.furnace.api.entity.Entity apiOther(Object o) {
        return o instanceof org.domi.furnace.server.entity.Rider r ? api(r) : null;
    }

    @Override
    public int playerItemDamage(Player p, ItemStack item, int damage, int original, org.domi.furnace.api.event.entity.ItemDamageCause cause, Object other) {
        if (!wPlayerItemDamage.on()) return damage;
        var e = bus().call(new org.domi.furnace.api.event.player.PlayerItemDamageEvent(host.player(p), ApiConvert.item(item, items()), damage, original, cause, apiOther(other)));
        return e.isCancelled() ? -1 : Math.max(0, e.damage());
    }

    @Override
    public void playerItemBreak(Player p, ItemStack item) {
        if (!wPlayerItemBreak.on()) return;
        bus().call(new org.domi.furnace.api.event.player.PlayerItemBreakEvent(host.player(p), ApiConvert.item(item, items())));
    }

    private static org.domi.furnace.api.entity.Hand resurrectHand(int hand) {
        return hand < 0 ? null : hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND;
    }

    @Override
    public boolean entityResurrect(Entity e, int hand) {
        if (!wEntityResurrect.on()) return hand >= 0;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityResurrectEvent(EntityHandle.of(host, e), resurrectHand(hand))).isCancelled();
    }

    @Override
    public boolean playerResurrect(Player p, int hand) {
        if (!wEntityResurrect.on()) return hand >= 0;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityResurrectEvent(host.player(p), resurrectHand(hand))).isCancelled();
    }

    @Override
    public boolean playerShearEntity(Player p, Entity target, ItemStack tool, int hand) {
        if (!wPlayerShearEntity.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerShearEntityEvent(host.player(p), EntityHandle.of(host, target), ApiConvert.item(tool, items()),
                hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND)).isCancelled();
    }

    @Override
    public Launch playerElytraBoost(Player p, ItemStack stack, Entity firework, int hand) {
        if (!wPlayerElytraBoost.on()) return LAUNCH_DEFAULT;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerElytraBoostEvent(host.player(p), ApiConvert.item(stack, items()), EntityHandle.of(host, firework),
                hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND));
        return new Launch(ev.isCancelled(), ev.consumeItem());
    }

    @Override
    public boolean playerArmSwing(Player p, int hand) {
        if (!wPlayerArmSwing.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerArmSwingEvent(host.player(p),
                hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND)).isCancelled();
    }

    @Override
    public boolean playerStatisticIncrement(Player p, String stat, int initialValue, int newValue) {
        if (!wPlayerStatisticIncrement.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerStatisticIncrementEvent(host.player(p), stat, initialValue, newValue)).isCancelled();
    }

    @Override
    public BeaconChange playerChangeBeaconEffect(Player p, String dimension, org.domi.furnace.server.block.Pos pos, String primary, String secondary) {
        if (!wPlayerChangeBeaconEffect.on()) return new BeaconChange(false, primary, secondary, true);
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerChangeBeaconEffectEvent(host.player(p), dimension,
                new BlockPos(pos.x(), pos.y(), pos.z()), primary, secondary));
        return new BeaconChange(ev.isCancelled(), ev.primary(), ev.secondary(), ev.consumeItem());
    }

    @Override
    public void playerBedLeave(Player p, String dimension, org.domi.furnace.server.block.Pos pos) {
        if (!wPlayerBedLeave.on()) return;
        bus().call(new PlayerBedLeaveEvent(host.player(p), dimension, pos == null ? null : new BlockPos(pos.x(), pos.y(), pos.z())));
    }

    // ------------------------------------------------------------------ 3단계: 엔티티·블록·서버

    @Override
    public boolean explode(String dimension, Entity source, Player sourcePlayer, double x, double y, double z, int blockState,
                           java.util.List<org.domi.furnace.server.block.Pos> blocks, org.domi.furnace.server.block.Explosion explosion) {
        boolean byEntity = source != null || sourcePlayer != null;
        Class<? extends org.domi.furnace.api.event.Event> type = byEntity ? EntityExplodeEvent.class : BlockExplodeEvent.class;
        if (!bus().hasSubscribers(type)) return true;
        java.util.List<BlockPos> list = new java.util.ArrayList<>(blocks.size());
        for (var b : blocks) list.add(new BlockPos(b.x(), b.y(), b.z()));
        boolean cancelled;
        if (byEntity) {
            org.domi.furnace.api.entity.Entity who = source != null ? EntityHandle.of(host, source) : host.player(sourcePlayer);
            var ev = bus().call(new EntityExplodeEvent(who, new Location(dimension, x, y, z, 0f, 0f), list, explosion.cause(), explosion.yield(), explosion.interactionName()));
            cancelled = ev.isCancelled();
            explosion.setYield(ev.yield());   // Paper: 이벤트가 바꾼 yield 가 드롭에 쓰인다
        } else {
            var center = new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
            String blockType = ApiConvert.block(blockState, host.core().world().blockRegistry()).type();
            var ev = bus().call(new BlockExplodeEvent(dimension, center, blockType, list, explosion.causedBy(), explosion.yield(), explosion.interactionName()));
            cancelled = ev.isCancelled();
            explosion.setYield(ev.yield());
        }
        // Paper: 취소돼도 폭발 목록은 이벤트 목록 그대로 바뀐다(겹친 칸도 걸러 내지 않는다 — Explosion.getToBlow 로 보인다, 취소면 블록은 부수지 않는다)
        blocks.clear();
        for (BlockPos b : list) {
            if (b != null) blocks.add(new org.domi.furnace.server.block.Pos(b.x(), b.y(), b.z()));
        }
        return !cancelled;
    }

    @Override
    public boolean listensNaturalSpawn() { return wPlayerNaturallySpawnCreatures.on(); }

    @Override
    public ItemStack witchThrowPotion(org.domi.furnace.server.entity.Witch witch, org.domi.furnace.server.entity.Rider target, ItemStack potion) {
        if (!wWitchThrowPotion.on()) return potion;
        var given = ApiConvert.item(potion, items());
        var ev = bus().call(new org.domi.furnace.api.event.entity.WitchThrowPotionEvent(EntityHandle.of(host, witch), api(target), given));
        return ev.isCancelled() ? null : fromApi(ev.potion(), given, potion);
    }

    @Override
    public int entityDye(org.domi.furnace.server.entity.Entity animal, Player player, int color) {
        if (!wEntityDye.on()) return color;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityDyeEvent(EntityHandle.of(host, animal), host.player(player), color));
        return ev.isCancelled() ? -1 : ev.color();
    }

    @Override
    public Integer wardenAngerChange(org.domi.furnace.server.entity.Warden warden, org.domi.furnace.server.entity.Rider target, int oldAnger, int newAnger) {
        if (!wWardenAngerChange.on()) return newAnger;
        var ev = bus().call(new org.domi.furnace.api.event.entity.WardenAngerChangeEvent(EntityHandle.of(host, warden), api(target), oldAnger, newAnger));
        return ev.isCancelled() ? null : (Integer) ev.newAnger();
    }

    @Override
    public boolean pufferFishStateChange(org.domi.furnace.server.entity.Pufferfish fish, int state) {
        if (!wPufferFishStateChange.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.PufferFishStateChangeEvent(EntityHandle.of(host, fish), state)).isCancelled();
    }

    @Override
    public boolean shulkerDuplicate(org.domi.furnace.server.entity.Shulker child, org.domi.furnace.server.entity.Shulker parent) {
        if (!wShulkerDuplicate.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.ShulkerDuplicateEvent(EntityHandle.of(host, child), EntityHandle.of(host, parent))).isCancelled();
    }

    @Override
    public org.domi.furnace.api.text.Text tameableDeathMessage(org.domi.furnace.server.entity.TamableAnimal animal, org.domi.furnace.api.text.Text message) {
        if (!wTameableDeathMessage.on()) return message;
        var ev = bus().call(new org.domi.furnace.api.event.entity.TameableDeathMessageEvent(EntityHandle.of(host, animal), message));
        return ev.isCancelled() ? null : ev.deathMessage();
    }

    @Override
    public boolean elderGuardianAppearance(org.domi.furnace.server.entity.ElderGuardian guardian, Player player) {
        if (!wElderGuardianAppearance.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.ElderGuardianAppearanceEvent(EntityHandle.of(host, guardian), host.player(player))).isCancelled();
    }

    @Override
    public int loadCrossbow(org.domi.furnace.server.entity.Rider shooter, ItemStack crossbow, int hand) {
        if (!wEntityLoadCrossbow.on()) return 1;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityLoadCrossbowEvent(api(shooter), ApiConvert.item(crossbow, items()),
                hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND, true));
        return ev.isCancelled() ? -1 : ev.consumeItem() ? 1 : 0;
    }

    @Override
    public boolean entityEnterBlock(org.domi.furnace.server.entity.Entity entity, org.domi.furnace.server.block.Pos pos) {
        if (!wEntityEnterBlock.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityEnterBlockEvent(EntityHandle.of(host, entity), bp(pos))).isCancelled();
    }

    @Override
    public boolean turtleGoHome(org.domi.furnace.server.entity.Turtle turtle) {
        if (!wTurtleGoHome.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.TurtleGoHomeEvent(EntityHandle.of(host, turtle))).isCancelled();
    }

    @Override
    public boolean dragonFireballHit(org.domi.furnace.server.entity.Entity fireball, java.util.List<org.domi.furnace.server.entity.Rider> targets, org.domi.furnace.server.entity.Entity cloud) {
        if (!wEnderDragonFireballHit.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EnderDragonFireballHitEvent(EntityHandle.of(host, fireball), targets.stream().map(this::api).toList(),
                EntityHandle.of(host, cloud))).isCancelled();
    }

    @Override
    public boolean dragonFlame(org.domi.furnace.server.entity.Entity dragon, org.domi.furnace.server.entity.Entity cloud) {
        if (!wEnderDragonFlame.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EnderDragonFlameEvent(EntityHandle.of(host, dragon), EntityHandle.of(host, cloud))).isCancelled();
    }

    @Override
    public boolean dragonShootFireball(org.domi.furnace.server.entity.Entity dragon, org.domi.furnace.server.entity.Entity fireball) {
        if (!wEnderDragonShootFireball.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EnderDragonShootFireballEvent(EntityHandle.of(host, dragon), EntityHandle.of(host, fireball))).isCancelled();
    }

    @Override
    public NamedEntity playerNameEntity(Player player, org.domi.furnace.server.entity.LivingEntity target, org.domi.furnace.api.text.Text name) {
        if (!wPlayerNameEntity.on()) return new NamedEntity(target, name, true);
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerNameEntityEvent(host.player(player), EntityHandle.of(host, target), name, true));
        if (ev.isCancelled()) return null;
        var to = ev.entity() instanceof EntityHandle h && h.serverEntity() instanceof org.domi.furnace.server.entity.LivingEntity le ? le : target;
        return new NamedEntity(to, ev.name(), ev.persistent());
    }

    @Override
    public int shieldDisable(Player player, org.domi.furnace.server.entity.Rider damager, int cooldown) {
        if (!wPlayerShieldDisable.on()) return cooldown;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerShieldDisableEvent(host.player(player), damager == null ? null : api(damager), cooldown));
        return ev.isCancelled() ? -1 : ev.cooldown();
    }

    @Override
    public int naturalSpawnRadius(Player player, int radius) {
        if (!wPlayerNaturallySpawnCreatures.on()) return radius;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerNaturallySpawnCreaturesEvent(host.player(player), radius));
        return ev.isCancelled() ? -1 : ev.spawnRadius();
    }

    @Override
    public boolean listensKnockback() { return wEntityKnockback.on(); }

    @Override
    public double[] entityKnockedBack(org.domi.furnace.server.entity.Rider target, org.domi.furnace.server.entity.Rider attacker, String cause,
                                      double force, double[] velocity, double[] knockback) {
        if (!wEntityKnockback.on()) return knockback;
        var by = attacker == null ? null : api(attacker);
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityKnockbackEvent((org.domi.furnace.api.entity.LivingEntity) api(target),
                by, by, org.domi.furnace.api.event.entity.EntityKnockbackEvent.Cause.valueOf(cause), force, velocity, knockback));
        return ev.isCancelled() ? null : ev.knockback();
    }

    @Override
    public double[] entityPushedByAttack(org.domi.furnace.server.entity.Rider target, org.domi.furnace.server.entity.Rider pusher, double[] knockback) {
        if (!wEntityPushed.on() || pusher == null) return knockback;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityPushedByAttackEvent(api(target), api(pusher), knockback));
        return ev.isCancelled() ? null : ev.knockback();
    }

    @Override
    public double[] entityKnockback(org.domi.furnace.server.entity.Rider target, org.domi.furnace.server.entity.Rider attacker,
                                    org.domi.furnace.server.entity.Rider damager, String cause, double force, double[] velocity, double[] knockback) {
        if (!wEntityKnockback.on()) return knockback;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityKnockbackEvent((org.domi.furnace.api.entity.LivingEntity) api(target),
                attacker == null ? null : api(attacker), damager == null ? null : api(damager),
                org.domi.furnace.api.event.entity.EntityKnockbackEvent.Cause.valueOf(cause), force, velocity, knockback));
        return ev.isCancelled() ? new double[] {0.0, 0.0, 0.0} : ev.knockback();
    }

    @Override
    public boolean projectileHit(Entity projectile, Entity hitEntity, Player hitPlayer, org.domi.furnace.server.block.Pos hitBlock, int blockState, int face) {
        if (!wProjectileHit.on() && !wProjectileCollide.on()) return true;
        org.domi.furnace.api.entity.Entity target = hitPlayer != null ? host.player(hitPlayer) : hitEntity != null ? EntityHandle.of(host, hitEntity) : null;
        // Paper callProjectileHitEvent: 엔티티에 맞으면 충돌 이벤트가 먼저이고, 그 취소가 ProjectileHitEvent 의 처음 취소 상태가 된다
        boolean cancelled = target != null && wProjectileCollide.on()
                && bus().call(new org.domi.furnace.api.event.entity.ProjectileCollideEvent(EntityHandle.of(host, projectile), target)).isCancelled();
        if (!wProjectileHit.on()) return !cancelled;
        BlockSnapshot block = hitBlock == null ? null : new BlockSnapshot(projectile.dimensionKey(), new BlockPos(hitBlock.x(), hitBlock.y(), hitBlock.z()),
                ApiConvert.block(blockState, host.core().world().blockRegistry()));
        String f = hitBlock == null || face < 0 || face >= FACES.length ? null : FACES[face];
        var ev = new ProjectileHitEvent(EntityHandle.of(host, projectile), target, block, f);
        ev.setCancelled(cancelled);
        return !bus().call(ev).isCancelled();
    }

    @Override
    public boolean wantsEntityChangeBlock() { return wEntityChangeBlock.on(); }

    @Override
    public boolean entityChangeBlock(String dimension, org.domi.furnace.server.entity.Rider who, org.domi.furnace.server.block.Pos pos, int oldState, int newState,
                                     boolean cancelled) {
        if (!wEntityChangeBlock.on()) return !cancelled;
        var handle = riderHandle(who);
        if (handle == null) return !cancelled;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityChangeBlockEvent(handle, dimension, bp(pos), data(oldState), data(newState), cancelled))
                .isCancelled();
    }

    @Override
    public boolean entityBreakDoor(String dimension, LivingEntity who, org.domi.furnace.server.block.Pos pos, int oldState, int newState) {
        // 하위 이벤트라 EntityChangeBlockEvent 구독자도 받는다(버스가 상위 구독을 함께 굽고, 필드도 상위 구독에 켜진다)
        if (!wEntityBreakDoor.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityBreakDoorEvent((org.domi.furnace.api.entity.LivingEntity) EntityHandle.of(host, who),
                dimension, bp(pos), data(oldState), data(newState))).isCancelled();
    }

    @Override
    public boolean entityTransform(Entity from, Entity to, String reason) { return entityTransform(from, java.util.List.of(to), reason); }

    @Override
    public boolean entityTransform(Entity from, java.util.List<? extends Entity> to, String reason) {
        if (!wEntityTransform.on()) return true;
        org.domi.furnace.api.event.entity.EntityTransformEvent.Reason r;
        try {
            r = org.domi.furnace.api.event.entity.EntityTransformEvent.Reason.valueOf(reason);
        } catch (IllegalArgumentException e) {
            r = org.domi.furnace.api.event.entity.EntityTransformEvent.Reason.UNKNOWN;
        }
        return !bus().call(new org.domi.furnace.api.event.entity.EntityTransformEvent(EntityHandle.of(host, from),
                to.stream().map(e -> (org.domi.furnace.api.entity.Entity) EntityHandle.of(host, e)).toList(), r)).isCancelled();
    }

    @Override
    public boolean entityShootBow(Player p, ItemStack bow, ItemStack ammo, Entity projectile, int hand, float force) {
        if (!wEntityShootBow.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityShootBowEvent(host.player(p), ApiConvert.item(bow, items()), ApiConvert.item(ammo, items()),
                EntityHandle.of(host, projectile), hand == 0, force)).isCancelled();
    }

    @Override
    public boolean mobShootBow(LivingEntity shooter, ItemStack bow, ItemStack ammo, Entity projectile, int hand, float force) {
        if (!wEntityShootBow.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityShootBowEvent(EntityHandle.of(host, shooter), ApiConvert.item(bow, items()), ApiConvert.item(ammo, items()),
                EntityHandle.of(host, projectile), hand == 0, force)).isCancelled();
    }

    @Override
    public boolean itemDespawn(Entity item) {
        if (!wItemDespawn.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.ItemDespawnEvent(EntityHandle.of(host, item))).isCancelled();
    }

    @Override
    public boolean itemMerge(Entity src, Entity dest) {
        if (!wItemMerge.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.ItemMergeEvent(EntityHandle.of(host, src), EntityHandle.of(host, dest))).isCancelled();
    }

    @Override
    public boolean entityTame(Entity e, Player owner) {
        if (!wEntityTame.on()) return true;
        return !bus().call(new EntityTameEvent(EntityHandle.of(host, e), host.player(owner))).isCancelled();
    }

    @Override
    public void entityRemove(Entity e, org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause cause) {
        if (!wEntityRemove.on()) return;
        bus().call(new org.domi.furnace.api.event.entity.EntityRemoveEvent(EntityHandle.of(host, e), cause));
    }

    @Override
    public boolean wantsPotionEffect() { return wPotionEffect.on(); }

    @Override
    public int potionEffect(org.domi.furnace.server.entity.Rider who, org.domi.furnace.server.effect.MobEffectInstance oldEffect,
                            org.domi.furnace.server.effect.MobEffectInstance newEffect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause,
                            org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action action, boolean override) {
        if (!wPotionEffect.on()) return override ? 1 : 0;
        var handle = riderHandle(who);
        if (handle == null) return override ? 1 : 0;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityPotionEffectEvent(handle,
                oldEffect == null ? null : EntityStateImpl.Living.toApi(oldEffect), newEffect == null ? null : EntityStateImpl.Living.toApi(newEffect),
                cause, action, override));
        if (ev.isCancelled()) return POTION_CANCEL;
        return ev.override() ? 1 : 0;
    }

    @Override
    public double regainHealth(org.domi.furnace.server.entity.Rider who, double amount, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason reason, boolean fastRegen) {
        if (!wRegainHealth.on()) return amount;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityRegainHealthEvent(riderHandle(who), amount, reason, fastRegen));
        return ev.isCancelled() ? Double.NaN : ev.amount();
    }

    @Override
    public Prime explosionPrime(Entity source, float radius, boolean fire) {
        if (!wExplosionPrime.on()) return new Prime(radius, fire);
        var ev = bus().call(new org.domi.furnace.api.event.entity.ExplosionPrimeEvent(EntityHandle.of(host, source), radius, fire));
        return ev.isCancelled() ? null : new Prime(ev.radius(), ev.fire());
    }

    @Override
    public boolean creeperPower(Entity creeper, Entity lightning, org.domi.furnace.api.event.entity.CreeperPowerEvent.PowerCause cause) {
        if (!wCreeperPower.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.CreeperPowerEvent(EntityHandle.of(host, creeper),
                lightning == null ? null : EntityHandle.of(host, lightning), cause)).isCancelled();
    }

    @Override
    public Boolean creeperIgnite(Entity creeper, boolean ignited) {
        if (!wCreeperIgnite.on()) return ignited;
        var ev = bus().call(new org.domi.furnace.api.event.entity.CreeperIgniteEvent(EntityHandle.of(host, creeper), ignited));
        return ev.isCancelled() ? null : ev.ignited();
    }

    @Override
    public Integer pigZombieAnger(Entity pigZombie, org.domi.furnace.server.entity.Targetable target, int newAnger) {
        if (!wPigZombieAnger.on()) return newAnger;
        org.domi.furnace.api.entity.Entity t = target instanceof Player p ? host.player(p) : target instanceof Entity te ? EntityHandle.of(host, te) : null;
        var ev = bus().call(new org.domi.furnace.api.event.entity.PigZombieAngerEvent(EntityHandle.of(host, pigZombie), t, newAnger));
        return ev.isCancelled() ? null : ev.newAnger();
    }

    @Override
    public int dragonChangePhase(Entity dragon, int current, int newPhase) {
        if (!wDragonChangePhase.on()) return newPhase;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EnderDragonChangePhaseEvent(EntityHandle.of(host, dragon), current, newPhase));
        return ev.isCancelled() ? -1 : ev.newPhase();
    }

    @Override
    public void entityPoseChange(Entity e, int pose) {
        if (!wEntityPoseChange.on()) return;
        bus().call(new EntityPoseChangeEvent(EntityHandle.of(host, e), org.domi.furnace.api.entity.Pose.byId(pose)));
    }

    @Override
    public boolean entityToggleSit(Entity e, boolean sitting) {
        if (!wEntityToggleSit.on()) return true;
        return !bus().call(new EntityToggleSitEvent(EntityHandle.of(host, e), sitting)).isCancelled();
    }

    @Override
    public int entityBreed(Entity child, LivingEntity mother, LivingEntity father, Player breeder, ItemStack bredWith, int xp) {
        if (!wEntityBreed.on()) return xp;
        var ev = bus().call(new EntityBreedEvent(EntityHandle.of(host, child), (org.domi.furnace.api.entity.LivingEntity) EntityHandle.of(host, mother),
                (org.domi.furnace.api.entity.LivingEntity) EntityHandle.of(host, father), breeder == null ? null : host.player(breeder),
                bredWith == null ? null : ApiConvert.item(bredWith, items()), xp));
        return ev.isCancelled() ? -1 : ev.experience();
    }

    @Override
    public TargetOutcome entityTarget(Entity e, org.domi.furnace.server.entity.Targetable target, EntityTargetEvent.TargetReason reason) {
        if (!wEntityTarget.on()) return new TargetOutcome(false, target);
        org.domi.furnace.api.entity.Entity t = target instanceof Player p ? host.player(p) : target instanceof Entity te ? EntityHandle.of(host, te) : null;
        EntityTargetEvent ev = bus().call(new EntityTargetEvent(EntityHandle.of(host, e), t, reason));
        if (ev.isCancelled()) return new TargetOutcome(true, target);
        org.domi.furnace.api.entity.Entity now = ev.target();
        if (now == t) return new TargetOutcome(false, target);
        if (now == null) return new TargetOutcome(false, null);
        // 처리기가 바꾼 대상: 몹과 같은 레벨의 살아 있는 엔티티·플레이어로 찾는다(없으면 처음 대상 그대로)
        org.domi.furnace.server.entity.Targetable found = e.level().getTargetableByUuid(now.uniqueId());
        return new TargetOutcome(false, found != null ? found : target);
    }

    @Override
    public boolean functionExecute(org.domi.furnace.server.command.CommandSource source, String function, FunctionExecuteEvent.Trigger trigger, int depth) {
        if (!wFunctionExecute.on()) return true;
        return !bus().call(new FunctionExecuteEvent(function, trigger, host.sender(source), depth)).isCancelled();
    }

    @Override
    public boolean functionCommand(org.domi.furnace.server.command.CommandSource source, String command, int depth) {
        if (!wFunctionCommand.on()) return true;
        return !bus().call(new FunctionCommandEvent(host.sender(source), command, depth)).isCancelled();
    }

    @Override
    public String gameRuleChange(org.domi.furnace.server.command.CommandSource source, String rule, String value) {
        if (!wGameRuleChange.on()) return value;
        var e = bus().call(new org.domi.furnace.api.event.world.GameRuleChangeEvent(source.level().dimension(), host.sender(source), rule, value));
        return e.isCancelled() ? null : String.valueOf(e.value());   // null 값은 취소가 아니다(Paper: parseBoolean(null)=false, parseInt(null) 예외)
    }

    @Override
    public boolean wantsFunctionExecute() { return wFunctionExecute.on(); }

    @Override
    public boolean wantsFunctionCommands() { return wFunctionCommand.on(); }

    @Override
    public org.domi.furnace.api.text.Text unknownCommand(org.domi.furnace.server.command.CommandSource source, String commandLine, org.domi.furnace.api.text.Text message) {
        if (!wUnknownCommand.on()) return message;
        return bus().call(new org.domi.furnace.api.event.server.UnknownCommandEvent(host.sender(source), commandLine, message)).message();
    }

    @Override
    public StatusOverride serverListPing(StatusRequest req, String motd, int online, int max, boolean hidePlayers,
                                         java.util.List<org.domi.furnace.server.players.GameProfile> sample) {
        if (!wServerListPing.on()) return null;
        var motdText = org.domi.furnace.server.net.Motd.parse(motd);
        var apiSample = new java.util.ArrayList<ServerListPingEvent.Sample>(sample.size());
        for (var g : sample) apiSample.add(new ServerListPingEvent.Sample(g.name(), g.id()));
        var before = java.util.List.copyOf(apiSample);
        var ev = bus().call(new ServerListPingEvent(req.address(), req.hostname(), req.hostPort(), req.clientProtocol(), motdText, online, max,
                hidePlayers, org.domi.furnace.api.GameVersion.MINECRAFT, org.domi.furnace.api.GameVersion.PROTOCOL, apiSample));
        boolean sampleSame = before.equals(ev.sample());
        if (!ev.isCancelled() && ev.motd() == motdText && ev.numPlayers() == online && ev.maxPlayers() == max && ev.hidePlayers() == hidePlayers && sampleSame
                && org.domi.furnace.api.GameVersion.MINECRAFT.equals(ev.versionName()) && ev.protocol() == org.domi.furnace.api.GameVersion.PROTOCOL) return null;
        java.util.List<org.domi.furnace.server.players.GameProfile> newSample = null;
        if (!sampleSame) {
            newSample = new java.util.ArrayList<>(ev.sample().size());
            for (var e : ev.sample()) newSample.add(new org.domi.furnace.server.players.GameProfile(e.id(), e.name()));
        }
        return new StatusOverride(ev.motd() == motdText ? null : ev.motd().toJson(), ev.numPlayers(), ev.maxPlayers(), ev.hidePlayers(),
                ev.isCancelled(), ev.versionName(), ev.protocol(), newSample);
    }

    // ------------------------------------------------------------------ 3단계 둘째 묶음: 블록

    private org.domi.furnace.api.world.BlockData data(int state) { return ApiConvert.block(state, host.core().world().blockRegistry()); }

    private static BlockPos bp(org.domi.furnace.server.block.Pos p) { return new BlockPos(p.x(), p.y(), p.z()); }

    @Override
    public boolean wantsBlockPhysics() { return wBlockPhysics.on(); }

    @Override
    public boolean blockPhysics(String dimension, org.domi.furnace.server.block.Pos pos, int state, org.domi.furnace.server.block.Pos sourcePos, int sourceBlock) {
        if (!wBlockPhysics.on()) return true;
        // 상태 번호는 불변이라 변환을 처음 읽을 때로 미뤄도 결과가 같다(T-032 게으른 이벤트 내용). 레지스트리는 지금 것을 잡는다
        var blocks = host.core().world().blockRegistry();
        var block = org.domi.furnace.api.event.LazyValue.of(state, s -> ApiConvert.block(s, blocks));
        var changed = org.domi.furnace.api.event.LazyValue.of(sourceBlock,
                b -> ApiConvert.block(org.domi.furnace.server.block.B.defaultState(b), blocks).type());
        return !bus().call(new BlockPhysicsEvent(dimension, bp(pos), block, bp(sourcePos), changed)).isCancelled();
    }

    @Override
    public int blockRedstone(String dimension, org.domi.furnace.server.block.Pos pos, int state, int oldCurrent, int newCurrent) {
        if (!wBlockRedstone.on()) return newCurrent;
        return bus().call(new BlockRedstoneEvent(dimension, bp(pos), data(state).type(), oldCurrent, newCurrent)).newCurrent();
    }

    @Override
    public boolean piston(String dimension, org.domi.furnace.server.block.Pos pos, int dir, boolean sticky, boolean extending,
                          java.util.List<org.domi.furnace.server.block.Pos> blocks) {
        Class<? extends BlockPistonEvent> type = extending ? BlockPistonExtendEvent.class : BlockPistonRetractEvent.class;
        if (!bus().hasSubscribers(type)) return true;
        java.util.List<BlockPos> list = new java.util.ArrayList<>(blocks.size());
        for (var b : blocks) list.add(bp(b));
        String face = org.domi.furnace.server.block.Dir.NAME[dir];
        BlockPistonEvent ev = extending ? new BlockPistonExtendEvent(dimension, bp(pos), face, sticky, list)
                : new BlockPistonRetractEvent(dimension, bp(pos), face, sticky, list);
        return !bus().call(ev).isCancelled();
    }

    @Override
    public boolean blockFromTo(String dimension, org.domi.furnace.server.block.Pos pos, int state, org.domi.furnace.server.block.Pos to, int dir) {
        if (!wBlockFromTo.on()) return true;
        return !bus().call(new BlockFromToEvent(dimension, bp(pos), data(state).type(), bp(to), org.domi.furnace.server.block.Dir.NAME[dir])).isCancelled();
    }

    @Override
    public boolean blockGrow(String dimension, org.domi.furnace.server.block.Pos pos, int oldState, int newState) {
        if (!wBlockGrow.on()) return true;
        return !bus().call(new BlockGrowEvent(dimension, bp(pos), data(oldState), data(newState))).isCancelled();
    }

    @Override
    public boolean blockBurn(String dimension, org.domi.furnace.server.block.Pos pos, int state, org.domi.furnace.server.block.Pos fire) {
        if (!wBlockBurn.on()) return true;
        return !bus().call(new BlockBurnEvent(dimension, bp(pos), data(state).type(), bp(fire))).isCancelled();
    }

    private static final BlockIgniteEvent.Cause[] IGNITE_CAUSES = {BlockIgniteEvent.Cause.SPREAD, BlockIgniteEvent.Cause.LAVA,
            BlockIgniteEvent.Cause.FLINT_AND_STEEL, BlockIgniteEvent.Cause.FIREBALL};

    @Override
    public boolean blockIgnite(String dimension, org.domi.furnace.server.block.Pos pos, int cause, org.domi.furnace.server.block.Pos ignitingPos, Player player) {
        if (!wBlockIgnite.on()) return true;
        return !bus().call(new BlockIgniteEvent(dimension, bp(pos), IGNITE_CAUSES[cause], ignitingPos == null ? null : bp(ignitingPos),
                player == null ? null : host.player(player))).isCancelled();
    }

    @Override
    public boolean blockIgnite(String dimension, org.domi.furnace.server.block.Pos pos, Entity igniter) {
        if (!wBlockIgnite.on()) return true;
        var cause = switch (igniter.type().name()) {
            case "minecraft:end_crystal" -> BlockIgniteEvent.Cause.ENDER_CRYSTAL;
            case "minecraft:lightning_bolt" -> BlockIgniteEvent.Cause.LIGHTNING;
            case "minecraft:small_fireball", "minecraft:fireball" -> BlockIgniteEvent.Cause.FIREBALL;
            case "minecraft:arrow" -> BlockIgniteEvent.Cause.ARROW;
            default -> BlockIgniteEvent.Cause.FLINT_AND_STEEL;
        };
        org.domi.furnace.api.entity.Entity who = igniter instanceof org.domi.furnace.server.entity.Projectile p && p.getOwner() != null ? handleOf(p.getOwner()) : EntityHandle.of(host, igniter);
        return !bus().call(new BlockIgniteEvent(dimension, bp(pos), cause, null, who)).isCancelled();
    }

    @Override
    public boolean blockIgniteByExplosion(String dimension, org.domi.furnace.server.block.Pos pos, Entity source, Player sourcePlayer) {
        if (!wBlockIgnite.on()) return true;
        org.domi.furnace.api.entity.Entity who = source != null ? EntityHandle.of(host, source) : sourcePlayer != null ? host.player(sourcePlayer) : null;
        return !bus().call(new BlockIgniteEvent(dimension, bp(pos), BlockIgniteEvent.Cause.EXPLOSION, null, who)).isCancelled();
    }

    @Override
    public boolean leavesDecay(String dimension, org.domi.furnace.server.block.Pos pos, int state) {
        if (!wLeavesDecay.on()) return true;
        return !bus().call(new LeavesDecayEvent(dimension, bp(pos), data(state))).isCancelled();
    }

    // ------------------------------------------------------------------ 3단계 둘째 묶음: 인벤토리

    @Override
    public ItemStack prepareCraft(Player p, AbstractContainerMenu menu, String recipe, ItemStack result) {
        if (!wPrepareItemCraft.on()) return result;
        var given = ApiConvert.item(result, items());
        var ev = bus().call(new PrepareItemCraftEvent(host.player(p), snap(menu), recipe, given));
        return fromApi(ev.result(), given, result);
    }

    @Override
    public CreativeSet creativeSlot(Player p, int slot, ItemStack stack) {
        if (!wInventoryCreative.on()) return new CreativeSet(stack, false);
        var given = ApiConvert.item(stack, items());
        var ev = bus().call(new org.domi.furnace.api.event.inventory.InventoryCreativeEvent(host.player(p), snap(p.inventoryMenu()), slot, given));
        return ev.isCancelled() ? null : new CreativeSet(fromApi(ev.item(), given, stack), ev.allowed());
    }

    @Override
    public int furnaceExtract(Player p, ItemStack stack, int count, int experience, int[] blockPos) {
        if (!wFurnaceExtract.on()) return experience;
        var player = host.player(p);
        return bus().call(new org.domi.furnace.api.event.inventory.FurnaceExtractEvent(player, player.world().name(),
                new org.domi.furnace.api.world.BlockPos(blockPos[0], blockPos[1], blockPos[2]), ApiConvert.item(stack, items()), count, experience)).experience();
    }

    @Override
    public FurnaceBurn furnaceBurn(String dimension, org.domi.furnace.server.block.Pos pos, int state, ItemStack fuel, int burnTime) {
        if (!wFurnaceBurn.on()) return new FurnaceBurn(burnTime, true);
        var ev = bus().call(new FurnaceBurnEvent(dimension, bp(pos), data(state).type(), ApiConvert.item(fuel, items()), burnTime));
        return ev.isCancelled() ? null : new FurnaceBurn(ev.burnTime(), ev.isBurning());
    }

    @Override
    public ItemStack furnaceSmelt(String dimension, org.domi.furnace.server.block.Pos pos, int state, ItemStack source, ItemStack result) {
        if (!wFurnaceSmelt.on()) return result;
        var given = ApiConvert.item(result, items());
        var ev = bus().call(new FurnaceSmeltEvent(dimension, bp(pos), data(state).type(), ApiConvert.item(source, items()), given));
        return ev.isCancelled() ? null : fromApi(ev.result(), given, result);
    }

    @Override
    public ItemStack inventoryMove(String dimension, org.domi.furnace.server.block.entity.HopperBlockEntity.Inv source, double sx, double sy, double sz,
                                   org.domi.furnace.server.block.entity.HopperBlockEntity.Inv destination, double dx, double dy, double dz,
                                   ItemStack item, boolean initiatorIsSource) {
        if (!wInventoryMoveItem.on()) return item;
        var given = ApiConvert.item(item, items());
        var ev = bus().call(new InventoryMoveItemEvent(snapshot(source), new Location(dimension, sx, sy, sz), snapshot(destination),
                new Location(dimension, dx, dy, dz), given, initiatorIsSource));
        return ev.isCancelled() ? null : fromApi(ev.item(), given, item);
    }

    @Override
    public boolean inventoryPickupItem(String dimension, org.domi.furnace.server.block.entity.HopperBlockEntity.Inv inventory, double x, double y, double z,
                                       org.domi.furnace.server.entity.ItemEntity item) {
        if (!wInventoryPickupItem.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.inventory.InventoryPickupItemEvent(snapshot(inventory), new Location(dimension, x, y, z),
                EntityHandle.of(host, item))).isCancelled();
    }

    private org.domi.furnace.api.inventory.InventorySnapshot snapshot(org.domi.furnace.server.block.entity.HopperBlockEntity.Inv inv) {
        // 칸 참조만 지금 잡는다 — 변환은 처리기가 칸을 읽을 때(T-033). 깔때기 이동마다 부르므로 54칸 상자 변환을 미리 하지 않는다
        ItemStack[] refs = new ItemStack[inv.size()];
        for (int i = 0; i < refs.length; i++) refs[i] = inv.get(i);
        return ApiConvert.snapshot(inv.typeKey(), refs, items());
    }

    // ------------------------------------------------------------------ 3단계 셋째 묶음: 블록 번짐·형성·소멸

    @Override
    public boolean blockForm(String dimension, org.domi.furnace.server.block.Pos pos, int oldState, int newState) {
        if (!wBlockForm.on()) return true;
        return !bus().call(new BlockFormEvent(dimension, bp(pos), data(oldState), data(newState))).isCancelled();
    }

    @Override
    public boolean blockFormBy(String dimension, org.domi.furnace.server.block.Pos pos, int oldState, int newState, org.domi.furnace.server.entity.Rider by) {
        if (!wBlockForm.on()) return true;
        return !bus().call(new BlockFormEvent(dimension, bp(pos), data(oldState), data(newState), riderHandle(by))).isCancelled();
    }

    @Override
    public boolean blockSpread(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.block.Pos source, int oldState, int newState) {
        if (!wBlockSpread.on()) return true;
        return !bus().call(new BlockSpreadEvent(dimension, bp(pos), bp(source), data(oldState), data(newState))).isCancelled();
    }

    @Override
    public int cauldronLevelChange(String dimension, org.domi.furnace.server.block.Pos pos, int oldState, int newState, Object who, String reason) {
        if (!wCauldronLevelChange.on()) return newState;
        org.domi.furnace.api.entity.Entity ent = who instanceof Player p ? host.player(p) : who instanceof Entity e ? EntityHandle.of(host, e) : null;
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockCauldronLevelChangeEvent(dimension, bp(pos), data(oldState), data(newState), ent, reason));
        if (ev.isCancelled()) return -1;
        return ev.newData().equals(data(newState)) ? newState : ApiConvert.stateId(ev.newData(), host.core().world().blockRegistry());
    }

    @Override
    public boolean blockMoistureChange(String dimension, org.domi.furnace.server.block.Pos pos, int oldState, int newState) {
        if (!wBlockMoistureChange.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.block.BlockMoistureChangeEvent(dimension, bp(pos), data(oldState), data(newState))).isCancelled();
    }

    @Override
    public boolean blockFade(String dimension, org.domi.furnace.server.block.Pos pos, int oldState, int newState) {
        if (!wBlockFade.on()) return true;
        return !bus().call(new BlockFadeEvent(dimension, bp(pos), data(oldState), data(newState))).isCancelled();
    }

    @Override
    public boolean wantsBlockDestroy() { return wBlockDestroy.on(); }

    @Override
    public DestroyOutcome blockDestroy(String dimension, org.domi.furnace.server.block.Pos pos, int oldState, int newState, int expToDrop, boolean willDrop) {
        if (!wBlockDestroy.on()) return new DestroyOutcome(oldState, true, willDrop, expToDrop);
        var e = bus().call(new org.domi.furnace.api.event.block.BlockDestroyEvent(dimension, bp(pos), data(oldState), data(newState), expToDrop, willDrop));
        if (e.isCancelled()) return null;
        return new DestroyOutcome(effectState(e.effectData(), e.oldData(), oldState), e.playEffect(), e.willDrop(), e.expToDrop());
    }

    @Override
    public java.util.List<org.domi.furnace.server.entity.ItemEntity> blockDropItem(Player p, String dimension, org.domi.furnace.server.block.Pos pos,
            int oldState, java.util.List<org.domi.furnace.server.entity.ItemEntity> items) {
        if (!wBlockDropItem.on()) return items;
        var handles = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(items.size());
        var byId = new java.util.HashMap<java.util.UUID, org.domi.furnace.server.entity.ItemEntity>();
        for (var e : items) {
            handles.add(EntityHandle.of(host, e));
            byId.put(e.uuid(), e);
        }
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockDropItemEvent(dimension, bp(pos), data(oldState), host.player(p), handles));
        if (ev.isCancelled()) return java.util.List.of();
        var out = new java.util.ArrayList<org.domi.furnace.server.entity.ItemEntity>(handles.size());
        for (var h : handles) {   // 처리기가 뺀 아이템은 빠지고, 서버가 모르는 엔티티는 넣지 않는다
            var e = h == null ? null : byId.get(h.uniqueId());
            if (e != null && !out.contains(e)) out.add(e);
        }
        return out;
    }

    /** 플러그인이 바꾼 효과 블록의 번호(바꾸지 않았으면 원래 번호, 서버가 모르는 블록이면 경고 뒤 원래 번호). */
    private int effectState(org.domi.furnace.api.world.BlockData now, org.domi.furnace.api.world.BlockData given, int original) {
        if (now == given) return original;
        try {
            return ApiConvert.stateId(now, host.core().world().blockRegistry());
        } catch (IllegalArgumentException ex) {
            org.slf4j.LoggerFactory.getLogger(PluginGameEvents.class).warn(Lang.t("plugin.block-unusable", ex.getMessage()));
            return original;
        }
    }

    // ------------------------------------------------------------------ 3단계 셋째 묶음: 마법 부여·모루·양조

    private static BlockPos tablePos(int[] t) { return t == null ? null : new BlockPos(t[0], t[1], t[2]); }

    @Override
    public EnchantOffer[] prepareEnchant(Player p, AbstractContainerMenu menu, int[] table, ItemStack item, int bookshelves, EnchantOffer[] offers,
                                         boolean cancelled) {
        if (!wPrepareItemEnchant.on()) return offers;
        java.util.List<org.domi.furnace.api.inventory.EnchantmentOffer> list = new java.util.ArrayList<>(3);
        for (EnchantOffer o : offers) list.add(o == null ? null : new org.domi.furnace.api.inventory.EnchantmentOffer(o.enchantment(), o.level(), o.cost()));
        var ev = new PrepareItemEnchantEvent(host.player(p), snap(menu), tablePos(table), ApiConvert.item(item, items()), bookshelves, list);
        ev.setCancelled(cancelled);
        if (bus().call(ev).isCancelled()) return null;
        EnchantOffer[] out = new EnchantOffer[3];
        for (int i = 0; i < 3 && i < list.size(); i++) {
            var o = list.get(i);
            out[i] = o == null ? null : new EnchantOffer(o.enchantment(), o.level(), o.cost());
        }
        return out;
    }

    @Override
    public EnchantApply enchantItem(Player p, AbstractContainerMenu menu, int[] table, ItemStack item, int button, int cost, java.util.Map<String, Integer> enchants) {
        if (!wEnchantItem.on()) return new EnchantApply(cost, enchants);
        var map = new java.util.LinkedHashMap<>(enchants);
        String hint = null;
        int levelHint = -1;
        if (menu instanceof org.domi.furnace.server.menu.EnchantmentMenu em && button >= 0 && button < 3) {
            hint = em.clueName(button);
            levelHint = hint == null ? -1 : em.levelClue[button];
        }
        var ev = bus().call(new EnchantItemEvent(host.player(p), snap(menu), tablePos(table), ApiConvert.item(item, items()), button, cost, map,
                hint, levelHint));
        return ev.isCancelled() ? null : new EnchantApply(ev.expLevelCost(), ev.enchants());
    }

    @Override
    public ItemStack prepareResult(Player p, AbstractContainerMenu menu, ItemStack result) {
        if (!wPrepareResult.on()) return null;
        var given = ApiConvert.item(result, items());
        var ev = bus().call(new org.domi.furnace.api.event.inventory.PrepareResultEvent(host.player(p), snap(menu), given));
        return ev.result() == given ? null : fromApi(ev.result(), given, result);
    }

    @Override
    public AnvilPrepared prepareAnvil(Player p, AbstractContainerMenu menu, ItemStack result, int repairCost, int maximumRepairCost, String renameText) {
        if (!wPrepareAnvil.on()) return null;
        var given = ApiConvert.item(result, items());
        var ev = bus().call(new PrepareAnvilEvent(host.player(p), snap(menu), given, repairCost, maximumRepairCost, renameText));
        return new AnvilPrepared(fromApi(ev.result(), given, result), ev.repairCost(), ev.maximumRepairCost());
    }

    @Override
    public AnvilDamage anvilDamaged(Player p, AbstractContainerMenu menu, String block) {
        if (!wAnvilDamaged.on()) return null;
        var state = switch (block == null ? "" : block) {
            case "minecraft:anvil" -> org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.FULL;
            case "minecraft:chipped_anvil" -> org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.CHIPPED;
            case "minecraft:damaged_anvil" -> org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.DAMAGED;
            default -> org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.BROKEN;
        };
        var ev = bus().call(new org.domi.furnace.api.event.inventory.AnvilDamagedEvent(host.player(p), ApiConvert.snapshot(menu, items()), state));
        if (ev.isCancelled()) return new AnvilDamage(true, block);
        return new AnvilDamage(false, switch (ev.damageState()) {
            case FULL -> "minecraft:anvil";
            case CHIPPED -> "minecraft:chipped_anvil";
            case DAMAGED -> "minecraft:damaged_anvil";
            case BROKEN -> null;
        });
    }

    @Override
    public boolean brew(String dimension, org.domi.furnace.server.block.Pos pos, ItemStack[] stacks, ItemStack[] results, int fuelLevel) {
        if (!wBrew.on()) return true;
        java.util.List<org.domi.furnace.api.item.ItemStack> given = new java.util.ArrayList<>(results.length);
        for (ItemStack s : results) given.add(ApiConvert.item(s, items()));
        var ev = bus().call(new BrewEvent(dimension, bp(pos), ApiConvert.snapshot("minecraft:brewing_stand", stacks, items()), given, fuelLevel));
        if (ev.isCancelled()) return false;
        // Paper: 결과 목록의 i 번째가 병 칸 i 로 들어가고, 목록이 짧으면 남는 칸은 빈다. 바뀌지 않은 칸은 서버 스택을 그대로 둔다(부품이 깎이지 않게)
        var now = ev.results();
        for (int i = 0; i < results.length; i++) {
            if (i >= now.size() || now.get(i) == null) results[i] = ItemStack.EMPTY;
            else if (!now.get(i).equals(given.get(i))) results[i] = fromApi(now.get(i), given.get(i), results[i]);
        }
        return true;
    }

    @Override
    public BrewFuel brewingFuel(String dimension, org.domi.furnace.server.block.Pos pos, ItemStack fuel, int fuelPower) {
        if (!wBrewingStandFuel.on()) return new BrewFuel(fuelPower, true);
        var ev = bus().call(new BrewingStandFuelEvent(dimension, bp(pos), ApiConvert.item(fuel, items()), fuelPower));
        return ev.isCancelled() ? null : new BrewFuel(ev.fuelPower(), ev.isConsuming());
    }

    @Override
    public boolean wantsCompostEvent() { return wCompostItem.on() || wEntityCompostItem.on(); }

    @Override
    public int compostItem(org.domi.furnace.server.entity.Rider who, String dimension, org.domi.furnace.server.block.Pos pos, ItemStack stack, boolean willRaise) {
        var item = ApiConvert.item(stack, items());
        if (who == null) {
            if (!wCompostItem.on()) return willRaise ? 1 : 0;
            return bus().call(new CompostItemEvent(dimension, bp(pos), item, willRaise)).willRaiseLevel() ? 1 : 0;
        }
        if (!wEntityCompostItem.on() && !wCompostItem.on()) return willRaise ? 1 : 0;
        var ev = bus().call(new EntityCompostItemEvent(dimension, bp(pos), riderHandle(who), item, willRaise));
        if (ev.isCancelled()) return -1;
        return ev.willRaiseLevel() ? 1 : 0;
    }

    @Override
    public boolean playerDeepSleep(Player p) {
        if (!wPlayerDeepSleep.on()) return true;
        return !bus().call(new PlayerDeepSleepEvent(host.player(p))).isCancelled();
    }

    @Override
    public boolean attackCooldownReset(Player attacker, org.domi.furnace.server.entity.Rider victim, float strength) {
        if (!wAttackCooldownReset.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerAttackEntityCooldownResetEvent(host.player(attacker), riderHandle(victim), strength)).isCancelled();
    }

    @Override
    public boolean listensGenericGameEvent() { return wGenericGameEvent.on(); }

    @Override
    public int genericGameEvent(String dimension, String event, org.domi.furnace.server.block.Pos pos, Object source, int radius) {
        if (!wGenericGameEvent.on()) return radius;
        org.domi.furnace.api.entity.Entity who = source instanceof Player pl ? host.player(pl) : source instanceof Entity en ? EntityHandle.of(host, en) : null;
        var ev = bus().call(new org.domi.furnace.api.event.world.GenericGameEvent(dimension, event,
                new Location(dimension, pos.x(), pos.y(), pos.z()), who, radius));
        return ev.isCancelled() ? -1 : ev.radius();
    }

    @Override
    public void playerPostRespawn(Player p, String dimension, double x, double y, double z, float yaw, float pitch) {
        if (!wPlayerPostRespawn.on()) return;
        RespawnInfo info = respawnInfo.remove(p.uuid());
        if (info == null) info = new RespawnInfo(false, false, false, org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason.DEATH);
        bus().call(new org.domi.furnace.api.event.player.PlayerPostRespawnEvent(host.player(p), new Location(dimension, x, y, z, yaw, pitch),
                info.bed(), info.anchor(), info.missing(), info.reason()));
    }

    @Override
    public TeleportTarget playerTeleportEndGateway(Player p, TeleportTarget to, org.domi.furnace.server.block.Pos gateway) {
        if (!wPlayerTeleportEndGateway.on()) return to;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerTeleportEndGatewayEvent(host.player(p),
                new Location(p.dimension(), p.x(), p.y(), p.z(), p.yaw(), p.pitch()),
                new Location(to.dimension(), to.x(), to.y(), to.z(), to.yaw(), to.pitch()),
                new org.domi.furnace.api.world.BlockPos(gateway.x(), gateway.y(), gateway.z())));
        Location t = ev.to();
        if (ev.isCancelled() || t == null) return null;
        return new TeleportTarget(to.dimension(), t.x(), t.y(), t.z(), t.yaw(), t.pitch());
    }

    @Override
    public ItemStack witchConsumePotion(org.domi.furnace.server.entity.Witch witch, ItemStack potion) {
        if (!wWitchConsumePotion.on()) return potion;
        var ev = bus().call(new org.domi.furnace.api.event.entity.WitchConsumePotionEvent(EntityHandle.of(host, witch), ApiConvert.item(potion, items())));
        return ev.isCancelled() ? null : ApiConvert.item(ev.potion(), items());
    }

    @Override
    public boolean turtleStartDigging(org.domi.furnace.server.entity.Turtle turtle, org.domi.furnace.server.block.Pos pos) {
        if (!wTurtleStartDigging.on()) return true;
        var loc = new Location(turtle.level().dimension(), pos.x(), pos.y(), pos.z());
        return !bus().call(new org.domi.furnace.api.event.entity.TurtleStartDiggingEvent(EntityHandle.of(host, turtle), loc)).isCancelled();
    }

    @Override
    public int turtleLayEgg(org.domi.furnace.server.entity.Turtle turtle, org.domi.furnace.server.block.Pos pos, int eggs) {
        if (!wTurtleLayEgg.on()) return eggs;
        var loc = new Location(turtle.level().dimension(), pos.x(), pos.y(), pos.z());
        var ev = bus().call(new org.domi.furnace.api.event.entity.TurtleLayEggEvent(EntityHandle.of(host, turtle), loc, eggs));
        return ev.isCancelled() ? 0 : ev.eggCount();
    }

    @Override
    public boolean wantsBlockDamage() { return wBlockDamage.on(); }

    @Override
    public Boolean blockDamage(Player p, String dimension, org.domi.furnace.server.block.Pos pos, int face, ItemStack inHand, boolean instaBreak) {
        if (!wBlockDamage.on()) return instaBreak;
        String f = face < 0 || face >= FACES.length ? null : FACES[face];
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockDamageEvent(dimension, bp(pos), host.player(p), f, ApiConvert.item(inHand, items()), instaBreak));
        return ev.isCancelled() ? null : ev.instaBreak();
    }

    @Override
    public void blockDamageAbort(Player p, String dimension, org.domi.furnace.server.block.Pos pos, ItemStack inHand) {
        if (wBlockDamageAbort.on()) bus().call(new org.domi.furnace.api.event.block.BlockDamageAbortEvent(dimension, bp(pos), host.player(p), ApiConvert.item(inHand, items())));
    }

    @Override
    public boolean wantsBlockDispense() { return wBlockDispense.on(); }

    @Override
    public Dispensed blockDispense(String dimension, org.domi.furnace.server.block.Pos pos, Dispensed what) {
        if (!wBlockDispense.on()) return what;
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockDispenseEvent(dimension, bp(pos), ApiConvert.item(what.item(), items()),
                what.vx(), what.vy(), what.vz()));
        if (ev.isCancelled()) return null;
        return new Dispensed(ApiConvert.item(ev.item()), ev.velocityX(), ev.velocityY(), ev.velocityZ());
    }

    @Override
    public boolean wantsDragonEggForm() { return wDragonEggForm.on(); }

    @Override
    public boolean dragonEggForm(String dimension, org.domi.furnace.server.block.Pos pos, int oldState, int newState, boolean preCancelled) {
        if (!wDragonEggForm.on()) return !preCancelled;
        var ev = new org.domi.furnace.api.event.block.DragonEggFormEvent(dimension, bp(pos), data(oldState), data(newState));
        ev.setCancelled(preCancelled);
        return !bus().call(ev).isCancelled();
    }

    @Override
    public boolean bellRing(String dimension, org.domi.furnace.server.block.Pos pos, int dir, Object ringer) {
        if (!wBellRing.on()) return true;
        org.domi.furnace.api.entity.Entity who = ringer instanceof Player p ? host.player(p) : ringer instanceof Entity e ? EntityHandle.of(host, e) : null;
        String d = dir < 0 || dir >= FACES.length ? "north" : FACES[dir];
        return !bus().call(new org.domi.furnace.api.event.block.BellRingEvent(dimension, bp(pos), d, who)).isCancelled();
    }

    @Override
    public java.util.List<org.domi.furnace.server.entity.LivingEntity> bellResonate(String dimension, org.domi.furnace.server.block.Pos pos,
            java.util.List<org.domi.furnace.server.entity.LivingEntity> raiders) {
        if (!wBellResonate.on()) return raiders;
        var handles = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(raiders.size());
        var byId = new java.util.HashMap<java.util.UUID, org.domi.furnace.server.entity.LivingEntity>();
        for (var e : raiders) {
            handles.add(EntityHandle.of(host, e));
            byId.put(e.uuid(), e);
        }
        bus().call(new org.domi.furnace.api.event.block.BellResonateEvent(dimension, bp(pos), handles));
        var out = new java.util.ArrayList<org.domi.furnace.server.entity.LivingEntity>(handles.size());
        for (var h : handles) {
            var e = h == null ? null : byId.get(h.uniqueId());
            if (e != null && !out.contains(e)) out.add(e);
        }
        return out;
    }

    @Override
    public boolean bellRevealRaider(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.entity.LivingEntity raider) {
        if (!wBellReveal.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.block.BellRevealRaiderEvent(dimension, bp(pos), EntityHandle.of(host, raider))).isCancelled();
    }

    @Override
    public boolean wantsTargetHit() { return wTargetHit.on(); }

    @Override
    public int targetHit(org.domi.furnace.server.entity.Projectile projectile, String dimension, org.domi.furnace.server.block.Pos pos, int face, int power) {
        if (!wTargetHit.on()) return power;
        String f = face < 0 || face >= FACES.length ? null : FACES[face];
        var ev = bus().call(new org.domi.furnace.api.event.block.TargetHitEvent(dimension, bp(pos), EntityHandle.of(host, projectile), f, power));
        return ev.isCancelled() ? -1 : ev.signalStrength();
    }

    @Override
    public boolean wantsBlockBreakBlock() { return wBlockBreakBlock.on(); }

    @Override
    public int blockBreakBlock(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.block.Pos source,
                               java.util.List<ItemStack> drops, int exp) {
        if (!wBlockBreakBlock.on()) return exp;
        var api = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>(drops.size());
        for (ItemStack d : drops) api.add(ApiConvert.item(d, items()));
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockBreakBlockEvent(dimension, bp(pos), bp(source), api, exp));
        drops.clear();
        for (var d : ev.drops()) drops.add(ApiConvert.item(d));
        return ev.expToDrop();
    }

    @Override
    public boolean wantsBlockPreDispense() { return wBlockPreDispense.on(); }

    @Override
    public boolean blockPreDispense(String dimension, org.domi.furnace.server.block.Pos pos, ItemStack stack, int slot) {
        if (!wBlockPreDispense.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.block.BlockPreDispenseEvent(dimension, bp(pos), ApiConvert.item(stack, items()), slot)).isCancelled();
    }

    @Override
    public boolean wantsBlockFailedDispense() { return wBlockFailedDispense.on(); }

    @Override
    public boolean blockFailedDispense(String dimension, org.domi.furnace.server.block.Pos pos) {
        if (!wBlockFailedDispense.on()) return true;
        return bus().call(new org.domi.furnace.api.event.block.BlockFailedDispenseEvent(dimension, bp(pos))).playEffect();
    }

    @Override
    public boolean wantsBlockDispenseArmor() { return wBlockDispenseArmor.on(); }

    @Override
    public ItemStack blockDispenseArmor(String dimension, org.domi.furnace.server.block.Pos pos, Object wearer, ItemStack one) {
        if (!wBlockDispenseArmor.on()) return one;
        var target = wearer instanceof Player p ? host.player(p) : EntityHandle.of(host, (org.domi.furnace.server.entity.Entity) wearer);
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockDispenseArmorEvent(dimension, bp(pos), ApiConvert.item(one, items()), target));
        return ev.isCancelled() ? null : ApiConvert.item(ev.item());
    }

    @Override
    public boolean wantsStructureGrow() { return wStructureGrow.on(); }

    @Override
    public java.util.List<long[]> structureGrow(String dimension, org.domi.furnace.server.block.Pos origin, String treeType, boolean bonemeal, Player who,
                                                java.util.List<long[]> blocks) {
        if (!wStructureGrow.on()) return blocks;
        var reg = host.core().world().blockRegistry();
        var snaps = new java.util.ArrayList<BlockSnapshot>(blocks.size());
        for (long[] w : blocks) snaps.add(new BlockSnapshot(dimension, new BlockPos((int) w[0], (int) w[1], (int) w[2]), ApiConvert.block((int) w[3], reg)));
        var ev = bus().call(new org.domi.furnace.api.event.world.StructureGrowEvent(dimension, bp(origin), treeType, bonemeal, who == null ? null : host.player(who), snaps));
        if (ev.isCancelled()) return null;
        var out = new java.util.ArrayList<long[]>();
        for (BlockSnapshot s : ev.blocks()) out.add(new long[] {s.pos().x(), s.pos().y(), s.pos().z(), ApiConvert.stateId(s.data(), reg)});
        return out;
    }

    @Override
    public boolean wantsBonemealGrow() { return wStructureGrow.on() || wFertilize.on(); }

    @Override
    public java.util.List<long[]> bonemealGrow(String dimension, org.domi.furnace.server.block.Pos clicked, String treeType, boolean byPlayer, Player who,
                                               java.util.List<long[]> blocks) {
        var reg = host.core().world().blockRegistry();
        var snaps = new java.util.ArrayList<BlockSnapshot>(blocks.size());
        for (long[] w : blocks) snaps.add(new BlockSnapshot(dimension, new BlockPos((int) w[0], (int) w[1], (int) w[2]), ApiConvert.block((int) w[3], reg)));
        var api = who == null ? null : host.player(who);
        boolean cancelled = false;
        if (treeType != null && wStructureGrow.on()) {   // Paper: 같은 목록을 두 이벤트가 돌려 쓴다
            var ev = bus().call(new org.domi.furnace.api.event.world.StructureGrowEvent(dimension, bp(clicked), treeType, byPlayer, api, snaps));
            cancelled = ev.isCancelled();
            snaps = new java.util.ArrayList<>(ev.blocks());
        }
        if (wFertilize.on()) {
            var ev = bus().call(new org.domi.furnace.api.event.block.BlockFertilizeEvent(dimension, bp(clicked), api, snaps, cancelled));
            cancelled = ev.isCancelled();
            snaps = new java.util.ArrayList<>(ev.blocks());
        }
        if (cancelled) return null;
        var out = new java.util.ArrayList<long[]>();
        for (BlockSnapshot s : snaps) out.add(new long[] {s.pos().x(), s.pos().y(), s.pos().z(), ApiConvert.stateId(s.data(), reg)});
        return out;
    }

    /** 블록 쪽이 넘기는 "일으킨 쪽"은 PlayerActor 로 감싼 플레이어일 수 있다. */
    private static Object unwrap(Object who) { return who instanceof org.domi.furnace.server.block.PlayerActor a ? a.player() : who; }

    @Override
    public boolean blockCanBuild(String dimension, org.domi.furnace.server.block.Pos pos, Object who, int state, boolean canBuild, int hand) {
        if (!wCanBuild.on()) return canBuild;
        who = unwrap(who);
        var reg = host.core().world().blockRegistry();
        return bus().call(new org.domi.furnace.api.event.block.BlockCanBuildEvent(dimension, bp(pos), who instanceof Player p ? host.player(p) : null,
                ApiConvert.block(state, reg), canBuild, hand == org.domi.furnace.server.block.BlockActor.OFF_HAND)).isBuildable();
    }

    @Override
    public java.util.List<ItemStack> shearBlock(String dimension, org.domi.furnace.server.block.Pos pos, Player who, ItemStack shears, int hand,
                                                java.util.List<ItemStack> drops) {
        if (!wShearBlock.on()) return drops;
        var api = drops.stream().map(s -> ApiConvert.item(s, items())).toList();
        var ev = bus().call(new org.domi.furnace.api.event.block.PlayerShearBlockEvent(dimension, bp(pos), host.player(who), ApiConvert.item(shears, items()),
                hand == org.domi.furnace.server.block.BlockActor.OFF_HAND, api));
        if (ev.isCancelled()) return null;
        return ev.drops().equals(api) ? drops : ev.drops().stream().map(s -> ApiConvert.item(s, items())).toList();
    }

    @Override
    public boolean blockReceiveGameEvent(String dimension, org.domi.furnace.server.block.Pos at, String event, Object source, boolean canReceive) {
        if (!wBlockReceive.on()) return canReceive;
        org.domi.furnace.api.entity.Entity who = source instanceof Player pl ? host.player(pl) : source instanceof Entity en ? EntityHandle.of(host, en) : null;
        return !bus().call(new org.domi.furnace.api.event.block.BlockReceiveGameEvent(dimension, bp(at), event, who, !canReceive)).isCancelled();
    }

    @Override
    public int sculkBloom(String dimension, org.domi.furnace.server.block.Pos at, int charge) {
        if (!wSculkBloom.on()) return charge;
        var ev = bus().call(new org.domi.furnace.api.event.block.SculkBloomEvent(dimension, bp(at), charge));
        return ev.isCancelled() ? -1 : ev.charge();
    }

    @Override
    public boolean tntPrime(String dimension, org.domi.furnace.server.block.Pos pos, String cause, Object who, org.domi.furnace.server.block.Pos source) {
        if (!wTntPrime.on()) return true;
        org.domi.furnace.api.entity.Entity e = unwrap(who) instanceof Player pl ? host.player(pl) : who instanceof Entity en ? EntityHandle.of(host, en) : null;
        return !bus().call(new org.domi.furnace.api.event.block.TntPrimeEvent(dimension, bp(pos),
                org.domi.furnace.api.event.block.TntPrimeEvent.Cause.valueOf(cause), e, source == null ? null : bp(source))).isCancelled();
    }

    @Override
    public boolean wantsSpongeAbsorb() { return wSpongeAbsorb.on(); }

    @Override
    public java.util.List<long[]> spongeAbsorb(String dimension, org.domi.furnace.server.block.Pos sponge, java.util.List<long[]> blocks) {
        var reg = host.core().world().blockRegistry();
        var snaps = new java.util.ArrayList<BlockSnapshot>(blocks.size());
        for (long[] w : blocks) snaps.add(new BlockSnapshot(dimension, new BlockPos((int) w[0], (int) w[1], (int) w[2]), ApiConvert.block((int) w[3], reg)));
        var ev = bus().call(new org.domi.furnace.api.event.block.SpongeAbsorbEvent(dimension, bp(sponge), snaps));
        if (ev.isCancelled()) return null;
        var out = new java.util.ArrayList<long[]>();
        for (BlockSnapshot s : ev.blocks()) out.add(new long[] {s.pos().x(), s.pos().y(), s.pos().z(), ApiConvert.stateId(s.data(), reg)});
        return out;
    }

    @Override
    public java.util.List<org.domi.furnace.api.text.Text> signChange(Player who, String dimension, org.domi.furnace.server.block.Pos pos, boolean front,
                                                                    java.util.List<org.domi.furnace.api.text.Text> lines) {
        if (!wSignChange.on()) return lines;
        var ev = bus().call(new SignChangeEvent(dimension, bp(pos), host.player(who), front, lines));
        return ev.isCancelled() ? null : ev.lines();
    }

    @Override
    public int sheepDyeWool(Player player, org.domi.furnace.server.entity.Sheep sheep, int color) {
        if (!wSheepDyeWool.on()) return color;
        var ev = bus().call(new SheepDyeWoolEvent(EntityHandle.of(host, sheep), host.player(player), color));
        return ev.isCancelled() ? -1 : ev.color();
    }

    @Override
    public void beaconActivated(String dimension, org.domi.furnace.server.block.Pos pos) {
        if (wBeaconActivated.on()) bus().call(new BeaconActivatedEvent(dimension, bp(pos)));
    }

    @Override
    public void beaconDeactivated(String dimension, org.domi.furnace.server.block.Pos pos) {
        if (wBeaconDeactivated.on()) bus().call(new BeaconDeactivatedEvent(dimension, bp(pos)));
    }

    @Override
    public org.domi.furnace.server.effect.MobEffectInstance beaconEffect(String dimension, org.domi.furnace.server.block.Pos pos, Player player,
                                                                         org.domi.furnace.server.effect.MobEffectInstance effect, boolean primary) {
        if (!wBeaconEffect.on()) return effect;
        var ev = bus().call(new BeaconEffectEvent(dimension, bp(pos), host.player(player), EntityStateImpl.Living.toApi(effect), primary));
        if (ev.isCancelled()) return null;
        var now = ev.effect();
        if (now.equals(EntityStateImpl.Living.toApi(effect))) return effect;
        var type = org.domi.furnace.server.effect.MobEffect.byName(now.type());
        return type == null ? effect : new org.domi.furnace.server.effect.MobEffectInstance(type, now.duration(), now.amplifier(), now.ambient(), now.particles(), now.icon());
    }

    @Override
    public int furnaceStartSmelt(String dimension, org.domi.furnace.server.block.Pos pos, ItemStack source, String recipeId, int totalCookTime) {
        if (!wFurnaceStartSmelt.on()) return totalCookTime;
        return bus().call(new FurnaceStartSmeltEvent(dimension, bp(pos), ApiConvert.item(source, items()), recipeId, totalCookTime)).totalCookTime();
    }

    @Override
    public int campfireStart(String dimension, org.domi.furnace.server.block.Pos pos, ItemStack source, String recipeId, int totalCookTime) {
        if (!wCampfireStart.on()) return totalCookTime;
        return bus().call(new CampfireStartEvent(dimension, bp(pos), ApiConvert.item(source, items()), recipeId, totalCookTime)).totalCookTime();
    }

    @Override
    public BrewStart brewingStart(String dimension, org.domi.furnace.server.block.Pos pos, ItemStack source, int brewingTime) {
        if (!wBrewingStart.on()) return new BrewStart(brewingTime, 400);
        var ev = bus().call(new BrewingStartEvent(dimension, bp(pos), ApiConvert.item(source, items()), brewingTime));
        return new BrewStart(ev.brewingTime(), ev.recipeBrewTime());
    }

    // ------------------------------------------------------------------ 3단계 셋째 묶음: 탈것

    private org.domi.furnace.api.entity.Entity api(org.domi.furnace.server.entity.Rider r) {
        return r instanceof Player p ? host.player(p) : EntityHandle.of(host, (Entity) r);
    }

    /** CraftBukkit Vehicle: 보트·광산 수레. 이벤트는 타는 쪽이 살아 있는 것(플레이어 포함)일 때만. */
    private static boolean isVehicleEvent(org.domi.furnace.server.entity.Rider rider, org.domi.furnace.server.entity.Rider vehicle) {
        return (vehicle instanceof org.domi.furnace.server.entity.Boat || vehicle instanceof org.domi.furnace.server.entity.AbstractMinecart)
                && (rider instanceof Player || rider instanceof LivingEntity);
    }

    @Override
    public boolean entityMount(org.domi.furnace.server.entity.Rider rider, org.domi.furnace.server.entity.Rider vehicle) {
        boolean ve = wVehicleEnter.on() && isVehicleEvent(rider, vehicle);
        boolean me = wEntityMount.on();
        if (!ve && !me) return true;
        var who = api(rider);
        var mount = api(vehicle);
        if (ve && bus().call(new VehicleEnterEvent(mount, who)).isCancelled()) return false;
        return !me || !bus().call(new EntityMountEvent(who, mount)).isCancelled();
    }

    private org.domi.furnace.api.entity.Entity apiHolder(Object o) {
        return o instanceof Player p ? host.player(p) : EntityHandle.of(host, (Entity) o);
    }

    @Override
    public void inventoryMoved(String dimension, double sx, double sy, double sz, double dx, double dy, double dz, ItemStack item) {
        if (!wItemMoved.on()) return;
        bus().call(new org.domi.furnace.api.event.inventory.InventoryItemMovedEvent(new Location(dimension, sx, sy, sz), new Location(dimension, dx, dy, dz),
                ApiConvert.item(item, items())));
    }

    @Override
    public boolean blockExtinguish(String dimension, org.domi.furnace.server.block.Pos pos, Object player) {
        if (!wExtinguish.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.block.BlockExtinguishEvent(dimension, bp(pos), player instanceof Player p ? host.player(p) : null)).isCancelled();
    }

    @Override
    public int fireTicksChange(Object holder, int oldTicks, int newTicks) {
        if (!wFireTicks.on()) return newTicks;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityFireTicksChangeEvent(apiHolder(holder), oldTicks, newTicks));
        return ev.isCancelled() ? oldTicks : ev.newTicks();
    }

    @Override
    public boolean entityPlace(Object player, Entity entity, org.domi.furnace.server.block.Pos block, int face, int hand) {
        if (!wEntityPlace.on() || !(player instanceof Player p)) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityPlaceEvent(EntityHandle.of(host, entity), host.player(p),
                new BlockPos(block.x(), block.y(), block.z()), FACES[face], hand == 0)).isCancelled();
    }

    @Override
    public boolean teleportBlockedByPassengers(org.domi.furnace.server.entity.Rider vehicle, Location to) {
        if (!wTeleportBlocked.on()) return false;
        return bus().call(new org.domi.furnace.api.event.entity.EntityTeleportBlockedEvent(api(vehicle), to)).retainPassengers();
    }

    @Override
    public boolean watchesCollide() { return wCollide.on(); }

    @Override
    public boolean entityCollide(Entity pusher, Object other) {
        if (!wCollide.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityCollideEvent(EntityHandle.of(host, pusher), apiHolder(other))).isCancelled();
    }

    @Override
    public boolean cauldronWash(Object player, org.domi.furnace.server.block.Pos pos, ItemStack item) {
        if (!wCauldronWash.on() || !(player instanceof Player p)) return true;
        return !bus().call(new org.domi.furnace.api.event.player.PlayerCauldronWashEvent(host.player(p), bp(pos), ApiConvert.item(item, items()))).isCancelled();
    }

    @Override
    public boolean playerOpenBook(Player p, int hand) {
        if (!wOpenBook.on()) return true;
        var h = hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND;
        var book = ApiConvert.item(p.inventory().get(hand == 0 ? p.inventory().heldWindowSlot() : 45), items());
        return !bus().call(new org.domi.furnace.api.event.player.PlayerOpenBookEvent(host.player(p), h, book)).isCancelled();
    }

    @Override
    public boolean bowWithoutArrow(Player p, int hand) {
        if (!wBowNoArrow.on()) return false;
        var h = hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND;
        return bus().call(new org.domi.furnace.api.event.player.PlayerBowWithoutArrowEvent(host.player(p), h)).allowed();
    }

    @Override
    public void vaultStateChange(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.block.entity.VaultState oldState,
                                 org.domi.furnace.server.block.entity.VaultState newState) {
        if (!wVaultState.on()) return;
        bus().call(new org.domi.furnace.api.event.block.VaultStateChangeEvent(dimension, bp(pos), org.domi.furnace.api.event.block.VaultStateChangeEvent.State.valueOf(oldState.name()),
                org.domi.furnace.api.event.block.VaultStateChangeEvent.State.valueOf(newState.name())));
    }

    @Override
    public void trialSpawnerStateChange(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.block.entity.TrialSpawnerState oldState,
                                        org.domi.furnace.server.block.entity.TrialSpawnerState newState, boolean ominous) {
        if (!wTrialSpawnerState.on()) return;
        bus().call(new org.domi.furnace.api.event.block.TrialSpawnerStateChangeEvent(dimension, bp(pos), org.domi.furnace.api.event.block.TrialSpawnerStateChangeEvent.State.valueOf(oldState.name()),
                org.domi.furnace.api.event.block.TrialSpawnerStateChangeEvent.State.valueOf(newState.name()), ominous));
    }

    @Override
    public void snifferStateChange(org.domi.furnace.server.entity.Sniffer sniffer, org.domi.furnace.server.entity.Sniffer.State oldState,
                                   org.domi.furnace.server.entity.Sniffer.State newState) {
        if (!wSnifferState.on()) return;
        bus().call(new org.domi.furnace.api.event.entity.SnifferStateChangeEvent(EntityHandle.of(host, sniffer),
                org.domi.furnace.api.event.entity.SnifferStateChangeEvent.State.valueOf(oldState.name()),
                org.domi.furnace.api.event.entity.SnifferStateChangeEvent.State.valueOf(newState.name())));
    }

    @Override
    public ItemStack crafterCraft(String dimension, org.domi.furnace.server.block.Pos pos, org.domi.furnace.server.data.ResourceId recipe,
                                  ItemStack[] matrix, ItemStack result) {
        if (!wCrafterCraft.on()) return result;
        var in = new org.domi.furnace.api.item.ItemStack[matrix.length];
        for (int i = 0; i < in.length; i++) in[i] = ApiConvert.item(matrix[i], items());
        var shown = ApiConvert.item(result, items());
        var ev = bus().call(new org.domi.furnace.api.event.block.CrafterCraftEvent(dimension, bp(pos), recipe.toString(), in, shown));
        if (ev.isCancelled()) return null;
        return ev.result() == shown ? result : ApiConvert.item(ev.result(), items());
    }

    @Override
    public boolean entityDismount(org.domi.furnace.server.entity.Rider rider, org.domi.furnace.server.entity.Rider vehicle, boolean cancellable, org.domi.furnace.api.event.entity.DismountReason reason) {
        boolean ve = wVehicleExit.on() && isVehicleEvent(rider, vehicle);
        boolean me = wEntityDismount.on();
        if (!ve && !me) return true;
        var who = api(rider);
        var mount = api(vehicle);
        if (ve && bus().call(new VehicleExitEvent(mount, who, cancellable, reason)).isCancelled() && cancellable) return false;
        return !me || !bus().call(new EntityDismountEvent(who, mount, cancellable, reason)).isCancelled() || !cancellable;
    }

    // ------------------------------------------------------------------ 3단계 셋째 묶음: 낚시·차원문·책

    private static final PlayerFishEvent.State[] FISH_STATES = {PlayerFishEvent.State.FISHING, PlayerFishEvent.State.CAUGHT_FISH, PlayerFishEvent.State.CAUGHT_ENTITY,
            PlayerFishEvent.State.IN_GROUND, PlayerFishEvent.State.FAILED_ATTEMPT, PlayerFishEvent.State.REEL_IN, PlayerFishEvent.State.BITE, PlayerFishEvent.State.LURED};

    @Override
    public int playerFish(Player p, Entity hook, Entity caughtEntity, Player caughtPlayer, int state, int exp, int hand) {
        if (!wPlayerFish.on()) return exp;
        org.domi.furnace.api.entity.Entity caught = caughtPlayer != null ? host.player(caughtPlayer) : caughtEntity != null ? EntityHandle.of(host, caughtEntity) : null;
        var ev = bus().call(new PlayerFishEvent(host.player(p), caught, EntityHandle.of(host, hook),
                hand < 0 ? null : hand == 0 ? org.domi.furnace.api.entity.Hand.MAIN_HAND : org.domi.furnace.api.entity.Hand.OFF_HAND, FISH_STATES[state], exp));
        return ev.isCancelled() ? -1 : ev.expToDrop();
    }

    private static final PlayerPortalEvent.Cause[] PORTAL_CAUSES = {PlayerPortalEvent.Cause.NETHER_PORTAL, PlayerPortalEvent.Cause.END_PORTAL, PlayerPortalEvent.Cause.END_GATEWAY};

    @Override
    public boolean playerPortal(Player p, String toDimension, int cause) {
        if (!wPlayerPortal.on()) return true;
        return !bus().call(new PlayerPortalEvent(host.player(p), new Location(p.dimension(), p.x(), p.y(), p.z(), p.yaw(), p.pitch()), toDimension, PORTAL_CAUSES[cause])).isCancelled();
    }

    @Override
    public boolean entityPortal(Entity e, String toDimension, int cause) {
        if (!wEntityPortal.on()) return true;
        return !bus().call(new EntityPortalEvent(EntityHandle.of(host, e), new Location(e.dimensionKey(), e.x(), e.y(), e.z(), e.yRot(), e.xRot()), toDimension, PORTAL_CAUSES[cause])).isCancelled();
    }

    @Override
    public boolean listensPlayerTeleport() { return wPlayerTeleport.on(); }

    @Override
    public boolean listensEntityPortal() { return wEntityPortal.on(); }

    private static Location at(org.domi.furnace.server.entity.PortalTravel.Exit x) { return new Location(x.dimension(), x.x(), x.y(), x.z(), x.yaw(), x.pitch()); }

    @Override
    public org.domi.furnace.server.entity.PortalTravel.Exit playerPortal(Player p, org.domi.furnace.server.entity.PortalTravel.Exit exit, int cause) {
        if (!wPlayerPortal.on()) return exit;
        var ev = bus().call(new PlayerPortalEvent(host.player(p), new Location(p.dimension(), p.x(), p.y(), p.z(), p.yaw(), p.pitch()), exit.dimension(),
                PORTAL_CAUSES[cause], at(exit), exit.searchRadius(), exit.canCreate(), exit.creationRadius()));
        return ev.isCancelled() ? null : exitOf(ev.to(), ev.searchRadius(), ev.canCreatePortal(), ev.creationRadius());
    }

    @Override
    public org.domi.furnace.server.entity.PortalTravel.Exit entityPortal(Entity e, org.domi.furnace.server.entity.PortalTravel.Exit exit, int cause) {
        if (!wEntityPortal.on()) return exit;
        var ev = bus().call(new EntityPortalEvent(EntityHandle.of(host, e), here(e), exit.dimension(), PORTAL_CAUSES[cause], at(exit), exit.searchRadius(),
                exit.canCreate(), exit.creationRadius()));
        return ev.isCancelled() ? null : exitOf(ev.to(), ev.searchRadius(), ev.canCreatePortal(), ev.creationRadius());
    }

    private static org.domi.furnace.server.entity.PortalTravel.Exit exitOf(Location to, int searchRadius, boolean canCreate, int creationRadius) {
        return to == null ? null : new org.domi.furnace.server.entity.PortalTravel.Exit(to.world(), to.x(), to.y(), to.z(), to.yaw(), to.pitch(), searchRadius, canCreate, creationRadius);
    }

    @Override
    public boolean entityPortalEnter(org.domi.furnace.server.entity.Rider who, org.domi.furnace.server.block.Pos pos, int cause) {
        if (!wEntityPortalEnter.on()) return true;
        var e = riderHandle(who);
        return !bus().call(new org.domi.furnace.api.event.entity.EntityPortalEnterEvent(e, new Location(who instanceof Player p ? p.dimension() : ((Entity) who).dimensionKey(),
                pos.x(), pos.y(), pos.z(), 0.0F, 0.0F), PORTAL_CAUSES[cause])).isCancelled();
    }

    @Override
    public String entityPortalReady(org.domi.furnace.server.entity.Rider who, String toDimension) {
        if (!wEntityPortalReady.on()) return toDimension;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityPortalReadyEvent(riderHandle(who), toDimension.isEmpty() ? null : toDimension));
        return ev.isCancelled() ? null : ev.targetWorld() == null ? "" : ev.targetWorld();
    }

    @Override
    public TeleportTarget entityTeleport(Entity e, TeleportTarget to) {
        if (!wEntityTeleport.on()) return to;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityTeleportEvent(EntityHandle.of(host, e),
                new Location(e.dimensionKey(), e.x(), e.y(), e.z(), e.yRot(), e.xRot()),
                new Location(to.dimension(), to.x(), to.y(), to.z(), to.yaw(), to.pitch())));
        Location t = ev.to();
        if (ev.isCancelled() || t == null) return null;
        return new TeleportTarget(t.world(), t.x(), t.y(), t.z(), t.yaw(), t.pitch());
    }

    @Override
    public boolean listensEntityChangeDimension() { return wEntityTeleport.on() || wEntityPortalExit.on(); }

    @Override
    public Arrival entityChangeDimension(Entity e, Arrival to, org.domi.furnace.server.block.Pos gateway, boolean inPortal) {
        Location dest = new Location(to.dimension(), to.x(), to.y(), to.z(), to.yaw(), to.pitch());
        double vx = to.vx(), vy = to.vy(), vz = to.vz();
        if (wEntityTeleport.on()) {
            var ev = bus().call(new org.domi.furnace.api.event.entity.EntityTeleportEvent(EntityHandle.of(host, e), here(e), dest,
                    gateway == null ? null : new org.domi.furnace.api.world.BlockPos(gateway.x(), gateway.y(), gateway.z())));
            if (ev.isCancelled() || ev.to() == null) return null;
            dest = ev.to();
        }
        // Paper: portalProcess 가 null 이면 바꾼 to 를 버리고 원래 전이 그대로 간다(취소·null 만 효과)
        if (!inPortal) return to;
        if (wEntityPortalExit.on()) {
            // Paper: from = 지금 위치(앞 처리기가 옮겼으면 그 자리), before = 지금 속도, after = 전이 속도. 취소하면 바꾼 값을 버린다(이동은 그대로)
            var ex = bus().call(new org.domi.furnace.api.event.entity.EntityPortalExitEvent(EntityHandle.of(host, e), here(e), dest,
                    new org.domi.furnace.api.math.Vector3d(e.vx(), e.vy(), e.vz()), new org.domi.furnace.api.math.Vector3d(vx, vy, vz)));
            if (!ex.isCancelled() && ex.to() != null) {
                dest = ex.to();
                var a = ex.after();
                if (a != null) {
                    vx = a.x();
                    vy = a.y();
                    vz = a.z();
                }
            }
        }
        return new Arrival(dest.world(), dest.x(), dest.y(), dest.z(), dest.yaw(), dest.pitch(), vx, vy, vz);
    }

    private static Location here(Entity e) { return new Location(e.dimensionKey(), e.x(), e.y(), e.z(), e.yRot(), e.xRot()); }

    @Override
    public boolean weatherChange(String dimension, boolean to, int cause) {
        if (!wWeatherChange.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.world.WeatherChangeEvent(dimension, to,
                org.domi.furnace.api.event.world.WeatherChangeEvent.Cause.values()[cause])).isCancelled();
    }

    @Override
    public boolean thunderChange(String dimension, boolean to, int cause) {
        if (!wThunderChange.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.world.ThunderChangeEvent(dimension, to,
                org.domi.furnace.api.event.world.ThunderChangeEvent.Cause.values()[cause])).isCancelled();
    }

    @Override
    public java.util.OptionalLong timeSkip(String dimension, int reason, long amount) {
        if (!wTimeSkip.on()) return java.util.OptionalLong.of(amount);
        var e = bus().call(new org.domi.furnace.api.event.world.TimeSkipEvent(dimension, org.domi.furnace.api.event.world.TimeSkipEvent.Reason.values()[reason], amount));
        return e.isCancelled() ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(e.skipAmount());
    }

    @Override
    public boolean lightningStrike(Entity bolt, int cause) {
        if (!wLightningStrike.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.LightningStrikeEvent(EntityHandle.of(host, bolt),
                org.domi.furnace.api.event.entity.LightningStrikeEvent.Cause.values()[cause])).isCancelled();
    }

    @Override
    public boolean portalCreate(String dimension, java.util.List<PortalBlock> blocks, int reason, Object entity) {
        if (!wPortalCreate.on()) return true;
        var registry = host.core().world().blockRegistry();
        java.util.List<BlockSnapshot> list = new java.util.ArrayList<>(blocks.size());
        for (var b : blocks) list.add(new BlockSnapshot(dimension, bp(b.pos()), ApiConvert.block(b.state(), registry)));
        org.domi.furnace.api.entity.Entity who = entity instanceof Player p ? host.player(p) : entity instanceof Entity e ? EntityHandle.of(host, e) : null;
        return !bus().call(new PortalCreateEvent(dimension, list, PortalCreateEvent.Reason.values()[reason], who)).isCancelled();
    }

    @Override
    public java.util.List<org.domi.furnace.server.loot.LootStack> lootGenerate(String dimension, String lootTable, org.domi.furnace.api.entity.Entity thisEntity,
            org.domi.furnace.api.entity.Entity killer, org.domi.furnace.server.block.Pos containerBlock, org.domi.furnace.api.entity.Entity containerEntity, Object holderToken, double[] origin,
            float luck, java.util.List<org.domi.furnace.server.loot.LootStack> loot, boolean plugin) {
        if (!wLootGenerate.on()) return loot;
        var dp = host.core().dataPacks();
        java.util.List<org.domi.furnace.api.item.ItemStack> api = new java.util.ArrayList<>(loot.size());
        for (var st : loot) {
            var is = st == null || st.isEmpty() ? null : dp.network().toItemStack(st);
            api.add(is == null || is.isEmpty() ? org.domi.furnace.api.item.ItemStack.EMPTY : ChunkInternalsImpl.apiItem(is));
        }
        var ev = new org.domi.furnace.api.event.world.LootGenerateEvent(dimension, lootTable, thisEntity, containerBlock == null ? null : bp(containerBlock),
                containerEntity, holderToken, origin, luck, thisEntity, killer, api, plugin);
        if (bus().call(ev).isCancelled()) return null;
        java.util.List<org.domi.furnace.server.loot.LootStack> out = new java.util.ArrayList<>(ev.loot().size());
        for (var a : ev.loot()) {
            out.add(a == null || a.isEmpty() ? org.domi.furnace.server.loot.LootStack.empty()
                    : org.domi.furnace.server.ServerCore.toLootStack(ApiConvert.item(a)));
        }
        return out;
    }

    @Override
    public boolean lootableReplenish(String dimension, org.domi.furnace.api.entity.Player player, org.domi.furnace.server.block.Pos containerBlock,
            org.domi.furnace.api.entity.Entity containerEntity, boolean canPlayerLoot) {
        if (!wLootReplenish.on()) return canPlayerLoot;
        var ev = bus().call(new org.domi.furnace.api.event.world.LootableReplenishEvent(dimension, player,
                containerBlock == null ? null : bp(containerBlock), containerEntity, !canPlayerLoot));
        return !ev.isCancelled();
    }

    @Override
    public double[] borderCenterChange(String dimension, double oldX, double oldZ, double newX, double newZ) {
        if (!wBorderCenter.on()) return new double[] {newX, newZ};
        var ev = bus().call(new org.domi.furnace.api.event.world.WorldBorderCenterChangeEvent(dimension, oldX, oldZ, newX, newZ));
        return ev.isCancelled() ? null : new double[] {ev.newX(), ev.newZ()};
    }

    @Override
    public org.domi.furnace.server.world.WorldBorder.Bounds borderBoundsChange(String dimension, boolean started, double oldSize, double newSize, long duration) {
        if (!wBorderBounds.on()) return new org.domi.furnace.server.world.WorldBorder.Bounds(newSize, duration);
        var ev = bus().call(new org.domi.furnace.api.event.world.WorldBorderBoundsChangeEvent(dimension, started, oldSize, newSize, duration));
        return ev.isCancelled() ? null : new org.domi.furnace.server.world.WorldBorder.Bounds(ev.newSize(), ev.duration());
    }

    @Override
    public void borderBoundsFinish(String dimension, double from, double to, double durationMs) {
        if (!wBorderFinish.on()) return;
        bus().call(new org.domi.furnace.api.event.world.WorldBorderBoundsChangeFinishEvent(dimension, from, to, durationMs));
    }

    @Override
    public void customClick(Player p, String id, Object payload) {
        if (!wCustomClick.on()) return;
        String snbt = payload == null ? null : org.domi.furnace.server.item.Snbt.write(payload);
        bus().call(new org.domi.furnace.api.event.player.PlayerCustomClickEvent(host.player(p), id, snbt));
    }

    @Override
    public BookEdit editBook(Player p, int slot, java.util.List<String> previousPages, java.util.List<String> pages, String title) {
        if (!wPlayerEditBook.on()) return new BookEdit(pages, title);
        var ev = bus().call(new PlayerEditBookEvent(host.player(p), slot, previousPages, pages, title));
        return ev.isCancelled() ? null : new BookEdit(ev.pages(), ev.title(), ev.author(), ev.pageTexts());
    }

    @Override
    public boolean wantsBlockBreakProgress() { return wBreakProgress.on(); }

    @Override
    public void blockBreakProgress(String dimension, org.domi.furnace.server.block.Pos pos, float progress, Object breaker) {
        if (!wBreakProgress.on()) return;
        org.domi.furnace.api.entity.Entity e = breaker instanceof Player p ? host.player(p) : breaker instanceof Entity en ? EntityHandle.of(host, en) : null;
        if (e != null) bus().call(new org.domi.furnace.api.event.block.BlockBreakProgressUpdateEvent(dimension, bp(pos), progress, e));
    }

    @Override
    public java.util.List<ItemStack> blockDispenseLoot(String dimension, org.domi.furnace.server.block.Pos pos, Object who, java.util.List<ItemStack> loot, String lootTable) {
        if (!wDispenseLoot.on()) return loot;
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockDispenseLootEvent(dimension, bp(pos),
                unwrap(who) instanceof Player p ? host.player(p) : null, apiItems(loot), lootTable));
        return ev.isCancelled() ? null : serverItems(ev.loot());
    }

    @Override
    public ItemStack vaultDisplayItem(String dimension, org.domi.furnace.server.block.Pos pos, ItemStack item) {
        if (!wVaultDisplay.on()) return item;
        var ev = bus().call(new org.domi.furnace.api.event.block.VaultDisplayItemEvent(dimension, bp(pos), ApiConvert.item(item, items())));
        return ev.isCancelled() ? null : ApiConvert.item(ev.item(), items());
    }

    @Override
    public boolean wantsBlockShear() { return wBlockShear.on(); }

    @Override
    public java.util.List<ItemStack> blockShearEntity(String dimension, org.domi.furnace.server.block.Pos dispenser, Entity target, ItemStack tool,
                                                      java.util.List<ItemStack> drops) {
        if (!wBlockShear.on()) return drops;
        var ev = bus().call(new org.domi.furnace.api.event.block.BlockShearEntityEvent(dimension, bp(dispenser), EntityHandle.of(host, target),
                ApiConvert.item(tool, items()), apiItems(drops)));
        return ev.isCancelled() ? null : serverItems(ev.drops());
    }

    @Override
    public int fluidLevelChange(String dimension, org.domi.furnace.server.block.Pos pos, int newState) {
        if (!wFluidLevel.on()) return newState;
        var reg = host.core().world().blockRegistry();
        var ev = bus().call(new org.domi.furnace.api.event.block.FluidLevelChangeEvent(dimension, bp(pos), ApiConvert.block(newState, reg)));
        return ev.isCancelled() ? -1 : ApiConvert.stateId(ev.newData(), reg);
    }

    private java.util.List<org.domi.furnace.api.item.ItemStack> apiItems(java.util.List<ItemStack> stacks) {
        var out = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>(stacks.size());
        for (ItemStack s : stacks) out.add(ApiConvert.item(s, items()));
        return out;
    }

    private java.util.List<ItemStack> serverItems(java.util.List<org.domi.furnace.api.item.ItemStack> stacks) {
        var out = new java.util.ArrayList<ItemStack>(stacks.size());
        for (var s : stacks) if (!s.isEmpty()) out.add(ApiConvert.item(s, items()));
        return out;
    }

    @Override
    public org.domi.furnace.server.block.entity.HopperBlockEntity.Inv hopperSearch(String dimension, org.domi.furnace.server.block.Pos hopper,
            org.domi.furnace.server.block.Pos search, boolean source, org.domi.furnace.server.block.entity.HopperBlockEntity.Inv found) {
        if (!wHopperSearch.on()) return found;
        var type = source ? org.domi.furnace.api.event.inventory.HopperInventorySearchEvent.ContainerType.SOURCE
                : org.domi.furnace.api.event.inventory.HopperInventorySearchEvent.ContainerType.DESTINATION;
        var ev = bus().call(new org.domi.furnace.api.event.inventory.HopperInventorySearchEvent(dimension, bp(hopper), bp(search), type,
                found == null ? null : snapshot(found)));
        if (ev.isNone()) return null;
        return ev.menu() == null ? found : new MenuInv(ev.menu(), items());
    }

    // ------------------------------------------------------------------ 물약·경험치 병·스포너·동물·주민·화살 수(Paper)

    /** 맞은 것을 API 로: 엔티티(용 몸통 조각은 용) 하나 또는 블록과 면. */
    private org.domi.furnace.api.entity.Entity hitEntity(org.domi.furnace.server.entity.Projectile.Hit hit) {
        if (hit == null || !hit.isEntity()) return null;
        var t = org.domi.furnace.server.entity.EntityTarget.unwrap(hit.target());
        if (t instanceof Player p) return host.player(p);
        return t instanceof org.domi.furnace.server.entity.EnderDragonPart part ? EntityHandle.of(host, part.parent) : t instanceof Entity e ? EntityHandle.of(host, e) : null;
    }

    private BlockSnapshot hitBlock(Entity projectile, org.domi.furnace.server.entity.Projectile.Hit hit) {
        if (hit == null || hit.isEntity() || hit.blockPos() == null) return null;
        return new BlockSnapshot(projectile.dimensionKey(), bp(hit.blockPos()), data(projectile.level().getBlockState(hit.blockPos())));
    }

    private static String hitFace(org.domi.furnace.server.entity.Projectile.Hit hit) {
        return hit == null || hit.isEntity() || hit.blockPos() == null || hit.face() < 0 || hit.face() >= FACES.length ? null : FACES[hit.face()];
    }

    /** API 핸들 → 서버 엔티티(처음 넘긴 것이면 그대로, 처리기가 새로 넣은 것이면 지금 살아 있는 것). 모르면 null. */
    private static org.domi.furnace.server.entity.Rider serverSide(org.domi.furnace.api.entity.Entity e, java.util.Map<java.util.UUID, org.domi.furnace.server.entity.Rider> given) {
        if (e == null) return null;
        var known = given.get(e.uniqueId());
        if (known != null) return known;
        return e instanceof PlayerHandle ph ? ph.handle() : e instanceof EntityHandle h && h.serverEntity() instanceof LivingEntity le ? le : null;
    }

    private static java.util.UUID idOf(org.domi.furnace.server.entity.Rider r) { return r instanceof Player p ? p.uuid() : ((Entity) r).uuid(); }

    private java.util.List<org.domi.furnace.api.entity.Entity> apiList(java.util.List<org.domi.furnace.server.entity.Rider> riders, java.util.Map<java.util.UUID, org.domi.furnace.server.entity.Rider> byId) {
        var out = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(riders.size());
        for (var r : riders) {
            out.add(api(r));
            byId.put(idOf(r), r);
        }
        return out;
    }

    private static java.util.List<org.domi.furnace.server.entity.Rider> serverList(java.util.List<org.domi.furnace.api.entity.Entity> list, java.util.Map<java.util.UUID, org.domi.furnace.server.entity.Rider> byId) {
        var out = new java.util.ArrayList<org.domi.furnace.server.entity.Rider>(list.size());
        for (var e : list) {
            var r = serverSide(e, byId);
            if (r != null && !out.contains(r)) out.add(r);
        }
        return out;
    }

    @Override
    public java.util.Map<org.domi.furnace.server.entity.Rider, Double> potionSplash(Entity potion, org.domi.furnace.server.entity.Projectile.Hit hit, java.util.Map<org.domi.furnace.server.entity.Rider, Double> affected) {
        if (!wPotionSplash.on()) return affected;
        var given = new java.util.LinkedHashMap<org.domi.furnace.api.entity.Entity, Double>();
        var byId = new java.util.HashMap<java.util.UUID, org.domi.furnace.server.entity.Rider>();
        affected.forEach((r, d) -> {
            given.put(api(r), d);
            byId.put(idOf(r), r);
        });
        var ev = bus().call(new org.domi.furnace.api.event.entity.PotionSplashEvent(EntityHandle.of(host, potion), hitEntity(hit), hitBlock(potion, hit), hitFace(hit), given));
        if (ev.isCancelled()) return null;
        var out = new java.util.LinkedHashMap<org.domi.furnace.server.entity.Rider, Double>();
        for (var e : ev.affectedEntities()) {
            var r = serverSide(e, byId);
            if (r != null) out.put(r, ev.intensity(e));
        }
        return out;
    }

    @Override
    public WaterSplash waterSplash(Entity potion, org.domi.furnace.server.entity.Projectile.Hit hit, WaterSplash given) {
        if (!wWaterSplash.on()) return given;
        var byId = new java.util.HashMap<java.util.UUID, org.domi.furnace.server.entity.Rider>();
        var ev = bus().call(new org.domi.furnace.api.event.entity.WaterBottleSplashEvent(EntityHandle.of(host, potion), hitEntity(hit), hitBlock(potion, hit), hitFace(hit),
                apiList(given.damage(), byId), apiList(given.rehydrate(), byId), apiList(given.extinguish(), byId)));
        return ev.isCancelled() ? null : new WaterSplash(serverList(ev.toDamage(), byId), serverList(ev.toRehydrate(), byId), serverList(ev.toExtinguish(), byId));
    }

    @Override
    public Boolean lingeringSplash(Entity potion, org.domi.furnace.server.entity.Projectile.Hit hit, Entity cloud) {
        if (!wLingeringSplash.on()) return false;
        var ev = bus().call(new org.domi.furnace.api.event.entity.LingeringPotionSplashEvent(EntityHandle.of(host, potion), hitEntity(hit), hitBlock(potion, hit), hitFace(hit), EntityHandle.of(host, cloud), false));
        return ev.isCancelled() ? null : (Boolean) ev.allowsEmptyCreation();
    }

    @Override
    public ExpBottle expBottle(Entity bottle, org.domi.furnace.server.entity.Projectile.Hit hit, int experience) {
        if (!wExpBottle.on()) return new ExpBottle(experience, true);
        var ev = bus().call(new org.domi.furnace.api.event.entity.ExpBottleEvent(EntityHandle.of(host, bottle), hitEntity(hit), hitBlock(bottle, hit), hitFace(hit), experience, true));
        return new ExpBottle(ev.experience(), ev.showEffect());
    }

    @Override
    public java.util.List<org.domi.furnace.server.entity.Rider> cloudApply(Entity cloud, java.util.List<org.domi.furnace.server.entity.Rider> targets) {
        if (!wCloudApply.on()) return targets;
        var byId = new java.util.HashMap<java.util.UUID, org.domi.furnace.server.entity.Rider>();
        var ev = bus().call(new org.domi.furnace.api.event.entity.AreaEffectCloudApplyEvent(EntityHandle.of(host, cloud), apiList(targets, byId)));
        return ev.isCancelled() ? java.util.List.of() : serverList(ev.affectedEntities(), byId);
    }

    @Override
    public boolean spawnerSpawn(Entity e, String dimension, org.domi.furnace.server.block.Pos spawner) {
        if (!wSpawnerSpawn.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.SpawnerSpawnEvent(EntityHandle.of(host, e), dimension, spawner == null ? null : bp(spawner))).isCancelled();
    }

    @Override
    public boolean trialSpawnerSpawn(Entity e, String dimension, org.domi.furnace.server.block.Pos spawner) {
        if (!wTrialSpawnerSpawn.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.TrialSpawnerSpawnEvent(EntityHandle.of(host, e), dimension, bp(spawner))).isCancelled();
    }

    @Override
    public boolean entityZap(Entity e, Entity bolt, Entity replacement) {
        if (!wEntityZap.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntityZapEvent(EntityHandle.of(host, e), EntityHandle.of(host, bolt), EntityHandle.of(host, replacement))).isCancelled();
    }

    @Override
    public String villagerCareer(org.domi.furnace.server.entity.Villager v, String profession, boolean employed) {
        if (!wVillagerCareer.on()) return profession;
        var ev = bus().call(new org.domi.furnace.api.event.entity.VillagerCareerChangeEvent(EntityHandle.of(host, v), "minecraft:" + profession,
                employed ? org.domi.furnace.api.event.entity.VillagerCareerChangeEvent.Reason.EMPLOYED : org.domi.furnace.api.event.entity.VillagerCareerChangeEvent.Reason.LOSING_JOB));
        if (ev.isCancelled() || ev.profession() == null) return null;
        String now = ev.profession();
        return now.startsWith("minecraft:") ? now.substring("minecraft:".length()) : now;
    }

    @Override
    public Integer enterLoveMode(Entity animal, Player player, int ticks) {
        if (!wEnterLove.on()) return ticks;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityEnterLoveModeEvent(EntityHandle.of(host, animal), player == null ? null : host.player(player), ticks));
        return ev.isCancelled() ? null : (Integer) ev.ticksInLove();
    }

    @Override
    public boolean spellCast(Entity caster, String spell) {
        if (!wSpellCast.on()) return true;
        return !bus().call(new org.domi.furnace.api.event.entity.EntitySpellCastEvent(EntityHandle.of(host, caster),
                org.domi.furnace.api.event.entity.EntitySpellCastEvent.Spell.valueOf(spell))).isCancelled();
    }

    @Override
    public boolean batToggleSleep(Entity bat, boolean awake) {
        return !wBatSleep.on() || !bus().call(new org.domi.furnace.api.event.entity.BatToggleSleepEvent(EntityHandle.of(host, bat), awake)).isCancelled();
    }

    @Override
    public java.util.List<ItemStack> piglinBarter(Entity piglin, ItemStack input, java.util.List<ItemStack> outcome) {
        if (!wPiglinBarter.on()) return outcome;
        var given = new java.util.IdentityHashMap<org.domi.furnace.api.item.ItemStack, ItemStack>();
        var list = apiItems(outcome, given);
        var ev = bus().call(new org.domi.furnace.api.event.entity.PiglinBarterEvent(EntityHandle.of(host, piglin), ApiConvert.item(input, items()), list));
        return ev.isCancelled() ? null : serverItems(list, given);
    }

    /** 물건 목록 → 바꿀 수 있는 API 목록. given 에 짝을 적어 두면 손대지 않은 것은 원래 스택으로 되돌아온다. */
    private java.util.ArrayList<org.domi.furnace.api.item.ItemStack> apiItems(java.util.List<ItemStack> stacks, java.util.Map<org.domi.furnace.api.item.ItemStack, ItemStack> given) {
        var list = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>(stacks.size());
        for (ItemStack s : stacks) {
            var a = ApiConvert.item(s, items());
            given.put(a, s);
            list.add(a);
        }
        return list;
    }

    private java.util.List<ItemStack> serverItems(java.util.List<org.domi.furnace.api.item.ItemStack> list, java.util.Map<org.domi.furnace.api.item.ItemStack, ItemStack> given) {
        var out = new java.util.ArrayList<ItemStack>(list.size());
        for (var a : list) {
            ItemStack original = a == null ? null : given.get(a);
            ItemStack s = original != null ? original : fromApi(a, null, ItemStack.EMPTY);
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    @Override
    public boolean horseJump(Entity horse, float power) {
        return !wHorseJump.on() || !bus().call(new org.domi.furnace.api.event.entity.HorseJumpEvent(EntityHandle.of(host, horse), power)).isCancelled();
    }

    @Override
    public boolean striderTemperature(Entity strider, boolean shivering) {
        return !wStriderTemp.on() || !bus().call(new org.domi.furnace.api.event.entity.StriderTemperatureChangeEvent(EntityHandle.of(host, strider), shivering)).isCancelled();
    }

    @Override
    public ItemStack witchReadyPotion(Entity witch, ItemStack potion) {
        if (!wWitchReady.on()) return potion;
        var given = ApiConvert.item(potion, items());
        var ev = bus().call(new org.domi.furnace.api.event.entity.WitchReadyPotionEvent(EntityHandle.of(host, witch), given));
        return ev.isCancelled() ? ItemStack.EMPTY : fromApi(ev.potion(), given, potion);
    }

    @Override
    public Integer fertilizeEgg(Entity mother, Entity father, Player breeder, ItemStack bredWith, int experience) {
        if (!wFertilizeEgg.on()) return experience;
        var ev = bus().call(new org.domi.furnace.api.event.entity.EntityFertilizeEggEvent(EntityHandle.of(host, mother), EntityHandle.of(host, father),
                breeder == null ? null : host.player(breeder), bredWith == null ? null : ApiConvert.item(bredWith, items()), experience));
        return ev.isCancelled() ? null : (Integer) ev.experience();
    }

    @Override
    public Integer arrowCountChange(org.domi.furnace.server.entity.Rider e, int oldAmount, int newAmount, boolean reset) {
        if (!wArrowCount.on()) return newAmount;
        var ev = bus().call(new org.domi.furnace.api.event.entity.ArrowBodyCountChangeEvent(api(e), reset, oldAmount, newAmount));
        return ev.isCancelled() ? null : (Integer) ev.newAmount();
    }

    // ------------------------------------------------------------------ 허기·조합법 책·열매·양동이·청크 보내기·모르는 엔티티·습격(Paper)

    @Override
    public float exhaustion(Player p, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason reason, float amount) {
        if (!wExhaustion.on()) return amount;
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerExhaustionEvent(host.player(p), reason, amount));
        return ev.isCancelled() ? Float.NaN : ev.exhaustion();
    }

    @Override
    public boolean recipeDiscover(Player p, String recipe) {
        return !wRecipeDiscover.on() || !bus().call(new org.domi.furnace.api.event.player.PlayerRecipeDiscoverEvent(host.player(p), recipe)).isCancelled();
    }

    @Override
    public RecipeClick recipeBookClick(Player p, String recipe, boolean makeAll) {
        if (!wRecipeClick.on()) return new RecipeClick(recipe, makeAll);
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerRecipeBookClickEvent(host.player(p), recipe, makeAll));
        return ev.isCancelled() || ev.recipe() == null ? null : new RecipeClick(ev.recipe(), ev.makeAll());
    }

    @Override public boolean wantsRecipeBookSettings() { return wRecipeSettings.on(); }

    @Override
    public void recipeBookSettings(Player p, int type, boolean open, boolean filtering) {
        if (wRecipeSettings.on()) bus().call(new org.domi.furnace.api.event.player.PlayerRecipeBookSettingsChangeEvent(host.player(p), org.domi.furnace.api.event.player.PlayerRecipeBookSettingsChangeEvent.Book.values()[type], open, filtering));
    }

    @Override
    public java.util.List<ItemStack> harvestBlock(Player p, String dimension, org.domi.furnace.server.block.Pos pos, int state, java.util.List<ItemStack> drops) {
        if (!wHarvest.on()) return drops;
        var given = new java.util.IdentityHashMap<org.domi.furnace.api.item.ItemStack, ItemStack>();
        var list = apiItems(drops, given);
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerHarvestBlockEvent(host.player(p), new BlockSnapshot(dimension, bp(pos), data(state)), handOf(0), list));
        return ev.isCancelled() ? null : serverItems(list, given);
    }

    @Override
    public ItemStack bucketEntity(Player p, Entity mob, ItemStack held, ItemStack filled, int hand) {
        if (!wBucketEntity.on()) return filled;
        var given = ApiConvert.item(filled, items());
        var ev = bus().call(new org.domi.furnace.api.event.player.PlayerBucketEntityEvent(host.player(p), EntityHandle.of(host, mob), ApiConvert.item(held, items()), given, handOf(hand)));
        return ev.isCancelled() ? null : fromApi(ev.entityBucket(), given, filled);
    }

    @Override public boolean wantsUseUnknownEntity() { return wUnknownEntity.on(); }

    @Override
    public void useUnknownEntity(Player p, int entityId, boolean attack, int hand, double[] at) {
        if (wUnknownEntity.on()) bus().call(new org.domi.furnace.api.event.player.PlayerUseUnknownEntityEvent(host.player(p), entityId, attack, handOf(hand),
                at == null ? null : new org.domi.furnace.api.math.Vector3d(at[0], at[1], at[2])));
    }

    private static org.domi.furnace.api.world.RaidInfo info(org.domi.furnace.server.world.raid.Raid raid) { return WorldHandle.raidInfo(raid.level().dimension(), raid); }

    @Override
    public boolean raidTrigger(org.domi.furnace.server.world.raid.Raid raid, Player player) {
        return !wRaidTrigger.on() || !bus().call(new org.domi.furnace.api.event.world.RaidTriggerEvent(info(raid), host.player(player))).isCancelled();
    }

    @Override
    public void raidSpawnWave(org.domi.furnace.server.world.raid.Raid raid, Entity leader, java.util.List<? extends Entity> raiders) {
        if (!wRaidWave.on()) return;
        var out = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>(raiders.size());
        for (Entity e : raiders) out.add(EntityHandle.of(host, e));
        bus().call(new org.domi.furnace.api.event.world.RaidSpawnWaveEvent(info(raid), leader == null ? null : EntityHandle.of(host, leader), out));
    }

    @Override
    public void raidFinish(org.domi.furnace.server.world.raid.Raid raid, java.util.List<Player> winners) {
        if (!wRaidFinish.on()) return;
        var out = new java.util.ArrayList<org.domi.furnace.api.entity.Player>(winners.size());
        for (Player p : winners) out.add(host.player(p));
        bus().call(new org.domi.furnace.api.event.world.RaidFinishEvent(info(raid), out));
    }

    @Override
    public void raidStop(org.domi.furnace.server.world.raid.Raid raid, org.domi.furnace.api.event.world.RaidStopEvent.Reason reason) {
        if (wRaidStop.on()) bus().call(new org.domi.furnace.api.event.world.RaidStopEvent(info(raid), reason));
    }

    @Override
    public void internalError(String message, Throwable error, boolean async) {
        if (wInternalError.on()) bus().call(new org.domi.furnace.api.event.server.ServerInternalErrorEvent(message, error, async));
    }
}
