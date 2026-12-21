// 불꽃 로켓 FireworkExplodeEvent(Paper FireworkRocketEntity.tick/onHit*/inactiveTick): 취소하면 터지지 않고, 허용하면 터진다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.entity.ai.behavior.CelebrateVillagersSurvivedRaid;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FireworkExplodeEventTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void cancelKeepsTheRocketFlying() {
        boolean[] allow = {false};
        int[] calls = {0};
        var level = new BlockPlacementTest.TestLevel() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean fireworkExplode(Entity firework) { calls[0]++; return allow[0]; }
                };
            }
        };
        var rocket = new FireworkRocketEntity(level, level.nextEntityId(), 0.5, -59, 0.5, CelebrateVillagersSurvivedRaid.getFirework(DyeColor.RED, 0));
        rocket.setLifetime(2);
        level.addFreshEntity(rocket);
        for (int i = 0; i < 4; i++) rocket.tick();
        assertFalse(rocket.isRemoved(), "취소하면 수명이 다해도 안 터진다");
        assertTrue(calls[0] >= 1);
        allow[0] = true;
        rocket.tick();
        assertTrue(rocket.isRemoved());
    }
}
