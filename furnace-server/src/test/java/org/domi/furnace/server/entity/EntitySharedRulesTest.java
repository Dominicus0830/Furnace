// 1.21.3 에서 바뀐 엔티티 공통 규칙: 두 손 바꾸기 이벤트, 저장하지 않는 탈것에는 못 탐, 윈드 차지·mobGriefing 과 탈것·블록 같은 엔티티의 폭발.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Explosion;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.SetEquipment;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntitySharedRulesTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static ItemStack item(String name) { return new ItemStack(ItemContext.id("minecraft:item", name), 1); }

    @Test
    void swappingHandsLeavesOnlyTheOtherSlots() {
        ItemStack sword = item("iron_sword"), shield = item("shield"), helmet = item("iron_helmet");
        List<SetEquipment.Entry> changes = new ArrayList<>(List.of(new SetEquipment.Entry(EquipmentSlot.MAINHAND, shield),
                new SetEquipment.Entry(EquipmentSlot.OFFHAND, sword), new SetEquipment.Entry(EquipmentSlot.HEAD, helmet)));
        assertTrue(LivingEntity.takeHandSwap(changes, List.of(sword, shield, ItemStack.EMPTY)));
        assertEquals(1, changes.size());
        assertEquals(EquipmentSlot.HEAD, changes.get(0).slot());
        List<SetEquipment.Entry> onlyMain = new ArrayList<>(List.of(new SetEquipment.Entry(EquipmentSlot.MAINHAND, shield)));
        assertFalse(LivingEntity.takeHandSwap(onlyMain, List.of(sword)), "한 손만 바뀌었으면 바꾸기가 아니다");
        assertEquals(1, onlyMain.size());
    }

    @Test
    void ridingAVehicleThatIsNotSavedNeedsForce() {
        var level = new BlockPlacementTest.TestLevel();
        Zombie z = new Zombie(level, level.nextEntityId());
        FishingHook hook = new FishingHook(level, level.nextEntityId());
        assertFalse(z.startRiding(hook, false));
        assertTrue(z.startRiding(hook, true));
    }

    @Test
    void explosionsPassByVehiclesAndBlocklikeEntities() {
        var level = new BlockPlacementTest.TestLevel();
        Creeper creeper = new Creeper(level, level.nextEntityId());
        var byMob = new Explosion(level, creeper, 0, 0, 0, 3.0F, false, Explosion.BlockInteraction.DESTROY);
        var byNobody = new Explosion(level, null, 0, 0, 0, 3.0F, false, Explosion.BlockInteraction.DESTROY);
        var cart = AbstractMinecart.create(level, 0, 0, 0, AbstractMinecart.Type.RIDEABLE);
        assertEquals(!level.gameRule("mobGriefing"), cart.ignoreExplosion(byMob));
        assertFalse(cart.ignoreExplosion(byNobody));
        var wind = new Explosion(level, new WindCharge(level, level.nextEntityId()), 0, 0, 0, 1.2F, false, Explosion.BlockInteraction.TRIGGER_BLOCK);
        ArmorStand stand = new ArmorStand(level, level.nextEntityId());
        assertTrue(stand.ignoreExplosion(wind));
        assertFalse(stand.ignoreExplosion(byNobody));
        stand.setInvisible(true);
        assertTrue(stand.ignoreExplosion(byNobody));
        assertTrue(new ItemEntity(level, level.nextEntityId()).ignoreExplosion(wind));
        assertTrue(new ItemFrame(level, level.nextEntityId()).ignoreExplosion(wind));
    }
}
