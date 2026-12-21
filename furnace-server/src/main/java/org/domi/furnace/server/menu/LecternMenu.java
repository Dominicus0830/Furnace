// 바닐라 LecternMenu(독서대, lectern) — 칸 1개(책, 꺼내기 불가 화면용), 데이터 0 = 펼친 쪽. 버튼: 1 이전, 2 다음, 3 책 꺼내기, 100+n 쪽 n.
package org.domi.furnace.server.menu;

import org.domi.furnace.server.block.entity.LecternBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.world.LecternContainer;
import org.domi.furnace.server.world.MenuBlockContext;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.LecternMenu")
public class LecternMenu extends AbstractContainerMenu {

    private final int[] blockPos;
    private final LecternContainer lectern;
    private final LecternBlockEntity be;

    public LecternMenu(int containerId, LecternContainer lectern, int[] blockPos) {
        super("minecraft:lectern", containerId);
        checkContainerSize(lectern, 1);
        this.lectern = lectern;
        this.be = lectern.blockEntity();
        this.blockPos = blockPos;
        addSlot(new Slot(lectern, 0) {
            @Override public void setChanged() {
                super.setChanged();
                slotsChanged(container);
            }
        });
        addDataSlot(DataSlot.of(be::page, v -> {
            var r = MenuBlockContext.current();
            be.setPage(v, r == null ? null : r.level());
        }));
    }

    @Override public int[] containerBlockPos() { return blockPos; }

    public ItemStack book() { return lectern.get(0); }

    @Override
    public boolean clickMenuButton(MenuPlayer player, int id) {
        if (id >= 100) {
            setData(0, id - 100);
            return true;
        }
        switch (id) {
            case 1, 2 -> {
                boolean right = id == 2;
                int page = be.page(), to = right ? page + 1 : page - 1;
                var entity = player.entityPlayer();
                if (entity != null) {   // Paper PlayerLecternPageChangeEvent: 취소면 false, newPage 를 바꿀 수 있다
                    to = entity.vitals().env().gameEvents().playerLecternPageChange(entity, entity.dimension(),
                            new org.domi.furnace.server.block.Pos(blockPos[0], blockPos[1], blockPos[2]), book(), right, page, to);
                    if (to == org.domi.furnace.server.plugin.GameEvents.PAGE_CHANGE_CANCELLED) return false;
                }
                setData(0, to);
                return true;
            }
            case 3 -> {
                if (!player.mayBuild()) return false;
                var entity = player.entityPlayer();
                if (entity != null && !entity.vitals().env().gameEvents().playerTakeLecternBook(entity, entity.dimension(),
                        new org.domi.furnace.server.block.Pos(blockPos[0], blockPos[1], blockPos[2]))) return false;   // Paper PlayerTakeLecternBookEvent 취소: 책이 남는다
                ItemStack book = lectern.removeNoUpdate(0);
                lectern.setChanged();
                if (!player.addToInventory(book).isEmpty()) player.drop(book, false);   // Inventory.add 실패하면 던진다
                return true;
            }
            default -> { return false; }
        }
    }

    @Override public ItemStack quickMoveStack(MenuPlayer player, int index) { return ItemStack.EMPTY; }

    @Override public boolean stillValid(MenuPlayer player) { return lectern.stillValid(player); }

    /** 바닐라 {@code LecternMenu#getPage}: 데이터 칸 0. */
    public int getPage() { return dataValue(0); }
}
