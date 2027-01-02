package org.domi.furnace.compat.nms;

import java.lang.reflect.Field;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 벌집 줄, 2026-12-20): 바닐라 BeehiveBlockEntity 의 {@code stored}(담긴 벌 목록)와 {@code savedFlowerPos}.
 * <ul>
 *   <li>{@code stored} 는 서버 벌 목록의 살아 있는 보기다(블록 엔티티마다 같은 객체). 원소는 서버 BeeData 하나에 묶인 Paper BeeData 할당 보기
 *       (같은 서버 벌이면 같은 객체) — 필드 {@code ticksInHive}·{@code exitTickCounter} 는 서버 벌의 칸, {@code occupant} 는 서버 벌의 저장 꼴을
 *       Paper Occupant 코덱으로 바꾼 레코드(서버에서 final). 목록을 바꾸면(add·remove·set·clear) 새 내용을 서버에 넣고, 플러그인·Paper 몸통이
 *       new 로 만든 BeeData 를 넣으면 그 객체를 새로 생긴 서버 벌에 묶는다(그 뒤 그 객체의 칸이 서버 벌로 간다 — 바닐라에서 목록에 넣은 객체가
 *       그대로 틱되는 것과 같다).</li>
 *   <li>{@code savedFlowerPos} 는 서버 꽃 위치(없으면 null).</li>
 * </ul>
 * 읽고 쓰기는 {@link NmsBlockEntityFields}(그 칸의 주인 스레드 규칙). 월드 밖 벌집(FAWE //regen 의 임시 월드, 손으로 만든 객체)은
 * {@link #detachedStored}·{@link #detachedStore}·{@link #detachedBee} 가 저장 꼴 {@code bees} 에서 읽고 쓴다.
 */
public final class NmsBeehive {

    private NmsBeehive() {}

    /** Paper {@code CapturedBlockState.checkTreeBlockHack} 의 몸통: 그 칸이 벌집이면 새 벌 2~3 마리를 넣는다. */
    public static void fillFromTree(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        var random = level.getRandom();
        if (!(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity hive)) return;
        int count = 2 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            var bee = new net.minecraft.world.entity.animal.Bee(net.minecraft.world.entity.EntityType.BEE, level);
            NmsShellCalls.invoke(net.minecraft.world.level.block.entity.BeehiveBlockEntity.class, "addOccupantWithPresetTicks",
                    java.lang.invoke.MethodType.methodType(void.class, net.minecraft.world.entity.Entity.class, boolean.class, int.class),
                    hive, bee, false, random.nextInt(599));
        }
    }

    private static final String STORED = "BeehiveBlockEntity#stored";

    /** 서버 벌 → 묶인 Paper BeeData(서버 벌이 버려지면 같이 사라진다). */
    private static final Map<Object, java.lang.ref.WeakReference<Object>> BEES = Collections.synchronizedMap(new WeakHashMap<>());

    /** 보기는 블록 엔티티 자신의 칸에 둔다 — 보기가 블록 엔티티를 붙들어 전역 약한 맵에 두면 영영 안 지워진다. */
    @SuppressWarnings("unchecked")
    public static List<Object> stored(BlockEntity self) { return (List<Object>) self.furnaceOwn("view:stored", () -> new Stored(self)); }

    /**
     * {@code stored = 목록} 대입(Paper loadAdditional·applyImplicitComponents 의 {@code Lists.newArrayList()}): 서버 벌 목록을 그 목록의 내용으로 바꾼다.
     * 필드는 계속 같은 보기다 — 대입한 목록 객체를 나중에 고쳐도 벌집에 닿지 않는다(Paper 몸통은 대입 뒤 늘 필드로 다시 읽는다).
     */
    public static void stored(BlockEntity self, List<Object> list) {
        List<Object> view = stored(self);
        if (list == view) return;
        List<Object> copy = new ArrayList<>(list);   // list 가 보기 자신의 하위 목록일 수도 있다
        view.clear();
        view.addAll(copy);
    }

    public static BlockPos savedFlowerPos(BlockEntity self) {
        int[] p = (int[]) NmsBlockEntityFields.named(self, "BeehiveBlockEntity#savedFlowerPos");
        return p == null ? null : new BlockPos(p[0], p[1], p[2]);
    }

    public static void savedFlowerPos(BlockEntity self, BlockPos pos) {
        NmsBlockEntityFields.setNamed(self, "BeehiveBlockEntity#savedFlowerPos", pos == null ? null : new int[] {pos.getX(), pos.getY(), pos.getZ()});
    }

    private static Class<?> beeDataClass() {
        try {
            return Class.forName("net.minecraft.world.level.block.entity.BeehiveBlockEntity$BeeData", true, NmsBeehive.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Paper BeeData 의 자기 필드(묶이지 않은 객체 — new 로 만든 것)를 읽는다. */
    private static Object own(Object bee, String name) {
        try {
            Field f = beeDataClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(bee);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 서버 벌에 묶인 Paper BeeData(같은 서버 벌이면 같은 객체). */
    private static Object view(BlockEntity be, Object token) {
        synchronized (BEES) {
            var held = BEES.get(token);   // 값을 약하게 — BeeData 의 손잡이가 토큰(열쇠)을 붙든다
            Object v = held == null ? null : held.get();
            if (v == null) {
                v = NmsBoundBehaviors.allocate(beeDataClass());
                NmsBoundCalls.bind(v, new Bee(be, token));
                BEES.put(token, new java.lang.ref.WeakReference<>(v));
            }
            return v;
        }
    }

    // ------------------------------------------------------------------ 월드 밖 벌집(2026-12-29): 원소는 {저장 꼴, ticksInHive, exitTickCounter}

    /** 담긴 벌들(같은 벌이면 같은 원소). 저장 꼴을 따로 읽어들였으면(load) 거기서 다시 만든다. */
    static List<Object> detachedStored(BlockEntity be) {
        List<Object> held = held(be);
        List<Object> bees = be.furnaceDetachedSave().getList("bees").values();
        boolean same = held.size() == bees.size();
        for (int i = 0; same && i < held.size(); i++) same = savedBee(held.get(i)).equals(bees.get(i));
        if (!same) {
            held.clear();
            for (Object o : bees) {
                if (o instanceof NbtCompound c) held.add(new Object[] {c.copy(), c.getInt("ticks_in_hive"), c.getInt("ticks_in_hive")});
            }
        }
        return new ArrayList<>(held);
    }

    static void detachedStore(BlockEntity be, List<?> entries) {
        List<Object> next = new ArrayList<>(entries);   // entries 가 held 자신일 수 있다
        NbtList bees = new NbtList();
        for (Object e : next) bees.add(savedBee(e));
        List<Object> held = held(be);
        held.clear();
        held.addAll(next);
        NbtCompound n = be.furnaceDetachedSave();
        n.putList("bees", bees);
        be.furnaceDetachedLoad(n);
    }

    /** BeeData 칸 읽기·쓰기({@link Bee} 가 부르는 열쇠). */
    static void detachedBee(BlockEntity be, String key, Object value) {
        Object[] a = (Object[]) value;
        Object[] bee = (Object[]) a[0];
        switch (key) {
            case "BeeData#read" -> {
                Object[] out = (Object[]) a[1];
                out[0] = bee[1];
                out[1] = bee[2];
                out[2] = bee[0];
            }
            case "BeeData#ticksInHive" -> {
                bee[1] = a[1];
                List<Object> held = held(be);
                if (held.contains(bee)) detachedStore(be, held);   // 배열은 같은 객체만 같다
            }
            case "BeeData#exitTickCounter" -> bee[2] = a[1];   // 저장하지 않는 칸
            default -> throw new UnsupportedNmsCall(key, "this field of a bee in a hive outside a world is not linked yet");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Object> held(BlockEntity be) { return (List<Object>) be.furnaceOwn(STORED, ArrayList::new); }

    private static NbtCompound savedBee(Object entry) {
        Object[] a = (Object[]) entry;
        NbtCompound c = ((NbtCompound) a[0]).copy();
        c.putInt("ticks_in_hive", (Integer) a[1]);
        return c;
    }

    /** 담긴 벌 목록 보기. */
    private static final class Stored extends AbstractList<Object> {
        private final BlockEntity be;

        Stored(BlockEntity be) { this.be = be; }

        @SuppressWarnings("unchecked")
        private List<Object> tokens() { return (List<Object>) NmsBlockEntityFields.named(be, STORED); }

        @Override
        public Object get(int index) { return view(be, tokens().get(index)); }

        @Override
        public int size() { return tokens().size(); }

        @Override
        public void add(int index, Object bee) {
            List<Object> l = tokens();
            if (index < 0 || index > l.size()) throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + l.size());
            l.add(index, entry(bee));
            put(l, index, bee);
            modCount++;
        }

        @Override
        public Object set(int index, Object bee) {
            List<Object> l = tokens();
            Object old = view(be, l.get(index));
            l.set(index, entry(bee));
            put(l, index, bee);
            return old;
        }

        @Override
        public Object remove(int index) {
            List<Object> l = tokens();
            Object old = view(be, l.remove(index));
            NmsBlockEntityFields.setNamed(be, STORED, l);
            modCount++;
            return old;
        }

        @Override
        public void clear() {
            NmsBlockEntityFields.setNamed(be, STORED, new ArrayList<>());
            modCount++;
        }

        /** 넣은 객체를 서버 목록의 원소로: 묶인 보기면 그 서버 벌, 아니면 새 벌 {occupant 저장 꼴, ticksInHive, exitTickCounter}. */
        private Object entry(Object bee) {
            if (!beeDataClass().isInstance(bee)) throw new ClassCastException(String.valueOf(bee));
            if (NmsBoundCalls.view(bee) instanceof Bee b) return b.token;
            Object occupant = own(bee, "occupant");
            NbtCompound saved = ((CompoundTag) NmsBeeCodecs.encodeOccupant(occupant)
                    .orElseThrow(() -> new IllegalArgumentException("bee occupant does not encode: " + occupant))).furnace();
            return new Object[] {saved, own(bee, "ticksInHive"), own(bee, "exitTickCounter")};
        }

        /** 새 내용을 넣고, 새로 넣은 객체를 그 자리의 새 서버 벌에 묶는다. */
        private void put(List<Object> l, int index, Object bee) {
            NmsBlockEntityFields.setNamed(be, STORED, l);
            if (!(NmsBoundCalls.view(bee) instanceof Bee)) {
                Object token = tokens().get(index);
                NmsBoundCalls.bind(bee, new Bee(be, token));
                BEES.put(token, new java.lang.ref.WeakReference<>(bee));
            }
        }
    }

    /** 서버 벌 하나로 가는 손잡이. */
    private static final class Bee implements NmsBoundView {
        private final BlockEntity be;
        final Object token;
        /** occupant 레코드(서버에서 final — 처음 읽을 때 한 번 만든다). */
        private volatile Object occupant;

        Bee(BlockEntity be, Object token) {
            this.be = be;
            this.token = token;
        }

        @Override
        public boolean furnaceBound() { return true; }

        private Object[] read() {
            Object[] out = new Object[3];
            NmsBlockEntityFields.setNamed(be, "BeeData#read", new Object[] {token, out});
            return out;
        }

        @Override
        public Object furnaceBoundField(String key) {
            switch (key) {
                case "BeeData#ticksInHive": return read()[0];
                case "BeeData#exitTickCounter": return read()[1];
                case "BeeData#occupant": {
                    Object o = occupant;
                    if (o == null) {
                        NbtCompound saved = (NbtCompound) read()[2];
                        o = NmsBeeCodecs.parseOccupant(CompoundTag.fromFurnace(saved))
                                .orElseThrow(() -> new IllegalStateException("server bee does not parse: " + saved));
                        occupant = o;
                    }
                    return o;
                }
                default: throw new IllegalArgumentException(key);
            }
        }

        @Override
        public void furnaceSetBoundField(String key, Object value) { NmsBlockEntityFields.setNamed(be, key, new Object[] {token, value}); }
    }

    /** 서버 BeehiveBlockEntity.IGNORED_BEE_TAGS 와 같다(벌을 담을 때 지우는 엔티티 태그, 바닐라 순서). */
    private static final java.util.List<String> IGNORED_BEE_TAGS = java.util.List.of("Air", "ArmorDropChances", "ArmorItems", "Brain", "CanPickUpLoot", "DeathTime",
            "FallDistance", "FallFlying", "Fire", "HandDropChances", "HandItems", "HurtByTimestamp", "HurtTime", "LeftHanded", "Motion", "NoGravity", "OnGround",
            "PortalCooldown", "Pos", "Rotation", "SleepingX", "SleepingY", "SleepingZ", "CannotEnterHiveTicks", "TicksSincePollination",
            "CropsGrownSincePollination", "hive_pos", "Passengers", "leash", "UUID");

    public static java.util.List<String> ignoredBeeTags() { return IGNORED_BEE_TAGS; }
}
