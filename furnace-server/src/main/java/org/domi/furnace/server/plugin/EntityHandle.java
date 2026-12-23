// 플러그인이 보는 엔티티 — 만든 시점(소유 region 스레드)의 필드를 복사한 스냅샷 핸들. 서버 Entity 객체는 직접 들고 있지 않는다.
// 변경·재조회는 uuid 로 소유 region 에서 다시 찾거나(refresh·teleport·remove·체력), 엔티티에 붙은 작업 대기열(EntityTasks —
// 엔티티를 따라간다)로 그 엔티티를 가진 region 스레드에서 한다(영속 데이터·칸·거래). 대기열은 엔티티가 사라지면 엔티티 참조를 놓는다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import org.domi.furnace.api.entity.EntityScheduler;
import org.domi.furnace.api.entity.MerchantRecipe;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.persistence.PersistentDataView;
import org.domi.furnace.api.sched.TaskScheduler;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.builtin.DataCommands;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.entity.ContainerEntity;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.EntityTasks;
import org.domi.furnace.server.entity.InventoryCarrier;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.trade.ItemCost;
import org.domi.furnace.server.trade.MerchantOffer;
import org.domi.furnace.server.trade.MerchantOffers;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.EntityContainer;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.server.world.World;

public class EntityHandle implements org.domi.furnace.api.entity.Entity {

    final PluginHost host;
    private final UUID uuid;
    private final int entityId;
    private final String type;
    private final Location location;
    /** 머리 방향(살아 있는 몹은 몸과 다를 수 있다, 그 밖은 몸 방향). */
    private final float headYaw;
    private final Text customName;
    private final boolean valid;
    private final EntityTasks tasks;
    /** 만들 때의 서버 엔티티(약한 참조 — 지운 엔티티를 붙잡지 않는다). 월드에서 빠진 뒤에도 Paper 처럼 마지막 값으로 답하는 이식 다리가 쓴다. */
    private final java.lang.ref.WeakReference<Entity> lastServerEntity;
    private final PersistentDataView persistentData;
    /** 칸 종류·크기(칸이 없는 엔티티는 null). */
    private final String containerType;
    private final int containerSize;
    /** 원인 사슬(만든 순간 — 불변이라 참조만 복사). */
    private final org.domi.furnace.api.event.cause.CauseChain origin;
    private final org.domi.furnace.api.entity.Pose pose;
    private final boolean fixedPose;
    private final boolean noPhysics;
    private final boolean alwaysTickActive;
    private final int trackingRange;
    private final int trackingInterval;
    /** 충돌 상자(만든 순간 값). */
    private final org.domi.furnace.api.world.Aabb boundingBox;
    /** 떨어진 아이템 엔티티의 아이템(불변이라 참조만 복사, API 값은 처음 물을 때 만든다)·줍기 지연. 아이템 엔티티가 아니면 null·0. */
    private final org.domi.furnace.server.entity.ItemStack droppedStack;
    private final int pickupDelay;
    /** 스냅샷 순번(서버 전체에서 늘어난다 — 값을 읽기 전에 매긴다). */
    private static final java.util.concurrent.atomic.AtomicLong STAMPS = new java.util.concurrent.atomic.AtomicLong();
    private final long stamp = STAMPS.incrementAndGet();

    EntityHandle(PluginHost host, Entity e) {
        this.host = host;
        this.uuid = e.uuid();
        this.entityId = e.id();
        this.type = e.type().name();
        this.location = new Location(e.dimensionKey(), e.x(), e.y(), e.z(), e.yRot(), e.xRot());
        this.headYaw = e instanceof LivingEntity le ? le.yHeadRot() : e.yRot();
        this.customName = e.hasCustomName() ? e.getCustomName() : null;
        this.valid = !e.isRemoved();
        this.tasks = e.apiTasks();
        this.lastServerEntity = new java.lang.ref.WeakReference<>(e);
        this.persistentData = NbtPersistentData.snapshot(e.persistentData(false));
        this.origin = e.origin();
        this.pose = org.domi.furnace.api.entity.Pose.byId(e.getPose());
        this.fixedPose = e.fixedPose;
        this.noPhysics = e.noPhysics;
        this.alwaysTickActive = e.pluginAlwaysActive;
        this.trackingRange = e.pluginTrackingRange;
        this.trackingInterval = e.pluginTrackingInterval;
        this.boundingBox = ApiBoxes.of(e.boundingBox());
        if (e instanceof org.domi.furnace.server.entity.ItemEntity ie) {
            droppedStack = ie.getItem();
            pickupDelay = ie.pickupDelay();
        } else {
            droppedStack = null;
            pickupDelay = 0;
        }
        if (e instanceof ContainerEntity ce) {
            containerType = type;
            containerSize = ce.chestVehicleItems().length;
        } else if (e instanceof InventoryCarrier ic) {
            containerType = type;
            containerSize = ic.getInventory().size();
        } else if (e instanceof org.domi.furnace.server.entity.Pillager pl) {
            containerType = type;
            containerSize = pl.inventorySize();   // 5칸(Paper CraftPillager.getInventory)
        } else if (e instanceof org.domi.furnace.server.entity.AbstractHorse h) {
            containerType = type;
            containerSize = 1 + h.getInventorySize();   // 0 안장, 1 몸통 갑옷, 2.. 상자 칸(바닐라 HorseInventoryMenu 칸 차례)
        } else {
            containerType = null;
            containerSize = 0;
        }
    }

    /** 소유 region 스레드에서 만든다. */
    /** 지금의 서버 엔티티(사라졌으면 null). */
    Entity serverEntity() { return tasks.owner() instanceof Entity e ? e : null; }

