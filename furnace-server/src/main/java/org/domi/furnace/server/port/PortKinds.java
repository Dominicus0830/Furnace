// 이식 다리 kind 바꾸기(설계 docs/roadmap/port-bridge-2026-11-27.md 3.2·4장) — 생성 구현이 중립 형식을 서버 형식으로 바꾸는 손 코드.
// kind 하나를 더하는 PR 은 여기 + 호환 Peers + 왕복 시험을 함께 고치고 독립 검토를 받는다.
package org.domi.furnace.server.port;

import org.domi.furnace.api.internal.port.PortRandom;
import org.domi.furnace.api.internal.port.PortRefused;
import org.domi.furnace.api.world.World;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.RandomSource;

/** kind 별 서버 쪽 바꾸기. 모두 상태 없음. level kind 는 소유 검사와 한 번에 찾으므로 PortGuards.ownedLevel 에 있다. */
public final class PortKinds {

    private PortKinds() {}

    /**
     * block 받는 쪽: 블록 기본 상태 번호 → 그 블록의 서버 동작 객체(type 으로). 형식이 다르면(그 shim 의 짝이 그 서버 클래스가 아님) PortRefused —
     * 조용히 다른 동작을 돌리지 않는다(설계 3.1).
     */
    public static <T> T behavior(int state, Class<T> type, String what) {
        if (state < 0 || state >= Blocks.get().stateCount()) throw new PortRefused(what, "unknown block state number " + state);
        BlockBehavior b = BlockBehaviors.of(state);
        if (!type.isInstance(b)) {
            throw new PortRefused(what, Blocks.get().nameOfState(state) + " is a " + b.getClass().getSimpleName() + " on this server, not a " + type.getSimpleName());
        }
        return type.cast(b);
    }

    /**
     * entity 받는 쪽: 주인 스레드에서 얻은 서버 엔티티가 그 줄의 서버 클래스인가. 아니면(그 shim 의 짝이 그 서버 클래스가 아님 — 예: 소가 여우 줄을 받음) PortRefused,
     * 조용히 다른 동작을 돌리지 않는다(설계 3.1).
     */
    public static <T> T entity(org.domi.furnace.server.entity.Entity e, Class<T> type, String what) {
        if (!type.isInstance(e)) {
            throw new PortRefused(what, "the entity is a " + e.getClass().getSimpleName() + " on this server, not a " + type.getSimpleName());
        }
        return type.cast(e);
    }

    /**
     * child 받는 쪽: 몹의 접근자가 돌려준 서버 딸린 객체(내비게이션·제어 등)가 그 클래스인지 확인한다. 몹이 그 객체를 아직 안 가졌거나(null) 다른 클래스면
     * 조용히 다른 동작을 돌리지 않고 거절한다(설계 3.1).
     */
    public static <T> T child(Object child, Class<T> type, String what) {
        if (child == null) throw new PortRefused(what, "the mob has no " + type.getSimpleName() + " on this server");
        if (!type.isInstance(child)) {
            throw new PortRefused(what, "the mob's " + type.getSimpleName() + " is a " + child.getClass().getSimpleName() + " on this server");
        }
        return type.cast(child);
    }

    /** menu 받는 쪽(메뉴 잠금 안에서): 찾은 서버 창이 그 줄의 서버 클래스인가. 아니면(그 shim 이 말하는 창 종류가 이 서버의 창과 다름) PortRefused. */
    public static <T> T menu(org.domi.furnace.server.menu.AbstractContainerMenu m, Class<T> type, String what) {
        if (!type.isInstance(m)) {
            throw new PortRefused(what, "the window is a " + m.getClass().getSimpleName() + " on this server, not a " + type.getSimpleName());
        }
        return type.cast(m);
    }

    /** Slot 인자(kinds/container.md): 받는 창의 그 번호 칸(호환이 같은 창의 칸인지 이미 봤다). 범위 밖이면 거절. */
    public static org.domi.furnace.server.menu.Slot slot(org.domi.furnace.server.menu.AbstractContainerMenu m, int index, String what) {
        if (index < 0 || index >= m.slots.size()) throw new PortRefused(what, "the window has no slot " + index + " on this server (it has " + m.slots.size() + ")");
        return m.slots.get(index);
    }

