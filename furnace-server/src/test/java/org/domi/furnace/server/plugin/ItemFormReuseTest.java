// 아이템 컴포넌트를 한 번 풀어 나눠 쓰는 길: 값은 매번 푼 것과 같고, 읽고 도로 넣어도 새 모양이 늘지 않고, 틀린 값·큰 값·다른 레지스트리에서 섞이지 않는다.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.item.ItemComponent;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemSupport;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.CodecException;
import org.domi.furnace.server.item.ComponentPatch;
import org.domi.furnace.server.item.FlatText;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ItemFormReuseTest {

    @BeforeEach
    void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        ItemSupport.install(ItemSupportImpl.INSTANCE);
    }

    private static final Map<String, String> SWORD = Map.of("minecraft:custom_name", "'{\"text\":\"검\",\"color\":\"gold\",\"italic\":false}'",
            "minecraft:enchantments", "{levels:{\"minecraft:sharpness\":5}}", "minecraft:damage", "3", "minecraft:custom_data", "{a:1b,b:[1.5d,-0.0d]}");

    /** 붙여 두지 않는 길(평범한 맵)과 견준다. */
    private static ComponentPatch fresh(ItemStack s) { return ComponentPatch.fromApi(new TreeMap<>(s.components()), s.removedComponents()); }

    @Test
    void reusedPatchEqualsFreshOne() {
        ItemStack s = new ItemStack("diamond_sword", 1, SWORD, Set.of("minecraft:lore"));
        ComponentPatch p = ApiConvert.item(s).patch();
        assertSame(p, ApiConvert.item(s.withAmount(2)).patch(), "개수만 다른 스택은 같은 패치");
        assertEquals(fresh(s), p);
        assertArrayEquals(fresh(s).networkBytes(), p.networkBytes());
        assertEquals(List.copyOf(fresh(s).entries().keySet()), List.copyOf(p.entries().keySet()), "항목 순서도 같다");
        // 지움 표시가 다르면 다시 푼다
        ItemStack other = new ItemStack("diamond_sword", 1, s.components(), Set.of());
        assertEquals(fresh(other), ApiConvert.item(other).patch());
        assertNotEquals(p, ApiConvert.item(other).patch());
    }

    @Test
    void readAndPutBackSettles() {
        ItemStack first = ApiConvert.item(ApiConvert.item(new ItemStack("diamond_sword", 1, SWORD, Set.of())));
        ItemStack second = ApiConvert.item(ApiConvert.item(first));
        ItemStack third = ApiConvert.item(ApiConvert.item(second));
        assertEquals(first, second);
        assertSame(first.components(), second.components(), "내용이 같으면 새 모양을 만들지 않는다");
        assertSame(second.components(), third.components());
        assertSame(ApiConvert.item(second).patch(), ApiConvert.item(third).patch());
    }

    @Test
    void wrongValueFailsEveryTimeAndOthersStillRead() {
        ItemStack s = new ItemStack("stone", 1, Map.of("minecraft:max_stack_size", "1000", "minecraft:damage", "7"), Set.of());
        for (int i = 0; i < 6; i++) {
            assertThrows(CodecException.class, () -> ApiConvert.item(s));
            assertEquals(7, s.get(ItemComponents.DAMAGE));
            assertThrows(IllegalArgumentException.class, () -> s.get(ItemComponents.MAX_STACK_SIZE));
        }
    }

    @Test
    void repeatedReadsGiveTheSameValues() {
        ItemStack s = new ItemStack("diamond_sword", 1, SWORD, Set.of());
        ItemComponent<String> raw = ItemComponent.raw("minecraft:custom_data");
        String expected = s.get(raw);
        Text name = s.get(ItemComponents.CUSTOM_NAME);
        for (int i = 0; i < 8; i++) {
            assertEquals(expected, s.get(raw));
            assertEquals(name, s.get(ItemComponents.CUSTOM_NAME));
            assertEquals(3, s.get(ItemComponents.DAMAGE));
            assertFalse(s.has(ItemComponents.UNBREAKABLE));
        }
    }

    @Test
    void bigFormsAndOtherRegistriesAreNotReused() {
        ItemStack big = new ItemStack("stone", 1, Map.of("minecraft:custom_data", "{a:\"" + "x".repeat(9000) + "\"}"), Set.of());
        assertNotSame(ApiConvert.item(big).patch(), ApiConvert.item(big).patch());
        assertEquals(ApiConvert.item(big).patch(), ApiConvert.item(big).patch());
        ItemStack s = new ItemStack("diamond_sword", 1, SWORD, Set.of());
        ComponentPatch before = ApiConvert.item(s).patch();
        install();
        assertNotSame(before, ApiConvert.item(s).patch(), "레지스트리를 새로 깔면 다시 푼다");
    }

    @Test
    void componentsMapStaysAReadOnlySortedValue() {
        ItemStack s = new ItemStack("diamond_sword", 1, SWORD, Set.of());
        assertEquals(new HashMap<>(SWORD), s.components());
        assertEquals(new HashMap<>(SWORD).hashCode(), s.components().hashCode());
        assertEquals(new TreeMap<>(SWORD).toString(), s.components().toString());
        assertThrows(UnsupportedOperationException.class, () -> s.components().put("a", "b"));
        assertThrows(UnsupportedOperationException.class, () -> s.components().remove("minecraft:damage"));
        assertThrows(UnsupportedOperationException.class, () -> s.components().entrySet().iterator().next().setValue("1"));
        assertThrows(UnsupportedOperationException.class, () -> s.components().keySet().clear());
        Map<String, String> mine = new LinkedHashMap<>(SWORD);
        ItemStack copy = new ItemStack("diamond_sword", 1, mine, Set.of());
        mine.clear();
        assertEquals(s, copy, "넘긴 맵을 나중에 고쳐도 스택은 그대로");
    }

    @Test
    void rememberedTextIsTheSameText() {
        for (String t : List.of("\"plain\"", "{\"text\":\"a\",\"bold\":true}", "plain", "[\"a\",{\"text\":\"b\"}]", "{\"color\":\"red\",\"text\":\"\"}")) {
            String c = FlatText.canonical(t);
            assertEquals(FlatText.stable(FlatText.parse(t)), c);
            assertEquals(c, FlatText.canonical(t));
            assertEquals(c, FlatText.canonical(c), "정규 글은 그대로");
        }
        for (int i = 0; i < 3; i++) assertThrows(RuntimeException.class, () -> FlatText.canonical("{\"nope\":1}"));
    }

    // ------------------------------------------------------------------ SNBT 낱말 종류: 정규식 규칙(바닐라 TagParser)과 차분

    private static final Pattern DOUBLE_NS = Pattern.compile("[-+]?(?:[0-9]+[.]|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOUBLE = Pattern.compile("[-+]?(?:[0-9]+[.]?|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?d", Pattern.CASE_INSENSITIVE);
    private static final Pattern FLOAT = Pattern.compile("[-+]?(?:[0-9]+[.]?|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?f", Pattern.CASE_INSENSITIVE);
    private static final Pattern BYTE = Pattern.compile("[-+]?(?:0|[1-9][0-9]*)b", Pattern.CASE_INSENSITIVE);
    private static final Pattern LONG = Pattern.compile("[-+]?(?:0|[1-9][0-9]*)l", Pattern.CASE_INSENSITIVE);
    private static final Pattern SHORT = Pattern.compile("[-+]?(?:0|[1-9][0-9]*)s", Pattern.CASE_INSENSITIVE);
    private static final Pattern INT = Pattern.compile("[-+]?(?:0|[1-9][0-9]*)");

    private static Object vanilla(String u) {
        try {
            if (FLOAT.matcher(u).matches()) return Float.parseFloat(u.substring(0, u.length() - 1));
            if (BYTE.matcher(u).matches()) return Byte.parseByte(u.substring(0, u.length() - 1));
            if (LONG.matcher(u).matches()) return Long.parseLong(u.substring(0, u.length() - 1));
            if (SHORT.matcher(u).matches()) return Short.parseShort(u.substring(0, u.length() - 1));
            if (INT.matcher(u).matches()) return Integer.parseInt(u);
            if (DOUBLE.matcher(u).matches()) return Double.parseDouble(u.substring(0, u.length() - 1));
            if (DOUBLE_NS.matcher(u).matches()) return Double.parseDouble(u);
            if ("true".equalsIgnoreCase(u)) return (byte) 1;
            if ("false".equalsIgnoreCase(u)) return (byte) 0;
        } catch (NumberFormatException ignored) {
            // 문자열로 남는다
        }
        return u;
    }

    @Test
    void wordKindsMatchTheVanillaPatterns() {
        Random r = new Random(1224);
        String chars = "0011299+-..eEbBsSlLfFdDxTrue_";
        for (int n = 0; n < 400_000; n++) {
            StringBuilder b = new StringBuilder();
            for (int k = 1 + r.nextInt(n % 5 == 0 ? 14 : 5); k > 0; k--) b.append(chars.charAt(r.nextInt(chars.length())));
            check(b.toString());
        }
        for (String s : List.of("true", "FALSE", "True", "128b", "-128b", "2147483648", "-2147483648", "9223372036854775808l", "32768s", "1e400d", "+0", "-0", "00", "+", "-", ".", "-.", "1.", ".5", "+b", "-f"))
            check(s);
    }

    private static void check(String word) {
        Object want = vanilla(word);
        assertEquals(want, Snbt.parse(word), word);
        assertEquals(want, org.domi.furnace.api.nbt.Snbt.parse(word), word);
    }
}
