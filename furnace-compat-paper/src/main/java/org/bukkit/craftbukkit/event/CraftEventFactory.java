package org.bukkit.craftbukkit.event;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Paper 이벤트 공장의 자리(NMS shim 5d — Axiom 블록 놓기; 12-05 블록 변화 이벤트 — NMS 블록 몸통이 부르는 것). 플러그인이 직접 부르거나 Paper 몸통 복사가 부르는 것만 있다. 이벤트는 Bukkit 처리기에게 그대로 보낸다(Paper 와 같다 —
 * 이 길은 서버의 블록 놓기가 아니므로 Furnace 처리기에는 가지 않는다).
 */
public class CraftEventFactory {

    // ------------------------------------------------------------------ 통계 올리기(NMS StatsCounter#increment)

    /** Paper: 이벤트를 내지 않는 통계(이동 거리·시간)면 null. */
    public static org.bukkit.event.Cancellable handleStatisticsIncrease(net.minecraft.world.entity.player.Player player, net.minecraft.stats.Stat<?> statistic,
            int current, int newValue) {
        var event = org.domi.furnace.compat.paper.PaperEventMappings.statisticIncrement(((net.minecraft.server.level.ServerPlayer) player).getBukkitEntity(),
                net.minecraft.stats.ServerStatsCounter.furnaceName(statistic), current, newValue);
        if (event != null) Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    // ------------------------------------------------------------------ 침대에 눕기(NMS ServerPlayer#startSleepInBed)

    /** 바닐라 판정을 이벤트로 옮겨 묻는다: ALLOW 면 눕기, DENY 면 OTHER_PROBLEM, 그대로면 바닐라 판정. */
    public static com.mojang.datafixers.util.Either<net.minecraft.world.entity.player.Player.BedSleepingProblem, net.minecraft.util.Unit> callPlayerBedEnterEvent(
            net.minecraft.world.entity.player.Player player, net.minecraft.core.BlockPos bed,
            com.mojang.datafixers.util.Either<net.minecraft.world.entity.player.Player.BedSleepingProblem, net.minecraft.util.Unit> nmsBedResult) {
        var problem = nmsBedResult.left().orElse(null);
        org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult result = nmsBedResult.right().isPresent()
                ? org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult.OK : switch (problem.name()) {
                    case "NOT_POSSIBLE_HERE", "NOT_POSSIBLE_NOW", "TOO_FAR_AWAY", "NOT_SAFE", "OBSTRUCTED" ->
                            org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult.valueOf(problem.name());
                    default -> org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult.OTHER_PROBLEM;
                };
        var event = new org.bukkit.event.player.PlayerBedEnterEvent((org.bukkit.entity.Player) player.getBukkitEntity(),
                org.bukkit.craftbukkit.block.CraftBlock.at(player.level(), bed), result);
        Bukkit.getPluginManager().callEvent(event);
        // switch 를 쓰면 합성 클래스 $1 이 생겨 Paper 의 것과 겹친다
        if (event.useBed() == org.bukkit.event.Event.Result.ALLOW) return com.mojang.datafixers.util.Either.right(net.minecraft.util.Unit.INSTANCE);
        if (event.useBed() == org.bukkit.event.Event.Result.DENY) {
            return com.mojang.datafixers.util.Either.left(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
        }
        return nmsBedResult;
    }

    // ------------------------------------------------------------------ 상호작용·발사기·거래·표지판·활(6부 1)

    public static org.bukkit.event.player.PlayerInteractEvent callPlayerInteractEvent(net.minecraft.world.entity.player.Player who,
            org.bukkit.event.block.Action action, net.minecraft.world.item.ItemStack itemstack, InteractionHand hand) {
        if (action != org.bukkit.event.block.Action.LEFT_CLICK_AIR && action != org.bukkit.event.block.Action.RIGHT_CLICK_AIR) {
            throw new AssertionError(String.format("%s performing %s with %s", who, action, itemstack));
        }
        return callPlayerInteractEvent(who, action, null, net.minecraft.core.Direction.SOUTH, itemstack, hand);
    }

    public static org.bukkit.event.player.PlayerInteractEvent callPlayerInteractEvent(net.minecraft.world.entity.player.Player who,
            org.bukkit.event.block.Action action, net.minecraft.core.BlockPos position, net.minecraft.core.Direction direction,
            net.minecraft.world.item.ItemStack itemstack, InteractionHand hand) {
        return callPlayerInteractEvent(who, action, position, direction, itemstack, false, hand, null);
    }

    public static org.bukkit.event.player.PlayerInteractEvent callPlayerInteractEvent(net.minecraft.world.entity.player.Player who,
            org.bukkit.event.block.Action action, net.minecraft.core.BlockPos position, net.minecraft.core.Direction direction,
            net.minecraft.world.item.ItemStack itemstack, boolean cancelledBlock, InteractionHand hand, net.minecraft.world.phys.Vec3 targetPos) {
        return callPlayerInteractEvent(who, action, position, direction, itemstack, cancelledBlock, false, hand, targetPos);
    }

    /** Paper: 칸이 없으면 블록 동작을 공기 동작으로, 빈 손이면 아이템 null, 누른 자리는 칸 모서리에서 잰 벡터. cancelledBlock·cancelledItem 이면 그 사용을 DENY 로 시작한다. */
    public static org.bukkit.event.player.PlayerInteractEvent callPlayerInteractEvent(net.minecraft.world.entity.player.Player who,
            org.bukkit.event.block.Action action, net.minecraft.core.BlockPos position, net.minecraft.core.Direction direction,
            net.minecraft.world.item.ItemStack itemstack, boolean cancelledBlock, boolean cancelledItem, InteractionHand hand,
            net.minecraft.world.phys.Vec3 targetPos) {
        org.bukkit.entity.Player player = who == null ? null : (org.bukkit.entity.Player) who.getBukkitEntity();
        org.bukkit.craftbukkit.inventory.CraftItemStack itemInHand = org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(itemstack);
        org.bukkit.util.Vector clickedPos = null;
        if (position != null && targetPos != null) {
            clickedPos = org.bukkit.craftbukkit.util.CraftVector.toBukkit(targetPos.subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(position)));
        }
        CraftWorld craftWorld = (CraftWorld) player.getWorld();
        org.bukkit.craftbukkit.CraftServer craftServer = (org.bukkit.craftbukkit.CraftServer) player.getServer();
        Block blockClicked = null;
        if (position != null) {
            blockClicked = craftWorld.getBlockAt(position.getX(), position.getY(), position.getZ());
        } else if (action == org.bukkit.event.block.Action.LEFT_CLICK_BLOCK) {   // Paper 의 Action switch(합성 클래스를 만들지 않게 비교로)
            action = org.bukkit.event.block.Action.LEFT_CLICK_AIR;
        } else if (action == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
            action = org.bukkit.event.block.Action.RIGHT_CLICK_AIR;
        }
        org.bukkit.block.BlockFace blockFace = org.bukkit.craftbukkit.block.CraftBlock.notchToBlockFace(direction);
        if (itemInHand.getType() == org.bukkit.Material.AIR || itemInHand.getAmount() == 0) itemInHand = null;
        org.bukkit.event.player.PlayerInteractEvent event = new org.bukkit.event.player.PlayerInteractEvent(player, action, itemInHand, blockClicked, blockFace,
                hand == null ? null : hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND, clickedPos);
        if (cancelledBlock) event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        if (cancelledItem) event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        craftServer.getPluginManager().callEvent(event);
        return event;
    }

    /**
     * Paper {@code handleBlockDispenseEvent}: 발사기 동작 안에서 BlockDispenseEvent 를 부른다. 그대로 진행하면 null, 처리했으면(취소·다른 아이템의 동작) 원래 스택.
     */
    public static net.minecraft.world.item.ItemStack handleBlockDispenseEvent(net.minecraft.core.dispenser.BlockSource source, net.minecraft.core.BlockPos to,
            net.minecraft.world.item.ItemStack stack, net.minecraft.core.dispenser.DispenseItemBehavior behavior) {
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(source.level(), source.pos());
        org.bukkit.inventory.ItemStack item = org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(stack.copyWithCount(1));
        org.bukkit.event.block.BlockDispenseEvent event = new org.bukkit.event.block.BlockDispenseEvent(block, item.clone(),
                org.bukkit.craftbukkit.util.CraftVector.toBukkit(to));
        if (!net.minecraft.world.level.block.DispenserBlock.eventFired && !event.callEvent()) return stack;
        if (!event.getItem().equals(item)) {
            net.minecraft.world.item.ItemStack changed = org.bukkit.craftbukkit.inventory.CraftItemStack.asNMSCopy(event.getItem());
            Object other = net.minecraft.world.level.block.DispenserBlock.DISPENSER_REGISTRY.get(changed.getItem());
            if (other != noopDispense() && other != behavior) {
                ((net.minecraft.core.dispenser.DispenseItemBehavior) other).dispense(source, changed);
                return stack;
            }
        }
        return null;
    }

    /** {@code DispenseItemBehavior.NOOP}: 참조 틀에는 인터페이스 필드를 적지 못해 이름으로 읽는다. */
    private static Object noopDispense() {
        try {
            return net.minecraft.core.dispenser.DispenseItemBehavior.class.getField("NOOP").get(null);
        } catch (ReflectiveOperationException e) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("CraftEventFactory#handleBlockDispenseEvent", "needs the full shell jar");
        }
    }

    public static boolean handleBlockPreDispenseEvent(ServerLevel serverLevel, net.minecraft.core.BlockPos pos, net.minecraft.world.item.ItemStack itemStack, int slot) {
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(serverLevel, pos);
        io.papermc.paper.event.block.BlockPreDispenseEvent event = new io.papermc.paper.event.block.BlockPreDispenseEvent(block,
                org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(itemStack), slot);
        return event.callEvent();
    }

    public static boolean handleBlockFailedDispenseEvent(ServerLevel serverLevel, net.minecraft.core.BlockPos pos) {
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(serverLevel, pos);
        io.papermc.paper.event.block.BlockFailedDispenseEvent event = new io.papermc.paper.event.block.BlockFailedDispenseEvent(block);
        return event.callEvent();
    }

    public static org.bukkit.event.inventory.TradeSelectEvent callTradeSelectEvent(net.minecraft.server.level.ServerPlayer player, int newIndex,
            net.minecraft.world.inventory.MerchantMenu merchant) {
        org.bukkit.event.inventory.TradeSelectEvent tradeSelectEvent = new org.bukkit.event.inventory.TradeSelectEvent(
                (org.bukkit.inventory.view.MerchantView) merchant.getBukkitView(), newIndex);
        Bukkit.getPluginManager().callEvent(tradeSelectEvent);
        return tradeSelectEvent;
    }

    public static boolean callPlayerSignOpenEvent(net.minecraft.world.entity.player.Player player, net.minecraft.world.level.block.entity.SignBlockEntity tileEntitySign,
            boolean front, org.bukkit.event.player.PlayerSignOpenEvent.Cause cause) {
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(tileEntitySign.getLevel(), tileEntitySign.getBlockPos());
        org.bukkit.block.Sign sign = (org.bukkit.block.Sign) org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(block);
        org.bukkit.block.sign.Side side = front ? org.bukkit.block.sign.Side.FRONT : org.bukkit.block.sign.Side.BACK;
        return callPlayerSignOpenEvent((org.bukkit.entity.Player) player.getBukkitEntity(), sign, side, cause);
    }

