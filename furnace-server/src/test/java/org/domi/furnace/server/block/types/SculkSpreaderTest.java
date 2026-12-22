// 스컬크 촉매·퍼짐 시험: 전하 커서 한 번 갱신의 난수 호출 순서(방향 섞기 6 → 이웃 섞기 18)와 결과, 같은 시드 재현,
// 촉매의 entity_die 구독(경험치 → 커서, bloom 8틱), 커서 저장 왕복.
package org.domi.furnace.server.block.types;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.entity.BlockEntities;
import org.domi.furnace.server.block.entity.SculkCatalystBlockEntity;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SculkSpreaderTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    static class Lvl extends BlockPlacementTest.TestLevel {
        long time = 100;
        final LevelServices svc = new LevelServices.Delegating(LevelServices.DEFAULT) {
            @Override public long gameTime() { return time; }
        };
        @Override protected LevelServices services() { return svc; }

        void step() {
            time++;
            runScheduledTicks();
            tickBlockEntities(k -> true);
        }
    }

    /** 슈퍼플랫: 풀 블록 윗면이 y=-61, 그 위 -60 은 공기. */
    static final Pos AIR = new Pos(3, -60, 3), ROOT = new Pos(0, -60, 0);

    @Test
    void firstUpdatePlacesVeinThenSculkAndConsumesRandomInOrder() {
        Lvl l = new Lvl();
        long seed = 12345L;
        SculkSpreader sp = SculkSpreader.createLevelSpreader();
        sp.addCursors(AIR, 5);
        RandomSource r = RandomSource.create(seed);
        sp.updateCursors(l, ROOT, r, true);
        // 공기 칸(DEFAULT, facings 없음) → 같은 칸 맥(아래 면) → 맥 동작: 섞은 방향으로 아래 풀을 스컬크로, 전하 -1 → 이웃 섞기.
        assertTrue(B.is(l.getBlockState(AIR.below()), B.id("sculk")), "풀이 스컬크로");
        assertEquals(1, sp.getCursors().size());
        var c = sp.getCursors().get(0);
        assertEquals(4, c.getCharge());
        assertEquals(1, c.getUpdateDelay());
        // 난수 소비 대조: Direction.allShuffled(nextInt 6..2) 다음 Util.shuffledCopy(18칸, nextInt 18..2) 뿐이다.
        RandomSource ref = RandomSource.create(seed);
        for (int i = 6; i > 1; i--) ref.nextInt(i);
        for (int i = 18; i > 1; i--) ref.nextInt(i);
        assertEquals(ref.nextLong(), r.nextLong(), "난수 호출 순서가 같다");
        // 커서는 이웃의 SculkBehaviour 블록(맥·스컬크)으로 옮겨 갔다.
        Pos p = c.getPos();
        assertNotEquals(AIR, p);
        assertTrue(SculkBehaviour.isSculkBehaviour(l.getBlockState(p)), "옮긴 칸은 스컬크·맥");
        assertNotNull(c.getFacingData());
    }

    @Test
    void sameSeedReproducesSpreadAndChargeDecays() {
        String[] a = runSpread(777L), b = runSpread(777L);
        assertArrayEquals(a, b);
    }

    private static String[] runSpread(long seed) {
        Lvl l = new Lvl();
        SculkSpreader sp = SculkSpreader.createLevelSpreader();
        sp.addCursors(AIR, 30);
        RandomSource r = RandomSource.create(seed);
        int sculk = 0;
        for (int t = 0; t < 400 && !sp.getCursors().isEmpty(); t++) sp.updateCursors(l, ROOT, r, true);
        assertTrue(sp.getCursors().isEmpty(), "전하는 결국 다 쓴다");
        StringBuilder sb = new StringBuilder();
        for (int x = -8; x <= 14; x++)
            for (int z = -8; z <= 14; z++)
                for (int y = -62; y <= -58; y++) {
                    int s = l.getBlockState(new Pos(x, y, z));
                    if (B.is(s, B.id("sculk"))) sculk++;
                    if (!B.isAir(s) && y >= -61) sb.append(x).append(',').append(y).append(',').append(z).append('=').append(s).append(';');
                }
        assertTrue(sculk > 1, "여러 칸이 스컬크가 됐다: " + sculk);
        return new String[] {sb.toString(), Long.toString(r.nextLong())};
    }

    @Test
    void sculkBloomEventCanRechargeOrCancelNewCursors() {
        var answer = new int[] {-1};
        var l = new Lvl() {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() {
                return new org.domi.furnace.server.plugin.GameEvents() {
                    @Override public int sculkBloom(String d, Pos p, int charge) { return answer[0]; }
                };
            }
        };
        SculkSpreader sp = SculkSpreader.createLevelSpreader();
        sp.addCursors(l, AIR, 5);
        assertTrue(sp.getCursors().isEmpty(), "취소하면 덩어리가 안 생긴다");
        answer[0] = 7;
        sp.addCursors(l, AIR, 5);
        assertEquals(7, sp.getCursors().get(0).getCharge(), "처리기가 정한 전하");
    }

    @Test
    void addCursorsSplitsByMaxChargeAndCapsAt32() {
        SculkSpreader sp = SculkSpreader.createLevelSpreader();
        sp.addCursors(ROOT, 2500);
        assertEquals(3, sp.getCursors().size());
        assertEquals(1000, sp.getCursors().get(0).getCharge());
        assertEquals(500, sp.getCursors().get(2).getCharge());
        sp.addCursors(ROOT, 100_000);
        assertEquals(32, sp.getCursors().size());
    }

    @Test
    void catalystConsumesDeathExperienceAndBlooms() {
        Lvl l = new Lvl();
        l.setBlock(ROOT, B.defaultState(B.id("sculk_catalyst")), 3);
        var be = assertInstanceOf(SculkCatalystBlockEntity.class, l.getBlockEntity(ROOT));
        Cow cow = new Cow(l, l.nextEntityId());
        cow.moveTo(2.5, -60.0, 0.5, 0, 0);
        l.addFreshEntity(cow);
        cow.die(new Entity.Damage("minecraft:generic", false, false, false));
        assertTrue(cow.wasExperienceConsumed(), "촉매가 경험치를 가져갔다");
        var cursors = be.getSculkSpreader().getCursors();
        assertEquals(1, cursors.size());
        assertEquals(new Pos(2, -60, 0), cursors.get(0).getPos());
        int charge = cursors.get(0).getCharge();
        assertTrue(charge >= 1 && charge <= 3, "소 경험치 1..3: " + charge);
        var bloom = B.prop("bloom");
        assertTrue(bloom.is(l.getBlockState(ROOT)), "bloom 켜짐");
        for (int i = 0; i < 7; i++) l.step();
        assertTrue(bloom.is(l.getBlockState(ROOT)));
        l.step();
        assertFalse(bloom.is(l.getBlockState(ROOT)), "8틱 뒤 꺼짐");

        // 반경 8 밖은 듣지 않는다.
        Cow far = new Cow(l, l.nextEntityId());
        far.moveTo(9.5, -60.0, 0.5, 0, 0);
        l.addFreshEntity(far);
        far.die(new Entity.Damage("minecraft:generic", false, false, false));
        assertFalse(far.wasExperienceConsumed());
    }

    @Test
    void cursorsSaveRoundTrip() {
        Lvl l = new Lvl();
        l.setBlock(ROOT, B.defaultState(B.id("sculk_catalyst")), 3);
        var be = (SculkCatalystBlockEntity) l.getBlockEntity(ROOT);
        be.getSculkSpreader().addCursors(AIR, 7);
        be.getSculkSpreader().addCursors(new Pos(1, -60, 1), 1200);
        be.getSculkSpreader().updateCursors(l, ROOT, RandomSource.create(5L), true);
        var tag = be.saveWithFullMetadata();
        var copy = (SculkCatalystBlockEntity) BlockEntities.loadStatic(ROOT, l.getBlockState(ROOT), tag);
        assertNotNull(copy);
        var a = be.getSculkSpreader().getCursors();
        var b = copy.getSculkSpreader().getCursors();
        assertEquals(a.size(), b.size());
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i).getPos(), b.get(i).getPos());
            assertEquals(a.get(i).getCharge(), b.get(i).getCharge());
            assertEquals(a.get(i).getDecayDelay(), b.get(i).getDecayDelay());
            assertEquals(a.get(i).getUpdateDelay(), b.get(i).getUpdateDelay());
            assertEquals(a.get(i).getFacingData(), b.get(i).getFacingData());
        }
        assertTrue(a.size() >= 2, "7 + 1000 + 200 (합쳐질 수 있다)");
    }

    /** 사용자 버그 C3: 촉매 근처에서 몹이 죽은 뒤 블록 엔티티 틱만으로 스컬크가 땅으로 번진다(전하만큼). */
    @Test
    void mobDeathNearCatalystSpreadsSculkOverTicks() {
        Lvl l = new Lvl();
        l.setBlock(ROOT.below(), B.defaultState(B.id("sculk_catalyst")), 3);
        var be = (SculkCatalystBlockEntity) l.getBlockEntity(ROOT.below());
        org.domi.furnace.server.entity.Zombie z = new org.domi.furnace.server.entity.Zombie(l, l.nextEntityId());
        z.moveTo(3.5, -60.0, 0.5, 0, 0);
        l.addFreshEntity(z);
        z.die(new Entity.Damage("minecraft:generic", false, false, false));
        assertTrue(z.wasExperienceConsumed());
        int charge = be.getSculkSpreader().getCursors().stream().mapToInt(SculkSpreader.ChargeCursor::getCharge).sum();
        assertEquals(5, charge, "좀비 경험치 5");
        for (int t = 0; t < 600; t++) l.step();
        assertTrue(be.getSculkSpreader().getCursors().isEmpty(), "전하를 다 썼다");
        int sculk = 0;
        for (int x = -10; x <= 10; x++)
            for (int zz = -10; zz <= 10; zz++)
                for (int y = -64; y <= -58; y++) if (B.is(l.getBlockState(new Pos(x, y, zz)), B.id("sculk"))) sculk++;
        System.out.println("C3 sculk=" + sculk);
        assertTrue(sculk >= 3, "땅이 여러 칸 스컬크가 됐다: " + sculk);
    }

    /** 확인용(C3 후보 c): 실서버와 같은 블록 태그 경로에서 돌·심층암 바닥도 #sculk_replaceable 이라 스컬크로 바뀐다. */
    @Test
    void spreadsOverStoneAndDeepslate() {
        for (String floor : new String[] {"minecraft:stone", "minecraft:deepslate"}) {
            assertTrue(B.isTag(B.defaultState(B.id(floor)), "minecraft:sculk_replaceable"), floor);
            Lvl l = new Lvl();
            for (int x = -8; x <= 12; x++)
                for (int z = -8; z <= 12; z++) l.setBlock(new Pos(x, -61, z), B.defaultState(B.id(floor)), 2);
            SculkSpreader sp = SculkSpreader.createLevelSpreader();
            sp.addCursors(AIR, 10);
            RandomSource r = RandomSource.create(9L);
            for (int t = 0; t < 400 && !sp.getCursors().isEmpty(); t++) sp.updateCursors(l, ROOT, r, true);
            int sculk = 0;
            for (int x = -8; x <= 12; x++)
                for (int z = -8; z <= 12; z++) if (B.is(l.getBlockState(new Pos(x, -61, z)), B.id("sculk"))) sculk++;
            assertTrue(sculk >= 3, floor + " 위 스컬크 " + sculk);
        }
    }

    // ------------------------------------------------------------------ T8: 몹 종류별 경험치 → 퍼짐 개수, 풀 덮인 땅

    /** 촉매(ROOT 아래) 근처에서 mob 을 죽이고 600틱 돌린 뒤 {전하 합, 스컬크 수, 맥 수}. */
    private static int[] killNearCatalyst(Lvl l, org.domi.furnace.server.entity.LivingEntity mob, double x, double z) {
        l.setBlock(ROOT.below(), B.defaultState(B.id("sculk_catalyst")), 3);
        var be = (SculkCatalystBlockEntity) l.getBlockEntity(ROOT.below());
        mob.moveTo(x, -60.0, z, 0, 0);
        l.addFreshEntity(mob);
        mob.die(new Entity.Damage("minecraft:generic", false, false, false));
        int charge = be.getSculkSpreader().getCursors().stream().mapToInt(SculkSpreader.ChargeCursor::getCharge).sum();
        for (int t = 0; t < 600; t++) l.step();
        assertTrue(be.getSculkSpreader().getCursors().isEmpty(), "전하를 다 썼다");
        int sculk = 0, vein = 0;
        for (int xx = -12; xx <= 12; xx++)
            for (int zz = -12; zz <= 12; zz++)
                for (int y = -64; y <= -57; y++) {
                    int st = l.getBlockState(new Pos(xx, y, zz));
                    if (B.is(st, B.id("sculk"))) sculk++;
                    if (B.is(st, B.id("sculk_vein"))) vein++;
                }
        return new int[] {charge, sculk, vein};
    }

    /** 소(1~3)보다 좀비(5)·스켈레톤(5+활 1~3)이 더 많이 퍼진다. 스컬크 한 칸에 전하 1을 쓴다. */
    @Test
    void spreadCountFollowsExperience() {
        Lvl a = new Lvl();
        int[] cow = killNearCatalyst(a, new Cow(a, a.nextEntityId()), 3.5, 0.5);
        Lvl b = new Lvl();
        int[] zombie = killNearCatalyst(b, new org.domi.furnace.server.entity.Zombie(b, b.nextEntityId()), 3.5, 0.5);
        Lvl c = new Lvl();
        var sk = new org.domi.furnace.server.entity.Skeleton(c, c.nextEntityId());
        sk.setItemSlot(org.domi.furnace.server.entity.EquipmentSlot.MAINHAND, new org.domi.furnace.server.entity.ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "bow"), 1));
        int[] skeleton = killNearCatalyst(c, sk, 3.5, 0.5);
        System.out.println("T8 cow=" + java.util.Arrays.toString(cow) + " zombie=" + java.util.Arrays.toString(zombie)
                + " skeleton=" + java.util.Arrays.toString(skeleton));
        assertTrue(cow[0] >= 1 && cow[0] <= 3, "소 전하 1~3");
        assertEquals(5, zombie[0], "좀비 전하 5");
        assertTrue(skeleton[0] >= 6 && skeleton[0] <= 8, "스켈레톤 5 + 활 1~3");
        assertTrue(cow[1] >= 1 && cow[1] <= cow[0], "소: 스컬크 1칸 이상, 전하 이하");
        assertTrue(zombie[1] > cow[1] && zombie[1] <= 5, "좀비가 더 많이");
        assertTrue(skeleton[1] >= zombie[1] && skeleton[1] <= skeleton[0], "스켈레톤 전하 이하");
    }

    /** 바닐라 LivingEntity.shouldDropExperience = !isBaby: 아기 소는 전하를 주지 않는다(bloom·경험치 흡수는 한다). */
    @Test
    void babyAnimalGivesNoCharge() {
        Lvl l = new Lvl();
        Cow cow = new Cow(l, l.nextEntityId());
        cow.setBaby(true);
        int[] r = killNearCatalyst(l, cow, 3.5, 0.5);
        assertEquals(0, r[0]);
        assertEquals(0, r[1]);
        assertTrue(cow.wasExperienceConsumed());
    }

    /** 풀(short_grass)이 덮인 땅: 바닐라 SculkVeinSpreaderConfig 는 canBeReplaced 블록 자리에도 맥을 놓으므로 퍼진다. */
    @Test
    void spreadsUnderShortGrass() {
        Lvl l = new Lvl();
        for (int x = -12; x <= 12; x++)
            for (int z = -12; z <= 12; z++) l.setBlock(new Pos(x, -60, z), B.defaultState(B.id("short_grass")), 2);
        int[] r = killNearCatalyst(l, new org.domi.furnace.server.entity.Zombie(l, l.nextEntityId()), 3.5, 0.5);
        System.out.println("T8 grass zombie=" + java.util.Arrays.toString(r));
        assertTrue(r[1] >= 1, "풀 아래 땅도 스컬크로: " + r[1]);
    }
}
