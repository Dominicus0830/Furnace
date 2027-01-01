// 블록 동작 코드가 쓰는 바닐라 Block 정적 도우미(updateOrDestroy·updateFromNeighbourShapes·지지 판정·태그·속성 접근).
package org.domi.furnace.server.block;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.block.Block")
public final class B {
    private B() {}

    public static final Blocks BLOCKS = Blocks.get();
    public static final BlockInfo INFO = BlockInfo.get();

    /** 상태의 블록 번호. */
    public static int block(int state) { return BLOCKS.blockOf(state); }

    private record IdEntry(String key, int id) {}

    /** 이름 → 번호 기억(X1): 상수 문자열로 부르는 곳이 많아 "minecraft:" 이어 붙이기·해시 조회를 매번 하지 않는다. 직접 사상 표라 덮어써도 틀린 답은 없다. */
    private static final IdEntry[] ID_CACHE = new IdEntry[2048];

    /** 블록 이름 → 번호(없으면 -1). */
    public static int id(String name) {
        int h = name.hashCode();
        int slot = (h ^ (h >>> 11)) & (ID_CACHE.length - 1);
        IdEntry e = ID_CACHE[slot];
        if (e != null && (e.key == name || e.key.equals(name))) return e.id;
        int id = BLOCKS.block(name.indexOf(':') < 0 ? "minecraft:" + name : name);
        ID_CACHE[slot] = new IdEntry(name, id);
        return id;
    }

    public static boolean is(int state, int block) { return BLOCKS.blockOf(state) == block; }

    public static boolean is(int state, String name) { return BLOCKS.blockOf(state) == id(name); }

    public static int defaultState(int block) { return BLOCKS.defaultState(block); }

    /** CraftEventFactory.handleBlockGrowEvent: 플러그인 BlockGrowEvent 가 허락하면 setBlock(flags) 하고 true. */
    public static boolean grow(BlockLevel level, Pos pos, int newState, int flags) {
        if (!level.gameEvents().blockGrow(level.dimension(), pos, level.getBlockState(pos), newState)) return false;
        level.setBlock(pos, newState, flags);
        return true;
    }

    /** CraftEventFactory.handleBlockFormEvent: 플러그인 BlockFormEvent 가 허락하면 setBlock(flags) 하고 true. */
    public static boolean form(BlockLevel level, Pos pos, int newState, int flags) {
        if (!level.gameEvents().blockForm(level.dimension(), pos, level.getBlockState(pos), newState)) return false;
        level.setBlock(pos, newState, flags);
        return true;
    }

    /** CraftEventFactory.handleBlockFormEvent(엔티티 판): {@link #form} 과 같고 만든 엔티티를 싣는다. */
    public static boolean formBy(BlockLevel level, Pos pos, int newState, org.domi.furnace.server.entity.Rider by) {
        if (!level.gameEvents().blockFormBy(level.dimension(), pos, level.getBlockState(pos), newState, by)) return false;
        level.setBlock(pos, newState, 3);
        return true;
    }

    /** CraftEventFactory.handleBlockSpreadEvent: 플러그인 BlockSpreadEvent 가 허락하면 setBlock(flags) 하고 true. */
    public static boolean spread(BlockLevel level, Pos source, Pos pos, int newState, int flags) {
        if (!level.gameEvents().blockSpread(level.dimension(), pos, source, level.getBlockState(pos), newState)) return false;
        level.setBlock(pos, newState, flags);
        return true;
    }

    /** CraftEventFactory.handleMoistureChangeEvent: 플러그인 MoistureChangeEvent 가 허락하는가(바꾸는 일은 부른 쪽이). */
    public static boolean moistureChange(BlockLevel level, Pos pos, int newState) {
        return level.gameEvents().blockMoistureChange(level.dimension(), pos, level.getBlockState(pos), newState);
    }

