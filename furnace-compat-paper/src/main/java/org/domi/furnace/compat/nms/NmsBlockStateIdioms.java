package org.domi.furnace.compat.nms;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.domi.furnace.compat.nms.link.LinkIdiom;

/**
 * T-263 S4 블록 상태 관용구(설계 3.2 G1). 바닐라 블록 클래스에서 같은 모양으로 반복되는 짧은 몸통 — 받은 상태의 속성 하나를 읽거나 바꾸고
 * 다른 인자·받는 쪽은 쓰지 않는 것 — 을 한 번 구현한다. 블록 상태는 바뀌지 않는 값이라 검사는 pure.
 *
 * <p>연결 엔진은 [받는 쪽(인스턴스 멤버)] + 줄의 값 + 멤버 인자를 그대로 넘기므로, 멤버 인자 꼴마다 겹침을 둔다(같은 이름의 겹침 중 꼭 하나만 맞는다):
 * 인스턴스 (상태) · (상태, x, y) · (상태, x, y, z) · (x, y, 상태), 정적 (상태). 상태가 아닌 인자는 바닐라 몸통이 쓰지 않으므로 받기만 한다.
 * 속성 값 형식(정수·참거짓)과 반환 형식은 추론기가 바닐라 몸통의 형 변환 명령으로 맞춘 것만 잇는다. 관용구는 손 코드라 독립 검토를 받는다(결정 D2).
 * 상태 정의({@code createBlockStateDefinition(builder)} = {@code builder.add(P1…Pn)})는 {@code block-state-define} — 받은 Builder 만 바꾼다.
 * 모양 표 찾기({@code block-shape-map/array/pick})는 받은 상태의 속성으로 블록 클래스의 모양 정적 표(S5 가 채운 값)를 고른다.
 * {@code block-shape-empty/full} 은 {@code Shapes.empty()/block()} 그 객체를 돌려준다(상수 — 받은 상태는 쓰지 않는다).
 * 이웃 읽기({@code block-neighbor-…}·{@code block-back-solid})는 넘어온 블록 읽기 인자로 위·아래(또는 상태의 방향 뒤) 블록 하나를 읽는다 — read=any
 * (읽기 인자가 스스로 규칙을 지킨다). 멤버 인자 꼴: (상태, 읽기, 위치) · (읽기, 위치, 상태) · 상태 없이 (읽기, 위치)(인스턴스·정적).
 * 태그({@code block-state-tag}·{@code block-neighbor-tag})는 서버가 실은 블록 태그를 읽는다.
 */
public final class NmsBlockStateIdioms {

    private NmsBlockStateIdioms() {}

    // ── return state.getValue(P) (반환 형식으로의 형 변환·풀기는 연결 몸통이 바닐라와 같이 한다) ──

    @LinkIdiom(value = "block-state-get", check = "pure")
    public static Object get(Object self, Property<?> p, BlockState s) { return s.getValue(p); }

    @LinkIdiom(value = "block-state-get", check = "pure")
    public static Object get(Object self, Property<?> p, BlockState s, Object a, Object b) { return s.getValue(p); }

    @LinkIdiom(value = "block-state-get", check = "pure")
    public static Object get(Object self, Property<?> p, BlockState s, Object a, Object b, Object c) { return s.getValue(p); }

    @LinkIdiom(value = "block-state-get", check = "pure")
    public static Object get(Property<?> p, BlockState s) { return s.getValue(p); }

    // ── return state.is(BlockTags.T) (블록 태그 — 서버가 실은 태그) ──

    @LinkIdiom(value = "block-state-tag", check = "pure")
    public static boolean tag(Object self, TagKey<Block> t, BlockState s) { return s.is(t); }

    @LinkIdiom(value = "block-state-tag", check = "pure")
    public static boolean tag(Object self, TagKey<Block> t, BlockState s, Object a, Object b) { return s.is(t); }

