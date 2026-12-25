// 유체 예약 틱·흐름(바닐라 FlowingFluid + WaterFluid·LavaFluid). 물·용암 한 갈래(원천·흐름)를 water 플래그로 고른다.
// 새 양 계산(getNewLiquid)·아래로/옆으로 퍼지기·구멍 찾기(getSlopeDistance)·벽 통과(mergedFaceOccludes)·담을 수 있는 블록(canHoldFluid)·
// 용암이 물을 만나 돌이 되기·물이 부수는 블록 드롭·용암 무작위 틱(불 번지기)까지 바닐라 순서 그대로.
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.types.BaseFireBlock;
import org.domi.furnace.server.block.types.DoorBlock;
import org.domi.furnace.server.block.types.LiquidBlock;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort({
    "net.minecraft.world.level.material.FlowingFluid",
    "net.minecraft.world.level.material.WaterFluid",
    "net.minecraft.world.level.material.LavaFluid"
})
public final class FluidTicker {

    private FluidTicker() {}

    private static final int LADDER = B.id("ladder"), SUGAR_CANE = B.id("sugar_cane"), BUBBLE_COLUMN = B.id("bubble_column"),
            NETHER_PORTAL = B.id("nether_portal"), END_PORTAL = B.id("end_portal"), END_GATEWAY = B.id("end_gateway"),
            STRUCTURE_VOID = B.id("structure_void"), STONE = B.id("stone");
    /** 옆으로 퍼질 때 결과를 적용하는 순서 — EnumMap(Direction) 순회 = 서수 순서. */
    private static final int[] SPREAD_APPLY_ORDER = {Dir.NORTH, Dir.SOUTH, Dir.WEST, Dir.EAST};

    // ------------------------------------------------------------------ 갈래별 값(WaterFluid·LavaFluid)

    /** getType().isSame(this): 같은 갈래(물/흐르는 물, 용암/흐르는 용암)인가. */
    private static boolean same(int fluid, boolean water) { return water ? Fluids.isWater(fluid) : Fluids.isLava(fluid); }

    static int flowingType(boolean water) { return water ? Fluids.T_FLOWING_WATER : Fluids.T_FLOWING_LAVA; }

    private static int source(boolean water) { return water ? Fluids.WATER_SOURCE : Fluids.LAVA_SOURCE; }

    /** getDropOff: 물 1, 용암 2(울트라웜 1). */
    private static int dropOff(BlockLevel level, boolean water) { return water || level.ultraWarm() ? 1 : 2; }

    /** getSlopeFindDistance: 물 4, 용암 2(울트라웜 4). */
    /** 구멍 찾는 거리의 최댓값(물, 울트라웜의 용암). SpreadCache 범위가 여기서 나온다. */
    static final int MAX_SLOPE_FIND = 4;

    static int slopeFindDistance(BlockLevel level, boolean water) { return water || level.ultraWarm() ? MAX_SLOPE_FIND : 2; }

    /** canConvertToSource: waterSourceConversion / lavaSourceConversion. */
    private static boolean canConvertToSource(BlockLevel level, boolean water) {
        return level.gameRule(water ? "waterSourceConversion" : "lavaSourceConversion");
    }

    private static int tickDelay(BlockLevel level, boolean water) { return water ? 5 : level.ultraWarm() ? 10 : 30; }

    /** isSourceBlockOfThisType. */
    private static boolean isSourceOfThisType(int fluid, boolean water) { return same(fluid, water) && Fluids.isSource(fluid); }

    /** FluidState.getHeight(level, pos): 위 칸이 같은 갈래면 1, 아니면 양 / 9. */
    public static float height(int fluid, BlockLevel level, Pos pos) {
        if (Fluids.isEmpty(fluid)) return 0.0F;
        boolean water = Fluids.isWater(fluid);
        return same(level.getFluidState(pos.above()), water) ? 1.0F : ownHeight(fluid);
    }

