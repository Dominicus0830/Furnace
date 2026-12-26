package net.minecraft.network.syncher;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.animal.FrogVariant;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 엔티티 메타데이터 값 종류 표(Mojang 이름 shim): 바닐라 1.20.1 {@code EntityDataSerializers} 의 상수 이름과 제네릭 인자.
 * 패킷 라이브러리(ProtocolLib)가 이 필드들의 제네릭 인자로 "Java 형식 → 값 종류" 표를 만든다. 번호는 바닐라 등록 순서(0 부터)다 —
 * 아래 등록 순서가 곧 번호 순서다. JOML 값(VECTOR3·QUATERNION)은 서버 라이브러리 묶음의 JOML 형식이다.
 */
class EntityDataSerializers {

    private EntityDataSerializers() {}

    /** 값 종류 → 바닐라 번호(등록 순서). 모르는 종류는 -1. */
    static final java.util.Map<EntityDataSerializer<?>, Integer> IDS = new java.util.IdentityHashMap<>();

    private static int next;

    private static <T> EntityDataSerializer<T> copied(FriendlyByteBuf.Writer<T> writer, FriendlyByteBuf.Reader<T> reader, UnaryOperator<T> copier) {
        return new EntityDataSerializer<>() {
            @Override
            public void write(FriendlyByteBuf buf, T value) { writer.accept(buf, value); }

            @Override
            public T read(FriendlyByteBuf buf) { return reader.apply(buf); }

            @Override
            public T copy(T value) { return copier.apply(value); }
        };
    }

    // 1.20.1 의 등록 순서가 번호다(0 BYTE … 27 QUATERNION).
    public static final EntityDataSerializer<Byte> BYTE = EntityDataSerializer.simple((b, v) -> b.writeByte(v), FriendlyByteBuf::readByte);
    public static final EntityDataSerializer<Integer> INT = EntityDataSerializer.simple(FriendlyByteBuf::writeVarInt, FriendlyByteBuf::readVarInt);
    public static final EntityDataSerializer<Long> LONG = EntityDataSerializer.simple(FriendlyByteBuf::writeVarLong, FriendlyByteBuf::readVarLong);
    public static final EntityDataSerializer<Float> FLOAT = EntityDataSerializer.simple(FriendlyByteBuf::writeFloat, FriendlyByteBuf::readFloat);
    public static final EntityDataSerializer<String> STRING = EntityDataSerializer.simple(FriendlyByteBuf::writeUtf, FriendlyByteBuf::readUtf);
    public static final EntityDataSerializer<Component> COMPONENT = EntityDataSerializer.simple(FriendlyByteBuf::writeComponent, FriendlyByteBuf::readComponent);
    public static final EntityDataSerializer<Optional<Component>> OPTIONAL_COMPONENT = EntityDataSerializer.optional(FriendlyByteBuf::writeComponent, FriendlyByteBuf::readComponent);
    public static final EntityDataSerializer<ItemStack> ITEM_STACK = copied(FriendlyByteBuf::writeItem, FriendlyByteBuf::readItem, ItemStack::copy);
    public static final EntityDataSerializer<Boolean> BOOLEAN = EntityDataSerializer.simple(FriendlyByteBuf::writeBoolean, FriendlyByteBuf::readBoolean);
    public static final EntityDataSerializer<Rotations> ROTATIONS = EntityDataSerializer.simple(EntityDataSerializers::writeRotations, b -> new Rotations(b.readFloat(), b.readFloat(), b.readFloat()));
    public static final EntityDataSerializer<BlockPos> BLOCK_POS = EntityDataSerializer.simple(FriendlyByteBuf::writeBlockPos, FriendlyByteBuf::readBlockPos);
    public static final EntityDataSerializer<Optional<BlockPos>> OPTIONAL_BLOCK_POS = EntityDataSerializer.optional(FriendlyByteBuf::writeBlockPos, FriendlyByteBuf::readBlockPos);
    public static final EntityDataSerializer<Direction> DIRECTION = EntityDataSerializer.simpleEnum(Direction.class);
    public static final EntityDataSerializer<Optional<UUID>> OPTIONAL_UUID = EntityDataSerializer.optional(FriendlyByteBuf::writeUUID, FriendlyByteBuf::readUUID);
    public static final EntityDataSerializer<BlockState> BLOCK_STATE = EntityDataSerializer.simple((b, v) -> b.writeVarInt(v.furnaceStateId()), b -> net.minecraft.world.level.block.Block.stateById(b.readVarInt()));
    public static final EntityDataSerializer<Optional<BlockState>> OPTIONAL_BLOCK_STATE = EntityDataSerializer.simple(EntityDataSerializers::writeOptionalState, EntityDataSerializers::readOptionalState);
    public static final EntityDataSerializer<CompoundTag> COMPOUND_TAG = copied(FriendlyByteBuf::writeNbt, FriendlyByteBuf::readNbt, CompoundTag::copy);
    public static final EntityDataSerializer<ParticleOptions> PARTICLE = EntityDataSerializer.simple(EntityDataSerializers::writeParticle, b -> readParticle(b, b.readById(BuiltInRegistries.PARTICLE_TYPE)));
    public static final EntityDataSerializer<VillagerData> VILLAGER_DATA = EntityDataSerializer.simple(EntityDataSerializers::writeVillager, b -> new VillagerData(b.readById(BuiltInRegistries.VILLAGER_TYPE), b.readById(BuiltInRegistries.VILLAGER_PROFESSION), b.readVarInt()));
    public static final EntityDataSerializer<OptionalInt> OPTIONAL_UNSIGNED_INT = EntityDataSerializer.simple((b, v) -> b.writeVarInt(v.orElse(-1) + 1), EntityDataSerializers::readOptionalInt);
    public static final EntityDataSerializer<Pose> POSE = EntityDataSerializer.simpleEnum(Pose.class);
    public static final EntityDataSerializer<CatVariant> CAT_VARIANT = EntityDataSerializer.simpleId(BuiltInRegistries.CAT_VARIANT);
    public static final EntityDataSerializer<FrogVariant> FROG_VARIANT = EntityDataSerializer.simpleId(BuiltInRegistries.FROG_VARIANT);
    public static final EntityDataSerializer<Optional<GlobalPos>> OPTIONAL_GLOBAL_POS = EntityDataSerializer.optional(FriendlyByteBuf::writeGlobalPos, FriendlyByteBuf::readGlobalPos);
    public static final EntityDataSerializer<Holder<PaintingVariant>> PAINTING_VARIANT = EntityDataSerializer.simpleId(BuiltInRegistries.PAINTING_VARIANT.asHolderIdMap());
    public static final EntityDataSerializer<Sniffer.State> SNIFFER_STATE = EntityDataSerializer.simpleEnum(Sniffer.State.class);
    public static final EntityDataSerializer<org.joml.Vector3f> VECTOR3 = EntityDataSerializer.simple(FriendlyByteBuf::writeVector3f, FriendlyByteBuf::readVector3f);
    public static final EntityDataSerializer<org.joml.Quaternionf> QUATERNION = EntityDataSerializer.simple(FriendlyByteBuf::writeQuaternion, FriendlyByteBuf::readQuaternion);

