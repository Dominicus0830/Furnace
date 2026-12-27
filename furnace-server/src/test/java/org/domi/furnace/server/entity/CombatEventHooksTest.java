// 12-23 셋째 묶음: 밀림·밀치기 이벤트의 까닭과 되돌림, 마녀·워든·복어·셜커·드래곤·쇠뇌·이름표 이벤트의 서버 쪽 자리.
// 기대값은 Paper 1.21.1 의 같은 자리(LivingEntity.knockback·hurt, Entity.push, Witch.performRangedAttack, Pufferfish.tick …)에서 옮겼다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BeehiveBlockEntity;
import org.domi.furnace.server.entity.EntityEventHooksTest.Lvl;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CombatEventHooksTest {

    private static final Entity.Damage MOB = new Entity.Damage("mob_attack", false, false, false);

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static <T extends Entity> T put(Lvl level, T e, double x, double z) { return EntityEventHooksTest.put(level, e, x, z); }

    private static ItemStack item(String name, int n) { return new ItemStack(ItemContext.id("minecraft:item", name), n); }

    private static Player player(GameEvents events) {
        var p = EntityEventHooksTest.player();
        var env = new PlayerVitalsTest.TestEnv();
        env.events = events;
        p.vitals().env(env);
        return p;
    }

    /** 밀림 이벤트를 "까닭 때린쪽" 으로 적고 answer 를 돌려준다(물음표 배열이면 그대로). */
    private static class Knock implements GameEvents {
        final List<String> seen = new ArrayList<>();
        double[] answer = {};

        @Override public boolean listensKnockback() { return true; }

        @Override
        public double[] entityKnockedBack(Rider target, Rider attacker, String cause, double force, double[] velocity, double[] knockback) {
            seen.add(cause + " " + (attacker == null ? "-" : attacker instanceof Entity e ? e.type().name().substring(10) : "player"));
            return answer != null && answer.length == 0 ? knockback : answer;
        }

        @Override
        public double[] entityPushedByAttack(Rider target, Rider pusher, double[] knockback) {
            seen.add("PUSH " + (pusher instanceof Entity e ? e.type().name().substring(10) : "player"));
            return answer != null && answer.length == 0 ? knockback : answer;
        }
    }

    // ------------------------------------------------------------------ 밀림

    @Test
    void hurtKnockbackNamesTheAttackerAndCanBeChangedOrRefused() {
        var level = new Lvl();
        var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        var zombie = put(level, new Zombie(level, level.nextEntityId()), 2.5, 0.5);
        assertTrue(cow.hurtBy(MOB, 1.0F, zombie));
        double plainX = cow.vx(), plainY = cow.vy();
        assertEquals(-0.4F, plainX, 1.0E-9);

        var ev = new Knock();
        level.events = ev;
        cow.setDeltaMovement(0, 0, 0);
        cow.invulnerableTime = 0;
        assertTrue(cow.hurtBy(MOB, 1.0F, zombie));
        assertEquals(List.of("ENTITY_ATTACK zombie"), ev.seen);
        assertEquals(plainX, cow.vx(), "듣기만 하면 값이 한 자리도 달라지지 않는다");
        assertEquals(plainY, cow.vy());

        ev.answer = new double[] {1, 2, 3};
        cow.setDeltaMovement(0.5, 0, 0);
        cow.invulnerableTime = 0;
        cow.hurt(MOB, 1.0F);   // 때린 엔티티가 없는 피해는 1.20.1 에서 밀지 않는다
        assertEquals(1, ev.seen.size());
        assertEquals(0.5, cow.vx());
        cow.invulnerableTime = 0;
        assertTrue(cow.hurtBy(MOB, 1.0F, zombie));
        assertEquals("ENTITY_ATTACK zombie", ev.seen.get(1));
        assertArrayEquals(new double[] {1.5, 2, 3}, new double[] {cow.vx(), cow.vy(), cow.vz()}, "지금 속도에 바꾼 벡터를 더한다");

        ev.answer = null;
        cow.setDeltaMovement(0.5, 0, 0);
        cow.hasImpulse = false;
        cow.knockback(0.4, 1, 0);
        assertEquals("UNKNOWN -", ev.seen.get(2));
        assertEquals(0.5, cow.vx(), "취소하면 속도가 그대로다");
        assertTrue(cow.hasImpulse, "표시는 이벤트보다 먼저 켠다");
    }

    @Test
    void playerKnockbackAsksTheSameWay() {
        var ev = new Knock();
        var p = player(ev);
        var level = new Lvl();
        var zombie = put(level, new Zombie(level, level.nextEntityId()), 2.5, 0.5);
        p.vitals().tick(new PlayerVitals.Surroundings(true, false, false, false, null, false, -64));
        for (int i = 0; i < 70; i++) p.vitals().tick(new PlayerVitals.Surroundings(true, false, false, false, null, false, -64));
        assertTrue(p.hurtByMob(MOB, 1.0F, zombie));
        assertEquals(List.of("ENTITY_ATTACK zombie"), ev.seen);
        double before = p.motion().velocity()[0];
        assertTrue(before < 0);
        ev.answer = null;
        p.knockback(0.4, 1, 0);
        assertEquals(before, p.motion().velocity()[0], "취소하면 그대로다");
        ev.answer = new double[] {0, 1, 0};
        p.pushBy(5, 5, 5, zombie);
        assertEquals(before, p.motion().velocity()[0]);
        assertEquals("PUSH zombie", ev.seen.get(2));
    }

    @Test
    void fullResistanceLeavesTheVelocityAlone() {
        var level = new Lvl();
        var golem = put(level, new IronGolem(level, level.nextEntityId()), 0.5, 0.5);
        golem.setDeltaMovement(1, 0, 0);
        golem.knockback(0.4, 1, 0);
        assertEquals(1.0, golem.vx(), 1.0E-9, "세기가 0 이면 속도를 건드리지 않는다");
    }

    @Test
    void attackPushesCanBeRefused() {
        var level = new Lvl();
        var ev = new Knock();
        ev.answer = null;
        level.events = ev;
        var hoglin = put(level, new Hoglin(level, level.nextEntityId()), 0.5, 0.5);
        var cow = put(level, new Cow(level, level.nextEntityId()), 1.5, 0.5);
        HoglinBase.throwTarget(hoglin, cow);
        assertEquals(List.of("PUSH hoglin"), ev.seen);
        assertEquals(0.0, cow.vx());
        assertEquals(0.0, cow.vy());
        ev.answer = new double[0];
        HoglinBase.throwTarget(hoglin, cow);
        assertTrue(cow.vx() * cow.vx() + cow.vz() * cow.vz() > 0 && cow.vy() > 0 && cow.hasImpulse, "가로 방향은 난수가 돌린다");
    }

    // ------------------------------------------------------------------ 몹

    @Test
    void witchThrowsTheChosenPotionOrNothing() {
        var level = new Lvl();
        ItemStack[] answer = {null};
        level.events = new GameEvents() {
            @Override public ItemStack witchThrowPotion(Witch witch, Rider target, ItemStack potion) {
                assertEquals("minecraft:splash_potion", ItemTools.itemName(potion));
                return answer[0];
            }
        };
        var witch = put(level, new Witch(level, level.nextEntityId()), 0.5, 0.5);
        var cow = put(level, new Cow(level, level.nextEntityId()), 5.5, 0.5);
        witch.performRangedAttack(cow, 1.0F);
        assertTrue(level.all(ThrownPotion.class).isEmpty());
        answer[0] = item("lingering_potion", 1);
        witch.performRangedAttack(cow, 1.0F);
        assertEquals("minecraft:lingering_potion", ItemTools.itemName(level.all(ThrownPotion.class).get(0).getItem()));
    }

    @Test
    void collarColorCanBeChangedOrRefused() {
        var level = new Lvl();
        int[] answer = {-1};
        level.events = new GameEvents() {
            @Override public int entityDye(Entity animal, Player player, int color) {
                assertEquals(DyeColor.BLUE.id(), color);
                return answer[0];
            }
        };
        var p = EntityEventHooksTest.player();
        level.player = p;
        for (var pet : List.of(put(level, new Wolf(level, level.nextEntityId()), 0.5, 1.5), put(level, new Cat(level, level.nextEntityId()), 0.5, 2.5))) {
            pet.tame(p);
            var dye = item("blue_dye", 2);
            p.inventory().set(p.inventory().heldWindowSlot(), dye);
            answer[0] = -1;
            assertFalse(pet.interact(p, 0, dye, null));
            assertEquals(DyeColor.RED, collar(pet));
            assertEquals(2, p.inventory().get(p.inventory().heldWindowSlot()).count(), "취소하면 염료를 쓰지 않는다");
            answer[0] = DyeColor.LIME.id();
            assertTrue(pet.interact(p, 0, dye, null));
            assertEquals(DyeColor.LIME, collar(pet));
            assertEquals(1, p.inventory().get(p.inventory().heldWindowSlot()).count());
        }
    }

    private static DyeColor collar(TamableAnimal pet) { return pet instanceof Wolf w ? w.getCollarColor() : ((Cat) pet).getCollarColor(); }

    @Test
    void wardenAngerCanBeChangedOrRefused() {
        var level = new Lvl();
        List<String> seen = new ArrayList<>();
        Integer[] answer = {null};
        level.events = new GameEvents() {
            @Override public Integer wardenAngerChange(Warden warden, Rider target, int oldAnger, int newAnger) {
                seen.add(oldAnger + ">" + newAnger);
                return answer[0];
            }
        };
        var w = put(level, new Warden(level, level.nextEntityId()), 0.5, 0.5);
        var cow = put(level, new Cow(level, level.nextEntityId()), 5.5, 0.5);
        w.increaseAngerAt(cow, 35, false);
        assertEquals(0, w.angerManagement().getActiveAnger(cow));
        answer[0] = 20;
        w.increaseAngerAt(cow, 35, false);
        assertEquals(20, w.angerManagement().getActiveAnger(cow));
        answer[0] = 150;
        w.increaseAngerAt(cow, 500, false);
        assertEquals(List.of("0>35", "0>35", "20>150"), seen);
    }

    @Test
    void refusedPuffIsAskedAgainNextTick() {
        var level = new Lvl();
        List<Integer> seen = new ArrayList<>();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean pufferFishStateChange(Pufferfish fish, int state) {
                seen.add(state);
                return allow[0];
            }
        };
        var fish = put(level, new Pufferfish(level, level.nextEntityId()), 0.5, 0.5);
        fish.inflateCounter = 1;
        fish.tick();
        assertEquals(0, fish.getPuffState());
        assertEquals(1, fish.inflateCounter);
        allow[0] = true;
        fish.tick();
        assertEquals(1, fish.getPuffState());
        assertEquals(2, fish.inflateCounter);
        assertEquals(List.of(1, 1), seen);
    }

    @Test
    void shulkerDuplicateCanBeRefused() {
        var level = new Lvl();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean shulkerDuplicate(Shulker child, Shulker parent) {
                assertEquals(0.5, child.x());
                return allow[0];
            }
        };
        var shulker = put(level, new Shulker(level, level.nextEntityId()) {
            @Override protected boolean teleportSomewhere() { return true; }
        }, 0.5, 0.5);
        shulker.entityData.set(Shulker.DATA_PEEK_ID, (byte) 100);
        var bullet = new ShulkerBullet(level, level.nextEntityId());
        shulker.hurtByVia(new Entity.Damage("mob_projectile", false, false, false), 4.0F, null, bullet);
        assertEquals(1, level.all(Shulker.class).size());
        allow[0] = true;
        shulker.invulnerableTime = 0;
        shulker.hurtByVia(new Entity.Damage("mob_projectile", false, false, false), 4.0F, null, bullet);
        assertEquals(2, level.all(Shulker.class).size());
    }

    @Test
    void petDeathMessageGoesToTheOwnerAsTheEventSays() {
        var level = new Lvl();
        Text[] answer = {null};
        int[] calls = {0};
        level.events = new GameEvents() {
            @Override public Text tameableDeathMessage(TamableAnimal animal, Text message) {
                calls[0]++;
                return answer[0];
            }
        };
        var channel = new org.domi.furnace.server.ConcurrentEmbeddedChannel();
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", channel);
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        level.player = p;
        assertEquals(0, messagesAfterDeath(level, p, channel));
        answer[0] = Text.text("bye");
        int sent = messagesAfterDeath(level, p, channel);
        assertEquals(2, calls[0]);
        assertEquals(1, sent);
    }

    private static int messagesAfterDeath(Lvl level, Player p, io.netty.channel.embedded.EmbeddedChannel channel) {
        var wolf = put(level, new Wolf(level, level.nextEntityId()), 1.5, 0.5);
        wolf.tame(p);
        channel.releaseOutbound();
        wolf.die(MOB);
        p.runOwnerTasks();
        channel.runPendingTasks();
        channel.flush();   // 내보내기는 이벤트 루프가 모아서 한다
        int n = 0;
        for (Object o; (o = channel.readOutbound()) != null; ) {
            if (!(o instanceof io.netty.buffer.ByteBuf b)) continue;
            String body = b.toString(java.nio.charset.StandardCharsets.UTF_8);
            if (body.contains("bye") || body.contains("death.")) n++;   // 이벤트가 정한 글이나 원래 사망 문구
            b.release();
        }
        return n;
    }

    @Test
    void elderGuardianStillTiresThePlayerWhenItsFaceIsHidden() {
        var level = new Lvl();
        List<Player> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean elderGuardianAppearance(ElderGuardian guardian, Player player) {
                seen.add(player);
                return false;
            }
        };
        var p = EntityEventHooksTest.player();
        level.player = p;
        var g = put(level, new ElderGuardian(level, level.nextEntityId()), 3.5, 0.5);
        g.tickCount = 1200 - g.id() % 1200;
        g.customServerAiStep();
        assertEquals(List.of(p), seen);
        assertNotNull(p.vitals().getEffect(org.domi.furnace.server.effect.MobEffect.MINING_FATIGUE), "채굴 피로는 그대로 걸린다");
    }

    @Test
    void turtleGoesHomeOnlyWhenAllowed() {
        var level = new Lvl();
        int[] calls = {0};
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean turtleGoHome(Turtle turtle) {
                calls[0]++;
                return allow[0];
            }
        };
        var turtle = put(level, new Turtle(level, level.nextEntityId()), 0.5, 0.5);
        turtle.setHomePos(new Pos(500, -60, 500));
        var goal = new Turtle.TurtleGoHomeGoal(turtle, 1.0);
        for (int i = 0; i < 20_000; i++) assertFalse(goal.canUse());
        assertTrue(calls[0] > 0);
        allow[0] = true;
        boolean went = false;
        for (int i = 0; i < 20_000 && !went; i++) went = goal.canUse();
        assertTrue(went);
    }

    @Test
    void refusedBeeStaysOutsideFor400Ticks() {
        var level = new Lvl();
        level.events = new GameEvents() {
            @Override public boolean entityEnterBlock(Entity entity, Pos pos) { return false; }
        };
        var pos = new Pos(3, -60, 3);
        var hive = new BeehiveBlockEntity(pos, -1);
        var bee = put(level, new Bee(level, level.nextEntityId()), 0.5, 0.5);
        hive.addOccupant(level, bee);
        assertFalse(bee.isRemoved());
        assertEquals(400, bee.getStayOutOfHiveCountdown());
        level.events = GameEvents.NONE;
        hive.addOccupant(level, bee);
        assertTrue(bee.isRemoved());
    }

    // ------------------------------------------------------------------ 드래곤

    @Test
    void dragonFireballLeavesNoCloudWhenRefused() {
        var level = new Lvl();
        List<Rider> targets = new ArrayList<>();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean dragonFireballHit(Entity fireball, List<Rider> near, Entity cloud) {
                targets.addAll(near);
                return allow[0];
            }
        };
        var cow = put(level, new Cow(level, level.nextEntityId()), 1.5, 0.5);
        for (int i = 0; i < 2; i++) {
            var ball = put(level, new DragonFireball(level, level.nextEntityId()), 0.5, 0.5);
            ball.onHitForTest();
            assertTrue(ball.isRemoved());
            assertEquals(i, level.all(AreaEffectCloud.class).size());
            allow[0] = true;
        }
        assertEquals(List.of(cow, cow), targets);
    }

    @Test
    void dragonFlameAndFireballCanBeRefused() {
        var level = new Lvl();
        int[] calls = {0, 0};
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean dragonFlame(Entity dragon, Entity cloud) {
                calls[0]++;
                return allow[0];
            }

            @Override public boolean dragonShootFireball(Entity dragon, Entity fireball) {
                calls[1]++;
                return allow[0];
            }
        };
        EnderDragon d = new EnderDragon(level, level.nextEntityIds(9));
        d.moveTo(0.5, -55, 0.5, 0.0F, 0.0F);
        level.addFreshEntity(d);
        var p = EntityEventHooksTest.player();
        p.applyMove(0.5, -55, -30.5, 0, 0, true);   // yaw 0 인 드래곤은 북쪽(−z)을 본다
        for (int round = 1; round <= 2; round++) {
            d.getPhaseManager().setPhase(DragonPhase.HOLDING_PATTERN);
            d.getPhaseManager().setPhase(DragonPhase.SITTING_FLAMING);
            var flaming = d.getPhaseManager().getCurrentPhase();
            for (int i = 0; i < 10; i++) flaming.doServerTick();
            assertEquals(round, calls[0]);
            assertEquals(round - 1, level.all(AreaEffectCloud.class).size());
            d.getPhaseManager().setPhase(DragonPhase.STRAFE_PLAYER);
            var strafe = (DragonPhase.StrafePlayer) d.getPhaseManager().getCurrentPhase();
            strafe.setTarget(p);
            for (int i = 0; i < 6 && d.getPhaseManager().getCurrentPhase() == strafe; i++) strafe.doServerTick();
            assertEquals(round, calls[1]);
            assertEquals(round - 1, level.all(DragonFireball.class).size());
            assertEquals(DragonPhase.HOLDING_PATTERN, d.getPhaseManager().getCurrentPhase().id(), "취소해도 쏜 것으로 치고 다음 단계로 간다");
            allow[0] = true;
        }
    }

    // ------------------------------------------------------------------ 쇠뇌·방패·이름표

    @Test
    void crossbowLoadingCanBeRefusedOrFree() {
        var level = new Lvl();
        int[] answer = {-1};
        level.events = new GameEvents() {
            @Override public int loadCrossbow(Rider shooter, ItemStack crossbow, int hand) { return answer[0]; }
        };
        var mob = new Pillager(level, level.nextEntityId());
        mob.moveTo(0.5, -60, 0.5, 0, 0);
        mob.setItemSlot(EquipmentSlot.MAINHAND, item("crossbow", 1));
        mob.setItemSlot(EquipmentSlot.OFFHAND, item("firework_rocket", 3));
        Crossbow.releaseUsing(mob, EquipmentSlot.MAINHAND, 25);
        assertFalse(Crossbow.isCharged(mob.getItemBySlot(EquipmentSlot.MAINHAND)));
        answer[0] = 0;
        Crossbow.releaseUsing(mob, EquipmentSlot.MAINHAND, 25);
        assertTrue(Crossbow.isCharged(mob.getItemBySlot(EquipmentSlot.MAINHAND)));
        assertEquals(3, mob.getItemBySlot(EquipmentSlot.OFFHAND).count(), "쓰지 않고 장전");
        mob.setItemSlot(EquipmentSlot.MAINHAND, item("crossbow", 1));
        answer[0] = 1;
        Crossbow.releaseUsing(mob, EquipmentSlot.MAINHAND, 25);
        assertEquals(2, mob.getItemBySlot(EquipmentSlot.OFFHAND).count());

        var p = EntityEventHooksTest.player();
        p.inventory().set(45, item("firework_rocket", 3));
        for (int want : new int[] {-1, 0, 1}) {
            answer[0] = want;
            var actor = new org.domi.furnace.server.block.PlayerActor(p, item("crossbow", 1), p.inventory().get(45), 0);
            RangedWeapons.crossbowRelease(level, actor, p, 0, 0);
            assertEquals(want >= 0, RangedWeapons.isCharged(actor.itemInHand(0)));
            assertEquals(want == 1 ? 2 : 3, actor.itemInHand(1).count());
        }
    }

    @Test
    void shieldDisableTimeCanBeChangedOrRefused() {
        int[] answer = {-1};
        var p = player(new GameEvents() {
            @Override public int shieldDisable(Player player, Rider damager, int cooldown) {
                assertEquals(100, cooldown);
                return answer[0];
            }
        });
        int shield = ItemContext.id("minecraft:item", "shield");
        Shields.disableShield(p, true, null);
        assertFalse(p.isOnCooldown(shield));
        answer[0] = 7;
        Shields.disableShield(p, true, null);
        assertTrue(p.isOnCooldown(shield));
    }

    @Test
    void nameTagUsesTheEventsNameAndTarget() {
        var level = new Lvl();
        GameEvents.NamedEntity[] answer = {null};
        level.events = new GameEvents() {
            @Override public NamedEntity playerNameEntity(Player player, LivingEntity target, Text name) { return answer[0]; }
        };
        var p = EntityEventHooksTest.player();
        var cow = put(level, new Cow(level, level.nextEntityId()), 1.5, 0.5);
        var pig = put(level, new Pig(level, level.nextEntityId()), 2.5, 0.5);
        var tag = ItemTools.withCustomName(item("name_tag", 2), "\"Bessie\"");
        int slot = p.inventory().heldWindowSlot();
        p.inventory().set(slot, tag);
        assertFalse(ItemEffects.nameTag(p, 0, tag, cow));
        assertFalse(cow.hasCustomName());
        assertEquals(2, p.inventory().get(slot).count());
        answer[0] = new GameEvents.NamedEntity(pig, Text.text("Ham"), false);
        assertTrue(ItemEffects.nameTag(p, 0, tag, cow));
        assertFalse(cow.hasCustomName());
        assertTrue(pig.hasCustomName());
        assertFalse(pig.isPersistenceRequired());
        assertEquals(1, p.inventory().get(slot).count());
    }
}
