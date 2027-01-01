// 블록 설치·자람·사라짐·폭발, 엔티티 스폰, 플레이어 아이템 버리기 — 서버가 이미 내는 Furnace 이벤트를 Bukkit 이벤트로 잇는다(O12 H1).
// 보호 플러그인(WorldGuard·GriefPrevention·CoreProtect 류)이 설치·환경 변화·스폰·버리기를 막고 기록하는 길이다. 규칙(CraftBukkit/Paper 1.21.1 기준):
//  - 취소는 Furnace 이벤트의 취소와 같다. BlockPlaceEvent 만 "취소 또는 canBuild 거짓"이 막는 것이다(CraftEventFactory.callBlockPlaceEvent).
//  - CraftBukkit 은 블록을 놓은 뒤에 BlockPlaceEvent 를 부른다. Furnace 는 놓기 전에 부르므로 getBlockPlaced() 가 "놓일 상태"를 보이게 했다.
//  - 새 상태(BlockGrow/Fade 의 getNewState)·터진 블록 상태·교체된 상태는 만든 순간의 스냅숏이다.
//  - 폭발 yield·blockList() 는 고칠 수 있어 서버가 따른다(Paper 처럼 yield < 1 이면 드롭이 1/yield 반경 폭발처럼 줄어든다).
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.block.Block;
import org.domi.furnace.api.world.BlockPos;

final class WorldChangeMappings {

    private WorldChangeMappings() {}

    static void register() {
        registerBlocks();
        registerEntities();
        registerProtection();
    }

    private static org.bukkit.entity.Player p(org.domi.furnace.api.entity.Player f) { return Compat.player(f); }

