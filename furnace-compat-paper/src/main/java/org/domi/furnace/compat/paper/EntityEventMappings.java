// 엔티티·플레이어 이벤트 다리 둘째 묶음(차원문, 지점 클릭, 갑옷 거치대, 공기, 보기 시작과 끝 …). Mappings.registerAll 에서 부른다.
package org.domi.furnace.compat.paper;

import org.bukkit.NamespacedKey;
import org.bukkit.PortalType;
import org.bukkit.Registry;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.domi.furnace.api.event.player.PlayerPortalEvent.Cause;

final class EntityEventMappings {

    private EntityEventMappings() {}

    private static Player p(org.domi.furnace.api.entity.Player f) { return Compat.player(f); }

    private static EquipmentSlot hand(boolean main) { return main ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND; }

    private static org.domi.furnace.api.world.Location loc(org.bukkit.Location l) { return l == null ? null : Compat.location(l); }

    private static org.bukkit.Location loc(org.domi.furnace.api.world.Location l) { return l == null ? null : Compat.location(l); }

    static PortalType portalType(Cause c) {
        if (c == Cause.NETHER_PORTAL) return PortalType.NETHER;
        return c == Cause.END_PORTAL ? PortalType.ENDER : c == Cause.END_GATEWAY ? PortalType.END_GATEWAY : PortalType.CUSTOM;
    }

