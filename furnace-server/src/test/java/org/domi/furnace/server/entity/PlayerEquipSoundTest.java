// 바닐라 1.21.1 LivingEntity.onEquipItem 의 플레이어 갈래: 장착 소리가 나는 경우와 안 나는 경우, /item·왼손 칸 경로.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.command.ItemSlots;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerEquipSoundTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final PlayerVitals.Surroundings DRY = new PlayerVitals.Surroundings(true, false, false, false, null, false, -64);

    private static final class Lvl extends BlockPlacementTest.TestLevel {
        final List<String> heard = new ArrayList<>();
        @Override public void playSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch) {
            assertNull(except, "본인도 듣는다");
            heard.add(sound);
        }
    }

    private static ItemStack item(String name) { return new ItemStack(ItemContext.id("minecraft:item", name), 1, null); }

    private static Player player(Lvl level, GameMode mode, int ticks) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, mode, false);
        for (int i = 0; i < ticks; i++) p.vitals().tick(DRY);
        p.currentLevel = level;
        level.heard.clear();
        return p;
    }

    @Test
    void soundOnlyWhenWornInItsSlot() {
        var level = new Lvl();
        var p = player(level, GameMode.SURVIVAL, 5);
        var off = ItemSlots.of(p, 99);
        off.set(item("minecraft:shield"));
        off.set(item("minecraft:shield"));   // 같은 아이템: 없음
        off.set(ItemStack.EMPTY);            // 비우기: 없음
        off.set(item("minecraft:iron_helmet"));   // 입는 칸이 아니다
        ItemSlots.of(p, 98).set(item("minecraft:shield"));   // 주 손
        ItemSlots.of(p, 0).set(item("minecraft:iron_helmet"));   // 단축 칸
        ItemSlots.of(p, 103).set(item("minecraft:iron_helmet"));
        assertEquals(List.of("minecraft:item.armor.equip_generic", "minecraft:item.armor.equip_iron"), level.heard);
    }

    @Test
    void offhandMenuSlotAndSilentCases() {
        var level = new Lvl();
        var p = player(level, GameMode.SURVIVAL, 5);
        p.onEquipItem(EquipmentSlot.CHEST, ItemStack.EMPTY, item("minecraft:elytra"));
        assertEquals(List.of("minecraft:item.armor.equip_elytra"), level.heard);
        var spectator = player(level, GameMode.SPECTATOR, 5);
        ItemSlots.of(spectator, 99).set(item("minecraft:shield"));
        var justJoined = player(level, GameMode.SURVIVAL, 0);
        ItemSlots.of(justJoined, 99).set(item("minecraft:shield"));
        assertTrue(level.heard.isEmpty(), level.heard.toString());
    }
}