    /** Container 인자·받는 쪽(kinds/container.md): 받는 창 index 번 칸의 컨테이너가 그 줄의 서버 형식인가. */
    public static <T> T container(org.domi.furnace.server.menu.AbstractContainerMenu m, int index, Class<T> type, String what) {
        var c = slot(m, index, what).container;
        if (!type.isInstance(c)) throw new PortRefused(what, "the container is a " + c.getClass().getSimpleName() + " on this server, not a " + type.getSimpleName());
        return type.cast(c);
    }

    /**
     * live 컨테이너 칸 되쓰기: 칸이 아직 expect(호환 스택이 마지막으로 본 값)이면 next 로 바꾼다 — 바닐라에서 칸이 든 스택 객체를 고친 것과 같다(서버
     * replaceInPlace — setItem 의 부작용 없이 내용만, 서버 ItemStack 이 불변이라 바닐라의 "그 자리에서 고치기"를 이것으로 나타낸다). 그새 다른 스택이 들어왔으면 false(호환 스택이 칸에서 떨어진다).
     */
    public static boolean replaceIn(org.domi.furnace.server.menu.Container c, int index, org.domi.furnace.api.item.ItemStack expect,
                                    org.domi.furnace.api.item.ItemStack next, String what) {
        var want = expect == null ? org.domi.furnace.api.item.ItemStack.EMPTY : expect;
        if (!itemOut(c.get(index)).equals(want)) return false;
        c.replaceInPlace(index, item(next, what));
        return true;
    }

    /**
     * live=<설정자> 줄의 되쓰기(창의 커서 칸 등): 지금 값이 expect 와 같을 때만 next 를 설정자로 둔다. 호출하는 쪽이 창 잠금(PortGuards.onMenu) 안에서 부른다.
     */
    public static boolean replaceVia(org.domi.furnace.server.entity.ItemStack now, java.util.function.Consumer<org.domi.furnace.server.entity.ItemStack> set,
                                     org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next, String what) {
        var want = expect == null ? org.domi.furnace.api.item.ItemStack.EMPTY : expect;
        if (!itemOut(now).equals(want)) return false;
        set.accept(item(next, what));
        return true;
    }

    /** block 인자: 종류 객체의 첫 상태 번호(껍데기 Block.furnaceBaseStateId) → 서버 블록 번호(서버 동작 코드가 scheduleTick·blockEvent 에 넘기는 그 번호). */
    public static int block(int baseState, String what) {
        if (baseState < 0 || baseState >= Blocks.get().stateCount()) throw new PortRefused(what, "unknown block state number " + baseState);
        int block = Blocks.get().blockOf(baseState);
        // 호환 쪽은 블록의 첫 상태 번호만 넘긴다(Peers.block) — 다른 길로 상태 번호가 들어오면 여기서 잡힌다(PR #694 검토 권장).
        // 바닐라 기본 상태(defaultState)와는 다르다(음표 블록처럼 여러 상태인 블록은 기본 상태가 첫 상태가 아니다)
        assert Blocks.get().firstState(block) == baseState : what + ": " + baseState + " is not the first state of its block";
        return block;
    }

    /** level 받는 쪽 + check=pos: 그 칸의 주인 region 레벨이 그 줄의 서버 클래스인가(region 레벨은 ChunkLevel·BlockLevel). 아니면 PortRefused. */
    public static <T> T level(BlockLevel lv, Class<T> type, String what) {
        if (!type.isInstance(lv)) throw new PortRefused(what, "the region level is a " + lv.getClass().getSimpleName() + ", not a " + type.getSimpleName());
        return type.cast(lv);
    }

    /** level 받는 쪽 + check=any: 서버 월드(시계·날씨 같은 모든 스레드가 읽는 값). 이 서버의 월드 손잡이가 아니면 PortRefused. */
    public static org.domi.furnace.server.world.World serverWorld(World w, String what) {
        return PortGuards.handle(w, what).handle();
    }

