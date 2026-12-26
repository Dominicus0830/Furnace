// 이벤트 취소 계약 점검(docs/api/event-cancel-contract.md): 취소할 수 있는 이벤트는 하나도 빠짐없이 종류가 정해져 있고,
// 종류마다 맞는 시험이 실제로 있어야 하며, 계약 문서 표에도 올라 있어야 한다. 새 취소 가능 이벤트를 넣고 이 표를 안 고치면 이 시험이 실패한다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarFile;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.server.entity.PlayerInventory;
import org.junit.jupiter.api.Test;

class CancelContractTest {

    /**
     * CLIENT_PREDICTED: 클라이언트가 결과를 먼저 보여 줬을 수 있어 코어가 되돌려 보낸다(칸·블록·능력·위치).
     * CLIENT_INPUT: 클라이언트가 직접 정하는 입력이라 되돌릴 방법이 없다 — 서버 상태만 그대로 둔다.
     * SERVER_DRIVEN: 서버가 시작한 변화라 클라이언트가 예측한 것이 없다 — 상태가 안 바뀌면 끝.
     */
    enum Kind { CLIENT_PREDICTED, CLIENT_INPUT, SERVER_DRIVEN }

    record Entry(Kind kind, String... tests) {}

    private static final String E2E = "plugin.CancelResyncE2ETest#";
    private static final String BLOCKS = "plugin.PluginApiBlockEventsTest#";
    private static final String STAGE3 = "plugin.PluginApiStage3Test#";
    private static final String WORLD = "plugin.EntityWorldApiTest#";
    private static final String FORM = "plugin.PluginApiFormEventsTest#";
    private static final String ENCHANT = "menu.EnchantmentMenuTest#";

    /** 이벤트 클래스 단순 이름 → 종류와 이를 증명하는 시험("패키지.클래스#메서드", org.domi.furnace.server 기준). */
    static final Map<String, Entry> TABLE = new TreeMap<>();