    private static void registerBlocks() {
        // CraftEventFactory.callBlockPlaceEvent: 막는 것은 isCancelled() 이거나 canBuild() 가 거짓. 풀 때는 둘 다 되돌린다(앞선 처리기의 setBuild(false) 가 낡은 채 남지 않게).
        EventBridge.reg(org.domi.furnace.api.event.block.BlockPlaceEvent.class, org.bukkit.event.block.BlockPlaceEvent.class,
                f -> {
                    if (f.player() == null) return null;
                    var placed = CraftAccess.blockShowing(f.world(), f.pos(), f.placedData());
                    // 아직 놓기 전이라 그 자리의 원래 블록이 교체될 블록이다(서버가 소유 스레드에서 읽어 알린다)
                    var replaced = f.replacedData() != null ? BlockStateSnapshots.of(f.world(), f.pos(), f.replacedData()) : liveOrAir(f.world(), f.pos());
                    var hand = f.isMainHand() ? org.bukkit.inventory.EquipmentSlot.HAND : org.bukkit.inventory.EquipmentSlot.OFF_HAND;
                    var other = otherHalf(f.pos(), f.placedData());
                    if (other != null) {   // 문·침대·두 칸 식물: Paper 는 BlockMultiPlaceEvent(교체될 두 칸)
                        return new org.bukkit.event.block.BlockMultiPlaceEvent(java.util.List.of(replaced, liveOrAir(f.world(), other)),
                                Compat.block(f.world(), f.against()), CompatItems.copyOf(f.item()), p(f.player()), true, hand);
                    }
                    return new org.bukkit.event.block.BlockPlaceEvent(placed, replaced, Compat.block(f.world(), f.against()), CompatItems.copyOf(f.item()),
                            p(f.player()), true, hand);
                },
                (f, b) -> {}, (f, b) -> {},
                b -> b.isCancelled() || !b.canBuild(),
                (b, cancelled) -> {
                    b.setCancelled(cancelled);
                    if (!cancelled) b.setBuild(true);
                });
        EventBridge.reg(org.domi.furnace.api.event.block.BlockGrowEvent.class, org.bukkit.event.block.BlockGrowEvent.class,
                f -> new org.bukkit.event.block.BlockGrowEvent(Compat.block(f.world(), f.pos()), BlockStateSnapshots.of(f.world(), f.pos(), f.newData())),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockFadeEvent.class, org.bukkit.event.block.BlockFadeEvent.class,
                f -> new org.bukkit.event.block.BlockFadeEvent(Compat.block(f.world(), f.pos()), BlockStateSnapshots.of(f.world(), f.pos(), f.newData())),
                (f, b) -> {});
        // Bukkit MoistureChangeEvent: 경작지 습도가 바뀌기 직전(취소하면 그대로)
        EventBridge.reg(org.domi.furnace.api.event.block.BlockMoistureChangeEvent.class, org.bukkit.event.block.MoistureChangeEvent.class,
                f -> new org.bukkit.event.block.MoistureChangeEvent(Compat.block(f.world(), f.pos()), BlockStateSnapshots.of(f.world(), f.pos(), f.newData())),
                (f, b) -> {});
        // Bukkit CauldronLevelChangeEvent: 가마솥 내용물이 바뀌기 직전(취소하면 그대로, newState 를 바꾸면 그 상태로)
        EventBridge.reg(org.domi.furnace.api.event.block.BlockCauldronLevelChangeEvent.class, org.bukkit.event.block.CauldronLevelChangeEvent.class,
                f -> new org.bukkit.event.block.CauldronLevelChangeEvent(Compat.block(f.world(), f.pos()),
                        f.entity() == null ? null : Compat.entity(f.entity()),
                        org.bukkit.event.block.CauldronLevelChangeEvent.ChangeReason.valueOf(f.reason()),
                        BlockStateSnapshots.of(f.world(), f.pos(), f.newData())),
                (f, b) -> {
                    var nd = ((org.bukkit.craftbukkit.block.data.CraftBlockData) b.getNewState().getBlockData()).furnace();
                    if (!nd.equals(f.newData())) f.setNewData(nd);
                });
        // Paper BlockDestroyEvent(T-224): NMS Level#destroyBlock 자리. 효과 블록·효과 끄기·떨굼·경험치·취소가 오간다.
        // Furnace 처리기가 먼저 바꾼 값은 pull 로 보이고, Bukkit 처리기가 바꾼 값은 push 로 되돌린다.
        EventBridge.reg(org.domi.furnace.api.event.block.BlockDestroyEvent.class, com.destroystokyo.paper.event.block.BlockDestroyEvent.class,
                f -> new com.destroystokyo.paper.event.block.BlockDestroyEvent(Compat.block(f.world(), f.pos()), CompatBlockData.of(f.newData()),
                        CompatBlockData.of(f.effectData()), f.expToDrop(), f.willDrop()),
                (f, b) -> {
                    // Paper 는 (CraftBlockData) 로 캐스트한다 — null·남의 구현이면 서버 쪽에서 예외로 터진다. Furnace 는 효과 블록을 그대로 둔다
                    if (b.getEffectBlock() instanceof org.bukkit.craftbukkit.block.data.CraftBlockData c) f.setEffectData(c.furnace());
                    f.setPlayEffect(b.playEffect());
                    f.setWillDrop(b.willDrop());
                    f.setExpToDrop(b.getExpToDrop());
                },
                (f, b) -> {
                    if (!(b.getEffectBlock() instanceof org.bukkit.craftbukkit.block.data.CraftBlockData c && c.furnace().equals(f.effectData()))) b.setEffectBlock(CompatBlockData.of(f.effectData()));
                    b.setPlayEffect(f.playEffect());
                    b.setWillDrop(f.willDrop());
                    b.setExpToDrop(f.expToDrop());
                });
        EventBridge.reg(org.domi.furnace.api.event.block.BlockExplodeEvent.class, org.bukkit.event.block.BlockExplodeEvent.class,
                f -> {
                    var type = Compat.furnace().blockTypes().get(f.blockType());
                    if (type.isEmpty()) return null;   // 서버가 모르는 종류 — 다리가 알 수 없는 블록은 건너뛴다
                    return new org.bukkit.event.block.BlockExplodeEvent(Compat.block(f.world(), f.pos()),
                            BlockStateSnapshots.of(f.world(), f.pos(), type.get().defaultData()), explodeList(f, f.world(), f.blocks()), f.yield(),
                            org.bukkit.ExplosionResult.valueOf(f.result()));
                },
                (f, b) -> {
                    pushExplodeList(f, b.blockList(), f.blocks());
                    f.setYield(b.getYield());
                },
                (f, b) -> {
                    pullExplodeList(f, b.blockList(), f.world(), f.blocks());
                    b.setYield(f.yield());
                });
    }

    // ------------------------------------------------------------------ 폭발 목록(blockList)
    // Paper(CraftBukkit): 섞은 toBlow 를 *뒤에서부터* 훑으며 *공기를 뺀* 목록을 이벤트에 주고 이벤트 뒤 toBlow 를 그 목록으로 바꾼다.
    // 서버 폭발이 이벤트 전에 이미 그 목록을 만들므로(2026-12-20, Paper 맞춤) Bukkit 목록은 서버 목록과 같은 순서의 블록이다.
    // 처리기가 목록을 고쳤을 때만 서버 목록을 그 목록으로 바꾼다. 두 목록이 오가며 어긋나지 않게 이벤트마다 마지막으로 맞춘 두 목록을 붙임 칸에 둔다.

