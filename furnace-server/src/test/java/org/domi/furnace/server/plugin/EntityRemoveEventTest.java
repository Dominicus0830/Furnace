// EntityRemoveEvent(Paper CraftEventFactory.callEntityRemoveEvent): 원인이 있는 지우기만 지우기 직전에 오고(죽음·사라짐·세상 밖·플러그인),
// 원인 없는 discard 와 플레이어는 내지 않는다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.entity.EntityRemoveEvent;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ArmorStand;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EntityRemoveEventTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        plugin.setEnabled(true);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private <T> T at(java.util.function.Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    private void on(java.util.function.Consumer<EntityRemoveEvent> h) {
        host.eventsImpl().subscribe(plugin, EntityRemoveEvent.class, h);
    }

    @Test
    void causesFireBeforeRemovalAndPlainDiscardIsQuiet() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(e -> log.add(e.entity().type() + ":" + e.cause() + ":" + e.entity().isValid()));
        boolean[] gone = at(r -> {
            var level = r.level();
            Cow quiet = new Cow(level, level.nextEntityId());
            quiet.moveTo(8, -50, 8, 0, 0);
            level.addFreshEntity(quiet);
            quiet.discard();                                       // 바닐라 discard: 원인 없음 → 이벤트 없음
            ArmorStand stand = new ArmorStand(level, level.nextEntityId());
            stand.moveTo(9, -50, 9, 0, 0);
            level.addFreshEntity(stand);
            stand.kill();                                          // DEATH
            var item = new ItemEntity(level, level.nextEntityId(), 10, -50, 10, org.domi.furnace.server.block.B.stack("minecraft:stick", 1));
            level.addFreshEntity(item);
            for (int i = 0; i < 6001 && !item.isRemoved(); i++) item.inactiveTick();   // 수명 6000 → DESPAWN
            var falling = new ItemEntity(level, level.nextEntityId(), 11, -50, 11, org.domi.furnace.server.block.B.stack("minecraft:stick", 1));
            level.addFreshEntity(falling);
            falling.moveTo(11, level.minBuildHeight() - 65, 11, 0, 0);
            falling.checkBelowWorld();                             // 살아 있지 않은 것은 바로 OUT_OF_WORLD(산 것은 피해를 받는다)
            return new boolean[] {quiet.isRemoved(), stand.isRemoved(), item.isRemoved(), falling.isRemoved()};
        });
        assertArrayEquals(new boolean[] {true, true, true, true}, gone);
        assertEquals(List.of("minecraft:armor_stand:DEATH:true", "minecraft:item:DESPAWN:true", "minecraft:item:OUT_OF_WORLD:true"), log,
                "지우기 직전(아직 유효)에 원인과 함께 온다");
    }

    @Test
    void pluginRemoveIsPluginCause() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(e -> log.add(e.entity().type() + ":" + e.cause()));
        var handle = at(r -> {
            Cow c = new Cow(r.level(), r.level().nextEntityId());
            c.moveTo(8, -50, 8, 0, 0);
            r.level().addFreshEntity(c);
            return EntityHandle.of(host, c);
        });
        assertTrue(handle.remove().get(30, TimeUnit.SECONDS));
        assertEquals(List.of("minecraft:cow:PLUGIN"), log);
    }
}