    public static boolean callPlayerSignOpenEvent(org.bukkit.entity.Player player, org.bukkit.block.Sign sign, org.bukkit.block.sign.Side side,
            org.bukkit.event.player.PlayerSignOpenEvent.Cause cause) {
        org.bukkit.event.player.PlayerSignOpenEvent event = new org.bukkit.event.player.PlayerSignOpenEvent(player, sign, side, cause);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    /** Paper: 손에 든 활이 비었으면(공기·0개) null 로 싣는다. */
    public static org.bukkit.event.entity.EntityShootBowEvent callEntityShootBowEvent(net.minecraft.world.entity.LivingEntity who,
            net.minecraft.world.item.ItemStack bow, net.minecraft.world.item.ItemStack consumableItem, net.minecraft.world.entity.Entity entityArrow,
            InteractionHand hand, float force, boolean consumeItem) {
        org.bukkit.entity.LivingEntity shooter = (org.bukkit.entity.LivingEntity) who.getBukkitEntity();
        org.bukkit.craftbukkit.inventory.CraftItemStack itemInHand = org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(bow);
        org.bukkit.craftbukkit.inventory.CraftItemStack itemConsumable = org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(consumableItem);
        org.bukkit.entity.Entity arrowEntity = entityArrow.getBukkitEntity();
        EquipmentSlot handSlot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        if (itemInHand != null && (itemInHand.getType() == org.bukkit.Material.AIR || itemInHand.getAmount() == 0)) itemInHand = null;
        org.bukkit.event.entity.EntityShootBowEvent event = new org.bukkit.event.entity.EntityShootBowEvent(shooter, itemInHand, itemConsumable, arrowEntity,
                handSlot, force, consumeItem);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static void callPlayerUseUnknownEntityEvent(net.minecraft.world.entity.player.Player player, net.minecraft.network.protocol.game.ServerboundInteractPacket packet,
            InteractionHand hand, net.minecraft.world.phys.Vec3 vector) {
        new com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent((org.bukkit.entity.Player) player.getBukkitEntity(), packet.getEntityId(), packet.isAttack(),
                org.bukkit.craftbukkit.CraftEquipmentSlot.getHand(hand), vector != null ? org.bukkit.craftbukkit.util.CraftVector.toBukkit(vector) : null).callEvent();
    }

    /** Paper canBuild: 놓는 레벨이 오버월드이고 스폰 보호 반경 안이면(OP 가 있고 이 플레이어는 OP 가 아닐 때) 못 놓는다. */
    private static boolean canBuild(ServerLevel world, org.bukkit.entity.Player player, int x, int z) {
        return !org.domi.furnace.compat.nms.NmsChunks.bridge().underSpawnProtection(world.getWorld().furnaceHandle(),
                ((org.bukkit.craftbukkit.entity.CraftPlayer) player).furnaceHandle(), x, z);
    }

    private static ItemStack hand(org.bukkit.entity.Player player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand();
    }

    // ------------------------------------------------------------------ 창 닫기(설계 inventory-open-close-nms-2026-12-18)

    public static void handleInventoryCloseEvent(net.minecraft.world.entity.player.Player human) {
        handleInventoryCloseEvent(human, org.bukkit.event.inventory.InventoryCloseEvent.Reason.UNKNOWN);
    }

    /**
     * Paper: 지금 창의 닫기 이벤트를 내고 보는 사람 장부를 인벤토리 창으로 옮긴다(창은 닫지 않는다 — 뒤이어 {@code doCloseContainer} 가 닫는다). 접속한 플레이어는
     * 서버가 스스로 닫을 때와 같은 이벤트(Furnace 처리기·Bukkit 처리기 모두)를 서버 창으로 낸다 — 서버 창의 보는 사람은 서버가 실제로 닫을 때 정한다.
     * 월드에 없는 플레이어는 Paper 순서 그대로 그 창의 Bukkit 보기로 Bukkit 처리기에 낸다.
     */
    public static void handleInventoryCloseEvent(net.minecraft.world.entity.player.Player human, org.bukkit.event.inventory.InventoryCloseEvent.Reason reason) {
        if (human instanceof net.minecraft.server.level.ServerPlayer sp && !sp.furnaceDetached()) {
            sp.furnaceCloseEventOnly(reason);
            return;
        }
        net.minecraft.world.inventory.AbstractContainerMenu open = org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(human);
        org.bukkit.event.inventory.InventoryCloseEvent event = new org.bukkit.event.inventory.InventoryCloseEvent(open.getBukkitView(), reason);
        human.level().getCraftServer().getPluginManager().callEvent(event);
        org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(human).transferTo(
                org.domi.furnace.compat.nms.NmsEntityFields.inventoryMenu(human), (org.bukkit.craftbukkit.entity.CraftHumanEntity) human.getBukkitEntity());
    }

    // ------------------------------------------------------------------ 창 열기(설계 inventory-open-close-nms-2026-12-18 D7)

    public static net.minecraft.world.inventory.AbstractContainerMenu callInventoryOpenEvent(net.minecraft.server.level.ServerPlayer player,
            net.minecraft.world.inventory.AbstractContainerMenu container) {
        return callInventoryOpenEventWithTitle(player, container).getSecond();
    }

    public static com.mojang.datafixers.util.Pair<net.kyori.adventure.text.Component, net.minecraft.world.inventory.AbstractContainerMenu> callInventoryOpenEventWithTitle(
            net.minecraft.server.level.ServerPlayer player, net.minecraft.world.inventory.AbstractContainerMenu container) {
        return callInventoryOpenEventWithTitle(player, container, false);
    }

    public static net.minecraft.world.inventory.AbstractContainerMenu callInventoryOpenEvent(net.minecraft.server.level.ServerPlayer player,
            net.minecraft.world.inventory.AbstractContainerMenu container, boolean cancelled) {
        return callInventoryOpenEventWithTitle(player, container, cancelled).getSecond();
    }

    /**
     * Paper: 인벤토리 창이 아닌 창이 열려 있으면 {@code handleContainerClose(…, OPEN_NEW)}(그 까닭의 닫기 이벤트 → 알림 없이 닫기) → 보는 사람 장부를 container 로 →
     * container 의 Bukkit 보기로 열기 이벤트(처음 취소 상태는 cancelled) → 취소면 장부를 되돌리고 (null, null), 아니면 (제목 덮개, container).
     * container 는 플러그인이 넘긴 NMS 창이라 서버는 모른다 — 이벤트는 Bukkit 처리기에만 간다(서버가 스스로 여는 창은 서버 이벤트 → Bukkit 다리).
     */
    public static com.mojang.datafixers.util.Pair<net.kyori.adventure.text.Component, net.minecraft.world.inventory.AbstractContainerMenu> callInventoryOpenEventWithTitle(
            net.minecraft.server.level.ServerPlayer player, net.minecraft.world.inventory.AbstractContainerMenu container, boolean cancelled) {
        if (org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(player) != org.domi.furnace.compat.nms.NmsEntityFields.inventoryMenu(player)) {
            player.connection.handleContainerClose(new net.minecraft.network.protocol.game.ServerboundContainerClosePacket(
                    org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(player).containerId), org.bukkit.event.inventory.InventoryCloseEvent.Reason.OPEN_NEW);
        }
        org.bukkit.craftbukkit.CraftServer server = player.level().getCraftServer();
        org.bukkit.craftbukkit.entity.CraftPlayer craftPlayer = player.getBukkitEntity();
        org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(player).transferTo(container, craftPlayer);
        org.bukkit.event.inventory.InventoryOpenEvent event = new org.bukkit.event.inventory.InventoryOpenEvent(container.getBukkitView());
        event.setCancelled(cancelled);
        server.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            container.transferTo(org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(player), craftPlayer);
            return com.mojang.datafixers.util.Pair.of(null, null);
        }
        return com.mojang.datafixers.util.Pair.of(event.titleOverride(), container);
    }

    public static org.bukkit.event.block.BlockDamageEvent callBlockDamageEvent(net.minecraft.server.level.ServerPlayer player, net.minecraft.core.BlockPos pos,
            net.minecraft.core.Direction face, net.minecraft.world.item.ItemStack itemInHand, boolean instaBreak) {
        org.bukkit.entity.Player bukkitPlayer = player.getBukkitEntity();
        org.bukkit.craftbukkit.inventory.CraftItemStack item = org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(itemInHand);
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(player.level(), pos);
        org.bukkit.event.block.BlockDamageEvent event = new org.bukkit.event.block.BlockDamageEvent(bukkitPlayer, block,
                org.bukkit.craftbukkit.block.CraftBlock.notchToBlockFace(face), item, instaBreak);
        bukkitPlayer.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.block.BlockDamageAbortEvent callBlockDamageAbortEvent(net.minecraft.server.level.ServerPlayer player,
            net.minecraft.core.BlockPos pos, net.minecraft.world.item.ItemStack itemInHand) {
        org.bukkit.entity.Player bukkitPlayer = player.getBukkitEntity();
        org.bukkit.craftbukkit.inventory.CraftItemStack item = org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(itemInHand);
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(player.level(), pos);
        org.bukkit.event.block.BlockDamageAbortEvent event = new org.bukkit.event.block.BlockDamageAbortEvent(bukkitPlayer, block, item);
        bukkitPlayer.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.player.PlayerBucketEmptyEvent callPlayerBucketEmptyEvent(ServerLevel world, net.minecraft.world.entity.player.Player who,
            net.minecraft.core.BlockPos changed, net.minecraft.core.BlockPos clicked, net.minecraft.core.Direction clickedFace,
            net.minecraft.world.item.ItemStack itemInHand, InteractionHand enumHand) {
        return (org.bukkit.event.player.PlayerBucketEmptyEvent) getPlayerBucketEvent(false, world, who, changed, clicked, clickedFace, itemInHand,
                net.minecraft.world.item.Items.BUCKET, enumHand);
    }

    public static org.bukkit.event.player.PlayerBucketFillEvent callPlayerBucketFillEvent(ServerLevel world, net.minecraft.world.entity.player.Player who,
            net.minecraft.core.BlockPos clicked, net.minecraft.core.BlockPos changed, net.minecraft.core.Direction clickedFace,
            net.minecraft.world.item.ItemStack itemInHand, net.minecraft.world.item.Item bucket, InteractionHand enumHand) {
        return (org.bukkit.event.player.PlayerBucketFillEvent) getPlayerBucketEvent(true, world, who, changed, clicked, clickedFace, itemInHand, bucket, enumHand);
    }

    private static org.bukkit.event.player.PlayerEvent getPlayerBucketEvent(boolean isFilling, ServerLevel world, net.minecraft.world.entity.player.Player who,
            net.minecraft.core.BlockPos changed, net.minecraft.core.BlockPos clicked, net.minecraft.core.Direction clickedFace,
            net.minecraft.world.item.ItemStack itemstack, net.minecraft.world.item.Item item, InteractionHand hand) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player) who.getBukkitEntity();
        org.bukkit.craftbukkit.inventory.CraftItemStack itemInHand = org.bukkit.craftbukkit.inventory.CraftItemStack.asNewCraftStack(item);
        org.bukkit.Material bucket = org.bukkit.craftbukkit.util.CraftMagicNumbers.getMaterial(itemstack.getItem());
        org.bukkit.craftbukkit.CraftServer craftServer = (org.bukkit.craftbukkit.CraftServer) player.getServer();
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(world, changed);
        Block blockClicked = org.bukkit.craftbukkit.block.CraftBlock.at(world, clicked);
        org.bukkit.block.BlockFace blockFace = org.bukkit.craftbukkit.block.CraftBlock.notchToBlockFace(clickedFace);
        EquipmentSlot handSlot = org.bukkit.craftbukkit.CraftEquipmentSlot.getHand(hand);
        org.bukkit.event.player.PlayerEvent event;
        if (isFilling) {
            event = new org.bukkit.event.player.PlayerBucketFillEvent(player, block, blockClicked, blockFace, bucket, itemInHand, handSlot);
            ((org.bukkit.event.player.PlayerBucketFillEvent) event).setCancelled(!canBuild(world, player, changed.getX(), changed.getZ()));
        } else {
            event = new org.bukkit.event.player.PlayerBucketEmptyEvent(player, block, blockClicked, blockFace, bucket, itemInHand, handSlot);
            ((org.bukkit.event.player.PlayerBucketEmptyEvent) event).setCancelled(!canBuild(world, player, changed.getX(), changed.getZ()));
        }
        craftServer.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.player.PlayerBucketEntityEvent callPlayerFishBucketEvent(net.minecraft.world.entity.LivingEntity fish,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack waterBucket, net.minecraft.world.item.ItemStack outBucket,
            InteractionHand hand) {
        org.bukkit.entity.Player bukkitPlayer = (org.bukkit.entity.Player) player.getBukkitEntity();
        EquipmentSlot handSlot = org.bukkit.craftbukkit.CraftEquipmentSlot.getHand(hand);
        org.bukkit.event.player.PlayerBucketEntityEvent event;
        if (fish instanceof net.minecraft.world.entity.animal.AbstractFish) {
            event = new org.bukkit.event.player.PlayerBucketFishEvent(bukkitPlayer, (org.bukkit.entity.Fish) fish.getBukkitEntity(),
                    org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(waterBucket), org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(outBucket), handSlot);
        } else {
            event = new org.bukkit.event.player.PlayerBucketEntityEvent(bukkitPlayer, fish.getBukkitEntity(),
                    org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(waterBucket), org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(outBucket), handSlot);
        }
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.player.PlayerUnleashEntityEvent callPlayerUnleashEntityEvent(net.minecraft.world.entity.Entity entity,
            net.minecraft.world.entity.player.Player player, InteractionHand hand, boolean dropLeash) {
        org.bukkit.event.player.PlayerUnleashEntityEvent event = new org.bukkit.event.player.PlayerUnleashEntityEvent(entity.getBukkitEntity(),
                (org.bukkit.entity.Player) player.getBukkitEntity(), org.bukkit.craftbukkit.CraftEquipmentSlot.getHand(hand), dropLeash);
        entity.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.weather.LightningStrikeEvent callLightningStrikeEvent(org.bukkit.entity.LightningStrike lightning,
            org.bukkit.event.weather.LightningStrikeEvent.Cause cause) {
        org.bukkit.event.weather.LightningStrikeEvent event = new org.bukkit.event.weather.LightningStrikeEvent(lightning.getWorld(), lightning, cause);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static void callEntityRemoveEvent(net.minecraft.world.entity.Entity entity, org.bukkit.event.entity.EntityRemoveEvent.Cause cause) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer) return;
        if (cause == null) return;
        Bukkit.getPluginManager().callEvent(new org.bukkit.event.entity.EntityRemoveEvent(entity.getBukkitEntity(), cause));
    }

    /** Paper: 한 칸 놓기 이벤트를 만들어 부른다. 놓인 칸은 바뀐 상태의 칸, 기댄 칸은 (clickedX, clickedY, clickedZ). */
    public static BlockPlaceEvent callBlockPlaceEvent(ServerLevel world, net.minecraft.world.entity.player.Player who, InteractionHand hand,
                                                      BlockState replacedBlockState, int clickedX, int clickedY, int clickedZ) {
        CraftWorld craftWorld = world.getWorld();
        org.bukkit.entity.Player player = (org.bukkit.entity.Player) who.getBukkitEntity();
        Block blockClicked = craftWorld.getBlockAt(clickedX, clickedY, clickedZ);
        Block placedBlock = replacedBlockState.getBlock();
        boolean canBuild = canBuild(world, player, placedBlock.getX(), placedBlock.getZ());
        EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        BlockPlaceEvent event = new BlockPlaceEvent(placedBlock, replacedBlockState, blockClicked, hand(player, hand), player, canBuild, slot);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 여러 칸 놓기 이벤트. 한 칸이라도 스폰 보호 안이면 못 놓는다. */
    public static BlockMultiPlaceEvent callBlockMultiPlaceEvent(ServerLevel world, net.minecraft.world.entity.player.Player who, InteractionHand hand,
                                                                List<BlockState> blockStates, int clickedX, int clickedY, int clickedZ) {
        CraftWorld craftWorld = world.getWorld();
        org.bukkit.entity.Player player = (org.bukkit.entity.Player) who.getBukkitEntity();
        Block blockClicked = craftWorld.getBlockAt(clickedX, clickedY, clickedZ);
        boolean canBuild = true;
        for (BlockState s : blockStates) {
            if (!canBuild(world, player, s.getX(), s.getZ())) {
                canBuild = false;
                break;
            }
        }
        EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        BlockMultiPlaceEvent event = new BlockMultiPlaceEvent(blockStates, blockClicked, hand(player, hand), player, canBuild, slot);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 퍼짐 이벤트의 출발 칸을 덮어쓰는 자리(불·덩굴 퍼짐이 잠깐 넣는다). null 이면 부른 쪽이 준 칸. */
    public static net.minecraft.core.BlockPos sourceBlockOverride = null;

    /** Paper: 엔티티가 칸을 바꿈 — 취소되지 않았으면 참. */
    public static boolean callEntityChangeBlockEvent(net.minecraft.world.entity.Entity entity, net.minecraft.core.BlockPos position,
                                                     net.minecraft.world.level.block.state.BlockState newBlock) {
        return callEntityChangeBlockEvent(entity, position, newBlock, false);
    }

    public static boolean callEntityChangeBlockEvent(net.minecraft.world.entity.Entity entity, net.minecraft.core.BlockPos position,
                                                     net.minecraft.world.level.block.state.BlockState newBlock, boolean cancelled) {
        Block block = entity.level().getWorld().getBlockAt(position.getX(), position.getY(), position.getZ());
        var event = new org.bukkit.event.entity.EntityChangeBlockEvent(entity.getBukkitEntity(), block,
                org.bukkit.craftbukkit.block.data.CraftBlockData.fromData(newBlock));
        event.setCancelled(cancelled);
        event.getEntity().getServer().getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    /** Paper: 칸이 사라짐(얼음 녹음·산호 죽음 등). 바뀔 상태를 든 사본으로 이벤트를 부르고 돌려준다(바꿔 넣기는 부른 쪽). */
    public static org.bukkit.event.block.BlockFadeEvent callBlockFadeEvent(net.minecraft.world.level.LevelAccessor world, net.minecraft.core.BlockPos pos,
                                                                         net.minecraft.world.level.block.state.BlockState newBlock) {
        var state = org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(world, pos);
        state.setData(newBlock);
        var event = new org.bukkit.event.block.BlockFadeEvent(state.getBlock(), state);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean handleBlockSpreadEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos source, net.minecraft.core.BlockPos target,
                                                 net.minecraft.world.level.block.state.BlockState block) {
        return handleBlockSpreadEvent(world, source, target, block, 2);
    }

    /** Paper: 퍼짐(불·균사·덩굴). 서버 월드가 아니면 이벤트 없이 바로 놓는다. 취소되지 않았으면 놓고 참. */
    public static boolean handleBlockSpreadEvent(net.minecraft.world.level.LevelAccessor world, net.minecraft.core.BlockPos source, net.minecraft.core.BlockPos target,
                                                 net.minecraft.world.level.block.state.BlockState block, int flag) {
        if (!(world instanceof net.minecraft.world.level.Level)) {
            world.setBlock(target, block, flag);
            return true;
        }
        var state = org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(world, target, flag);
        state.setData(block);
        var event = new org.bukkit.event.block.BlockSpreadEvent(state.getBlock(),
                org.bukkit.craftbukkit.block.CraftBlock.at(world, sourceBlockOverride != null ? sourceBlockOverride : source), state);
        Bukkit.getPluginManager().callEvent(event);
        if (!event.isCancelled()) state.update(true);
        return !event.isCancelled();
    }

    public static boolean handleBlockGrowEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState newData) {
        return handleBlockGrowEvent(world, pos, newData, 3);
    }

    /** Paper: 자람(작물·사탕수수 등). 취소되지 않았으면 놓고 참. Paper 도 flag 를 쓰지 않는다(사본 기본 플래그로 놓음). */
    public static boolean handleBlockGrowEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState newData, int flag) {
        Block block = world.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ());
        var state = (org.bukkit.craftbukkit.block.CraftBlockState) block.getState();
        state.setData(newData);
        var event = new org.bukkit.event.block.BlockGrowEvent(block, state);
        Bukkit.getPluginManager().callEvent(event);
        if (!event.isCancelled()) state.update(true);
        return !event.isCancelled();
    }

    public static boolean handleBlockFormEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState block) {
        return handleBlockFormEvent(world, pos, block, 3);
    }

    /** Paper: 엔티티가 만든 블록(눈 골렘·차가운 걸음·위더 장미). */
    public static boolean handleBlockFormEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState block, net.minecraft.world.entity.Entity entity) {
        return handleBlockFormEvent(world, pos, block, 3, entity);
    }

    public static boolean handleBlockFormEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState block, int flag) {
        return handleBlockFormEvent(world, pos, block, flag, null);
    }

