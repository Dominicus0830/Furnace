// 신호기 효과 시험: 단수별 범위·지속·증폭, 4단 secondary, 범위 밖 제외.
package org.domi.furnace.server.block;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.domi.furnace.server.block.entity.BeaconBlockEntity;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Player;
import org.junit.jupiter.api.Test;

class BeaconEffectsTest {

    @org.junit.jupiter.api.BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static class Lvl extends BlockPlacementTest.TestLevel {
        final List<Player> players = new ArrayList<>();
        AABB lastBox;
        @Override public void forEachPlayerIn(AABB box, Consumer<Player> c) {
            lastBox = box;
            for (Player p : players) if (p.boundingBox().intersects(box)) c.accept(p);
        }
    }

    static Player player(Lvl l, double x, double y, double z) {
        Player p = new Player(1 + l.players.size(), UUID.randomUUID(), "P", new ConcurrentEmbeddedChannel());
        p.publishPosition(x, y, z, 0, 0, true);
        p.drainPending();
        l.players.add(p);
        return p;
    }

    @Test
    void effectsAreSavedAsNumbers() {
        var be = new BeaconBlockEntity(new Pos(0, -60, 0), B.defaultState("minecraft:beacon"));
        var empty = be.saveCustomOnly();
        assertEquals(-1, empty.getInt("Primary"), "효과가 없으면 -1");
        assertEquals(-1, empty.getInt("Secondary"));
        var in = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        in.putInt("Primary", 1);
        in.putInt("Secondary", 10);
        be.load(in);
        assertEquals("minecraft:speed", be.primaryPower);
        assertEquals("minecraft:regeneration", be.secondaryPower);
        in.putInt("Primary", 7);   // 신호기 효과가 아닌 번호
        be.load(in);
        assertEquals("minecraft:instant_damage", be.primaryPower, "CraftBukkit 은 그대로 둔다");
        assertEquals(10, be.saveCustomOnly().getInt("Secondary"));
    }

    @Test
    void rangeDurationAndAmplifierPerTier() {
        Lvl l = new Lvl();
        Pos pos = new Pos(0, -60, 0);
        Player near = player(l, 15.5, -60, 0.5);   // 1단 범위 20 안
        Player far = player(l, 25.5, -60, 0.5);
        BeaconBlockEntity.applyEffects(l, pos, 1, "minecraft:speed", null);
        var e = near.vitals().getEffect(MobEffect.SPEED);
        assertNotNull(e);
        assertEquals(11 * 20, e.duration());
        assertEquals(0, e.amplifier());
        assertNull(far.vitals().getEffect(MobEffect.SPEED));
        assertEquals(-20.0, l.lastBox.minX());
        assertEquals(21.0, l.lastBox.maxX());
        assertEquals(-80.0, l.lastBox.minY());
        assertEquals(-59 + 20 + (l.maxBuildHeight() - l.minBuildHeight()), l.lastBox.maxY());
    }

    @Test
    void tier4SamePrimaryAndSecondaryAmplifies() {
        Lvl l = new Lvl();
        Player p = player(l, 0.5, -60, 0.5);
        BeaconBlockEntity.applyEffects(l, new Pos(0, -62, 0), 4, "minecraft:speed", "minecraft:speed");
        var e = p.vitals().getEffect(MobEffect.SPEED);
        assertEquals(1, e.amplifier());
        assertEquals((9 + 8) * 20, e.duration());
    }

    @Test
    void tier4DifferentSecondaryAppliedSeparately() {
        Lvl l = new Lvl();
        Player p = player(l, 0.5, -60, 0.5);
        BeaconBlockEntity.applyEffects(l, new Pos(0, -62, 0), 4, "minecraft:speed", "minecraft:regeneration");
        assertEquals(0, p.vitals().getEffect(MobEffect.SPEED).amplifier());
        assertEquals(0, p.vitals().getEffect(MobEffect.REGENERATION).amplifier());
        Lvl l2 = new Lvl();
        Player q = player(l2, 0.5, -60, 0.5);
        BeaconBlockEntity.applyEffects(l2, new Pos(0, -62, 0), 3, "minecraft:speed", "minecraft:regeneration");
        assertNull(q.vitals().getEffect(MobEffect.REGENERATION));
    }

    /** BeaconEffectEvent: 플레이어마다 불리고(1차 true·2차 false), 처리기가 효과를 바꾸거나 취소할 수 있다. */
    @Test
    void beaconEffectEventCanChangeOrCancelPerEffect() {
        List<String> asked = new ArrayList<>();
        Lvl l = new Lvl() {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public org.domi.furnace.server.effect.MobEffectInstance beaconEffect(String dimension, Pos pos, Player player,
                            org.domi.furnace.server.effect.MobEffectInstance effect, boolean primary) {
                        asked.add(effect.effect().name() + ":" + primary);
                        if (!primary) return null;   // 2차 효과는 취소
                        return new org.domi.furnace.server.effect.MobEffectInstance(effect.effect(), 100, 5, true, true);
                    }
                };
            }
        };
        Player p = player(l, 0.5, -60, 0.5);
        BeaconBlockEntity.applyEffects(l, new Pos(0, -62, 0), 4, "minecraft:speed", "minecraft:regeneration");
        assertEquals(List.of("minecraft:speed:true", "minecraft:regeneration:false"), asked);
        var e = p.vitals().getEffect(MobEffect.SPEED);
        assertEquals(5, e.amplifier());
        assertEquals(100, e.duration());
        assertNull(p.vitals().getEffect(MobEffect.REGENERATION), "취소한 2차 효과는 걸리지 않는다");
    }
}
