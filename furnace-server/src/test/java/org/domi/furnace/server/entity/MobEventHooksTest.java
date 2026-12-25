// 12-23 에 더한 몹·탈것 이벤트의 서버 쪽 자리: 언제 부르고, 취소하면 무엇이 그대로 남고, 바꾼 값이 어디에 쓰이는가.
// 기대값은 Paper 1.21.1 의 같은 자리(EnderMan·LivingEntity.aiStep·PathNavigation.createPath·ExperienceOrb·Slime·Sheep.ate·Entity.move·AbstractMinecart …)에서 옮겼다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.entity.EndermanEscapeEvent;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.EntityEventHooksTest.Lvl;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MobEventHooksTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static <T extends Entity> T put(Lvl level, T e, double x, double z) { return EntityEventHooksTest.put(level, e, x, z); }

    // ------------------------------------------------------------------ 엔더맨

    @Test
    void endermanStareCanBeForcedOrRefused() {
        var level = new Lvl();
        var e = put(level, new Enderman(level, level.nextEntityId()), 0.5, 6.5);
        var p = EntityEventHooksTest.player();   // (0.5, 0.5) 에서 남쪽(+z)을 본다: 엔더맨 눈은 플레이어 눈보다 높아 기본은 안 쳐다본 것
        List<Boolean> vanilla = new ArrayList<>();
        boolean[] answer = {true};
        level.events = new GameEvents() {
            @Override public boolean endermanAttackPlayer(Entity who, Player at, boolean v) {
                assertSame(e, who);
                assertSame(p, at);
                vanilla.add(v);
                return answer[0];
            }
        };
        assertTrue(e.isLookingAtMe(p));
        answer[0] = false;
        assertFalse(e.isLookingAtMe(p));
        assertEquals(List.of(false, false), vanilla, "바닐라 판정을 실어 부른다");
    }

    @Test
    void endermanEscapeCancelKeepsItInPlace() {
        var level = new Lvl();
        List<EndermanEscapeEvent.Reason> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean endermanEscape(Entity who, EndermanEscapeEvent.Reason reason) {
                seen.add(reason);
                return false;
            }
        };
        var e = put(level, new Enderman(level, level.nextEntityId()), 0.5, 0.5);
        assertFalse(e.hurt(new Entity.Damage("arrow", false, false, false), 4.0F));
        assertEquals(List.of(EndermanEscapeEvent.Reason.INDIRECT), seen);
        assertEquals(0.5, e.x());
        assertEquals(0.5, e.z());
    }

    // ------------------------------------------------------------------ 뛰기·길찾기

    @Test
    void cancelledJumpStaysOnTheGround() {
        var level = new Lvl();
        boolean[] allow = {false};
        int[] calls = {0};
        level.events = new GameEvents() {
            @Override public boolean entityJump(Entity e) {
                calls[0]++;
                return allow[0];
            }
        };
        var slime = put(level, new Slime(level, level.nextEntityId()), 0.5, 0.5);
        slime.setSize(1, true);
        double top = -60;
        for (int i = 0; i < 200; i++) {
            slime.tick();
            top = Math.max(top, slime.y());
        }
        assertTrue(calls[0] > 0, "뛰려고 했다");
        assertEquals(-60.0, top, 1.0E-9, "취소하면 뛰지 않는다");
        allow[0] = true;
        for (int i = 0; i < 200; i++) {
            slime.tick();
            top = Math.max(top, slime.y());
        }
        assertTrue(top > -59.9, "허용하면 뛴다");
    }

    @Test
    void pathTargetsCanBeRefusedAndTheBorderStopsPaths() {
        var level = new Lvl();
        List<String> seen = new ArrayList<>();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean entityPathfind(Entity mob, Pos target, Rider follow) {
                seen.add(target.x() + "," + target.z() + " " + (follow == null ? "-" : ((Entity) follow).type().name()));
                return allow[0];
            }
        };
        var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        cow.setOnGround(true);
        var pig = put(level, new Pig(level, level.nextEntityId()), 5.5, 0.5);
        assertNull(cow.getNavigation().createPath(new Pos(4, -60, 0), 0));
        assertNull(cow.getNavigation().createPath(pig, 0));
        assertEquals(List.of("4,0 -", "5,0 minecraft:pig"), seen);
        allow[0] = true;
        assertNotNull(cow.getNavigation().createPath(new Pos(4, -60, 0), 0));
        level.border = new double[] {-3, -3, 3, 3};
        seen.clear();
        assertNull(cow.getNavigation().createPath(new Pos(4, -60, 0), 0), "Paper: 월드 경계 밖으로는 길을 찾지 않는다");
        assertTrue(seen.isEmpty(), "경계 밖 목적지는 이벤트 없이 빠진다");
    }

    // ------------------------------------------------------------------ 경험치 구슬·해골 말·양

    @Test
    void cancelledOrbMergeKeepsBoth() {
        var level = new Lvl();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean experienceOrbMerge(Entity target, Entity source) { return allow[0]; }
        };
        assertEquals(2, orbsAfterTicking(level));
        allow[0] = true;
        assertEquals(1, orbsAfterTicking(level));
    }

    /** 같은 자리의 새 구슬 둘(바닐라 canMerge: 번호 차가 40 의 배수)을 한 번 훑을 때까지 돌리고 남은 수. */
    private static int orbsAfterTicking(Lvl level) {
        for (var o : level.all(ExperienceOrb.class)) o.discard();
        for (int i = 0; i < 2; i++) put(level, new ExperienceOrb(level, 1 + 40 * i, 0.5, -60, 0.5, 3), 0.5, 0.5);
        for (var o : level.all(ExperienceOrb.class)) {
            o.tickCount = 1;   // 20틱마다 첫 틱에 훑는다
            if (!o.isRemoved()) o.tick();
        }
        return level.all(ExperienceOrb.class).size();
    }

    @Test
    void cancelledSkeletonTrapStaysATrap() {
        var level = new Lvl();
        level.player = EntityEventHooksTest.player();
        boolean[] allow = {false};
        List<Integer> near = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean skeletonHorseTrap(Entity horse, List<Player> eligible) {
                near.add(eligible.size());
                return allow[0];
            }
        };
        var h = put(level, new SkeletonHorse(level, level.nextEntityId()), 3.5, 3.5);
        h.setTrap(true);
        for (int i = 0; i < 4; i++) h.tick();
        assertTrue(h.isTrap());
        assertFalse(near.isEmpty());
        assertEquals(1, near.getFirst());
        assertTrue(level.all(Skeleton.class).isEmpty());
        allow[0] = true;
        for (int i = 0; i < 4; i++) h.tick();
        assertFalse(h.isTrap());
        assertEquals(4, level.all(Skeleton.class).size());
    }

    @Test
    void cancelledRegrowKeepsTheSheepSheared() throws Exception {
        var level = new Lvl();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean sheepRegrowWool(Entity sheep) { return allow[0]; }
        };
        var s = put(level, new Sheep(level, level.nextEntityId()), 0.5, 0.5);
        s.setSheared(true);
        var ate = Sheep.class.getDeclaredMethod("ate");
        ate.setAccessible(true);
        ate.invoke(s);
        assertTrue(s.isSheared());
        allow[0] = true;
        ate.invoke(s);
        assertFalse(s.isSheared());
    }

    // ------------------------------------------------------------------ 슬라임

    private static Slime big(Lvl level) {
        var s = put(level, new Slime(level, level.nextEntityId()), 0.5, 0.5);
        s.setSize(4, true);
        return s;
    }

    private static List<Slime> split(GameEvents events, boolean named) {
        var level = new Lvl();
        var s = big(level);
        if (named) {
            s.setCustomName(org.domi.furnace.api.text.Text.text("슬"));
            s.setNoAi(true);
            s.aware = false;
        }
        level.events = events;
        s.setHealth(0.0F);
        s.remove(Entity.RemovalReason.KILLED);
        assertTrue(s.isRemoved());
        return level.all(Slime.class);
    }

    @Test
    void slimeSplitCountAndCancel() {
        assertTrue(split(new GameEvents() {
            @Override public int slimeSplit(Entity slime, int count) {
                assertTrue(count >= 2 && count <= 4);
                return 0;
            }
        }, false).isEmpty());
        int[] transformed = {0};
        var six = split(new GameEvents() {
            @Override public int slimeSplit(Entity slime, int count) { return 6; }
            @Override public boolean entityTransform(Entity from, List<? extends Entity> to, String reason) {
                assertEquals("SPLIT", reason);
                transformed[0] = to.size();
                return true;
            }
        }, true);
        assertEquals(6, six.size());
        assertEquals(6, transformed[0], "모두 만든 뒤 한 번");
        assertTrue(six.stream().allMatch(c -> c.getSize() == 2 && c.isNoAi() && !c.aware && c.getCustomName().getString().equals("슬")), "이름·AI 꺼짐을 물려받는다");
        assertTrue(split(new GameEvents() {
            @Override public boolean entityTransform(Entity from, List<? extends Entity> to, String reason) { return false; }
        }, false).isEmpty(), "변신 취소면 하나도 안 나온다");
    }

    @Test
    void slimeWanderAndTurnCanBeStopped() {
        var level = new Lvl();
        List<String> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean slimeWander(Entity slime, boolean swim) {
                seen.add(swim ? "swim" : "wander");
                return false;
            }
            @Override public float slimeChangeDirection(Entity slime, float yaw) {
                seen.add("turn");
                return 90.0F;
            }
        };
        var s = big(level);
        for (int i = 0; i < 120; i++) s.tick();
        assertTrue(seen.contains("wander"));
        assertTrue(seen.contains("turn"));
        assertFalse(seen.contains("swim"));
        assertEquals(0.5, s.x(), 1.0E-9, "떠돌기를 막으면 제자리");
        assertEquals(90.0F, s.yRot(), 1.0E-3F, "이벤트가 정한 방향을 본다");
    }

    @Test
    void slimeSwimCancelStopsTheFloatGoal() {
        var level = new Lvl();
        boolean[] allow = {false};
        List<Boolean> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean slimeWander(Entity slime, boolean swim) {
                seen.add(swim);
                return allow[0];
            }
        };
        var s = big(level);
        var goal = new Slime.SlimeFloatGoal(s);
        assertFalse(goal.canUse());
        assertTrue(seen.isEmpty(), "물 밖에서는 부르지 않는다");
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setBlock(new Pos(x, -60, z), B.defaultState("minecraft:water"), 2 | 16);
        s.updateInWaterStateAndDoFluidPushing();
        assertFalse(goal.canUse());
        allow[0] = true;
        assertTrue(goal.canUse());
        assertEquals(List.of(true, true), seen);
    }

    @Test
    void slimeTargetCancelStopsTheChase() {
        var level = new Lvl();
        boolean[] allow = {false};
        int[] calls = {0};
        level.events = new GameEvents() {
            @Override public boolean slimeTarget(Entity slime, Rider target) {
                calls[0]++;
                return allow[0];
            }
        };
        var s = big(level);
        var golem = put(level, new IronGolem(level, level.nextEntityId()), 6.5, 0.5);
        var goal = new Slime.SlimeAttackGoal(s);
        s.setTarget(golem);
        assertFalse(goal.canUse());
        allow[0] = true;
        assertTrue(goal.canUse());
        goal.start();
        assertTrue(goal.canContinueToUse());
        allow[0] = false;
        assertFalse(goal.canContinueToUse());
        assertEquals(4, calls[0]);
        allow[0] = true;
        golem.setHealth(0.0F);
        assertFalse(goal.canUse(), "Paper: 죽은 표적은 쫓지 않는다");
    }

    // ------------------------------------------------------------------ 아이템 떨구기·월드에 들어옴

    @Test
    void cancelledDropLeavesNoItem() {
        var level = new Lvl();
        boolean[] allow = {false};
        List<String> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean entityDropItem(Rider e, Entity item) {
                seen.add(((Entity) e).type().name() + " " + org.domi.furnace.server.item.ItemTools.itemName(((ItemEntity) item).getItem()));
                return allow[0];
            }
        };
        var goat = put(level, new Goat(level, level.nextEntityId()), 0.5, 0.5);
        assertTrue(goat.dropHorn());
        assertEquals(List.of("minecraft:goat minecraft:goat_horn"), seen);
        assertTrue(level.all(ItemEntity.class).isEmpty());
        assertNull(goat.spawnAtLocation(B.stack("minecraft:stone", 1)));
        allow[0] = true;
        assertNotNull(goat.spawnAtLocation(B.stack("minecraft:stone", 1)));
        assertEquals(1, level.all(ItemEntity.class).size());
    }

    @Test
    void worldEntryAndExitArePaired() {
        var level = new Lvl();
        List<String> seen = new ArrayList<>();
        boolean[] removeOnSpawn = {false};
        level.events = new GameEvents() {
            @Override public void entityInWorld(Rider e, String dimension, boolean added) {
                assertEquals("minecraft:overworld", dimension);
                assertEquals(!added, ((Entity) e).isRemoved());
                seen.add((added ? "+" : "-") + ((Entity) e).type().name());
            }
            @Override public boolean entitySpawn(Entity e) {
                if (removeOnSpawn[0]) e.discard();
                return true;
            }
        };
        var pig = put(level, new Pig(level, level.nextEntityId()), 0.5, 0.5);
        pig.discard();
        pig.discard();
        assertEquals(List.of("+minecraft:pig", "-minecraft:pig"), seen);
        removeOnSpawn[0] = true;
        level.addFreshEntity(new Cow(level, level.nextEntityId()));
        assertEquals(2, seen.size(), "스폰 이벤트에서 지운 것은 들어온 적이 없다");
    }

    // ------------------------------------------------------------------ 블록 안·탈것

    @Test
    void cancelledInsideBlockLeavesThePlateUp() {
        var level = new Lvl();
        Pos at = new Pos(0, -60, 0);
        boolean[] allow = {false};
        List<Pos> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean listensInsideBlock() { return true; }
            @Override public boolean entityInsideBlock(Rider e, Pos pos) {
                seen.add(pos);
                return allow[0];
            }
        };
        level.setBlock(at, B.defaultState("minecraft:stone_pressure_plate"), 3);
        var cow = put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        cow.applyEffectsFromBlocks();
        assertEquals(List.of(at), seen, "공기 칸에는 부르지 않는다");
        assertEquals("minecraft:stone_pressure_plate[powered=false]", org.domi.furnace.server.block.Blocks.get().describe(level.getBlockState(at)));
        allow[0] = true;
        cow.applyEffectsFromBlocks();
        assertEquals("minecraft:stone_pressure_plate[powered=true]", org.domi.furnace.server.block.Blocks.get().describe(level.getBlockState(at)));
    }

    @Test
    void vehicleHitsReportTheBlockedSide() {
        var level = new Lvl();
        List<String> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean listensVehicleBlockCollision() { return true; }
            @Override public void vehicleBlockCollision(Entity v, Pos block, double dx, double dy, double dz) {
                seen.add(v.type().name() + " " + block.x() + "," + block.y() + "," + block.z() + " " + dx + " " + dz);
            }
        };
        level.setBlock(new Pos(2, -60, 0), B.defaultState("minecraft:stone"), 3);
        var boat = put(level, new Boat(level, level.nextEntityId()), 1.2, 0.5);
        boat.move(0, 0.5, 0, 0);
        assertEquals(List.of("minecraft:oak_boat 2,-60,0 0.5 0.0"), seen);
        var cow = put(level, new Cow(level, level.nextEntityId()), 1.5, 0.5);
        cow.move(0, 0.5, 0, 0);
        assertEquals(1, seen.size(), "소는 탈것이 아니다");
    }

    @Test
    void cancelledVehicleCollisionDoesNotPushOrPickUp() {
        var level = new Lvl();
        boolean[] allow = {false};
        List<String> seen = new ArrayList<>();
        level.events = new GameEvents() {
            @Override public boolean vehicleEntityCollision(Entity v, Rider other) {
                seen.add(v.type().name() + " " + ((Entity) other).type().name());
                return allow[0];
            }
        };
        var cart = put(level, (Minecart) Entities.create(level, "minecraft:minecart"), 0.5, 0.5);
        var pig = put(level, new Pig(level, level.nextEntityId()), 1.2, 0.5);
        cart.push(pig);
        assertEquals(0.0, pig.vx());
        assertEquals(0.0, cart.vx());
        cart.setDeltaMovement(0.3, 0, 0);
        cart.tick();
        assertFalse(pig.isPassenger(), "취소하면 태우지 않는다");
        assertTrue(seen.contains("minecraft:minecart minecraft:pig"));
        allow[0] = true;
        cart.setDeltaMovement(0.3, 0, 0);
        cart.tick();
        assertTrue(pig.isPassenger());
        seen.clear();
        allow[0] = false;
        var boat = put(level, new Boat(level, level.nextEntityId()), 5.5, 5.5);
        var other = put(level, new Pig(level, level.nextEntityId()), 5.9, 5.5);
        boat.push(other);
        assertEquals(0.0, other.vx());
        assertEquals(List.of("minecraft:oak_boat minecraft:pig"), seen);
        allow[0] = true;
        boat.push(other);
        assertTrue(other.vx() > 0.0);
    }

    // ------------------------------------------------------------------ 화살 고르기

    /** 화살 쪽(태그 필요)은 RangedWeaponsTest#refusedArrowIsSkipped. */
    @Test
    void refusedRocketIsNotLoaded() {
        var p = EntityEventHooksTest.player();
        List<String> seen = new ArrayList<>();
        boolean[] allow = {false};
        var env = new PlayerVitalsTest.TestEnv();
        env.events = new GameEvents() {
            @Override public boolean playerReadyArrow(Player who, ItemStack bow, ItemStack arrow) {
                seen.add(org.domi.furnace.server.item.ItemTools.itemName(bow) + " " + org.domi.furnace.server.item.ItemTools.itemName(arrow));
                return allow[0];
            }
        };
        p.vitals().env(env);
        ItemStack crossbow = B.stack("minecraft:crossbow", 1), rocket = B.stack("minecraft:firework_rocket", 2);
        var actor = new org.domi.furnace.server.block.PlayerActor(p, crossbow, rocket, 0);
        assertTrue(RangedWeapons.projectile(p, actor, crossbow).stack().isEmpty());
        assertEquals(List.of("minecraft:crossbow minecraft:firework_rocket"), seen);
        allow[0] = true;
        assertSame(rocket, RangedWeapons.projectile(p, actor, crossbow).stack());
    }
}