    /** getOwnHeight: 양 / 9. */
    public static float ownHeight(int fluid) { return Fluids.isEmpty(fluid) ? 0.0F : Fluids.amount(fluid) / 9.0F; }

    /** 수평 방향 순회 순서(Direction.Plane.HORIZONTAL): 북·동·남·서. */
    private static final int[] HORIZONTAL_PLANE = {Dir.NORTH, Dir.EAST, Dir.SOUTH, Dir.WEST};
    private static final int ICE = B.id("ice"), FROSTED_ICE = B.id("frosted_ice");

    /**
     * FlowingFluid.getFlow(level, pos, state): 이웃과의 높이 차로 만든 흐름 방향(단위 벡터 {x, y, z}). 떨어지는 유체 옆에
     * 막힌 면이 있으면 아래로(-6) 기울인다. 엔티티를 미는 데 쓴다.
     */
    public static double[] flow(BlockLevel level, Pos pos, int fluid) {
        if (Fluids.isEmpty(fluid)) return new double[3];
        boolean water = Fluids.isWater(fluid);
        float own = ownHeight(fluid);
        double dx = 0.0, dz = 0.0;
        for (int dir : HORIZONTAL_PLANE) {
            Pos n = pos.relative(dir);
            int nf = level.getFluidState(n);
            if (!affectsFlow(nf, water)) continue;
            float f = ownHeight(nf);
            float g = 0.0F;
            if (f == 0.0F) {
                if (!BlockInfo.get().blocksMotion(level.getBlockState(n))) {
                    int bf = level.getFluidState(n.below());
                    if (affectsFlow(bf, water)) {
                        f = ownHeight(bf);
                        if (f > 0.0F) g = own - (f - 0.8888889F);
                    }
                }
            } else if (f > 0.0F) {
                g = own - f;
            }
            if (g != 0.0F) {
                dx += (double) ((float) Dir.DX[dir] * g);
                dz += (double) ((float) Dir.DZ[dir] * g);
            }
        }
        double[] v = {dx, 0.0, dz};
        if (Fluids.falling(fluid)) {
            for (int dir : HORIZONTAL_PLANE) {
                Pos n = pos.relative(dir);
                if (isSolidFace(level, n, dir, water) || isSolidFace(level, n.above(), dir, water)) {
                    v = normalize(v);
                    v[1] += -6.0;
                    break;
                }
            }
        }
        return normalize(v);
    }

    /** affectsFlow: 비었거나 같은 갈래. */
    private static boolean affectsFlow(int fluid, boolean water) { return Fluids.isEmpty(fluid) || same(fluid, water); }

    /** FlowingFluid.isSolidFace(level, pos, dir). */
    private static boolean isSolidFace(BlockLevel level, Pos pos, int dir, boolean water) {
        int s = level.getBlockState(pos);
        if (same(level.getFluidState(pos), water)) return false;
        if (dir == Dir.UP) return true;
        int b = B.block(s);
        if (b == ICE || b == FROSTED_ICE) return false;
        return B.isFaceSturdy(s, level, pos, dir);
    }

    /** Vec3.normalize: 길이가 1e-4 보다 작으면 0. */
    private static double[] normalize(double[] v) {
        double d = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return d < 1.0E-4 ? new double[3] : new double[] {v[0] / d, v[1] / d, v[2] / d};
    }

    // ------------------------------------------------------------------ 예약 틱(FlowingFluid.tick)

    public static void tick(BlockLevel level, Pos pos, int fluidState) {
        if (Fluids.isEmpty(fluidState)) return;
        boolean water = Fluids.isWater(fluidState);
        int bs = level.getBlockState(pos);
        if (!Fluids.isSource(fluidState)) {
            int newFluid = getNewLiquid(level, pos, bs, water);
            int delay = spreadDelay(level, pos, fluidState, newFluid, water);
            if (newFluid != fluidState) {   // 빈 유체면 공기로
                fluidState = newFluid;
                bs = level.gameEvents().fluidLevelChange(level.dimension(), pos, Fluids.isEmpty(newFluid) ? B.defaultState("minecraft:air") : Fluids.createLegacyBlock(newFluid));
                if (bs < 0) return;
                level.setBlock(pos, bs, 3);
                if (!Fluids.isEmpty(newFluid)) level.scheduleFluidTick(pos, Fluids.type(newFluid), delay);
            }
        }
        spread(level, pos, bs, fluidState, water);   // 이웃 갱신이 그 칸을 바꿨어도 방금 놓은 상태로 퍼진다
    }

