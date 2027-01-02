// 열쇠 조건(바닐라 1.21.3 LockCode): 아이템 술어로 열고, 읽지 못하는 술어는 잠기지 않음이고, 저장하면 같은 조건이 된다.
package org.domi.furnace.server.item;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.net.registry.TagSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LockCodeTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        ItemContext.installTags(TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt"));
    }

    private static ItemStack stack(String name, int count) { return new ItemStack(ItemContext.id("minecraft:item", name), count); }

    private static LockCode load(String snbt) {
        NbtCompound tag = new NbtCompound();
        tag.put("lock", PCodec.COMPOUND.normalize(snbt));
        return LockCode.load(tag);
    }

    @Test
    void anyItemConditionCanBeTheKey() {
        ItemStack stick = stack("minecraft:stick", 1);
        LockCode three = load("{items:'minecraft:stick',count:{min:3}}");
        assertFalse(LockCode.unlocks(three, stick));
        assertTrue(LockCode.unlocks(three, stack("minecraft:stick", 3)));
        assertFalse(LockCode.unlocks(three, stack("minecraft:stone", 3)));
        assertFalse(LockCode.unlocks(three, ItemStack.EMPTY));
        assertNull(three.keyName(), "이름 조건이 없다");

        LockCode planks = load("{items:'#minecraft:planks'}");
        assertTrue(LockCode.unlocks(planks, stack("minecraft:oak_planks", 1)));
        assertFalse(LockCode.unlocks(planks, stick));

        LockCode worn = load("{predicates:{damage:{damage:{min:5}}}}");
        assertFalse(LockCode.unlocks(worn, stack("minecraft:iron_sword", 1)));
        assertTrue(LockCode.unlocks(worn, ItemTools.with(stack("minecraft:iron_sword", 1), "minecraft:damage", 5)));
    }

    /** 이름 열쇠는 custom_name 이 같아야 한다 — 글자가 같아도 꾸밈이 다르면 안 열린다(컴포넌트 equals). */
    @Test
    void namedKeyComparesTheWholeName() {
        LockCode key = LockCode.named("key");
        assertTrue(LockCode.unlocks(key, ItemTools.with(stack("minecraft:stick", 1), "minecraft:custom_name", "key")));
        assertFalse(LockCode.unlocks(key, ItemTools.with(stack("minecraft:stick", 1), "minecraft:custom_name", java.util.Map.of("text", "key", "color", "red"))));
        assertFalse(LockCode.unlocks(key, stack("minecraft:stick", 1)));
        assertEquals("key", key.keyName());
    }

    @Test
    void unreadableOrEmptyConditionsAreNoLock() {
        assertNull(load("{}"));
        assertNull(load("{items:'minecraft:no_such_item'}"));
        assertNull(load("{components:{'minecraft:nope':1}}"));
        NbtCompound old = new NbtCompound();
        old.putString("lock", "key");
        assertNull(LockCode.load(old));
        assertTrue(LockCode.unlocks(null, ItemStack.EMPTY));
    }

    @Test
    void savedConditionReadsBackTheSame() {
        for (String snbt : new String[] {"{items:'#minecraft:planks',count:2}", "{items:['minecraft:stick','minecraft:stone'],count:{max:4}}",
                "{components:{'minecraft:custom_name':'k','minecraft:damage':3}}",
                "{predicates:{'minecraft:enchantments':[{enchantments:'minecraft:sharpness',levels:{min:2}}],'minecraft:custom_data':'{a:1b}'}}"}) {
            LockCode lock = load(snbt);
            assertNotNull(lock, snbt);
            NbtCompound out = new NbtCompound();
            LockCode.save(out, lock);
            assertTrue(Val.same(PCodec.COMPOUND.normalize(snbt), out.getCompound("lock")), snbt);
            assertEquals(lock, LockCode.load(out));
        }
    }
}
