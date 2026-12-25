// 이웃 갱신의 처음 요청을 스택 없이 바로 실행하는 길이, 모든 요청을 스택에 올리던 바닐라 순서(CollectingNeighborUpdater)와 같은 칸을 같은 순서로
// 같은 수만큼 부르는지. 그리고 둘레가 반응 없는 블록뿐일 때 갱신을 건너뛰는 길이 갱신을 다 보낸 것과 같은 월드를 만드는지.
package org.domi.furnace.server.block;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NeighborUpdaterOrderTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 바닐라 CollectingNeighborUpdater 그대로: 모든 요청을 스택에 올린다. 요청은 "한 걸음 실행하고 더 있으면 참". */
    private static final class Reference {
        final int max;
        final ArrayDeque<BooleanSupplier> stack = new ArrayDeque<>();
        final List<BooleanSupplier> added = new ArrayList<>();
        int count;

        Reference(int max) { this.max = max; }

        void addAndRun(BooleanSupplier e) {
            boolean nested = count > 0, limit = max >= 0 && count >= max;
            count++;
            if (!limit) {
                if (nested) added.add(e);
                else stack.push(e);
            }
            if (nested) return;
            try {
                while (!stack.isEmpty() || !added.isEmpty()) {
                    for (int i = added.size() - 1; i >= 0; i--) stack.push(added.get(i));
                    added.clear();
                    BooleanSupplier top = stack.peek();
                    while (added.isEmpty()) {
                        if (!top.getAsBoolean()) {
                            stack.pop();
                            break;
                        }
                    }
                }
            } finally {
                stack.clear();
                added.clear();
                count = 0;
            }
        }
    }

    /** 갱신을 받은 칸을 적고, 정해진 난수로 새 요청을 만든다. */
    private static final class Chain {
        final List<String> seen = new ArrayList<>();
        final Random rnd;
        int left = 60;

        Chain(long seed) { rnd = new Random(seed); }

        /** kind: 0 = 여섯 이웃, 1 = 한 칸, 2 = 모양. */
        interface Send {
            void send(int kind, Pos pos, int skip);
        }

        void hit(Pos pos, Pos from, Send send) {
            seen.add(pos.toShortString() + " <- " + from.toShortString());
            for (int n = rnd.nextInt(3); n > 0 && left > 0; n--, left--) send.send(rnd.nextInt(3), pos, rnd.nextInt(7) - 1);
            if (rnd.nextInt(200) == 0) throw new IllegalStateException("boom");
        }
    }

    @Test
    void runsTheSameUpdatesInTheSameOrderAsTheStack() {
        for (int max : new int[] {-1, 0, 1, 2, 7, 20, 1000000}) {
            for (long seed = 0; seed < 300; seed++) {
                Chain fast = new Chain(seed), ref = new Chain(seed);
                NeighborUpdater[] u = new NeighborUpdater[1];
                Chain.Send[] send = new Chain.Send[2];
                var level = new BlockPlacementTest.TestLevel() {
                    @Override protected LevelServices services() {
                        return new LevelServices.Delegating(LevelServices.DEFAULT) {
                            @Override public GameEvents gameEvents() {
                                return new GameEvents() {
                                    @Override public boolean wantsBlockPhysics() { return true; }
                                    @Override public boolean blockPhysics(String dimension, Pos pos, int state, Pos sourcePos, int sourceBlock) {
                                        fast.hit(pos, sourcePos, send[0]);
                                        return false;
                                    }
                                };
                            }
                        };
                    }
                };
                u[0] = new NeighborUpdater(level, max);
                send[0] = (kind, pos, skip) -> {
                    switch (kind) {
                        case 0 -> u[0].updateNeighborsAtExceptFromFacing(pos, 0, skip, null);
                        case 1 -> u[0].neighborChanged(pos.above(), 0, null);
                        default -> u[0].shapeUpdate(Dir.UP, 0, pos.north(), pos, 3, 512);
                    }
                };
                Reference r = new Reference(max);
                send[1] = (kind, pos, skip) -> r.addAndRun(switch (kind) {
                    case 0 -> {
                        List<Pos> to = new ArrayList<>();
                        for (int d : Dir.UPDATE_ORDER) if (d != skip) to.add(pos.relative(d));
                        yield () -> {
                            ref.hit(to.remove(0), pos, send[1]);
                            return !to.isEmpty();
                        };
                    }
                    case 1 -> () -> {
                        ref.hit(pos.above(), pos.above(), send[1]);   // 한 칸만 알린 갱신의 원천은 그 칸 자신(Paper 1.21.3)
                        return false;
                    };
                    default -> () -> {
                        ref.hit(pos.north(), pos, send[1]);
                        return false;
                    };
                });
                for (int i = 0; i < 4; i++) {   // 예외로 끝난 연쇄 뒤에도 다음 연쇄가 깨끗해야 한다
                    String a = run(send[0], i), b = run(send[1], i);
                    assertEquals(b, a, "max " + max + " seed " + seed);
                }
                assertEquals(ref.seen, fast.seen, "max " + max + " seed " + seed);
            }
        }
    }

    private static String run(Chain.Send send, int i) {
        try {
            send.send(i % 3, new Pos(i, -50, 0), i - 1);
            return "ok";
        } catch (IllegalStateException e) {
            return e.getMessage();
        }
    }

    private static final String[] PALETTE = {
        "stone", "stone", "stone", "air", "air", "dirt", "grass_block", "glass", "oak_stairs", "oak_fence", "glass_pane", "redstone_wire", "redstone_torch",
        "sand", "water", "torch", "chest", "comparator", "redstone_block", "cobblestone_wall", "observer", "tnt", "note_block", "oak_leaves"
    };

    /** 한쪽은 이웃 갱신을 지켜보는 플러그인이 있어(모두 허락) 늘 모든 갱신을 보낸다. */
    @Test
    void skippingInertNeighboursLeavesTheSameWorld() {
        var plain = new BlockPlacementTest.TestLevel();
        int[] watched = {0};
        var all = new BlockPlacementTest.TestLevel() {
            @Override protected LevelServices services() {
                return new LevelServices.Delegating(LevelServices.DEFAULT) {
                    @Override public GameEvents gameEvents() {
                        return new GameEvents() {
                            @Override public boolean wantsBlockPhysics() { return true; }
                            @Override public boolean blockPhysics(String dimension, Pos pos, int state, Pos sourcePos, int sourceBlock) {
                                watched[0]++;
                                return true;
                            }
                        };
                    }
                };
            }
        };
        Random rnd = new Random(7);
        for (int i = 0; i < 20_000; i++) {
            Pos p = new Pos(rnd.nextInt(12), -61 + rnd.nextInt(8), rnd.nextInt(12));
            int s = B.defaultState("minecraft:" + PALETTE[rnd.nextInt(PALETTE.length)]);
            int flags = switch (rnd.nextInt(4)) {
                case 0 -> 2;
                case 1 -> 2 | 16;
                default -> 3;
            };
            assertEquals(all.setBlock(p, s, flags), plain.setBlock(p, s, flags), "칸 " + i);
        }
        assertTrue(watched[0] > 100_000);
        for (int x = -2; x < 14; x++) for (int z = -2; z < 14; z++) for (int y = -64; y < -50; y++) {
            Pos p = new Pos(x, y, z);
            assertEquals(all.getBlockState(p), plain.getBlockState(p), p.toShortString());
        }
        assertEquals(all.scheduledTickCount(false), plain.scheduledTickCount(false), "예약 틱");
        assertEquals(all.scheduledTickCount(true), plain.scheduledTickCount(true), "물 예약 틱");
    }

    @Test
    void inertTable_knowsWhoReacts() {
        int both = BlockBehaviors.SHAPE_INERT | BlockBehaviors.NEIGHBOR_INERT, place = BlockBehaviors.PLACE_INERT;
        for (String s : List.of("stone", "air", "dirt", "glass", "oak_planks")) assertEquals(both | place, BlockBehaviors.inert(B.defaultState("minecraft:" + s)), s);
        for (String s : List.of("redstone_wire", "water", "sand", "torch", "oak_fence", "oak_leaves", "observer")) {
            assertNotEquals(both, BlockBehaviors.inert(B.defaultState("minecraft:" + s)) & both, s);
        }
        for (String s : List.of("redstone_wire", "water", "sand", "observer", "fire", "tnt", "piston")) {
            assertEquals(0, BlockBehaviors.inert(B.defaultState("minecraft:" + s)) & place, s + " 은 놓이면 할 일이 있다");
        }
    }
}