    /** getSpreadDelay: 물은 늘 5. 용암은 새 높이가 더 높아질 때 3/4 확률로 4배(level.getRandom). */
    private static int spreadDelay(BlockLevel level, Pos pos, int cur, int next, boolean water) {
        int delay = tickDelay(level, water);
        if (!water && !Fluids.isEmpty(cur) && !Fluids.isEmpty(next) && !Fluids.falling(cur) && !Fluids.falling(next)
                && height(next, level, pos) > height(cur, level, pos) && level.random().nextInt(4) != 0) {
            delay *= 4;
        }
        return delay;
    }

    /** spread: 아래로 퍼질 수 있으면 아래로(둘레 원천이 3 이상이면 옆으로도), 아니면 원천이거나 아래가 구멍이 아닐 때 옆으로. */
    private static void spread(BlockLevel level, Pos pos, int bs, int fluid, boolean water) {
        if (Fluids.isEmpty(fluid)) return;
        Pos below = pos.below();
        int belowState = level.getBlockState(below), belowFluid = B.fluid(belowState);
        if (canMaybePassThrough(level, pos, bs, Dir.DOWN, below, belowState, belowFluid, water)) {
            int newFluid = getNewLiquid(level, below, belowState, water), type = Fluids.type(newFluid);
            if (canBeReplacedWith(belowFluid, level, below, type, Dir.DOWN) && canHoldSpecificFluid(level, below, belowState, type)) {
                if (!level.gameEvents().blockFromTo(level.dimension(), pos, level.getBlockState(pos), below, Dir.DOWN)) return;   // 플러그인 BlockFromToEvent 취소(옆으로도 안 흐른다, CraftBukkit)
                spreadTo(level, pos, below, belowState, Dir.DOWN, newFluid, water);
                if (sourceNeighborCount(level, pos, water) >= 3) spreadToSides(level, pos, fluid, bs, water);
                return;
            }
        }
        if (Fluids.isSource(fluid) || !isWaterHole(level, flowingType(water), pos, bs, below, belowState, water)) spreadToSides(level, pos, fluid, bs, water);
    }

    private static void spreadToSides(BlockLevel level, Pos pos, int state, int bs, boolean water) {
        int amount = Fluids.amount(state) - dropOff(level, water);
        if (Fluids.falling(state)) amount = 7;
        if (amount <= 0) return;
        int[] spreads = getSpread(level, pos, bs, water);
        for (int dir : SPREAD_APPLY_ORDER) {
            int f = spreads[dir];
            if (f < 0) continue;
            Pos np = pos.relative(dir);
            int ns = stateIfLoaded(level, np);
            if (ns < 0) continue;   // Paper: 안 올라온 청크 쪽으로는 흐르지 않는다(이벤트도 없다)
            if (level.gameEvents().blockFromTo(level.dimension(), pos, level.getBlockState(pos), np, dir)) spreadTo(level, pos, np, ns, dir, f, water);   // 플러그인 BlockFromToEvent
        }
    }

