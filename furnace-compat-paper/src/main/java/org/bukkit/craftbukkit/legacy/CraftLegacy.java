package org.bukkit.craftbukkit.legacy;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Material;
import org.bukkit.material.MaterialData;
import org.domi.furnace.compat.paper.LegacyMaterials;
import org.domi.furnace.compat.paper.LegacyStates;

/**
 * Paper CraftLegacy(옛 LEGACY_* 종류·데이터 값 ↔ 지금 것). Paper 는 켤 때 DataFixer 로 표를 만들지만 Furnace 는 Paper 1.21.1 서버에서 뽑아 둔 표를
 * 읽는다({@link LegacyMaterials}, {@link LegacyStates} — 블록 상태 표는 tools/compat/legacy-tables 로 다시 뽑는다). 나머지 Paper 멤버(values·valueOf 등)는 껍데기 생성기가 Paper 몸통으로 채운다.
 */
public final class CraftLegacy {

    private CraftLegacy() {}

    public static Material toLegacy(Material material) { return LegacyMaterials.toLegacy(material); }

    public static MaterialData toLegacyData(Material material) { return LegacyMaterials.toLegacyData(material); }

    public static BlockState fromLegacyData(Material material, byte data) {
        com.google.common.base.Preconditions.checkArgument(material.isLegacy(), "fromLegacyData on modern Material");
        return LegacyStates.blockState(material, data);
    }

    public static Item fromLegacyData(Material material, short data) {
        com.google.common.base.Preconditions.checkArgument(material.isLegacy(),
                "fromLegacyData on modern Material. Did you forget to define a modern (1.13+) api-version in your plugin.yml?");
        return LegacyStates.item(material, (byte) data);
    }

    public static MaterialData toLegacy(BlockState blockData) { return LegacyStates.legacy(blockData); }

    public static byte toLegacyData(BlockState blockData) { return toLegacy(blockData).getData(); }

    public static Material toLegacyMaterial(BlockState blockData) { return toLegacy(blockData).getItemType(); }

    public static Material fromLegacy(Material material) { return LegacyMaterials.fromLegacy(material); }

    public static Material fromLegacy(MaterialData materialData) { return LegacyMaterials.fromLegacy(materialData, false); }

    public static Material fromLegacy(MaterialData materialData, boolean itemPriority) { return LegacyMaterials.fromLegacy(materialData, itemPriority); }

    /** Paper init(): 클래스를 초기화해 표를 만든다 — Furnace 표는 처음 쓸 때 읽는다. */
    public static void init() {}
}
