// 일부 자리에서만 불리던 이벤트: 밟기(밭·레드스톤 광석·거북 알·버튼), 몹의 아이템 줍기, 쇠뇌, 변신·번식, 드래곤이 벽을 부술 때, 갑옷 거치대, 허기, 점화.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.goal.BreedGoal;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PartialSiteEventHooksTest {

    private static final Pos AT = new Pos(0, -60, 0);

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static final class Lvl extends BlockPlacementTest.TestLevel {
        /** 1.21.3 가위질은 전리품 표를 굴린다: 시험 레벨에는 데이터 팩이 없어 무시룸 표의 답(버섯 5)을 넣는다. */
        @Override
        protected org.domi.furnace.server.block.LevelServices services() {
            return new org.domi.furnace.server.block.LevelServices.Delegating(org.domi.furnace.server.block.LevelServices.DEFAULT) {
                @Override
                public java.util.List<ItemStack> shearingLoot(String table, org.domi.furnace.server.loot.LootEntity self, double x, double y, double z, ItemStack tool) {
                    return java.util.List.of(org.domi.furnace.server.block.B.stack("minecraft:red_mushroom", 5));
                }
            };
        }

        boolean allow = true;
        /** 줍기: null 이면 미리 취소된 것은 그대로 취소, 아니면 이 값으로 답한다. */
        Boolean pickup;
        float dragonYield;
        int food = Integer.MIN_VALUE + 1;
        final List<String> log = new ArrayList<>();

        private boolean say(String s) {
            log.add(s);
            return allow;
        }

        final GameEvents ev = new GameEvents() {
            @Override public boolean entityInteract(String dimension, Entity e, Pos pos) { return say("interact:" + e.getClass().getSimpleName()); }
            @Override public boolean playerPhysicalInteract(Player p, Pos pos, int state) { return say("physical:" + state); }
            @Override public boolean mobPickup(Mob who, ItemEntity item, int remaining, boolean precancelled) {
                log.add("pickup:" + who.getClass().getSimpleName() + ":" + remaining + ":" + precancelled);
                return pickup != null ? pickup : !precancelled;
            }
            @Override public boolean mobShootBow(LivingEntity shooter, ItemStack bow, ItemStack ammo, Entity projectile, int hand, float force) {
                return say("mobshoot:" + ItemTools.itemName(bow) + ":" + ItemTools.itemName(ammo) + ":" + hand + ":" + force);
            }
            @Override public boolean entityShootBow(Player p, ItemStack bow, ItemStack ammo, Entity projectile, int hand, float force) {
                return say("shoot:" + ItemTools.itemName(bow) + ":" + hand + ":" + force);
            }
            @Override public boolean entityTransform(Entity from, Entity to, String reason) { return say("transform:" + to.getClass().getSimpleName() + ":" + reason); }
            @Override public int entityBreed(Entity child, LivingEntity mother, LivingEntity father, Player breeder, ItemStack bredWith, int xp) {
                return say("breed:" + child.getClass().getSimpleName() + ":" + (xp > 0)) ? xp : -1;
            }
            @Override public boolean explode(String dimension, Entity source, Player sourcePlayer, double x, double y, double z, int blockState, List<Pos> blocks,
                                             org.domi.furnace.server.block.Explosion explosion) {
                if (source == null) return true;
                boolean ok = say("explode:" + source.getClass().getSimpleName() + ":" + blocks.size() + ":" + explosion.yield());
                explosion.setYield(dragonYield);
                return ok;
            }
            @Override public boolean wantsEntityDeath() { return true; }
            @Override public EntityDeathOutcome entityDeath(LivingEntity e, List<ItemStack> drops, int droppedExp,
                                                            org.domi.furnace.server.entity.damage.DeathSource killing, org.domi.furnace.api.event.entity.DeathSound sound) {
                boolean ok = say("death:" + e.getClass().getSimpleName() + ":" + drops.stream().map(ItemTools::itemName).toList() + ":" + sound.audible());
                return new EntityDeathOutcome(!ok, 20F, drops, droppedExp, sound);
            }
            @Override public boolean blockIgnite(String dimension, Pos pos, Entity igniter) { return say("ignite:" + igniter.getClass().getSimpleName()); }
            @Override public boolean blockIgniteByExplosion(String dimension, Pos pos, Entity source, Player sourcePlayer) { return say("ignite:explosion"); }
            @Override public int foodLevelChange(Player p, int newLevel, ItemStack item) {
                log.add("food:" + newLevel);
                return food == Integer.MIN_VALUE + 1 ? newLevel : food;
            }
            @Override public boolean entityTame(Entity e, Player owner) { return say("tame:" + e.getClass().getSimpleName()); }
        };

        @Override public GameEvents gameEvents() { return ev; }

        long count(Class<?> c) { return entities().tickSnapshot().stream().filter(e -> c.isInstance(e) && !e.isRemoved()).count(); }

        List<String> items() {
            return entities().tickSnapshot().stream().filter(e -> e instanceof ItemEntity && !e.isRemoved()).map(e -> ItemTools.itemName(((ItemEntity) e).getItem())).sorted().toList();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Entity> T spawn(Lvl level, String type, double x, double y, double z) {
        var e = Entities.create(level, "minecraft:" + type);
        e.moveTo(x, y, z, 0, 0);
        assertTrue(level.addFreshEntity(e));
        level.log.clear();
        return (T) e;
    }

    private static Player player(Lvl level) {
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        var env = new PlayerVitalsTest.TestEnv();
        env.events = level.ev;
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        p.applyMove(0.5, -60, 0.5, 0, 0, true);
        return p;
    }

    private static ItemEntity item(Lvl level, String name, int count) {
        var ie = new ItemEntity(level, level.nextEntityId(), 0.5, -60, 0.5, B.stack("minecraft:" + name, count));
        assertTrue(level.addFreshEntity(ie));
        level.log.clear();
        return ie;
    }

    private static String held(Mob m) { return ItemTools.itemName(m.getItemBySlot(EquipmentSlot.MAINHAND)); }

    private static void set(Lvl level, Pos pos, String block) { level.setBlock(pos, B.defaultState(block), 3); }

    // ------------------------------------------------------------------ 밟기

    @Test
    void farmlandTrampleAsksFirst() {
        var level = new Lvl();
        Zombie z = spawn(level, "zombie", 0.5, -59, 0.5);
        set(level, AT, "farmland");
        int s = level.getBlockState(AT);
        level.allow = false;
        B.behavior(s).fallOn(level, s, AT, z, 2.0F);
        org.domi.furnace.server.block.types.FarmBlock.playerFallOn(level, s, AT, new PlayerActor(player(level)), 2.0F, 0.6, 1.8);
        assertEquals("interact:Zombie", level.log.get(0));
        assertTrue(level.log.stream().anyMatch(l -> l.startsWith("physical:")), level.log.toString());
        assertTrue(B.is(level.getBlockState(AT), "minecraft:farmland"), "막으면 밭이 그대로");
        level.allow = true;
        B.behavior(s).fallOn(level, s, AT, z, 2.0F);
        assertTrue(B.is(level.getBlockState(AT), "minecraft:dirt"));
    }

    @Test
    void redstoneOreAsksEvenWhenLitAndEggsKeepWhenCancelled() {
        var level = new Lvl();
        Zombie z = spawn(level, "zombie", 0.5, -59, 0.5);
        set(level, AT, "redstone_ore");
        level.allow = false;
        int s = level.getBlockState(AT);
        B.behavior(s).stepOn(level, AT, s, z);
        assertEquals(s, level.getBlockState(AT), "막으면 켜지지 않는다");
        level.allow = true;
        B.behavior(s).stepOn(level, AT, s, z);
        int lit = level.getBlockState(AT);
        assertNotEquals(s, lit);
        level.log.clear();
        B.behavior(lit).stepOn(level, AT, lit, z);
        assertEquals(List.of("interact:Zombie"), level.log, "이미 켜져 있어도 부른다");

        set(level, AT, "turtle_egg");
        int egg = level.getBlockState(AT);
        Cow cow = spawn(level, "cow", 0.5, -59, 0.5);
        level.allow = false;
        for (int i = 0; i < 100; i++) B.behavior(egg).fallOn(level, egg, AT, cow, 0.1F);
        assertEquals(egg, level.getBlockState(AT));
        assertTrue(level.log.size() > 5 && level.log.size() < 90, "1/3 난수를 통과했을 때만 부른다: " + level.log.size());
    }

    @Test
    void arrowPressesWoodenButtonOnlyIfAllowed() {
        var level = new Lvl();
        set(level, AT, "oak_button");
        level.setBlock(AT, B.prop("face").with(B.defaultState("oak_button"), "floor"), 3);
        int s = level.getBlockState(AT);
        Arrow a = new Arrow(level, level.nextEntityId(), 0.5, -60, 0.5);
        assertTrue(level.addFreshEntity(a));
        level.log.clear();
        level.allow = false;
        B.behavior(s).entityInside(s, level, AT, a);
        assertEquals(s, level.getBlockState(AT));
        assertEquals(List.of("interact:Arrow"), level.log);
        level.allow = true;
        B.behavior(s).entityInside(s, level, AT, a);
        assertNotEquals(s, level.getBlockState(AT));
    }

    // ------------------------------------------------------------------ 줍기

    @Test
    void mobPickupCanBeCancelledAndForced() {
        var level = new Lvl();
        Zombie z = spawn(level, "zombie", 0.5, -60, 0.5);
        level.pickup = false;
        var sword = item(level, "iron_sword", 1);
        z.pickUpItem(sword);
        assertEquals(List.of("pickup:Zombie:0:false"), level.log);
        assertFalse(sword.isRemoved());
        level.pickup = null;
        z.pickUpItem(sword);
        assertTrue(sword.isRemoved());
        assertEquals("minecraft:iron_sword", held(z));
        // 더 나쁜 칼은 취소된 채로 묻는다 — 처리기가 풀면 든다
        var wood = item(level, "wooden_sword", 1);
        z.pickUpItem(wood);
        assertEquals(List.of("pickup:Zombie:0:true"), level.log);
        assertEquals("minecraft:iron_sword", held(z));
        level.pickup = true;
        z.pickUpItem(wood);
        assertEquals("minecraft:wooden_sword", held(z));
    }

    @Test
    void mobsReplaceWorseGear() {
        var level = new Lvl();
        Zombie z = spawn(level, "zombie", 0.5, -60, 0.5);
        Object[][] cases = {
                {"iron_sword", "stone_sword", true}, {"stone_sword", "iron_sword", false}, {"golden_sword", "wooden_sword", false},
                {"wooden_sword", "stick", true}, {"stick", "wooden_sword", false}, {"iron_axe", "dirt", true}, {"iron_axe", "stick", true},   // 1.21.4: 좋아하는 무기가 없으면 공격 피해로 견준다
                {"iron_chestplate", "leather_chestplate", true}, {"leather_chestplate", "iron_chestplate", false},
                {"diamond_chestplate", "netherite_chestplate", false}, {"netherite_chestplate", "diamond_chestplate", true},
                {"iron_chestplate", "elytra", true}, {"bow", "bow", false}, {"bow", "crossbow", false},
        };
        for (Object[] c : cases) {
            var candidate = B.stack("minecraft:" + c[0], 1);
            assertEquals(c[2], z.canReplaceCurrentItem(candidate, B.stack("minecraft:" + c[1], 1), z.equipmentSlotFor(candidate)), c[0] + " → " + c[1]);
        }
        ItemStack worn = ItemTools.with(B.stack("minecraft:bow", 1), "minecraft:damage", 10);
        assertTrue(z.canReplaceCurrentItem(B.stack("minecraft:bow", 1), worn, EquipmentSlot.MAINHAND), "덜 닳은 활");
        assertFalse(z.canReplaceCurrentItem(worn, B.stack("minecraft:bow", 1), EquipmentSlot.MAINHAND));
    }

    @Test
    void foxPandaVillagerAndPillagerPickup() {
        var level = new Lvl();
        Fox fox = spawn(level, "fox", 0.5, -60, 0.5);
        fox.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        var three = item(level, "sweet_berries", 3);
        fox.pickUpItem(three);
        assertEquals("pickup:Fox:2:false", level.log.get(0));
        assertEquals("minecraft:sweet_berries", held(fox));
        assertEquals(1, fox.getItemBySlot(EquipmentSlot.MAINHAND).count());
        assertEquals(List.of("minecraft:sweet_berries"), level.items(), "나머지 둘은 다시 떨군다");

        Villager v = spawn(level, "villager", 0.5, -60, 0.5);
        for (int i = 0; i < 7; i++) v.getInventory().set(i, B.stack("minecraft:stone", 64));
        v.getInventory().set(7, B.stack("minecraft:bread", 60));
        var bread = item(level, "bread", 10);
        level.pickup = false;
        v.pickUpItem(bread);
        assertEquals(List.of("pickup:Villager:6:false"), level.log, "남을 개수는 넣어 본 결과");
        assertEquals(60, v.getInventory().get(7).count(), "넣어 보기는 사본에만");
        level.pickup = null;

        Pillager p = spawn(level, "pillager", 0.5, -60, 0.5);
        var helmet = item(level, "iron_helmet", 1);
        p.pickUpItem(helmet);
        assertTrue(level.log.isEmpty() && !helmet.isRemoved(), "약탈자는 현수막만 줍는다");
    }

    @Test
    void piglinNuggetTakesAllAndCancelKeepsThem() {
        var level = new Lvl();
        Piglin p = spawn(level, "piglin", 0.5, -60, 0.5);
        var nuggets = item(level, "gold_nugget", 5);
        level.pickup = false;
        p.pickUpItem(nuggets);
        assertEquals(List.of("pickup:Piglin:0:false"), level.log);
        assertFalse(nuggets.isRemoved());
        var ingots = item(level, "gold_ingot", 5);
        level.pickup = null;
        p.pickUpItem(ingots);
        assertEquals("pickup:Piglin:4:false", level.log.get(0));
        assertEquals(4, ingots.getItem().count());
    }

    // ------------------------------------------------------------------ 쇠뇌·환술사

    private static ItemStack loaded() {
        return ItemTools.with(B.stack("minecraft:crossbow", 1), "minecraft:charged_projectiles",
                List.of(org.domi.furnace.server.item.ItemStackCodecs.toCanonical(B.stack("minecraft:arrow", 1))));
    }

    @Test
    void crossbowAndIllusionerShotsFire() {
        var level = new Lvl();
        Pillager p = spawn(level, "pillager", 0.5, -60, 0.5);
        Zombie target = spawn(level, "zombie", 6.5, -60, 0.5);
        for (boolean allow : new boolean[] {false, true}) {
            level.allow = allow;
            level.log.clear();
            p.setItemSlot(EquipmentSlot.MAINHAND, loaded());
            Crossbow.performShooting(p, 0, 1.6F, 1.0F, target);
            assertEquals(List.of("mobshoot:minecraft:crossbow:minecraft:arrow:0:1.6"), level.log);
            assertEquals(allow ? 1 : 0, level.count(Arrow.class));
        }
        level.log.clear();
        Illusioner il = spawn(level, "illusioner", 0.5, -60, 0.5);
        il.setItemSlot(EquipmentSlot.MAINHAND, B.stack("minecraft:bow", 1));
        level.allow = false;
        il.performRangedAttack(target, 1.0F);
        assertEquals(List.of("mobshoot:minecraft:bow:minecraft:arrow:0:0.8"), level.log);
        assertEquals(1, level.count(Arrow.class));

        level.log.clear();
        var pl = player(level);
        pl.inventory().setSelected(0);
        pl.inventory().set(pl.inventory().heldWindowSlot(), loaded());
        var actor = new PlayerActor(pl, loaded(), ItemStack.EMPTY, 0);
        RangedWeapons.performShooting(level, actor, pl, 0, 3.15F, 1.0F);
        assertEquals(List.of("shoot:minecraft:crossbow:0:3.15"), level.log);
        assertEquals(1, level.count(Arrow.class), "취소한 화살은 없다");
        assertFalse(RangedWeapons.isCharged(actor.itemInHand(0)), "Paper: 막아도 장전은 비었다");
    }

    // ------------------------------------------------------------------ 변신·번식

    @Test
    void tadpoleAndMooshroomTransformKeepNameAndCanBeStopped() {
        var level = new Lvl();
        var name = org.domi.furnace.api.text.Text.text("이름");
        Mooshroom m = spawn(level, "mooshroom", 0.5, -60, 0.5);
        m.setCustomName(name);
        level.allow = false;
        m.shear("players");
        assertEquals(List.of("transform:Cow:SHEARED"), level.log);
        assertFalse(m.isRemoved());
        assertEquals(List.of(), level.items());
        level.allow = true;
        m.shear("players");
        assertTrue(m.isRemoved());
        assertEquals(5, level.items().size());
        Cow cow = (Cow) level.entities().tickSnapshot().stream().filter(e -> e instanceof Cow && !(e instanceof Mooshroom)).findFirst().orElseThrow();
        assertEquals("이름", cow.getCustomName().getString());

        Tadpole t = spawn(level, "tadpole", 0.5, -60, 0.5);
        t.setCustomName(name);
        var tag = new NbtCompound();
        t.addAdditionalSaveData(tag);
        tag.putInt("Age", 24000);
        level.allow = false;
        t.readAdditionalSaveData(tag);
        assertEquals(List.of("transform:Frog:METAMORPHOSIS"), level.log);
        assertFalse(t.isRemoved());
        assertEquals(0, level.count(Frog.class));
        level.allow = true;
        t.readAdditionalSaveData(tag);
        assertTrue(t.isRemoved());
        Frog frog = (Frog) level.entities().tickSnapshot().stream().filter(e -> e instanceof Frog).findFirst().orElseThrow();
        assertEquals("이름", frog.getCustomName().getString());
    }

    @Test
    void foxAndVillagerBreedingAsk() throws Exception {
        var level = new Lvl();
        Fox a = spawn(level, "fox", 0.5, -60, 0.5), b = spawn(level, "fox", 1.5, -60, 0.5);
        Class<?> gc = java.util.Arrays.stream(Fox.class.getDeclaredClasses()).filter(c -> c.getSimpleName().equals("FoxBreedGoal")).findFirst().orElseThrow();
        var ctor = gc.getDeclaredConstructor(Fox.class, double.class);
        ctor.setAccessible(true);
        Object goal = ctor.newInstance(a, 1.0);
        var partner = BreedGoal.class.getDeclaredField("partner");
        partner.setAccessible(true);
        partner.set(goal, b);
        var breed = gc.getDeclaredMethod("breed");
        breed.setAccessible(true);
        level.allow = false;
        breed.invoke(goal);
        assertEquals(List.of("breed:Fox:true"), level.log);
        assertEquals(2, level.count(Fox.class));
        assertEquals(0, a.getAge(), "막으면 쿨다운도 없다");
        level.allow = true;
        breed.invoke(goal);
        assertEquals(3, level.count(Fox.class));
        assertEquals(6000, b.getAge());

        Villager v = spawn(level, "villager", 0.5, -60, 0.5), w = spawn(level, "villager", 1.5, -60, 0.5);
        var vb = org.domi.furnace.server.entity.ai.behavior.VillagerMakeLove.class.getDeclaredMethod("breed", org.domi.furnace.server.block.ChunkLevel.class, Villager.class, Villager.class);
        vb.setAccessible(true);
        level.allow = false;
        assertNull(vb.invoke(null, level, v, w));
        assertEquals(List.of("breed:Villager:false"), level.log);
        assertEquals(0, v.getAge());
        level.allow = true;
        assertNotNull(vb.invoke(null, level, v, w));
        assertEquals(6000, w.getAge());
    }

    // ------------------------------------------------------------------ 드래곤·거치대

    @Test
    void dragonWallBreakingIsAnExplodeEvent() {
        var level = new Lvl();
        var dragon = new EnderDragon(level, level.nextEntityId());
        dragon.moveTo(0.5, -50, 0.5, 0, 0);
        set(level, AT, "dirt");
        set(level, AT.above(), "bedrock");
        var box = new AABB(0.1, -59.9, 0.1, 0.9, -58.1, 0.9);
        level.allow = false;
        assertTrue(dragon.checkWalls(box));
        assertEquals(List.of("explode:EnderDragon:1:0.0"), level.log);
        assertTrue(B.is(level.getBlockState(AT), "minecraft:dirt"));
        level.allow = true;
        assertTrue(dragon.checkWalls(box), "기반암은 못 부순다");
        assertTrue(B.isAir(level.getBlockState(AT)));
        assertEquals(List.of(), level.items(), "기본은 전리품이 없다");
        set(level, AT, "dirt");
        level.dragonYield = 1.0F;
        dragon.checkWalls(box);
        assertTrue(B.isAir(level.getBlockState(AT)));
    }

    @Test
    void armorStandBreakIsACancellableDeath() {
        var level = new Lvl();
        ArmorStand s = spawn(level, "armor_stand", 0.5, -60, 0.5);
        s.setItemSlot(EquipmentSlot.HEAD, B.stack("minecraft:iron_helmet", 1));
        level.log.clear();
        level.allow = false;
        s.hurt(new Entity.Damage("explosion", false, true, false), 1.0F);
        assertEquals(List.of("death:ArmorStand:[minecraft:iron_helmet]:true"), level.log);
        assertFalse(s.isRemoved());
        assertEquals("minecraft:iron_helmet", ItemTools.itemName(s.getItemBySlot(EquipmentSlot.HEAD)), "막으면 쓴 것도 그대로");
        level.allow = true;
        s.hurt(new Entity.Damage("explosion", false, true, false), 1.0F);
        assertTrue(s.isRemoved());
        assertEquals(List.of("minecraft:iron_helmet"), level.items());

        ArmorStand k = spawn(level, "armor_stand", 0.5, -60, 0.5);
        level.allow = false;
        k.kill();
        assertEquals(List.of("death:ArmorStand:[]:true"), level.log);
        assertFalse(k.isRemoved());
    }

    // ------------------------------------------------------------------ 허기·길들이기·점화

    @Test
    void cakeAndSaturationAskFoodChange() {
        var level = new Lvl();
        var p = player(level);
        p.vitals().eat(-10, 0.0F);
        level.log.clear();
        int before = p.vitals().foodLevel();
        p.vitals().eat(2, 0.1F);
        assertEquals(List.of("food:" + (before + 2)), level.log);
        assertEquals(before + 2, p.vitals().foodLevel());
        level.food = GameEvents.FOOD_CANCELLED;
        p.vitals().effectHost().eat(1, 1.0F);
        assertEquals(before + 2, p.vitals().foodLevel(), "막으면 그대로");
        level.food = 5;
        p.vitals().effectHost().eat(1, 1.0F);
        assertEquals(5, p.vitals().foodLevel(), "처리기가 정한 값");
    }

    @Test
    void ignitionBySomethingAsks() {
        var level = new Lvl();
        set(level, AT, "candle");
        int s = level.getBlockState(AT);
        Arrow a = new Arrow(level, level.nextEntityId(), 0.5, -59, 0.5);
        a.igniteForSeconds(100.0F);
        var hit = new Projectile.Hit(null, AT, 1, 0.5, -59.5, 0.5);
        level.allow = false;
        B.behavior(s).onProjectileHit(level, s, hit, a);
        assertEquals(List.of("ignite:Arrow"), level.log);
        assertEquals(s, level.getBlockState(AT));
        level.allow = true;
        B.behavior(s).onProjectileHit(level, s, hit, a);
        assertNotEquals(s, level.getBlockState(AT));

        level.log.clear();
        level.allow = false;
        level.explode(null, 8.5, -60, 8.5, 3.0F, true, org.domi.furnace.server.block.Explosion.BlockInteraction.DESTROY);
        assertTrue(level.log.contains("ignite:explosion"), level.log.toString());
        for (int x = 3; x < 14; x++) for (int y = -66; y < -55; y++) for (int z = 3; z < 14; z++) {
            assertFalse(B.is(level.getBlockState(new Pos(x, y, z)), "minecraft:fire"));
        }
    }
}