    /** getNewLiquid: 옆 칸 최대 양 - 감소량, 원천 둘 이상 + 아래가 단단하거나 원천이면 새 원천, 위에 같은 갈래면 떨어지는 흐름. */
    static int getNewLiquid(BlockLevel level, Pos pos, int state, boolean water) {
        int maxAmount = 0, sources = 0;
        for (int dir : Dir.HORIZONTAL) {
            Pos np = pos.relative(dir);
            int ns = stateIfLoaded(level, np);
            if (ns < 0) continue;   // Paper getBlockStateIfLoaded
            int nf = B.fluid(ns);
            if (same(nf, water) && canPassThroughWall(dir, level, pos, state, np, ns)) {
                if (Fluids.isSource(nf)) sources++;
                maxAmount = Math.max(maxAmount, Fluids.amount(nf));
            }
        }
        if (sources >= 2 && canConvertToSource(level, water)) {
            int below = level.getBlockState(pos.below());
            if (B.isSolid(below) || isSourceOfThisType(B.fluid(below), water)) return source(water);
        }
        Pos above = pos.above();
        int as = level.getBlockState(above);
        int af = B.fluid(as);
        if (!Fluids.isEmpty(af) && same(af, water) && canPassThroughWall(Dir.UP, level, pos, state, above, as)) {
            return Fluids.flowing(water, 8, true);
        }
        int k = maxAmount - dropOff(level, water);
        return k <= 0 ? Fluids.EMPTY : Fluids.flowing(water, k, false);
    }

    /** canPassThroughWall: 두 칸의 맞닿은 충돌 모양 면을 합쳐도 면 전체를 막지 않는가. */
    private static boolean canPassThroughWall(int dir, BlockLevel level, Pos pos, int state, Pos np, int ns) {
        if (isOpen(state) && isOpen(ns)) return true;
        Shape a = B.behavior(state).getCollisionShape(state, level, pos, CollisionContext.EMPTY);
        Shape b = B.behavior(ns).getCollisionShape(ns, level, np, CollisionContext.EMPTY);
        return !Shape.mergedFaceOccludes(a, b, dir);
    }

    /** 충돌 모양이 어디서나 빈 칸(공기, 그리고 아무 유체에도 서지 않는 문맥의 물·용암) — 흐름이 묻는 칸의 대부분이라 모양을 묻지 않는다. */
    private static boolean isOpen(int state) { return B.isAir(state) || B.behavior(state) instanceof LiquidBlock; }

    /** canHoldAnyFluid: 유체를 담는 블록이거나, 움직임을 막지 않고 문·표지판·사다리·사탕수수·거품 기둥·차원문·구조물 공기가 아닌가. */
    private static boolean canHoldAnyFluid(int state) {
        if (B.isAir(state)) return true;
        BlockBehavior b = B.behavior(state);
        if (b.isLiquidContainer(state)) return true;
        if (B.INFO.blocksMotion(state)) return false;
        int block = B.block(state);
        if (b instanceof DoorBlock || B.isTag(state, "minecraft:signs") || block == LADDER || block == SUGAR_CANE || block == BUBBLE_COLUMN) return false;
        return block != NETHER_PORTAL && block != END_PORTAL && block != END_GATEWAY && block != STRUCTURE_VOID;
    }

    /** canHoldSpecificFluid: 유체를 담는 블록이면 그 블록에 묻는다. */
    private static boolean canHoldSpecificFluid(BlockLevel level, Pos pos, int state, int fluidType) {
        BlockBehavior b = B.behavior(state);
        return !b.isLiquidContainer(state) || b.canPlaceLiquid(null, level, pos, state, fluidType);
    }

    private static boolean canHoldFluid(BlockLevel level, Pos pos, int state, int fluidType) {
        return canHoldAnyFluid(state) && canHoldSpecificFluid(level, pos, state, fluidType);
    }

    /** canPassThrough: 지나갈 수 있고 그 칸이 이 유체를 담을 수 있는가. */
    static boolean canPassThrough(BlockLevel level, int fluidType, Pos pos, int state, int dir, Pos np, int ns, int nf, boolean water) {
        return canMaybePassThrough(level, pos, state, dir, np, ns, nf, water) && canHoldSpecificFluid(level, np, ns, fluidType);
    }

