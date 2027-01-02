// 블록·월드 쪽 Paper/Bukkit 이벤트 다리(수요순 발사 갈래). 서버가 새로 내는 Furnace 이벤트를 Bukkit 이벤트로 잇는다.
package org.domi.furnace.compat.paper;

import java.util.Objects;
import org.bukkit.block.sign.Side;

final class BlockWorldMappings {

    private BlockWorldMappings() {}

    static void register() {
        // SignChangeEvent: Paper SignBlockEntity.setMessages 뒤 적용 전에 불린다. 취소하면 글 그대로, 바뀐 줄만 반영(Objects.equals 비교).
        EventBridge.reg(org.domi.furnace.api.event.block.SignChangeEvent.class, org.bukkit.event.block.SignChangeEvent.class,
                f -> {
                    var lines = new java.util.ArrayList<net.kyori.adventure.text.Component>();
                    for (int i = 0; i < f.lines().size(); i++) lines.add(AdventureBridge.component(f.line(i)));
                    return new org.bukkit.event.block.SignChangeEvent(Compat.block(f.world(), f.pos()), Compat.player(f.player()), lines,
                            f.front() ? Side.FRONT : Side.BACK);
                },
                (f, b) -> {
                    var e = (org.bukkit.event.block.SignChangeEvent) b;
                    for (int i = 0; i < e.lines().size(); i++) {
                        var now = e.line(i);
                        if (!Objects.equals(AdventureBridge.component(f.line(i)), now)) f.line(i, now == null ? null : AdventureBridge.text(now));
                    }
                });
        // BlockDamageEvent: 부수는 속도를 정한 뒤. 처리기가 instaBreak 를 바꿀 수 있고 취소하면 부수기가 시작되지 않는다. 면은 Paper 처럼 실린다.
        EventBridge.reg(org.domi.furnace.api.event.block.BlockDamageEvent.class, org.bukkit.event.block.BlockDamageEvent.class,
                f -> new org.bukkit.event.block.BlockDamageEvent(Compat.player(f.player()), Compat.block(f.world(), f.pos()),
                        Mappings.face(f.face()), CompatItems.copyOf(f.item()), f.instaBreak()),
                (f, b) -> { if (b.getInstaBreak() != f.instaBreak()) f.setInstaBreak(b.getInstaBreak()); },
                (f, b) -> { if (b.getInstaBreak() != f.instaBreak()) b.setInstaBreak(f.instaBreak()); });
        EventBridge.reg(org.domi.furnace.api.event.block.BlockDamageAbortEvent.class, org.bukkit.event.block.BlockDamageAbortEvent.class,
                f -> new org.bukkit.event.block.BlockDamageAbortEvent(Compat.player(f.player()), Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.item())),
                (f, b) -> {});
        // BlockDispenseEvent(기본 던지기): 아이템·속도를 처리기가 바꿀 수 있고 취소하면 던지지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.block.BlockDispenseEvent.class, org.bukkit.event.block.BlockDispenseEvent.class,
                f -> new org.bukkit.event.block.BlockDispenseEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.item()),
                        new org.bukkit.util.Vector(f.velocityX(), f.velocityY(), f.velocityZ())),
                (f, b) -> {
                    var item = CompatItems.toFurnace(b.getItem());
                    if (!item.equals(f.item())) f.setItem(item);
                    var v = b.getVelocity();
                    if (v.getX() != f.velocityX() || v.getY() != f.velocityY() || v.getZ() != f.velocityZ()) f.setVelocity(v.getX(), v.getY(), v.getZ());
                });
        // StructureGrowEvent(묘목 자연 성장): 놓일 블록 상태 목록을 Bukkit BlockState 로 보이고, 처리기가 빼거나 바꾼 목록을 되돌려 쓴다.
        EventBridge.reg(org.domi.furnace.api.event.world.StructureGrowEvent.class, org.bukkit.event.world.StructureGrowEvent.class,
                f -> {
                    var world = Compat.world(f.world());
                    if (world == null) return null;
                    var states = new java.util.ArrayList<org.bukkit.block.BlockState>();
                    for (var s : f.blocks()) states.add(new org.bukkit.craftbukkit.block.CraftBlockState(s.world(), s.pos(), CompatBlockData.of(s.data())));
                    return new org.bukkit.event.world.StructureGrowEvent(new org.bukkit.Location(world, f.origin().x(), f.origin().y(), f.origin().z()),
                            org.bukkit.TreeType.valueOf(f.treeType()), f.bonemeal(), f.player() == null ? null : Compat.player(f.player()), states);
                },
                (f, b) -> {
                    var now = new java.util.ArrayList<org.domi.furnace.api.world.BlockSnapshot>();
                    for (var st : b.getBlocks()) {
                        now.add(new org.domi.furnace.api.world.BlockSnapshot(f.world(),
                                new org.domi.furnace.api.world.BlockPos(st.getX(), st.getY(), st.getZ()), ((org.bukkit.craftbukkit.block.data.CraftBlockData) st.getBlockData()).furnace()));
                    }
                    if (!now.equals(f.blocks())) f.setBlocks(now);
                });
        // WorldSaveEvent: 월드 저장 시작.
        EventBridge.reg(org.domi.furnace.api.event.world.WorldSaveEvent.class, org.bukkit.event.world.WorldSaveEvent.class,
                f -> Compat.world(f.world()) == null ? null : new org.bukkit.event.world.WorldSaveEvent(Compat.world(f.world())), (f, b) -> {});
        // SpawnChangeEvent: 월드 스폰이 바뀐 직후(이전 위치가 따라온다).
        EventBridge.reg(org.domi.furnace.api.event.world.SpawnChangeEvent.class, org.bukkit.event.world.SpawnChangeEvent.class,
                f -> Compat.world(f.world()) == null ? null : new org.bukkit.event.world.SpawnChangeEvent(Compat.world(f.world()), Compat.location(f.previousLocation())),
                (f, b) -> {});
        // ChunkPopulateEvent: 새 청크의 엔티티까지 불러온 직후.
        EventBridge.reg(org.domi.furnace.api.event.world.ChunkPopulateEvent.class, org.bukkit.event.world.ChunkPopulateEvent.class,
                f -> new org.bukkit.event.world.ChunkPopulateEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ())),
                (f, b) -> {});
        // Paper PlayerChunkLoadEvent·PlayerChunkUnloadEvent: 청크 패킷을 보낸 바로 뒤, 더 보지 않게 된 바로 뒤.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerChunkLoadEvent.class, io.papermc.paper.event.packet.PlayerChunkLoadEvent.class,
                f -> new io.papermc.paper.event.packet.PlayerChunkLoadEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ()),
                        Compat.player(f.player())),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerChunkUnloadEvent.class, io.papermc.paper.event.packet.PlayerChunkUnloadEvent.class,
                f -> new io.papermc.paper.event.packet.PlayerChunkUnloadEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ()),
                        Compat.player(f.player())),
                (f, b) -> {});
        StructureMappings.register();
        // EntitiesLoadEvent: 그 청크의 엔티티가 다 불러와진 직후(비어 있어도).
        EventBridge.reg(org.domi.furnace.api.event.world.EntitiesLoadEvent.class, org.bukkit.event.world.EntitiesLoadEvent.class,
                f -> {
                    var list = new java.util.ArrayList<org.bukkit.entity.Entity>();
                    for (var e : f.entities()) list.add(Compat.entity(e));
                    return new org.bukkit.event.world.EntitiesLoadEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ()), list);
                },
                (f, b) -> {});
        // EntitiesUnloadEvent: 청크가 내려가기 전(비어 있어도).
        EventBridge.reg(org.domi.furnace.api.event.world.EntitiesUnloadEvent.class, org.bukkit.event.world.EntitiesUnloadEvent.class,
                f -> {
                    var list = new java.util.ArrayList<org.bukkit.entity.Entity>();
                    for (var e : f.entities()) list.add(Compat.entity(e));
                    return new org.bukkit.event.world.EntitiesUnloadEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ()), list);
                },
                (f, b) -> {});
        // Paper TargetHitEvent(ProjectileHitEvent 하위): 과녁 블록이 신호를 켜기 앞. 세기를 바꿀 수 있고 취소하면 켜지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.block.TargetHitEvent.class, io.papermc.paper.event.block.TargetHitEvent.class,
                f -> Compat.entity(f.projectile()) instanceof org.bukkit.entity.Projectile pr
                        ? new io.papermc.paper.event.block.TargetHitEvent(pr, Compat.block(f.world(), f.pos()), Mappings.face(f.face()), f.signalStrength()) : null,
                (f, b) -> f.setSignalStrength(b.getSignalStrength()));
        // Paper DragonEggFormEvent(BlockFormEvent 하위, 처리기 목록이 따로): 이미 잡은 적이 있으면 취소된 채 온다. 취소 여부가 오간다.
        EventBridge.reg(org.domi.furnace.api.event.block.DragonEggFormEvent.class, io.papermc.paper.event.block.DragonEggFormEvent.class,
                f -> {
                    var e = new io.papermc.paper.event.block.DragonEggFormEvent(Compat.block(f.world(), f.pos()),
                            BlockStateSnapshots.of(f.world(), f.pos(), f.newData()), new org.bukkit.craftbukkit.boss.CraftDragonBattle(f.world()));
                    e.setCancelled(f.isCancelled());
                    return e;
                },
                (f, b) -> {});
        // BellRingEvent(Paper 는 deprecated 하위 클래스를 만들어 부른다, 처리기 목록은 Bukkit 것): 취소하면 울리지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.block.BellRingEvent.class, org.bukkit.event.block.BellRingEvent.class,
                f -> new io.papermc.paper.event.block.BellRingEvent(Compat.block(f.world(), f.pos()), Mappings.face(f.direction()),
                        f.entity() == null ? null : Compat.entity(f.entity())),
                (f, b) -> {});
        // BellResonateEvent: 빛나게 할 습격자 목록(빼면 빛나지 않는다).
        EventBridge.reg(org.domi.furnace.api.event.block.BellResonateEvent.class, org.bukkit.event.block.BellResonateEvent.class,
                f -> {
                    var list = new java.util.ArrayList<org.bukkit.entity.LivingEntity>();
                    for (var e : f.resonated()) if (Compat.entity(e) instanceof org.bukkit.entity.LivingEntity le) list.add(le);
                    return new org.bukkit.event.block.BellResonateEvent(Compat.block(f.world(), f.pos()), list);
                },
                (f, b) -> {
                    var keep = new java.util.ArrayList<org.domi.furnace.api.entity.Entity>();
                    for (var le : b.getResonatedEntities()) if (le instanceof org.bukkit.craftbukkit.entity.CraftEntity ce) keep.add(ce.furnaceHandle());
                    f.resonated().clear();
                    f.resonated().addAll(keep);
                });
        // Paper BellRevealRaiderEvent: 습격자 하나마다, 취소하면 그 습격자만 빛나지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.block.BellRevealRaiderEvent.class, io.papermc.paper.event.block.BellRevealRaiderEvent.class,
                f -> Compat.entity(f.raider()) instanceof org.bukkit.entity.Raider r
                        ? new io.papermc.paper.event.block.BellRevealRaiderEvent(Compat.block(f.world(), f.pos()), r) : null,
                (f, b) -> {});
        // Paper BlockBreakBlockEvent: 물·피스톤이 블록을 부술 때 드롭 목록·경험치를 처리기가 바꾼다.
        EventBridge.reg(org.domi.furnace.api.event.block.BlockBreakBlockEvent.class, io.papermc.paper.event.block.BlockBreakBlockEvent.class,
                f -> {
                    var drops = new java.util.ArrayList<org.bukkit.inventory.ItemStack>(f.drops().size());
                    for (var d : f.drops()) drops.add(CompatItems.copyOf(d));
                    var ev = new io.papermc.paper.event.block.BlockBreakBlockEvent(Compat.block(f.world(), f.pos()), Compat.block(f.world(), f.source()), drops);
                    ev.setExpToDrop(f.expToDrop());
                    return ev;
                },
                (f, b) -> {
                    var keep = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>(b.getDrops().size());
                    for (var d : b.getDrops()) keep.add(CompatItems.toFurnace(d));
                    f.drops().clear();
                    f.drops().addAll(keep);
                    f.setExpToDrop(b.getExpToDrop());
                });
        // Paper BlockPreDispenseEvent·BlockFailedDispenseEvent(발사기 내보내기 직전·실패 소리 직전)
        EventBridge.reg(org.domi.furnace.api.event.block.BlockPreDispenseEvent.class, io.papermc.paper.event.block.BlockPreDispenseEvent.class,
                f -> new io.papermc.paper.event.block.BlockPreDispenseEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.item()), f.slot()),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockFailedDispenseEvent.class, io.papermc.paper.event.block.BlockFailedDispenseEvent.class,
                f -> new io.papermc.paper.event.block.BlockFailedDispenseEvent(Compat.block(f.world(), f.pos())),
                (f, b) -> f.setPlayEffect(b.shouldPlayEffect()));
        // BlockDispenseArmorEvent(Bukkit BlockDispenseEvent 하위): 입을 생물과 아이템. 처리기가 아이템을 바꿀 수 있다.
        EventBridge.reg(org.domi.furnace.api.event.block.BlockDispenseArmorEvent.class, org.bukkit.event.block.BlockDispenseArmorEvent.class,
                f -> Compat.entity(f.target()) instanceof org.bukkit.entity.LivingEntity le
                        ? new org.bukkit.event.block.BlockDispenseArmorEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.item()), le) : null,
                (f, b) -> {
                    var item = CompatItems.toFurnace(b.getItem());
                    if (!item.equals(f.item())) f.setItem(item);
                },
                (f, b) -> { if (!CompatItems.toFurnace(b.getItem()).equals(f.item())) b.setItem(CompatItems.copyOf(f.item())); });
        // BlockFertilizeEvent(뼛가루 성장): 나무면 StructureGrowEvent 와 같은 목록. 그 이벤트가 취소됐으면 취소된 채 불린다.
        EventBridge.reg(org.domi.furnace.api.event.block.BlockFertilizeEvent.class, org.bukkit.event.block.BlockFertilizeEvent.class,
                f -> {
                    var states = new java.util.ArrayList<org.bukkit.block.BlockState>();
                    for (var sn : f.blocks()) states.add(new org.bukkit.craftbukkit.block.CraftBlockState(sn.world(), sn.pos(), CompatBlockData.of(sn.data())));
                    var e = new org.bukkit.event.block.BlockFertilizeEvent(Compat.block(f.world(), f.pos()), f.player() == null ? null : Compat.player(f.player()), states);
                    e.setCancelled(f.isCancelled());
                    return e;
                },
                (f, b) -> {
                    var now = new java.util.ArrayList<org.domi.furnace.api.world.BlockSnapshot>();
                    for (var st : b.getBlocks()) {
                        now.add(new org.domi.furnace.api.world.BlockSnapshot(f.world(),
                                new org.domi.furnace.api.world.BlockPos(st.getX(), st.getY(), st.getZ()), ((org.bukkit.craftbukkit.block.data.CraftBlockData) st.getBlockData()).furnace()));
                    }
                    if (!now.equals(f.blocks())) f.setBlocks(now);
                });
        // SpongeAbsorbEvent: 목록은 고칠 수 있다(Paper)
        EventBridge.reg(org.domi.furnace.api.event.block.SpongeAbsorbEvent.class, org.bukkit.event.block.SpongeAbsorbEvent.class,
                f -> {
                    var states = new java.util.ArrayList<org.bukkit.block.BlockState>();
                    for (var sn : f.blocks()) states.add(new org.bukkit.craftbukkit.block.CraftBlockState(sn.world(), sn.pos(), CompatBlockData.of(sn.data())));
                    return new org.bukkit.event.block.SpongeAbsorbEvent(Compat.block(f.world(), f.pos()), states);
                },
                (f, b) -> {
                    var now = new java.util.ArrayList<org.domi.furnace.api.world.BlockSnapshot>();
                    for (var st : b.getBlocks()) {
                        now.add(new org.domi.furnace.api.world.BlockSnapshot(f.world(),
                                new org.domi.furnace.api.world.BlockPos(st.getX(), st.getY(), st.getZ()), ((org.bukkit.craftbukkit.block.data.CraftBlockData) st.getBlockData()).furnace()));
                    }
                    if (!now.equals(f.blocks())) f.setBlocks(now);
                });
        // BlockCanBuildEvent: setBuildable 로 결과를 뒤집는다
        EventBridge.reg(org.domi.furnace.api.event.block.BlockCanBuildEvent.class, org.bukkit.event.block.BlockCanBuildEvent.class,
                f -> new org.bukkit.event.block.BlockCanBuildEvent(Compat.block(f.world(), f.pos()), f.player() == null ? null : Compat.player(f.player()),
                        CompatBlockData.of(f.data()), f.isBuildable(), f.offHand() ? org.bukkit.inventory.EquipmentSlot.OFF_HAND : org.bukkit.inventory.EquipmentSlot.HAND),
                (f, b) -> f.setBuildable(b.isBuildable()),
                (f, b) -> b.setBuildable(f.isBuildable()));
        // PlayerShearBlockEvent: 취소와 떨어질 아이템 목록
        EventBridge.reg(org.domi.furnace.api.event.block.PlayerShearBlockEvent.class, io.papermc.paper.event.block.PlayerShearBlockEvent.class,
                f -> {
                    var drops = new java.util.ArrayList<org.bukkit.inventory.ItemStack>();
                    for (var item : f.drops()) drops.add(CompatItems.copyOf(item));
                    return new io.papermc.paper.event.block.PlayerShearBlockEvent(Compat.player(f.player()), Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.item()),
                            f.offHand() ? org.bukkit.inventory.EquipmentSlot.OFF_HAND : org.bukkit.inventory.EquipmentSlot.HAND, drops);
                },
                (f, b) -> {
                    var now = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>();
                    for (var item : b.getDrops()) now.add(CompatItems.toFurnace(item));
                    if (!now.equals(f.drops())) f.setDrops(now);
                });
        // BlockReceiveGameEvent: 취소(받지 않음)를 되돌릴 수 있다. 게임 이벤트가 레지스트리에 없으면 건너뛴다
        EventBridge.reg(org.domi.furnace.api.event.block.BlockReceiveGameEvent.class, org.bukkit.event.block.BlockReceiveGameEvent.class,
                f -> {
                    var key = org.bukkit.NamespacedKey.fromString(f.event());
                    var ge = key == null ? null : org.bukkit.GameEvent.getByKey(key);
                    if (ge == null) return null;
                    var e = new org.bukkit.event.block.BlockReceiveGameEvent(ge, Compat.block(f.world(), f.pos()), f.entity() == null ? null : Compat.entity(f.entity()));
                    e.setCancelled(f.isCancelled());
                    return e;
                },
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.SculkBloomEvent.class, org.bukkit.event.block.SculkBloomEvent.class,
                f -> new org.bukkit.event.block.SculkBloomEvent(Compat.block(f.world(), f.pos()), f.charge()),
                (f, b) -> f.setCharge(b.getCharge()),
                (f, b) -> b.setCharge(f.charge()));
        // TNTPrimeEvent 는 Bukkit 것과 Paper 것 둘이 있고 불리는 원인이 다르다(Bukkit 먼저, Paper 는 취소 안 됐을 때)
        EventBridge.reg(org.domi.furnace.api.event.block.TntPrimeEvent.class, org.bukkit.event.block.TNTPrimeEvent.class,
                f -> f.cause() == org.domi.furnace.api.event.block.TntPrimeEvent.Cause.EXPLODED ? null
                        : new org.bukkit.event.block.TNTPrimeEvent(Compat.block(f.world(), f.pos()), org.bukkit.event.block.TNTPrimeEvent.PrimeCause.valueOf(f.cause().name()),
                                f.entity() == null ? null : Compat.entity(f.entity()), f.source() == null ? null : Compat.block(f.world(), f.source())),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.TntPrimeEvent.class, com.destroystokyo.paper.event.block.TNTPrimeEvent.class,
                f -> {
                    var reason = switch (f.cause()) {
                        case FIRE -> com.destroystokyo.paper.event.block.TNTPrimeEvent.PrimeReason.FIRE;
                        case REDSTONE -> com.destroystokyo.paper.event.block.TNTPrimeEvent.PrimeReason.REDSTONE;
                        case PLAYER -> com.destroystokyo.paper.event.block.TNTPrimeEvent.PrimeReason.ITEM;
                        case PROJECTILE -> com.destroystokyo.paper.event.block.TNTPrimeEvent.PrimeReason.PROJECTILE;
                        case EXPLODED -> com.destroystokyo.paper.event.block.TNTPrimeEvent.PrimeReason.EXPLOSION;
                        default -> null;
                    };
                    return reason == null || f.isCancelled() ? null
                            : new com.destroystokyo.paper.event.block.TNTPrimeEvent(Compat.block(f.world(), f.pos()), reason, f.entity() == null ? null : Compat.entity(f.entity()));
                },
                (f, b) -> {});
        // Paper BlockBreakProgressUpdateEvent: 부수는 금(취소 없음)
        EventBridge.reg(org.domi.furnace.api.event.block.BlockBreakProgressUpdateEvent.class, io.papermc.paper.event.block.BlockBreakProgressUpdateEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new io.papermc.paper.event.block.BlockBreakProgressUpdateEvent(Compat.block(f.world(), f.pos()), f.progress(), e);
                },
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockDispenseLootEvent.class, org.bukkit.event.block.BlockDispenseLootEvent.class,
                f -> {
                    var loot = new java.util.ArrayList<org.bukkit.inventory.ItemStack>();
                    for (var s : f.loot()) loot.add(CompatItems.copyOf(s));
                    return new org.bukkit.event.block.BlockDispenseLootEvent(f.player() == null ? null : (org.bukkit.entity.Player) Compat.entity(f.player()), Compat.block(f.world(), f.pos()), loot,
                            org.bukkit.Bukkit.getLootTable(org.bukkit.NamespacedKey.fromString(f.lootTable())));
                },
                (f, b) -> {
                    var out = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>();
                    for (var s : b.getDispensedLoot()) out.add(CompatItems.toFurnace(s));
                    if (!out.equals(f.loot())) f.setLoot(out);
                });
        EventBridge.reg(org.domi.furnace.api.event.block.VaultDisplayItemEvent.class, org.bukkit.event.block.VaultDisplayItemEvent.class,
                f -> new org.bukkit.event.block.VaultDisplayItemEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.item())),
                (f, b) -> {
                    var item = CompatItems.toFurnace(b.getDisplayItem());
                    if (!item.equals(f.item())) f.setItem(item);
                });
        EventBridge.reg(org.domi.furnace.api.event.block.BlockShearEntityEvent.class, org.bukkit.event.block.BlockShearEntityEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    if (e == null) return null;
                    var drops = new java.util.ArrayList<org.bukkit.inventory.ItemStack>();
                    for (var s : f.drops()) drops.add(CompatItems.copyOf(s));
                    return new org.bukkit.event.block.BlockShearEntityEvent(Compat.block(f.world(), f.pos()), e, CompatItems.copyOf(f.tool()), drops);
                },
                (f, b) -> {
                    var out = new java.util.ArrayList<org.domi.furnace.api.item.ItemStack>();
                    for (var s : b.getDrops()) out.add(CompatItems.toFurnace(s));
                    if (!out.equals(f.drops())) f.setDrops(out);
                });
        EventBridge.reg(org.domi.furnace.api.event.block.FluidLevelChangeEvent.class, org.bukkit.event.block.FluidLevelChangeEvent.class,
                f -> new org.bukkit.event.block.FluidLevelChangeEvent(Compat.block(f.world(), f.pos()), CompatBlockData.of(f.newData())),
                (f, b) -> {
                    var data = ((org.bukkit.craftbukkit.block.data.CraftBlockData) b.getNewData()).furnace();
                    if (!data.equals(f.newData())) f.setNewData(data);
                });
    }
}