    public static EntityHandle of(PluginHost host, Entity e) {
        if (e instanceof org.domi.furnace.server.entity.Villager v) return new VillagerHandle(host, v);
        if (e instanceof org.domi.furnace.server.trade.Merchant && e instanceof org.domi.furnace.server.entity.Mob m) return new MerchantHandle(host, m);
        if (e instanceof org.domi.furnace.server.entity.Mob m) return new MobHandle(host, m);
        return e instanceof LivingEntity le ? new Living(host, le) : new EntityHandle(host, e);
    }

    /** 이 손잡이를 만든 서버 엔티티(지워졌어도, 메모리에서 사라졌으면 null). */
    Entity lastServerEntity() { return lastServerEntity.get(); }

    @Override
    public UUID uniqueId() { return uuid; }

    @Override
    public void retainPluginView(Object view) {
        Entity e = serverEntity();
        if (e == null) e = lastServerEntity.get();
        if (e != null) e.retainPluginView(view);
    }

    /**
     * 엔티티 번호. 차원을 건너 새로 만든 엔티티가 이 핸들의 대기열을 이어 받았으면 그 엔티티의 번호다(Paper 는 CraftEntity 가 새 NMS 엔티티를 따라가
     * getEntityId 도 새 번호). 번호는 바뀌지 않는 값이라 아무 스레드에서 읽어도 된다.
     */
    @Override
    public int entityId() { return tasks.owner() instanceof Entity e ? e.id() : entityId; }

    @Override
    public long snapshotStamp() { return stamp; }

    @Override
    public org.domi.furnace.api.item.ItemStack droppedItem() {
        return droppedStack == null ? null : ApiConvert.item(droppedStack, host.core().world().itemRegistry());
    }

    @Override
    public int pickupDelay() { return pickupDelay; }

    @Override
    public org.domi.furnace.api.event.cause.CauseChain origin() { return origin; }

    @Override
    public String type() { return type; }

    @Override
    public org.domi.furnace.api.worldgen.SpawnCategory spawnCategory() {
        String key = org.domi.furnace.server.entity.spawn.EntityMeta.category(type).key();
        for (var c : org.domi.furnace.api.worldgen.SpawnCategory.values()) if (c.key().equals(key)) return c;
        return org.domi.furnace.api.worldgen.SpawnCategory.MISC;
    }

    @Override
    public Location location() { return location; }

    @Override
    public float headYaw() { return headYaw; }

    /** {@code ChunkInternals#entityPlaceNow}: 소유 스레드면 지금 값, 빠진 엔티티면 마지막 값, 아니면 핸들 시점 값. */
    double placeNow(int what) {
        Entity e = tasks.owner() instanceof Entity now ? now : null;
        if (e == null) {
            Entity last = lastServerEntity.get();   // 빠진 뒤로는 아무 스레드도 움직이지 않는다
            if (last != null && last.isRemoved()) e = last;
        } else if (!isOwnedByCurrentThread()) {
            e = null;
        }
        return switch (what) {
            case 0 -> e != null ? e.x() : location.x();
            case 1 -> e != null ? e.y() : location.y();
            case 2 -> e != null ? e.z() : location.z();
            case 3 -> e != null ? e.yRot() : location.yaw();
            case 4 -> e != null ? e.xRot() : location.pitch();
            case 5 -> e == null ? headYaw : e instanceof LivingEntity le ? le.yHeadRot() : e.yRot();
            default -> throw new IllegalArgumentException("what: " + what);
        };
    }

    /** {@code ChunkInternals#entityValidNow}. */
    boolean validNow() {
        if (!(tasks.owner() instanceof Entity e)) return false;
        return isOwnedByCurrentThread() ? !e.isRemoved() : valid;
    }

    @Override
    public org.domi.furnace.api.world.Aabb boundingBox() { return boundingBox; }

    @Override
    public Text customName() { return customName; }

    @Override
    public boolean isValid() { return valid; }

    private World serverWorld() {
        WorldHandle w = host.worldHandle(location.world());
        return w == null ? null : w.handle();
    }

    private ChunkPos chunk() { return ChunkPos.ofBlock(location.x(), location.z()); }

    @Override
    public TaskScheduler scheduler() {
        ChunkPos cp = chunk();
        return host.profiled().wrap(serverWorld().chunkScheduler(cp.x(), cp.z()));
    }

    @Override
    public EntityScheduler entityScheduler() { return new EntitySchedulerImpl(tasks, host.profiled()); }

    /** 엔티티를 따라가는 대기열(Internals 가 살아 있는 엔티티를 찾을 때). */
    EntityTasks tasks() { return tasks; }

    /**
     * 월드에서 빠져 대기열이 끝난 엔티티의 마지막 서버 객체(아직 가비지 수집 전이면). 살아 있거나 차원을 건너는 중이면 null —
     * 그때는 소유 스레드 경로를 쓴다. 이식 다리가 Paper 처럼 죽은 몹에도 마지막 값으로 답할 때 쓴다.
     */
    public Entity removedServerEntity() {
        if (tasks.owner() != null) return null;
        Entity e = lastServerEntity.get();
        return e != null && e.isRemoved() ? e : null;
    }

    /**
     * 핸들 시점 위치의 region 에서 uuid 로 찾아 task 를 돈다. 거기에 없으면(그 뒤 다른 region·월드로 옮겨 갔다) 엔티티를 따라가는 대기열로 지금 가진
     * region 에서 다음 틱에 돈다(Paper 는 CraftEntity 가 옮겨 간 엔티티를 따라간다). 엔티티가 사라졌으면 null 로 완료.
     */
    <T> CompletableFuture<T> onOwner(Function<Entity, T> task) {
        World w = serverWorld();
        @SuppressWarnings("unchecked")
        T missing = (T) MISSING;
        CompletableFuture<T> f = w == null ? null : w.submitAtOwnedChunk(chunk(), r -> {
            Entity cur = r.level().entities().get(uuid);
            if (cur == null) return missing;
            return cur.isRemoved() ? null : task.apply(cur);
        });
        CompletableFuture<T> first = f != null ? f : CompletableFuture.completedFuture(missing);
        return RegionFuture.wrap(first.thenCompose(v -> v == MISSING ? onFollowed(task) : CompletableFuture.completedFuture(v)));
    }

