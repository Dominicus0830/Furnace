package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.behavior.CelebrateVillagersSurvivedRaid;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 이식 장부를 1.20.1 바닐라와 견주며 찾은 차이: 폭죽·머무는 물약·낚시찌·셜커 탄환·비·잠자리. */
class EntityReview1201Test {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final class Level extends BlockPlacementTest.TestLevel {
        Player player;
        boolean raining;
        final List<String> particles = new ArrayList<>();

        @Override
        protected LevelServices services() {
            return new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public void forEachPlayer(Consumer<Player> c) { if (player != null) c.accept(player); }
                @Override public boolean isRaining() { return raining; }
                @Override public String biomeAt(int x, int y, int z) { return "minecraft:plains"; }
            };
        }

        @Override
        public int sendParticles(ParticleOptions p, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
            particles.add(((ParticleOptions.Simple) p).type() + " " + count);
            return super.sendParticles(p, x, y, z, count, dx, dy, dz, speed);
        }
    }

    private static Player player(Level level, double x, GameMode mode) {
        var p = new Player(7, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, mode, false);
        p.applyMove(x, -60, 0.5, 90, 0, true);
        for (int i = 0; i < 100; i++) p.vitals().tick(new PlayerVitals.Surroundings(true, false, false, false, null, false, -64));
        level.player = p;
        return p;
    }

    /** dealExplosionDamage: 5 칸 안 플레이어도 맞는다 — (5 + 폭발 수 × 2) × √((5 − 거리) / 5). */
    @Test
    void fireworkBlastHurtsNearbyPlayers() {
        var level = new Level();
        var p = player(level, 3.5, GameMode.SURVIVAL);
        var rocket = new FireworkRocketEntity(level, level.nextEntityId(), 0.5, -60, 0.5, CelebrateVillagersSurvivedRaid.getFirework(DyeColor.RED, 0));
        rocket.setLifetime(0);
        rocket.setShotAtAngle(true);
        rocket.setDeltaMovement(0, 0, 0);
        level.addFreshEntity(rocket);
        rocket.tick();
        assertTrue(rocket.isRemoved());
        p.drainOwnerTasks();
        assertEquals(20.0F - 7.0F * (float) Math.sqrt((5.0 - 3.0F) / 5.0), p.vitals().health(), 1.0E-5F);
    }

    /** 폭죽은 맞지 않아도 틱마다 hasImpulse 를 켜 매 틱 자리를 보낸다. */
    @Test
    void fireworkSyncsEveryTick() {
        var level = new Level();
        var rocket = new FireworkRocketEntity(level, level.nextEntityId(), 0.5, -50, 0.5, CelebrateVillagersSurvivedRaid.getFirework(DyeColor.RED, 3));
        level.addFreshEntity(rocket);
        rocket.hasImpulse = false;
        rocket.tick();
        assertTrue(rocket.hasImpulse);
    }

    @Test
    void playersLingeringPotionCloudHasAnOwner() {
        var level = new Level();
        var p = player(level, 3.5, GameMode.SURVIVAL);
        var tag = new NbtCompound();
        tag.putString("id", "minecraft:lingering_potion");
        tag.putByte("Count", (byte) 1);
        var extra = new NbtCompound();
        extra.putString("Potion", "minecraft:poison");
        tag.putCompound("tag", extra);
        var potion = new ThrownPotion(level, level.nextEntityId());
        potion.setItem(ItemStackNbt.read(tag));
        potion.setOwner(p);
        potion.setPos(0.5, -59, 0.5);
        potion.setDeltaMovement(0, -2, 0);
        level.addFreshEntity(potion);
        potion.tick();
        var clouds = level.getEntitiesOfType(AreaEffectCloud.class, potion.boundingBox().inflate(4.0), null);
        assertEquals(1, clouds.size());
        assertSame(p, ((AreaEffectCloud) clouds.get(0)).getOwner());
    }

    @Test
    void shulkerBulletShowsItsParticles() {
        var level = new Level();
        var bullet = new ShulkerBullet(level, level.nextEntityId());
        bullet.setPos(0.5, -58, 0.5);
        level.addFreshEntity(bullet);
        assertTrue(bullet.hurt(new Entity.Damage("generic", false, false, false), 1.0F));
        assertEquals(List.of("minecraft:crit 15"), level.particles);
        assertTrue(bullet.isRemoved());
    }

    /** LivingEntity.baseTick: 움직이지 않는(NoAI) 몹도 비를 맞으면 불이 꺼진다. */
    @Test
    void rainPutsOutStillMobs() {
        for (boolean raining : new boolean[] {false, true}) {
            var level = new Level();
            level.raining = raining;
            var cow = new Cow(level, level.nextEntityId());
            cow.setNoAi(true);
            cow.moveTo(0.5, -50, 0.5, 0, 0);
            level.addFreshEntity(cow);
            cow.setRemainingFireTicks(100);
            cow.tick();
            assertEquals(!raining, cow.remainingFireTicks() > 0);
        }
    }

    /** 자는 채로 저장된 주민은 첫 틱에 침대 자리로 맞춰진다(setPosToBed). */
    @Test
    void sleepersStartOnTheirBed() {
        var level = new Level();
        var v = new Villager(level, level.nextEntityId());
        v.moveTo(2.3, -59.2, 2.9, 0, 0);
        v.setSleepingPos(new Pos(2, -60, 2));
        v.setNoAi(true);
        v.tick();
        assertEquals(2.5, v.x(), 0.0);
        assertEquals(2.5, v.z(), 0.0);
    }

    // ------------------------------------------------------------------ 탈것·걸이·표시·떨어지는 블록

    private static NbtCompound compound(Object... kv) {
        var c = new NbtCompound();
        for (int k = 0; k < kv.length; k += 2) c.put((String) kv[k], kv[k + 1]);
        return c;
    }

    /** Boat.tick 이 고르는 것도 EntitySelector.pushableBy — 밀지 않는 팀이면 배가 태우지도 밀지도 않는다. */
    @Test
    void boatSkipsMobsWhoseTeamForbidsPushing() {
        for (boolean never : new boolean[] {false, true}) {
            var board = new org.domi.furnace.server.scores.Scoreboard();
            var level = new BlockPlacementTest.TestLevel() {
                @Override public org.domi.furnace.server.scores.Scoreboard scoreboard() { return board; }
            };
            var boat = new Boat(level, level.nextEntityId());
            boat.setPos(0.5, -60, 0.5);
            var pig = new Pig(level, level.nextEntityId());
            pig.setPos(1.6, -60, 0.5);
            var team = board.addPlayerTeam("t");
            if (never) team.collisionRule(org.domi.furnace.server.scores.PlayerTeam.CollisionRule.NEVER);
            board.addPlayerToTeam(pig.uuid().toString(), team);
            level.addFreshEntity(boat);
            level.addFreshEntity(pig);
            boat.tick();
            assertEquals(never, pig.vehicle() == null && pig.vx() == 0.0);
        }
    }

    /** FallingBlockEntity.causeFallDamage: 살아 있는 것만 맞고(아이템은 안 깨진다) 떨어진 블록 쪽에서 밀린다. */
    @Test
    void fallingAnvilHurtsOnlyLivingEntities() {
        var level = new Level();
        var anvil = new FallingBlockEntity(level, level.nextEntityId());
        anvil.load(compound("BlockState", compound("Name", "minecraft:anvil"), "HurtEntities", (byte) 1, "FallHurtAmount", 2.0F, "FallHurtMax", 40));
        anvil.setPos(0.5, -60, 0.5);
        var item = new ItemEntity(level, level.nextEntityId(), 0.5, -60, 0.5, new ItemStack(ItemContext.id("minecraft:item", "minecraft:stone"), 1));
        var cow = new Cow(level, level.nextEntityId());
        cow.setPos(0.9, -60, 0.5);
        level.addFreshEntity(anvil);
        level.addFreshEntity(item);
        level.addFreshEntity(cow);
        anvil.causeFallDamage(3.0F, 1.0F, Entity.Damage.FALL);
        assertFalse(item.isRemoved());
        assertEquals(6.0F, cow.health());
        assertTrue(cow.vx() > 0.0);
    }

    /** Paper filter-bad-tile-entity-nbt-from-falling-blocks: 떨어지는 명령 블록은 명령을 싣지 못한다. */
    @Test
    void fallingCommandBlockLosesItsData() {
        var level = new Level();
        for (String block : new String[] {"minecraft:command_block", "minecraft:chest"}) {
            var e = new FallingBlockEntity(level, level.nextEntityId());
            e.load(compound("BlockState", compound("Name", block), "TileEntityData", compound("Command", "op me")));
            assertEquals(block.endsWith("chest"), e.blockData() != null);
        }
    }

    /** Display: 밝기는 두 값이 다 있고 0~15 일 때만, 점수·선택자 글은 값으로 풀어 담는다. */
    @Test
    void displayReadsLikeVanilla() {
        var level = new BlockPlacementTest.TestLevel() {
            @Override
            protected LevelServices services() {
                return new LevelServices.Delegating(LevelServices.DEFAULT) {
                    @Override public void resolveEntityText(Entity e, org.domi.furnace.api.text.Text text, Consumer<org.domi.furnace.api.text.Text> apply) {
                        apply.accept(org.domi.furnace.api.text.Text.text("resolved"));
                    }
                };
            }
        };
        var d = new Display.TextDisplay(level, level.nextEntityId());
        d.load(compound("brightness", compound("block", 3, "sky", 5)));
        assertEquals(3 << 4 | 5 << 20, d.displayBrightness());
        d.load(compound("brightness", compound("block", 7)));
        assertEquals(3 << 4 | 5 << 20, d.displayBrightness());
        d.load(compound("text", "{\"text\":\"plain\"}"));
        assertEquals("plain", d.text().getString());
        d.load(compound("text", "{\"text\":\"\",\"extra\":[{\"selector\":\"@s\"}]}"));
        assertEquals("resolved", d.text().getString());
    }

    /** ItemFrame: 공기를 적은 Item 은 액자를 비우고, 빈 태그는 그대로 둔다. */
    @Test
    void itemFrameIsEmptiedByAnAirItem() {
        var level = new Level();
        var frame = new ItemFrame(level, level.nextEntityId(), new Pos(0, -60, 0), org.domi.furnace.server.block.Dir.NORTH, false);
        frame.setItem(new ItemStack(ItemContext.id("minecraft:item", "minecraft:stone"), 1));
        var tag = compound("TileX", 0, "TileY", -60, "TileZ", 0, "Facing", (byte) 2);
        frame.additionalSaveData(tag);
        assertFalse(frame.getItem().isEmpty());
        tag.put("Item", compound("id", "minecraft:air", "Count", (byte) 1));
        frame.additionalSaveData(tag);
        assertTrue(frame.getItem().isEmpty());
        tag.put("TileX", 40);
        frame.additionalSaveData(tag);
        assertEquals(new Pos(0, -60, 0), frame.attachedPos());
    }

    /** ArmorStand.readPose: 실수 목록만 받고, 없거나 다른 종류면 기본 자세. */
    @Test
    void armorStandPoseTakesOnlyFloatLists() {
        var level = new Level();
        var stand = new ArmorStand(level, level.nextEntityId());
        var floats = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_FLOAT);
        floats.add(370.0F);
        var ints = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_INT);
        for (int k = 0; k < 3; k++) ints.add(20);
        stand.additionalSaveData(compound("Pose", compound("Head", floats, "LeftArm", ints)));
        assertArrayEquals(new float[] {10, 0, 0}, stand.pose(0));
        assertArrayEquals(new float[] {-10, 0, -10}, stand.pose(2));
        stand.additionalSaveData(new NbtCompound());
        assertArrayEquals(new float[] {0, 0, 0}, stand.pose(0));
    }

    /** load: 각도는 360 으로 나눈 나머지만 남기고, 맞은 시각은 저장된 대로 되살린다. */
    @Test
    void loadedRotationWrapsAndHurtTimestampSurvives() {
        var level = new Level();
        var cow = new Cow(level, level.nextEntityId());
        cow.moveTo(0.5, -60, 0.5, 0, 0);
        var tag = cow.saveWithoutId(new NbtCompound());
        var rot = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_FLOAT);
        rot.add(400.0F);
        rot.add(0.0F);
        tag.put("Rotation", rot);
        tag.putInt("HurtByTimestamp", 42);
        var again = new Cow(level, level.nextEntityId());
        again.load(tag);
        assertEquals(40.0F, again.yRot());
        assertEquals(42, again.saveWithoutId(new NbtCompound()).getIntOr0("HurtByTimestamp"));
    }

    /** Paper thunderHit: 불에 타지 않는 것은 번개에 불만 붙고 다치지 않는다. */
    @Test
    void lightningSparesFireImmuneEntities() {
        var level = new Level();
        var bolt = new LightningBolt(level, level.nextEntityId());
        var blaze = new Blaze(level, level.nextEntityId());
        var cow = new Cow(level, level.nextEntityId());
        for (var e : new Mob[] {blaze, cow}) {
            e.setPos(0.5, -60, 0.5);
            level.addFreshEntity(e);
            e.thunderHit(level, bolt);
        }
        assertEquals(20.0F, blaze.health());
        assertEquals(5.0F, cow.health());
    }

    /** updateFluidOnEyes: 물에 뜬 배 안쪽 높이의 눈은 젖지 않는다. */
    @Test
    void eyesInsideAFloatingBoatStayDry() {
        for (boolean boarded : new boolean[] {false, true}) {
            var level = new Level();
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setBlock(new Pos(x, -60, z), org.domi.furnace.server.block.B.defaultState("minecraft:water"), 2);
            var boat = new Boat(level, level.nextEntityId());
            boat.setPos(0.5, -59.6, 0.5);
            level.addFreshEntity(boat);
            var fish = new Silverfish(level, level.nextEntityId());   // 눈높이 0.13
            fish.setNoAi(true);
            fish.setPos(0.5, -59.4, 0.5);
            level.addFreshEntity(fish);
            if (boarded) assertTrue(fish.startRiding(boat, true));
            boat.tick();
            if (!boarded) {
                fish.setPos(0.5, -59.6, 0.5);
                fish.tick();
            }
            assertEquals(!boarded, fish.isEyeInWater(), "탔는가 " + boarded + " 눈 " + fish.eyeY());
        }
    }

    /** 서버 travel 의 move 가 땅 여부를 다시 정한다: 바닥에 붙은 채 공중이라고 알린 플레이어도 다음 틱에는 땅에 있다(치명타 판정). */
    @Test
    void serverTravelDecidesOnGround() {
        var level = new Level();
        var p = player(level, 0.5, GameMode.SURVIVAL);
        p.applyMove(0.5, -60, 0.5, 0, 0, false);
        p.motion().tick(level);
        p.motion().tick(level);   // 첫 틱은 속도 0 이라 제자리, 중력은 다음 틱에 바닥과 부딪힌다
        assertTrue(p.onGround());
    }
}
