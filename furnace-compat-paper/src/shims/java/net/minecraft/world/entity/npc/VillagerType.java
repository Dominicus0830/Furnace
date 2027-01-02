package net.minecraft.world.entity.npc;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import org.domi.furnace.compat.nms.NmsVillagers;

/**
 * 주민 종류(Mojang 이름 shim, 엔티티 데이터 설계 D4). 1.21.5 부터 상수는 등록 이름이고 값은 내장 레지스트리 {@code minecraft:villager_type} 에 있다({@link NmsVillagers}).
 * 바이옴 대응은 서버 주민과 같은 바닐라 표({@link NmsVillagers#typeForBiome}).
 */
class VillagerType {

    public static final ResourceKey<VillagerType> DESERT = createKey("desert");
    public static final ResourceKey<VillagerType> JUNGLE = createKey("jungle");
    public static final ResourceKey<VillagerType> PLAINS = createKey("plains");
    public static final ResourceKey<VillagerType> SAVANNA = createKey("savanna");
    public static final ResourceKey<VillagerType> SNOW = createKey("snow");
    public static final ResourceKey<VillagerType> SWAMP = createKey("swamp");
    public static final ResourceKey<VillagerType> TAIGA = createKey("taiga");

    private static ResourceKey<VillagerType> createKey(String name) {
        return ResourceKey.create(net.minecraft.core.registries.Registries.VILLAGER_TYPE, net.minecraft.resources.ResourceLocation.withDefaultNamespace(name));
    }

    /** 바닐라: 바이옴 키의 종류, 키가 없거나 표에 없으면 PLAINS. */
    public static ResourceKey<VillagerType> byBiome(Holder<Biome> biome) {
        return biome.unwrapKey().map(ResourceKey::location).map(l -> NmsVillagers.typeForBiome(l.toString())).orElse(PLAINS);
    }
}
