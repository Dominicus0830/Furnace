package org.bukkit.craftbukkit.event;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Paper 이벤트 공장의 자리(NMS shim 5d — Axiom 블록 놓기; 12-05 블록 변화 이벤트 — NMS 블록 몸통이 부르는 것). 플러그인이 직접 부르거나 Paper 몸통 복사가 부르는 것만 있다. 이벤트는 Bukkit 처리기에게 그대로 보낸다(Paper 와 같다 —
 * 이 길은 서버의 블록 놓기가 아니므로 Furnace 처리기에는 가지 않는다).
 */
public class CraftEventFactory {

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

    /** Paper: 생김(눈 쌓임·얼음 얼기·콘크리트 굳기) — 엔티티 없는 꼴. 취소되지 않았으면 놓고 참. */
    public static boolean handleBlockFormEvent(net.minecraft.world.level.Level world, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState block, int flag) {
        var state = org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(world, pos, flag);
        state.setData(block);
        var event = new org.bukkit.event.block.BlockFormEvent(state.getBlock(), state);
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

    public static org.bukkit.event.entity.FireworkExplodeEvent callFireworkExplodeEvent(net.minecraft.world.entity.projectile.FireworkRocketEntity firework) {
        org.bukkit.event.entity.FireworkExplodeEvent event = new org.bukkit.event.entity.FireworkExplodeEvent((org.bukkit.entity.Firework) firework.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        return event;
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
}