    /**
     * blockentity 받는 쪽(제 자리 칸의 주인 region 스레드에서): 짝이 서버 블록 엔티티면 그 객체만 쓴다 — 그 줄의 서버 클래스면 지워졌어도 그 객체(Paper 도
     * 플러그인이 든 지워진 NMS 객체에서 돈다), 다른 클래스면(지워졌든 아니든) PortRefused(그 자리의 새 블록 엔티티로 바꿔 돌리지 않는다 — PR #694 검토).
     * 짝이 없을 때만(보기를 아직 묶지 않음, 생성 NBT 손잡이) 그 자리에 <b>있는</b> 블록 엔티티를 찾는다(바닐라 getBlockEntity(pos, CHECK) — 만들지 않는다.
     * 플러그인 호출이 블록 엔티티를 만드는 부작용은 Paper 에 없다). 그것도 그 클래스가 아니면 PortRefused.
     */
    public static <T> T blockEntity(BlockLevel lv, Object handle, int x, int y, int z, Class<T> type, String what) {
        if (handle instanceof BlockEntity be) {
            if (type.isInstance(be)) return type.cast(be);
            throw new PortRefused(what, "the block entity at " + x + ", " + y + ", " + z + " is a " + be.getClass().getSimpleName()
                    + (be.isRemoved() ? " (removed)" : "") + " on this server, not a " + type.getSimpleName());
        }
        if (!(lv instanceof org.domi.furnace.server.block.ChunkLevel cl)) {
            throw new PortRefused(what, "the region level is a " + lv.getClass().getSimpleName() + ", which cannot look up a block entity without creating one");
        }
        Object found = cl.getBlockEntityIfPresent(new Pos(x, y, z));
        if (type.isInstance(found)) return type.cast(found);
        throw new PortRefused(what, "no " + type.getSimpleName() + " at " + x + ", " + y + ", " + z + " on this server (found "
                + (found == null ? "nothing" : found.getClass().getSimpleName()) + ")");
    }

    /**
     * chunk 받는 쪽(그 청크의 주인 region 스레드에서): 받는 쪽 레벨이 가진 로드된 청크 칼럼. 로드돼 있지 않거나(내려간 청크의 shim) 줄의 서버 클래스가 아니면 PortRefused.
     * 청크를 만들거나 올리지 않는다(바닐라 getChunk 가 아니라 이미 가진 것만).
     */
    public static <T> T chunk(BlockLevel lv, int x, int z, Class<T> type, String what) {
        if (!(lv instanceof org.domi.furnace.server.block.ChunkLevel cl)) {
            throw new PortRefused(what, "the region level is a " + lv.getClass().getSimpleName() + ", which has no chunk columns");
        }
        Object col = cl.listenerChunk(x >> 4, z >> 4);
        if (type.isInstance(col)) return type.cast(col);
        throw new PortRefused(what, "chunk " + (x >> 4) + ", " + (z >> 4) + " is not loaded on this server (found " + (col == null ? "nothing" : col.getClass().getSimpleName()) + ")");
    }

    /**
     * value:v2 받는 쪽(설계 4.2 V2 — 스스로 잠그는 서버 값 객체, check=any): 짝 열쇠가 그 서버 클래스면 그 객체, 이 서버의 api 월드면 그 월드가 든 값 객체
     * (월드 경계 — 바닐라 Level.getWorldBorder 처럼 월드마다 하나). 그 밖이면 PortRefused. 새 값 클래스는 PortSpec.VALUE_SERVER 와 여기 찾기를 함께 늘린다.
     */
    public static <T> T value(Object key, Class<T> type, String what) {
        if (type.isInstance(key)) return type.cast(key);
        if (key instanceof World w) {
            if (type == org.domi.furnace.server.world.WorldBorder.class) return type.cast(serverWorld(w, what).border());
            if (type == org.domi.furnace.server.world.DimensionType.class) return type.cast(serverWorld(w, what).dimensionType());
        }
        throw new PortRefused(what, "cannot find a " + type.getSimpleName() + " from " + (key == null ? "null" : key.getClass().getSimpleName()));
    }

    // ───── 값 kind(설계 docs/roadmap/port-kinds-batch-2026-12-05.md) — 스레드 소유 없음 ─────