    @LinkIdiom(value = "block-state-tag", check = "pure")
    public static boolean tag(Object self, TagKey<Block> t, BlockState s, Object a, Object b, Object c) { return s.is(t); }

    @LinkIdiom(value = "block-state-tag", check = "pure")
    public static boolean tag(TagKey<Block> t, BlockState s) { return s.is(t); }

    // ── return state.getValue(P) ? a : b (참거짓 속성 → 정수) ──

    @LinkIdiom(value = "block-state-pick-int", check = "pure")
    public static int pick(Object self, Property<Boolean> p, int ifTrue, int ifFalse, BlockState s) { return s.getValue(p) ? ifTrue : ifFalse; }

    @LinkIdiom(value = "block-state-pick-int", check = "pure")
    public static int pick(Object self, Property<Boolean> p, int ifTrue, int ifFalse, BlockState s, Object a, Object b) { return s.getValue(p) ? ifTrue : ifFalse; }

    @LinkIdiom(value = "block-state-pick-int", check = "pure")
    public static int pick(Object self, Property<Boolean> p, int ifTrue, int ifFalse, BlockState s, Object a, Object b, Object c) {
        return s.getValue(p) ? ifTrue : ifFalse;
    }

    // ── return !state.getValue(P) ──

    @LinkIdiom(value = "block-state-not", check = "pure")
    public static boolean not(Object self, Property<Boolean> p, BlockState s) { return !s.getValue(p); }

    @LinkIdiom(value = "block-state-not", check = "pure")
    public static boolean not(Object self, Property<Boolean> p, BlockState s, Object a, Object b) { return !s.getValue(p); }

    @LinkIdiom(value = "block-state-not", check = "pure")
    public static boolean not(Object self, Property<Boolean> p, Object a, Object b, BlockState s) { return !s.getValue(p); }

    @LinkIdiom(value = "block-state-not", check = "pure")
    public static boolean not(Property<Boolean> p, BlockState s) { return !s.getValue(p); }

    // ── return state.getValue(P) <관계> n (정수 속성) ──

    @LinkIdiom(value = "block-state-int-lt", check = "pure")
    public static boolean lt(Object self, Property<Integer> p, int n, BlockState s) { return s.getValue(p) < n; }

    @LinkIdiom(value = "block-state-int-lt", check = "pure")
    public static boolean lt(Object self, Property<Integer> p, int n, Object a, Object b, BlockState s) { return s.getValue(p) < n; }

    @LinkIdiom(value = "block-state-int-lt", check = "pure")
    public static boolean lt(Property<Integer> p, int n, BlockState s) { return s.getValue(p) < n; }

    @LinkIdiom(value = "block-state-int-eq", check = "pure")
    public static boolean eq(Object self, Property<Integer> p, int n, BlockState s) { return s.getValue(p) == n; }

    @LinkIdiom(value = "block-state-int-eq", check = "pure")
    public static boolean eq(Property<Integer> p, int n, BlockState s) { return s.getValue(p) == n; }

    @LinkIdiom(value = "block-state-int-ne", check = "pure")
    public static boolean ne(Object self, Property<Integer> p, int n, Object a, Object b, BlockState s) { return s.getValue(p) != n; }

    // ── return state.setValue(P, …) · state.cycle(P) ──

