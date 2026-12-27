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
import org.domi.furnace.compat.nms.NmsFluids;
import org.domi.furnace.compat.nms.NmsBlocks;
import org.domi.furnace.compat.nms.NmsItems;
import org.domi.furnace.compat.nms.NmsMobEffects;
import org.domi.furnace.compat.nms.NmsSounds;

/**
 * 내장 레지스트리(Mojang 이름 shim, N0). 지금은 블록·아이템·유체(바닐라 DefaultedMappedRegistry 규칙, 기본값 minecraft:air, 유체는 minecraft:empty)와
 * 소리·상태 효과(바닐라 MappedRegistry 규칙, 기본값 없음 — easy-nms E4c-1b)·지도 표시 종류(E4c-2)·주민 종류·직업·고양이/개구리 무늬(엔티티 데이터 D4)·입자 종류만.
 * 처음 읽을 때 서버 블록 표에서 만들므로 서버가 떠 있어야 한다. 다른 레지스트리는 아래 돕개로 Paper 조각이 만든다.
 */
public final class BuiltInRegistries {

    private BuiltInRegistries() {}

    /**
     * 루트 레지스트리(바닐라 {@code WRITABLE_REGISTRY}·{@code REGISTRY}, 이름 minecraft:root) — 값이 레지스트리다. 내장 레지스트리 전부가 이름으로 들어 있다.
     * 플러그인 라이브러리(Incendo cloud 등)가 {@code REGISTRY.get("command_argument_type")} 처럼 이름으로 레지스트리를 찾는다.
     * 번호는 이 shim 의 만든 순서다(바닐라는 BuiltInRegistries 정적 초기화의 등록 순서).
     */
    private static final org.domi.furnace.compat.nms.NmsMappedRegistry<net.minecraft.core.WritableRegistry<?>> ROOT =
            new org.domi.furnace.compat.nms.NmsMappedRegistry<>(ResourceKey.createRegistryKey(new ResourceLocation("root")));
    private static final net.minecraft.core.WritableRegistry<net.minecraft.core.WritableRegistry<?>> WRITABLE_REGISTRY = ROOT;
    public static final Registry<? extends Registry<?>> REGISTRY = WRITABLE_REGISTRY;

    public static final DefaultedRegistry<Block> BLOCK = root(NmsBlocks.registry());
    public static final DefaultedRegistry<Item> ITEM = root(NmsItems.registry());
    public static final DefaultedRegistry<net.minecraft.world.entity.EntityType<?>> ENTITY_TYPE = root(org.domi.furnace.compat.nms.NmsEntityTypes.registry());
    public static final DefaultedRegistry<Fluid> FLUID = root(NmsFluids.registry());
    /** 청크 생성 단계(바닐라 DefaultedMappedRegistry, 기본값 minecraft:empty). */
    public static final DefaultedRegistry<net.minecraft.world.level.chunk.ChunkStatus> CHUNK_STATUS = root(org.domi.furnace.compat.nms.NmsChunkStatuses.registry());
    public static final Registry<SoundEvent> SOUND_EVENT = root(NmsSounds.registry());
    public static final Registry<MobEffect> MOB_EFFECT = root(NmsMobEffects.registry());
    public static final Registry<net.minecraft.world.item.enchantment.Enchantment> ENCHANTMENT = root(org.domi.furnace.compat.nms.NmsEnchantments.registry());
    public static final Registry<net.minecraft.world.entity.ai.attributes.Attribute> ATTRIBUTE = root(org.domi.furnace.compat.nms.NmsAttributes.registry());
    public static final Registry<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITY_TYPE = root(org.domi.furnace.compat.nms.NmsBlockEntityTypes.registry());
    /** 고양이·개구리 무늬(바닐라 registerSimple, 기본값 없음 — 엔티티 데이터 설계 D4). */
    public static final Registry<net.minecraft.world.entity.animal.CatVariant> CAT_VARIANT = root(org.domi.furnace.compat.nms.NmsVariants.cats());
    public static final Registry<net.minecraft.world.entity.animal.FrogVariant> FROG_VARIANT = root(org.domi.furnace.compat.nms.NmsVariants.frogs());
    /** 그림 종류(바닐라 DefaultedMappedRegistry, 기본값 minecraft:kebab). */
    public static final DefaultedRegistry<net.minecraft.world.entity.decoration.PaintingVariant> PAINTING_VARIANT = root(org.domi.furnace.compat.nms.NmsVariants.paintings());
    /** 주민 종류·직업(바닐라 DefaultedMappedRegistry, 기본값 minecraft:plains·minecraft:none — 엔티티 데이터 설계 D4). */
    public static final DefaultedRegistry<net.minecraft.world.entity.npc.VillagerType> VILLAGER_TYPE = root(org.domi.furnace.compat.nms.NmsVillagers.typeRegistry());
    public static final DefaultedRegistry<net.minecraft.world.entity.npc.VillagerProfession> VILLAGER_PROFESSION = root(org.domi.furnace.compat.nms.NmsVillagers.professionRegistry());
    /** 입자 종류(바닐라 registerSimple, 기본값 없음 — 엔티티 데이터 칸 particle·particles). */
    public static final Registry<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPE = root(org.domi.furnace.compat.nms.NmsParticles.registry());
    public static final Registry<net.minecraft.world.entity.ai.village.poi.PoiType> POINT_OF_INTEREST_TYPE = root(org.domi.furnace.compat.nms.NmsPoiTypes.registry());

