package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.potion.CraftPotionUtil;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftEventFactory 의 물약 효과 변화 이벤트와 CraftPotionUtil 변환 — 동작(ADDED/REMOVED/CHANGED)은 옛·새 효과의 null 여부로 정해진다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsPotionEventFactoryTest {

    FurnaceTestServer server;
    ServerPlayer player;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("Brewer");
        server.tick(3);
        player = ((CraftPlayer) Compat.player(tp.player())).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void actionFollowsNullness() {
        MobEffectInstance speed = CraftPotionUtil.fromBukkit(new PotionEffect(PotionEffectType.SPEED, 100, 1));
        var added = CraftEventFactory.callEntityPotionEffectChangeEvent(player, null, speed, EntityPotionEffectEvent.Cause.COMMAND);
        assertEquals(EntityPotionEffectEvent.Action.ADDED, added.getAction());
        var removed = CraftEventFactory.callEntityPotionEffectChangeEvent(player, speed, null, EntityPotionEffectEvent.Cause.COMMAND);
        assertEquals(EntityPotionEffectEvent.Action.REMOVED, removed.getAction());
        var changed = CraftEventFactory.callEntityPotionEffectChangeEvent(player, speed, speed, EntityPotionEffectEvent.Cause.COMMAND);
        assertEquals(EntityPotionEffectEvent.Action.CHANGED, changed.getAction());
        assertEquals(PotionEffectType.SPEED, added.getNewEffect().getType());
        assertEquals(100, added.getNewEffect().getDuration());
        assertEquals(1, added.getNewEffect().getAmplifier());
    }

    @Test
    void bothNullThrows() {
        assertThrows(IllegalStateException.class,
                () -> CraftEventFactory.callEntityPotionEffectChangeEvent(player, null, null, EntityPotionEffectEvent.Cause.COMMAND));
    }
}
