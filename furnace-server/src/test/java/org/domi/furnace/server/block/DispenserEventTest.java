// 발사기 기본 던지기의 BlockDispenseEvent: 취소하면 던지지 않고 아이템 그대로, 처리기가 아이템·속도를 바꿀 수 있다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.entity.ItemEntity;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DispenserEventTest {

    @BeforeAll
    static void install() { DispenserBlockTest.install(); }

    @Test
    void blockDispenseEventCanCancelOrChangeItemAndVelocity() {
        GameEvents.Dispensed[] asked = {null};
        java.util.function.UnaryOperator<GameEvents.Dispensed>[] handler = new java.util.function.UnaryOperator[] {(java.util.function.UnaryOperator<GameEvents.Dispensed>) w -> w};
        var l = new DispenserBlockTest.Lvl() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean wantsBlockDispense() { return true; }
                    @Override public Dispensed blockDispense(String dimension, Pos pos, Dispensed what) { asked[0] = what; return handler[0].apply(what); }
                };
            }
        };
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        be.items[4] = DispenserBlockTest.item("stone", 3);

        handler[0] = w -> null;   // 취소: 던지지 않고 아이템 그대로
        DispenserBlockTest.fire(l);
        assertEquals(3, be.items[4].count());
        assertEquals(0, DispenserBlockTest.entities(l, ItemEntity.class).size());
        assertEquals(1, asked[0].item().count());
        assertTrue(asked[0].vx() > 0.0);

        handler[0] = w -> new GameEvents.Dispensed(DispenserBlockTest.item("dirt", 1), 0.0, 1.0, 0.0);   // 아이템·속도 바꾸기
        DispenserBlockTest.fire(l);
        assertEquals(2, be.items[4].count());
        var items = DispenserBlockTest.entities(l, ItemEntity.class);
        assertEquals(1, items.size());
        assertEquals(DispenserBlockTest.item("dirt", 1).itemId(), items.get(0).getItem().itemId());
        assertEquals(1.0, items.get(0).vy(), 1e-9);
    }

    @Test
    void projectileFlintAndBoneMealDispenseCanBeCancelled() {
        java.util.function.UnaryOperator<GameEvents.Dispensed>[] handler = new java.util.function.UnaryOperator[] {(java.util.function.UnaryOperator<GameEvents.Dispensed>) w -> null};
        int[] calls = {0};
        var l = new DispenserBlockTest.Lvl() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean wantsBlockDispense() { return true; }
                    @Override public Dispensed blockDispense(String dimension, Pos pos, Dispensed what) { calls[0]++; return handler[0].apply(what); }
                };
            }
        };
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        for (String id : new String[] {"arrow", "flint_and_steel", "bone_meal"}) {
            be.items[4] = DispenserBlockTest.item(id, 2);
            int before = calls[0];
            DispenserBlockTest.fire(l);
            assertEquals(before + 1, calls[0], id);   // 전용 동작에서도 이벤트가 한 번 불린다
            assertEquals(2, be.items[4].count(), id); // 취소: 소모되지 않는다
        }
        assertEquals(0, DispenserBlockTest.entities(l, ItemEntity.class).size());
    }

    @Test
    void flintDispenseAsksBlockIgniteAndCancelStillWearsTheTool() {
        java.util.List<String> asked = new java.util.ArrayList<>();
        boolean[] cancel = {true};
        var l = new DispenserBlockTest.Lvl() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean blockIgnite(String dimension, Pos pos, int cause, Pos ignitingPos, org.domi.furnace.server.entity.Player player) {
                        asked.add(pos + ":" + cause + ":" + ignitingPos + ":" + player);
                        return !cancel[0];
                    }
                };
            }
        };
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        Pos front = DispenserBlockTest.POS.relative(Dir.EAST);
        l.setBlock(front.below(), B.defaultState("stone"), 3);
        be.items[4] = DispenserBlockTest.item("flint_and_steel", 1);

        DispenserBlockTest.fire(l);
        assertTrue(B.isAir(l.getBlockState(front)), "취소: 불이 안 붙는다");
        assertEquals(1, org.domi.furnace.server.item.ItemTools.damage(be.items[4]));
        assertEquals(java.util.List.of(front + ":" + GameEvents.IGNITE_FLINT_AND_STEEL + ":" + DispenserBlockTest.POS + ":null"), asked);

        cancel[0] = false;
        DispenserBlockTest.fire(l);
        assertFalse(B.isAir(l.getBlockState(front)));
        assertEquals(2, org.domi.furnace.server.item.ItemTools.damage(be.items[4]));
    }

    /** 기록 상자를 지원하는 시험 레벨(ChunkLevel 과 같은 규칙: 기록 중이면 월드에 안 쓴다). */
    static class CapLvl extends DispenserBlockTest.Lvl {
        BlockCapture cap;
        GameEvents events;
        @Override public BlockCapture blockCapture() { return cap; }
        @Override public boolean captureInto(BlockCapture c) { cap = c; return true; }
        @Override public boolean setBlock(Pos pos, int state, int flags, int recursionLeft) {
            return cap != null ? cap.record(this, pos, state, flags) : super.setBlock(pos, state, flags, recursionLeft);
        }
        @Override public GameEvents gameEvents() { return events == null ? super.gameEvents() : events; }
    }

    @Test
    void dispenserBoneMealGrowsThroughCaptureAndFertilizeEventCanCancel() {
        var l = new CapLvl();
        java.util.List<long[]>[] seen = new java.util.List[1];
        boolean[] cancel = {true};
        l.events = new GameEvents() {
            @Override public boolean wantsBonemealGrow() { return true; }
            @Override public java.util.List<long[]> bonemealGrow(String d, Pos clicked, String tree, boolean byPlayer, org.domi.furnace.server.entity.Player who, java.util.List<long[]> blocks) {
                seen[0] = blocks;
                assertNull(tree);
                assertFalse(byPlayer);
                return cancel[0] ? null : blocks;
            }
        };
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        Pos crop = DispenserBlockTest.POS.relative(Dir.EAST);
        l.setBlock(crop.below(), B.defaultState("minecraft:farmland"), 3);
        int wheat = B.defaultState("minecraft:wheat");
        l.setBlock(crop, wheat, 3);
        be.items[4] = DispenserBlockTest.item("bone_meal", 3);

        DispenserBlockTest.fire(l);   // 취소: 작물은 그대로, 뼛가루는 줄어 있다
        assertEquals(wheat, l.getBlockState(crop));
        assertEquals(1, seen[0].size());
        assertEquals(2, be.items[4].count());

        cancel[0] = false;
        DispenserBlockTest.fire(l);   // 통과: 기록한 새 상태가 적용된다
        assertEquals((int) seen[0].get(0)[3], l.getBlockState(crop));
        assertNotEquals(wheat, l.getBlockState(crop));
    }

    @Test
    void dispenseArmorEventCancelDropsItemAndChangedItemKeepsStack() {
        org.domi.furnace.server.entity.ItemStack[] reply = {null};
        boolean[] cancel = {true};
        var l = new DispenserBlockTest.Lvl() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean wantsBlockDispenseArmor() { return true; }
                    @Override public org.domi.furnace.server.entity.ItemStack blockDispenseArmor(String d, Pos p, Object wearer, org.domi.furnace.server.entity.ItemStack one) {
                        assertTrue(wearer instanceof org.domi.furnace.server.entity.ArmorStand);
                        return cancel[0] ? null : reply[0] == null ? one : reply[0];
                    }
                };
            }
        };
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        Pos front = DispenserBlockTest.POS.relative(Dir.EAST);
        l.setBlock(front.below(), B.defaultState("minecraft:stone"), 3);
        var stand = new org.domi.furnace.server.entity.ArmorStand(l, l.nextEntityId());
        stand.moveTo(front.x() + 0.5, front.y(), front.z() + 0.5, 0.0F, 0.0F);
        l.addFreshEntity(stand);
        stand.tick();
        be.items[0] = DispenserBlockTest.item("iron_helmet", 2);

        DispenserBlockTest.fire(l);   // 취소: 입히지 않고 던진다(기본 던지기)
        assertTrue(stand.getItemBySlot(org.domi.furnace.server.entity.EquipmentSlot.HEAD).isEmpty());
        assertEquals(1, be.items[0].count());
        assertEquals(1, DispenserBlockTest.entities(l, ItemEntity.class).size());

        cancel[0] = false;
        reply[0] = DispenserBlockTest.item("golden_helmet", 1);   // 아이템을 바꾸면 그 아이템을 입고 스택은 줄지 않는다
        DispenserBlockTest.fire(l);
        assertEquals("minecraft:golden_helmet", org.domi.furnace.server.item.ItemTools.itemName(stand.getItemBySlot(org.domi.furnace.server.entity.EquipmentSlot.HEAD)));
        assertEquals(1, be.items[0].count());
    }

    /** 공급기 앞에 용기가 있으면 InventoryMoveItemEvent 만 부른다(BlockPreDispenseEvent 없음). 취소면 그대로, 바꾼 아이템을 넣으면 칸은 줄지 않는다(Paper). */
    @Test
    void dropperIntoContainerAsksInventoryMove() {
        java.util.function.UnaryOperator<org.domi.furnace.server.entity.ItemStack>[] handler = new java.util.function.UnaryOperator[] {null};
        java.util.List<String> asked = new java.util.ArrayList<>();
        var l = new DispenserBlockTest.Lvl() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean blockPreDispense(String d, Pos p, org.domi.furnace.server.entity.ItemStack s, int slot) { asked.add("pre"); return true; }
                    @Override public org.domi.furnace.server.entity.ItemStack inventoryMove(String d, org.domi.furnace.server.block.entity.HopperBlockEntity.Inv from,
                            double sx, double sy, double sz, org.domi.furnace.server.block.entity.HopperBlockEntity.Inv to, double dx, double dy, double dz,
                            org.domi.furnace.server.entity.ItemStack item, boolean fromStarts) {
                        asked.add(sx + ">" + dx + ":" + item.count() + ":" + fromStarts);
                        return handler[0].apply(item);
                    }
                };
            }
        };
        var be = DispenserBlockTest.place(l, "dropper", "east");
        Pos front = DispenserBlockTest.POS.relative(Dir.EAST);
        l.setBlock(front, B.defaultState("minecraft:barrel"), 3);
        var barrel = (org.domi.furnace.server.block.entity.BarrelBlockEntity) l.getBlockEntity(front);
        be.items[4] = DispenserBlockTest.item("stone", 3);

        handler[0] = s -> null;
        DispenserBlockTest.fire(l);
        assertEquals(3, be.items[4].count());
        assertTrue(barrel.items[0].isEmpty());
        assertEquals(java.util.List.of("0.5>1.5:1:true"), asked);

        handler[0] = s -> s;
        DispenserBlockTest.fire(l);
        assertEquals(2, be.items[4].count());
        assertEquals(1, barrel.items[0].count());

        handler[0] = s -> DispenserBlockTest.item("dirt", 1);
        DispenserBlockTest.fire(l);
        assertEquals(2, be.items[4].count());
        assertEquals(DispenserBlockTest.item("dirt", 1).itemId(), barrel.items[1].itemId());
        assertFalse(asked.contains("pre"));
    }

    /** 다 닳은 부싯돌·가위는 부서져 칸이 빈다. */
    @Test
    void wornOutToolLeavesAnEmptySlot() {
        var l = new DispenserBlockTest.Lvl();
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        l.setBlock(DispenserBlockTest.POS.relative(Dir.EAST).below(), B.defaultState("stone"), 3);
        var worn = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        var tag = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        tag.putInt("Damage", 63);
        worn.putString("id", "minecraft:flint_and_steel");
        worn.putByte("Count", (byte) 1);
        worn.putCompound("tag", tag);
        be.items[4] = org.domi.furnace.server.entity.ItemStackNbt.read(worn);
        DispenserBlockTest.fire(l);
        assertTrue(B.is(l.getBlockState(DispenserBlockTest.POS.relative(Dir.EAST)), "fire"));
        assertTrue(be.items[4].isEmpty());
    }

    @Test
    void preDispenseCancelKeepsStackAndFailedDispenseCanSilenceEffect() {
        boolean[] cancel = {true};
        boolean[] effect = {false};
        int[] seenSlot = {-1}, failed = {0};
        var l = new DispenserBlockTest.Lvl() {
            @Override public GameEvents gameEvents() {
                return new GameEvents() {
                    @Override public boolean blockPreDispense(String d, Pos p, org.domi.furnace.server.entity.ItemStack s, int slot) { seenSlot[0] = slot; return !cancel[0]; }
                    @Override public boolean blockFailedDispense(String d, Pos p) { failed[0]++; return effect[0]; }
                };
            }
        };
        var be = DispenserBlockTest.place(l, "dispenser", "east");
        l.setBlock(DispenserBlockTest.POS.relative(Dir.EAST).below(), B.defaultState("minecraft:stone"), 3);
        be.items[3] = DispenserBlockTest.item("stick", 2);

        DispenserBlockTest.fire(l);   // 취소: 아무것도 안 내보낸다
        assertEquals(3, seenSlot[0]);
        assertEquals(2, be.items[3].count());
        assertEquals(0, DispenserBlockTest.entities(l, ItemEntity.class).size());

        cancel[0] = false;
        DispenserBlockTest.fire(l);   // 통과: 하나 던진다
        assertEquals(1, be.items[3].count());
        assertEquals(1, DispenserBlockTest.entities(l, ItemEntity.class).size());

        DispenserBlockTest.fire(l);   // 마지막 하나
        DispenserBlockTest.fire(l);   // 비었다: 실패 이벤트가 불린다(효과를 끄면 아무 일도 없다)
        assertEquals(1, failed[0]);
    }
}