    /** CraftEventFactory.callBlockFadeEvent: 플러그인 BlockFadeEvent 가 허락하는가(바꾸는 일은 부른 쪽이). */
    public static boolean fade(BlockLevel level, Pos pos, int newState) {
        return level.gameEvents().blockFade(level.dimension(), pos, level.getBlockState(pos), newState);
    }

    /**
     * CraftEventFactory.callEntityChangeBlockEvent(who, pos, newState): 플러그인 EntityChangeBlockEvent 가 허락하는가(바꾸는 일은 부른 쪽이).
     * 구독자가 없으면 블록을 읽지 않고 곧바로 true.
     */
    public static boolean entityChange(BlockLevel level, org.domi.furnace.server.entity.Rider who, Pos pos, int newState) {
        return entityChange(level, who, pos, newState, false);
    }

    /** 미리 취소한 채로 묻는 판(Paper 가 게임 규칙 거짓을 cancelled 로 넘기는 자리): 구독자가 없으면 !cancelled. */
    public static boolean entityChange(BlockLevel level, org.domi.furnace.server.entity.Rider who, Pos pos, int newState, boolean cancelled) {
        var ev = level.gameEvents();
        if (!ev.wantsEntityChangeBlock()) return !cancelled;
        return ev.entityChangeBlock(level.dimension(), who, pos, level.getBlockState(pos), newState, cancelled);
    }

    /** 블록 행위자(플레이어 손잡이)판 — 행위자가 엔티티·플레이어가 아니면(시험용 가짜 등) 묻지 않고 true. */
    public static boolean entityChange(BlockLevel level, BlockActor actor, Pos pos, int newState) {
        return actor == null || !(actor.handle() instanceof org.domi.furnace.server.entity.Rider who) || entityChange(level, who, pos, newState, false);
    }

    /**
     * 몸으로 블록을 건드리기 직전(밟기·내려앉기·지나가기): 플레이어면 PlayerInteractEvent(PHYSICAL), 엔티티면 EntityInteractEvent. false 면 그 반응을 하지 않는다.
     */
    public static boolean physical(BlockLevel level, Object who, Pos pos, int state) {
        if (who instanceof org.domi.furnace.server.entity.Player p) return level.gameEvents().playerPhysicalInteract(p, pos, state);
        return !(who instanceof org.domi.furnace.server.entity.Entity e) || level.gameEvents().entityInteract(level.dimension(), e, pos);
    }

    /** 플레이어가 손으로 열매를 따기 직전(PlayerHarvestBlockEvent). 떨어뜨릴 것들, 취소면 null. 플레이어가 아니면 묻지 않는다. */
    public static java.util.List<org.domi.furnace.server.entity.ItemStack> harvest(BlockLevel level, BlockActor actor, Pos pos, org.domi.furnace.server.entity.ItemStack drop) {
        return actor != null && actor.handle() instanceof org.domi.furnace.server.entity.Player p
                ? level.gameEvents().harvestBlock(p, level.dimension(), pos, level.getBlockState(pos), java.util.List.of(drop)) : java.util.List.of(drop);
    }

    /** Paper 의 "state.getFluidState().createLegacyBlock()" — 블록을 없앨 때 이벤트에 알리는 새 상태(잠긴 블록이면 물, 아니면 공기). */
    public static int fluidLeftover(int state) { return Fluids.createLegacyBlock(behavior(state).getFluidState(state)); }

    public static int defaultState(String name) { return BLOCKS.defaultState(id(name)); }

    public static Prop prop(String name) { return BLOCKS.prop(name); }

    public static BlockBehavior behavior(int state) { return BlockBehaviors.of(state); }

    public static boolean isAir(int state) { return INFO.isAir(state); }

    // ------------------------------------------------------------------ 태그(바닐라 데이터 팩 블록 태그)

    /** 한 태그 표(데이터 팩 리로드마다 새 객체)에서 만든 태그별 블록 번호 표. 표가 바뀌면 통째로 새로 만든다. */
    private record TagCache(org.domi.furnace.server.net.registry.TagSet src, Map<String, boolean[]> byTag) {}

