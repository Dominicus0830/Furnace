// 이식 장부의 몹 줄을 1.20.1 바이트코드와 한 줄씩 견주며 찾은 차이들: 자리 배치, 말 상자, 저장 읽기, 거래, 상인 소리, 먹이.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.spawn.SpawnPlacements;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.item.TagItems;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.players.MobOwners;
import org.domi.furnace.server.trade.ItemCost;
import org.domi.furnace.server.trade.VillagerTrades;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MobBodies1201Test {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 소리를 적어 두는 레벨. */
    static final class Level extends BlockPlacementTest.TestLevel {
        final List<String> sounds = new ArrayList<>();

        @Override
        public void playSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch) {
            sounds.add(sound);
            super.playSound(except, x, y, z, sound, source, volume, pitch);
        }
    }

    private Level level;

    @BeforeEach
    void setUp() { level = new Level(); }

    private static ItemStack item(String name, int count) { return EntityInventoryMenuTest.item(name, count); }

    private static NbtCompound nbt(String snbt) { return TagItems.nbt(snbt); }

    private static Player player(boolean creative) {
        var p = new Player(990, UUID.randomUUID(), "ledger", new ConcurrentEmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, creative ? GameMode.CREATIVE : GameMode.SURVIVAL, false);
        p.applyMove(1.5, -60, 0.5, 0, 0, true);
        return p;
    }

    // ------------------------------------------------------------------ 자리

    @Test
    void raidAndTraderAskForGroundThemselves() {
        assertEquals(SpawnPlacements.Type.NO_RESTRICTIONS, SpawnPlacements.typeOf("minecraft:ravager"));
        assertEquals(SpawnPlacements.Type.NO_RESTRICTIONS, SpawnPlacements.typeOf("minecraft:wandering_trader"));
        Pos air = new Pos(0, 0, 0), ground = new Pos(0, -60, 0);
        for (String t : new String[] {"minecraft:ravager", "minecraft:wandering_trader"}) {
            assertTrue(SpawnPlacements.isSpawnPositionOk(t, level, air), "등록된 배치는 아무 데나");
            assertFalse(SpawnPlacements.isSpawnPositionOk(SpawnPlacements.Type.ON_GROUND, t, level, air), "습격·상인 스포너는 바닥을 본다");
            assertTrue(SpawnPlacements.isSpawnPositionOk(SpawnPlacements.Type.ON_GROUND, t, level, ground));
        }
    }

    // ------------------------------------------------------------------ 말

    @Test
    void saddleFromHandLosesItsTag() {
        var h = new Horse(level, level.nextEntityId());
        h.equipSaddle();
        ItemStack s = h.inventoryContainer().get(0);
        assertEquals("minecraft:saddle", ItemTools.itemName(s));
        assertFalse(s.tag().present());
    }

    @Test
    void weakLlamaStillHasSeventeenSlots() {
        var l = new Llama(level, level.nextEntityId());
        l.load(nbt("{ChestedHorse:1b,Strength:1,Items:[{Slot:16b,id:\"minecraft:stone\",Count:3b}]}"));
        assertEquals(17, l.getInventorySize());
        assertEquals(1, l.inventoryColumns(), "창에는 힘만큼만");
        assertEquals(3, l.inventoryContainer().get(16).count(), "안 보이는 칸의 물건도 남는다");
    }

    // ------------------------------------------------------------------ 저장 읽기

    @Test
    void pillagerInventoryMergesOnLoad() {
        var p = new Pillager(level, level.nextEntityId());
        p.load(nbt("{Inventory:[{id:\"minecraft:arrow\",Count:10b},{id:\"minecraft:arrow\",Count:20b},{id:\"minecraft:stick\",Count:1b}]}"));
        assertEquals(30, p.inventoryItem(0).count());
        assertEquals(1, p.inventoryItem(1).count());
        assertTrue(p.inventoryItem(2).isEmpty());
    }

    @Test
    void emptyOffersStayEmpty() {
        var v = new Villager(level, level.nextEntityId());
        v.load(nbt("{VillagerData:{type:\"minecraft:plains\",profession:\"minecraft:farmer\",level:1},Offers:{}}"));
        assertTrue(v.offers().isEmpty(), "Offers 가 있으면 비어 있어도 다시 뽑지 않는다");
        var t = new WanderingTrader(level, level.nextEntityId());
        t.load(nbt("{Offers:{}}"));
        assertTrue(t.offers().isEmpty());
        var z = new ZombieVillager(level, level.nextEntityId());
        z.load(nbt("{Offers:{}}"));
        assertTrue(z.saveWithoutId(new NbtCompound()).contains("Offers"));
    }

    @Test
    void offersSurviveLoadWithoutOffersTag() {
        var v = new Villager(level, level.nextEntityId());
        v.setVillagerData("plains", "farmer", 1);
        int n = v.offers().size();
        assertTrue(n > 0);
        var first = v.offers().get(0);
        v.load(nbt("{VillagerData:{type:\"minecraft:plains\",profession:\"minecraft:farmer\",level:1}}"));
        assertSame(first, v.offers().get(0), "직업이 그대로면 거래도 그대로");
    }

    @Test
    void ownerWrittenAsText() {
        UUID id = UUID.randomUUID();
        var w = new Wolf(level, level.nextEntityId());
        w.load(nbt("{Owner:\"" + id + "\"}"));
        assertEquals(id, w.getOwnerUUID());
        assertTrue(w.isTame());
        var bad = new Wolf(level, level.nextEntityId());
        bad.load(nbt("{Owner:\"not-a-uuid-but-longer-than-16\"}"));
        assertNull(bad.getOwnerUUID());
        assertFalse(bad.isTame());

        UUID known = UUID.randomUUID();
        java.util.function.Function<String, java.util.Optional<GameProfile>> lookup =
                n -> n.equals("Alex") ? java.util.Optional.of(new GameProfile(known, "Alex")) : java.util.Optional.empty();
        MobOwners.install(lookup);
        try {
            var h = new Horse(level, level.nextEntityId());
            h.load(nbt("{Owner:\"Alex\",Tame:1b}"));
            assertEquals(known, h.getOwnerUUID());
            assertNull(MobOwners.convert("Nobody"));
        } finally {
            MobOwners.uninstall(lookup);
        }
        assertEquals(GameProfile.offlineUuid("Nobody"), MobOwners.convert("Nobody"));
    }

    // ------------------------------------------------------------------ 거래

    @Test
    void horseArmorTradeIsNotDyed() {
        var listing = VillagerTrades.TRADES.get("leatherworker")[3][1];
        var r = RandomSource.create(5);
        var offer = listing.getOffer(new VillagerTrades.TradeContext("plains", null), r);
        assertEquals("minecraft:leather_horse_armor", ItemTools.itemName(offer.result()));
        assertFalse(offer.result().tag().present(), "말 갑옷은 물들이지 않는다");
        assertEquals(RandomSource.create(5).nextInt(1000), r.nextInt(1000), "난수도 쓰지 않는다");
    }

    @Test
    void damageableCostTreatsMissingDamageAsZero() {
        var cost = new ItemCost(TagItems.with(item("iron_sword", 1), "{Damage:0}"));
        assertTrue(cost.test(item("iron_sword", 1)));
        assertFalse(cost.test(TagItems.with(item("iron_sword", 1), "{Damage:3}")));
    }

    @Test
    void traderSoundsAreSpacedOut() {
        var t = new WanderingTrader(level, level.nextEntityId());
        t.moveTo(0.5, -60, 0.5, 0, 0);
        for (int i = 0; i < 5; i++) t.notifyTradeUpdated(item("stone", 1));
        assertEquals(List.of("entity.wandering_trader.yes"), level.sounds, "20틱이 지나야 다시 난다");
        assertEquals("entity.wandering_trader.drink_milk", t.getDrinkingSound(item("milk_bucket", 1)));
        assertEquals("entity.wandering_trader.drink_potion", t.getDrinkingSound(item("potion", 1)));
    }

    // ------------------------------------------------------------------ 몹 하나씩

    @Test
    void lovingAnimalSendsHeartsOnlyOnce() {
        var events = new ArrayList<Byte>();
        var c = new Cow(level, level.nextEntityId()) {
            @Override public void broadcastEntityEvent(byte e) { events.add(e); }
        };
        c.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(c);
        c.setInLove(null);
        for (int i = 0; i < 60; i++) c.tick();
        assertEquals(1, events.stream().filter(e -> e == 18).count());
    }

    @Test
    void piglinRewardAndCursedGear() {
        var p = new Piglin(level, level.nextEntityId());
        int adult = p.getExperienceReward();
        p.setItemSlot(EquipmentSlot.HEAD, item("golden_helmet", 1));
        p.setBaby(true);
        assertEquals(adult, p.getExperienceReward(), "새끼도 장비도 경험치를 늘리지 않는다");
        ItemStack cursed = TagItems.with(item("iron_helmet", 1), "{Enchantments:[{id:\"minecraft:binding_curse\",lvl:1s}]}");
        assertTrue(p.canReplaceCurrentItem(item("golden_helmet", 1), item("iron_helmet", 1)));
        assertFalse(p.canReplaceCurrentItem(item("golden_helmet", 1), cursed));
    }

    @Test
    void patrolLeaderIsPatrolling() {
        var p = new Pillager(level, level.nextEntityId());
        assertFalse(p.isPatrolling());
        p.setPatrolLeader(true);
        assertTrue(p.isPatrolling());
    }

    @Test
    void wardenTargetsDirectAttackerEvenIfCreative() {
        var w = new Warden(level, level.nextEntityId());
        w.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(w);
        var p = player(true);
        w.hurtBy(Entity.Damage.playerAttack(p), 1.0F, p);
        assertSame(p, w.getBrain().getMemory(org.domi.furnace.server.entity.ai.brain.MemoryModuleType.ATTACK_TARGET).orElse(null));
    }

    @Test
    void axolotlFeedingSwapsBucketEvenInCreative() {
        var a = new Axolotl(level, level.nextEntityId());
        var p = player(true);
        ItemStack fish = item("tropical_fish_bucket", 1);
        p.inventory().set(p.inventory().heldWindowSlot(), fish);
        a.usePlayerItem(p, 0, fish);
        assertEquals("minecraft:water_bucket", ItemTools.itemName(p.inventory().get(p.inventory().heldWindowSlot())));
    }
}
