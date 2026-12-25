package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.entity.TeleportFlag;
import java.util.ArrayList;
import java.util.Set;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.util.LazyPlayerSet;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 서버·명령 shim 5부: CraftServer.getHandle·getQueryPlugins, LazyPlayerSet, CraftPlayer 비율 체력·상대 이동 표시(Paper 1.21.1 바이트코드와 같은 동작). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsServerRootsPart5Test {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftPlayer bukkit;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Scaler");
        server.tick(3);
        bukkit = (CraftPlayer) Compat.player(tp.player());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void serverHandleIsTheDedicatedPlayerList() {
        assertSame(net.minecraft.server.dedicated.DedicatedServer.INSTANCE.getPlayerList(), CraftServer.INSTANCE.getHandle());
        assertTrue(CraftServer.INSTANCE.getQueryPlugins());
    }

    @Test
    void lazyPlayerSetFillsOnFirstUse() {
        var set = new LazyPlayerSet(net.minecraft.server.MinecraftServer.getServer());
        assertTrue(set.isLazy());
        assertTrue(set.contains(bukkit));
        assertTrue(!set.isLazy());
    }

    @Test
    void relativeFlagsMapLikePaper() {
        // 1.21.2: 바닐라에 속도 상대 표시가 생겨 Paper 는 속도 쪽만 옮긴다(위치·각도는 null)
        assertEquals(TeleportFlag.Relative.VELOCITY_X, CraftPlayer.deltaRelativeToAPI(Relative.DELTA_X));
        assertEquals(TeleportFlag.Relative.VELOCITY_Y, CraftPlayer.deltaRelativeToAPI(Relative.DELTA_Y));
        assertEquals(TeleportFlag.Relative.VELOCITY_Z, CraftPlayer.deltaRelativeToAPI(Relative.DELTA_Z));
        assertEquals(TeleportFlag.Relative.VELOCITY_ROTATION, CraftPlayer.deltaRelativeToAPI(Relative.ROTATE_DELTA));
        assertEquals(null, CraftPlayer.deltaRelativeToAPI(Relative.X));
        assertEquals(Relative.DELTA_Y, CraftPlayer.deltaRelativeToNMS(TeleportFlag.Relative.VELOCITY_Y));
    }

    @Test
    void injectScaledMaxHealthReplacesTheMaxHealthAttribute() {
        var real = new AttributeInstance(Attributes.MAX_HEALTH, a -> {});
        real.setBaseValue(40);
        var list = new ArrayList<AttributeInstance>(Set.of(real));
        bukkit.injectScaledMaxHealth(list, false); // 비율 꺼짐·강제 아님: 그대로
        assertSame(real, list.get(0));
        bukkit.injectScaledMaxHealth(list, true); // 강제: 진짜 최대 체력으로 바꿔 넣는다
        assertEquals(1, list.size());
        assertEquals(bukkit.getMaxHealth(), list.get(0).getBaseValue());
        bukkit.setHealthScale(6);
        list.clear();
        bukkit.injectScaledMaxHealth(list, false);
        assertEquals(6.0, list.get(0).getBaseValue());
        bukkit.updateScaledHealth(); // 서버가 속성·체력 패킷을 다시 보낸다(예외 없이)
        server.tick(2);
    }
}
