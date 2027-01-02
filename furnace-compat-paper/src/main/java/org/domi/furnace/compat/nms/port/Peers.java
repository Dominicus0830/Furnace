// 이식 다리 짝 찾기(설계 docs/roadmap/port-bridge-2026-11-27.md 3장) — 생성 스텁(compat.nms.port.gen)이 NMS shim 객체를 중립 형식으로 바꾸는 손 코드.
// kind 하나를 더하는 PR 은 여기 + 서버 PortKinds + 왕복 시험을 함께 고치고 독립 검토를 받는다.
package org.domi.furnace.compat.nms.port;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.domi.furnace.api.internal.port.PortRandom;
import org.domi.furnace.api.internal.port.PortRefused;
import org.domi.furnace.api.world.World;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/** kind 별 호환 쪽 바꾸기. 받는 인자는 Object(스텁이 껍데기에만 있는 형식을 이름으로 쓰지 않게). null 은 바닐라처럼 NullPointerException. */
public final class Peers {

    private Peers() {}

    /** block(받는 쪽·인자): 그 블록의 기본 상태 번호(서버가 동작 객체·블록 번호를 찾는다). */
    public static int block(Object self, String what) {
        if (self instanceof Block b) return b.furnaceBaseStateId();
        if (self == null) throw new NullPointerException(what + ": block is null");
        throw new UnsupportedNmsCall(what, "not a block: " + typeOf(self));
    }

    /** blockentity 받는 쪽: 서버 짝(아직 안 묶였으면 null — 서버가 그 자리에서 찾는다), 월드, 제 자리(그 순간 값). */
    public record BlockEntityRef(Object handle, World world, int x, int y, int z) {}

    /**
     * blockentity 받는 쪽: 월드에 있는 블록 엔티티(청크 보기, 또는 월드의 ServerLevel 에 붙은 것)만. 아직 월드에 넣지 않은 블록 엔티티는 서버 쪽 짝이 없어
     * 정직하게 UnsupportedNmsCall(월드 밖 블록 엔티티는 NBT 로 들고 있다 — 설계 9.3 detached, 다음 PR).
     */
    public static BlockEntityRef blockEntity(Object self, String what) {
        if (self instanceof net.minecraft.world.level.block.entity.BlockEntity be) {
            if (!be.furnaceIsView() || be.getLevel() == null) {
                throw new UnsupportedNmsCall(what, "the block entity is not in a world (created with new and not placed) - detached block entities are not"
                        + " available through the port bridge yet");
            }
            BlockPos p = be.getBlockPos();
            return new BlockEntityRef(be.furnaceHandle(), world(be.getLevel(), what), p.getX(), p.getY(), p.getZ());
        }
        if (self == null) throw new NullPointerException(what + ": block entity is null");
        throw new UnsupportedNmsCall(what, "the receiver is not a block entity: " + typeOf(self));
    }

    /** chunk 받는 쪽: 월드와 청크 첫 칸의 블록 x·z(그 순간 값). */
    public record ChunkRef(World world, int x, int z) {}

    /** chunk 받는 쪽: 서버 월드에 붙은 청크 보기(ChunkAccess·LevelChunk). 서버가 그 청크의 주인 region 에서 청크 칼럼을 찾고, 로드돼 있지 않으면 거절한다. */
    public static ChunkRef chunk(Object self, String what) {
        if (self instanceof net.minecraft.world.level.chunk.ChunkAccess c) {
            if (c.furnaceLoose()) throw new UnsupportedNmsCall(what, "the chunk was created by a plugin and is not in a world");
            var p = c.getPos();
            return new ChunkRef(c.furnaceWorld(), p.x << 4, p.z << 4);
        }
        if (self == null) throw new NullPointerException(what + ": chunk is null");
        throw new UnsupportedNmsCall(what, "the receiver is not a chunk: " + typeOf(self));
    }