    /** onOwner 의 "핸들 시점 region 에 없다" 표시. */
    private static final Object MISSING = new Object();

    /** 엔티티를 따라가는 대기열로 지금 그 엔티티를 가진 region 스레드에서 task(엔티티)(다음 틱). 사라졌으면 null. */
    private <T> CompletableFuture<T> onFollowed(Function<Entity, T> task) {
        return onEntity(task, null, false);
    }

    /**
     * 차원(같은 레벨 관문 포함)을 건너는 중인가: 옛 엔티티는 CHANGED_DIMENSION 으로 빠졌고 새 엔티티가 아직 대기열을 이어 받지 않았다. 이 동안은 어느 스레드도
     * 그 엔티티를 갖지 않는다 — 지금 상태는 핸들 값으로 답하고, 쓰기·작업은 대기열에 걸려 도착한 새 엔티티에서 돈다(Paper 는 같은 틱에 옮겨 이 틈이 없다).
     */
    private boolean inTransit(Entity e) {
        return e.isRemoved() && e.removalReason() == Entity.RemovalReason.CHANGED_DIMENSION && !tasks.isRetired() && tasks.owner() == e;
    }

    private org.domi.furnace.api.concurrent.ThreadOwnershipException inTransitError(String hint) {
        return new org.domi.furnace.api.concurrent.ThreadOwnershipException("entity " + type() + " is moving to another world or region and no thread owns it right now - " + hint);
    }