    /** 이 폭발 이벤트에서 마지막으로 맞춘 Bukkit 쪽 목록과 Furnace 쪽 목록(위치). */
    private static final class ExplodeSync {
        List<BlockPos> bukkit;
        List<BlockPos> furnace;
    }

    private static final org.domi.furnace.api.event.EventSlot<ExplodeSync> EXPLODE_SYNC = new org.domi.furnace.api.event.EventSlot<>("explode-block-list");

    /** Bukkit 이 주는 목록: 서버 목록과 같은 순서의 블록(서버가 이미 Paper 처럼 뒤에서부터·공기 빼고 만들었다). */
    private static List<Block> bukkitBlockList(String world, List<BlockPos> blown) {
        List<Block> out = new ArrayList<>(blown.size());
        for (BlockPos p : blown) out.add(Compat.block(world, p));
        return out;
    }

    private static List<Block> explodeList(org.domi.furnace.api.event.Event f, String world, List<BlockPos> blown) {
        List<Block> list = bukkitBlockList(world, blown);
        ExplodeSync sync = EXPLODE_SYNC.computeIfAbsent(f, e -> new ExplodeSync());
        sync.bukkit = positions(list);
        sync.furnace = List.copyOf(blown);
        return list;
    }

    /** 처리기가 Bukkit 목록을 고쳤으면(위치·순서가 마지막으로 맞춘 것과 다르면) 서버 목록을 그 목록으로 바꾼다. */
    private static void pushExplodeList(org.domi.furnace.api.event.Event f, List<Block> bukkitList, List<BlockPos> blown) {
        ExplodeSync sync = EXPLODE_SYNC.get(f);
        if (sync == null) return;
        var now = positions(bukkitList);
        if (now.equals(sync.bukkit)) return;
        blown.clear();
        blown.addAll(now);
        sync.bukkit = now;
        sync.furnace = List.copyOf(blown);
    }

    /** 앞선 Furnace 처리기가 서버 목록을 바꿨으면 Bukkit 목록을 그것으로 다시 만든다. */
    private static void pullExplodeList(org.domi.furnace.api.event.Event f, List<Block> bukkitList, String world, List<BlockPos> blown) {
        ExplodeSync sync = EXPLODE_SYNC.get(f);
        if (sync == null || blown.equals(sync.furnace)) return;
        bukkitList.clear();
        bukkitList.addAll(bukkitBlockList(world, blown));
        sync.bukkit = positions(bukkitList);
        sync.furnace = List.copyOf(blown);
    }

