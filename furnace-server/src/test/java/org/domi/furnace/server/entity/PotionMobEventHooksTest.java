// 12-23 빠졌던 이벤트: 물약·경험치 병·효과 구름·번개·주민 직업·사랑 모드·주문·박쥐·물물교환·말·스트라이더·마녀·알·화살 수의 서버 쪽 자리.
// 기대값은 Paper 1.21.1 의 같은 자리(ThrownPotion.splash, AreaEffectCloud.tick, Pig.thunderHit, Animal.setInLove …)에서 옮겼다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.entity.ai.behavior.ResetProfession;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PotionMobEventHooksTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 레벨 이벤트 번호를 적고 pvp 를 끌 수 있는 레벨. */
    private static class Lvl extends EntityEventHooksTest.Lvl {
        final List<Integer> shown = new ArrayList<>(), data = new ArrayList<>();
        boolean pvp = true;

        @Override public void levelEvent(org.domi.furnace.server.block.BlockActor except, int type, Pos pos, int data) { shown.add(type); this.data.add(data); }

        @Override public boolean pvp() { return pvp; }
    }

    private static <T extends Entity> T put(Lvl level, T e, double x, double z) { return EntityEventHooksTest.put(level, e, x, z); }

    private static ItemStack item(String name) { return new ItemStack(ItemContext.id("minecraft:item", name), 1); }

    private static Player player(Lvl level) {
        var p = EntityEventHooksTest.player();
        var env = new PlayerVitalsTest.TestEnv();
        env.events = level.events;
        p.vitals().env(env);
        level.player = p;
        return p;
    }

    private static ThrownPotion potion(Lvl level, String item, String content, double x, double z) {
        var p = ThrownPotion.forItem(level, item(item));
        p.setItem(ItemTools.with(item(item), "minecraft:potion_contents", Map.of("potion", "minecraft:" + content)));
        return put(level, p, x, z);
    }

    private static Projectile.Hit hit(Targetable t) { return new Projectile.Hit(t, null, -1, t.x(), t.y(), t.z()); }

    // ------------------------------------------------------------------ 투척 물약

    @Test
    void splashIntensityIsWhatTheEventSays() {
        var level = new Lvl();
        var near = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        var far = put(level, new Cow(level, level.nextEntityId()), 2.5, 0.5);
        var added = put(level, new Cow(level, level.nextEntityId()), 9.5, 0.5);
        put(level, new ArmorStand(level, level.nextEntityId()), 1.5, 0.5);
        var seen = new LinkedHashMap<Rider, Double>();
        level.events = new GameEvents() {
            @Override
            public Map<Rider, Double> potionSplash(Entity potion, Projectile.Hit hit, Map<Rider, Double> affected) {
                seen.putAll(affected);
                assertSame(near, hit.target());
                return Map.of(added, 0.5);
            }
        };
        potion(level, "splash_potion", "poison", 0.5, 0.5).onHit(hit(near));
        assertEquals(Set.of(near, far), seen.keySet(), "갑옷 거치대는 없다");
        assertEquals(1.0, seen.get(near), "상자가 겹치면 1");
        assertEquals(1.0 - 1.425 / 4.0, seen.get(far), 1.0E-6, "1 − (물약 상자와 대상 상자 사이 거리)/4");
        assertFalse(near.hasEffect(MobEffect.POISON));
        assertEquals(450, added.getEffect(MobEffect.POISON).duration(), "900틱의 절반");
        assertEquals(List.of(2002), level.shown);
    }

    /** ThrownPotion.splash 의 레벨 이벤트: 색은 PotionContents.getColor, 번호는 기본 물약에 즉시 효과가 있을 때만 2007. */
    @Test
    void splashShowsTheColourOfTheContents() {
        record Case(Map<String, Object> contents, int type, int color) {}
        Map<String, Object> hidden = Map.of("id", "minecraft:speed", "duration", 100, "show_particles", false), heal = Map.of("id", "minecraft:instant_health", "duration", 1);
        for (var c : List.of(
                new Case(Map.of("potion", "minecraft:poison"), 2002, 0xFF000000 | MobEffect.POISON.color()),
                new Case(Map.of("potion", "minecraft:healing"), 2007, 0xFF000000 | MobEffect.INSTANT_HEALTH.color()),
                new Case(Map.of("potion", "minecraft:poison", "custom_color", 0x112233), 2002, 0x112233),
                new Case(Map.of("custom_effects", List.of(hidden)), 2002, -13083194),
                new Case(Map.of("custom_effects", List.of(heal)), 2002, 0xFF000000 | MobEffect.INSTANT_HEALTH.color()))) {
            var level = new Lvl();
            var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
            var p = potion(level, "splash_potion", "water", 0.5, 0.5);
            p.setItem(ItemTools.with(item("splash_potion"), "minecraft:potion_contents", c.contents()));
            p.onHit(hit(cow));
            assertEquals(List.of(c.type()), level.shown, c.toString());
            assertEquals(List.of(c.color()), level.data, c.toString());
        }
    }

    @Test
    void cancelledSplashShowsNothingButThePotionIsGone() {
        var level = new Lvl();
        var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        level.events = new GameEvents() {
            @Override public Map<Rider, Double> potionSplash(Entity potion, Projectile.Hit hit, Map<Rider, Double> affected) { return null; }
            @Override public WaterSplash waterSplash(Entity potion, Projectile.Hit hit, WaterSplash given) { return null; }
            @Override public Boolean lingeringSplash(Entity potion, Projectile.Hit hit, Entity cloud) { return null; }
        };
        for (var p : List.of(potion(level, "splash_potion", "poison", 0.5, 0.5), potion(level, "splash_potion", "water", 0.5, 0.5), potion(level, "lingering_potion", "poison", 0.5, 0.5))) {
            p.onHit(hit(cow));
            assertTrue(p.isRemoved());
        }
        assertFalse(cow.hasEffect(MobEffect.POISON));
        assertTrue(level.all(AreaEffectCloud.class).isEmpty());
        assertEquals(List.of(), level.shown);
    }

    @Test
    void harmfulSplashFromAnotherPlayerNeedsPvp() {
        var level = new Lvl();
        var victim = player(level);
        var thrower = EntityEventHooksTest.player();
        for (boolean pvp : new boolean[] {false, true}) {
            level.pvp = pvp;
            var p = potion(level, "splash_potion", "poison", 0.5, 0.5);
            p.setOwner(thrower);
            p.onHit(hit(victim));
            assertEquals(pvp, victim.vitals().hasEffect(MobEffect.POISON), "pvp " + pvp);
        }
        level.pvp = false;
        var p = potion(level, "splash_potion", "swiftness", 0.5, 0.5);
        p.setOwner(thrower);
        p.onHit(hit(victim));
        assertTrue(victim.vitals().hasEffect(MobEffect.SPEED), "이로운 효과는 pvp 와 상관없다");
    }

    @Test
    void waterExtinguishesPlayersAndHurtsOnlyWhatTheEventLeaves() {
        var level = new Lvl();
        var spared = put(level, new Blaze(level, level.nextEntityId()), 0.5, 0.5);
        var hurt = put(level, new Blaze(level, level.nextEntityId()), 1.5, 0.5);
        var burning = put(level, new Cow(level, level.nextEntityId()), 1.5, 1.5);
        burning.setRemainingFireTicks(100);
        level.events = new GameEvents() {
            @Override
            public WaterSplash waterSplash(Entity potion, Projectile.Hit hit, WaterSplash given) {
                assertEquals(java.util.Set.of(spared, hurt), java.util.Set.copyOf(given.damage()));
                assertTrue(given.extinguish().contains(burning) && given.extinguish().stream().anyMatch(r -> r instanceof Player));
                return new WaterSplash(List.of(hurt), given.rehydrate(), given.extinguish());
            }
        };
        var p = player(level);
        p.setRemainingFireTicks(100);
        potion(level, "splash_potion", "water", 0.5, 0.5).onHit(hit(spared));
        assertEquals(spared.maxHealth(), spared.health());
        assertEquals(hurt.maxHealth() - 1.0F, hurt.health());
        assertFalse(burning.isOnFire());
        p.drainOwnerTasks();
        assertFalse(p.isOnFire(), "바닐라: 불붙은 플레이어도 꺼진다");
    }

    @Test
    void emptyLingeringPotionMakesACloudOnlyWhenAllowed() {
        for (boolean allow : new boolean[] {false, true}) {
            var level = new Lvl();
            var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
            level.events = new GameEvents() {
                @Override public Boolean lingeringSplash(Entity potion, Projectile.Hit hit, Entity cloud) { return allow; }
            };
            potion(level, "lingering_potion", "awkward", 0.5, 0.5).onHit(hit(cow));
            assertEquals(allow ? 1 : 0, level.all(AreaEffectCloud.class).size());
            assertEquals(List.of(2002), level.shown);
        }
    }

    @Test
    void cloudAppliesOnlyToWhatTheEventLeaves() {
        var level = new Lvl();
        var a = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        var b = put(level, new Cow(level, level.nextEntityId()), 1.5, 0.5);
        var cloud = put(level, new AreaEffectCloud(level, level.nextEntityId()), 0.5, 0.5);
        cloud.setRadius(3.0F);
        cloud.setWaitTime(0);
        cloud.setPotionContents("minecraft:poison", List.of(), null);
        level.events = new GameEvents() {
            @Override
            public List<Rider> cloudApply(Entity c, List<Rider> targets) {
                assertEquals(List.of(a, b), targets);
                return List.of(b);
            }
        };
        cloud.tick();
        assertFalse(a.hasEffect(MobEffect.POISON));
        assertTrue(b.hasEffect(MobEffect.POISON));
    }

    @Test
    void expBottleUsesTheEventsExperienceAndEffect() {
        for (boolean show : new boolean[] {false, true}) {
            var level = new Lvl();
            var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
            level.events = new GameEvents() {
                @Override
                public ExpBottle expBottle(Entity bottle, Projectile.Hit hit, int experience) {
                    assertTrue(experience >= 3 && experience <= 11);
                    return new ExpBottle(show ? 7 : 0, show);
                }
            };
            put(level, new ThrownExperienceBottle(level, level.nextEntityId()), 0.5, 0.5).onHit(hit(cow));
            assertEquals(show ? List.of(2002) : List.of(), level.shown);
            assertEquals(show ? 7 : 0, level.all(ExperienceOrb.class).stream().mapToInt(ExperienceOrb::value).sum());
        }
    }

    // ------------------------------------------------------------------ 몹

    @Test
    void lightningTurnsPigsAndVillagersUnlessTheEventRefuses() {
        for (boolean allow : new boolean[] {false, true}) {
            var level = new Lvl();
            var pig = put(level, new Pig(level, level.nextEntityId()), 0.5, 0.5);
            pig.setInvulnerable(true);
            var villager = put(level, new Villager(level, level.nextEntityId()), 3.5, 0.5);
            var bolt = new LightningBolt(level, level.nextEntityId());
            var seen = new ArrayList<String>();
            level.events = new GameEvents() {
                @Override
                public boolean entityZap(Entity e, Entity b, Entity replacement) {
                    assertSame(bolt, b);
                    seen.add(e.type().name() + " " + replacement.type().name());
                    return allow;
                }
            };
            pig.thunderHit(level, bolt);
            villager.thunderHit(level, bolt);
            assertEquals(List.of("minecraft:pig minecraft:zombified_piglin", "minecraft:villager minecraft:witch"), seen);
            assertEquals(allow, pig.isRemoved());
            assertEquals(allow, villager.isRemoved());
            assertEquals(allow ? 1 : 0, level.all(ZombifiedPiglin.class).size());
            assertEquals(allow ? 1 : 0, level.all(Witch.class).size());
            if (allow) assertTrue(level.all(ZombifiedPiglin.class).get(0).isInvulnerable(), "1.21.3 convertCommon 은 무적을 넘긴다");
        }
    }

    @Test
    void loveModeUsesTheEventsTicks() {
        var level = new Lvl();
        var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        level.events = new GameEvents() {
            @Override public Integer enterLoveMode(Entity animal, Player player, int ticks) { return null; }
        };
        cow.setInLove(null, item("wheat"));
        assertFalse(cow.isInLove());
        assertNull(cow.breedItem(), "취소하면 먹이도 잊는다");
        level.events = new GameEvents() {
            @Override public Integer enterLoveMode(Entity animal, Player player, int ticks) { return ticks / 2; }
        };
        cow.setInLove(null, item("wheat"));
        assertEquals(300, cow.inLoveTime());
        assertNotNull(cow.breedItem());
    }

    @Test
    void cancelledFertilizeEndsLoveAndLaysNoEgg() {
        var level = new Lvl();
        var a = put(level, new Frog(level, level.nextEntityId()), 0.5, 0.5);
        var b = put(level, new Frog(level, level.nextEntityId()), 1.5, 0.5);
        int[] xp = {0};
        for (Integer answer : new Integer[] {null, 40}) {
            level.events = new GameEvents() {
                @Override public boolean has(Class<? extends org.domi.furnace.api.event.Event> type) { return type == org.domi.furnace.api.event.entity.EntityFertilizeEggEvent.class; }

                @Override
                public Integer fertilizeEgg(Entity mother, Entity father, Player breeder, ItemStack bredWith, int experience) {
                    assertTrue(mother == a && father == b && experience >= 1 && experience <= 7);
                    return answer;
                }
            };
            a.setInLoveTime(600);
            b.setInLoveTime(600);
            a.spawnChildFromBreeding(level, b);
            assertFalse(a.isInLove() || b.isInLove());
            assertEquals(answer != null, a.getBrain().hasMemoryValue(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.IS_PREGNANT));
            assertEquals(answer == null ? 0 : 40, level.all(ExperienceOrb.class).stream().mapToInt(ExperienceOrb::value).sum());
        }
    }

    @Test
    void villagerKeepsTheJobWhenTheEventRefuses() {
        var level = new Lvl();
        var v = put(level, new Villager(level, level.nextEntityId()), 0.5, 0.5);
        v.setProfession("farmer");
        var seen = new ArrayList<String>();
        level.events = new GameEvents() {
            @Override
            public String villagerCareer(Villager who, String profession, boolean employed) {
                seen.add(profession + " " + employed);
                return seen.size() == 1 ? null : "mason";
            }
        };
        ResetProfession.create().tryStart(level, v, 0);
        assertEquals("farmer", v.profession());
        ResetProfession.create().tryStart(level, v, 0);
        assertEquals("mason", v.profession());
        assertEquals(List.of("none false", "none false"), seen);
    }

    @Test
    void batStaysAsleepWhenTheEventRefuses() {
        var level = new Lvl();
        var bat = put(level, new Bat(level, level.nextEntityId()), 0.5, 0.5);
        var seen = new ArrayList<Boolean>();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override
            public boolean batToggleSleep(Entity e, boolean awake) {
                seen.add(awake);
                return allow[0];
            }
        };
        bat.customServerAiStep();   // 위에 매달릴 블록이 없다
        assertTrue(bat.isResting());
        assertEquals(List.of(), level.shown);
        allow[0] = true;
        bat.customServerAiStep();
        assertFalse(bat.isResting());
        assertEquals(List.of(1025), level.shown);
        assertEquals(List.of(true, true), seen);
    }

    @Test
    void witchDrinksWhatTheEventSays() {
        var level = new Lvl();
        var witch = put(level, new Witch(level, level.nextEntityId()), 0.5, 0.5);
        level.events = new GameEvents() {
            @Override public ItemStack witchReadyPotion(Entity w, ItemStack potion) { return ItemStack.EMPTY; }
        };
        witch.setDrinkingPotion(item("potion"));
        assertTrue(witch.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty());
        assertEquals(0, witch.usingTime());
        level.events = GameEvents.NONE;
        witch.setDrinkingPotion(item("potion"));
        assertEquals(32, witch.usingTime());
    }

    @Test
    void horseStriderAndBarterCanBeRefused() {
        var level = new Lvl();
        var horse = put(level, new Horse(level, level.nextEntityId()), 0.5, 0.5);
        var strider = put(level, new Strider(level, level.nextEntityId()), 3.5, 0.5);
        var piglin = put(level, new Piglin(level, level.nextEntityId()), 6.5, 0.5);
        var seen = new ArrayList<Object>();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean horseJump(Entity h, float power) { seen.add(power); return allow[0]; }
            @Override public boolean striderTemperature(Entity s, boolean shivering) { seen.add(shivering); return allow[0]; }
            @Override public List<ItemStack> piglinBarter(Entity p, ItemStack input, List<ItemStack> outcome) { return allow[0] ? List.of(item("stone")) : null; }
        };
        for (boolean ok : new boolean[] {false, true}) {
            allow[0] = ok;
            horse.handleStartJump(45);
            assertEquals(ok, horse.isStanding());
            strider.tick();
            assertEquals(ok, strider.isSuffocating(), "맨땅에서는 떤다");
            piglin.setItemSlot(EquipmentSlot.OFFHAND, item("gold_ingot"));
            PiglinAi.stopHoldingOffHandItem(piglin, true);
            assertEquals(ok ? List.of("minecraft:stone") : List.of(), level.all(ItemEntity.class).stream().map(i -> ItemTools.itemName(i.getItem())).toList());
        }
        assertEquals(List.of(0.6F, true, 0.6F, true), seen);
        horse.handleStartJump(90);
        assertEquals(1.0F, seen.get(4));
    }

    @Test
    void spellIsNotCastWhenTheEventRefuses() {
        var level = new Lvl();
        var cast = new ArrayList<String>();
        var seen = new ArrayList<String>();
        level.events = new GameEvents() {
            @Override public boolean spellCast(Entity e, String spell) { seen.add(spell); return seen.size() > 1; }
        };
        var evoker = put(level, new Evoker(level, level.nextEntityId()), 0.5, 0.5);
        var goal = evoker.new SpellcasterUseSpellGoal() {
            { attackWarmupDelay = 1; }
            void again() { attackWarmupDelay = 1; }
            @Override protected void performSpellCasting() { cast.add("cast"); }
            @Override protected int getCastingTime() { return 1; }
            @Override protected int getCastingInterval() { return 1; }
            @Override protected String getSpellPrepareSound() { return null; }
            @Override protected SpellcasterIllager.IllagerSpell getSpell() { return SpellcasterIllager.IllagerSpell.FANGS; }
        };
        goal.tick();
        assertEquals(List.of(), cast);
        goal.again();
        goal.tick();
        assertEquals(List.of("cast"), cast);
        assertEquals(List.of("FANGS", "FANGS"), seen);
    }

    // ------------------------------------------------------------------ 화살 수

    @Test
    void arrowCountChangesGoThroughTheEvent() {
        var level = new Lvl();
        var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        var seen = new ArrayList<String>();
        Integer[] answer = {5};
        level.events = new GameEvents() {
            @Override
            public Integer arrowCountChange(Rider e, int oldAmount, int newAmount, boolean reset) {
                seen.add(oldAmount + ">" + newAmount + (reset ? " reset" : ""));
                return answer[0];
            }
        };
        cow.changeArrowCount(1);
        assertEquals(5, cow.getArrowCount());
        answer[0] = null;
        cow.changeArrowCount(6);
        assertEquals(5, cow.getArrowCount());
        cow.setArrowCount(2);   // 이벤트 없이
        assertEquals(2, cow.getArrowCount());
        var p = player(level);
        p.setArrowCount(3);
        p.resetArrowsOnRespawn();
        p.drainOwnerTasks();
        assertEquals(3, p.arrowCount(), "취소하면 되살아나도 남는다");
        answer[0] = 0;
        p.resetArrowsOnRespawn();
        p.drainOwnerTasks();
        assertEquals(0, p.arrowCount());
        assertEquals(List.of("0>1", "5>6", "3>0 reset", "3>0 reset"), seen);
    }
}
