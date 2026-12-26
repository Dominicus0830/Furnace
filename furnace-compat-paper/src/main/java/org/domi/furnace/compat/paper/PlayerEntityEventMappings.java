// 서버가 이미 Furnace 이벤트로 알리지만 Bukkit·Paper 이벤트로는 이어지지 않던 플레이어·엔티티·탈것 이벤트 다리(플러그인 수요 순). Mappings.registerAll 에서 부른다.
package org.domi.furnace.compat.paper;

import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;

final class PlayerEntityEventMappings {

    private PlayerEntityEventMappings() {}

    private static Player p(org.domi.furnace.api.entity.Player f) { return Compat.player(f); }

    private static EquipmentSlot hand(boolean main) { return main ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND; }

    private record Change(org.domi.furnace.api.item.ItemStack before, org.domi.furnace.api.item.ItemStack after)
            implements io.papermc.paper.event.entity.EntityEquipmentChangedEvent.EquipmentChange {
        public org.bukkit.inventory.ItemStack oldItem() { return CompatItems.copyOf(before); }

        public org.bukkit.inventory.ItemStack newItem() { return CompatItems.copyOf(after); }
    }

    private static EquipmentSlot slot(String name) {
        return switch (name) {
            case "mainhand" -> EquipmentSlot.HAND;
            case "offhand" -> EquipmentSlot.OFF_HAND;
            default -> EquipmentSlot.valueOf(name.toUpperCase(java.util.Locale.ROOT));
        };
    }

