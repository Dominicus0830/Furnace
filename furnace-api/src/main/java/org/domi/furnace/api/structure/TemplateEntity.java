// 템플릿 안 엔티티 하나(바닐라 StructureEntityInfo): 템플릿 안 정확한 위치, 블록 위치, 엔티티 NBT(id 포함).
package org.domi.furnace.api.structure;

import org.domi.furnace.api.nbt.NbtCompound;

public record TemplateEntity(double x, double y, double z, int blockX, int blockY, int blockZ, NbtCompound nbt) {}
