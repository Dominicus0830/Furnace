// 화살이 플레이어를 맞히면 몹과 똑같이: 물약·발광 효과, 밀어내기, 쏜 플레이어에게 가는 맞힘 소리, 주인의 마지막 대상. 삼지창은 주인 플레이어를 원인으로 남긴다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.protocol.play.GameEvent;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ArrowHitsPlayerTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private final ZombieCombatTest.ArenaLevel level = new ZombieCombatTest.ArenaLevel();
    private final org.domi.furnace.server.ConcurrentEmbeddedChannel shooterChannel = new org.domi.furnace.server.ConcurrentEmbeddedChannel();

    private static final PlayerVitals.Surroundings DRY = new PlayerVitals.Surroundings(true, false, false, false, null, false, -64);

    private static Player player(int id, String name, org.domi.furnace.server.ConcurrentEmbeddedChannel ch) {
        var p = new Player(id, java.util.UUID.randomUUID(), name, ch);
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        for (int i = 0; i < 100; i++) p.vitals().tick(DRY);   // 접속 보호 60틱이 지나게
        return p;
    }

    private static Player victim() { return player(9, "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel()); }

    private <A extends AbstractArrow> A hit(A arrow, Player target) {
        arrow.setDeltaMovement(1, 0, 0);
        arrow.onHitEntity(new Projectile.Hit(target, null, 0, 0.5, -59, 0.5));
        return arrow;
    }

    private Arrow arrow() { return new Arrow(level, level.nextEntityId(), 0.5, -59, 0.5); }

    @Test
    void tippedArrowGivesAnEighthOfThePotion() {
        var p = victim();
        var a = arrow();
        a.setPickupItemStack(Mob.stackOf("minecraft:tipped_arrow"));
        a.setPotionContents("minecraft:slowness", java.util.List.of(), null);
        hit(a, p);
        var e = p.vitals().activeEffects().stream().filter(x -> x.effect() == MobEffect.SLOWNESS).findFirst().orElse(null);
        assertNotNull(e, "물약 화살은 플레이어에게도 효과를 건다");
        assertEquals(1800 / 8, e.duration());
    }

    @Test
    void spectralArrowMakesThePlayerGlow() {
        var p = victim();
        hit(new SpectralArrow(level, level.nextEntityId()), p);
        assertTrue(p.isCurrentlyGlowing());
    }

    @Test
    void punchPushesThePlayerFurther() {
        double plain = pushed(0), punched = pushed(2);
        assertEquals(2 * 0.6, punched - plain, 1e-6, "밀어내기 II 는 0.6 × 2 를 더 민다");
    }

    private double pushed(int punch) {
        var p = victim();
        var a = arrow();
        var bow = new ItemStack(ItemContext.id("minecraft:item", "bow"), 1);
        a.setFiredFromWeapon(punch == 0 ? bow : ItemTools.with(bow, "minecraft:enchantments", Map.of("levels", Map.of("minecraft:punch", punch))));
        hit(a, p);
        return p.motion().velocity()[0];
    }

    @Test
    void shooterHearsTheHitAndRemembersTheTarget() {
        var p = victim();
        var shooter = player(8, "Steve", shooterChannel);
        var a = arrow();
        a.setOwner(shooter);
        assertEquals(0, hitSounds());
        hit(a, p);
        assertEquals(1, hitSounds());
        assertSame(p, shooter.getLastHurtMob());

        var silent = arrow();
        silent.setOwner(shooter);
        silent.setSilent(true);
        hit(silent, victim());
        assertEquals(0, hitSounds(), "조용한 화살은 알리지 않는다");
    }

    private int hitSounds() {
        shooterChannel.runPendingTasks();
        int n = 0;
        for (Object o; (o = shooterChannel.readOutbound()) != null; ) {
            if (!(o instanceof ByteBuf b)) continue;
            ByteBuf r = b.duplicate();
            if (org.domi.furnace.server.net.io.Types.readVarInt(r) == GameEvent.ID && r.readUnsignedByte() == GameEvent.ARROW_HIT_PLAYER) n++;
        }
        return n;
    }

    @Test
    void tridentCreditsItsThrower() {
        var p = victim();
        var shooter = player(8, "Steve", shooterChannel);
        var t = new ThrownTrident(level, level.nextEntityId());
        t.setOwner(shooter);
        hit(t, p);
        assertSame(shooter, p.getLastHurtByMob());
    }
}