    static void register() {
        portals();
        interact();
        eggsArrowsTrades();
        preSpawns();
        mobs();
        players();
        combatAndDragon();
        // Paper LivingEntity.aiStep: 취소면 from, 바꿨으면 to 로 옮긴다(플레이어 아닌 것만)
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityMoveEvent.class, io.papermc.paper.event.entity.EntityMoveEvent.class,
                f -> !(Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity e) ? null
                        : new io.papermc.paper.event.entity.EntityMoveEvent(e, Compat.location(f.from()), Compat.location(f.to())),
                (f, b) -> {
                    var to = loc(b.getTo());
                    if (!to.equals(f.to())) f.to(to);
                }, (f, b) -> {
                    if (!f.to().equals(loc(b.getTo()))) b.setTo(Compat.location(f.to()));
                });
    }

    private static EntityType type(String id) { return Registry.ENTITY_TYPE.get(NamespacedKey.fromString(id)); }

    private static void eggsArrowsTrades() {
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerEggThrowEvent.class, org.bukkit.event.player.PlayerEggThrowEvent.class,
                f -> !(Compat.entity(f.egg()) instanceof org.bukkit.entity.Egg egg) ? null
                        : new org.bukkit.event.player.PlayerEggThrowEvent(p(f.player()), egg, f.hatching(), (byte) f.hatches(), type(f.hatchType())),
                (f, b) -> {
                    f.hatching(b.isHatching());
                    f.hatches(b.getNumHatches());
                    f.hatchType(b.getHatchingType().getKey().toString());
                }, (f, b) -> {
                    b.setHatching(f.hatching());
                    b.setNumHatches((byte) f.hatches());
                    b.setHatchingType(type(f.hatchType()));
                });
        EventBridge.reg(org.domi.furnace.api.event.entity.ThrownEggHatchEvent.class, com.destroystokyo.paper.event.entity.ThrownEggHatchEvent.class,
                f -> !(Compat.entity(f.entity()) instanceof org.bukkit.entity.Egg egg) ? null
                        : new com.destroystokyo.paper.event.entity.ThrownEggHatchEvent(egg, f.hatching(), (byte) f.hatches(), type(f.hatchType())),
                (f, b) -> {
                    f.hatching(b.isHatching());
                    f.hatches(b.getNumHatches());
                    f.hatchType(b.getHatchingType().getKey().toString());
                }, (f, b) -> {
                    b.setHatching(f.hatching());
                    b.setNumHatches((byte) f.hatches());
                    b.setHatchingType(type(f.hatchType()));
                });
        // Bukkit PlayerPickupArrowEvent 는 PlayerPickupItemEvent 의 처리기 목록을 같이 쓴다. 아이템은 엔티티를 직접 고치므로 되돌릴 것이 없다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerPickupArrowEvent.class, org.bukkit.event.player.PlayerPickupArrowEvent.class,
                f -> Compat.entity(f.item()) instanceof org.bukkit.entity.Item item && Compat.entity(f.arrow()) instanceof org.bukkit.entity.AbstractArrow arrow
                        ? new org.bukkit.event.player.PlayerPickupArrowEvent(p(f.player()), item, arrow) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerInventorySlotChangeEvent.class, io.papermc.paper.event.player.PlayerInventorySlotChangeEvent.class,
                f -> new io.papermc.paper.event.player.PlayerInventorySlotChangeEvent(p(f.player()), f.rawSlot(), CompatItems.copyOf(f.oldItem()), CompatItems.copyOf(f.newItem())),
                (f, b) -> f.triggerAdvancements(b.shouldTriggerAdvancements()), (f, b) -> b.setShouldTriggerAdvancements(f.triggerAdvancements()));
        EventBridge.reg(org.domi.furnace.api.event.entity.VillagerAcquireTradeEvent.class, org.bukkit.event.entity.VillagerAcquireTradeEvent.class,
                f -> !(Compat.entity(f.entity()) instanceof org.bukkit.entity.AbstractVillager v) ? null
                        : new org.bukkit.event.entity.VillagerAcquireTradeEvent(v, new LiveMerchantRecipe(r -> {}, f.recipe())),
                (f, b) -> {
                    if (b.getRecipe().getIngredients().isEmpty()) {   // Paper: 재료 없는 거래로 바꾸면 더하지 않는다
                        f.setCancelled(true);
                        return;
                    }
                    var r = LiveMerchantRecipe.toFurnace(b.getRecipe());
                    if (!r.equals(f.recipe())) f.recipe(r);
                }, (f, b) -> {
                    if (!LiveMerchantRecipe.toFurnace(b.getRecipe()).equals(f.recipe())) b.setRecipe(new LiveMerchantRecipe(r -> {}, f.recipe()));
                });
        EventBridge.reg(org.domi.furnace.api.event.entity.VillagerReplenishTradeEvent.class, org.bukkit.event.entity.VillagerReplenishTradeEvent.class,
                f -> !(Compat.entity(f.entity()) instanceof org.bukkit.entity.AbstractVillager v) ? null
                        : new org.bukkit.event.entity.VillagerReplenishTradeEvent(v, new LiveMerchantRecipe(r -> {}, f.recipe())),
                (f, b) -> {});
    }

    private static org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason(org.domi.furnace.api.event.entity.CreatureSpawnEvent.SpawnReason r) {
        return org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.valueOf(r.name());
    }

    private static org.bukkit.block.Block block(org.domi.furnace.api.entity.Entity at, org.domi.furnace.api.world.BlockPos pos) { return Compat.block(at.location().world(), pos); }

    private static void mobs() {
        EventBridge.reg(org.domi.furnace.api.event.entity.EndermanAttackPlayerEvent.class, com.destroystokyo.paper.event.entity.EndermanAttackPlayerEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Enderman e ? new com.destroystokyo.paper.event.entity.EndermanAttackPlayerEvent(e, p(f.player())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EndermanEscapeEvent.class, com.destroystokyo.paper.event.entity.EndermanEscapeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Enderman e ? new com.destroystokyo.paper.event.entity.EndermanEscapeEvent(e, com.destroystokyo.paper.event.entity.EndermanEscapeEvent.Reason.valueOf(f.reason().name())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityJumpEvent.class, com.destroystokyo.paper.event.entity.EntityJumpEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity e ? new com.destroystokyo.paper.event.entity.EntityJumpEvent(e) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPathfindEvent.class, com.destroystokyo.paper.event.entity.EntityPathfindEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Entity e ? new com.destroystokyo.paper.event.entity.EntityPathfindEvent(e, Compat.location(f.target()), f.targetEntity() == null ? null : Compat.entity(f.targetEntity())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityAddToWorldEvent.class, com.destroystokyo.paper.event.entity.EntityAddToWorldEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Entity e ? new com.destroystokyo.paper.event.entity.EntityAddToWorldEvent(e, Compat.world(f.world())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityRemoveFromWorldEvent.class, com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Entity e ? new com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent(e, Compat.world(f.world())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.ExperienceOrbMergeEvent.class, com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.ExperienceOrb to && Compat.entity(f.source()) instanceof org.bukkit.entity.ExperienceOrb from
                        ? new com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent(to, from) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.SkeletonHorseTrapEvent.class, com.destroystokyo.paper.event.entity.SkeletonHorseTrapEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.SkeletonHorse e ? new com.destroystokyo.paper.event.entity.SkeletonHorseTrapEvent(e,
                        f.eligiblePlayers().stream().map(x -> (org.bukkit.entity.HumanEntity) p(x)).toList()) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.SlimeWanderEvent.class, com.destroystokyo.paper.event.entity.SlimeWanderEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Slime e ? new com.destroystokyo.paper.event.entity.SlimeWanderEvent(e) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.SlimeSwimEvent.class, com.destroystokyo.paper.event.entity.SlimeSwimEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Slime e ? new com.destroystokyo.paper.event.entity.SlimeSwimEvent(e) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.SlimeTargetLivingEntityEvent.class, com.destroystokyo.paper.event.entity.SlimeTargetLivingEntityEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Slime e && Compat.entity(f.target()) instanceof org.bukkit.entity.LivingEntity to
                        ? new com.destroystokyo.paper.event.entity.SlimeTargetLivingEntityEvent(e, to) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.SlimeChangeDirectionEvent.class, com.destroystokyo.paper.event.entity.SlimeChangeDirectionEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Slime e ? new com.destroystokyo.paper.event.entity.SlimeChangeDirectionEvent(e, f.newYaw()) : null, (f, b) -> f.newYaw(b.getNewYaw()), (f, b) -> b.setNewYaw(f.newYaw()));
        EventBridge.reg(org.domi.furnace.api.event.entity.SlimeSplitEvent.class, org.bukkit.event.entity.SlimeSplitEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Slime e ? new org.bukkit.event.entity.SlimeSplitEvent(e, f.count()) : null, (f, b) -> f.count(b.getCount()), (f, b) -> b.setCount(f.count()));
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityInsideBlockEvent.class, io.papermc.paper.event.entity.EntityInsideBlockEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Entity e ? new io.papermc.paper.event.entity.EntityInsideBlockEvent(e, block(f.entity(), f.block())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityDropItemEvent.class, org.bukkit.event.entity.EntityDropItemEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e != null && Compat.entity(f.item()) instanceof org.bukkit.entity.Item item ? new org.bukkit.event.entity.EntityDropItemEvent(e, item) : null;
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.SheepRegrowWoolEvent.class, org.bukkit.event.entity.SheepRegrowWoolEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Sheep e ? new org.bukkit.event.entity.SheepRegrowWoolEvent(e) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleBlockCollisionEvent.class, org.bukkit.event.vehicle.VehicleBlockCollisionEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v ? new org.bukkit.event.vehicle.VehicleBlockCollisionEvent(v, block(f.vehicle(), f.block()),
                        new org.bukkit.util.Vector(f.velocity().x(), f.velocity().y(), f.velocity().z())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.vehicle.VehicleEntityCollisionEvent.class, org.bukkit.event.vehicle.VehicleEntityCollisionEvent.class,
                f -> Compat.entity(f.vehicle()) instanceof org.bukkit.entity.Vehicle v ? new org.bukkit.event.vehicle.VehicleEntityCollisionEvent(v, Compat.entity(f.entity())) : null, (f, b) -> {});
    }

    private static org.bukkit.block.Sign sign(org.domi.furnace.api.event.player.PlayerOpenSignEvent f) { return block(f.player(), f.sign()).getState() instanceof org.bukkit.block.Sign s ? s : null; }

    private static org.bukkit.block.sign.Side side(org.domi.furnace.api.event.player.PlayerOpenSignEvent f) { return f.front() ? org.bukkit.block.sign.Side.FRONT : org.bukkit.block.sign.Side.BACK; }

    private static void players() {
        // Paper PlayerAdvancements.award: 조건을 채운 뒤, 취소면 되돌린다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerAdvancementCriterionGrantEvent.class, com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent(p(f.player()), new org.bukkit.craftbukkit.advancement.CraftAdvancement(f.advancement()), f.criterion()),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerReadyArrowEvent.class, com.destroystokyo.paper.event.player.PlayerReadyArrowEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerReadyArrowEvent(p(f.player()), CompatItems.copyOf(f.bow()), CompatItems.copyOf(f.arrow())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerFlowerPotManipulateEvent.class, io.papermc.paper.event.player.PlayerFlowerPotManipulateEvent.class,
                f -> new io.papermc.paper.event.player.PlayerFlowerPotManipulateEvent(p(f.player()), block(f.player(), f.flowerpot()), CompatItems.copyOf(f.item()), f.placing()), (f, b) -> {});
        // Paper SignBlock.openTextEdit: PlayerOpenSignEvent 다음에, 막히지 않았으면 Bukkit PlayerSignOpenEvent
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerOpenSignEvent.class, io.papermc.paper.event.player.PlayerOpenSignEvent.class,
                f -> {
                    var s = sign(f);
                    return s == null ? null : new io.papermc.paper.event.player.PlayerOpenSignEvent(p(f.player()), s, side(f), io.papermc.paper.event.player.PlayerOpenSignEvent.Cause.valueOf(f.cause().name()));
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerOpenSignEvent.class, org.bukkit.event.player.PlayerSignOpenEvent.class,
                f -> {
                    var s = f.isCancelled() ? null : sign(f);
                    return s == null ? null : new org.bukkit.event.player.PlayerSignOpenEvent(p(f.player()), s, side(f), org.bukkit.event.player.PlayerSignOpenEvent.Cause.valueOf(f.cause().name()));
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerPickItemEvent.class, io.papermc.paper.event.player.PlayerPickItemEvent.class,
                f -> f.block() != null
                        ? new io.papermc.paper.event.player.PlayerPickBlockEvent(p(f.player()), block(f.player(), f.block()), f.includeData(), f.targetSlot(), f.sourceSlot())
                        : new io.papermc.paper.event.player.PlayerPickEntityEvent(p(f.player()), Compat.entity(f.entity()), f.includeData(), f.targetSlot(), f.sourceSlot()),
                (f, b) -> {
                    f.targetSlot(b.getTargetSlot());
                    f.sourceSlot(b.getSourceSlot());
                }, (f, b) -> {
                    b.setTargetSlot(f.targetSlot());
                    b.setSourceSlot(f.sourceSlot());
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerCustomClickEvent.class, io.papermc.paper.event.player.PlayerCustomClickEvent.class,
                f -> org.domi.furnace.compat.paper.dialog.CustomClicks.event(p(f.player()), f.id(), f.payload()), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PrePlayerAttackEntityEvent.class, io.papermc.paper.event.player.PrePlayerAttackEntityEvent.class,
                f -> new io.papermc.paper.event.player.PrePlayerAttackEntityEvent(p(f.player()), Compat.entity(f.attacked()), f.willAttack()), (f, b) -> {});
    }

    private static void preSpawns() {
        EventBridge.reg(org.domi.furnace.api.event.entity.PreCreatureSpawnEvent.class, com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent.class,
                f -> new com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent(Compat.location(f.location()), type(f.type()), reason(f.reason())),
                (f, b) -> f.abortSpawn(b.shouldAbortSpawn()), (f, b) -> b.setShouldAbortSpawn(f.abortSpawn()));
        EventBridge.reg(org.domi.furnace.api.event.entity.PreSpawnerSpawnEvent.class, com.destroystokyo.paper.event.entity.PreSpawnerSpawnEvent.class,
                f -> new com.destroystokyo.paper.event.entity.PreSpawnerSpawnEvent(Compat.location(f.location()), type(f.type()), Compat.location(f.spawner())),
                (f, b) -> f.abortSpawn(b.shouldAbortSpawn()), (f, b) -> b.setShouldAbortSpawn(f.abortSpawn()));
        EventBridge.reg(org.domi.furnace.api.event.entity.PhantomPreSpawnEvent.class, com.destroystokyo.paper.event.entity.PhantomPreSpawnEvent.class,
                f -> new com.destroystokyo.paper.event.entity.PhantomPreSpawnEvent(Compat.location(f.location()), Compat.entity(f.target()), reason(f.reason())),
                (f, b) -> f.abortSpawn(b.shouldAbortSpawn()), (f, b) -> b.setShouldAbortSpawn(f.abortSpawn()));
    }

    private static void portals() {
        // Paper ServerPlayer.callPortalEvent: 지옥문과 엔드로 가는 문. 엔드 관문(PlayerTeleportEndGatewayEvent)과 엔드에서 나가는 문(PlayerRespawnEvent)은
        // 도착 자리가 없는 Furnace 이벤트(to == null)라 부르지 않는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerPortalEvent.class, org.bukkit.event.player.PlayerPortalEvent.class,
                f -> f.to() == null ? null : new org.bukkit.event.player.PlayerPortalEvent(p(f.player()), Compat.location(f.from()), Compat.location(f.to()),
                        f.cause() == Cause.NETHER_PORTAL ? PlayerTeleportEvent.TeleportCause.NETHER_PORTAL : PlayerTeleportEvent.TeleportCause.END_PORTAL,
                        f.searchRadius(), f.canCreatePortal(), f.creationRadius()),
                (f, b) -> {
                    var to = loc(b.getTo());
                    if (!java.util.Objects.equals(to, f.to())) f.to(to);
                    f.searchRadius(b.getSearchRadius());
                    f.canCreatePortal(b.getCanCreatePortal());
                    f.creationRadius(b.getCreationRadius());
                }, (f, b) -> {
                    if (f.to() != null && !f.to().equals(loc(b.getTo()))) b.setTo(Compat.location(f.to()));
                    b.setSearchRadius(f.searchRadius());
                    b.setCanCreatePortal(f.canCreatePortal());
                    b.setCreationRadius(f.creationRadius());
                });
        // Paper Entity.callPortalEvent
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPortalEvent.class, org.bukkit.event.entity.EntityPortalEvent.class,
                f -> {
                    var e = f.to() == null ? null : Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.EntityPortalEvent(e, Compat.location(f.from()), Compat.location(f.to()),
                            f.searchRadius(), f.canCreatePortal(), f.creationRadius(), portalType(f.cause()));
                }, (f, b) -> {
                    var to = loc(b.getTo());
                    if (!java.util.Objects.equals(to, f.to())) f.to(to);
                    f.searchRadius(b.getSearchRadius());
                    f.canCreatePortal(b.getCanCreatePortal());
                    f.creationRadius(b.getCreationRadius());
                }, (f, b) -> {
                    if (!java.util.Objects.equals(f.to(), loc(b.getTo()))) b.setTo(loc(f.to()));
                    b.setSearchRadius(f.searchRadius());
                    b.setCanCreatePortal(f.canCreatePortal());
                    b.setCreationRadius(f.creationRadius());
                });
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPortalEnterEvent.class, org.bukkit.event.entity.EntityPortalEnterEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.EntityPortalEnterEvent(e, Compat.location(f.location()), portalType(f.cause()));
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPortalReadyEvent.class, io.papermc.paper.event.entity.EntityPortalReadyEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new io.papermc.paper.event.entity.EntityPortalReadyEvent(e, f.targetWorld() == null ? null : Compat.world(f.targetWorld()), PortalType.NETHER);
                }, (f, b) -> {
                    var w = b.getTargetWorld();
                    f.targetWorld(w == null ? null : Compat.dimension(w));
                }, (f, b) -> b.setTargetWorld(f.targetWorld() == null ? null : Compat.world(f.targetWorld())));
    }

    private static void interact() {
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerInteractAtEntityEvent.class, org.bukkit.event.player.PlayerInteractAtEntityEvent.class,
                f -> new org.bukkit.event.player.PlayerInteractAtEntityEvent(p(f.player()), Compat.entity(f.target()),
                        new org.bukkit.util.Vector(f.position().x(), f.position().y(), f.position().z()), hand(f.isMainHand())),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerArmorStandManipulateEvent.class, org.bukkit.event.player.PlayerArmorStandManipulateEvent.class,
                f -> !(Compat.entity(f.stand()) instanceof org.bukkit.entity.ArmorStand stand) ? null
                        : new org.bukkit.event.player.PlayerArmorStandManipulateEvent(p(f.player()), stand, CompatItems.copyOf(f.playerItem()), CompatItems.copyOf(f.standItem()),
                                EquipmentSlot.values()[f.slot().ordinal()], hand(f.isMainHand())),
                (f, b) -> {});
        // Paper Entity.setAirSupply: 새 공기 값을 되돌려 쓴다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityAirChangeEvent.class, org.bukkit.event.entity.EntityAirChangeEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new org.bukkit.event.entity.EntityAirChangeEvent(e, f.amount());
                }, (f, b) -> f.amount(b.getAmount()), (f, b) -> b.setAmount(f.amount()));
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerTrackEntityEvent.class, io.papermc.paper.event.player.PlayerTrackEntityEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new io.papermc.paper.event.player.PlayerTrackEntityEvent(p(f.player()), e);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerUntrackEntityEvent.class, io.papermc.paper.event.player.PlayerUntrackEntityEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new io.papermc.paper.event.player.PlayerUntrackEntityEvent(p(f.player()), e);
                }, (f, b) -> {});
    }

    private static void combatAndDragon() {
        EventBridge.reg(org.domi.furnace.api.event.entity.WitchThrowPotionEvent.class, com.destroystokyo.paper.event.entity.WitchThrowPotionEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Witch w && Compat.entity(f.target()) instanceof org.bukkit.entity.LivingEntity to
                        ? new com.destroystokyo.paper.event.entity.WitchThrowPotionEvent(w, to, f.potion() == null ? null : CompatItems.copyOf(f.potion())) : null,
                (f, b) -> {
                    var now = b.getPotion() == null ? null : CompatItems.toFurnace(b.getPotion());
                    if (!java.util.Objects.equals(now, f.potion())) f.potion(now);
                },
                (f, b) -> b.setPotion(f.potion() == null ? null : CompatItems.copyOf(f.potion())));
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityDyeEvent.class, io.papermc.paper.event.entity.EntityDyeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Entity e ? new io.papermc.paper.event.entity.EntityDyeEvent(e, org.bukkit.DyeColor.getByWoolData((byte) f.color()), p(f.player())) : null, (f, b) -> f.color(b.getColor().getWoolData()), (f, b) -> b.setColor(org.bukkit.DyeColor.getByWoolData((byte) f.color())));
        EventBridge.reg(org.domi.furnace.api.event.entity.WardenAngerChangeEvent.class, io.papermc.paper.event.entity.WardenAngerChangeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Warden e ? new io.papermc.paper.event.entity.WardenAngerChangeEvent(e, Compat.entity(f.target()), f.oldAnger(), f.newAnger()) : null, (f, b) -> f.newAnger(b.getNewAnger()), (f, b) -> b.setNewAnger(f.newAnger()));
        EventBridge.reg(org.domi.furnace.api.event.entity.PufferFishStateChangeEvent.class, io.papermc.paper.event.entity.PufferFishStateChangeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.PufferFish e ? new io.papermc.paper.event.entity.PufferFishStateChangeEvent(e, f.newPuffState()) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.ShulkerDuplicateEvent.class, io.papermc.paper.event.entity.ShulkerDuplicateEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Shulker e && Compat.entity(f.parent()) instanceof org.bukkit.entity.Shulker x ? new io.papermc.paper.event.entity.ShulkerDuplicateEvent(e, x) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.TameableDeathMessageEvent.class, io.papermc.paper.event.entity.TameableDeathMessageEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Tameable e ? new io.papermc.paper.event.entity.TameableDeathMessageEvent(e, AdventureBridge.component(f.deathMessage())) : null, (f, b) -> { if (!java.util.Objects.equals(b.deathMessage(), AdventureBridge.component(f.deathMessage()))) f.deathMessage(AdventureBridge.text(b.deathMessage())); }, (f, b) -> b.deathMessage(AdventureBridge.component(f.deathMessage())));
        EventBridge.reg(org.domi.furnace.api.event.entity.ElderGuardianAppearanceEvent.class, io.papermc.paper.event.entity.ElderGuardianAppearanceEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.ElderGuardian e ? new io.papermc.paper.event.entity.ElderGuardianAppearanceEvent(e, p(f.affectedPlayer())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityLoadCrossbowEvent.class, io.papermc.paper.event.entity.EntityLoadCrossbowEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity e ? new io.papermc.paper.event.entity.EntityLoadCrossbowEvent(e, CompatItems.copyOf(f.crossbow()), hand(f.hand() == org.domi.furnace.api.entity.Hand.MAIN_HAND)) : null, (f, b) -> f.consumeItem(b.shouldConsumeItem()), (f, b) -> b.setConsumeItem(f.consumeItem()));
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityEnterBlockEvent.class, org.bukkit.event.entity.EntityEnterBlockEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Entity e ? new org.bukkit.event.entity.EntityEnterBlockEvent(e, block(f.entity(), f.block())) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.TurtleGoHomeEvent.class, com.destroystokyo.paper.event.entity.TurtleGoHomeEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Turtle e ? new com.destroystokyo.paper.event.entity.TurtleGoHomeEvent(e) : null, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EnderDragonFireballHitEvent.class, com.destroystokyo.paper.event.entity.EnderDragonFireballHitEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.DragonFireball e && Compat.entity(f.cloud()) instanceof org.bukkit.entity.AreaEffectCloud cloud
                        ? new com.destroystokyo.paper.event.entity.EnderDragonFireballHitEvent(e,
                                f.targets().stream().map(x -> (org.bukkit.entity.LivingEntity) Compat.entity(x)).toList(), cloud) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EnderDragonFlameEvent.class, com.destroystokyo.paper.event.entity.EnderDragonFlameEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.EnderDragon e && Compat.entity(f.cloud()) instanceof org.bukkit.entity.AreaEffectCloud x ? new com.destroystokyo.paper.event.entity.EnderDragonFlameEvent(e, x) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.EnderDragonShootFireballEvent.class, com.destroystokyo.paper.event.entity.EnderDragonShootFireballEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.EnderDragon e && Compat.entity(f.fireball()) instanceof org.bukkit.entity.DragonFireball x ? new com.destroystokyo.paper.event.entity.EnderDragonShootFireballEvent(e, x) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerNameEntityEvent.class, io.papermc.paper.event.player.PlayerNameEntityEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity e
                        ? new io.papermc.paper.event.player.PlayerNameEntityEvent(p(f.player()), e, AdventureBridge.component(f.name()), f.persistent()) : null,
                (f, b) -> {
                    if (b.getEntity() instanceof org.bukkit.craftbukkit.entity.CraftEntity c) f.entity(c.furnaceHandle());
                    if (!java.util.Objects.equals(b.getName(), AdventureBridge.component(f.name()))) f.name(AdventureBridge.text(b.getName()));
                    f.persistent(b.isPersistent());
                },
                (f, b) -> {
                    b.setName(AdventureBridge.component(f.name()));
                    if (Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity e) b.setEntity(e);
                    b.setPersistent(f.persistent());
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerShieldDisableEvent.class, io.papermc.paper.event.player.PlayerShieldDisableEvent.class,
                f -> new io.papermc.paper.event.player.PlayerShieldDisableEvent(p(f.player()), f.damager() == null ? null : Compat.entity(f.damager()), f.cooldown()),
                (f, b) -> f.cooldown(b.getCooldown()), (f, b) -> b.setCooldown(f.cooldown()));
        // Paper ServerPlayer.updateOptions: 새 값 묶음. 바뀌었는가는 이벤트가 지금 값(getClientOption)과 견준다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerClientOptionsChangeEvent.class, com.destroystokyo.paper.event.player.PlayerClientOptionsChangeEvent.class,
                f -> {
                    var m = new java.util.HashMap<com.destroystokyo.paper.ClientOption<?>, Object>();
                    m.put(com.destroystokyo.paper.ClientOption.LOCALE, f.locale());
                    m.put(com.destroystokyo.paper.ClientOption.VIEW_DISTANCE, f.viewDistance());
                    m.put(com.destroystokyo.paper.ClientOption.CHAT_VISIBILITY, f.chatVisibility() == 1 ? com.destroystokyo.paper.ClientOption.ChatVisibility.SYSTEM
                            : f.chatVisibility() == 2 ? com.destroystokyo.paper.ClientOption.ChatVisibility.HIDDEN : com.destroystokyo.paper.ClientOption.ChatVisibility.FULL);
                    m.put(com.destroystokyo.paper.ClientOption.CHAT_COLORS_ENABLED, f.chatColors());
                    m.put(com.destroystokyo.paper.ClientOption.SKIN_PARTS, new com.destroystokyo.paper.PaperSkinParts(f.skinParts()));
                    m.put(com.destroystokyo.paper.ClientOption.MAIN_HAND, f.rightHanded() ? org.bukkit.inventory.MainHand.RIGHT : org.bukkit.inventory.MainHand.LEFT);
                    m.put(com.destroystokyo.paper.ClientOption.ALLOW_SERVER_LISTINGS, f.allowsListing());
                    m.put(com.destroystokyo.paper.ClientOption.TEXT_FILTERING_ENABLED, f.textFiltering());
                    m.put(com.destroystokyo.paper.ClientOption.PARTICLE_VISIBILITY, com.destroystokyo.paper.ClientOption.ParticleVisibility.values()[f.particleStatus()]);
                    return new com.destroystokyo.paper.event.player.PlayerClientOptionsChangeEvent(p(f.player()), m);
                }, (f, b) -> {});
        // Paper 는 바꾸기 전의 손(getMainArm)을 싣는다
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerChangedMainHandEvent.class, org.bukkit.event.player.PlayerChangedMainHandEvent.class,
                f -> new org.bukkit.event.player.PlayerChangedMainHandEvent(p(f.player()), f.rightHanded() ? org.bukkit.inventory.MainHand.LEFT : org.bukkit.inventory.MainHand.RIGHT),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerNaturallySpawnCreaturesEvent.class, com.destroystokyo.paper.event.entity.PlayerNaturallySpawnCreaturesEvent.class,
                f -> {
                    var event = new com.destroystokyo.paper.event.entity.PlayerNaturallySpawnCreaturesEvent(p(f.player()), (byte) f.spawnRadius());
                    ((org.bukkit.craftbukkit.entity.CraftPlayer) event.getPlayer()).getHandle().playerNaturallySpawnedEvent = event;   // Paper 처럼 플레이어에 걸어 둔다
                    return event;
                },
                (f, b) -> f.spawnRadius(b.getSpawnRadius()), (f, b) -> b.setSpawnRadius((byte) f.spawnRadius()));
    }
}