    static void register() {
        // Paper LivingEntity#collectEquipmentChanges 끝의 EntityEquipmentChangedEvent: 알림만
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityEquipmentChangedEvent.class, io.papermc.paper.event.entity.EntityEquipmentChangedEvent.class,
                f -> {
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le)) return null;
                    var changes = new java.util.EnumMap<EquipmentSlot, io.papermc.paper.event.entity.EntityEquipmentChangedEvent.EquipmentChange>(EquipmentSlot.class);
                    for (var c : f.changes()) changes.put(slot(c.slot()), new Change(c.oldItem(), c.newItem()));
                    return new io.papermc.paper.event.entity.EntityEquipmentChangedEvent(le, changes);
                }, (f, b) -> {});
        // Paper MobEffectInstance#tickServer 의 EntityEffectTickEvent: 취소만 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityEffectTickEvent.class, io.papermc.paper.event.entity.EntityEffectTickEvent.class,
                f -> {
                    var type = org.bukkit.potion.PotionEffectType.getByKey(org.bukkit.NamespacedKey.fromString(f.effect()));
                    return type != null && Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le
                            ? new io.papermc.paper.event.entity.EntityEffectTickEvent(le, type, f.amplifier()) : null;
                }, (f, b) -> {});
        // Paper MaceItem#hurtEnemy 의 EntityAttemptSmashAttackEvent: 결과(ALLOW·DENY·DEFAULT)를 돌려준다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityAttemptSmashAttackEvent.class, io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity attacker && Compat.entity(f.target()) instanceof org.bukkit.entity.LivingEntity target
                        ? new io.papermc.paper.event.entity.EntityAttemptSmashAttackEvent(attacker, target, CompatItems.copyOf(f.weapon()), f.originalResult()) : null,
                (f, b) -> f.result(org.domi.furnace.api.event.entity.EntityAttemptSmashAttackEvent.Result.valueOf(b.getResult().name())));
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerClientTickEndEvent.class, io.papermc.paper.event.packet.ClientTickEndEvent.class,
                f -> new io.papermc.paper.event.packet.ClientTickEndEvent(p(f.player())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerClientLoadedWorldEvent.class, io.papermc.paper.event.player.PlayerClientLoadedWorldEvent.class,
                f -> new io.papermc.paper.event.player.PlayerClientLoadedWorldEvent(p(f.player()), f.isTimeout()), (f, b) -> {});
        // Bukkit PlayerItemConsumeEvent: 취소하면 효과도 소비도 없다(서버가 손 칸을 되돌린다). 사본을 주므로 getItem 변경은 영향 없다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerItemConsumeEvent.class, org.bukkit.event.player.PlayerItemConsumeEvent.class,
                f -> new org.bukkit.event.player.PlayerItemConsumeEvent(p(f.player()), CompatItems.copyOf(f.item()), hand(f.isMainHand())),
                (f, b) -> {});
        // Bukkit PlayerSwapHandItemsEvent: 바뀐 두 칸 아이템을 돌려받는다(Furnace 처리기가 사이에서 바꾼 값은 덮지 않는다)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerSwapHandItemsEvent.class, org.bukkit.event.player.PlayerSwapHandItemsEvent.class,
                f -> new org.bukkit.event.player.PlayerSwapHandItemsEvent(p(f.player()), CompatItems.copyOf(f.mainHandItem()), CompatItems.copyOf(f.offHandItem())),
                (f, b) -> {
                    var m = CompatItems.toFurnace(b.getMainHandItem());
                    var o = CompatItems.toFurnace(b.getOffHandItem());
                    if (!m.equals(f.mainHandItem())) f.setMainHandItem(m);
                    if (!o.equals(f.offHandItem())) f.setOffHandItem(o);
                },
                (f, b) -> {
                    b.setMainHandItem(CompatItems.copyOf(f.mainHandItem()));
                    b.setOffHandItem(CompatItems.copyOf(f.offHandItem()));
                });
        // Bukkit EntityUnleashEvent·PlayerUnleashEntityEvent(같은 처리기 목록 — 플레이어가 풀면 하위 클래스로 한 번만), PlayerLeashEntityEvent
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityUnleashEvent.class, org.bukkit.event.entity.EntityUnleashEvent.class,
                f -> f.player() != null ? null : new org.bukkit.event.entity.EntityUnleashEvent(Compat.entity(f.entity()),
                        org.bukkit.event.entity.EntityUnleashEvent.UnleashReason.valueOf(f.reason().name()), f.dropLead()),
                (f, b) -> f.setDropLead(b.isDropLeash()), (f, b) -> b.setDropLeash(f.dropLead()));
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityUnleashEvent.class, org.bukkit.event.player.PlayerUnleashEntityEvent.class,
                f -> f.player() == null ? null : new org.bukkit.event.player.PlayerUnleashEntityEvent(Compat.entity(f.entity()), p(f.player()),
                        hand(f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND), f.dropLead()),
                (f, b) -> f.setDropLead(b.isDropLeash()), (f, b) -> b.setDropLeash(f.dropLead()));
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerLeashEntityEvent.class, org.bukkit.event.entity.PlayerLeashEntityEvent.class,
                f -> new org.bukkit.event.entity.PlayerLeashEntityEvent(Compat.entity(f.entity()), Compat.entity(f.holder()), p(f.player()),
                        hand(f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND)), (f, b) -> {});
        // Bukkit EntityMountEvent·Paper EntityDismountEvent: 타는 쪽과 탈것
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityMountEvent.class, org.bukkit.event.entity.EntityMountEvent.class,
                f -> new org.bukkit.event.entity.EntityMountEvent(Compat.entity(f.entity()), Compat.entity(f.mount())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityDismountEvent.class, org.bukkit.event.entity.EntityDismountEvent.class,
                f -> new org.bukkit.event.entity.EntityDismountEvent(Compat.entity(f.entity()), Compat.entity(f.dismounted()), f.isCancellable()), (f, b) -> {});
        // Bukkit VehicleEnterEvent·VehicleExitEvent: 같은 사건에 엔티티 이벤트와 탈것 이벤트가 따로 불린다(Paper 도 둘 다 부른다)
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleEnterEvent.class, org.bukkit.event.vehicle.VehicleEnterEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v
                        ? new org.bukkit.event.vehicle.VehicleEnterEvent(v, Compat.entity(f.entered())) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleExitEvent.class, org.bukkit.event.vehicle.VehicleExitEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v && Compat.entity(f.exited()) instanceof org.bukkit.entity.LivingEntity le
                        ? new org.bukkit.event.vehicle.VehicleExitEvent(v, le, f.isCancellable()) : null,
                (f, b) -> {});
        // Paper PlayerAttemptPickupItemEvent·옛 PlayerPickupItemEvent·Bukkit EntityPickupItemEvent: 서버가 Paper 순서(시도 → 옛 → 엔티티)로 부른다.
        // 취소는 날아오는 연출(flyAtPlayer)을 함께 끄므로(두 이벤트가 같은 규칙) push 에서 취소를 먼저 옮기고 그 값을 덮어쓴다 — 뒤따르는 취소 동기화가 덮지 못하게.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerAttemptPickupItemEvent.class, org.bukkit.event.player.PlayerAttemptPickupItemEvent.class,
                f -> Compat.entity(f.item()) instanceof org.bukkit.entity.Item it ? new org.bukkit.event.player.PlayerAttemptPickupItemEvent(p(f.player()), it, f.remaining()) : null,
                (f, b) -> { f.setCancelled(b.isCancelled()); f.setFlyAtPlayer(b.getFlyAtPlayer()); });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerPickupItemEvent.class, org.bukkit.event.player.PlayerPickupItemEvent.class,
                f -> f.itemEntity() != null && Compat.entity(f.itemEntity()) instanceof org.bukkit.entity.Item it
                        ? new org.bukkit.event.player.PlayerPickupItemEvent(p(f.player()), it, f.remaining()) : null,
                (f, b) -> { f.setCancelled(b.isCancelled()); f.setFlyAtPlayer(b.getFlyAtPlayer()); },
                (f, b) -> { if (b.isCancelled() != f.isCancelled()) b.setCancelled(f.isCancelled()); });
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPickupItemEvent.class, org.bukkit.event.entity.EntityPickupItemEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le && Compat.entity(f.item()) instanceof org.bukkit.entity.Item it
                        ? new org.bukkit.event.entity.EntityPickupItemEvent(le, it, f.remaining()) : null,
                (f, b) -> {});
        // Bukkit HangingBreakEvent·HangingBreakByEntityEvent: 부순 엔티티가 있으면 ByEntity(하위) 이벤트, 같은 목록에 묶인다. 취소하면 부서지지 않는다
        EventBridge.reg(org.domi.furnace.api.event.hanging.HangingBreakEvent.class, org.bukkit.event.hanging.HangingBreakEvent.class,
                f -> {
                    if (!(Compat.entity(f.hanging()) instanceof org.bukkit.entity.Hanging h)) return null;
                    var cause = org.bukkit.event.hanging.HangingBreakEvent.RemoveCause.valueOf(f.cause().name());
                    return f.remover() == null ? new org.bukkit.event.hanging.HangingBreakEvent(h, cause)
                            : new org.bukkit.event.hanging.HangingBreakByEntityEvent(h, Compat.entity(f.remover()), cause);
                },
                (f, b) -> {});
        // Bukkit HangingPlaceEvent: 월드에 넣기 전 걸이 엔티티·클릭한 블록과 면·손·아이템. 취소하면 놓지 않는다
        EventBridge.reg(org.domi.furnace.api.event.hanging.HangingPlaceEvent.class, org.bukkit.event.hanging.HangingPlaceEvent.class,
                f -> Compat.entity(f.hanging()) instanceof org.bukkit.entity.Hanging h
                        ? new org.bukkit.event.hanging.HangingPlaceEvent(h, f.player() == null ? null : p(f.player()), Compat.block(f.world(), f.block()),
                                Mappings.face(f.blockFace()), f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND,
                                f.item().isEmpty() ? null : CompatItems.copyOf(f.item())) : null,
                (f, b) -> {});
        // Bukkit PlayerBucketFillEvent·PlayerBucketEmptyEvent: 뜨기·붓기 직전. 취소하면 월드가 그대로고, getItemStack 으로 손에 줄/남길 아이템을 바꾼다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerBucketFillEvent.class, org.bukkit.event.player.PlayerBucketFillEvent.class,
                f -> new org.bukkit.event.player.PlayerBucketFillEvent(p(f.player()), Compat.block(f.world(), f.block()), Compat.block(f.world(), f.clickedBlock()),
                        Mappings.face(f.blockFace()), CompatItems.material(f.bucket().type()), CompatItems.copyOf(f.item()), hand(f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND)),
                (f, b) -> f.setItem(CompatItems.toFurnace(b.getItemStack())));
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerBucketEmptyEvent.class, org.bukkit.event.player.PlayerBucketEmptyEvent.class,
                f -> new org.bukkit.event.player.PlayerBucketEmptyEvent(p(f.player()), Compat.block(f.world(), f.block()), Compat.block(f.world(), f.clickedBlock()),
                        Mappings.face(f.blockFace()), CompatItems.material(f.bucket().type()), CompatItems.copyOf(f.item()), hand(f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND)),
                (f, b) -> f.setItem(CompatItems.toFurnace(b.getItemStack())));
        // Bukkit PlayerItemDamageEvent: 내구성으로 줄인 뒤 피해량(바꿀 수 있다, 취소하면 안 깎인다)과 줄이기 전 피해량. PlayerItemBreakEvent: 부서지는 마지막 한 개
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerItemDamageEvent.class, org.bukkit.event.player.PlayerItemDamageEvent.class,
                f -> new org.bukkit.event.player.PlayerItemDamageEvent(p(f.player()), CompatItems.copyOf(f.item()), f.damage(), f.originalDamage()),
                (f, b) -> { if (b.getDamage() != f.damage()) f.setDamage(b.getDamage()); },
                (f, b) -> { if (b.getDamage() != f.damage()) b.setDamage(f.damage()); });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerItemBreakEvent.class, org.bukkit.event.player.PlayerItemBreakEvent.class,
                f -> new org.bukkit.event.player.PlayerItemBreakEvent(p(f.player()), CompatItems.copyOf(f.item())), (f, b) -> {});
        // Paper EntityDamageItemEvent: 플레이어가 아닌 개체의 아이템 내구도 깎기(피해량은 바꿀 수 있다)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityDamageItemEvent.class, io.papermc.paper.event.entity.EntityDamageItemEvent.class,
                f -> new io.papermc.paper.event.entity.EntityDamageItemEvent(Compat.entity(f.entity()), CompatItems.copyOf(f.item()), f.damage()),
                (f, b) -> { if (b.getDamage() != f.damage()) f.setDamage(b.getDamage()); },
                (f, b) -> { if (b.getDamage() != f.damage()) b.setDamage(f.damage()); });
        // Paper PlayerStopUsingItemEvent: 쓰던 아이템을 놓을 때(취소 없음)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerStopUsingItemEvent.class, io.papermc.paper.event.player.PlayerStopUsingItemEvent.class,
                f -> new io.papermc.paper.event.player.PlayerStopUsingItemEvent(p(f.player()), CompatItems.copyOf(f.item()), f.ticksHeldFor()), (f, b) -> {});
        // Bukkit PlayerRiptideEvent: 급류 삼지창 돌진 직전(취소 없음)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerRiptideEvent.class, org.bukkit.event.player.PlayerRiptideEvent.class,
                f -> new org.bukkit.event.player.PlayerRiptideEvent(p(f.player()), CompatItems.copyOf(f.item()), new org.bukkit.util.Vector(f.velocityX(), f.velocityY(), f.velocityZ())), (f, b) -> {});
        // Bukkit FireworkExplodeEvent: 불꽃 로켓이 터지기 직전(취소하면 안 터진다)
        EventBridge.reg(org.domi.furnace.api.event.entity.FireworkExplodeEvent.class, org.bukkit.event.entity.FireworkExplodeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Firework fw ? new org.bukkit.event.entity.FireworkExplodeEvent(fw) : null, (f, b) -> {});
        // Bukkit VehicleDamageEvent·VehicleDestroyEvent: 피해량은 바꿀 수 있고(취소면 피해 없음), 부수기를 취소하면 피해량이 40 으로 고정된다
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleDamageEvent.class, org.bukkit.event.vehicle.VehicleDamageEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v
                        ? new org.bukkit.event.vehicle.VehicleDamageEvent(v, f.attacker() == null ? null : Compat.entity(f.attacker()), f.damage()) : null,
                (f, b) -> { if (b.getDamage() != f.damage()) f.setDamage(b.getDamage()); },
                (f, b) -> { if (b.getDamage() != f.damage()) b.setDamage(f.damage()); });
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleDestroyEvent.class, org.bukkit.event.vehicle.VehicleDestroyEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v
                        ? new org.bukkit.event.vehicle.VehicleDestroyEvent(v, f.attacker() == null ? null : Compat.entity(f.attacker())) : null,
                (f, b) -> {});
        // Paper PlayerArmorChangeEvent: 방어구 칸이 바뀐 걸 알아챈 틱(접속 직후 첫 동기엔 옛 아이템이 빈 칸)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerArmorChangeEvent.class, com.destroystokyo.paper.event.player.PlayerArmorChangeEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerArmorChangeEvent(p(f.player()),
                        com.destroystokyo.paper.event.player.PlayerArmorChangeEvent.SlotType.valueOf(f.slot().name()), CompatItems.copyOf(f.oldItem()), CompatItems.copyOf(f.newItem())),
                (f, b) -> {});
        // Bukkit PlayerTakeLecternBookEvent: 독서대 책 꺼내기 직전. 취소하면 책이 남는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerTakeLecternBookEvent.class, org.bukkit.event.player.PlayerTakeLecternBookEvent.class,
                f -> Compat.block(f.world(), f.lectern()).getState() instanceof org.bukkit.block.Lectern l ? new org.bukkit.event.player.PlayerTakeLecternBookEvent(p(f.player()), l) : null,
                (f, b) -> {});
        // Paper PlayerLecternPageChangeEvent: 독서대 이전/다음 쪽 버튼. newPage 를 바꾸면 그 쪽으로 간다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerLecternPageChangeEvent.class, io.papermc.paper.event.player.PlayerLecternPageChangeEvent.class,
                f -> Compat.block(f.world(), f.lectern()).getState() instanceof org.bukkit.block.Lectern l
                        ? new io.papermc.paper.event.player.PlayerLecternPageChangeEvent(p(f.player()), l, CompatItems.copyOf(f.book()),
                                io.papermc.paper.event.player.PlayerLecternPageChangeEvent.PageChangeDirection.valueOf(f.direction().name()), f.oldPage(), f.newPage()) : null,
                (f, b) -> f.setNewPage(b.getNewPage()));
        // Paper PlayerInsertLecternBookEvent: 독서대에 책 놓기 직전. 책을 바꾸면 그 책이 놓인다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerInsertLecternBookEvent.class, io.papermc.paper.event.player.PlayerInsertLecternBookEvent.class,
                f -> new io.papermc.paper.event.player.PlayerInsertLecternBookEvent(p(f.player()), Compat.block(f.world(), f.lectern()), CompatItems.copyOf(f.book())),
                (f, b) -> f.setBook(CompatItems.toFurnace(b.getBook())));
        // Paper PlayerTradeEvent·PlayerPurchaseEvent: 거래 결과를 가져가기 직전. 취소·경험치·사용 횟수 처리(setTrade 는 새 거래로 처리, 받은 거래 객체를 고치면 상인의 그 거래가 바뀐다)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerTradeEvent.class, io.papermc.paper.event.player.PlayerTradeEvent.class,
                f -> Compat.entity(f.villager()) instanceof org.bukkit.entity.AbstractVillager v
                        ? new io.papermc.paper.event.player.PlayerTradeEvent(p(f.player()), v, new LiveMerchantRecipe(r -> f.editTrade(LiveMerchantRecipe.toFurnace(r)), f.trade()), f.rewardExp(), f.increaseUses()) : null,
                (f, b) -> { f.setRewardExp(b.isRewardingExp()); f.setIncreaseUses(b.willIncreaseTradeUses());
                    if (!(b.getTrade() instanceof LiveMerchantRecipe)) f.setTrade(LiveMerchantRecipe.toFurnace(b.getTrade())); });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerPurchaseEvent.class, io.papermc.paper.event.player.PlayerPurchaseEvent.class,
                f -> new io.papermc.paper.event.player.PlayerPurchaseEvent(p(f.player()), new LiveMerchantRecipe(r -> f.editTrade(LiveMerchantRecipe.toFurnace(r)), f.trade()), f.rewardExp(), f.increaseUses()),
                (f, b) -> { f.setRewardExp(b.isRewardingExp()); f.setIncreaseUses(b.willIncreaseTradeUses());
                    if (!(b.getTrade() instanceof LiveMerchantRecipe)) f.setTrade(LiveMerchantRecipe.toFurnace(b.getTrade())); });
        // Paper PlayerFailMoveEvent: 이동 패킷이 서버 검사에 걸렸을 때. setAllowed(true)면 그 검사를 건너뛴다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerFailMoveEvent.class, io.papermc.paper.event.player.PlayerFailMoveEvent.class,
                f -> {
                    var bp = p(f.player());
                    return new io.papermc.paper.event.player.PlayerFailMoveEvent(bp, io.papermc.paper.event.player.PlayerFailMoveEvent.FailReason.valueOf(f.reason().name()), f.allowed(), f.logWarning(),
                            new org.bukkit.Location(bp.getWorld(), f.fromX(), f.fromY(), f.fromZ(), f.fromYaw(), f.fromPitch()),
                            new org.bukkit.Location(bp.getWorld(), f.toX(), f.toY(), f.toZ(), f.toYaw(), f.toPitch()));
                },
                (f, b) -> { f.setAllowed(b.isAllowed()); f.setLogWarning(b.getLogWarning()); });
        // Bukkit EntityToggleGlideEvent·EntityToggleSwimEvent: 활공·헤엄 상태가 바뀌기 직전(취소하면 그대로)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityToggleGlideEvent.class, org.bukkit.event.entity.EntityToggleGlideEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le ? new org.bukkit.event.entity.EntityToggleGlideEvent(le, f.gliding()) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityToggleSwimEvent.class, org.bukkit.event.entity.EntityToggleSwimEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le ? new org.bukkit.event.entity.EntityToggleSwimEvent(le, f.swimming()) : null, (f, b) -> {});
        // Bukkit VehicleUpdateEvent·VehicleMoveEvent: 보트·수레가 움직인 뒤(수레는 틱 시작, 보트는 지난 틱 끝 위치와 견준 from)
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleUpdateEvent.class, org.bukkit.event.vehicle.VehicleUpdateEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v ? new org.bukkit.event.vehicle.VehicleUpdateEvent(v) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleMoveEvent.class, org.bukkit.event.vehicle.VehicleMoveEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v
                        ? new org.bukkit.event.vehicle.VehicleMoveEvent(v, Compat.location(f.from()), Compat.location(f.to())) : null, (f, b) -> {});
        // Paper PlayerItemFrameChangeEvent: 플레이어가 액자에 아이템을 넣고·빼고·돌릴 때. 아이템을 바꾸면 그 아이템이 쓰인다(null 이면 빈 칸)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerItemFrameChangeEvent.class, io.papermc.paper.event.player.PlayerItemFrameChangeEvent.class,
                f -> Compat.entity(f.frame()) instanceof org.bukkit.entity.ItemFrame fr
                        ? new io.papermc.paper.event.player.PlayerItemFrameChangeEvent(p(f.player()), fr, CompatItems.copyOf(f.item()),
                                io.papermc.paper.event.player.PlayerItemFrameChangeEvent.ItemFrameChangeAction.valueOf(f.action().name())) : null,
                (f, b) -> {
                    var now = CompatItems.toFurnace(b.getItemStack());
                    if (!now.equals(f.item())) f.setItem(now);
                });
        // Bukkit FoodLevelChangeEvent(플레이어): 먹기·굶주림으로 허기가 바뀌기 직전. 새 수치를 바꿀 수 있고 취소하면 그대로다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerFoodLevelChangeEvent.class, org.bukkit.event.entity.FoodLevelChangeEvent.class,
                f -> new org.bukkit.event.entity.FoodLevelChangeEvent(p(f.player()), f.foodLevel(), f.item() == null ? null : CompatItems.copyOf(f.item())),
                (f, b) -> { if (b.getFoodLevel() != f.foodLevel()) f.setFoodLevel(b.getFoodLevel()); });
        // Bukkit EntityTameEvent: 길들이기 확률에 성공한 뒤. 취소하면 실패(연기 입자)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityTameEvent.class, org.bukkit.event.entity.EntityTameEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le && f.owner() != null
                        ? new org.bukkit.event.entity.EntityTameEvent(le, p(f.owner())) : null,
                (f, b) -> {});
        // Bukkit EntityBreedEvent: 새끼는 아직 월드 밖이다. 경험치는 Paper 처럼 이벤트 앞에 뽑아 처리기가 바꿀 수 있고, 취소하면 새끼도 쿨다운도 없다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityBreedEvent.class, org.bukkit.event.entity.EntityBreedEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity child
                        && Compat.entity(f.mother()) instanceof org.bukkit.entity.LivingEntity mother
                        && Compat.entity(f.father()) instanceof org.bukkit.entity.LivingEntity father
                        ? new org.bukkit.event.entity.EntityBreedEvent(child, mother, father, f.breeder() == null ? null : p(f.breeder()),
                                f.bredWith() == null || f.bredWith().isEmpty() ? null : CompatItems.copyOf(f.bredWith()), f.experience()) : null,
                (f, b) -> { if (b.getExperience() != f.experience()) f.setExperience(b.getExperience()); },
                (f, b) -> { if (b.getExperience() != f.experience()) b.setExperience(f.experience()); });
        // Bukkit ItemDespawnEvent·ItemMergeEvent(Paper 와 같은 자리): 사라지기 직전(취소하면 나이를 0 으로), 합치기 직전(entity=없어질 쪽, target=늘어나는 쪽)
        EventBridge.reg(org.domi.furnace.api.event.entity.ItemDespawnEvent.class, org.bukkit.event.entity.ItemDespawnEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Item it ? new org.bukkit.event.entity.ItemDespawnEvent(it, it.getLocation()) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.ItemMergeEvent.class, org.bukkit.event.entity.ItemMergeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Item it && Compat.entity(f.target()) instanceof org.bukkit.entity.Item target
                        ? new org.bukkit.event.entity.ItemMergeEvent(it, target) : null,
                (f, b) -> {});
        // Bukkit EntityTransformEvent: 새 몹은 아직 월드에 없다. 취소하면 옛 몹이 그대로 남는다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityTransformEvent.class, org.bukkit.event.entity.EntityTransformEvent.class,
                f -> {
                    var from = Compat.entity(f.entity());
                    // Paper 는 번개 맞은 돼지에서 이 이벤트를 부르지 않는다(PigZapEvent 뿐이고 처리기 목록이 다르다)
                    if (from instanceof org.bukkit.entity.Pig && f.reason() == org.domi.furnace.api.event.entity.EntityTransformEvent.Reason.LIGHTNING) return null;
                    var to = new java.util.ArrayList<org.bukkit.entity.Entity>();
                    for (var e : f.transformedEntities()) if (Compat.entity(e) != null) to.add(Compat.entity(e));
                    if (from == null || to.isEmpty()) return null;
                    return new org.bukkit.event.entity.EntityTransformEvent(from, to,
                            org.bukkit.event.entity.EntityTransformEvent.TransformReason.valueOf(f.reason().name()));
                },
                (f, b) -> {});
        // Bukkit EntityResurrectEvent: 토템이 없으면 처음부터 취소된 채(취소 상태는 다리가 Bukkit 쪽에 보인다). 손은 없으면 null
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityResurrectEvent.class, org.bukkit.event.entity.EntityResurrectEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity le
                        ? new org.bukkit.event.entity.EntityResurrectEvent(le, f.hand() == null ? null
                                : f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND) : null,
                (f, b) -> {});
        // Bukkit EntityInteractEvent: 플레이어가 아닌 엔티티가 압력판을 밟을 때. 취소하면 누르지 않은 것으로 센다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityInteractEvent.class, org.bukkit.event.entity.EntityInteractEvent.class,
                f -> Compat.entity(f.entity()) != null
                        ? new org.bukkit.event.entity.EntityInteractEvent(Compat.entity(f.entity()), Compat.block(f.world(), f.block())) : null,
                (f, b) -> {});
        // Bukkit EntityShootBowEvent: 발사체는 아직 월드에 없다. force 는 Paper 처럼 발사 속도. 취소하면 발사체를 버린다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityShootBowEvent.class, org.bukkit.event.entity.EntityShootBowEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity shooter && Compat.entity(f.projectile()) instanceof org.bukkit.entity.Entity proj
                        ? new org.bukkit.event.entity.EntityShootBowEvent(shooter, CompatItems.copyOf(f.bow()), CompatItems.copyOf(f.consumable()), proj,
                                hand(f.isMainHand()), f.force(), true) : null,
                (f, b) -> {});
        // Bukkit PlayerBedLeaveEvent: 침대에서 일어남(취소 없음). 스폰 지점 설정 플래그는 1.15 부터 쓰이지 않는다(CraftBukkit 도 true 로 부른다)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerBedLeaveEvent.class, org.bukkit.event.player.PlayerBedLeaveEvent.class,
                f -> new org.bukkit.event.player.PlayerBedLeaveEvent(p(f.player()), Compat.block(f.world(), f.bed()), true), (f, b) -> {});
    }
}
