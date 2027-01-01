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

    /** 플러그인이 건넨 NMS 팔레트(Paper 생성자). 서버 템플릿의 것이면 null. */
    private final net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.Palette palette;

    /** Paper 생성자로 받은 레지스트리(블록 상태를 만들 때). */
    private final net.minecraft.core.RegistryAccess registry;

    /** Paper 생성자: NMS 팔레트를 감싼다. */
    public CraftPalette(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.Palette palette, net.minecraft.core.RegistryAccess registry) {
        this.registry = registry;
        this.template = null;
        this.index = 0;
        this.palette = palette;
    }

    CraftPalette(Template template, int index) {
        this.palette = null;
        this.registry = null;
        this.template = template;
        this.index = index;
    }

    @Override
    public List<BlockState> getBlocks() {
        List<BlockState> blocks = new ArrayList<>();
        if (palette != null) {
            for (var block : palette.blocks()) blocks.add(org.bukkit.craftbukkit.block.CraftBlockStates.getBlockState(registry, block.pos(), block.state(), block.nbt()));
            return blocks;
        }
        for (TemplateBlock blockInfo : template.blocks(index)) {
            var state = org.domi.furnace.compat.paper.CompatBlockStates.create(null, new org.domi.furnace.api.world.BlockPos(blockInfo.x(), blockInfo.y(), blockInfo.z()),
                    org.domi.furnace.compat.paper.CompatBlockData.of(blockInfo.data()));
            if (blockInfo.nbt() != null && state instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState e) e.furnaceLoadNbt(blockInfo.nbt());
            blocks.add(state);
        }
        return blocks;
    }

    @Override
    public int getBlockCount() { return palette != null ? palette.blocks().size() : template.blockCount(index); }
}
