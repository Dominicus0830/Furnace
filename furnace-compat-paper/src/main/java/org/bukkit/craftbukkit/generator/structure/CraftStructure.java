package org.bukkit.craftbukkit.generator.structure;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.generator.structure.Structure;
import org.bukkit.generator.structure.StructureType;

/**
 * Paper CraftStructure: 구조물 하나(바닐라 1.21.1 worldgen/structure). 종류는 서버의 구조물 정의 JSON 의 type 과 같다.
 * 키마다 한 객체, 서버 레지스트리의 값(핸들)은 처음 쓸 때 찾는다.
 */
public class CraftStructure extends Structure implements org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.level.levelgen.structure.Structure> {

    public static Structure minecraftToBukkit(net.minecraft.world.level.levelgen.structure.Structure minecraft, net.minecraft.core.RegistryAccess registry) {
        return (Structure) org.domi.furnace.compat.nms.CraftConvert.minecraftToBukkit(minecraft, net.minecraft.core.registries.Registries.STRUCTURE, Structure.class, true,
                "CraftStructure#minecraftToBukkit");
    }

    public static net.minecraft.world.level.levelgen.structure.Structure bukkitToMinecraft(Structure bukkit) {
        return (net.minecraft.world.level.levelgen.structure.Structure) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(bukkit,
                net.minecraft.core.registries.Registries.STRUCTURE, "CraftStructure#bukkitToMinecraft");
    }

    private final NamespacedKey key;
    private final net.minecraft.world.level.levelgen.structure.Structure structure;

    /** structure 는 null 이어도 된다(처음 쓸 때 서버 레지스트리에서 찾는다). */
    public CraftStructure(NamespacedKey key, net.minecraft.world.level.levelgen.structure.Structure structure) {
        this.key = key;
        this.structure = structure;
    }

    @Override
    public net.minecraft.world.level.levelgen.structure.Structure getHandle() {
        return structure != null ? structure : bukkitToMinecraft(this);
    }

    @Override
    public StructureType getStructureType() {
        String type = NamespacedKey.MINECRAFT.equals(key.getNamespace()) ? org.domi.furnace.compat.paper.StructureNames.TYPES.get(key.getKey()) : null;
        if (type == null && structure != null) type = structure.furnaceTypeId().replaceFirst("^minecraft:", "");
        return Registry.STRUCTURE_TYPE.get(NamespacedKey.minecraft(type));
    }

    @Override
    public NamespacedKey getKey() { return key; }
}
