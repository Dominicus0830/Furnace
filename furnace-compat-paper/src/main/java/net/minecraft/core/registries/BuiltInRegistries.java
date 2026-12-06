package net.minecraft.core.registries;

import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import org.domi.furnace.compat.nms.NmsFluids;
import org.domi.furnace.compat.nms.NmsBlocks;
import org.domi.furnace.compat.nms.NmsItems;
import org.domi.furnace.compat.nms.NmsMapDecorations;
import org.domi.furnace.compat.nms.NmsMobEffects;
import org.domi.furnace.compat.nms.NmsSounds;

/**
 * 내장 레지스트리(Mojang 이름 shim, N0). 지금은 블록·아이템·유체(바닐라 DefaultedMappedRegistry 규칙, 기본값 minecraft:air, 유체는 minecraft:empty)와
 * 소리·상태 효과(바닐라 MappedRegistry 규칙, 기본값 없음 — easy-nms E4c-1b)·지도 표시 종류(E4c-2)·주민 종류·직업·고양이/개구리 무늬(엔티티 데이터 D4)·입자 종류만.
 * 처음 읽을 때 서버 블록 표에서 만들므로 서버가 떠 있어야 한다. 다른 레지스트리는 아래 돕개로 Paper 조각이 만든다.
 */
public final class BuiltInRegistries {

    private BuiltInRegistries() {}

    public static final DefaultedRegistry<Block> BLOCK = NmsBlocks.registry();
    public static final DefaultedRegistry<Item> ITEM = NmsItems.registry();
    public static final DefaultedRegistry<net.minecraft.world.entity.EntityType<?>> ENTITY_TYPE = org.domi.furnace.compat.nms.NmsEntityTypes.registry();
    public static final DefaultedRegistry<Fluid> FLUID = NmsFluids.registry();
    /** 청크 생성 단계(바닐라 DefaultedMappedRegistry, 기본값 minecraft:empty). */
    public static final DefaultedRegistry<net.minecraft.world.level.chunk.status.ChunkStatus> CHUNK_STATUS = org.domi.furnace.compat.nms.NmsChunkStatuses.registry();
    public static final Registry<SoundEvent> SOUND_EVENT = NmsSounds.registry();
    public static final Registry<MobEffect> MOB_EFFECT = NmsMobEffects.registry();
    public static final Registry<net.minecraft.world.entity.ai.attributes.Attribute> ATTRIBUTE = org.domi.furnace.compat.nms.NmsAttributes.registry();
    public static final Registry<net.minecraft.core.component.DataComponentType<?>> DATA_COMPONENT_TYPE = org.domi.furnace.compat.nms.NmsDataComponentTypes.registry();
    public static final Registry<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITY_TYPE = org.domi.furnace.compat.nms.NmsBlockEntityTypes.registry();
    public static final Registry<MapDecorationType> MAP_DECORATION_TYPE = NmsMapDecorations.registry();
    /** 고양이·개구리 무늬(바닐라 registerSimple, 기본값 없음 — 엔티티 데이터 설계 D4). */
    public static final Registry<net.minecraft.world.entity.animal.CatVariant> CAT_VARIANT = org.domi.furnace.compat.nms.NmsVariants.cats();
    public static final Registry<net.minecraft.world.entity.animal.FrogVariant> FROG_VARIANT = org.domi.furnace.compat.nms.NmsVariants.frogs();
    /** 주민 종류·직업(바닐라 DefaultedMappedRegistry, 기본값 minecraft:plains·minecraft:none — 엔티티 데이터 설계 D4). */
    public static final DefaultedRegistry<net.minecraft.world.entity.npc.VillagerType> VILLAGER_TYPE = org.domi.furnace.compat.nms.NmsVillagers.typeRegistry();
    public static final DefaultedRegistry<net.minecraft.world.entity.npc.VillagerProfession> VILLAGER_PROFESSION = org.domi.furnace.compat.nms.NmsVillagers.professionRegistry();
    /** 입자 종류(바닐라 registerSimple, 기본값 없음 — 엔티티 데이터 칸 particle·particles). */
    public static final Registry<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPE = org.domi.furnace.compat.nms.NmsParticles.registry();
    public static final Registry<net.minecraft.world.entity.ai.village.poi.PoiType> POINT_OF_INTEREST_TYPE = org.domi.furnace.compat.nms.NmsPoiTypes.registry();

    // 12-05 레지스트리 연결: 위에 없는 내장 레지스트리는 Paper 정적 초기화 조각(몸통 복사)이 아래 바닐라 이름의 돕개로 만든다 —
    // 서버에 값이 없으므로 값을 가진 클래스의 초기화가 등록하고, 처음 읽을 때 부트스트랩이 그 초기화를 일으킨다(NmsBootstrapRegistry).
    // 끼워 넣는 손잡이(WithIntrusiveHolders)는 두지 않는다 — 그 레지스트리(블록·아이템·엔티티·유체)는 위의 서버 값이다.

    /** 바닐라 {@code BuiltInRegistries.RegistryBootstrap}. */
    interface RegistryBootstrap<T> {
        Object run(Registry<T> registry);
    }

    private static <T> Registry<T> registerSimple(ResourceKey<? extends Registry<T>> key, RegistryBootstrap<T> bootstrap) {
        return new org.domi.furnace.compat.nms.NmsBootstrapRegistry<>(key, bootstrap::run);
    }

    private static <T> DefaultedRegistry<T> registerDefaulted(ResourceKey<? extends Registry<T>> key, String defaultId, RegistryBootstrap<T> bootstrap) {
        return (DefaultedRegistry<T>) org.domi.furnace.compat.nms.NmsBootstrapRegistry.defaulted(key, ResourceLocation.parse(defaultId), bootstrap::run);
    }
}