    /** canMaybePassThrough: 같은 갈래의 원천이 아니고, 어떤 유체든 담을 수 있는 칸이고, 벽을 지나는가. */
    private static boolean canMaybePassThrough(BlockLevel level, Pos pos, int state, int dir, Pos np, int ns, int nf, boolean water) {
        return !isSourceOfThisType(nf, water) && canHoldAnyFluid(ns) && canPassThroughWall(dir, level, pos, state, np, ns);
    }

    /** FluidState.canBeReplacedWith: 빈 칸은 늘, 물은 아래쪽으로 물 아닌 것에, 용암은 높이 4/9 이상일 때 물에. */
    static boolean canBeReplacedWith(int nf, BlockLevel level, Pos np, int fluidType, int dir) {
        if (Fluids.isEmpty(nf)) return true;
        boolean incomingWater = fluidType == Fluids.T_WATER || fluidType == Fluids.T_FLOWING_WATER;
        if (Fluids.isWater(nf)) return dir == Dir.DOWN && !incomingWater;
        return height(nf, level, np) >= 0.44444445F && incomingWater;
    }

    /** isWaterHole: 아래로 벽을 지나고, 아래가 같은 갈래이거나 이 유체를 담을 수 있는가. */
    static boolean isWaterHole(BlockLevel level, int fluidType, Pos pos, int state, Pos below, int belowState, boolean water) {
        if (!canPassThroughWall(Dir.DOWN, level, pos, state, below, belowState)) return false;
        return same(B.fluid(belowState), water) || canHoldFluid(level, below, belowState, fluidType);
    }

    private static int sourceNeighborCount(BlockLevel level, Pos pos, boolean water) {
        int n = 0;
        for (int dir : Dir.HORIZONTAL) if (isSourceOfThisType(level.getFluidState(pos.relative(dir)), water)) n++;
        return n;
    }

    /**
     * getSpread·getSlopeDistance 의 칸 기억(바닐라 Short2ObjectMap·Short2BooleanMap 과 같은 내용): 원점 기준 평면 배열.
     * 퍼짐 원점에서 찾는 거리 MAX_SLOPE_FIND 만큼 가고 이웃 한 칸을 더 보므로 반경 MAX_SLOPE_FIND + 1 이면 충분하다(범위를 벗어나면 예외).
     */
    private static final class SpreadCache {
        static final int R = MAX_SLOPE_FIND + 1, W = 2 * R + 1, CENTER = R * W + R;
        /** 방향마다 옆 칸까지의 자리 차이. */
        static final int[] STEP = {0, 0, -1, 1, -W, W};
        private static final byte SEEN = 1, ENTER = 2, OPEN = 4;
        final BlockLevel level;
        final Pos origin;
        final boolean water;
        final int flowing;
        final int[] states = new int[W * W];
        private final byte[] info = new byte[W * W];    // 0 모름, 아니면 SEEN | ENTER | OPEN
        private final byte[] holes = new byte[W * W];   // 0 모름, 1 아님, 2 구멍

        SpreadCache(BlockLevel level, Pos origin, boolean water) {
            this.level = level;
            this.origin = origin;
            this.water = water;
            this.flowing = flowingType(water);
        }

        Pos pos(int i) { return new Pos(origin.x() + i / W - R, origin.y(), origin.z() + i % W - R); }

        /** 그 칸의 상태(청크가 안 올라왔으면 -1 — Paper getBlockStateIfLoaded). */
        int state(int i) {
            if (info[i] == 0) read(i);
            return states[i];
        }

        private void read(int i) {
            Pos p = pos(i);
            int s = stateIfLoaded(level, p);
            states[i] = s;
            byte f = SEEN;
            if (s >= 0) {
                if (!isSourceOfThisType(B.fluid(s), water) && canHoldFluid(level, p, s, flowing)) f |= ENTER;
                if (isOpen(s)) f |= OPEN;
            }
            info[i] = f;
        }