    private static volatile TagCache TAGS = new TagCache(null, new ConcurrentHashMap<>());

    /**
     * state.is(#tag) — 태그 이름은 "minecraft:..."(# 없이). 데이터 팩이 바꾼 블록 태그가 걸려 있으면 그것을 따른다(바닐라 BlockState.is 와 같다).
     * 데이터 팩 표가 없으면(데이터 팩 없이 도는 시험) jar 의 바닐라 태그. `/reload` 가 표 객체를 바꾸면 캐시가 다음 물음에서 새로 만들어진다.
     */
    public static boolean isTag(int state, String tag) {
        var live = org.domi.furnace.server.item.ItemContext.gameplayTags();
        TagCache c = TAGS;
        if (c.src != live) TAGS = c = new TagCache(live, new ConcurrentHashMap<>());
        boolean[] t = c.byTag.get(tag);
        if (t == null) {
            var src = c.src;
            t = c.byTag.computeIfAbsent(tag, k -> blockTagTable(src, k.indexOf(':') < 0 ? "minecraft:" + k : k));
        }
        return t[BLOCKS.blockOf(state)];
    }

    /** 태그 표 하나에서 한 태그의 "블록 번호 → 들어 있나" 표. 태그 표의 블록 숫자 id 는 블록 레지스트리 순서 = Blocks 의 블록 번호다(시험으로 보증). */
    private static boolean[] blockTagTable(org.domi.furnace.server.net.registry.TagSet src, String tag) {
        boolean[] arr = new boolean[BLOCKS.blockCount()];
        int[] ids = src.ids("minecraft:block", tag);
        if (ids == null) return arr; // 없는 태그 = 빈 태그(바닐라: 필수 참조가 빠진 태그는 로드되지 않아 아무것도 안 든 것과 같다)
        for (int b : ids) if (b >= 0 && b < arr.length) arr[b] = true;
        return arr;
    }

    // ------------------------------------------------------------------ 갱신(바닐라 Block 정적)

    /** Block.updateOrDestroy(old, new, level, pos, flags, recursionLeft). */
    public static void updateOrDestroy(int oldState, int newState, BlockLevel level, Pos pos, int flags, int recursionLeft) {
        if (newState != oldState) {
            if (INFO.isAir(newState)) level.destroyBlock(pos, (flags & BlockLevel.UPDATE_SUPPRESS_DROPS) == 0, null, recursionLeft);
            else level.setBlock(pos, newState, flags & ~BlockLevel.UPDATE_SUPPRESS_DROPS, recursionLeft);
        }
    }

    /** Block.updateFromNeighbourShapes(state, level, pos) — 모양 갱신 순서로 이웃마다 updateShape. */
    public static int updateFromNeighbourShapes(int state, BlockLevel level, Pos pos) {
        if ((BlockBehaviors.inert(state) & BlockBehaviors.SHAPE_INERT) != 0) return state;   // 이웃을 볼 것도 없다
        int s = state;
        for (int d : Dir.SHAPE_ORDER) {
            Pos n = pos.relative(d);
            s = behavior(s).updateShape(s, d, level.getBlockState(n), level, pos, n);
        }
        return s;
    }

    /** BlockState.updateNeighbourShapes(level, pos, flags, recursionLeft). */
    public static void updateNeighbourShapes(int state, BlockLevel level, Pos pos, int flags, int recursionLeft) {
        for (int d : Dir.SHAPE_ORDER) level.neighborShapeChanged(Dir.opposite(d), state, pos.relative(d), pos, flags, recursionLeft);
    }

    public static void updateNeighbourShapes(int state, BlockLevel level, Pos pos, int flags) {
        updateNeighbourShapes(state, level, pos, flags, BlockLevel.UPDATE_LIMIT);
    }

