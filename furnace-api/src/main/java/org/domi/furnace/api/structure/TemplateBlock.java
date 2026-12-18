// 템플릿 안 블록 하나(바닐라 StructureBlockInfo): 템플릿 안 좌표, 상태, 블록 엔티티 NBT(id 포함, 없으면 null).
package org.domi.furnace.api.structure;

import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockData;

public record TemplateBlock(int x, int y, int z, BlockData data, NbtCompound nbt) {}
