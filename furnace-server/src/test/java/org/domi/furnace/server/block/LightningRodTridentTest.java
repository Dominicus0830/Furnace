// 피뢰침(1.20.1): 뇌우 중 집전 삼지창이 맞으면 벼락. 집전이 없거나 뇌우가 아니면 아무 일도 없다.
package org.domi.furnace.server.block;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.LightningBolt;
import org.domi.furnace.server.entity.Projectile;
import org.domi.furnace.server.entity.ThrownTrident;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LightningRodTridentTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean thunder;
        @Override public boolean isThundering() { return thunder; }
        @Override public boolean canSeeSky(Pos pos) { return true; }
    }

    private static long strikes(boolean thunder, boolean channeling) {
        Lvl level = new Lvl();
        level.thunder = thunder;
        Pos pos = new Pos(1, -60, 1);
        level.setBlock(pos, B.defaultState("minecraft:lightning_rod"), 3);
        var s = new org.domi.furnace.server.entity.ItemStack(ItemContext.id("minecraft:item", "minecraft:trident"), 1);
        if (channeling) s = EnchantTools.update(s, m -> m.put("minecraft:channeling", 1));
        var p = new org.domi.furnace.server.entity.Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        var t = new ThrownTrident(level, level.nextEntityId(), p, s);
        int state = level.getBlockState(pos);
        BlockBehaviors.of(state).onProjectileHit(level, state, new Projectile.Hit(null, pos, 1, 1.5, -59.0, 1.5), t);
        return level.entities().tickSnapshot().stream().filter(e -> e instanceof LightningBolt).count();
    }

    @Test
    void onlyChannelingInThunder() {
        assertEquals(1, strikes(true, true));
        assertEquals(0, strikes(false, true));
        assertEquals(0, strikes(true, false));
    }
}
