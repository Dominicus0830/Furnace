// 플레이어 방어구 PlayerArmorChangeEvent(Paper collectEquipmentChanges): 방어구 칸이 바뀐 걸 알아챈 동기에만, 방어구 칸에 대해서만 불린다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerArmorChangeEventTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void firesOnlyForArmorSlotsWhenTheyChange() {
        var log = new ArrayList<String>();
        var env = new PlayerVitalsTest.TestEnv();
        env.events = new GameEvents() {
            @Override public void playerArmorChange(Player p, int slot, ItemStack o, ItemStack n) {
                log.add(slot + ":" + o.isEmpty() + ":" + n.isEmpty());
            }
        };
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.syncEquipment();
        assertEquals(List.of(), log, "빈 몸이면 아무것도 안 부른다");
        p.inventory().set(5, new ItemStack(ItemContext.id("minecraft:item", "minecraft:iron_helmet"), 1));
        p.inventory().set(36, new ItemStack(ItemContext.id("minecraft:item", "minecraft:diamond_sword"), 1));   // 핫바 칸은 방어구가 아니다
        p.syncEquipment();
        assertEquals(List.of("0:true:false"), log);
        p.syncEquipment();
        assertEquals(1, log.size(), "달라진 게 없으면 다시 안 부른다");
        p.inventory().set(5, ItemStack.EMPTY);
        p.syncEquipment();
        assertEquals(List.of("0:true:false", "0:false:true"), log);
    }
}
