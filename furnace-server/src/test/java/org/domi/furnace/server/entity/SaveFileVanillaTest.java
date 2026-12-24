// 저장 파일을 바닐라 1.21.1 모양에 맞춘 것: 쓴 속성만 저장, Brain, 플레이어의 Motion·SleepTimer·PortalCooldown, 화살·TNT 칸, -0.0.
// 예전 Furnace 가 저장한 것(속성 전부, Brain·Motion 없음)도 그대로 열리고 값이 사라지지 않는다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SaveFileVanillaTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    private static Player player() {
        var p = new Player(5, UUID.randomUUID(), "A", new EmbeddedChannel());
        p.vitals().env(new PlayerVitalsTest.TestEnv());
        return p;
    }

    private static NbtCompound saved(Player p) {
        return PlayerData.detachedNbt(p, p.inventory().snapshot(), p.enderChest().snapshot(), 0);
    }

    private static Set<String> ids(NbtCompound root) {
        Set<String> out = new LinkedHashSet<>();
        var list = (NbtList) root.tags().get("attributes");
        for (int i = 0; i < list.size(); i++) out.add((String) ((NbtCompound) list.get(i)).tags().get("id"));
        return out;
    }

    private static NbtCompound entry(NbtCompound root, Attribute a) {
        var list = (NbtList) root.tags().get("attributes");
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) instanceof NbtCompound t && a.name().equals(t.tags().get("id"))) return t;
        }
        return null;
    }

    private static NbtCompound attribute(Attribute a, double base) {
        NbtCompound t = new NbtCompound();
        t.putString("id", a.name());
        t.put("base", base);
        return t;
    }

    private static void assertEmptyBrain(NbtCompound root) {
        var brain = (NbtCompound) root.tags().get("Brain");
        assertNotNull(brain, "Brain");
        assertTrue(((NbtCompound) brain.tags().get("memories")).tags().isEmpty());
    }

    @Test
    void newPlayerSavesOnlyTouchedAttributesButPluginsSeeAll() {
        var p = player();
        p.syncAttributes();
        NbtCompound root = saved(p);
        assertEquals(Set.of(Attribute.MOVEMENT_SPEED.name(), Attribute.BLOCK_INTERACTION_RANGE.name(), Attribute.ENTITY_INTERACTION_RANGE.name()), ids(root));
        assertEquals(28, p.attributes().snapshot().size(), "플러그인이 보는 속성은 그대로 전부");
        assertEquals(20.0, p.attributes().value(Attribute.MAX_HEALTH));
        assertEmptyBrain(root);
        assertEquals(0, root.getIntOr0("PortalCooldown"));
        assertEquals((short) 0, root.tags().get("SleepTimer"));
        assertEquals(3, ((NbtList) root.tags().get("Motion")).size());
        assertFalse(root.tags().containsKey("previousPlayerGameType"));
    }

    @Test
    void oldFurnacePlayerFileKeepsEveryValue() {
        // 예전 Furnace: 속성 전부, previousPlayerGameType 0, Brain·Motion·SleepTimer·PortalCooldown 없음
        var template = player();
        NbtList all = new NbtList(NbtIo.TAG_COMPOUND);
        for (var a : template.attributes().all()) all.add(attribute(a.attribute(), a.baseValue()));
        NbtCompound old = new NbtCompound();
        old.putList("attributes", all);
        var maxHealth = entry(old, Attribute.MAX_HEALTH);
        maxHealth.put("base", 30.0);
        var mod = new NbtCompound();
        mod.putString("id", "test:cmd");
        mod.put("amount", 2.5);
        mod.putString("operation", "add_value");
        var mods = new NbtList(NbtIo.TAG_COMPOUND);
        mods.add(mod);
        entry(old, Attribute.ATTACK_DAMAGE).putList("modifiers", mods);
        old.putInt("playerGameType", 0);
        old.putInt("previousPlayerGameType", 0);
        old.putFloat("Health", 27.0F);
        old.putByte("OnGround", (byte) 1);

        var p = player();
        p.loadAttributes(old);
        p.vitals().load(old);
        p.vitals().loadGameTypes(old, GameMode.SURVIVAL, false);
        p.loadMotion(old);
        p.loadSleepTimer(old);
        for (int round = 0; round < 2; round++) {   // 첫 동기 전과 뒤
            NbtCompound out = saved(p);
            assertEquals(ids(old), ids(out), "속성 목록이 줄지 않는다");
            assertEquals(30.0, ((Number) entry(out, Attribute.MAX_HEALTH).tags().get("base")).doubleValue());
            assertEquals(1, ((NbtList) entry(out, Attribute.ATTACK_DAMAGE).tags().get("modifiers")).size());
            assertEquals(27.0F, ((Number) out.tags().get("Health")).floatValue());
            assertEquals(0, out.getIntOr0("previousPlayerGameType"));
            assertTrue(out.getBoolean("OnGround"));
            assertEmptyBrain(out);
            p.syncAttributes();
        }
    }

    @Test
    void motionSleepTimerAndPortalCooldownRoundTrip() {
        var p = player();
        var tag = new NbtCompound();
        var motion = new NbtList(NbtIo.TAG_DOUBLE);
        motion.add(0.25);
        motion.add(-0.0784000015258789);
        motion.add(20.0);   // 10 을 넘으면 0
        tag.putList("Motion", motion);
        tag.putByte("OnGround", (byte) 1);
        tag.putInt("PortalCooldown", 17);
        tag.putShort("SleepTimer", (short) 42);
        p.loadMotion(tag);
        p.loadSleepTimer(tag);
        NbtCompound out = saved(p);
        var m = (NbtList) out.tags().get("Motion");
        assertEquals(0.25, m.get(0));
        assertEquals(-0.0784000015258789, m.get(1));
        assertEquals(0.0, m.get(2));
        assertTrue(out.getBoolean("OnGround"));
        assertEquals(17, out.getIntOr0("PortalCooldown"));
        assertEquals((short) 42, out.tags().get("SleepTimer"));
    }

    @Test
    void mobSavesOnlyTouchedAttributesAndOldListSurvives() {
        var level = new BlockPlacementTest.TestLevel();
        Cow cow = new Cow(level, level.nextEntityId());
        cow.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(cow);
        cow.tick();
        NbtCompound tag = cow.save();
        assertEquals(Set.of(Attribute.MOVEMENT_SPEED.name()), ids(tag));
        assertEmptyBrain(tag);

        NbtList all = new NbtList(NbtIo.TAG_COMPOUND);
        for (var a : cow.attributes().all()) all.add(attribute(a.attribute(), a.baseValue()));
        tag.putList("attributes", all);
        Cow loaded = new Cow(level, level.nextEntityId());
        loaded.load(tag);
        assertEquals(cow.attributes().all().size(), ids(loaded.save()).size());
    }

    @Test
    void arrowAndTntFieldsRoundTripAndOldOnesStillLoad() {
        var level = new BlockPlacementTest.TestLevel();
        Arrow arrow = new Arrow(level, level.nextEntityId());
        arrow.moveTo(0.5, -60, 0.5, 0, 0);
        NbtCompound tag = arrow.save();
        assertEquals("minecraft:arrow", ((NbtCompound) tag.tags().get("item")).tags().get("id"));
        assertFalse(tag.tags().containsKey("inBlockState"), "박히기 전에는 없다");
        NbtCompound state = new NbtCompound();
        state.putString("Name", "minecraft:stone");
        tag.putCompound("inBlockState", state);
        Arrow again = new Arrow(level, level.nextEntityId());
        again.load(tag);
        assertEquals("minecraft:stone", ((NbtCompound) again.save().tags().get("inBlockState")).tags().get("Name"));
        tag.tags().remove("item");
        tag.tags().remove("inBlockState");
        Arrow old = new Arrow(level, level.nextEntityId());
        old.load(tag);
        assertEquals("minecraft:arrow", ((NbtCompound) old.save().tags().get("item")).tags().get("id"));

        PrimedTnt tnt = new PrimedTnt(level, level.nextEntityId());
        tnt.moveTo(0.5, -60, 0.5, 0, 0);
        NbtCompound t = tnt.save();
        assertEquals("minecraft:tnt", ((NbtCompound) t.tags().get("block_state")).tags().get("Name"));
        t.tags().remove("block_state");
        PrimedTnt oldTnt = new PrimedTnt(level, level.nextEntityId());
        oldTnt.load(t);
        assertEquals("minecraft:tnt", ((NbtCompound) oldTnt.save().tags().get("block_state")).tags().get("Name"));
    }

    @Test
    void negativeZeroIsWrittenAsZero() {
        var c = new NbtCompound();
        c.put("d", -0.0);
        c.putFloat("f", -0.0F);
        var l = new NbtList(NbtIo.TAG_DOUBLE);
        l.add(-0.0);
        assertEquals(Double.valueOf(0.0), c.tags().get("d"));
        assertEquals(Float.valueOf(0.0F), c.tags().get("f"));
        assertEquals(Double.valueOf(0.0), l.get(0));
    }
}