    // ------------------------------------------------------------------ 지지(바닐라 SupportType)

    public static boolean isFaceSturdy(int state, BlockLevel level, Pos pos, int dir, int type) {
        return behavior(state).isFaceSturdy(state, level, pos, dir, type);
    }

    public static boolean isFaceSturdy(int state, BlockLevel level, Pos pos, int dir) { return isFaceSturdy(state, level, pos, dir, BlockInfo.FULL); }

    /**
     * BlockState.entityCanStandOnFace(level, pos, entity, dir) = Block.isFaceFull(getCollisionShape(level, pos, CollisionContext.of(entity)), dir).
     * 지지 모양(isFaceSturdy)이 아니라 그 엔티티 문맥의 충돌 모양을 본다 — 잎(지지 모양 빔)·영혼 모래(충돌 14/16)·비계(위에 없으면 빔)에서 갈린다.
     */
    public static boolean entityCanStandOnFace(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Rider entity, int dir) {
        return behavior(state).getCollisionShape(state, level, pos, CollisionContext.of(entity)).isFaceFull(dir);
    }

    /** BlockState.entityCanStandOn(level, pos, entity): 윗면(entityCanStandOnFace UP). */
    public static boolean entityCanStandOn(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Rider entity) {
        return entityCanStandOnFace(state, level, pos, entity, Dir.UP);
    }

    /** Block.canSupportRigidBlock(level, pos) — 그 칸의 윗면이 RIGID. */
    public static boolean canSupportRigidBlock(BlockLevel level, Pos pos) {
        return isFaceSturdy(level.getBlockState(pos), level, pos, Dir.UP, BlockInfo.RIGID);
    }

    /** Block.canSupportCenter(level, pos, dir) — 아랫면이고 #unstable_bottom_center 면 거짓. */
    public static boolean canSupportCenter(BlockLevel level, Pos pos, int dir) {
        int s = level.getBlockState(pos);
        if (dir == Dir.DOWN && isTag(s, "minecraft:unstable_bottom_center")) return false;
        return isFaceSturdy(s, level, pos, dir, BlockInfo.CENTER);
    }

    /** BlockState.isSolidRender 근사: 투명하지 않은 완전한 블록(occlusion 모양이 꽉 참). */
    public static boolean isFullOcclusion(int state) { return INFO.occlusionShape(state).sameAs(Shape.BLOCK) && INFO.canOcclude(block(state)); }

    /** BlockState.isCollisionShapeFullBlock(빈 세계 기준). */
    public static boolean isCollisionShapeFullBlock(int state) { return INFO.collisionShape(state).sameAs(Shape.BLOCK); }

    /** Block.withPropertiesOf(state): 이 블록의 기본 상태에 state 의 같은 이름 속성 값을 옮긴다. */
    public static int withPropertiesOf(int block, int state) {
        int out = BLOCKS.defaultState(block);
        int from = BLOCKS.blockOf(state);
        for (Prop p : BLOCKS.propsOf(block)) {
            for (Prop q : BLOCKS.propsOf(from)) {
                if (q == p) {
                    out = p.with(out, p.valueName(state));
                    break;
                }
            }
        }
        return out;
    }

    /** Level.getTimeOfDay(1.0F) = DimensionType.timeOfDay(dayTime) — 네더·엔드는 고정 시각(18000·6000). */
    public static float timeOfDay(BlockLevel level) { return timeOfDay(level.dimensionType().fixedTime(), level.dayTime()); }

    /** DimensionType.timeOfDay(dayTime) — 고정 시각이 있으면(fixed >= 0) 그 값. */
    public static float timeOfDay(long fixed, long dayTime) {
        long t = fixed >= 0 ? fixed : dayTime;
        double d0 = t / 24000.0 - 0.25;
        d0 -= Math.floor(d0);
        double d1 = 0.5 - Math.cos(d0 * Math.PI) / 2.0;
        return (float) (d0 * 2.0 + d1) / 3.0F;
    }

