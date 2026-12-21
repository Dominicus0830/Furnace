// 활공·헤엄 전환 EntityToggleGlideEvent·EntityToggleSwimEvent(Paper Player.startFallFlying/stopFallFlying, Entity.setSwimming): 취소하면 상태가 그대로.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.types.EndPortalBlock;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ToggleGlideSwimEventTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private final ArrayList<String> log = new ArrayList<>();
    private boolean allow;

    private GameEvents events() {
        return new GameEvents() {
            @Override public boolean playerToggleGlide(Player p, boolean gliding) { log.add("glide" + gliding); return allow; }
            @Override public boolean entityToggleSwim(Entity e, boolean swimming) { log.add("swim" + swimming); return allow; }
        };
    }

    @Test
    void cancelledGlideStaysOff() {
        var env = new PlayerVitalsTest.TestEnv();
        env.events = events();
        var p = new Player(11, UUID.randomUUID(), "E", new ConcurrentEmbeddedChannel());
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -50.0, 0.5, 0.0F, 0.0F, false);
        allow = false;
        ElytraFlight.startFallFlying(p);
        assertFalse(p.isFallFlying());
        assertEquals(java.util.List.of("glidetrue"), log);
        allow = true;
        ElytraFlight.startFallFlying(p);
        assertTrue(p.isFallFlying());
        allow = false;
        ElytraFlight.stopFallFlying(p);
        assertTrue(p.isFallFlying(), "끄기를 취소하면 계속 활공");
        allow = true;
        ElytraFlight.stopFallFlying(p);
        assertFalse(p.isFallFlying());
    }

    @Test
    void cancelledSwimStaysOff() {
        var lvl = new DimensionTestLevel(EndPortalBlock.OVERWORLD);
        lvl.events = events();
        var pig = new Pig(lvl, lvl.nextEntityId());
        allow = false;
        pig.setSwimming(true);
        assertFalse(pig.isSwimming());
        assertEquals(java.util.List.of("swimtrue"), log);
        allow = true;
        pig.setSwimming(true);
        assertTrue(pig.isSwimming());
        log.clear();
        pig.setSwimming(true);
        assertTrue(log.isEmpty(), "값이 같으면 이벤트가 없다");
    }
}
