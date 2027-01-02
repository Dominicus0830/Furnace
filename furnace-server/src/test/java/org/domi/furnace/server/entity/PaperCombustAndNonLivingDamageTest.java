// Paper 1.21.1 이 부르는 두 묶음: 생물이 아닌 엔티티 피해 이벤트(callNonLivingEntityDamageEvent, BASE 하나)와
// 불붙음 이벤트(EntityCombustEvent·ByBlock·ByEntity) — 부르는 자리, 취소했을 때 남는 상태가 Paper 와 같은지.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PaperCombustAndNonLivingDamageTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    record Combusted(Rider target, float seconds, Rider combuster, Pos block, boolean byBlock) {}

    record Damaged(Entity target, String cause, float amount, boolean startCancelled) {}

    private static final class EventLevel extends BlockPlacementTest.TestLevel {
        final List<Combusted> combusts = new ArrayList<>();
        final List<Damaged> damages = new ArrayList<>();
        boolean cancelCombust, uncancelDamage, cancelDamage;
        float combustSeconds = Float.NaN;
        final GameEvents events = new GameEvents() {
            @Override public boolean wantsCombust() { return true; }

            @Override
            public float entityCombust(Rider target, float seconds, Rider combuster, Pos block, boolean byBlock) {
                combusts.add(new Combusted(target, seconds, combuster, block, byBlock));
                return cancelCombust ? Float.NaN : Float.isNaN(combustSeconds) ? seconds : combustSeconds;
            }

            @Override
            public float nonLivingDamage(Entity e, String cause, float amount, Rider causing, Rider direct, boolean startCancelled) {
                damages.add(new Damaged(e, cause, amount, startCancelled));
                boolean cancelled = (startCancelled && !uncancelDamage) || cancelDamage;
                return cancelled ? Float.NaN : amount;
            }
        };

        @Override
        protected LevelServices services() {
            return new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public GameEvents gameEvents() { return events; }
            };
        }
    }

    private static Zombie zombie(EventLevel level) {
        var z = new Zombie(level, level.nextEntityId());
        z.moveTo(0.5, -60, 0.5, 0, 0);
        return z;
    }

    @Test
    void plainIgniteCallsTheEventAndUsesItsDuration() {
        var level = new EventLevel();
        var z = zombie(level);
        level.combustSeconds = 2.0F;
        z.igniteForSeconds(8.0F);
        assertEquals(List.of(new Combusted(z, 8.0F, null, null, false)), level.combusts);
        assertEquals(40, z.remainingFireTicks(), "처리기가 바꾼 2초");
        level.cancelCombust = true;
        z.clearFire();
        z.igniteForSeconds(8.0F);
        assertEquals(0, z.remainingFireTicks(), "취소면 붙지 않는다");
    }

    @Test
    void fireBlockIsByBlockAndCancelUndoesTheTick() {
        var level = new EventLevel();
        var z = zombie(level);
        Pos fire = new Pos(0, -60, 0);
        int s = Blocks.get().defaultState("minecraft:fire");
        z.setRemainingFireTicks(-1);
        level.cancelCombust = true;
        B.behavior(s).entityInside(s, level, fire, z);
        assertEquals(new Combusted(z, 8.0F, null, fire, true), level.combusts.getFirst());
        assertEquals(-1, z.remainingFireTicks(), "Paper: 취소면 +1 을 되돌린다");
    }

    @Test
    void lavaIsByBlockOnlyForAnUnlitLivingEntity() {
        var level = new EventLevel();
        var z = zombie(level);
        z.lavaIgnite();
        assertEquals(1, level.combusts.size());
        assertTrue(level.combusts.getFirst().byBlock(), "용암 칸을 몰라도 블록 쪽");
        z.lavaIgnite();
        assertEquals(1, level.combusts.size(), "이미 불붙은 생물은 이벤트 없이 15초");
        var item = new ItemEntity(level, level.nextEntityId(), 0.5, -60, 0.5, new ItemStack(ItemContext.id("minecraft:item", "stone"), 1));
        level.combusts.clear();
        item.lavaIgnite();
        assertTrue(level.combusts.isEmpty(), "생물이 아니면 이벤트 없이");
    }

    @Test
    void zombieAndFireballIgniteByEntity() {
        var level = new EventLevel();
        var z = zombie(level);
        var target = zombie(level);
        Combust.byEntity(level, target, z, 4.0F);
        assertEquals(new Combusted(target, 4.0F, z, null, false), level.combusts.getFirst());
        assertEquals(80, target.remainingFireTicks());
    }

    @Test
    void itemDamageEventCancelKeepsTheItem() {
        var level = new EventLevel();
        var item = new ItemEntity(level, level.nextEntityId(), 0.5, -60, 0.5, new ItemStack(ItemContext.id("minecraft:item", "stone"), 1));
        level.cancelDamage = true;
        assertFalse(item.hurt(Entity.Damage.of(org.domi.furnace.server.entity.damage.DamageType.byKey("cactus")), 3.0F));
        assertEquals(5, item.health());
        assertEquals(new Damaged(item, "cactus", 3.0F, false), level.damages.getFirst());
        level.cancelDamage = false;
        assertTrue(item.hurt(Entity.Damage.of(org.domi.furnace.server.entity.damage.DamageType.byKey("cactus")), 3.0F));
        assertEquals(2, item.health());
    }

    @Test
    void invisibleArmorStandStartsCancelledAndAPluginCanBreakIt() {
        var level = new EventLevel();
        var stand = new ArmorStand(level, level.nextEntityId());
        stand.moveTo(0.5, -60, 0.5, 0, 0);
        stand.setInvisible(true);
        var explosion = Entity.Damage.EXPLOSION;
        assertFalse(stand.hurt(explosion, 4.0F));
        assertTrue(level.damages.getFirst().startCancelled(), "Paper: 보이지 않는 거치대는 처음부터 취소");
        assertFalse(stand.isRemoved(), "아무도 안 풀면 바닐라처럼 남는다");
        level.uncancelDamage = true;
        stand.hurt(explosion, 4.0F);
        assertTrue(stand.isRemoved(), "취소를 풀면 폭발에 부서진다");
    }

    @Test
    void enderPearlTeleportsAMobOwnerWithoutHurtingIt() {
        var level = new EventLevel();
        var z = zombie(level);
        float hp = z.health();
        var pearl = new ThrownEnderpearl(level, level.nextEntityId());
        pearl.moveTo(5.5, -60, 5.5, 0, 0);
        pearl.setOwner(z);
        pearl.onHit(new Projectile.Hit(null, new Pos(5, -61, 5), 1, 5.5, -60, 5.5));
        assertEquals(5.5, z.x());
        assertEquals(hp, z.health(), "1.21.1: 플레이어가 아닌 주인은 낙하 피해가 없다");
        assertTrue(pearl.isRemoved());
    }
}