    /**
     * entity 받는 쪽: 월드에 있는 엔티티의 Furnace 핸들(서버가 그 주인 스레드에서 서버 엔티티를 찾는다). 아직 월드에 없는 엔티티는 서버 엔티티가 없어
     * (넣을 때 서버가 만든다) 정직하게 UnsupportedNmsCall.
     */
    public static org.domi.furnace.api.entity.Entity entity(Object self, String what) {
        if (self instanceof net.minecraft.world.entity.Entity e) {
            org.domi.furnace.api.entity.Entity h = e.furnaceHandleOrNull();
            if (h != null) return h;
            h = e.furnaceAddingHandle();   // 넣는 중(스폰 이벤트 전) — 넣을 엔티티 쪽으로
            if (h != null) return h;
            throw new UnsupportedNmsCall(what, "the entity is not in a world yet (created with EntityType#create and not added)");
        }
        if (self == null) throw new NullPointerException(what + ": entity is null");
        throw new UnsupportedNmsCall(what, "the receiver is not an entity: " + typeOf(self));
    }

    /** {@code detached=read|write} 줄의 받는 쪽: {@link #entity} 와 같고, 월드 밖 엔티티면 서버가 그 샌드박스 엔티티로 돌릴 수 있는 손잡이를 준다. */
    public static org.domi.furnace.api.entity.Entity entityOrDetached(Object self, String what) {
        if (self instanceof net.minecraft.world.entity.Entity e) {
            org.domi.furnace.api.entity.Entity h = e.furnaceDetachedPort();
            if (h != null) return h;
        }
        return entity(self, what);
    }

    /**
     * 월드 밖 엔티티의 설정자(이식 줄 생성기가 kind=entity 의 void set* 앞에 넣는다): 바닐라는 그 객체 값을 바꾸므로 기록했다가 넣을 때(스폰 이벤트 전, 주인 스레드)
     * 같은 호출로 재생한다. 기록했으면 true. 월드의 엔티티·넣는 중이면 false(그대로 서버로).
     */
    public static boolean deferDetached(Object self, String what, Runnable replay) {
        return self instanceof net.minecraft.world.entity.Entity e && e.furnaceDeferUntilAdded(what, replay);
    }

    /** 엔티티 인자 + {@code null=<n>} 표지(바닐라가 null 을 받는 멤버): null 은 그대로 null, 나머지는 {@link #entity}. */
    public static org.domi.furnace.api.entity.Entity entityOrNull(Object self, String what) { return self == null ? null : entity(self, what); }

    /**
     * 엔티티 반환(K5): 서버가 준 api 핸들 → 그 엔티티의 NMS 껍데기(Paper 처럼 같은 엔티티는 같은 객체 — CraftEntity#getHandle). null 은 null.
     * 스텁이 돌려주는 NMS 형식(LivingEntity·Mob·ServerPlayer…)이 아닌 엔티티면 바닐라는 생길 수 없는 경우라 UnsupportedNmsCall.
     */
    public static <T> T entityOf(Class<T> type, org.domi.furnace.api.entity.Entity h, String what) {
        if (h == null) return null;
        org.bukkit.entity.Entity b = org.domi.furnace.compat.paper.Compat.entity(h);
        if (!(b instanceof org.bukkit.craftbukkit.entity.CraftEntity c)) throw new UnsupportedNmsCall(what, "no NMS entity for " + h);
        Object n = c.getHandle();
        if (!type.isInstance(n)) throw new UnsupportedNmsCall(what, "the server returned a " + typeOf(n) + ", not a " + type.getSimpleName());
        return type.cast(n);
    }

    /** player 받는 쪽: 플레이어 껍데기의 api 플레이어 핸들(서버 PortGuards.onPlayer 가 서버 플레이어를 찾는다). */
    public static org.domi.furnace.api.entity.Player player(Object self, String what) {
        if (entity(self, what) instanceof org.domi.furnace.api.entity.Player p) return p;
        throw new UnsupportedNmsCall(what, "the receiver is not a player on this server: " + typeOf(self));
    }

    /** value:v2 받는 쪽: shim 이 내는 짝 열쇠(서버 객체, 또는 그것을 가진 api 월드 — 서버 PortKinds.value 가 찾는다). */
    public static Object value(Object self, String what) {
        if (self instanceof PortPeer p) {
            Object k = p.furnacePortKey();
            if (k != null) return k;
            throw new UnsupportedNmsCall(what, "this " + typeOf(self) + " is not tied to a server object (created with new) - not available through the port bridge");
        }
        if (self == null) throw new NullPointerException(what + ": receiver is null");
        throw new UnsupportedNmsCall(what, "the receiver is not a server-backed value object: " + typeOf(self));
    }

