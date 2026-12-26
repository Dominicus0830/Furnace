// 블록 번호 → 동작(바닐라 블록 클래스 이식). 정의 종류(definition.type)마다 생성자를 등록하고, 등록이 없으면 기본 동작.
package org.domi.furnace.server.block;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntFunction;

public final class BlockBehaviors {
    private BlockBehaviors() {}

    private static final Map<String, IntFunction<BlockBehavior>> FACTORIES = new HashMap<>();
    private static volatile BlockBehavior[] byBlock;
    /** 상태별 이웃 반응 없음 표({@link #SHAPE_INERT}·{@link #NEIGHBOR_INERT}·{@link #PLACE_INERT}). byBlock 보다 먼저 채운다. */
    private static byte[] inert;

    /** updateShape·updateIndirectNeighbourShapes 를 재정의하지 않은 블록: 이웃 모양이 바뀌어도 자기 상태 그대로고 아무 일도 하지 않는다. */
    public static final int SHAPE_INERT = 1;
    /** neighborChanged 를 재정의하지 않은 블록: 이웃 갱신을 받아도 아무 일도 하지 않는다. */
    public static final int NEIGHBOR_INERT = 2;
    /** onPlace 를 재정의하지 않은 블록: 놓여도 아무 일도 하지 않는다. */
    public static final int PLACE_INERT = 4;

    /** 정의 종류(예 "minecraft:stair")에 동작 생성자를 등록한다. */
    static void register(String type, IntFunction<BlockBehavior> factory) { FACTORIES.put(type, factory); }

    private static BlockBehavior[] table() {
        BlockBehavior[] t = byBlock;
        if (t == null) {
            synchronized (BlockBehaviors.class) {
                if (byBlock == null) {
                    org.domi.furnace.server.block.types.Registry.registerAll();
                    Blocks b = Blocks.get();
                    BlockBehavior[] arr = new BlockBehavior[b.blockCount()];
                    for (int i = 0; i < arr.length; i++) {
                        IntFunction<BlockBehavior> f = FACTORIES.get(b.type(i));
                        arr[i] = f != null ? f.apply(i) : new BlockBehavior(i);
                    }
                    inert = inertTable(arr);
                    byBlock = arr;
                    installRandomTicking(arr);
                }
                t = byBlock;
            }
        }
        return t;
    }

    /**
     * 상태별 무작위 틱 표(BlockState.isRandomlyTicking — 블록이 무작위 틱 받거나 그 유체(용암)가 받으면)를 청크 섹션에 건다.
     * 섹션은 이 표로 무작위 틱 받는 칸 수를 센다.
     */
    private static void installRandomTicking(BlockBehavior[] arr) {
        Blocks b = Blocks.get();
        boolean[] t = new boolean[b.stateCount()], present = new boolean[t.length], lava = new boolean[t.length];
        for (int s = 0; s < t.length; s++) {
            BlockBehavior beh = arr[b.blockOf(s)];
            int f = beh.getFluidState(s);
            t[s] = beh.isRandomlyTicking(s) || Fluids.isLava(f);
            present[s] = !Fluids.isEmpty(f);
            lava[s] = Fluids.isLava(f);
        }
        org.domi.furnace.server.world.ChunkSection.fluidTables(present, lava);
        org.domi.furnace.server.world.ChunkSection.randomTickingTable(t);
    }

    private static byte[] inertTable(BlockBehavior[] arr) {
        Blocks b = Blocks.get();
        Map<Class<?>, Byte> byClass = new HashMap<>();
        byte[] out = new byte[b.stateCount()];
        for (int s = 0; s < out.length; s++) {
            out[s] = byClass.computeIfAbsent(arr[b.blockOf(s)].getClass(), c -> (byte) (
                    (overrides(c, "updateShape") || overrides(c, "updateIndirectNeighbourShapes") ? 0 : SHAPE_INERT)
                    | (overrides(c, "neighborChanged") ? 0 : NEIGHBOR_INERT)
                    | (overrides(c, "onPlace") ? 0 : PLACE_INERT)));
        }
        return out;
    }

    /** c 나 그 윗 클래스(BlockBehavior 앞까지)가 이 이름의 메서드를 갖는가 — 인자가 다른 것도 있다고 본다(안전한 쪽). */
    private static boolean overrides(Class<?> c, String method) {
        for (Class<?> k = c; k != BlockBehavior.class; k = k.getSuperclass()) {
            for (var m : k.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        }
        return false;
    }

    /** 이 상태 블록의 이웃 반응 없음 표시(바닐라 블록 동작 기준 — 사용자 블록·블록 걸개·이벤트는 부르는 쪽이 따로 본다). */
    public static int inert(int state) {
        if (byBlock == null) table();
        return inert[state];
    }

    /** 상태의 블록 동작. */
    public static BlockBehavior of(int state) { return table()[Blocks.get().blockOf(state)]; }

    public static BlockBehavior ofBlock(int block) { return table()[block]; }

    /**
     * 그 칸의 동작: 등록된 사용자 블록(공개 API CustomBlocks)이면 그 칸에 묶인 동작, 아니면 {@link #of}. 칸에 따라 반응이 갈리는 자리(쓰기·이웃·틱·
     * 상호작용·부수기·드롭)가 쓴다. 등록이 없으면 volatile 읽기 하나로 of 와 같다.
     */
    public static BlockBehavior at(BlockLevel level, Pos pos, int state) {
        CustomBlockHooks.Handler h = CustomBlockHooks.get();
        if (h == null || !h.carrier(state)) return of(state);
        CustomBlockEntry e = level.customBlockAt(pos);
        BlockBehavior b = e == null ? null : h.behavior(e, state);
        return b != null ? b : of(state);
    }

    /** 그 칸이 등록된 사용자 블록인가(피스톤·엔더맨처럼 칸을 옮기는 쪽이 건너뛴다). */
    public static boolean isCustomAt(BlockLevel level, Pos pos, int state) {
        CustomBlockHooks.Handler h = CustomBlockHooks.get();
        if (h == null || !h.carrier(state)) return false;
        CustomBlockEntry e = level.customBlockAt(pos);
        return e != null && h.behavior(e, state) != null;
    }

    /** 등록된 정의 종류 수(진행 확인용). */
    /** 표의 종류 이름에 동작이 등록돼 있는지(시험용). */
    public static boolean isRegistered(String type) { table(); return FACTORIES.containsKey(type); }

    public static int registeredTypes() {
        table();
        return FACTORIES.size();
    }
}