    /** 아이템 이름 → ItemStack(count). */
    public static org.domi.furnace.server.entity.ItemStack stack(String item, int count) {
        return new org.domi.furnace.server.entity.ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", item), count);
    }

    /** 손에 든 것이 그 아이템인가(ItemStack.is(item)). */
    public static boolean holds(org.domi.furnace.server.entity.ItemStack s, String item) {
        return !s.isEmpty() && s.itemId() == org.domi.furnace.server.item.ItemContext.id("minecraft:item", item);
    }

    /** ItemStack.is(#아이템 태그). */
    public static boolean holdsTag(org.domi.furnace.server.entity.ItemStack s, String tag) {
        return !s.isEmpty() && org.domi.furnace.server.item.ItemContext.isInTag("minecraft:item", tag, s.itemId());
    }

    private static final int BARRIER = id("barrier"), CARVED_PUMPKIN = id("carved_pumpkin"), JACK_O_LANTERN = id("jack_o_lantern"),
            MELON = id("melon"), PUMPKIN = id("pumpkin");

    /** Block.isExceptionForConnection: 나뭇잎·차단벽·깎은 호박·잭오랜턴·수박·호박·셜커 상자에는 울타리·벽이 붙지 않는다. */
    public static boolean isExceptionForConnection(int state) {
        int b = block(state);
        return behavior(state) instanceof org.domi.furnace.server.block.types.LeavesBlock || b == BARRIER || b == CARVED_PUMPKIN
                || b == JACK_O_LANTERN || b == MELON || b == PUMPKIN || isTag(state, "minecraft:shulker_boxes");
    }

    /** BlockState.canBeReplaced(ctx). */
    public static boolean canBeReplaced(int state, PlaceContext ctx) { return behavior(state).canBeReplaced(state, ctx); }

    /** BlockState.canSurvive(level, pos). */
    public static boolean canSurvive(int state, BlockLevel level, Pos pos) { return behavior(state).canSurvive(state, level, pos); }

    /** 설치 칸에 물 원천이 있는가(getStateForPlacement 의 waterlogged = fluid.getType() == WATER). */
    public static boolean waterAt(PlaceContext ctx) { return Fluids.isWaterSource(ctx.level().getFluidState(ctx.clickedPos())); }

    /** updateShape 첫머리의 "물이 잠겨 있으면 물 틱 예약"(scheduleTick(pos, WATER, WATER.getTickDelay)). */
    public static void tickWaterlogged(int state, BlockLevel level, Pos pos) {
        if (BlockBehavior.WATERLOGGED.has(state) && BlockBehavior.WATERLOGGED.is(state)) level.scheduleFluidTick(pos, Fluids.T_WATER, Fluids.tickDelay(level, true));
    }

    /** level.getRandom().nextFloat() * 0.1F + 0.9F — 문·울타리 문 소리 높이. */
    public static float openPitch(BlockLevel level) { return level.random().nextFloat() * 0.1F + 0.9F; }

    /** BlockState.liquid(): 액체 블록(물·용암)인가. */
    public static boolean isLiquid(int state) { int b = block(state); return b == WATER || b == LAVA; }

    private static final int WATER = id("water"), LAVA = id("lava");

    /** BlockState.isSolid()(legacySolid). */
    public static boolean isSolid(int state) { return INFO.legacySolid(state); }

    /** 상태의 유체. */
    public static int fluid(int state) {
        int[] t = FLUID_TABLE;
        if (t == null) {
            t = new int[BLOCKS.stateCount()];
            for (int i = 0; i < t.length; i++) t[i] = behavior(i).getFluidState(i);
            FLUID_TABLE = t;
        }
        return t[state];
    }

    private static volatile int[] FLUID_TABLE;   // 상태별 유체 표 — 모든 getFluidState 가 상태만의 함수라 첫 호출에 한 번 채운다(T-050)
}
