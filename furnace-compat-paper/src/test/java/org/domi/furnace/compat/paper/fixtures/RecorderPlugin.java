package org.domi.furnace.compat.paper.fixtures;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerChannelEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerLevelChangeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** 지원하는 모든 이벤트를 받아 기록하는 Bukkit 스타일 플러그인(시험용). 동작은 ACTIONS 로 바꾼다. */
public final class RecorderPlugin extends JavaPlugin implements Listener {

    public static final List<String> LOG = new CopyOnWriteArrayList<>();
    public static final List<Event> SEEN = new Seen();
    /** 이벤트 클래스 단순 이름 → 처리기가 하는 일. */
    public static final Map<String, Consumer<Event>> ACTIONS = new ConcurrentHashMap<>();

    /**
     * 본 이벤트 목록: 여러 region 이 함께 적고, 훑기는 그 순간의 사본으로 한다. CopyOnWriteArrayList 는 적을 때마다 통째로 베껴서, 숲이 빽빽한 새 월드(한 틱에 이웃 갱신 이벤트
     * 수만 개)에서는 한 틱이 십수 초 걸려 시험이 시간 제한을 넘겼다.
     */
    private static final class Seen extends java.util.AbstractList<Event> {
        private final List<Event> list = new java.util.ArrayList<>();

        private synchronized List<Event> copy() { return new java.util.ArrayList<>(list); }

        @Override public synchronized boolean add(Event e) { return list.add(e); }

        @Override public synchronized Event get(int i) { return list.get(i); }

        @Override public synchronized int size() { return list.size(); }

        @Override public synchronized void clear() { list.clear(); }

        @Override public synchronized boolean contains(Object o) { return list.contains(o); }

        @Override public java.util.Iterator<Event> iterator() { return copy().iterator(); }

        @Override public java.util.Spliterator<Event> spliterator() { return copy().spliterator(); }
    }

    public static void reset() {
        LOG.clear();
        SEEN.clear();
        ACTIONS.clear();
    }

    @Override
    public void onLoad() { LOG.add("recorder:load"); }

