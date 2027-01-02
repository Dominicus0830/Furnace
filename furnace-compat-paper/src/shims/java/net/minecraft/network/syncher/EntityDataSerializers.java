package net.minecraft.network.syncher;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.animal.frog.FrogVariant;
import net.minecraft.world.entity.animal.wolf.WolfVariant;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 엔티티 메타데이터 값 종류 표(Mojang 이름 shim): 바닐라 1.21.10 {@code EntityDataSerializers} 의 상수 이름과 제네릭 인자.
 * 패킷 라이브러리(ProtocolLib)가 이 필드들의 제네릭 인자로 "Java 형식 → 값 종류" 표를 만든다. 번호는 바닐라 등록 순서(0 부터)다 —
 * 아래 선언 순서가 곧 번호 순서다. JOML 값(VECTOR3·QUATERNION)은 서버 라이브러리 묶음의 JOML 형식이다.
 */
class EntityDataSerializers {

    private EntityDataSerializers() {}

    /** 값 종류 → 바닐라 번호(등록 순서). 모르는 종류는 -1. */
    static final java.util.Map<EntityDataSerializer<?>, Integer> IDS = new java.util.IdentityHashMap<>();

    private static int next;

    private static <T> EntityDataSerializer<T> of(String name, UnaryOperator<T> copier) {
        int id = next++;
        EntityDataSerializer<T> s = new EntityDataSerializer<>() {
            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, T> codec() {
                throw new UnsupportedNmsCall("EntityDataSerializer#codec(" + name + ")", "byte conversion of metadata values is not connected yet (ProtocolLib bridge stage 3)");
            }

            @Override
            public T copy(T value) { return copier.apply(value); }

            @Override
            public String toString() { return "EntityDataSerializer[" + name + "]"; }
        };
        IDS.put(s, id);
        return s;
    }

    private static <T> EntityDataSerializer<T> same(String name) { return of(name, UnaryOperator.identity()); }

    // 순서가 바닐라 1.21.10 번호다(0 BYTE … 36 RESOLVABLE_PROFILE). 벡터·회전 값은 바닐라도 복사하지 않는다(forValueType 기본 copy).
    public static final EntityDataSerializer<Byte> BYTE = same("byte");
    public static final EntityDataSerializer<Integer> INT = same("int");
    public static final EntityDataSerializer<Long> LONG = same("long");
    public static final EntityDataSerializer<Float> FLOAT = same("float");
    public static final EntityDataSerializer<String> STRING = same("string");
    public static final EntityDataSerializer<Component> COMPONENT = same("component");
    public static final EntityDataSerializer<Optional<Component>> OPTIONAL_COMPONENT = same("optional_component");
    public static final EntityDataSerializer<ItemStack> ITEM_STACK = of("item_stack", ItemStack::copy);
    public static final EntityDataSerializer<Boolean> BOOLEAN = same("boolean");
    public static final EntityDataSerializer<Rotations> ROTATIONS = same("rotations");
    public static final EntityDataSerializer<BlockPos> BLOCK_POS = same("block_pos");
    public static final EntityDataSerializer<Optional<BlockPos>> OPTIONAL_BLOCK_POS = same("optional_block_pos");
    public static final EntityDataSerializer<Direction> DIRECTION = same("direction");
    public static final EntityDataSerializer<Optional<net.minecraft.world.entity.EntityReference<net.minecraft.world.entity.LivingEntity>>> OPTIONAL_LIVING_ENTITY_REFERENCE = same("optional_living_entity_reference");
    public static final EntityDataSerializer<BlockState> BLOCK_STATE = same("block_state");
    public static final EntityDataSerializer<Optional<BlockState>> OPTIONAL_BLOCK_STATE = same("optional_block_state");
    public static final EntityDataSerializer<ParticleOptions> PARTICLE = same("particle");
    public static final EntityDataSerializer<List<ParticleOptions>> PARTICLES = same("particles");
    public static final EntityDataSerializer<VillagerData> VILLAGER_DATA = same("villager_data");
    public static final EntityDataSerializer<OptionalInt> OPTIONAL_UNSIGNED_INT = same("optional_unsigned_int");
    public static final EntityDataSerializer<Pose> POSE = same("pose");
    public static final EntityDataSerializer<Holder<CatVariant>> CAT_VARIANT = same("cat_variant");
    public static final EntityDataSerializer<Holder<net.minecraft.world.entity.animal.CowVariant>> COW_VARIANT = same("cow_variant");
    public static final EntityDataSerializer<Holder<WolfVariant>> WOLF_VARIANT = same("wolf_variant");
    public static final EntityDataSerializer<Holder<net.minecraft.world.entity.animal.wolf.WolfSoundVariant>> WOLF_SOUND_VARIANT = same("wolf_sound_variant");
    public static final EntityDataSerializer<Holder<FrogVariant>> FROG_VARIANT = same("frog_variant");
    public static final EntityDataSerializer<Holder<net.minecraft.world.entity.animal.PigVariant>> PIG_VARIANT = same("pig_variant");
    public static final EntityDataSerializer<Holder<net.minecraft.world.entity.animal.ChickenVariant>> CHICKEN_VARIANT = same("chicken_variant");
    public static final EntityDataSerializer<Optional<GlobalPos>> OPTIONAL_GLOBAL_POS = same("optional_global_pos");
    public static final EntityDataSerializer<Holder<PaintingVariant>> PAINTING_VARIANT = same("painting_variant");
    public static final EntityDataSerializer<Sniffer.State> SNIFFER_STATE = same("sniffer_state");
    public static final EntityDataSerializer<Armadillo.ArmadilloState> ARMADILLO_STATE = same("armadillo_state");
    public static final EntityDataSerializer<net.minecraft.world.entity.animal.coppergolem.CopperGolemState> COPPER_GOLEM_STATE = same("copper_golem_state");
    public static final EntityDataSerializer<net.minecraft.world.level.block.WeatheringCopper.WeatherState> WEATHERING_COPPER_STATE = same("weathering_copper_state");
    public static final EntityDataSerializer<org.joml.Vector3f> VECTOR3 = same("vector3");
    public static final EntityDataSerializer<org.joml.Quaternionf> QUATERNION = same("quaternion");
    public static final EntityDataSerializer<net.minecraft.world.item.component.ResolvableProfile> RESOLVABLE_PROFILE = same("resolvable_profile");

    /** 바닐라 {@code getSerializedId}: 값 종류의 번호, 모르면 -1. */
    public static int getSerializedId(EntityDataSerializer<?> serializer) {
        Integer id = IDS.get(serializer);
        return id == null ? -1 : id;
    }
}
