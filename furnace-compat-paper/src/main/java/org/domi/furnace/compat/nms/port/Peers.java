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

    /**
     * entity 받는 쪽: 월드에 있는 엔티티의 Furnace 핸들(서버가 그 주인 스레드에서 서버 엔티티를 찾는다). 아직 월드에 없는 엔티티는 서버 엔티티가 없어
     * (넣을 때 서버가 만든다) 정직하게 UnsupportedNmsCall.
     */
    public static org.domi.furnace.api.entity.Entity entity(Object self, String what) {
        if (self instanceof net.minecraft.world.entity.Entity e) {
            org.domi.furnace.api.entity.Entity h = e.furnaceHandleOrNull();
            if (h != null) return h;
            throw new UnsupportedNmsCall(what, "the entity is not in a world yet (created with EntityType#create and not added)");
        }
        if (self == null) throw new NullPointerException(what + ": entity is null");
        throw new UnsupportedNmsCall(what, "the receiver is not an entity: " + typeOf(self));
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