    /** enum 인자: 상수 이름 → 서버 열거형(null 은 null). 이름이 없으면(양쪽 열거형이 어긋남 — PortEnumNamesTest 가 빌드에서 먼저 잡는다) PortRefused. */
    public static <E extends Enum<E>> E enumValue(Class<E> type, String name, String what) {
        if (name == null) return null;
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            throw new PortRefused(what, type.getSimpleName() + " has no constant " + name + " on this server");
        }
    }

    /** orientation: 이웃 갱신의 방향 — 0 이면 없음, 아니면 번호 + 1. */
    public static org.domi.furnace.server.block.Orientation orientation(int code) {
        if (code < 0 || code > 48) throw new IllegalArgumentException("unknown orientation " + code);
        return code == 0 ? null : org.domi.furnace.server.block.Orientation.fromIndex(code - 1);
    }

    /** enum 반환: 서버 열거형 → 상수 이름(null 은 null). */
    public static String enumName(Enum<?> e) { return e == null ? null : e.name(); }

    /** vec3 인자: 서버는 새 double[3](x, y, z). null 은 null. */
    public static double[] vec3(org.domi.furnace.api.math.Vector3d v) { return v == null ? null : new double[] {v.x(), v.y(), v.z()}; }

    /** vec3 반환(서버가 double[3] 로 돌려주는 메서드). 배열을 복사해 둔다 — 서버가 든 배열이어도 플러그인 객체와 갈라진다(바닐라 Vec3 는 불변). */
    public static org.domi.furnace.api.math.Vector3d vec3Out(double[] v) {
        if (v == null) return null;
        if (v.length != 3) throw new IllegalStateException("a Vec3 array must have 3 elements, got " + v.length);
        return new org.domi.furnace.api.math.Vector3d(v[0], v[1], v[2]);
    }

    /** vec3 반환(서버 Vec3 레코드). */
    public static org.domi.furnace.api.math.Vector3d vec3Out(org.domi.furnace.server.entity.Vec3 v) {
        return v == null ? null : new org.domi.furnace.api.math.Vector3d(v.x(), v.y(), v.z());
    }

    /** pos 반환: 서버 Pos → api BlockPos(null 은 null). */
    public static org.domi.furnace.api.world.BlockPos posOut(Pos p) { return p == null ? null : new org.domi.furnace.api.world.BlockPos(p.x(), p.y(), p.z()); }

    /** nbt 인자: api 묶음(호환이 만든 깊은 사본) → 서버 묶음(깊은 사본). null 은 null. */
    public static org.domi.furnace.server.net.io.nbt.NbtCompound nbt(org.domi.furnace.api.nbt.NbtCompound c) {
        return c == null ? null : org.domi.furnace.server.plugin.ApiNbt.toServer(c);
    }

    /** nbt inout(V3): 서버가 써 넣은 서버 묶음을 중립 사본에 되쓴다(비우고 전부 — 들어올 때 있던 키도 서버 묶음에 실려 왕복한다). */
    public static void nbtBack(org.domi.furnace.server.net.io.nbt.NbtCompound t, org.domi.furnace.api.nbt.NbtCompound into) {
        if (t == null || into == null) return;
        into.clear();
        for (var e : org.domi.furnace.server.plugin.ApiNbt.toApi(t).entries()) into.put(e.getKey(), e.getValue());
    }

    /** nbt 반환: 서버 묶음 → api 깊은 사본(null 은 null). */
    public static org.domi.furnace.api.nbt.NbtCompound nbtOut(org.domi.furnace.server.net.io.nbt.NbtCompound t) {
        return t == null ? null : org.domi.furnace.server.plugin.ApiNbt.toApi(t);
    }

    /** item 인자: api 값 → 서버 스택(깔린 아이템 문맥의 번호). 모르는 아이템·컴포넌트면 PortRefused. null 은 빈 스택(바닐라 인자에 null 스택은 없다 — 넘겨도 비었다로 본다). */
    public static org.domi.furnace.server.entity.ItemStack item(org.domi.furnace.api.item.ItemStack a, String what) {
        if (a == null) return org.domi.furnace.server.entity.ItemStack.EMPTY;
        try {
            return org.domi.furnace.server.plugin.ApiConvert.item(a);
        } catch (IllegalArgumentException e) {
            throw new PortRefused(what, e.getMessage());
        }
    }

    /** item 반환(copy): 서버 스택 → api 값. 비었으면 api EMPTY(호환이 바닐라 ItemStack.EMPTY 로 바꾼다). */
    public static org.domi.furnace.api.item.ItemStack itemOut(org.domi.furnace.server.entity.ItemStack s) {
        if (s == null || s.isEmpty()) return org.domi.furnace.api.item.ItemStack.EMPTY;
        var form = s.patch().apiForm();
        return new org.domi.furnace.api.item.ItemStack(org.domi.furnace.server.item.ItemTools.itemName(s), s.count(), form.components(), form.removed());
    }

    /**
     * 엔티티 반환(설계 port-kinds K5): 서버 엔티티·플레이어(서버 메서드는 Entity·Targetable·Rider 등으로 돌려준다) → api 핸들. null 은 null. 다른 region 의
     * 엔티티면 소유 검사가 빌린다(Internals#wrapEntity). 월드에서 빠진 엔티티는 핸들을 새로 만들 수 없어 거절(Paper 는 남은 NMS 객체를 준다 — 정직한 거절).
     */
    public static org.domi.furnace.api.entity.Entity entityOut(Object e, String what) {
        if (e == null) return null;
        if (e instanceof org.domi.furnace.server.entity.Entity se && se.isRemoved()) {
            throw new PortRefused(what, "the returned entity is no longer in a world (" + se.type().name() + ") - not available through the port bridge");
        }
        if (!(e instanceof org.domi.furnace.server.entity.Entity) && !(e instanceof org.domi.furnace.server.entity.Player)) {
            throw new PortRefused(what, "the server returned a " + e.getClass().getSimpleName() + ", not an entity");
        }
        return org.domi.furnace.server.plugin.PluginHost.currentInternals().wrapEntity(e);
    }

    /** random kind(V4, 설계 4.4): 플러그인 난수 콜백을 서버 난수로. 부를 때마다 그 객체로 간다(복사하지 않는다 — 수열·호출 순서가 바닐라와 같다). */
    public static RandomSource random(PortRandom r) {
        java.util.Objects.requireNonNull(r, "random");
        return new CallbackRandom(r);
    }

    /**
     * random 반환(서버 → 플러그인): 새로 만든 바닐라 옛 LCG 난수(RandomSource.create(seed))를 48비트 내부 상태로 넘긴다 — 호환 쪽이 같은 상태의 shim 난수를 만든다.
     * 가우스 값이 대기 중인(이미 nextGaussian 을 쓴) 난수나 다른 종류(Xoroshiro 등)는 상태 하나로 못 옮겨 정직하게 거절한다.
     */
    public static long randomOut(String what, RandomSource r) {
        if (r instanceof org.domi.furnace.server.block.LegacyRandomSource l) {
            if (l.gaussianPending()) throw new PortRefused(what, "a random with a pending gaussian value cannot be handed over");
            return l.rawState();
        }
        throw new PortRefused(what, "only a legacy LCG random can be returned through the port bridge, not " + (r == null ? "null" : r.getClass().getSimpleName()));
    }

    /** 플러그인 난수로 돌아가는 서버 난수. 기본 메서드(nextIntBetweenInclusive·triangle)는 서버 인터페이스의 바닐라 기본 몸통 그대로 이 객체의 nextInt·nextDouble 을 부른다. */
    record CallbackRandom(PortRandom r) implements RandomSource {
        @Override public int nextInt() { return r.nextInt(); }

        @Override public int nextInt(int bound) { return r.nextInt(bound); }

        @Override public long nextLong() { return r.nextLong(); }

        @Override public float nextFloat() { return r.nextFloat(); }

        @Override public double nextDouble() { return r.nextDouble(); }

        @Override public boolean nextBoolean() { return r.nextBoolean(); }

        @Override public double nextGaussian() { return r.nextGaussian(); }
    }
}