        /** canPassThrough(흐르는 유체): from 에서 dir 쪽 옆 칸 to 로. 두 칸 모두 이미 읽었고 to 는 올라온 칸이다. */
        boolean canPass(int from, int fromState, int dir, int to) {
            if ((info[to] & ENTER) == 0) return false;
            return (info[from] & info[to] & OPEN) != 0 || canPassThroughWall(dir, level, pos(from), fromState, pos(to), states[to]);
        }

        boolean hole(int i) {
            if (holes[i] == 0) {
                Pos p = pos(i), below = p.below();
                holes[i] = (byte) (isWaterHole(level, flowing, p, states[i], below, level.getBlockState(below), water) ? 2 : 1);
            }
            return holes[i] == 2;
        }
    }

    /** getSpread: 가장 가까운 구멍 쪽(거리가 같으면 모두)으로 퍼질 방향과 그 칸의 새 유체. 결과는 방향 번호로(-1 은 없음). */
    static int[] getSpread(BlockLevel level, Pos pos, int state, boolean water) {
        int best = 1000;
        int[] out = {-1, -1, -1, -1, -1, -1};
        SpreadCache c = new SpreadCache(level, pos, water);
        for (int dir : Dir.HORIZONTAL) {
            int i = SpreadCache.CENTER + SpreadCache.STEP[dir];
            int ns = c.state(i);
            if (ns < 0) continue;
            Pos np = pos.relative(dir);
            int nf = B.fluid(ns);
            if (!canMaybePassThrough(level, pos, state, dir, np, ns, nf, water)) continue;
            int newFluid = getNewLiquid(level, np, ns, water), type = Fluids.type(newFluid);
            if (!canHoldSpecificFluid(level, np, ns, type)) continue;
            int dist = c.hole(i) ? 0 : slopeDistance(c, i, 1, Dir.opposite(dir), slopeFindDistance(level, water));
            if (dist < best) java.util.Arrays.fill(out, -1);
            if (dist <= best) {
                if (canBeReplacedWith(nf, level, np, type, dir)) out[dir] = newFluid;   // 바뀔 수 없는 칸(용암 쪽의 물)도 거리는 센다
                best = dist;
            }
        }
        return out;
    }

    /** getSlopeDistance: 흐름이 지나갈 수 있는 칸을 따라 가장 가까운 구멍까지 거리(찾는 거리 find 안에 없으면 1000). from 은 이미 읽은 칸이다. */
    private static int slopeDistance(SpreadCache c, int from, int depth, int excludedDir, int find) {
        int best = 1000;
        int state = c.states[from];
        for (int dir : Dir.HORIZONTAL) {
            if (dir == excludedDir) continue;
            int to = from + SpreadCache.STEP[dir];
            if (c.state(to) < 0 || !c.canPass(from, state, dir, to)) continue;
            if (c.hole(to)) return depth;
            if (depth < find) {
                int d = slopeDistance(c, to, depth + 1, Dir.opposite(dir), find);
                if (d < best) best = d;
            }
        }
        return best;
    }

    /** spreadTo: 유체를 담는 블록이면 placeLiquid, 아니면 (공기가 아니면 부수기 전 처리 후) 유체 블록으로. 용암이 아래 물을 만나면 돌. */
    private static void spreadTo(BlockLevel level, Pos source, Pos pos, int state, int dir, int fluidState, boolean water) {
        if (!water && dir == Dir.DOWN && Fluids.isWater(level.getFluidState(pos))) {   // LavaFluid.spreadTo
            if (B.behavior(state) instanceof LiquidBlock) level.setBlock(pos, B.defaultState(STONE), 3);
            fizz(level, pos);
            return;
        }
        BlockBehavior b = B.behavior(state);
        if (b.isLiquidContainer(state)) {
            b.placeLiquid(level, pos, state, fluidState);
        } else {
            if (!B.isAir(state)) beforeDestroyingBlock(level, source, pos, state, water);
            level.setBlock(pos, Fluids.createLegacyBlock(fluidState), 3);
        }
    }

