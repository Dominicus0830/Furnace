// Paper 만의 폭발 규칙(explosion.paper-rules): 0.1 미만 폭발, 머리 없는 피스톤 막기, 드래곤 피해. vanilla 프리셋은 셋 다 바닐라.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Properties;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Explosion;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.PistonMovingBlockEntity;
import org.domi.furnace.server.config.ConfigPresets;
import org.domi.furnace.server.config.OperatorOptions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ExplosionPaperRulesTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @AfterEach
    void restore() { OperatorOptions.install(OperatorOptions.DEFAULT); }

    private static void rules(boolean paper) {
        OperatorOptions d = OperatorOptions.DEFAULT;
        OperatorOptions.install(new OperatorOptions(d.strictChatOrder(), d.unsignedChatAsSystem(), d.serverBrand(), d.announceSleepStatus(),
                d.confirmInterrupt(), d.interruptConfirmSeconds(), d.motdFormat(), d.gravityBlockPortalDupe(), d.sendNamespacedCommands(),
                d.commandRegionDrain(), d.tickWhenEmpty(), paper));
    }

    private static Explosion blast(DimensionTestLevel level, double x, double y, double z, float radius) {
        Explosion e = new Explosion(level, null, x, y, z, radius, false, Explosion.BlockInteraction.DESTROY);
        e.explode();
        return e;
    }

    @Test
    void vanillaPresetTurnsTheRulesOff() {
        Properties props = new Properties();
        props.setProperty(ConfigPresets.KEY, "vanilla");
        ConfigPresets.apply(props);
        assertEquals("false", props.getProperty("explosion.paper-rules"));
        assertTrue(OperatorOptions.DEFAULT.paperExplosionRules());
    }

    @Test
    void tinyExplosionDoesNothingInPaperOnly() {
        for (boolean paper : new boolean[]{true, false}) {
            rules(paper);
            var level = new DimensionTestLevel("minecraft:the_end");
            Cow cow = new Cow(level, level.nextEntityId());
            cow.moveTo(0.5, 100, 0.5, 0.0F, 0.0F);
            level.addFreshEntity(cow);
            float before = cow.health();
            blast(level, 0.5, 100.0, 0.55, 0.09F);   // 발밑에서 0.05 칸
            assertEquals(paper, cow.health() == before, "paper=" + paper);
        }
    }

    @Test
    void movingPistonHeadTakesItsBaseInPaperOnly() {
        Pos head = new Pos(1, 100, 1), base = new Pos(0, 100, 1);
        for (boolean paper : new boolean[]{true, false}) {
            rules(paper);
            var level = new DimensionTestLevel("minecraft:the_end");
            level.setBlock(base, B.defaultState("minecraft:obsidian"), 2 | 16);
            int moving = B.defaultState("minecraft:moving_piston");
            level.setBlock(head, moving, 2 | 16);
            level.setBlockEntity(new PistonMovingBlockEntity(head, moving, B.defaultState("minecraft:piston_head"), Dir.EAST, true, true));
            Explosion e = blast(level, 2.5, 100.5, 1.5, 4.0F);
            assertTrue(e.toBlow().contains(head));
            assertEquals(paper, e.toBlow().contains(base), "paper=" + paper);
        }
    }

    /** 파트 위치를 잡으려고 한 틱 돈다(DragonPartHitTest 와 같다). */
    private static EnderDragon dragon(DimensionTestLevel level) {
        EnderDragon d = new EnderDragon(level, level.nextEntityIds(9));
        d.moveTo(0.5, 100, 8.5, 0.0F, 0.0F);
        d.setNoAi(false);
        level.addFreshEntity(d);
        level.tickEntities(1);
        return d;
    }

    @Test
    void dragonIsMeasuredFromItsBodyInPaper() {
        for (boolean paper : new boolean[]{true, false}) {
            rules(paper);
            var level = new DimensionTestLevel("minecraft:the_end");
            EnderDragon d = dragon(level);
            float before = d.health();
            // 머리 바로 위, 본체 자리에서는 2 × 반경보다 멀다: 바닐라는 머리 파트가 맞고, Paper 는 본체가 범위 밖이라 아무것도 안 맞는다
            double x = d.head.x(), y = d.head.y(0.5), z = d.head.z();
            double dx = d.x() - x, dy = d.y() - y, dz = d.z() - z;
            assertTrue(Math.sqrt(dx * dx + dy * dy + dz * dz) > 5.0, "머리와 본체 자리의 거리");
            blast(level, x, y + 0.6, z, 2.0F);
            assertEquals(paper, d.health() == before, "paper=" + paper);
        }
    }

    @Test
    void dragonCloseToTheBlastIsHurtEitherWay() {
        for (boolean paper : new boolean[]{true, false}) {
            rules(paper);
            var level = new DimensionTestLevel("minecraft:the_end");
            EnderDragon d = dragon(level);
            float before = d.health();
            blast(level, d.x(), d.y() + 1.0, d.z() + 2.0, 6.0F);
            assertTrue(d.health() < before, "paper=" + paper);
        }
    }
}
