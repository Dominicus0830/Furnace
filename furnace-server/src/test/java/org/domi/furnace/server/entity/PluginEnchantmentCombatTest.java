package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.internal.CustomEnchantment;
import org.domi.furnace.api.internal.CustomEnchantments;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 플러그인이 넣은 마법 부여의 전투 효과가 바닐라 EnchantmentHelper 와 같은 때·횟수로 불리는지. */
class PluginEnchantmentCombatTest {

    private static final String ID = "test:spark";

    /** 불린 것을 "이름:단계" 로 적는다. */
    private static final List<String> CALLS = new ArrayList<>();

    private static final int[] PROTECTION = {0};

    private static final GameEvents RECORDING = new GameEvents() {
        @Override
        public int enchantProtection(CustomEnchantment e, int level, String type, Rider causing, Rider direct) {
            CALLS.add("protection " + type + ":" + level);
            return PROTECTION[0];
        }

        @Override
        public void enchantPostHurt(CustomEnchantment e, int level, Targetable user, Targetable attacker) {
            CALLS.add("hurt " + (user instanceof Zombie ? "zombie" : "player") + ":" + level);
        }

        @Override
        public void enchantPostAttack(CustomEnchantment e, int level, Targetable user, Targetable target) {
            CALLS.add("attack " + (user instanceof Zombie ? "zombie" : "player") + ":" + level);
        }
    };

    private static final class Level extends BlockPlacementTest.TestLevel {
        @Override
        protected LevelServices services() {
            return new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public GameEvents gameEvents() { return RECORDING; }
            };
        }
    }

    private record Spark() implements CustomEnchantment {
        @Override public String id() { return ID; }
        @Override public int rarity() { return 0; }
        @Override public int minLevel() { return 1; }
        @Override public int maxLevel() { return 3; }
        @Override public int minCost(int level) { return 1; }
        @Override public int maxCost(int level) { return 100; }
        @Override public boolean treasure() { return false; }
        @Override public boolean curse() { return false; }
        @Override public boolean tradeable() { return false; }
        @Override public boolean discoverable() { return true; }
        @Override public boolean canEnchant(String item) { return true; }
        @Override public boolean isPrimaryItem(String item) { return true; }
        @Override public boolean compatibleWith(String other) { return true; }
        @Override public Text fullName(int level) { return Text.text("Spark"); }
        @Override public float damageBonus(int level, int mobType) { return mobType == MobType.UNDEAD.ordinal() ? level * 4.0F : 0.0F; }
    }

    @AfterEach
    void clear() {
        CustomEnchantments.clear();
        CALLS.clear();
        PROTECTION[0] = 0;
    }

    private static ItemStack item(String name, int level) {
        var s = new ItemStack(ItemContext.id("minecraft:item", name), 1, null);
        return level == 0 ? s : EnchantTools.update(s, m -> m.put(ID, level));
    }

    private static Player player(ItemStack held) {
        var p = new Player(1, UUID.randomUUID(), "P", new EmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        p.vitals().loadGameTypes(null, org.domi.furnace.server.world.GameMode.SURVIVAL, false);
        p.applyMove(1, -60, 0.5, -90, 0, true);
        p.applyMove(1, -60, 0.5, -90, 0, true);
        p.inventory().set(p.inventory().heldWindowSlot(), held);
        p.tickAttackStrength();
        p.attackStrengthTicker = 100;
        return p;
    }

    private static Zombie zombie(Level level) {
        var z = new Zombie(level, level.nextEntityId());
        z.moveTo(2.0, -60, 0.5, 0, 0);
        return z;
    }

    @Test
    void damageBonusKeepsVanillaValuesAndAddsPluginOnes() {
        var sword = EnchantTools.update(item("minecraft:iron_sword", 0), m -> {
            m.put("minecraft:smite", 2);
            m.put(ID, 3);
        });
        assertEquals(5.0F, Enchants.damageBonus(sword, MobType.UNDEAD), "등록이 없으면 바닐라만");
        CustomEnchantments.add(new Spark());
        assertEquals(17.0F, Enchants.damageBonus(sword, MobType.UNDEAD));
        assertEquals(0.0F, Enchants.damageBonus(sword, MobType.UNDEFINED));
    }

    @Test
    void meleeCallsHooksAsVanillaDoes() {
        CustomEnchantments.add(new Spark());
        var level = new Level();
        var z = zombie(level);
        z.setItemSlot(EquipmentSlot.CHEST, item("minecraft:iron_chestplate", 2));
        var a = player(item("minecraft:iron_sword", 3));
        float before = z.health();
        PlayerMelee.attack(world(level, a), a, z);
        // 플레이어가 때리면 doPostAttack 은 주 손을 두 번 본다(EnchantmentHelper.doPostDamageEffects)
        assertEquals(List.of("protection player_attack:2", "hurt zombie:2", "attack player:3", "attack player:3"), CALLS);
        assertTrue(before - z.health() > 12.0F, "추가 피해 12 가 들어가야 한다: " + (before - z.health()));
    }

    @Test
    void pluginProtectionReducesDamage() {
        CustomEnchantments.add(new Spark());
        var level = new Level();
        var z = zombie(level);
        var other = zombie(level);
        z.setItemSlot(EquipmentSlot.CHEST, item("minecraft:iron_chestplate", 2));
        other.setItemSlot(EquipmentSlot.CHEST, item("minecraft:iron_chestplate", 2));
        var a = player(item("minecraft:iron_sword", 0));
        float before = z.health();
        PlayerMelee.attack(world(level, a), a, other);
        float plain = before - other.health();
        PROTECTION[0] = 20;
        a.tickAttackStrength();
        a.attackStrengthTicker = 100;
        PlayerMelee.attack(world(level, a), a, z);
        assertEquals(plain * 0.2F, before - z.health(), 0.01F);
    }

    @Test
    void mobAttackCallsHooks() {
        CustomEnchantments.add(new Spark());
        var level = new Level();
        var z = zombie(level);
        z.setItemSlot(EquipmentSlot.MAINHAND, item("minecraft:iron_sword", 1));
        var v = player(ItemStack.EMPTY);
        v.inventory().set(6, item("minecraft:iron_chestplate", 2));
        for (int i = 0; i < 100; i++) v.vitals().tick(new PlayerVitals.Surroundings(true, false, false, false, null, false, -64));
        z.doHurtTarget(v);
        assertEquals(List.of("hurt player:2", "attack zombie:1"), CALLS);
    }

    @Test
    void nothingIsAskedWithoutRegisteredEnchantments() {
        var level = new Level();
        var z = zombie(level);
        z.setItemSlot(EquipmentSlot.CHEST, item("minecraft:iron_chestplate", 2));
        var a = player(item("minecraft:iron_sword", 3));
        PlayerMelee.attack(world(level, a), a, z);
        assertEquals(List.of(), CALLS);
    }

    private static PlayerMelee.World world(Level level, Player a) {
        return new PlayerMelee.World() {
            @Override public org.domi.furnace.server.block.ChunkLevel level() { return level; }
            @Override public Iterable<Player> players() { return List.of(a); }
        };
    }
}
