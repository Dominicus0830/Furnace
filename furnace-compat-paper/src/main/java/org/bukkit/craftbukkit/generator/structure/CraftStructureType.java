package org.bukkit.craftbukkit.generator.structure;

import org.bukkit.NamespacedKey;
import org.bukkit.generator.structure.StructureType;

/** Paper CraftStructureType: 구조물 종류 하나(바닐라 1.21.1 structure_type 레지스트리, 데이터 팩이 더하지 못한다). 키마다 한 객체. */
public class CraftStructureType extends StructureType implements org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.level.levelgen.structure.StructureType<?>> {

    public static StructureType minecraftToBukkit(net.minecraft.world.level.levelgen.structure.StructureType<?> minecraft) {
        return org.bukkit.Registry.STRUCTURE_TYPE.getOrThrow(NamespacedKey.fromString(minecraft.furnaceKey()));
    }

    public static net.minecraft.world.level.levelgen.structure.StructureType<?> bukkitToMinecraft(StructureType bukkit) {
        return net.minecraft.world.level.levelgen.structure.FurnaceStructureType.of(bukkit.getKey().toString());
    }

    private final NamespacedKey key;
    private final net.minecraft.world.level.levelgen.structure.StructureType<?> structureType;

    /** structureType 은 null 이어도 된다(처음 쓸 때 키로 만든다). */
    public CraftStructureType(NamespacedKey key, net.minecraft.world.level.levelgen.structure.StructureType<?> structureType) {
        this.key = key;
        this.structureType = structureType;
    }

    @Override
    public net.minecraft.world.level.levelgen.structure.StructureType<?> getHandle() {
        return structureType != null ? structureType : net.minecraft.world.level.levelgen.structure.FurnaceStructureType.of(key.toString());
    }

    @Override
    public NamespacedKey getKey() { return key; }
}