    /** Paper: 생김(눈 쌓임·얼음 얼기·콘크리트 굳기). entity 가 있으면 EntityBlockFormEvent. 취소되지 않았으면 놓고 참. */
    public static boolean handleBlockFormEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState block, int flag, net.minecraft.world.entity.Entity entity) {
        var state = org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(world, pos, flag);
        state.setData(block);
        var event = entity == null ? new org.bukkit.event.block.BlockFormEvent(state.getBlock(), state)
                : new org.bukkit.event.block.EntityBlockFormEvent(entity.getBukkitEntity(), state.getBlock(), state);
        Bukkit.getPluginManager().callEvent(event);
        if (!event.isCancelled()) state.update(true);
        return !event.isCancelled();
    }

    /** Paper: 레드스톤 세기 바뀜. 이벤트를 부르고 돌려준다(새 세기는 getNewCurrent). */
    public static org.bukkit.event.block.BlockRedstoneEvent callRedstoneChange(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, int oldCurrent, int newCurrent) {
        var event = new org.bukkit.event.block.BlockRedstoneEvent(world.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ()), oldCurrent, newCurrent);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 칸이 다른 칸 때문에 불붙음 — 원인은 붙인 칸 종류(용암 LAVA, 디스펜서 FLINT_AND_STEEL, 그 밖·불 SPREAD). */
    public static org.bukkit.event.block.BlockIgniteEvent callBlockIgniteEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos,
                                                                             net.minecraft.core.BlockPos source) {
        org.bukkit.World bukkitWorld = world.getWorld();
        Block igniter = bukkitWorld.getBlockAt(source.getX(), source.getY(), source.getZ());
        // 열거형 switch 는 합성 $1 클래스를 만들어 Paper 의 CraftEventFactory$1 과 겹친다 — if 로
        org.bukkit.Material type = igniter.getType();
        var cause = type == org.bukkit.Material.LAVA ? org.bukkit.event.block.BlockIgniteEvent.IgniteCause.LAVA
                : type == org.bukkit.Material.DISPENSER ? org.bukkit.event.block.BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL
                : org.bukkit.event.block.BlockIgniteEvent.IgniteCause.SPREAD;
        var event = new org.bukkit.event.block.BlockIgniteEvent(bukkitWorld.getBlockAt(pos.getX(), pos.getY(), pos.getZ()), cause, igniter);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 엔티티 때문에 불붙음 — 원인은 엔티티 종류, 발사체면 붙인 쪽을 쏜 엔티티로. */
    public static org.bukkit.event.block.BlockIgniteEvent callBlockIgniteEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos,
                                                                             net.minecraft.world.entity.Entity igniter) {
        org.bukkit.World bukkitWorld = world.getWorld();
        org.bukkit.entity.Entity bukkitIgniter = igniter.getBukkitEntity();
        org.bukkit.entity.EntityType et = bukkitIgniter.getType();
        var cause = et == org.bukkit.entity.EntityType.END_CRYSTAL ? org.bukkit.event.block.BlockIgniteEvent.IgniteCause.ENDER_CRYSTAL
                : et == org.bukkit.entity.EntityType.LIGHTNING_BOLT ? org.bukkit.event.block.BlockIgniteEvent.IgniteCause.LIGHTNING
                : et == org.bukkit.entity.EntityType.SMALL_FIREBALL || et == org.bukkit.entity.EntityType.FIREBALL ? org.bukkit.event.block.BlockIgniteEvent.IgniteCause.FIREBALL
                : et == org.bukkit.entity.EntityType.ARROW ? org.bukkit.event.block.BlockIgniteEvent.IgniteCause.ARROW
                : org.bukkit.event.block.BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL;
        // Paper: Projectile.getOwner() — 쏜 엔티티(없으면 그대로)
        if (bukkitIgniter instanceof org.bukkit.entity.Projectile p && p.getShooter() instanceof org.bukkit.entity.Entity shooter) bukkitIgniter = shooter;
        var event = new org.bukkit.event.block.BlockIgniteEvent(bukkitWorld.getBlockAt(pos.getX(), pos.getY(), pos.getZ()), cause, bukkitIgniter);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 원인을 정해 준 불붙음. */
    public static org.bukkit.event.block.BlockIgniteEvent callBlockIgniteEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos,
                                                                             org.bukkit.event.block.BlockIgniteEvent.IgniteCause cause, net.minecraft.world.entity.Entity igniter) {
        var event = new org.bukkit.event.block.BlockIgniteEvent(world.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ()), cause, igniter.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 폭발 때문에 불붙음 — 터뜨린 엔티티가 있으면 함께. */
    public static org.bukkit.event.block.BlockIgniteEvent callBlockIgniteEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos,
                                                                             net.minecraft.world.level.Explosion explosion) {
        net.minecraft.world.entity.Entity source = explosion.getDirectSourceEntity();
        org.bukkit.entity.Entity igniter = source == null ? null : source.getBukkitEntity();
        var event = new org.bukkit.event.block.BlockIgniteEvent(world.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ()),
                org.bukkit.event.block.BlockIgniteEvent.IgniteCause.EXPLOSION, igniter);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    // ---- 12-17: 엔티티·아이템 이벤트 호출(Paper CraftEventFactory 와 같은 순서·같은 인자). 몸통 복사가 부르는 곳이다.

    private static EquipmentSlot slotOf(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
    }

    public static org.bukkit.event.entity.EntityTargetEvent callEntityTargetEvent(net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.Entity target,
                                                                                  org.bukkit.event.entity.EntityTargetEvent.TargetReason reason) {
        org.bukkit.event.entity.EntityTargetEvent event = new org.bukkit.event.entity.EntityTargetEvent(entity.getBukkitEntity(),
                target == null ? null : target.getBukkitEntity(), reason);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityTargetLivingEntityEvent callEntityTargetLivingEvent(net.minecraft.world.entity.Entity entity,
            net.minecraft.world.entity.LivingEntity target, org.bukkit.event.entity.EntityTargetEvent.TargetReason reason) {
        org.bukkit.event.entity.EntityTargetLivingEntityEvent event = new org.bukkit.event.entity.EntityTargetLivingEntityEvent(entity.getBukkitEntity(),
                target == null ? null : (org.bukkit.entity.LivingEntity) target.getBukkitEntity(), reason);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityPickupItemEvent callEntityPickupItemEvent(net.minecraft.world.entity.Entity who,
            net.minecraft.world.entity.item.ItemEntity item, int remaining, boolean cancelled) {
        org.bukkit.event.entity.EntityPickupItemEvent event = new org.bukkit.event.entity.EntityPickupItemEvent(
                (org.bukkit.entity.LivingEntity) who.getBukkitEntity(), (org.bukkit.entity.Item) item.getBukkitEntity(), remaining);
        event.setCancelled(cancelled);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 레벨이 Level 일 때만 부른다(LevelAccessor 만이면 만들어 돌려주기만). */
    public static org.bukkit.event.block.BlockPhysicsEvent callBlockPhysicsEvent(net.minecraft.world.level.LevelAccessor world, net.minecraft.core.BlockPos pos) {
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(world, pos);
        org.bukkit.event.block.BlockPhysicsEvent event = new org.bukkit.event.block.BlockPhysicsEvent(block, block.getBlockData());
        if (world instanceof net.minecraft.world.level.Level) Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityTeleportEvent callEntityTeleportEvent(net.minecraft.world.entity.Entity entity, double x, double y, double z) {
        org.bukkit.entity.Entity bukkit = entity.getBukkitEntity();
        return callEntityTeleportEvent(entity, new org.bukkit.Location(bukkit.getWorld(), x, y, z, entity.getYRot(), entity.getXRot()));
    }

    public static org.bukkit.event.entity.EntityTeleportEvent callEntityTeleportEvent(net.minecraft.world.entity.Entity entity, org.bukkit.Location to) {
        org.bukkit.entity.Entity bukkit = entity.getBukkitEntity();
        org.bukkit.event.entity.EntityTeleportEvent event = new org.bukkit.event.entity.EntityTeleportEvent(bukkit, bukkit.getLocation(), to);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.PlayerLeashEntityEvent callPlayerLeashEntityEvent(net.minecraft.world.entity.Entity entity,
            net.minecraft.world.entity.Entity leashHolder, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        org.bukkit.event.entity.PlayerLeashEntityEvent event = new org.bukkit.event.entity.PlayerLeashEntityEvent(entity.getBukkitEntity(),
                leashHolder.getBukkitEntity(), (org.bukkit.entity.Player) player.getBukkitEntity(), slotOf(hand));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityTransformEvent callEntityTransformEvent(net.minecraft.world.entity.LivingEntity original,
            net.minecraft.world.entity.LivingEntity convertedTo, org.bukkit.event.entity.EntityTransformEvent.TransformReason transformReason) {
        return callEntityTransformEvent(original, java.util.Collections.singletonList(convertedTo), transformReason);
    }

    public static org.bukkit.event.entity.EntityTransformEvent callEntityTransformEvent(net.minecraft.world.entity.LivingEntity original,
            List<net.minecraft.world.entity.LivingEntity> convertedTo, org.bukkit.event.entity.EntityTransformEvent.TransformReason convertType) {
        List<org.bukkit.entity.Entity> list = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.LivingEntity entity : convertedTo) list.add(entity.getBukkitEntity());
        org.bukkit.event.entity.EntityTransformEvent event = new org.bukkit.event.entity.EntityTransformEvent(original.getBukkitEntity(), list, convertType);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityToggleGlideEvent callToggleGlideEvent(net.minecraft.world.entity.LivingEntity entity, boolean gliding) {
        org.bukkit.event.entity.EntityToggleGlideEvent event = new org.bukkit.event.entity.EntityToggleGlideEvent(
                (org.bukkit.entity.LivingEntity) entity.getBukkitEntity(), gliding);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.FoodLevelChangeEvent callFoodLevelChangeEvent(net.minecraft.world.entity.player.Player entity, int level) {
        return callFoodLevelChangeEvent(entity, level, null);
    }

    public static org.bukkit.event.entity.FoodLevelChangeEvent callFoodLevelChangeEvent(net.minecraft.world.entity.player.Player entity, int level,
                                                                                         net.minecraft.world.item.ItemStack item) {
        org.bukkit.event.entity.FoodLevelChangeEvent event = new org.bukkit.event.entity.FoodLevelChangeEvent(entity.getBukkitEntity(), level,
                item == null ? null : org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(item));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 합쳐도 되면 true(취소되지 않았을 때). */
    public static boolean callItemMergeEvent(net.minecraft.world.entity.item.ItemEntity merging, net.minecraft.world.entity.item.ItemEntity mergingWith) {
        org.bukkit.entity.Item entityMerging = (org.bukkit.entity.Item) merging.getBukkitEntity();
        org.bukkit.entity.Item entityMergingWith = (org.bukkit.entity.Item) mergingWith.getBukkitEntity();
        org.bukkit.event.entity.ItemMergeEvent event = new org.bukkit.event.entity.ItemMergeEvent(entityMerging, entityMergingWith);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static org.bukkit.event.entity.ItemDespawnEvent callItemDespawnEvent(net.minecraft.world.entity.item.ItemEntity entityitem) {
        org.bukkit.entity.Item entity = (org.bukkit.entity.Item) entityitem.getBukkitEntity();
        org.bukkit.event.entity.ItemDespawnEvent event = new org.bukkit.event.entity.ItemDespawnEvent(entity, entity.getLocation());
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.CreeperPowerEvent callCreeperPowerEvent(net.minecraft.world.entity.Entity creeper,
            net.minecraft.world.entity.Entity lightning, org.bukkit.event.entity.CreeperPowerEvent.PowerCause cause) {
        org.bukkit.event.entity.CreeperPowerEvent event = new org.bukkit.event.entity.CreeperPowerEvent((org.bukkit.entity.Creeper) creeper.getBukkitEntity(),
                (org.bukkit.entity.LightningStrike) lightning.getBukkitEntity(), cause);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityTameEvent callEntityTameEvent(net.minecraft.world.entity.Mob entity, net.minecraft.world.entity.player.Player tamer) {
        org.bukkit.entity.Entity bukkitEntity = entity.getBukkitEntity();
        org.bukkit.entity.Entity bukkitTamer = tamer != null ? tamer.getBukkitEntity() : null;
        org.bukkit.event.entity.EntityTameEvent event = new org.bukkit.event.entity.EntityTameEvent((org.bukkit.entity.LivingEntity) bukkitEntity,
                (org.bukkit.entity.AnimalTamer) bukkitTamer);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** Paper: 바꿔도 되면 true(취소되지 않았을 때). */
    public static boolean callStriderTemperatureChangeEvent(net.minecraft.world.entity.monster.Strider strider, boolean shivering) {
        org.bukkit.event.entity.StriderTemperatureChangeEvent event = new org.bukkit.event.entity.StriderTemperatureChangeEvent(
                (org.bukkit.entity.Strider) strider.getBukkitEntity(), shivering);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    // ---- 2026-12-17 도우미 뿌리 2차: 단순 이벤트 호출(Paper 바이트코드 그대로) ----

    public static org.bukkit.event.player.PlayerLevelChangeEvent callPlayerLevelChangeEvent(org.bukkit.entity.Player player, int oldLevel, int newLevel) {
        org.bukkit.event.player.PlayerLevelChangeEvent event = new org.bukkit.event.player.PlayerLevelChangeEvent(player, oldLevel, newLevel);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.player.PlayerExpChangeEvent callPlayerExpChangeEvent(net.minecraft.world.entity.player.Player entity, int expAmount) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player) entity.getBukkitEntity();
        org.bukkit.event.player.PlayerExpChangeEvent event = new org.bukkit.event.player.PlayerExpChangeEvent(player, expAmount);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.player.PlayerExpChangeEvent callPlayerExpChangeEvent(net.minecraft.world.entity.player.Player entity, net.minecraft.world.entity.ExperienceOrb source) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player) entity.getBukkitEntity();
        org.bukkit.entity.ExperienceOrb bukkitSource = (org.bukkit.entity.ExperienceOrb) source.getBukkitEntity();
        int expAmount = bukkitSource.getExperience();
        org.bukkit.event.player.PlayerExpChangeEvent event = new org.bukkit.event.player.PlayerExpChangeEvent(player, bukkitSource, expAmount);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callHorseJumpEvent(net.minecraft.world.entity.Entity horse, float power) {
        org.bukkit.event.entity.HorseJumpEvent event = new org.bukkit.event.entity.HorseJumpEvent((org.bukkit.entity.AbstractHorse) horse.getBukkitEntity(), power);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static org.bukkit.event.entity.EntityEnterLoveModeEvent callEntityEnterLoveModeEvent(net.minecraft.world.entity.player.Player player,
            net.minecraft.world.entity.animal.Animal animal, int loveTicks) {
        org.bukkit.event.entity.EntityEnterLoveModeEvent event = new org.bukkit.event.entity.EntityEnterLoveModeEvent(
                (org.bukkit.entity.Animals) animal.getBukkitEntity(), player != null ? (org.bukkit.entity.HumanEntity) player.getBukkitEntity() : null, loveTicks);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityToggleSwimEvent callToggleSwimEvent(net.minecraft.world.entity.LivingEntity entity, boolean isSwimming) {
        org.bukkit.event.entity.EntityToggleSwimEvent event = new org.bukkit.event.entity.EntityToggleSwimEvent((org.bukkit.entity.LivingEntity) entity.getBukkitEntity(), isSwimming);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callEntityInteractEvent(net.minecraft.world.entity.Entity entity, Block block) {
        org.bukkit.event.entity.EntityInteractEvent event = new org.bukkit.event.entity.EntityInteractEvent(entity.getBukkitEntity(), block);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static org.bukkit.event.block.FluidLevelChangeEvent callFluidLevelChangeEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos block,
            net.minecraft.world.level.block.state.BlockState newState) {
        org.bukkit.event.block.FluidLevelChangeEvent event = new org.bukkit.event.block.FluidLevelChangeEvent(
                org.bukkit.craftbukkit.block.CraftBlock.at(world, block), org.bukkit.craftbukkit.block.data.CraftBlockData.fromData(newState));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityBreakDoorEvent callEntityBreakDoorEvent(net.minecraft.world.entity.Entity entity, net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState newState) {
        org.bukkit.entity.Entity entity1 = entity.getBukkitEntity();
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(entity.level(), pos);
        org.bukkit.event.entity.EntityBreakDoorEvent event = new org.bukkit.event.entity.EntityBreakDoorEvent((org.bukkit.entity.LivingEntity) entity1, block,
                org.bukkit.craftbukkit.block.data.CraftBlockData.fromData(newState));
        entity1.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.PigZapEvent callPigZapEvent(net.minecraft.world.entity.Entity pig, net.minecraft.world.entity.Entity lightning, net.minecraft.world.entity.Entity pigzombie) {
        org.bukkit.event.entity.PigZapEvent event = new org.bukkit.event.entity.PigZapEvent((org.bukkit.entity.Pig) pig.getBukkitEntity(),
                (org.bukkit.entity.LightningStrike) lightning.getBukkitEntity(), (org.bukkit.entity.PigZombie) pigzombie.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static com.destroystokyo.paper.event.entity.EntityZapEvent callEntityZapEvent(net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.Entity lightning,
            net.minecraft.world.entity.Entity changedEntity) {
        com.destroystokyo.paper.event.entity.EntityZapEvent event = new com.destroystokyo.paper.event.entity.EntityZapEvent(entity.getBukkitEntity(),
                (org.bukkit.entity.LightningStrike) lightning.getBukkitEntity(), changedEntity.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.vehicle.VehicleCreateEvent callVehicleCreateEvent(net.minecraft.world.entity.Entity entity) {
        org.bukkit.event.vehicle.VehicleCreateEvent event = new org.bukkit.event.vehicle.VehicleCreateEvent((org.bukkit.entity.Vehicle) entity.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    // 6부 2 — 생물 소환·주문·털 깎기·레시피 책(Paper 바이트코드 그대로, Bukkit 처리기에만)
    public static org.bukkit.event.entity.CreatureSpawnEvent callCreatureSpawnEvent(net.minecraft.world.entity.LivingEntity entityliving,
            org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason spawnReason) {
        org.bukkit.entity.LivingEntity entity = (org.bukkit.entity.LivingEntity) entityliving.getBukkitEntity();
        org.bukkit.event.entity.CreatureSpawnEvent event = new org.bukkit.event.entity.CreatureSpawnEvent(entity, spawnReason);
        entity.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static boolean handleEntitySpellCastEvent(net.minecraft.world.entity.monster.SpellcasterIllager caster,
            net.minecraft.world.entity.monster.SpellcasterIllager.IllagerSpell spell) {
        // Paper CraftSpellcaster.toBukkitSpell: 이름으로 옮긴다
        org.bukkit.event.entity.EntitySpellCastEvent event = new org.bukkit.event.entity.EntitySpellCastEvent(
                (org.bukkit.entity.Spellcaster) caster.getBukkitEntity(), org.bukkit.entity.Spellcaster.Spell.valueOf(spell.name()));
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static org.bukkit.event.player.PlayerShearEntityEvent handlePlayerShearEntityEvent(net.minecraft.world.entity.player.Player player,
            net.minecraft.world.entity.Entity sheared, net.minecraft.world.item.ItemStack shears, InteractionHand hand,
            List<net.minecraft.world.item.ItemStack> drops) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer)) return null;
        org.bukkit.event.player.PlayerShearEntityEvent event = new org.bukkit.event.player.PlayerShearEntityEvent(
                (org.bukkit.entity.Player) player.getBukkitEntity(), sheared.getBukkitEntity(),
                org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(shears), hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND,
                com.google.common.collect.Lists.transform(drops, org.bukkit.craftbukkit.inventory.CraftItemStack::asCraftMirror));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.player.PlayerRecipeBookClickEvent callRecipeBookClickEvent(net.minecraft.server.level.ServerPlayer player,
            org.bukkit.inventory.Recipe recipe, boolean shiftClick) {
        org.bukkit.event.player.PlayerRecipeBookClickEvent event = new org.bukkit.event.player.PlayerRecipeBookClickEvent(player.getBukkitEntity(), recipe, shiftClick);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static void callRecipeBookSettingsEvent(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.inventory.RecipeBookType type,
            boolean open, boolean filter) {
        org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent.RecipeBookType bukkitType =
                org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent.RecipeBookType.values()[type.ordinal()];
        Bukkit.getPluginManager().callEvent(new org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent(player.getBukkitEntity(), bukkitType, open, filter));
    }

    public static boolean handlePlayerRecipeListUpdateEvent(net.minecraft.world.entity.player.Player who, net.minecraft.resources.ResourceLocation recipe) {
        org.bukkit.event.player.PlayerRecipeDiscoverEvent event = new org.bukkit.event.player.PlayerRecipeDiscoverEvent((org.bukkit.entity.Player) who.getBukkitEntity(),
                org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(recipe));
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    /** Paper: 블록이 떨군 아이템(아직 월드 밖) 목록으로 이벤트 — 안 막혔으면 남은 것 중 월드 밖 것을 넣고, 막혔으면 이미 들어간 것을 지운다. */
    public static void handleBlockDropItemEvent(Block block, BlockState state, net.minecraft.server.level.ServerPlayer player,
            List<net.minecraft.world.entity.item.ItemEntity> items) {
        List<org.bukkit.entity.Item> bukkitItems = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.item.ItemEntity item : items) bukkitItems.add((org.bukkit.entity.Item) item.getBukkitEntity());
        org.bukkit.event.block.BlockDropItemEvent event = new org.bukkit.event.block.BlockDropItemEvent(block, state, player.getBukkitEntity(), bukkitItems);
        Bukkit.getPluginManager().callEvent(event);
        if (!event.isCancelled()) {
            for (org.bukkit.entity.Item bukkit : bukkitItems) {
                if (bukkit.isValid()) continue;
                net.minecraft.world.entity.item.ItemEntity item = (net.minecraft.world.entity.item.ItemEntity) ((org.bukkit.craftbukkit.entity.CraftEntity) bukkit).getHandle();
                item.level().addFreshEntity(item);
            }
        } else {
            for (org.bukkit.entity.Item bukkit : bukkitItems) {
                if (bukkit.isValid()) bukkit.remove();
            }
        }
    }

    public static org.bukkit.event.entity.ArrowBodyCountChangeEvent callArrowBodyCountChangeEvent(net.minecraft.world.entity.LivingEntity entity, int oldAmount, int newAmount, boolean isReset) {
        org.bukkit.entity.LivingEntity bukkitEntity = (org.bukkit.entity.LivingEntity) entity.getBukkitEntity();
        org.bukkit.event.entity.ArrowBodyCountChangeEvent event = new org.bukkit.event.entity.ArrowBodyCountChangeEvent(bukkitEntity, oldAmount, newAmount, isReset);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static void callPlayerItemBreakEvent(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.item.ItemStack brokenItem) {
        org.bukkit.craftbukkit.inventory.CraftItemStack item = org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(brokenItem);
        org.bukkit.event.player.PlayerItemBreakEvent event = new org.bukkit.event.player.PlayerItemBreakEvent(player.getBukkitEntity(), item);
        Bukkit.getPluginManager().callEvent(event);
    }

    public static void callPlayerRiptideEvent(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack stack, float x, float y, float z) {
        org.bukkit.event.player.PlayerRiptideEvent event = new org.bukkit.event.player.PlayerRiptideEvent((org.bukkit.entity.Player) player.getBukkitEntity(),
                org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(stack), new org.bukkit.util.Vector(x, y, z));
        Bukkit.getPluginManager().callEvent(event);
    }

    public static org.bukkit.event.entity.ProjectileLaunchEvent callProjectileLaunchEvent(net.minecraft.world.entity.Entity entity) {
        org.bukkit.entity.Projectile bukkitEntity = (org.bukkit.entity.Projectile) entity.getBukkitEntity();
        org.bukkit.event.entity.ProjectileLaunchEvent event = new org.bukkit.event.entity.ProjectileLaunchEvent(bukkitEntity);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /** 1.21.4: 터뜨려도 되면 true. 취소되면 폭죽을 없애고 false. */
    public static boolean callFireworkExplodeEvent(net.minecraft.world.entity.projectile.FireworkRocketEntity firework) {
        org.bukkit.event.entity.FireworkExplodeEvent event = new org.bukkit.event.entity.FireworkExplodeEvent((org.bukkit.entity.Firework) firework.getBukkitEntity());
        if (!event.callEvent()) {
            firework.discard();
            return false;
        }
        return true;
    }

    public static boolean callTNTPrimeEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, org.bukkit.event.block.TNTPrimeEvent.PrimeCause cause,
            net.minecraft.world.entity.Entity causingEntity, net.minecraft.core.BlockPos causePos) {
        org.bukkit.entity.Entity bukkitEntity = causingEntity == null ? null : causingEntity.getBukkitEntity();
        Block causeBlock = causePos == null ? null : org.bukkit.craftbukkit.block.CraftBlock.at(world, causePos);
        org.bukkit.event.block.TNTPrimeEvent event = new org.bukkit.event.block.TNTPrimeEvent(org.bukkit.craftbukkit.block.CraftBlock.at(world, pos), cause, bukkitEntity, causeBlock);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static org.bukkit.event.player.PlayerHarvestBlockEvent callPlayerHarvestBlockEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos,
            net.minecraft.world.entity.player.Player player, InteractionHand hand, List<net.minecraft.world.item.ItemStack> itemsToHarvest) {
        List<ItemStack> bukkitItemsToHarvest = new java.util.ArrayList<>(itemsToHarvest.stream().map(org.bukkit.craftbukkit.inventory.CraftItemStack::asBukkitCopy).collect(java.util.stream.Collectors.toList()));
        org.bukkit.entity.Player bukkitPlayer = (org.bukkit.entity.Player) player.getBukkitEntity();
        org.bukkit.event.player.PlayerHarvestBlockEvent event = new org.bukkit.event.player.PlayerHarvestBlockEvent(bukkitPlayer, org.bukkit.craftbukkit.block.CraftBlock.at(world, pos),
                org.bukkit.craftbukkit.CraftEquipmentSlot.getHand(hand), bukkitItemsToHarvest);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.ItemSpawnEvent callItemSpawnEvent(net.minecraft.world.entity.item.ItemEntity entityitem) {
        org.bukkit.entity.Item entity = (org.bukkit.entity.Item) entityitem.getBukkitEntity();
        org.bukkit.event.entity.ItemSpawnEvent event = new org.bukkit.event.entity.ItemSpawnEvent(entity);
        ((org.bukkit.craftbukkit.CraftServer) entity.getServer()).getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.SpawnerSpawnEvent callSpawnerSpawnEvent(net.minecraft.world.entity.Entity entity, net.minecraft.core.BlockPos pos) {
        org.bukkit.craftbukkit.entity.CraftEntity bukkitEntity = entity.getBukkitEntity();
        org.bukkit.block.BlockState state = org.bukkit.craftbukkit.block.CraftBlock.at(entity.level(), pos).getState();
        org.bukkit.block.CreatureSpawner spawner = state instanceof org.bukkit.block.CreatureSpawner cs ? cs : null;
        org.bukkit.event.entity.SpawnerSpawnEvent event = new org.bukkit.event.entity.SpawnerSpawnEvent(bukkitEntity, spawner);
        bukkitEntity.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.block.BlockDispenseLootEvent callBlockDispenseLootEvent(ServerLevel level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.entity.player.Player player, List<net.minecraft.world.item.ItemStack> items) {
        List<ItemStack> drops = items.stream().map(org.bukkit.craftbukkit.inventory.CraftItemStack::asBukkitCopy).collect(java.util.stream.Collectors.toList());
        org.bukkit.event.block.BlockDispenseLootEvent event = new org.bukkit.event.block.BlockDispenseLootEvent(
                player == null ? null : (org.bukkit.entity.Player) player.getBukkitEntity(), org.bukkit.craftbukkit.block.CraftBlock.at(level, pos), drops);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static com.destroystokyo.paper.event.entity.ProjectileCollideEvent callProjectileCollideEvent(net.minecraft.world.entity.Entity entity,
            net.minecraft.world.phys.EntityHitResult result) {
        org.bukkit.entity.Projectile projectile = (org.bukkit.entity.Projectile) entity.getBukkitEntity();
        org.bukkit.entity.Entity collided = result.getEntity().getBukkitEntity();
        com.destroystokyo.paper.event.entity.ProjectileCollideEvent event = new com.destroystokyo.paper.event.entity.ProjectileCollideEvent(projectile, collided);
        if (projectile.getShooter() instanceof org.bukkit.entity.Player shooter && collided instanceof org.bukkit.entity.Player target && !shooter.canSee(target)) {
            event.setCancelled(true);
            return event;
        }
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.ProjectileHitEvent callProjectileHitEvent(net.minecraft.world.entity.Entity entity, net.minecraft.world.phys.HitResult position) {
        if (position.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return null;
        Block hitBlock = null;
        org.bukkit.block.BlockFace hitFace = null;
        if (position.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            net.minecraft.world.phys.BlockHitResult blockHit = (net.minecraft.world.phys.BlockHitResult) position;
            hitBlock = org.bukkit.craftbukkit.block.CraftBlock.at(entity.level(), blockHit.getBlockPos());
            hitFace = org.bukkit.craftbukkit.block.CraftBlock.notchToBlockFace(blockHit.getDirection());
        }
        org.bukkit.entity.Entity hitEntity = null;
        if (position.getType() == net.minecraft.world.phys.HitResult.Type.ENTITY) {
            hitEntity = ((net.minecraft.world.phys.EntityHitResult) position).getEntity().getBukkitEntity();
        }
        boolean cancelled = false;
        if (hitEntity != null && position instanceof net.minecraft.world.phys.EntityHitResult entityHit) {
            cancelled = callProjectileCollideEvent(entity, entityHit).isCancelled();
        }
        org.bukkit.event.entity.ProjectileHitEvent event = new org.bukkit.event.entity.ProjectileHitEvent(
                (org.bukkit.entity.Projectile) entity.getBukkitEntity(), hitEntity, hitBlock, hitFace);
        event.setCancelled(cancelled);
        entity.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityExhaustionEvent callPlayerExhaustionEvent(net.minecraft.world.entity.player.Player player,
            org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason reason, float exhaustion) {
        org.bukkit.event.entity.EntityExhaustionEvent event = new org.bukkit.event.entity.EntityExhaustionEvent(player.getBukkitEntity(), reason, exhaustion);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.VillagerCareerChangeEvent callVillagerCareerChangeEvent(net.minecraft.world.entity.npc.Villager villager,
            org.bukkit.entity.Villager.Profession profession, org.bukkit.event.entity.VillagerCareerChangeEvent.ChangeReason reason) {
        org.bukkit.event.entity.VillagerCareerChangeEvent event = new org.bukkit.event.entity.VillagerCareerChangeEvent(
                (org.bukkit.entity.Villager) villager.getBukkitEntity(), profession, reason);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    // ---- 습격(Paper 바이트코드와 같은 순서: 이벤트 → callEvent)

    public static boolean callRaidTriggerEvent(net.minecraft.world.entity.raid.Raid raid, net.minecraft.server.level.ServerPlayer player) {
        org.bukkit.event.raid.RaidTriggerEvent event = new org.bukkit.event.raid.RaidTriggerEvent(new org.bukkit.craftbukkit.CraftRaid(raid),
                raid.getLevel().getWorld(), player.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static void callRaidFinishEvent(net.minecraft.world.entity.raid.Raid raid, List<org.bukkit.entity.Player> winners) {
        Bukkit.getPluginManager().callEvent(new org.bukkit.event.raid.RaidFinishEvent(new org.bukkit.craftbukkit.CraftRaid(raid),
                raid.getLevel().getWorld(), winners));
    }

    public static void callRaidStopEvent(net.minecraft.world.entity.raid.Raid raid, org.bukkit.event.raid.RaidStopEvent.Reason reason) {
        Bukkit.getPluginManager().callEvent(new org.bukkit.event.raid.RaidStopEvent(new org.bukkit.craftbukkit.CraftRaid(raid),
                raid.getLevel().getWorld(), reason));
    }

    public static void callRaidSpawnWaveEvent(net.minecraft.world.entity.raid.Raid raid, net.minecraft.world.entity.raid.Raider leader,
            java.util.Set<net.minecraft.world.entity.raid.Raider> raiders) {
        org.bukkit.entity.Raider bukkitLeader = (org.bukkit.entity.Raider) leader.getBukkitEntity();
        List<org.bukkit.entity.Raider> bukkitRaiders = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.raid.Raider r : raiders) bukkitRaiders.add((org.bukkit.entity.Raider) r.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(new org.bukkit.event.raid.RaidSpawnWaveEvent(new org.bukkit.craftbukkit.CraftRaid(raid),
                raid.getLevel().getWorld(), bukkitLeader, bukkitRaiders));
    }

    // ---- Paper 바이트코드 그대로(이벤트 만들기 → 처리기 부르기)

    public static org.bukkit.event.entity.PiglinBarterEvent callPiglinBarterEvent(net.minecraft.world.entity.monster.piglin.Piglin piglin,
            List<net.minecraft.world.item.ItemStack> outcome, net.minecraft.world.item.ItemStack input) {
        org.bukkit.event.entity.PiglinBarterEvent event = new org.bukkit.event.entity.PiglinBarterEvent((org.bukkit.entity.Piglin) piglin.getBukkitEntity(),
                org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(input),
                outcome.stream().map(org.bukkit.craftbukkit.inventory.CraftItemStack::asBukkitCopy).collect(java.util.stream.Collectors.toList()));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static void callEntitiesLoadEvent(net.minecraft.world.level.Level world, net.minecraft.world.level.ChunkPos coords, List<net.minecraft.world.entity.Entity> entities) {
        List<org.bukkit.entity.Entity> bukkitEntities = java.util.Collections.unmodifiableList(
                entities.stream().map(net.minecraft.world.entity.Entity::getBukkitEntity).collect(java.util.stream.Collectors.toList()));
        Bukkit.getPluginManager().callEvent(new org.bukkit.event.world.EntitiesLoadEvent(new org.bukkit.craftbukkit.CraftChunk(
                ((ServerLevel) world).getWorld(), coords.x, coords.z), bukkitEntities));
    }

    public static void callEntitiesUnloadEvent(net.minecraft.world.level.Level world, net.minecraft.world.level.ChunkPos coords, List<net.minecraft.world.entity.Entity> entities) {
        List<org.bukkit.entity.Entity> bukkitEntities = java.util.Collections.unmodifiableList(
                entities.stream().map(net.minecraft.world.entity.Entity::getBukkitEntity).collect(java.util.stream.Collectors.toList()));
        Bukkit.getPluginManager().callEvent(new org.bukkit.event.world.EntitiesUnloadEvent(new org.bukkit.craftbukkit.CraftChunk(
                ((ServerLevel) world).getWorld(), coords.x, coords.z), bukkitEntities));
    }

    public static org.bukkit.event.entity.ExpBottleEvent callExpBottleEvent(net.minecraft.world.entity.Entity entity, net.minecraft.world.phys.HitResult position, int exp) {
        org.bukkit.entity.ThrownExpBottle bottle = (org.bukkit.entity.ThrownExpBottle) entity.getBukkitEntity();
        Block hitBlock = null;
        org.bukkit.block.BlockFace hitFace = null;
        if (position.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            net.minecraft.world.phys.BlockHitResult blockHit = (net.minecraft.world.phys.BlockHitResult) position;
            hitBlock = org.bukkit.craftbukkit.block.CraftBlock.at(entity.level(), blockHit.getBlockPos());
            hitFace = org.bukkit.craftbukkit.block.CraftBlock.notchToBlockFace(blockHit.getDirection());
        }
        org.bukkit.entity.Entity hitEntity = null;
        if (position.getType() == net.minecraft.world.phys.HitResult.Type.ENTITY) {
            hitEntity = ((net.minecraft.world.phys.EntityHitResult) position).getEntity().getBukkitEntity();
        }
        org.bukkit.event.entity.ExpBottleEvent event = new org.bukkit.event.entity.ExpBottleEvent(bottle, hitEntity, hitBlock, hitFace, exp);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.ExplosionPrimeEvent callExplosionPrimeEvent(org.bukkit.entity.Explosive explosive) {
        org.bukkit.event.entity.ExplosionPrimeEvent event = new org.bukkit.event.entity.ExplosionPrimeEvent(explosive);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.ExplosionPrimeEvent callExplosionPrimeEvent(net.minecraft.world.entity.Entity entity, float radius, boolean fire) {
        org.bukkit.event.entity.ExplosionPrimeEvent event = new org.bukkit.event.entity.ExplosionPrimeEvent(entity.getBukkitEntity(), radius, fire);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntitySpawnEvent callEntitySpawnEvent(net.minecraft.world.entity.Entity entity) {
        org.bukkit.entity.Entity bukkitEntity = entity.getBukkitEntity();
        org.bukkit.event.entity.EntitySpawnEvent event = new org.bukkit.event.entity.EntitySpawnEvent(bukkitEntity);
        bukkitEntity.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static <T extends org.bukkit.event.Event> T callEvent(T event) {
        Bukkit.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.player.PlayerExpCooldownChangeEvent callPlayerXpCooldownEvent(net.minecraft.world.entity.player.Player entity, int newCooldown,
            org.bukkit.event.player.PlayerExpCooldownChangeEvent.ChangeReason reason) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player) entity.getBukkitEntity();
        org.bukkit.event.player.PlayerExpCooldownChangeEvent event = new org.bukkit.event.player.PlayerExpCooldownChangeEvent(player, newCooldown, reason);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.block.VaultDisplayItemEvent callVaultDisplayItemEvent(ServerLevel world, net.minecraft.core.BlockPos pos, net.minecraft.world.item.ItemStack displayItem) {
        org.bukkit.event.block.VaultDisplayItemEvent event = new org.bukkit.event.block.VaultDisplayItemEvent(
                org.bukkit.craftbukkit.block.CraftBlock.at(world, pos), org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(displayItem));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.TrialSpawnerSpawnEvent callTrialSpawnerSpawnEvent(net.minecraft.world.entity.Entity entity, net.minecraft.core.BlockPos pos) {
        org.bukkit.entity.Entity bukkitEntity = entity.getBukkitEntity();
        BlockState state = org.bukkit.craftbukkit.block.CraftBlock.at(entity.level(), pos).getState();
        if (!(state instanceof org.bukkit.block.TrialSpawner)) state = null;
        org.bukkit.event.entity.TrialSpawnerSpawnEvent event = new org.bukkit.event.entity.TrialSpawnerSpawnEvent(bukkitEntity, (org.bukkit.block.TrialSpawner) state);
        bukkitEntity.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.block.NotePlayEvent callNotePlayEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.properties.NoteBlockInstrument instrument, int note) {
        org.bukkit.event.block.NotePlayEvent event = new org.bukkit.event.block.NotePlayEvent(world.getWorld().getBlockAt(pos.getX(), pos.getY(), pos.getZ()),
                org.bukkit.Instrument.getByType((byte) instrument.ordinal()), new org.bukkit.Note(note));
        world.getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.player.PlayerItemMendEvent callPlayerItemMendEvent(net.minecraft.world.entity.player.Player entity,
            net.minecraft.world.entity.ExperienceOrb orb, net.minecraft.world.item.ItemStack item, net.minecraft.world.entity.EquipmentSlot slot, int durability, int experience) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player) entity.getBukkitEntity();
        org.bukkit.craftbukkit.inventory.CraftItemStack bukkitStack = org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(item);
        org.bukkit.event.player.PlayerItemMendEvent event = new org.bukkit.event.player.PlayerItemMendEvent(player, bukkitStack,
                org.bukkit.craftbukkit.CraftEquipmentSlot.getSlot(slot), (org.bukkit.entity.ExperienceOrb) orb.getBukkitEntity(), durability, experience);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean handleBatToggleSleepEvent(net.minecraft.world.entity.Entity bat, boolean awake) {
        org.bukkit.event.entity.BatToggleSleepEvent event = new org.bukkit.event.entity.BatToggleSleepEvent((org.bukkit.entity.Bat) bat.getBukkitEntity(), awake);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static boolean handleMoistureChangeEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState newState, int flag) {
        org.bukkit.craftbukkit.block.CraftBlockState state = org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(world, pos, flag);
        state.setData(newState);
        org.bukkit.event.block.MoistureChangeEvent event = new org.bukkit.event.block.MoistureChangeEvent(state.getBlock(), state);
        Bukkit.getPluginManager().callEvent(event);
        if (!event.isCancelled()) state.update(true);
        return !event.isCancelled();
    }

    public static io.papermc.paper.event.entity.EntityKnockbackEvent callEntityKnockbackEvent(org.bukkit.craftbukkit.entity.CraftLivingEntity entity,
            net.minecraft.world.entity.Entity attacker, net.minecraft.world.entity.Entity damager, io.papermc.paper.event.entity.EntityKnockbackEvent.Cause cause,
            double force, net.minecraft.world.phys.Vec3 raw) {
        org.bukkit.util.Vector delta = org.bukkit.craftbukkit.util.CraftVector.toBukkit(raw);
        org.bukkit.util.Vector currentVelocity = entity.getVelocity();
        org.bukkit.util.Vector finalVelocity = currentVelocity.clone().add(delta);
        org.bukkit.event.entity.EntityKnockbackEvent.KnockbackCause bukkitCause = org.bukkit.event.entity.EntityKnockbackEvent.KnockbackCause.valueOf(cause.name());
        org.bukkit.event.entity.EntityKnockbackEvent bukkitEvent;
        if (attacker != null) {
            bukkitEvent = new org.bukkit.event.entity.EntityKnockbackByEntityEvent(entity, attacker.getBukkitEntity(), bukkitCause, force, delta, finalVelocity);
        } else {
            bukkitEvent = new org.bukkit.event.entity.EntityKnockbackEvent(entity, bukkitCause, force, delta, finalVelocity);
        }
        bukkitEvent.callEvent();
        delta = bukkitEvent.getFinalKnockback().subtract(currentVelocity);
        io.papermc.paper.event.entity.EntityKnockbackEvent paperEvent;
        if (damager != null) {
            paperEvent = new com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent(entity, damager.getBukkitEntity(), cause, (float) force, delta);
        } else {
            paperEvent = new io.papermc.paper.event.entity.EntityKnockbackEvent(entity, cause, delta);
        }
        paperEvent.setCancelled(bukkitEvent.isCancelled());
        paperEvent.callEvent();
        return paperEvent;
    }

    // ---- 폭발·물약·교배(Paper 바이트코드 그대로)

    public static org.bukkit.event.block.BlockExplodeEvent callBlockExplodeEvent(Block block, BlockState explodedBlockState, List<Block> blocks, float yield,
            net.minecraft.world.level.Explosion.BlockInteraction effect) {
        org.bukkit.event.block.BlockExplodeEvent event = new org.bukkit.event.block.BlockExplodeEvent(block, explodedBlockState, blocks, yield,
                org.bukkit.craftbukkit.CraftExplosionResult.toBukkit(effect));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityExplodeEvent callEntityExplodeEvent(net.minecraft.world.entity.Entity entity, List<Block> blocks, float yield,
            net.minecraft.world.level.Explosion.BlockInteraction effect) {
        org.bukkit.event.entity.EntityExplodeEvent event = new org.bukkit.event.entity.EntityExplodeEvent(entity.getBukkitEntity(),
                entity.getBukkitEntity().getLocation(), blocks, yield, org.bukkit.craftbukkit.CraftExplosionResult.toBukkit(effect));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.AreaEffectCloudApplyEvent callAreaEffectCloudApplyEvent(net.minecraft.world.entity.AreaEffectCloud cloud,
            List<org.bukkit.entity.LivingEntity> entities) {
        org.bukkit.event.entity.AreaEffectCloudApplyEvent event = new org.bukkit.event.entity.AreaEffectCloudApplyEvent(
                (org.bukkit.entity.AreaEffectCloud) cloud.getBukkitEntity(), entities);
        cloud.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityBreedEvent callEntityBreedEvent(net.minecraft.world.entity.LivingEntity child, net.minecraft.world.entity.LivingEntity mother,
            net.minecraft.world.entity.LivingEntity father, net.minecraft.world.entity.LivingEntity breeder, net.minecraft.world.item.ItemStack bredWith, int experience) {
        org.bukkit.entity.LivingEntity breederEntity = (org.bukkit.entity.LivingEntity) (breeder == null ? null : breeder.getBukkitEntity());
        org.bukkit.inventory.ItemStack bredWithStack = bredWith == null ? null : org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(bredWith).clone();
        org.bukkit.event.entity.EntityBreedEvent event = new org.bukkit.event.entity.EntityBreedEvent((org.bukkit.entity.LivingEntity) child.getBukkitEntity(),
                (org.bukkit.entity.LivingEntity) mother.getBukkitEntity(), (org.bukkit.entity.LivingEntity) father.getBukkitEntity(), breederEntity, bredWithStack, experience);
        child.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    /** 사망 이벤트(전리품 없음). {@link org.domi.furnace.compat.nms.NmsDeathEvents}. */
    public static org.bukkit.event.entity.EntityDeathEvent callEntityDeathEvent(net.minecraft.world.entity.LivingEntity victim,
            net.minecraft.world.damagesource.DamageSource damageSource) {
        return callEntityDeathEvent(victim, damageSource, new java.util.ArrayList<>(0));
    }

    public static org.bukkit.event.entity.EntityDeathEvent callEntityDeathEvent(net.minecraft.world.entity.LivingEntity victim,
            net.minecraft.world.damagesource.DamageSource damageSource, java.util.List<net.minecraft.world.entity.Entity.DefaultDrop> drops) {
        return callEntityDeathEvent(victim, damageSource, drops, () -> {});
    }

    public static org.bukkit.event.entity.EntityDeathEvent callEntityDeathEvent(net.minecraft.world.entity.LivingEntity victim,
            net.minecraft.world.damagesource.DamageSource damageSource, java.util.List<net.minecraft.world.entity.Entity.DefaultDrop> drops, Runnable lootCheck) {
        return org.domi.furnace.compat.nms.NmsDeathEvents.call(victim, damageSource, drops, lootCheck);
    }

    /** 거북·개구리가 알을 밸 때(Paper): 경험치는 1..7, 취소면 둘 다 짝짓기 상태를 끝낸다. */
    public static io.papermc.paper.event.entity.EntityFertilizeEggEvent callEntityFertilizeEggEvent(net.minecraft.world.entity.animal.Animal breeding,
            net.minecraft.world.entity.animal.Animal other) {
        org.bukkit.entity.Player cause = loveCause(breeding);
        if (cause == null) cause = loveCause(other);
        int experience = org.domi.furnace.compat.nms.NmsEntityFields.random(breeding).nextInt(7) + 1;
        net.minecraft.world.item.ItemStack bredWith = org.domi.furnace.compat.nms.NmsEntityFields.breedItem(breeding);
        var event = new io.papermc.paper.event.entity.EntityFertilizeEggEvent((org.bukkit.entity.LivingEntity) breeding.getBukkitEntity(),
                (org.bukkit.entity.LivingEntity) other.getBukkitEntity(), cause,
                bredWith == null ? null : org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(bredWith).clone(), experience);
        if (!event.callEvent()) {   // Animal.resetLove
            org.domi.furnace.compat.nms.NmsEntityFields.setNamed(breeding, "Animal#inLove", 0);
            org.domi.furnace.compat.nms.NmsEntityFields.setNamed(other, "Animal#inLove", 0);
        }
        return event;
    }

    /** {@code Animal.getLoveCause}: 짝짓기 상태로 만든 플레이어(같은 월드에 있을 때만). */
    private static org.bukkit.entity.Player loveCause(net.minecraft.world.entity.animal.Animal animal) {
        java.util.UUID id = (java.util.UUID) org.domi.furnace.compat.nms.NmsEntityFields.named(animal, "Animal#loveCause");
        org.bukkit.entity.Player p = id == null ? null : org.bukkit.Bukkit.getPlayer(id);
        return p != null && p.getWorld().equals(animal.getBukkitEntity().getWorld()) ? p : null;
    }

    private static Block hitBlock(net.minecraft.world.entity.Entity source, net.minecraft.world.phys.HitResult position) {
        return position != null && position.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                ? org.bukkit.craftbukkit.block.CraftBlock.at(source.level(), ((net.minecraft.world.phys.BlockHitResult) position).getBlockPos()) : null;
    }

    private static org.bukkit.block.BlockFace hitFace(net.minecraft.world.phys.HitResult position) {
        return position != null && position.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                ? org.bukkit.craftbukkit.block.CraftBlock.notchToBlockFace(((net.minecraft.world.phys.BlockHitResult) position).getDirection()) : null;
    }

    private static org.bukkit.entity.Entity hitEntity(net.minecraft.world.phys.HitResult position) {
        return position != null && position.getType() == net.minecraft.world.phys.HitResult.Type.ENTITY
                ? ((net.minecraft.world.phys.EntityHitResult) position).getEntity().getBukkitEntity() : null;
    }

    public static org.bukkit.event.entity.PotionSplashEvent callPotionSplashEvent(net.minecraft.world.entity.projectile.ThrownPotion potion,
            net.minecraft.world.phys.HitResult position, java.util.Map<org.bukkit.entity.LivingEntity, Double> affectedEntities) {
        org.bukkit.entity.ThrownPotion thrownPotion = (org.bukkit.entity.ThrownPotion) potion.getBukkitEntity();
        org.bukkit.event.entity.PotionSplashEvent event = new org.bukkit.event.entity.PotionSplashEvent(thrownPotion, hitEntity(position),
                hitBlock(potion, position), hitFace(position), affectedEntities);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.LingeringPotionSplashEvent callLingeringPotionSplashEvent(net.minecraft.world.entity.projectile.ThrownPotion potion,
            net.minecraft.world.phys.HitResult position, net.minecraft.world.entity.AreaEffectCloud cloud) {
        org.bukkit.entity.ThrownPotion thrownPotion = (org.bukkit.entity.ThrownPotion) potion.getBukkitEntity();
        org.bukkit.entity.AreaEffectCloud effectCloud = (org.bukkit.entity.AreaEffectCloud) cloud.getBukkitEntity();
        org.bukkit.event.entity.LingeringPotionSplashEvent event = new org.bukkit.event.entity.LingeringPotionSplashEvent(thrownPotion, hitEntity(position),
                hitBlock(potion, position), hitFace(position), effectCloud);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static io.papermc.paper.event.entity.WaterBottleSplashEvent callWaterBottleSplashEvent(net.minecraft.world.entity.projectile.ThrownPotion potion,
            net.minecraft.world.phys.HitResult position, java.util.Map<org.bukkit.entity.LivingEntity, Double> affectedEntities,
            java.util.Set<org.bukkit.entity.LivingEntity> rehydrate, java.util.Set<org.bukkit.entity.LivingEntity> extinguish) {
        org.bukkit.entity.ThrownPotion thrownPotion = (org.bukkit.entity.ThrownPotion) potion.getBukkitEntity();
        io.papermc.paper.event.entity.WaterBottleSplashEvent event = new io.papermc.paper.event.entity.WaterBottleSplashEvent(thrownPotion, hitEntity(position),
                hitBlock(potion, position), hitFace(position), affectedEntities, rehydrate, extinguish);
        event.callEvent();
        return event;
    }

    public static net.minecraft.world.item.ItemStack handleWitchReadyPotionEvent(net.minecraft.world.entity.monster.Witch witch, net.minecraft.world.item.ItemStack potion) {
        com.destroystokyo.paper.event.entity.WitchReadyPotionEvent event = new com.destroystokyo.paper.event.entity.WitchReadyPotionEvent(
                (org.bukkit.entity.Witch) witch.getBukkitEntity(), org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(potion));
        if (!event.callEvent() || event.getPotion() == null) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
        return org.bukkit.craftbukkit.inventory.CraftItemStack.asNMSCopy(event.getPotion());
    }

    public static boolean handleBellRingEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos position,
            net.minecraft.core.Direction direction, net.minecraft.world.entity.Entity entity) {
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(world, position);
        org.bukkit.block.BlockFace direction2 = org.bukkit.craftbukkit.block.CraftBlock.notchToBlockFace(direction);
        io.papermc.paper.event.block.BellRingEvent event = new io.papermc.paper.event.block.BellRingEvent(block, direction2,
                entity != null ? entity.getBukkitEntity() : null);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static java.util.stream.Stream<net.minecraft.world.entity.LivingEntity> handleBellResonateEvent(net.minecraft.world.level.Level world,
            net.minecraft.core.BlockPos position, List<org.bukkit.entity.LivingEntity> resonatedEntities) {
        Block block = org.bukkit.craftbukkit.block.CraftBlock.at(world, position);
        org.bukkit.event.block.BellResonateEvent event = new org.bukkit.event.block.BellResonateEvent(block, resonatedEntities);
        Bukkit.getPluginManager().callEvent(event);
        return event.getResonatedEntities().stream().map(entity -> ((org.bukkit.craftbukkit.entity.CraftLivingEntity) entity).getHandle());
    }

    public static org.bukkit.event.block.BlockShearEntityEvent callBlockShearEntityEvent(net.minecraft.world.entity.Entity animal, Block dispenser,
            org.bukkit.craftbukkit.inventory.CraftItemStack tool, List<net.minecraft.world.item.ItemStack> drops) {
        org.bukkit.event.block.BlockShearEntityEvent event = new org.bukkit.event.block.BlockShearEntityEvent(dispenser, animal.getBukkitEntity(), tool,
                com.google.common.collect.Lists.transform(drops, org.bukkit.craftbukkit.inventory.CraftItemStack::asBukkitCopy));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityPlaceEvent callEntityPlaceEvent(net.minecraft.world.item.context.UseOnContext context,
            net.minecraft.world.entity.Entity entity) {
        return callEntityPlaceEvent(context.getLevel(), context.getClickedPos(), context.getClickedFace(), context.getPlayer(), entity, context.getHand());
    }

    public static org.bukkit.event.entity.EntityPlaceEvent callEntityPlaceEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos clickedPos,
            net.minecraft.core.Direction clickedFace, net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.Entity entity,
            InteractionHand hand) {
        org.bukkit.entity.Player cplayer = player == null ? null : (org.bukkit.entity.Player) player.getBukkitEntity();
        Block blockClicked = org.bukkit.craftbukkit.block.CraftBlock.at(world, clickedPos);
        org.bukkit.block.BlockFace blockFace = org.bukkit.craftbukkit.block.CraftBlock.notchToBlockFace(clickedFace);
        org.bukkit.event.entity.EntityPlaceEvent event = new org.bukkit.event.entity.EntityPlaceEvent(entity.getBukkitEntity(), cplayer, blockClicked, blockFace,
                org.bukkit.craftbukkit.CraftEquipmentSlot.getHand(hand));
        world.getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.entity.EntityPotionEffectEvent callEntityPotionEffectChangeEvent(net.minecraft.world.entity.LivingEntity entity,
            net.minecraft.world.effect.MobEffectInstance oldEffect, net.minecraft.world.effect.MobEffectInstance newEffect,
            org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
        return callEntityPotionEffectChangeEvent(entity, oldEffect, newEffect, cause, true);
    }

    public static org.bukkit.event.entity.EntityPotionEffectEvent callEntityPotionEffectChangeEvent(net.minecraft.world.entity.LivingEntity entity,
            net.minecraft.world.effect.MobEffectInstance oldEffect, net.minecraft.world.effect.MobEffectInstance newEffect,
            org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause, org.bukkit.event.entity.EntityPotionEffectEvent.Action action) {
        return callEntityPotionEffectChangeEvent(entity, oldEffect, newEffect, cause, action, true);
    }

    public static org.bukkit.event.entity.EntityPotionEffectEvent callEntityPotionEffectChangeEvent(net.minecraft.world.entity.LivingEntity entity,
            net.minecraft.world.effect.MobEffectInstance oldEffect, net.minecraft.world.effect.MobEffectInstance newEffect,
            org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause, boolean willOverride) {
        org.bukkit.event.entity.EntityPotionEffectEvent.Action action = org.bukkit.event.entity.EntityPotionEffectEvent.Action.CHANGED;
        if (oldEffect == null) {
            action = org.bukkit.event.entity.EntityPotionEffectEvent.Action.ADDED;
        } else if (newEffect == null) {
            action = org.bukkit.event.entity.EntityPotionEffectEvent.Action.REMOVED;
        }
        return callEntityPotionEffectChangeEvent(entity, oldEffect, newEffect, cause, action, willOverride);
    }

    public static org.bukkit.event.entity.EntityPotionEffectEvent callEntityPotionEffectChangeEvent(net.minecraft.world.entity.LivingEntity entity,
            net.minecraft.world.effect.MobEffectInstance oldEffect, net.minecraft.world.effect.MobEffectInstance newEffect,
            org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause, org.bukkit.event.entity.EntityPotionEffectEvent.Action action, boolean willOverride) {
        org.bukkit.potion.PotionEffect bukkitOldEffect = oldEffect == null ? null : org.bukkit.craftbukkit.potion.CraftPotionUtil.toBukkit(oldEffect);
        org.bukkit.potion.PotionEffect bukkitNewEffect = newEffect == null ? null : org.bukkit.craftbukkit.potion.CraftPotionUtil.toBukkit(newEffect);
        com.google.common.base.Preconditions.checkState(bukkitOldEffect != null || bukkitNewEffect != null, "Old and new potion effect are both null");
        org.bukkit.event.entity.EntityPotionEffectEvent event = new org.bukkit.event.entity.EntityPotionEffectEvent(
                (org.bukkit.entity.LivingEntity) entity.getBukkitEntity(), bukkitOldEffect, bukkitNewEffect, cause, action, willOverride);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static org.bukkit.event.inventory.PrepareAnvilEvent callPrepareAnvilEvent(org.bukkit.inventory.view.AnvilView view, net.minecraft.world.item.ItemStack item) {
        view.getTopInventory().setItem(2, org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(item));
        return null;
    }

    public static org.bukkit.event.inventory.PrepareGrindstoneEvent callPrepareGrindstoneEvent(org.bukkit.inventory.InventoryView view, net.minecraft.world.item.ItemStack item) {
        view.getTopInventory().setItem(2, org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(item));
        return null;
    }

    public static org.bukkit.event.inventory.PrepareSmithingEvent callPrepareSmithingEvent(org.bukkit.inventory.InventoryView view, net.minecraft.world.item.ItemStack item) {
        view.getTopInventory().setItem(3, org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(item));
        return null;
    }

    public static void callPrepareResultEvent(net.minecraft.world.inventory.AbstractContainerMenu container, int resultSlot) {
        org.bukkit.inventory.InventoryView view = container.getBukkitView();
        org.bukkit.inventory.ItemStack itemStack = view.getTopInventory().getItem(resultSlot);
        org.bukkit.craftbukkit.inventory.CraftItemStack result = itemStack != null ? org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftCopy(itemStack) : null;
        com.destroystokyo.paper.event.inventory.PrepareResultEvent event;
        if (view.getTopInventory() instanceof org.bukkit.inventory.AnvilInventory && view instanceof org.bukkit.inventory.view.AnvilView anvilView) {
            event = new org.bukkit.event.inventory.PrepareAnvilEvent(anvilView, result);
        } else if (view.getTopInventory() instanceof org.bukkit.inventory.GrindstoneInventory) {
            event = new org.bukkit.event.inventory.PrepareGrindstoneEvent(view, result);
        } else if (view.getTopInventory() instanceof org.bukkit.inventory.SmithingInventory) {
            event = new org.bukkit.event.inventory.PrepareSmithingEvent(view, result);
        } else {
            event = new com.destroystokyo.paper.event.inventory.PrepareResultEvent(view, result);
        }
        event.callEvent();
        event.getInventory().setItem(resultSlot, event.getResult());
        container.broadcastChanges();
    }

    /** Paper: 제작 격자가 바뀌어 결과를 정하기 직전의 PrepareItemCraftEvent. 처리기가 정한 결과를 돌려준다. */
    public static net.minecraft.world.item.ItemStack callPreCraftEvent(net.minecraft.world.inventory.CraftingContainer matrix, net.minecraft.world.Container resultInventory,
            net.minecraft.world.item.ItemStack result, org.bukkit.inventory.InventoryView lastCraftView, boolean isRepair) {
        var inventory = new org.bukkit.craftbukkit.inventory.CraftInventoryCrafting(matrix, resultInventory);
        inventory.setResult(org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(result));
        var event = new org.bukkit.event.inventory.PrepareItemCraftEvent(inventory, lastCraftView, isRepair);
        Bukkit.getPluginManager().callEvent(event);
        return org.bukkit.craftbukkit.inventory.CraftItemStack.asNMSCopy(event.getInventory().getResult());
    }

    // ------------------------------------------------------------------ 책 쓰기(NMS ServerGamePacketListenerImpl#updateBookContents·signBook)

    /** Paper: 서명이면 손에 든 책을 서명된 책으로 바꾸고 이벤트가 정한 메타를 넣는다. 취소면 손을 다시 보낸다. 돌려주는 것은 언제나 넘겨받은 스택이다. */
    public static net.minecraft.world.item.ItemStack handleEditBookEvent(net.minecraft.server.level.ServerPlayer player, int itemInHandIndex,
            net.minecraft.world.item.ItemStack itemInHand, net.minecraft.world.item.ItemStack newBookItem) {
        var event = new org.bukkit.event.player.PlayerEditBookEvent(player.getBukkitEntity(), itemInHandIndex >= 0 && itemInHandIndex <= 8 ? itemInHandIndex : -1,
                (org.bukkit.inventory.meta.BookMeta) org.bukkit.craftbukkit.inventory.CraftItemStack.getItemMeta(itemInHand),
                (org.bukkit.inventory.meta.BookMeta) org.bukkit.craftbukkit.inventory.CraftItemStack.getItemMeta(newBookItem),
                newBookItem.getItem() == net.minecraft.world.item.Items.WRITTEN_BOOK);
        Bukkit.getPluginManager().callEvent(event);
        if (itemInHand != null && itemInHand.getItem() == net.minecraft.world.item.Items.WRITABLE_BOOK) {   // 처리기가 손의 책을 치웠을 수 있다
            if (!event.isCancelled()) {
                if (event.isSigning()) itemInHand.setItem(net.minecraft.world.item.Items.WRITTEN_BOOK);
                org.bukkit.craftbukkit.inventory.CraftItemStack.setItemMeta(itemInHand, event.getNewBookMeta());
            } else {
                player.getBukkitEntity().updateInventory();
            }
        }
        return itemInHand;
    }

    // ------------------------------------------------------------------ 피해(NMS 엔티티 몸통이 부르는 것 — 서버의 피해 길은 EventBridge 가 옮긴다)

    private static final com.google.common.base.Function<Double, Double> ZERO = damage -> -0.0;

    public static org.bukkit.event.entity.EntityDamageEvent handleLivingEntityDamageEvent(net.minecraft.world.entity.Entity damagee,
            net.minecraft.world.damagesource.DamageSource source, double rawDamage, double freezingModifier, double hardHatModifier, double blockingModifier,
            double armorModifier, double resistanceModifier, double magicModifier, double absorptionModifier,
            com.google.common.base.Function<Double, Double> freezing, com.google.common.base.Function<Double, Double> hardHat,
            com.google.common.base.Function<Double, Double> blocking, com.google.common.base.Function<Double, Double> armor,
            com.google.common.base.Function<Double, Double> resistance, com.google.common.base.Function<Double, Double> magic,
            com.google.common.base.Function<Double, Double> absorption) {
        var modifiers = new java.util.EnumMap<DamageModifier, Double>(DamageModifier.class);
        var functions = new java.util.EnumMap<DamageModifier, com.google.common.base.Function<? super Double, Double>>(DamageModifier.class);
        modifiers.put(DamageModifier.BASE, rawDamage);
        functions.put(DamageModifier.BASE, ZERO);
        if (source.is(net.minecraft.world.damagesource.DamageTypes.FREEZE)) {
            modifiers.put(DamageModifier.FREEZING, freezingModifier);
            functions.put(DamageModifier.FREEZING, freezing);
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.DAMAGES_HELMET)) {
            modifiers.put(DamageModifier.HARD_HAT, hardHatModifier);
            functions.put(DamageModifier.HARD_HAT, hardHat);
        }
        if (damagee instanceof net.minecraft.world.entity.player.Player) {
            modifiers.put(DamageModifier.BLOCKING, blockingModifier);
            functions.put(DamageModifier.BLOCKING, blocking);
        }
        modifiers.put(DamageModifier.ARMOR, armorModifier);
        functions.put(DamageModifier.ARMOR, armor);
        modifiers.put(DamageModifier.RESISTANCE, resistanceModifier);
        functions.put(DamageModifier.RESISTANCE, resistance);
        modifiers.put(DamageModifier.MAGIC, magicModifier);
        functions.put(DamageModifier.MAGIC, magic);
        modifiers.put(DamageModifier.ABSORPTION, absorptionModifier);
        functions.put(DamageModifier.ABSORPTION, absorption);
        return handleEntityDamageEvent(damagee, source, modifiers, functions, false);
    }

    /** 이벤트가 취소됐거나, cancelOnZeroDamage 인데 피해가 0 이면 참. */
    public static boolean handleNonLivingEntityDamageEvent(net.minecraft.world.entity.Entity entity, net.minecraft.world.damagesource.DamageSource source, double damage) {
        return handleNonLivingEntityDamageEvent(entity, source, damage, true);
    }

    public static boolean handleNonLivingEntityDamageEvent(net.minecraft.world.entity.Entity entity, net.minecraft.world.damagesource.DamageSource source, double damage,
            boolean cancelOnZeroDamage) {
        return handleNonLivingEntityDamageEvent(entity, source, damage, cancelOnZeroDamage, false);
    }

    public static boolean handleNonLivingEntityDamageEvent(net.minecraft.world.entity.Entity entity, net.minecraft.world.damagesource.DamageSource source, double damage,
            boolean cancelOnZeroDamage, boolean cancelled) {
        var event = callNonLivingEntityDamageEvent(entity, source, damage, cancelled);
        return event != null && (event.isCancelled() || cancelOnZeroDamage && event.getDamage() == 0);
    }

    public static org.bukkit.event.entity.EntityDamageEvent callNonLivingEntityDamageEvent(net.minecraft.world.entity.Entity entity,
            net.minecraft.world.damagesource.DamageSource source, double damage, boolean cancelled) {
        var modifiers = new java.util.EnumMap<DamageModifier, Double>(DamageModifier.class);
        var functions = new java.util.EnumMap<DamageModifier, com.google.common.base.Function<? super Double, Double>>(DamageModifier.class);
        modifiers.put(DamageModifier.BASE, damage);
        functions.put(DamageModifier.BASE, ZERO);
        return handleEntityDamageEvent(entity, source, modifiers, functions, cancelled);
    }

    /** Paper: 피해 출처에서 까닭(DamageCause)과 때린 것을 골라 세 이벤트(엔티티가·블록이·그 밖) 가운데 하나를 부른다. 고르는 차례까지 그대로다. */
    private static org.bukkit.event.entity.EntityDamageEvent handleEntityDamageEvent(net.minecraft.world.entity.Entity entity, net.minecraft.world.damagesource.DamageSource source,
            java.util.Map<DamageModifier, Double> modifiers, java.util.Map<DamageModifier, com.google.common.base.Function<? super Double, Double>> functions, boolean cancelled) {
        var bukkitSource = new org.bukkit.craftbukkit.damage.CraftDamageSource(source);
        net.minecraft.world.entity.Entity damager = source.getCustomEventDamager();
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            if (damager == null) return callBlockDamage(source, entity, DamageCause.BLOCK_EXPLOSION, bukkitSource, modifiers, functions, cancelled);
            DamageCause cause = damager.getBukkitEntity() instanceof org.bukkit.entity.TNTPrimed ? DamageCause.BLOCK_EXPLOSION : DamageCause.ENTITY_EXPLOSION;
            return callEntityDamage(damager, entity, cause, bukkitSource, modifiers, functions, cancelled, source.isCritical());
        }
        if (damager != null || source.getDirectEntity() != null) {
            DamageCause cause = source.isSweep() ? DamageCause.ENTITY_SWEEP_ATTACK : DamageCause.ENTITY_ATTACK;
            if (damager instanceof net.minecraft.world.entity.projectile.Projectile) {
                if (damager.getBukkitEntity() instanceof org.bukkit.entity.ThrownPotion) cause = DamageCause.MAGIC;
                else if (damager.getBukkitEntity() instanceof org.bukkit.entity.Projectile) cause = DamageCause.PROJECTILE;
            } else if (source.is(DamageTypes.THORNS)) cause = DamageCause.THORNS;
            else if (source.is(DamageTypes.SONIC_BOOM)) cause = DamageCause.SONIC_BOOM;
            else if (source.is(DamageTypes.FALLING_STALACTITE) || source.is(DamageTypes.FALLING_BLOCK) || source.is(DamageTypes.FALLING_ANVIL)) cause = DamageCause.FALLING_BLOCK;
            else if (source.is(DamageTypes.LIGHTNING_BOLT)) cause = DamageCause.LIGHTNING;
            else if (source.is(DamageTypes.FALL)) cause = DamageCause.FALL;
            else if (source.is(DamageTypes.DRAGON_BREATH)) cause = DamageCause.DRAGON_BREATH;
            else if (source.is(DamageTypes.MAGIC)) cause = DamageCause.MAGIC;
            return callEntityDamage(damager, entity, cause, bukkitSource, modifiers, functions, cancelled, source.isCritical());
        }
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) return callBlockDamage(source, entity, DamageCause.VOID, bukkitSource, modifiers, functions, cancelled);
        if (source.is(DamageTypes.LAVA)) return callBlockDamage(source, entity, DamageCause.LAVA, bukkitSource, modifiers, functions, cancelled);
        if (source.getDirectBlock() != null) {
            DamageCause cause;
            if (source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH) || source.is(DamageTypes.STALAGMITE)
                    || source.is(DamageTypes.FALLING_STALACTITE) || source.is(DamageTypes.FALLING_ANVIL)) cause = DamageCause.CONTACT;
            else if (source.is(DamageTypes.HOT_FLOOR)) cause = DamageCause.HOT_FLOOR;
            else if (source.is(DamageTypes.MAGIC)) cause = DamageCause.MAGIC;
            else if (source.is(DamageTypes.IN_FIRE)) cause = DamageCause.FIRE;
            else if (source.is(DamageTypes.CAMPFIRE)) cause = DamageCause.CAMPFIRE;
            else throw new IllegalStateException(String.format("Unhandled damage of %s by %s from %s [%s]", entity, source.getDirectBlock(), source.getMsgId(),
                    source.typeHolder().getRegisteredName()));
            return callBlockDamage(source, entity, cause, bukkitSource, modifiers, functions, cancelled);
        }
        DamageCause cause;
        if (source.is(DamageTypes.IN_FIRE)) cause = DamageCause.FIRE;
        else if (source.is(DamageTypes.STARVE)) cause = DamageCause.STARVATION;
        else if (source.is(DamageTypes.WITHER)) cause = DamageCause.WITHER;
        else if (source.is(DamageTypes.IN_WALL)) cause = DamageCause.SUFFOCATION;
        else if (source.is(DamageTypes.DROWN)) cause = DamageCause.DROWNING;
        else if (source.is(DamageTypes.ON_FIRE)) cause = DamageCause.FIRE_TICK;
        else if (source.isMelting()) cause = DamageCause.MELTING;
        else if (source.isPoison()) cause = DamageCause.POISON;
        else if (source.is(DamageTypes.MAGIC)) cause = DamageCause.MAGIC;
        else if (source.is(DamageTypes.FALL)) cause = DamageCause.FALL;
        else if (source.is(DamageTypes.FLY_INTO_WALL)) cause = DamageCause.FLY_INTO_WALL;
        else if (source.is(DamageTypes.CRAMMING)) cause = DamageCause.CRAMMING;
        else if (source.is(DamageTypes.DRY_OUT)) cause = DamageCause.DRYOUT;
        else if (source.is(DamageTypes.FREEZE)) cause = DamageCause.FREEZE;
        else if (source.is(DamageTypes.GENERIC_KILL)) cause = DamageCause.KILL;
        else if (source.is(DamageTypes.OUTSIDE_BORDER)) cause = DamageCause.WORLD_BORDER;
        else cause = DamageCause.CUSTOM;
        return callEntityDamage(null, entity, cause, bukkitSource, modifiers, functions, cancelled, source.isCritical());
    }

    private static org.bukkit.event.entity.EntityDamageEvent callEntityDamage(net.minecraft.world.entity.Entity damager, net.minecraft.world.entity.Entity damagee, DamageCause cause,
            org.bukkit.damage.DamageSource source, java.util.Map<DamageModifier, Double> modifiers,
            java.util.Map<DamageModifier, com.google.common.base.Function<? super Double, Double>> functions, boolean cancelled, boolean critical) {
        return callDamage(damager != null
                ? new org.bukkit.event.entity.EntityDamageByEntityEvent(damager.getBukkitEntity(), damagee.getBukkitEntity(), cause, source, modifiers, functions, critical)
                : new org.bukkit.event.entity.EntityDamageEvent(damagee.getBukkitEntity(), cause, source, modifiers, functions), damagee, cancelled);
    }

    private static org.bukkit.event.entity.EntityDamageEvent callBlockDamage(net.minecraft.world.damagesource.DamageSource from, net.minecraft.world.entity.Entity damagee, DamageCause cause,
            org.bukkit.damage.DamageSource source, java.util.Map<DamageModifier, Double> modifiers,
            java.util.Map<DamageModifier, com.google.common.base.Function<? super Double, Double>> functions, boolean cancelled) {
        return callDamage(new org.bukkit.event.entity.EntityDamageByBlockEvent(from.getDirectBlock(), from.getDirectBlockState(), damagee.getBukkitEntity(), cause, source, modifiers, functions),
                damagee, cancelled);
    }

    private static org.bukkit.event.entity.EntityDamageEvent callDamage(org.bukkit.event.entity.EntityDamageEvent event, net.minecraft.world.entity.Entity damagee, boolean cancelled) {
        event.setCancelled(cancelled);
        Bukkit.getPluginManager().callEvent(event);
        if (!event.isCancelled()) event.getEntity().setLastDamageCause(event);
        else org.domi.furnace.compat.nms.NmsEntityServerFields.entityLastDamageCancelled(damagee, true);
        return event;
    }
}