    static {
        registerSerializer(BYTE);
        registerSerializer(INT);
        registerSerializer(LONG);
        registerSerializer(FLOAT);
        registerSerializer(STRING);
        registerSerializer(COMPONENT);
        registerSerializer(OPTIONAL_COMPONENT);
        registerSerializer(ITEM_STACK);
        registerSerializer(BOOLEAN);
        registerSerializer(ROTATIONS);
        registerSerializer(BLOCK_POS);
        registerSerializer(OPTIONAL_BLOCK_POS);
        registerSerializer(DIRECTION);
        registerSerializer(OPTIONAL_UUID);
        registerSerializer(BLOCK_STATE);
        registerSerializer(OPTIONAL_BLOCK_STATE);
        registerSerializer(COMPOUND_TAG);
        registerSerializer(PARTICLE);
        registerSerializer(VILLAGER_DATA);
        registerSerializer(OPTIONAL_UNSIGNED_INT);
        registerSerializer(POSE);
        registerSerializer(CAT_VARIANT);
        registerSerializer(FROG_VARIANT);
        registerSerializer(OPTIONAL_GLOBAL_POS);
        registerSerializer(PAINTING_VARIANT);
        registerSerializer(SNIFFER_STATE);
        registerSerializer(VECTOR3);
        registerSerializer(QUATERNION);
    }

    /** 값 종류를 다음 번호로 올린다(플러그인이 부르기도 한다). */
    public static void registerSerializer(EntityDataSerializer<?> handler) { IDS.put(handler, next++); }

    /** 번호의 값 종류, 모르면 null. */
    public static EntityDataSerializer<?> getSerializer(int id) {
        for (var e : IDS.entrySet()) if (e.getValue() == id) return e.getKey();
        return null;
    }

    private static void writeRotations(FriendlyByteBuf buf, Rotations value) {
        buf.writeFloat(value.getX());
        buf.writeFloat(value.getY());
        buf.writeFloat(value.getZ());
    }

    /** 바닐라: 없으면 0(공기는 "없음"과 같다). */
    private static void writeOptionalState(FriendlyByteBuf buf, Optional<BlockState> value) {
        buf.writeVarInt(value.isPresent() ? value.get().furnaceStateId() : 0);
    }

    private static Optional<BlockState> readOptionalState(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        return id == 0 ? Optional.empty() : Optional.of(net.minecraft.world.level.block.Block.stateById(id));
    }

    private static void writeParticle(FriendlyByteBuf buf, ParticleOptions value) {
        buf.writeId(BuiltInRegistries.PARTICLE_TYPE, value.getType());
        value.writeToNetwork(buf);
    }

    private static <T extends ParticleOptions> T readParticle(FriendlyByteBuf buf, ParticleType<T> type) {
        return type.getDeserializer().fromNetwork(type, buf);
    }

    private static void writeVillager(FriendlyByteBuf buf, VillagerData value) {
        buf.writeId(BuiltInRegistries.VILLAGER_TYPE, value.getType());
        buf.writeId(BuiltInRegistries.VILLAGER_PROFESSION, value.getProfession());
        buf.writeVarInt(value.getLevel());
    }

    private static OptionalInt readOptionalInt(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        return id == 0 ? OptionalInt.empty() : OptionalInt.of(id - 1);
    }

    /** 바닐라 {@code getSerializedId}: 값 종류의 번호, 모르면 -1. */
    public static int getSerializedId(EntityDataSerializer<?> serializer) {
        Integer id = IDS.get(serializer);
        return id == null ? -1 : id;
    }
}