    /** menu 받는 쪽: 서버가 연 창의 주인 플레이어 핸들과 창 번호(그 창이 열려 있는 동안 서버가 그 창을 찾는다). */
    public record MenuRef(org.domi.furnace.api.entity.Player player, int containerId) {}

    /**
     * menu 받는 쪽: 서버가 연 창의 보기({@link PortMenuPeer})만. 플러그인이 {@code new} 로 만든 창은 서버의 창이 아니라 서버 창과 짝이 없어 정직하게
     * UnsupportedNmsCall(플러그인 창은 설계 8.2, 다음 PR).
     */
    public static MenuRef menu(Object self, String what) {
        if (self instanceof PortMenuPeer p) {
            org.domi.furnace.api.entity.Player owner = p.furnacePortPlayer();
            if (owner != null) return new MenuRef(owner, p.furnacePortContainerId());
        }
        if (self instanceof PortMenuPeer) {
            throw new UnsupportedNmsCall(what, "this " + typeOf(self) + " is not tied to a window of the server (created with new) - not available through the port bridge");
        }
        if (self == null) throw new NullPointerException(what + ": menu is null");
        throw new UnsupportedNmsCall(what, "this " + typeOf(self) + " is not a window the server opened (created with new?) - windows a plugin created are not"
                + " available through the port bridge yet");
    }

    /** container 받는 쪽의 짝: 창의 주인 플레이어 핸들 + 창 번호 + 그 컨테이너를 쓰는 칸. */
    public record ContainerRef(org.domi.furnace.api.entity.Player player, int containerId, int menuSlot) {}

    /** container 받는 쪽: 서버가 연 창의 컨테이너 거울({@link PortContainerPeer})만. 플러그인이 만든 컨테이너(SimpleContainer 등)는 서버 컨테이너와 짝이 없어 정직하게 거절. */
    public static ContainerRef container(Object self, String what) {
        if (self instanceof PortContainerPeer p) return new ContainerRef(p.furnacePortPlayer(), p.furnacePortContainerId(), p.furnacePortMenuSlot());
        if (self == null) throw new NullPointerException(what + ": container is null");
        throw new UnsupportedNmsCall(what, "this " + typeOf(self) + " is not a container of a window the server opened - containers a plugin created are not"
                + " available through the port bridge yet");
    }

    /** Slot 인자: 받는 창(menu)의 칸 목록에서 그 객체의 번호(같은 객체). 다른 창의 칸이면 거절 — 서버는 받는 창의 칸 번호로 찾는다. */
    public static int menuSlot(Object menu, Object slot, String what) {
        if (slot == null) throw new NullPointerException(what + ": slot is null");
        var slots = ((net.minecraft.world.inventory.AbstractContainerMenu) menu).slots;
        if (slot instanceof net.minecraft.world.inventory.Slot s && s.index >= 0 && s.index < slots.size() && slots.get(s.index) == s) return s.index;
        for (int i = 0; i < slots.size(); i++) if (slots.get(i) == slot) return i;
        throw new UnsupportedNmsCall(what, "the slot is not a slot of this window - only slots of the same window are passed to the server");
    }

    /** Container 인자: 받는 창에서 그 컨테이너를 쓰는 첫 칸의 번호(같은 객체). 이 창의 칸이 쓰지 않는 컨테이너면 거절. */
    public static int menuContainer(Object menu, Object container, String what) {
        if (container == null) throw new NullPointerException(what + ": container is null");
        var slots = ((net.minecraft.world.inventory.AbstractContainerMenu) menu).slots;
        for (int i = 0; i < slots.size(); i++) if (slots.get(i).container == container) return i;
        throw new UnsupportedNmsCall(what, "the container is not used by a slot of this window - only containers of the same window are passed to the server");
    }

    /** live 컨테이너 칸 반환: 고치면 writer 가 그 칸에 되쓰는 스택(비었으면 EMPTY). */
    public static net.minecraft.world.item.ItemStack liveItem(org.domi.furnace.api.item.ItemStack v,
                                                              java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer) {
        return net.minecraft.world.item.ItemStack.liveContainerSlot(writer, v == null ? org.domi.furnace.api.item.ItemStack.EMPTY : v);
    }