    static {
        // --- 블록
        TABLE.put("EntityPlaceEvent", new Entry(Kind.CLIENT_PREDICTED, "plugin.CancelResyncE2ETest#entityPlaceCancelKeepsArmorStandItem"));
        TABLE.put("PlayerCauldronWashEvent", new Entry(Kind.CLIENT_PREDICTED, "plugin.CancelResyncE2ETest#cauldronWashCancelKeepsItemAndWater"));
        TABLE.put("BlockExtinguishEvent", new Entry(Kind.CLIENT_PREDICTED, "plugin.CancelResyncE2ETest#candleExtinguishCancelKeepsFlame"));
        TABLE.put("EntityFireTicksChangeEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.CancelResyncE2ETest#fireTicksChangeCancelKeepsOldValue"));
        TABLE.put("EntityCollideEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.CancelResyncE2ETest#collideCancelKeepsMobsStill"));
        TABLE.put("PlayerOpenBookEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.CancelResyncE2ETest#openBookCancelSendsNoBookScreen"));
        TABLE.put("PrivateMessageEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.CancelResyncE2ETest#privateMessageCancelAndCommandExecutedIsReported"));
        TABLE.put("CrafterCraftEvent", new Entry(Kind.SERVER_DRIVEN, "block.CrafterBlockEntityTest#crafterCraftEventCancelKeepsIngredients"));
        TABLE.put("BlockBreakEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "blockBreakCancelKeepsBlockAndResendsIt", E2E + "blockBreakCancelResendsBlockEntityToo"));
        TABLE.put("BlockPlaceEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "blockPlaceCancelKeepsWorldAndResendsHandAndBlock"));
        TABLE.put("BlockIgniteEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "blockIgniteCancelKeepsFireOutAndResendsBlock"));
        TABLE.put("BlockBurnEvent", new Entry(Kind.SERVER_DRIVEN, BLOCKS + "burnEventReachesSubscriberAndCancelKeepsPlanks"));
        TABLE.put("BlockExplodeEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "blockExplodeNamesTheBedAndKeepEntityExplodeQuiet"));
        TABLE.put("BlockDestroyEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginApiBlockDestroyTest#cancelKeepsBlockAndDropsNothing",
                "block.DestroyBlockEventOrderTest#cancelLeavesBlockAndDoesNothing"));
        TABLE.put("BlockFromToEvent", new Entry(Kind.SERVER_DRIVEN, BLOCKS + "fromToCancelStopsWater"));
        TABLE.put("BlockGrowEvent", new Entry(Kind.SERVER_DRIVEN, BLOCKS + "growCancelKeepsCropAge"));
        TABLE.put("BlockPhysicsEvent", new Entry(Kind.SERVER_DRIVEN, BLOCKS + "physicsCancelKeepsTorchWithoutSupport"));
        TABLE.put("BlockPistonEvent", new Entry(Kind.SERVER_DRIVEN, BLOCKS + "pistonExtendListsBlocksAndCancelStopsIt", BLOCKS + "stickyRetractCancelLeavesBlockBehind"));
        TABLE.put("LeavesDecayEvent", new Entry(Kind.SERVER_DRIVEN, BLOCKS + "leavesDecayCancelKeepsLeaves"));
        // --- 엔티티
        TABLE.put("EntitySpawnEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "projectileLaunchCancelKeepsSnowballAndResendsHand",
                E2E + "entitySpawnCancelKeepsArmorStandItemAndResendsHand", E2E + "entitySpawnCancelClearsFishingHook",
                STAGE3 + "projectileAndItemSpawnAreSubEventsOfEntitySpawn"));
        TABLE.put("EntityBreedEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "breedCancelKeepsParentsInLoveAndNoChild"));
        TABLE.put("EntityChangeBlockEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginApiEntityChangeBlockTest#fallingBlockStartCancelKeepsBlockAndAddsNoEntity",
                "plugin.PluginApiEntityChangeBlockTest#fallingBlockLandingCancelDiscardsWithoutPlacing", "plugin.PluginApiEntityChangeBlockTest#breakDoorReachesChangeBlockSubscriberAndCancels"));
        TABLE.put("EntityDamageEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "spawnDamageDeathEventsAndCancellation"));
        TABLE.put("EntityDeathEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "entityDeathEventCarriesDropsAndCancelKeepsMobAliveWithGear"));
        TABLE.put("EntityExplodeEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "entityExplodeCanEditListAndCancel"));
        TABLE.put("EntityTameEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "tameCancelKeepsWolfWild"));
        TABLE.put("EntityPotionEffectEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PotionEffectEventTest#mobAddChangeCancelAndOverride",
                "plugin.PotionEffectEventTest#mobRemoveClearAndCancelledClearKeepsEffect", "plugin.PotionEffectEventTest#playerAddCancelClearAndExpiration"));
        TABLE.put("EntityEffectTickEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PotionEffectEventTest#effectTickCancelKeepsHealth"));
        TABLE.put("EntityToggleSitEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "toggleSitCancelKeepsPoseAndLoadDoesNotFire"));
        TABLE.put("EntityTargetEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "targetEventFiresOnChangeOnlyAndCancelKeepsOldTarget"));
        TABLE.put("EntityRegainHealthEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "regainHealthCancelKeepsHealthAndAmountIsUsed"));
        TABLE.put("ExplosionPrimeEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "explosionPrimeCancelKeepsCreeperAndTntIsStillRemoved"));
        TABLE.put("CreeperPowerEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "creeperPowerAndIgniteCancelKeepState"));
        TABLE.put("CreeperIgniteEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "creeperPowerAndIgniteCancelKeepState"));
        TABLE.put("EnderDragonChangePhaseEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "dragonChangePhaseCancelKeepsPhaseAndPluginCanPickAnother"));
        TABLE.put("PigZombieAngerEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "pigZombieAngerCancelClearsTargetAndSetsTime"));
        TABLE.put("ProjectileHitEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "projectileHitCancelLetsSnowballFlyOn"));
        // --- 인벤토리
        TABLE.put("InventoryClickEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "inventoryClickCancelResendsWholeMenu"));
        TABLE.put("TradeSelectEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "tradeSelectCancelKeepsSelectionAndResendsWindow"));
        TABLE.put("AnvilDamagedEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginBlockMenuE2ETest#anvilDamageCancelKeepsBlockAndPluginCanChooseTheShape"));
        TABLE.put("InventoryOpenEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "inventoryOpenCancelOpensNothing"));
        TABLE.put("InventoryMoveItemEvent", new Entry(Kind.SERVER_DRIVEN, BLOCKS + "hopperMoveCanChangeItemAndCancel"));
        TABLE.put("BeaconEffectEvent", new Entry(Kind.SERVER_DRIVEN, "block.BeaconEffectsTest#beaconEffectEventCanChangeOrCancelPerEffect"));
        TABLE.put("SheepDyeWoolEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityGameEventsTest#sheepDyeChangesColorEventCanRecolorOrCancel"));
        TABLE.put("FurnaceBurnEvent", new Entry(Kind.SERVER_DRIVEN, "block.FurnaceBlockEntityTest#furnaceBurnCancelKeepsFuelAndFireOut"));
        TABLE.put("FurnaceSmeltEvent", new Entry(Kind.SERVER_DRIVEN, "block.FurnaceBlockEntityTest#furnaceSmeltCancelKeepsInputAndOutput"));
        // --- 플레이어
        TABLE.put("PlayerInteractEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "interactAirCancelResendsHand", E2E + "interactBlockCancelResendsHandAndBothBlocks",
                E2E + "leftClickBlockCancelResendsBlock"));
        TABLE.put("PlayerInteractEntityEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "interactEntityCancelResendsHandAndDoesNothing"));
        TABLE.put("PlayerDeathEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerVitalsTest#cancelledDeathRevivesWithoutAnyDeathEffects"));
        TABLE.put("PlayerDropItemEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "dropOneCancelReturnsToHeldSlotAndResendsInventory",
                E2E + "dropAllCancelReturnsWholeStackToHeldSlot", WORLD + "playerMoveDropAndPickupEventsCanCancel"));
        TABLE.put("PlayerItemHeldEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "itemHeldCancelResendsSelectedSlot"));
        TABLE.put("PlayerItemConsumeEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "consumeCancelKeepsFoodAndResendsHand"));
        TABLE.put("PlayerToggleFlightEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "toggleFlightCancelResendsAbilities"));
        TABLE.put("PlayerJumpEvent", new Entry(Kind.CLIENT_PREDICTED, "entity.PlayerMotionTest#playerJumpEventCarriesFromAndToAndCancelRevertsWithoutJumping", "entity.PlayerMotionTest#cancelledJumpRevertsToTheHandlersFromAndResetsTheMoveEventBase"));
        TABLE.put("PlayerVelocityEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerKnockbackShadowTest#velocityEventCancelKeepsTheMarkAndSendsNothingThenRetries",
                "entity.PlayerKnockbackShadowTest#cancelledVelocityEventOnMeleeNeitherSendsNorRevertsNorClearsTheMark"));
        TABLE.put("PlayerMoveEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "moveCancelTeleportsBackAndKeepsPosition", WORLD + "cancelledMoveOnCheckedPathCorrectsOnceBypassingTeleportEvent"));
        TABLE.put("PlayerToggleSneakEvent", new Entry(Kind.CLIENT_INPUT, E2E + "toggleSneakAndSprintCancelKeepServerState"));
        TABLE.put("PlayerToggleSprintEvent", new Entry(Kind.CLIENT_INPUT, E2E + "toggleSneakAndSprintCancelKeepServerState"));
        TABLE.put("PlayerSwapHandItemsEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "swapHandsCancelLeavesBothHandsAlone"));
        TABLE.put("PlayerPickupItemEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "playerMoveDropAndPickupEventsCanCancel"));
        TABLE.put("VehicleDamageEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "vehicleDamageAndDestroyEventsCancelAndCarryDamage"));
        TABLE.put("VehicleDestroyEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "vehicleDamageAndDestroyEventsCancelAndCarryDamage"));
        TABLE.put("PlayerItemFrameChangeEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "itemFrameChangeEventCancelsAndReplacesItem"));
        TABLE.put("PlayerFoodLevelChangeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerVitalsTest#foodLevelChangeEventCoversEatingAndStarvation"));
        TABLE.put("HangingBreakEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "hangingBreakEventCancelKeepsFrameAndCarriesRemover"));
        TABLE.put("PlayerAttemptPickupItemEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "pickupEventsFollowPaperOrderAndCancelStopsPickup"));
        TABLE.put("EntityPickupItemEvent", new Entry(Kind.SERVER_DRIVEN, WORLD + "pickupEventsFollowPaperOrderAndCancelStopsPickup"));
        TABLE.put("PlayerTeleportEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "teleportCancelSendsThePlayerBackToWhereItIs"));
        TABLE.put("PlayerGameModeChangeEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "gameModeChangeCancelKeepsMode"));
        TABLE.put("PlayerSetSpawnEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "spawnChangeCancelKeepsRespawnPoint"));
        TABLE.put("PlayerSpawnChangeEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "spawnChangeEventCancelKeepsRespawnPoint"));
        TABLE.put("PlayerTeleportEndGatewayEvent", new Entry(Kind.SERVER_DRIVEN, "world.EndGatewayWorldTravelTest#playerGatewayEventCanRedirectOrCancelTheArrival"));
        TABLE.put("GenericGameEvent", new Entry(Kind.SERVER_DRIVEN, "world.gameevent.GenericGameEventHookTest#handlerCanShrinkTheRadiusOrCancelTheEvent"));
        TABLE.put("PlayerLaunchProjectileEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginApiStage3Test#launchEventCanCancelOrKeepTheItem"));
        TABLE.put("EntityInteractEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PressurePlateInteractEventTest#cancelledEntityDoesNotPressThePlate"));
        TABLE.put("InventoryPickupItemEvent", new Entry(Kind.SERVER_DRIVEN, "world.PickupItemEventTest#cancelLeavesTheItemOnTheGround"));
        TABLE.put("HangingPlaceEvent", new Entry(Kind.SERVER_DRIVEN, "block.HangingPlaceEventTest#cancelKeepsTheFrameOutOfTheWorldAndTheItem"));
        TABLE.put("PlayerBucketFillEvent", new Entry(Kind.SERVER_DRIVEN, "block.BucketEventTest#fillCancelKeepsWaterAndCanChangeTheFilledItem"));
        TABLE.put("PlayerBucketEmptyEvent", new Entry(Kind.SERVER_DRIVEN, "block.BucketEventTest#emptyCancelKeepsWorldAndBucket"));
        TABLE.put("PlayerItemDamageEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ItemDamageEventTest#cancelKeepsTheToolAndHandlerCanChangeDamage"));
        TABLE.put("PlayerTakeLecternBookEvent", new Entry(Kind.SERVER_DRIVEN, "menu.LecternTakeBookEventTest#cancelKeepsTheBookOnTheLectern"));
        TABLE.put("PlayerLecternPageChangeEvent", new Entry(Kind.SERVER_DRIVEN, "menu.LecternPageEventTest#cancelKeepsThePage"));
        TABLE.put("EntityToggleGlideEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ToggleGlideSwimEventTest#cancelledGlideStaysOff"));
        TABLE.put("EntityToggleSwimEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ToggleGlideSwimEventTest#cancelledSwimStaysOff"));
        TABLE.put("EntityDamageItemEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ItemDamageEventTest#entityDamageItemCancelAndChange"));
        TABLE.put("FireworkExplodeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.FireworkExplodeEventTest#cancelKeepsTheRocketFlying"));
        TABLE.put("PlayerTradeEvent", new Entry(Kind.SERVER_DRIVEN, "menu.MerchantTradeEventTest#cancelKeepsPaymentAndDropsResult"));
        TABLE.put("PlayerPurchaseEvent", new Entry(Kind.SERVER_DRIVEN, "menu.MerchantTradeEventTest#cancelKeepsPaymentAndDropsResult"));
        TABLE.put("PlayerInsertLecternBookEvent", new Entry(Kind.SERVER_DRIVEN, "block.LecternInsertBookEventTest#cancelLeavesLecternEmptyAndHandUntouched"));
        TABLE.put("EntityResurrectEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ResurrectEventTest#handlerCanReviveWithoutATotemOrBlockTheTotem"));
        TABLE.put("PlayerShearEntityEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ShearEventTest#cancelKeepsTheWoolAndTheShears"));
        TABLE.put("PlayerElytraBoostEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginApiStage3Test#elytraBoostEventCanCancelOrKeepTheItem"));
        TABLE.put("PlayerArmSwingEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginApiStage2Test#armSwingEventCanCancelTheSwing"));
        TABLE.put("PlayerStatisticIncrementEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerVitalsTest#statisticIncrementEventCanCancelTheIncrease"));
        TABLE.put("PlayerChangeBeaconEffectEvent", new Entry(Kind.SERVER_DRIVEN, "menu.LecternBeaconMenuTest#beaconEffectEventCanCancelOrReplaceTheEffects"));
        TABLE.put("PlayerBedFailEnterEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerSleepingTest#bedFailEnterEventCanCancelOrBlowTheBedUp"));
        TABLE.put("WitchConsumePotionEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityGameEventsTest#witchConsumePotionEventCanReplaceOrCancelTheEffects"));
        TABLE.put("TurtleStartDiggingEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityGameEventsTest#turtleDiggingAndLayEggEventsCanCancelOrResize"));
        TABLE.put("TurtleLayEggEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityGameEventsTest#turtleDiggingAndLayEggEventsCanCancelOrResize"));
        TABLE.put("EntityCombustEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PaperCombustAndNonLivingDamageTest#fireBlockIsByBlockAndCancelUndoesTheTick"));
        TABLE.put("PlayerAttackEntityCooldownResetEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PaperDamageSourceTest#cooldownResetEventCancelKeepsTheCooldown"));
        TABLE.put("PlayerDeepSleepEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerSleepingTest#deepSleepCancelKeepsTheCounterFromReachingOneHundred"));
        TABLE.put("BlockDamageEvent", new Entry(Kind.SERVER_DRIVEN, "block.BlockBreakingEventTest#damageEventCanCancelOrForceInstaBreakAndAbortIsReported"));
        TABLE.put("BlockDispenseEvent", new Entry(Kind.SERVER_DRIVEN, "block.DispenserEventTest#blockDispenseEventCanCancelOrChangeItemAndVelocity"));
        TABLE.put("BlockDropItemEvent", new Entry(Kind.SERVER_DRIVEN, "block.BlockBreakDropControlTest#cancelledDropEventSpawnsNothingAndZeroExpPopsNothing"));
        TABLE.put("BlockPreDispenseEvent", new Entry(Kind.SERVER_DRIVEN, "block.DispenserEventTest#preDispenseCancelKeepsStackAndFailedDispenseCanSilenceEffect"));
        TABLE.put("EntityKnockbackEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "explosionKnockbackEventChangesOrCancelsThePush"));
        TABLE.put("ItemDespawnEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ItemEntityEventsTest#despawnEventCancelResetsAgeAndMergeEventCancelKeepsBothStacks"));
        TABLE.put("ItemMergeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ItemEntityEventsTest#despawnEventCancelResetsAgeAndMergeEventCancelKeepsBothStacks"));
        TABLE.put("EntityTransformEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ItemEntityEventsTest#transformEventCancelKeepsTheOldMobAndReasonFollowsTheCause"));
        TABLE.put("EntityShootBowEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ShootBowEventTest#shootBowEventCanCancelTheArrowButTheAmmoStaysSpent"));
        TABLE.put("TargetHitEvent", new Entry(Kind.SERVER_DRIVEN, "entity.TargetHitEventTest#eventSeesPowerAndCancelOrChangeIsApplied"));
        TABLE.put("BellRingEvent", new Entry(Kind.SERVER_DRIVEN, "block.BellRingEventTest#cancelledRingMakesNoSoundAndReportsFalse"));
        TABLE.put("BellRevealRaiderEvent", new Entry(Kind.SERVER_DRIVEN, "block.BellRingEventTest#cancelledRingMakesNoSoundAndReportsFalse"));
        TABLE.put("BlockDispenseArmorEvent", new Entry(Kind.SERVER_DRIVEN, "block.DispenserEventTest#dispenseArmorEventCancelDropsItemAndChangedItemKeepsStack"));
        TABLE.put("BlockFertilizeEvent", new Entry(Kind.SERVER_DRIVEN, "block.DispenserEventTest#dispenserBoneMealGrowsThroughCaptureAndFertilizeEventCanCancel"));
        TABLE.put("SpongeAbsorbEvent", new Entry(Kind.SERVER_DRIVEN, "block.SpongeAbsorbCancelTest#cancelledAbsorbKeepsWaterAndDrySponge"));
        TABLE.put("PlayerShearBlockEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "shearingAPumpkinCanBeCancelledOrDropSomethingElse"));
        TABLE.put("BlockReceiveGameEvent", new Entry(Kind.SERVER_DRIVEN, "world.gameevent.SculkSensorVibrationTest#blockReceiveGameEventCancelLeavesSensorQuiet"));
        TABLE.put("SculkBloomEvent", new Entry(Kind.SERVER_DRIVEN, "block.types.SculkSpreaderTest#sculkBloomEventCanRechargeOrCancelNewCursors"));
        TABLE.put("BlockDispenseLootEvent", new Entry(Kind.SERVER_DRIVEN, "block.entity.VaultBlockEntityTest#cancelledLootAndDisplayEventsKeepTheVaultAsItIs"));
        TABLE.put("VaultDisplayItemEvent", new Entry(Kind.SERVER_DRIVEN, "block.entity.VaultBlockEntityTest#cancelledLootAndDisplayEventsKeepTheVaultAsItIs"));
        TABLE.put("BlockShearEntityEvent", new Entry(Kind.SERVER_DRIVEN, "entity.ShearEventTest#dispenserShearAsksWithTheDropsAndCancelSkipsTheSheep"));
        TABLE.put("FluidLevelChangeEvent", new Entry(Kind.SERVER_DRIVEN, "block.FluidLevelChangeEventTest#cancelKeepsTheWaterAndTheAnswerReplacesIt"));
        TABLE.put("TntPrimeEvent", new Entry(Kind.SERVER_DRIVEN, "block.TntPrimeCancelTest#cancelledPrimeKeepsTheTntBlock"));
        TABLE.put("StructureGrowEvent", new Entry(Kind.SERVER_DRIVEN, "world.PluginFeaturePlacementTest#gatedPlacementCanCancelDropCellsOrChangeStates"));
        TABLE.put("SignChangeEvent", new Entry(Kind.SERVER_DRIVEN, "block.SignChangeEventTest#cancelKeepsTextAndChangedLinesAreApplied"));
        TABLE.put("EntityCompostItemEvent", new Entry(Kind.SERVER_DRIVEN, "block.ComposterEventTest#compostEventsCanCancelOrChangeTheLevelRaise"));
        TABLE.put("PlayerBedEnterEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerSleepingTest#bedEnterCancelLeavesPlayerAwakeAndBedFree"));
        TABLE.put("PlayerPickupExperienceEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "pickupExperienceCancelKeepsOrbAndCooldown"));
        TABLE.put("PlayerItemMendEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "mendEventAdjustsOrCancelsRepair"));
        TABLE.put("PlayerStartSpectatingEntityEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "spectateEventsCancelKeepCamera"));
        TABLE.put("PlayerStopSpectatingEntityEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "spectateEventsCancelKeepCamera"));
        TABLE.put("PlayerKickEvent", new Entry(Kind.SERVER_DRIVEN, STAGE3 + "kickEventChangesReasonOrCancels"));
        TABLE.put("AsyncChatEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "chatCancelBroadcastsNothing"));
        TABLE.put("AsyncPlayerSendSuggestionsEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "sendSuggestionsCancelSendsNoResponse"));
        TABLE.put("PlayerCommandPreprocessEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "commandPreprocessCancelRunsNothing"));
        // --- 3단계 셋째 묶음(블록 형성·탈것·양조·마법 부여·포털·책·낚시) — 모두 서버가 시작하거나 서버 답을 기다리는 변화
        TABLE.put("BlockCauldronLevelChangeEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "cauldronLevelChangeCancelKeepsLevel"));
        TABLE.put("BlockMoistureChangeEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "farmlandMoistureChangeCancelKeepsMoisture"));
        TABLE.put("BlockFadeEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "coralBlockFadeCancelKeepsLiveCoral"));
        TABLE.put("BlockFormEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "lavaMeetingWaterFormsObsidianUnlessCancelled", FORM + "mushroomSpreadEventHasSourceAndCancelBlocksIt"));
        TABLE.put("BrewEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "brewingFuelAndBrewEventsCanBeCancelledOrTuned"));
        TABLE.put("BrewingStandFuelEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "brewingFuelCancelKeepsBlazePowderAndFuel"));
        TABLE.put("PrepareItemEnchantEvent", new Entry(Kind.SERVER_DRIVEN, ENCHANT + "prepareEnchantCancelOffersNothing"));
        TABLE.put("EnchantItemEvent", new Entry(Kind.SERVER_DRIVEN, ENCHANT + "enchantItemCancelKeepsItemLapisLevelsAndSeed"));
        TABLE.put("EntityUnleashEvent", new Entry(Kind.SERVER_DRIVEN, "entity.LeashEventTest#cancelledUnleashKeepsTheLeash"));
        TABLE.put("PlayerLeashEntityEvent", new Entry(Kind.SERVER_DRIVEN, "entity.LeashEventTest#cancelledLeashKeepsTheLead"));
        TABLE.put("PlayerExhaustionEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerRaidEventHooksTest#exhaustionTellsTheReasonAndUsesWhatTheEventSays"));
        TABLE.put("PlayerRecipeDiscoverEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerRaidEventHooksTest#refusedRecipeIsNotLearnedAndKnownOnesAreNotAsked"));
        TABLE.put("PlayerRecipeBookClickEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "recipeBookClickAndSettingsReachPlugins"));
        TABLE.put("PlayerHarvestBlockEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "harvestAndBucketCancelResend"));
        TABLE.put("PlayerBucketEntityEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "harvestAndBucketCancelResend"));
        TABLE.put("RaidTriggerEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PlayerRaidEventHooksTest#raidTriggerCancelTakesTheOmenAndStartsNothing"));
        TABLE.put("PotionSplashEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#cancelledSplashShowsNothingButThePotionIsGone"));
        TABLE.put("WaterBottleSplashEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#cancelledSplashShowsNothingButThePotionIsGone"));
        TABLE.put("LingeringPotionSplashEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#cancelledSplashShowsNothingButThePotionIsGone"));
        TABLE.put("AreaEffectCloudApplyEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#cloudAppliesOnlyToWhatTheEventLeaves"));
        TABLE.put("ProjectileCollideEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginApiStage3Test#cancelledCollideCancelsTheHit"));
        TABLE.put("SpawnerSpawnEvent", new Entry(Kind.SERVER_DRIVEN, "block.SpawnerBlockEntityTest#spawnerSpawnCancelCountsAsSpawned"));
        TABLE.put("TrialSpawnerSpawnEvent", new Entry(Kind.SERVER_DRIVEN, "block.entity.TrialSpawnerBlockEntityTest#spawnCancelKeepsTheMobOut"));
        TABLE.put("EntityZapEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#lightningTurnsPigsAndVillagersUnlessTheEventRefuses"));
        TABLE.put("VillagerCareerChangeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#villagerKeepsTheJobWhenTheEventRefuses"));
        TABLE.put("EntityEnterLoveModeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#loveModeUsesTheEventsTicks"));
        TABLE.put("EntitySpellCastEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#spellIsNotCastWhenTheEventRefuses"));
        TABLE.put("BatToggleSleepEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#batStaysAsleepWhenTheEventRefuses"));
        TABLE.put("PiglinBarterEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#horseStriderAndBarterCanBeRefused"));
        TABLE.put("HorseJumpEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#horseStriderAndBarterCanBeRefused"));
        TABLE.put("StriderTemperatureChangeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#horseStriderAndBarterCanBeRefused"));
        TABLE.put("WitchReadyPotionEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#witchDrinksWhatTheEventSays"));
        TABLE.put("EntityFertilizeEggEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#cancelledFertilizeEndsLoveAndLaysNoEgg"));
        TABLE.put("ArrowBodyCountChangeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PotionMobEventHooksTest#arrowCountChangesGoThroughTheEvent"));
        TABLE.put("WhitelistStateUpdateEvent", new Entry(Kind.SERVER_DRIVEN, "net.PreLoginEventsTest#whitelistChangesAreAnnouncedAndCanBeRefused"));
        TABLE.put("EntityPushedByAttackEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#attackPushesCanBeRefused"));
        TABLE.put("WitchThrowPotionEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#witchThrowsTheChosenPotionOrNothing"));
        TABLE.put("EntityDyeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#collarColorCanBeChangedOrRefused"));
        TABLE.put("WardenAngerChangeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#wardenAngerCanBeChangedOrRefused"));
        TABLE.put("PufferFishStateChangeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#refusedPuffIsAskedAgainNextTick"));
        TABLE.put("ShulkerDuplicateEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#shulkerDuplicateCanBeRefused"));
        TABLE.put("TameableDeathMessageEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#petDeathMessageGoesToTheOwnerAsTheEventSays"));
        TABLE.put("ElderGuardianAppearanceEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#elderGuardianStillTiresThePlayerWhenItsFaceIsHidden"));
        TABLE.put("EntityLoadCrossbowEvent", new Entry(Kind.CLIENT_PREDICTED, "entity.CombatEventHooksTest#crossbowLoadingCanBeRefusedOrFree"));
        TABLE.put("EntityEnterBlockEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#refusedBeeStaysOutsideFor400Ticks"));
        TABLE.put("TurtleGoHomeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#turtleGoesHomeOnlyWhenAllowed"));
        TABLE.put("EnderDragonFireballHitEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#dragonFireballLeavesNoCloudWhenRefused"));
        TABLE.put("EnderDragonFlameEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#dragonFlameAndFireballCanBeRefused"));
        TABLE.put("EnderDragonShootFireballEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#dragonFlameAndFireballCanBeRefused"));
        TABLE.put("PlayerNameEntityEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#nameTagUsesTheEventsNameAndTarget"));
        TABLE.put("PlayerShieldDisableEvent", new Entry(Kind.SERVER_DRIVEN, "entity.CombatEventHooksTest#shieldDisableTimeCanBeChangedOrRefused"));
        TABLE.put("PlayerNaturallySpawnCreaturesEvent", new Entry(Kind.SERVER_DRIVEN, "world.NaturalSpawnRadiusTest#onlyChangedPlayersLoseSpawns"));
        TABLE.put("EndermanAttackPlayerEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#endermanStareCanBeForcedOrRefused"));
        TABLE.put("EndermanEscapeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#endermanEscapeCancelKeepsItInPlace"));
        TABLE.put("EntityJumpEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#cancelledJumpStaysOnTheGround"));
        TABLE.put("EntityPathfindEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#pathTargetsCanBeRefusedAndTheBorderStopsPaths"));
        TABLE.put("ExperienceOrbMergeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#cancelledOrbMergeKeepsBoth"));
        TABLE.put("SkeletonHorseTrapEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#cancelledSkeletonTrapStaysATrap"));
        TABLE.put("SlimeWanderEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#slimeWanderAndTurnCanBeStopped"));
        TABLE.put("SlimeSwimEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#slimeSwimCancelStopsTheFloatGoal"));
        TABLE.put("SlimeTargetLivingEntityEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#slimeTargetCancelStopsTheChase"));
        TABLE.put("SlimeChangeDirectionEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#slimeWanderAndTurnCanBeStopped"));
        TABLE.put("SlimeSplitEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#slimeSplitCountAndCancel"));
        TABLE.put("EntityInsideBlockEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#cancelledInsideBlockLeavesThePlateUp"));
        TABLE.put("EntityDropItemEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#cancelledDropLeavesNoItem"));
        TABLE.put("SheepRegrowWoolEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#cancelledRegrowKeepsTheSheepSheared"));
        TABLE.put("VehicleEntityCollisionEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#cancelledVehicleCollisionDoesNotPushOrPickUp"));
        TABLE.put("PlayerAdvancementCriterionGrantEvent", new Entry(Kind.SERVER_DRIVEN, "advancement.AdvancementTriggersTest#refusedCriterionIsRolledBack"));
        TABLE.put("PlayerReadyArrowEvent", new Entry(Kind.SERVER_DRIVEN, "entity.MobEventHooksTest#refusedRocketIsNotLoaded"));
        TABLE.put("PlayerFlowerPotManipulateEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "flowerPotAndSignCancelKeepThemAsTheyWere"));
        TABLE.put("PlayerOpenSignEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "flowerPotAndSignCancelKeepThemAsTheyWere"));
        TABLE.put("PlayerPickItemEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "pickItemCancelAndRedirect"));
        TABLE.put("PrePlayerAttackEntityEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "preAttackCancelLeavesTheTargetUnhurt"));
        TABLE.put("EntityPortalEnterEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PortalCancelTest#enterAndReadyCanBeCancelledAndTheExitRedirected"));
        TABLE.put("EntityPortalReadyEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PortalCancelTest#enterAndReadyCanBeCancelledAndTheExitRedirected"));
        TABLE.put("PlayerInteractAtEntityEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "interactAtAndArmorStandCancelLeaveTheStandAlone"));
        TABLE.put("PlayerArmorStandManipulateEvent", new Entry(Kind.CLIENT_PREDICTED, E2E + "interactAtAndArmorStandCancelLeaveTheStandAlone"));
        TABLE.put("PlayerTrackEntityEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "cancelledTrackHidesTheEntity"));
        TABLE.put("EntityAirChangeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityEventHooksTest#airChangeCanBeCancelledOrChanged"));
        TABLE.put("PlayerPickupArrowEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityEventHooksTest#cancelledArrowPickupLeavesTheArrow"));
        TABLE.put("VillagerAcquireTradeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityEventHooksTest#cancelledTradeIsNotAddedButStillCounts"));
        TABLE.put("VillagerReplenishTradeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityEventHooksTest#cancelledReplenishKeepsTheUses"));
        TABLE.put("PreCreatureSpawnEvent", new Entry(Kind.SERVER_DRIVEN, "entity.NaturalSpawnerTest#preCreatureSpawnCancelStopsThatType"));
        TABLE.put("PreSpawnerSpawnEvent", new Entry(Kind.SERVER_DRIVEN, "block.SpawnerBlockEntityTest#preSpawnCancelCountsAsSpawned"));
        TABLE.put("PhantomPreSpawnEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PhantomSpawnerTest#preSpawnEventCanSkipOrAbort"));
        TABLE.put("EntityMoveEvent", new Entry(Kind.SERVER_DRIVEN, "entity.EntityEventHooksTest#cancelledMovePutsTheMobBack"));
        TABLE.put("EntityMountEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "entityMountAndDismountCancelKeepRidingState"));
        TABLE.put("EntityDismountEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "entityMountAndDismountCancelKeepRidingState"));
        TABLE.put("VehicleEnterEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "vehicleAndMountEventsFireInOrderAndCancelStopsRiding"));
        TABLE.put("VehicleExitEvent", new Entry(Kind.SERVER_DRIVEN, FORM + "vehicleAndMountEventsFireInOrderAndCancelStopsRiding"));
        TABLE.put("EntityPortalEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PortalCancelTest#entityPortalCancelStopsTheTravel"));
        TABLE.put("EntityTeleportEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.EntityTeleportApiTest#cancelKeepsEntityWhereItIs",
                "entity.EntityPortalChangeDimensionEventsTest#cancelKeepsThePigInThePortal"));
        TABLE.put("EntityPortalExitEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.EntityTeleportApiTest#cancelledPortalExitKeepsTheDestinationAndStillMoves"));
        TABLE.put("PlayerPortalEvent", new Entry(Kind.SERVER_DRIVEN, "net.DimensionChangeTest#playerPortalCancelKeepsPlayerInOverworld"));
        TABLE.put("WeatherChangeEvent", new Entry(Kind.SERVER_DRIVEN, "world.WorldClockEventsTest#naturalRainChangeAsksFirstAndCancelKeepsTheValue"));
        TABLE.put("ThunderChangeEvent", new Entry(Kind.SERVER_DRIVEN, "world.WorldClockEventsTest#pluginApiUsesPluginCauseAndCancelKeepsOnlyThatValue"));
        TABLE.put("TimeSkipEvent", new Entry(Kind.SERVER_DRIVEN, "world.WorldClockEventsTest#nightSkipAsksTimeSkipBeforeMovingAndCancelAlsoKeepsSleepersInBed"));
        TABLE.put("LightningStrikeEvent", new Entry(Kind.SERVER_DRIVEN, "entity.LightningStrikeEventTest#strikeAsksWithTheCauseAndCancelKeepsTheBoltOut"));
        TABLE.put("PortalCreateEvent", new Entry(Kind.SERVER_DRIVEN, "entity.PortalCancelTest#portalCreateCancelLeavesTheFrameEmpty"));
        TABLE.put("WorldUnloadEvent", new Entry(Kind.SERVER_DRIVEN, "world.MultiWorldTest#unloadEventCancelKeepsWorldLoaded"));
        TABLE.put("PlayerEditBookEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "editBookCancelLeavesBookAlone"));
        TABLE.put("PlayerFishEvent", new Entry(Kind.SERVER_DRIVEN, E2E + "fishCastCancelThrowsNoHookAndLeavesRodAlone"));
        // --- 접속 단계(핸드셰이크): 취소하면 로그인 끊기 패킷만 나가고 서버 상태는 만들어지지 않는다
        TABLE.put("PlayerHandshakeEvent", new Entry(Kind.SERVER_DRIVEN, "net.LoginPhaseEventsTest#cancelledHandshakeDisconnectsBeforeLogin"));
        // --- 전리품: 굴린 뒤·쪼개기 전에 불리고 취소하면 컨테이너를 건드리지 않는다(호환 계층 LootGenerateEventTest 가 Bukkit 쪽을 증명)
        TABLE.put("LootGenerateEvent", new Entry(Kind.SERVER_DRIVEN, "loot.LootGenerateReviewTest#cancelLeavesTheContainerUntouched"));
        // 다시 채우기: 털 수 없으면 취소된 채로 시작, 취소하면 채우지 않고 표·기록 그대로(호환 계층 EventBridgeTest 가 Bukkit 쪽)
        TABLE.put("LootableReplenishEvent", new Entry(Kind.SERVER_DRIVEN, "loot.LootableReplenishTest#cancelledReplenishLeavesContainerUntouched"));
        // --- 월드 경계(서버 설정자에서 불린다): 취소하면 크기·중심이 그대로, 처리기가 고친 값이 쓰인다
        TABLE.put("WorldBorderCenterChangeEvent", new Entry(Kind.SERVER_DRIVEN, "world.WorldBorderEventsTest#centerChangeCanBeCancelledAndChanged"));
        TABLE.put("WorldBorderBoundsChangeEvent", new Entry(Kind.SERVER_DRIVEN, "world.WorldBorderEventsTest#boundsChangeCanBeCancelledAndChanged"));
        // --- 구조물: 찾기를 취소하면 못 찾은 것, 시작점을 취소하면 그 구조물이 생기지 않는다
        TABLE.put("StructuresLocateEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.StructureEventsTest#locateEventCanCancelAnswerAndChangeTheSearch"));
        TABLE.put("StructureStartEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.StructureEventsTest#cancelledStartNeverExistsAndStaysRefused"));
        // --- 서버
        TABLE.put("FunctionExecuteEvent", new Entry(Kind.SERVER_DRIVEN, "command.exec.FunctionHookTest#cancellingExecuteSkipsWholeFunctionBodyOnly"));
        TABLE.put("GameRuleChangeEvent", new Entry(Kind.SERVER_DRIVEN, "command.builtin.GameRuleEventTest#cancelledGameruleKeepsValueAndStillSucceeds"));
        TABLE.put("FunctionCommandEvent", new Entry(Kind.SERVER_DRIVEN, "command.exec.FunctionHookTest#commandEventSeesEachLineAndCanCancelOne"));
        TABLE.put("ServerListPingEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginApiStage3Test#serverListPingSeesHandshakeAndEditsSampleAndCancels"));
        TABLE.put("ServerCommandEvent", new Entry(Kind.SERVER_DRIVEN, "plugin.PluginSystemTest#eventBusOrdersByPriorityAndHonorsCancellation"));
        TABLE.put("AsyncTabCompleteEvent", new Entry(Kind.SERVER_DRIVEN, "net.TabCompleteEventTest#handledCancelledAndFallbackFollowPaper"));
        TABLE.put("AsyncPlayerSendSuggestionsEvent", new Entry(Kind.SERVER_DRIVEN, "net.TabCompleteEventTest#sendSuggestionsCancelStopsTheResponse"));
        TABLE.put("RemoteServerCommandEvent", new Entry(Kind.SERVER_DRIVEN, "remote.RconCoreTest#remoteServerCommandEventCanRewriteOrCancel"));
    }

    /** API 모듈에서 Cancellable 을 직접 구현한 이벤트 클래스(하위 클래스는 부모 항목을 따른다). */
    static List<Class<?>> cancellableEvents() throws Exception {
        URI loc = Cancellable.class.getProtectionDomain().getCodeSource().getLocation().toURI();
        File base = new File(loc);
        List<String> names = new ArrayList<>();
        if (base.isDirectory()) {
            Path root = base.toPath();
            try (var walk = Files.walk(root)) {
                walk.filter(f -> f.toString().endsWith(".class")).forEach(f -> names.add(root.relativize(f).toString().replace(File.separatorChar, '.').replaceAll("\\.class$", "")));
            }
        } else {
            try (JarFile jar = new JarFile(base)) {
                jar.stream().filter(e -> e.getName().endsWith(".class"))
                        .forEach(e -> names.add(e.getName().replace('/', '.').replaceAll("\\.class$", "")));
            }
        }
        List<Class<?>> out = new ArrayList<>();
        for (String n : names) {
            if (!n.startsWith("org.domi.furnace.api.event.") || n.contains("$")) continue;
            Class<?> c = Class.forName(n, false, Cancellable.class.getClassLoader());
            if (!c.isInterface() && Arrays.asList(c.getInterfaces()).contains(Cancellable.class)) out.add(c);
        }
        return out;
    }

    @Test
    void everyCancellableEventHasAKindAndNoStaleEntryRemains() throws Exception {
        var found = new TreeSet<String>();
        for (Class<?> c : cancellableEvents()) found.add(c.getSimpleName());
        assertFalse(found.isEmpty(), "이벤트 클래스를 찾지 못했다");
        var missing = new TreeSet<>(found);
        missing.removeAll(TABLE.keySet());
        assertTrue(missing.isEmpty(), "취소할 수 있는 이벤트가 이 표에 없다 — 종류(Kind)와 시험을 정하고 docs/api/event-cancel-contract.md 에도 올릴 것: " + missing);
        var stale = new TreeSet<>(TABLE.keySet());
        stale.removeAll(found);
        assertTrue(stale.isEmpty(), "표에는 있는데 더는 취소할 수 없는(또는 없는) 이벤트: " + stale);
    }

    @Test
    void everyEntryNamesRealTests() throws Exception {
        for (var e : TABLE.entrySet()) {
            assertTrue(e.getValue().tests().length > 0, e.getKey() + " 에 증명 시험이 없다");
            for (String ref : e.getValue().tests()) {
                String[] parts = ref.split("#");
                Class<?> cls = Class.forName("org.domi.furnace.server." + parts[0]);
                var m = Arrays.stream(cls.getDeclaredMethods()).filter(x -> x.getName().equals(parts[1])).findFirst();
                assertTrue(m.isPresent(), e.getKey() + ": 시험 메서드가 없다 " + ref);
                assertTrue(m.get().isAnnotationPresent(Test.class), e.getKey() + ": @Test 가 아니다 " + ref);
            }
        }
    }

    @Test
    void contractDocListsEveryEventWithItsKind() throws Exception {
        Path doc = Path.of("..", "docs", "api", "event-cancel-contract.md");
        assertTrue(Files.exists(doc), "계약 문서가 없다: " + doc.toAbsolutePath());
        String text = Files.readString(doc, StandardCharsets.UTF_8);
        for (var e : TABLE.entrySet()) {
            String row = Arrays.stream(text.split("\n")).filter(l -> l.startsWith("|") && l.contains("`" + e.getKey() + "`")).findFirst().orElse(null);
            assertNotNull(row, "계약 문서 표에 " + e.getKey() + " 행이 없다");
            assertTrue(row.contains(e.getValue().kind().name()), "계약 문서의 " + e.getKey() + " 종류가 " + e.getValue().kind() + " 가 아니다: " + row);
        }
    }

    @Test
    void windowSlotAndInventoryIndexAreInverse() {
        for (int i = 0; i <= 40; i++) assertEquals(i, PlayerInventory.inventoryIndex(PlayerInventory.windowSlot(i)), "Inventory 번호 " + i);
        for (int w = 0; w <= 4; w++) assertEquals(-1, PlayerInventory.inventoryIndex(w), "제작 칸에는 Inventory 번호가 없다");
        assertEquals(0, PlayerInventory.inventoryIndex(36));
        assertEquals(40, PlayerInventory.inventoryIndex(45));
        assertEquals(39, PlayerInventory.inventoryIndex(5), "머리");
    }
}
