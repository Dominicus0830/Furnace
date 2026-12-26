// 속성 값 계산 순서: 바닐라 AttributeInstance 는 연산마다 HashSet<AttributeModifier>(해시는 UUID 의 것) 순회 순서로 차례대로 더하고 곱한다.
// 기대 순서는 같은 넣기·빼기를 한 진짜 java.util.HashSet 에서 얻는다.
package org.domi.furnace.server.attribute;

import static org.domi.furnace.server.attribute.TestModifiers.id;
import static org.domi.furnace.server.attribute.TestModifiers.of;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AttributeVanillaOrderTest {
    private static final double[] AMT = {0.1, 0.7, 0.3, 0.2, 0.9, 0.4};   // a..f, 넣은 순서

    private static AttributeModifier m(String name) { return of(name, 1, AttributeModifier.ADD_VALUE); }

    private static List<UUID> order(ModifierOrder o) {
        List<UUID> out = new ArrayList<>();
        for (int i = 0; i < o.size(); i++) out.add(o.at(i).id());
        return out;
    }

    private static String letter(int k) { return "test:" + (char) ('a' + k); }

    /** AMT 를 a..f 로 넣은 진짜 HashSet 의 순회 순서대로 늘어놓은 양. */
    private static List<Double> vanillaAmounts() {
        Set<UUID> set = new HashSet<>();
        for (int k = 0; k < AMT.length; k++) set.add(id(letter(k)));
        List<Double> out = new ArrayList<>();
        for (UUID u : set) for (int k = 0; k < AMT.length; k++) if (id(letter(k)).equals(u)) out.add(AMT[k]);
        return out;
    }

    /** 진짜 HashSet 에 같은 일을 하며 매 걸음 순서를 견준다(커지고 줄어드는 것, 같은 칸에 겹치는 것 포함). */
    @Test
    void iterationOrderIsHashSetOrder() {
        Random r = new Random(5);
        for (int round = 0; round < 40; round++) {
            Set<UUID> set = new HashSet<>();
            ModifierOrder o = ModifierOrder.EMPTY;
            for (int step = 0; step < 120; step++) {
                String name = "test:m" + r.nextInt(60);
                if (r.nextInt(3) > 0) {
                    set.add(id(name));
                    o = o.put(m(name));
                } else {
                    set.remove(id(name));
                    o = o.remove(id(name));
                }
                assertEquals(List.copyOf(set), order(o), "round " + round + " step " + step);
            }
        }
    }

    /** 같은 칸(0번)에 떨어지는 두 UUID 는 넣은 순서대로 돈다 — 지우고 다시 넣으면 뒤로 간다. */
    @Test
    void collidingSlotsDependOnInsertionHistory() {
        var a = new AttributeModifier(new UUID(0, 0), "a", 1, AttributeModifier.ADD_VALUE);
        var b = new AttributeModifier(new UUID(0, 16), "b", 1, AttributeModifier.ADD_VALUE);
        ModifierOrder ab = ModifierOrder.EMPTY.put(a).put(b);
        assertEquals(List.of(a.id(), b.id()), order(ab));
        assertEquals(List.of(b.id(), a.id()), order(ab.remove(a.id()).put(a)));
        assertEquals(order(ab), order(ab.put(a)), "이미 있으면 그대로");
    }

    private static AttributeInstance instance() {
        return new AttributeMap().add(Attribute.MAX_HEALTH, 1.1).get(Attribute.MAX_HEALTH);
    }

    @Test
    void addValueSumsOneByOneInVanillaSetOrder() {
        var i = instance();
        for (int k = 0; k < 6; k++) i.addOrReplaceModifier(of(letter(k), AMT[k], AttributeModifier.ADD_VALUE));
        double expected = 1.1;
        for (double a : vanillaAmounts()) expected += a;
        assertEquals(expected, i.value(), 0.0);
    }

    @Test
    void baseMultipliersUseTheSumOfAddsAsFactorOneByOne() {
        var i = instance();
        i.addOrReplaceModifier(of("test:add", 2.6, AttributeModifier.ADD_VALUE));   // d = 1.1 + 2.6 = 3.7
        for (int k = 0; k < 6; k++) i.addOrReplaceModifier(of(letter(k), AMT[k], AttributeModifier.ADD_MULTIPLIED_BASE));
        double d = 1.1 + 2.6, e = d;
        for (double a : vanillaAmounts()) e += d * a;
        assertEquals(e, i.value(), 0.0);
    }

    @Test
    void totalMultipliersMultiplyOneByOne() {
        var i = instance();
        i.addOrReplaceModifier(of("test:add", 2.6, AttributeModifier.ADD_VALUE));
        for (int k = 0; k < 6; k++) i.addOrReplaceModifier(of(letter(k), AMT[k], AttributeModifier.ADD_MULTIPLIED_TOTAL));
        double e = 1.1 + 2.6;
        for (double a : vanillaAmounts()) e *= 1.0 + a;
        assertEquals(e, i.value(), 0.0);
    }

    /** 바닐라 1.20.1 에는 바꿔 넣기가 없다 — 늘 지우고 다시 넣으므로 넣은 순서 목록에서는 끝으로 간다. */
    @Test
    void replaceMovesToEndOfModifiers() {
        var i = instance();
        for (String n : new String[] {"test:a", "test:b", "test:c"}) i.addOrReplaceModifier(m(n));
        i.addOrReplaceModifier(of("test:a", 2, AttributeModifier.ADD_VALUE));
        assertEquals(List.of(id("test:b"), id("test:c"), id("test:a")), List.copyOf(i.modifiers().keySet()));
        assertEquals(1.1 + 1 + 1 + 2, i.value(), 1e-12);
        i.addOrReplaceTransientModifier(of("test:b", 5, AttributeModifier.ADD_VALUE));
        assertEquals(List.of(id("test:c"), id("test:a"), id("test:b")), List.copyOf(i.modifiers().keySet()));
        assertEquals(5, i.getModifier(id("test:b")).amount());
        assertEquals(1.1 + 5 + 1 + 2, i.value(), 1e-12);
    }

    @Test
    void addingTheSameUuidTwiceIsRejected() {
        var i = instance();
        i.addTransientModifier(m("test:a"));
        var same = of("test:a", 3, AttributeModifier.ADD_MULTIPLIED_TOTAL);   // 이름·양·연산이 달라도 UUID 가 같으면
        assertEquals("Modifier is already applied on this attribute!", assertThrows(IllegalArgumentException.class, () -> i.addPermanentModifier(same)).getMessage());
        assertEquals(2.1, i.value(), 1e-12);
    }

    @Test
    void replaceCanChangeOperation() {
        var i = instance();
        i.addOrReplaceTransientModifier(m("test:a"));
        assertEquals(2.1, i.value(), 1e-12);
        i.addOrReplaceTransientModifier(of("test:a", 1, AttributeModifier.ADD_MULTIPLIED_TOTAL));
        assertEquals(2.2, i.value(), 1e-12);
        i.removeModifier(id("test:a"));
        assertEquals(1.1, i.value(), 0.0);
    }

    @Test
    void transientFlagFollowsTheLastAddAndClearsOnRemove() {
        var i = instance();
        i.addOrReplaceTransientModifier(m("test:a"));
        assertTrue(i.isTransient(id("test:a")));
        i.addOrReplaceModifier(m("test:a"));
        assertFalse(i.isTransient(id("test:a")));
        i.addOrReplaceTransientModifier(m("test:a"));
        assertTrue(i.isTransient(id("test:a")), "같은 값이어도 저장 안 함으로 바뀐다");
        i.removeModifier(id("test:a"));
        assertFalse(i.isTransient(id("test:a")));
        i.addOrReplaceTransientModifier(m("test:b"));
        i.removeModifiers();
        assertFalse(i.isTransient(id("test:b")));
    }

    @Test
    void addAllModifiersEqualsAddingOneByOne() {
        List<AttributeModifier> mods = new ArrayList<>();
        for (int k = 0; k < 6; k++) mods.add(of(letter(k), AMT[k], k % 3));
        assertBulkEqualsOneByOne(mods);
        // 같은 UUID 가 겹치면 하나씩 단 것과 같다(뒤의 것이 이기고 끝으로 간다)
        assertBulkEqualsOneByOne(List.of(mods.get(0), mods.get(1), of("test:a", 9, AttributeModifier.ADD_VALUE)));
    }

    private static void assertBulkEqualsOneByOne(List<AttributeModifier> mods) {
        var bulk = instance();
        var one = instance();
        bulk.addAllModifiers(mods);
        for (AttributeModifier m : mods) one.addOrReplaceModifier(m);
        assertEquals(one.value(), bulk.value(), 0.0);
        assertEquals(List.copyOf(one.modifiers().keySet()), List.copyOf(bulk.modifiers().keySet()));
    }
}
