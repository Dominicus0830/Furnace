package io.papermc.paper.world.structure;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.StructureType;
import org.bukkit.craftbukkit.CraftRegistry;
import org.bukkit.generator.structure.Structure;

/** Paper 1.20.1 의 옛 구조물 목록(ConfiguredStructure). 구조물 종류 이름이 옛 StructureType 에 없으면(직소 구조물) Paper 처럼 null 이다. */
public final class PaperConfiguredStructure {

    private PaperConfiguredStructure() {}

    public static final class LegacyRegistry extends CraftRegistry<ConfiguredStructure, net.minecraft.world.level.levelgen.structure.Structure> {

        /** @param structures 서버의 구조물 목록 */
        public LegacyRegistry(Registry<Structure> structures) { super(new Body(structures)); }
    }

    private record Body(Registry<Structure> structures, Map<NamespacedKey, ConfiguredStructure> cache) implements Registry<ConfiguredStructure> {

        Body(Registry<Structure> structures) { this(structures, new ConcurrentHashMap<>()); }

        @Override
        public ConfiguredStructure get(NamespacedKey key) {
            Structure s = structures.get(key);
            if (s == null) return null;
            StructureType type = StructureType.getStructureTypes().get(s.getStructureType().getKey().getKey());
            return type == null ? null : cache.computeIfAbsent(key, k -> new ConfiguredStructure(k, type));
        }

        @Override
        public Stream<ConfiguredStructure> stream() { return structures.stream().map(s -> get(s.getKey())); }

        @Override
        public Iterator<ConfiguredStructure> iterator() { return stream().iterator(); }
    }
}
