// 틱 도중 오류 하나가 region 틱을 깨지 않고, 그 블록 엔티티·엔티티만 빠지며 ServerInternalErrorEvent 가 불리는지(Paper Level.guardEntityTick, LevelChunk.BoundTickingBlockEntity.tick).
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.server.ServerInternalErrorEvent;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerInternalErrorEventTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final class Broken extends BlockEntity {
        final Error linkage;
        int ticks;

        Broken(Pos pos, Error linkage) {
            super("minecraft:furnace", pos, B.defaultState("minecraft:furnace"));
            this.linkage = linkage;
        }

        @Override
        public boolean ticking() { return true; }

        @Override
        public void tick(BlockLevel level) {
            ticks++;
            if (linkage != null) throw linkage;
            throw new IllegalStateException("broken");
        }
    }

    private static final class Healthy extends BlockEntity {
        int ticks;

        Healthy(Pos pos) { super("minecraft:furnace", pos, B.defaultState("minecraft:furnace")); }

        @Override
        public boolean ticking() { return true; }

        @Override
        public void tick(BlockLevel level) { ticks++; }
    }

    @Test
    void aFailingTickRemovesOnlyTheCulpritAndTellsPlugins() throws Exception {
        var plugin = new TestPlugins.Gamma();
        var sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ServerCore core = TestServers.core(tmp, sched);
        PluginHost host = core.plugins();
        try {
            core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                    org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
            plugin.setEnabled(true);
            List<String> seen = new CopyOnWriteArrayList<>();
            host.eventsImpl().subscribe(plugin, ServerInternalErrorEvent.class,
                    e -> seen.add(e.message() + " / " + e.error().getMessage() + " / " + e.isAsync()));
            core.world().submitAtChunk(C00, r -> {
                r.chunkAtBlocking(C00);
                var l = r.level();
                Pos a = new Pos(1, 100, 1), b = new Pos(2, 100, 1), c = new Pos(3, 100, 1);
                for (Pos p : List.of(a, b, c)) l.setBlock(p, B.defaultState("minecraft:furnace"), 2);
                var first = new Broken(a, null);
                var second = new Broken(b, new NoSuchMethodError("gone"));
                var healthy = new Healthy(c);
                l.setBlockEntity(first);
                l.setBlockEntity(second);
                l.setBlockEntity(healthy);
                l.tickBlockEntities(k -> true);
                l.tickBlockEntities(k -> true);
                assertEquals(1, first.ticks, "지운 뒤에는 다시 틱하지 않는다");
                assertEquals(1, second.ticks);
                assertEquals(2, healthy.ticks, "뒤에 있는 것은 그대로 틱한다");
                assertNotSame(first, l.getBlockEntity(a), "블록이 남아 있으면 새로 만들어진다");
                assertNotSame(second, l.getBlockEntity(b));
                assertSame(healthy, l.getBlockEntity(c));
                // 틱 표시가 풀려 있어 새 블록 엔티티가 바로 다음 틱부터 돈다
                var late = new Healthy(a);
                l.setBlockEntity(late);
                l.tickBlockEntities(k -> true);
                assertEquals(1, late.ticks);
                return null;
            }).get(30, TimeUnit.SECONDS);
            assertEquals(List.of("BlockEntity threw exception at minecraft:overworld:1,100,1 / broken / false",
                    "BlockEntity threw exception at minecraft:overworld:2,100,1 / gone / false"), seen);
            seen.clear();
            core.world().submitAtChunk(C00, r -> {
                var l = r.level();
                var cow = new Cow(l, l.nextEntityId()) {
                    @Override
                    public void tick() { throw new IllegalStateException("bad cow"); }
                };
                cow.moveTo(4.5, 100, 4.5, 0, 0);
                assertTrue(l.addFreshEntity(cow));
                l.tickEntities(k -> true);
                assertTrue(cow.isRemoved());
                return null;
            }).get(30, TimeUnit.SECONDS);
            assertEquals(List.of("Entity threw exception at minecraft:overworld:4.5,100.0,4.5 / bad cow / false"), seen);
        } finally {
            host.eventsImpl().unregisterAll(plugin);
            host.close();
            sched.close();
            TestServers.drainIoPools();
        }
    }
}
