// 공개 API 양조 레시피·발사기 동작: 서버 등록에 걸리고, 이름은 플러그인마다 따로며, 플러그인이 꺼지면 그 몫만 풀린다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.recipe.BrewingMix;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.dispenser.DispenseBehaviors;
import org.domi.furnace.server.item.PotionBrewing;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BrewingDispenseApiTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma a = new TestPlugins.Gamma();
    private final TestPlugins.Gamma b = new TestPlugins.Gamma();

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        TestPluginContexts.init(a, host, "brew-a", tmp);
        TestPluginContexts.init(b, host, "brew-b", tmp);
    }

    @AfterEach
    void tearDown() throws Exception {
        PotionBrewing.resetCustomMixes();
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private org.domi.furnace.server.entity.ItemStack stack(String name) {
        return new org.domi.furnace.server.entity.ItemStack(core.world().itemRegistry().idOf("minecraft:" + name), 1);
    }

    @Test
    void brewingMixIsPerPluginAndLeavesWithIt() {
        var brewing = host.brewing();
        brewing.register(a, "gold", BrewingMix.of("minecraft:potion", "diamond", new ItemStack("minecraft:gold_ingot", 1)));
        brewing.register(b, "gold", BrewingMix.of("potion", "emerald", new ItemStack("minecraft:iron_ingot", 1)));
        assertThrows(IllegalArgumentException.class,
                () -> brewing.register(a, "gold", BrewingMix.of("potion", "dirt", new ItemStack("minecraft:stone", 1))), "같은 플러그인 같은 이름");
        var bottle = stack("potion");
        assertTrue(PotionBrewing.hasMix(bottle, stack("diamond")));
        assertEquals("minecraft:gold_ingot", core.world().itemRegistry().nameOf(PotionBrewing.mix(stack("diamond"), bottle).itemId()));

        host.brewing().removeAll(a);
        assertFalse(PotionBrewing.hasMix(bottle, stack("diamond")), "꺼진 플러그인 몫은 지워진다");
        assertTrue(PotionBrewing.hasMix(bottle, stack("emerald")), "다른 플러그인 몫은 남는다");
        assertTrue(brewing.unregister(b, "gold"));
        assertFalse(brewing.unregister(b, "gold"));
    }

    @Test
    void dispenseBehaviorFollowsItsOwner() {
        var arrow = stack("arrow");
        var before = DispenseBehaviors.get(arrow);
        var api = host.dispenseBehaviors();
        api.register(a, "arrow", (w, pos, slot, s) -> s);
        var mine = DispenseBehaviors.get(arrow);
        assertNotSame(before, mine);
        assertFalse(api.unregister(b, "minecraft:arrow"), "남의 것은 못 뗀다");
        api.register(b, "minecraft:arrow", (w, pos, slot, s) -> s);
        host.dispenseBehaviors().removeAll(a);
        assertNotSame(before, DispenseBehaviors.get(arrow), "나중에 건 b 의 것이 남는다");
        host.dispenseBehaviors().removeAll(b);
        assertSame(before, DispenseBehaviors.get(arrow), "서버 기본으로 돌아간다");
    }
}
