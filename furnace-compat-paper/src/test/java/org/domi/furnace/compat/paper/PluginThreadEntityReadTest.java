package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 플러그인이 따로 돌리는 스레드의 몹 읽기: 소유 region 에 부탁해 읽는다(OwnerReads). 바꾸기·틱 스레드는 지금처럼 거절. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PluginThreadEntityReadTest {

    private final NamespacedKey key = new NamespacedKey("furnace", "offthread");
    FurnaceTestServer server;
    org.domi.furnace.api.world.BlockPos at;
    Zombie zombie;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Reader");
        server.tick(3);
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
        var world = (CraftWorld) Compat.player(tp.player()).getWorld();
        zombie = on(() -> {
            Zombie z = world.spawn(new org.bukkit.Location(world, loc.x() + 2, loc.y(), loc.z()), Zombie.class);
            z.getPersistentDataContainer().set(key, PersistentDataType.STRING, "v");
            z.setAdult();   // 자연 생성은 가끔 새끼라 고정
            z.addScoreboardTag("seen");
            return z;
        });
        server.tick(2);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private static <T> CompletableFuture<T> pluginThread(Supplier<T> task) {
        var out = new CompletableFuture<T>();
        new Thread(() -> {
            try {
                out.complete(task.get());
            } catch (Throwable t) {
                out.completeExceptionally(t);
            }
        }, "plugin-nametag").start();
        return out;
    }

    private <T> T drive(CompletableFuture<T> f) throws Exception {
        for (int i = 0; i < 200 && !f.isDone(); i++) server.tick(1);
        return f.get(5, TimeUnit.SECONDS);
    }

    @Test
    void stateAndDataAreReadableFromPluginThreads() throws Exception {
        assertEquals("true v true", drive(pluginThread(() -> zombie.isAdult() + " " + zombie.getPersistentDataContainer().get(key, PersistentDataType.STRING)
                + " " + zombie.getScoreboardTags().contains("seen"))));
        assertTrue(drive(pluginThread(() -> zombie.getPersistentDataContainer().has(key, PersistentDataType.STRING))));
    }

    @Test
    void changesWithAResultAreStillRefused() throws Exception {
        var f = pluginThread(() -> zombie.addScoreboardTag("other"));
        var e = org.junit.jupiter.api.Assertions.assertThrows(java.util.concurrent.ExecutionException.class, () -> drive(f));
        assertInstanceOf(ThreadOwnershipException.class, e.getCause());
        assertFalse(on(() -> zombie.getScoreboardTags().contains("other")));
    }

    @Test
    void regionThreadWaitingForThePluginThreadIsReleased() throws Exception {
        // 서로 기다리기: region 스레드가 플러그인 스레드의 결과를 기다리는 동안 그 스레드가 같은 region 의 몹을 읽는다
        long t0 = System.nanoTime();
        Throwable seen = on(() -> {
            var f = pluginThread(() -> zombie.isAdult());
            try {
                f.get(20, TimeUnit.SECONDS);
                return null;
            } catch (java.util.concurrent.ExecutionException e) {
                return e.getCause();
            } catch (Exception e) {
                return e;
            }
        });
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0);
        assertInstanceOf(ThreadOwnershipException.class, seen);
        assertTrue(seen.getMessage().contains("did not answer"), seen.getMessage());
        assertTrue(millis >= OwnerReads.WAIT_MILLIS && millis < OwnerReads.WAIT_MILLIS + 5000, "waited " + millis + " ms");
        // 풀린 뒤에는 다시 읽힌다(버린 부탁이 남아 막지 않는다)
        assertTrue(drive(pluginThread(() -> zombie.isAdult())));
    }

    @Test
    void removedEntityDataStaysReadable() throws Exception {
        Zombie gone = on(() -> {
            Zombie z = (Zombie) zombie.getWorld().spawnEntity(zombie.getLocation(), org.bukkit.entity.EntityType.ZOMBIE);
            z.getPersistentDataContainer().set(key, PersistentDataType.STRING, "last");
            z.remove();
            return z;
        });
        server.tick(2);
        assertEquals("last", drive(pluginThread(() -> gone.getPersistentDataContainer().get(key, PersistentDataType.STRING))));
        assertEquals("last", on(() -> gone.getPersistentDataContainer().get(key, PersistentDataType.STRING)));
    }

    /** 이름표 플러그인(LevelledMobs): 칸 객체를 직접 만들어 플러그인 스레드에서 채운다 — 엔티티에는 닿지 않는 사본. */
    @Test
    void pluginBuiltDataCopyCanBeWritten() throws Exception {
        var nms = ((org.bukkit.craftbukkit.entity.CraftEntity) zombie).getHandle();
        assertTrue(drive(pluginThread(() -> {
            var slot = new net.minecraft.network.syncher.EntityDataAccessor<>(3, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
            var items = new net.minecraft.network.syncher.SynchedEntityData.DataItem<?>[4];
            items[3] = new net.minecraft.network.syncher.SynchedEntityData.DataItem<>(slot, false);
            var data = new net.minecraft.network.syncher.SynchedEntityData(nms, items);
            data.set(slot, true);
            return data.get(slot);
        })));
        assertFalse(on(() -> zombie.isCustomNameVisible()));
    }

    @Test
    void pluginThreadSeesItsOwnScheduledWrites() throws Exception {
        var own = new NamespacedKey("furnace", "own");
        assertEquals("1 false", drive(pluginThread(() -> {
            zombie.getPersistentDataContainer().set(own, PersistentDataType.INTEGER, 1);   // 예약
            zombie.setRemoveWhenFarAway(false);                                            // 예약
            return zombie.getPersistentDataContainer().get(own, PersistentDataType.INTEGER) + " " + zombie.getRemoveWhenFarAway();
        })));
    }
}
