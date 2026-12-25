// 날고 있는 엔더 진주를 던진 플레이어와 함께 저장하고 되살린다(ServerPlayer.saveEnderPearls·loadAndSpawnEnderpearls, PlayerList.remove).
package org.domi.furnace.server.entity;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.api.event.entity.EntityRemoveEvent;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 진주는 주인과 다른 region·차원에 있을 수 있어, 태그는 진주마다 제 스레드에서 만들고 파일은 모두 모은 뒤 쓴다.
 * 나갈 때는 진주가 하나 저장될 때마다 그때까지 모인 것을 모두 다시 쓴다(진주가 있는 region 이 멈춰도 나머지는 남는다).
 */
public final class PlayerPearlSave {
    static final String KEY = "ender_pearls";
    private static final String DIMENSION = "ender_pearl_dimension";
    private static final Logger LOG = LoggerFactory.getLogger(PlayerPearlSave.class);

    private PlayerPearlSave() {}

    /** 자동 저장(플레이어의 주인 region 스레드). */
    public static void autosave(Player p, Executor io, Path worldDir) {
        if (p.quitPearls != null) return;
        List<ThrownEnderpearl> flying = new ArrayList<>(p.enderPearls());
        Queue<NbtCompound> tags = new ConcurrentLinkedQueue<>(p.loadingPearls.values());
        if (flying.isEmpty() && tags.isEmpty() && !p.pearlsOnDisk) return;
        p.pearlsOnDisk = !flying.isEmpty() || !tags.isEmpty();
        AtomicInteger left = new AtomicInteger(flying.size() + 1);
        Runnable one = () -> {
            if (left.decrementAndGet() == 0) submit(p, io, worldDir, tags, false);
        };
        for (ThrownEnderpearl pearl : flying) {
            onPearlThread(pearl, () -> {
                try {
                    NbtCompound tag = tag(pearl);
                    if (tag != null) tags.add(tag);
                } finally {
                    one.run();
                }
            }, one);
        }
        one.run();
    }

    /** 퇴장(플레이어의 주인 region 스레드, PlayerList.remove): 진주를 저장하고 월드에서 뺀다. 두 번 불러도 같다. */
    public static void onDisconnect(Player p, Executor io, Path worldDir) {
        boolean onDisk = p.pearlsOnDisk;
        p.pearlsOnDisk = false;
        Queue<NbtCompound> kept = quitQueue(p);
        for (Integer key : p.loadingPearls.keySet()) {   // 청크를 기다리느라 아직 넣지 못한 진주
            NbtCompound tag = p.loadingPearls.remove(key);
            if (tag != null) kept.add(tag);
        }
        if (onDisk || !kept.isEmpty()) submit(p, io, worldDir, kept, true);
        for (ThrownEnderpearl pearl : p.enderPearls()) onPearlThread(pearl, () -> release(p, pearl, io, worldDir), () -> { });
    }

    /** 저장·종료(그 region 스레드): 이 region 에 남은, 주인이 나간 진주를 그 플레이어 데이터로 옮긴다(틱을 기다리지 않는다). */
    public static void releaseHere(ChunkLevel level, Executor io, Path worldDir) {
        List<ThrownEnderpearl> here = null;
        for (Entity e : level.entities().all()) {
            if (e instanceof ThrownEnderpearl pearl && pearl.lastOwner() instanceof Player p && p.isDisconnected()) {
                if (here == null) here = new ArrayList<>();
                here.add(pearl);
            }
        }
        if (here != null) for (ThrownEnderpearl pearl : here) release((Player) pearl.lastOwner(), pearl, io, worldDir);
    }

