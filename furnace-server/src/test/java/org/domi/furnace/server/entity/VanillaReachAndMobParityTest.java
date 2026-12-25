// 장면 대조에서 남은 차이를 바닐라·Paper 1.21.1 에 맞춘 것: 크리에이티브 손 거리, 난이도 패킷, AI 없는 몹의 속도,
// 엔더마이트 수명, 불에 안 타는 생물, 거래 저장 칸.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.ChangeDifficulty;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.trade.ItemCost;
import org.domi.furnace.server.trade.MerchantOffer;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VanillaReachAndMobParityTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    private static Player player(EmbeddedChannel ch) {
        var p = new Player(5, UUID.randomUUID(), "A", ch);
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        return p;
    }

    @Test
    void creativeAddsReachAndSurvivalRemovesIt() {
        Player p = player(new EmbeddedChannel());
        p.vitals().loadGameTypes(null, GameMode.CREATIVE, false);
        p.syncAttributes();
        assertEquals(5.0, p.blockInteractionRange());
        assertEquals(5.0, p.entityInteractionRange());
        var saved = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        p.saveAttributes(saved);
        assertFalse(saved.toString().contains("creative_mode"), "저장하지 않는 수정자");

        AABB far = new AABB(p.x() + 5.5, p.y(), p.z(), p.x() + 6.5, p.y() + 2, p.z() + 1);
        assertTrue(p.canInteractWithEntity(far, 1.0), "크리에이티브 5 + 1");
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.syncAttributes();
        assertEquals(4.5, p.blockInteractionRange());
        assertEquals(3.0, p.entityInteractionRange());
        assertFalse(p.canInteractWithEntity(far, 1.0), "서바이벌 3 + 1");
        assertNotNull(p.attributes().get(Attribute.BLOCK_INTERACTION_RANGE));
    }

    @Test
    void difficultyChangeTellsPlayersInThatWorld(@TempDir Path tmp) {
        var sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        try {
            ServerCore core = TestServers.core(tmp, sched);
            var ch = new EmbeddedChannel();
            Player p = player(ch);
            core.world(p.dimension()).playerOnline(p);
            core.setDifficulty(core.world(p.dimension()), Difficulty.HARD, true);
            ch.runPendingTasks();
            List<Integer> ids = new ArrayList<>();
            Object o;
            while ((o = ch.readOutbound()) != null) {
                ByteBuf b = (ByteBuf) o;
                int id = Types.readVarInt(b);
                if (id == ChangeDifficulty.ID) assertEquals(Difficulty.HARD.id(), b.readUnsignedByte());
                ids.add(id);
                b.release();
            }
            assertTrue(ids.contains(ChangeDifficulty.ID), ids.toString());
        } finally {
            sched.close();
        }
    }

    @Test
    void mobsWithoutAiLoseSpeedAndKeepPlace() {
        var level = new BlockPlacementTest.TestLevel();
        Pig pig = new Pig(level, level.nextEntityId());
        pig.moveTo(0.5, -60, 0.5, 0, 0);
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        pig.setDeltaMovement(1.0, 0.0, 0.0);
        pig.tick();
        assertEquals(0.98, pig.vx(), 1e-9);
        assertEquals(0.5, pig.x());

        ArmorStand stand = new ArmorStand(level, level.nextEntityId());
        stand.moveTo(8.5, -60, 0.5, 0, 0);
        stand.setNoGravity(true);
        level.addFreshEntity(stand);
        stand.setDeltaMovement(1.0, 0.0, 0.0);
        stand.tick();
        assertEquals(0.98, stand.vx(), 1e-9);
        assertEquals(8.5, stand.x());
    }

    @Test
    void endermiteAgesUnlessPersistent() {
        var level = new BlockPlacementTest.TestLevel();
        Endermite mortal = new Endermite(level, level.nextEntityId());
        Endermite kept = new Endermite(level, level.nextEntityId());
        kept.setPersistenceRequired();
        for (Endermite e : List.of(mortal, kept)) {
            e.moveTo(0.5, -60, 0.5, 0, 0);
            level.addFreshEntity(e);
            e.tick();
        }
        assertEquals(1, mortal.life());
        assertEquals(0, kept.life());
    }

    @Test
    void fireImmuneMobDoesNotStayOnFire() {
        var level = new BlockPlacementTest.TestLevel();
        ZombifiedPiglin piglin = new ZombifiedPiglin(level, level.nextEntityId());
        piglin.moveTo(0.5, -60, 0.5, 0, 0);
        piglin.setNoAi(true);
        level.addFreshEntity(piglin);
        piglin.setItemSlot(EquipmentSlot.HEAD, Mob.stackOf("minecraft:leather_helmet"));   // 낮 햇빛이 다시 붙이는 우연(약 4%)을 막는다
        piglin.setRemainingFireTicks(100);
        piglin.tick();
        assertTrue(piglin.remainingFireTicks() <= 0, "남은 틱 " + piglin.remainingFireTicks());
    }

    @Test
    void offerSavesOnlyNonDefaultFieldsAndReadsBack() {
        var plain = new MerchantOffer(new ItemCost("minecraft:emerald", 1), Optional.empty(), new ItemStack(ItemContext.id("minecraft:item", "minecraft:apple"), 1),
                0, 4, true, 0, 0, 0.0F, 1);
        var saved = Villager.writeOffer(plain);
        assertEquals(java.util.Set.of("buy", "sell"), saved.tags().keySet());
        var back = Villager.readOffer(saved);
        assertEquals(4, back.maxUses());
        assertEquals(1, back.xp());
        assertTrue(back.rewardExp());

        var used = new MerchantOffer(new ItemCost("minecraft:emerald", 1), Optional.empty(), plain.result(), 2, 12, false, -3, 5, 0.05F, 10);
        var again = Villager.readOffer(Villager.writeOffer(used));
        assertEquals(2, again.uses());
        assertEquals(12, again.maxUses());
        assertFalse(again.rewardExp());
        assertEquals(-3, again.specialPriceDiff());
        assertEquals(5, again.demand());
        assertEquals(0.05F, again.priceMultiplier());
        assertEquals(10, again.xp());
    }
}