    /** 몹 껍데기가 접근자(getNavigation 등)로 돌려준 딸린 객체 껍데기 — 서버의 그 객체와 짝이다. 약한 목록이라 껍데기가 버려지면 같이 빠진다(바닐라 제어·내비게이션은 equals 를 재정의하지 않는다). */
    private static final java.util.Set<Object> BOUND_CHILDREN = java.util.Collections.newSetFromMap(java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>()));
    private static final java.util.Map<Class<?>, java.lang.reflect.Field> MOB_FIELDS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * child: 몹 껍데기가 딸린 객체 껍데기를 돌려주기 직전에 부른다 — 이 껍데기가 서버 몹의 그 객체와 짝임을 적는다. 플러그인이 {@code new} 로 만든 것은
     * 적히지 않아 서버 객체로 바뀌지 않는다(바닐라에서 new 한 제어·내비게이션은 몹에 끼우기 전에는 몹의 것이 아니다).
     */
    public static <T> T bindChild(T child) {
        BOUND_CHILDREN.add(java.util.Objects.requireNonNull(child, "child"));
        return child;
    }

    /**
     * child 받는 쪽: 묶인 딸린 객체 껍데기가 쥔 몹({@code mob} 필드 — 바닐라 제어·내비게이션이 다 이 이름) 의 Furnace 핸들. 묶이지 않은 것(new 로 만든 것)은
     * 서버 객체와 짝이 없어 정직하게 UnsupportedNmsCall.
     */
    public static org.domi.furnace.api.entity.Entity child(Object self, String what) {
        if (self == null) throw new NullPointerException(what + ": receiver is null");
        if (!BOUND_CHILDREN.contains(self)) {
            throw new UnsupportedNmsCall(what, "this " + typeOf(self) + " was not handed out by a mob's getter (created with new?) - only the mob's own"
                    + " navigation/control objects are connected to the server");
        }
        java.lang.reflect.Field f = MOB_FIELDS.computeIfAbsent(self.getClass(), c -> {
            for (Class<?> k = c; k != null; k = k.getSuperclass()) {
                try {
                    java.lang.reflect.Field x = k.getDeclaredField("mob");
                    x.setAccessible(true);
                    return x;
                } catch (NoSuchFieldException ignored) {
                    // 상위 클래스에서 찾는다
                } catch (RuntimeException e) {
                    throw new UnsupportedNmsCall(what, "cannot read the owning mob of " + c.getName() + ": " + e);
                }
            }
            throw new UnsupportedNmsCall(what, typeOf(self) + " has no owning mob field");
        });
        try {
            return entity(f.get(self), what);
        } catch (IllegalAccessException e) {
            throw new UnsupportedNmsCall(what, "cannot read the owning mob of " + typeOf(self) + ": " + e);
        }
    }

    /** state: 상태 번호. */
    public static int state(Object s, String what) {
        if (s instanceof BlockBehaviour.BlockStateBase b) return b.furnaceStateId();
        if (s == null) throw new NullPointerException(what + ": block state is null");
        throw new UnsupportedNmsCall(what, "not a block state: " + typeOf(s));
    }

    /** pos: 그 순간의 자리(가변 자리도 부르는 순간 값 — 바닐라와 같은 결과). */
    public static BlockPos pos(Object p, String what) {
        if (p instanceof BlockPos b) return b;
        if (p == null) throw new NullPointerException(what + ": block pos is null");
        throw new UnsupportedNmsCall(what, "not a block pos: " + typeOf(p));
    }

    /** 엔티티 줄의 ServerLevel 칸: 그 엔티티의 레벨만 받는다(다른 월드를 넘기는 부름은 뜻이 없어 거절). child 줄은 받는 쪽이 엔티티가 아니라 확인하지 않는다. */
    public static void ownLevel(Object self, Object level, String what) {
        if (level == null) throw new NullPointerException(what + ": level is null");
        if (self instanceof net.minecraft.world.entity.Entity e && e.level() != level) throw new UnsupportedNmsCall(what, "the level must be the entity's own level");
    }

    /**
     * level(P1): 월드 자신의 ServerLevel 만 — 그 월드 손잡이를 넘기면 서버가 그 칸의 주인 region 레벨을 쓴다.
     * 플러그인이 상속해 만든 레벨(FAWE 레벨 프록시 등)은 읽기를 재정의하므로 서버 월드로 바꾸면 결과가 Paper 와 달라진다 —
     * 콜백 레벨(PortLevel, P3)이 들어올 때까지 정직하게 UnsupportedNmsCall.
     */
    public static World world(Object level, String what) {
        if (level == null) throw new NullPointerException(what + ": level is null");
        if (level.getClass() == ServerLevel.class) {
            var w = ((ServerLevel) level).getWorld();
            if (w != null) return w.furnaceHandle();
        }
        throw new UnsupportedNmsCall(what, "only a world's own ServerLevel can be passed here for now, not " + typeOf(level));
    }

    /** random(V4, 설계 4.4): 플러그인 난수를 콜백으로 — 서버가 부를 때마다 이 NMS 난수 객체의 같은 메서드를 부른다. */
    public static PortRandom random(Object r, String what) {
        if (r instanceof RandomSource s) return new NmsRandom(s);
        if (r == null) throw new NullPointerException(what + ": random is null");
        throw new UnsupportedNmsCall(what, "not a RandomSource: " + typeOf(r));
    }

    // ───── 값 kind(설계 docs/roadmap/port-kinds-batch-2026-12-05.md) — 스레드 소유 없음, null 은 그대로 건넌다 ─────

    private static final net.minecraft.core.Direction[] DIRS = net.minecraft.core.Direction.values();

    /** dir 인자: 바닐라 서수(서버 Dir 번호와 같다 — 0 DOWN … 5 EAST). null 은 −1. */
    public static int dir(Object d, String what) {
        if (d instanceof net.minecraft.core.Direction x) return x.ordinal();
        if (d == null) return -1;
        throw new UnsupportedNmsCall(what, "not a Direction: " + typeOf(d));
    }

    /** 레드스톤 방향(Orientation) 인자: 번호 + 1, 없으면 0. */
    public static int orientation(Object o, String what) {
        if (o == null || o instanceof net.minecraft.world.level.redstone.Orientation) {
            return org.domi.furnace.compat.nms.NmsNeighborUpdater.code((net.minecraft.world.level.redstone.Orientation) o);
        }
        throw new UnsupportedNmsCall(what, "not an Orientation: " + typeOf(o));
    }

    /** dir 반환: 서수 → Direction(−1 은 null). */
    public static net.minecraft.core.Direction dirOf(int d) {
        if (d == -1) return null;
        if (d < 0 || d >= DIRS.length) throw new IllegalStateException("not a direction number: " + d);
        return DIRS[d];
    }

    /** enum 인자: 상수 이름(null 은 null). */
    public static <E extends Enum<E>> String enumName(Object e, Class<E> type, String what) {
        if (e == null) return null;
        if (type.isInstance(e)) return type.cast(e).name();
        throw new UnsupportedNmsCall(what, "not a " + type.getName() + ": " + typeOf(e));
    }

    /** enum 반환: 상수 이름 → NMS 열거형(null 은 null). 이름이 없으면 양쪽 열거형이 어긋남 — PortEnumNamesTest 가 빌드에서 먼저 잡는다. */
    public static <E extends Enum<E>> E enumOf(Class<E> type, String name, String what) {
        if (name == null) return null;
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            throw new UnsupportedNmsCall(what, type.getName() + " has no constant " + name);
        }
    }

    /** vec3 인자: 그 순간 성분(바닐라 Vec3 는 불변). null 은 null. */
    public static org.domi.furnace.api.math.Vector3d vec3(Object v, String what) {
        if (v instanceof net.minecraft.world.phys.Vec3 x) return new org.domi.furnace.api.math.Vector3d(x.x, x.y, x.z);
        if (v == null) return null;
        throw new UnsupportedNmsCall(what, "not a Vec3: " + typeOf(v));
    }

    /** vec3 반환: 새 Vec3(null 은 null). */
    public static net.minecraft.world.phys.Vec3 vec3Of(org.domi.furnace.api.math.Vector3d v) { return v == null ? null : new net.minecraft.world.phys.Vec3(v.x(), v.y(), v.z()); }

    /** state 반환: 상태 번호 → 블록 상태(바닐라와 같은 공유 객체). 모르는 번호면 거절. */
    public static net.minecraft.world.level.block.state.BlockState stateOf(int id, String what) {
        var s = org.domi.furnace.compat.nms.NmsBlocks.state(id);
        if (s == null) throw new UnsupportedNmsCall(what, "the server returned an unknown block state number " + id);
        return s;
    }

    /** pos 반환: 새 BlockPos(null 은 null). */
    public static BlockPos posOf(org.domi.furnace.api.world.BlockPos p) { return p == null ? null : new BlockPos(p.x(), p.y(), p.z()); }

    /** nbt 인자: 그 순간 값의 깊은 사본(null 은 null). */
    public static org.domi.furnace.api.nbt.NbtCompound nbt(Object t, String what) {
        if (t instanceof net.minecraft.nbt.CompoundTag c) return c.furnace();
        if (t == null) return null;
        throw new UnsupportedNmsCall(what, "not a CompoundTag: " + typeOf(t));
    }

    /**
     * nbt inout(V3): 서버가 되쓴 사본을 플러그인의 NMS 묶음에 되쓴다 — 비우고 사본의 항목을 넣는다(사본에는 들어올 때 있던 키도 실려 있어
     * 바닐라처럼 "있던 키는 남고 새 키는 덮어씀" 과 같은 결과). 한계: 안쪽 묶음·리스트 객체는 새 사본으로 바뀐다(플러그인이 안쪽 태그 참조를 쥐고 있었다면 그 참조는 떨어진다).
     */
    public static void nbtBack(org.domi.furnace.api.nbt.NbtCompound n, Object t) {
        if (n == null || !(t instanceof net.minecraft.nbt.CompoundTag c)) return;
        net.minecraft.nbt.CompoundTag fresh = net.minecraft.nbt.CompoundTag.fromFurnace(n);
        c.getAllKeys().clear();
        for (String k : fresh.getAllKeys()) c.put(k, fresh.get(k));
    }

    /** nbt 반환: 새 NMS 묶음(null 은 null). */
    public static net.minecraft.nbt.CompoundTag nbtOf(org.domi.furnace.api.nbt.NbtCompound n) { return n == null ? null : net.minecraft.nbt.CompoundTag.fromFurnace(n); }

    /** item 인자: 그 순간 값(종류·개수·컴포넌트). null 은 null(서버가 빈 스택으로 본다). */
    public static org.domi.furnace.api.item.ItemStack item(Object s, String what) {
        if (s instanceof net.minecraft.world.item.ItemStack i) return i.furnaceValue();
        if (s == null) return null;
        throw new UnsupportedNmsCall(what, "not an ItemStack: " + typeOf(s));
    }

    /** kind=item 받는 쪽: 그 NMS 스택의 그 순간 값(비었으면 api EMPTY). null 이면 바닐라처럼 NullPointerException(인스턴스 호출). */
    public static org.domi.furnace.api.item.ItemStack itemSelf(Object self, String what) {
        if (self instanceof net.minecraft.world.item.ItemStack i) return i.furnaceValue();
        if (self == null) throw new NullPointerException(what + ": receiver is null");
        throw new UnsupportedNmsCall(what, "not an ItemStack: " + typeOf(self));
    }

    /**
     * kind=item write 줄: 서버가 돌려준 새 값을 그 NMS 스택에 되쓴다(칸에 든 스택이면 칸 변경도 알린다 — furnaceSet). 값이 같으면 건드리지 않는다.
     * ItemStack.EMPTY 는 고치지 않는다(바닐라 EMPTY 는 비어 있어 결과가 보이지 않는다 — 손 shim 의 EMPTY 는 고칠 수 없는 객체).
     */
    public static void itemBack(Object self, org.domi.furnace.api.item.ItemStack v) {
        var s = (net.minecraft.world.item.ItemStack) self;
        if (s == net.minecraft.world.item.ItemStack.EMPTY) return;
        var now = v == null ? org.domi.furnace.api.item.ItemStack.EMPTY : v;
        if (now.equals(s.furnaceValue())) return;
        s.furnaceSet(now);
    }

    /** item 반환(copy): 새 NMS 스택. 비었으면 바닐라 ItemStack.EMPTY(바닐라 몸통이 빈 결과로 돌려주는 그 객체). */
    public static net.minecraft.world.item.ItemStack itemOf(org.domi.furnace.api.item.ItemStack v) {
        if (v == null || v.isEmpty()) return net.minecraft.world.item.ItemStack.EMPTY;
        return net.minecraft.world.item.ItemStack.fromFurnace(v, v.amount());
    }

    /** text 인자: NMS 글 → api Text(MutableComponent 만 — 플러그인이 직접 구현한 Component 는 Component.furnace 가 정직하게 거절). null 은 null. */
    public static org.domi.furnace.api.text.Text text(Object v, String what) {
        if (v == null) return null;
        if (v instanceof net.minecraft.network.chat.Component c) return net.minecraft.network.chat.Component.furnace(c);
        throw new UnsupportedNmsCall(what, "expected a Component, got " + typeOf(v));
    }

    /** text 반환: api Text → 새 NMS 글(MutableComponent). null 은 null. */
    public static net.minecraft.network.chat.MutableComponent textOf(org.domi.furnace.api.text.Text t) {
        return t == null ? null : net.minecraft.network.chat.Component.fromFurnace(t);
    }

    /** sound 인자: 소리 → 이름(minecraft 이름공간이면 경로만 — 서버 소리 문자열 꼴). null 은 null. */
    public static String soundName(Object v, String what) {
        if (v == null) return null;
        if (v instanceof net.minecraft.sounds.SoundEvent e) {
            net.minecraft.resources.ResourceLocation l = e.location();
            return "minecraft".equals(l.getNamespace()) ? l.getPath() : l.toString();
        }
        throw new UnsupportedNmsCall(what, "expected a SoundEvent, got " + typeOf(v));
    }

    /** sound 반환: 서버 소리 이름 → 등록된 소리(SoundEvents 상수와 같은 객체). 등록 안 된 이름은 바닐라처럼 범위 고정 없는 새 소리. null 은 null. */
    public static net.minecraft.sounds.SoundEvent soundOf(String name, String what) {
        if (name == null) return null;
        net.minecraft.resources.ResourceLocation l;
        try {
            l = net.minecraft.resources.ResourceLocation.parse(name);
        } catch (RuntimeException e) {
            throw new UnsupportedNmsCall(what, "the server returned a sound name that is not a resource location: " + name);
        }
        net.minecraft.sounds.SoundEvent e = org.domi.furnace.compat.nms.NmsSounds.byLocation(l);
        return e != null ? e : net.minecraft.sounds.SoundEvent.createVariableRangeEvent(l);
    }

    /** random 반환: 서버 옛 LCG 난수의 48비트 상태 → 같은 상태의 shim LegacyRandomSource(setSeed 가 씨앗에 0x5DEECE66D 를 섞으므로 미리 같은 수로 풀어 넣는다). */
    public static RandomSource legacyRandom(long rawState) {
        return new net.minecraft.world.level.levelgen.LegacyRandomSource(rawState ^ 0x5DEECE66DL);
    }

    /** 서버 쪽 거절 → 플러그인에게 보이는 예외. */
    public static UnsupportedNmsCall refused(PortRefused e) {
        UnsupportedNmsCall u = new UnsupportedNmsCall(e.what(), e.reason());
        u.initCause(e);
        return u;
    }

    private static String typeOf(Object o) { return o == null ? "null" : o.getClass().getName(); }

    /** NMS 난수 → 다리 콜백. */
    record NmsRandom(RandomSource r) implements PortRandom {
        @Override public int nextInt() { return r.nextInt(); }

        @Override public int nextInt(int bound) { return r.nextInt(bound); }

        @Override public long nextLong() { return r.nextLong(); }

        @Override public float nextFloat() { return r.nextFloat(); }

        @Override public double nextDouble() { return r.nextDouble(); }

        @Override public boolean nextBoolean() { return r.nextBoolean(); }

        @Override public double nextGaussian() { return r.nextGaussian(); }
    }
}
