package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** LivingEntity 를 1.20.1 바닐라와 견주며 찾은 차이: 몹의 활공, 자다가 죽은 몹의 침대. */
class LivingEntityReview1201Test {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static ItemStack item(String name) { return new ItemStack(ItemContext.id("minecraft:item", name), 1); }

    private static Zombie glider(BlockPlacementTest.TestLevel level) {
        var z = new Zombie(level, level.nextEntityId());
        z.setPos(0.5, 40, 0.5);
        level.addFreshEntity(z);
        z.setItemSlot(EquipmentSlot.CHEST, item("elytra"));
        z.setFallFlyingFlag(true);
        return z;
    }

    /** updateFallFlying·travel: 겉날개를 입은 몹도 활공 공식대로 내려오고 20틱마다 겉날개가 1 닳는다. */
    @Test
    void mobsGlideWithAnElytra() {
        var level = new BlockPlacementTest.TestLevel();
        var z = glider(level);
        for (int i = 0; i < 20; i++) z.tick();
        assertTrue(z.isFallFlyingFlag());
        assertTrue(z.y() > 34, "그냥 떨어지면 20틱에 14칸쯤 내려간다: " + z.y());
        assertEquals(1, ItemTools.damage(z.getItemBySlot(EquipmentSlot.CHEST)));
        var tag = new NbtCompound();
        z.addAdditionalSaveData(tag);
        assertTrue(tag.getBoolean("FallFlying"));
    }

    /** 겉날개가 없거나 다 닳았거나 땅이면 그 틱에 깃발이 꺼진다. */
    @Test
    void glidingStopsWithoutAUsableElytra() {
        var level = new BlockPlacementTest.TestLevel();
        var z = glider(level);
        z.setItemSlot(EquipmentSlot.CHEST, ItemTools.withDamage(item("elytra"), 431));
        z.tick();
        assertFalse(z.isFallFlyingFlag());
    }

    /** die: 자던 몹이 죽으면 일어난 것으로 치고 침대를 비운다. */
    @Test
    void dyingWhileAsleepFreesTheBed() {
        var level = new BlockPlacementTest.TestLevel();
        var bed = new Pos(3, -60, 3);
        level.setBlock(bed, B.defaultState("minecraft:red_bed"), 3, 512);
        var v = new Villager(level, level.nextEntityId());
        v.setPos(0.5, -60, 0.5);
        level.addFreshEntity(v);
        v.startSleeping(bed);
        assertTrue(B.prop("occupied").is(level.getBlockState(bed)));
        v.dieFromApi();
        assertFalse(v.isSleeping());
        assertFalse(B.prop("occupied").is(level.getBlockState(bed)));
    }
}