    /** 창 종류(바닐라 registerSimple, 기본값 없음 — 창 열기 패킷이 번호를 싣는다). */
    public static final Registry<net.minecraft.world.inventory.MenuType<?>> MENU = root(org.domi.furnace.compat.nms.NmsMenuTypes.registry());

    /** 명령 인자 형식(바닐라 registerSimple, 기본값 없음). 처음 읽을 때 Paper 와 같은 순서로 채우고 {@code ArgumentTypeInfos} 표도 채운다. */
    public static final Registry<Object> COMMAND_ARGUMENT_TYPE = registerSimple(Registries.COMMAND_ARGUMENT_TYPE, org.domi.furnace.compat.nms.NmsArgumentTypes::bootstrap);

    // 12-05 레지스트리 연결: 위에 없는 내장 레지스트리는 Paper 정적 초기화 조각(몸통 복사)이 아래 바닐라 이름의 돕개로 만든다 —
    // 서버에 값이 없으므로 값을 가진 클래스의 초기화가 등록하고, 처음 읽을 때 부트스트랩이 그 초기화를 일으킨다(NmsBootstrapRegistry).
    // 끼워 넣는 손잡이(WithIntrusiveHolders)를 쓰는 것 가운데 블록·아이템·엔티티·유체는 위의 서버 값이고 게임 이벤트만 이 길로 만든다.

    /**
     * 바닐라: 레지스트리마다 내용을 채우는 일. 서버는 켜질 때 끝냈으므로 {@link #bootStrap()} 을 다시 부르면 Paper 에서도 잠긴 레지스트리에 새로 등록하는
     * 첫 일(그림 종류)에서 {@link IllegalStateException} 이다 — 그 앞의 일들은 이미 만든 값을 읽기만 한다. 그래서 그 일만 담는다.
     */
    private static final java.util.Map<ResourceLocation, java.util.function.Supplier<?>> LOADERS = new java.util.LinkedHashMap<>();

    static {
        LOADERS.put(new ResourceLocation("painting_variant"), () -> net.minecraft.world.entity.decoration.PaintingVariants.bootstrap(PAINTING_VARIANT));
    }

    /** 바닐라 {@code BuiltInRegistries.RegistryBootstrap}. */
    interface RegistryBootstrap<T> {
        T run(Registry<T> registry);
    }

    private static <T> Registry<T> registerSimple(ResourceKey<? extends Registry<T>> key, RegistryBootstrap<T> bootstrap) {
        return root(new org.domi.furnace.compat.nms.NmsBootstrapRegistry<>(key, bootstrap::run));
    }

    /** Paper 는 이 길로도 안정 수명만 넘긴다(내장 레지스트리는 모두 안정). */
    private static <T> Registry<T> registerSimple(ResourceKey<? extends Registry<T>> key, com.mojang.serialization.Lifecycle lifecycle, RegistryBootstrap<T> bootstrap) {
        return registerSimple(key, bootstrap);
    }

    private static <T> DefaultedRegistry<T> registerDefaulted(ResourceKey<? extends Registry<T>> key, String defaultId, RegistryBootstrap<T> bootstrap) {
        return root((DefaultedRegistry<T>) org.domi.furnace.compat.nms.NmsBootstrapRegistry.defaulted(key, new ResourceLocation(defaultId), bootstrap::run));
    }

    private static <T> DefaultedRegistry<T> registerDefaultedWithIntrusiveHolders(ResourceKey<? extends Registry<T>> key, String defaultId, RegistryBootstrap<T> bootstrap) {
        return root((DefaultedRegistry<T>) org.domi.furnace.compat.nms.NmsBootstrapRegistry.intrusive(key, new ResourceLocation(defaultId), bootstrap::run));
    }

    /** 바닐라 internalRegister 의 루트 등록: 만든 레지스트리를 루트에 이름(키 위치)으로 넣는다. */
    @SuppressWarnings("unchecked")
    private static <R extends Registry<?>> R root(R registry) {
        ROOT.add(registry.key().location(), (net.minecraft.core.WritableRegistry<?>) registry);
        return registry;
    }
}