    private static void release(Player p, ThrownEnderpearl pearl, Executor io, Path worldDir) {
        NbtCompound tag = tag(pearl);
        if (tag == null) return;
        Queue<NbtCompound> kept = quitQueue(p);
        kept.add(tag);
        pearl.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER, EntityRemoveEvent.Cause.PLAYER_QUIT);
        submit(p, io, worldDir, kept, true);
    }

    private static Queue<NbtCompound> quitQueue(Player p) {
        synchronized (p.enderPearls()) {
            if (p.quitPearls == null) p.quitPearls = new ConcurrentLinkedQueue<>();
            return p.quitPearls;
        }
    }

    /** 진주의 저장 태그(진주를 가진 스레드에서). 이미 빠졌으면 null. */
    private static NbtCompound tag(ThrownEnderpearl pearl) {
        if (pearl.isRemoved()) return null;
        NbtCompound tag = pearl.save();
        if (tag != null) tag.putString(DIMENSION, pearl.level().dimension());
        return tag;
    }

    /** 진주를 가진 스레드에서 task(지금 그 스레드면 곧바로). 그전에 진주가 빠지면 gone. */
    private static void onPearlThread(ThrownEnderpearl pearl, Runnable task, Runnable gone) {
        if (pearl.level().isOwnerThread()) task.run();
        else if (pearl.apiTasks().schedule(task, gone, 1L, -1L) == null) gone.run();
    }

    private static void submit(Player p, Executor io, Path worldDir, Queue<NbtCompound> tags, boolean quit) {
        if (io == null || worldDir == null) return;
        UUID id = p.uuid();
        try {
            io.execute(() -> {
                synchronized (p.enderPearls()) {   // 여러 region 이 넣은 쓰기가 겹쳐도 마지막에 쓰는 것이 가장 많이 모은 것이다
                    if (!quit && p.quitPearls != null) return;   // 자동 저장이 모으는 동안 나갔다
                    try {
                        NbtList list = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
                        for (NbtCompound t : tags) list.add(t);
                        PlayerData.saveEnderPearls(worldDir, id, list.size() == 0 ? null : list);
                    } catch (RuntimeException e) {
                        LOG.error(Lang.t("pearl.save-failed", p.name()), e);
                    }
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            LOG.error(Lang.t("pearl.save-refused", p.name()));
        }
    }

    /** 접속(주인 region 스레드, placeNewPlayer): 저장된 진주를 제 차원에 다시 띄운다. 그 청크를 올린 뒤에 넣는다. */
    public static void restore(Player p, World world, NbtCompound saved) {
        if (saved == null || world == null || !(saved.tags().get(KEY) instanceof NbtList list)) return;
        p.pearlsOnDisk = true;
        for (int i = 0; i < list.size(); i++) {
            if (!(list.get(i) instanceof NbtCompound tag) || !(tag.tags().get(DIMENSION) instanceof String dimension)) continue;
            World target = dimension.equals(world.dimension()) ? world : world.otherWorld(dimension);
            NbtList pos = tag.getList("Pos");
            if (target == null || target.isUnloaded() || pos == null || pos.size() < 3) {
                LOG.warn("Trying to load ender pearl without level ({}) being loaded, skipping", dimension);
                continue;
            }
            int key = i, x = Entity.floor(((Number) pos.get(0)).doubleValue()), z = Entity.floor(((Number) pos.get(2)).doubleValue());
            p.loadingPearls.put(key, tag);
            target.withTravelChunks(new PortalTravel(dimension, x, z, 0, 0, lvl -> null), lvl -> {
                if (lvl == null || p.loadingPearls.remove(key) == null) return;   // 청크를 못 올렸거나(다음 저장에 남는다) 그새 나갔다
                Entity e = Entities.load(lvl, tag.copy());
                if (e instanceof ThrownEnderpearl pearl && lvl.addFreshEntity(pearl)) {
                    if (pearl.getOwner() == null && p.uuid().equals(pearl.ownerUuid())) pearl.setOwner(p);
                    ThrownEnderpearl.holdChunks(lvl, x >> 4, z >> 4);
                    if (p.isDisconnected()) release(p, pearl, target.playerIo(), target.worldDir());
                } else {
                    LOG.warn("Failed to spawn player ender pearl in level ({}), skipping", dimension);
                }
            });
        }
    }
}
