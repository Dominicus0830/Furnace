// 바닐라 AbstractBannerBlock: 깃발 바탕(색은 생성 인자 color, 무늬는 블록 엔티티).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Blocks;

@VanillaPort("net.minecraft.world.level.block.AbstractBannerBlock")
public abstract class AbstractBannerBlock extends BaseEntityBlock {

    protected final String color;

    protected AbstractBannerBlock(int block) {
        super(block);
        this.color = Blocks.get().params(block).get("color").getAsString();
    }

    public String color() { return color; }

    @Override
    public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(org.domi.furnace.server.block.Pos pos, int state) {
        return new org.domi.furnace.server.block.entity.BannerBlockEntity(pos, state);
    }

    /** getCloneItemStack: 무늬와 이름을 실은 현수막(BannerBlockEntity.getItem). */
    @Override
    public org.domi.furnace.server.entity.ItemStack cloneItem(int state, org.domi.furnace.server.block.BlockLevel level, org.domi.furnace.server.block.Pos pos, boolean includeData) {
        org.domi.furnace.server.entity.ItemStack stack = super.cloneItem(state, level, pos, includeData);
        return level.getBlockEntity(pos) instanceof org.domi.furnace.server.block.entity.BannerBlockEntity banner
                ? org.domi.furnace.server.item.ItemTools.applyComponents(stack, org.domi.furnace.server.item.ComponentPatch.ofNormalized(banner.collectComponents())) : stack;
    }
}
