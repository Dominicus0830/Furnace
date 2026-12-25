// 서버 평지 월드의 설정(층·바이옴·지형지물·호수·구조물 묶음)을 바닐라 FlatLevelGeneratorSettings 로 만든다.
package org.domi.furnace.compat.nms;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.domi.furnace.api.world.World;

public final class NmsFlatSettings {

    private NmsFlatSettings() {}

    /** 그 월드의 평지 설정(부를 때의 서버 값으로 새로 만든다). */
    public static FlatLevelGeneratorSettings of(World world) {
        var from = org.domi.furnace.compat.CompatInternals.get().generators().flatSettings(world);
        if (from == null) throw new UnsupportedNmsCall("FlatLevelSource#settings", "the world has no flat generator settings");
        Optional<HolderSet<StructureSet>> structures = Optional.empty();
        if (from.structureSets() != null) {
            ResourceKey<Registry<StructureSet>> registry = ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/structure_set"));
            var sets = RegistryAccess.SERVER.<StructureSet>lookupOrThrow(registry);
            structures = Optional.of(HolderSet.direct(from.structureSets().stream()
                    .<Holder<StructureSet>>map(id -> sets.getOrThrow(ResourceKey.create(registry, ResourceLocation.parse(id)))).toList()));
        }
        var out = new FlatLevelGeneratorSettings(structures, NmsChunks.biome(from.biome()),
                FlatLevelGeneratorSettings.createLakesList(RegistryAccess.SERVER.lookupOrThrow(Registries.PLACED_FEATURE)));
        for (var layer : from.layers()) {
            out.getLayersInfo().add(new FlatLayerInfo(layer.height(), BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse(layer.block()))));
        }
        if (from.features()) out.setDecoration();
        if (from.lakes()) out.setAddLakes();
        out.updateLayers();
        return out;
    }
}
