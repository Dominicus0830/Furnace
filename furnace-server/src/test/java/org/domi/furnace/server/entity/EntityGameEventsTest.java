// 엔티티·아이템 쪽 게임 이벤트(진동) 누락분: 바닐라 호출 지점과 같은 종류·출처·자리로 level.gameEvent 가 불리는가.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import org.domi.furnace.server.entity.MobGameEventsTest.RecLevel;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.world.EntityContainer;
import org.domi.furnace.server.world.gameevent.GameEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntityGameEventsTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static <T extends Entity> T spawn(RecLevel level, String type, double x, double z) {
        @SuppressWarnings("unchecked") T e = (T) Entities.create(level, type);
        e.moveTo(x, -60, z, 0, 0);
        e.firstTick = false;
        level.addFreshEntity(e);
        return e;
    }

    private static ItemStack item(String name, int n) { return new ItemStack(ItemContext.id("minecraft:item", name), n); }

    private static Player player(RecLevel level, Player.InventoryHost host) {
        Player p = new Player(950, UUID.randomUUID(), "p", new EmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.teleporter(t -> {});
        p.applyMove(2.5, -60, 0.5, 0.0F, 0.0F, true);
        p.currentLevel = level;
        if (host != null) p.inventoryHost(host);
        return p;
    }

    private static Object only(RecLevel level, GameEvent e) {
        var evs = level.of(e);
        assertEquals(1, evs.size(), e.name + " " + level.events);
        return evs.get(0).ctx().sourceEntity();
    }

    @Test
    void mountAndDismountFromVehicleWithPassengerAsSource() {
        var level = new RecLevel();
        Boat boat = spawn(level, "minecraft:oak_boat", 0.5, 0.5);
        Zombie z = spawn(level, "minecraft:zombie", 0.5, 0.5);
        level.events.clear();
        assertTrue(z.startRiding(boat, true));
        assertSame(z, only(level, GameEvent.ENTITY_MOUNT));
        assertEquals(boat.x(), level.of(GameEvent.ENTITY_MOUNT).get(0).pos().x());
        z.stopRiding();
        assertSame(z, only(level, GameEvent.ENTITY_DISMOUNT));
    }

    @Test
    void waterSplashEmitsSplashFromSelf() {
        var level = new RecLevel();
        Zombie z = spawn(level, "minecraft:zombie", 0.5, 0.5);
        level.events.clear();
        z.doWaterSplashEffect();
        assertSame(z, only(level, GameEvent.SPLASH));
    }

    @Test
    void mobItemUseStartAndFinishOnce() {
        var level = new RecLevel();
        Skeleton s = spawn(level, "minecraft:skeleton", 0.5, 0.5);
        s.setItemSlot(EquipmentSlot.MAINHAND, item("bow", 1));
        level.events.clear();
        s.startUsingItem(0);
        s.startUsingItem(0);   // 쓰는 중이면 다시 시작하지 않는다
        assertSame(s, only(level, GameEvent.ITEM_INTERACT_START));
        s.stopUsingItem();
        s.stopUsingItem();     // 쓰던 중이 아니면 끝 이벤트도 없다
        assertSame(s, only(level, GameEvent.ITEM_INTERACT_FINISH));
    }

    @Test
    void mobTotemEmitsNoInteractFinish() {   // 바닐라는 ServerPlayer 만 낸다
        var level = new RecLevel();
        Zombie z = spawn(level, "minecraft:zombie", 0.5, 0.5);
        z.setItemSlot(EquipmentSlot.OFFHAND, item("totem_of_undying", 1));
        level.events.clear();
        z.hurtBy(new Entity.Damage("generic", false, false, false), 1000.0F, null);
        assertTrue(z.isAlive());
        assertTrue(level.of(GameEvent.ITEM_INTERACT_FINISH).isEmpty());
    }

    @Test
    void playerItemUseStartAndFinish() {
        var level = new RecLevel();
        Player p = player(level, null);
        p.startUsingItem(0, 32);
        p.startUsingItem(0, 32);
        assertSame(p, only(level, GameEvent.ITEM_INTERACT_START));
        assertEquals(2.5, level.of(GameEvent.ITEM_INTERACT_START).get(0).pos().x());
        p.stopUsingItem();
        p.stopUsingItem();
        assertSame(p, only(level, GameEvent.ITEM_INTERACT_FINISH));
        assertEquals(-1, p.usingHand);
    }

    @Test
    void vehicleDamageUsesAttackerAsSource() {
        var level = new RecLevel();
        Minecart cart = spawn(level, "minecraft:minecart", 0.5, 0.5);
        Boat boat = spawn(level, "minecraft:oak_boat", 4.5, 0.5);
        Zombie z = spawn(level, "minecraft:zombie", 2.5, 0.5);
        level.events.clear();
        cart.hurtBy(new Entity.Damage("mob_attack", false, false, false), 1.0F, z);
        assertSame(z, only(level, GameEvent.ENTITY_DAMAGE));
        level.events.clear();
        boat.hurtBy(new Entity.Damage("mob_attack", false, false, false), 1.0F, z);
        assertSame(z, only(level, GameEvent.ENTITY_DAMAGE));
        assertEquals(4.5, level.of(GameEvent.ENTITY_DAMAGE).get(0).pos().x());
    }

    @Test
    void itemEntityAndShulkerBulletDamage() {
        var level = new RecLevel();
        var ie = new ItemEntity(level, level.nextEntityId(), 0.5, -60, 0.5, item("stone", 1));
        level.addFreshEntity(ie);
        level.events.clear();
        ie.hurt(new Entity.Damage("generic", false, false, false), 1.0F);
        assertNull(only(level, GameEvent.ENTITY_DAMAGE));

        ShulkerBullet b = spawn(level, "minecraft:shulker_bullet", 3.5, 0.5);
        level.events.clear();
        b.hurt(new Entity.Damage("generic", false, false, false), 1.0F);
        assertSame(b, only(level, GameEvent.ENTITY_DAMAGE));
        assertEquals(3.5, level.of(GameEvent.ENTITY_DAMAGE).get(0).pos().x());
        assertTrue(b.isRemoved());
    }

    @Test
    void armorStandPunchEmitsDamage() {
        var level = new RecLevel();
        ArmorStand a = spawn(level, "minecraft:armor_stand", 0.5, 0.5);
        level.events.clear();
        assertTrue(a.hurtBy(new Entity.Damage("player_attack", false, false, false), 1.0F, null));
        assertEquals(1, level.of(GameEvent.ENTITY_DAMAGE).size());
        assertFalse(a.isRemoved());
    }

    @Test
    void shulkerPeekOpensAndCloses() throws Exception {
        var level = new RecLevel();
        Shulker s = spawn(level, "minecraft:shulker", 0.5, 0.5);
        var m = Shulker.class.getDeclaredMethod("setRawPeekAmount", int.class);
        m.setAccessible(true);
        level.events.clear();
        m.invoke(s, 100);
        assertSame(s, only(level, GameEvent.CONTAINER_OPEN));
        m.invoke(s, 0);
        assertSame(s, only(level, GameEvent.CONTAINER_CLOSE));
    }

    @Test
    void chestMinecartAndChestBoatOpenAndCloseWithPlayerSource() {
        var level = new RecLevel();
        var host = new EntityInventoryMenuTest.Host();
        Player p = player(level, host);
        MinecartChest mc = spawn(level, "minecraft:chest_minecart", 0.5, 0.5);
        level.events.clear();
        assertTrue(mc.interact(p, 0));
        assertSame(p, only(level, GameEvent.CONTAINER_OPEN));
        assertEquals(0.5, level.of(GameEvent.CONTAINER_OPEN).get(0).pos().x());
        new EntityContainer(mc, p, null).stopOpen(null);   // region 밖(시험)에서는 바로 부른다
        assertSame(p, only(level, GameEvent.CONTAINER_CLOSE));

        MinecartHopper mh = spawn(level, "minecraft:hopper_minecart", 5.5, 0.5);
        level.events.clear();
        assertTrue(mh.interact(p, 0));
        new EntityContainer(mh, p, null).stopOpen(null);
        assertTrue(level.of(GameEvent.CONTAINER_OPEN).isEmpty(), "깔때기 수레는 이벤트 없음");
        assertTrue(level.of(GameEvent.CONTAINER_CLOSE).isEmpty());

        ChestBoat cb = spawn(level, "minecraft:oak_chest_boat", 8.5, 0.5);
        p.sneaking(true);
        level.events.clear();
        assertTrue(cb.interact(p, 0));
        assertSame(p, only(level, GameEvent.CONTAINER_OPEN));
        cb.openCustomInventoryScreen(p);
        assertEquals(2, level.of(GameEvent.CONTAINER_OPEN).size());
        new EntityContainer(cb, p, null).stopOpen(null);
        assertSame(p, only(level, GameEvent.CONTAINER_CLOSE));
    }

    @Test
    void armadilloAndCamelActions() {
        var level = new RecLevel();
        Armadillo a = spawn(level, "minecraft:armadillo", 0.5, 0.5);
        level.events.clear();
        a.rollUp();
        assertSame(a, only(level, GameEvent.ENTITY_ACTION));
        a.rollOut();
        assertEquals(2, level.of(GameEvent.ENTITY_ACTION).size());
        level.events.clear();
        assertTrue(a.brushOffScute());
        assertSame(a, only(level, GameEvent.ENTITY_INTERACT));

        Camel c = spawn(level, "minecraft:camel", 4.5, 0.5);
        level.events.clear();
        c.sitDown();   // 시험 레벨의 게임 시간이 0 이라 앉은 상태(음수 틱)로는 남지 않는다 — 이벤트만 본다
        assertSame(c, only(level, GameEvent.ENTITY_ACTION));
        c.standUpInstantly();
        assertEquals(2, level.of(GameEvent.ENTITY_ACTION).size());
    }

    @Test
    void ravagerRoarIsEntityAction() throws Exception {
        var level = new RecLevel();
        Ravager r = spawn(level, "minecraft:ravager", 0.5, 0.5);
        var m = Ravager.class.getDeclaredMethod("roar");
        m.setAccessible(true);
        level.events.clear();
        m.invoke(r);
        assertSame(r, only(level, GameEvent.ENTITY_ACTION));
    }

    @Test
    void ominousItemSpawnerPlacesWithSpawnedEntityAsSource() throws Exception {
        var level = new RecLevel();
        OminousItemSpawner s = spawn(level, "minecraft:ominous_item_spawner", 0.5, 0.5);
        var set = OminousItemSpawner.class.getDeclaredMethod("setItem", ItemStack.class);
        set.setAccessible(true);
        set.invoke(s, item("stone", 1));
        var m = OminousItemSpawner.class.getDeclaredMethod("spawnItem");
        m.setAccessible(true);
        level.events.clear();
        m.invoke(s);
        assertInstanceOf(ItemEntity.class, only(level, GameEvent.ENTITY_PLACE));
        assertEquals(0.5, level.of(GameEvent.ENTITY_PLACE).get(0).pos().x());
    }

    @Test
    void ominousItemSpawnerShootsProjectileItemsDownward() throws Exception {   // OminousItemSpawner.spawnItem: ProjectileItem 은 asProjectile + 아래로 shoot
        var level = new RecLevel();
        OminousItemSpawner s = spawn(level, "minecraft:ominous_item_spawner", 0.5, 0.5);
        var set = OminousItemSpawner.class.getDeclaredMethod("setItem", ItemStack.class);
        set.setAccessible(true);
        set.invoke(s, item("arrow", 1));
        var m = OminousItemSpawner.class.getDeclaredMethod("spawnItem");
        m.setAccessible(true);
        level.events.clear();
        m.invoke(s);
        Object src = only(level, GameEvent.ENTITY_PLACE);
        assertInstanceOf(AbstractArrow.class, src);
        assertTrue(((AbstractArrow) src).vy() < 0, "아래로 쏜다");
        assertEquals(AbstractArrow.Pickup.DISALLOWED, ((AbstractArrow) src).pickup, "AbstractArrow.setOwner: 주인이 불길한 생성기면 줍기 불가");
    }

    /** 마녀가 물약을 다 마실 때 WitchConsumePotionEvent(Paper): 처리기가 물약을 바꾸거나 취소할 수 있다(0 그대로, 1 다른 물약, 2 취소). */
    @Test
    void witchConsumePotionEventCanReplaceOrCancelTheEffects() {
        int[] mode = {0};
        int[] asked = {0};
        var level = new org.domi.furnace.server.block.BlockPlacementTest.TestLevel() {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public ItemStack witchConsumePotion(Witch w, ItemStack potion) {
                        asked[0]++;
                        return mode[0] == 2 ? null : mode[0] == 1 ? swiftness() : potion;
                    }
                };
            }
        };
        Witch witch = (Witch) Entities.create(level, "minecraft:witch");
        witch.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(witch);
        org.domi.furnace.server.effect.MobEffect speed = org.domi.furnace.server.effect.MobEffect.SPEED, fire = org.domi.furnace.server.effect.MobEffect.FIRE_RESISTANCE;
        for (int m = 0; m < 3; m++) {
            mode[0] = m;
            witch.removeAllEffects();
            witch.setDrinkingPotion(potion("fire_resistance"));
            witch.setUsingTime(0);
            witch.aiStep();
            assertEquals(m + 1, asked[0], "다 마실 때마다 한 번 묻는다");
            assertEquals(m == 0, witch.hasEffect(fire), "그대로면 원래 물약 효과: " + m);
            assertEquals(m == 1, witch.hasEffect(speed), "바꾸면 바뀐 물약 효과: " + m);
            assertFalse(witch.isDrinkingPotion());
        }
    }

    private static ItemStack potion(String id) {
        return org.domi.furnace.server.item.ItemTools.with(item("potion", 1), "minecraft:potion_contents", java.util.Map.of("potion", "minecraft:" + id));
    }

    private static ItemStack swiftness() { return potion("swiftness"); }

    /** 거북의 알 낳기(Paper TurtleStartDiggingEvent·TurtleLayEggEvent): 파기 취소는 상태가 안 켜지고, 알 개수를 바꾸거나 0 으로 취소할 수 있다. */
    @Test
    void turtleDiggingAndLayEggEventsCanCancelOrResize() throws Exception {
        boolean[] allowDig = {false};
        int[] layMode = {-1};   // -1 그대로, 0 취소, 그 밖은 그 개수
        var level = new org.domi.furnace.server.block.BlockPlacementTest.TestLevel() {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public boolean turtleStartDigging(Turtle t, org.domi.furnace.server.block.Pos pos) { return allowDig[0]; }
                    @Override public int turtleLayEgg(Turtle t, org.domi.furnace.server.block.Pos pos, int eggs) { return layMode[0] < 0 ? eggs : layMode[0]; }
                };
            }
        };
        var ground = new org.domi.furnace.server.block.Pos(0, -61, 0);
        level.setBlock(ground, org.domi.furnace.server.block.Blocks.get().defaultState("minecraft:sand"), 3);
        Turtle turtle = (Turtle) Entities.create(level, "minecraft:turtle");
        turtle.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(turtle);
        turtle.setHasEgg(true);
        var goal = new Turtle.TurtleLayEggGoal(turtle, 1.0);
        var f = org.domi.furnace.server.entity.ai.goal.MoveToBlockGoal.class.getDeclaredField("blockPos");
        f.setAccessible(true);
        f.set(goal, ground);

        goal.tick();
        assertFalse(turtle.isLayingEgg(), "파기 시작을 취소하면 파는 상태가 켜지지 않는다");
        assertEquals(0, turtle.layEggCounter);

        allowDig[0] = true;
        goal.tick();
        assertTrue(turtle.isLayingEgg());

        var eggPos = ground.above();
        layMode[0] = 0;
        turtle.layEggCounter = 1000;
        goal.tick();
        assertFalse(org.domi.furnace.server.block.B.is(level.getBlockState(eggPos), "minecraft:turtle_egg"), "취소하면 알을 놓지 않는다");
        assertFalse(turtle.hasEgg(), "알 품기는 끝난다");

        turtle.setHasEgg(true);
        turtle.setLayingEgg(true);
        layMode[0] = 3;
        turtle.layEggCounter = 1000;
        goal.tick();
        assertTrue(org.domi.furnace.server.block.B.is(level.getBlockState(eggPos), "minecraft:turtle_egg"));
        assertEquals(3, org.domi.furnace.server.block.B.prop("eggs").intValue(level.getBlockState(eggPos)), "처리기가 정한 알 개수");
    }

    /** 염료로 양 염색(DyeItem.interactLivingEntity)과 SheepDyeWoolEvent: 색이 바뀌고 염료가 줄며, 처리기가 색을 바꾸거나 취소할 수 있다. */
    @Test
    void sheepDyeChangesColorEventCanRecolorOrCancel() {
        int[] mode = {0};   // 0 그대로, 1 색 바꾸기(빨강 → 파랑), 2 취소
        var level = new org.domi.furnace.server.block.BlockPlacementTest.TestLevel() {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public int sheepDyeWool(Player player, Sheep sheep, int color) {
                        return mode[0] == 2 ? -1 : mode[0] == 1 ? DyeColor.BLUE.id() : color;
                    }
                };
            }
        };
        var host = new EntityInventoryMenuTest.Host();
        Player p = new Player(951, UUID.randomUUID(), "p", new EmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.teleporter(t -> {});
        p.applyMove(2.5, -60, 0.5, 0.0F, 0.0F, true);
        p.currentLevel = level;
        p.inventoryHost(host);
        Sheep sheep = (Sheep) Entities.create(level, "minecraft:sheep");
        sheep.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(sheep);
        sheep.setColor(DyeColor.WHITE);
        var inv = p.inventory();
        int slot = inv.heldWindowSlot();
        inv.set(slot, item("red_dye", 3));

        assertTrue(sheep.interact(p, 0, inv.get(slot), null));
        assertEquals(DyeColor.RED, sheep.getColor());
        assertEquals(2, inv.get(slot).count(), "염료가 하나 줄었다");

        assertFalse(sheep.interact(p, 0, inv.get(slot), null), "같은 색이면 아무 일도 없다");

        mode[0] = 1;
        inv.set(slot, item("green_dye", 2));
        assertTrue(sheep.interact(p, 0, inv.get(slot), null));
        assertEquals(DyeColor.BLUE, sheep.getColor(), "처리기가 바꾼 색");

        mode[0] = 2;
        inv.set(slot, item("black_dye", 2));
        sheep.interact(p, 0, inv.get(slot), null);
        assertEquals(DyeColor.BLUE, sheep.getColor(), "취소하면 색이 그대로");
        assertEquals(2, inv.get(slot).count(), "취소하면 염료도 그대로");
    }
}