    /** {@code state.setValue(P, 인자)} — 원시 인자는 연결 몸통이 바닐라와 같이 박싱해 넘긴다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    @LinkIdiom(value = "block-state-set", check = "pure")
    public static BlockState set(Object self, Property p, BlockState s, Object value) { return s.setValue(p, (Comparable) value); }

    @LinkIdiom(value = "block-state-set-int", check = "pure")
    public static BlockState setInt(Object self, Property<Integer> p, int value, BlockState s) { return s.setValue(p, value); }

    /** {@code state.cycle(P)} — 두 번째 인자(난수원)는 바닐라 몸통이 쓰지 않는다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    @LinkIdiom(value = "block-state-cycle", check = "pure")
    public static BlockState cycle(Object self, Property p, BlockState s, Object random) { return s.cycle(p); }

    // ── builder.add(P1, …, Pn) — createBlockStateDefinition(상태 정의). 속성 수마다 겹침(LinkInfer.DEFINE_MAX 까지) ──

    // ── 상수 모양: Shapes.empty() · Shapes.block() ──

    @LinkIdiom(value = "block-shape-empty", check = "pure")
    public static VoxelShape shapeEmpty(Object self, BlockState s) { return Shapes.empty(); }

    @LinkIdiom(value = "block-shape-empty", check = "pure")
    public static VoxelShape shapeEmpty(Object self, BlockState s, Object a, Object b) { return Shapes.empty(); }

    @LinkIdiom(value = "block-shape-empty", check = "pure")
    public static VoxelShape shapeEmpty(Object self, BlockState s, Object a, Object b, Object c) { return Shapes.empty(); }

    @LinkIdiom(value = "block-shape-empty", check = "pure")
    public static VoxelShape shapeEmpty(BlockState s) { return Shapes.empty(); }

    @LinkIdiom(value = "block-shape-full", check = "pure")
    public static VoxelShape shapeFull(Object self, BlockState s) { return Shapes.block(); }

    @LinkIdiom(value = "block-shape-full", check = "pure")
    public static VoxelShape shapeFull(Object self, BlockState s, Object a, Object b) { return Shapes.block(); }

    @LinkIdiom(value = "block-shape-full", check = "pure")
    public static VoxelShape shapeFull(Object self, BlockState s, Object a, Object b, Object c) { return Shapes.block(); }

    @LinkIdiom(value = "block-shape-full", check = "pure")
    public static VoxelShape shapeFull(BlockState s) { return Shapes.block(); }

    // ── 이웃 블록 읽기: level.getBlockState(pos.relative(D)).isSolid()/isAir() · getFluidState(…).isEmpty() · 상태 방향 뒤 isSolid ──

    @LinkIdiom(value = "block-neighbor-solid", check = "read=any")
    public static boolean neighborSolid(Object self, Direction d, BlockState s, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).isSolid(); }

    @LinkIdiom(value = "block-neighbor-solid", check = "read=any")
    public static boolean neighborSolid(Object self, Direction d, BlockGetter l, BlockPos p, BlockState s) { return l.getBlockState(p.relative(d)).isSolid(); }

    @LinkIdiom(value = "block-neighbor-air", check = "read=any")
    public static boolean neighborAir(Object self, Direction d, BlockState s, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).isAir(); }

    @LinkIdiom(value = "block-neighbor-air", check = "read=any")
    public static boolean neighborAir(Object self, Direction d, BlockGetter l, BlockPos p, BlockState s) { return l.getBlockState(p.relative(d)).isAir(); }

    // 태그 읽기: 시험 서버·실서버가 실은 블록 태그(정답기는 바닐라 쪽에 바닐라 팩 태그를 묶고 두 쪽 태그가 같은지 먼저 견준다)
    @LinkIdiom(value = "block-neighbor-tag", check = "read=any")
    public static boolean neighborTag(Object self, Direction d, TagKey<Block> t, BlockState s, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).is(t); }

    @LinkIdiom(value = "block-neighbor-tag", check = "read=any")
    public static boolean neighborTag(Object self, Direction d, TagKey<Block> t, BlockGetter l, BlockPos p, BlockState s) { return l.getBlockState(p.relative(d)).is(t); }

    @LinkIdiom(value = "block-neighbor-fluid-empty", check = "read=any")
    public static boolean neighborFluidEmpty(Object self, Direction d, BlockState s, BlockGetter l, BlockPos p) { return l.getFluidState(p.relative(d)).isEmpty(); }

    @LinkIdiom(value = "block-neighbor-fluid-empty", check = "read=any")
    public static boolean neighborFluidEmpty(Object self, Direction d, BlockGetter l, BlockPos p, BlockState s) { return l.getFluidState(p.relative(d)).isEmpty(); }

    // 상태 인자 없는 꼴: 인스턴스 (읽기, 위치) · 정적 (읽기, 위치)

    @LinkIdiom(value = "block-neighbor-solid", check = "read=any")
    public static boolean neighborSolid(Object self, Direction d, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).isSolid(); }

    @LinkIdiom(value = "block-neighbor-solid", check = "read=any")
    public static boolean neighborSolid(Direction d, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).isSolid(); }

    @LinkIdiom(value = "block-neighbor-air", check = "read=any")
    public static boolean neighborAir(Object self, Direction d, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).isAir(); }

    @LinkIdiom(value = "block-neighbor-air", check = "read=any")
    public static boolean neighborAir(Direction d, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).isAir(); }

    @LinkIdiom(value = "block-neighbor-fluid-empty", check = "read=any")
    public static boolean neighborFluidEmpty(Object self, Direction d, BlockGetter l, BlockPos p) { return l.getFluidState(p.relative(d)).isEmpty(); }

    @LinkIdiom(value = "block-neighbor-fluid-empty", check = "read=any")
    public static boolean neighborFluidEmpty(Direction d, BlockGetter l, BlockPos p) { return l.getFluidState(p.relative(d)).isEmpty(); }

    @LinkIdiom(value = "block-neighbor-tag", check = "read=any")
    public static boolean neighborTag(Object self, Direction d, TagKey<Block> t, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).is(t); }

    @LinkIdiom(value = "block-neighbor-tag", check = "read=any")
    public static boolean neighborTag(Direction d, TagKey<Block> t, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(d)).is(t); }

    @LinkIdiom(value = "block-back-solid", check = "read=any")
    public static boolean backSolid(Object self, Property<Direction> f, BlockState s, BlockGetter l, BlockPos p) { return l.getBlockState(p.relative(s.getValue(f).getOpposite())).isSolid(); }

    @LinkIdiom(value = "block-back-solid", check = "read=any")
    public static boolean backSolid(Object self, Property<Direction> f, BlockGetter l, BlockPos p, BlockState s) { return l.getBlockState(p.relative(s.getValue(f).getOpposite())).isSolid(); }

    // ── 모양 표 찾기: F.get(state.getValue(P)) · F[state.getValue(P)] · state.getValue(P) ? A : B ──

    @LinkIdiom(value = "block-shape-map", check = "pure")
    public static VoxelShape shapeMap(Object self, Map<?, VoxelShape> f, Property<?> p, BlockState s) { return f.get(s.getValue(p)); }

    @LinkIdiom(value = "block-shape-map", check = "pure")
    public static VoxelShape shapeMap(Object self, Map<?, VoxelShape> f, Property<?> p, BlockState s, Object a, Object b) { return f.get(s.getValue(p)); }

    @LinkIdiom(value = "block-shape-map", check = "pure")
    public static VoxelShape shapeMap(Object self, Map<?, VoxelShape> f, Property<?> p, BlockState s, Object a, Object b, Object c) { return f.get(s.getValue(p)); }

    @LinkIdiom(value = "block-shape-map", check = "pure")
    public static VoxelShape shapeMap(Map<?, VoxelShape> f, Property<?> p, BlockState s) { return f.get(s.getValue(p)); }

    @LinkIdiom(value = "block-shape-array", check = "pure")
    public static VoxelShape shapeArray(Object self, VoxelShape[] f, Property<Integer> p, BlockState s) { return f[s.getValue(p)]; }

    @LinkIdiom(value = "block-shape-array", check = "pure")
    public static VoxelShape shapeArray(Object self, VoxelShape[] f, Property<Integer> p, BlockState s, Object a, Object b) { return f[s.getValue(p)]; }

    @LinkIdiom(value = "block-shape-array", check = "pure")
    public static VoxelShape shapeArray(Object self, VoxelShape[] f, Property<Integer> p, BlockState s, Object a, Object b, Object c) { return f[s.getValue(p)]; }

    @LinkIdiom(value = "block-shape-array", check = "pure")
    public static VoxelShape shapeArray(VoxelShape[] f, Property<Integer> p, BlockState s) { return f[s.getValue(p)]; }

    @LinkIdiom(value = "block-shape-pick", check = "pure")
    public static VoxelShape shapePick(Object self, Property<Boolean> p, VoxelShape ifTrue, VoxelShape ifFalse, BlockState s) { return s.getValue(p) ? ifTrue : ifFalse; }

    @LinkIdiom(value = "block-shape-pick", check = "pure")
    public static VoxelShape shapePick(Object self, Property<Boolean> p, VoxelShape ifTrue, VoxelShape ifFalse, BlockState s, Object a, Object b) { return s.getValue(p) ? ifTrue : ifFalse; }

    @LinkIdiom(value = "block-shape-pick", check = "pure")
    public static VoxelShape shapePick(Object self, Property<Boolean> p, VoxelShape ifTrue, VoxelShape ifFalse, BlockState s, Object a, Object b, Object c) { return s.getValue(p) ? ifTrue : ifFalse; }

    @LinkIdiom(value = "block-shape-pick", check = "pure")
    public static VoxelShape shapePick(Property<Boolean> p, VoxelShape ifTrue, VoxelShape ifFalse, BlockState s) { return s.getValue(p) ? ifTrue : ifFalse; }

    @LinkIdiom(value = "block-state-define", check = "pure")
    public static void define(Object self, Property<?> p1, StateDefinition.Builder<?, ?> b) { b.add(p1); }

    @LinkIdiom(value = "block-state-define", check = "pure")
    public static void define(Object self, Property<?> p1, Property<?> p2, StateDefinition.Builder<?, ?> b) { b.add(p1, p2); }

    @LinkIdiom(value = "block-state-define", check = "pure")
    public static void define(Object self, Property<?> p1, Property<?> p2, Property<?> p3, StateDefinition.Builder<?, ?> b) { b.add(p1, p2, p3); }

    @LinkIdiom(value = "block-state-define", check = "pure")
    public static void define(Object self, Property<?> p1, Property<?> p2, Property<?> p3, Property<?> p4, StateDefinition.Builder<?, ?> b) { b.add(p1, p2, p3, p4); }

    @LinkIdiom(value = "block-state-define", check = "pure")
    public static void define(Object self, Property<?> p1, Property<?> p2, Property<?> p3, Property<?> p4, Property<?> p5, StateDefinition.Builder<?, ?> b) { b.add(p1, p2, p3, p4, p5); }

    @LinkIdiom(value = "block-state-define", check = "pure")
    public static void define(Object self, Property<?> p1, Property<?> p2, Property<?> p3, Property<?> p4, Property<?> p5, Property<?> p6, StateDefinition.Builder<?, ?> b) { b.add(p1, p2, p3, p4, p5, p6); }

    @LinkIdiom(value = "block-state-define", check = "pure")
    public static void define(Object self, Property<?> p1, Property<?> p2, Property<?> p3, Property<?> p4, Property<?> p5, Property<?> p6, Property<?> p7, StateDefinition.Builder<?, ?> b) { b.add(p1, p2, p3, p4, p5, p6, p7); }

    @LinkIdiom(value = "block-state-define", check = "pure")
    public static void define(Object self, Property<?> p1, Property<?> p2, Property<?> p3, Property<?> p4, Property<?> p5, Property<?> p6, Property<?> p7, Property<?> p8, StateDefinition.Builder<?, ?> b) { b.add(p1, p2, p3, p4, p5, p6, p7, p8); }
}