    /**
     * 엔티티를 따라가는 대기열로 그 엔티티를 가진 region 스레드에서 다음 틱에 task 를 돈다. 엔티티가 이미 사라졌거나 그 전에 사라지면
     * gone 이 null 이 아니면 그 값으로, null 이면 IllegalStateException 으로 완료.
     */
    <T> CompletableFuture<T> onEntity(Function<Entity, T> task, T gone, boolean failWhenGone) {
        RegionFuture<T> f = new RegionFuture<>();
        Runnable retired = () -> {
            if (failWhenGone) f.completeExceptionally(new IllegalStateException("the entity is gone: " + uuid));
            else f.complete(gone);
        };
        EntityTasks.Entry entry = tasks.schedule(() -> {
            if (!(tasks.owner() instanceof Entity e) || e.isRemoved()) {
                retired.run();
                return;
            }
            try {
                f.complete(task.apply(e));
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        }, retired, 0, 0);
        if (entry == null) retired.run();
        return f;
    }

    @Override
    public CompletableFuture<? extends org.domi.furnace.api.entity.Entity> refresh() {
        return onOwner(cur -> of(host, cur));
    }

    @Override
    public CompletableFuture<Boolean> teleport(Location to) { return teleport(to, "PLUGIN", 0); }

    @Override
    public CompletableFuture<Boolean> teleport(Location to, String cause, int flags) {
        CompletableFuture<Boolean> result = new CompletableFuture<>();   // 다른 월드로 가면 도착(또는 되돌림) 뒤에 true
        // Paper teleportAsync: 목적지 충돌 상자 둘레 청크를 먼저 올리고(만들어서라도) 옮긴다 — 다른 region·올라오지 않은 칸으로 가도 엔티티가 살아 있다
        preloadAround(to).whenComplete((loaded, loadErr) -> {
            if (loadErr != null || loaded == null || !loaded) {   // 내린 월드 등 — 옮기지 않는다
                result.complete(false);
                return;
            }
            onOwner(cur -> moveEntity(cur, to, flags, () -> result.complete(true))).whenComplete((ok, err) -> {
                if (err != null) result.completeExceptionally(err);
                else if (ok == null || !ok) result.complete(false);
            });
        });
        return RegionFuture.wrap(result);
    }

    /**
     * Paper CraftEntity#teleportAsync → ServerLevel#loadChunksForMoveAsync(getBoundingBoxAt(목적지)): 상자를 1e-7 넓혀 블록으로 내린 뒤 ±3 블록
     * 둘레가 걸친 청크를 모두 올린다(만들어서라도). 상자 크기는 이 핸들 시점 값. 그 월드가 없으면 false.
     */
    private CompletableFuture<Boolean> preloadAround(Location to) {
        WorldHandle wh = host.worldHandle(to.world());
        if (wh == null) return CompletableFuture.completedFuture(false);
        var bb = boundingBox;
        double hx = (bb.maxX() - bb.minX()) / 2.0, hz = (bb.maxZ() - bb.minZ()) / 2.0;
        int minCx = (floor(to.x() - hx - 1.0E-7) - 3) >> 4, maxCx = (floor(to.x() + hx + 1.0E-7) + 3) >> 4;
        int minCz = (floor(to.z() - hz - 1.0E-7) - 3) >> 4, maxCz = (floor(to.z() + hz + 1.0E-7) + 3) >> 4;
        List<CompletableFuture<Boolean>> all = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) for (int cz = minCz; cz <= maxCz; cz++) all.add(wh.loadChunkAsync(cx, cz, true));
        return CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).thenApply(v -> all.stream().allMatch(CompletableFuture::join));
    }

    private static int floor(double v) { return (int) Math.floor(v); }

    /**
     * Paper CraftEntity#teleport 의 규칙(소유 region 스레드에서): 사라졌거나 승객이 타고 있으면 false(아무것도 안 바꾼다). EntityTeleportEvent 를
     * 부르고(취소하거나 to 를 비우면 false, to 를 바꾸면 그 위치로), 탈것에서 내린 뒤, 같은 월드면 그 자리로 옮기고(속도 0, 머리 방향도 맞춘다),
     * 다른 월드면 Entity#changeDimension 으로 목적 월드에 새로 만든다(UUID·저장 데이터 유지, 이벤트는 한 번 더 — 도착 위치의 yaw 자리에 요청한
     * pitch 가 들어가는 Paper 1.21.1 의 CraftBukkit 순서 그대로). 같은 월드 안 다른 region 으로 가면 이 region 틱 끝에 그 region 이 같은 객체를 이어 받는다.
     * done 은 같은 월드면 곧바로, 다른 월드면 도착 뒤 한 번 불린다.
     */
    private boolean moveEntity(Entity cur, Location to, int flags, Runnable done) {
        boolean retainVehicle = (flags & org.domi.furnace.api.entity.Entity.TP_RETAIN_VEHICLE) != 0;
        boolean retainPassengers = (flags & org.domi.furnace.api.entity.Entity.TP_RETAIN_PASSENGERS) != 0;
        String here = cur.dimensionKey();
        // Paper CraftEntity#teleport(loc, cause, flags): 승객을 데리고 또는 탈것에 탄 채로 다른 월드로는 못 간다
        if (retainPassengers && cur.isVehicle() && !to.world().equals(here)) return false;
        if (retainVehicle && cur.vehicle() != null && !to.world().equals(here)) return false;
        if (cur.isRemoved()) return false;
        if (!to.world().equals(here) && host.core().world(to.world()) == null) return false;
        var events = cur.level().gameEvents();
        if (!retainPassengers && cur.isVehicle()) {
            // Paper 는 조용히 거절한다. 듣는 플러그인이 승객을 내렸거나 데려가라고 하면 이어 간다(데려가기는 같은 월드만)
            boolean keep = events.teleportBlockedByPassengers(cur, to);
            if (cur.isRemoved() || cur.isVehicle() && (!keep || !to.world().equals(here))) return false;
        }
        var t = events.entityTeleport(cur, new GameEvents.TeleportTarget(to.world(), to.x(), to.y(), to.z(), to.yaw(), to.pitch()));
        if (t == null) return false;
        if (t.dimension().equals(here)) {
            if (!retainVehicle && cur.vehicle() != null) org.domi.furnace.server.entity.Entity.dismount(cur, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            cur.moveTo(t.x(), t.y(), t.z(), t.yaw(), t.pitch());
            if (cur instanceof LivingEntity le) le.setYHeadRot(t.yaw());   // SPIGOT-619: 머리 방향도 맞춘다
            // 목적 칸이 다른 region 이면 이 region 틱 끝(handOffEntities)에 그 region 이 이 객체째 이어 받는다 — 걸어서 경계를 넘을 때와 같은 길이라
            // 엔티티 번호·추적 상태·플러그인 대기열이 그대로다(Paper 는 같은 엔티티를 moveTo). 그동안 남의 칸이라 이 region 에선 틱하지 않는다.
            // 아무도 갖지 않은(올라오지 않은) 칸이면 그 청크 저장으로 내린다(handOffEntities 와 같다)
            done.run();
            return true;
        }
        if (host.core().world(t.dimension()) == null) return false;
        if (cur.vehicle() != null) org.domi.furnace.server.entity.Entity.dismount(cur, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
        if (!cur.isAlive()) {   // Paper changeDimension 맨 앞: 죽는 중이면 null(옮기지 않음) — teleport 는 true
            done.run();
            return true;
        }
        // Entity#changeDimension 안의 두 번째 EntityTeleportEvent: 도착 위치 = (목적 월드, 위치, yaw 자리에 DimensionTransition 의 yRot, pitch 는 지금 xRot).
        // CraftBukkit 1.21.1 의 CraftEntity#teleport 는 DimensionTransition 에 (pitch, yaw) 순으로 넘겨 yRot 에 요청한 pitch 가 들어간다.
        // 포털 안에 서 있던 엔티티면 Paper 처럼 관문 이벤트(EntityTeleportEndGatewayEvent)·EntityPortalExitEvent 도 같은 자리에서 부른다
        float yRot = PAPER_SWAPS_YAW_PITCH ? t.pitch() : t.yaw();
        Boolean moved = changeDimension(cur, new GameEvents.Arrival(t.dimension(), t.x(), t.y(), t.z(), yRot, cur.xRot(), 0.0, 0.0, 0.0), done);
        if (moved == null) {   // Paper 는 changeDimension 이 null 을 돌려줘도 teleport 는 true
            done.run();
            return true;
        }
        return moved;
    }

    /**
     * Paper Entity#changeDimension 의 살아 있는지 본 뒤 몸통(소유 region 스레드): 이벤트를 내고, 정해진 월드가 이 월드면 제자리에서 옮기고 아니면 떠난다.
     * 안 옮겼으면(취소·처리기가 지움·없는 월드) null, 떠나지 못했으면(종료 저장 기준점 뒤) false. done 은 옮겼을 때만 — 같은 월드면 곧바로, 다른 월드면 도착 뒤.
     */
    Boolean changeDimension(Entity cur, GameEvents.Arrival to, Runnable done) {
        var t2 = cur.level().gameEvents().entityChangeDimension(cur, to, cur.endGatewayEntry(), cur.portalProcess() != null);
        if (t2 == null || cur.isRemoved() || host.core().world(t2.dimension()) == null) return null;
        if (t2.dimension().equals(cur.dimensionKey())) {
            // 떠나온 월드 안이다(두 번째 이벤트가 되돌렸거나 처음부터): Paper changeDimension 의 같은 레벨 쪽 — 같은 엔티티를 moveTo(위치, yRot, 지금 xRot)·
            // 속도, resetEmptyTime(머리 방향은 맞추지 않는다). 다른 region 칸이면 위 같은 월드 이동처럼 틱 끝에 넘어간다
            cur.moveTo(t2.x(), t2.y(), t2.z(), t2.yaw(), cur.xRot());
            cur.setDeltaMovement(t2.vx(), t2.vy(), t2.vz());
            cur.level().resetEmptyTime();
            done.run();
            return true;
        }
        return cur.changeDimensionTo(t2.dimension(), t2.x(), t2.y(), t2.z(), t2.yaw(), t2.vx(), t2.vy(), t2.vz(), done);
    }

    /** CraftBukkit 1.21.1 CraftEntity#teleport 가 다른 월드 DimensionTransition 에 yaw 와 pitch 를 바꿔 넘기는 것을 따른다(Paper 와 같은 결과). */
    private static final boolean PAPER_SWAPS_YAW_PITCH = true;

    /**
     * 소유 region 스레드에서 곧바로. 그 스레드가 아니면 ThreadOwnershipException, 사라졌으면 false. 다른 월드로 가면 시작이 받아들여졌다는 뜻으로 true 를
     * 돌리고 도착은 목적 region 이 비동기로 한다(Paper 의 동기 호출과 달리 청크를 막고 기다리지 않는다).
     */
    @Override
    public boolean teleportNow(Location to) { return teleportNow(to, "PLUGIN", 0); }

    @Override
    public boolean teleportNow(Location to, String cause, int flags) {
        if (!(tasks.owner() instanceof Entity e)) return false;
        if (inTransit(e)) throw inTransitError("call it inside an entityScheduler() task");
        if (e.isRemoved()) return false;
        World w = host.core().world(e.dimensionKey());
        ChunkPos cp = ChunkPos.ofBlock(e.x(), e.z());
        if (org.domi.furnace.server.world.RegionBorrow.claimEntity(e)) cp = ChunkPos.ofBlock(e.x(), e.z());
        Region r = w == null ? null : w.regionizer().ownerOf(cp.x(), cp.z());
        if (r == null || !r.isOwnerThread() || r.level() == null || r.level().entities().get(e.uuid()) != e) {
            throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("entity " + type() + " is not owned by this region thread (current thread: "
                    + Thread.currentThread().getName() + ") - call it inside an entityScheduler() task");
        }
        return moveEntity(e, to, flags, () -> { });
    }

    @Override
    public CompletableFuture<Boolean> remove() {
        return onOwner(cur -> {
            cur.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PLUGIN);
            return true;
        }).thenApply(b -> b != null && b);
    }

    // ------------------------------------------------------------------ 자세·물리

    @Override
    public org.domi.furnace.api.entity.Pose pose() { return pose; }

    @Override
    public CompletableFuture<Boolean> setPose(org.domi.furnace.api.entity.Pose p) { return setPose(p, false); }

    @Override
    public CompletableFuture<Boolean> setPose(org.domi.furnace.api.entity.Pose p, boolean fixed) {
        int id = p == null ? org.domi.furnace.api.entity.Pose.STANDING.id() : p.id();
        return onEntity(e -> {
            // Paper CraftEntity#setPose(pose, fixed)
            e.fixedPose = false;
            e.setPose(id);
            e.fixedPose = fixed;
            return true;
        }, false, false);
    }

    @Override
    public boolean fixedPose() { return fixedPose; }

    @Override
    public boolean noPhysics() { return noPhysics; }

    @Override
    public CompletableFuture<Boolean> setNoPhysics(boolean value) {
        return onEntity(e -> {
            e.noPhysics = value;
            return true;
        }, false, false);
    }

    @Override
    public boolean alwaysTickActive() { return alwaysTickActive; }

    @Override
    public CompletableFuture<Boolean> setAlwaysTickActive(boolean value) {
        return onEntity(e -> {
            e.pluginAlwaysActive = value;
            return true;
        }, false, false);
    }

    @Override
    public int trackingRange() { return trackingRange; }

    @Override
    public CompletableFuture<Boolean> setTrackingRange(int blocks) {
        if (blocks < -1) throw new IllegalArgumentException("tracking range: " + blocks);
        return onEntity(e -> {
            e.level().setTrackingRange(e, blocks);
            return true;
        }, false, false);
    }

    @Override
    public int trackingInterval() { return trackingInterval; }

    @Override
    public CompletableFuture<Boolean> setTrackingInterval(int ticks) {
        if (ticks < 0) throw new IllegalArgumentException("tracking interval: " + ticks);
        return onEntity(e -> {
            e.level().setTrackingInterval(e, ticks);
            return true;
        }, false, false);
    }

    // ------------------------------------------------------------------ 영속 데이터·칸

    @Override
    public PersistentDataView persistentData() { return persistentData; }

    @Override
    public CompletableFuture<Boolean> editPersistentData(Consumer<PersistentDataContainer> edit) {
        return onEntity(e -> {
            var tag = e.persistentData(true);
            edit.accept(new NbtPersistentData(tag, false));
            return true;
        }, false, false);
    }

    /** 소유 스레드에서 곧바로: 이 스레드가 엔티티를 가진 region 을 돌리고 있어야 한다(아니면 ThreadOwnershipException). 사라졌으면 false. */
    @Override
    public boolean editPersistentDataNow(Consumer<PersistentDataContainer> edit) {
        if (!(tasks.owner() instanceof Entity e)) return false;
        if (inTransit(e)) throw inTransitError("call it inside editPersistentData or an entityScheduler() task");
        if (e.isRemoved()) return false;
        World w = host.core().world(e.dimensionKey());
        ChunkPos cp = ChunkPos.ofBlock(e.x(), e.z());
        // 전역 빌림 구간이면 그 엔티티의 region 을 빌린다 — 기다리는 사이 경계를 넘었으면 옮겨 간 region 을(위치는 빌린 뒤 다시 읽는다)
        if (org.domi.furnace.server.world.RegionBorrow.claimEntity(e)) cp = ChunkPos.ofBlock(e.x(), e.z());
        Region r = w == null ? null : w.regionizer().ownerOf(cp.x(), cp.z());
        if (r == null || !r.isOwnerThread() || r.level() == null || r.level().entities().get(e.uuid()) != e) {
            throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("entity " + type() + " is not owned by this region thread (current thread: "
                    + Thread.currentThread().getName() + ") - call it inside editPersistentData or an entityScheduler() task");
        }
        edit.accept(new NbtPersistentData(e.persistentData(true), false));
        return true;
    }

    // ------------------------------------------------------------------ 지금 상태

    @Override
    public boolean isOwnedByCurrentThread() {
        if (!(tasks.owner() instanceof Entity e)) return true;   // 사라졌다 — stateNow 는 어느 스레드에서나 빈 값
        if (inTransit(e)) return false;   // 건너는 중 — 아무 스레드도 갖지 않는다(쓰기는 대기열로 맡긴다)
        return org.domi.furnace.server.world.RegionBorrow.claimEntity(e) || e.level().isOwnerThread();
    }

    @Override
    public Optional<org.domi.furnace.api.entity.EntityState> stateNow() {
        // 엔티티를 따라가는 대기열이 지금의 엔티티를 쥐고 있다 — 스폰 이벤트처럼 아직 레벨 목록에 오르기 전에도 찾는다(aiNow 와 같다)
        if (!(tasks.owner() instanceof Entity e)) return Optional.empty();
        if (inTransit(e)) throw inTransitError("use editState");
        if (!org.domi.furnace.server.world.RegionBorrow.claimEntity(e) && !e.level().isOwnerThread()) {
            throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("stateNow() is for entity " + type() + " and can only be called from the region thread that owns it (current thread: "
                    + Thread.currentThread().getName() + ") - use editState");
        }
        return e.isRemoved() ? Optional.empty() : Optional.of(EntityStateImpl.of(host, e));
    }

    @Override
    public <T> CompletableFuture<T> editState(Function<? super org.domi.furnace.api.entity.EntityState, ? extends T> action) {
        java.util.Objects.requireNonNull(action, "action");
        return onEntity(e -> (T) action.apply(EntityStateImpl.of(host, e)), null, true);
    }

    @Override
    public CompletableFuture<Optional<Inventory>> container() {
        if (containerType == null) return RegionFuture.wrap(CompletableFuture.completedFuture(Optional.empty()));
        OwnedInventory.Runner runner = new OwnedInventory.Runner() {
            @Override
            public <T> CompletableFuture<T> run(Function<OwnedInventory.Slots, T> op) {
                return onEntity(e -> op.apply(slotsOf(e)), null, true);
            }
        };
        return RegionFuture.wrap(CompletableFuture.completedFuture(Optional.of(new OwnedInventory(host, containerType, containerSize, runner))));
    }

    @Override
    public Optional<Inventory> containerNow() {
        if (containerType == null) return Optional.empty();
        OwnedInventory.Runner runner = new OwnedInventory.Runner() {
            @Override
            public <T> CompletableFuture<T> run(Function<OwnedInventory.Slots, T> op) {
                // 그 엔티티를 가진 스레드면 곧바로(Bukkit 동기 호출자용) — 결과는 끝난 Future, 아니면 엔티티 대기열
                if (tasks.owner() instanceof Entity e && !e.isRemoved() && isOwnedByCurrentThread()) {
                    try {
                        return CompletableFuture.completedFuture(op.apply(slotsOf(e)));
                    } catch (RuntimeException ex) {
                        return CompletableFuture.failedFuture(ex);
                    }
                }
                return onEntity(e -> op.apply(slotsOf(e)), null, true);
            }
        };
        return Optional.of(new OwnedInventory(host, containerType, containerSize, runner));
    }

    // ------------------------------------------------------------------ NBT(/data entity 경로)

    @Override
    public CompletableFuture<org.domi.furnace.api.nbt.NbtCompound> readNbt() {
        return onEntity(e -> ApiNbt.toApi(DataCommands.entityData(e)), null, true);
    }

    @Override
    public CompletableFuture<Boolean> editNbt(Consumer<org.domi.furnace.api.nbt.NbtCompound> edit) {
        java.util.Objects.requireNonNull(edit, "edit");
        return onEntity(e -> editEntityNbt(e, edit), null, true);
    }

    /** 주인 스레드에서: 읽고 고치고 바뀌었으면 싣는다. */
    static boolean editEntityNbt(org.domi.furnace.server.entity.Rider e, Consumer<org.domi.furnace.api.nbt.NbtCompound> edit) {
        var nbt = ApiNbt.toApi(DataCommands.entityData(e));
        var before = nbt.copy();
        edit.accept(nbt);
        if (nbt.equals(before)) return false;
        DataCommands.setEntityData(e, ApiNbt.toServer(nbt));
        return true;
    }

    /** 소유 스레드에서: 그 엔티티의 살아 있는 칸. */
    private static OwnedInventory.Slots slotsOf(Entity e) {
        if (e instanceof ContainerEntity ce) {
            EntityContainer c = new EntityContainer(ce);
            return new OwnedInventory.Slots() {
                public int size() { return c.size(); }

                public org.domi.furnace.server.entity.ItemStack get(int slot) { return c.get(slot); }

                public void set(int slot, org.domi.furnace.server.entity.ItemStack s) { c.set(slot, s); }
            };
        }
        if (e instanceof InventoryCarrier ic) {
            var inv = ic.getInventory();
            return new OwnedInventory.Slots() {
                public int size() { return inv.size(); }

                public org.domi.furnace.server.entity.ItemStack get(int slot) { return inv.get(slot); }

                public void set(int slot, org.domi.furnace.server.entity.ItemStack s) { inv.set(slot, s); }
            };
        }
        if (e instanceof org.domi.furnace.server.entity.Pillager pl) {
            return new OwnedInventory.Slots() {
                public int size() { return pl.inventorySize(); }

                public org.domi.furnace.server.entity.ItemStack get(int slot) { return pl.inventoryItem(slot); }

                public void set(int slot, org.domi.furnace.server.entity.ItemStack s) { pl.setInventoryItem(slot, s); }
            };
        }
        if (e instanceof org.domi.furnace.server.entity.AbstractHorse h) {
            return new OwnedInventory.Slots() {
                public int size() { return 1 + h.getInventorySize(); }

                public org.domi.furnace.server.entity.ItemStack get(int slot) { return h.containerSlot(slot); }

                public void set(int slot, org.domi.furnace.server.entity.ItemStack s) { h.setContainerSlot(slot, s); }
            };
        }
        throw new IllegalStateException("entity without slots: " + e.type().name());
    }

    static class Living extends EntityHandle implements org.domi.furnace.api.entity.LivingEntity {

        private final float health, maxHealth;
        /** 속성 스냅샷(만든 순간 — 불변, 맵 버전이 같으면 이전 것을 그대로 받는다). */
        private final java.util.Map<org.domi.furnace.server.attribute.Attribute, org.domi.furnace.server.attribute.AttributeMap.View> attrs;

        Living(PluginHost host, LivingEntity e) {
            super(host, e);
            this.health = e.health();
            this.maxHealth = e.maxHealth();
            this.attrs = e.attributes().snapshot();
        }

        private final AttributeApi.Owner attrOwner = new AttributeApi.Owner() {
            @Override
            public <T> CompletableFuture<T> run(Function<org.domi.furnace.server.attribute.AttributeMap, T> task) {
                return onEntity(e -> task.apply(((LivingEntity) e).attributes()), null, true);
            }

            @Override
            public void check() {
                if (!(tasks().owner() instanceof Entity e)) return;
                if (!org.domi.furnace.server.world.RegionBorrow.claimEntity(e) && !e.level().isOwnerThread()) {
                    throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("AttributeInstance of entity " + type()
                            + " can only be used from the region thread that owns it (current thread: " + Thread.currentThread().getName() + ") - use AttributeHandle.edit");
                }
            }
        };

        @Override
        public Optional<org.domi.furnace.api.entity.attribute.AttributeHandle> attribute(org.domi.furnace.api.entity.attribute.Attribute attribute) {
            java.util.Objects.requireNonNull(attribute, "attribute");
            return AttributeApi.handle(attrs, attribute, attrOwner);
        }

        @Override
        public List<org.domi.furnace.api.entity.attribute.Attribute> attributes() { return AttributeApi.keys(attrs); }

        @Override
        public CompletableFuture<Boolean> registerAttribute(org.domi.furnace.api.entity.attribute.Attribute attribute) {
            var a = AttributeApi.server(java.util.Objects.requireNonNull(attribute, "attribute"));
            return attrOwner.run(map -> {
                if (map.has(a)) return false;
                map.register(a);
                return true;
            });
        }

        @Override
        public float health() { return health; }

        @Override
        public float maxHealth() { return maxHealth; }

        @Override
        public CompletableFuture<Void> updateHealth(float h) {
            return onOwner(cur -> {
                if (!(cur instanceof LivingEntity le)) return Boolean.FALSE;
                if (h <= 0f) le.dieFromApi();
                else le.setHealth(h);
                return Boolean.TRUE;
            }).thenAccept(ok -> {
                if (ok == null || !ok) throw new IllegalStateException("could not find the entity in its owning region: " + uniqueId());
            });
        }
    }

    /** AI 가 있는 몹. AI 는 소유 스레드에서 MobAi 로 다룬다. */
    static class MobHandle extends Living implements org.domi.furnace.api.entity.Mob {

        private final boolean tamed;

        MobHandle(PluginHost host, org.domi.furnace.server.entity.Mob e) {
            super(host, e);
            tamed = e instanceof org.domi.furnace.server.entity.TamableAnimal t ? t.isTame()
                    : e instanceof org.domi.furnace.server.entity.AbstractHorse h && h.isTamed();
        }

        @Override
        public boolean tamed() { return tamed; }

        @Override
        public <T> CompletableFuture<T> editAi(Function<? super org.domi.furnace.api.entity.ai.MobAi, ? extends T> action) {
            return onEntity(e -> e instanceof org.domi.furnace.server.entity.Mob m ? (T) action.apply(new MobAiImpl(host, m)) : null, null, true);
        }

        @Override
        public Optional<org.domi.furnace.api.entity.ai.MobAi> aiNow() {
            // 엔티티를 따라가는 대기열이 지금의 몹을 쥐고 있다 — 스폰 이벤트처럼 아직 레벨 목록에 오르기 전에도 찾는다
            if (!(tasks().owner() instanceof org.domi.furnace.server.entity.Mob m)) return Optional.empty();
            if (!org.domi.furnace.server.world.RegionBorrow.claimEntity(m) && !m.level().isOwnerThread()) {
                throw new org.domi.furnace.api.concurrent.ThreadOwnershipException("aiNow() can only be called from the region thread that owns the mob (current thread: "
                        + Thread.currentThread().getName() + ") - use editAi");
            }
            return m.isRemoved() ? Optional.empty() : Optional.of(new MobAiImpl(host, m));
        }
    }

    /** 주민·떠돌이 상인. */
    static class MerchantHandle extends MobHandle implements org.domi.furnace.api.entity.Merchant {

        private final boolean trading;

        MerchantHandle(PluginHost host, org.domi.furnace.server.entity.Mob e) {
            super(host, e);
            this.trading = ((org.domi.furnace.server.trade.Merchant) e).tradingPlayer() != null;
        }

        @Override
        public boolean isTrading() { return trading; }

        private org.domi.furnace.server.world.ItemRegistry items() { return host.core().world().itemRegistry(); }

        @Override
        public CompletableFuture<List<MerchantRecipe>> trades() {
            return onEntity(e -> {
                List<MerchantRecipe> out = new ArrayList<>();
                for (MerchantOffer o : ((org.domi.furnace.server.trade.Merchant) e).offers()) out.add(toApi(o, items()));
                return out;
            }, null, false);
        }

        @Override
        public CompletableFuture<Boolean> setTrades(List<MerchantRecipe> recipes) {
            MerchantOffers offers = new MerchantOffers();
            try {
                for (MerchantRecipe r : recipes) offers.add(toServer(r, items()));
            } catch (IllegalArgumentException ex) {
                return RegionFuture.wrap(CompletableFuture.failedFuture(ex));
            }
            return onEntity(e -> {
                // 바닐라 getOffers 는 비어 있으면 거래표를 만든다(난수 소비) — 통째로 바꿀 때는 그 경로를 거치지 않는다
                if (e instanceof org.domi.furnace.server.entity.Villager v) v.setOffers(offers.copy());
                else if (e instanceof org.domi.furnace.server.entity.WanderingTrader t) t.setOffers(offers.copy());
                else return false;
                return true;
            }, false, false);
        }

        static MerchantRecipe toApi(MerchantOffer o, org.domi.furnace.server.world.ItemRegistry items) {
            var a = ApiConvert.item(o.baseCostAStack(), items);
            var b = ApiConvert.item(o.costBStack(), items);
            return new MerchantRecipe(a, b, ApiConvert.item(o.result(), items), o.uses(), o.maxUses(), o.xp(), o.priceMultiplier(), o.rewardExp(),
                    o.demand(), o.specialPriceDiff(), o.ignoreDiscounts());
        }

        static MerchantOffer toServer(MerchantRecipe r, org.domi.furnace.server.world.ItemRegistry items) {
            ItemCost a = cost(r.ingredient1(), items);
            Optional<ItemCost> b = r.ingredient2().isEmpty() ? Optional.empty() : Optional.of(cost(r.ingredient2(), items));
            var result = ApiConvert.item(r.result(), items);
            var offer = new MerchantOffer(a, b, result, r.uses(), r.maxUses(), r.rewardExp(), r.specialPrice(), r.demand(), r.priceMultiplier(), r.xp());
            offer.setIgnoreDiscounts(r.ignoreDiscounts());
            return offer;
        }

        /** 거래 값: 아이템 + 개수 + 컴포넌트 조건(넣은 컴포넌트가 모두 같아야 맞는다 — 바닐라 ItemCost). 지운 컴포넌트는 조건이 되지 않는다. */
        static ItemCost cost(org.domi.furnace.api.item.ItemStack s, org.domi.furnace.server.world.ItemRegistry items) {
            if (items.idOf(s.type()) < 0) throw new IllegalArgumentException("unknown item: " + s.type());
            java.util.Map<String, Object> comps = new java.util.LinkedHashMap<>();
            for (var e : s.components().entrySet()) comps.put(e.getKey(), org.domi.furnace.server.item.Snbt.parse(e.getValue()));
            return new ItemCost(s.type(), s.amount(), comps);
        }
    }
    /** 마을 주민: 직업·단계(핸들 시점)와 평판(소문). */
    static final class VillagerHandle extends MerchantHandle implements org.domi.furnace.api.entity.Villager {

        private final String profession;
        private final int level;

        VillagerHandle(PluginHost host, org.domi.furnace.server.entity.Villager v) {
            super(host, v);
            String prof = v.profession();
            this.profession = prof.indexOf(':') < 0 ? "minecraft:" + prof : prof;
            this.level = v.villagerLevel();
        }

        @Override
        public String profession() { return profession; }

        @Override
        public int professionLevel() { return level; }

        private static org.domi.furnace.server.entity.gossip.GossipContainer.GossipType kind(org.domi.furnace.api.entity.GossipKind k) {
            return org.domi.furnace.server.entity.gossip.GossipContainer.GossipType.byId(k.key());
        }

        @Override
        public CompletableFuture<Integer> reputation(java.util.UUID target) {
            java.util.Objects.requireNonNull(target, "target");
            return onEntity(e -> ((org.domi.furnace.server.entity.Villager) e).getGossips().getReputation(target, t -> true), null, false);
        }

        @Override
        public CompletableFuture<java.util.Map<org.domi.furnace.api.entity.GossipKind, Integer>> gossip(java.util.UUID target) {
            java.util.Objects.requireNonNull(target, "target");
            return onEntity(e -> {
                java.util.Map<org.domi.furnace.api.entity.GossipKind, Integer> out = new java.util.EnumMap<>(org.domi.furnace.api.entity.GossipKind.class);
                var entries = ((org.domi.furnace.server.entity.Villager) e).getGossips().getGossipEntries().get(target);
                if (entries != null) {
                    for (var k : org.domi.furnace.api.entity.GossipKind.values()) {
                        Integer v = entries.get(kind(k));
                        if (v != null && v != 0) out.put(k, v);
                    }
                }
                return out;
            }, null, false);
        }

        @Override
        public CompletableFuture<Boolean> addGossip(java.util.UUID target, org.domi.furnace.api.entity.GossipKind kind, int value) {
            java.util.Objects.requireNonNull(target, "target");
            java.util.Objects.requireNonNull(kind, "kind");
            return onEntity(e -> {
                ((org.domi.furnace.server.entity.Villager) e).getGossips().add(target, kind(kind), value);
                return true;
            }, false, false);
        }

        @Override
        public CompletableFuture<Boolean> clearGossip(java.util.UUID target) {
            java.util.Objects.requireNonNull(target, "target");
            return onEntity(e -> {
                var g = ((org.domi.furnace.server.entity.Villager) e).getGossips();
                for (var t : org.domi.furnace.server.entity.gossip.GossipContainer.GossipType.values()) g.remove(target, t);
                return true;
            }, false, false);
        }

        @Override
        public CompletableFuture<Boolean> applyReputationEvent(org.domi.furnace.api.entity.ReputationEvent event, java.util.UUID target) {
            java.util.Objects.requireNonNull(event, "event");
            java.util.Objects.requireNonNull(target, "target");
            var type = org.domi.furnace.server.entity.Villager.ReputationEvent.valueOf(event.name());
            return onEntity(e -> {
                ((org.domi.furnace.server.entity.Villager) e).onReputationEvent(type, target);
                return true;
            }, false, false);
        }
    }
}
