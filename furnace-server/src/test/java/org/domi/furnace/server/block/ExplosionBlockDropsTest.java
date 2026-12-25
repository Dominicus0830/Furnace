// 폭발이 블록을 부술 때 바닐라 BlockBehaviour.onExplosionHit 이 하는 일: 숨은 좀벌레, 플레이어가 일으킨 폭발의 경험치, 떨군 스택 합치기.
// 그리고 윈드 차지: 브리즈의 것은 mobGriefing 을 따르고, 나는 플레이어는 밀리지 않는다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.entity.BreezeWindCharge;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.ExperienceOrb;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PrimedTnt;
import org.domi.furnace.server.entity.Silverfish;
import org.domi.furnace.server.entity.WindCharge;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ExplosionBlockDropsTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final class Level extends BlockPlacementTest.TestLevel {
        String off = "";

        @Override public boolean gameRule(String name) { return !name.equals(off) && super.gameRule(name); }
    }

    private static final Pos CENTER = new Pos(5, -55, 5);

    private static void blast(Level level, String block, Player by) {
        int state = B.defaultState(B.id("minecraft:" + block));
        for (int d = 0; d < 6; d++) level.setBlock(CENTER.relative(d), state, 2 | 16);
        PrimedTnt tnt = new PrimedTnt(level, level.nextEntityId());
        tnt.moveTo(5.5, -54.5, 5.5, 0, 0);
        if (by != null) tnt.setOwner(by);
        Explosion e = new Explosion(level, tnt, 5.5, -54.5, 5.5, 4.0F, false, Explosion.BlockInteraction.DESTROY_WITH_DECAY);
        e.explode();
        e.finalizeExplosion(true);
        for (int d = 0; d < 6; d++) assertTrue(B.isAir(level.getBlockState(CENTER.relative(d))), block + " 이 부서졌다");
    }

    private static long count(Level level, Class<? extends Entity> type) {
        return level.entities().tickSnapshot().stream().filter(type::isInstance).count();
    }

    private static Player player() {
        var p = new Player(11, java.util.UUID.randomUUID(), "E", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(new SculkPlayerDeathTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -50.0, 0.5, 0.0F, 0.0F, false);
        return p;
    }

    @Test
    void infestedBlocksReleaseSilverfish() {
        Level level = new Level();
        blast(level, "infested_stone", null);
        assertEquals(6, count(level, Silverfish.class));
        Level noDrops = new Level();
        noDrops.off = "doTileDrops";
        blast(noDrops, "infested_stone", null);
        assertEquals(0, count(noDrops, Silverfish.class), "doTileDrops 가 꺼져 있으면 나오지 않는다");
    }

    @Test
    void oreGivesExperienceOnlyWhenAPlayerCausedTheBlast() {
        Level level = new Level();
        blast(level, "diamond_ore", null);
        assertEquals(0, count(level, ExperienceOrb.class));
        Level byPlayer = new Level();
        blast(byPlayer, "diamond_ore", player());
        assertTrue(count(byPlayer, ExperienceOrb.class) > 0);
    }

    @Test
    void dropsMergeOnlyWhenBothFitInOneStack() {
        int snowball = ItemContext.id("minecraft:item", "minecraft:snowball"), clay = ItemContext.id("minecraft:item", "minecraft:clay_ball");
        assertEquals(List.of(14, 4), merged(snowball, 14, 4), "둘이 합쳐 16개를 넘으면 나누어 담지 않는다");
        assertEquals(List.of(16), merged(snowball, 12, 4));
        assertEquals(List.of(16, 2), merged(clay, 14, 4), "64개짜리는 16개까지 채우고 남긴다");
    }

    private static List<Integer> merged(int item, int... counts) {
        List<Object[]> drops = new ArrayList<>();
        for (int n : counts) Explosion.addOrAppendStack(drops, new ItemStack(item, n), CENTER);
        return drops.stream().map(d -> ((ItemStack) d[0]).count()).toList();
    }

    @Test
    void breezeWindChargeObeysMobGriefing() {
        for (boolean griefing : new boolean[] {true, false}) {
            for (boolean breeze : new boolean[] {true, false}) {
                Level level = new Level();
                if (!griefing) level.off = "mobGriefing";
                int closed = B.defaultState(B.id("minecraft:oak_trapdoor"));
                Pos pos = new Pos(5, -60, 5);
                level.setBlock(pos, closed, 3);
                var charge = breeze ? new BreezeWindCharge(level, level.nextEntityId()) : new WindCharge(level, level.nextEntityId());
                charge.moveTo(5.5, -59.0, 5.5, 0, 0);
                charge.explodeAt(5.5, -59.5, 5.5);
                assertEquals(griefing || !breeze, level.getBlockState(pos) != closed, "mobGriefing " + griefing + ", 브리즈 " + breeze);
            }
        }
    }

    @Test
    void windChargeDoesNotPushFlyingPlayers() {
        Player p = player();
        var calc = new Explosion.WindCalculator(1.22F);
        assertEquals(1.22F, calc.knockbackMultiplier(p));
        p.vitals().loadGameTypes(null, GameMode.CREATIVE, false);
        p.vitals().setFlying(true);
        assertEquals(0.0F, calc.knockbackMultiplier(p));
    }
}
