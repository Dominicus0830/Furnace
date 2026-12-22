// 폭발의 빠른 길(ExplosionGrid 비트판·공기 광선 세기·TNT 바로 밀기)이 바닐라 식을 칸마다 그대로 따르는 옛 길과 비트까지 같은가.
// 같은 씨앗으로 만든 두 레벨 중 하나는 readsChunkBlocks 를 꺼 옛 길로 가게 하고, 무작위 지형·엔티티·중심·세기로 폭발을 거듭하며 견준다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.PrimedTnt;
import org.domi.furnace.server.item.ItemContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ExplosionFastPathTest {
    private static final String[] BLOCKS = {"stone", "dirt", "obsidian", "glass", "water", "lava", "stone_slab", "oak_fence", "torch", "cobweb", "snow", "scaffolding", "tnt"};
    private static final String[] MOBS = {"tnt", "tnt", "tnt", "tnt", "cow", "zombie", "armor_stand", "item_frame", "ender_dragon", "tnt_minecart", "boat"};

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final class Level extends BlockPlacementTest.TestLevel {
        final RandomSource rnd;
        final boolean fast;

        Level(long seed, boolean fast) {
            rnd = RandomSource.create(seed);
            this.fast = fast;
        }

        @Override public RandomSource random() { return rnd; }
        @Override protected boolean readsChunkBlocks() { return fast; }

        /** 엔티티 자신의 난수는 운영처럼 예측 불가라 두 레벨이 같아지게 다시 심는다. 드롭의 첫 속도는 그 난수로 이미 정해졌으므로 0 으로. */
        @Override
        public boolean addFreshEntity(Entity e) {
            ((LegacyRandomSource) e.random()).setSeed(++added);
            if (e instanceof org.domi.furnace.server.entity.ItemEntity) e.setDeltaMovement(0, 0, 0);
            return super.addFreshEntity(e);
        }

        private int added;
    }

    /** 블록 density(0..1)로 채운 상자와 엔티티. */
    private static Level scene(long seed, boolean fast, double density, int baseY, int mobs) {
        Level level = new Level(seed, fast);
        Random r = new Random(seed);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) for (int y = baseY; y < baseY + 14; y++) {
            if (r.nextDouble() >= density || level.isOutsideBuildHeight(y)) continue;
            level.setBlock(new Pos(x, y, z), B.defaultState(B.id("minecraft:" + BLOCKS[r.nextInt(BLOCKS.length)])), 2 | 16);
        }
        for (int i = 0; i < mobs; i++) {
            Entity e = Entities.create(level, "minecraft:" + MOBS[r.nextInt(MOBS.length)]);
            if (e == null) continue;
            e.moveTo(r.nextDouble() * 24 - 12, baseY + r.nextDouble() * 14, r.nextDouble() * 24 - 12, r.nextInt(360), 0);
            level.addFreshEntity(e);
        }
        return level;
    }

    /** 넣은 순서대로(번호는 두 레벨이 같은 카운터를 써서 뺀다). */
    private static List<String> entities(Level level) {
        List<String> out = new ArrayList<>();
        for (Entity e : level.entities().tickSnapshot()) {
            out.add(e.getClass().getSimpleName() + " " + e.x() + " " + e.y() + " " + e.z() + " v " + e.vx() + " " + e.vy() + " " + e.vz()
                    + (e instanceof LivingEntity le ? " hp " + le.health() : "") + (e instanceof PrimedTnt t ? " fuse " + t.getFuse() : ""));
        }
        return out;
    }

    private static void compare(long seed, double density, int baseY, int mobs, int blasts) { compare(seed, density, baseY, mobs, blasts, 0); }

    /** rails > 0 이면 레일을 그만큼 흩고, 점화된 TNT 수레(레일과 그 아래 칸을 남긴다)를 원인으로 터뜨린다. */
    private static void compare(long seed, double density, int baseY, int mobs, int blasts, int rails) {
        Level fast = scene(seed, true, density, baseY, mobs), slow = scene(seed, false, density, baseY, mobs);
        Random r = new Random(~seed);
        for (int n = 0; n < rails; n++) {
            Pos p = new Pos(r.nextInt(25) - 12, baseY + r.nextInt(14), r.nextInt(25) - 12);
            int rail = B.defaultState(B.id(r.nextBoolean() ? "minecraft:rail" : "minecraft:powered_rail"));
            fast.setBlock(p, rail, 2 | 16);
            slow.setBlock(p, rail, 2 | 16);
        }
        Entity fastCause = rails > 0 ? primedCart(fast) : null, slowCause = rails > 0 ? primedCart(slow) : null;
        for (int n = 0; n < blasts; n++) {
            double x = r.nextDouble() * 20 - 10, y = baseY + r.nextDouble() * 16 - 1, z = r.nextDouble() * 20 - 10;
            if (r.nextInt(3) == 0) {   // 칸 경계·가운데에 딱 맞는 중심
                x = Math.floor(x) + r.nextInt(2) * 0.5;
                y = Math.floor(y) + 0.0612500011920929;
                z = Math.floor(z);
            }
            float radius = new float[] {4.0F, 4.0F, 4.0F, 3.0F, 6.0F, 8.0F, 1.0F, 0.0F, 0.5F, 9.0F, 11.5F, 12.0F, 12.5F}[r.nextInt(13)];
            var how = r.nextInt(4) == 0 ? Explosion.BlockInteraction.KEEP : Explosion.BlockInteraction.DESTROY;
            boolean look = r.nextInt(3) == 0;
            String at = "씨앗 " + seed + " 폭발 " + n + " 세기 " + radius + " (" + x + ", " + y + ", " + z + ") " + how;
            Explosion a = new Explosion(fast, fastCause, x, y, z, radius, false, how), b = new Explosion(slow, slowCause, x, y, z, radius, false, how);
            a.explode();
            b.explode();
            if (look) assertEquals(b.toBlow(), a.toBlow(), at + ": 부술 칸(섞기 전)");
            assertEquals(entities(slow), entities(fast), at + ": 엔티티");
            a.finalizeExplosion(true);
            b.finalizeExplosion(true);
            assertEquals(b.toBlow(), a.toBlow(), at + ": 부술 칸");
            assertEquals(slow.rnd.nextInt(), fast.rnd.nextInt(), at + ": 다음 난수");
        }
        assertEquals(entities(slow), entities(fast), "끝난 뒤 엔티티");
        for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) for (int y = Math.max(baseY - 12, -64); y < Math.min(baseY + 28, 320); y++) {
            Pos p = new Pos(x, y, z);
            if (slow.getBlockState(p) != fast.getBlockState(p)) fail("씨앗 " + seed + ": 블록이 다르다 " + p);
        }
    }

    private static Entity primedCart(Level level) {
        var cart = (org.domi.furnace.server.entity.MinecartTNT) Entities.create(level, "minecraft:tnt_minecart");
        cart.moveTo(0, 60, 0, 0, 0);
        cart.primeFuse();
        assertFalse(cart.plainBlockExplosion());
        return cart;
    }

    @Test
    void primedCartSparesRails() {
        for (int s = 0; s < 4; s++) {
            compare(600 + s, 0.0, 100, 30, 20, 1 + s * 30);   // 공기뿐인 곳의 레일 — 그 아래 공기 칸도 남긴다
            compare(700 + s, 0.004, 100, 30, 15, 40);
            compare(800 + s, s % 2 == 0 ? 0.15 : 0.8, 40, 20, 8, 400);
        }
        compare(900, 0.05, -64, 20, 15, 200);
        compare(901, 0.02, 308, 20, 15, 200);
    }

    @Test
    void openAir() {
        for (int s = 0; s < 6; s++) compare(100 + s, 0.0, 100, 60, 40);
    }

    @Test
    void sparseBlocks() {
        for (int s = 0; s < 8; s++) compare(200 + s, 0.004, 100, 60, 25);
    }

    @Test
    void rubbleAndSolid() {
        for (int s = 0; s < 8; s++) compare(300 + s, s % 2 == 0 ? 0.15 : 0.8, 40, 40, 15);
    }

    @Test
    void worldBottomAndTop() {
        for (int s = 0; s < 4; s++) {
            compare(400 + s, 0.1, -64, 30, 15);
            compare(500 + s, 0.02, 308, 30, 15);
        }
    }

    /** 중심이 칸 안 어디에 있어도 "안쪽 공은 반드시 들른다"는 지름길이 맞는가: 빈 하늘에서 중심만 바꿔 섞기 전 목록까지 견준다. */
    @Test
    void airCentersEverywhere() {
        Level fast = new Level(1, true), slow = new Level(1, false);
        Random r = new Random(5);
        for (int n = 0; n < 1500; n++) {
            double x = r.nextDouble() * 4 - 2, y = 150 + r.nextDouble() * 4, z = r.nextDouble() * 4 - 2;
            if (n % 3 == 0) x = Math.rint(x * 16) / 16;
            if (n % 5 == 0) z = Math.rint(z);
            if (n % 7 == 0) y = Math.nextDown(Math.rint(y));
            float radius = n % 11 == 0 ? 8.01F + n % 9 * 0.49F : 3.9F + (n % 5) * 0.5F;
            Explosion a = new Explosion(fast, null, x, y, z, radius, false, Explosion.BlockInteraction.DESTROY);
            Explosion b = new Explosion(slow, null, x, y, z, radius, false, Explosion.BlockInteraction.DESTROY);
            a.explode();
            b.explode();
            if (n % 2 == 0) assertEquals(b.toBlow(), a.toBlow(), "부술 칸 " + x + " " + y + " " + z);
            a.finalizeExplosion(true);
            b.finalizeExplosion(true);
            assertEquals(slow.rnd.nextInt(), fast.rnd.nextInt(), "다음 난수 " + x + " " + y + " " + z + " 세기 " + radius);
        }
    }
}
