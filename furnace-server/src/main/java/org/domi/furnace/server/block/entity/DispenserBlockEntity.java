// 바닐라 DispenserBlockEntity: 9칸 용기. 무작위 칸 고르기(getRandomSlot)와 빈 칸에 넣기(addItem).
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.level.block.entity.DispenserBlockEntity")
public class DispenserBlockEntity extends ContainerBlockEntity {

    public DispenserBlockEntity(Pos pos, int state) { super("minecraft:dispenser", pos, state, 9); }

    protected DispenserBlockEntity(String type, Pos pos, int state) { super(type, pos, state, 9); }

    @Override public boolean isValid(int state) { return org.domi.furnace.server.block.B.is(state, "dispenser"); }

    @Override public String defaultTitleKey() { return "container.dispenser"; }

    @Override protected boolean randomizable() { return true; }

    /**
     * getRandomSlot(random): 열지 않은 전리품을 먼저 채우고, 비지 않은 칸마다 nextInt(j++) == 0 이면 그 칸(저수지 추출, j 는 1부터).
     * 빈 발사기면 -1.
     */
    public int getRandomSlot(BlockLevel level) {
        if (lootTable != null) level.unpackContainerLoot(this);
        int slot = -1, j = 1;
        for (int i = 0; i < items.length; i++) {
            if (!items[i].isEmpty() && level.random().nextInt(j++) == 0) slot = i;
        }
        return slot;
    }

    /** addItem(stack): 첫 빈 칸에 넣고 그 칸 번호, 빈 칸이 없으면 -1(같은 아이템에 합치지 않는다). */
    public int addItem(ItemStack stack, BlockLevel level) {
        for (int i = 0; i < items.length; i++) {
            if (items[i].isEmpty()) {
                items[i] = stack;
                setChanged(level);
                return i;
            }
        }
        return -1;
    }
}
