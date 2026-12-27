package org.bukkit.craftbukkit.structure;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.block.BlockState;
import org.bukkit.structure.Palette;
import org.domi.furnace.api.structure.Template;
import org.domi.furnace.api.structure.TemplateBlock;

/** Paper CraftPalette — 템플릿 팔레트 하나. 블록 상태는 월드 없이 템플릿 안 좌표에 놓인 사본이다(Paper CraftBlockStates#getBlockState(registry, pos, state, nbt)). */
public class CraftPalette implements Palette {

    private final Template template;
    private final int index;

    CraftPalette(Template template, int index) {
        this.template = template;
        this.index = index;
    }

    @Override
    public List<BlockState> getBlocks() {
        List<BlockState> blocks = new ArrayList<>();
        for (TemplateBlock blockInfo : template.blocks(index)) {
            blocks.add(org.bukkit.craftbukkit.block.CraftBlockEntityState.furnaceWith(blockInfo.nbt(), () -> org.domi.furnace.compat.paper.CompatBlockStates.create(null,
                    new org.domi.furnace.api.world.BlockPos(blockInfo.x(), blockInfo.y(), blockInfo.z()), org.domi.furnace.compat.paper.CompatBlockData.of(blockInfo.data()))));
        }
        return blocks;
    }

    @Override
    public int getBlockCount() { return template.blockCount(index); }
}