    /**
     * 보호 이벤트(T-040a): 폭발(엔티티)·피스톤·블록 만들어짐·퍼짐·투사체 맞음. 취소는 Furnace 이벤트의 취소와 같다. 규칙(Paper 기준):
     *  - EntityExplodeEvent: BlockExplodeEvent 와 같다 — blockList() 를 고치면 서버가 그 목록을 부순다, setYield 도 서버가 따른다.
     *  - 피스톤: getBlocks() 는 바꿀 수 없는 목록(밀 블록 + 부술 블록). 방향은 확장이면 피스톤이 바라보는 쪽, 블록을 끄는 수축이면 그 반대(미는 방향),
     *    끌 블록이 없는 수축(일반 피스톤)은 바라보는 쪽이다 — Paper 의 PistonBaseBlock 패치가 두 자리에서 다르게 넘긴다.
     *  - BlockFormEvent/BlockSpreadEvent 는 처리기 목록이 따로다. Furnace 쪽은 BlockSpread 가 BlockForm 의 하위라 BlockForm 짝은 하위 이벤트를 건너뛴다.
     */
    private static void registerProtection() {
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityExplodeEvent.class, org.bukkit.event.entity.EntityExplodeEvent.class,
                f -> {
                    var who = Compat.entity(f.entity());
                    if (who == null) return null;
                    return new org.bukkit.event.entity.EntityExplodeEvent(who, Compat.location(f.location()), explodeList(f, f.location().world(), f.blocks()),
                            f.yield(), org.bukkit.ExplosionResult.valueOf(f.result()));
                },
                (f, b) -> {
                    pushExplodeList(f, b.blockList(), f.blocks());
                    f.setYield(b.getYield());
                },
                (f, b) -> {
                    pullExplodeList(f, b.blockList(), f.location().world(), f.blocks());
                    b.setYield(f.yield());
                });
        EventBridge.reg(org.domi.furnace.api.event.block.BlockPistonExtendEvent.class, org.bukkit.event.block.BlockPistonExtendEvent.class,
                f -> new org.bukkit.event.block.BlockPistonExtendEvent(Compat.block(f.world(), f.pos()), pistonBlocks(f.world(), f.blocks()), Mappings.face(f.direction())),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockPistonRetractEvent.class, org.bukkit.event.block.BlockPistonRetractEvent.class,
                f -> {
                    var facing = Mappings.face(f.direction());
                    return new org.bukkit.event.block.BlockPistonRetractEvent(Compat.block(f.world(), f.pos()), pistonBlocks(f.world(), f.blocks()),
                            f.blocks().isEmpty() ? facing : facing.getOppositeFace());
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockFormEvent.class, org.bukkit.event.block.BlockFormEvent.class,
                f -> f instanceof org.domi.furnace.api.event.block.BlockSpreadEvent || f instanceof org.domi.furnace.api.event.block.DragonEggFormEvent ? null
                        : f.entity() != null && Compat.entity(f.entity()) instanceof org.bukkit.entity.Entity by   // 엔티티가 만든 블록은 하위 이벤트(처리기 목록은 같다)
                        ? new org.bukkit.event.block.EntityBlockFormEvent(by, Compat.block(f.world(), f.pos()), BlockStateSnapshots.of(f.world(), f.pos(), f.newData()))
                        : new org.bukkit.event.block.BlockFormEvent(Compat.block(f.world(), f.pos()), BlockStateSnapshots.of(f.world(), f.pos(), f.newData())),
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BlockSpreadEvent.class, org.bukkit.event.block.BlockSpreadEvent.class,
                f -> new org.bukkit.event.block.BlockSpreadEvent(Compat.block(f.world(), f.pos()), Compat.block(f.world(), f.source()),
                        BlockStateSnapshots.of(f.world(), f.pos(), f.newData())), (f, b) -> {});
        // EntityChangeBlockEvent(T-040b): 문 부수기는 하위 이벤트 EntityBreakDoorEvent 로 — Bukkit 에서도 처리기 목록이 같아 ECB 처리기가 함께 받는다.
        // 취소만 오간다(바뀔 상태는 Bukkit 에서도 고칠 수 없다). 게임 규칙이 막는 자리는 취소된 채로 와서 처리기가 풀 수 있다(Paper 와 같다).
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityChangeBlockEvent.class, org.bukkit.event.entity.EntityChangeBlockEvent.class,
                f -> {
                    var who = Compat.entity(f.entity());
                    if (who == null) return null;
                    var block = Compat.block(f.world(), f.pos());
                    var to = CompatBlockData.of(f.newData());
                    var b = f instanceof org.domi.furnace.api.event.entity.EntityBreakDoorEvent && who instanceof org.bukkit.entity.LivingEntity living
                            ? new org.bukkit.event.entity.EntityBreakDoorEvent(living, block, to)
                            : new org.bukkit.event.entity.EntityChangeBlockEvent(who, block, to);
                    b.setCancelled(f.isCancelled());
                    return b;
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.ProjectileHitEvent.class, org.bukkit.event.entity.ProjectileHitEvent.class,
                f -> {
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.Projectile projectile)) return null;   // 투사체가 아닌 종류는 Bukkit 이 이 이벤트를 내지 않는다
                    var hitEntity = f.hitEntity() == null ? null : Compat.entity(f.hitEntity());
                    var hit = f.hitBlock();
                    return new org.bukkit.event.entity.ProjectileHitEvent(projectile, hitEntity, hit == null ? null : Compat.block(hit.world(), hit.pos()),
                            hit == null ? null : Mappings.face(f.hitFace()));
                }, (f, b) -> {});
    }

    private static List<Block> pistonBlocks(String world, List<BlockPos> positions) {
        List<Block> out = new ArrayList<>(positions.size());
        for (BlockPos pos : positions) out.add(Compat.block(world, pos));
        return java.util.Collections.unmodifiableList(out);   // CraftBukkit 의 목록처럼 바꿀 수 없다
    }

    /** 서버가 원래 블록을 알리지 않은 옛 생성자의 이벤트: 소유 스레드면 월드의 지금 블록, 아니면(읽을 수 없으면) 공기로 본다. */
    /** 두 칸 블록을 놓을 때 함께 놓이는 칸(위쪽 절반·침대 머리), 한 칸 블록이면 null. */
    private static BlockPos otherHalf(BlockPos pos, org.domi.furnace.api.world.BlockData data) {
        var props = data.properties();
        if ("lower".equals(props.get("half"))) return new BlockPos(pos.x(), pos.y() + 1, pos.z());
        if (!"foot".equals(props.get("part"))) return null;
        var face = org.bukkit.block.BlockFace.valueOf(props.getOrDefault("facing", "north").toUpperCase(java.util.Locale.ROOT));
        return new BlockPos(pos.x() + face.getModX(), pos.y(), pos.z() + face.getModZ());
    }

    private static org.bukkit.craftbukkit.block.CraftBlockState liveOrAir(String world, BlockPos pos) {
        try {
            return BlockStateSnapshots.of(world, pos);
        } catch (RuntimeException cannotRead) {
            return BlockStateSnapshots.of(world, pos, org.domi.furnace.api.world.BlockData.AIR);
        }
    }

    private static List<BlockPos> positions(List<Block> blocks) {
        List<BlockPos> out = new ArrayList<>(blocks.size());
        for (Block b : blocks) out.add(new BlockPos(b.getX(), b.getY(), b.getZ()));
        return out;
    }

    /** Paper 가 EntitySpawnEvent 대신 다른 이벤트로 내는 종류(탈것·번개). 호환 CraftEntity 가 Vehicle 을 구현하지 않아 종류 이름으로 본다. */
    static boolean notEntitySpawnKind(String type) {
        return type != null && (type.endsWith("boat") || type.endsWith("raft") || type.endsWith("minecart") || type.equals("minecraft:lightning_bolt"));
    }

    private static void registerEntities() {
        // 처리기 목록은 EntitySpawnEvent 하나(ItemSpawnEvent·CreatureSpawnEvent 는 그 목록을 같이 쓴다). 서버의 하위 이벤트(아이템·살아 있는 것·투사체)도
        // EntitySpawnEvent 구독자에게 오므로 하나로 받아 알맞은 Bukkit 종류를 만든다. 플레이어는 Bukkit 도 이 이벤트를 내지 않는다.
        EventBridge.reg(org.domi.furnace.api.event.entity.EntitySpawnEvent.class, org.bukkit.event.entity.EntitySpawnEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    if (e == null || e instanceof org.bukkit.entity.Player) return null;
                    // Paper doEntityAddEventCalling: 투사체는 ProjectileLaunchEvent(처리기 목록이 같아 EntitySpawnEvent 리스너도 받는다),
                    // 탈것은 VehicleCreateEvent, 번개는 LightningStrikeEvent 로 나간다.
                    if (notEntitySpawnKind(f.entity().type())) return null;
                    if (f instanceof org.domi.furnace.api.event.entity.ProjectileLaunchEvent && e instanceof org.bukkit.entity.Projectile) {
                        return new org.bukkit.event.entity.ProjectileLaunchEvent(e);
                    }
                    if (f instanceof org.domi.furnace.api.event.entity.ItemSpawnEvent && e instanceof org.bukkit.entity.Item item) {
                        return new org.bukkit.event.entity.ItemSpawnEvent(item);
                    }
                    if (f instanceof org.domi.furnace.api.event.entity.CreatureSpawnEvent c && e instanceof org.bukkit.entity.LivingEntity le) {
                        org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason;
                        try {
                            reason = org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.valueOf(c.reason().name());
                        } catch (IllegalArgumentException unknown) {
                            reason = org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.DEFAULT;
                        }
                        return new org.bukkit.event.entity.CreatureSpawnEvent(le, reason);
                    }
                    return new org.bukkit.event.entity.EntitySpawnEvent(e);
                },
                (f, b) -> {});
        // CraftBukkit: 던질 아이템 엔티티를 만든 뒤 이벤트를 부르고, 취소하면 아이템은 인벤토리로 돌아가고 엔티티는 들어가지 않는다(서버가 처리).
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerDropItemEvent.class, org.bukkit.event.player.PlayerDropItemEvent.class,
                f -> {
                    if (f.entity() == null) return null;   // 아이템 엔티티가 없는 경로는 Bukkit Item 을 만들 수 없다
                    return Compat.entity(f.entity()) instanceof org.bukkit.entity.Item item ? new org.bukkit.event.player.PlayerDropItemEvent(p(f.player()), item) : null;
                },
                (f, b) -> {});
    }
}