    /** beforeDestroyingBlock: 물은 그 블록 드롭(블록 엔티티 포함), 용암은 치익 소리(levelEvent 1501). */
    private static void beforeDestroyingBlock(BlockLevel level, Pos source, Pos pos, int state, boolean water) {
        if (water) {
            Object be = B.INFO.hasBlockEntity(state) ? level.getBlockEntity(pos) : null;
            level.dropResourcesFromSource(state, pos, be, source);   // Paper: BlockBreakBlockEvent
        } else {
            fizz(level, pos);
        }
    }

    private static void fizz(BlockLevel level, Pos pos) { level.levelEvent(null, 1501, pos, 0); }

    // ------------------------------------------------------------------ 무작위 틱(LavaFluid.randomTick)

    /** FluidState.randomTick — 용암만: doFireTick 이면 위쪽 공기(가연성 이웃)나 옆 칸 위에 불. */
    public static void randomTick(BlockLevel level, Pos pos, int fluidState, RandomSource random) {
        if (!Fluids.isLava(fluidState) || !level.gameRule("doFireTick")) return;
        int i = random.nextInt(3);
        if (i > 0) {
            Pos p = pos;
            for (int j = 0; j < i; j++) {
                p = p.offset(random.nextInt(3) - 1, 1, random.nextInt(3) - 1);
                if (!isLoaded(level, p)) return;
                int s = level.getBlockState(p);
                if (B.isAir(s)) {
                    if (hasFlammableNeighbours(level, p)) {
                        if (!level.gameEvents().blockIgnite(level.dimension(), p, org.domi.furnace.server.plugin.GameEvents.IGNITE_LAVA, pos, null)) continue;   // 플러그인 BlockIgniteEvent
                        level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
                        return;
                    }
                } else if (B.INFO.blocksMotion(s)) {
                    return;
                }
            }
        } else {
            for (int k = 0; k < 3; k++) {
                Pos p = pos.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
                if (!isLoaded(level, p)) return;
                if (level.isEmptyBlock(p.above()) && isFlammable(level, p)
                        && level.gameEvents().blockIgnite(level.dimension(), p.above(), org.domi.furnace.server.plugin.GameEvents.IGNITE_LAVA, pos, null)) {
                    level.setBlockAndUpdate(p.above(), BaseFireBlock.getState(level, p));   // 바닐라도 불 모양은 아래 칸 기준
                }
            }
        }
    }

    /**
     * Paper Level#getBlockStateIfLoaded: 청크가 안 올라왔으면 -1(높이 밖은 청크를 보지 않고 void_air). Paper 의 "Prevent chunk loading from Fluid Flowing"
     * 패치가 옆으로 퍼지기·새 유체 계산·퍼질 방향·경사 거리 네 곳에서 이것으로 읽어 안 올라온 청크 쪽은 건너뛴다(바닐라는 getBlockState 라 void_air).
     * 그래서 BlockFromToEvent 의 목적 칸은 늘 올라온 청크다.
     */
    private static int stateIfLoaded(BlockLevel level, Pos p) { return level.getBlockStateIfLoaded(p); }

    /** Level.isLoaded: 높이 안이고 청크가 있다. */
    private static boolean isLoaded(BlockLevel level, Pos p) { return !level.isOutsideBuildHeight(p.y()) && level.hasChunkAt(p); }

    private static boolean hasFlammableNeighbours(BlockLevel level, Pos pos) {
        for (int d : Dir.ALL) if (isFlammable(level, pos.relative(d))) return true;
        return false;
    }

    /** isFlammable: 높이 안인데 청크가 없으면 아니고, 아니면 그 블록이 용암에 불붙는가. */
    private static boolean isFlammable(BlockLevel level, Pos pos) {
        if (!level.isOutsideBuildHeight(pos.y()) && !level.hasChunkAt(pos)) return false;
        return B.INFO.ignitedByLava(B.block(level.getBlockState(pos)));
    }
}