    @Override
    public void onEnable() {
        LOG.add("recorder:enable");
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public void onDisable() { LOG.add("recorder:disable"); }

    private void rec(Event e) {
        SEEN.add(e);
        Consumer<Event> a = ACTIONS.get(e.getClass().getSimpleName());
        if (a != null) a.accept(e);
    }

    @EventHandler public void on(PlayerJoinEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.world.WorldGameRuleChangeEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.world.border.WorldBorderCenterChangeEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.world.border.WorldBorderBoundsChangeEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.world.border.WorldBorderBoundsChangeFinishEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerInteractEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerItemHeldEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockPhysicsEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockFromToEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockBurnEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockIgniteEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockRedstoneEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.LeavesDecayEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.block.BlockLockCheckEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.FurnaceBurnEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockCookEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BlockExpEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.SpongeAbsorbEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.block.BlockBreakProgressUpdateEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BlockDispenseLootEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.VaultDisplayItemEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BlockShearEntityEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.FluidLevelChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.inventory.HopperInventorySearchEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.TNTPrimeEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.block.TNTPrimeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.inventory.PrepareGrindstoneEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.inventory.PrepareSmithingEvent e) { rec(e); }
    /** 모루·숫돌·대장장이 결과도 이 형이라 그 밖의 것만 적는다. */
    @EventHandler public void on(com.destroystokyo.paper.event.inventory.PrepareResultEvent e) {
        if (e.getClass() == com.destroystokyo.paper.event.inventory.PrepareResultEvent.class) rec(e);
    }
    @EventHandler public void on(org.bukkit.event.block.BlockReceiveGameEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.SculkBloomEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.block.PlayerShearBlockEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BlockCanBuildEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockPlaceEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockGrowEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockFadeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.MoistureChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.CauldronLevelChangeEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.block.BlockDestroyEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockExplodeEvent e) { rec(e); }

    // 보호 이벤트(T-040a)
    @EventHandler public void on(org.bukkit.event.entity.EntityExplodeEvent e) { rec(e); }

    // 명령 트리·자동완성
    @EventHandler public void on(org.bukkit.event.player.PlayerCommandSendEvent e) { rec(e); }

    @EventHandler public void on(com.destroystokyo.paper.event.server.AsyncTabCompleteEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent<?> e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockPistonExtendEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockPistonRetractEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockFormEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockSpreadEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.entity.ProjectileHitEvent e) { rec(e); }

    /** EntityBreakDoorEvent 도 여기로 온다(Bukkit 에서 같은 HandlerList, T-040b). */
    @EventHandler public void on(org.bukkit.event.entity.EntityChangeBlockEvent e) { rec(e); }

    /** ItemSpawnEvent·CreatureSpawnEvent 도 여기로 온다(Bukkit 에서 같은 HandlerList). */
    @EventHandler public void on(org.bukkit.event.entity.EntitySpawnEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerDropItemEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.InventoryClickEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.InventoryDragEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.InventoryOpenEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.InventoryCloseEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.TradeSelectEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.PrepareItemCraftEvent e) { rec(e); }

    /** PrepareAnvilEvent 는 PrepareInventoryResultEvent 의 처리기 목록으로 간다(Paper 와 같다). */
    @EventHandler public void on(org.bukkit.event.inventory.PrepareAnvilEvent e) { rec(e); }

    @EventHandler public void on(com.destroystokyo.paper.event.block.AnvilDamagedEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.enchantment.PrepareItemEnchantEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.enchantment.EnchantItemEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.BrewEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.BrewingStandFuelEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BrewingStartEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.block.BeaconActivatedEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.block.CompostItemEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.SignChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BlockDamageEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BlockDamageAbortEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BlockDispenseEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.world.StructureGrowEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.BlockFertilizeEvent e) { rec(e); }
    // EntityCompostItemEvent 는 CompostItemEvent 의 하위 클래스라 이 처리기 하나가 둘 다 받는다(처리기를 둘 두면 한 번에 두 번 기록된다)
    @EventHandler public void on(io.papermc.paper.event.player.PlayerDeepSleepEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerAttackEntityCooldownResetEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityCombustEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerItemConsumeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerSwapHandItemsEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityTameEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.entity.EntityBreedEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.entity.ItemDespawnEvent e) { rec(e); }

    @SuppressWarnings("removal")
    @EventHandler public void on(org.bukkit.event.entity.EntityKnockbackEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.entity.EntityKnockbackEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.entity.ItemMergeEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.entity.EntityTransformEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityResurrectEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.hanging.HangingPlaceEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerBucketFillEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerBucketEmptyEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityInteractEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerItemDamageEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerItemBreakEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.CrafterCraftEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerTakeLecternBookEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerLecternPageChangeEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerInsertLecternBookEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerTradeEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerFailMoveEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityToggleGlideEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityToggleSwimEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityDamageItemEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerStopUsingItemEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerRiptideEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.FireworkExplodeEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerPurchaseEvent e) { if (!(e instanceof io.papermc.paper.event.player.PlayerTradeEvent)) rec(e); }   // 하위 이벤트는 위 처리기가 센다
    @EventHandler public void on(org.bukkit.event.vehicle.VehicleUpdateEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerArmorChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.vehicle.VehicleMoveEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.entity.EntityShootBowEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.entity.EntityMountEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityUnleashEvent e) { if (!(e instanceof org.bukkit.event.player.PlayerUnleashEntityEvent)) rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerUnleashEntityEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.PlayerLeashEntityEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityDismountEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.vehicle.VehicleEnterEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.vehicle.VehicleExitEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerBedLeaveEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerItemFrameChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.FoodLevelChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityPlaceEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.vehicle.VehicleDamageEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.vehicle.VehicleDestroyEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.hanging.HangingBreakEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerAttemptPickupItemEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerPickupItemEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityPickupItemEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerBedFailEnterEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerChangeBeaconEffectEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerStatisticIncrementEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerArmSwingEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerLinksSendEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerShearEntityEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerElytraBoostEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.world.GenericGameEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.WitchConsumePotionEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.TurtleStartDiggingEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.TurtleLayEggEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.block.BeaconDeactivatedEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.block.BeaconEffectEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.inventory.FurnaceStartSmeltEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.block.CampfireStartEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.inventory.InventoryMoveItemEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.inventory.InventoryPickupItemEvent e) { rec(e); }

    /** PlayerDeathEvent 도 여기로 온다(Bukkit 에서 같은 HandlerList). */
    @EventHandler public void on(org.bukkit.event.entity.EntityDeathEvent e) { rec(e); }

    @EventHandler public void on(PlayerChannelEvent e) { rec(e); }

    @EventHandler public void on(PlayerQuitEvent e) { rec(e); }

    @EventHandler public void on(PlayerKickEvent e) { rec(e); }

    @EventHandler public void on(AsyncPlayerChatEvent e) { rec(e); }

    @EventHandler public void on(PlayerMoveEvent e) { rec(e); }
    @EventHandler public void on(PlayerJumpEvent e) { rec(e); }
    @EventHandler public void on(PlayerVelocityEvent e) { rec(e); }

    @EventHandler public void on(PlayerTeleportEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityTeleportEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityPortalExitEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityToggleSitEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityPotionEffectEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityRemoveEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityPoseChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EnderDragonChangePhaseEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityRegainHealthEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.ExplosionPrimeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.CreeperPowerEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.CreeperIgniteEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.PigZombieAngerEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityTargetEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerResourcePackStatusEvent e) { rec(e); }
    @SuppressWarnings("removal")
    @EventHandler public void on(org.bukkit.event.player.PlayerLocaleChangeEvent e) { rec(e); }

    @EventHandler public void on(PlayerRespawnEvent e) { rec(e); }

    @EventHandler public void on(PlayerChangedWorldEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerShowEntityEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerHideEntityEvent e) { rec(e); }

    @EventHandler public void on(PlayerGameModeChangeEvent e) { rec(e); }

    @EventHandler public void on(PlayerToggleSneakEvent e) { rec(e); }

    @EventHandler public void on(PlayerToggleSprintEvent e) { rec(e); }
    @EventHandler public void on(PlayerInputEvent e) { rec(e); }

    @EventHandler public void on(PlayerToggleFlightEvent e) { rec(e); }

    @EventHandler public void on(PlayerCommandPreprocessEvent e) { rec(e); }

    @EventHandler public void on(PlayerLevelChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerSpawnChangeEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerSetSpawnEvent e) { rec(e); }

    @EventHandler public void on(PlayerExpChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerEditBookEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerExpCooldownChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerItemMendEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerBedEnterEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerAdvancementDoneEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerFishEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.world.PortalCreateEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.weather.WeatherChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.weather.ThunderChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.world.TimeSkipEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.weather.LightningStrikeEvent e) { rec(e); }

    @EventHandler public void on(BlockBreakEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BlockDropItemEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.world.SpawnChangeEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BellRingEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.block.BellResonateEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.block.BellRevealRaiderEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.block.DragonEggFormEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.block.TargetHitEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.world.EntitiesUnloadEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.packet.PlayerChunkLoadEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.packet.PlayerChunkUnloadEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.world.StructuresLocateEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.world.AsyncStructureSpawnEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.world.AsyncStructureGenerateEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.block.BlockPreDispenseEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.block.BlockBreakBlockEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.block.BlockFailedDispenseEvent e) { rec(e); }

    @EventHandler public void on(EntityDamageEvent e) { rec(e); }

    @EventHandler public void on(PluginEnableEvent e) { rec(e); }

    @EventHandler public void on(PluginDisableEvent e) { rec(e); }

    @EventHandler public void on(ServerCommandEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.server.RemoteServerCommandEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.AsyncPlayerPreLoginEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerLoginEvent e) { rec(e); }

    @EventHandler public void on(ServerLoadEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.command.UnknownCommandEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.server.ServerTickStartEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.server.ServerTickEndEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerHandshakeEvent e) { rec(e); }
    @EventHandler public void on(org.spigotmc.event.player.PlayerSpawnLocationEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.server.ServerListPingEvent e) { rec(e); }

    @EventHandler public void on(io.papermc.paper.event.server.ServerResourcesReloadedEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.server.MapInitializeEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.world.WorldInitEvent e) { rec(e); }

    @EventHandler public void on(WorldLoadEvent e) { rec(e); }

    @EventHandler public void on(WorldUnloadEvent e) { rec(e); }

    @EventHandler public void on(ChunkLoadEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.world.EntitiesLoadEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.world.ChunkPopulateEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.world.WorldSaveEvent e) { rec(e); }

    @EventHandler public void on(ChunkUnloadEvent e) { rec(e); }
    @EventHandler public void on(LootGenerateEvent e) { rec(e); }

    @EventHandler public void on(com.destroystokyo.paper.loottable.LootableInventoryReplenishEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerInteractEntityEvent e) { rec(e); }

    @EventHandler public void on(org.bukkit.event.player.PlayerPortalEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityPortalEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityPortalEnterEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityPortalReadyEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerInteractAtEntityEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerArmorStandManipulateEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerTrackEntityEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerUntrackEntityEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityAirChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerEggThrowEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.ThrownEggHatchEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerInventorySlotChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.VillagerAcquireTradeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.VillagerReplenishTradeEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityMoveEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EndermanAttackPlayerEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EndermanEscapeEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EntityJumpEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EntityPathfindEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.SkeletonHorseTrapEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.SlimePathfindEvent e) { rec(e); }   // 하위 넷(떠돌기·헤엄·표적·방향)도 이 목록으로 온다
    @EventHandler public void on(org.bukkit.event.entity.SlimeSplitEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityDropItemEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.SheepRegrowWoolEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityInsideBlockEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.vehicle.VehicleCollisionEvent e) { rec(e); }   // 블록·엔티티 충돌 둘 다
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerReadyArrowEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerFlowerPotManipulateEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerOpenSignEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerSignOpenEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerPickItemEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerCustomClickEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.WitchThrowPotionEvent e) { rec(e); }
    // WaterBottleSplashEvent 는 PotionSplashEvent, PigZapEvent 는 EntityZapEvent, (Trial)SpawnerSpawnEvent 는 EntitySpawnEvent 의 목록으로 온다
    @EventHandler public void on(org.bukkit.event.entity.EntityExhaustionEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerRecipeDiscoverEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerRecipeBookClickEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerHarvestBlockEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerBucketEntityEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.raid.RaidTriggerEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.raid.RaidSpawnWaveEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.raid.RaidFinishEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.raid.RaidStopEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.server.ServerExceptionEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.PotionSplashEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.LingeringPotionSplashEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.ExpBottleEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.AreaEffectCloudApplyEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.VillagerCareerChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityEnterLoveModeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntitySpellCastEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.BatToggleSleepEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.PiglinBarterEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.HorseJumpEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.StriderTemperatureChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.ArrowBodyCountChangeEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.ProjectileCollideEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EntityZapEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.WitchReadyPotionEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityFertilizeEggEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityDyeEvent e) { rec(e); }   // SheepDyeWoolEvent 도 이 처리기로 온다(처리기 목록을 나눠 쓴다)
    @EventHandler public void on(io.papermc.paper.event.entity.WardenAngerChangeEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.PufferFishStateChangeEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.ShulkerDuplicateEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.TameableDeathMessageEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.ElderGuardianAppearanceEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityLoadCrossbowEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.entity.EntityEnterBlockEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.TurtleGoHomeEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EnderDragonFireballHitEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EnderDragonFlameEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.EnderDragonShootFireballEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerNameEntityEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerShieldDisableEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.player.PlayerClientOptionsChangeEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerChangedMainHandEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.entity.PlayerNaturallySpawnCreaturesEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.server.WhitelistToggleEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.server.WhitelistStateUpdateEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.profile.ProfileWhitelistVerifyEvent e) { rec(e); }
    @EventHandler public void on(org.bukkit.event.player.PlayerPreLoginEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.profile.PreLookupProfileEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.profile.LookupProfileEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.profile.PreFillProfileEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.profile.FillProfileEvent e) { rec(e); }
    @EventHandler public void on(com.destroystokyo.paper.event.server.GS4QueryEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityEquipmentChangedEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityEffectTickEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.packet.ClientTickEndEvent e) { rec(e); }
    @EventHandler public void on(io.papermc.paper.event.player.PlayerClientLoadedWorldEvent e) { rec(e); }
}
