// T-033: 이벤트 칸 스냅샷 — 칸 참조 배열 복사 + 칸별 게으른 변환(LazyList)이 옛 즉시 변환과 같은 결과를 내는지.
//  - 스냅샷: 옛 즉시 변환 스냅샷(List.copyOf)과 새 게으른 스냅샷에 같은 무작위 조작열(범위 안·밖 get, 반복, equals·hashCode·toString,
//    contains(null), subList, toArray, 바꾸기 시도, getFirst …)을 돌려 값·예외(종류·메시지)·"어느 조작이 같은 객체를 받는가"가 같다.
//  - 이벤트 시점: 처리기가 칸을 이벤트 뒤에(용기가 바뀐 뒤에) 읽어도 이벤트 시점의 내용이다. 읽지 않은 칸은 변환하지 않는다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.api.event.LazyList;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.identity.Differential;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.ItemRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class LazySnapshotIdentityTest {

    private static ItemRegistry items;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        items = ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt");
    }

    // ------------------------------------------------------------------ 입력: 순수 데이터 명세 → 매번 새 서버 스택(새 패치 = 차가운 캐시)

    private static final String[] ITEMS = {"minecraft:diamond_sword", "minecraft:stone", "minecraft:potion", "minecraft:written_book",
            "minecraft:leather_chestplate", "minecraft:player_head", "minecraft:firework_rocket", "minecraft:enchanted_book", "minecraft:stick",
            "minecraft:shulker_box", "minecraft:bow", "minecraft:filled_map"};

    /** 태그 표본. 변형 번호 v 로 값이 조금씩 다르다. */
    private static String sample(int k, int v) {
        return switch (k) {
            case 0 -> "{Damage:" + v * 7 % 500 + "}";
            case 1 -> "{RepairCost:" + v % 40 + "}";
            case 2 -> "{CustomModelData:" + (v * 104729 - 3) + "}";
            case 3 -> "{display:{Name:'{\"text\":\"이름" + v + "\"}',Lore:['\"첫 줄\"']}}";
            case 4 -> "{Enchantments:[{id:'minecraft:sharpness',lvl:" + (1 + v % 5) + "s}]}";
            case 5 -> "{PublicBukkitValues:{'myplugin:level':" + v + "},a:[I;1," + v + "]}";
            case 6 -> "{Potion:'minecraft:swiftness',CustomPotionEffects:[{Id:1,Amplifier:" + v % 4 + "b,Duration:100}]}";
            case 7 -> "{title:'T" + v + "',author:'A',pages:['\"hello\"']}";
            default -> "{BlockEntityTag:{Items:[{Slot:" + v % 27 + "b,id:'minecraft:stone',Count:" + (1 + v % 64) + "b}]}}";
        };
    }

    private static final int SAMPLES = 9;

    /** 칸 하나: kind 0 = null, 1 = EMPTY, 2 = 아이템. comps[k] = 태그 표본 번호, vars[k] = 변형. */
    record SlotSpec(int kind, int item, int count, int[] comps, int[] vars) {
        ItemStack build() {
            if (kind == 0) return null;
            if (kind == 1) return ItemStack.EMPTY;
            ItemStack out = new ItemStack(items.idOf(ITEMS[item]), count);
            for (int k = 0; k < comps.length; k++) out = org.domi.furnace.server.item.TagItems.with(out, sample(comps[k], vars[k]));
            return out;
        }

        @Override
        public String toString() {
            if (kind < 2) return kind == 0 ? "null" : "EMPTY";
            StringBuilder sb = new StringBuilder(ITEMS[item]).append('x').append(count).append('{');
            for (int k = 0; k < comps.length; k++) sb.append(comps[k]).append('=').append(vars[k]).append(',');
            return sb.append('}').toString();
        }
    }

    private static SlotSpec slot(SplittableRandom r, boolean allowNull) {
        int kind = r.nextInt(10);
        if (kind == 0 && allowNull) return new SlotSpec(0, 0, 0, new int[0], new int[0]);
        if (kind <= 2) return new SlotSpec(1, 0, 0, new int[0], new int[0]);
        int n = r.nextInt(4) == 0 ? 0 : r.nextInt(7);
        int[] comps = r.ints(n, 0, SAMPLES).distinct().toArray();
        int[] vars = new int[comps.length];
        for (int k = 0; k < comps.length; k++) vars[k] = r.nextInt(50);
        return new SlotSpec(2, r.nextInt(ITEMS.length), 1 + r.nextInt(64), comps, vars);
    }

    /** 손으로 만든 직렬화 스트림의 LazyList 는 JDK 불변 목록처럼 거부한다(PR #323 검토 R1). 정상 직렬화는 List.of 가 된다. */
    @Test
    void lazyListSerializationMatchesListOf() throws Exception {
        LazyList<String> l = LazyList.of(new Integer[] {1, 2, 3}, String::valueOf);
        var bo = new java.io.ByteArrayOutputStream();
        try (var oo = new java.io.ObjectOutputStream(bo)) { oo.writeObject(l); }
        Object back;
        try (var oi = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(bo.toByteArray()))) { back = oi.readObject(); }
        assertEquals(List.of("1", "2", "3").getClass(), back.getClass());
        assertEquals(List.of("1", "2", "3"), back);

        var crafted = new java.io.ByteArrayOutputStream();
        var d = new java.io.DataOutputStream(crafted);
        d.writeShort(0xACED);
        d.writeShort(5);
        d.writeByte(0x73);   // TC_OBJECT
        d.writeByte(0x72);   // TC_CLASSDESC
        d.writeUTF(LazyList.class.getName());
        d.writeLong(1L);
        d.writeByte(0x02);   // SC_SERIALIZABLE
        d.writeShort(0);
        d.writeByte(0x78);   // TC_ENDBLOCKDATA
        d.writeByte(0x70);   // 상위 없음
        d.flush();
        var e = assertThrows(java.io.InvalidObjectException.class, () -> {
            try (var oi = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(crafted.toByteArray()))) { oi.readObject(); }
        });
        assertEquals("not serial proxy", e.getMessage());
    }

    /** 옛 즉시 변환: 칸을 모두 바로 바꿔 불변 목록에 담는다. */
    private static InventorySnapshot eager(String type, ItemStack[] slots) {
        List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>();
        for (ItemStack s : slots) out.add(ApiConvert.item(s, items));
        return new InventorySnapshot(type, List.copyOf(out));
    }

    // ------------------------------------------------------------------ 게으른 스냅샷

    /** 칸들과 조작열. 조작 = {종류, 인자1, 인자2}. */
    record SnapCase(SlotSpec[] slots, int[][] ops) {
        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder("slots=").append(slots.length).append(" ops=");
            for (int[] o : ops) sb.append(o[0]).append('(').append(o[1]).append(',').append(o[2]).append(") ");
            return sb.toString();
        }
    }

    private static final int OP_KINDS = 30;

    private static SnapCase snapCase(SplittableRandom r) {
        int n = switch (r.nextInt(6)) {
            case 0 -> 0;
            case 1 -> 1;
            case 2 -> 2;
            case 3 -> 5;
            default -> r.nextInt(64);
        };
        SlotSpec[] slots = new SlotSpec[n];
        for (int i = 0; i < n; i++) slots[i] = slot(r, true);
        int[][] ops = new int[1 + r.nextInt(25)][];
        for (int k = 0; k < ops.length; k++) ops[k] = new int[] {r.nextInt(OP_KINDS), r.nextInt(n + 5) - 2, r.nextInt(n + 5) - 2};
        return new SnapCase(slots, ops);
    }

    private interface Snapper { InventorySnapshot make(String type, ItemStack[] slots); }

    /** 결과 줄: 값은 문자열, 원소 객체는 "처음 받은 조작 번호", 예외는 종류·메시지. */
    private static List<String> runSnap(SnapCase in, Snapper snapper) {
        ItemStack[] slots = new ItemStack[in.slots().length];
        for (int i = 0; i < slots.length; i++) slots[i] = in.slots()[i].build();
        InventorySnapshot snap = snapper.make("minecraft:generic_9x6", slots);
        // 부른 쪽이 배열을 나중에 고쳐도 스냅샷은 그대로여야 한다(옛 구현은 바로 변환했으니 당연히 그대로)
        for (int i = 0; i < slots.length; i++) slots[i] = ItemStack.EMPTY;
        List<org.domi.furnace.api.item.ItemStack> c = snap.contents();
        // 비교용 값(옛 변환, 매번 새로) — 동등성 조작의 인자
        List<org.domi.furnace.api.item.ItemStack> probe = new ArrayList<>();
        for (SlotSpec s : in.slots()) probe.add(ApiConvert.item(s.build(), items));
        IdentityHashMap<Object, Integer> seen = new IdentityHashMap<>();
        List<String> out = new ArrayList<>();
        for (int k = 0; k < in.ops().length; k++) {
            int[] op = in.ops()[k];
            final int step = k;
            int a = op[1], b = op[2];
            java.util.function.Function<Object, String> obj = o -> o == null ? "null" : "obj#" + seen.computeIfAbsent(o, x -> step) + "=" + o;
            java.util.function.Function<List<?>, String> objs = l -> {
                StringBuilder sb = new StringBuilder("[");
                for (Object o : l) sb.append(obj.apply(o)).append(';');
                return sb.append(']').toString();
            };
            org.domi.furnace.api.item.ItemStack x = probe.isEmpty() ? org.domi.furnace.api.item.ItemStack.EMPTY : probe.get(Math.floorMod(a, probe.size()));
            String line;
            try {
                line = switch (op[0]) {
                    case 0, 1, 2 -> obj.apply(c.get(a));
                    case 3 -> obj.apply(snap.get(a));
                    case 4 -> c.size() + "/" + c.isEmpty() + "/" + snap.size();
                    case 5 -> {
                        List<Object> it = new ArrayList<>();
                        for (var e : c) it.add(e);
                        yield objs.apply(it);
                    }
                    case 6 -> String.valueOf(c.contains(x));
                    case 7 -> String.valueOf(c.contains(null));
                    case 8 -> c.indexOf(x) + "/" + c.lastIndexOf(x);
                    case 9 -> objs.apply(c.subList(a, b));
                    case 10 -> objs.apply(java.util.Arrays.asList(c.toArray()));
                    case 11 -> objs.apply(java.util.Arrays.asList(c.toArray(new org.domi.furnace.api.item.ItemStack[Math.max(0, a)])));
                    case 12 -> String.valueOf(c.add(x));
                    case 13 -> obj.apply(c.set(a, x));
                    case 14 -> obj.apply(c.remove(a));
                    case 15 -> {
                        c.clear();
                        yield "cleared";
                    }
                    case 16 -> {
                        c.sort(null);
                        yield "sorted";
                    }
                    case 17 -> String.valueOf(c.removeIf(e -> true));
                    case 18 -> {
                        c.replaceAll(e -> e);
                        yield "replaced";
                    }
                    case 19 -> {
                        var it = c.iterator();
                        it.next();
                        it.remove();
                        yield "it.remove";
                    }
                    case 20 -> c.equals(List.copyOf(probe)) + "/" + List.copyOf(probe).equals(c) + "/" + c.equals(null) + "/" + c.equals("x")
                            + "/" + c.equals(c);
                    case 21 -> c.hashCode() + "/" + snap.hashCode() + "/" + snap.equals(new InventorySnapshot("minecraft:generic_9x6", probe));
                    case 22 -> c + " | " + snap;
                    case 23 -> objs.apply(c.stream().filter(e -> !e.isEmpty()).toList()) + c.stream().count();
                    case 24 -> obj.apply(c.getFirst()) + "/" + obj.apply(c.getLast());
                    case 25 -> objs.apply(c.reversed());
                    case 26 -> {
                        var li = c.listIterator(a);
                        yield li.hasPrevious() + "/" + (li.hasNext() ? obj.apply(li.next()) : "-");
                    }
                    case 27 -> String.valueOf(c.containsAll(probe));
                    case 28 -> String.valueOf(c.addAll(List.of()));
                    case 29 -> obj.apply(c.removeLast());
                    default -> throw new IllegalStateException();
                };
            } catch (RuntimeException e) {
                // JVM 이 스스로 던지는 예외(배열 범위 밖·NPE 등)는 같은 자리에서 많이 던지면 C2 가 메시지 없는 미리 만든 객체로 바꾼다
                // (-XX:+OmitStackTraceInFastThrow, 기본 켜짐) — 어느 쪽이 먼저 뜨거워지느냐에 따라 메시지가 null 이 되므로 종류만 비교한다
                boolean implicit = e instanceof ArrayIndexOutOfBoundsException || e instanceof NullPointerException || e instanceof ClassCastException
                        || e instanceof ArithmeticException || e instanceof ArrayStoreException;
                line = "throw " + e.getClass().getName() + (implicit ? "" : ": " + e.getMessage());
            }
            out.add(k + " " + line);
        }
        return out;
    }

    @Test
    void lazySnapshotMatchesEagerSnapshot() {
        var diff = Differential.<SnapCase, List<String>>of("t033-lazy-snapshot", LazySnapshotIdentityTest::snapCase)
                .seed(0x7033BL).iterations(3000);
        diff.check(in -> runSnap(in, (t, s) -> eager(t, s)), in -> runSnap(in, (t, s) -> ApiConvert.snapshot(t, s, items)));
        // 변이 점검: 배열을 복사하지 않고 원본 배열을 들면(부른 쪽이 고친 뒤 읽음) 잡아야 한다
        diff.assertDetects(in -> runSnap(in, (t, s) -> eager(t, s)),
                in -> runSnap(in, (t, s) -> new InventorySnapshot(t, LazyListNoCopy.of(s))));
    }

    /** 변이 점검용: 원본 배열을 복사하지 않는 게으른 목록(LazyList 와 같은 꼴, 배열만 공유). */
    private static final class LazyListNoCopy {
        static List<org.domi.furnace.api.item.ItemStack> of(ItemStack[] shared) {
            // LazyList.of 는 배열을 복사한다 — 공유를 흉내 내려고 읽을 때 원본 배열의 지금 값을 쓴다
            Integer[] idx = new Integer[shared.length];
            for (int i = 0; i < idx.length; i++) idx[i] = i;
            return LazyList.of(idx, i -> ApiConvert.item(shared[i], items));
        }
    }

    @Test
    void unreadSlotsAreNotConverted() {
        ItemStack[] slots = new ItemStack[54];
        for (int i = 0; i < slots.length; i++) slots[i] = new SlotSpec(2, i % ITEMS.length, 1 + i, new int[] {4, 3, 5}, new int[] {i, i, i}).build();
        InventorySnapshot snap = ApiConvert.snapshot("minecraft:generic_9x6", slots, items);
        LazyList<?> lazy = assertInstanceOf(LazyList.class, snap.contents());
        assertEquals(54, snap.size());
        assertEquals(0, lazy.resolvedCount(), "크기만 보면 변환하지 않는다");
        assertEquals(ApiConvert.item(slots[7], items), snap.get(7));
        assertEquals(1, lazy.resolvedCount(), "읽은 칸만 변환한다");
        assertSame(snap.get(7), snap.contents().get(7));
        assertEquals(eager("minecraft:generic_9x6", slots), snap, "전체 비교는 다 변환한다");
        assertEquals(54, lazy.resolvedCount());
    }

    @Test
    void nullConversionIsRejectedOnRead() {
        LazyList<String> l = LazyList.of(new Integer[] {1, 2}, i -> i == 2 ? null : "a");
        assertEquals("a", l.get(0));
        assertThrows(NullPointerException.class, () -> l.get(1), "List.copyOf 처럼 null 원소는 받지 않는다");
    }

    @RepeatedTest(20)
    void concurrentFirstReadsSeeOneObjectPerSlot() throws Exception {
        int threads = 8, rounds = 50;
        ItemStack[] slots = new ItemStack[27];
        for (int i = 0; i < slots.length; i++) slots[i] = new SlotSpec(2, i % ITEMS.length, 1, new int[] {3, 4}, new int[] {i, i}).build();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int round = 0; round < rounds; round++) {
                InventorySnapshot snap = ApiConvert.snapshot("minecraft:generic_9x3", slots, items);
                CyclicBarrier go = new CyclicBarrier(threads);
                AtomicInteger order = new AtomicInteger(round);
                List<Future<Object[]>> fs = new ArrayList<>();
                for (int t = 0; t < threads; t++) {
                    fs.add(pool.submit(() -> {
                        int start = order.getAndIncrement();
                        go.await(10, TimeUnit.SECONDS);
                        Object[] got = new Object[slots.length];
                        for (int k = 0; k < slots.length; k++) {
                            int i = (start * 7 + k) % slots.length;
                            got[i] = snap.contents().get(i);
                        }
                        return got;
                    }));
                }
                Object[] first = fs.get(0).get(10, TimeUnit.SECONDS);
                for (var f : fs) {
                    Object[] got = f.get(10, TimeUnit.SECONDS);
                    for (int i = 0; i < got.length; i++) assertSame(first[i], got[i], "칸 " + i + " 은 모두 같은 객체를 받는다");
                }
                List<?> all = snap.contents().stream().toList();
                for (int i = 0; i < first.length; i++) {
                    assertNotNull(first[i]);
                    assertSame(first[i], all.get(i), "다 변환한 사본도 칸마다 처음 고정한 객체를 쓴다");
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
